package app.tunes.player

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.PathParser
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import app.tunes.MainActivity
import app.tunes.R
import app.tunes.data.IslandButtonStyle
import app.tunes.data.IslandColor
import app.tunes.data.IslandShape
import app.tunes.data.IslandStyle
import app.tunes.lyrics.LrcParser
import app.tunes.lyrics.LyricLine
import app.tunes.lyrics.LyricsState
import app.tunes.ui.PaletteExtractor
import app.tunes.ui.SongPalette
import coil.imageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * Dynamic Island: kartu lagu yang melayang di atas layar (di atas aplikasi lain).
 *
 *  - Mini: kotak bersudut membulat berisi cover, judul, dan equalizer mini.
 *  - Ketuk mini -> membesar menjadi pemutar penuh. Satu nilai pecahan `f` (pegas fisika, bisa dipotong di tengah
 *    jalan dengan kecepatan tetap berlanjut) menggerakkan semuanya: ukuran kartu, sudut, dan elemen bersama
 *    (cover, judul, equalizer) yang berubah bentuk langsung dari kartu kecil ke besar. Artis, seek bar, waktu,
 *    tombol, dan tombol Love muncul bertahap berdasarkan `f`; isinya berukuran tetap di tengah dan dipotong kartu.
 *  - Tarik kartu besar ke bawah (seperti bottom sheet) -> masuk ke layar pemutar di aplikasi Olyuno.
 *  - Geser kartu (kecil maupun besar) ke kanan -> lagu sebelumnya (tidak bisa kalau tidak ada), ke kiri -> lagu berikutnya.
 *    Kartu mengikuti jari dengan tarikan karet, "tirai" ikon muncul di tepi, lalu kartu kembali dengan pegas.
 *    Geser kartu besar ke atas -> mengecil.
 *  - Membesar lalu mengecil lagi kalau: pengguna menyentuh / scroll di mana pun di luar kartu
 *    (lewat FLAG_WATCH_OUTSIDE_TOUCH), layar mati, atau 5 detik tanpa sentuhan sama sekali.
 *  - Muncul selama fitur dinyalakan, ada lagu di antrean, dan Olyuno sendiri tidak sedang dibuka.
 *    Dijeda pun kartu tetap tampil; hanya hilang kalau dimatikan dari pengaturan Olyuno
 *    (atau antrean kosong, mis. aplikasi digeser dari recent apps).
 *
 * Semua berjalan di thread utama (pemutar ExoPlayer juga dibuat di thread utama).
 */
class IslandOverlay(
    private val context: Context,
    private val player: Player,
    private val scope: CoroutineScope,
    private val enabled: StateFlow<Boolean>,
    private val appVisible: StateFlow<Boolean>,
    private val style: StateFlow<IslandStyle>,
    private val color: StateFlow<IslandColor>,
    private val customColor: StateFlow<Int>,
    /** Kelengkungan sudut 0f..1f (1f = bawaan gaya). */
    private val corner: StateFlow<Float>,
    /** Opasitas kartu (1f = tidak tembus). */
    private val opacity: StateFlow<Float>,
    /** Bentuk kartu kecil: persegi membulat atau bulat (hanya logo). */
    private val shape: StateFlow<IslandShape>,
    /** Lebar kartu besar (dp); seluruh kartu besar diskalakan sebanding (tinggi, teks, tombol ikut). */
    private val cardWidth: StateFlow<Float>,
    /** Skala ukuran teks (1f = bawaan) untuk judul, artis, dan waktu. */
    private val textScale: StateFlow<Float>,
    /** Gaya tombol kontrol: Terisi (bawaan) atau Garis tepi. */
    private val buttonStyle: StateFlow<IslandButtonStyle>,
    /** Tampilkan tombol kontrol di kartu besar (mati = kartu tanpa tombol dan lebih pendek). */
    private val showButtons: StateFlow<Boolean>,
    /** Tampilkan nama artis di kartu besar. */
    private val showArtist: StateFlow<Boolean>,
    /** Tampilkan nama lagu di kartu kecil dan besar. */
    private val showTitle: StateFlow<Boolean>,
    /** Tampilkan baris lirik yang sedang dinyanyikan di bawah seek bar kartu besar (kartu +24dp saat ada lirik tersinkron). */
    private val showLyrics: StateFlow<Boolean>,
    /** Kartu hanya tampil saat lagu diputar; disembunyikan begitu dijeda. */
    private val onlyWhenPlaying: StateFlow<Boolean>,
    /** Detik sampai kartu besar mengecil sendiri (bawaan 5). */
    private val collapseSec: StateFlow<Float>,
    /** Detik setelah dijeda sampai kartu disembunyikan (0 = langsung); dipakai bila [onlyWhenPlaying] nyala. */
    private val pauseHideSec: StateFlow<Float>,
    /** Geser kartu mendatar untuk ganti lagu (kanan = sebelumnya, kiri = berikutnya). */
    private val swipeToSkip: StateFlow<Boolean>,
    /** True kalau tampilan aplikasi sedang gelap (dipakai gaya Kaca & Biasa untuk memilih warna teks). */
    private val isDark: () -> Boolean,
    /** Level suara asli lagu; menggerakkan batang equalizer. */
    private val audioLevels: AudioLevels,
    /** Status suka sebuah lagu (id lagu -> aliran true/false); dipakai tombol Love di kartu besar. */
    private val isLikedFlow: (String) -> Flow<Boolean>,
    /** Balik status suka lagu (sama dengan tombol love di mini player, termasuk sinkron ke akun). */
    private val toggleLike: (MediaItem) -> Unit,
    /** Muat lirik lagu (cache, disk, atau jaringan). Hanya dipanggil saat kartu besar terbuka dan [showLyrics] nyala. */
    private val loadLyrics: suspend (MediaItem) -> LyricsState,
    /** Geseran waktu lirik per lagu (ms) yang diatur di layar lirik; dipakai sama persis di sini. */
    private val lyricsOffsetMs: (String) -> Int,
) {
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val density get() = context.resources.displayMetrics.density

    // ----------------------------------------------------------------- state
    private var allowed = false

    private var root: IslandRoot? = null
    private var exiting = false
    private val attached get() = root != null && !exiting

    private var expanded = false

    /** Id lagu saat pengguna menyapu kartu kecil ke atas: kartu disembunyikan sampai lagu berganti. */
    private var swipeDismissedFor: String? = null

    // ----------------------------------------------------------------- pegas
    /** F: 0 = mini, 1 = besar (boleh sedikit lebih). E: keberadaan kartu (masuk/keluar). X: geser mendatar (px). P: tarikan ke bawah (px). */
    private val sF = Spring(380f, 0.88f, 0f, 0.0008f, 0.02f)
    private val sE = Spring(320f, 0.86f, 0f, 0.0008f, 0.02f)
    private val sX = Spring(430f, 0.74f, 0f, 0.3f, 8f)
    private val sP = Spring(400f, 0.82f, 0f, 0.3f, 8f)
    /** L: baris lirik (0 = tanpa baris, 1 = baris tampil; kartu besar +[LYRIC_ROW_DP]dp, tombol turun sebesar itu). */
    private val sL = Spring(420f, 0.95f, 0f, 0.0008f, 0.02f)
    private val springs = listOf(sF, sE, sX, sP, sL)
    private val fraction get() = sF.x

    private var looping = false
    private var lastFrameNanos = 0L
    private val frameCb = Choreographer.FrameCallback { now -> safe { onFrame(now) } }
    private var layerOn = false
    private var draggingH = false

    // ----------------------------------------------------------------- ukuran
    private var miniW = 0
    private var miniH = 0
    private var expW = 0
    private var expH = 0

    /** Ukuran dasar kartu besar (tata letak asli) dan skala yang dipilih pengguna (<= 1). */
    private var baseW = 0
    private var baseH = 0
    private var sizeScale = 1f
    private var topOffset = 0

    // ----------------------------------------------------------------- view
    private var card: IslandCard? = null
    private var ex: FrameLayout? = null
    private var art: ImageView? = null
    private var title: TextView? = null
    private var artist: TextView? = null
    private var eq: EqualizerView? = null
    private var heart: HeartView? = null
    private var curtainL: CurtainView? = null
    private var curtainR: CurtainView? = null
    private var seek: SeekBarView? = null
    private var elapsed: TextView? = null
    private var total: TextView? = null
    private var playBtn: ImageView? = null
    private var prevBtn: ImageView? = null
    private var nextBtn: ImageView? = null
    private var holders: List<View> = emptyList()
    private var controls: LinearLayout? = null
    private var handle: View? = null
    private var lyric: IslandLyricView? = null
    /** Ukuran font judul yang terakhir dipasang (sp); diganti hanya kalau pengaturan skala teks berubah. */
    private var titleSizeSp = -1f
    private var look: Look = Look.IPhone(0f, 0f)
    private var miniR = 0f
    private var bigR = 0f
    private var artRadius = 0f
    private var shownPlaying: Boolean? = null
    private var artUrl: String? = null
    private var glassBmp: Bitmap? = null
    private var palette: SongPalette = SongPalette.Default

    // ----------------------------------------------------------------- ganti lagu (cover, judul, artis keluar lalu masuk)
    private var swapX = 0f
    private var swapA = 1f
    private var swapAnim: ValueAnimator? = null
    private var holdBind = false

    // ----------------------------------------------------------------- Love
    private var likeJob: Job? = null
    private var likeId: String? = null

    // ----------------------------------------------------------------- lirik
    /** Id lagu yang liriknya sedang / sudah dimuat untuk kartu ini. */
    private var lyricsId: String? = null
    /** Baris lirik tersinkron lagu ini; null = belum dimuat, tidak ada, atau tidak tersinkron (baris tidak tampil). */
    private var lyricLines: List<LyricLine>? = null
    private var lyricIdx = -2
    private var lyricsJob: Job? = null
    /** Animasi ganti baris: 0 -> 1 (geser naik 7dp sambil muncul). */
    private var lyricA = 1f
    private var lyricAnim: ValueAnimator? = null

    /**
     * Semua kode island berjalan di thread utama proses yang SAMA dengan aplikasi, jadi satu exception di sini
     * (jendela sudah dilepas, view belum siap, dll.) akan mematikan seluruh Olyuno. Bungkus tiap pintu masuk:
     * kalau ada yang gagal, island dilepas diam-diam dan aplikasi tetap hidup.
     */
    private inline fun safe(block: () -> Unit) {
        try {
            block()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { removeNow() }
        }
    }

    private val collapseRunnable = Runnable { safe { collapse() } }

    /** Kartu sudah disembunyikan karena dijeda terlalu lama; pengatur waktunya sedang berjalan. */
    private var pauseHidden = false
    private var pausePending = false
    private val pauseHideRunnable = Runnable {
        safe {
            pausePending = false
            pauseHidden = true
            refresh()
        }
    }

    /** Mulai / batalkan hitungan mundur sembunyi-setelah-dijeda sesuai status pemutaran terkini. */
    private fun updatePauseHide() {
        if (!onlyWhenPlaying.value || isActive()) {
            handler.removeCallbacks(pauseHideRunnable)
            pausePending = false
            pauseHidden = false
            return
        }
        if (pauseHidden || pausePending) return
        val ms = (pauseHideSec.value * 1000f).toLong()
        if (ms <= 0L) {
            pauseHidden = true
        } else {
            pausePending = true
            handler.postDelayed(pauseHideRunnable, ms)
        }
    }
    private val ticker = object : Runnable {
        override fun run() {
            if (!expanded || !attached) return
            safe {
                updateProgress()
                updateLyric()
                lyric?.kick() // lanjutkan geser / sorotan lirik kalau lagu baru diputar lagi
                handler.postDelayed(this, 250)
            }
        }
    }

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = safe { refresh() }
    }

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            safe { collapse(animate = false) }
        }
    }

    // =================================================================== siklus hidup

    fun start() {
        player.addListener(listener)
        ContextCompat.registerReceiver(
            context, screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        scope.launch {
            combine(enabled, appVisible) { e, visible -> e && !visible }.collect {
                safe {
                    allowed = it
                    // Olyuno dibuka / island dimatikan: lepas jendela saat itu juga (tanpa animasi keluar yang masih
                    // berjalan saat aktivitas sedang dimulai); animasi hanya dipakai untuk sebab lain (mis. dijeda).
                    if (!it && root != null) removeNow() else refresh()
                }
            }
        }
        // Pengaturan "hanya saat diputar" berubah: pasang / lepas kartu langsung.
        scope.launch { onlyWhenPlaying.collect { safe { refresh() } } }
        // "Tampilkan lirik" nyala / mati: muat lirik lagu ini (kalau kartu terbuka) atau tutup barisnya.
        scope.launch { showLyrics.collect { safe { onLyricsPrefChanged() } } }
        // Lama jeda diubah: hitung ulang dari awal.
        scope.launch {
            pauseHideSec.collect {
                safe {
                    handler.removeCallbacks(pauseHideRunnable)
                    pausePending = false
                    refresh()
                }
            }
        }
        scope.launch {
            combine(
                combine(style, color, customColor, corner, opacity) { _, _, _, _, _ -> },
                combine(shape, cardWidth, textScale, buttonStyle) { _, _, _, _ -> },
                combine(showButtons, showArtist, showTitle) { _, _, _ -> },
            ) { _, _, _ -> }.collect {
                safe {
                    if (root != null) {
                        computeSizes()
                        applySizes()
                        applyMiniShape()
                        applyContentVisibility()
                        applyStyle()
                        renderAll()
                    }
                }
            }
        }
        refresh()
    }

    fun release() {
        player.removeListener(listener)
        runCatching { context.unregisterReceiver(screenOff) }
        handler.removeCallbacksAndMessages(null)
        removeNow()
    }

    /** Layar diputar / ukuran berubah: hitung ulang ukuran kartu. */
    fun onConfigurationChanged() = safe {
        val r = root ?: return@safe
        computeSizes()
        applySizes()
        applyStyle()
        renderAll()
        val lp = r.layoutParams as? WindowManager.LayoutParams ?: return@safe
        lp.y = topOffset - dp(TOP_PAD_DP)
        val big = windowBig ?: false
        lp.width = windowW(big)
        lp.height = windowH(big)
        runCatching { wm.updateViewLayout(r, lp) }
    }

    // =================================================================== reaksi pemutar

    private fun isActive(): Boolean =
        player.playWhenReady && player.playbackState != Player.STATE_IDLE && player.playbackState != Player.STATE_ENDED

    private fun refresh() {
        updatePauseHide()
        val current = player.currentMediaItem
        if (swipeDismissedFor != null && current?.mediaId != swipeDismissedFor) swipeDismissedFor = null
        val show = allowed && current != null && swipeDismissedFor == null &&
            (!onlyWhenPlaying.value || isActive() || !pauseHidden)
        if (show) {
            if (!attached) attach()
            if (attached) bind()
        } else if (attached) {
            detach()
        }
    }

    // =================================================================== pasang / lepas jendela

    private fun attach() {
        val existing = root
        if (existing != null) {
            // Sedang animasi keluar tapi diminta tampil lagi: pegas masuk menarik kartu kembali dari posisi sekarang.
            if (exiting) {
                exiting = false
                sE.go(1f)
                if (expanded) scheduleCollapse()
                kick()
            }
            return
        }
        if (!Settings.canDrawOverlays(context)) return

        // "Hapus animasi" di pengaturan sistem: pegas tanpa pantulan sama sekali.
        val reduce = runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
        springs.forEach { it.z = if (reduce) 1f else it.zBase }

        computeSizes()
        val r = buildViews()
        windowBig = false
        val lp = WindowManager.LayoutParams(
            windowW(false),
            windowH(false),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = topOffset - dp(TOP_PAD_DP)
        }
        noMoveAnimation(lp)
        // Awal: kartu belum terlihat (E = 0), lalu pegas masuk (skala 0.8 -> 1, turun 10dp, alpha cepat).
        expanded = false
        shownPlaying = null
        artUrl = null
        swapX = 0f
        swapA = 1f
        holdBind = false
        sF.set(0f)
        sP.set(0f)
        sX.set(0f)
        sE.set(0f)
        sL.set(0f)
        renderAll()
        try {
            wm.addView(r, lp)
        } catch (e: Exception) {
            return
        }
        root = r
        exiting = false
        sE.go(1f)
        kick()
    }

    private fun detach() {
        root ?: return
        handler.removeCallbacks(collapseRunnable)
        handler.removeCallbacks(ticker)
        // Keluar halus dengan pegas yang sama (tanpa akselerasi mendadak); jendela dilepas saat pegas diam.
        exiting = true
        sE.go(0f)
        kick()
    }

    private fun removeNow() {
        handler.removeCallbacks(collapseRunnable)
        handler.removeCallbacks(ticker)
        runCatching { Choreographer.getInstance().removeFrameCallback(frameCb) }
        looping = false
        lastFrameNanos = 0L
        swapAnim?.cancel()
        swapAnim = null
        likeJob?.cancel()
        likeJob = null
        likeId = null
        lyricsJob?.cancel()
        lyricsJob = null
        lyricAnim?.cancel()
        lyricAnim = null
        lyricLines = null
        lyricsId = null
        lyricIdx = -2
        lyricA = 1f
        heart?.cancelAnims()
        curtainL?.cancelAnims()
        curtainR?.cancelAnims()
        val old = root
        root = null
        exiting = false
        old?.let { runCatching { wm.removeViewImmediate(it) } }
        card = null
        ex = null
        art = null
        title = null
        titleSizeSp = -1f
        artist = null
        eq = null
        heart = null
        curtainL = null
        curtainR = null
        controls = null
        holders = emptyList()
        seek = null
        elapsed = null
        total = null
        playBtn = null
        prevBtn = null
        nextBtn = null
        handle = null
        lyric = null
        layerOn = false
        draggingH = false
        holdBind = false
        swapX = 0f
        swapA = 1f
        expanded = false
        springs.forEach { it.set(0f) }
    }

    // =================================================================== bangun tampilan

    private fun computeSizes() {
        val dm = context.resources.displayMetrics
        val screenW = dm.widthPixels
        baseW = minOf(screenW - dp(24), dp(400))
        // Tanpa tombol kontrol (baris 52dp) kartu besar lebih pendek.
        baseH = if (showButtons.value) dp(184) else dp(132)
        val wantW = dp(cardWidth.value).coerceAtLeast(dp(240)).coerceAtMost(baseW)
        sizeScale = wantW.toFloat() / baseW
        expW = wantW
        expH = (baseH * sizeScale).toInt()
        miniH = dp(40)
        miniW = if (isCircle()) miniH else minOf(dp(196), expW)
        val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        val statusBar = if (id > 0) context.resources.getDimensionPixelSize(id) else dp(24)
        topOffset = statusBar + dp(6)
    }

    private fun buildViews(): IslandRoot {
        val c = context
        val r = IslandRoot(c)
        // Ruang kosong di sekeliling kartu supaya kartu yang bergeser (tarikan karet + pegas balik) dan skala masuk
        // tidak terpotong jendela.
        r.setPadding(dp(SWIPE_PAD_DP), dp(TOP_PAD_DP), dp(SWIPE_PAD_DP), 0)
        val cd = IslandCard(c)

        // ---- isi kartu besar (ukuran tetap di tengah, dipotong kartu; tidak di-reflow)
        val exl = FrameLayout(c)

        val sk = SeekBarView(c).apply {
            onDrag = { f -> elapsed?.text = fmt((f * durationMs()).toLong()) }
            onSeek = { f ->
                val d = durationMs()
                if (d > 0) {
                    val ms = (f * d).toLong()
                    elapsed?.text = fmt(ms)
                    // Pindah posisi tidak butuh play: pemutar yang belum disiapkan disiapkan dulu tanpa memutar.
                    if (player.playbackState == Player.STATE_IDLE) player.prepare()
                    player.seekTo(ms)
                    scheduleCollapse()
                }
            }
        }
        exl.addView(sk, FrameLayout.LayoutParams(0, dp(32), Gravity.TOP or Gravity.LEFT))

        val el = TextView(c).apply { styleTime() }
        val tt = TextView(c).apply { styleTime() }
        exl.addView(
            el,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.LEFT)
                .apply { leftMargin = dp(16); topMargin = dp(98) },
        )
        exl.addView(
            tt,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.RIGHT)
                .apply { rightMargin = dp(16); topMargin = dp(98) },
        )

        // Baris lirik: satu baris di bawah waktu seek, di atas tombol. Tidak terlihat (alpha 0) dan tidak memakai tinggi
        // sampai lagu punya lirik tersinkron; lebarnya diatur di applySizes, tingginya ditambah ke kartu oleh pegas sL.
        // Baris panjang tidak dipotong "...": bergeser sendiri mengikuti nyanyian dan bisa digeser manual; kalau
        // layanan lirik membawa waktu per kata, sorotan menyapu per huruf (lihat IslandLyricView).
        val ly = IslandLyricView(c).apply {
            alpha = 0f
            positionMs = {
                val id = lyricsId
                player.currentPosition.coerceAtLeast(0L) + (if (id != null) lyricsOffsetMs(id) else 0) + LYRIC_LEAD_MS
            }
            isPlaying = { player.isPlaying }
        }
        exl.addView(
            ly,
            FrameLayout.LayoutParams(0, dp(LYRIC_ROW_DP), Gravity.TOP or Gravity.LEFT).apply { topMargin = dp(LYRIC_TOP_DP) },
        )

        val ctl = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val prev = ImageView(c).apply {
            setImageResource(R.drawable.ic_island_prev)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            pressFeedback(0.86f)
            setOnClickListener { skipFromButton(-1) }
        }
        val play = ImageView(c).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.TRANSPARENT)
            }
            setPadding(dp(14), dp(14), dp(14), dp(14))
            pressFeedback(0.86f)
            setOnClickListener { togglePlay() }
        }
        val next = ImageView(c).apply {
            setImageResource(R.drawable.ic_island_next)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            pressFeedback(0.86f)
            setOnClickListener { skipFromButton(1) }
        }
        // Tiap tombol dibungkus: pembungkus dipakai animasi muncul (alpha + skala 0.7 -> 1), tombol sendiri dipakai efek tekan.
        val hPrev = holder(prev)
        val hPlay = holder(play)
        val hNext = holder(next)
        ctl.addView(hPrev, LinearLayout.LayoutParams(dp(44), dp(44)))
        ctl.addView(
            hPlay,
            LinearLayout.LayoutParams(dp(52), dp(52)).apply {
                marginStart = dp(22)
                marginEnd = dp(22)
            },
        )
        ctl.addView(hNext, LinearLayout.LayoutParams(dp(44), dp(44)))
        exl.addView(
            ctl,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56), Gravity.TOP or Gravity.LEFT)
                .apply { topMargin = dp(118) },
        )

        // Tombol Love: kotak 40dp, ikon hati 22dp. Tidak memicu geseran/tutup kartu (lihat exempt di IslandCard).
        val ht = HeartView(c).apply {
            pressFeedback(0.9f)
            setOnClickListener {
                val item = player.currentMediaItem ?: return@setOnClickListener
                val to = !liked
                setLiked(to, animate = true)
                pop(to)
                safe { toggleLike(item) }
            }
        }
        exl.addView(
            ht,
            FrameLayout.LayoutParams(dp(40), dp(40), Gravity.TOP or Gravity.RIGHT).apply {
                rightMargin = dp(44)
                topMargin = dp(20)
            },
        )
        cd.addView(exl)

        // ---- elemen bersama (cover, judul, equalizer) + artis: ditaruh langsung di kartu, ditata per frame oleh applyFraction
        val aImg = ImageView(c).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(0x24FFFFFF)
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, artRadius)
                }
            }
            clipToOutline = true
            setOnClickListener { if (expanded) openApp() else expand() }
        }
        cd.addView(aImg, FrameLayout.LayoutParams(dp(24), dp(24), Gravity.TOP or Gravity.LEFT))

        val tTitle = TextView(c).apply {
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            marqueeRepeatLimit = -1
            setOnClickListener { if (expanded) openApp() else expand() }
        }
        cd.addView(
            tTitle,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.LEFT),
        )

        val tArtist = TextView(c).apply {
            setTextColor(0xB3FFFFFF.toInt())
            textSize = 13f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setOnClickListener { if (expanded) openApp() else expand() }
        }
        cd.addView(
            tArtist,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.LEFT),
        )

        val e = EqualizerView(c, audioLevels)
        cd.addView(e, FrameLayout.LayoutParams(dp(20), dp(18), Gravity.TOP or Gravity.RIGHT))

        // Garis pegangan seperti bottom sheet: tanda bahwa kartu besar bisa ditarik ke bawah.
        val hd = View(c).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(2f).toFloat()
                setColor(0x59FFFFFF)
            }
        }
        cd.addView(
            hd,
            FrameLayout.LayoutParams(dp(36), dp(4), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(8) },
        )

        // Tirai di tepi kartu saat disapu mendatar (kiri = ikon sebelumnya, kanan = ikon berikutnya).
        val cl = CurtainView(c, right = false, iconRes = R.drawable.ic_island_prev)
        val cr = CurtainView(c, right = true, iconRes = R.drawable.ic_island_next)
        cd.addView(cl, FrameLayout.LayoutParams(dp(84), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.LEFT))
        cd.addView(cr, FrameLayout.LayoutParams(dp(84), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.RIGHT))

        cd.dragEnabled = { expanded }
        cd.onSwipeAway = { collapse() }
        cd.swipeEnabled = { swipeToSkip.value }
        cd.onHStart = { safe { onHStart() } }
        cd.onHDrag = { dx -> safe { onHDrag(dx) } }
        cd.onHEnd = { dx, vx -> safe { onHEnd(dx, vx) } }
        // Kartu kecil disapu kasar: ke atas = tutup island, ke bawah = buka kartu besar.
        val closeIsland = {
            safe {
                swipeDismissedFor = player.currentMediaItem?.mediaId
                refresh()
            }
        }
        cd.onMiniFlingUp = closeIsland
        // Kartu besar disapu kasar ke atas: langsung tutup island (sapuan pelan hanya mengecilkan).
        cd.onBigFlingUp = closeIsland
        cd.onMiniFlingDown = { safe { expand() } }
        // Tarik ke bawah: kartu meregang mengikuti jari dengan tarikan karet (maks 70dp), lepas kembali dengan pegas.
        cd.onPull = { dy ->
            safe {
                sP.set(rub(dy, dp(70f).toFloat(), 2.4f).coerceAtLeast(0f))
                applyFraction(sF.x)
            }
        }
        cd.onPullEnd = { dy ->
            safe {
                if (dy >= dp(70f)) {
                    openApp()
                } else {
                    sP.go(0f)
                    kick()
                }
            }
        }
        cd.setOnClickListener { if (!expanded) expand() }
        r.addView(cd)

        r.onOutside = { if (expanded) collapse() }
        r.onInteract = { if (expanded) scheduleCollapse() }

        card = cd
        ex = exl
        art = aImg
        title = tTitle
        artist = tArtist
        eq = e
        heart = ht
        curtainL = cl
        curtainR = cr
        seek = sk
        elapsed = el
        total = tt
        playBtn = play
        prevBtn = prev
        nextBtn = next
        holders = listOf(hPrev, hPlay, hNext)
        controls = ctl
        handle = hd
        lyric = ly
        applySizes()
        applyMiniShape()
        applyContentVisibility()
        applyStyle()
        return r
    }

    /** Ukuran teks bawaan (sp) dikalikan skala pilihan: judul mini 12, judul besar 16, artis 13, waktu 11 (diatur per frame di applyFraction). */
    private fun applyTextSize() {
        val s = textScale.value * sizeScale
        artist?.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f * s)
        elapsed?.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f * textScale.value)
        total?.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f * textScale.value)
        lyric?.setTextSizeSp(14f * textScale.value)
    }

    /** Ikon putar / jeda sesuai gaya tombol aktif. */
    private fun playRes(active: Boolean): Int {
        val outline = buttonStyle.value == IslandButtonStyle.Outline
        return when {
            active && outline -> R.drawable.ic_island_pause_outline
            active -> R.drawable.ic_island_pause
            outline -> R.drawable.ic_island_play_outline
            else -> R.drawable.ic_island_play
        }
    }

    private fun isCircle() = shape.value == IslandShape.Circle

    /** Bentuk Bulat: hanya logo di tengah (judul & equalizer baru muncul saat kartu membesar); Persegi membulat: tata letak biasa. */
    private fun applyMiniShape() {
        art?.invalidateOutline()
    }

    /** Tombol kontrol, nama artis, dan nama lagu mengikuti pengaturan tampil/sembunyi. */
    private fun applyContentVisibility() {
        controls?.visibility = if (showButtons.value) View.VISIBLE else View.GONE
    }

    private fun applySizes() {
        val cd = card ?: return
        val s = sizeScale
        // Isi kartu besar tetap berukuran dasar di tengah-atas, lalu diskalakan dari tengah-atas supaya semua isinya ikut.
        ex?.apply {
            layoutParams = FrameLayout.LayoutParams(baseW, baseH, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
            pivotX = baseW / 2f
            pivotY = 0f
            scaleX = s
            scaleY = s
        }
        seek?.let {
            val lp = it.layoutParams as FrameLayout.LayoutParams
            lp.width = baseW - dp(32)
            lp.leftMargin = dp(16)
            lp.topMargin = dp(69)
            it.layoutParams = lp
        }
        lyric?.let {
            val lp = it.layoutParams as FrameLayout.LayoutParams
            lp.width = baseW - dp(32)
            lp.leftMargin = dp(16)
            lp.topMargin = dp(LYRIC_TOP_DP)
            it.layoutParams = lp
        }
        artist?.let {
            val lp = it.layoutParams as FrameLayout.LayoutParams
            lp.width = ((baseW - dp(168)) * s).toInt().coerceAtLeast(dp(40))
            lp.leftMargin = (dp(80) * s).toInt()
            lp.topMargin = ((if (showTitle.value) dp(44) else dp(32)) * s).toInt()
            it.layoutParams = lp
        }
        eq?.apply {
            pivotX = dp(20).toFloat()
            pivotY = dp(9).toFloat()
        }
        applyTextSize()
        cd.layoutParams = FrameLayout.LayoutParams(miniW, miniH, Gravity.CENTER_HORIZONTAL)
    }

    private fun TextView.styleTime() {
        setTextColor(0x99FFFFFF.toInt())
        textSize = 11f
        maxLines = 1
    }

    private fun holder(v: View): FrameLayout =
        FrameLayout(context).apply { addView(v, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)) }

    /**
     * Tombol mengecil sedikit saat ditekan (tidak menelan klik). Sentuhan yang mulai di tombol juga ditandai
     * `exempt` supaya tidak memicu geseran atau tarikan kartu.
     */
    private fun View.pressFeedback(pressed: Float) {
        setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    card?.exempt = true
                    v.animate().scaleX(pressed).scaleY(pressed).setDuration(90).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(160).start()
            }
            false
        }
    }

    // =================================================================== gerak: pegas, bingkai, tata letak

    private fun eo(t: Float): Float = 1f - (1f - t).pow(3)
    private fun seg(f: Float, a: Float, b: Float): Float = eo(((f - a) / (b - a)).coerceIn(0f, 1f))

    /** Tarikan karet: makin jauh makin berat, mendekati [cap] tanpa pernah melewatinya. */
    private fun rub(d: Float, cap: Float, k: Float): Float = sign(d) * cap * (1f - exp(-abs(d) / (cap * k)))

    private fun kick() {
        if (looping || root == null) return
        looping = true
        lastFrameNanos = 0L
        Choreographer.getInstance().postFrameCallback(frameCb)
    }

    private fun allSettled() = springs.all { it.settled }

    private fun onFrame(nowNanos: Long) {
        if (root == null) {
            looping = false
            return
        }
        val dt = if (lastFrameNanos == 0L) 1f / 60f else ((nowNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.033f)
        lastFrameNanos = nowNanos
        springs.forEach { it.step(dt) }
        renderAll()
        if (allSettled()) {
            looping = false
            lastFrameNanos = 0L
            onSettled()
        } else {
            Choreographer.getInstance().postFrameCallback(frameCb)
        }
    }

    private fun onSettled() {
        updateLayer()
        if (exiting && sE.t == 0f) {
            removeNow()
            return
        }
        if (expanded && sF.x > 0.99f) setMarquee(true)
    }

    private fun renderAll() {
        applyFraction(sF.x)
        applyMotion()
        updateLayer()
        syncWindow()
    }

    // ---- ukuran jendela: eksplisit, bukan WRAP_CONTENT
    // Jendela overlay WRAP_CONTENT kadang tidak ikut membesar saat kartu melebar lewat layoutParams (terlihat
    // di beberapa launcher), sehingga kartu besar terpotong di kiri/kanan/atas. Jadi jendela diberi ukuran pasti:
    // ukuran kartu besar selama kartu terbuka atau masih bergerak, ukuran kartu kecil kalau sudah diam dan tertutup.

    /** null = belum dipasang; true = ukuran besar, false = ukuran kecil. */
    private var windowBig: Boolean? = null

    private fun windowW(big: Boolean): Int =
        (if (big) maxOf(expW, miniW) else miniW) + dp(SWIPE_PAD_DP) * 2

    private fun windowH(big: Boolean): Int =
        dp(TOP_PAD_DP) + if (big) maxOf(expH, miniH) + dp(LYRIC_ROW_DP) + dp(70) + dp(16) else miniH + dp(16)

    /**
     * Beberapa ROM (mis. MIUI) menganimasikan perubahan ukuran/posisi jendela overlay: saat jendela mengecil di akhir
     * penutupan kartu, isinya terlihat meluncur ke kiri sesaat lalu kembali ke tengah. Animasi itu dimatikan lewat
     * flag PRIVATE_FLAG_NO_MOVE_ANIMATION (0x40) dan windowAnimations = 0. Flag tersembunyi: kalau tidak bisa dipasang
     * di ROM tertentu, diabaikan tanpa efek lain.
     */
    private fun noMoveAnimation(lp: WindowManager.LayoutParams) {
        lp.windowAnimations = 0
        runCatching {
            val f = WindowManager.LayoutParams::class.java.getField("privateFlags")
            f.setInt(lp, f.getInt(lp) or 0x00000040)
        }
    }

    private fun syncWindow() {
        val r = root ?: return
        if (!attached) return
        val big = expanded || !sF.settled || !sP.settled || sF.x > 0.001f
        if (big == windowBig) return
        val lp = r.layoutParams as? WindowManager.LayoutParams ?: return
        windowBig = big
        lp.width = windowW(big)
        lp.height = windowH(big)
        noMoveAnimation(lp)
        runCatching { wm.updateViewLayout(r, lp) }
    }

    /** Hardware layer hanya saat kartu cuma bergeser / masuk / keluar (ukuran tetap); saat ukuran berubah layer tidak membantu. */
    private fun updateLayer() {
        val cd = card ?: return
        val want = sF.settled && sP.settled && (!sE.settled || !sX.settled || draggingH)
        if (want != layerOn) {
            layerOn = want
            cd.setLayerType(if (want) View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_NONE, null)
        }
    }

    /** Masuk/keluar kartu (skala, turun, alpha) dan geser mendatar + tirai. */
    private fun applyMotion() {
        val cd = card ?: return
        val e = sE.x
        val w = (cd.layoutParams?.width ?: miniW)
        cd.pivotX = w / 2f
        cd.pivotY = 0f
        val sc = lerp(0.8f, 1f, e).coerceIn(0.5f, 1.1f)
        cd.scaleX = sc
        cd.scaleY = sc
        cd.translationX = sX.x
        cd.translationY = lerp(-dp(10f).toFloat(), 0f, e)
        cd.alpha = opacity.value * (e * 2.2f).coerceIn(0f, 1f)
        val x = sX.x
        val ok = if (x > 0f) player.hasPreviousMediaItem() else player.hasNextMediaItem()
        val hp = if (ok) (abs(x) / dp(13f)).coerceIn(0f, 1f) else 0f
        curtainL?.apply { alpha = if (x > 0f) hp else 0f; setProgress(hp) }
        curtainR?.apply { alpha = if (x < 0f) hp else 0f; setProgress(hp) }
    }

    /**
     * f = 0 mini, f = 1 besar (boleh sedikit lebih dari 1 saat pegas melampaui target). Menata ukuran kartu dan posisi
     * elemen bersama (cover, judul, equalizer) langsung dari satu nilai f; elemen lain muncul bertahap.
     */
    private fun applyFraction(f: Float) {
        val cd = card ?: return
        val lp = cd.layoutParams as? FrameLayout.LayoutParams ?: return
        val fc = f.coerceIn(0f, 1f)
        val s = sizeScale
        val circle = isCircle()
        lp.width = lerp(miniW.toFloat(), expW.toFloat(), f).toInt().coerceAtLeast(dp(40))
        lp.height = (lerp(miniH.toFloat(), expH + lyricExtra(), f) + sP.x * fc).toInt().coerceAtLeast(dp(24))
        cd.layoutParams = lp
        cd.radius = lerp(miniR, bigR, fc)

        // Cover: 24dp -> 52dp (x 8 -> 16, y 8 -> 14, radius 7 -> 12); mini Bulat: 28dp di tengah.
        art?.let { a ->
            val s0 = dp(if (circle) 28 else 24).toFloat()
            val x0 = if (circle) dp(6).toFloat() else dp(8).toFloat()
            val y0 = x0
            val size = lerp(s0, dp(52) * s, f).toInt().coerceAtLeast(1)
            val alp = a.layoutParams as FrameLayout.LayoutParams
            alp.width = size
            alp.height = size
            alp.leftMargin = lerp(x0, dp(16) * s, f).toInt()
            alp.topMargin = lerp(y0, dp(14) * s, f).toInt()
            a.layoutParams = alp
            val r = lerp(if (circle) s0 / 2f else dp(7).toFloat(), dp(12) * s, fc)
            if (abs(r - artRadius) > 0.4f) {
                artRadius = r
                a.invalidateOutline()
            }
        }
        // Judul: font 12 -> 16sp, x 40 -> 80, y 13 -> 23, lebar 120 -> (lebar kartu - 168).
        // Ukuran font judul tetap di ukuran besar; mengecil ke ukuran mini lewat skala (bukan ganti font tiap frame),
        // jadi huruf tidak bergetar saat kartu membesar / mengecil. Lebar tata letak dibagi skala supaya lebar yang
        // terlihat tetap 120dp (mini) -> lebar kartu - 168dp (besar).
        title?.let { t ->
            val bigSp = 16f * textScale.value * s
            if (abs(bigSp - titleSizeSp) > 0.001f) {
                titleSizeSp = bigSp
                t.setTextSize(TypedValue.COMPLEX_UNIT_SP, bigSp)
            }
            val k = lerp(0.75f / s, 1f, f).coerceAtLeast(0.1f)
            val hb = t.lineHeight.toFloat()
            val visTop = lerp(dp(13).toFloat(), dp(23) * s, f)
            val visW = lerp(dp(120).toFloat(), (baseW - dp(168)) * s, f)
            val tlp = t.layoutParams as FrameLayout.LayoutParams
            tlp.leftMargin = lerp(dp(40).toFloat(), dp(80) * s, f).toInt()
            tlp.topMargin = (visTop - hb * (1f - k) / 2f).toInt()
            tlp.width = (visW / k).toInt().coerceAtLeast(dp(40))
            t.layoutParams = tlp
            t.pivotX = 0f
            t.pivotY = hb / 2f
            t.scaleX = k
            t.scaleY = k
        }
        // Equalizer: pindah ke kanan dan membesar sampai 1.25x (berpusat di sisi kanan).
        eq?.let { e ->
            val elp = e.layoutParams as FrameLayout.LayoutParams
            elp.rightMargin = lerp(dp(12).toFloat(), dp(16) * s, f).toInt()
            elp.topMargin = lerp(dp(11).toFloat(), dp(31) * s, f).toInt()
            e.layoutParams = elp
            val k = lerp(1f, 1.25f * s, f)
            e.scaleX = k
            e.scaleY = k
        }
        applyLyricRow()
        applyAlphas(f)
    }

    /** Tambahan tinggi kartu besar (px, sudah diskalakan) saat baris lirik tampil. */
    private fun lyricExtra(): Float = dp(LYRIC_ROW_DP) * sL.x.coerceIn(0f, 1f) * sizeScale

    /** Baris lirik muncul: isi besar dan tombol turun sebesar tinggi baris (tinggi kartu: [lyricExtra]). Hanya menyentuh tata letak saat nilainya berubah. */
    private fun applyLyricRow() {
        val extra = (dp(LYRIC_ROW_DP) * sL.x.coerceIn(0f, 1f)).toInt()
        ex?.let { e ->
            val elp = e.layoutParams as? FrameLayout.LayoutParams ?: return@let
            val h = baseH + extra
            if (elp.height != h) {
                elp.height = h
                e.layoutParams = elp
            }
        }
        controls?.let { c ->
            val clp = c.layoutParams as? FrameLayout.LayoutParams ?: return@let
            val top = dp(118) + extra
            if (clp.topMargin != top) {
                clp.topMargin = top
                c.layoutParams = clp
            }
        }
    }

    /** Alpha / skala bertahap per segmen (easeOutCubic) dan efek ganti lagu. Murah: tidak mengubah tata letak. */
    private fun applyAlphas(f: Float) {
        val circle = isCircle()
        val s = sizeScale
        val sw = swapA
        art?.apply { alpha = sw; translationX = swapX }
        val circleIn = if (circle) seg(f, 0.25f, 0.6f) else 1f
        title?.apply {
            alpha = if (showTitle.value) sw * circleIn else 0f
            translationX = swapX
        }
        eq?.alpha = circleIn
        val g = seg(f, 0.35f, 0.8f)
        artist?.apply {
            alpha = if (showArtist.value) sw * g else 0f
            translationX = swapX
            translationY = (1f - g) * dp(5f) * s
        }
        val g2 = seg(f, 0.45f, 0.85f)
        // Isi besar tidak menerima sentuhan sebelum mulai terlihat (kalau tidak, tombol tak terlihat bisa tertekan di kartu kecil).
        ex?.visibility = if (f < 0.4f) View.INVISIBLE else View.VISIBLE
        seek?.apply { alpha = g2; scaleX = lerp(0.9f, 1f, g2) }
        elapsed?.alpha = g2
        total?.alpha = g2
        lyric?.alpha = g2 * lyricA * sL.x.coerceIn(0f, 1f)
        heart?.alpha = g2
        holders.forEachIndexed { i, h ->
            val o = seg(f, BTN_FROM[i], BTN_TO[i])
            h.alpha = o
            val k = lerp(0.7f, 1f, o)
            h.scaleX = k
            h.scaleY = k
        }
        val hp = seg(f, 0.6f, 1f)
        handle?.alpha = hp
        handle?.visibility = if (hp <= 0f) View.GONE else View.VISIBLE
    }

    private fun setMarquee(on: Boolean) {
        val t = title ?: return
        t.ellipsize = if (on) TextUtils.TruncateAt.MARQUEE else TextUtils.TruncateAt.END
        t.isSelected = false
        if (on) t.isSelected = true
    }

    // =================================================================== animasi besar <-> kecil

    private fun expand() {
        if (expanded || !attached) return
        expanded = true
        sP.set(0f)
        updateProgress()
        setMarquee(false)
        sF.go(1f)
        kick()
        scheduleCollapse()
        handler.removeCallbacks(ticker)
        handler.postDelayed(ticker, 250)
        // Lirik hanya dimuat saat kartu besar dibuka. Gagal / belum ada sebelumnya: coba lagi di pembukaan berikutnya.
        if (lyricLines == null && lyricsJob?.isActive != true) lyricsId = null
        ensureLyrics()
        updateLyric()
    }

    private fun collapse(animate: Boolean = true) {
        if (!expanded) return
        expanded = false
        handler.removeCallbacks(collapseRunnable)
        handler.removeCallbacks(ticker)
        setMarquee(false)
        if (animate) {
            sF.go(0f)
            sP.go(0f)
            kick()
        } else {
            sF.set(0f)
            sP.set(0f)
            renderAll()
        }
    }

    private fun scheduleCollapse() {
        handler.removeCallbacks(collapseRunnable)
        handler.postDelayed(collapseRunnable, (collapseSec.value * 1000f).toLong())
    }

    // =================================================================== geser mendatar (ganti lagu)

    private fun onHStart() {
        draggingH = true
        updateLayer()
    }

    private fun onHDrag(dx: Float) {
        val ok = if (dx > 0f) player.hasPreviousMediaItem() else player.hasNextMediaItem()
        sX.set(rub(dx, if (ok) dp(34f).toFloat() else dp(9f).toFloat(), 2.4f))
        applyMotion()
    }

    /** Lepas: kartu kembali dengan pegas (membawa kecepatan jari); lagu berganti kalau jaraknya cukup dan ada lagu di arah itu. */
    private fun onHEnd(dx: Float, vx: Float) {
        draggingH = false
        val cap = dp(350f).toFloat()
        sX.go(0f, (vx * 0.3f).coerceIn(-cap, cap))
        kick()
        if (abs(dx) >= dp(40f)) {
            val d = if (dx > 0f) -1 else 1
            val ok = if (d < 0) player.hasPreviousMediaItem() else player.hasNextMediaItem()
            if (ok) skipWithSwap(d)
        }
    }

    /** Tombol sebelumnya/berikutnya di kartu besar: animasi ganti lagu hanya kalau lagunya benar-benar berganti. */
    private fun skipFromButton(d: Int) = safe {
        if (d < 0) {
            val changes = player.hasPreviousMediaItem() && player.currentPosition <= player.maxSeekToPreviousPosition
            if (changes) skipWithSwap(-1) else player.seekToPrevious()
        } else {
            if (player.hasNextMediaItem()) skipWithSwap(1) else player.seekToNextMediaItem()
        }
    }

    /**
     * d = +1 berikutnya, -1 sebelumnya. Lagu langsung diganti di pemutar, tapi isi kartu lama (cover, judul, artis) keluar
     * searah geseran (18dp, alpha ke 0, ~110 ms) dulu; baru isi lagu baru masuk dari arah sebaliknya (~340 ms, decelerate).
     */
    private fun skipWithSwap(d: Int) {
        val dist = dp(18f).toFloat()
        swapAnim?.cancel()
        holdBind = true
        if (d > 0) player.seekToNextMediaItem() else player.seekToPreviousMediaItem()
        val x0 = swapX
        val a0 = swapA
        val out = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 110
            interpolator = AccelerateInterpolator()
            addUpdateListener {
                safe {
                    val t = it.animatedValue as Float
                    swapX = lerp(x0, -d * dist, t)
                    swapA = lerp(a0, 0f, t)
                    applyAlphas(sF.x)
                }
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (cancelled) return
                    safe {
                        holdBind = false
                        swapX = d * dist
                        swapA = 0f
                        bind()
                        applyAlphas(sF.x)
                        swapIn(d, dist)
                    }
                }
            })
        }
        swapAnim = out
        out.start()
    }

    private fun swapIn(d: Int, dist: Float) {
        val inn = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 340
            interpolator = DecelerateInterpolator(2f)
            addUpdateListener {
                safe {
                    val t = it.animatedValue as Float
                    swapX = d * dist * (1f - t)
                    swapA = t
                    applyAlphas(sF.x)
                }
            }
        }
        swapAnim = inn
        inn.start()
    }

    private fun restartMarquee() {
        val t = title ?: return
        t.isSelected = false
        t.isSelected = true
    }

    // =================================================================== data lagu

    private fun bind() {
        val item = player.currentMediaItem ?: return
        if (holdBind) return
        val md = item.mediaMetadata
        val ttl = md.title?.toString().orEmpty()
        val artistName = md.artist?.toString().orEmpty()
        if (title?.text?.toString() != ttl) {
            title?.text = ttl
            if (expanded && sF.x > 0.99f) restartMarquee()
        }
        if (artist?.text?.toString() != artistName) artist?.text = artistName
        loadArt(md.artworkUri?.toString())
        observeLike(item.mediaId)

        val active = isActive()
        eq?.playing = active
        if (shownPlaying != active) {
            shownPlaying = active
            playBtn?.setImageResource(playRes(active))
            playBtn?.let { it.scaleX = 0.8f; it.scaleY = 0.8f; it.animate().scaleX(1f).scaleY(1f).setDuration(140).start() }
        }
        if (expanded) updateProgress() else total?.text = fmt(durationMs())
        if (expanded) ensureLyrics()
    }

    // =================================================================== lirik

    /**
     * Muat lirik lagu yang sedang diputar, hanya saat kartu besar terbuka dan "Tampilkan lirik" nyala (kartu kecil tidak
     * mengunduh apa pun). Aman dipanggil berulang: lagu yang sama tidak dimuat dua kali. Ganti lagu = lirik lama ditutup dulu.
     */
    private fun ensureLyrics() {
        val item = player.currentMediaItem
        if (!showLyrics.value || !expanded || item == null || root == null) return
        val id = item.mediaId
        if (lyricsId == id) return
        clearLyrics()
        lyricsId = id
        lyricsJob = scope.launch {
            val state = try {
                loadLyrics(item)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            safe { if (lyricsId == id && root != null) applyLyrics(state) }
        }
    }

    /** Hanya lirik tersinkron yang punya teks yang menampilkan baris; selain itu kartu tetap setinggi semula. */
    private fun applyLyrics(state: LyricsState?) {
        val ready = (state as? LyricsState.Ready)?.takeIf { s ->
            s.synced && s.lines.any { it.timeMs >= 0L && it.text.isNotBlank() }
        }
        lyricLines = ready?.lines
        lyricIdx = -2
        if (ready != null) {
            updateLyric()
            sL.go(1f)
        } else {
            sL.go(0f)
        }
        kick()
    }

    /** Buang lirik lagu sebelumnya: pekerjaan muat dibatalkan, baris ditutup (kartu kembali setinggi semula). */
    private fun clearLyrics() {
        lyricsJob?.cancel()
        lyricsJob = null
        lyricAnim?.cancel()
        lyricAnim = null
        lyricLines = null
        lyricsId = null
        lyricIdx = -2
        lyricA = 1f
        lyric?.clear()
        if (sL.t != 0f) {
            sL.go(0f)
            kick()
        }
    }

    private fun onLyricsPrefChanged() {
        if (root == null) return
        if (showLyrics.value) ensureLyrics() else clearLyrics()
    }

    /** Baris aktif untuk posisi sekarang; rumus sama dengan layar lirik (geseran per lagu + dianggap aktif 250 ms lebih awal). */
    private fun updateLyric() {
        val lines = lyricLines ?: return
        val item = player.currentMediaItem ?: return
        if (item.mediaId != lyricsId) return
        val pos = player.currentPosition.coerceAtLeast(0L) + lyricsOffsetMs(item.mediaId) + LYRIC_LEAD_MS
        val i = LrcParser.activeIndex(lines, pos)
        if (i == lyricIdx) return
        lyricIdx = i
        if (i < 0) {
            showLyricLine("", emptyList(), 0L, 0L)
        } else {
            val l = lines[i]
            // Akhir baris = awal baris berikutnya (dipakai geser otomatis untuk baris tanpa waktu per kata).
            val end = lines.getOrNull(i + 1)?.timeMs?.takeIf { it > l.timeMs } ?: (l.timeMs + 5000L)
            showLyricLine(l.text, l.words, l.timeMs, end)
        }
    }

    /** Ganti teks baris: baris baru naik 7dp sambil muncul (~320 ms). Baris jeda / instrumental tampil sebagai nada. */
    private fun showLyricLine(text: String, words: List<app.tunes.lyrics.LyricWord>, startMs: Long, endMs: Long) {
        val tv = lyric ?: return
        val shown = text.trim().ifBlank { "♪" }
        val same = tv.currentText == shown
        // Selalu dipasang ulang (baris sama berurutan punya waktu kata sendiri); animasi naik hanya kalau teksnya berubah.
        tv.show(text, words, startMs, endMs)
        if (same) return
        lyricAnim?.cancel()
        lyricAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 320
            interpolator = DecelerateInterpolator(2f)
            addUpdateListener {
                safe {
                    val t = it.animatedValue as Float
                    lyricA = t
                    tv.translationY = (1f - t) * dp(7f)
                    applyAlphas(sF.x)
                }
            }
            start()
        }
    }

    /** Status Love mengikuti lagu yang sedang diputar (berganti lagu: status baru diambil, tanpa animasi). */
    private fun observeLike(id: String) {
        if (likeId == id) return
        likeId = id
        likeJob?.cancel()
        heart?.setLiked(false, animate = false)
        likeJob = scope.launch {
            isLikedFlow(id).collect { v -> safe { heart?.setLiked(v, animate = false) } }
        }
    }

    private fun durationMs(): Long {
        val d = player.duration
        if (d != C.TIME_UNSET && d > 0) return d
        return player.currentMediaItem?.mediaMetadata?.durationMs ?: 0L
    }

    private fun updateProgress() {
        val dur = durationMs()
        val pos = player.currentPosition.coerceAtLeast(0L).let { if (dur > 0) it.coerceAtMost(dur) else it }
        val sk = seek ?: return
        sk.hasDuration = dur > 0
        if (!sk.dragging) {
            val tgt = if (dur > 0) pos.toFloat() / dur else 0f
            if (!sk.holding(tgt, dur)) {
                sk.progress = tgt
                elapsed?.text = fmt(pos)
            }
        }
        total?.text = fmt(dur)
    }

    private fun fmt(ms: Long): String {
        val s = (ms / 1000).toInt().coerceAtLeast(0)
        return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60)
    }

    private fun loadArt(url: String?) {
        val iv = art
        if (url == artUrl && iv != null) return
        artUrl = url
        if (iv != null) {
            if (url == null) {
                iv.setImageDrawable(null)
            } else {
                // Tanpa crossfade Coil: pergantian cover ditangani animasi ganti lagu.
                context.imageLoader.enqueue(
                    ImageRequest.Builder(context).data(url).size(200).crossfade(false).target(iv).build(),
                )
            }
        }
        scope.launch {
            val p = runCatching { PaletteExtractor.load(context, url) }.getOrNull()
            val blurred = runCatching { PaletteExtractor.loadBlurred(context, url) }.getOrNull()
            if (artUrl == url && root != null) {
                safe {
                    palette = p ?: SongPalette.Default
                    glassBmp = blurred
                    applyPalette(palette)
                    applyGlassArt()
                }
            }
        }
    }

    /** Terapkan gaya aktif (iPhone / Kaca / Biasa): warna latar, teks, ikon, sudut. */
    private fun applyStyle() {
        val dark = isDark()
        val l = islandLook(style.value, color.value, customColor.value, dark, blurActive(), density * corner.value)
        look = l
        miniR = if (isCircle()) miniH / 2f else l.miniR
        bigR = l.bigR
        title?.setTextColor(l.main)
        artist?.setTextColor(l.sub)
        lyric?.setTextColor(l.main)
        elapsed?.setTextColor(l.time)
        total?.setTextColor(l.time)
        val outline = buttonStyle.value == IslandButtonStyle.Outline
        prevBtn?.setImageResource(if (outline) R.drawable.ic_island_prev_outline else R.drawable.ic_island_prev)
        nextBtn?.setImageResource(if (outline) R.drawable.ic_island_next_outline else R.drawable.ic_island_next)
        playBtn?.setImageResource(playRes(shownPlaying ?: isActive()))
        prevBtn?.setColorFilter(l.icon)
        nextBtn?.setColorFilter(l.icon)
        // Tanpa latar bulat di semua gaya: ikon putar memakai warna ikon biasa.
        (playBtn?.background as? GradientDrawable)?.setColor(Color.TRANSPARENT)
        playBtn?.setColorFilter(l.icon)
        heart?.iconColor = l.icon
        seek?.track = l.track
        handle?.background = GradientDrawable().apply {
            cornerRadius = dp(2f).toFloat()
            setColor(l.handle)
        }
        card?.setStrokeColor(l.stroke)
        applyTextSize()
        applyPalette(palette)
        applyGlassArt()
        applyMotion()
    }

    /** Latar kartu mengikuti gaya; aksen seek bar, equalizer, dan tirai dari warna cover. */
    private fun applyPalette(p: SongPalette) {
        val l = look
        val (top, bottom) = islandBackground(l, p)
        card?.setColors(top, bottom)
        val raw = p.accent.toArgb()
        val accent = if (l.lightSurface) ColorUtils.blendARGB(raw, Color.BLACK, 0.5f) else raw
        seek?.accent = accent
        eq?.color = accent
        for (c in listOf(curtainL, curtainR)) {
            c ?: continue
            c.setColors(top, l.icon, accent)
        }
    }

    /**
     * True kalau gaya Kaca aktif. Blurnya buatan Olyuno sendiri (sampul lagu yang diburamkan di dalam kartu,
     * lihat [applyGlassArt]); TIDAK memakai blur jendela sistem HP, jadi tampilannya sama di semua HP.
     */
    private fun blurActive(): Boolean = style.value == IslandStyle.Glass

    /** Isi kaca: sampul yang diburamkan digambar di dalam kartu (hanya untuk gaya Kaca). */
    private fun applyGlassArt() {
        val l = look
        val glass = l is Look.Glass || (l is Look.Tint && l.glass)
        val bmp = if (glass) glassBmp else null
        card?.glassArt = bmp
        card?.glassArtAlpha = when {
            l is Look.Glass && l.dark -> 0.50f
            l is Look.Glass -> 0.40f
            else -> 0.30f
        }
    }

    // =================================================================== aksi

    private fun togglePlay() {
        if (isActive()) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition()
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            player.play()
        }
    }

    private fun openApp() {
        val i = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.EXTRA_OPEN_PLAYER, true)
        runCatching { context.startActivity(i) }
        collapse(animate = false)
    }

    // =================================================================== util

    private companion object {
        /** Ruang kosong kiri-kanan jendela: tarikan karet maks 34dp + sisa pegas balik. */
        const val SWIPE_PAD_DP = 44

        /** Ruang kosong di atas jendela untuk kartu yang bergeser naik 10dp saat masuk/keluar. */
        const val TOP_PAD_DP = 12

        /** Baris lirik kartu besar: tinggi baris (dp, ditambahkan ke tinggi kartu), jarak dari atas isi, dan lead waktu (sama dengan layar lirik). */
        const val LYRIC_ROW_DP = 24
        const val LYRIC_TOP_DP = 114
        const val LYRIC_LEAD_MS = 250L

        /** Rentang f muncul tombol sebelumnya / putar / berikutnya (bertahap). */
        val BTN_FROM = floatArrayOf(0.5f, 0.56f, 0.62f)
        val BTN_TO = floatArrayOf(0.88f, 0.92f, 0.96f)
    }

    private fun dp(v: Int): Int = (v * density + 0.5f).toInt()
    private fun dp(v: Float): Int = (v * density + 0.5f).toInt()
    private fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f
}

/**
 * Pegas fisika (massa 1): x menuju t dengan kekakuan [k] dan rasio redaman [zBase]. [go] mengganti target tanpa
 * menghentikan kecepatan, jadi gerakan yang dipotong di tengah jalan tetap mulus. Dijalankan per frame lewat [step].
 */
private class Spring(private val k: Float, val zBase: Float, start: Float, private val eps: Float, private val epsV: Float) {
    var z = zBase
    var x = start
    var v = 0f
    var t = start

    val settled get() = abs(t - x) < eps && abs(v) < epsV

    fun go(target: Float, vel: Float = v) {
        t = target
        v = vel
    }

    fun set(value: Float) {
        x = value
        v = 0f
        t = value
    }

    fun step(dt: Float) {
        val d = 2f * z * sqrt(k)
        val n = max(1, ceil(dt / 0.004f).toInt())
        val h = dt / n
        repeat(n) {
            v += (k * (t - x) - d * v) * h
            x += v * h
        }
        if (settled) {
            x = t
            v = 0f
        }
    }
}

// ======================================================================= gaya

/** Warna & bentuk kartu untuk satu gaya. [lightSurface] = permukaan terang (teks gelap). */
internal sealed class Look(
    val main: Int,
    val sub: Int,
    val time: Int,
    val icon: Int,
    val playBg: Int,
    val playIcon: Int,
    val track: Int,
    val handle: Int,
    val stroke: Int,
    val miniR: Float,
    val bigR: Float,
    val lightSurface: Boolean,
) {
    class IPhone(miniR: Float, bigR: Float) : Look(
        Color.WHITE, 0xB3FFFFFF.toInt(), 0x99FFFFFF.toInt(), Color.WHITE, Color.WHITE, 0xFF000000.toInt(),
        0x38FFFFFF, 0x59FFFFFF, 0x24FFFFFF, miniR, bigR, false,
    )

    class Glass(val dark: Boolean, val blur: Boolean, miniR: Float, bigR: Float) : Look(
        if (dark) Color.WHITE else 0xFF111114.toInt(),
        if (dark) 0xCCFFFFFF.toInt() else 0xB3111114.toInt(),
        if (dark) 0xA6FFFFFF.toInt() else 0x99111114.toInt(),
        if (dark) Color.WHITE else 0xFF111114.toInt(),
        if (dark) 0xF2FFFFFF.toInt() else 0xFF111114.toInt(),
        if (dark) 0xFF000000.toInt() else Color.WHITE,
        if (dark) 0x40FFFFFF else 0x2E000000,
        if (dark) 0x66FFFFFF else 0x4D000000,
        if (dark) 0x40FFFFFF else 0x99FFFFFF.toInt(),
        miniR, bigR, !dark,
    )

    /** Warna dasar sendiri ([base], mis. Putih / Kustom); teks hitam atau putih mengikuti terang-gelapnya. */
    class Tint(val base: Int, val glass: Boolean, val blur: Boolean, miniR: Float, bigR: Float) : Look(
        if (isLightColor(base)) 0xFF111114.toInt() else Color.WHITE,
        if (isLightColor(base)) 0xB3111114.toInt() else 0xB3FFFFFF.toInt(),
        if (isLightColor(base)) 0x99111114.toInt() else 0x99FFFFFF.toInt(),
        if (isLightColor(base)) 0xFF111114.toInt() else Color.WHITE,
        if (isLightColor(base)) 0xFF111114.toInt() else Color.WHITE,
        if (isLightColor(base)) Color.WHITE else 0xFF000000.toInt(),
        if (isLightColor(base)) 0x2E000000 else 0x38FFFFFF,
        if (isLightColor(base)) 0x40000000 else 0x59FFFFFF,
        if (isLightColor(base)) 0x1F000000 else 0x24FFFFFF,
        miniR, bigR, isLightColor(base),
    )

    class Normal(val dark: Boolean, miniR: Float, bigR: Float) : Look(
        if (dark) Color.WHITE else 0xFF111114.toInt(),
        if (dark) 0xB3FFFFFF.toInt() else 0xFF5C5C66.toInt(),
        if (dark) 0x99FFFFFF.toInt() else 0xFF7A7A85.toInt(),
        if (dark) Color.WHITE else 0xFF111114.toInt(),
        if (dark) Color.WHITE else 0xFF111114.toInt(),
        if (dark) 0xFF000000.toInt() else Color.WHITE,
        if (dark) 0x38FFFFFF else 0x2E000000,
        if (dark) 0x59FFFFFF else 0x40000000,
        if (dark) 0x1FFFFFFF else 0x14000000,
        miniR, bigR, !dark,
    )
}

/** Warna atas & bawah latar kartu untuk gaya [l] dan palet cover [p]. Dipakai overlay dan pratinjau di pengaturan. */
internal fun islandBackground(l: Look, p: SongPalette): Pair<Int, Int> = when (l) {
    is Look.IPhone -> Pair(
        ColorUtils.blendARGB(p.top.toArgb(), Color.BLACK, 0.45f),
        ColorUtils.blendARGB(p.bottom.toArgb(), Color.BLACK, 0.7f),
    )
    is Look.Glass -> {
        val base = if (l.dark) Color.BLACK else Color.WHITE
        // Latar di belakang island tidak diketahui (bisa hitam atau putih), jadi alpha dibuat cukup tebal
        // supaya teks tetap kontras di keduanya; blur tetap terlihat lewat sisa transparansinya.
        val mix = if (l.dark) 0.6f else 0.86f
        val a = if (l.dark) (if (l.blur) 0xBC else 0xE6) else (if (l.blur) 0xDC else 0xF2)
        Pair(
            ColorUtils.setAlphaComponent(ColorUtils.blendARGB(p.top.toArgb(), base, mix), a),
            ColorUtils.setAlphaComponent(ColorUtils.blendARGB(p.bottom.toArgb(), base, mix + 0.1f), a),
        )
    }
    is Look.Normal -> Pair(
        if (l.dark) 0xFF2E2E34.toInt() else 0xFFF6F6FA.toInt(),
        if (l.dark) 0xFF26262B.toInt() else 0xFFEBEBF0.toInt(),
    )
    is Look.Tint -> {
        val a = if (l.glass) (if (l.blur) 0xA6 else 0xEB) else 0xFF
        Pair(
            ColorUtils.setAlphaComponent(ColorUtils.blendARGB(l.base, Color.WHITE, 0.05f), a),
            ColorUtils.setAlphaComponent(ColorUtils.blendARGB(l.base, Color.BLACK, 0.08f), a),
        )
    }
}

/**
 * Bentuk [Look] dari gaya + warna pilihan. Default = warna bawaan gaya; Putih / Kustom = warna dasar sendiri
 * dengan teks hitam atau putih (otomatis dari terang-gelapnya warna). [scale] mengalikan radius sudut
 * (kepadatan layar untuk overlay, 1f untuk pratinjau Compose yang memakai dp).
 */
internal fun islandLook(
    style: IslandStyle,
    color: IslandColor,
    custom: Int,
    dark: Boolean,
    blur: Boolean,
    scale: Float,
): Look {
    val (mr, br) = when (style) {
        IslandStyle.IPhone -> 14f to 28f
        IslandStyle.Glass -> 20f to 30f
        IslandStyle.Normal -> 12f to 20f
    }
    val miniR = mr * scale
    val bigR = br * scale
    val base = when (color) {
        IslandColor.Default -> null
        IslandColor.White -> Color.WHITE
        IslandColor.Custom -> custom or 0xFF000000.toInt()
    }
    if (base != null) return Look.Tint(base, style == IslandStyle.Glass, blur && style == IslandStyle.Glass, miniR, bigR)
    return when (style) {
        IslandStyle.IPhone -> Look.IPhone(miniR, bigR)
        IslandStyle.Glass -> Look.Glass(dark, blur, miniR, bigR)
        IslandStyle.Normal -> Look.Normal(dark, miniR, bigR)
    }
}

private fun isLightColor(c: Int) = ColorUtils.calculateLuminance(c) > 0.5

// ======================================================================= view khusus

/** Akar jendela: meneruskan "sentuhan di luar kartu" dan "sentuhan pada kartu". */
private class IslandRoot(ctx: Context) : FrameLayout(ctx) {
    var onOutside: (() -> Unit)? = null
    var onInteract: (() -> Unit)? = null

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) {
            onOutside?.invoke()
            return true
        }
        onInteract?.invoke()
        return super.dispatchTouchEvent(ev)
    }
}



/** Kartu hitam-kebiruan bersudut membulat; sudut dianimasikan lewat [radius]. */
private class IslandCard(ctx: Context) : FrameLayout(ctx) {
    private val strokeW = (ctx.resources.displayMetrics.density + 0.5f).toInt()
    private val bg = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        orientation = GradientDrawable.Orientation.TOP_BOTTOM
        setColors(intArrayOf(0xFF1A1A1F.toInt(), 0xFF050506.toInt()))
        setStroke(strokeW, 0x24FFFFFF)
    }

    fun setStrokeColor(c: Int) {
        bg.setStroke(strokeW, c)
        invalidate()
    }

    /** Sampul yang sudah diburamkan (gaya Kaca); digambar di atas latar, di bawah isi kartu. */
    var glassArt: Bitmap? = null
        set(v) {
            if (field === v) return
            field = v
            invalidate()
        }
    var glassArtAlpha: Float = 0.4f
        set(v) {
            field = v
            invalidate()
        }
    private val artPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val artDst = Rect()

    override fun dispatchDraw(canvas: Canvas) {
        glassArt?.let { b ->
            artPaint.alpha = (glassArtAlpha * 255f).toInt().coerceIn(0, 255)
            artDst.set(0, 0, width, height)
            canvas.drawBitmap(b, null, artDst, artPaint)
        }
        super.dispatchDraw(canvas)
    }

    var radius: Float = 0f
        set(v) {
            field = v
            bg.cornerRadius = v
            invalidateOutline()
        }

    // Tarik ke bawah: dihitung dari sentuhan pertama; hanya aktif saat kartu besar.
    var dragEnabled: () -> Boolean = { false }
    var onPull: ((Float) -> Unit)? = null
    var onPullEnd: ((Float) -> Unit)? = null
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var pulling = false

    /** Dipanggil saat kartu besar digeser ke atas: kartu mengecil. */
    var onSwipeAway: (() -> Unit)? = null
    private var dismissed = false

    /**
     * Sentuhan yang mulai di tombol (Love, sebelumnya, putar/jeda, berikutnya) ditandai oleh tombol itu sendiri lewat
     * [exempt] saat ACTION_DOWN: sentuhan itu tidak memicu sapuan mendatar atau sapuan kartu kecil; di kartu besar
     * tarik ke bawah dan geser ke atas tetap jalan (lihat [gestureFor]).
     * Direset tiap ACTION_DOWN baru.
     */
    var exempt = false

    /** Sapuan mendatar: kartu mengikuti jari (diatur pemanggil lewat [onHDrag]); lepas -> [onHEnd] (jarak, kecepatan px/detik). */
    var swipeEnabled: () -> Boolean = { true }
    var onHStart: (() -> Unit)? = null
    var onHDrag: ((Float) -> Unit)? = null
    var onHEnd: ((Float, Float) -> Unit)? = null
    private var hSwiping = false
    private var downRawX = 0f

    private fun startH() {
        hSwiping = true
        onHStart?.invoke()
    }

    /** Kartu kecil disapu cepat (kasar) ke atas / ke bawah. */
    var onMiniFlingUp: (() -> Unit)? = null
    var onMiniFlingDown: (() -> Unit)? = null
    private var miniSwiping = false

    /** Kartu besar disapu cepat ke atas: selain mengecil, island ditutup. */
    var onBigFlingUp: (() -> Unit)? = null
    private var bigSwiped = false
    private var velocity: VelocityTracker? = null
    private val density = ctx.resources.displayMetrics.density

    private companion object {
        /** Syarat kartu kecil ditutup dengan sapuan ke atas: jarak (dp) dan kecepatan (dp/detik) minimal. */
        const val MINI_UP_MIN_DP = 14f
        const val MINI_UP_MIN_VEL = 500f
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            velocity?.recycle()
            velocity = VelocityTracker.obtain()
            miniSwiping = false
            bigSwiped = false
        }
        velocity?.addMovement(ev)
        val handled = super.dispatchTouchEvent(ev)
        if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
            if ((miniSwiping || bigSwiped) && ev.actionMasked == MotionEvent.ACTION_UP) {
                val vt = velocity
                vt?.computeCurrentVelocity(1000)
                val vy = (vt?.yVelocity ?: 0f) / density // dp/detik
                val dy = (ev.y - downY) / density // dp
                if (bigSwiped) {
                    // Kartu besar: "lumayan kasar" = jarak minimal ~20dp dan kecepatan minimal ~900dp/detik.
                    if (abs(dy) >= 20f && abs(vy) >= 900f && dy < 0f && vy < 0f) onBigFlingUp?.invoke()
                } else if (dy < 0f && vy < 0f && abs(dy) >= MINI_UP_MIN_DP && abs(vy) >= MINI_UP_MIN_VEL) {
                    // Kartu kecil ke atas: lebih mudah (cukup sapuan cepat pendek), tapi tetap bukan sentuhan sambil lalu.
                    onMiniFlingUp?.invoke()
                } else if (dy > 0f && vy > 0f && abs(dy) >= 20f && abs(vy) >= 900f) {
                    onMiniFlingDown?.invoke()
                }
            }
            miniSwiping = false
            bigSwiped = false
            velocity?.recycle()
            velocity = null
        }
        return handled
    }

    /** 0 = belum jelas, 1 = tarik ke bawah, 2 = geser ke atas, 3 = sapuan vertikal kartu kecil, 4 = sapuan mendatar (ganti lagu). */
    private fun classify(e: MotionEvent): Int {
        val dx = e.x - downX
        val dy = e.y - downY
        if (!dragEnabled()) {
            // Kartu kecil: sapuan vertikal (3) dan mendatar (4) ditangkap di sini (tidak jadi ketukan).
            return when {
                abs(dy) > slop && abs(dy) > abs(dx) -> 3
                abs(dx) > slop && abs(dx) > abs(dy) && swipeEnabled() -> 4
                else -> 0
            }
        }
        return when {
            dy > slop && dy > abs(dx) -> 1
            -dy > slop && -dy > abs(dx) -> 2
            abs(dx) > slop && abs(dx) > abs(dy) && swipeEnabled() -> 4
            else -> 0
        }
    }

    /**
     * Seperti [classify], tapi sentuhan yang mulai di tombol ([exempt]) di kartu besar tetap boleh menarik kartu
     * ke bawah (1) atau menggesernya ke atas (2), supaya menarik dari atas tombol tidak mati. Ketukan biasa tetap
     * jadi klik tombol, dan sapuan mendatar dari tombol tetap tidak dihitung.
     */
    private fun gestureFor(e: MotionEvent): Int {
        val k = classify(e)
        return if (exempt && !(dragEnabled() && (k == 1 || k == 2))) 0 else k
    }

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x
                downY = e.y
                downRawX = e.rawX
                pulling = false
                dismissed = false
                hSwiping = false
                exempt = false
            }
            MotionEvent.ACTION_MOVE -> if (!pulling && !dismissed && !miniSwiping && !hSwiping) {
                when (gestureFor(e)) {
                    1 -> pulling = true
                    2 -> {
                        dismissed = true
                        bigSwiped = true
                        onSwipeAway?.invoke()
                    }
                    3 -> miniSwiping = true
                    4 -> startH()
                }
            }
        }
        return pulling || dismissed || miniSwiping || hSwiping
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x
                downY = e.y
                downRawX = e.rawX
                pulling = false
                dismissed = false
                hSwiping = false
            }
            MotionEvent.ACTION_MOVE -> if (!pulling && !dismissed && !miniSwiping && !hSwiping) {
                val k = gestureFor(e)
                if (k != 0) {
                    // Batalkan "klik" yang sedang menunggu supaya gerakan ini tidak ikut jadi ketukan.
                    val c = MotionEvent.obtain(e)
                    c.action = MotionEvent.ACTION_CANCEL
                    super.onTouchEvent(c)
                    c.recycle()
                    when (k) {
                        1 -> pulling = true
                        3 -> miniSwiping = true
                        4 -> startH()
                        else -> {
                            dismissed = true
                            bigSwiped = true
                            onSwipeAway?.invoke()
                        }
                    }
                }
            }
        }
        if (hSwiping) {
            when (e.actionMasked) {
                MotionEvent.ACTION_MOVE -> onHDrag?.invoke(e.rawX - downRawX)
                MotionEvent.ACTION_UP -> {
                    hSwiping = false
                    val vt = velocity
                    vt?.computeCurrentVelocity(1000)
                    onHEnd?.invoke(e.rawX - downRawX, vt?.xVelocity ?: 0f)
                }
                MotionEvent.ACTION_CANCEL -> {
                    hSwiping = false
                    onHEnd?.invoke(0f, 0f)
                }
            }
            return true
        }
        if (miniSwiping) return true
        if (dismissed) {
            if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) dismissed = false
            return true
        }
        if (pulling) {
            when (e.actionMasked) {
                MotionEvent.ACTION_MOVE -> onPull?.invoke(e.y - downY)
                MotionEvent.ACTION_UP -> {
                    pulling = false
                    onPullEnd?.invoke(e.y - downY)
                }
                MotionEvent.ACTION_CANCEL -> {
                    pulling = false
                    onPullEnd?.invoke(0f)
                }
            }
            return true
        }
        return super.onTouchEvent(e)
    }

    init {
        background = bg
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, radius)
            }
        }
    }

    fun setColors(top: Int, bottom: Int) {
        bg.setColors(intArrayOf(top, bottom))
        invalidate()
    }
}

/**
 * Lima batang tipis (lebar 3dp, ujung bulat) yang tumbuh dari tengah vertikal, tinggi 4 sampai 18dp. Amplitudo tiap
 * batang berbentuk lonceng (0.6, 0.85, 1.0, 0.8, 0.62). Tinggi digerakkan level suara lagu yang SEBENARNYA lewat
 * [AudioLevels] (4 pita bass -> treble, diinterpolasi ke 5 batang), dihaluskan: naik cepat (~0.35 per frame), turun
 * pelan (~0.12 per frame). Saat dijeda semua batang turun halus menjadi titik.
 */
private class EqualizerView(ctx: Context, private val levels: AudioLevels) : View(ctx) {
    var color: Int = Color.WHITE
        set(v) {
            field = v
            paint.color = v
            invalidate()
        }
    var playing: Boolean = false
        set(v) {
            if (field == v) return
            field = v
            lastMs = 0L
            invalidate()
        }

    private val d = ctx.resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val rect = RectF()
    private val target = FloatArray(AudioLevels.BANDS)

    /** Tinggi tiap batang sekarang (dp). Mulai dari titik (4dp). */
    private val shown = FloatArray(N) { MIN_H }
    private var lastMs = 0L

    private fun bandLevel(i: Int): Float {
        val bands = AudioLevels.BANDS
        val p = i * (bands - 1) / (N - 1).toFloat()
        val lo = floor(p).toInt().coerceIn(0, bands - 1)
        val hi = (lo + 1).coerceAtMost(bands - 1)
        val fr = p - lo
        return (target[lo] + (target[hi] - target[lo]) * fr).coerceIn(0f, 1f)
    }

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        // Penghalusan dihitung per frame 60 fps supaya hasilnya sama di layar 90/120 Hz.
        val frames = if (lastMs == 0L) 1f else ((now - lastMs).coerceIn(1L, 50L)) / 16.667f
        lastMs = now
        if (playing) {
            if (!levels.read(now, target)) target.fill(0f)
        } else {
            target.fill(0f)
        }
        var busy = playing
        val barW = 3f * d
        val step = (width - barW) / (N - 1)
        for (i in 0 until N) {
            val tgt = if (playing) MIN_H + (MAX_H - MIN_H) * ENV[i] * (0.2f + 0.8f * bandLevel(i)) else MIN_H
            val kBase = if (tgt > shown[i]) 0.35f else 0.12f
            val k = 1f - (1f - kBase).pow(frames)
            shown[i] += (tgt - shown[i]) * k
            if (abs(tgt - shown[i]) > 0.05f) busy = true
            val h = shown[i] * d
            val x = i * step
            rect.set(x, (height - h) / 2f, x + barW, (height + h) / 2f)
            canvas.drawRoundRect(rect, barW / 2f, barW / 2f, paint)
        }
        if (busy) postInvalidateOnAnimation() else lastMs = 0L
    }

    private companion object {
        const val N = 5
        const val MIN_H = 4f
        const val MAX_H = 18f
        val ENV = floatArrayOf(0.6f, 0.85f, 1f, 0.8f, 0.62f)
    }
}

/**
 * Tombol Love: kotak (ukuran dari pemanggil, 40dp), ikon hati 22dp. Garis tepi (warna ikon gaya); sudah disukai =
 * merah #FF4D6D terisi. Animasi kecil: disukai 0.86 -> 1.1 -> 1 (~400 ms), batal suka 1 -> 0.92 -> 1 (~300 ms).
 * Tidak ada efek lingkaran atau gelombang.
 */
private class HeartView(ctx: Context) : View(ctx) {
    var iconColor: Int = Color.WHITE
        set(v) {
            field = v
            invalidate()
        }
    var liked = false
        private set

    private val d = ctx.resources.displayMetrics.density
    private val red = 0xFFFF4D6D.toInt()
    private val path: Path = PathParser.createPathFromPathData(
        "M12 21s-7.5-4.6-9-9.5C1.9 8 4 5 7 5c1.9 0 3.6 1 5 2.8C13.4 6 15.1 5 17 5c3 0 5.1 3 4 6.5-1.5 4.9-9 9.5-9 9.5z",
    )
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        strokeJoin = Paint.Join.ROUND
    }

    /** 0 = outline, 1 = merah terisi (berpindah halus ~200 ms). */
    private var fill = 0f
    private var pop = 1f
    private var fillAnim: ValueAnimator? = null
    private var popAnim: ValueAnimator? = null

    fun setLiked(v: Boolean, animate: Boolean) {
        if (liked == v && fillAnim == null) {
            if (!animate) fill = if (v) 1f else 0f
            return
        }
        liked = v
        fillAnim?.cancel()
        fillAnim = null
        val to = if (v) 1f else 0f
        if (!animate) {
            fill = to
            invalidate()
            return
        }
        val a = ValueAnimator.ofFloat(fill, to).apply {
            duration = 200
            addUpdateListener {
                fill = it.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    fillAnim = null
                }
            })
        }
        fillAnim = a
        a.start()
    }

    fun pop(toLiked: Boolean) {
        popAnim?.cancel()
        val a = ValueAnimator.ofFloat(0f, 1f)
        if (toLiked) {
            a.duration = 400
            a.interpolator = PathInterpolator(0.3f, 0.9f, 0.4f, 1f)
            a.addUpdateListener {
                val t = it.animatedValue as Float
                pop = if (t < 0.5f) lerpF(0.86f, 1.1f, t / 0.5f) else lerpF(1.1f, 1f, (t - 0.5f) / 0.5f)
                invalidate()
            }
        } else {
            a.duration = 300
            a.addUpdateListener {
                val t = it.animatedValue as Float
                pop = if (t < 0.45f) lerpF(1f, 0.92f, t / 0.45f) else lerpF(0.92f, 1f, (t - 0.45f) / 0.55f)
                invalidate()
            }
        }
        a.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                pop = 1f
                invalidate()
            }
        })
        popAnim = a
        a.start()
    }

    fun cancelAnims() {
        fillAnim?.cancel()
        popAnim?.cancel()
    }

    private fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t

    override fun onDraw(canvas: Canvas) {
        val size = 22f * d
        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        canvas.scale(pop, pop)
        canvas.translate(-size / 2f, -size / 2f)
        canvas.scale(size / 24f, size / 24f)
        if (fill > 0f) {
            fillPaint.color = ColorUtils.setAlphaComponent(red, (fill * 255f).toInt().coerceIn(0, 255))
            canvas.drawPath(path, fillPaint)
        }
        strokePaint.color = ColorUtils.blendARGB(iconColor, red, fill)
        canvas.drawPath(path, strokePaint)
        canvas.restore()
    }
}

/**
 * "Tirai" di tepi kartu saat disapu mendatar: gradien dari warna kartu (padat sampai 45%, lalu hilang) dengan ikon
 * sebelumnya (kiri) atau berikutnya (kanan). Ikon membesar mengikuti progres [setProgress] dan menyala dengan warna
 * aksen (membesar 1.2x) begitu progres penuh, artinya jarak geser sudah cukup.
 */
private class CurtainView(ctx: Context, private val right: Boolean, iconRes: Int) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val icon = ContextCompat.getDrawable(ctx, iconRes)!!.mutate()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var cardColor = Color.BLACK
    private var fg = Color.WHITE
    private var accent = Color.WHITE
    private var p = 0.7f
    private var hit = false
    private var hitT = 0f
    private var hitAnim: ValueAnimator? = null

    fun setColors(card: Int, foreground: Int, accentColor: Int) {
        cardColor = card
        fg = foreground
        accent = accentColor
        rebuildShader()
        invalidate()
    }

    /** [progress] 0..1; penuh = jarak cukup (menyala). */
    fun setProgress(progress: Float) {
        val np = 0.7f + 0.3f * progress.coerceIn(0f, 1f)
        val nh = progress >= 1f
        if (np != p) {
            p = np
            invalidate()
        }
        if (nh != hit) {
            hit = nh
            hitAnim?.cancel()
            val a = ValueAnimator.ofFloat(hitT, if (nh) 1f else 0f).apply {
                duration = 160
                addUpdateListener {
                    hitT = it.animatedValue as Float
                    invalidate()
                }
            }
            hitAnim = a
            a.start()
        }
    }

    fun cancelAnims() {
        hitAnim?.cancel()
    }

    private fun rebuildShader() {
        if (width <= 0) return
        val clear = ColorUtils.setAlphaComponent(cardColor, 0)
        val w = width.toFloat()
        paint.shader = LinearGradient(
            if (right) w else 0f, 0f, if (right) 0f else w, 0f,
            intArrayOf(cardColor, cardColor, clear), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP,
        )
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        rebuildShader()
    }

    override fun onDraw(canvas: Canvas) {
        if (paint.shader == null) rebuildShader()
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        val s = (22f * d).toInt()
        val pad = (18f * d).toInt()
        val left = if (right) width - pad - s else pad
        val top = (height - s) / 2
        icon.setBounds(left, top, left + s, top + s)
        icon.setTint(ColorUtils.blendARGB(fg, accent, hitT))
        val k = p + (1.2f - p) * hitT
        canvas.save()
        canvas.scale(k, k, left + s / 2f, top + s / 2f)
        icon.draw(canvas)
        canvas.restore()
    }
}

/**
 * Garis durasi kartu besar, perilakunya sama dengan garis durasi di halaman pemutar (`ui/SeekBar.kt`):
 *  - ketuk di mana saja: langsung loncat ke titik itu (hanya ketukan murni: satu jari, tidak bergeser lebih dari
 *    ambang sentuh, dilepas sebelum batas tekan lama);
 *  - geser mendatar dari mana saja: loncat ke jari lalu mengikutinya, nilai dikirim sekali saat dilepas;
 *  - gerakan menegak lebih dulu (tarik kartu) dan sentuhan dua jari tidak mengubah posisi;
 *  - garis membesar 4dp ke 12dp saat ditekan atau digeser, tanpa bulatan; ujung isian selalu bulat;
 *  - setelah dilepas, posisi ditahan sampai pemutar benar-benar pindah, jadi garis tidak kedip mundur;
 *  - lagu tanpa durasi: tidak bisa disentuh.
 */
private class SeekBarView(ctx: Context) : View(ctx) {
    var progress: Float = 0f
        set(v) {
            field = v.coerceIn(0f, 1f)
            invalidate()
        }
    var accent: Int = Color.WHITE
        set(v) {
            field = v
            invalidate()
        }
    var dragging = false
        private set
    var hasDuration = false
    var onSeek: ((Float) -> Unit)? = null
    var onDrag: ((Float) -> Unit)? = null

    private val d = ctx.resources.displayMetrics.density
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val tapTimeout = ViewConfiguration.getLongPressTimeout().toLong()
    private var downX = 0f
    private var downY = 0f
    private var grabbed = false
    private var tapOk = false
    private var pressed = false
    private var held: Float? = null
    private var heldAt = 0L
    private var thick = 4f
    private var thickAnim: ValueAnimator? = null
    var track: Int = 0x38FFFFFF
        set(v) {
            field = v
            invalidate()
        }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    /**
     * Dipanggil tiap tick dengan posisi pemutar [target] (0..1). true = masih menahan posisi hasil geser/ketuk
     * (jangan timpa progress). Tahanan lepas begitu pemutar dekat dengan tujuan (1 detik) atau lewat 1,5 detik.
     */
    fun holding(target: Float, durationMs: Long): Boolean {
        val h = held ?: return false
        val timeout = android.os.SystemClock.uptimeMillis() - heldAt > 1500L
        if (timeout || kotlin.math.abs(target - h) * durationMs <= 1000f) {
            held = null
            return false
        }
        return true
    }

    private fun setActive(on: Boolean) {
        if (pressed == on) return
        pressed = on
        thickAnim?.cancel()
        thickAnim = ValueAnimator.ofFloat(thick, if (on) 12f else 4f).apply {
            duration = 180
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                thick = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val h = thick * d
        val cy = height / 2f
        val a = ((track ushr 24) + (if (pressed) 15 else 0)).coerceAtMost(255)
        trackPaint.color = (a shl 24) or (track and 0xFFFFFF)
        rect.set(0f, cy - h / 2, width.toFloat(), cy + h / 2)
        canvas.drawRoundRect(rect, h / 2, h / 2, trackPaint)
        if (progress > 0f) {
            fill.color = accent
            // Lebar minimal setebal garis supaya ujung tetap bulat di awal lagu.
            val x = maxOf(width * progress, h).coerceAtMost(width.toFloat())
            rect.set(0f, cy - h / 2, x, cy + h / 2)
            canvas.drawRoundRect(rect, h / 2, h / 2, fill)
        }
    }

    private fun finish(x: Float) {
        val f = (x / width.coerceAtLeast(1)).coerceIn(0f, 1f)
        progress = f
        held = f
        heldAt = android.os.SystemClock.uptimeMillis()
        onSeek?.invoke(f)
    }

    private fun reset() {
        dragging = false
        grabbed = false
        tapOk = false
        setActive(false)
        invalidate()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // Lagu belum punya durasi: abaikan seluruh gestur ini.
                if (!hasDuration) return false
                downX = e.x
                downY = e.y
                grabbed = true
                tapOk = true
                setActive(true)
                // Sentuhan yang mulai di sini milik seek bar: kartu besar tidak boleh ikut menangkap geseran
                // mendatar dan mengecil, kecuali gerakan menegak (diserahkan di ACTION_MOVE).
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                // Jari kedua: batalkan tanpa seek.
                if (grabbed || dragging) {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    reset()
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (!grabbed) return true
                val dx = kotlin.math.abs(e.x - downX)
                val dy = kotlin.math.abs(e.y - downY)
                if (!dragging) {
                    if (dx > slop || dy > slop) tapOk = false
                    if (dy > slop && dy >= dx) {
                        // Gerakan menegak lebih dulu: bukan geseran seek. Serahkan ke kartu (tarik ke bawah / ke atas).
                        parent?.requestDisallowInterceptTouchEvent(false)
                        reset()
                    } else if (dx > slop && dx > dy * 1.5f) {
                        // Loncat ke jari lalu mengikutinya (bukan relatif).
                        dragging = true
                        held = null
                    }
                }
                if (dragging && width > 0) {
                    progress = (e.x / width).coerceIn(0f, 1f)
                    onDrag?.invoke(progress)
                }
            }
            MotionEvent.ACTION_UP -> {
                if (dragging) {
                    dragging = false
                    finish(e.x)
                } else if (grabbed && tapOk && e.eventTime - e.downTime <= tapTimeout) {
                    // Ketukan murni: loncat ke titik yang diketuk.
                    finish(e.x)
                }
                reset()
            }
            MotionEvent.ACTION_CANCEL -> reset()
        }
        return true
    }
}
