package app.tunes.ai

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
import app.tunes.lyrics.LyricsRepository
import app.tunes.lyrics.LyricsSource
import app.tunes.lyrics.LyricsState
import kotlinx.coroutines.CancellationException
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
            SEARCH_LYRICS -> searchLyrics(args.optString("lyrics"))
            CHECK_LYRICS -> checkLyrics(args.optString("title"), args.optString("artist"), args.optString("lyrics_snippet"))
            GET_LYRICS -> getLyrics(args.optString("title"), args.optString("artist"))
            SEARCH_ARTISTS -> searchEntities(args.optString("query"), CollectionKind.ARTIST)
            SEARCH_ALBUMS -> searchEntities(args.optString("query"), CollectionKind.ALBUM)
            SEARCH_PLAYLISTS -> searchEntities(args.optString("query"), CollectionKind.PLAYLIST)
            GET_TRACKS -> getTracks(args.optString("type"), args.optString("name"), args.optString("by"))
            CREATE_PLAYLIST -> createPlaylist(args)
            ADD_TO_YT -> addPlaylistToYt(args.optString("name"))
            else -> JSONObject().put("error", "alat tidak dikenal: $name")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        JSONObject().put("error", "gagal: " + (e.message ?: e.javaClass.simpleName))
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
        const val SEARCH_LYRICS = "search_lyrics"
        const val CHECK_LYRICS = "check_lyrics"
        const val GET_LYRICS = "get_lyrics"
        const val SEARCH_ARTISTS = "search_artists"
        const val SEARCH_ALBUMS = "search_albums"
        const val SEARCH_PLAYLISTS = "search_playlists"
        const val GET_TRACKS = "get_collection_tracks"
        const val CREATE_PLAYLIST = "create_playlist"
        const val ADD_TO_YT = "add_playlist_to_youtube_music"

        const val MAX_PLAYLIST_SONGS = 30
        const val MAX_SEEN = 300

        const val MAX_LYRIC_CANDIDATES = 6
        const val LYRIC_TIMEOUT_MS = 25_000L
        const val MAX_LYRICS_CHARS = 4000
        val WORD = Regex("[\\p{L}\\p{N}]+")
    }
}
