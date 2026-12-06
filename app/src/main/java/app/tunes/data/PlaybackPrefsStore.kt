package app.tunes.data

import android.content.Context
import app.tunes.innertube.SongItem
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pilihan kualitas audio, dipakai untuk "Kualitas audio di Wi-Fi" (jaringan tak berkuota) dan
 * "Kualitas audio di Data" (data seluler/jaringan berkuota), masing-masing punya pilihan sendiri.
 * Semua pilihan adalah audio lossy dari YouTube (AAC/Opus), bukan MP3/FLAC.
 * [High] = bitrate tertinggi yang tersedia (hingga ~256 kbps AAC / ~160 kbps Opus); [Standard] = ~128 kbps;
 * [Saver] = bitrate terendah.
 */
enum class WifiQuality { High, Standard, Saver }

/** Pengaturan pemutaran: Putar otomatis (lanjut ke lagu serupa saat antrean streaming habis). */
class PlaybackPrefsStore(context: Context) {
    private val prefs = context.getSharedPreferences("playback_prefs", Context.MODE_PRIVATE)

    private val _autoplay = MutableStateFlow(prefs.getBoolean(AUTOPLAY, true))
    val autoplay: StateFlow<Boolean> = _autoplay.asStateFlow()

    fun setAutoplay(on: Boolean) {
        prefs.edit().putBoolean(AUTOPLAY, on).apply()
        _autoplay.value = on
    }

    /** Kualitas audio di Data (data seluler/jaringan berkuota). Bawaan Hemat. */
    private val _dataQuality = MutableStateFlow(
        runCatching { WifiQuality.valueOf(prefs.getString(DATA_QUALITY, null) ?: "") }.getOrDefault(WifiQuality.Saver),
    )
    val dataQuality: StateFlow<WifiQuality> = _dataQuality.asStateFlow()

    fun setDataQuality(q: WifiQuality) {
        prefs.edit().putString(DATA_QUALITY, q.name).apply()
        _dataQuality.value = q
    }

    /** Kualitas audio di Wi-Fi. Bawaan Tinggi. */
    private val _wifiQuality = MutableStateFlow(
        runCatching { WifiQuality.valueOf(prefs.getString(WIFI_QUALITY, null) ?: "") }.getOrDefault(WifiQuality.High),
    )
    val wifiQuality: StateFlow<WifiQuality> = _wifiQuality.asStateFlow()

    fun setWifiQuality(q: WifiQuality) {
        prefs.edit().putString(WIFI_QUALITY, q.name).apply()
        _wifiQuality.value = q
    }

    /** Lanjut sendiri saat headset (Bluetooth / kabel) tersambung lagi setelah musik terhenti karena terputus. Bawaan nyala. */
    private val _resumeOnHeadset = MutableStateFlow(prefs.getBoolean(RESUME_ON_HEADSET, true))
    val resumeOnHeadset: StateFlow<Boolean> = _resumeOnHeadset.asStateFlow()

    fun setResumeOnHeadset(on: Boolean) {
        prefs.edit().putBoolean(RESUME_ON_HEADSET, on).apply()
        _resumeOnHeadset.value = on
    }

    /** Lewati bagian hening: bawaan mati. */
    private val _skipSilence = MutableStateFlow(prefs.getBoolean(SKIP_SILENCE, false))
    val skipSilence: StateFlow<Boolean> = _skipSilence.asStateFlow()

    fun setSkipSilence(on: Boolean) {
        prefs.edit().putBoolean(SKIP_SILENCE, on).apply()
        _skipSilence.value = on
    }

    /** Normalisasi volume: bawaan nyala (hanya menurunkan lagu yang terlalu keras, tidak pernah menaikkan). */
    private val _normalize = MutableStateFlow(prefs.getBoolean(NORMALIZE, true))
    val normalize: StateFlow<Boolean> = _normalize.asStateFlow()

    fun setNormalize(on: Boolean) {
        prefs.edit().putBoolean(NORMALIZE, on).apply()
        _normalize.value = on
    }

    /**
     * Hemat data: kualitas audio dikunci Rendah, Putar otomatis berhenti, terjemahan lirik mati, dan unduhan
     * hanya lewat Wi-Fi. Pilihan pengguna di pengaturan lain tidak diubah, jadi kembali begitu dimatikan.
     */
    private val _dataSaver = MutableStateFlow(prefs.getBoolean(DATA_SAVER, false))
    val dataSaver: StateFlow<Boolean> = _dataSaver.asStateFlow()

    fun setDataSaver(on: Boolean) {
        prefs.edit().putBoolean(DATA_SAVER, on).apply()
        _dataSaver.value = on
    }

    /** Pudar antar lagu: lagu memudar di ujung dan lagu berikutnya naik perlahan. Bawaan mati, total 6 detik. */
    private val _crossfade = MutableStateFlow(prefs.getBoolean(CROSSFADE, false))
    val crossfade: StateFlow<Boolean> = _crossfade.asStateFlow()

    fun setCrossfade(on: Boolean) {
        prefs.edit().putBoolean(CROSSFADE, on).apply()
        _crossfade.value = on
    }

    /** Lama total transisi (detik): separuh untuk memudar keluar, separuh untuk naik. */
    private val _crossfadeSec = MutableStateFlow(prefs.getInt(CROSSFADE_SEC, 6).coerceIn(MIN_CROSSFADE, MAX_CROSSFADE))
    val crossfadeSec: StateFlow<Int> = _crossfadeSec.asStateFlow()

    fun setCrossfadeSec(v: Int) {
        val x = v.coerceIn(MIN_CROSSFADE, MAX_CROSSFADE)
        prefs.edit().putInt(CROSSFADE_SEC, x).apply()
        _crossfadeSec.value = x
    }

    /** Crossfade juga berlaku saat skip manual ke lagu berikutnya. Bawaan mati. */
    private val _crossfadeSkip = MutableStateFlow(prefs.getBoolean(CROSSFADE_SKIP, false))
    val crossfadeSkip: StateFlow<Boolean> = _crossfadeSkip.asStateFlow()

    fun setCrossfadeSkip(on: Boolean) {
        prefs.edit().putBoolean(CROSSFADE_SKIP, on).apply()
        _crossfadeSkip.value = on
    }

    /** Kecepatan pemutaran (0.5x-2x), bawaan 1x. */
    private val _speed = MutableStateFlow(prefs.getFloat(SPEED, 1f).coerceIn(MIN_SPEED, MAX_SPEED))
    val speed: StateFlow<Float> = _speed.asStateFlow()

    fun setSpeed(v: Float) {
        val x = v.coerceIn(MIN_SPEED, MAX_SPEED)
        prefs.edit().putFloat(SPEED, x).apply()
        _speed.value = x
    }

    /** Jaga nada: nyala = nada tetap saat kecepatan diubah; mati = nada ikut berubah. Bawaan nyala. */
    private val _keepPitch = MutableStateFlow(prefs.getBoolean(KEEP_PITCH, true))
    val keepPitch: StateFlow<Boolean> = _keepPitch.asStateFlow()

    fun setKeepPitch(on: Boolean) {
        prefs.edit().putBoolean(KEEP_PITCH, on).apply()
        _keepPitch.value = on
    }

    /**
     * Mode privat: lagu yang diputar tidak dicatat ke Riwayat/statistik, streak, dan riwayat akun.
     * Bawaan mati. Sengaja tidak ikut cadangan: ini pilihan sesaat, bukan data pengguna.
     */
    private val _privateMode = MutableStateFlow(prefs.getBoolean(PRIVATE_MODE, false))
    val privateMode: StateFlow<Boolean> = _privateMode.asStateFlow()

    fun setPrivateMode(on: Boolean) {
        prefs.edit().putBoolean(PRIVATE_MODE, on).apply()
        _privateMode.value = on
    }

    /** Timer tidur: volume dipudarkan perlahan sebelum jeda. Bawaan nyala. */
    private val _sleepFade = MutableStateFlow(prefs.getBoolean(SLEEP_FADE, true))
    val sleepFade: StateFlow<Boolean> = _sleepFade.asStateFlow()

    fun setSleepFade(on: Boolean) {
        prefs.edit().putBoolean(SLEEP_FADE, on).apply()
        _sleepFade.value = on
    }

    /** Unduh hanya lewat Wi-Fi (atau jaringan tak berkuota), terpisah dari Hemat data. Bawaan mati. */
    private val _wifiOnlyDownloads = MutableStateFlow(prefs.getBoolean(WIFI_ONLY, false))
    val wifiOnlyDownloads: StateFlow<Boolean> = _wifiOnlyDownloads.asStateFlow()

    fun setWifiOnlyDownloads(on: Boolean) {
        prefs.edit().putBoolean(WIFI_ONLY, on).apply()
        _wifiOnlyDownloads.value = on
    }

    /** Unduh otomatis lagu Favorit (hanya Wi-Fi, hemat baterai dan ruang; lihat AutoDownloader). Bawaan MATI. */
    private val _autoDownloadFavorites = MutableStateFlow(prefs.getBoolean(AUTO_DL, false))
    val autoDownloadFavorites: StateFlow<Boolean> = _autoDownloadFavorites.asStateFlow()

    fun setAutoDownloadFavorites(on: Boolean) {
        prefs.edit().putBoolean(AUTO_DL, on).apply()
        _autoDownloadFavorites.value = on
    }

    /** Berapa Favorit terbaru yang diunduh otomatis (25 / 50 / 100 / 200). Bawaan 50. */
    private val _autoDownloadLimit = MutableStateFlow(
        prefs.getInt(AUTO_DL_LIMIT, 50).let { if (it in AUTO_DL_OPTIONS) it else 50 },
    )
    val autoDownloadLimit: StateFlow<Int> = _autoDownloadLimit.asStateFlow()

    fun setAutoDownloadLimit(n: Int) {
        val v = if (n in AUTO_DL_OPTIONS) n else 50
        prefs.edit().putInt(AUTO_DL_LIMIT, v).apply()
        _autoDownloadLimit.value = v
    }

    /** Lanjutkan terakhir diputar: saat aplikasi dibuka lagi, antrean dan posisi lagu kembali seperti tadi. Bawaan nyala. */
    private val _resumeLast = MutableStateFlow(prefs.getBoolean(RESUME_LAST, true))
    val resumeLast: StateFlow<Boolean> = _resumeLast.asStateFlow()

    fun setResumeLast(on: Boolean) {
        prefs.edit().putBoolean(RESUME_LAST, on).apply()
        _resumeLast.value = on
        if (!on) clearResume()
    }

    /** Antrean terakhir + posisi, disimpan terpisah dari pengaturan di atas. */
    class ResumeState(
        val queue: List<SongItem>,
        val index: Int,
        val positionMs: Long,
        val shuffle: Boolean,
        val repeatMode: Int,
    )

    private val resumePrefs = context.getSharedPreferences("resume_state", Context.MODE_PRIVATE)

    /** Simpan antrean lengkap (dipanggil saat antrean berubah). */
    fun saveResumeQueue(queue: List<SongItem>, index: Int, positionMs: Long, shuffle: Boolean, repeatMode: Int) {
        val arr = JSONArray()
        // Batasi ukuran supaya penyimpanan tetap ringan: ambil jendela di sekitar lagu yang sedang diputar.
        val from = (index - MAX_RESUME_QUEUE / 4).coerceAtLeast(0)
        val to = (from + MAX_RESUME_QUEUE).coerceAtMost(queue.size)
        for (i in from until to) {
            val s = queue[i]
            arr.put(
                JSONObject().put("v", s.videoId).put("t", s.title).put("a", s.artist)
                    .put("d", s.durationSec).put("th", s.thumbnail ?: JSONObject.NULL),
            )
        }
        resumePrefs.edit()
            .putString(R_QUEUE, arr.toString())
            .putInt(R_FROM, from)
            .putInt(R_INDEX, index - from)
            .putLong(R_POS, positionMs)
            .putBoolean(R_SHUFFLE, shuffle)
            .putInt(R_REPEAT, repeatMode)
            .apply()
    }

    /** Simpan posisi saja (murah, dipanggil berkala saat memutar). */
    fun saveResumePosition(index: Int, positionMs: Long, shuffle: Boolean, repeatMode: Int) {
        if (!resumePrefs.contains(R_QUEUE)) return
        val from = resumePrefs.getInt(R_FROM, 0)
        resumePrefs.edit()
            .putInt(R_INDEX, index - from)
            .putLong(R_POS, positionMs)
            .putBoolean(R_SHUFFLE, shuffle)
            .putInt(R_REPEAT, repeatMode)
            .apply()
    }

    fun loadResume(): ResumeState? = runCatching {
        val raw = resumePrefs.getString(R_QUEUE, null) ?: return null
        val arr = JSONArray(raw)
        val queue = List(arr.length()) {
            val o = arr.getJSONObject(it)
            SongItem(
                videoId = o.getString("v"),
                title = o.optString("t"),
                artist = o.optString("a"),
                durationSec = o.optInt("d"),
                thumbnail = if (o.isNull("th")) null else o.optString("th"),
            )
        }
        if (queue.isEmpty()) return null
        ResumeState(
            queue = queue,
            index = resumePrefs.getInt(R_INDEX, 0).coerceIn(0, queue.lastIndex),
            positionMs = resumePrefs.getLong(R_POS, 0L).coerceAtLeast(0L),
            shuffle = resumePrefs.getBoolean(R_SHUFFLE, false),
            repeatMode = resumePrefs.getInt(R_REPEAT, 0),
        )
    }.getOrNull()

    fun clearResume() {
        resumePrefs.edit().clear().apply()
    }

    // Kekerasan tiap lagu (dB dari YouTube) disimpan supaya lagu unduhan/cache yang diputar tanpa
    // mengambil stream lagi tetap ternormalisasi.
    private val loudnessPrefs = context.getSharedPreferences("loudness_db", Context.MODE_PRIVATE)

    fun loudness(videoId: String): Float? =
        if (loudnessPrefs.contains(videoId)) loudnessPrefs.getFloat(videoId, 0f) else null

    fun saveLoudness(videoId: String, db: Float) {
        val edit = loudnessPrefs.edit()
        // Batasi ukuran: kalau sudah sangat banyak, mulai dari awal (nilainya mudah didapat lagi).
        if (loudnessPrefs.all.size > MAX_LOUDNESS_ENTRIES) edit.clear()
        edit.putFloat(videoId, db).apply()
    }

    private companion object {
        const val DATA_QUALITY = "data_audio_quality"
        const val WIFI_QUALITY = "wifi_audio_quality"
        const val RESUME_ON_HEADSET = "resume_on_headset"
        const val SPEED = "playback_speed"
        const val KEEP_PITCH = "keep_pitch"
        const val CROSSFADE = "crossfade_on"
        const val CROSSFADE_SEC = "crossfade_sec"
        const val CROSSFADE_SKIP = "crossfade_skip"
        const val MIN_CROSSFADE = 1
        const val MAX_CROSSFADE = 12
        const val SLEEP_FADE = "sleep_fade"
        const val PRIVATE_MODE = "private_mode"
        const val WIFI_ONLY = "wifi_only_downloads"
        const val AUTO_DL = "auto_download_favorites"
        const val AUTO_DL_LIMIT = "auto_download_limit"
        val AUTO_DL_OPTIONS = listOf(25, 50, 100, 200)
        const val MIN_SPEED = 0.5f
        const val MAX_SPEED = 2f
        const val AUTOPLAY = "autoplay"
        const val SKIP_SILENCE = "skip_silence"
        const val NORMALIZE = "normalize_volume"
        const val MAX_LOUDNESS_ENTRIES = 3000
        const val RESUME_LAST = "resume_last"
        const val DATA_SAVER = "data_saver"
        const val MAX_RESUME_QUEUE = 300
        const val R_QUEUE = "queue"
        const val R_FROM = "from"
        const val R_INDEX = "index"
        const val R_POS = "pos"
        const val R_SHUFFLE = "shuffle"
        const val R_REPEAT = "repeat"
    }
}
