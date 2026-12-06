package app.tunes.data

import app.tunes.innertube.SongItem
import org.json.JSONArray
import org.json.JSONObject
import app.tunes.i18n.t

/** Isi file cadangan: semua lagu di database lokal (suka, riwayat, hitungan putar) + riwayat pencarian + log putaran (statistik). */
data class BackupData(
    val songs: List<SongEntity>,
    val searches: List<String>,
    val plays: List<PlayEntity> = emptyList(),
    val playlists: List<BackupPlaylist> = emptyList(),
    /** Streak (opsional; cadangan lama tidak punya). */
    val streak: StreakBackup? = null,
    /** true = file punya bagian streak tapi tanda tangannya tidak cocok / isinya tidak valid. */
    val streakRejected: Boolean = false,
    /** Geseran waktu lirik per lagu: videoId -> ms (opsional; cadangan lama tidak punya). */
    val lyricsOffsets: Map<String, Int> = emptyMap(),
    /** Artis yang diikuti (opsional; cadangan lama tidak punya). */
    val followedArtists: List<BackupArtist> = emptyList(),
    /** Catatan playlist yang sudah dihapus (opsional; cadangan lama tidak punya). */
    val deletedPlaylists: List<BackupDeletedPlaylist> = emptyList(),
)

/** Artis yang diikuti: nama, id browse YouTube Music (boleh kosong), dan foto. */
data class BackupArtist(val title: String, val browseId: String?, val thumbnail: String?)

/** File yang dipilih bukan cadangan Olyuno yang valid. */
class BackupFormatException(message: String) : Exception(message)

/** Baca-tulis format JSON cadangan. Murni data, tanpa Android UI / jaringan. */
object Backup {
    private const val APP = "olyuno"
    private const val VERSION = 1

    // Batas supaya file cadangan rusak / berbahaya tidak menghabiskan memori atau database.
    private const val MAX_SONGS = 50_000
    private const val MAX_PLAYS = 200_000
    private const val MAX_PLAYLISTS = 1_000
    private const val MAX_PLAYLIST_SONGS = 10_000
    private const val MAX_SEARCHES = 1_000
    private const val MAX_ARTISTS = 2_000

    /** Ukuran maksimum file cadangan yang dibaca (byte). */
    const val MAX_FILE_BYTES = 32L * 1024 * 1024

    /** Id lagu: id YouTube atau lagu perangkat ("local:123"); selain itu ditolak. */
    private val SAFE_ID = Regex("^[A-Za-z0-9_:.-]{1,64}$")

    /** Sampul hanya dari https atau album art perangkat; URL lain (http, file:, dll.) dibuang. */
    private fun safeThumb(s: String?): String? =
        s?.takeIf { it.startsWith("https://") || it.startsWith("content://media/external/audio/") }

    private fun JSONObject.thumb(key: String): String? =
        if (isNull(key)) null else safeThumb(optString(key).ifBlank { null })

    fun toJson(data: BackupData): String {
        val songs = JSONArray()
        data.songs.forEach { s ->
            songs.put(
                JSONObject()
                    .put("videoId", s.videoId)
                    .put("title", s.title)
                    .put("artist", s.artist)
                    .put("durationSec", s.durationSec)
                    .put("thumbnail", s.thumbnail ?: JSONObject.NULL)
                    .put("liked", s.liked)
                    .put("likedAt", s.likedAt)
                    .put("lastPlayedAt", s.lastPlayedAt)
                    .put("playCount", s.playCount)
                    .put("likedChangedAt", s.likedChangedAt),
            )
        }
        val plays = JSONArray()
        data.plays.forEach { p ->
            plays.put(
                JSONObject()
                    .put("videoId", p.videoId)
                    .put("playedAt", p.playedAt)
                    .put("ctxKind", p.ctxKind ?: JSONObject.NULL)
                    .put("ctxTitle", p.ctxTitle ?: JSONObject.NULL)
                    .put("ctxBrowseId", p.ctxBrowseId ?: JSONObject.NULL)
                    .put("ctxParams", p.ctxParams ?: JSONObject.NULL)
                    .put("ctxThumb", p.ctxThumb ?: JSONObject.NULL),
            )
        }
        val playlists = JSONArray()
        data.playlists.forEach { p ->
            val items = JSONArray()
            p.songs.forEach { s ->
                items.put(
                    JSONObject()
                        .put("videoId", s.videoId)
                        .put("title", s.title)
                        .put("artist", s.artist)
                        .put("durationSec", s.durationSec)
                        .put("thumbnail", s.thumbnail ?: JSONObject.NULL),
                )
            }
            playlists.put(JSONObject().put("name", p.name).put("createdAt", p.createdAt).put("updatedAt", p.updatedAt).put("songs", items))
        }
        val streakJson = data.streak?.let { b ->
            JSONObject()
                .put("days", JSONArray(b.days))
                .put("saved", JSONArray(b.saved))
                .put("freezes", b.freezes)
                .put("sig", StreakSigner.sign(b))
        }
        return JSONObject()
            .put("app", APP)
            .put("version", VERSION)
            .put("exportedAt", System.currentTimeMillis())
            .put("songs", songs)
            .put("searchHistory", JSONArray(data.searches))
            .put("plays", plays)
            .put("playlists", playlists)
            .apply { if (streakJson != null) put("streak", streakJson) }
            .apply {
                if (data.deletedPlaylists.isNotEmpty()) {
                    put(
                        "deletedPlaylists",
                        JSONArray().also { arr ->
                            data.deletedPlaylists.forEach { d -> arr.put(JSONObject().put("nameKey", d.nameKey).put("deletedAt", d.deletedAt)) }
                        },
                    )
                }
            }
            .apply {
                if (data.followedArtists.isNotEmpty()) {
                    put(
                        "followedArtists",
                        JSONArray().also { arr ->
                            data.followedArtists.forEach { a ->
                                arr.put(
                                    JSONObject()
                                        .put("title", a.title)
                                        .put("browseId", a.browseId ?: JSONObject.NULL)
                                        .put("thumbnail", a.thumbnail ?: JSONObject.NULL),
                                )
                            }
                        },
                    )
                }
            }
            .apply {
                if (data.lyricsOffsets.isNotEmpty()) {
                    put("lyricsOffsets", JSONObject().also { o -> data.lyricsOffsets.forEach { (id, ms) -> o.put(id, ms) } })
                }
            }
            .toString()
    }

    /** Melempar [BackupFormatException] kalau bukan cadangan Olyuno; tidak menyentuh data apa pun. */
    fun parse(text: String): BackupData {
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            throw BackupFormatException(t("Bukan file cadangan Olyuno"))
        }
        if (root.optString("app") != APP) throw BackupFormatException(t("Bukan file cadangan Olyuno"))
        if (root.optInt("version", 0) > VERSION) {
            throw BackupFormatException(t("Cadangan dibuat dengan versi Olyuno yang lebih baru"))
        }
        val arr = root.optJSONArray("songs") ?: throw BackupFormatException(t("Isi cadangan tidak lengkap"))

        val songs = ArrayList<SongEntity>()
        for (i in 0 until arr.length()) {
            if (songs.size >= MAX_SONGS) break
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("videoId").trim()
            if (!SAFE_ID.matches(id)) continue
            val liked = o.optBoolean("liked", false)
            val likedAt = o.optLong("likedAt", 0).coerceAtLeast(0)
            songs += SongEntity(
                videoId = id,
                title = o.optString("title"),
                artist = o.optString("artist"),
                durationSec = o.optInt("durationSec", 0).coerceAtLeast(0),
                thumbnail = o.thumb("thumbnail"),
                liked = liked,
                likedAt = likedAt,
                lastPlayedAt = o.optLong("lastPlayedAt", 0).coerceAtLeast(0),
                playCount = o.optInt("playCount", 0).coerceAtLeast(0),
                // Cadangan lama tanpa waktu ubah: yang disukai memakai waktu sukanya, yang tidak = 0 (kalah dari perubahan apa pun).
                likedChangedAt = if (o.has("likedChangedAt")) o.optLong("likedChangedAt", 0).coerceAtLeast(0) else if (liked) likedAt else 0L,
            )
        }

        val sa = root.optJSONArray("searchHistory")
        val searches = if (sa == null) emptyList() else List(minOf(sa.length(), MAX_SEARCHES)) { sa.optString(it) }.filter { it.isNotBlank() }
        // Log putaran bersifat opsional: cadangan lama tidak punya.
        val pa = root.optJSONArray("plays")
        val plays = ArrayList<PlayEntity>()
        if (pa != null) {
            for (i in 0 until pa.length()) {
                if (plays.size >= MAX_PLAYS) break
                val o = pa.optJSONObject(i) ?: continue
                val id = o.optString("videoId").trim()
                val at = o.optLong("playedAt", 0)
                if (!SAFE_ID.matches(id) || at <= 0) continue
                fun str(key: String): String? = if (o.isNull(key)) null else o.optString(key).ifBlank { null }
                plays += PlayEntity(
                    videoId = id,
                    playedAt = at,
                    ctxKind = str("ctxKind"),
                    ctxTitle = str("ctxTitle"),
                    ctxBrowseId = str("ctxBrowseId"),
                    ctxParams = str("ctxParams"),
                    ctxThumb = o.thumb("ctxThumb"),
                )
            }
        }
        // Playlist lokal juga opsional: cadangan lama tidak punya.
        val pl = root.optJSONArray("playlists")
        val playlists = ArrayList<BackupPlaylist>()
        if (pl != null) {
            for (i in 0 until pl.length()) {
                if (playlists.size >= MAX_PLAYLISTS) break
                val o = pl.optJSONObject(i) ?: continue
                val name = o.optString("name").trim()
                if (name.isEmpty()) continue
                val sa2 = o.optJSONArray("songs")
                val items = ArrayList<SongItem>()
                if (sa2 != null) {
                    for (k in 0 until sa2.length()) {
                        if (items.size >= MAX_PLAYLIST_SONGS) break
                        val so = sa2.optJSONObject(k) ?: continue
                        val id = so.optString("videoId").trim()
                        if (!SAFE_ID.matches(id)) continue
                        items += SongItem(
                            videoId = id,
                            title = so.optString("title"),
                            artist = so.optString("artist"),
                            durationSec = so.optInt("durationSec", 0).coerceAtLeast(0),
                            thumbnail = so.thumb("thumbnail"),
                        )
                    }
                }
                playlists += BackupPlaylist(name, o.optLong("createdAt", 0).coerceAtLeast(0), items, o.optLong("updatedAt", 0).coerceAtLeast(0))
            }
        }
        // Streak juga opsional. Tanpa tanda tangan yang cocok, bagian ini ditolak (data lain tetap diimpor).
        var streak: StreakBackup? = null
        var rejected = false
        root.optJSONObject("streak")?.let { so ->
            val sig = so.optString("sig")
            val d = so.optJSONArray("days")
            val sv = so.optJSONArray("saved")
            if (d == null || sig.isBlank()) {
                rejected = true
            } else {
                val b = StreakBackup(
                    days = List(d.length()) { d.optLong(it, -1L) },
                    saved = if (sv == null) emptyList() else List(sv.length()) { sv.optLong(it, -1L) },
                    freezes = so.optInt("freezes", 0),
                )
                if (StreakSigner.verify(b, sig)) streak = b else rejected = true
            }
        }
        // Geseran lirik juga opsional. Id tidak aman dan nilai di luar rentang / nol dibuang.
        val offsets = LinkedHashMap<String, Int>()
        root.optJSONObject("lyricsOffsets")?.let { oo ->
            val keys = oo.keys()
            while (keys.hasNext() && offsets.size < MAX_SONGS) {
                val id = keys.next()
                if (!SAFE_ID.matches(id)) continue
                val ms = oo.optInt(id, 0)
                if (ms != 0 && ms in -LyricsOffsetStore.MAX_MS..LyricsOffsetStore.MAX_MS) offsets[id] = ms
            }
        }
        // Artis diikuti juga opsional.
        val artists = ArrayList<BackupArtist>()
        root.optJSONArray("followedArtists")?.let { aa ->
            for (i in 0 until aa.length()) {
                if (artists.size >= MAX_ARTISTS) break
                val o = aa.optJSONObject(i) ?: continue
                val title = o.optString("title").trim()
                if (title.isEmpty()) continue
                val id = if (o.isNull("browseId")) null else o.optString("browseId").trim().takeIf { SAFE_ID.matches(it) }
                artists += BackupArtist(title, id, o.thumb("thumbnail"))
            }
        }
        // Catatan playlist terhapus juga opsional.
        val deleted = ArrayList<BackupDeletedPlaylist>()
        root.optJSONArray("deletedPlaylists")?.let { da ->
            for (i in 0 until da.length()) {
                if (deleted.size >= MAX_PLAYLISTS) break
                val o = da.optJSONObject(i) ?: continue
                val key = o.optString("nameKey").trim().lowercase()
                val at = o.optLong("deletedAt", 0)
                if (key.isEmpty() || at <= 0) continue
                deleted += BackupDeletedPlaylist(key, at)
            }
        }
        return BackupData(songs, searches, plays, playlists, streak, rejected, offsets, artists, deleted)
    }
}
