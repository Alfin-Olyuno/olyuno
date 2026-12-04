package app.tunes.player

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.graphics.Typeface
import android.os.SystemClock
import android.util.TypedValue
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import app.tunes.lyrics.LyricWord
import kotlin.math.abs
import kotlin.math.exp

/**
 * Baris lirik kartu besar Dynamic Island. Satu baris tanpa "...":
 *  - Baris yang muat tampil di tengah. Baris yang kepanjangan bergeser ke kanan sendiri mengikuti nyanyian
 *    (per kata kalau ada waktu per kata, kalau tidak merata sepanjang durasi barisnya), dengan pudar di tepi.
 *  - Bisa digeser manual dengan jari; otomatis ikut lagi [HOLD_MS] setelah jari dilepas.
 *  - Kalau layanan lirik membawa waktu per kata / suku kata, sorotan menyapu huruf demi huruf (sama dengan layar lirik).
 *
 * Posisi lagu dibaca tiap frame lewat [positionMs]; frame hanya diminta selama ada yang bergerak.
 */
class IslandLyricView(ctx: Context) : View(ctx) {
    /** Posisi lagu (ms) yang sudah termasuk geseran lirik dan lead waktu. */
    var positionMs: () -> Long = { 0L }
    var isPlaying: () -> Boolean = { false }

    var currentText: String = ""
        private set

    private val d = ctx.resources.displayMetrics.density
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val fadeW = 18f * d
    private val softW = 10f * d

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textSize = 14f * d
    }
    private val fadePaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private val fadeL = LinearGradient(0f, 0f, fadeW, 0f, 0x00000000, Color.BLACK, Shader.TileMode.CLAMP)
    private var fadeR: LinearGradient? = null

    private var textColor = Color.WHITE
    private var dimColor = 0x80FFFFFF.toInt()
    private var sweep = LinearGradient(0f, 0f, softW, 0f, textColor, dimColor, Shader.TileMode.CLAMP)
    private val sweepM = Matrix()

    // Waktu per huruf untuk currentText (kosong kalau barisnya hanya per baris).
    private var karaoke = false
    private var cs = LongArray(0)
    private var ce = LongArray(0)
    private var firstStart = 0L
    private var lastEnd = 0L
    private var lineStart = 0L
    private var lineEnd = 0L

    private var xs = FloatArray(1)
    private var textW = 0f
    private var scroll = 0f

    private var grabbed = false
    private var dragging = false
    private var downX = 0f
    private var downY = 0f
    private var startScroll = 0f
    private var flingV = 0f
    private var userUntil = 0L
    private var lastFrame = 0L
    private var tracker: VelocityTracker? = null

    fun setTextSizeSp(sp: Float) {
        paint.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, resources.displayMetrics)
        remeasure()
        invalidate()
    }

    fun setTextColor(c: Int) {
        textColor = c
        dimColor = (c and 0x00FFFFFF) or ((Color.alpha(c) * UNSUNG_ALPHA).toInt() shl 24)
        sweep = LinearGradient(0f, 0f, softW, 0f, textColor, dimColor, Shader.TileMode.CLAMP)
        invalidate()
    }

    fun clear() {
        currentText = ""
        karaoke = false
        scroll = 0f
        flingV = 0f
        textW = 0f
        contentDescription = null
        invalidate()
    }

    /** Pasang satu baris. [words] kosong = hanya waktu per baris. Teks kosong tampil sebagai nada. */
    fun show(text: String, words: List<LyricWord>, startMs: Long, endMs: Long) {
        val a = text.indexOfFirst { !it.isWhitespace() }
        lineStart = startMs
        lineEnd = endMs
        scroll = 0f
        flingV = 0f
        grabbed = false
        dragging = false
        userUntil = 0L
        if (a < 0) {
            currentText = "♪"
            karaoke = false
        } else {
            val b = text.indexOfLast { !it.isWhitespace() } + 1
            currentText = text.substring(a, b)
            karaoke = words.isNotEmpty()
            if (karaoke) buildTiming(text, words, a, b)
        }
        contentDescription = currentText
        remeasure()
        invalidate()
    }

    /** Mulai lagi permintaan frame (dipanggil berkala saat kartu terbuka, mis. lagu lanjut diputar). */
    fun kick() {
        if (currentText.isNotEmpty()) invalidate()
    }

    /** Huruf-huruf satu potongan membagi durasinya sama rata, jadi sorotan merambat huruf demi huruf. */
    private fun buildTiming(raw: String, words: List<LyricWord>, a: Int, b: Int) {
        val n = raw.length
        val s = LongArray(n)
        val e = LongArray(n)
        var i = 0
        var tail = words.first().startMs
        for (w in words) {
            val len = w.text.length
            val dur = (w.endMs - w.startMs).coerceAtLeast(0L)
            for (k in 0 until len) {
                if (i >= n) break
                s[i] = w.startMs + dur * k / len
                e[i] = w.startMs + dur * (k + 1) / len
                i++
            }
            if (w.endMs > tail) tail = w.endMs
        }
        while (i < n) {
            s[i] = tail
            e[i] = tail
            i++
        }
        cs = s.copyOfRange(a, b)
        ce = e.copyOfRange(a, b)
        firstStart = words.first().startMs
        lastEnd = tail
    }

    private fun remeasure() {
        val n = currentText.length
        xs = FloatArray(n + 1)
        for (i in 1..n) xs[i] = paint.measureText(currentText, 0, i)
        textW = xs[n]
        scroll = scroll.coerceIn(0f, maxScroll())
    }

    private fun maxScroll(): Float = (textW - width).coerceAtLeast(0f)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        fadeR = LinearGradient(w - fadeW, 0f, w.toFloat(), 0f, Color.BLACK, 0x00000000, Shader.TileMode.CLAMP)
        scroll = scroll.coerceIn(0f, maxScroll())
    }

    /** Ujung kanan sorotan (x di dalam teks) untuk posisi [pos]. */
    private fun frontX(pos: Long): Float {
        var f = 0f
        for (i in currentText.indices) {
            if (currentText[i].isWhitespace()) continue
            val s = cs[i]
            val e = ce[i]
            val p = if (e > s) ((pos - s).toFloat() / (e - s)).coerceIn(0f, 1f) else if (pos >= s) 1f else 0f
            if (p <= 0f) break
            f = xs[i] + (xs[i + 1] - xs[i]) * p
        }
        return f
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (currentText.isEmpty() || w <= 0f) return
        canvas.clipRect(0f, 0f, w, h)

        val now = SystemClock.uptimeMillis()
        val dt = if (lastFrame == 0L || now - lastFrame > 200L) 16f else (now - lastFrame).toFloat()
        lastFrame = now
        val pos = positionMs()
        val max = maxScroll()
        val overflow = max > 0f

        // mode: 0 = terang penuh, 1 = redup penuh (belum mulai), 2 = sapuan sampai [front].
        var mode = 0
        var front = 0f
        if (karaoke) {
            when {
                pos < firstStart -> mode = 1
                pos >= lastEnd -> front = textW
                else -> {
                    mode = 2
                    front = frontX(pos)
                }
            }
        }

        val target = when {
            !overflow -> 0f
            karaoke -> (front - w * FOLLOW_AT).coerceIn(0f, max)
            else -> {
                val dur = (lineEnd - lineStart).coerceAtLeast(2000L).toFloat()
                (((pos - lineStart) - dur * 0.12f) / (dur * 0.65f)).coerceIn(0f, 1f) * max
            }
        }

        var animating = false
        if (flingV != 0f) {
            scroll += flingV * dt / 1000f
            flingV *= exp(-dt / 320f)
            if (scroll < 0f) {
                scroll = 0f
                flingV = 0f
            } else if (scroll > max) {
                scroll = max
                flingV = 0f
            }
            if (abs(flingV) < 30f) flingV = 0f
            userUntil = now + HOLD_MS
            animating = true
        } else if (dragging || now < userUntil) {
            animating = true
        } else {
            val diff = target - scroll
            if (abs(diff) > 0.4f) {
                scroll += diff * (1f - exp(-dt / 140f))
                animating = true
            } else {
                scroll = target
            }
        }
        scroll = scroll.coerceIn(0f, max)

        val fm = paint.fontMetrics
        val baseline = h / 2f - (fm.ascent + fm.descent) / 2f
        val x = if (overflow) -scroll else (w - textW) / 2f
        val layer = if (overflow) canvas.saveLayer(0f, 0f, w, h, null) else -1

        when (mode) {
            0 -> {
                paint.shader = null
                paint.color = textColor
            }
            1 -> {
                paint.shader = null
                paint.color = dimColor
            }
            else -> {
                sweepM.setTranslate(x + front - softW * 0.35f, 0f)
                sweep.setLocalMatrix(sweepM)
                paint.shader = sweep
                paint.color = Color.BLACK
            }
        }
        canvas.drawText(currentText, x, baseline, paint)
        paint.shader = null

        if (overflow) {
            val ls = (scroll / fadeW).coerceIn(0f, 1f)
            val rs = ((max - scroll) / fadeW).coerceIn(0f, 1f)
            if (ls > 0f) {
                canvas.save()
                canvas.scale(ls, 1f, 0f, 0f)
                fadePaint.shader = fadeL
                canvas.drawRect(0f, 0f, fadeW, h, fadePaint)
                canvas.restore()
            }
            val fr = fadeR
            if (rs > 0f && fr != null) {
                canvas.save()
                canvas.scale(rs, 1f, w, 0f)
                fadePaint.shader = fr
                canvas.drawRect(w - fadeW, 0f, w, h, fadePaint)
                canvas.restore()
            }
            fadePaint.shader = null
            canvas.restoreToCount(layer)
        }

        val live = isPlaying() && (karaoke || overflow)
        if ((animating || live) && alpha > 0.01f) postInvalidateOnAnimation()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val max = maxScroll()
        when (e.actionMasked) {
            // Hanya baris yang kepanjangan yang menangkap sentuhan; baris pendek tetap lewat ke kartu seperti dulu.
            MotionEvent.ACTION_DOWN -> {
                if (max <= 0f || currentText.isEmpty()) return false
                downX = e.x
                downY = e.y
                startScroll = scroll
                grabbed = true
                dragging = false
                flingV = 0f
                tracker?.recycle()
                tracker = VelocityTracker.obtain().also { it.addMovement(e) }
                parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!grabbed) return true
                tracker?.addMovement(e)
                val dx = e.x - downX
                val dy = e.y - downY
                if (!dragging) {
                    if (abs(dy) > slop && abs(dy) >= abs(dx)) {
                        // Gerakan menegak lebih dulu: bukan geser lirik, serahkan ke kartu (tarik / sapu).
                        grabbed = false
                        parent?.requestDisallowInterceptTouchEvent(false)
                        return true
                    }
                    if (abs(dx) > slop) {
                        dragging = true
                        userUntil = Long.MAX_VALUE
                    }
                }
                if (dragging) {
                    scroll = (startScroll - dx).coerceIn(0f, max)
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) {
                    tracker?.computeCurrentVelocity(1000)
                    if (e.actionMasked == MotionEvent.ACTION_UP) flingV = -(tracker?.xVelocity ?: 0f)
                    if (abs(flingV) < 200f) flingV = 0f
                    userUntil = SystemClock.uptimeMillis() + HOLD_MS
                } else if (grabbed && e.actionMasked == MotionEvent.ACTION_UP) {
                    tapParent()
                }
                dragging = false
                grabbed = false
                tracker?.recycle()
                tracker = null
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(e)
    }

    /** Ketukan tanpa geser diteruskan ke kartu (yang punya klik), seperti saat baris ini belum menangkap sentuhan. */
    private fun tapParent() {
        var p = parent
        while (p is View) {
            if (p.hasOnClickListeners()) {
                p.performClick()
                return
            }
            p = p.parent
        }
    }

    override fun onDetachedFromWindow() {
        tracker?.recycle()
        tracker = null
        lastFrame = 0L
        super.onDetachedFromWindow()
    }

    private companion object {
        /** Kecerahan huruf yang belum dinyanyikan, dibanding yang sudah disorot (sama dengan layar lirik). */
        const val UNSUNG_ALPHA = 0.5f
        /** Sorotan dijaga sekitar 40% dari kiri baris saat menggeser otomatis. */
        const val FOLLOW_AT = 0.4f
        /** Setelah digeser manual, geser otomatis lanjut lagi setelah jeda ini. */
        const val HOLD_MS = 3000L
    }
}
