package app.tunes.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextUtils
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import app.tunes.data.AppIcon
import app.tunes.data.AppIcons
import androidx.core.graphics.drawable.toBitmap
import app.tunes.i18n.t
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.NumberFormat
import java.util.Locale

/** Satu baris lagu / artis di gambar Recap. [subtitle] = nama artis untuk lagu, null untuk artis. */
data class RekapEntry(val title: String, val subtitle: String?, val thumbnail: String?)

/** Isi gambar Recap (yang dibagikan) untuk satu periode. */
data class RekapData(
    val periodLabel: String,
    /** true = gambar gelap (arang berlapis), false = putih bersih. Ikut tampilan yang dipakai saat Recap dibuka. */
    val dark: Boolean = false,
    val minutes: Long,
    val songs: Int,
    val activeDays: Int,
    val longestStreak: Int,
    val topSongs: List<RekapEntry>,
    val topArtists: List<RekapEntry>,
)

private fun number(n: Long): String = NumberFormat.getIntegerInstance(Locale.getDefault()).format(n)

// ------------------------------------------------------------------ gambar untuk dibagikan

private const val W = 1080
private const val H = 1920
private const val PAD = 84f

/** Membuat gambar 1080x1920 dari [data], menyimpannya di cache, lalu membuka menu berbagi. false = gagal / tak ada aplikasi tujuan. */
internal suspend fun shareRekapImage(context: Context, data: RekapData): Boolean {
    val file = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = renderRekap(context, data)
            val dir = File(context.cacheDir, "share").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val out = File(dir, "olyuno-recap.png")
            out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()
            out
        }.getOrNull()
    } ?: return false
    return runCatching {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Recap Olyuno ${data.periodLabel}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, t("Bagikan Recap")).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        true
    }.getOrDefault(false)
}

private suspend fun loadBitmap(context: Context, url: String?, size: Int): Bitmap? {
    if (url == null) return null
    val request = ImageRequest.Builder(context).data(url).size(size).allowHardware(false).build()
    return (context.imageLoader.execute(request) as? SuccessResult)?.drawable?.toBitmap()
}

private fun paint(color: Int, size: Float, bold: Boolean = false, alpha: Int = 255) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color
    this.alpha = alpha
    textSize = size
    typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
}

private fun Canvas.textFit(text: String, x: Float, y: Float, p: Paint, maxWidth: Float, center: Boolean = false) {
    val s = TextUtils.ellipsize(text, android.text.TextPaint(p), maxWidth, TextUtils.TruncateAt.END).toString()
    val left = if (center) x - p.measureText(s) / 2f else x
    drawText(s, left, y, p)
}

private fun Canvas.drawCover(bmp: Bitmap?, rect: RectF, circle: Boolean, radius: Float) {
    val path = Path().apply {
        if (circle) addOval(rect, Path.Direction.CW) else addRoundRect(rect, radius, radius, Path.Direction.CW)
    }
    save()
    clipPath(path)
    if (bmp != null) {
        // center-crop ke persegi
        val side = minOf(bmp.width, bmp.height)
        val src = android.graphics.Rect((bmp.width - side) / 2, (bmp.height - side) / 2, (bmp.width + side) / 2, (bmp.height + side) / 2)
        drawBitmap(bmp, src, rect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    } else {
        drawRect(rect, Paint().apply { color = AColor.argb(40, 128, 128, 128) })
    }
    restore()
}

/**
 * Ikon launcher yang dipilih, digambar dari lapisan yang sama dengan ikon adaptif (latar + gambar depan, diperbesar
 * 1,5x karena kanvas adaptif 108dp hanya menampilkan 72dp), dipotong squircle, dengan garis tepi tipis.
 */
private fun Canvas.drawAppIcon(context: Context, icon: AppIcon, rect: RectF, strokeColor: Int) {
    val radius = rect.width() * 0.3f
    val path = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
    save()
    clipPath(path)
    drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = icon.bg.toInt() })
    androidx.core.content.ContextCompat.getDrawable(context, icon.fg)?.mutate()?.let { d ->
        val grow = rect.width() * 0.25f
        d.setBounds(
            (rect.left - grow).toInt(), (rect.top - grow).toInt(),
            (rect.right + grow).toInt(), (rect.bottom + grow).toInt(),
        )
        d.draw(this)
    }
    restore()
    drawPath(
        path,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = strokeColor
        },
    )
}

private suspend fun renderRekap(context: Context, data: RekapData): Bitmap {
    val songThumbs = data.topSongs.map { loadBitmap(context, it.thumbnail, 300) }
    val artistThumbs = data.topArtists.map { loadBitmap(context, it.thumbnail, 400) }

    val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val dark = data.dark
    // Terang: putih bersih + kartu abu muda. Gelap: arang berlapis + kartu lebih terang dari latar, supaya tidak menyatu.
    val white = if (dark) 0xFFF5F5F7.toInt() else 0xFF0A0A0B.toInt()   // warna teks utama
    val tileFill = if (dark) 0xFF1C1D21.toInt() else 0xFFF2F3F6.toInt()
    val tileStroke = if (dark) AColor.argb(36, 255, 255, 255) else AColor.argb(20, 0, 0, 0)

    // Latar: gradasi tipis + kilau lembut di kanan atas.
    c.drawRect(
        0f, 0f, W.toFloat(), H.toFloat(),
        Paint().apply {
            shader = LinearGradient(
                0f, 0f, W * 0.2f, H.toFloat(),
                if (dark) intArrayOf(0xFF141518.toInt(), 0xFF0B0B0D.toInt(), 0xFF050506.toInt())
                else intArrayOf(0xFFFFFFFF.toInt(), 0xFFFAFBFD.toInt(), 0xFFF3F5FA.toInt()),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP,
            )
        },
    )
    c.drawRect(
        0f, 0f, W.toFloat(), H.toFloat(),
        Paint().apply {
            shader = RadialGradient(
                W * 0.85f, H * 0.06f, W * 0.7f,
                if (dark) AColor.argb(22, 255, 255, 255) else AColor.argb(60, 138, 180, 255),
                AColor.TRANSPARENT, Shader.TileMode.CLAMP,
            )
        },
    )

    val innerW = W - PAD * 2
    var y = 150f
    c.drawText("OLYUNO · ${t("Recap").uppercase()}", PAD, y, paint(white, 34f, bold = true, alpha = 215))
    y += 56f
    c.textFit(data.periodLabel, PAD, y, paint(white, 40f, alpha = 200), innerW)

    // Menit besar
    y += 250f
    c.drawText(number(data.minutes), PAD, y, paint(white, 230f, bold = true))
    y += 64f
    c.drawText(t("menit mendengarkan"), PAD, y, paint(white, 46f, alpha = 230))

    // Tiga angka
    y += 70f
    val tileW = (innerW - 2 * 24f) / 3f
    val tileH = 170f
    val tiles = listOf(
        t("Lagu") to number(data.songs.toLong()),
        t("Hari aktif") to number(data.activeDays.toLong()),
        t("Streak terpanjang") to t("%d hari", data.longestStreak),
    )
    tiles.forEachIndexed { i, (label, value) ->
        val left = PAD + i * (tileW + 24f)
        val tile = RectF(left, y, left + tileW, y + tileH)
        c.drawRoundRect(tile, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tileFill })
        c.drawRoundRect(tile, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = tileStroke })
        c.textFit(label, left + 28f, y + 56f, paint(white, 28f, alpha = 205), tileW - 56f)
        c.textFit(value, left + 28f, y + 126f, paint(white, 50f, bold = true), tileW - 56f)
    }
    y += tileH + 90f

    // Lagu teratas
    if (data.topSongs.isNotEmpty()) {
        c.drawText(t("Lagu teratas"), PAD, y, paint(white, 36f, alpha = 215))
        y += 36f
        val rowH = 150f
        data.topSongs.forEachIndexed { i, e ->
            val top = y + i * (rowH + 22f)
            c.drawText("${i + 1}", PAD, top + rowH / 2f + 18f, paint(white, 48f, bold = true, alpha = 170))
            val rect = RectF(PAD + 70f, top, PAD + 70f + rowH, top + rowH)
            c.drawCover(songThumbs.getOrNull(i), rect, circle = false, radius = 24f)
            val tx = rect.right + 32f
            val tw = W - PAD - tx
            c.textFit(e.title, tx, top + rowH / 2f - 4f, paint(white, 42f, bold = true), tw)
            e.subtitle?.let { c.textFit(it, tx, top + rowH / 2f + 46f, paint(white, 32f, alpha = 200), tw) }
        }
        y += data.topSongs.size * (rowH + 22f) + 56f
    }

    // Artis teratas
    if (data.topArtists.isNotEmpty()) {
        c.drawText(t("Artis teratas"), PAD, y, paint(white, 36f, alpha = 215))
        y += 40f
        val col = innerW / 3f
        val d = 200f
        data.topArtists.forEachIndexed { i, e ->
            val cx = PAD + col * i + col / 2f
            c.drawCover(artistThumbs.getOrNull(i), RectF(cx - d / 2, y, cx + d / 2, y + d), circle = true, radius = 0f)
            c.textFit(e.title, cx, y + d + 52f, paint(white, 34f, bold = true), col - 20f, center = true)
        }
    }

    // Penutup: logo ikon aplikasi yang dipilih (sama dengan logo di dalam app) di kiri nama Olyuno.
    val logo = RectF(PAD, H - 142f, PAD + 88f, H - 54f)
    c.drawAppIcon(context, AppIcons.selected, logo, tileStroke)
    val footX = logo.right + 24f
    c.drawText("Olyuno", footX, H - 110f, paint(white, 44f, bold = true))
    c.drawText(t("Pemutar musik Android"), footX, H - 62f, paint(white, 30f, alpha = 190))
    return bmp
}
