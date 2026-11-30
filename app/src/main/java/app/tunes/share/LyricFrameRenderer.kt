package app.tunes.share

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import app.tunes.lyrics.LyricWord
import app.tunes.ui.SongPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Ukuran video yang bisa dipilih. [w] x [h] = ukuran video hasil (kelipatan 16 supaya encoder tidak rewel). */
enum class VideoRatio(val label: String, val sub: String, val w: Int, val h: Int) {
    Story("9:16", "Story", 720, 1280),
    Square("1:1", "Persegi", 960, 960),
    Feed("4:5", "Feed", 960, 1200),
    Wide("16:9", "Lebar", 1280, 720),
}

/** Resolusi video = sisi terpendek (480p / 720p / 1080p). Tampilan sama di semua resolusi: ukuran dihitung proporsional. */
enum class VideoResolution(val label: String, val short: Int) {
    P480("480p", 480),
    P720("720p", 720),
    P1080("1080p", 1080),
}

/**
 * Ukuran video ([w] x [h]) untuk [res] dengan rasio persis (9:16, 1:1, 4:5, 16:9 tanpa pembulatan ke kelipatan 16):
 * kedua sisi = kelipatan bilangan rasio dengan pengali genap (syarat H.264), sisi pendek sedekat mungkin dengan resolusi.
 * Contoh 9:16 = 486x864 / 720x1280 / 1080x1920, 4:5 = 480x600 / 720x900 / 1080x1350.
 */
fun VideoRatio.sizeFor(res: VideoResolution): Pair<Int, Int> {
    fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
    val g = gcd(w, h)
    val rw = w / g
    val rh = h / g
    val k = (((res.short.toFloat() / min(rw, rh)) / 2f).roundToInt() * 2).coerceAtLeast(2)
    return rw * k to rh * k
}

/** Latar video: [Lyrics] = sama seperti latar halaman lirik di pemutar. */
enum class VideoBg { Lyrics, Color, Gradient }

/**
 * Satu baris lirik untuk video. Sama persis dengan baris di halaman Lirik: teks kosong = jeda ("• • •"),
 * [translation] sejajar dengan barisnya, [words] = waktu per kata / suku kata (kosong = hanya waktu per baris).
 */
data class VideoLine(
    val startMs: Long,
    val text: String,
    val translation: String?,
    val words: List<LyricWord>,
)

data class VideoStyle(
    val bg: VideoBg = VideoBg.Lyrics,
    val translation: Boolean = false,
    val perLetter: Boolean = true,
    val meta: Boolean = true,
)

/** Font yang sama dengan font aplikasi (sudah diselesaikan oleh Compose), per ketebalan yang dipakai halaman Lirik. */
class VideoFonts(val bold: Typeface, val semiBold: Typeface, val medium: Typeface)

/**
 * Menggambar frame video lirik di [Canvas] biasa, meniru halaman Lirik Olyuno (LyricsView) apa adanya:
 *  - semua baris lirik dalam satu daftar, baris aktif dipusatkan di 36% tinggi area lirik;
 *  - baris lain meredup (0,52 / 0,40 / 0,32), mengecil ke 0,91 (poros kiri-tengah) dan memburam sesuai jaraknya;
 *  - sorotan per huruf (waktu huruf dibagi rata di dalam tiap kata), teks belum dinyanyikan 50%;
 *  - gulir otomatis berupa pegas teredam kritis (omega 9), animasi alpha/skala/blur 450 ms (FastOutSlowIn);
 *  - baris aktif lebih awal 250 ms (LEAD_MS), tepi atas/bawah memudar, terjemahan di bawah barisnya.
 *
 * Semua ukuran dalam "dp" yang dihitung dari sisi terpendek video / 360, jadi video 9:16 berukuran
 * 360 x 640 dp: tampilan sama dengan layar HP biasa.
 *
 * Penting: keadaan gulir dan animasi dihitung maju mengikuti waktu, jadi satu instans hanya boleh dipakai
 * satu thread, dan frame sebaiknya digambar berurutan. Lompat waktu (geser slider, ulang klip) otomatis
 * memasang ulang keadaan tanpa animasi. Canvas tujuan harus bermatriks identitas.
 */
class LyricFrameRenderer(
    val width: Int,
    val height: Int,
    private val title: String,
    private val artist: String,
    private val lines: List<VideoLine>,
    private val palette: SongPalette,
    private val useThumbnail: Boolean,
    private val cover: Bitmap?,
    private val logo: Bitmap?,
    private val style: VideoStyle,
    private val textColor: Int = 0xFFFFFFFF.toInt(),
    private val panelColor: Int? = null,
    private val fonts: VideoFonts = VideoFonts(Typeface.DEFAULT_BOLD, Typeface.DEFAULT_BOLD, Typeface.DEFAULT),
) {
    private val w = width.toFloat()
    private val h = height.toFloat()

    /** 1 dp (= 1 sp) dalam piksel video. */
    private val u = min(w, h) / 360f
    private fun d(v: Float) = v * u

    private val cTop = palette.top.toArgb()
    private val cBottom = palette.bottom.toArgb()
    private val cAccent = palette.accent.toArgb()
    private val cExtra1 = palette.extra1.toArgb()
    private val cExtra2 = palette.extra2.toArgb()
    private val cExtra3 = palette.extra3.toArgb()

    // ------------------------------------------------------------- area lirik

    /** Panel warna di sekitar teks lirik (pengaturan "Background tampilan lirik" mati): inset 12dp x 4dp. */
    private val padX = if (panelColor != null) d(12f) else 0f
    private val padY = if (panelColor != null) d(4f) else 0f
    private val headerTop = d(16f)
    private val headerH = d(44f)
    private val areaTop = if (style.meta) headerTop + headerH + d(8f) else d(16f)
    private val areaBottom = h - d(46f)
    private val vl = padX
    private val vr = w - padX
    private val vt = areaTop + padY
    private val vb = areaBottom - padY
    private val vh = (vb - vt).coerceAtLeast(1f)

    // ------------------------------------------------------------------ cat

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val pMain = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bold; textSize = d(30f) }
    private val pGap = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bold; textSize = d(22f) }
    private val pTr = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.medium; textSize = d(19f) }
    private val pTitle = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = fonts.semiBold; textSize = d(16f); color = 0xFFFFFFFF.toInt()
    }
    private val pArtist = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT; textSize = d(12f); color = ColorUtils.setAlphaComponent(0xFFFFFFFF.toInt(), 179)
    }
    private val pMark = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = fonts.semiBold; textSize = d(14f); color = ColorUtils.setAlphaComponent(0xFFFFFFFF.toInt(), 235)
    }

    private val lhMain = d(38f)
    private val lhGap = d(30f)
    private val lhTr = d(25f)
    private val rowPadH = d(24f)
    private val rowPadV = d(11f)
    private val trGap = d(4f)

    private val verticalShader = LinearGradient(0f, 0f, 0f, h, cTop, cBottom, Shader.TileMode.CLAMP)
    private val overlayShader = LinearGradient(
        0f, 0f, 0f, h,
        ColorUtils.setAlphaComponent(cTop, (0.45f * 255).toInt()),
        ColorUtils.setAlphaComponent(cBottom, (0.92f * 255).toInt()),
        Shader.TileMode.CLAMP,
    )
    private val bgSmall: Bitmap? = cover?.let { runCatching { Bitmap.createScaledBitmap(it, 40, 40, true) }.getOrNull() }

    /** Pudar tepi atas/bawah daftar (0 -> 1 di 7%, 1 -> 0 dari 90%), dalam koordinat video. */
    private val rgb = textColor and 0xFFFFFF
    private val textAlpha = ((textColor ushr 24) and 0xFF) / 255f
    private val fade = LinearGradient(
        0f, vt, 0f, vb,
        intArrayOf(rgb, 0xFF000000.toInt() or rgb, 0xFF000000.toInt() or rgb, rgb),
        floatArrayOf(0f, 0.07f, 0.90f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val rowM = Matrix()
    private val invM = Matrix()
    private val blurCache = HashMap<Int, BlurMaskFilter>()

    // ----------------------------------------------------------------- baris

    private class Item(
        val gap: Boolean,
        val text: StaticLayout?,
        val tr: StaticLayout?,
        val h: Float,
        val timing: CharTiming?,
    ) {
        var cl: FloatArray? = null
        var cr: FloatArray? = null
        var cLine: IntArray? = null
    }

    /** Waktu tiap huruf: huruf-huruf satu potongan membagi durasinya sama rata (sama dengan LyricsView). */
    private class CharTiming(text: String, words: List<LyricWord>) {
        val start = LongArray(text.length)
        val end = LongArray(text.length)
        val firstStart: Long = words.first().startMs
        val lastEnd: Long

        init {
            var i = 0
            var tail = firstStart
            for (wd in words) {
                val n = wd.text.length
                val dur = (wd.endMs - wd.startMs).coerceAtLeast(0L)
                for (k in 0 until n) {
                    if (i >= start.size) break
                    start[i] = wd.startMs + dur * k / n
                    end[i] = wd.startMs + dur * (k + 1) / n
                    i++
                }
                if (wd.endMs > tail) tail = wd.endMs
            }
            while (i < start.size) {
                start[i] = tail
                end[i] = tail
                i++
            }
            lastEnd = tail
        }
    }

    private val n = lines.size
    private val textW = (vr - vl - rowPadH * 2f).toInt().coerceAtLeast(1)
    private val items: Array<Item>
    private val rowTop = FloatArray(n)
    private var rowsSum = 0f

    init {
        items = Array(n) { i ->
            val line = lines[i]
            val gap = line.text.isEmpty()
            val tl = if (gap) null else build(line.text, pMain)
            val tr = if (!gap && style.translation && !line.translation.isNullOrBlank()) build(line.translation, pTr) else null
            var hh = rowPadV * 2f + if (gap) lhGap else tl!!.lineCount * lhMain
            if (tr != null) hh += trGap + tr.lineCount * lhTr
            val timing = if (!gap && line.words.isNotEmpty()) CharTiming(line.text, line.words) else null
            Item(gap, tl, tr, hh, timing)
        }
        var y = vh * CENTER_FRACTION
        for (i in 0 until n) {
            rowTop[i] = y
            y += items[i].h
        }
        rowsSum = (y - vh * CENTER_FRACTION).coerceAtLeast(0f)
    }

    private fun build(text: CharSequence, paint: TextPaint): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, textW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
            .build()

    // -------------------------------------------------- keadaan gulir + animasi

    /** Salinan keadaan gulir + animasi, supaya render yang dijeda bisa dilanjutkan tanpa lompatan. */
    class RenderState internal constructor(
        internal val inited: Boolean,
        internal val lastT: Double,
        internal val lastActive: Int,
        internal val scroll: Float,
        internal val vel: Float,
        internal val fromA: FloatArray, internal val toA: FloatArray,
        internal val fromS: FloatArray, internal val toS: FloatArray,
        internal val fromB: FloatArray, internal val toB: FloatArray,
        internal val startT: DoubleArray,
    )

    fun saveState() = RenderState(
        inited, lastT, lastActive, scroll, vel,
        fromA.clone(), toA.clone(), fromS.clone(), toS.clone(), fromB.clone(), toB.clone(), startT.clone(),
    )

    /** Pulihkan keadaan dari [saveState]; null = keadaan awal (frame pertama dipasang langsung tanpa animasi). */
    fun restoreState(st: RenderState?) {
        if (st == null || st.fromA.size != n) {
            inited = false
            return
        }
        inited = st.inited; lastT = st.lastT; lastActive = st.lastActive; scroll = st.scroll; vel = st.vel
        st.fromA.copyInto(fromA); st.toA.copyInto(toA)
        st.fromS.copyInto(fromS); st.toS.copyInto(toS)
        st.fromB.copyInto(fromB); st.toB.copyInto(toB)
        st.startT.copyInto(startT)
    }

    private var inited = false
    private var lastT = 0.0
    private var lastActive = -2
    private var scroll = 0f
    private var vel = 0f
    private val fromA = FloatArray(n)
    private val toA = FloatArray(n)
    private val fromS = FloatArray(n)
    private val toS = FloatArray(n)
    private val fromB = FloatArray(n)
    private val toB = FloatArray(n)
    private val startT = DoubleArray(n)
    private val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    private fun activeIndex(posMs: Double): Int {
        var lo = 0
        var hi = n - 1
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].startMs <= posMs) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }

    private fun targetAlpha(i: Int, a: Int): Float = when (abs(i - a)) {
        0 -> 1f
        1 -> 0.52f
        2 -> 0.40f
        else -> 0.32f
    }

    private fun targetScale(i: Int, a: Int) = if (i == a) 1f else 0.91f
    private fun targetBlur(i: Int, a: Int) = if (i == a || !canBlur) 0f else min(abs(i - a), 4) * 1.1f

    private fun targetScroll(a: Int): Float =
        if (a < 0 || a >= n) 0f else (rowTop[a] + items[a].h / 2f - vh * CENTER_FRACTION).coerceIn(0f, rowsSum)

    private fun progress(i: Int, t: Double): Float = ease(((t - startT[i]) / ANIM_MS).toFloat())

    private fun snap(t: Double) {
        val a = activeIndex(t + LEAD_MS)
        lastActive = a
        for (i in 0 until n) {
            fromA[i] = targetAlpha(i, a); toA[i] = fromA[i]
            fromS[i] = targetScale(i, a); toS[i] = fromS[i]
            fromB[i] = targetBlur(i, a); toB[i] = fromB[i]
            startT[i] = -1e12
        }
        scroll = targetScroll(a)
        vel = 0f
        lastT = t
        inited = true
    }

    /** Baris aktif berganti: tiap baris yang targetnya berubah beranimasi dari nilainya sekarang (seperti animateFloatAsState). */
    private fun retarget(ts: Double, a: Int) {
        for (i in 0 until n) {
            val na = targetAlpha(i, a)
            val ns = targetScale(i, a)
            val nb = targetBlur(i, a)
            if (na == toA[i] && ns == toS[i] && nb == toB[i]) continue
            val p = progress(i, ts)
            fromA[i] = fromA[i] + (toA[i] - fromA[i]) * p
            fromS[i] = fromS[i] + (toS[i] - fromS[i]) * p
            fromB[i] = fromB[i] + (toB[i] - fromB[i]) * p
            toA[i] = na; toS[i] = ns; toB[i] = nb
            startT[i] = ts
        }
    }

    private fun advance(t: Double) {
        if (n == 0) return
        if (!inited || t < lastT || t - lastT > 700.0) {
            snap(t)
            return
        }
        var ts = lastT
        while (ts < t) {
            val step = min(STEP_MS, t - ts)
            ts += step
            val a = activeIndex(ts + LEAD_MS)
            if (a != lastActive) {
                retarget(ts, a)
                lastActive = a
            }
            spring(a, (step / 1000.0).toFloat())
        }
        lastT = t
    }

    /** Pengikut gulir: pegas teredam kritis, sama dengan LaunchedEffect di SyncedLyrics. */
    private fun spring(a: Int, dt: Float) {
        val delta = targetScroll(a) - scroll
        if (abs(delta) < 0.5f && abs(vel) < 8f) {
            vel = 0f
            return
        }
        vel += (FOLLOW_OMEGA * FOLLOW_OMEGA * delta - 2f * FOLLOW_OMEGA * vel) * dt
        val stepPx = vel * dt
        val ns = (scroll + stepPx).coerceIn(0f, rowsSum)
        if (abs(stepPx) > 0.5f && abs(ns - scroll) < abs(stepPx) * 0.25f) vel = 0f
        scroll = ns
    }

    // ------------------------------------------------------------------ frame

    /** Gambar frame untuk posisi lagu [tMs] (milidetik dari awal lagu, bukan dari awal klip). */
    fun draw(canvas: Canvas, tMs: Long) {
        val raw = tMs.toDouble()
        // Posisi pemutar bisa mundur beberapa milidetik: jangan dianggap loncat.
        val t = if (inited && raw < lastT && lastT - raw < 150.0) lastT else raw
        advance(t)
        drawStatic(canvas, t.toLong())
        if (n > 0) drawLyrics(canvas, t)
    }

    /** Lepas bitmap cadangan. Aman dipanggil berkali-kali. */
    fun release() {
        staticBmp?.recycle()
        staticBmp = null
    }

    // ---------------------------------------------------- lapisan tak bergerak

    private var staticBmp: Bitmap? = null

    /** Latar + panel + judul + watermark. Selain latar "Gradasi" (berputar), semuanya digambar sekali lalu disalin. */
    private fun drawStatic(c: Canvas, tMs: Long) {
        if (style.bg == VideoBg.Gradient) {
            drawBackground(c, tMs)
            drawChrome(c)
            return
        }
        var sb = staticBmp
        if (sb == null) {
            sb = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val sc = Canvas(sb)
            drawBackground(sc, 0L)
            drawChrome(sc)
            staticBmp = sb
        }
        c.drawBitmap(sb, 0f, 0f, null)
    }

    private fun drawChrome(c: Canvas) {
        if (panelColor != null) {
            fill.shader = null
            fill.color = ColorUtils.setAlphaComponent(panelColor, (0.92f * 255).roundToInt())
            c.drawRoundRect(RectF(padX, areaTop, w - padX, areaBottom), d(28f), d(28f), fill)
        }
        if (style.meta) drawMeta(c)
        drawWatermark(c)
    }

    private fun drawBackground(c: Canvas, tMs: Long) {
        if (style.bg == VideoBg.Gradient) {
            val a = tMs / 9000.0 * 2.0 * PI
            val cx = w / 2f
            val cy = h / 2f
            val r = hypot(w, h) / 2f
            val dx = (cos(a) * r).toFloat()
            val dy = (sin(a) * r).toFloat()
            val mid = ColorUtils.blendARGB(cAccent, cBottom, 0.55f)
            fill.shader = LinearGradient(
                cx - dx, cy - dy, cx + dx, cy + dy,
                intArrayOf(cTop, mid, cExtra2, cBottom),
                null,
                Shader.TileMode.CLAMP,
            )
            c.drawRect(0f, 0f, w, h, fill)
            fill.shader = null
            fill.color = ColorUtils.setAlphaComponent(0xFF000000.toInt(), 70)
            c.drawRect(0f, 0f, w, h, fill)
            return
        }
        fill.shader = verticalShader
        c.drawRect(0f, 0f, w, h, fill)
        val thumb = bgSmall
        if (style.bg == VideoBg.Lyrics && useThumbnail && thumb != null) {
            // centerCrop dari sampul kecil (persegi) ke seluruh bingkai, alpha 0,55: sama dengan NowPlayingBackdrop.
            val src = if (w >= h) {
                val sh = (40f * h / w).toInt().coerceIn(1, 40)
                Rect(0, (40 - sh) / 2, 40, (40 - sh) / 2 + sh)
            } else {
                val sw = (40f * w / h).toInt().coerceIn(1, 40)
                Rect((40 - sw) / 2, 0, (40 - sw) / 2 + sw, 40)
            }
            bmpPaint.alpha = (0.55f * 255).toInt()
            c.drawBitmap(thumb, src, RectF(0f, 0f, w, h), bmpPaint)
            bmpPaint.alpha = 255
        } else {
            glow(c, cExtra1, 0.15f, 0.20f, 0.55f)
            glow(c, cExtra2, 0.90f, 0.40f, 0.50f)
            glow(c, cExtra3, 0.30f, 0.75f, 0.50f)
        }
        fill.shader = overlayShader
        c.drawRect(0f, 0f, w, h, fill)
        fill.shader = null
    }

    private fun glow(c: Canvas, color: Int, fx: Float, fy: Float, fr: Float) {
        fill.shader = RadialGradient(
            w * fx, h * fy, max(w, h) * fr,
            ColorUtils.setAlphaComponent(color, (0.75f * 255).toInt()),
            ColorUtils.setAlphaComponent(color, 0),
            Shader.TileMode.CLAMP,
        )
        c.drawRect(0f, 0f, w, h, fill)
        fill.shader = null
    }

    /** Sampul 44dp (sudut 10dp) + judul (titleMedium) + artis (bodySmall), seperti baris atas halaman Lirik. */
    private fun drawMeta(c: Canvas) {
        val x = d(24f)
        val size = headerH
        val rect = RectF(x, headerTop, x + size, headerTop + size)
        val radius = d(10f)
        val cv = cover
        if (cv != null) {
            val path = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
            c.save()
            c.clipPath(path)
            c.drawBitmap(cv, Rect(0, 0, cv.width, cv.height), rect, bmpPaint)
            c.restore()
        } else {
            fill.shader = null
            fill.color = ColorUtils.setAlphaComponent(cAccent, 200)
            c.drawRoundRect(rect, radius, radius, fill)
        }
        val tx = rect.right + d(12f)
        val maxW = (w - d(24f) - tx).coerceAtLeast(1f)
        val tTitle = TextUtils.ellipsize(title, pTitle, maxW, TextUtils.TruncateAt.END).toString()
        val tArtist = TextUtils.ellipsize(artist, pArtist, maxW, TextUtils.TruncateAt.END).toString()
        val titleH = d(24f)
        val artistH = d(16f)
        val top = rect.centerY() - (titleH + artistH) / 2f
        c.drawText(tTitle, tx, baselineIn(top, titleH, pTitle), pTitle)
        c.drawText(tArtist, tx, baselineIn(top + titleH, artistH, pArtist), pArtist)
    }

    /** Logo Olyuno + tulisan "Olyuno" di kanan bawah. Selalu tampil. */
    private fun drawWatermark(c: Canvas) {
        val logoSize = d(22f)
        val label = "Olyuno"
        val tw = pMark.measureText(label)
        val lg = logo
        val gap = d(6f)
        val totalW = (if (lg != null) logoSize + gap else 0f) + tw
        var x = w - d(16f) - totalW
        val cy = h - d(16f) - logoSize / 2f
        if (lg != null) {
            c.drawBitmap(lg, Rect(0, 0, lg.width, lg.height), RectF(x, cy - logoSize / 2f, x + logoSize, cy + logoSize / 2f), bmpPaint)
            x += logoSize + gap
        }
        val fm = pMark.fontMetrics
        c.drawText(label, x, cy - (fm.ascent + fm.descent) / 2f, pMark)
    }

    private fun baselineIn(top: Float, boxH: Float, p: TextPaint): Float {
        val fm = p.fontMetrics
        return top + (boxH - (fm.descent - fm.ascent)) / 2f - fm.ascent
    }

    // ------------------------------------------------------------------ lirik

    private fun drawLyrics(c: Canvas, t: Double) {
        val active = activeIndex(t + LEAD_MS)
        c.save()
        c.clipRect(vl, vt, vr, vb)
        for (i in 0 until n) drawRow(c, i, t, active)
        c.restore()
    }

    private fun blurFilter(sigma: Float): BlurMaskFilter? {
        if (sigma <= 0.5f) return null
        // BlurMaskFilter memakai "radius"; sigma Skia = 0,57735 * radius + 0,5.
        val radius = ((sigma - 0.5f) / 0.57735f).coerceAtLeast(0.5f)
        val key = (radius * 4f).roundToInt()
        return blurCache.getOrPut(key) { BlurMaskFilter(key / 4f, BlurMaskFilter.Blur.NORMAL) }
    }

    private fun setup(p: TextPaint, factor: Float, mf: BlurMaskFilter?) {
        p.shader = fade
        p.color = 0xFF000000.toInt() or rgb
        p.alpha = (255f * textAlpha * factor).roundToInt().coerceIn(0, 255)
        p.maskFilter = mf
    }

    private fun drawRow(c: Canvas, i: Int, t: Double, active: Int) {
        val it = items[i]
        val top = vt + rowTop[i] - scroll
        if (top > vb + d(8f) || top + it.h < vt - d(8f)) return

        val e = progress(i, t)
        val alpha = fromA[i] + (toA[i] - fromA[i]) * e
        val sc = fromS[i] + (toS[i] - fromS[i]) * e
        val blur = fromB[i] + (toB[i] - fromB[i]) * e
        val mf = blurFilter(blur * u)

        c.save()
        c.translate(vl, top)
        c.scale(sc, sc, 0f, it.h / 2f)
        // Pudar tepi digambar lewat shader dalam koordinat video; samakan dengan transformasi baris ini.
        rowM.setTranslate(vl, top)
        rowM.preScale(sc, sc, 0f, it.h / 2f)
        rowM.invert(invM)
        fade.setLocalMatrix(invM)

        val x0 = rowPadH
        var y = rowPadV
        if (it.gap) {
            setup(pGap, alpha, mf)
            val fm = pGap.fontMetrics
            c.drawText("• • •", x0, y + (lhGap - (fm.descent - fm.ascent)) / 2f - fm.ascent, pGap)
            y += lhGap
        } else {
            val tl = it.text!!
            val tm = it.timing
            if (style.perLetter && tm != null) {
                val pos = t.toLong()
                val singing = (pos >= tm.firstStart && pos < tm.lastEnd) || (i == active && pos < tm.firstStart)
                if (!singing) {
                    setup(pMain, alpha, mf)
                    drawLines(c, tl, x0, y, lhMain, pMain)
                } else {
                    setup(pMain, alpha * UNSUNG_ALPHA, mf)
                    drawLines(c, tl, x0, y, lhMain, pMain)
                    setup(pMain, alpha, mf)
                    drawLit(c, it, lines[i].text, tm, pos, x0, y)
                }
            } else {
                setup(pMain, alpha, mf)
                drawLines(c, tl, x0, y, lhMain, pMain)
            }
            y += tl.lineCount * lhMain
        }
        val tr = it.tr
        if (tr != null) {
            y += trGap
            setup(pTr, alpha * 0.78f, mf)
            drawLines(c, tr, x0, y, lhTr, pTr)
        }
        pMain.shader = null; pMain.maskFilter = null
        pGap.shader = null; pGap.maskFilter = null
        pTr.shader = null; pTr.maskFilter = null
        c.restore()
    }

    private fun drawLines(c: Canvas, l: StaticLayout, x: Float, y: Float, lh: Float, p: TextPaint) {
        val fm = p.fontMetrics
        val extra = (lh - (fm.descent - fm.ascent)) / 2f - fm.ascent
        for (ln in 0 until l.lineCount) {
            c.drawText(l.text, l.getLineStart(ln), l.getLineEnd(ln), x + l.getLineLeft(ln), y + ln * lh + extra, p)
        }
    }

    private fun ensureBoxes(it: Item, text: String) {
        if (it.cl != null) return
        val l = it.text!!
        val len = text.length
        val cl = FloatArray(len)
        val cr = FloatArray(len)
        val cLine = IntArray(len)
        for (ci in 0 until len) {
            val ln = l.getLineForOffset(ci)
            cLine[ci] = ln
            cl[ci] = l.getPrimaryHorizontal(ci)
            cr[ci] = if (ci + 1 < l.getLineEnd(ln)) l.getPrimaryHorizontal(ci + 1) else l.getLineRight(ln)
        }
        it.cl = cl; it.cr = cr; it.cLine = cLine
    }

    private val litLine = IntArray(256)
    private val litL = FloatArray(256)
    private val litR = FloatArray(256)

    /** Lapisan terang karaoke: tiap huruf terisi dari kiri ke kanan sebesar kemajuan waktunya. */
    private fun drawLit(c: Canvas, it: Item, text: String, tm: CharTiming, pos: Long, x0: Float, y0: Float) {
        ensureBoxes(it, text)
        val cl = it.cl!!
        val cr = it.cr!!
        val cLine = it.cLine!!
        var nr = 0
        var runLine = -1
        var runL = 0f
        var runR = 0f

        fun add(ln: Int, l: Float, r: Float) {
            if (nr < litLine.size) {
                litLine[nr] = ln; litL[nr] = l; litR[nr] = r
                nr++
            }
        }

        fun flush() {
            if (runLine >= 0) add(runLine, runL, runR)
            runLine = -1
        }

        for (ci in text.indices) {
            if (text[ci].isWhitespace()) continue
            val s = tm.start[ci]
            val e = tm.end[ci]
            val p = if (e > s) ((pos - s).toFloat() / (e - s)).coerceIn(0f, 1f) else if (pos >= s) 1f else 0f
            if (p <= 0f) {
                flush()
                continue
            }
            val ln = cLine[ci]
            val l = cl[ci]
            val r = l + (cr[ci] - l) * p
            if (p >= 1f) {
                if (runLine == ln) {
                    runR = r
                } else {
                    flush()
                    runLine = ln; runL = l; runR = r
                }
            } else {
                flush()
                add(ln, l, r)
            }
        }
        flush()
        if (nr == 0) return

        val tl = it.text!!
        val fm = pMain.fontMetrics
        val extra = (lhMain - (fm.descent - fm.ascent)) / 2f - fm.ascent
        for (k in 0 until nr) {
            val ln = litLine[k]
            val lineTop = y0 + ln * lhMain
            c.save()
            c.clipRect(x0 + litL[k], lineTop, x0 + litR[k], lineTop + lhMain)
            c.drawText(tl.text, tl.getLineStart(ln), tl.getLineEnd(ln), x0 + tl.getLineLeft(ln), lineTop + extra, pMain)
            c.restore()
        }
    }

    // ----------------------------------------------------------------- konstan

    private companion object {
        /** Baris dianggap aktif 250 ms lebih awal (LEAD_MS di LyricsView). */
        const val LEAD_MS = 250.0
        const val CENTER_FRACTION = 0.36f
        const val FOLLOW_OMEGA = 9f
        const val UNSUNG_ALPHA = 0.5f
        const val ANIM_MS = 450.0
        /** Langkah simulasi pegas (ms); lebih rapat dari 60 fps supaya hasilnya tidak bergantung frame rate. */
        const val STEP_MS = 8.0

        /** FastOutSlowInEasing = cubic-bezier(0,4; 0; 0,2; 1). */
        fun ease(x: Float): Float {
            if (x <= 0f) return 0f
            if (x >= 1f) return 1f
            var lo = 0f
            var hi = 1f
            var s = x
            repeat(16) {
                val xs = bez(s, 0.4f, 0.2f)
                if (xs < x) lo = s else hi = s
                s = (lo + hi) / 2f
            }
            return bez(s, 0f, 1f)
        }

        fun bez(t: Float, p1: Float, p2: Float): Float {
            val m = 1f - t
            return 3f * m * m * t * p1 + 3f * m * t * t * p2 + t * t * t
        }
    }
}
