package app.tunes.ai

import app.tunes.i18n.userMessage
import app.tunes.data.PlaylistRepository
import app.tunes.data.YtSync
import app.tunes.innertube.CollectionKind
import app.tunes.innertube.CollectionRef
import app.tunes.innertube.InnerTube
import app.tunes.innertube.SearchHit
import app.tunes.innertube.SongItem
import app.tunes.innertube.isAuthError
import app.tunes.innertube.loadCollection
import app.tunes.innertube.searchAll
import app.tunes.innertube.trendingSongs
import app.tunes.lyrics.LyricsRepository
import app.tunes.lyrics.LyricsSource
import app.tunes.lyrics.LyricsState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

/**
 * Alat (function calling) yang dipanggil Olyuno AI sendiri: cari lagu, cari lagu dari potongan lirik, cek / ambil lirik,
 * cari artis, album, playlist, dan isi sebuah koleksi, serta membuat playlist di Olyuno dan (atas permintaan pengguna,
 * kalau sudah login) mengirimnya ke akun YouTube Music. Hasilnya data nyata dari YouTube Music dan layanan lirik
 * (LRCLIB, Better Lyrics, BiniLyrics, Lyrics Plus lewat pilihan "Otomatis"), bukan tebakan AI.
 */
class AiTools(
    private val innerTube: InnerTube,
    private val lyrics: LyricsRepository,
    private val playlists: PlaylistRepository,
    private val sync: YtSync,
) {
    /** Teks indikator (bahasa Indonesia, lewat t() di UI) saat alat [name] sedang berjalan. */
    fun statusOf(name: String): String = when (name) {
        SEARCH_SONGS -> "Mencari lagu"
        SEARCH_LYRICS -> "Mencari lagu dari lirik"
        CHECK_LYRICS -> "Memeriksa lirik"
        GET_LYRICS -> "Membaca lirik"
        SEARCH_ARTISTS -> "Mencari artis"
        SEARCH_ALBUMS -> "Mencari album"
        SEARCH_PLAYLISTS -> "Mencari playlist"
        GET_TRACKS -> "Membuka daftar lagu"
        CREATE_PLAYLIST -> "Membuat playlist"
        ADD_TO_YT -> "Mengirim ke YouTube Music"
        MUSIC_INFO -> "Mencari informasi musik"
        MUSIC_FACTS -> "Mengecek data musik"
        SONG_CREDITS -> "Mengecek kredit lagu"
        TRENDING_SONGS -> "Melihat lagu populer"
        else -> "Mencari"
    }

    /** Daftar deklarasi alat untuk Gemini (functionDeclarations). */
    fun declarations(): JSONArray = JSONArray()
        .put(
            decl(
                SEARCH_SONGS,
                "Cari lagu di YouTube Music berdasarkan judul, nama artis, atau kata kunci. Pakai ini untuk setiap permintaan mencari / merekomendasikan lagu. Untuk rekomendasi suasana/genre: sebut beberapa lagu terkenal yang kamu yakin ada, dipisah titik koma, dan tiap lagu dicari sendiri (satu hasil per lagu).",
                props("query" to str("Kata kunci pencarian, mis. \"Tulus Hati-Hati di Jalan\". Beberapa lagu sekaligus dipisah titik koma, mis. \"Pamit Tulus; Fix You Coldplay\" (maks 6)"), "limit" to int("Jumlah hasil, 1-10 (bawaan 8)")),
                listOf("query"),
            ),
        )
        .put(
            decl(
                TRENDING_SONGS,
                "Ambil daftar lagu yang sedang POPULER / trending SEKARANG langsung dari tangga lagu YouTube Music (data terbaru, bukan ingatan). Pakai untuk pertanyaan seperti lagu populer / terpopuler / viral / hits / tangga lagu saat ini, dan sebagai bahan rekomendasi atau playlist lagu yang lagi naik daun.",
                props("limit" to int("Jumlah lagu, 1-20 (bawaan 15)")),
                emptyList(),
            ),
        )
        .put(
            decl(
                SEARCH_LYRICS,
                "Cari lagu dari potongan LIRIK yang diingat pengguna. Kandidat dicari lalu diperiksa langsung ke layanan lirik; hasil diurutkan dari yang liriknya paling cocok dengan potongan itu.",
                props("lyrics" to str("Potongan lirik persis seperti yang diingat pengguna (bahasa aslinya, jangan diterjemahkan)")),
                listOf("lyrics"),
            ),
        )
        .put(
            decl(
                CHECK_LYRICS,
                "Periksa apakah sebuah lagu memang memuat potongan lirik tertentu, lewat layanan lirik. Pakai untuk memverifikasi tebakanmu sendiri sebelum menjawab.",
                props(
                    "title" to str("Judul lagu"),
                    "artist" to str("Nama artis"),
                    "lyrics_snippet" to str("Potongan lirik yang ingin dicocokkan"),
                ),
                listOf("title", "artist", "lyrics_snippet"),
            ),
        )
        .put(
            decl(
                GET_LYRICS,
                "Ambil lirik sebuah lagu dari layanan lirik untuk dianalisis (makna, tema, arti baris). Jangan disalin utuh ke jawaban.",
                props(
                    "title" to str("Judul lagu persis seperti di hasil search_songs"),
                    "artist" to str("Nama artis persis seperti di hasil search_songs; kosongkan kalau belum tahu, jangan menebak"),
                ),
                listOf("title"),
            ),
        )
        .put(
            decl(
                SEARCH_ARTISTS,
                "Cari artis / penyanyi / grup di YouTube Music.",
                props("query" to str("Nama artis atau kata kunci")),
                listOf("query"),
            ),
        )
        .put(
            decl(
                SEARCH_ALBUMS,
                "Cari album di YouTube Music.",
                props("query" to str("Judul album, boleh disertai nama artis")),
                listOf("query"),
            ),
        )
        .put(
            decl(
                SEARCH_PLAYLISTS,
                "Cari playlist di YouTube Music (mis. playlist suasana, genre, atau tema).",
                props("query" to str("Kata kunci playlist")),
                listOf("query"),
            ),
        )
        .put(
            decl(
                GET_TRACKS,
                "Ambil daftar lagu di dalam sebuah artis (lagu populer), album, atau playlist. Pakai untuk pertanyaan seperti \"isi album X\" atau \"lagu terpopuler artis Y\".",
                props(
                    "type" to str("Salah satu: artist, album, playlist"),
                    "name" to str("Nama artis / judul album / judul playlist"),
                    "by" to str("Artis album atau pembuat playlist (opsional, membantu mencari yang tepat)"),
                ),
                listOf("type", "name"),
            ),
        )
        .put(
            decl(
                CREATE_PLAYLIST,
                "Buat playlist di aplikasi Olyuno berisi lagu-lagu. Panggil HANYA setelah hasil pencarian diterima (search_songs / get_collection_tracks), dan isi songs dengan judul + artis persis seperti di hasil alat, maksimal 30 lagu. Kalau playlist dengan nama yang sama sudah ada, lagunya ditambahkan ke playlist itu. Isi add_to_youtube_music = true HANYA kalau pengguna jelas meminta playlist ini juga dimasukkan ke akun YouTube Music-nya.",
                props(
                    "name" to str("Nama playlist, singkat dan jelas (maks 60 huruf)"),
                    "songs" to songList("Daftar lagu untuk playlist, urut seperti yang diinginkan"),
                    "add_to_youtube_music" to bool("true hanya kalau pengguna meminta playlist ini dimasukkan ke akun YouTube Music-nya; bawaan false"),
                ),
                listOf("name", "songs"),
            ),
        )
        .put(
            decl(
                MUSIC_INFO,
                "Cari pengetahuan umum tentang musik dari Wikipedia: profil atau sejarah artis dan band, genre, latar belakang album atau lagu, istilah musik. Pakai untuk pertanyaan pengetahuan yang tidak bisa dijawab dari pencarian lagu. Hasilnya ringkasan bersumber; kalau found = false, katakan datanya tidak ditemukan dan jangan menebak.",
                props(
                    "query" to str("Nama artis, band, album, lagu, genre, atau istilah, mis. \"Tulus penyanyi\" atau \"shoegaze\""),
                    "lang" to str("Bahasa Wikipedia: id atau en (opsional; bawaan menyesuaikan bahasa pertanyaan)"),
                ),
                listOf("query"),
            ),
        )
        .put(
            decl(
                MUSIC_FACTS,
                "Cari data fakta terstruktur dari MusicBrainz: asal dan tahun aktif artis, genre, daftar album dengan tahun, anggota band, tanggal rilis lagu atau album. Pakai untuk pertanyaan tahun atau tanggal rilis, diskografi, anggota band, dan asal artis. Hanya data di hasil yang boleh dipakai; kalau found = false, katakan datanya tidak ditemukan dan jangan menebak.",
                props(
                    "kind" to str("Salah satu: artist, song, album"),
                    "name" to str("Nama artis, judul lagu, atau judul album"),
                    "artist" to str("Nama artis (opsional, untuk kind song atau album agar tepat)"),
                ),
                listOf("kind", "name"),
            ),
        )
        .put(
            decl(
                SONG_CREDITS,
                "Cari kredit sebuah lagu dari MusicBrainz: siapa memainkan instrumen apa (gitar, piano, drum, dll), vokalis, penulis lagu dan lirik, produser, mixing dan mastering. Pakai untuk pertanyaan tentang instrumen, pemain, pembuat atau penulis, dan produser sebuah lagu. Hanya data di hasil yang boleh dipakai; bagian yang tidak ada di hasil berarti tidak tercatat, katakan datanya tidak ada dan jangan menebak.",
                props(
                    "title" to str("Judul lagu"),
                    "artist" to str("Nama artis (sangat disarankan, agar lagunya tepat)"),
                ),
                listOf("title"),
            ),
        )
        .put(
            decl(
                ADD_TO_YT,
                "Kirim playlist Olyuno yang SUDAH ADA ke akun YouTube Music pengguna (harus sudah login). Panggil hanya kalau pengguna meminta. Kalau playlist itu sudah pernah dikirim, lagu yang belum ada ditambahkan.",
                props("name" to str("Nama playlist di Olyuno (persis atau mirip)")),
                listOf("name"),
            ),
        )

    /** Jalankan alat. Tidak pernah melempar kecuali dibatalkan: kegagalan dikembalikan sebagai {"error": ...} supaya AI bisa menjelaskannya. */
    suspend fun run(name: String, args: JSONObject): JSONObject = try {
        when (name) {
            SEARCH_SONGS -> searchSongs(args.optString("query"), args.optInt("limit", 8))
            TRENDING_SONGS -> trendingNow(args.optInt("limit", 15))
            SEARCH_LYRICS -> searchLyrics(args.optString("lyrics"))
            CHECK_LYRICS -> checkLyrics(args.optString("title"), args.optString("artist"), args.optString("lyrics_snippet"))
            GET_LYRICS -> getLyrics(args.optString("title"), args.optString("artist"))
            SEARCH_ARTISTS -> searchEntities(args.optString("query"), CollectionKind.ARTIST)
            SEARCH_ALBUMS -> searchEntities(args.optString("query"), CollectionKind.ALBUM)
            SEARCH_PLAYLISTS -> searchEntities(args.optString("query"), CollectionKind.PLAYLIST)
            GET_TRACKS -> getTracks(args.optString("type"), args.optString("name"), args.optString("by"))
            CREATE_PLAYLIST -> createPlaylist(args)
            ADD_TO_YT -> addPlaylistToYt(args.optString("name"))
            MUSIC_INFO -> musicInfo(args.optString("query"), args.optString("lang"))
            MUSIC_FACTS -> musicFacts(args.optString("kind"), args.optString("name"), args.optString("artist"))
            SONG_CREDITS -> songCredits(args.optString("title"), args.optString("artist"))
            else -> JSONObject().put("error", "alat tidak dikenal: $name")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        android.util.Log.w("AiTools", "alat gagal: $name", e)
        JSONObject().put("error", "gagal: " + e.userMessage("kesalahan tidak dikenal"))
    }

    // ------------------------------------------------------------------ pengetahuan musik (Wikipedia)

    private val wikiHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    /** Pengetahuan musik umum dari Wikipedia: fakta HANYA dari ringkasan yang dikembalikan, bukan dari ingatan AI. */
    private suspend fun musicInfo(query: String, lang: String): JSONObject = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext JSONObject().put("error", "query kosong")
        val order = when (lang.trim().lowercase()) {
            "id" -> listOf("id", "en")
            "en" -> listOf("en", "id")
            else -> listOf("en", "id")
        }
        for (l in order) {
            val hit = runCatching { wikiLookup(l, q) }.getOrNull()
            if (hit != null) return@withContext hit
        }
        JSONObject().put("found", false).put("note", "tidak ditemukan di Wikipedia; jangan menebak")
    }

    private fun wikiGet(url: String): JSONObject? =
        wikiHttp.newCall(Request.Builder().url(url).header("User-Agent", "Olyuno/1.0 (personal Android player)").build()).execute().use { r ->
            if (!r.isSuccessful) null else JSONObject(r.body?.string().orEmpty())
        }

    private fun wikiLookup(lang: String, q: String): JSONObject? {
        val base = "https://$lang.wikipedia.org/w/api.php"
        val search = base.toHttpUrl().newBuilder()
            .addQueryParameter("action", "query").addQueryParameter("list", "search")
            .addQueryParameter("srsearch", q).addQueryParameter("srlimit", "4")
            .addQueryParameter("format", "json").addQueryParameter("utf8", "1").build().toString()
        val hits = wikiGet(search)?.optJSONObject("query")?.optJSONArray("search") ?: return null
        for (i in 0 until hits.length()) {
            val title = hits.getJSONObject(i).optString("title")
            if (title.isBlank()) continue
            val ext = base.toHttpUrl().newBuilder()
                .addQueryParameter("action", "query").addQueryParameter("prop", "extracts")
                .addQueryParameter("explaintext", "1").addQueryParameter("redirects", "1")
                .addQueryParameter("titles", title).addQueryParameter("format", "json").addQueryParameter("utf8", "1").build().toString()
            val pages = wikiGet(ext)?.optJSONObject("query")?.optJSONObject("pages") ?: continue
            val page = pages.keys().asSequence().firstOrNull()?.let { pages.optJSONObject(it) } ?: continue
            // Artikel penuh (latar belakang, komposisi, personel), dipotong sebelum referensi / pranala luar.
            val raw = page.optString("extract").trim()
            val tail = WIKI_TAIL.find(raw)?.range?.first ?: -1
            val text = (if (tail > 200) raw.substring(0, tail) else raw).replace(Regex("\\n{3,}"), "\n\n").trim()
            if (text.length < 60) continue
            val head = text.take(1500).lowercase()
            // Lewati halaman disambiguasi dan halaman yang jelas bukan tentang musik (mis. lagu vs nama tempat).
            if (DISAMBIG.containsMatchIn(head.take(300)) || !MUSIC_WORDS.containsMatchIn(head)) continue
            val summary = trimToSentence(text, MAX_WIKI_CHARS)
            return JSONObject()
                .put("found", true)
                .put("title", page.optString("title", title))
                .put("summary", summary)
                .put("source", "Wikipedia ($lang)")
                .put("url", "https://$lang.wikipedia.org/wiki/" + page.optString("title", title).replace(' ', '_'))
                .put("note", "ringkasan dari Wikipedia; hanya fakta yang tertulis di sini yang boleh dipakai, sisanya katakan tidak tersedia")
        }
        return null
    }

    private fun trimToSentence(t: String, max: Int): String {
        if (t.length <= max) return t
        val cut = t.take(max)
        val end = maxOf(cut.lastIndexOf(". "), cut.lastIndexOf(".\n"))
        return if (end > max / 2) cut.take(end + 1) else cut
    }


    // ------------------------------------------------------------------ data fakta musik (MusicBrainz)

    @Volatile private var lastMb = 0L

    private fun mbGet(path: String, vararg params: Pair<String, String>): JSONObject? {
        synchronized(this) {
            val wait = MB_GAP_MS - (System.currentTimeMillis() - lastMb)
            if (wait > 0) Thread.sleep(wait)
            lastMb = System.currentTimeMillis()
        }
        val b = "https://musicbrainz.org/ws/2/$path".toHttpUrl().newBuilder().addQueryParameter("fmt", "json")
        params.forEach { b.addQueryParameter(it.first, it.second) }
        return wikiHttp.newCall(Request.Builder().url(b.build()).header("User-Agent", MB_UA).build()).execute().use { r ->
            if (!r.isSuccessful) null else JSONObject(r.body?.string().orEmpty())
        }
    }

    private fun lq(t: String) = "\"" + t.replace("\"", " ").trim() + "\""

    private fun mbCredit(o: JSONObject): String {
        val ac = o.optJSONArray("artist-credit") ?: return ""
        return (0 until ac.length()).joinToString("") { i ->
            val c = ac.getJSONObject(i)
            c.optString("name") + c.optString("joinphrase")
        }.trim()
    }

    /** Fakta terstruktur dari MusicBrainz: fakta HANYA dari hasil yang dikembalikan. */
    private suspend fun musicFacts(kind: String, name: String, artist: String): JSONObject = withContext(Dispatchers.IO) {
        val n = name.trim()
        if (n.isEmpty()) return@withContext JSONObject().put("error", "name kosong")
        val r = runCatching {
            when (kind.trim().lowercase()) {
                "song", "lagu", "track", "recording" -> mbSong(n, artist.trim())
                "album" -> mbAlbum(n, artist.trim())
                else -> mbArtist(n)
            }
        }.getOrNull()
        r ?: JSONObject().put("found", false).put("note", "tidak ditemukan di MusicBrainz; jangan menebak")
    }

    private fun mbArtist(q: String): JSONObject? {
        val res = mbGet("artist", "query" to "artist:" + lq(q), "limit" to "5")?.optJSONArray("artists") ?: return null
        var pick: JSONObject? = null
        for (i in 0 until res.length()) {
            val a = res.getJSONObject(i)
            if (a.optInt("score") >= 90 && a.optString("name").equals(q.trim(), true)) { pick = a; break }
        }
        if (pick == null) {
            val f = res.optJSONObject(0)
            if (f != null && f.optInt("score") >= 95) pick = f
        }
        val a = pick ?: return null
        val id = a.optString("id")
        val out = JSONObject().put("found", true).put("kind", "artist").put("name", a.optString("name"))
        a.optString("type").takeIf { it.isNotBlank() }?.let { out.put("type", it) }
        a.optString("disambiguation").takeIf { it.isNotBlank() }?.let { out.put("disambiguation", it) }
        a.optJSONObject("area")?.optString("name")?.takeIf { it.isNotBlank() }?.let { out.put("area", it) }
        val life = a.optJSONObject("life-span")
        life?.optString("begin")?.takeIf { it.isNotBlank() }?.let { out.put("active_since", it) }
        if (life?.optBoolean("ended") == true) life.optString("end").takeIf { it.isNotBlank() }?.let { out.put("ended", it) }
        val tags = a.optJSONArray("tags")
        if (tags != null) {
            val g = (0 until tags.length()).map { tags.getJSONObject(it) }.sortedByDescending { it.optInt("count") }.take(4).map { it.optString("name") }
            if (g.isNotEmpty()) out.put("genres", JSONArray(g))
        }
        val rg = runCatching { mbGet("release-group", "artist" to id, "type" to "album", "limit" to "100")?.optJSONArray("release-groups") }.getOrNull()
        if (rg != null) {
            val albums = (0 until rg.length()).map { rg.getJSONObject(it) }
                .filter { (it.optJSONArray("secondary-types")?.length() ?: 0) == 0 && it.optString("title").isNotBlank() }
                .sortedWith(compareBy({ it.optString("first-release-date").ifBlank { "9999" } }, { it.optString("title") }))
            if (albums.isNotEmpty()) {
                val arr = JSONArray()
                albums.takeLast(15).forEach { g ->
                    val o = JSONObject().put("title", g.optString("title"))
                    g.optString("first-release-date").take(4).takeIf { it.length == 4 }?.let { o.put("year", it) }
                    arr.put(o)
                }
                out.put("albums", arr)
                if (albums.size > 15) out.put("albums_total", albums.size)
            }
        }
        if (a.optString("type") == "Group") {
            val rel = runCatching { mbGet("artist/$id", "inc" to "artist-rels")?.optJSONArray("relations") }.getOrNull()
            if (rel != null) {
                val cur = mutableListOf<String>(); val old = mutableListOf<String>()
                for (i in 0 until rel.length()) {
                    val r = rel.getJSONObject(i)
                    if (r.optString("type") != "member of band" || r.optString("direction") != "backward") continue
                    val nm = r.optJSONObject("artist")?.optString("name").orEmpty()
                    if (nm.isBlank()) continue
                    if (r.optBoolean("ended")) old.add(nm) else cur.add(nm)
                }
                if (cur.isNotEmpty()) out.put("members", JSONArray(cur.take(8)))
                if (old.isNotEmpty()) out.put("former_members", JSONArray(old.take(8)))
            }
        }
        return out.put("source", "MusicBrainz").put("note", MB_NOTE)
    }

    private fun mbSong(t0: String, artist0: String): JSONObject? {
        var t = t0.trim(); var artist = artist0.trim()
        // Model kecil kadang mengirim "Judul - Artis" sebagai judul.
        if (artist.isEmpty() && t.contains(" - ")) { artist = t.substringAfterLast(" - ").trim(); t = t.substringBeforeLast(" - ").trim() }
        else if (artist.isNotEmpty() && t.endsWith(" - $artist", true)) t = t.dropLast(artist.length + 3).trim()
        val query = "recording:" + lq(t) + if (artist.isNotEmpty()) " AND artist:" + lq(artist) else ""
        val res = mbGet("recording", "query" to query, "limit" to "25")?.optJSONArray("recordings") ?: return null
        val cands = (0 until res.length()).map { res.getJSONObject(it) }.filter {
            it.optInt("score") >= 90 && it.optString("title").equals(t, true) &&
                (artist.isEmpty() || mbCredit(it).contains(artist, true)) &&
                it.optString("disambiguation").let { d -> !d.contains("live", true) && !d.contains("demo", true) && !d.contains("remix", true) && !d.contains("karaoke", true) }
        }
        if (cands.isEmpty()) return null
        val dated = cands.filter { it.optString("first-release-date").length >= 4 }
        val best = dated.minByOrNull { it.optString("first-release-date") } ?: cands.first()
        val out = JSONObject().put("found", true).put("kind", "song").put("title", best.optString("title")).put("artist", mbCredit(best))
        val fr = best.optString("first-release-date")
        fr.takeIf { it.isNotBlank() }?.let { out.put("first_release_date", it) }
        // Album = rilisan resmi tertua yang bukan kompilasi/live; kalau tak ada, jangan sebut album.
        val rels = best.optJSONArray("releases")
        if (rels != null) {
            val ok = (0 until rels.length()).map { rels.getJSONObject(it) }.filter { r ->
                r.optString("status").let { it.isBlank() || it.equals("Official", true) } &&
                    (r.optJSONObject("release-group")?.optJSONArray("secondary-types")?.length() ?: 0) == 0 &&
                    r.optJSONObject("release-group")?.optString("primary-type").let { it == "Album" || it == "EP" } &&
                    (fr.length < 4 || r.optString("date").take(4).let { d -> d.length < 4 || d <= fr.take(4) })
            }.sortedBy { it.optString("date").ifBlank { "9999" } }
            ok.firstOrNull()?.optString("title")?.takeIf { it.isNotBlank() }?.let { out.put("album", it) }
        }
        return out.put("source", "MusicBrainz").put("note", MB_NOTE + "; kalau album tidak tertulis, katakan album tidak tercatat")
    }

    private fun mbAlbum(t: String, artist: String): JSONObject? {
        val query = "releasegroup:" + lq(t) + if (artist.isNotEmpty()) " AND artist:" + lq(artist) else ""
        val res = mbGet("release-group", "query" to query, "limit" to "10")?.optJSONArray("release-groups") ?: return null
        val best = (0 until res.length()).map { res.getJSONObject(it) }
            .firstOrNull { it.optInt("score") >= 90 && it.optString("title").equals(t.trim(), true) } ?: return null
        val out = JSONObject().put("found", true).put("kind", "album").put("title", best.optString("title")).put("artist", mbCredit(best))
        best.optString("first-release-date").takeIf { it.isNotBlank() }?.let { out.put("first_release_date", it) }
        best.optString("primary-type").takeIf { it.isNotBlank() }?.let { out.put("type", it) }
        return out.put("source", "MusicBrainz").put("note", MB_NOTE)
    }

    // ------------------------------------------------------------------ kredit lagu (MusicBrainz)

    private suspend fun songCredits(title: String, artist: String): JSONObject = withContext(Dispatchers.IO) {
        val t = title.trim()
        if (t.isEmpty()) return@withContext JSONObject().put("error", "title kosong")
        val r = runCatching { mbCredits(t, artist.trim()) }.getOrNull()
        r ?: JSONObject().put("found", false).put("note", "lagu atau kreditnya tidak ditemukan di MusicBrainz; katakan datanya tidak ada dan jangan menebak")
    }

    private fun mbCredits(t0: String, artist0: String): JSONObject? {
        var t = t0.trim(); var artist = artist0.trim()
        if (artist.isEmpty() && t.contains(" - ")) { artist = t.substringAfterLast(" - ").trim(); t = t.substringBeforeLast(" - ").trim() }
        else if (artist.isNotEmpty() && t.endsWith(" - $artist", true)) t = t.dropLast(artist.length + 3).trim()
        val query = "recording:" + lq(t) + if (artist.isNotEmpty()) " AND artist:" + lq(artist) else ""
        val res = mbGet("recording", "query" to query, "limit" to "25")?.optJSONArray("recordings") ?: return null
        val cands = (0 until res.length()).map { res.getJSONObject(it) }.filter {
            it.optInt("score") >= 90 && it.optString("title").equals(t, true) &&
                (artist.isEmpty() || mbCredit(it).contains(artist, true)) &&
                it.optString("disambiguation").let { d -> !d.contains("live", true) && !d.contains("demo", true) && !d.contains("remix", true) && !d.contains("karaoke", true) }
        }.sortedBy { it.optString("first-release-date").ifBlank { "9999" } }
        if (cands.isEmpty()) return null
        // Rekaman tertua belum tentu punya kredit: coba sampai 3 rekaman dan pakai yang pertama berisi kredit.
        for (c in cands.take(3)) {
            val rec = mbGet("recording/" + c.optString("id"), "inc" to "artist-rels work-rels work-level-rels") ?: continue
            val out = creditsOf(rec) ?: continue
            out.put("title", c.optString("title")).put("artist", mbCredit(c))
            c.optString("first-release-date").takeIf { it.isNotBlank() }?.let { out.put("first_release_date", it) }
            return out
        }
        return JSONObject().put("found", false).put("title", cands[0].optString("title")).put("artist", mbCredit(cands[0]))
            .put("note", "lagu ini ada di MusicBrainz tetapi kredit pemain, penulis, dan produsernya tidak tercatat; katakan datanya tidak ada dan jangan menebak")
    }

    private fun creditsOf(rec: JSONObject): JSONObject? {
        val plays = linkedMapOf<String, MutableSet<String>>()
        val vocals = linkedMapOf<String, MutableSet<String>>()
        val producers = linkedSetOf<String>(); val engineers = linkedSetOf<String>()
        val mixing = linkedSetOf<String>(); val mastering = linkedSetOf<String>(); val arrangers = linkedSetOf<String>()
        val writers = linkedSetOf<String>()
        val skip = setOf("additional", "guest", "solo", "co", "assistant")
        fun attrs(r: JSONObject): List<String> {
            val a = r.optJSONArray("attributes") ?: return emptyList()
            return (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() && it !in skip }
        }
        val rels = rec.optJSONArray("relations")
        if (rels != null) for (i in 0 until rels.length()) {
            val r = rels.getJSONObject(i)
            val who = r.optJSONObject("artist")?.optString("name").orEmpty()
            if (who.isNotBlank()) when (r.optString("type")) {
                "instrument" -> plays.getOrPut(who) { linkedSetOf() }.addAll(attrs(r).ifEmpty { listOf("instrumen") })
                "vocal" -> vocals.getOrPut(who) { linkedSetOf() }.addAll(attrs(r).ifEmpty { listOf("vocals") })
                "producer" -> producers.add(who)
                "recording", "engineer", "audio", "sound" -> engineers.add(who)
                "mix" -> mixing.add(who)
                "mastering" -> mastering.add(who)
                "arranger", "orchestrator" -> arrangers.add(who)
            }
            val wr = r.optJSONObject("work")?.optJSONArray("relations")
            if (wr != null) for (j in 0 until wr.length()) {
                val w = wr.getJSONObject(j)
                val wn = w.optJSONObject("artist")?.optString("name").orEmpty()
                if (wn.isNotBlank() && w.optString("type") in setOf("composer", "lyricist", "writer")) writers.add(wn)
            }
        }
        if (plays.isEmpty() && vocals.isEmpty() && producers.isEmpty() && engineers.isEmpty() && mixing.isEmpty() &&
            mastering.isEmpty() && arrangers.isEmpty() && writers.isEmpty()) return null
        val out = JSONObject().put("found", true).put("kind", "credits")
        fun people(m: Map<String, Set<String>>, key: String, field: String) {
            if (m.isEmpty()) return
            val a = JSONArray()
            m.entries.take(14).forEach { (n, v) -> a.put(JSONObject().put("person", n).put(field, JSONArray(v.take(6)))) }
            out.put(key, a)
        }
        people(plays, "instruments", "plays")
        people(vocals, "vocals", "role")
        fun list(s: Set<String>, key: String) { if (s.isNotEmpty()) out.put(key, JSONArray(s.take(10))) }
        list(writers, "writers"); list(producers, "producers"); list(arrangers, "arrangers")
        list(engineers, "engineers"); list(mixing, "mixing"); list(mastering, "mastering")
        return out.put("source", "MusicBrainz")
            .put("note", MB_NOTE + "; bagian yang tidak ada di hasil (mis. instrumen atau produser) berarti tidak tercatat, jangan ditebak; nama instrumen boleh diterjemahkan ke bahasa pengguna")
    }

    // ------------------------------------------------------------------ pencarian

    private suspend fun searchSongs(query: String, limit: Int): JSONObject {
        val q = query.trim()
        if (q.isEmpty()) return JSONObject().put("error", "query kosong")
        if (q.contains(';')) {
            // Beberapa lagu sekaligus ("Judul Artis; Judul Artis"): satu hasil terbaik per bagian, kompilasi dilewati.
            val parts = q.split(';').map { it.trim() }.filter { it.isNotEmpty() }.take(6)
            val found = parts.map { p ->
                runCatching { innerTube.search(p) }.getOrNull().orEmpty().firstOrNull { !looksLikeCompilation(it) }
            }
            val list = found.filterNotNull().distinctBy { it.videoId }
            remember(list)
            val out = JSONObject().put("songs", JSONArray(list.map { songJson(it) }))
            if (list.size < parts.size) out.put("note", "${parts.size - list.size} lagu tidak ditemukan dan dilewati; jangan masukkan ke jawaban")
            if (list.isEmpty()) out.put("note", "tidak ada hasil")
            return out
        }
        val raw = innerTube.search(q).distinctBy { it.videoId }
        // Kata suasana/genre ("lagu santai", "lagu galau") di YouTube Music menghasilkan video kompilasi dan nama channel,
        // bukan lagu. Kompilasi dibuang supaya AI tidak merekomendasikannya sebagai lagu.
        val clean = raw.filterNot { looksLikeCompilation(it) }
        val songs = clean.take(limit.coerceIn(1, 10))
        remember(songs)
        return JSONObject().put("songs", JSONArray(songs.map { songJson(it) })).also {
            if (songs.isEmpty()) it.put("note", "tidak ada hasil")
            else if (clean.size < 3 || raw.size - clean.size >= 3) it.put(
                "note",
                "banyak hasil berupa kompilasi video dan sudah disaring. Untuk rekomendasi suasana/genre, jangan pakai hasil ini: " +
                    "pilih sendiri 5 lagu terkenal yang kamu yakin ada, lalu panggil search_songs sekali dengan query 'Judul Artis; Judul Artis; ...' dan pakai hasilnya",
            )
        }
    }

    /** Lagu populer saat ini dari tangga lagu YouTube Music (InnerTube.trendingSongs), bukan tebakan AI. */
    private suspend fun trendingNow(limit: Int): JSONObject {
        val songs = runCatching { innerTube.trendingSongs() }.getOrNull().orEmpty()
            .distinctBy { it.videoId }.take(limit.coerceIn(1, 20))
        if (songs.isEmpty()) return JSONObject().put("songs", JSONArray()).put("note", "daftar populer tidak tersedia sekarang; katakan apa adanya, jangan menebak")
        remember(songs)
        return JSONObject()
            .put("songs", JSONArray(songs.map { songJson(it) }))
            .put("note", "urutan = peringkat tangga lagu YouTube Music saat ini; hanya sebut lagu dari daftar ini sebagai yang sedang populer")
    }

    private fun looksLikeCompilation(s: SongItem): Boolean {
        if (s.durationSec > 600) return true
        return COMPILATION.containsMatchIn(s.title)
    }

    private suspend fun searchEntities(query: String, kind: CollectionKind): JSONObject {
        val q = query.trim()
        if (q.isEmpty()) return JSONObject().put("error", "query kosong")
        val res = innerTube.searchAll(q)
        val pool = (res.top.filterIsInstance<SearchHit.Entity>().map { it.ref } + res.artists + res.albums + res.playlists)
            .filter { it.kind == kind }
            .distinctBy { it.key }
            .take(8)
        val key = when (kind) {
            CollectionKind.ARTIST -> "artists"
            CollectionKind.ALBUM -> "albums"
            else -> "playlists"
        }
        return JSONObject().put(key, JSONArray(pool.map { entityJson(it) })).also {
            if (pool.isEmpty()) it.put("note", "tidak ada hasil")
        }
    }

    private suspend fun getTracks(type: String, name: String, by: String): JSONObject {
        val kind = when (type.trim().lowercase()) {
            "artist", "artis" -> CollectionKind.ARTIST
            "album" -> CollectionKind.ALBUM
            "playlist" -> CollectionKind.PLAYLIST
            else -> return JSONObject().put("error", "type harus artist, album, atau playlist")
        }
        val n = name.trim()
        if (n.isEmpty()) return JSONObject().put("error", "name kosong")
        val q = if (kind == CollectionKind.ARTIST) n else (n + " " + by.trim()).trim()
        val res = innerTube.searchAll(q)
        val pool = (res.top.filterIsInstance<SearchHit.Entity>().map { it.ref } + res.artists + res.albums + res.playlists)
            .filter { it.kind == kind }
            .distinctBy { it.key }
        val low = n.lowercase()
        val byName = pool.firstOrNull { val t = it.title.trim().lowercase(); t.contains(low) || low.contains(t) }
        val ref = byName ?: (if (kind == CollectionKind.ALBUM) null else pool.firstOrNull())
            ?: return JSONObject().put("error", "tidak ditemukan")
        val data = innerTube.loadCollection(ref)
        val tracks = if (kind == CollectionKind.ARTIST) data.songs.filterNot { looksLikeCompilation(it) }.ifEmpty { data.songs } else data.songs
        remember(tracks)
        val out = JSONObject()
            .put("name", ref.title)
            .put("type", type.trim().lowercase())
            .put("songs", JSONArray(tracks.take(15).map { songJson(it) }))
        ref.subtitle?.takeIf { it.isNotBlank() }?.let { out.put("details", it) }
        data.info.description?.takeIf { it.isNotBlank() }?.let { out.put("description", it.take(300)) }
        if (data.songs.isEmpty()) out.put("note", "daftar lagu kosong")
        return out
    }

    // ------------------------------------------------------------------ lirik

    /**
     * Cari lagu dari potongan lirik: kandidat dari pencarian YouTube Music, lalu tiap kandidat diperiksa liriknya
     * lewat layanan lirik (pilihan Otomatis, jadi semua layanan ikut ditanya) dan dicocokkan dengan potongannya.
     */
    private suspend fun searchLyrics(snippet: String): JSONObject {
        val s = snippet.trim()
        if (s.length < 4) return JSONObject().put("error", "potongan lirik terlalu pendek")
        val candidates = LinkedHashMap<String, SongItem>()
        for (q in listOf(s, "$s lirik")) {
            runCatching { innerTube.search(q) }.getOrNull().orEmpty().forEach { candidates.putIfAbsent(it.videoId, it) }
            if (candidates.size >= MAX_LYRIC_CANDIDATES) break
        }
        val list = candidates.values.take(MAX_LYRIC_CANDIDATES)
        remember(list)
        if (list.isEmpty()) return JSONObject().put("matches", JSONArray()).put("note", "tidak ada kandidat; coba tebak lagunya lalu pakai check_lyrics")
        val checked = withTimeoutOrNull(LYRIC_TIMEOUT_MS) {
            coroutineScope { list.map { song -> async { verify(song, s) } }.awaitAll() }
        }.orEmpty()
        val ranked = checked.sortedByDescending { it.score }
        val out = JSONObject().put("matches", JSONArray(ranked.map { it.toJson() }))
        if (ranked.none { it.label == "exact" || it.label == "partial" }) {
            out.put("note", "tidak ada yang liriknya cocok; coba tebak lagunya dari ingatanmu lalu verifikasi dengan check_lyrics, atau minta potongan lirik lain")
        }
        return out
    }

    private suspend fun checkLyrics(title: String, artist: String, snippet: String): JSONObject {
        if (snippet.isBlank()) return JSONObject().put("error", "lyrics_snippet kosong")
        val song = resolveSong(title, artist, needArtist = true) ?: return JSONObject().put("error", "lagu tidak ditemukan")
        return verify(song, snippet.trim()).toJson()
    }

    private suspend fun getLyrics(title: String, artist: String): JSONObject {
        val song = resolveSong(title, artist, needArtist = true) ?: return JSONObject().put("error", "lagu tidak ditemukan")
        val st = lyrics.load(song, LyricsSource.Auto)
        val out = JSONObject().put("title", song.title).put("artist", song.artist)
        return when (st) {
            is LyricsState.Ready -> out
                .put("lyric_type", lyricType(st))
                .put("source", st.source ?: JSONObject.NULL)
                .put("lyrics", st.lines.joinToString("\n") { it.text }.take(MAX_LYRICS_CHARS))
                .put("note", "untuk dianalisis; jangan disalin utuh ke jawaban (kutipan di bawah 15 kata)")
            is LyricsState.Instrumental -> out.put("note", "lagu instrumental, tidak ada lirik")
            else -> out.put("note", "lirik tidak tersedia di layanan lirik")
        }
    }

    private class Verdict(
        val song: SongItem,
        val label: String, // exact | partial | none | no_lyrics
        val score: Double,
        val matchedLine: String?,
        val lyricType: String?,
        val source: String?,
    ) {
        fun toJson(): JSONObject = JSONObject()
            .put("title", song.title)
            .put("artist", song.artist)
            .put("duration_sec", song.durationSec)
            .put("match", label)
            .put("match_score", Math.round(score * 100) / 100.0)
            .also { o ->
                matchedLine?.let { o.put("matched_line", it) }
                lyricType?.let { o.put("lyric_type", it) }
                source?.let { o.put("lyric_source", it) }
            }
    }

    private suspend fun verify(song: SongItem, snippet: String): Verdict {
        val st = try {
            lyrics.load(song, LyricsSource.Auto)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        if (st !is LyricsState.Ready) return Verdict(song, "no_lyrics", 0.0, null, null, null)
        val m = match(snippet, st.lines.map { it.text })
        return Verdict(song, m.label, m.score, m.line, lyricType(st), st.source)
    }

    private fun lyricType(st: LyricsState.Ready): String = when {
        st.lines.any { it.words.isNotEmpty() } -> "per_word"
        st.synced -> "per_line"
        else -> "plain"
    }

    /** Huruf dan angka saja, huruf kecil: "Play Date" dan "Playdate" dianggap sama. */
    private fun squash(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /**
     * Cari lagu YouTube Music untuk judul + artis. Lagu yang tadi muncul di hasil alat (search_songs dst.) dipakai lebih dulu.
     * [needArtist] = true (baca lirik): kalau artis disebut, hasil dengan artis lain TIDAK dipakai, supaya AI tidak
     * menjelaskan lagu yang salah (mis. "Play Date" Melanie Martinez tertukar dengan "Playdates Song" CoComelon).
     */
    private suspend fun resolveSong(title: String, artist: String, strict: Boolean = false, needArtist: Boolean = false): SongItem? {
        val t = title.trim()
        if (t.isEmpty()) return null
        recall(t, artist)?.let { return it }
        val results = innerTube.search((t + " " + artist.trim()).trim())
        val tq = squash(t)
        val a = artist.trim().lowercase()
        val artistOk = { x: SongItem -> a.isEmpty() || x.artist.lowercase().contains(a) }
        return results.firstOrNull { squash(it.title).contains(tq) && artistOk(it) }
            ?: results.firstOrNull { squash(it.title) == tq && (a.isEmpty() || !needArtist) }
            ?: (if (needArtist && a.isNotEmpty()) null else results.firstOrNull { squash(it.title).contains(tq) })
            ?: (if (strict || (needArtist && a.isNotEmpty())) null else results.firstOrNull())
    }

    // ------------------------------------------------------------------ playlist

    /** Lagu dari hasil alat sebelumnya, supaya create_playlist tidak mencari ulang tiap lagu (dibatasi, yang terlama dibuang). */
    private val seen = object : LinkedHashMap<String, SongItem>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SongItem>): Boolean = size > MAX_SEEN
    }

    private fun norm(title: String, artist: String) = title.trim().lowercase() + "|" + artist.trim().lowercase()

    private fun remember(songs: List<SongItem>) = synchronized(seen) { songs.forEach { seen[norm(it.title, it.artist)] = it } }

    private fun recall(title: String, artist: String): SongItem? = synchronized(seen) {
        seen[norm(title, artist)] ?: seen.values.firstOrNull {
            squash(it.title) == squash(title) && (artist.isBlank() || it.artist.contains(artist.trim(), ignoreCase = true))
        }
    }

    private suspend fun resolveForPlaylist(title: String, artist: String): SongItem? {
        recall(title, artist)?.let { return it }
        return try {
            resolveSong(title, artist, strict = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    private suspend fun createPlaylist(args: JSONObject): JSONObject {
        val name = args.optString("name").trim().take(60)
        if (name.isEmpty()) return JSONObject().put("error", "name kosong")
        val arr = args.optJSONArray("songs")
        val wanted = ArrayList<Pair<String, String>>()
        if (arr != null) {
            for (i in 0 until minOf(arr.length(), MAX_PLAYLIST_SONGS)) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optString("title").trim()
                if (title.isNotEmpty()) wanted += title to o.optString("artist").trim()
            }
        }
        if (wanted.isEmpty()) return JSONObject().put("error", "songs kosong; cari lagunya dulu lalu isi songs")

        val found = LinkedHashMap<String, SongItem>()
        val notFound = ArrayList<String>()
        for (group in wanted.chunked(4)) {
            val results = coroutineScope { group.map { (t, a) -> async { resolveForPlaylist(t, a) } }.awaitAll() }
            for ((w, song) in group.zip(results)) {
                if (song == null) {
                    notFound.add(if (w.second.isNotEmpty()) w.first + " - " + w.second else w.first)
                } else {
                    found.putIfAbsent(song.videoId, song)
                }
            }
        }
        val songs = found.values.toList()
        if (songs.isEmpty()) return JSONObject().put("error", "tidak ada lagu yang ditemukan, playlist tidak dibuat").put("not_found", JSONArray(notFound))

        val existing = playlists.playlists.first().firstOrNull { it.name.trim().equals(name, ignoreCase = true) }
        val id: Long
        if (existing != null) {
            playlists.addSongs(existing.id, songs)
            id = existing.id
        } else {
            id = playlists.create(name, songs)
        }
        val out = JSONObject()
            .put("name", existing?.name ?: name)
            .put("created", existing == null)
            .put("merged_into_existing", existing != null)
            .put("song_count", songs.size)
            .put("songs", JSONArray(songs.map { songJson(it) }))
        if (notFound.isNotEmpty()) out.put("not_found", JSONArray(notFound))
        if (args.optBoolean("add_to_youtube_music", false)) pushToYt(id, out)
        return out
    }

    private suspend fun addPlaylistToYt(name: String): JSONObject {
        val n = name.trim()
        if (n.isEmpty()) return JSONObject().put("error", "name kosong")
        val all = playlists.playlists.first()
        val pl = all.firstOrNull { it.name.trim().equals(n, ignoreCase = true) }
            ?: all.firstOrNull { it.name.contains(n, ignoreCase = true) }
            ?: return JSONObject()
                .put("error", "playlist tidak ditemukan di Olyuno")
                .put("available_playlists", JSONArray(all.take(20).map { it.name }))
        if (pl.songs.isEmpty()) return JSONObject().put("error", "playlist masih kosong")
        val out = JSONObject().put("name", pl.name)
        pushToYt(pl.id, out)
        return out
    }

    /** Kirim playlist lokal [id] ke YouTube Music dan taruh hasilnya di [out] ("youtube_music" + keterangan). Tidak pernah melempar kecuali dibatalkan. */
    private suspend fun pushToYt(id: Long, out: JSONObject) {
        val pl = playlists.playlists.first().firstOrNull { it.id == id }
        if (pl == null) {
            out.put("youtube_music", "failed")
            return
        }
        try {
            val r = sync.pushPlaylist(pl)
            when {
                r == null -> out.put("youtube_music", "not_signed_in")
                    .put("note", "pengguna belum masuk ke akun YouTube Music; minta masuk lewat tab Anda > Masuk dengan Google, lalu minta lagi. Playlist di Olyuno tetap sudah ada")
                r.sent == 0 -> out.put("youtube_music", "nothing_to_send")
                    .put("note", "tidak ada lagu YouTube Music di playlist ini (lagu perangkat tidak bisa dikirim)")
                else -> out.put("youtube_music", if (r.created) "created" else "updated")
                    .put("songs_sent", r.sent)
                    .put("private", true)
                    .also { if (r.skippedLocal > 0) it.put("local_songs_skipped", r.skippedLocal) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            out.put("youtube_music", "failed")
                .put("note", if (e.isAuthError()) "sesi akun YouTube Music habis; minta pengguna masuk lagi lewat tab Anda" else "gagal mengirim ke YouTube Music, bisa dicoba lagi")
        }
    }

    // ------------------------------------------------------------------ pencocokan lirik

    private class Match(val label: String, val score: Double, val line: String?)

    private fun words(s: String): List<String> = WORD.findAll(s.lowercase()).map { it.value }.toList()

    /**
     * Cocokkan [snippet] dengan baris-baris lirik: "exact" bila urutan kata potongan muncul utuh, "partial" bila
     * sebagian besar pasangan kata berurutan (bigram) muncul, selain itu "none".
     */
    private fun match(snippet: String, lines: List<String>): Match {
        val sw = words(snippet)
        if (sw.isEmpty() || lines.isEmpty()) return Match("none", 0.0, null)
        val lineWords = lines.map { words(it) }
        val all = lineWords.flatten()
        val joined = " " + all.joinToString(" ") + " "
        val exact = joined.contains(" " + sw.joinToString(" ") + " ")

        val swSet = sw.toSet()
        var bestIdx = -1
        var bestHits = 0
        lineWords.forEachIndexed { i, lw ->
            val hits = lw.count { it in swSet }
            if (hits > bestHits) { bestHits = hits; bestIdx = i }
        }
        val line = if (bestIdx >= 0 && bestHits >= minOf(2, sw.size)) lines[bestIdx].trim().take(120) else null
        if (exact) return Match("exact", 1.0, line)

        val lyricSet = all.toHashSet()
        val wordCov = sw.count { it in lyricSet }.toDouble() / sw.size
        if (sw.size < 2) return Match("none", wordCov * 0.5, null)
        val lyricBigrams = HashSet<String>()
        for (i in 0 until all.size - 1) lyricBigrams.add(all[i] + " " + all[i + 1])
        val snipBigrams = (0 until sw.size - 1).map { sw[it] + " " + sw[it + 1] }
        val bigramCov = snipBigrams.count { it in lyricBigrams }.toDouble() / snipBigrams.size
        val partial = bigramCov >= 0.6
        return Match(if (partial) "partial" else "none", maxOf(bigramCov, wordCov * 0.5), if (partial) line else null)
    }

    // ------------------------------------------------------------------ JSON

    private fun songJson(s: SongItem): JSONObject =
        JSONObject().put("title", s.title).put("artist", s.artist).put("duration_sec", s.durationSec)

    private fun entityJson(r: CollectionRef): JSONObject {
        val o = JSONObject().put("name", r.title)
        r.subtitle?.takeIf { it.isNotBlank() }?.let { o.put("details", it) }
        return o
    }

    private fun str(desc: String) = JSONObject().put("type", "STRING").put("description", desc)
    private fun int(desc: String) = JSONObject().put("type", "INTEGER").put("description", desc)
    private fun bool(desc: String) = JSONObject().put("type", "BOOLEAN").put("description", desc)

    private fun songList(desc: String) = JSONObject()
        .put("type", "ARRAY")
        .put("description", desc)
        .put(
            "items",
            JSONObject()
                .put("type", "OBJECT")
                .put("properties", props("title" to str("Judul lagu persis seperti di hasil alat"), "artist" to str("Nama artis persis seperti di hasil alat")))
                .put("required", JSONArray(listOf("title"))),
        )

    private fun props(vararg p: Pair<String, JSONObject>): JSONObject {
        val o = JSONObject()
        for ((k, v) in p) o.put(k, v)
        return o
    }

    private fun decl(name: String, desc: String, properties: JSONObject, required: List<String>): JSONObject =
        JSONObject()
            .put("name", name)
            .put("description", desc)
            .put(
                "parameters",
                JSONObject()
                    .put("type", "OBJECT")
                    .put("properties", properties)
                    .put("required", JSONArray(required)),
            )

    private companion object {
        val COMPILATION = Regex(
            "(?i)(\\b(playlist|compilation|kompilasi|non-?\\s?stop|full album|best of|top\\s?\\d+|mix(tape)?|" +
                "(lagu|musik)\\s+(santai|galau|viral|terbaru|terpopuler|tiktok|trending|pilihan|enak)|\\d+\\s*(jam|hours?|hrs?))\\b|#\\d+|" +
                "\\b20\\d\\d\\b.*\\b(lagu|musik|hits|viral|trending|tiktok)\\b|\\b(lagu|musik|hits|viral|trending|tiktok)\\b.*\\b20\\d\\d\\b)",
        )
        const val SEARCH_SONGS = "search_songs"
        const val TRENDING_SONGS = "get_trending_songs"
        const val SEARCH_LYRICS = "search_lyrics"
        const val CHECK_LYRICS = "check_lyrics"
        const val GET_LYRICS = "get_lyrics"
        const val SEARCH_ARTISTS = "search_artists"
        const val SEARCH_ALBUMS = "search_albums"
        const val SEARCH_PLAYLISTS = "search_playlists"
        const val GET_TRACKS = "get_collection_tracks"
        const val CREATE_PLAYLIST = "create_playlist"
        const val ADD_TO_YT = "add_playlist_to_youtube_music"
        const val MUSIC_INFO = "music_info"
        const val MUSIC_FACTS = "music_facts"
        const val SONG_CREDITS = "song_credits"
        const val MAX_WIKI_CHARS = 3000
        val WIKI_TAIL = Regex("\\n=+ *(References|External links|See also|Notes|Sources|Footnotes|Further reading|Referensi|Pranala luar|Lihat pula|Catatan|Catatan kaki|Bacaan lanjutan|Daftar pustaka) *=+")
        const val MB_GAP_MS = 700L
        const val MB_UA = "Olyuno/1.0 ( https://olyuno.my.id )"
        const val MB_NOTE = "data dari MusicBrainz; hanya fakta yang tertulis di sini yang boleh dipakai, sisanya katakan tidak tersedia"
        val DISAMBIG = Regex("(may refer to|can refer to|dapat merujuk|bisa merujuk|may also refer|disambiguation|halaman disambiguasi)")
        val MUSIC_WORDS = Regex("(music|musik|song|lagu|album|singer|penyanyi|band|musician|rapper|composer|komponis|vocalist|vokalis|genre|single|duo|group|grup|orkes|guitar|gitar|piano|melod|chord|tempo|rhythm|ritme)")

        const val MAX_PLAYLIST_SONGS = 30
        const val MAX_SEEN = 300

        const val MAX_LYRIC_CANDIDATES = 6
        const val LYRIC_TIMEOUT_MS = 25_000L
        const val MAX_LYRICS_CHARS = 4000
        val WORD = Regex("[\\p{L}\\p{N}]+")
    }
}
