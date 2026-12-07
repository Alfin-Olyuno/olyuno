package app.tunes.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color as AColor
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Foto opsional di poster. [s] = lebar foto (persen lebar poster), [x]/[y] = titik tengah (persen). Batas bawah ukuran = [s0]. */
internal class PosterPhoto(val bitmap: Bitmap) {
    var x by mutableFloatStateOf(60f)
    var y by mutableFloatStateOf(55f)
    var s by mutableFloatStateOf(80f)
    var s0 by mutableFloatStateOf(80f)
    var rot by mutableFloatStateOf(0f)
    var flip by mutableStateOf(false)
    /** Garis tepi putih 0..8 dan bayangan 0..30 (relatif ke lebar foto, jadi sama di preview dan hasil simpan). */
    var stroke by mutableFloatStateOf(0f)
    var shadow by mutableFloatStateOf(14f)
    var behind by mutableStateOf(false)
}

/** Hasil [loadPosterPhoto]: foto sudah dipotong latarnya, atau dipakai apa adanya bila pemotongan gagal ([cut] false). */
internal class PhotoLoad(val bitmap: Bitmap, val cut: Boolean)

private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { c ->
    addOnSuccessListener { c.resume(it) }
    addOnFailureListener { c.resumeWithException(it) }
}

/** Baca foto dari [uri] (sisi terpanjang maks 1024, orientasi EXIF dihormati). Semua di perangkat. */
private fun decodePhoto(context: Context, uri: Uri): Bitmap? {
    val cr = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1024) sample *= 2
    val raw = cr.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: return null
    val orient = runCatching {
        cr.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
    }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
    val m = Matrix()
    when (orient) {
        ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
    }
    val scale = 1024f / maxOf(raw.width, raw.height)
    if (scale < 1f) m.postScale(scale, scale)
    return if (m.isIdentity) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
}

/** Pangkas piksel transparan di tepi supaya ukuran foto mengikuti subjeknya. */
private fun trimTransparent(src: Bitmap): Bitmap {
    val w = src.width
    val h = src.height
    val px = IntArray(w * h)
    src.getPixels(px, 0, w, 0, 0, w, h)
    var l = w; var t = h; var r = -1; var b = -1
    for (yy in 0 until h) for (xx in 0 until w) {
        if ((px[yy * w + xx] ushr 24) > 8) {
            if (xx < l) l = xx
            if (xx > r) r = xx
            if (yy < t) t = yy
            if (yy > b) b = yy
        }
    }
    if (r < l || b < t) return src
    return Bitmap.createBitmap(src, l, t, r - l + 1, b - t + 1)
}

/**
 * Baca foto lalu potong latarnya dengan ML Kit Subject Segmentation (di perangkat; foto tidak dikirim ke server).
 * Bila segmentasi gagal (model belum terunduh, tanpa Play Services) foto dipakai apa adanya. Null = foto tidak terbaca.
 */
internal suspend fun loadPosterPhoto(context: Context, uri: Uri): PhotoLoad? = withContext(Dispatchers.Default) {
    val src = decodePhoto(context, uri) ?: return@withContext null
    try {
        val segmenter = SubjectSegmentation.getClient(SubjectSegmenterOptions.Builder().enableForegroundBitmap().build())
        try {
            val result = segmenter.process(InputImage.fromBitmap(src, 0)).awaitTask()
            val fg = result.foregroundBitmap ?: return@withContext PhotoLoad(src, false)
            PhotoLoad(trimTransparent(fg), true)
        } finally {
            segmenter.close()
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        PhotoLoad(src, false)
    }
}

/**
 * Foto + garis tepi putih + bayangan jadi satu bitmap (dengan ruang kosong di tepi). Ukuran garis dan bayangan
 * relatif ke lebar foto, jadi perubahan ukuran foto cukup menskala bitmap ini.
 */
internal fun renderPhotoComposite(src: Bitmap, stroke: Float, shadow: Float): Bitmap {
    val strokePx = stroke / 200f * src.width
    val blurPx = shadow / 400f * src.width
    val offY = blurPx * 0.5f
    val pad = Math.ceil((strokePx + blurPx * 1.6f + offY).toDouble()).toInt() + 2
    val out = Bitmap.createBitmap(src.width + pad * 2, src.height + pad * 2, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    if (shadow > 0f) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AColor.argb(0xB3, 0, 0, 0)
            maskFilter = BlurMaskFilter(maxOf(blurPx, 1f), BlurMaskFilter.Blur.NORMAL)
        }
        // Bayangan dari bentuk foto + garis tepinya.
        val silhouette = Bitmap.createBitmap(src.width + pad * 2, src.height + pad * 2, Bitmap.Config.ARGB_8888)
        drawOutlined(Canvas(silhouette), src, pad.toFloat(), strokePx)
        c.drawBitmap(silhouette.extractAlpha(), 0f, offY, p)
        silhouette.recycle()
    }
    drawOutlined(c, src, pad.toFloat(), strokePx)
    return out
}

private fun drawOutlined(c: Canvas, src: Bitmap, pad: Float, strokePx: Float) {
    if (strokePx > 0.5f) {
        val white = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(AColor.WHITE, PorterDuff.Mode.SRC_IN)
        }
        val steps = 24
        for (i in 0 until steps) {
            val a = 2.0 * PI * i / steps
            c.drawBitmap(src, pad + (strokePx * cos(a)).toFloat(), pad + (strokePx * sin(a)).toFloat(), white)
        }
    }
    c.drawBitmap(src, pad, pad, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
}
