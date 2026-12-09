package app.tunes.player

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.tunes.innertube.SongItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import app.tunes.i18n.t
import app.tunes.i18n.userMessage
import app.tunes.i18n.withPeriod

data class PlayerState(
    val current: SongItem? = null,
    /**
     * true saat "ingin memutar" (termasuk sedang buffering). Dipakai untuk ikon play/pause.
     * Offline dan lagunya tidak bisa diputar tanpa internet: tetap false (tombol tidak langsung menyala).
     */
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val durationMs: Long = 0L,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val queue: List<SongItem> = emptyList(),
    val currentIndex: Int = -1,
    val error: String? = null,
)

/**
 * Ulang bagian lagu. [songId] != null = mode aktif untuk lagu itu; [startMs] = awal, [endMs] = akhir bagian.
 * [lineStart]..[lineEnd] = baris lirik yang dipilih di halaman lirik (indeks daftar lirik).
 * Looping berjalan kalau awal dan akhir terisi. Tidak disimpan: hilang saat ganti lagu atau aplikasi ditutup.
 */
data class AbLoop(
    val songId: String? = null,
    val startMs: Long? = null,
    val endMs: Long? = null,
    val lineStart: Int? = null,
    val lineEnd: Int? = null,
) {
    val open: Boolean get() = songId != null
    val active: Boolean get() = startMs != null && endMs != null && endMs > startMs
}

/** Jembatan UI <-> [PlaybackService] lewat MediaController. */
class PlayerConnection(
    private val context: Context,
    scope: CoroutineScope,
    /** true kalau lagu [id] bisa diputar tanpa internet (unduhan / lagu perangkat). */
    private val playableOffline: (String) -> Boolean = { true },
) {
    private var controller: MediaController? = null
    private val pending = ArrayDeque<(MediaController) -> Unit>()

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val _abLoop = MutableStateFlow(AbLoop())
    val abLoop: StateFlow<AbLoop> = _abLoop.asStateFlow()

    // Posisi lagu dipisah dari PlayerState: berubah tiap 500 ms, jadi kalau ikut di PlayerState seluruh layar
    // yang membaca state ini ikut direkomposisi terus selama lagu diputar (patah-patah di refresh rate tinggi).
    // Sekarang hanya komponen yang benar-benar menampilkan posisi (garis progres, slider) yang membacanya.
    private val _position = MutableStateFlow(0L)
    val position: StateFlow<Long> = _position.asStateFlow()

    // Antrean dibangun ulang hanya saat daftar / metadata berubah, bukan di setiap event pemutar.
    private var queueCache: List<SongItem> = emptyList()
    private var queueCacheCount = -1

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = sync(events)
    }

    init {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                val c = runCatching { future.get() }.getOrNull()
                if (c != null) {
                    controller = c
                    c.addListener(listener)
                    sync()
                    while (pending.isNotEmpty()) pending.removeFirst().invoke(c)
                }
            },
            ContextCompat.getMainExecutor(context),
        )

        // Jaringan putus / kembali tidak memicu event pemutar: sinkronkan ulang supaya ikon putar ikut benar.
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            val handler = android.os.Handler(android.os.Looper.getMainLooper())
            cm.registerDefaultNetworkCallback(object : android.net.ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: android.net.Network) { sync() }
                override fun onLost(network: android.net.Network) { sync() }
            }, handler)
        }

        // Posisi tidak punya event sendiri; poll ringan saat sedang bermain. Saat ulang A-B aktif, polling
        // dirapatkan hanya menjelang titik B (paling cepat tiap 30 ms) supaya lompatan ke A tepat, dan kembali
        // 500 ms begitu mode dimatikan, jadi tanpa A-B tidak ada beban tambahan.
        scope.launch {
            while (isActive) {
                var wait = 500L
                val c = controller
                if (c != null && c.isPlaying) {
                    var p = c.currentPosition.coerceAtLeast(0L)
                    val loop = _abLoop.value
                    if (loop.active && loop.songId == c.currentMediaItem?.mediaId) {
                        val a = loop.startMs!!
                        val b = loop.endMs!!
                        if (p >= b && p < b + AB_WINDOW_MS) {
                            c.seekTo(a)
                            p = a
                        }
                        // Pengguna menggeser lewat titik B: biarkan lagu jalan, loop tidak memaksa kembali.
                        wait = if (p <= b) (b - p).coerceIn(30L, 250L) else 500L
                    }
                    _position.value = p
                }
                delay(wait)
            }
        }
    }

    fun release() {
        controller?.removeListener(listener)
        controller?.release()
        controller = null
    }

    private fun sync(events: Player.Events? = null) {
        val c = controller ?: return
        val count = c.mediaItemCount
        val queueChanged = events == null || count != queueCacheCount || events.containsAny(
            Player.EVENT_TIMELINE_CHANGED,
            Player.EVENT_MEDIA_ITEM_TRANSITION,
            Player.EVENT_MEDIA_METADATA_CHANGED,
            Player.EVENT_PLAYLIST_METADATA_CHANGED,
        )
        if (queueChanged) {
            queueCache = List(count) { c.getMediaItemAt(it).toSongItem() }
            queueCacheCount = count
        }
        val queue = queueCache
        val index = c.currentMediaItemIndex
        val current = if (c.currentMediaItem != null) queue.getOrNull(index) else null
        // Ganti lagu: titik A-B milik lagu sebelumnya dibuang.
        val loopSong = _abLoop.value.songId
        if (loopSong != null && loopSong != current?.videoId) _abLoop.value = AbLoop()
        val duration = c.duration.takeIf { it != C.TIME_UNSET && it > 0 }
            ?: ((current?.durationSec ?: 0) * 1000L)
        val state = c.playbackState
        // Offline + lagu streaming yang belum bisa jalan: tombol putar jangan langsung berubah jadi "sedang diputar".
        val offlineStuck = current != null && state == Player.STATE_BUFFERING && isOffline() && !playableOffline(current.videoId)
        _state.value = PlayerState(
            current = current,
            isPlaying = c.playWhenReady && state != Player.STATE_IDLE && state != Player.STATE_ENDED && !offlineStuck,
            isBuffering = c.playWhenReady && state == Player.STATE_BUFFERING && !offlineStuck,
            durationMs = duration,
            hasNext = c.hasNextMediaItem(),
            hasPrevious = c.hasPreviousMediaItem(),
            shuffle = c.shuffleModeEnabled,
            repeatMode = c.repeatMode,
            queue = queue,
            currentIndex = index,
            error = c.playerError?.let { describeError(it) },
        )
        _position.value = c.currentPosition.coerceAtLeast(0L)
    }

    private fun isOffline(): Boolean = try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        caps == null || !caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (e: Exception) {
        false
    }

    private fun withController(block: (MediaController) -> Unit) {
        val c = controller
        if (c != null) block(c) else pending.addLast(block)
    }

    // ------------------------------------------------------------ perintah

    fun play(songs: List<SongItem>, index: Int) = withController { c ->
        c.setMediaItems(songs.map { it.toMediaItem() }, index, 0L)
        c.prepare()
        c.play()
    }

    fun append(songs: List<SongItem>) = withController { c ->
        c.addMediaItems(songs.map { it.toMediaItem() })
    }

    fun playNext(song: SongItem) = withController { c ->
        if (c.mediaItemCount == 0) {
            c.setMediaItem(song.toMediaItem())
            c.prepare()
            c.play()
        } else {
            c.addMediaItem(c.currentMediaItemIndex + 1, song.toMediaItem())
        }
    }

    /** Pindahkan satu lagu di antrean: [to] = posisi barunya setelah dipindah. Lagu yang sedang diputar tetap terus berbunyi. */
    fun moveQueueItem(from: Int, to: Int) = withController { c ->
        val n = c.mediaItemCount
        if (from in 0 until n && to in 0 until n && from != to) c.moveMediaItem(from, to)
    }

    /** Jadikan lagu di [index] sebagai berikutnya setelah lagu yang sedang diputar. */
    fun moveQueueItemNext(index: Int) = withController { c ->
        val n = c.mediaItemCount
        val cur = c.currentMediaItemIndex
        if (index !in 0 until n || cur < 0 || index == cur) return@withController
        // Dari atas lagu sekarang: setelah dicabut, lagu sekarang bergeser satu ke atas.
        val to = if (index < cur) cur else cur + 1
        if (to != index) c.moveMediaItem(index, to.coerceIn(0, n - 1))
    }

    /** Hapus satu lagu dari antrean (lagu yang sedang diputar tidak bisa dihapus dari sini). */
    fun removeQueueItem(index: Int) = withController { c ->
        if (index in 0 until c.mediaItemCount && index != c.currentMediaItemIndex) c.removeMediaItem(index)
    }

    /** Hapus semua lagu setelah yang sedang diputar. */
    fun clearUpcoming() = withController { c ->
        val cur = c.currentMediaItemIndex
        if (cur >= 0 && cur < c.mediaItemCount - 1) c.removeMediaItems(cur + 1, c.mediaItemCount)
    }

    fun togglePlay() = withController { c ->
        val active = _state.value.isPlaying
        if (active) {
            c.pause()
        } else {
            if (c.playbackState == Player.STATE_ENDED) c.seekToDefaultPosition()
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            c.play()
        }
    }

    fun next() = withController { it.seekToNextMediaItem() }
    fun previous() = withController { it.seekToPrevious() }

    /** Langsung ke lagu sebelumnya di antrean (tidak mengulang lagu ini dari awal seperti [previous]). */
    fun previousItem() = withController { it.seekToPreviousMediaItem() }
    fun seekTo(ms: Long) = withController { it.seekTo(ms) }
    fun skipTo(index: Int) = withController { it.seekToDefaultPosition(index) }

    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }

    fun cycleRepeat() = withController {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    /** Buka mode ulang untuk lagu yang sedang diputar (awal dan akhir masih kosong). */
    fun abOpen() {
        val id = _state.value.current?.videoId ?: return
        _abLoop.value = AbLoop(songId = id)
    }

    /**
     * Atur bagian yang diulang (ms lagu) dari baris lirik [lineStart]..[lineEnd]. [endMs] null = akhir lagu.
     * Awal dipaksa di dalam lagu dan akhir minimal [AB_MIN_MS] sesudah awal.
     */
    fun abSetRange(startMs: Long, endMs: Long?, lineStart: Int, lineEnd: Int) {
        if (!_abLoop.value.open) abOpen()
        if (!_abLoop.value.open) return
        val dur = _state.value.durationMs
        val a = startMs.coerceAtLeast(0L)
        var b = endMs ?: Long.MAX_VALUE
        if (dur > 0) b = b.coerceAtMost(dur - 250L)
        if (b == Long.MAX_VALUE) return
        b = b.coerceAtLeast(a + AB_MIN_MS)
        _abLoop.value = _abLoop.value.copy(startMs = a, endMs = b, lineStart = lineStart, lineEnd = lineEnd)
    }

    fun abClear() {
        _abLoop.value = AbLoop()
    }

    /** Posisi terkini (diekstrapolasi MediaController), dibaca di main thread. Untuk sinkronisasi lirik. */
    fun positionNow(): Long = controller?.currentPosition?.coerceAtLeast(0L) ?: 0L

    private companion object {
        /** Akhir bagian minimal sekian ms setelah awal. */
        const val AB_MIN_MS = 500L

        /** Lompat ke A hanya kalau posisi baru melewati B kurang dari ini; lebih jauh = pengguna menggeser sendiri. */
        const val AB_WINDOW_MS = 2_000L
    }

    fun currentMediaId(): String? = controller?.currentMediaItem?.mediaId
    fun queueSize(): Int = controller?.mediaItemCount ?: 0
}


/**
 * Pesan gagal putar untuk pengguna: nama error yang ramah (tanpa kode, nama client, atau alamat server).
 * Penyebab teknis lengkap sengaja tidak ditampilkan.
 */
private fun describeError(e: androidx.media3.common.PlaybackException): String {
    var c: Throwable? = e.cause
    var inner: app.tunes.innertube.InnerTubeException? = null
    while (c != null && inner == null) {
        inner = c as? app.tunes.innertube.InnerTubeException
        c = c.cause
    }
    return (inner ?: e).userMessage("Gagal memutar lagu, coba lagi").withPeriod()
}
