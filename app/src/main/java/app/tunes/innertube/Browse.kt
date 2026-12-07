package app.tunes.innertube

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * Fitur "jelajah" di atas [InnerTube]: pencarian berkelompok, Pilihan cepat, Genre, dan isi
 * artis / album / playlist. Seperti sisanya, parsing dilakukan dengan menelusuri pohon JSON.
 */

private const val GENRE_PAGE = "FEmusic_moods_and_genres"
private const val GENRE_CATEGORY_PAGE = "FEmusic_moods_and_genres_category"
private const val MAX_GENRE_PLAYLISTS = 3
private const val MAX_COLLECTION_SONGS = 100

// ------------------------------------------------------------ helpers

private fun List<JsonObject>.joined() = joinToString("") { it["text"].text.orEmpty() }

private fun JsonObject.flexRuns(i: Int): List<JsonObject> =
    (this["flexColumns"] as? JsonArray)?.getOrNull(i)
        .path("musicResponsiveListItemFlexColumnRenderer", "text", "runs").objects()

private fun JsonObject.listVideoId(): String? =
    path("playlistItemData", "videoId").text
        ?: path(
            "overlay", "musicItemThumbnailOverlayRenderer", "content", "musicPlayButtonRenderer",
            "playNavigationEndpoint", "watchEndpoint", "videoId",
        ).text

private fun thumbOf(thumbs: JsonElement?): String? =
    (thumbs as? JsonArray)?.lastOrNull().path("url").text?.hiRes()

internal fun entityOf(nav: JsonElement?, title: String, subtitle: String?, thumb: String?): CollectionRef? {
    val be = nav.path("browseEndpoint") ?: return null
    val id = be.path("browseId").text ?: return null
    val type = be.path(
        "browseEndpointContextSupportedConfigs", "browseEndpointContextMusicConfig", "pageType",
    ).text
    val kind = when (type) {
        "MUSIC_PAGE_TYPE_ARTIST", "MUSIC_PAGE_TYPE_USER_CHANNEL" -> CollectionKind.ARTIST
        "MUSIC_PAGE_TYPE_ALBUM" -> CollectionKind.ALBUM
        "MUSIC_PAGE_TYPE_PLAYLIST" -> CollectionKind.PLAYLIST
        else -> when {
            id.startsWith("MPREb_") -> CollectionKind.ALBUM
            id.startsWith("UC") -> CollectionKind.ARTIST
            id.startsWith("VL") -> CollectionKind.PLAYLIST
            else -> return null
        }
    }
    return CollectionRef(kind, title, id, be.path("params").text, subtitle?.takeIf { it.isNotBlank() }, thumb)
}

internal suspend fun InnerTube.browse(
    browseId: String,
    params: String? = null,
    headers: Map<String, String> = emptyMap(),
    region: String? = null,
): JsonObject =
    post(Clients.WEB_REMIX, "browse", headers, region) {
        put("browseId", browseId)
        if (params != null) put("params", params)
    }

// ------------------------------------------------------------- search

/** Filter "Songs" milik pencarian YouTube Music: hanya rekaman lagu resmi, tanpa video kompilasi / unggahan pengguna. */
private const val SONGS_FILTER_PARAMS = "EgWKAQIIAWoMEA4QChADEAQQCRAF"

/** Batas durasi lagu untuk daftar rekomendasi: video yang lebih panjang hampir pasti kompilasi / mix. */
private const val MAX_SONG_SECONDS = 12 * 60

private val COMPILATION_TITLE = Regex(
    "top hits|top lagu|playlist|compilation|kompilasi|full album|non-?stop|jedag|terbaik 20|hits 20|" +
        "lagu (santai|viral|pop|galau|trending|terbaru)\\b.*20\\d\\d|\\b20\\d\\d\\b.*(viral|trending|hits)\\b",
    RegexOption.IGNORE_CASE,
)

/** Kolom artis berisi tanggal unggah ("Aug 20, 2024" / "20 Agu 2024"): tanda baris itu video, bukan lagu. */
private val DATE_ARTIST = Regex("^\\p{L}{3,9}\\.? \\d{1,2}, \\d{4}$|^\\d{1,2} \\p{L}{3,9}\\.? \\d{4}$")

/** true kalau [this] kemungkinan besar video kompilasi / mix, bukan satu lagu. */
internal fun SongItem.looksLikeCompilation(): Boolean =
    durationSec > MAX_SONG_SECONDS || DATE_ARTIST.matches(artist.trim()) || COMPILATION_TITLE.containsMatchIn(title)

/** Buang video kompilasi dari daftar rekomendasi (Beranda, Genre, Mood). Bukan untuk halaman Cari / artis / playlist. */
internal fun List<SongItem>.musicOnly(): List<SongItem> = filterNot { it.looksLikeCompilation() }

private fun InnerTube.parseHit(item: JsonObject): SearchHit? {
    val title = item.flexRuns(0).joined()
    if (title.isBlank()) return null
    val thumbs = item.path("thumbnail", "musicThumbnailRenderer", "thumbnail", "thumbnails")
    val sub = item.flexRuns(1)

    val videoId = item.listVideoId()
    if (videoId != null) {
        return buildSong(videoId, title, sub, thumbs)?.let { SearchHit.Track(it) }
    }
    val nav = item["navigationEndpoint"] ?: item.flexRuns(0).firstOrNull().path("navigationEndpoint")
    return entityOf(nav, title, sub.joined(), thumbOf(thumbs))?.let { SearchHit.Entity(it) }
}

private fun InnerTube.cardHit(card: JsonObject): SearchHit? {
    val titleRun = card.path("title", "runs", 0)
    val title = card.path("title", "runs").objects().joined()
    val sub = card.path("subtitle", "runs").objects()
    val thumbs = card.path("thumbnail", "musicThumbnailRenderer", "thumbnail", "thumbnails")
    val videoId = titleRun.path("navigationEndpoint", "watchEndpoint", "videoId").text
    if (videoId != null) return buildSong(videoId, title, sub, thumbs)?.let { SearchHit.Track(it) }
    return entityOf(titleRun.path("navigationEndpoint"), title, sub.joined(), thumbOf(thumbs))
        ?.let { SearchHit.Entity(it) }
}

/** Jumlah saran pencarian yang ditampilkan saat pengguna mengetik. */
const val SEARCH_SUGGESTION_COUNT = 5

/** Saran pencarian YouTube Music untuk [query] (maksimal [SEARCH_SUGGESTION_COUNT]), urutan dari server. */
suspend fun InnerTube.searchSuggestions(query: String): List<String> {
    val root = post(Clients.WEB_REMIX, "music/get_search_suggestions") { put("input", query) }
    return root.findAll("searchSuggestionRenderer")
        .mapNotNull { r ->
            val fromRuns = r.path("suggestion", "runs").objects().joinToString("") { it["text"].text.orEmpty() }
            fromRuns.ifBlank { r.path("navigationEndpoint", "searchEndpoint", "query").text.orEmpty() }
                .trim().takeIf { it.isNotEmpty() }
        }
        .distinctBy { it.lowercase() }
        .take(SEARCH_SUGGESTION_COUNT)
}

/** Hasil filter "Lagu" (rilisan studio) untuk [query]; kosong kalau gagal atau lebih dari 4 detik. Tidak jatuh ke pencarian biasa. */
private suspend fun InnerTube.studioSongs(query: String): List<SongItem> =
    try {
        kotlinx.coroutines.withTimeoutOrNull(4_000L) {
            val root = post(Clients.WEB_REMIX, "search") {
                put("query", query)
                put("params", SONGS_FILTER_PARAMS)
            }
            root.findAll("musicResponsiveListItemRenderer")
                .mapNotNull { (parseHit(it) as? SearchHit.Track)?.song }
                .distinctBy { it.videoId }
        }.orEmpty()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        emptyList()
    }

/** Cari lalu kelompokkan: Teratas, Lainnya (lagu), Artis, Playlist, Album. */
suspend fun InnerTube.searchAll(query: String): SearchResults {
    val root = post(Clients.WEB_REMIX, "search") { put("query", query) }

    fun MutableMap<String, SearchHit>.add(hit: SearchHit?) {
        if (hit != null) putIfAbsent(hit.key, hit)
    }

    // Teratas: kartu "top result" + lagu-lagu di dalam kartunya.
    val top = LinkedHashMap<String, SearchHit>()
    root.findAll("musicCardShelfRenderer").firstOrNull()?.let { card ->
        top.add(cardHit(card))
        card.findAll("musicResponsiveListItemRenderer").forEach { top.add(parseHit(it)) }
    }

    val all = LinkedHashMap<String, SearchHit>()
    root.findAll("musicResponsiveListItemRenderer").forEach { all.add(parseHit(it)) }

    var topList: List<SearchHit> = top.values.take(4)
    // Tanpa kartu: hasil pertama dianggap yang teratas.
    if (topList.isEmpty()) topList = all.values.take(1)
    // Lagu yang sama bisa punya beberapa videoId (versi audio / video). Judul + artis yang sama dianggap satu:
    // yang di Teratas atau yang muncul lebih dulu dipertahankan, sisanya disembunyikan dari "Lainnya".
    // Tanda versi yang tidak mengubah lagunya, mis. "(Official)", "(Official Video)", "[Lyrics]", "(Audio)",
    // dibuang saat membandingkan. Versi lain seperti "Live", "Remix", "Slowed", "Indonesia Version" tetap dianggap berbeda.
    val noiseTag = Regex(
        "\\s*[(\\[](?:official|video|audio|lyrics?|lirik|visuali[sz]er|music video|mv|hd|hq|4k|remastered)[^)\\]]*[)\\]]",
        RegexOption.IGNORE_CASE,
    )
    fun cleanArtist(s: SongItem) =
        s.artist.replace(Regex("\\s*-\\s*topic$", RegexOption.IGNORE_CASE), "").trim().lowercase()
    fun songSig(s: SongItem): String {
        val title = s.title.replace(noiseTag, "").trim().lowercase()
        return "$title|${cleanArtist(s)}"
    }
    // Teratas untuk pencarian judul lagu: hanya 1 lagu, yaitu versi aslinya (judul + artis sama dengan hasil
    // teratas, bukan live / remix / slowed / dll kecuali memang diketik) dengan durasi paling pendek.
    // Kalau teratasnya artis / album / playlist, daftar Teratas tidak diubah.
    // Hasil teratas dari YouTube Music sering berupa video klip (durasi lebih panjang, ada intro), bukan rilisan studio,
    // sehingga lirik tidak sinkron. Ambil juga hasil filter "Lagu" (rilisan studio) dan pilih dari situ lebih dulu.
    val studio: List<SongItem> = if (topList.firstOrNull() is SearchHit.Track) studioSongs(query) else emptyList()
    (topList.firstOrNull() as? SearchHit.Track)?.song?.let { head ->
        val q = query.lowercase()
        val markers = listOf(
            "live", "remix", "slowed", "sped up", "speed up", "nightcore", "acoustic", "instrumental",
            "karaoke", "cover", "reverb", "8d", "radio edit", "version", "mix", "demo", "edit", "piano",
            "unplugged", "mashup", "ver\\.",
        ).filter { it !in q }
        val markerRe = markers.takeIf { it.isNotEmpty() }
            ?.let { Regex("\\b(" + it.joinToString("|") + ")(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE) }
        // "Album Version" / "Single Version" tetap versi asli, jadi tidak dihitung sebagai tanda versi lain.
        val plainVersion = Regex("(album|single) version", RegexOption.IGNORE_CASE)
        fun baseTitle(s: SongItem) = s.title.replace(noiseTag, "").trim().lowercase()
        val pool = (topList.filterIsInstance<SearchHit.Track>() + all.values.filterIsInstance<SearchHit.Track>())
            .map { it.song }
            .distinctBy { it.videoId }
        fun sameSong(it: SongItem) =
            baseTitle(it) == baseTitle(head) && cleanArtist(it) == cleanArtist(head) &&
                (markerRe == null || !markerRe.containsMatchIn(it.title.replace(plainVersion, ""))) &&
                it.durationSec >= 60
        // Rilisan studio dulu (urutan dari YouTube Music); kalau tidak ada, aturan lama: durasi paling pendek.
        val best = studio.firstOrNull { sameSong(it) } ?: pool.filter { sameSong(it) }.minByOrNull { it.durationSec }
        topList = listOf(SearchHit.Track(best ?: head))
    }
    val used = topList.map { it.key }.toSet()
    val seenSongs = HashSet<String>()
    topList.filterIsInstance<SearchHit.Track>().forEach { seenSongs.add(songSig(it.song)) }
    // Lagu rilisan studio (hasil filter "Lagu") ditaruh di depan daftar Lagu, lalu sisanya seperti semula.
    val ordered = LinkedHashMap<String, SearchHit>()
    studio.forEach { ordered.putIfAbsent("s_${it.videoId}", SearchHit.Track(it)) }
    all.forEach { (k, v) -> ordered.putIfAbsent(k, v) }
    val rest = ordered.values.filter { it.key !in used }.filter { hit ->
        hit !is SearchHit.Track || seenSongs.add(songSig(hit.song))
    }

    val entities = rest.filterIsInstance<SearchHit.Entity>().map { it.ref }
    return SearchResults(
        top = topList,
        songs = rest.filterIsInstance<SearchHit.Track>().map { it.song },
        artists = entities.filter { it.kind == CollectionKind.ARTIST },
        playlists = entities.filter { it.kind == CollectionKind.PLAYLIST },
        albums = entities.filter { it.kind == CollectionKind.ALBUM },
    )
}

// --------------------------------------------------------- lagu dari JSON

private fun InnerTube.listItemSong(
    item: JsonObject,
    fallbackThumb: String?,
    fallbackArtist: String,
    strictArtist: Boolean,
): SongItem? {
    val id = item.listVideoId() ?: return null
    val title = item.flexRuns(0).joined()
    val sub = item.flexRuns(1)
    val thumbs = item.path("thumbnail", "musicThumbnailRenderer", "thumbnail", "thumbnails")
    var song = buildSong(id, title, sub, thumbs) ?: return null

    if (strictArtist) {
        // Halaman album: kolom ke-2 sering berisi jumlah putar, jadi hanya terima run bertipe artis.
        val artists = sub.filter { r ->
            val type = r.path(
                "navigationEndpoint", "browseEndpoint", "browseEndpointContextSupportedConfigs",
                "browseEndpointContextMusicConfig", "pageType",
            ).text
            type == "MUSIC_PAGE_TYPE_ARTIST" || type == "MUSIC_PAGE_TYPE_USER_CHANNEL"
        }.joined()
        song = song.copy(artist = artists.ifBlank { fallbackArtist })
    } else if (song.artist.isBlank()) {
        song = song.copy(artist = fallbackArtist)
    }
    if (song.durationSec == 0) {
        val d = item["fixedColumns"]
            .path(0, "musicResponsiveListItemFixedColumnRenderer", "text", "runs", 0, "text").text
            ?.let(::parseDuration)
        if (d != null) song = song.copy(durationSec = d)
    }
    if (song.thumbnail == null) song = song.copy(thumbnail = fallbackThumb)
    return song
}

/** Kartu dua baris (dipakai di halaman genre / beranda) yang menunjuk ke satu lagu. */
private fun InnerTube.twoRowSong(item: JsonObject): SongItem? {
    val id = item.path("navigationEndpoint", "watchEndpoint", "videoId").text ?: return null
    val title = item.path("title", "runs").objects().joined()
    val sub = item.path("subtitle", "runs").objects()
    val thumbs = item.path("thumbnailRenderer", "musicThumbnailRenderer", "thumbnail", "thumbnails")
    return buildSong(id, title, sub, thumbs)
}

internal fun InnerTube.collectSongs(
    root: JsonElement,
    includeTwoRow: Boolean,
    fallbackThumb: String? = null,
    fallbackArtist: String = "",
    strictArtist: Boolean = false,
): List<SongItem> {
    // Halaman playlist: pakai isi daftarnya saja, bukan rak "saran lagu" di bawahnya.
    val scopes = root.findAll("musicPlaylistShelfRenderer").ifEmpty { listOf(root) }
    val rows = scopes.flatMap { it.findAll("musicResponsiveListItemRenderer") }
        .mapNotNull { listItemSong(it, fallbackThumb, fallbackArtist, strictArtist) }
    val tiles = if (includeTwoRow) root.findAll("musicTwoRowItemRenderer").mapNotNull { twoRowSong(it) } else emptyList()
    // Episode podcast (halaman acara podcast) memakai baris multi-kolom, bukan baris lagu biasa.
    val episodes = root.findAll("musicMultiRowListItemRenderer").mapNotNull { episodeSong(it, fallbackThumb, fallbackArtist) }
    return (rows + tiles + episodes).distinctBy { it.videoId }
}

private fun InnerTube.episodeSong(item: JsonObject, fallbackThumb: String?, fallbackArtist: String): SongItem? {
    val id = item.path("onTap", "watchEndpoint", "videoId").text ?: return null
    val title = item.path("title", "runs").objects().joined()
    if (title.isBlank()) return null
    val thumb = thumbOf(item.path("thumbnail", "musicThumbnailRenderer", "thumbnail", "thumbnails")) ?: fallbackThumb
    return SongItem(id, title, fallbackArtist, 0, thumb)
}

// -------------------------------------------------------- Pilihan cepat

/**
 * Lagu untuk "Pilihan cepat". Bila ada [seedVideoId] (lagu yang sering diputar), pakai radio-nya supaya
 * terasa personal; selain itu ambil rak "Quick picks" di beranda YouTube Music, lalu cadangan terakhir
 * lewat pencarian.
 */
suspend fun InnerTube.quickPicks(seedVideoId: String?): List<SongItem> {
    if (seedVideoId != null) {
        try {
            val radio = radio(seedVideoId).filter { it.videoId != seedVideoId }.musicOnly()
            if (radio.size >= 4) return radio
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // lanjut ke sumber berikutnya
        }
    }
    try {
        val root = browse("FEmusic_home", region = homeRegions.firstOrNull())
        val shelves = root.findAll("musicCarouselShelfRenderer")
        fun titleOf(s: JsonObject) = s.path(
            "header", "musicCarouselShelfBasicHeaderRenderer", "title", "runs", 0, "text",
        ).text.orEmpty()

        val shelf = shelves.firstOrNull { titleOf(it).contains("quick pick", ignoreCase = true) }
        val songs = if (shelf != null) {
            collectSongs(shelf, includeTwoRow = true)
        } else {
            shelves.map { collectSongs(it, includeTwoRow = true) }.firstOrNull { it.size >= 4 }.orEmpty()
        }
        val clean = songs.musicOnly()
        if (clean.isNotEmpty()) return clean
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // lanjut ke cadangan
    }
    return searchSongsOnly("popular songs ${app.tunes.data.MusicRegion.name(homeRegions.firstOrNull() ?: gl)}")
}

// ------------------------------------------------------- Sedang trending

/**
 * Lagu yang sedang trending: rak tangga lagu (Trending / Top songs) di halaman "Charts" YouTube Music;
 * bila tidak ada, cadangan lewat pencarian kata kunci trending.
 */
suspend fun InnerTube.trendingSongs(): List<SongItem> {
    // Wilayah selera pengguna (atau negara perangkat) + tangga lagu global, digabung selang-seling.
    val regions = (homeRegions.ifEmpty { listOf(gl) }.take(2) + app.tunes.data.MusicRegion.GLOBAL).distinct()
    val lists = coroutineScope {
        regions.map { r ->
            async {
                try {
                    chartSongs(r)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    emptyList()
                }
            }
        }.awaitAll()
    }
    val merged = ArrayList<SongItem>()
    val seen = HashSet<String>()
    var i = 0
    while (merged.size < MAX_TRENDING && lists.any { i < it.size }) {
        for (l in lists) if (i < l.size && seen.add(l[i].videoId)) merged += l[i]
        i++
    }
    return merged.take(MAX_TRENDING)
}

/** Tangga lagu satu wilayah; bila rak tangga lagu tidak ada, cadangan lewat pencarian kata kunci trending. */
private suspend fun InnerTube.chartSongs(region: String): List<SongItem> {
    try {
        val root = browse("FEmusic_charts", region = region)
        val shelves = root.findAll("musicCarouselShelfRenderer")
        fun titleOf(s: JsonObject) = s.path(
            "header", "musicCarouselShelfBasicHeaderRenderer", "title", "runs", 0, "text",
        ).text.orEmpty()

        // Tangga lagu dulu ("Top songs"); rak bertema video ("Trending" / "Top music videos") sering berisi kompilasi.
        val keys = listOf("top song", "lagu teratas", "trending", "tren")
        val candidates = shelves.filterNot { titleOf(it).contains("video", ignoreCase = true) }
        val shelf = keys.firstNotNullOfOrNull { k -> candidates.firstOrNull { titleOf(it).contains(k, ignoreCase = true) } }
        val songs = (if (shelf != null) {
            collectSongs(shelf, includeTwoRow = true)
        } else {
            candidates.map { collectSongs(it, includeTwoRow = true).musicOnly() }.firstOrNull { it.size >= 4 }.orEmpty()
        }).musicOnly()
        if (songs.size >= 4) return songs.take(MAX_TRENDING)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // lanjut ke cadangan
    }
    val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
    val q = if (region == app.tunes.data.MusicRegion.GLOBAL) "global top hits $year"
    else "trending songs ${app.tunes.data.MusicRegion.name(region)} $year"
    return querySongs(q).take(MAX_TRENDING)
}

private const val MAX_TRENDING = 20

// --------------------------------------------------------------- Genre

/** Cadangan bila daftar genre dari YouTube Music gagal dimuat: dibuka lewat pencarian kata kunci. */
val fallbackGenres: List<CollectionRef> = listOf(
    "Pop", "Rock", "Hip-hop", "Afrobeats", "Indie", "R&B", "Jazz", "K-pop", "Elektronik",
    "Dance", "Reggae", "Metal", "Akustik", "Klasik", "Country", "Latin",
).map { CollectionRef(CollectionKind.QUERY, it, query = "$it music") }

/** Daftar genre dari YouTube Music ("Moods & genres"). Kosong bila tidak ditemukan. */
suspend fun InnerTube.genres(): List<CollectionRef> {
    val root = browse(GENRE_PAGE)
    val grids = root.findAll("gridRenderer")
    fun titleOf(g: JsonObject) = g.path("header", "gridHeaderRenderer", "title", "runs", 0, "text").text.orEmpty()

    // Halaman ini memuat bagian "Moods & moments" dan "Genres"; kita hanya butuh yang kedua.
    val chosen = grids.filter { titleOf(it).contains("genre", ignoreCase = true) }.ifEmpty { grids }
    return chosen.flatMap { g ->
        g["items"].objects().mapNotNull { it["musicNavigationButtonRenderer"] as? JsonObject }
    }.mapNotNull { b ->
        val title = b.path("buttonText", "runs", 0, "text").text ?: return@mapNotNull null
        val be = b.path("clickCommand", "browseEndpoint")
        if (be.path("browseId").text != GENRE_CATEGORY_PAGE) return@mapNotNull null
        CollectionRef(
            kind = CollectionKind.GENRE,
            title = title,
            browseId = GENRE_CATEGORY_PAGE,
            params = be.path("params").text,
            accent = (b.path("solid", "leftStripeColor") as? JsonPrimitive)?.longOrNull,
        )
    }.distinctBy { it.title }
}

private suspend fun InnerTube.genreSongs(ref: CollectionRef): List<SongItem> {
    val root = browse(GENRE_CATEGORY_PAGE, ref.params)
    val direct = collectSongs(root, includeTwoRow = true)

    val playlistIds = root.findAll("musicTwoRowItemRenderer").mapNotNull { r ->
        val be = r.path("navigationEndpoint", "browseEndpoint")
        val id = be.path("browseId").text ?: return@mapNotNull null
        val type = be.path(
            "browseEndpointContextSupportedConfigs", "browseEndpointContextMusicConfig", "pageType",
        ).text
        id.takeIf { type == "MUSIC_PAGE_TYPE_PLAYLIST" || it.startsWith("VL") }
    }.distinct().take(MAX_GENRE_PLAYLISTS)

    val fromPlaylists = coroutineScope {
        playlistIds.map { id ->
            async {
                try {
                    collectSongs(browse(id), includeTwoRow = false)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    emptyList()
                }
            }
        }.awaitAll()
    }

    // Selang-seling antar playlist supaya genre terasa beragam, bukan satu playlist habis dulu.
    val mixed = ArrayList<SongItem>()
    val longest = fromPlaylists.maxOfOrNull { it.size } ?: 0
    for (i in 0 until longest) fromPlaylists.forEach { l -> l.getOrNull(i)?.let(mixed::add) }

    return (direct + mixed).distinctBy { it.videoId }.musicOnly().take(MAX_COLLECTION_SONGS)
}

// ------------------------------------------------------ Genre cepat (mood)

/**
 * Kumpulan genre cepat (chip di bawah sapaan beranda); yang tampil dipilih acak lewat [pickQuickGenres].
 * Tiap genre memakai beberapa kata kunci (dipisah "|") yang condong ke lagu yang sedang trending;
 * hasilnya digabung selang-seling.
 */
val quickGenrePool: List<CollectionRef> = listOf(
    "Feel good" to "feel good songs trending 2026|happy upbeat pop hits|good vibes playlist|id:lagu semangat bahagia trending",
    "Sad" to "sad songs trending 2026|heartbreak sad ballads|crying sad songs playlist|id:lagu galau sedih trending",
    "Romance" to "romantic love songs trending 2026|love songs playlist|id:lagu romantis trending",
    "Nostalgic" to "nostalgic throwback songs|2000s throwback hits|id:lagu nostalgia populer",
    "Focus" to "focus music for studying|lofi study beats|deep focus instrumental|id:lagu fokus belajar santai",
    "Party" to "party songs trending 2026|dance party hits|id:lagu pesta dance trending",
    "Sleep" to "sleep music|calm piano for sleeping|soft relaxing songs to sleep|id:lagu pengantar tidur tenang",
    "Chill" to "chill songs trending 2026|chill vibes playlist|id:lagu santai chill populer",
    "Workout" to "workout gym songs trending|high energy gym playlist|id:lagu semangat olahraga",
    "Road trip" to "road trip songs|driving songs playlist|id:lagu perjalanan asik",
    "Healing" to "healing calm songs|peaceful soothing songs|id:lagu healing menenangkan",
    "Energize" to "energetic upbeat songs trending|pump up songs|id:lagu energik semangat",
    "Late night" to "late night songs|late night drive chill songs|id:lagu malam hari santai",
    "Rainy day" to "rainy day songs|rainy day mellow playlist|id:lagu hujan melow",
    "Morning" to "morning songs upbeat|good morning playlist|id:lagu pagi semangat",
    "Heartbreak" to "heartbreak songs trending|breakup songs playlist|id:lagu patah hati",
    "Acoustic" to "acoustic chill songs|acoustic covers playlist|id:lagu akustik santai",
    "Gaming" to "gaming music playlist|gaming electronic music|id:musik gaming semangat",
).map { (title, q) -> CollectionRef(CollectionKind.MOOD, title, query = q) }

/** Jumlah chip genre cepat yang tampil sekaligus di Beranda. */
const val QUICK_GENRE_COUNT = 8

/**
 * Pilih [QUICK_GENRE_COUNT] chip dari [quickGenrePool] dengan urutan acak. Kalau [previous] diberikan,
 * hasilnya diusahakan berbeda dari itu (isi atau urutan) supaya muat ulang Beranda terasa berganti.
 */
fun pickQuickGenres(previous: List<CollectionRef> = emptyList()): List<CollectionRef> {
    var picked = quickGenrePool.shuffled().take(QUICK_GENRE_COUNT)
    repeat(5) {
        if (picked.map { it.key } != previous.map { it.key }) return picked
        picked = quickGenrePool.shuffled().take(QUICK_GENRE_COUNT)
    }
    return picked
}

private const val MAX_MOOD_PLAYLISTS = 12
private const val MOOD_SOURCE_PLAYLISTS = 3

private val VARIANT_WORDS = Regex("\\b(slowed|reverb|sped up|speed up|nightcore|8d|bass boosted)\\b")
private val TITLE_BRACKETS = Regex("\\(.*?\\)|\\[.*?]")
private val NON_ALNUM = Regex("[^\\p{L}\\p{N}]+")

private fun SongItem.isVariant() = VARIANT_WORDS.containsMatchIn(title.lowercase())

private fun SongItem.primaryArtist() = artist.lowercase().split(',', '&', '\u2022').first().trim()

/** Kunci lagu yang sama: judul tanpa tanda kurung / tag slowed-reverb, plus artis utama. */
private fun SongItem.dedupKey(): String {
    val t = title.lowercase().replace(TITLE_BRACKETS, " ").replace(VARIANT_WORDS, " ").replace(NON_ALNUM, " ").trim()
    return t.ifBlank { title.lowercase() } + "|" + primaryArtist()
}

/**
 * Susun lagu genre cepat dari beberapa daftar berbobot. Lagu yang muncul di banyak daftar dan urutan atas naik
 * (konsensus antar kata kunci / playlist); versi slowed/reverb/sped up digabung ke aslinya dan diturunkan; tiap artis
 * paling banyak 2 lagu di depan, sisanya di belakang supaya tidak didominasi satu artis.
 */
private fun rankMood(lists: List<Pair<List<SongItem>, Double>>): List<SongItem> {
    val score = LinkedHashMap<String, Double>()
    val best = LinkedHashMap<String, SongItem>()
    for ((list, w) in lists) {
        val n = list.size.coerceAtLeast(1)
        list.forEachIndexed { i, s ->
            val k = s.dedupKey()
            score[k] = (score[k] ?: 0.0) + w * (1.0 - 0.8 * i / n)
            val cur = best[k]
            if (cur == null || (cur.isVariant() && !s.isVariant())) best[k] = s
        }
    }
    val sorted = best.entries
        .sortedByDescending { (k, s) -> (score[k] ?: 0.0) - if (s.isVariant()) 0.4 else 0.0 }
        .map { it.value }
    val count = HashMap<String, Int>()
    val front = ArrayList<SongItem>()
    val back = ArrayList<SongItem>()
    for (s in sorted) {
        val c = (count[s.primaryArtist()] ?: 0) + 1
        count[s.primaryArtist()] = c
        if (c <= 2) front += s else back += s
    }
    return front + back
}

/** Batas waktu satu permintaan pencarian mood; yang lambat dilewati supaya halaman tidak menunggu lama. */
private const val MOOD_REQUEST_TIMEOUT_MS = 7_000L

/**
 * Kata kunci mood sesuai bahasa selera pengguna. Wilayah pertama (paling sering didengar) dapat 2 kata kunci,
 * wilayah kedua 1. Indonesia memakai kata kunci berawalan "id:"; wilayah lain: nama bahasa + kata kunci Inggris,
 * mis. "Korean sad songs trending 2026". Mengembalikan pasangan (kata kunci, bobot).
 */
private fun InnerTube.moodQueries(ref: CollectionRef): List<Pair<String, Double>> {
    val all = (ref.query ?: ref.title).split("|").map { it.trim() }.filter { it.isNotEmpty() }
    val local = all.filter { it.startsWith("id:") }.map { it.removePrefix("id:").trim() }
    val english = all.filterNot { it.startsWith("id:") }
    val regions = homeRegions.filter { it != app.tunes.data.MusicRegion.GLOBAL }.ifEmpty { listOf(gl) }.take(2)
    val out = ArrayList<Pair<String, Double>>()
    regions.forEachIndexed { i, r ->
        val w = if (i == 0) 1.0 else 0.7
        val take = if (i == 0) 2 else 1
        val lang = app.tunes.data.MusicRegion.language(r) ?: app.tunes.data.MusicRegion.name(r)
        val qs = when {
            r == "ID" && local.isNotEmpty() -> local.take(take) + if (take == 2 && local.size < 2) listOfNotNull(english.firstOrNull()?.let { "Indonesian $it" }) else emptyList()
            lang == "English" -> english.take(take).map { "English $it" }
            else -> english.take(take).map { "$lang $it" }
        }
        qs.forEach { out += it to w }
    }
    return out.distinctBy { it.first }
}

/** Lagu + playlist untuk satu genre cepat: kata kunci sesuai bahasa selera pengguna, lagu berbahasa lain disaring. */
private suspend fun InnerTube.moodData(ref: CollectionRef): CollectionData {
    val queries = moodQueries(ref)
    val allowed = homeRegions.filter { it != app.tunes.data.MusicRegion.GLOBAL }.ifEmpty { listOf(gl) }
    // Satu pencarian lagu + satu pencarian umum (untuk playlist) per kata kunci, semua paralel dan berbatas waktu.
    class Found(val songs: List<SongItem>, val playlists: List<CollectionRef>, val weight: Double)
    val results = coroutineScope {
        queries.map { (q, w) ->
            async {
                try {
                    val onlySongs = async {
                        kotlinx.coroutines.withTimeoutOrNull(MOOD_REQUEST_TIMEOUT_MS) { searchSongsOnly(q) }.orEmpty()
                    }
                    val playlists = async {
                        kotlinx.coroutines.withTimeoutOrNull(MOOD_REQUEST_TIMEOUT_MS) { searchPlaylistsOnly(q) }.orEmpty()
                    }
                    Found(onlySongs.await(), playlists.await(), w)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
            }
        }.awaitAll().filterNotNull()
    }
    fun <T> interleave(lists: List<List<T>>): List<T> {
        val mixed = ArrayList<T>()
        val longest = lists.maxOfOrNull { it.size } ?: 0
        for (i in 0 until longest) lists.forEach { l -> l.getOrNull(i)?.let(mixed::add) }
        return mixed
    }
    // Playlist berbahasa lain (mis. "Bollywood Romantic" untuk pendengar Indonesia) dibuang.
    val plAll = results.flatMap { it.playlists }.distinctBy { it.key }
        .filterNot { app.tunes.data.MusicRegion.isForeign(it.title, allowed) }
    // Playlist mood paling atas (utamakan yang dibuat YouTube Music) dibuka untuk diambil lagunya: isinya dipilih
    // manusia untuk suasana itu, jadi lebih tepat daripada hasil pencarian kata kunci saja.
    val plRefs = plAll
        .sortedByDescending { it.subtitle?.contains("YouTube Music", ignoreCase = true) == true }
        .take(MOOD_SOURCE_PLAYLISTS)
    val fromPlaylists = coroutineScope {
        plRefs.mapNotNull { it.browseId }.map { id ->
            async {
                try {
                    kotlinx.coroutines.withTimeoutOrNull(MOOD_REQUEST_TIMEOUT_MS + 2_000L) {
                        collectSongs(browse(id), includeTwoRow = false).take(40).musicOnly()
                    }.orEmpty()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    emptyList()
                }
            }
        }.awaitAll()
    }
    val ranked = rankMood(
        results.map { it.songs to it.weight } + fromPlaylists.map { it to 1.3 },
    )
    // Lagu yang jelas berbahasa lain dibuang; lagu sesuai selera pengguna naik ke depan. Kalau hasilnya terlalu
    // sedikit, lagu asing hanya ditaruh paling belakang (bukan dibuang) supaya halaman tidak kosong.
    val (foreign, fine) = ranked.partition { app.tunes.data.MusicRegion.isForeign("${it.title} ${it.artist}", allowed) }
    val (mine, other) = fine.partition { app.tunes.data.MusicRegion.regionOf(it) in allowed }
    val songs = (if (fine.size >= MIN_MOOD_SONGS) mine + other else mine + other + foreign)
    val playlists = interleave(results.map { it.playlists })
        .distinctBy { it.key }
        .filterNot { app.tunes.data.MusicRegion.isForeign(it.title, allowed) }
        .take(MAX_MOOD_PLAYLISTS)
    return CollectionData(songs, playlists = playlists)
}

private const val MIN_MOOD_SONGS = 12

/** Pencarian khusus playlist (satu permintaan, tanpa permintaan tambahan seperti [searchAll]). */
private suspend fun InnerTube.searchPlaylistsOnly(query: String): List<CollectionRef> {
    val root = post(Clients.WEB_REMIX, "search") { put("query", query) }
    return root.findAll("musicResponsiveListItemRenderer")
        .mapNotNull { (parseHit(it) as? SearchHit.Entity)?.ref }
        .filter { it.kind == CollectionKind.PLAYLIST }
        .distinctBy { it.key }
}

// -------------------------------------------------- Artis / Album / Playlist

private suspend fun InnerTube.collectionData(ref: CollectionRef, headers: Map<String, String> = emptyMap()): CollectionData {
    val id = ref.browseId ?: return CollectionData(emptyList())
    val root = browse(id, headers = headers)
    val header = root.findAll("musicResponsiveHeaderRenderer").firstOrNull()
        ?: root.findAll("musicDetailHeaderRenderer").firstOrNull()
        ?: root.findAll("musicImmersiveHeaderRenderer").firstOrNull()
    val headerThumb = header?.let {
        thumbOf(
            it.path("thumbnail", "musicThumbnailRenderer", "thumbnail", "thumbnails")
                ?: it.path("thumbnail", "croppedSquareThumbnailRenderer", "thumbnail", "thumbnails"),
        )
    } ?: ref.thumbnail

    val result = when (ref.kind) {
        CollectionKind.ARTIST -> {
            var songs = collectSongs(root, includeTwoRow = false, fallbackArtist = ref.title)
            // Rak lagu di halaman artis hanya memuat sebagian; tombol "lainnya" menuju daftar lengkap.
            val moreId = root.findAll("musicShelfRenderer").firstNotNullOfOrNull {
                it.path("bottomEndpoint", "browseEndpoint", "browseId").text
                    ?: it.path("title", "runs", 0, "navigationEndpoint", "browseEndpoint", "browseId").text
            }
            if (moreId != null && moreId != id) {
                try {
                    val full = collectSongs(browse(moreId, headers = headers), includeTwoRow = false, fallbackArtist = ref.title)
                    if (full.size > songs.size) songs = full
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // tetap pakai daftar singkat
                }
            }
            songs
        }

        CollectionKind.ALBUM -> {
            val artist = header.path("straplineTextOne", "runs").objects().joined()
                .ifBlank { ref.subtitle?.split(" • ")?.getOrNull(1).orEmpty() }
            collectSongs(root, includeTwoRow = false, fallbackThumb = headerThumb, fallbackArtist = artist, strictArtist = true)
        }

        else -> collectSongs(
            root, includeTwoRow = false, fallbackThumb = headerThumb,
            // Acara podcast: nama acara jadi "artis" tiap episode.
            fallbackArtist = if (id.startsWith("MPSPP")) ref.title else "",
        )
    }
    return CollectionData(result, collectionInfo(header, headerThumb))
}

/** Deskripsi, pemilik (mis. "YouTube Music"), dan gambar besar dari header halaman koleksi. */
private fun collectionInfo(header: JsonObject?, headerThumb: String?): CollectionInfo {
    if (header == null) return CollectionInfo(thumbnail = headerThumb?.hiRes(1080))
    val description = header.path("description", "musicDescriptionShelfRenderer", "description", "runs").objects().joined()
        .ifBlank { header.path("description", "runs").objects().joined() }
        .trim().takeIf { it.isNotBlank() }
    val owner = header.path("straplineTextOne", "runs").objects().joined().trim().ifBlank {
        // Header lama: subtitle "Playlist • YouTube Music • 2024" -> ambil bagian ke-2.
        val parts = header.path("subtitle", "runs").objects()
            .map { it["text"].text.orEmpty().trim() }
            .filter { it.isNotBlank() && it != "•" }
        if (parts.size >= 3) parts[1] else ""
    }.takeIf { it.isNotBlank() }
    return CollectionInfo(description, owner, headerThumb?.hiRes(1080))
}

/** Muat daftar lagu + info header untuk [ref] (genre, artis, album, playlist, atau kata kunci). */
suspend fun InnerTube.loadCollection(ref: CollectionRef, cookie: String? = null): CollectionData {
    // Playlist pribadi (mis. dari tab Akun / "Mix untukmu") hanya bisa dibuka atas nama akun pemiliknya.
    // Tanpa login, YouTube Music mengembalikan halaman kosong dan dulu jatuh ke hasil pencarian judulnya (isi salah).
    val headers = if (ref.kind == CollectionKind.PLAYLIST) cookie?.let(::authHeaders).orEmpty() else emptyMap()
    val data = when (ref.kind) {
        CollectionKind.QUERY -> CollectionData(querySongs(ref.query ?: ref.title))
        CollectionKind.GENRE -> CollectionData(genreSongs(ref))
        CollectionKind.MOOD -> moodData(ref)
        // Artis dari statistik (mis. "Andalanmu") hanya punya nama: cari halaman artis aslinya dulu.
        // Kalau tidak ketemu yang namanya sama persis, cadangannya lagu-lagu hasil pencarian nama itu.
        CollectionKind.ARTIST -> if (ref.browseId != null) {
            collectionData(ref)
        } else {
            resolveArtist(ref.title)
                ?.let { collectionData(it.copy(title = ref.title, thumbnail = it.thumbnail ?: ref.thumbnail)) }
                ?: CollectionData(querySongs(ref.title))
        }
        else -> collectionData(ref, headers)
    }
    // Halaman kosong (mis. genre tanpa lagu langsung): cadangan lewat pencarian judulnya.
    // Playlist akun yang dibuka dengan login tidak boleh diganti hasil pencarian: kosong ya kosong.
    val noSearchFallback = ref.kind == CollectionKind.QUERY || ref.kind == CollectionKind.MOOD || headers.isNotEmpty()
    val songs = data.songs.ifEmpty { if (noSearchFallback) data.songs else querySongs(ref.title) }
        .take(MAX_COLLECTION_SONGS)
    return data.copy(songs = songs)
}

/** Cari halaman artis YouTube Music untuk [name]; hanya yang namanya sama persis (tanpa beda huruf besar/kecil). */
/** Pencarian khusus lagu (filter Songs). Bila server menolak filter / hasilnya kosong, pakai pencarian biasa lalu disaring. */
private suspend fun InnerTube.searchSongsOnly(query: String): List<SongItem> {
    try {
        val root = post(Clients.WEB_REMIX, "search") {
            put("query", query)
            put("params", SONGS_FILTER_PARAMS)
        }
        val songs = root.findAll("musicResponsiveListItemRenderer")
            .mapNotNull { (parseHit(it) as? SearchHit.Track)?.song }
            .distinctBy { it.videoId }
        if (songs.isNotEmpty()) return songs.musicOnly()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // jatuh ke pencarian biasa
    }
    val r = searchAll(query)
    return (r.top.filterIsInstance<SearchHit.Track>().map { it.song } + r.songs).distinctBy { it.videoId }.musicOnly()
}

private suspend fun InnerTube.resolveArtist(name: String): CollectionRef? {
    val q = name.trim()
    val r = searchAll(q)
    val fromTop = r.top.filterIsInstance<SearchHit.Entity>().map { it.ref }
    return (fromTop + r.artists)
        .filter { it.kind == CollectionKind.ARTIST }
        .firstOrNull { it.title.trim().equals(q, ignoreCase = true) }
}

/** Foto profil artis di YouTube Music untuk [name] (hanya yang namanya sama persis), atau null kalau tidak ketemu. */
suspend fun InnerTube.artistRef(name: String): CollectionRef? = resolveArtist(name)

suspend fun InnerTube.artistPhoto(name: String): String? =
    resolveArtist(name)?.thumbnail?.takeIf { it.isNotBlank() }?.hiRes(400)

/** Batas artis mirip per bagian "Mirip dengan", dan batas bawah supaya bagiannya layak tampil. */
private const val MAX_SIMILAR_ARTISTS = 12
private const val MIN_SIMILAR_ARTISTS = 3

/**
 * Artis yang mirip dengan [name] (rak "Fans might also like" di halaman artis YouTube Music), untuk bagian
 * "Mirip dengan" di Beranda. Null bila halaman artisnya tidak ketemu atau artis miripnya terlalu sedikit.
 */
suspend fun InnerTube.similarArtists(name: String, fallbackThumb: String? = null): SimilarArtists? {
    val artist = resolveArtist(name) ?: return null
    val id = artist.browseId ?: return null
    val root = browse(id)
    // Rak album / single / playlist juga berisi kartu dua baris, tapi bukan bertipe artis, jadi tersaring di bawah.
    val similar = root.findAll("musicTwoRowItemRenderer").mapNotNull { r ->
        val title = r.path("title", "runs").objects().joined().trim()
        if (title.isBlank()) return@mapNotNull null
        val ref = entityOf(
            r["navigationEndpoint"],
            title,
            r.path("subtitle", "runs").objects().joined(),
            thumbOf(r.path("thumbnailRenderer", "musicThumbnailRenderer", "thumbnail", "thumbnails")),
        ) ?: return@mapNotNull null
        ref.takeIf {
            it.kind == CollectionKind.ARTIST && it.browseId != id && !it.title.trim().equals(name.trim(), ignoreCase = true)
        }
    }.distinctBy { it.browseId }.take(MAX_SIMILAR_ARTISTS)
    if (similar.size < MIN_SIMILAR_ARTISTS) return null
    return SimilarArtists(name, artist.thumbnail ?: fallbackThumb, artist, similar)
}

/** Batas rilisan per artis di "Rilis baru", supaya satu artis yang produktif tidak memenuhi seluruh baris. */
private const val MAX_NEW_RELEASES_PER_ARTIST = 3
private val RELEASE_YEAR = Regex("\\b(?:19|20)\\d{2}\\b")
private val RELEASE_EP = Regex("\\bEP\\b", RegexOption.IGNORE_CASE)
private val RELEASE_SINGLE = Regex("\\bSingle\\b", RegexOption.IGNORE_CASE)

/**
 * Album / single / EP [name] yang dirilis antara tahun [minYear] dan [maxYear], dari rak "Albums" dan
 * "Singles & EPs" di halaman artisnya, terbaru di depan. YouTube Music hanya memberi tahun rilis di kartu itu,
 * jadi kartu tanpa tahun dilewati. Kosong bila halaman artisnya tidak ketemu atau tidak ada rilisan baru.
 */
suspend fun InnerTube.newReleases(name: String, minYear: Int, maxYear: Int): List<NewRelease> {
    val artist = resolveArtist(name) ?: return emptyList()
    val id = artist.browseId ?: return emptyList()
    val root = browse(id)
    // Kartu dua baris juga dipakai rak video, "Featured on", dan "Fans might also like"; hanya yang bertipe album yang lolos.
    return root.findAll("musicTwoRowItemRenderer").mapNotNull { r ->
        val title = r.path("title", "runs").objects().joined().trim()
        if (title.isBlank()) return@mapNotNull null
        val sub = r.path("subtitle", "runs").objects().joined()
        val ref = entityOf(
            r["navigationEndpoint"],
            title,
            sub,
            thumbOf(r.path("thumbnailRenderer", "musicThumbnailRenderer", "thumbnail", "thumbnails")),
        ) ?: return@mapNotNull null
        if (ref.kind != CollectionKind.ALBUM) return@mapNotNull null
        val year = RELEASE_YEAR.findAll(sub).lastOrNull()?.value?.toIntOrNull() ?: return@mapNotNull null
        if (year < minYear || year > maxYear) return@mapNotNull null
        val type = when {
            RELEASE_EP.containsMatchIn(sub) -> "EP"
            RELEASE_SINGLE.containsMatchIn(sub) -> "Single"
            else -> "Album"
        }
        // Subtitle dibuat seperti hasil pencarian album ("Jenis • Artis • Tahun") supaya halaman album tahu nama artisnya.
        NewRelease(ref.copy(subtitle = "$type • $name • $year"), name, year, type)
    }.distinctBy { it.ref.browseId }
        .sortedByDescending { it.year }
        .take(MAX_NEW_RELEASES_PER_ARTIST)
}

private suspend fun InnerTube.querySongs(q: String): List<SongItem> = searchSongsOnly(q)

/**
 * Judul + lagu satu playlist YouTube Music / YouTube untuk fitur impor playlist. Memakai cookie akun kalau ada
 * (supaya playlist pribadi pengguna sendiri bisa dibuka). Hanya halaman pertama (sekitar 100 lagu).
 */
suspend fun InnerTube.importPlaylistData(playlistId: String, cookie: String?): Pair<String, List<SongItem>> {
    val id = playlistId.removePrefix("VL")
    val headers = cookie?.let(::authHeaders).orEmpty()
    val root = browse("VL$id", headers = headers)
    val header = root.findAll("musicResponsiveHeaderRenderer").firstOrNull()
        ?: root.findAll("musicDetailHeaderRenderer").firstOrNull()
    val title = header.path("title", "runs").objects().joined().trim()
    val thumb = header?.let {
        thumbOf(it.path("thumbnail", "musicThumbnailRenderer", "thumbnail", "thumbnails"))
    }
    val songs = collectSongs(root, includeTwoRow = false, fallbackThumb = thumb, fallbackArtist = "")
        .distinctBy { it.videoId }
    return title to songs
}
