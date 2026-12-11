package app.tunes.innertube

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject


import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import app.tunes.i18n.t

/**
 * Klien InnerTube minimal: search, radio (antrian "next"), dan resolve URL audio.
 * Tidak ada parsing berbasis kelas data; semua lewat pencarian di pohon JSON supaya tahan
 * terhadap perubahan struktur kecil di sisi YouTube.
 */
class InnerTube(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build(),
    private val hl: String = "en",
    gl0: String = "ID",
) {
    /** Negara untuk permintaan (diisi dari negara perangkat saat aplikasi mulai). */
    @Volatile var gl: String = gl0

    /** Wilayah musik Beranda (urut dari yang paling dominan); kosong = pakai [gl]. Diisi dari riwayat putar. */
    @Volatile var homeRegions: List<String> = emptyList()

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonType = "application/json".toMediaType()

    @Volatile
    private var visitorData: String? = null

    // ---------------------------------------------------------------- HTTP

    internal suspend fun post(
        client: ClientConfig,
        endpoint: String,
        extraHeaders: Map<String, String> = emptyMap(),
        region: String? = null,
        body: JsonObjectBuilder.() -> Unit,
    ): JsonObject = withContext(Dispatchers.IO) {
        val vd = visitorData
        val payload = buildJsonObject {
            put("context", buildJsonObject {
                put("client", buildJsonObject {
                    put("clientName", client.name)
                    put("clientVersion", client.version)
                    put("hl", hl)
                    put("gl", region ?: gl)
                    if (vd != null) put("visitorData", vd)
                    client.extra.forEach { (k, v) -> put(k, v) }
                })
                client.embedUrl?.let { u -> put("thirdParty", buildJsonObject { put("embedUrl", u) }) }
            })
            body()
        }

        val request = Request.Builder()
            .url("https://${client.host}/youtubei/v1/$endpoint?prettyPrint=false")
            .header("User-Agent", client.userAgent)
            .header("X-YouTube-Client-Name", client.id.toString())
            .header("X-YouTube-Client-Version", client.version)
            .apply {
                if (client.host.endsWith("youtube.com")) {
                    header("Origin", "https://${client.host}")
                    header("Referer", "https://${client.host}/")
                }
            }
            .apply { if (vd != null) header("X-Goog-Visitor-Id", vd) }
            .apply { extraHeaders.forEach { (k, v) -> header(k, v) } }
            .post(payload.toString().toRequestBody(jsonType))
            .build()

        http.newCall(request).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw InnerTubeException(t("HTTP %d dari %s (%s)", resp.code, endpoint, client.name))
            }
            val root = json.parseToJsonElement(text).jsonObject
            if (visitorData == null) {
                visitorData = root["responseContext"].path("visitorData").text
            }
            root
        }
    }

    /** GET sederhana, mengembalikan isi respons sebagai teks (kosong kalau gagal). */
    internal suspend fun getText(url: String, headers: Map<String, String>, userAgent: String): String =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .apply { headers.forEach { (k, v) -> header(k, v) } }
                .build()
            http.newCall(req).execute().use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
        }

    /** GET sederhana, mengembalikan kode HTTP-nya (dipakai untuk mencatat riwayat putar ke akun). */
    internal suspend fun getStatus(url: String, headers: Map<String, String>, userAgent: String): Int =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .apply { headers.forEach { (k, v) -> header(k, v) } }
                .build()
            http.newCall(req).execute().use { it.code }
        }

    // -------------------------------------------------------------- Search

    suspend fun search(query: String): List<SongItem> = searchTyped(query).map { it.first }

    /** Seperti [search], tiap hasil disertai penanda: true kalau itu klip video (bukan trek audio album). */
    suspend fun searchTyped(query: String): List<Pair<SongItem, Boolean>> {
        val root = post(Clients.WEB_REMIX, "search") { put("query", query) }
        fun isVideo(endpoint: JsonElement?) = endpoint.path(
            "watchEndpointMusicSupportedConfigs", "watchEndpointMusicConfig", "musicVideoType",
        ).text.let { it != null && it != "MUSIC_VIDEO_TYPE_ATV" }

        // Kartu "top result" (kalau ada) ditaruh paling atas.
        val top = root.findAll("musicCardShelfRenderer").mapNotNull { card ->
            val id = card.path("title", "runs", 0, "navigationEndpoint", "watchEndpoint", "videoId").text
                ?: return@mapNotNull null
            val title = card.path("title", "runs").objects().joinToString("") { it["text"].text.orEmpty() }
            val song = buildSong(id, title, card.path("subtitle", "runs").objects(), card.path("thumbnail", "musicThumbnailRenderer", "thumbnail", "thumbnails"))
            song?.let { it to isVideo(card.path("title", "runs", 0, "navigationEndpoint", "watchEndpoint")) }
        }

        val items = root.findAll("musicResponsiveListItemRenderer").mapNotNull { item ->
            val id = item.path("playlistItemData", "videoId").text
                ?: item.path(
                    "overlay", "musicItemThumbnailOverlayRenderer", "content", "musicPlayButtonRenderer",
                    "playNavigationEndpoint", "watchEndpoint", "videoId",
                ).text
                ?: return@mapNotNull null
            val cols = item["flexColumns"] as? JsonArray ?: return@mapNotNull null
            fun runs(i: Int) = cols.getOrNull(i)
                .path("musicResponsiveListItemFlexColumnRenderer", "text", "runs").objects()
            val title = runs(0).joinToString("") { it["text"].text.orEmpty() }
            val song = buildSong(id, title, runs(1), item.path("thumbnail", "musicThumbnailRenderer", "thumbnail", "thumbnails"))
            song?.let {
                it to isVideo(item.path("overlay", "musicItemThumbnailOverlayRenderer", "content", "musicPlayButtonRenderer", "playNavigationEndpoint", "watchEndpoint"))
            }
        }

        return (top + items).distinctBy { it.first.videoId }
    }

    internal fun buildSong(
        videoId: String,
        title: String,
        subRuns: List<JsonObject>,
        thumbs: JsonElement?,
    ): SongItem? {
        if (title.isBlank()) return null
        val parts = subRuns.filter { it["text"].text != " • " }
        val texts = parts.map { it["text"].text.orEmpty() }

        val duration = texts.lastOrNull()?.let(::parseDuration) ?: 0

        val artistRuns = parts.filter { r ->
            val type = r.path(
                "navigationEndpoint", "browseEndpoint", "browseEndpointContextSupportedConfigs",
                "browseEndpointContextMusicConfig", "pageType",
            ).text
            type == "MUSIC_PAGE_TYPE_ARTIST" || type == "MUSIC_PAGE_TYPE_USER_CHANNEL"
        }
        val artist = if (artistRuns.isNotEmpty()) {
            artistRuns.joinToString(", ") { it["text"].text.orEmpty() }
        } else {
            // Tanpa label tipe di depan ("Song"/"Video"), ambil teks pertama yang bukan durasi.
            texts.drop(1).firstOrNull { parseDuration(it) == null }.orEmpty()
        }

        val thumb = (thumbs as? JsonArray)?.lastOrNull().path("url").text?.hiRes()
        return SongItem(videoId, title, artist, duration, thumb)
    }

    // --------------------------------------------------------------- Radio

    /** Antrian "radio" ala YouTube Music berdasarkan satu lagu (dipakai untuk autoplay). */
    suspend fun radio(videoId: String): List<SongItem> {
        val root = post(Clients.WEB_REMIX, "next") {
            put("videoId", videoId)
            put("playlistId", "RDAMVM$videoId")
            put("isAudioOnly", true)
        }
        return panelSongs(root)
    }

    /** Isi satu Mix / radio YouTube Music asli (mis. Supermix) lewat id playlist-nya; [extraHeaders] = login akun. */
    suspend fun playlistQueue(playlistId: String, extraHeaders: Map<String, String> = emptyMap()): List<SongItem> {
        val root = post(Clients.WEB_REMIX, "next", extraHeaders) {
            put("playlistId", playlistId)
            put("isAudioOnly", true)
        }
        return panelSongs(root)
    }

    private fun panelSongs(root: JsonObject): List<SongItem> =
        root.findAll("playlistPanelVideoRenderer").mapNotNull { r ->
            val id = r["videoId"].text ?: return@mapNotNull null
            val title = r.path("title", "runs").objects().joinToString("") { it["text"].text.orEmpty() }
            if (title.isBlank()) return@mapNotNull null
            val artist = r.path("longBylineText", "runs").objects().firstOrNull()?.get("text").text.orEmpty()
            val duration = r.path("lengthText", "runs", 0, "text").text?.let(::parseDuration) ?: 0
            val thumb = (r.path("thumbnail", "thumbnails") as? JsonArray)?.lastOrNull().path("url").text?.hiRes()
            SongItem(id, title, artist, duration, thumb)
        }.distinctBy { it.videoId }

    // -------------------------------------------------------------- Stream

    /**
     * Ambil URL audio langsung. Mencoba [Clients.PLAYER_CHAIN] berurutan.
     *
     * Sejak 2026 YouTube meminta PO Token untuk format adaptif (audio-only) di client ANDROID_VR;
     * URL-nya tetap keluar tapi googlevideo menjawab 403 (ERROR_CODE_IO_BAD_HTTP_STATUS). Hanya
     * format progresif (mis. itag 18: mp4 360p + AAC) yang masih lolos tanpa token. Jadi tiap kandidat
     * URL dites dulu dengan request kecil, dan kalau ditolak dipakai kandidat berikutnya.
     */
    suspend fun resolveStream(videoId: String, quality: StreamTier = StreamTier.Best, video: Boolean = false): AudioStream {
        // Kumpulkan hasil tiap client supaya pesan error menunjukkan semuanya, bukan hanya yang terakhir.
        val report = ArrayList<String>()
        var lastError: Throwable? = null
        var noVideo = false // ada client yang menjawab OK tapi tanpa format video
        var hard = false    // ada kegagalan jaringan / URL ditolak (bukan sekadar tidak ada video)
        var sawVideo = false // ada client yang memang menyebut format video (progresif atau adaptif)
        for (client in if (video) Clients.VIDEO_CHAIN else Clients.PLAYER_CHAIN) {
            try {
                val root = post(client, "player") {
                    put("videoId", videoId)
                    put("contentCheckOk", true)
                    put("racyCheckOk", true)
                }
                val status = root.path("playabilityStatus", "status").text
                if (status != "OK") {
                    val reason = root.path("playabilityStatus", "reason").text.orEmpty()
                    report += "${client.name}: $status ${reason.take(40)}".trim()
                    continue
                }
                val candidates = audioCandidates(root, client, quality, video)
                if (video && hasAnyVideo(root)) sawVideo = true
                if (candidates.isEmpty()) {
                    if (video) noVideo = true
                    report += "${client.name}: " + if (video && hasAnyVideo(root)) "video ada tapi tidak ada URL yang cocok" else "tanpa URL"
                    continue
                }
                for (c in candidates) {
                    val code = probe(c)
                    if (code in 200..299) return c
                    hard = true
                    report += "${client.name}/${c.itag}: HTTP $code"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                hard = true
                report += "${client.name}: ${e.message?.take(50)}"
            }
        }
        // Tidak punya video hanya kalau tak satu pun client menyebut format video. Kalau ada format video
        // tapi tak ada yang progresif, itu kegagalan biasa (bisa dicoba lagi), bukan "tidak punya video".
        if (video) android.util.Log.w("InnerTube", "video $videoId gagal: " + report.joinToString("; "))
        if (video && noVideo && !sawVideo && !hard) throw NoVideoException(t("Lagu ini tidak punya video"))
        throw InnerTubeException(t("Semua client ditolak -> %s", report.joinToString("; ")), lastError)
    }

    /**
     * Id versi video dari lagu [videoId]. Banyak lagu di YouTube Music adalah "trek audio" (sampul diam) dan video
     * klipnya punya id lain; YouTube Music sendiri menyimpannya sebagai `counterpart` di respons `next`. Kalau tidak
     * ada, dan [hint] diberikan, cari klip resminya lewat pencarian (hanya hasil bertipe video musik yang judul
     * dan durasinya cocok). Mengembalikan null kalau memang tidak ada. Error jaringan dilempar ke pemanggil.
     */
    suspend fun videoCounterpart(videoId: String, hint: VideoHint? = null): String? {
        val root = post(Clients.WEB_REMIX, "next") {
            put("videoId", videoId)
            put("playlistId", "RDAMVM$videoId")
            put("isAudioOnly", true)
        }
        val alt = root.findAll("playlistPanelVideoWrapperRenderer").firstOrNull()
            ?.path("counterpart", 0, "counterpartRenderer", "playlistPanelVideoRenderer", "videoId").text
        if (!alt.isNullOrBlank() && alt != videoId) return alt
        if (hint == null || hint.title.isBlank()) return null
        return searchVideoVersion(videoId, hint)
    }

    private fun normTitle(s: String): String =
        s.lowercase().replace(Regex("\\(.*?\\)|\\[.*?\\]"), " ").filter { it.isLetterOrDigit() }

    private suspend fun searchVideoVersion(videoId: String, hint: VideoHint): String? {
        val root = post(Clients.WEB_REMIX, "search") { put("query", "${hint.title} ${hint.artist}".trim()) }
        val want = normTitle(hint.title)
        if (want.isEmpty()) return null
        val wantArtist = hint.artist.lowercase().split(',', '&').first().trim()
        var ugc: String? = null
        for (item in root.findAll("musicResponsiveListItemRenderer")) {
            val id = item.path("playlistItemData", "videoId").text ?: continue
            if (id == videoId) continue
            val type = item.path(
                "overlay", "musicItemThumbnailOverlayRenderer", "content", "musicPlayButtonRenderer",
                "playNavigationEndpoint", "watchEndpoint", "watchEndpointMusicSupportedConfigs",
                "watchEndpointMusicConfig", "musicVideoType",
            ).text
            if (type != "MUSIC_VIDEO_TYPE_OMV" && type != "MUSIC_VIDEO_TYPE_UGC") continue
            val cols = item["flexColumns"] as? JsonArray ?: continue
            fun runs(i: Int) = cols.getOrNull(i).path("musicResponsiveListItemFlexColumnRenderer", "text", "runs").objects()
            val title = normTitle(runs(0).joinToString("") { it["text"].text.orEmpty() })
            if (title.isEmpty() || !(title.contains(want) || want.contains(title))) continue
            val subtitle = runs(1).joinToString("") { it["text"].text.orEmpty() }
            val dur = subtitle.split(" • ").lastOrNull()?.let(::parseDuration) ?: 0
            if (hint.durationSec > 0 && dur > 0 && kotlin.math.abs(dur - hint.durationSec) > 8) continue
            if (type == "MUSIC_VIDEO_TYPE_OMV") return id
            // Video unggahan pengguna: hanya kalau nama artisnya ada di keterangan.
            if (ugc == null && wantArtist.isNotEmpty() && subtitle.lowercase().contains(wantArtist)) ugc = id
        }
        return ugc
    }

    /** Ada format bergambar (progresif atau adaptif) di respons player, walau URL-nya belum bisa dipakai. */
    private fun hasAnyVideo(root: JsonObject): Boolean {
        val sd = root["streamingData"] as? JsonObject ?: return false
        return (sd["formats"].objects() + sd["adaptiveFormats"].objects())
            .any { it["mimeType"].text?.startsWith("video/") == true }
    }

    /** Request 2 byte pertama untuk memastikan URL benar-benar bisa diputar (bukan 403). */
    private suspend fun probe(stream: AudioStream): Int = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url(withRangeParam(stream.url, 0))
                .header("User-Agent", stream.userAgent)
                .build()
            // Hanya header yang dibaca; body tidak diunduh (use{} menutup koneksi).
            http.newCall(req).execute().use { it.code }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            -1
        }
    }

    /** Urutan: audio-only dengan bitrate tertinggi dulu (atau terendah dulu untuk kualitas Rendah), lalu format progresif (audio+video) sebagai cadangan. */
    private fun audioCandidates(root: JsonObject, client: ClientConfig, quality: StreamTier, video: Boolean = false): List<AudioStream> {
        val sd = root["streamingData"] as? JsonObject ?: return emptyList()
        val ttlSec = sd["expiresInSeconds"].text?.toLongOrNull() ?: 21_000L
        val expiresAt = System.currentTimeMillis() + (ttlSec - 120).coerceAtLeast(60) * 1000

        // Panjang file dari JSON dititipkan sebagai fragment (#clen=) bila URL tidak memuat clen sendiri.
        fun urlOf(f: JsonObject): String {
            val u = f["url"].text!!
            val len = f["contentLength"].text?.toLongOrNull()
            return if (len != null && !u.contains("clen=")) "$u#clen=$len" else u
        }

        // Kekerasan lagu (untuk Normalisasi volume): per format kalau ada, kalau tidak dari config pemutar.
        val configDb = root.path("playerConfig", "audioConfig", "loudnessDb").text?.toFloatOrNull()

        fun toStream(f: JsonObject) = AudioStream(
            url = urlOf(f),
            mimeType = f["mimeType"].text.orEmpty(),
            bitrate = f["bitrate"].int ?: 0,
            userAgent = client.userAgent,
            expiresAtMs = expiresAt,
            clientName = client.name,
            itag = f["itag"].int ?: 0,
            loudnessDb = f["loudnessDb"].text?.toFloatOrNull() ?: configDb,
            tier = quality,
        )

        val adaptive = sd["adaptiveFormats"].objects()
            .filter { it["mimeType"].text?.startsWith("audio/") == true && it["url"].text != null }
            // Best = bitrate terbesar dulu; Low = terkecil dulu; Standard = paling dekat ~128 kbps
            // (yang sama dekat: bitrate lebih tinggi didahulukan).
            .let { l ->
                when (quality) {
                    StreamTier.Low -> l.sortedBy { it["bitrate"].int ?: 0 }
                    StreamTier.Best -> l.sortedByDescending { it["bitrate"].int ?: 0 }
                    StreamTier.Standard -> l.sortedWith(
                        compareBy<JsonObject> { Math.abs((it["bitrate"].int ?: 0) - STANDARD_BITRATE) }
                            .thenByDescending { it["bitrate"].int ?: 0 },
                    )
                }
            }
            .map(::toStream)

        // Progresif: ada audio + video dalam satu file. Pilih bitrate terendah (hemat data).
        val progressive = sd["formats"].objects()
            .filter { it["url"].text != null }
            .sortedBy { it["bitrate"].int ?: 0 }
            .map(::toStream)

        // Mode video: suaranya tidak dipakai, jadi video-only (adaptif) juga bisa. Urutan: progresif dulu,
        // lalu adaptif MP4/H.264 sampai 720p (paling tajam dulu).
        if (video) {
            val muxed = sd["formats"].objects()
                .filter { it["url"].text != null && it["mimeType"].text?.startsWith("video/") == true }
                .sortedByDescending { it["bitrate"].int ?: 0 }
                .take(2)
            val videoOnly = sd["adaptiveFormats"].objects()
                .filter {
                    val mime = it["mimeType"].text.orEmpty()
                    it["url"].text != null && mime.startsWith("video/mp4") && mime.contains("avc1") &&
                        (it["height"].int ?: 0) in 1..720
                }
                .sortedByDescending { it["height"].int ?: 0 }
                .take(2)
            return (muxed + videoOnly).map(::toStream)
        }

        // Probe hanya audio terbaik (kalau 403, yang lain di grup yang sama hampir pasti ikut 403).
        return adaptive.take(2) + progressive
    }

    private companion object {
        const val STANDARD_BITRATE = 128_000
    }
}
