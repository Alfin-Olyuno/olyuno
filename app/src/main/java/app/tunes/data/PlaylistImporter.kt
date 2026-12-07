package app.tunes.data

import app.tunes.i18n.t
import app.tunes.innertube.InnerTube
import app.tunes.innertube.SongItem
import app.tunes.innertube.importPlaylistData
import app.tunes.innertube.musicOnly
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

/** Satu lagu dari sumber luar. [loose] = urutan artis/judul tidak pasti (daftar teks), jadi dicoba dua arah. */
data class ImportTrack(val title: String, val artist: String, val durationSec: Int = 0, val loose: Boolean = false)

/** Hasil impor: playlist yang dibuat, jumlah lagu yang cocok, dan lagu yang tidak ditemukan. */
data class ImportResult(val name: String, val matched: Int, val total: Int, val missed: List<String>)

class ImportException(message: String) : Exception(message)

/** Keadaan dialog impor playlist. */
sealed interface ImportUi {
    data object Idle : ImportUi
    data class Running(val done: Int, val total: Int) : ImportUi
    data class Done(val result: ImportResult) : ImportUi
    data class Failed(val message: String) : ImportUi
}

/**
 * Impor playlist dari link YouTube Music / YouTube (langsung), Spotify dan Deezer (daftar lagu dicocokkan ke
 * YouTube Music lewat pencarian), atau dari teks / CSV yang ditempel. Playlist hasilnya masuk ke playlist lokal.
 */
class PlaylistImporter(
    private val tube: InnerTube,
    private val playlists: PlaylistRepository,
    private val cookie: () -> String?,
) {
    private class Source(val name: String, val tracks: List<ImportTrack>, val ready: List<SongItem> = emptyList())

    suspend fun import(input: String, onProgress: (done: Int, total: Int) -> Unit): ImportResult {
        val src = load(input.trim())
        val total = if (src.ready.isNotEmpty()) src.ready.size else src.tracks.size
        if (total == 0) throw ImportException(t("Tidak ada lagu yang bisa dibaca dari sumber ini"))
        onProgress(0, total)

        val found: List<SongItem>
        val missed = mutableListOf<String>()
        if (src.ready.isNotEmpty()) {
            found = src.ready
        } else {
            val done = AtomicInteger(0)
            val gate = Semaphore(4)
            val matches = coroutineScope {
                src.tracks.map { tr ->
                    async {
                        val m = gate.withPermit { match(tr) }
                        onProgress(done.incrementAndGet(), total)
                        m
                    }
                }.awaitAll()
            }
            found = matches.filterNotNull().distinctBy { it.videoId }
            src.tracks.forEachIndexed { i, tr ->
                if (matches[i] == null) missed += listOf(tr.artist, tr.title).filter { it.isNotBlank() }.joinToString(" - ")
            }
        }
        if (found.isEmpty()) throw ImportException(t("Tidak ada lagu yang cocok di YouTube Music"))
        val name = src.name.trim().ifBlank { t("Playlist impor") }.take(60)
        playlists.create(name, found)
        return ImportResult(name, found.size, total, missed)
    }

    // ------------------------------------------------------------ baca sumber

    private suspend fun load(input: String): Source {
        if (input.isEmpty()) throw ImportException(t("Tempel link playlist atau daftar lagu dulu"))
        val isLink = Regex("^(https?://|spotify:)\\S+$").matches(input)
        if (!isLink) return textSource(input)
        val low = input.lowercase()
        return when {
            "spotify" in low -> spotify(input)
            "deezer.com" in low -> deezer(input)
            "youtube.com" in low || "youtu.be" in low -> youtube(input)
            else -> throw ImportException(t("Link ini belum didukung. Pakai link Spotify, YouTube Music, atau Deezer, atau tempel daftar lagunya."))
        }
    }

    private suspend fun youtube(link: String): Source {
        val id = Regex("[?&]list=([A-Za-z0-9_-]+)").find(link)?.groupValues?.get(1)
            ?: throw ImportException(t("Link YouTube ini bukan link playlist"))
        val (title, songs) = tube.importPlaylistData(id, cookie())
        if (songs.isEmpty()) throw ImportException(t("Playlist kosong atau bersifat pribadi"))
        return Source(title, emptyList(), songs.take(MAX_TRACKS))
    }

    private suspend fun spotify(link: String): Source {
        val m = Regex("(playlist|album)[/:]([A-Za-z0-9]{10,})").find(link)
            ?: throw ImportException(t("Link Spotify ini bukan link playlist"))
        val html = tube.getText("https://open.spotify.com/embed/${m.groupValues[1]}/${m.groupValues[2]}", emptyMap(), UA)
        val raw = Regex("<script id=\"__NEXT_DATA__\" type=\"application/json\">(.*?)</script>", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.get(1)
            ?: throw ImportException(t("Playlist Spotify tidak bisa dibuka. Pastikan playlist-nya publik."))
        val entity = try {
            JSONObject(raw).getJSONObject("props").getJSONObject("pageProps").getJSONObject("state")
                .getJSONObject("data").getJSONObject("entity")
        } catch (e: Exception) {
            throw ImportException(t("Playlist Spotify tidak bisa dibaca"))
        }
        val list = entity.optJSONArray("trackList")
        val tracks = buildList {
            for (i in 0 until (list?.length() ?: 0)) {
                val o = list!!.optJSONObject(i) ?: continue
                val title = o.optString("title").trim()
                if (title.isEmpty()) continue
                add(ImportTrack(title, o.optString("subtitle").replace('\u00a0', ' ').trim(), o.optInt("duration") / 1000))
            }
        }
        return Source(entity.optString("name").ifBlank { entity.optString("title") }, tracks.take(MAX_TRACKS))
    }

    private suspend fun deezer(link: String): Source {
        val id = Regex("playlist/(\\d+)").find(link)?.groupValues?.get(1)
            ?: throw ImportException(t("Link Deezer ini bukan link playlist"))
        val head = JSONObject(tube.getText("https://api.deezer.com/playlist/$id", emptyMap(), UA).ifBlank { "{}" })
        if (head.has("error") || !head.has("title")) throw ImportException(t("Playlist Deezer tidak ditemukan"))
        val tracks = mutableListOf<ImportTrack>()
        var index = 0
        while (tracks.size < MAX_TRACKS) {
            val page = JSONObject(tube.getText("https://api.deezer.com/playlist/$id/tracks?index=$index&limit=100", emptyMap(), UA).ifBlank { "{}" })
            val data = page.optJSONArray("data") ?: break
            if (data.length() == 0) break
            for (i in 0 until data.length()) {
                val o = data.optJSONObject(i) ?: continue
                tracks += ImportTrack(o.optString("title"), o.optJSONObject("artist")?.optString("name").orEmpty(), o.optInt("duration"))
            }
            index += 100
            if (!page.has("next")) break
        }
        return Source(head.optString("title"), tracks.filter { it.title.isNotBlank() }.take(MAX_TRACKS))
    }

    // ------------------------------------------------------------ teks / CSV

    private fun textSource(text: String): Source {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val header = csvSplit(lines.first()).map { it.trim().lowercase() }
        val ti = header.indexOfFirst { it in TITLE_COLS }
        val ai = header.indexOfFirst { "artist" in it }
        if (ti >= 0 && ai >= 0) {
            val di = header.indexOfFirst { "duration" in it }
            val tracks = lines.drop(1).mapNotNull { line ->
                val c = csvSplit(line)
                val title = c.getOrNull(ti)?.trim().orEmpty()
                if (title.isEmpty()) return@mapNotNull null
                val dur = c.getOrNull(di)?.trim()?.toDoubleOrNull()?.let { if (it >= 10_000) it / 1000 else it }?.toInt() ?: 0
                ImportTrack(title, c.getOrNull(ai).orEmpty().replace(';', ' ').trim(), dur)
            }
            return Source(t("Playlist impor"), tracks.take(MAX_TRACKS))
        }
        val tracks = lines.map { it.replace(LIST_MARK, "") }.filter { it.isNotBlank() }.map { line ->
            val parts = line.split(DASH, limit = 2)
            if (parts.size == 2) ImportTrack(parts[1].trim(), parts[0].trim(), loose = true) else ImportTrack(line, "", loose = true)
        }
        return Source(t("Playlist impor"), tracks.take(MAX_TRACKS))
    }

    private fun csvSplit(line: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var quoted = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (c == '"') {
                if (quoted && i + 1 < line.length && line[i + 1] == '"') {
                    sb.append('"')
                    i++
                } else {
                    quoted = !quoted
                }
            } else if (c == ',' && !quoted) {
                out += sb.toString()
                sb.clear()
            } else {
                sb.append(c)
            }
            i++
        }
        out += sb.toString()
        return out
    }

    // ------------------------------------------------------------ pencocokan

    private suspend fun match(tr: ImportTrack): SongItem? {
        val q = listOf(tr.artist, tr.title).filter { it.isNotBlank() }.joinToString(" ")
        val hits = try {
            tube.search(q)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return null
        }
        val pool = hits.musicOnly().ifEmpty { hits }.take(10)
        val swapped = if (tr.loose && tr.artist.isNotBlank()) tr.copy(title = tr.artist, artist = tr.title) else null
        return pool
            .map { c -> c to maxOf(score(tr, c), swapped?.let { score(it, c) } ?: 0.0) }
            .filter { it.second >= MIN_SCORE }
            .maxByOrNull { it.second }
            ?.first
    }

    private fun score(tr: ImportTrack, c: SongItem): Double {
        val tt = tokens(tr.title)
        val ct = tokens(c.title)
        if (tt.isEmpty() || ct.isEmpty()) return 0.0
        val title = tt.intersect(ct).size.toDouble() / tt.union(ct).size
        if (title < 0.34) return 0.0
        val src = tokens(tr.artist)
        val hay = tokens(c.artist + " " + c.title)
        val artist = if (src.isEmpty()) 0.5 else src.count { it in hay }.toDouble() / src.size
        var s = 0.6 * title + 0.3 * artist
        if (tr.durationSec > 0 && c.durationSec > 0) {
            val d = abs(tr.durationSec - c.durationSec)
            if (d <= 5) s += 0.1 else if (d > 20) s -= 0.2
        }
        return s
    }

    private fun tokens(s: String): Set<String> {
        val lower = s.lowercase()
        val cleaned = lower.replace(NOISE, " ").replace(NON_WORD, " ").trim()
        val base = cleaned.ifBlank { lower.replace(NON_WORD, " ").trim() }
        return base.split(' ').filter { it.isNotEmpty() }.toSet()
    }

    private companion object {
        const val MAX_TRACKS = 300
        const val MIN_SCORE = 0.45
        const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36"
        val TITLE_COLS = setOf("track name", "title", "song", "song name", "track", "name", "judul")
        val NOISE = Regex("\\(.*?\\)|\\[.*?]|\\b(feat|ft|featuring|remaster(ed)?|official|lyrics?)\\b.*")
        val NON_WORD = Regex("[^\\p{L}\\p{N}]+")
        val LIST_MARK = Regex("^\\s*(\\d+[.)]|[-*\u2022])\\s+")
        val DASH = Regex("\\s[-\u2013\u2014]\\s")
    }
}
