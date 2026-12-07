package app.tunes.ui

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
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
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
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

/** Model matting IS-Net (ONNX) di `assets/poster_cutout.onnx`. Bila file tidak ada, dipakai ML Kit sebagai cadangan. */
private const val CUTOUT_ASSET = "poster_cutout.onnx"
private const val CUTOUT_SIZE = 1024

private object Cutout {
    private var env: OrtEnvironment? = null
    private var session: OrtSession? = null

    /** Sesi dibuat sekali lalu dipakai ulang. Null = model tidak ada atau gagal dimuat. */
    @Synchronized
    fun get(context: Context): Pair<OrtEnvironment, OrtSession>? {
        val e = env; val s = session
        if (e != null && s != null) return e to s
        val assetLen = runCatching { context.assets.openFd(CUTOUT_ASSET).use { it.length } }.getOrNull()
            ?: return null
        val file = File(context.filesDir, CUTOUT_ASSET)
        if (!file.exists() || file.length() != assetLen) {
            val tmp = File(context.filesDir, "$CUTOUT_ASSET.tmp")
            context.assets.open(CUTOUT_ASSET).use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
            tmp.renameTo(file)
        }
        val ne = OrtEnvironment.getEnvironment()
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(4)
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        }
        val ns = ne.createSession(file.absolutePath, opts)
        env = ne; session = ns
        return ne to ns
    }
}

/** Potong latar dengan model ONNX: mask 1024px dinaikkan ke ukuran foto, tepinya dihaluskan lalu jadi alpha. */
private fun cutWithModel(env: OrtEnvironment, session: OrtSession, src: Bitmap): Bitmap {
    val n = CUTOUT_SIZE
    val plane = n * n
    val scaled = Bitmap.createScaledBitmap(src, n, n, true)
    val px = IntArray(plane)
    scaled.getPixels(px, 0, n, 0, 0, n, n)
    if (scaled !== src) scaled.recycle()
    val input = ByteBuffer.allocateDirect(4 * 3 * plane).order(ByteOrder.nativeOrder()).asFloatBuffer()
    for (i in 0 until plane) {
        val c = px[i]
        input.put(i, ((c shr 16) and 0xFF) / 255f - 0.485f)
        input.put(plane + i, ((c shr 8) and 0xFF) / 255f - 0.456f)
        input.put(2 * plane + i, (c and 0xFF) / 255f - 0.406f)
    }
    val m = FloatArray(plane)
    OnnxTensor.createTensor(env, input, longArrayOf(1, 3, n.toLong(), n.toLong())).use { t ->
        session.run(mapOf(session.inputNames.first() to t)).use { res ->
            (res[0] as OnnxTensor).floatBuffer.get(m, 0, plane)
        }
    }
    var lo = Float.MAX_VALUE; var hi = -Float.MAX_VALUE
    for (v in m) { if (v < lo) lo = v; if (v > hi) hi = v }
    val range = (hi - lo).coerceAtLeast(1e-6f)
    val maskPx = IntArray(plane)
    for (i in 0 until plane) {
        val a = ((m[i] - lo) / range * 255f + 0.5f).toInt().coerceIn(0, 255)
        maskPx[i] = (a shl 24) or 0xFFFFFF
    }
    val mask = Bitmap.createBitmap(maskPx, n, n, Bitmap.Config.ARGB_8888)
    val big = Bitmap.createScaledBitmap(mask, src.width, src.height, true)
    mask.recycle()
    val w = src.width; val h = src.height
    val sp = IntArray(w * h); src.getPixels(sp, 0, w, 0, 0, w, h)
    val mp = IntArray(w * h); big.getPixels(mp, 0, w, 0, 0, w, h)
    if (big !== mask) big.recycle()
    for (i in sp.indices) {
        // Kurva halus: buang bercak redup di latar, pertegas bagian dalam, tepi tetap lembut.
        val t = (((mp[i] ushr 24) / 255f - 0.12f) / 0.76f).coerceIn(0f, 1f)
        val a = (t * t * (3f - 2f * t) * 255f + 0.5f).toInt()
        sp[i] = (a shl 24) or (sp[i] and 0xFFFFFF)
    }
    return Bitmap.createBitmap(sp, w, h, Bitmap.Config.ARGB_8888)
}

/**
 * Baca foto lalu potong latarnya: model ONNX di perangkat, cadangan ML Kit Subject Segmentation (foto tidak dikirim ke server).
 * Bila segmentasi gagal (model belum terunduh, tanpa Play Services) foto dipakai apa adanya. Null = foto tidak terbaca.
 */
internal suspend fun loadPosterPhoto(context: Context, uri: Uri): PhotoLoad? = withContext(Dispatchers.Default) {
    val src = decodePhoto(context, uri) ?: return@withContext null
    // Utama: model ONNX di perangkat (presisi, tidak bergantung Play Services).
    try {
        val ort = Cutout.get(context)
        if (ort != null) {
            val fg = cutWithModel(ort.first, ort.second, src)
            return@withContext PhotoLoad(trimTransparent(fg), true)
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Throwable) {
        // lanjut ke cadangan ML Kit
    }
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
