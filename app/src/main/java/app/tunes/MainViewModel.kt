package app.tunes

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.tunes.data.Backup
import app.tunes.data.BackupArtist
import app.tunes.data.BackupData
import app.tunes.data.BackupFormatException
import app.tunes.data.DownloadEntry
import app.tunes.data.ArtistPhotoStore
import app.tunes.data.DownloadedCollection
import app.tunes.data.HistoryEntry
import app.tunes.data.OlyunoSyncStatus
import app.tunes.data.StatArtist
import app.tunes.data.toStats
import app.tunes.innertube.AccountInfo
import app.tunes.innertube.CollectionKind
import app.tunes.innertube.CollectionRef
import app.tunes.innertube.SearchResults
import app.tunes.innertube.SongItem
import app.tunes.innertube.MixPlaylist
import app.tunes.innertube.AccountTab
import app.tunes.innertube.accountInfo
import app.tunes.innertube.refreshEmail
import app.tunes.innertube.isAuthError
import app.tunes.innertube.fallbackGenres
import app.tunes.innertube.genres
import app.tunes.innertube.isLocal
import app.tunes.innertube.isLocalId
import app.tunes.innertube.CollectionData
import app.tunes.innertube.CollectionInfo
import app.tunes.innertube.loadCollection
import app.tunes.innertube.quickPicks
import app.tunes.innertube.trendingSongs
import app.tunes.innertube.NewRelease
import app.tunes.innertube.SimilarArtists
import app.tunes.innertube.pickQuickGenres
import app.tunes.innertube.artistPhoto
import app.tunes.innertube.artistRef
import app.tunes.innertube.setSubscribe
import app.tunes.innertube.fetchSubscribedArtists
import app.tunes.innertube.newReleases
import app.tunes.innertube.similarArtists
import app.tunes.innertube.searchAll
import app.tunes.innertube.searchSuggestions
import kotlinx.coroutines.delay
import app.tunes.lyrics.LyricsSource
import app.tunes.lyrics.kindOrNull
import app.tunes.lyrics.LyricsState
import app.tunes.lyrics.TranslationState
import app.tunes.player.EqState
import app.tunes.player.PlayerConnection
import app.tunes.player.PlayerState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import app.tunes.i18n.t
import app.tunes.i18n.failMessage
import app.tunes.i18n.userMessage

sealed interface DeviceSongsState {
    data object Loading : DeviceSongsState
    data object Error : DeviceSongsState
    data class Loaded(val songs: List<SongItem>) : DeviceSongsState
}

sealed interface CollectionState {
    data object Loading : CollectionState
    /** [empty] = koleksi memang kosong (bukan gagal), jadi tampil sebagai keadaan kosong tanpa tombol coba lagi. */
    data class Error(val message: String, val empty: Boolean = false) : CollectionState
    data class Loaded(
        val songs: List<SongItem>,
        val info: CollectionInfo = CollectionInfo(),
        val playlists: List<CollectionRef> = emptyList(),
    ) : CollectionState
}

sealed interface RecognizeState {
    data object Idle : RecognizeState
    data object Listening : RecognizeState
    data object NotFound : RecognizeState
    /** [scores] sejajar dengan [songs] (persen kecocokan, tertinggi di atas). */
    data class Found(val track: app.tunes.recognize.RecognizedTrack, val songs: List<SongItem>, val scores: List<Int>) : RecognizeState
    data class Error(val message: String) : RecognizeState
}

sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState
    data class Error(val message: String) : SearchState
    /** Pencarian selesai tapi tidak ada yang cocok untuk [query]. */
    data class Empty(val query: String) : SearchState
    /**
     * [fixed] != null: hasil untuk kata hasil koreksi, [original] = yang diketik user.
     * [fromCache]: hasil diambil dari cache sesi ini (tanpa permintaan jaringan).
     */
    data class Results(
        val results: SearchResults,
        val fixed: String? = null,
        val original: String? = null,
        val fromCache: Boolean = false,
    ) : SearchState
}

// Cari lagu: berapa kandidat teratas yang dicocokkan ke lirik asli, dari sumber mana saja, dan batasnya.
/** Bagian "Mirip dengan" di Beranda: maksimal tiga, dicoba dari beberapa artis acak karena tidak semua punya artis mirip. */
/** Lagu yang diputar di perangkat dalam rentang ini selalu tampil di depan Terakhir dilihat, walau riwayat akun belum memuatnya. */
private const val RECENT_LOCAL_WINDOW_MS = 24L * 60 * 60 * 1000
private const val MAX_SIMILAR_SECTIONS = 3
private const val SIMILAR_CANDIDATES = 5

/** "Rilis baru" di Beranda: dari berapa artis teratas rilisannya dicari, dan maksimal berapa kartu yang tampil. */
private const val NEW_RELEASE_ARTISTS = 8
private const val MAX_NEW_RELEASES = 16
private const val FIND_LYRIC_CANDIDATES = 10
private const val FIND_LYRIC_PARALLEL = 20
private const val FIND_LYRIC_TIMEOUT_MS = 4_500L
private val FIND_LYRIC_SOURCES = listOf(
    LyricsSource.Lrclib,
    LyricsSource.LyricsPlus,
    LyricsSource.BetterLyrics,
    LyricsSource.BiniLyrics,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(appContext: Application) : AndroidViewModel(appContext) {

    private val container = (appContext as OlyunoApp).container
    private val innerTube = container.innerTube
    private val repo = container.songs

    private val connection = PlayerConnection(appContext, viewModelScope) { id ->
        id.isLocalId() ||
            container.downloads.entries.value.any { it.done && it.song.videoId == id }
    }
    val player: StateFlow<PlayerState> = connection.state

    /** Posisi lagu (ms), dipisah dari [player] supaya tick 500 ms tidak merekomposisi seluruh layar. */
    val position: StateFlow<Long> = connection.position

    // ---------------------------------------------------------------- search
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _search = MutableStateFlow<SearchState>(SearchState.Idle)
    val search: StateFlow<SearchState> = _search.asStateFlow()

    private var searchJob: Job? = null

    // Saran pencarian saat mengetik (dari YouTube Music).
    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()
    private var suggestJob: Job? = null
    private val suggestCache = HashMap<String, List<String>>()

    private fun updateSuggestions(q: String) {
        suggestJob?.cancel()
        val t = q.trim()
        if (t.isEmpty()) {
            _suggestions.value = emptyList()
            return
        }
        suggestCache[t.lowercase()]?.let {
            _suggestions.value = it
            return
        }
        suggestJob = viewModelScope.launch {
            // Tunggu sebentar: tidak mengirim permintaan untuk tiap huruf yang diketik cepat.
            delay(250)
            val list = try {
                innerTube.searchSuggestions(t)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
            if (list.isNotEmpty()) suggestCache[t.lowercase()] = list
            _suggestions.value = list
        }
    }

    fun onQueryChange(q: String) {
        _query.value = q
        updateSuggestions(q)
        // Kolom dikosongkan -> kembali ke tampilan awal (riwayat terakhir diputar).
        if (q.isBlank()) {
            searchJob?.cancel()
            _search.value = SearchState.Idle
        }
    }

    fun submitSearch() {
        val q = _query.value.trim()
        if (q.isEmpty()) return
        container.searchHistory.add(q)
        runSearch(q)
    }

    // Cache hasil cari selama sesi (kata kunci huruf kecil -> hasil), supaya cari ulang langsung tampil.
    private val searchCache = HashMap<String, SearchResults>()

    // Lagu tambahan untuk filter "Lagu" (gulir sampai bawah = muat lagi).
    private val _moreSongs = MutableStateFlow<List<SongItem>>(emptyList())
    val moreSongs: StateFlow<List<SongItem>> = _moreSongs.asStateFlow()
    private val _moreLoading = MutableStateFlow(false)
    val moreLoading: StateFlow<Boolean> = _moreLoading.asStateFlow()
    private val _moreDone = MutableStateFlow(false)
    val moreDone: StateFlow<Boolean> = _moreDone.asStateFlow()
    private var morePage = 0
    private var moreJob: Job? = null

    private fun resetMoreSongs() {
        moreJob?.cancel()
        _moreSongs.value = emptyList()
        _moreLoading.value = false
        _moreDone.value = false
        morePage = 0
    }

    /** Muat lagi untuk filter Lagu: tiap panggilan satu halaman tambahan, maksimal 3 halaman. */
    fun loadMoreSongs() {
        val s = _search.value as? SearchState.Results ?: return
        if (_moreLoading.value || _moreDone.value) return
        val base = s.fixed ?: s.original ?: _query.value.trim()
        if (base.isEmpty()) return
        val suffixes = listOf("lagu", "terbaik", "official")
        if (morePage >= suffixes.size) { _moreDone.value = true; return }
        val suffix = suffixes[morePage]
        moreJob = viewModelScope.launch {
            _moreLoading.value = true
            try {
                val known = (s.results.top.filterIsInstance<app.tunes.innertube.SearchHit.Track>().map { it.song } + s.results.songs + _moreSongs.value)
                    .map { it.videoId }.toHashSet()
                val extra = innerTube.search("$base $suffix").filter { known.add(it.videoId) }
                _moreSongs.value = _moreSongs.value + extra
                morePage++
                if (extra.isEmpty() || morePage >= suffixes.size) _moreDone.value = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _moreDone.value = true
            } finally {
                _moreLoading.value = false
            }
        }
    }

    private fun lev(a: String, b: String): Int {
        val d = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = d[0]; d[0] = i
            for (j in 1..b.length) {
                val tmp = d[j]
                d[j] = minOf(d[j] + 1, d[j - 1] + 1, prev + if (a[i - 1] == b[j - 1]) 0 else 1)
                prev = tmp
            }
        }
        return d[b.length]
    }

    /** Salah ketik: cari kandidat terdekat dari saran YouTube Music + riwayat pencarian. Null kalau tidak ada yang mirip. */
    private suspend fun correctionFor(q: String): String? {
        val n = q.lowercase().trim()
        val pool = try { innerTube.searchSuggestions(q) } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() } +
            container.searchHistory.items.value
        val limit = maxOf(1, n.length / 4)
        var best: String? = null
        var bd = Int.MAX_VALUE
        for (cand in pool) {
            val c = cand.lowercase().trim()
            // Bandingkan dengan seluruh saran dan dengan tiap kata di dalamnya.
            for (part in listOf(c) + c.split(' ')) {
                if (part.length < 3 || part == n) continue
                val d = lev(n, part)
                if (d < bd) { bd = d; best = cand.trim() }
            }
        }
        return if (bd in 1..limit) best else null
    }

    private fun runSearch(q: String, correct: Boolean = true) {
        suggestJob?.cancel()
        _suggestions.value = emptyList()
        searchJob?.cancel()
        resetMoreSongs()
        searchJob = viewModelScope.launch {
            val key = (if (correct) "" else "!") + q.lowercase()
            val cached = searchCache[key]
            if (cached != null) {
                _search.value = SearchState.Results(cached, fromCache = true)
                return@launch
            }
            _search.value = SearchState.Loading
            _search.value = try {
                val results = innerTube.searchAll(q)
                if (!results.isEmpty) {
                    searchCache[key] = results
                    SearchState.Results(results)
                } else {
                    val fixed = if (correct) correctionFor(q) else null
                    val fixedResults = fixed?.let { innerTube.searchAll(it) }
                    if (fixed != null && fixedResults != null && !fixedResults.isEmpty) {
                        searchCache[key] = fixedResults
                        SearchState.Results(fixedResults, fixed = fixed, original = q)
                    } else SearchState.Empty(q)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SearchState.Error(e.userMessage("Gagal mencari"))
            }
        }
    }

    /** Cari lagu sekali jalan (tanpa mengubah state Pencarian); dipakai halaman Pilih lagu di alur Buat poster. */
    suspend fun searchSongsOnce(q: String): List<SongItem> = innerTube.search(q)

    /** "Cari '<kata>' saja": cari persis yang diketik, tanpa koreksi. */
    fun searchLiteral(q: String) {
        _query.value = q
        runSearch(q.trim(), correct = false)
    }

    /** Hapus semua riwayat pencarian (tombol Hapus semua di tab Cari). */
    fun clearAllSearchHistory() = container.searchHistory.clear()

    /** Riwayat kata kunci pencarian, terbaru di depan. */
    val searchHistory: StateFlow<List<String>> = container.searchHistory.items

    /** Ketuk salah satu riwayat: isi kolom lalu langsung cari. */
    fun searchFromHistory(q: String) {
        _query.value = q
        submitSearch()
    }

    fun removeSearchHistory(q: String) = container.searchHistory.remove(q)

    /** Saklar "Simpan riwayat pencarian" (halaman Pemutaran > Privasi). */
    val recordSearchHistory: StateFlow<Boolean> = container.searchHistory.recording
    fun setRecordSearchHistory(on: Boolean) = container.searchHistory.setRecording(on)

    // ------------------------------------------------ Cari lagu (lewat suara)
    // Terpisah dari state pencarian biasa supaya kolom Cari di tab Cari tidak ikut berubah.
    // ------------------------------------------------------------- pengenal lagu
    private val musicRecognizer = app.tunes.recognize.MusicRecognizer()
    private val _recognizeState = MutableStateFlow<RecognizeState>(RecognizeState.Idle)
    val recognizeState: StateFlow<RecognizeState> = _recognizeState.asStateFlow()
    private val _recognizeLevel = MutableStateFlow(0f)
    val recognizeLevel: StateFlow<Float> = _recognizeLevel.asStateFlow()
    private var recognizeJob: Job? = null

    /** Dengarkan musik di sekitar lalu kenali. Pemanggil sudah memastikan izin mikrofon. */
    fun startRecognize() {
        if (recognizeJob?.isActive == true) return
        // Lagu Olyuno sendiri dijeda supaya tidak ikut terekam.
        if (connection.state.value.isPlaying) connection.togglePlay()
        _recognizeState.value = RecognizeState.Listening
        recognizeJob = viewModelScope.launch {
            _recognizeState.value = try {
                val track = musicRecognizer.recognize { _recognizeLevel.value = it }
                if (track == null) {
                    RecognizeState.NotFound
                } else {
                    val songs = try {
                        innerTube.searchTyped("${track.title} ${track.artist}".trim())
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        emptyList()
                    }
                    // Judul yang sama sering muncul dua kali: trek album (sampul album, seperti yang dikenali) dan klip
                    // videonya. Klip diberi pengurang 6 poin saat mengurutkan supaya trek album menang kalau skornya seri.
                    val ranked = songs.map { (s, video) ->
                        Triple(s, app.tunes.recognize.MatchScore.score(track.title, track.artist, s.title, s.artist), video)
                    }.sortedByDescending { it.second - if (it.third) 6 else 0 }.take(5).map { it.first to it.second }
                    RecognizeState.Found(track, ranked.map { it.first }, ranked.map { it.second })
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: app.tunes.recognize.MicUnavailableException) {
                RecognizeState.Error(t("Mikrofon sedang tidak bisa dipakai"))
            } catch (e: java.io.IOException) {
                RecognizeState.Error(t("Gagal menghubungi, periksa koneksi lalu coba lagi"))
            } catch (e: Exception) {
                RecognizeState.Error(t("Pengenalan lagu gagal, coba lagi"))
            }
            _recognizeLevel.value = 0f
        }
    }

    /** Hentikan rekaman yang sedang berjalan; hasil yang sudah tampil dibiarkan. */
    fun stopRecognize() {
        recognizeJob?.cancel()
        recognizeJob = null
        _recognizeLevel.value = 0f
        if (_recognizeState.value == RecognizeState.Listening) _recognizeState.value = RecognizeState.Idle
    }

    fun clearRecognize() {
        stopRecognize()
        _recognizeState.value = RecognizeState.Idle
    }

    private val _findState = MutableStateFlow<SearchState>(SearchState.Idle)
    val findState: StateFlow<SearchState> = _findState.asStateFlow()
    private var findJob: Job? = null

    /**
     * Cari lagu dari teks hasil kenali suara. [alternatives] = tebakan lain dari pengenal suara (kalau ada).
     * Langkah: cari dengan beberapa versi kueri lalu gabungkan peringkatnya, buang cover / karaoke / remix
     * dari atas, lalu cocokkan teks dengan lirik asli kandidat teratas supaya salah dengar kecil tetap ketemu.
     */
    fun findSongByText(q: String, alternatives: List<String> = emptyList()) {
        val text = q.trim()
        if (text.isEmpty()) return
        findJob?.cancel()
        findJob = viewModelScope.launch {
            _findState.value = SearchState.Loading
            _findState.value = try {
                val songs = rankFindResults(text, alternatives)
                if (songs.isEmpty()) SearchState.Empty(text)
                else SearchState.Results(SearchResults(emptyList(), songs, emptyList(), emptyList(), emptyList()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SearchState.Error(e.userMessage("Gagal mencari"))
            }
        }
    }

    private suspend fun rankFindResults(primary: String, alternatives: List<String>): List<SongItem> = coroutineScope {
        val heards = (listOf(primary) + alternatives.map { it.trim() })
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .take(3)
        val queries = buildList {
            add(primary)
            add("$primary lirik")
            heards.drop(1).forEach { add(it) }
        }.distinct().take(4)

        // 1) Beberapa kueri sekaligus; lagu yang muncul tinggi di beberapa kueri mendapat skor lebih besar.
        val outcomes = queries.map { q -> async { runCatching { innerTube.searchAll(q) } } }.awaitAll()
        if (outcomes.all { it.isFailure }) throw outcomes.first().exceptionOrNull() ?: java.io.IOException("search failed")
        val fused = LinkedHashMap<String, Double>()
        val byId = HashMap<String, SongItem>()
        val heardLower = primary.lowercase()
        outcomes.forEach { outcome ->
            val r = outcome.getOrNull() ?: return@forEach
            val list = (r.top.filterIsInstance<app.tunes.innertube.SearchHit.Track>().map { it.song } + r.songs)
                .distinctBy { it.videoId }
            list.take(12).forEachIndexed { rank, song ->
                byId.putIfAbsent(song.videoId, song)
                fused[song.videoId] = (fused[song.videoId] ?: 0.0) + 1.0 / (rank + 3)
            }
        }
        if (byId.isEmpty()) return@coroutineScope emptyList()
        // Versi cover / karaoke / remix / live diturunkan, kecuali memang itu yang diucapkan.
        val noise = listOf("cover", "karaoke", "instrumental", "remix", "live", "sped up", "slowed", "nightcore", "8d", "reaction")
        val maxFused = fused.values.maxOrNull() ?: 1.0
        val base = fused.mapValues { (id, v) ->
            val title = byId[id]!!.title.lowercase()
            val penalty = if (noise.any { it in title && it !in heardLower }) 0.6 else 1.0
            v / maxFused * penalty
        }
        val ordered = base.entries.sortedByDescending { it.value }.map { it.key }

        // 2) Cocokkan dengan lirik asli 10 kandidat teratas, dari semua sumber lirik sekaligus (LRCLIB, Lyrics Plus,
        //    Better Lyrics, BiniLyrics). Nilai tertinggi dari sumber mana pun dipakai, jadi lagu yang liriknya
        //    cuma ada di satu sumber tetap terdeteksi. Semaphore membatasi permintaan jaringan yang berjalan bersamaan.
        val top = ordered.take(FIND_LYRIC_CANDIDATES)
        val gate = Semaphore(FIND_LYRIC_PARALLEL)
        val sims = top.map { id ->
            async { id to bestLyricSimilarity(heards, byId[id]!!, gate) }
        }.awaitAll().toMap()
        val scored = top.sortedByDescending { id ->
            val sim = sims[id]
            0.4 * (base[id] ?: 0.0) + (if (sim != null) 0.6 * sim else 0.2)
        }
        (scored + ordered.drop(FIND_LYRIC_CANDIDATES)).map { byId[it]!! }
    }

    /** Kemiripan tertinggi dengan lirik [song] di antara semua sumber lirik; null kalau tak satu pun punya liriknya. */
    private suspend fun bestLyricSimilarity(heards: List<String>, song: SongItem, gate: Semaphore): Double? = coroutineScope {
        FIND_LYRIC_SOURCES.map { source ->
            async {
                gate.withPermit {
                    withTimeoutOrNull(FIND_LYRIC_TIMEOUT_MS) { lyricSimilarity(heards, song, source) }
                }
            }
        }.awaitAll().filterNotNull().maxOrNull()
    }

    /** Seberapa mirip teks yang terdengar dengan lirik lagu (0..1), atau null kalau lirik tidak ada. */
    private suspend fun lyricSimilarity(heards: List<String>, song: SongItem, source: LyricsSource): Double? {
        val state = container.lyrics.load(song, source)
        val ready = state as? LyricsState.Ready ?: return null
        val lyricTokens = tokenize(ready.lines.joinToString(" ") { it.text })
        if (lyricTokens.isEmpty()) return null
        val set = lyricTokens.toHashSet()
        val bigrams = lyricTokens.zipWithNext { a, b -> "$a $b" }.toHashSet()
        return heards.maxOf { h ->
            val ht = tokenize(h)
            if (ht.isEmpty()) return@maxOf 0.0
            val uni = ht.count { w -> w in set || (w.length >= 4 && set.any { near(it, w) }) }.toDouble() / ht.size
            if (ht.size < 2) uni
            else {
                val bi = ht.zipWithNext { a, b -> "$a $b" }
                val biCov = bi.count { it in bigrams }.toDouble() / bi.size
                0.6 * biCov + 0.4 * uni
            }
        }
    }

    private fun tokenize(x: String): List<String> =
        x.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }

    /** Kata dianggap sama kalau beda paling banyak satu huruf (salah dengar kecil). */
    private fun near(a: String, b: String): Boolean {
        if (a == b) return true
        if (kotlin.math.abs(a.length - b.length) > 1 || a.length < 4) return false
        var i = 0
        var j = 0
        var edits = 0
        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) { i++; j++; continue }
            if (++edits > 1) return false
            when {
                a.length > b.length -> i++
                a.length < b.length -> j++
                else -> { i++; j++ }
            }
        }
        return edits + (a.length - i) + (b.length - j) <= 1
    }

    // ------------------------------------------------ Olyuno AI
    /** Pesan obrolan Olyuno AI. fromUser=false = jawaban AI. */
    data class ChatMessage(val fromUser: Boolean, val text: String)

    val aiPrefs get() = container.aiPrefs
    /** Riwayat percakapan Olyuno AI (terbaru di atas). */
    val bedahHistory: StateFlow<List<app.tunes.data.BedahEntry>> get() = container.bedahHistory.entries

    /** Hasil pencarian lagu yang disebut AI di jawabannya (kunci = [app.tunes.ai.SongRef.key]). */
    sealed interface AiSongState {
        data object Loading : AiSongState
        data class Found(val song: SongItem) : AiSongState
        data object Missing : AiSongState
    }

    private val _aiSongs = MutableStateFlow<Map<String, AiSongState>>(emptyMap())
    val aiSongs: StateFlow<Map<String, AiSongState>> = _aiSongs.asStateFlow()

    /** Cari lagu yang disebut AI di YouTube Music. Aman dipanggil berulang: yang sudah ketemu / sedang dicari dilewati. */
    fun resolveAiSong(ref: app.tunes.ai.SongRef) {
        val key = ref.key
        val cur = _aiSongs.value[key]
        if (cur is AiSongState.Found || cur is AiSongState.Loading) return
        _aiSongs.update { it + (key to AiSongState.Loading) }
        viewModelScope.launch {
            val state: AiSongState = try {
                val results = innerTube.search(ref.title + " " + ref.artist)
                val t = ref.title.trim().lowercase()
                val best = results.firstOrNull { it.title.lowercase().contains(t) } ?: results.firstOrNull()
                if (best != null) AiSongState.Found(best) else AiSongState.Missing
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AiSongState.Missing
            }
            _aiSongs.update { it + (key to state) }
        }
    }

    /** Hasil pencarian artis / album / playlist yang disebut AI (kunci = [app.tunes.ai.EntityRef.key]). */
    sealed interface AiEntityState {
        data object Loading : AiEntityState
        data class Found(val ref: CollectionRef) : AiEntityState
        data object Missing : AiEntityState
    }

    private val _aiEntities = MutableStateFlow<Map<String, AiEntityState>>(emptyMap())
    val aiEntities: StateFlow<Map<String, AiEntityState>> = _aiEntities.asStateFlow()

    /**
     * Cari artis / album / playlist yang disebut AI di YouTube Music supaya kartunya bisa dibuka ke halaman aslinya.
     * Artis dan playlist boleh jatuh ke hasil pertama sejenis; album harus mirip judulnya (album salah lebih buruk daripada kosong).
     */
    fun resolveAiEntity(ref: app.tunes.ai.EntityRef) {
        val key = ref.key
        val cur = _aiEntities.value[key]
        if (cur is AiEntityState.Found || cur is AiEntityState.Loading) return
        _aiEntities.update { it + (key to AiEntityState.Loading) }
        viewModelScope.launch {
            val state: AiEntityState = try {
                val q = if (ref.kind == CollectionKind.ARTIST) ref.title else (ref.title + " " + ref.by).trim()
                val res = innerTube.searchAll(q)
                val pool = (res.top.filterIsInstance<app.tunes.innertube.SearchHit.Entity>().map { it.ref } + res.artists + res.albums + res.playlists)
                    .filter { it.kind == ref.kind }
                    .distinctBy { it.key }
                val t = ref.title.trim().lowercase()
                val byName = pool.firstOrNull { val n = it.title.trim().lowercase(); n.contains(t) || t.contains(n) }
                val best = byName ?: if (ref.kind == CollectionKind.ALBUM) null else pool.firstOrNull()
                if (best != null) AiEntityState.Found(best) else AiEntityState.Missing
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AiEntityState.Missing
            }
            _aiEntities.update { it + (key to state) }
        }
    }

    private val _chat = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chat: StateFlow<List<ChatMessage>> = _chat.asStateFlow()
    private val _chatBusy = MutableStateFlow(false)
    /** Kegiatan alat Olyuno AI yang sedang berjalan ("Mencari lagu", ...); null = tidak ada. */
    private val _aiStatus = MutableStateFlow<String?>(null)
    val aiStatus: StateFlow<String?> = _aiStatus.asStateFlow()
    val chatBusy: StateFlow<Boolean> = _chatBusy.asStateFlow()
    private val _chatError = MutableStateFlow<app.tunes.ai.AiErrorKind?>(null)
    val chatError: StateFlow<app.tunes.ai.AiErrorKind?> = _chatError.asStateFlow()
    /** ID percakapan yang sedang dibuka; null = obrolan baru yang belum ada pesan. */
    private val _convoId = MutableStateFlow<String?>(null)
    val convoId: StateFlow<String?> = _convoId.asStateFlow()
    private var chatJob: Job? = null
    /** Penanda jawaban terbaru: job lama yang dibatalkan tidak boleh mematikan status sibuk jawaban yang lebih baru. */
    private var answerGen = 0

    /** Permintaan dari luar halaman (menu lirik di layar pemutar): OlyunoRoot membuka halaman, lalu lagunya ditanyakan. */
    private val _lyricsAnalysisRequest = MutableStateFlow<SongItem?>(null)
    val lyricsAnalysisRequest: StateFlow<SongItem?> = _lyricsAnalysisRequest.asStateFlow()
    fun requestLyricsAnalysis(song: SongItem) { _lyricsAnalysisRequest.value = song }
    fun consumeLyricsAnalysisRequest() { _lyricsAnalysisRequest.value = null }

    private fun answerLang(): String =
        if (app.tunes.i18n.I18n.effective == app.tunes.i18n.AppLanguage.English) "English" else "Bahasa Indonesia"

    /** Obrolan baru dengan pertanyaan pembuka tentang [song] (dari menu lirik di layar pemutar). */
    fun askAboutPlayingSong(song: SongItem) {
        newChat()
        sendMessage(
            if (app.tunes.i18n.I18n.effective == app.tunes.i18n.AppLanguage.English) {
                "Explain the meaning of \"${song.title}\" by ${song.artist}."
            } else {
                "Jelaskan makna lagu \"${song.title}\" oleh ${song.artist}."
            },
        )
    }

    /** Kirim pertanyaan; percakapan dibuat otomatis pada pesan pertama. */
    fun sendMessage(text: String) {
        val q = text.trim()
        if (q.isEmpty() || _chatBusy.value) return
        container.badges.onAiAsked()
        if (_convoId.value == null) _convoId.value = java.util.UUID.randomUUID().toString()
        val isFirst = _chat.value.none { it.fromUser }
        _chat.value = _chat.value + ChatMessage(true, q)
        saveConversation()
        // Judul dibuat paralel dengan jawaban, langsung setelah pesan pertama (tidak menunggu jawaban Olyuno).
        if (isFirst) _convoId.value?.let { generateTitle(it, q) }
        answer()
    }

    /** Ulangi jawaban untuk pertanyaan terakhir yang gagal. */
    fun retryAnswer() {
        if (_chatBusy.value || _chat.value.lastOrNull()?.fromUser != true) return
        answer()
    }

    private fun answer() {
        val all = _chat.value
        val q = all.lastOrNull()?.takeIf { it.fromUser }?.text ?: return
        val history = all.dropLast(1).map { it.fromUser to it.text }
        val model = aiPrefs.model.value
        _chatError.value = null
        _chatBusy.value = true
        chatJob?.cancel()
        val gen = ++answerGen
        chatJob = viewModelScope.launch {
            // Jawaban dialirkan: pesan AI dibuat saat potongan pertama tiba, lalu teksnya diperbarui terus.
            // Sebelum itu (menunggu), UI menampilkan titik animasi.
            var streaming = false
            fun dropPartial() {
                if (streaming) {
                    val cur = _chat.value
                    if (cur.lastOrNull()?.fromUser == false) _chat.value = cur.dropLast(1)
                    streaming = false
                }
            }
            try {
                val reply = container.lyricsAnalyzer.chatStream(
                    aiPrefs.deviceId, aiPrefs.idOf(model), history, q, answerLang(),
                    tools = container.aiTools,
                    onStatus = { if (gen == answerGen) _aiStatus.value = it },
                    onReset = { if (isActive) dropPartial() },
                ) { partial ->
                    if (!isActive) return@chatStream // dibatalkan (obrolan diganti): jangan tulis ke obrolan lain
                    val cur = _chat.value
                    _chat.value = if (streaming && cur.lastOrNull()?.fromUser == false) {
                        cur.dropLast(1) + ChatMessage(false, partial)
                    } else {
                        streaming = true
                        cur + ChatMessage(false, partial)
                    }
                }
                val cur = _chat.value
                _chat.value = if (streaming && cur.lastOrNull()?.fromUser == false) {
                    cur.dropLast(1) + ChatMessage(false, reply)
                } else {
                    cur + ChatMessage(false, reply)
                }
                saveConversation()
            } catch (e: CancellationException) {
                throw e
            } catch (e: app.tunes.ai.AiException) {
                // Galat di tengah jalan: buang jawaban setengah jadi supaya "Coba lagi" bisa mengulang pertanyaannya.
                dropPartial()
                _chatError.value = e.kind
            } catch (e: Exception) {
                dropPartial()
                _chatError.value = app.tunes.ai.AiErrorKind.Server
            } finally {
                if (gen == answerGen) { _chatBusy.value = false; _aiStatus.value = null }
            }
        }
    }

    /**
     * Hentikan jawaban yang sedang diproses / dialirkan (tombol stop). Teks yang sudah tampil dipertahankan dan
     * disimpan; kalau belum ada potongan jawaban sama sekali, pertanyaan tetap ada dan bisa dikirim ulang.
     */
    fun stopAnswer() {
        if (!_chatBusy.value) return
        answerGen++
        chatJob?.cancel()
        _chatBusy.value = false
        _aiStatus.value = null
        saveConversation()
    }

    private fun saveConversation() {
        if (!aiPrefs.saveHistory.value) return
        val id = _convoId.value ?: return
        val msgs = _chat.value
        val entry = app.tunes.data.BedahEntry(
            id, fallbackTitle(msgs.firstOrNull { it.fromUser }?.text.orEmpty()), "", 0, null,
            aiPrefs.model.value.name, System.currentTimeMillis(), msgs.map { it.fromUser to it.text },
        )
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { container.bedahHistory.upsert(entry) }
    }

    /**
     * Judul sementara sampai judul dari model siap: sengaja kosong. UI menampilkan "Obrolan baru" untuk judul kosong
     * (lewat t(), jadi ikut bahasa aplikasi), dan judul ini juga jadi fallback kalau pembuatan judul gagal.
     */
    private fun fallbackTitle(@Suppress("UNUSED_PARAMETER") text: String): String = ""

    private val titling = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    /**
     * Minta Olyuno 1.0 membuat judul singkat dari pesan pertama pengguna, segera setelah pesan itu dikirim (paralel
     * dengan jawaban). Bahasa judul mengikuti pesan, default Inggris. Kalau gagal atau kosong, judulnya tetap
     * "Obrolan baru". Selalu memakai Olyuno 1.0, apa pun model yang dipilih.
     */
    private fun generateTitle(id: String, firstMessage: String) {
        if (!aiPrefs.saveHistory.value || !titling.add(id)) return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                if (container.bedahHistory.get(id)?.titled == true) return@launch
                val title = container.lyricsAnalyzer.chatTitle(
                    aiPrefs.deviceId, aiPrefs.idOf(app.tunes.data.AiModel.Olyuno10), firstMessage,
                )
                if (title != null) container.bedahHistory.setTitle(id, title)
            } finally {
                titling.remove(id)
            }
        }
    }

    /** Mulai obrolan kosong. */
    fun newChat() {
        chatJob?.cancel()
        _convoId.value = null
        _chat.value = emptyList()
        _chatBusy.value = false
        _aiStatus.value = null
        _chatError.value = null
    }

    /** Buka percakapan dari riwayat. */
    fun openConversation(e: app.tunes.data.BedahEntry) {
        chatJob?.cancel()
        _convoId.value = e.videoId
        _chat.value = e.chat.map { ChatMessage(it.first, it.second) }
        _chatBusy.value = false
        _aiStatus.value = null
        _chatError.value = null
    }

    fun deleteBedahEntry(id: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { container.bedahHistory.remove(id) }
    }

    fun clearBedahHistory() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { container.bedahHistory.clear() }
    }

    fun clearFind() {
        findJob?.cancel()
        _findState.value = SearchState.Idle
    }
    fun clearSearchHistory() = container.searchHistory.clear()

    // ---- Penyimpanan (halaman Pengaturan > Penyimpanan)
    val storage get() = container.storage
    val audioCacheLimitMb: StateFlow<Int> = container.storagePrefs.audioCacheLimitMb
    val downloadCollections = container.downloads.collections

    // ------------------------------------------------------- Pilihan cepat
    private val _quickPicks = MutableStateFlow<List<SongItem>?>(null)

    /** null = sedang memuat; kosong = gagal / tidak ada. */
    val quickPicks: StateFlow<List<SongItem>?> = _quickPicks.asStateFlow()

    private var quickJob: Job? = null

    /** Wilayah musik Beranda: dari lagu yang paling sering diputar; belum ada riwayat = negara perangkat. */
    private suspend fun refreshHomeRegions() {
        val taste = try {
            app.tunes.data.MusicRegion.fromTaste(repo.mostPlayed.first().filter { !it.videoId.isLocalId() }.take(40))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
        innerTube.homeRegions = taste.ifEmpty { listOf(app.tunes.data.MusicRegion.device(getApplication<Application>())) }
    }

    fun loadQuickPicks(force: Boolean = false) {
        if (!force && !_quickPicks.value.isNullOrEmpty()) return
        quickJob?.cancel()
        quickJob = viewModelScope.launch {
            _quickPicks.value = null
            // Benih acak dari 5 lagu terfavorit supaya tiap dibuka agak berbeda.
            refreshHomeRegions()
            val seed = repo.mostPlayed.first().filter { !it.videoId.isLocalId() }.take(5).randomOrNull()?.videoId
            _quickPicks.value = try {
                innerTube.quickPicks(seed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    // ------------------------------------------------------ Sedang trending
    private val _trending = MutableStateFlow<List<SongItem>?>(null)

    /** null = sedang memuat; kosong = gagal / tidak ada. */
    val trending: StateFlow<List<SongItem>?> = _trending.asStateFlow()

    private var trendingJob: Job? = null

    fun loadTrending(force: Boolean = false) {
        if (!force && !_trending.value.isNullOrEmpty()) return
        trendingJob?.cancel()
        trendingJob = viewModelScope.launch {
            _trending.value = null
            refreshHomeRegions()
            _trending.value = try {
                innerTube.trendingSongs()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    // --------------------------------------------------------------- Genre
    private val _genres = MutableStateFlow<List<CollectionRef>?>(null)

    /** null = sedang memuat. Selalu terisi setelahnya (cadangan lokal bila jaringan gagal). */
    val genres: StateFlow<List<CollectionRef>?> = _genres.asStateFlow()

    private var genresJob: Job? = null

    /** [force] = muat ulang dari awal (tampil kerangka dulu), urutan diacak lagi. */
    fun loadGenres(force: Boolean = false) {
        if (!force && _genres.value != null) return
        genresJob?.cancel()
        genresJob = viewModelScope.launch {
            if (force) _genres.value = null
            _genres.value = try {
                innerTube.genres().ifEmpty { fallbackGenres }.shuffled()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fallbackGenres.shuffled()
            }
        }
    }

    // ------------------------------------------------- Genre cepat (chip)
    private val _moods = MutableStateFlow(pickQuickGenres())

    /** Chip genre cepat di bawah sapaan: dipilih acak dari kumpulan yang lebih besar, diacak lagi saat Beranda dimuat ulang. */
    val moods: StateFlow<List<CollectionRef>> = _moods.asStateFlow()

    fun onGenreOpened(g: CollectionRef) = container.badges.onGenreOpened(g.browseId ?: g.title)

    fun shuffleMoods() {
        _moods.value = pickQuickGenres(previous = _moods.value)
    }

    // ------------------------------------------------------ Mirip dengan
    private val _similar = MutableStateFlow<List<SimilarArtists>?>(null)

    /** null = belum dimuat; kosong = tidak ada (belum ada riwayat putar / gagal). Maks. [MAX_SIMILAR_SECTIONS] bagian, berurutan. */
    val similar: StateFlow<List<SimilarArtists>?> = _similar.asStateFlow()

    private var similarJob: Job? = null

    /**
     * Pilih beberapa artis acak dari yang paling sering diputar, lalu ambil artis yang mirip dengannya.
     * Saat dimuat ulang, bagian lama tetap tampil sampai yang baru siap.
     */
    fun loadSimilar(force: Boolean = false) {
        if (!force && _similar.value != null) return
        similarJob?.cancel()
        similarJob = viewModelScope.launch {
            _similar.value = try {
                val candidates = repo.plays(0L).first().toStats(12).artists
                    .filter { it.name.isNotBlank() }
                    .shuffled()
                    .take(SIMILAR_CANDIDATES)
                coroutineScope {
                    candidates.map { a ->
                        async {
                            try {
                                innerTube.similarArtists(a.name, a.thumbnail)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                null
                            }
                        }
                    }.awaitAll()
                }.filterNotNull().take(MAX_SIMILAR_SECTIONS)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    // ------------------------------------------------------ Rilis baru
    private val _newReleases = MutableStateFlow<List<NewRelease>?>(null)

    /** null = belum dimuat; kosong = tidak ada (belum ada riwayat putar / tidak ada rilisan baru / gagal). */
    val newReleases: StateFlow<List<NewRelease>?> = _newReleases.asStateFlow()

    private var newReleasesJob: Job? = null

    /**
     * Album / single / EP tahun ini (Januari-Februari: sejak tahun lalu) dari artis yang paling sering diputar.
     * Saat dimuat ulang, kartu lama tetap tampil sampai yang baru siap.
     */
    fun loadNewReleases(force: Boolean = false) {
        if (!force && _newReleases.value != null) return
        newReleasesJob?.cancel()
        newReleasesJob = viewModelScope.launch {
            _newReleases.value = try {
                val artists = repo.plays(0L).first().toStats(12).artists
                    .filter { it.name.isNotBlank() }
                    .take(NEW_RELEASE_ARTISTS)
                val now = java.util.Calendar.getInstance()
                val year = now.get(java.util.Calendar.YEAR)
                val minYear = if (now.get(java.util.Calendar.MONTH) <= java.util.Calendar.FEBRUARY) year - 1 else year
                coroutineScope {
                    artists.map { a ->
                        async {
                            try {
                                innerTube.newReleases(a.name, minYear, year + 1)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                emptyList()
                            }
                        }
                    }.awaitAll()
                }.flatten()
                    .distinctBy { it.ref.browseId }
                    .sortedByDescending { it.year } // stabil: dalam tahun yang sama, artis yang lebih sering diputar di depan
                    .take(MAX_NEW_RELEASES)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    private val _aiSuggestSeed = MutableStateFlow(kotlin.random.Random.nextInt())

    /** Benih acak untuk chip saran di kartu Olyuno AI Beranda: baru tiap aplikasi dibuka dan tiap Beranda dimuat ulang. */
    val aiSuggestSeed: StateFlow<Int> = _aiSuggestSeed.asStateFlow()

    private val _homeRefreshing = MutableStateFlow(false)

    /** true selama Beranda dimuat ulang lewat tombol muat ulang: semua bagian tampil sebagai skeleton shimmer. */
    val homeRefreshing: StateFlow<Boolean> = _homeRefreshing.asStateFlow()
    private var homeRefreshGen = 0

    /** Tombol muat ulang di Beranda: semua bagian dimuat ulang (genre ikut diacak). */
    fun refreshHome() {
        val gen = ++homeRefreshGen
        _homeRefreshing.value = true
        _aiSuggestSeed.value = kotlin.random.Random.nextInt()
        loadQuickPicks(force = true)
        loadTrending(force = true)
        loadGenres(force = true)
        shuffleMoods()
        loadSimilar(force = true)
        loadNewReleases(force = true)
        loadMixPlaylists()
        refreshStreak()
        refreshRecent()
        // Kerangka tampil sampai semua bagian selesai dimuat (paling sedikit sebentar supaya kilaunya terlihat, paling lama 20 detik).
        val jobs = listOfNotNull(quickJob, trendingJob, genresJob, similarJob, newReleasesJob, mixJob)
        viewModelScope.launch {
            val minShow = launch { delay(700) }
            withTimeoutOrNull(20_000L) { kotlinx.coroutines.joinAll(*jobs.toTypedArray()) }
            minShow.join()
            // Muat ulang yang lebih baru sudah dimulai: biarkan yang itu yang menutup kerangkanya.
            if (gen == homeRefreshGen) _homeRefreshing.value = false
        }
    }

    /** Tombol muat ulang di Cari: hasil pencarian yang sedang tampil dicari ulang; kalau tidak ada, riwayat akun dimuat ulang. */
    fun refreshSearch() {
        val q = _query.value.trim()
        if (q.isNotEmpty() && _search.value !is SearchState.Idle) runSearch(q) else refreshRecent()
    }

    // ------------------------------------------------------- lagu perangkat
    private val _deviceSongs = MutableStateFlow<DeviceSongsState>(DeviceSongsState.Loading)
    val deviceSongs: StateFlow<DeviceSongsState> = _deviceSongs.asStateFlow()
    private var deviceJob: Job? = null

    /** Muat ulang daftar lagu di perangkat (dipanggil setelah izin diberikan / halaman dibuka). */
    fun loadDeviceSongs() {
        deviceJob?.cancel()
        deviceJob = viewModelScope.launch {
            try {
                _deviceSongs.value = DeviceSongsState.Loaded(container.localSongs.load())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Daftar lama (kalau ada) tetap dipakai.
                if (_deviceSongs.value !is DeviceSongsState.Loaded) _deviceSongs.value = DeviceSongsState.Error
            }
        }
    }

    // ------------------------------------------- halaman koleksi (genre dll)
    private val _openCollection = MutableStateFlow<CollectionRef?>(null)
    val openCollection: StateFlow<CollectionRef?> = _openCollection.asStateFlow()

    private val _collection = MutableStateFlow<CollectionState>(CollectionState.Loading)
    val collection: StateFlow<CollectionState> = _collection.asStateFlow()

    private val collectionCache = HashMap<String, CollectionData>()
    private var collectionJob: Job? = null

    /** Kunci paket unduhan yang sedang dibuka dari halaman Diunduh (null = koleksi online biasa). */
    private var downloadedKey: String? = null

    /** Halaman genre cepat yang jadi asal playlist yang sedang dibuka, supaya Kembali pulang ke genre itu. */
    private var moodParent: CollectionRef? = null

    fun openCollection(ref: CollectionRef) {
        val current = _openCollection.value
        moodParent = if (current?.kind == CollectionKind.MOOD && ref.kind != CollectionKind.MOOD) current else null
        downloadedKey = null
        _openCollection.value = ref
        loadCollection(ref)
    }

    /**
     * Buka halaman artis dari namanya saja (mis. kartu "Andalanmu" / Statistik). Halaman langsung terbuka dengan
     * [thumbnail] sementara, lalu halaman artis aslinya dicari dan dimuat (foto dan lagu-lagu artis itu).
     */
    fun openArtist(name: String, thumbnail: String? = null) {
        openCollection(CollectionRef(CollectionKind.ARTIST, name, thumbnail = thumbnail))
    }

    /** Buka paket playlist/album yang sudah diunduh: tampilan sama, isinya dari penyimpanan (tanpa internet). */
    fun openDownloadedCollection(dc: DownloadedCollection) {
        collectionJob?.cancel()
        downloadedKey = dc.ref.key
        _openCollection.value = dc.ref
        _collection.value = downloadedState(dc)
    }

    /** Hanya lagu yang sudah selesai diunduh, urutan playlist asli dipertahankan. */
    private fun downloadedState(dc: DownloadedCollection): CollectionState {
        val done = container.downloads.entries.value.filter { it.done }.map { it.song.videoId }.toSet()
        val songs = dc.songs.filter { it.videoId in done }
        return if (songs.isEmpty()) CollectionState.Error(t("Belum ada lagu yang selesai diunduh"), empty = true)
        else CollectionState.Loaded(songs, dc.info)
    }

    private fun refreshDownloadedCollection() {
        val key = downloadedKey ?: return
        val dc = container.downloads.collections.value.firstOrNull { it.ref.key == key }
        if (dc == null) {
            // Paket dihapus saat halamannya terbuka.
            closeCollection()
            return
        }
        _collection.value = downloadedState(dc)
    }

    fun retryCollection() {
        val key = downloadedKey
        if (key != null) {
            refreshDownloadedCollection()
            return
        }
        _openCollection.value?.let { loadCollection(it) }
    }

    private fun loadCollection(ref: CollectionRef) {
        collectionJob?.cancel()
        collectionCache[ref.key]?.let {
            _collection.value = CollectionState.Loaded(it.songs, it.info, it.playlists)
            return
        }
        _collection.value = CollectionState.Loading
        collectionJob = viewModelScope.launch {
            _collection.value = try {
                val data = if (ref.kind == CollectionKind.MIX) {
                    val songs = container.sync.fetchMixSongs(ref.browseId.orEmpty()).orEmpty()
                    app.tunes.innertube.CollectionData(songs, CollectionInfo(thumbnail = ref.thumbnail))
                } else {
                    retryQuietly { innerTube.loadCollection(ref, container.account.cookie()) }
                }
                if (data.songs.isEmpty()) {
                    CollectionState.Error(t("Tidak ada lagu di sini"), empty = true)
                } else {
                    // Mix pribadi berubah-ubah, jadi tidak disimpan: dibuka lagi = isi terbaru dari akun.
                    if (ref.kind != CollectionKind.MIX) collectionCache[ref.key] = data
                    CollectionState.Loaded(data.songs, data.info, data.playlists)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                CollectionState.Error(e.userMessage("Gagal memuat"))
            }
        }
    }

    fun closeCollection() {
        collectionJob?.cancel()
        downloadedKey = null
        val parent = moodParent
        moodParent = null
        if (parent != null) {
            // Dari playlist di halaman genre: kembali ke genre itu (isinya sudah tersimpan di cache).
            _openCollection.value = parent
            loadCollection(parent)
            return
        }
        _openCollection.value = null
    }

    // --------------------------------------------------------------- library
    val liked: StateFlow<List<SongItem>> =
        repo.liked.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val history: StateFlow<List<SongItem>> =
        repo.history.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Lagu yang paling sering diputar (urut dari jumlah putar terbanyak). */
    val mostPlayed: StateFlow<List<SongItem>> =
        repo.mostPlayed.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Jumlah putar tiap lagu, untuk urutan "Paling sering diputar" di halaman daftar. */
    val playCounts: StateFlow<Map<String, Int>> =
        repo.playCounts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Pilihan urutan halaman daftar [key] (diingat antar sesi). */
    fun songSort(key: String): StateFlow<app.tunes.data.SongSort> = container.listSort.flow(key)

    fun setSongSort(key: String, sort: app.tunes.data.SongSort) = container.listSort.set(key, sort)

    // Playlist pintar (dari riwayat putar dan Disukai).
    val smartTop: StateFlow<List<SongItem>> =
        repo.smartTop.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val smartForgotten: StateFlow<List<SongItem>> =
        repo.smartForgotten.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val smartUnplayed: StateFlow<List<SongItem>> =
        repo.smartUnplayed.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val smartRecentLiked: StateFlow<List<SongItem>> =
        repo.smartRecentLiked.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val smartMorning: StateFlow<List<SongItem>> =
        repo.smartMorning.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val smartNight: StateFlow<List<SongItem>> =
        repo.smartNight.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Lagu yang sudah selesai diunduh sendiri (bukan bagian paket) tapi belum pernah diputar; yang terbaru diunduh dulu. */
    val smartDownloadedUnplayed: StateFlow<List<SongItem>> =
        kotlinx.coroutines.flow.combine(container.downloads.entries, repo.playCounts) { entries, counts ->
            entries
                .filter { it.done && it.standalone && (counts[it.song.videoId] ?: 0) == 0 }
                .sortedByDescending { it.addedAt }
                .map { it.song }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** "Dengarkan lagi": lagu yang dulu sering diputar tapi sudah lama tidak diputar. */
    val replay: StateFlow<List<SongItem>> =
        repo.replay.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val currentLiked: StateFlow<Boolean> = player
        .map { it.current?.videoId }
        .distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(false) else repo.isLiked(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun isLiked(videoId: String): kotlinx.coroutines.flow.Flow<Boolean> = repo.isLiked(videoId)

    fun clearHistory() {
        viewModelScope.launch { repo.clearHistory() }
    }

    /** Hapus satu lagu dari "Terakhir diputar" (tetap tersimpan kalau sudah disukai). */
    fun removeFromHistory(song: SongItem) {
        viewModelScope.launch { repo.removeFromHistory(song.videoId) }
    }

    fun toggleLike(song: SongItem) {
        viewModelScope.launch {
            val nowLiked = repo.toggleLike(song)
            // Sudah masuk: suka ikut tersimpan di akun YouTube Music (tanpa login tidak melakukan apa-apa).
            try {
                container.sync.pushLike(song.videoId, nowLiked)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reportSyncError(e, t("Belum tersimpan ke YouTube Music, akan dicoba lagi."))
            }
        }
    }

    val followedArtists: StateFlow<List<CollectionRef>> = container.followedArtists.artists

    /** Sudah login: daftar langganan akun jadi sumber kebenaran, cerminnya di perangkat disamakan. */
    fun refreshFollowed() {
        if (migratingFollows) return // jangan menimpa daftar lokal selagi artis lokal dikirim ke akun
        val cookie = container.account.cookie() ?: return
        viewModelScope.launch {
            try {
                container.followedArtists.replaceAll(innerTube.fetchSubscribedArtists(cookie))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // gagal: pakai cermin yang ada
            }
        }
    }

    @Volatile
    private var migratingFollows = false

    /**
     * Login pertama di sebuah akun: kirim artis yang diikuti secara lokal ke akun YouTube Music SEBELUM
     * [FollowedArtistStore.replaceAll] menimpa daftar lokal dengan langganan akun. Sekali per akun
     * ([AccountStore.followMigrated]). Satu artis gagal = dilewati dan tetap ada di daftar lokal.
     * Sesi ditolak (isAuthError) = berhenti tanpa replaceAll dan tanpa penanda, daftar lokal tidak disentuh.
     */
    private fun migrateLocalFollows(cookie: String, accountName: String) {
        if (container.account.followMigrated(accountName)) return
        val store = container.followedArtists
        val local = store.artists.value
        if (local.isEmpty()) {
            container.account.markFollowMigrated(accountName)
            return
        }
        migratingFollows = true
        viewModelScope.launch {
            try {
                val remote = innerTube.fetchSubscribedArtists(cookie)
                val remoteIds = remote.mapNotNull { it.browseId }.toHashSet()
                val remoteNames = remote.map { it.title.trim().lowercase() }.toHashSet()
                var sent = 0
                val failed = ArrayList<CollectionRef>()
                for (ref in local) {
                    if ((ref.browseId != null && ref.browseId in remoteIds) || ref.title.trim().lowercase() in remoteNames) continue
                    try {
                        val full = if (ref.browseId != null) ref else innerTube.artistRef(ref.title)?.let {
                            it.copy(title = ref.title, thumbnail = it.thumbnail ?: ref.thumbnail)
                        }
                        val id = full?.browseId
                        if (id == null) {
                            failed += ref
                        } else {
                            innerTube.setSubscribe(cookie, id, true)
                            sent++
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (e.isAuthError()) throw e
                        failed += ref
                    }
                    delay(400)
                }
                // Ambil ulang langganan akun (sekarang termasuk yang baru terkirim), baru timpa cermin lokal.
                val fresh = try {
                    innerTube.fetchSubscribedArtists(cookie)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (e.isAuthError()) throw e
                    null
                }
                if (fresh != null) {
                    store.replaceAll(fresh)
                    // Artis yang gagal terkirim jangan hilang dari daftar lokal.
                    failed.asReversed().forEach { store.add(it) }
                }
                container.account.markFollowMigrated(accountName)
                if (sent > 0) app.tunes.ui.SystemToast.show(t("%d artis diikuti dikirim ke YouTube Music.", sent))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Sesi ditolak / jaringan putus di tengah jalan: daftar lokal dibiarkan apa adanya, tanpa penanda.
            } finally {
                migratingFollows = false
            }
        }
    }

    /** Ikuti / berhenti ikuti. Login: lewat YouTube Music (innertube). Belum login: simpan lokal saja. */
    /** Muat lagu sebuah artis (pakai cache bila ada), lalu jalankan [block]. Dipakai menu per artis. */
    private fun withArtistSongs(ref: CollectionRef, block: (List<SongItem>) -> Unit) {
        viewModelScope.launch {
            try {
                val data = collectionCache[ref.key] ?: innerTube.loadCollection(ref, container.account.cookie())
                if (data.songs.isEmpty()) {
                    _messages.tryEmit(t("Tidak ada lagu dari artis ini."))
                    return@launch
                }
                collectionCache[ref.key] = data
                block(data.songs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.tryEmit(t("Gagal memuat lagu artis."))
            }
        }
    }

    fun shuffleArtist(ref: CollectionRef) = withArtistSongs(ref) { playList(it.shuffled(), 0) }

    fun queueArtist(ref: CollectionRef) = withArtistSongs(ref) {
        addAllToQueue(it)
        app.tunes.ui.SystemToast.show(t("Lagu %s ditambahkan ke antrean.", ref.title))
    }

    fun toggleFollow(ref: CollectionRef) {
        val store = container.followedArtists
        val follow = !store.isFollowing(ref)
        val cookie = container.account.cookie()
        if (cookie == null) {
            if (follow) store.add(ref) else store.remove(ref)
            return
        }
        viewModelScope.launch {
            try {
                val full = (if (ref.browseId != null) ref else innerTube.artistRef(ref.title)?.let {
                    it.copy(title = ref.title, thumbnail = it.thumbnail ?: ref.thumbnail)
                }) ?: run {
                    _messages.tryEmit(t("Artis ini belum bisa diikuti di YouTube Music."))
                    return@launch
                }
                val id = full.browseId ?: run {
                    _messages.tryEmit(t("Artis ini belum bisa diikuti di YouTube Music."))
                    return@launch
                }
                innerTube.setSubscribe(cookie, id, follow)
                if (follow) store.add(full) else store.remove(full)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reportSyncError(e, t("Gagal mengubah status ikuti di YouTube Music."))
            }
        }
    }

    /** Artis yang paling sering diputar (seluruh waktu), untuk bagian "Andalanmu" di Beranda. */
    val topArtists: StateFlow<List<StatArtist>> =
        repo.plays(0L).map { rows -> rows.toStats(12).artists }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Artis yang sudah dicari fotonya tapi tidak ketemu (sesi ini), supaya tidak dicari berulang. */
    private val photoMissed = MutableStateFlow<Set<String>>(emptySet())

    /**
     * Daftar "Andalanmu": artis yang sama dengan [topArtists], tapi gambarnya foto profil artis, bukan sampul lagu
     * terakhir. Sebelum fotonya ada gambarnya kosong (placeholder); sampul lagu hanya dipakai kalau foto artis tidak ketemu.
     */
    val anchorArtists: StateFlow<List<StatArtist>> =
        combine(topArtists, container.artistPhotos.photos, photoMissed) { artists, photos, missed ->
            artists.map { a ->
                val k = ArtistPhotoStore.key(a.name)
                a.copy(thumbnail = photos[k] ?: if (k in missed) a.thumbnail else null)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        // Lencana: jumlah love dan playlist dibaca dari data yang sudah ada.
        viewModelScope.launch { repo.liked.collect { container.badges.setLiked(it.size) } }
        viewModelScope.launch { container.playlists.playlists.collect { container.badges.setPlaylists(it.size) } }
        viewModelScope.launch {
            topArtists.collectLatest { artists ->
                val gate = Semaphore(4)
                coroutineScope {
                    artists.forEach { a ->
                        val k = ArtistPhotoStore.key(a.name)
                        if (k.isEmpty() || k in container.artistPhotos.photos.value || k in photoMissed.value) return@forEach
                        launch {
                            gate.withPermit {
                                val url = try {
                                    innerTube.artistPhoto(a.name)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    null
                                }
                                if (url != null) container.artistPhotos.put(a.name, url)
                                else photoMissed.update { it + k }
                            }
                        }
                    }
                }
            }
        }
    }

    /** Log putaran sejak [from] (ms), terbaru di depan, untuk halaman Statistik. */
    fun playRows(from: Long) = repo.plays(from)

    /** Riwayat lengkap beserta waktu putarnya (untuk halaman Riwayat lagu). */
    val historyEntries: StateFlow<List<HistoryEntry>> =
        repo.historyEntries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ----------------------------------------------------------------- akun
    /** null = belum masuk. */
    val account: StateFlow<AccountInfo?> = container.account.account

    /** Nama tampilan buatan pengguna (null = nama asli akun). */
    val customAccountName: StateFlow<String?> = container.account.customName

    /**
     * Akun untuk ditampilkan: sama dengan [account] tapi namanya diganti nama kustom bila ada. Hanya untuk tampilan;
     * logika sinkronisasi tetap memakai [account] (nama asli).
     */
    val shownAccount: StateFlow<AccountInfo?> = kotlinx.coroutines.flow.combine(
        container.account.account,
        container.account.customName,
        container.account.customPhoto,
    ) { acc, custom, photo ->
        var shown = acc
        if (shown != null && custom != null) shown = shown.copy(name = custom)
        if (shown != null && photo != null) shown = shown.copy(photoUrl = android.net.Uri.fromFile(java.io.File(photo)).toString())
        shown
    }.stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, container.account.account.value)

    fun setAccountName(name: String) = container.account.setCustomName(name)

    /** Foto profil buatan pengguna (hanya di Olyuno); null = pakai foto asli akun. */
    val customAccountPhoto: StateFlow<String?> = container.account.customPhoto

    /**
     * Pakai gambar [uri] (dari pemilih foto) sebagai foto profil: dipotong persegi di tengah, diputar sesuai EXIF,
     * dikecilkan maksimal 512 px, lalu disimpan di penyimpanan internal app. Gagal = pesan singkat, foto lama tetap.
     */
    fun setAccountPhoto(uri: android.net.Uri) = saveProfilePhoto(uri) { container.account.setCustomPhoto(it) }

    /** Sama seperti [setAccountPhoto], untuk akun Olyuno (login Google). */
    fun setOlyunoPhoto(uri: android.net.Uri) = saveProfilePhoto(uri) { container.olyunoAuth.setCustomPhoto(it) }

    private fun saveProfilePhoto(uri: android.net.Uri, store: (String) -> Unit) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val saved = try {
                val resolver = ctx.contentResolver
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1024) sample *= 2
                val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
                val decoded = resolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, opts) }
                    ?: error("decode")
                val degrees = runCatching {
                    resolver.openInputStream(uri)?.use {
                        when (android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
                            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                            else -> 0f
                        }
                    } ?: 0f
                }.getOrDefault(0f)
                val side = minOf(decoded.width, decoded.height)
                val matrix = android.graphics.Matrix().apply {
                    postRotate(degrees)
                    if (side > 512) postScale(512f / side, 512f / side)
                }
                val out = android.graphics.Bitmap.createBitmap(
                    decoded, (decoded.width - side) / 2, (decoded.height - side) / 2, side, side, matrix, true,
                )
                // Nama unik per ganti foto supaya gambar lama di cache Coil tidak ikut tampil.
                val file = java.io.File(ctx.filesDir, "profile_photo_${System.currentTimeMillis()}.jpg")
                file.outputStream().use { out.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }
                file.absolutePath
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (saved != null) store(saved) else app.tunes.ui.SystemToast.show(t("Foto tidak bisa dipakai."))
        }
    }

    /** Kembali ke foto asli akun Google. */
    fun resetAccountPhoto() = container.account.setCustomPhoto(null)

    // ------------------------------------------------------------ akun Olyuno (login Google lewat Supabase)
    /** Akun Olyuno yang sedang masuk; null = belum. Terpisah dari akun YouTube Music di atas. */
    val olyunoUser: StateFlow<app.tunes.data.OlyunoUser?> = container.olyunoAuth.user

    /** Nama / foto buatan pengguna untuk akun Olyuno (null = pakai yang asli dari Google). */
    val olyunoCustomName: StateFlow<String?> = container.olyunoAuth.customName
    val olyunoCustomPhoto: StateFlow<String?> = container.olyunoAuth.customPhoto

    /** Akun Olyuno untuk ditampilkan: nama dan foto kustom menggantikan yang asli. Hanya tampilan. */
    val shownOlyunoUser: StateFlow<app.tunes.data.OlyunoUser?> = kotlinx.coroutines.flow.combine(
        container.olyunoAuth.user,
        container.olyunoAuth.customName,
        container.olyunoAuth.customPhoto,
    ) { u, name, photo ->
        var shown = u
        if (shown != null && name != null) shown = shown.copy(name = name)
        if (shown != null && photo != null) shown = shown.copy(photoUrl = android.net.Uri.fromFile(java.io.File(photo)).toString())
        shown
    }.stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, container.olyunoAuth.user.value)

    fun setOlyunoName(name: String) = container.olyunoAuth.setCustomName(name)

    fun resetOlyunoPhoto() = container.olyunoAuth.setCustomPhoto(null)

    /** Masuk ke akun Olyuno dengan Google. [activityContext] harus Context Activity; [done] dipanggil di thread utama. */
    fun signInOlyuno(
        activityContext: android.content.Context,
        onPicked: () -> Unit = {},
        done: (app.tunes.data.SignInOutcome) -> Unit,
    ) {
        viewModelScope.launch {
            val outcome = container.olyunoAuth.signIn(activityContext, onPicked)
            done(outcome)
            // Baru masuk: ambil data yang tersimpan di akun (kalau ada), gabungkan, lalu simpan hasilnya.
            if (outcome == app.tunes.data.SignInOutcome.Success) syncOlyuno(pull = true)
        }
    }

    fun signOutOlyuno(activityContext: android.content.Context) {
        viewModelScope.launch {
            // Simpan dulu data akun ini ke server. Gagal (offline dll.) tidak menghalangi keluar: data tetap di perangkat
            // dan diamankan lagi saat pindah ke akun lain.
            runCatching {
                kotlinx.coroutines.withTimeout(15_000) {
                    olyunoSyncLock.withLock {
                        val uid = container.olyunoAuth.user.value?.id
                        // Hanya kalau data lokal memang milik akun ini dan sudah lengkap diambil dari server.
                        if (uid != null && container.olyunoSync.lastUid() == uid && !container.olyunoSync.needPull()) {
                            uploadOlyunoIfChanged()
                            syncPostersQuietly()
                        }
                    }
                }
            }
            container.olyunoAuth.signOut(activityContext)
            container.olyunoSync.reset()
            _olyunoSyncStatus.value = OlyunoSyncStatus()
        }
    }

    private val olyunoSyncLock = kotlinx.coroutines.sync.Mutex()
    private val posterCloud = app.tunes.ui.PosterCloud(container.olyunoAuth)

    /** Samakan poster dengan akun Olyuno. Gagal = diam (dicoba lagi pada sinkron berikutnya). */
    private suspend fun syncPostersQuietly() {
        try {
            posterCloud.sync(getApplication())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
        }
    }
    private val _olyunoSyncStatus = MutableStateFlow(OlyunoSyncStatus(false, container.olyunoSync.lastOk()))

    /** Status sinkron akun Olyuno: sedang jalan atau tidak, dan kapan terakhir berhasil (tidak lagi ditampilkan di tab Anda). */
    val olyunoSyncStatus: StateFlow<app.tunes.data.OlyunoSyncStatus> = _olyunoSyncStatus.asStateFlow()
    private val EXPORTED_AT = Regex("\"exportedAt\":\\d+")

    /**
     * Simpan data penting ke akun Olyuno (masuk dengan Google). [pull] = ambil dulu data akun dan gabungkan ke data
     * lokal (saat baru masuk dan saat aplikasi dibuka); lalu kirim data lokal kalau isinya berubah sejak terakhir.
     * Tanpa akun Olyuno tidak melakukan apa-apa. Gagal (offline, dll.) = diam, dicoba lagi lain waktu.
     *
     * Ganti akun = benar-benar ganti: masuk ke akun yang berbeda dari yang terakhir disinkronkan di perangkat ini
     * menyimpan data lokal akun lama sebagai cadangan di perangkat, mengosongkan data musik, lalu mengisinya dari akun
     * baru. Masuk lagi ke akun lama mengembalikan datanya dari server (digabung dengan cadangan perangkat).
     */
    fun syncOlyuno(pull: Boolean, announce: Boolean = false) {
        if (container.olyunoAuth.user.value == null) return
        viewModelScope.launch {
            olyunoSyncLock.withLock {
                val uid = container.olyunoAuth.user.value?.id ?: return@withLock
                val sync = container.olyunoSync
                val known = sync.lastUid()
                val switching = known != null && known != uid
                if (known == null) sync.setLastUid(uid)
                _olyunoSyncStatus.value = _olyunoSyncStatus.value.copy(running = true)
                var failure: String? = null
                try {
                    var remote: String? = null
                    var haveRemote = false
                    if (switching) {
                        // Ambil dan periksa data akun baru dulu; gagal di sini = belum ada yang diubah.
                        remote = sync.fetch()
                        haveRemote = true
                        remote?.let { Backup.parse(it) }
                        sync.pending(uid)?.let { Backup.parse(it) }
                        // Simpan data akun lama di perangkat sebelum data musik dikosongkan.
                        sync.savePending(known!!, buildOlyunoBackupJson())
                        clearLocalMusicData()
                        sync.setLastUid(uid)
                        sync.reset()
                        sync.setNeedPull(true)
                    }
                    if (pull || switching || sync.needPull()) {
                        val json = if (haveRemote) remote else sync.fetch()
                        json?.let { applyOlyunoBackup(Backup.parse(it)) }
                        sync.pending(uid)?.let { applyOlyunoBackup(Backup.parse(it)) }
                    }
                    uploadOlyunoIfChanged()
                    syncPostersQuietly()
                    sync.clearPending(uid)
                    sync.setNeedPull(false)
                    val now = System.currentTimeMillis()
                    sync.setLastOk(now)
                    _olyunoSyncStatus.value = _olyunoSyncStatus.value.copy(lastOkMs = now)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: java.io.IOException) {
                    // "fetch 404" / "upload 401" = server menolak; selain itu jaringan atau sesi.
                    val m = e.message.orEmpty()
                    failure = if (m.startsWith("fetch ") || m.startsWith("upload ")) {
                        t("Gagal menyimpan ke akun. Coba lagi.")
                    } else {
                        t("Tidak ada koneksi.")
                    }
                } catch (e: Exception) {
                    failure = t("Gagal menyimpan ke akun. Coba lagi.")
                } finally {
                    _olyunoSyncStatus.value = _olyunoSyncStatus.value.copy(running = false)
                }
                // Otomatis (buka/tinggalkan aplikasi) diam; yang memberi kabar hanya ganti akun yang gagal.
                val f = failure
                if (f != null) {
                    if (announce || switching) _messages.tryEmit(f)
                } else if (announce) {
                    app.tunes.ui.SystemToast.show(t("Tersimpan ke akun."))
                }
            }
        }
    }

    /** Kirim data lokal ke akun kalau isinya berubah sejak pengiriman terakhir. Melempar IOException kalau gagal. */
    private suspend fun uploadOlyunoIfChanged() {
        val json = buildOlyunoBackupJson()
        val hash = json.replace(EXPORTED_AT, "").let { "${it.length}:${it.hashCode()}" }
        if (hash != container.olyunoSync.lastHash()) {
            container.olyunoSync.upload(json)
            container.olyunoSync.setLastHash(hash)
        }
    }

    /** Kosongkan semua data musik yang ikut sinkron (pengaturan, unduhan, dan akun YouTube Music tidak disentuh). */
    private suspend fun clearLocalMusicData() {
        repo.clearAll()
        container.playlists.clearAll()
        container.searchHistory.clear()
        container.followedArtists.replaceAll(emptyList())
        container.lyricsOffsets.clear()
        container.streak.clearData()
        container.badges.clearData()
        container.bedahHistory.clear()
        app.tunes.ui.PosterGallery.clearLocal(getApplication())
    }

    /** Data yang disimpan ke akun Olyuno: format cadangan yang sama dengan Ekspor, log putaran dibatasi 20 ribu terbaru. */
    private suspend fun buildOlyunoBackupJson(): String = withContext(Dispatchers.Default) {
        val data = BackupData(
            repo.exportAll(),
            container.searchHistory.items.value,
            repo.exportPlays().sortedByDescending { it.playedAt }.take(20_000),
            container.playlists.exportAll(),
            container.streak.toBackup(),
            lyricsOffsets = container.lyricsOffsets.all.value,
            followedArtists = container.followedArtists.artists.value.map { BackupArtist(it.title, it.browseId, it.thumbnail) },
            deletedPlaylists = container.playlists.exportDeleted(),
            badges = container.badges.toBackup(),
            // Riwayat Olyuno AI hanya ikut kalau "Simpan riwayat" menyala.
            bedah = if (container.aiPrefs.saveHistory.value) container.bedahHistory.exportAll() else emptyList(),
            displayName = container.olyunoAuth.customName.value,
        )
        Backup.toJson(data)
    }

    /** Gabungkan data dari akun ke data lokal (tidak ada yang ditimpa; suka dan riwayat digabung). */
    private suspend fun applyOlyunoBackup(data: BackupData) {
        repo.mergeImported(data.songs)
        repo.mergePlays(data.plays)
        container.playlists.mergeImported(data.playlists, data.deletedPlaylists)
        container.searchHistory.mergeIn(data.searches)
        container.lyricsOffsets.mergeImported(data.lyricsOffsets)
        data.followedArtists.forEach { a ->
            container.followedArtists.add(
                app.tunes.innertube.CollectionRef(app.tunes.innertube.CollectionKind.ARTIST, a.title, a.browseId, thumbnail = a.thumbnail),
            )
        }
        if (!data.streakRejected) data.streak?.let { container.streak.importBackup(it) }
        data.badges?.let { container.badges.mergeBackup(it) }
        if (data.bedah.isNotEmpty() && container.aiPrefs.saveHistory.value) {
            withContext(Dispatchers.IO) { container.bedahHistory.mergeImported(data.bedah) }
        }
        // Nama buatan pengguna di perangkat ini tidak ditimpa.
        if (container.olyunoAuth.customName.value == null) data.displayName?.let { container.olyunoAuth.setCustomName(it) }
    }

    /** Dipanggil setelah login di WebView selesai; [done] menerima true kalau akun berhasil dibaca. */
    fun completeLogin(cookie: String, done: (Boolean) -> Unit) {
        viewModelScope.launch {
            val info = try {
                innerTube.accountInfo(cookie)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (info != null) {
                container.account.save(cookie, info)
                migrateLocalFollows(cookie, info.name)
                autoSyncNow()
            }
            done(info != null)
        }
    }

    /** Akun yang masuk sebelum email dibaca: ambil emailnya sekali (diam-diam; gagal = dibiarkan kosong). */
    private fun refreshAccountEmail() {
        val acc = container.account.account.value ?: return
        if (acc.email != null) return
        val cookie = container.account.cookie() ?: return
        viewModelScope.launch {
            val email = try {
                innerTube.refreshEmail(cookie)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (email != null) container.account.updateEmail(email)
        }
    }

    /** Pesan singkat untuk Snackbar (mis. sesi habis). */
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    /** Playlist akun untuk "Mix untukmu" di Beranda; kosong = belum masuk / belum dimuat. */
    private val _mixPlaylists = MutableStateFlow<List<MixPlaylist>>(emptyList())
    val mixPlaylists: StateFlow<List<MixPlaylist>> = _mixPlaylists.asStateFlow()

    /** Status pemuatan "Mix untukmu": dipakai Beranda untuk kerangka (Loading) dan tombol coba lagi (Error). */
    private val _mixStatus = MutableStateFlow(MixStatus.Idle)
    val mixStatus: StateFlow<MixStatus> = _mixStatus.asStateFlow()

    /** Pemilik rak "Mix" di beranda YouTube Music (nama + foto akun); null = belum terbaca, pakai data akun biasa. */
    private val _mixOwner = MutableStateFlow<AccountInfo?>(null)
    val mixOwner: StateFlow<AccountInfo?> = _mixOwner.asStateFlow()

    private var mixJob: Job? = null
    private var mixLoadedAt = 0L

    // ------------------------------------------------- halaman "Akun" (perpustakaan akun)
    /** Isi satu tab halaman Akun. [items] null = belum pernah dimuat. */
    data class AccountLibState(val items: List<CollectionRef>? = null, val loading: Boolean = false, val error: Boolean = false)

    private val _accountLib = MutableStateFlow<Map<AccountTab, AccountLibState>>(emptyMap())
    val accountLib: StateFlow<Map<AccountTab, AccountLibState>> = _accountLib.asStateFlow()
    private val accountLibJobs = HashMap<AccountTab, Job>()

    /** Muat satu tab halaman Akun dari YouTube Music. Tanpa [force], tab yang sudah termuat tidak diambil lagi. */
    fun loadAccountTab(tab: AccountTab, force: Boolean = false) {
        if (container.account.cookie() == null) return
        val cur = _accountLib.value[tab]
        if (cur?.loading == true) return
        if (!force && cur?.items != null && !cur.error) return
        accountLibJobs[tab]?.cancel()
        _accountLib.value = _accountLib.value + (tab to AccountLibState(items = cur?.items, loading = true))
        accountLibJobs[tab] = viewModelScope.launch {
            try {
                val list = container.sync.fetchAccountTab(tab)
                _accountLib.value = _accountLib.value + (tab to AccountLibState(items = list.orEmpty()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _accountLib.value = _accountLib.value + (tab to AccountLibState(items = cur?.items, error = true))
                if (e.isAuthError()) _messages.tryEmit(t("Sesi YouTube Music habis, masuk lagi lewat tab Anda."))
            }
        }
    }

    /**
     * Muat Mix & playlist akun dari YouTube Music. Daftar lama tetap tampil selama memuat atau kalau gagal.
     * Gagal (bukan masalah sesi) dicoba sekali lagi setelah 4 detik; sesi habis memberi tahu pengguna.
     */
    private fun loadMixPlaylists() {
        if (container.account.cookie() == null) return
        if (mixJob?.isActive == true) return
        mixJob = viewModelScope.launch {
            _mixStatus.value = MixStatus.Loading
            var error: Exception? = null
            for (attempt in 0..1) {
                try {
                    val feed = container.sync.fetchMixPlaylists()
                    if (feed != null) {
                        _mixPlaylists.value = feed.items
                        // Nama + foto akun persis dari header rak Mix di YouTube Music (kalau ada).
                        feed.owner?.let { _mixOwner.value = it }
                        mixLoadedAt = android.os.SystemClock.elapsedRealtime()
                    }
                    error = null
                    break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = e
                    if (e.isAuthError()) break
                    if (attempt == 0) delay(4_000)
                }
            }
            val err = error
            if (err == null) {
                _mixStatus.value = MixStatus.Ready
            } else {
                _mixStatus.value = MixStatus.Error
                if (err.isAuthError()) _messages.tryEmit(t("Sesi YouTube Music habis, masuk lagi lewat tab Anda."))
            }
        }
    }

    /** Dipanggil Beranda tiap kembali ke aplikasi: muat ulang kalau sudah > 5 menit, atau sebelumnya gagal. */
    fun refreshMix() {
        if (container.account.cookie() == null) return
        val stale = android.os.SystemClock.elapsedRealtime() - mixLoadedAt > 5 * 60_000L || mixLoadedAt == 0L
        if (stale || _mixStatus.value == MixStatus.Error) loadMixPlaylists()
    }

    /** Tombol "Coba lagi" di kartu Mix yang gagal dimuat. */
    fun retryMix() = loadMixPlaylists()

    private val _remoteHistory = MutableStateFlow<List<SongItem>?>(null)

    /** "Terakhir dilihat": riwayat akun YouTube Music kalau sudah masuk dan berhasil dimuat, selain itu riwayat lokal. */
    /**
     * Dipakai Lanjutkan di Beranda, halaman Terakhir dilihat, dan kartu AI. Sudah login: riwayat akun jadi dasar
     * (lintas perangkat), tapi lagu yang diputar di perangkat ini dalam 24 jam terakhir selalu ditaruh di depan,
     * karena riwayat akun terlambat memuat lagu baru atau tidak memuatnya sama sekali. Duplikat dibuang.
     */
    val recent: StateFlow<List<SongItem>> = combine(historyEntries, _remoteHistory, account) { local, remote, acc ->
        if (acc != null && !remote.isNullOrEmpty()) {
            val since = System.currentTimeMillis() - RECENT_LOCAL_WINDOW_MS
            val fresh = local.filter { it.playedAt >= since }.map { it.song }
            (fresh + remote).distinctBy { it.videoId }
        } else local.map { it.song }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ------------------------------------------------------------- unduhan
    val downloads: StateFlow<List<DownloadEntry>> = container.downloads.entries
    val downloadProgress: StateFlow<Map<String, Float>> = container.downloads.progress
    val downloadFailed: StateFlow<Set<String>> = container.downloads.failed

    fun isDownloaded(videoId: String): kotlinx.coroutines.flow.Flow<Boolean> =
        container.downloads.entries
            .map { list -> list.any { it.done && it.song.videoId == videoId } }
            .distinctUntilChanged()

    fun download(song: SongItem) {
        if (downloadBlockedByDataSaver()) return
        container.downloads.enqueue(song)
        _messages.tryEmit(t("Mengunduh \"%s\".", song.title))
    }

    /** Unduh semua lagu di [songs] (yang sudah selesai dilewati); antreannya ditangani SongDownloads. */
    fun downloadAll(songs: List<SongItem>) {
        if (downloadBlockedByDataSaver()) return
        val done = container.downloads.entries.value.filter { it.done }.map { it.song.videoId }.toSet()
        val todo = songs.filter { it.videoId !in done }
        if (todo.isEmpty()) {
            _messages.tryEmit(t("Semua lagu sudah diunduh."))
            return
        }
        todo.forEach { container.downloads.enqueue(it) }
        _messages.tryEmit(t("Mengunduh %d lagu.", todo.size))
    }

    /** Paket playlist / album yang diunduh. */
    val downloadedCollections: StateFlow<List<DownloadedCollection>> = container.downloads.collections

    /**
     * Unduh playlist / album sebagai satu paket (satu baris di halaman Diunduh). Jenis lain (artis, genre,
     * dsb.) tetap diunduh sebagai lagu-lagu biasa.
     */
    fun downloadCollection(ref: CollectionRef, info: CollectionInfo, songs: List<SongItem>) {
        if (downloadBlockedByDataSaver()) return
        if (ref.kind != CollectionKind.PLAYLIST && ref.kind != CollectionKind.ALBUM) {
            downloadAll(songs)
            return
        }
        val done = container.downloads.entries.value.filter { it.done }.map { it.song.videoId }.toSet()
        val remote = songs.filter { !it.isLocal }
        val existing = container.downloads.collections.value.firstOrNull { it.ref.key == ref.key }
        if (existing != null && remote.all { it.videoId in done }) {
            _messages.tryEmit(t("\"%s\" sudah diunduh.", ref.title))
            return
        }
        container.downloads.enqueueCollection(ref, info, remote)
        _messages.tryEmit(t("Mengunduh \"%s\".", ref.title))
    }

    fun removeCollectionDownload(key: String) = container.downloads.removeCollection(key)

    fun retryCollectionDownload(key: String) = container.downloads.retryCollection(key)

    fun removeDownload(song: SongItem) = container.downloads.removeSong(song.videoId)

    // ------------------------------------------------ playlist lokal
    val localPlaylists: StateFlow<List<app.tunes.data.LocalPlaylist>> = container.playlists.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Lagu yang sedang dipilih untuk dimasukkan ke playlist (null = pemilih tertutup). Pemilihnya digambar di OlyunoRoot. */
    private val _playlistPicker = MutableStateFlow<List<SongItem>?>(null)
    val playlistPicker: StateFlow<List<SongItem>?> = _playlistPicker.asStateFlow()

    fun openPlaylistPicker(songs: List<SongItem>) {
        if (songs.isNotEmpty()) _playlistPicker.value = songs
    }

    fun closePlaylistPicker() {
        _playlistPicker.value = null
    }

    fun createPlaylist(name: String, songs: List<SongItem> = emptyList()) {
        val n = name.trim().take(60)
        if (n.isEmpty()) return
        viewModelScope.launch {
            container.playlists.create(n, songs)
            app.tunes.ui.SystemToast.show(t("Playlist \"%s\" dibuat.", n))
        }
    }

    // ------------------------------------------------ impor playlist (Spotify, YouTube Music, Deezer, teks)
    private val importer by lazy {
        app.tunes.data.PlaylistImporter(innerTube, container.playlists) { container.account.cookie() }
    }
    private val _importUi = MutableStateFlow<app.tunes.data.ImportUi>(app.tunes.data.ImportUi.Idle)
    val importUi: StateFlow<app.tunes.data.ImportUi> = _importUi.asStateFlow()
    private var importJob: kotlinx.coroutines.Job? = null

    fun startImport(input: String) {
        if (importJob?.isActive == true) return
        _importUi.value = app.tunes.data.ImportUi.Running(0, 0)
        importJob = viewModelScope.launch {
            try {
                val r = importer.import(input) { done, total -> _importUi.value = app.tunes.data.ImportUi.Running(done, total) }
                _importUi.value = app.tunes.data.ImportUi.Done(r)
            } catch (e: CancellationException) {
                throw e
            } catch (e: app.tunes.data.ImportException) {
                _importUi.value = app.tunes.data.ImportUi.Failed(e.message.orEmpty())
            } catch (e: Exception) {
                _importUi.value = app.tunes.data.ImportUi.Failed(t("Gagal mengimpor. Periksa koneksi, lalu coba lagi."))
            }
        }
    }

    fun cancelImport() {
        importJob?.cancel()
        _importUi.value = app.tunes.data.ImportUi.Idle
    }

    fun closeImport() {
        _importUi.value = app.tunes.data.ImportUi.Idle
    }

    fun addToPlaylist(playlist: app.tunes.data.LocalPlaylist, songs: List<SongItem>) {
        viewModelScope.launch {
            val added = container.playlists.addSongs(playlist.id, songs)
            app.tunes.ui.SystemToast.show(
                if (added > 0) t("Ditambahkan ke \"%s\".", playlist.name) else t("Sudah ada di \"%s\".", playlist.name),
            )
        }
    }

    fun renamePlaylist(id: Long, name: String) {
        viewModelScope.launch { container.playlists.rename(id, name.trim().take(60)) }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch {
            container.playlists.delete(id)
            // Hanya menghapus tautannya; playlist di akun YouTube Music tidak ikut terhapus.
            container.playlistLinks.remove(id)
        }
    }

    /** Playlist lokal yang sudah dikirim ke YouTube Music: id lokal -> id playlist YouTube Music. */
    val playlistLinks: StateFlow<Map<Long, String>> = container.playlistLinks.links

    /**
     * Kirim playlist ke akun YouTube Music (pribadi). Pertama kali membuat playlist baru; berikutnya menambah lagu yang
     * belum ada. Hasilnya dikabarkan lewat [messages].
     */
    fun pushPlaylistToYt(playlist: app.tunes.data.LocalPlaylist) {
        if (container.account.cookie() == null) {
            _messages.tryEmit(t("Hubungkan YouTube Music dulu lewat tab Anda."))
            return
        }
        viewModelScope.launch {
            val pl = container.playlists.playlists.first().firstOrNull { it.id == playlist.id } ?: return@launch
            _messages.tryEmit(t("Mengirim ke YouTube Music…"))
            try {
                val r = container.sync.pushPlaylist(pl)
                when {
                    r == null -> _messages.tryEmit(t("Hubungkan YouTube Music dulu lewat tab Anda."))
                    r.sent == 0 -> _messages.tryEmit(t("Tidak ada lagu YouTube Music di playlist ini untuk dikirim."))
                    else -> {
                        val base = if (r.created) {
                            t("Playlist \"%s\" dibuat di YouTube Music (%d lagu).", pl.name, r.sent)
                        } else {
                            t("Playlist \"%s\" diperbarui di YouTube Music.", pl.name)
                        }
                        _messages.tryEmit(if (r.skippedLocal > 0) base + " " + t("%d lagu perangkat dilewati.", r.skippedLocal) else base)
                        loadMixPlaylists() // playlist baru ikut tampil di Mix untukmu
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.tryEmit(
                    if (e.isAuthError()) t("Sesi YouTube Music habis, masuk lagi lewat tab Anda.")
                    else t("Gagal mengirim ke YouTube Music, coba lagi."),
                )
            }
        }
    }

    /** Lepas tautan playlist ke YouTube Music (hanya di Olyuno; playlist di akun tidak dihapus). */
    fun unlinkPlaylist(id: Long) {
        container.playlistLinks.remove(id)
        app.tunes.ui.SystemToast.show(t("Tautan ke YouTube Music dilepas."))
    }

    fun removeFromPlaylist(id: Long, videoId: String) {
        viewModelScope.launch { container.playlists.removeSong(id, videoId) }
    }

    fun moveInPlaylist(id: Long, videoId: String, delta: Int) {
        viewModelScope.launch { container.playlists.moveSong(id, videoId, delta) }
    }

    // ------------------------------------------------ cadangan (ekspor / impor)
    /** Tulis semua data lokal ke file pilihan pengguna. Hasilnya diumumkan lewat [messages]. */
    fun exportTo(uri: android.net.Uri, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            var ok = false
            val msg = try {
                val data = BackupData(repo.exportAll(), container.searchHistory.items.value, repo.exportPlays(), container.playlists.exportAll(), container.streak.toBackup(), lyricsOffsets = container.lyricsOffsets.all.value, deletedPlaylists = container.playlists.exportDeleted())
                val json = Backup.toJson(data)
                withContext(Dispatchers.IO) {
                    val out = getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
                        ?: throw java.io.IOException(t("File tujuan tidak bisa dibuka"))
                    out.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }
                ok = true
                t("Cadangan tersimpan: %d lagu, %d pencarian.", data.songs.size, data.searches.size)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.failMessage("Ekspor gagal", "Ekspor gagal. Coba lagi.")
            }
            app.tunes.ui.SystemToast.show(msg, long = true)
            onDone(ok)
        }
    }

    /** Gabungkan file cadangan ke data lokal. File yang tidak valid ditolak tanpa mengubah apa pun. */
    fun importFrom(uri: android.net.Uri) {
        viewModelScope.launch {
            // Toast baru menggantikan yang lama, jadi catatan streak digabung ke hasil impor.
            var streakNote: String? = null
            val msg = try {
                val text = withContext(Dispatchers.IO) {
                    val input = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?: throw java.io.IOException(t("File tidak bisa dibuka"))
                    input.use { stream ->
                        // Baca bertahap dengan batas ukuran supaya file raksasa tidak menghabiskan memori.
                        val buf = java.io.ByteArrayOutputStream()
                        val chunk = ByteArray(8 * 1024)
                        var total = 0L
                        while (true) {
                            val n = stream.read(chunk)
                            if (n < 0) break
                            total += n
                            if (total > Backup.MAX_FILE_BYTES) throw BackupFormatException(t("File cadangan terlalu besar"))
                            buf.write(chunk, 0, n)
                        }
                        String(buf.toByteArray(), Charsets.UTF_8)
                    }
                }
                val data = Backup.parse(text)
                repo.mergeImported(data.songs)
                repo.mergePlays(data.plays)
                container.playlists.mergeImported(data.playlists, data.deletedPlaylists)
                container.searchHistory.mergeIn(data.searches)
                container.lyricsOffsets.mergeImported(data.lyricsOffsets)
                // Streak: hanya diterima kalau streak lokal hampir kosong (pemulihan), dan tanda tangannya cocok.
                if (data.streakRejected) {
                    streakNote = t("Data streak tidak valid, dilewati.")
                } else {
                    data.streak?.let { b ->
                        if (container.streak.importBackup(b) == app.tunes.data.StreakImportResult.SkippedExisting) {
                            streakNote = t("Streak di perangkat sudah ada, streak dari cadangan tidak dipakai.")
                        }
                    }
                }
                // Sudah masuk: suka dari cadangan ikut dikirim ke akun (diantre, lalu disinkronkan).
                if (container.account.cookie() != null) {
                    data.songs.filter { it.liked }.forEach { container.account.setPending(it.videoId, true) }
                    autoSyncNow()
                }
                t("Berhasil: %d lagu, %d pencarian.", data.songs.size, data.searches.size)
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupFormatException) {
                e.failMessage("Impor gagal", "Impor gagal. File tidak terbaca.")
            } catch (e: Exception) {
                t("Impor gagal. File tidak terbaca.")
            }
            app.tunes.ui.SystemToast.show(streakNote?.let { "$msg $it" } ?: msg, long = true)
        }
    }

    private fun reportSyncError(e: Exception, fallback: String) {
        _messages.tryEmit(
            if (e.isAuthError()) t("Sesi YouTube Music habis, masuk lagi lewat tab Anda.") else fallback,
        )
    }

    private var syncJob: Job? = null

    /** Sinkron Disukai + riwayat dengan akun. Tanpa login tidak melakukan apa-apa. */
    fun syncNow() {
        if (container.account.cookie() == null) return
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            try {
                container.sync.syncLikes()
                _remoteHistory.value = container.sync.fetchHistory()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reportSyncError(e, t("Gagal sinkron dengan YouTube Music."))
            }
            loadMixPlaylists()
        }
    }

    /** Sinkron otomatis (saat aplikasi dibuka, setelah masuk / impor): hanya kalau toggle-nya menyala. */
    private fun autoSyncNow() {
        if (container.account.autoSync.value) syncNow()
        else if (container.account.cookie() != null) loadMixPlaylists() // Mix tetap dimuat walau sinkron otomatis mati
    }

    /** Otomatis sinkronisasi dengan akun (toggle di Pengaturan). */
    val autoSync: StateFlow<Boolean> = container.account.autoSync

    fun setAutoSync(on: Boolean) {
        container.account.setAutoSync(on)
        if (on) {
            syncNow()
        } else {
            // Kembali ke riwayat lokal; riwayat akun baru dimuat lagi lewat sinkronisasi manual.
            syncJob?.cancel()
            _remoteHistory.value = null
        }
    }

    // ------------------------------------------------------------ tampilan
    val colorMode: StateFlow<app.tunes.data.ColorMode> = container.appearance.mode
    val customColor: StateFlow<Int> = container.appearance.custom
    val uiStyle: StateFlow<app.tunes.data.UiStyle> = container.appearance.style
    fun setUiStyle(style: app.tunes.data.UiStyle) = container.appearance.setStyle(style)
    val smoothAnim: StateFlow<Boolean> = container.appearance.smoothAnim
    val uiAccent: StateFlow<Int?> = container.appearance.accent
    fun applyUiPreset(p: app.tunes.data.UiPreset) = container.appearance.applyPreset(p)

    /** Streak mendengarkan (lihat StreakStore). */
    val streak: StateFlow<app.tunes.data.StreakState> = container.streak.state
    fun refreshStreak() = container.streak.refresh()
    val badges: StateFlow<List<app.tunes.data.BadgeProgress>> = container.badges.state
    fun setStreakLive(on: Boolean) = container.streak.setLive(on)
    val bgThumbnail: StateFlow<Boolean> = container.appearance.bgThumbnail
    fun setBgThumbnail(enabled: Boolean) = container.appearance.setBgThumbnail(enabled)
    val playerBgColor: StateFlow<Int?> = container.appearance.playerBg
    fun setPlayerBgColor(argb: Int?, persist: Boolean) = container.appearance.setPlayerBg(argb, persist)
    val lyricsBg: StateFlow<Boolean> = container.appearance.lyricsBg
    fun setLyricsBg(enabled: Boolean) = container.appearance.setLyricsBg(enabled)
    val lyricsPanelCustom: StateFlow<Boolean> = container.appearance.lyricsPanelCustom
    fun setLyricsPanelCustom(custom: Boolean) = container.appearance.setLyricsPanelCustom(custom)
    val lyricsPanelColor: StateFlow<Int> = container.appearance.lyricsPanel
    fun setLyricsPanelColor(argb: Int, persist: Boolean) = container.appearance.setLyricsPanel(argb, persist)
    fun resetLyricsPanel() = container.appearance.resetLyricsPanel()
    val lyricsTextMode: StateFlow<app.tunes.data.ColorMode> = container.appearance.lyricsTextMode
    fun setLyricsTextMode(mode: app.tunes.data.ColorMode) = container.appearance.setLyricsTextMode(mode)
    val lyricsTextCustom: StateFlow<Int> = container.appearance.lyricsTextCustom
    fun setLyricsTextCustom(argb: Int, persist: Boolean) = container.appearance.setLyricsTextCustom(argb, persist)
    val highRefresh: StateFlow<Boolean> = container.appearance.highRefresh
    fun setHighRefresh(enabled: Boolean) = container.appearance.setHighRefresh(enabled)
    val shimmerLevel: StateFlow<app.tunes.data.ShimmerLevel> = container.appearance.shimmer
    fun setShimmerLevel(level: app.tunes.data.ShimmerLevel) = container.appearance.setShimmer(level)
    val appFont: StateFlow<app.tunes.data.AppFont> = container.appearance.font
    fun setAppFont(font: app.tunes.data.AppFont) = container.appearance.setFont(font)
    val fontWeight: StateFlow<Int> = container.appearance.weight
    fun setFontWeight(step: Int) = container.appearance.setWeight(step)
    fun resetFont() = container.appearance.resetFont()
    fun setSmoothAnim(enabled: Boolean) = container.appearance.setSmoothAnim(enabled)
    val batterySaver: StateFlow<Boolean> = container.appearance.batterySaver
    fun setBatterySaver(enabled: Boolean) = container.appearance.setBatterySaver(enabled)
    fun setColorMode(mode: app.tunes.data.ColorMode) {
        container.appearance.setAccent(null)
        container.appearance.setMode(mode)
    }
    fun setCustomColor(argb: Int, persist: Boolean) {
        if (persist) container.appearance.setAccent(null)
        container.appearance.setCustom(argb, persist)
    }

    /** Muat ulang riwayat dari akun (dipanggil saat halaman Terakhir dilihat dibuka). */
    fun refreshRecent() {
        if (container.account.cookie() == null || !container.account.autoSync.value) return
        viewModelScope.launch {
            try {
                _remoteHistory.value = container.sync.fetchHistory()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // tetap tampilkan yang ada
            }
        }
    }

    fun logout() {
        syncJob?.cancel()
        _remoteHistory.value = null
        mixJob?.cancel()
        _mixPlaylists.value = emptyList()
        _mixOwner.value = null
        collectionCache.clear()
        accountLibJobs.values.forEach { it.cancel() }
        accountLibJobs.clear()
        _accountLib.value = emptyMap()
        _mixStatus.value = MixStatus.Idle
        mixLoadedAt = 0L
        container.account.clear()
        container.playlistLinks.clear() // tautan milik akun yang keluar
        android.webkit.CookieManager.getInstance().removeAllCookies(null)
    }

    // ------------------------------------------------------------ ekualiser
    val equalizer: StateFlow<EqState> = container.equalizer.state
    fun setEqEnabled(enabled: Boolean) = container.equalizer.setEnabled(enabled)
    fun setEqBand(index: Int, level: Int) = container.equalizer.setBand(index, level)
    fun resetEq() = container.equalizer.reset()
    fun applyEqPreset(preset: app.tunes.player.EqPreset) = container.equalizer.applyPreset(preset)
    fun setEqBass(strength: Int) = container.equalizer.setBass(strength)
    fun saveEqPreset(name: String) = container.equalizer.saveCustomPreset(name)
    fun applyCustomEqPreset(id: String) = container.equalizer.applyCustomPreset(id)
    fun deleteCustomEqPreset(id: String) = container.equalizer.deleteCustomPreset(id)

    // ------------------------------------------------------------ informasi
    /** Id pesan informasi yang sudah dibuka pengguna. */
    val infoReadIds: StateFlow<Set<String>> = container.info.readIds
    val infoMessages: StateFlow<List<app.tunes.data.InfoMessage>> = container.info.messages

    /**
     * Ambil pengumuman terbaru dari server. [notify] = true (aplikasi dibuka / sedang terbuka): pengumuman baru yang belum
     * pernah diberi notifikasi langsung dimunculkan sebagai notifikasi. false (halaman Informasi dibuka): hanya ditandai
     * sudah ditangani, karena pengguna sedang membacanya.
     */
    fun refreshInfo(notify: Boolean = false) {
        viewModelScope.launch {
            container.info.refresh()
            val on = container.notificationPrefs.announcements.value
            // notify = false (Informasi dibuka) atau saklar mati: langsung ditandai. Selain itu ditandai setelah notifikasinya tampil.
            val fresh = container.info.takeUnnotified(markFresh = !(notify && on))
            if (notify && on && fresh.isNotEmpty()) {
                container.info.markNotified(app.tunes.player.AnnouncementNotifier.post(getApplication(), fresh))
            }
        }
    }

    fun markInfoRead(id: String) = container.info.markRead(id)

    // ---------------------------------------------------------------- lirik
    private val lyricsRetry = MutableStateFlow(0)

    /** Layanan lirik pilihan pengguna (Otomatis / LRCLIB / Better Lyrics / BiniLyrics). */
    val lyricsSource: StateFlow<LyricsSource> = container.lyricsSource.source

    fun setLyricsSource(source: LyricsSource) = container.lyricsSource.set(source)

    /**
     * Jenis lirik yang dimiliki layanan untuk lagu ini: None = tidak ada, Word / Line / Plain = per kata / per baris /
     * tidak sinkron, null = gagal dicek (mis. tanpa jaringan) atau instrumental.
     */
    suspend fun lyricsKind(song: SongItem, source: LyricsSource): app.tunes.lyrics.LyricsKind? =
        container.lyrics.load(song, source).kindOrNull()

    /** Lirik lagu yang sedang diputar; baru diunduh saat ada yang mengoleksi (layar lirik terbuka). */
    val lyrics: StateFlow<LyricsState> = combine(
        player.map { it.current }.distinctUntilChanged { a, b -> a?.videoId == b?.videoId },
        lyricsRetry,
        lyricsSource,
    ) { song, _, source -> song to source }
        .flatMapLatest { (song, source) ->
            if (song == null) {
                flowOf<LyricsState>(LyricsState.NotFound)
            } else {
                flow<LyricsState> {
                    val cached = container.lyrics.cached(song.videoId, source)
                    if (cached != null) {
                        emit(cached)
                    } else {
                        emit(LyricsState.Loading)
                        emit(container.lyrics.load(song, source))
                    }
                }
            }
        }
        .onEach { st ->
            if (st is LyricsState.Ready) player.value.current?.let { container.badges.onLyricsOpened(it.videoId) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), LyricsState.Loading)

    fun retryLyrics() {
        lyricsRetry.value += 1
    }

    /** Muat ulang lirik lagu ini dari jaringan (cache dibuang; layar menampilkan skeleton dulu). */
    fun refreshLyrics() {
        val song = player.value.current ?: return
        val source = lyricsSource.value
        viewModelScope.launch(Dispatchers.IO) {
            container.lyrics.invalidate(song.videoId, source)
            lyricsRetry.value += 1
        }
    }

    // ------------------------------------------------ pengaturan & terjemahan lirik
    val lyricsFollowLine: StateFlow<Boolean> = container.lyricsPrefs.followLine
    val lyricsTranslate: StateFlow<Boolean> = container.lyricsPrefs.translate
    val lyricsTargetLang: StateFlow<String> = container.lyricsPrefs.target
    val lyricsRomanize: StateFlow<Boolean> = container.lyricsPrefs.romanize
    val lyricsEngine: StateFlow<app.tunes.lyrics.TranslationEngine> = container.lyricsPrefs.engine
    val lyricsPrompt: StateFlow<String> = container.lyricsPrefs.prompt

    /** Geseran waktu lirik lagu yang sedang diputar (ms); positif = lirik tampil lebih cepat. */
    val lyricsOffsetMs: StateFlow<Int> = combine(
        player.map { it.current?.videoId }.distinctUntilChanged(),
        container.lyricsOffsets.all,
    ) { id, all -> if (id == null) 0 else all[id] ?: 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), 0)

    /** Geser waktu lirik lagu ini sebanyak [deltaMs] dari nilai sekarang. */
    fun nudgeLyricsOffset(deltaMs: Int) {
        val id = player.value.current?.videoId ?: return
        container.lyricsOffsets.set(id, (container.lyricsOffsets.all.value[id] ?: 0) + deltaMs)
    }

    fun resetLyricsOffset() {
        val id = player.value.current?.videoId ?: return
        container.lyricsOffsets.set(id, 0)
    }

    /** Putar otomatis: antrean streaming habis -> lanjut ke lagu serupa (radio). */
    val autoplay: StateFlow<Boolean> = container.playbackPrefs.autoplay
    fun setAutoplay(on: Boolean) = container.playbackPrefs.setAutoplay(on)

    /** Hemat data: kualitas audio Rendah, tanpa Putar otomatis & terjemahan lirik, unduh hanya lewat Wi-Fi. */
    val dataSaver: StateFlow<Boolean> = container.playbackPrefs.dataSaver
    fun setDataSaver(on: Boolean) = container.playbackPrefs.setDataSaver(on)

    /** true (dan memberi tahu pengguna) kalau Hemat data aktif dan perangkat memakai data seluler / berkuota. */
    private fun downloadBlockedByDataSaver(): Boolean {
        val saver = container.playbackPrefs.dataSaver.value
        if (!saver && !container.playbackPrefs.wifiOnlyDownloads.value) return false
        val metered = try {
            val cm = getApplication<Application>().getSystemService(android.content.Context.CONNECTIVITY_SERVICE)
                as android.net.ConnectivityManager
            cm.isActiveNetworkMetered
        } catch (e: Exception) {
            false
        }
        if (metered) {
            _messages.tryEmit(
                if (saver) t("Hemat data aktif: unduhan hanya lewat Wi-Fi.")
                else t("Unduhan hanya lewat Wi-Fi. Sambungkan ke Wi-Fi dulu."),
            )
        }
        return metered
    }

    /** Lanjut otomatis saat headset tersambung lagi. */
    val resumeOnHeadset: StateFlow<Boolean> = container.playbackPrefs.resumeOnHeadset
    fun setResumeOnHeadset(on: Boolean) = container.playbackPrefs.setResumeOnHeadset(on)

    /** Kecepatan pemutaran (0.5x-2x) dan Jaga nada. */
    val playbackSpeed: StateFlow<Float> = container.playbackPrefs.speed
    fun setPlaybackSpeed(v: Float) = container.playbackPrefs.setSpeed(v)
    val crossfade: StateFlow<Boolean> = container.playbackPrefs.crossfade
    fun setCrossfade(on: Boolean) = container.playbackPrefs.setCrossfade(on)
    val crossfadeSkip: StateFlow<Boolean> = container.playbackPrefs.crossfadeSkip
    fun setCrossfadeSkip(on: Boolean) = container.playbackPrefs.setCrossfadeSkip(on)
    val crossfadeSec: StateFlow<Int> = container.playbackPrefs.crossfadeSec
    fun setCrossfadeSec(v: Int) = container.playbackPrefs.setCrossfadeSec(v)
    val keepPitch: StateFlow<Boolean> = container.playbackPrefs.keepPitch
    fun setKeepPitch(on: Boolean) = container.playbackPrefs.setKeepPitch(on)

    /** Mode privat: putaran tidak dicatat (riwayat, statistik, streak, riwayat akun). */
    val privateMode: StateFlow<Boolean> = container.playbackPrefs.privateMode
    fun setPrivateMode(on: Boolean) = container.playbackPrefs.setPrivateMode(on)

    /** Timer tidur memudarkan volume sebelum jeda. */
    val sleepFade: StateFlow<Boolean> = container.playbackPrefs.sleepFade
    fun setSleepFade(on: Boolean) = container.playbackPrefs.setSleepFade(on)

    /** Unduh hanya lewat Wi-Fi, terpisah dari Hemat data. */
    val wifiOnlyDownloads: StateFlow<Boolean> = container.playbackPrefs.wifiOnlyDownloads
    fun setWifiOnlyDownloads(on: Boolean) = container.playbackPrefs.setWifiOnlyDownloads(on)

    /** Unduh otomatis Favorit (bawaan mati; hanya Wi-Fi, lihat player/AutoDownloader.kt). */
    val autoDownloadFavorites: StateFlow<Boolean> = container.playbackPrefs.autoDownloadFavorites
    fun setAutoDownloadFavorites(on: Boolean) = container.playbackPrefs.setAutoDownloadFavorites(on)
    val autoDownloadLimit: StateFlow<Int> = container.playbackPrefs.autoDownloadLimit
    fun setAutoDownloadLimit(n: Int) = container.playbackPrefs.setAutoDownloadLimit(n)

    private val autoDownloader = app.tunes.player.AutoDownloader(
        getApplication(), container.downloads, container.playbackPrefs, repo.liked, viewModelScope,
    )

    /** Notifikasi unduhan gagal / selesai (halaman Notifikasi). */
    val notifyDownloadFailed: StateFlow<Boolean> = container.notificationPrefs.downloadFailed
    fun setNotifyDownloadFailed(on: Boolean) = container.notificationPrefs.setDownloadFailed(on)
    val notifyDownloadDone: StateFlow<Boolean> = container.notificationPrefs.downloadDone
    fun setNotifyDownloadDone(on: Boolean) = container.notificationPrefs.setDownloadDone(on)

    /** Notifikasi pengumuman baru dari Olyuno (halaman Notifikasi). */
    val notifyAnnouncements: StateFlow<Boolean> = container.notificationPrefs.announcements
    fun setNotifyAnnouncements(on: Boolean) = container.notificationPrefs.setAnnouncements(on)

    /** Notifikasi rilis baru dari artis yang diikuti (halaman Notifikasi). */
    val notifyNewReleases: StateFlow<Boolean> = container.notificationPrefs.newReleases
    fun setNotifyNewReleases(on: Boolean) = container.notificationPrefs.setNewReleases(on)
    val notifyAppUpdates: StateFlow<Boolean> = container.notificationPrefs.appUpdates
    fun setNotifyAppUpdates(on: Boolean) = container.notificationPrefs.setAppUpdates(on)

    val notifyRender: StateFlow<Boolean> = container.notificationPrefs.renderVideo
    fun setNotifyRender(on: Boolean) = container.notificationPrefs.setRenderVideo(on)

    /** Pengingat streak: saklar dan waktunya (menit sejak 00:00). */
    val notifyStreak: StateFlow<Boolean> = container.notificationPrefs.streakReminder
    fun setNotifyStreak(on: Boolean) = container.notificationPrefs.setStreakReminder(on)
    val streakReminderMinute: StateFlow<Int> = container.notificationPrefs.reminderMinuteOfDay
    fun setStreakReminderTime(hour: Int, minute: Int) = container.notificationPrefs.setReminderTime(hour, minute)
    val notifyStreakLast: StateFlow<Boolean> = container.notificationPrefs.lastReminder
    fun setNotifyStreakLast(on: Boolean) = container.notificationPrefs.setLastReminder(on)
    val streakLastMinute: StateFlow<Int> = container.notificationPrefs.lastReminderMinuteOfDay
    fun setStreakLastTime(hour: Int, minute: Int) = container.notificationPrefs.setLastReminderTime(hour, minute)

    /** Lanjutkan terakhir diputar: antrean & posisi lagu dipulihkan saat aplikasi dibuka lagi. */
    val resumeLast: StateFlow<Boolean> = container.playbackPrefs.resumeLast
    fun setResumeLast(on: Boolean) = container.playbackPrefs.setResumeLast(on)

    /** Lewati bagian hening di dalam lagu (bawaan mati). */
    val skipSilence: StateFlow<Boolean> = container.playbackPrefs.skipSilence
    fun setSkipSilence(on: Boolean) = container.playbackPrefs.setSkipSilence(on)

    /** Normalisasi volume: lagu yang terlalu keras diturunkan supaya kerasnya seragam (bawaan nyala). */
    val normalizeVolume: StateFlow<Boolean> = container.playbackPrefs.normalize
    fun setNormalizeVolume(on: Boolean) = container.playbackPrefs.setNormalize(on)

    val keepScreenAwake: StateFlow<Boolean> = container.lyricsPrefs.keepAwake
    fun setKeepScreenAwake(on: Boolean) = container.lyricsPrefs.setKeepAwake(on)
    fun setLyricsFollowLine(on: Boolean) = container.lyricsPrefs.setFollowLine(on)

    // ---------------------------------------------------------- Dynamic Island
    val islandEnabled: StateFlow<Boolean> = container.islandPrefs.enabled
    fun setIslandEnabled(on: Boolean) = container.islandPrefs.setEnabled(on)
    val islandStyle: StateFlow<app.tunes.data.IslandStyle> = container.islandPrefs.style
    fun setIslandStyle(style: app.tunes.data.IslandStyle) = container.islandPrefs.setStyle(style)
    val islandColor: StateFlow<app.tunes.data.IslandColor> = container.islandPrefs.color
    fun setIslandColor(c: app.tunes.data.IslandColor) = container.islandPrefs.setColor(c)
    val islandCustomColor: StateFlow<Int> = container.islandPrefs.custom
    fun setIslandCustomColor(argb: Int, persist: Boolean) = container.islandPrefs.setCustom(argb, persist)
    val islandShape: StateFlow<app.tunes.data.IslandShape> = container.islandPrefs.shape
    fun setIslandShape(s: app.tunes.data.IslandShape) = container.islandPrefs.setShape(s)
    val islandCardWidth: StateFlow<Float> = container.islandPrefs.cardWidth
    fun setIslandCardWidth(v: Float, persist: Boolean) = container.islandPrefs.setCardWidth(v, persist)
    val islandTextScale: StateFlow<Float> = container.islandPrefs.textScale
    fun setIslandTextScale(v: Float, persist: Boolean) = container.islandPrefs.setTextScale(v, persist)
    val islandButtonStyle: StateFlow<app.tunes.data.IslandButtonStyle> = container.islandPrefs.buttonStyle
    fun setIslandButtonStyle(s: app.tunes.data.IslandButtonStyle) = container.islandPrefs.setButtonStyle(s)
    val islandShowButtons: StateFlow<Boolean> = container.islandPrefs.showButtons
    fun setIslandShowButtons(on: Boolean) = container.islandPrefs.setShowButtons(on)
    val islandShowArtist: StateFlow<Boolean> = container.islandPrefs.showArtist
    fun setIslandShowArtist(on: Boolean) = container.islandPrefs.setShowArtist(on)
    val islandShowTitle: StateFlow<Boolean> = container.islandPrefs.showTitle
    fun setIslandShowTitle(on: Boolean) = container.islandPrefs.setShowTitle(on)
    val islandShowLyrics: StateFlow<Boolean> = container.islandPrefs.showLyrics
    fun setIslandShowLyrics(on: Boolean) = container.islandPrefs.setShowLyrics(on)
    val islandOnlyWhenPlaying: StateFlow<Boolean> = container.islandPrefs.onlyWhenPlaying
    fun setIslandOnlyWhenPlaying(on: Boolean) = container.islandPrefs.setOnlyWhenPlaying(on)
    val islandSwipeToSkip: StateFlow<Boolean> = container.islandPrefs.swipeToSkip
    fun setIslandSwipeToSkip(on: Boolean) = container.islandPrefs.setSwipeToSkip(on)
    val islandPauseHideSec: StateFlow<Float> = container.islandPrefs.pauseHideSec
    fun setIslandPauseHideSec(v: Float, persist: Boolean) = container.islandPrefs.setPauseHideSec(v, persist)
    val islandCollapseSec: StateFlow<Float> = container.islandPrefs.collapseSec
    fun setIslandCollapseSec(v: Float, persist: Boolean) = container.islandPrefs.setCollapseSec(v, persist)
    val islandCorner: StateFlow<Float> = container.islandPrefs.corner
    fun setIslandCorner(v: Float, persist: Boolean) = container.islandPrefs.setCorner(v, persist)
    val islandOpacity: StateFlow<Float> = container.islandPrefs.opacity
    fun setIslandOpacity(v: Float, persist: Boolean) = container.islandPrefs.setOpacity(v, persist)
    /** Atur ulang semua tampilan dan perilaku kartu Dynamic Island ke bawaan (saklar aktifnya tidak berubah). */
    fun resetIslandAppearance() = container.islandPrefs.resetAppearance()

    // ------------------------------------------------------------ kualitas audio
    val dataQuality: StateFlow<app.tunes.data.WifiQuality> = container.playbackPrefs.dataQuality
    fun setDataQuality(q: app.tunes.data.WifiQuality) = container.playbackPrefs.setDataQuality(q)
    val wifiQuality: StateFlow<app.tunes.data.WifiQuality> = container.playbackPrefs.wifiQuality
    fun setWifiQuality(q: app.tunes.data.WifiQuality) = container.playbackPrefs.setWifiQuality(q)

    // ------------------------------------------------------------ timer tidur
    val sleepTimer: StateFlow<app.tunes.data.SleepTimerState> = container.sleepTimer.state
    fun setSleepTimerMinutes(minutes: Int) = container.sleepTimer.startMinutes(minutes)
    fun setSleepTimerUntilTrackEnd() = container.sleepTimer.startUntilTrackEnd()
    fun cancelSleepTimer() = container.sleepTimer.cancel()

    fun setLyricsTranslate(on: Boolean) = container.lyricsPrefs.setTranslate(on)
    fun setLyricsRomanize(on: Boolean) = container.lyricsPrefs.setRomanize(on)
    fun setLyricsTargetLang(code: String) = container.lyricsPrefs.setTarget(code)
    fun setLyricsEngine(e: app.tunes.lyrics.TranslationEngine) = container.lyricsPrefs.setEngine(e)
    fun setLyricsPrompt(text: String) = container.lyricsPrefs.setPrompt(text)

    private val translateRetry = MutableStateFlow(0)
    fun retryTranslation() {
        translateRetry.value += 1
    }

    val lyricsTranslation: StateFlow<TranslationState> = combine(
        lyrics, lyricsTranslate, lyricsTargetLang, translateRetry, dataSaver,
    ) { ly, on, lang, _, saver -> Triple(ly, on && !saver, lang) }
        .combine(lyricsEngine) { t3, engine -> Pair(t3, engine) }
        .combine(lyricsPrompt) { (t3, engine), prompt -> Triple(t3, engine, prompt) }
        .flatMapLatest { (t3, engine, prompt) ->
            val (ly, on, lang) = t3
            if (!on || ly !is LyricsState.Ready) {
                flowOf<TranslationState>(TranslationState.Off)
            } else {
                flow<TranslationState> {
                    emit(TranslationState.Loading)
                    try {
                        emit(TranslationState.Done(container.translations.translate(ly.lines.map { it.text }, lang, engine, prompt)))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        emit(TranslationState.Error)
                    }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), TranslationState.Off)

    // Terjemahan mulai sejak lagu diputar (tidak menunggu layar pemutar dibuka); hasilnya sudah siap atau tercatat "sama".
    init {
        viewModelScope.launch { lyricsTranslation.collect { } }
    }

    /** Romanisasi lirik (Gemini). Pakai penghitung coba-lagi yang sama dengan terjemahan. */
    val lyricsRomanization: StateFlow<TranslationState> = combine(
        lyrics, lyricsRomanize, translateRetry, dataSaver,
    ) { ly, on, _, saver -> Pair(ly, on && !saver) }
        .flatMapLatest { (ly, on) ->
            if (!on || ly !is LyricsState.Ready) {
                flowOf<TranslationState>(TranslationState.Off)
            } else {
                flow<TranslationState> {
                    emit(TranslationState.Loading)
                    try {
                        emit(TranslationState.Done(container.translations.romanize(ly.lines.map { it.text })))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        emit(TranslationState.Error)
                    }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), TranslationState.Off)

    /** Posisi putar terkini (ms), dipanggil dari UI di main thread. */
    fun positionNow(): Long = connection.positionNow()

    // -------------------------------------------------------------- playback
    /** Putar satu lagu, lalu sambung dengan "radio" YouTube Music sebagai antrean otomatis. */
    fun playSong(song: SongItem) {
        app.tunes.data.PlayContext.current = null
        connection.play(listOf(song), 0)
        if (song.isLocal) return
        viewModelScope.launch {
            val radio = try {
                innerTube.radio(song.videoId).filter { it.videoId != song.videoId }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
            // Hanya tambahkan kalau user belum pindah lagu / mengubah antrean.
            if (radio.isNotEmpty() && connection.currentMediaId() == song.videoId && connection.queueSize() == 1) {
                connection.append(radio)
            }
        }
    }

    /**
     * "Mulai radio" dari satu lagu: antrean diganti lagu serupa dari YouTube Music. Kalau lagunya sedang diputar,
     * ia tetap berbunyi tanpa mulai ulang dan hanya sisa antreannya yang diganti radio; kalau bukan, lagunya
     * diputar dari awal diikuti radio.
     */
    fun startRadio(song: SongItem) {
        if (song.isLocal) {
            _messages.tryEmit(t("Radio hanya tersedia untuk lagu YouTube Music."))
            return
        }
        viewModelScope.launch {
            _messages.tryEmit(t("Memulai radio dari \"%s\".", song.title))
            val radio = try {
                innerTube.radio(song.videoId).filter { it.videoId != song.videoId }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.tryEmit(e.failMessage("Radio gagal dimulai", "Radio gagal dimulai. Coba lagi."))
                return@launch
            }
            if (radio.isEmpty()) {
                _messages.tryEmit(t("Radio tidak tersedia untuk lagu ini."))
                return@launch
            }
            if (connection.currentMediaId() == song.videoId) {
                connection.clearUpcoming()
                connection.append(radio)
            } else {
                app.tunes.data.PlayContext.current = null
                connection.play(listOf(song) + radio, 0)
            }
        }
    }

    /** Pintasan ikon "Putar Disukai" / "Acak Disukai": langsung memutar semua lagu yang disukai. */
    fun playLikedFromShortcut(shuffle: Boolean) {
        viewModelScope.launch {
            val songs = repo.liked.first()
            if (songs.isEmpty()) {
                _messages.tryEmit(t("Belum ada lagu yang disukai."))
                return@launch
            }
            app.tunes.data.PlayContext.current = null
            connection.play(if (shuffle) songs.shuffled() else songs, 0)
        }
    }

    /**
     * Tautan YouTube / YouTube Music yang dibuka di Olyuno (ketuk tautan atau menu Bagikan): lagu diputar dan
     * disambung radio, tautan playlist diputar dari awal.
     */
    fun openSharedLink(uri: android.net.Uri) {
        val videoId = app.tunes.data.SharedLinks.videoId(uri)
        val listId = app.tunes.data.SharedLinks.playlistId(uri)
        if (videoId == null && listId == null) {
            _messages.tryEmit(t("Tautan ini tidak bisa dibuka di Olyuno."))
            return
        }
        viewModelScope.launch {
            _messages.tryEmit(t("Membuka tautan…"))
            try {
                if (videoId != null) {
                    // Info lagu (judul, artis, sampul) diambil dari panel "berikutnya"; lagu asal ada di urutan pertama.
                    val seed = innerTube.radio(videoId).firstOrNull { it.videoId == videoId }
                    if (seed == null) _messages.tryEmit(t("Lagu dari tautan tidak ditemukan.")) else playSong(seed)
                } else {
                    val songs = innerTube.playlistQueue(listId!!)
                    if (songs.isEmpty()) {
                        _messages.tryEmit(t("Playlist dari tautan tidak ditemukan."))
                    } else {
                        app.tunes.data.PlayContext.current = null
                        connection.play(songs, 0)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.tryEmit(e.failMessage("Tautan gagal dibuka", "Tautan tidak bisa dibuka."))
            }
        }
    }

    fun playList(songs: List<SongItem>, index: Int) {
        // Putaran dari halaman album / playlist dicatat bersama koleksinya (untuk statistik album & playlist).
        app.tunes.data.PlayContext.current = _openCollection.value
            ?.takeIf { it.kind == CollectionKind.ALBUM || it.kind == CollectionKind.PLAYLIST }
        connection.play(songs, index)
    }
    fun playNext(song: SongItem) = connection.playNext(song)
    fun addToQueue(song: SongItem) = connection.append(listOf(song))
    fun addAllToQueue(songs: List<SongItem>) = connection.append(songs)
    fun moveQueueItem(from: Int, to: Int) = connection.moveQueueItem(from, to)
    fun moveQueueItemNext(index: Int) = connection.moveQueueItemNext(index)
    fun removeQueueItem(index: Int) = connection.removeQueueItem(index)
    fun clearUpcomingQueue() = connection.clearUpcoming()

    fun togglePlay() = connection.togglePlay()

    /** Sumber data video untuk mode Video di halaman pemutar. */
    fun videoDataSourceFactory() = container.caches.videoFactory()

    /** Cek dulu apakah lagu punya video sebelum layout berubah. Hasil stream disimpan di cache untuk pemutar video. */
    suspend fun checkVideo(videoId: String, hint: app.tunes.innertube.VideoHint? = null): app.tunes.innertube.VideoCheck = try {
        container.streamResolver.resolveVideo(videoId, hint)
        app.tunes.innertube.VideoCheck.Available
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: app.tunes.innertube.NoVideoException) {
        app.tunes.innertube.VideoCheck.None
    } catch (e: Exception) {
        app.tunes.innertube.VideoCheck.Error
    }
    fun next() = connection.next()
    fun previous() = connection.previous()
    fun previousItem() = connection.previousItem()
    fun seekTo(ms: Long) = connection.seekTo(ms)

    /** Ulang bagian lagu (dipilih dari baris lirik), lihat PlayerConnection.AbLoop. */
    val abLoop: StateFlow<app.tunes.player.AbLoop> = connection.abLoop
    fun abSetRange(startMs: Long, endMs: Long?, lineStart: Int, lineEnd: Int) =
        connection.abSetRange(startMs, endMs, lineStart, lineEnd)
    fun abClear() = connection.abClear()
    fun skipTo(index: Int) = connection.skipTo(index)
    fun toggleShuffle() = connection.toggleShuffle()
    fun cycleRepeat() = connection.cycleRepeat()

    // Harus paling akhir: semua properti di atas sudah terinisialisasi.
    init {
        loadQuickPicks()
        loadTrending()
        loadGenres()
        loadSimilar()
        loadNewReleases()
        autoSyncNow()
        refreshAccountEmail()
        syncOlyuno(pull = true)
        container.downloadNotifier
        container.downloads.resumePending()
        autoDownloader.start()
        watchNetwork()
        // Halaman paket unduhan yang sedang terbuka ikut diperbarui saat lagunya selesai diunduh / dihapus.
        viewModelScope.launch {
            combine(container.downloads.entries, container.downloads.collections) { _, _ -> }
                .collect { refreshDownloadedCollection() }
        }
    }

    /**
     * Jalankan [block]; kalau gagal (mis. sinyal putus-nyambung) coba lagi sampai 3 kali dengan jeda bertambah,
     * tanpa menampilkan galat dulu (layar tetap memuat). Galat sesi (isAuthError) tidak diulang.
     */
    private suspend fun <T> retryQuietly(block: suspend () -> T): T {
        var attempt = 0
        while (true) {
            try {
                return block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e.isAuthError() || attempt >= 2) throw e
                attempt++
                delay(1_500L * attempt)
            }
        }
    }

    private var networkWatching = false

    /**
     * Pemulih otomatis: begitu internet kembali, bagian yang tadi gagal dimuat (Beranda, halaman genre / playlist,
     * hasil pencarian, lirik, Mix) dimuat ulang sendiri, tanpa harus keluar-masuk halaman atau menekan Coba lagi.
     */
    private fun watchNetwork() {
        if (networkWatching) return
        networkWatching = true
        val cm = getApplication<Application>().getSystemService(android.content.Context.CONNECTIVITY_SERVICE)
            as? android.net.ConnectivityManager ?: return
        var wasLost = false
        val callback = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onLost(network: android.net.Network) {
                wasLost = true
            }

            override fun onAvailable(network: android.net.Network) {
                // Hanya saat internet benar-benar kembali (bukan sekadar pindah Wi-Fi <-> seluler yang mulus).
                val failedBefore = wasLost || failedLoadsPending()
                wasLost = false
                if (!failedBefore) return
                viewModelScope.launch {
                    delay(800)
                    recoverFailedLoads()
                }
            }
        }
        runCatching { cm.registerDefaultNetworkCallback(callback) }
    }

    private fun failedLoadsPending(): Boolean =
        _quickPicks.value?.isEmpty() == true || _trending.value?.isEmpty() == true ||
            _collection.value is CollectionState.Error || _search.value is SearchState.Error ||
            lyrics.value is app.tunes.lyrics.LyricsState.Error || _mixStatus.value == MixStatus.Error

    private fun recoverFailedLoads() {
        if (_quickPicks.value?.isEmpty() == true) loadQuickPicks(force = true)
        if (_trending.value?.isEmpty() == true) loadTrending(force = true)
        if (_similar.value?.isEmpty() == true) loadSimilar(force = true)
        if (_newReleases.value?.isEmpty() == true) loadNewReleases(force = true)
        // Daftar genre yang jatuh ke cadangan lokal (tanpa jaringan) diambil lagi dari YouTube Music.
        val fallbackKeys = fallbackGenres.map { it.key }.toSet()
        if (_genres.value?.map { it.key }?.toSet() == fallbackKeys) loadGenres(force = true)
        refreshMix()
        if (_collection.value is CollectionState.Error && downloadedKey == null) {
            _openCollection.value?.let { loadCollection(it) }
        }
        if (_search.value is SearchState.Error) {
            val q = _query.value.trim()
            if (q.isNotEmpty()) runSearch(q)
        }
        if (lyrics.value is app.tunes.lyrics.LyricsState.Error) retryLyrics()
    }

    override fun onCleared() {
        connection.release()
        super.onCleared()
    }
}

/** Status pemuatan "Mix untukmu" di Beranda. */
enum class MixStatus { Idle, Loading, Ready, Error }
