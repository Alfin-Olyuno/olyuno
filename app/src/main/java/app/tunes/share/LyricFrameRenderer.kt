package app.tunes.share

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.Spannable
import android.text.SpannableString
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import androidx.core.graphics.ColorUtils
import app.tunes.lyrics.LyricWord
import app.tunes.ui.SongPalette
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Ukuran video yang bisa dipilih. [w] x [h] = ukuran video hasil (kelipatan 16 supaya encoder tidak rewel). */
enum class VideoRatio(val label: String, val sub: String, val w: Int, val h: Int) {
    Story("9:16", "Story", 720, 1280),
    Square("1:1", "Persegi", 960, 960),
    Feed("4:5", "Feed", 960, 1200),
    Wide("16:9", "Lebar", 1280, 720),
}

/** Latar video: [Lyrics] = sama seperti latar halaman lirik di pemutar. */
enum class VideoBg { Lyrics, Color, Gradient }

/** Satu baris lirik untuk video (sudah disaring: tersinkron dan tidak kosong). */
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

/**
 * Menggambar satu frame video lirik di [Canvas] biasa. Kelas yang sama dipakai untuk pratinjau di layar
 * (digambar dengan canvas diskalakan) dan untuk membuat file video, jadi hasil akhirnya sama dengan pratinjau.
 * Semua ukuran dihitung dari [width] x [height] video.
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
) {
    private val w = width.toFloat()
    private val h = height.toFloat()
    private val unit = min(w, h) / 100f
    private val pad = unit * 6f
    private val mainSize = min(w * 0.08f, h * 0.10f)
    private val textWidth = (w - pad * 2f).toInt().coerceAtLeast(1)

    private val cTop = palette.top.toArgb()
    private val cBottom = palette.bottom.toArgb()
    private val cAccent = palette.accent.toArgb()
    private val cExtra1 = palette.extra1.toArgb()
    private val cExtra2 = palette.extra2.toArgb()
    private val cExtra3 = palette.extra3.toArgb()

    /** Sampul 40x40 yang diregangkan ke seluruh layar: sama dengan latar thumbnail di pemutar. */
    private val bgSmall: Bitmap? = cover?.let { runCatching { Bitmap.createScaledBitmap(it, 40, 40, true) }.getOrNull() }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val bright = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val dim = TextPaint(bright).apply { color = ColorUtils.setAlphaComponent(0xFFFFFFFF.toInt(), 92) }
    private val soft = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(0xFFFFFFFF.toInt(), 215)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }

    private val verticalShader = LinearGradient(0f, 0f, 0f, h, cTop, cBottom, Shader.TileMode.CLAMP)
    private val overlayShader = LinearGradient(
        0f, 0f, 0f, h,
        ColorUtils.setAlphaComponent(cTop, (0.45f * 255).toInt()),
        ColorUtils.setAlphaComponent(cBottom, (0.92f * 255).toInt()),
        Shader.TileMode.CLAMP,
    )

    private val layoutCache = HashMap<String, StaticLayout>()

    // ------------------------------------------------------------------ frame

    /** Gambar frame untuk posisi lagu [tMs] (milidetik dari awal lagu, bukan dari awal klip). */
    fun draw(canvas: Canvas, tMs: Long) {
        drawBackground(canvas, tMs)
        var top = pad
        if (style.meta) top = drawMeta(canvas, top) + unit * 3f
        val wmH = unit * 6.5f
        drawLyrics(canvas, tMs, top, h - pad - wmH - unit * 3f)
        drawWatermark(canvas)
    }

    // ------------------------------------------------------------- background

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
            // centerCrop dari sampul kecil (persegi) ke seluruh bingkai.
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
            // Tanpa thumbnail: bercak warna dari rona cover, sama dengan latar pemutar tanpa thumbnail.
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

    // ------------------------------------------------------------------- meta

    /** Sampul kecil + judul + artis di kiri atas. Mengembalikan batas bawahnya. */
    private fun drawMeta(c: Canvas, top: Float): Float {
        val size = unit * 11f
        val rect = RectF(pad, top, pad + size, top + size)
        val radius = unit * 2f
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
        val tx = rect.right + unit * 3f
        val maxW = (w - pad - tx).coerceAtLeast(1f)
        val titlePaint = TextPaint(bright).apply { textSize = max(unit * 4.6f, 8f) }
        val artistPaint = TextPaint(soft).apply { textSize = max(unit * 3.8f, 7f) }
        val tTitle = TextUtils.ellipsize(title, titlePaint, maxW, TextUtils.TruncateAt.END).toString()
        val tArtist = TextUtils.ellipsize(artist, artistPaint, maxW, TextUtils.TruncateAt.END).toString()
        val cy = rect.centerY()
        c.drawText(tTitle, tx, cy - unit * 0.6f, titlePaint)
        c.drawText(tArtist, tx, cy + artistPaint.textSize + unit * 0.2f, artistPaint)
        return rect.bottom
    }

    // ------------------------------------------------------------------ lirik

    private fun currentIndex(t: Long): Int {
        var idx = -1
        for (i in lines.indices) {
            if (lines[i].startMs <= t) idx = i else break
        }
        return idx
    }

    /** Jumlah huruf di baris [i] yang sudah "menyala" pada waktu [t]. */
    private fun charsOn(i: Int, t: Long): Int {
        val line = lines[i]
        val len = line.text.length
        if (!style.perLetter) return len
        if (line.words.isNotEmpty()) {
            var off = 0
            for (wd in line.words) {
                val wl = wd.text.length
                if (t >= wd.endMs) {
                    off += wl
                } else {
                    if (t > wd.startMs) {
                        off += (wl * (t - wd.startMs).toFloat() / max(1L, wd.endMs - wd.startMs)).toInt()
                    }
                    break
                }
            }
            return off.coerceIn(0, len)
        }
        val end = lines.getOrNull(i + 1)?.startMs ?: (line.startMs + 4000L)
        val dur = (end - line.startMs).coerceIn(1500L, 6000L)
        val frac = (t - line.startMs).toFloat() / (dur * 0.8f)
        return ceil(frac.coerceIn(0f, 1f) * len).toInt().coerceIn(0, len)
    }

    private fun plainLayout(key: String, text: String, paint: TextPaint, size: Float): StaticLayout {
        val k = "$key|$size"
        layoutCache[k]?.let { return it }
        paint.textSize = size
        val l = build(text, paint)
        if (layoutCache.size > 240) layoutCache.clear()
        layoutCache[k] = l
        return l
    }

    private fun currentLayout(i: Int, on: Int, size: Float): StaticLayout {
        val k = "c$i|$on|$size|${style.perLetter}"
        layoutCache[k]?.let { return it }
        bright.textSize = size
        val text = lines[i].text
        val sp = SpannableString(text)
        if (style.perLetter) {
            val dimColor = ColorUtils.setAlphaComponent(0xFFFFFFFF.toInt(), 96)
            if (on < text.length) {
                sp.setSpan(ForegroundColorSpan(dimColor), on, text.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        val l = build(sp, bright)
        if (layoutCache.size > 240) layoutCache.clear()
        layoutCache[k] = l
        return l
    }

    private fun build(text: CharSequence, paint: TextPaint): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.1f)
            .setIncludePad(false)
            .build()

    private fun drawLyrics(c: Canvas, t: Long, top: Float, bottom: Float) {
        if (lines.isEmpty()) return
        val idx = currentIndex(t)
        // Sebelum baris pertama: tampilkan dua baris awal meredup.
        val show: List<Int> = if (idx < 0) listOf(0, 1).filter { it in lines.indices }
        else listOf(idx - 1, idx, idx + 1).filter { it in lines.indices }
        val avail = (bottom - top).coerceAtLeast(1f)
        val gap = unit * 2.4f
        val on = if (idx >= 0) charsOn(idx, t) else 0
        val showTr = style.translation && idx >= 0 && !lines[idx].translation.isNullOrBlank()

        fun measure(size: Float): Float {
            var total = 0f
            show.forEachIndexed { n, i ->
                val l = if (i == idx) currentLayout(i, on, size) else plainLayout("p$i", lines[i].text, dim, size)
                total += l.height
                if (i == idx && showTr) total += plainLayout("t$i", lines[i].translation!!, soft, size * 0.55f).height + gap * 0.5f
                if (n < show.size - 1) total += gap
            }
            return total
        }

        var size = mainSize
        var total = measure(size)
        if (total > avail) {
            size = (size * avail / total).coerceAtLeast(mainSize * 0.45f)
            total = measure(size)
        }
        var y = top + (avail - total) / 2f
        show.forEach { i ->
            val l = if (i == idx) currentLayout(i, on, size) else plainLayout("p$i", lines[i].text, dim, size)
            c.save()
            c.translate(pad, y)
            l.draw(c)
            c.restore()
            y += l.height
            if (i == idx && showTr) {
                y += gap * 0.5f
                val tl = plainLayout("t$i", lines[i].translation!!, soft, size * 0.55f)
                c.save()
                c.translate(pad, y)
                tl.draw(c)
                c.restore()
                y += tl.height
            }
            y += gap
        }
    }

    // -------------------------------------------------------------- watermark

    /** Logo Olyuno + tulisan "Olyuno" di kanan bawah. Selalu tampil. */
    private fun drawWatermark(c: Canvas) {
        val logoSize = unit * 6.5f
        val p = TextPaint(bright).apply {
            textSize = unit * 4.2f
            color = ColorUtils.setAlphaComponent(0xFFFFFFFF.toInt(), 235)
        }
        val label = "Olyuno"
        val tw = p.measureText(label)
        val lg = logo
        val gap = unit * 1.8f
        val totalW = (if (lg != null) logoSize + gap else 0f) + tw
        var x = w - pad - totalW
        val cy = h - pad - logoSize / 2f
        if (lg != null) {
            c.drawBitmap(lg, Rect(0, 0, lg.width, lg.height), RectF(x, cy - logoSize / 2f, x + logoSize, cy + logoSize / 2f), bmpPaint)
            x += logoSize + gap
        }
        val fm = p.fontMetrics
        c.drawText(label, x, cy - (fm.ascent + fm.descent) / 2f, p)
    }
}
