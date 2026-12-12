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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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

/**
 * Bitmap yang diburamkan (r216): Gaussian blur sungguhan (3x box blur per sumbu, tepi dijepit) di ukuran kerja kecil,
 * lalu dibesarkan halus. Tidak ada kotak/pola bergaris, jalan di semua versi Android, dan ikut tersimpan di hasil.
 */
internal fun blurBitmap(src: Bitmap, amount: Float): Bitmap {
    if (amount <= 0f) return src
    val sc = minOf(1f, 400f / maxOf(src.width, src.height))
    val w = maxOf(8, Math.round(src.width * sc))
    val h = maxOf(8, Math.round(src.height * sc))
    val small = Bitmap.createScaledBitmap(src, w, h, true)
    val px = IntArray(w * h)
    small.getPixels(px, 0, w, 0, 0, w, h)
    val r = maxOf(1, Math.round(amount / 100f * 0.075f * maxOf(w, h)))
    val tmp = IntArray(w * h)
    val ch = IntArray(w * h)
    var outPx = IntArray(w * h)
    for (shift in intArrayOf(24, 16, 8, 0)) {
        for (i in px.indices) ch[i] = (px[i] ushr shift) and 255
        repeat(3) {
            boxBlurH(ch, tmp, w, h, r)
            boxBlurV(tmp, ch, w, h, r)
        }
        for (i in outPx.indices) outPx[i] = outPx[i] or (ch[i].coerceIn(0, 255) shl shift)
    }
    val blurred = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    blurred.setPixels(outPx, 0, w, 0, 0, w, h)
    if (small !== src) small.recycle()
    val big = Bitmap.createScaledBitmap(blurred, src.width, src.height, true)
    if (big !== blurred) blurred.recycle()
    return big
}

private fun boxBlurH(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
    val d = 2 * r + 1
    for (y in 0 until h) {
        val row = y * w
        var sum = src[row] * (r + 1)
        for (i in 1..r) sum += src[row + minOf(i, w - 1)]
        for (x in 0 until w) {
            dst[row + x] = (sum + d / 2) / d
            sum += src[row + minOf(x + r + 1, w - 1)] - src[row + maxOf(x - r, 0)]
        }
    }
}

private fun boxBlurV(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
    val d = 2 * r + 1
    for (x in 0 until w) {
        var sum = src[x] * (r + 1)
        for (i in 1..r) sum += src[minOf(i, h - 1) * w + x]
        for (y in 0 until h) {
            dst[y * w + x] = (sum + d / 2) / d
            sum += src[minOf(y + r + 1, h - 1) * w + x] - src[maxOf(y - r, 0) * w + x]
        }
    }
}

/** Pelebaran area [a] sejauh 1 piksel ke segala arah (kotak 3x3). */
private fun dilate(a: BooleanArray, w: Int, h: Int): BooleanArray {
    val t = BooleanArray(a.size)
    val o = BooleanArray(a.size)
    for (y in 0 until h) for (x in 0 until w) { val i = y * w + x; t[i] = a[i] || (x > 0 && a[i - 1]) || (x < w - 1 && a[i + 1]) }
    for (y in 0 until h) for (x in 0 until w) { val i = y * w + x; o[i] = t[i] || (y > 0 && t[i - w]) || (y < h - 1 && t[i + w]) }
    return o
}

/**
 * Latar tanpa objek: area objek ([cut], dilebarkan sedikit) diisi warna sekitarnya dengan metode pull-push di ukuran kecil,
 * lalu dicampur lembut ke foto asli. Null = tidak ada yang perlu diisi atau gagal (latar memakai foto utuh).
 */
internal fun inpaintBackground(src: Bitmap, cut: Bitmap): Bitmap? {
    val sc = 160f / maxOf(src.width, src.height)
    val w = maxOf(4, Math.round(src.width * sc))
    val h = maxOf(4, Math.round(src.height * sc))
    val n = w * h
    val sPx = IntArray(n)
    Bitmap.createScaledBitmap(src, w, h, true).getPixels(sPx, 0, w, 0, 0, w, h)
    val cPx = IntArray(n)
    Bitmap.createScaledBitmap(cut, w, h, true).getPixels(cPx, 0, w, 0, 0, w, h)
    var hole = BooleanArray(n) { (cPx[it] ushr 24) > 16 }
    repeat(3) { hole = dilate(hole, w, h) }
    val holes = hole.count { it }
    if (holes == 0 || holes == n) return null
    // Piramida: warna berbobot (bobot 1 = piksel foto yang dikenal, 0 = lubang), tiap tingkat rata-rata 2x2.
    val lc = ArrayList<FloatArray>()
    val lw = ArrayList<FloatArray>()
    val dw = ArrayList<Int>()
    val dh = ArrayList<Int>()
    val c0 = FloatArray(n * 3)
    val w0 = FloatArray(n)
    for (i in 0 until n) if (!hole[i]) {
        w0[i] = 1f
        c0[i * 3] = ((sPx[i] shr 16) and 255) / 255f
        c0[i * 3 + 1] = ((sPx[i] shr 8) and 255) / 255f
        c0[i * 3 + 2] = (sPx[i] and 255) / 255f
    }
    lc.add(c0); lw.add(w0); dw.add(w); dh.add(h)
    var cw = w
    var ch = h
    while (cw > 1 || ch > 1) {
        val nw = (cw + 1) / 2
        val nh = (ch + 1) / 2
        val pc = lc.last()
        val pw = lw.last()
        val nc = FloatArray(nw * nh * 3)
        val nwt = FloatArray(nw * nh)
        for (y in 0 until ch) for (x in 0 until cw) {
            val si = y * cw + x
            val di = (y / 2) * nw + x / 2
            nwt[di] += pw[si] * 0.25f
            nc[di * 3] += pc[si * 3] * 0.25f
            nc[di * 3 + 1] += pc[si * 3 + 1] * 0.25f
            nc[di * 3 + 2] += pc[si * 3 + 2] * 0.25f
        }
        lc.add(nc); lw.add(nwt); dw.add(nw); dh.add(nh)
        cw = nw; ch = nh
    }
    val top = lc.size - 1
    val tw = lw[top][0].coerceAtLeast(1e-4f)
    var f = floatArrayOf(lc[top][0] / tw, lc[top][1] / tw, lc[top][2] / tw)
    var fw = 1
    var fh = 1
    for (l in top - 1 downTo 0) {
        val lwid = dw[l]
        val lhei = dh[l]
        val c = lc[l]
        val wt = lw[l]
        val nf = FloatArray(lwid * lhei * 3)
        for (y in 0 until lhei) for (x in 0 until lwid) {
            val u = (x + 0.5f) / 2f - 0.5f
            val v = (y + 0.5f) / 2f - 0.5f
            val x0 = Math.floor(u.toDouble()).toInt()
            val y0 = Math.floor(v.toDouble()).toInt()
            val fx = u - x0
            val fy = v - y0
            val xa = x0.coerceIn(0, fw - 1); val xb = (x0 + 1).coerceIn(0, fw - 1)
            val ya = y0.coerceIn(0, fh - 1); val yb = (y0 + 1).coerceIn(0, fh - 1)
            val i = y * lwid + x
            val k = wt[i].coerceAtMost(1f)
            for (ci in 0 until 3) {
                val up = (f[(ya * fw + xa) * 3 + ci] * (1 - fx) + f[(ya * fw + xb) * 3 + ci] * fx) * (1 - fy) +
                    (f[(yb * fw + xa) * 3 + ci] * (1 - fx) + f[(yb * fw + xb) * 3 + ci] * fx) * fy
                nf[i * 3 + ci] = c[i * 3 + ci] + (1f - k) * up
            }
        }
        f = nf; fw = lwid; fh = lhei
    }
    val fillPx = IntArray(n)
    val maskPx = IntArray(n)
    for (i in 0 until n) {
        val r = (f[i * 3] * 255f + 0.5f).toInt().coerceIn(0, 255)
        val g = (f[i * 3 + 1] * 255f + 0.5f).toInt().coerceIn(0, 255)
        val b = (f[i * 3 + 2] * 255f + 0.5f).toInt().coerceIn(0, 255)
        fillPx[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        maskPx[i] = if (hole[i]) 0xFFFFFFFF.toInt() else 0
    }
    val bw = src.width
    val bh = src.height
    val fillBig = Bitmap.createScaledBitmap(Bitmap.createBitmap(fillPx, w, h, Bitmap.Config.ARGB_8888), bw, bh, true)
    val maskBig = Bitmap.createScaledBitmap(Bitmap.createBitmap(maskPx, w, h, Bitmap.Config.ARGB_8888), bw, bh, true)
    val sp = IntArray(bw * bh); src.getPixels(sp, 0, bw, 0, 0, bw, bh)
    val fp = IntArray(bw * bh); fillBig.getPixels(fp, 0, bw, 0, 0, bw, bh)
    val mp = IntArray(bw * bh); maskBig.getPixels(mp, 0, bw, 0, 0, bw, bh)
    for (i in sp.indices) {
        val m = mp[i] ushr 24
        if (m == 0) continue
        val s0 = sp[i]
        val f0 = fp[i]
        val r = (((s0 shr 16) and 255) * (255 - m) + ((f0 shr 16) and 255) * m) / 255
        val g = (((s0 shr 8) and 255) * (255 - m) + ((f0 shr 8) and 255) * m) / 255
        val b = ((s0 and 255) * (255 - m) + (f0 and 255) * m) / 255
        sp[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
    return Bitmap.createBitmap(sp, bw, bh, Bitmap.Config.ARGB_8888)
}

/** Bagian foto yang ikut bergeser saat editor digeser: keduanya, hanya latar foto, atau hanya objek potongan. */
internal enum class PhotoPan { All, Bg, Fg }

/**
 * Foto opsional di poster. [bitmap] = foto utuh (latarnya tetap ada) dan jadi lapisan di belakang kartu; [cut] = objek hasil potong
 * (ukuran sama dengan [bitmap]) yang digambar paling depan. [s] = zoom (persen, 100 = pas menutup poster). [bgX]/[fgX] = geseran
 * kiri-kanan (persen lebar poster). Foto tidak bisa digeser sendiri; yang digeser adalah editornya ([photoPan]).
 */
internal class PosterPhoto(val bitmap: Bitmap) {
    var cut by mutableStateOf<Bitmap?>(null)
    /** Foto tanpa objek potongan (areanya diisi warna sekitar) untuk lapisan latar, supaya objek tidak muncul dua kali. Null = pakai [bitmap]. */
    var bgFill by mutableStateOf<Bitmap?>(null)
    var cutting by mutableStateOf(true)
    var progress by mutableFloatStateOf(0f)
    /** Pekerjaan potong yang sedang jalan (untuk tombol Batal di modal). */
    var cutJob: kotlinx.coroutines.Job? = null
    var s by mutableFloatStateOf(100f)
    /** Keburaman latar foto 0..100 (objek potongan tetap tajam). */
    var blur by mutableFloatStateOf(18f)
    /** Gelapkan latar foto 0..70 persen (objek potongan tidak ikut). */
    var dim by mutableFloatStateOf(0f)
    var bgX by mutableFloatStateOf(0f)
    var fgX by mutableFloatStateOf(0f)
    var pan by mutableStateOf(PhotoPan.All)

    private fun cover(pw: Float, ph: Float) = maxOf(pw / bitmap.width, ph / bitmap.height) * s / 100f

    /** Batas geser latar foto (persen lebar poster) supaya tepi foto tidak terbuka. */
    fun bgLimit(pw: Float, ph: Float): Float = maxOf(0f, (bitmap.width * cover(pw, ph) - pw) / 2f / pw * 100f)
    fun bgOffset(pw: Float, ph: Float): Float = bgX.coerceIn(-bgLimit(pw, ph), bgLimit(pw, ph))
    fun fgOffset(): Float = fgX.coerceIn(-FG_LIMIT, FG_LIMIT)

    /** Geser editor sebesar [dx] persen lebar poster sesuai [pan]. */
    fun panBy(dx: Float, pw: Float, ph: Float) {
        val lim = bgLimit(pw, ph)
        when (pan) {
            PhotoPan.All -> {
                val nb = (bgOffset(pw, ph) + dx).coerceIn(-lim, lim)
                val moved = nb - bgOffset(pw, ph)
                bgX = nb
                fgX = (fgOffset() + moved).coerceIn(-FG_LIMIT, FG_LIMIT)
            }
            PhotoPan.Bg -> bgX = (bgOffset(pw, ph) + dx).coerceIn(-lim, lim)
            PhotoPan.Fg -> fgX = (fgOffset() + dx).coerceIn(-FG_LIMIT, FG_LIMIT)
        }
    }

    fun centerAll() { bgX = 0f; fgX = 0f }

    private companion object { const val FG_LIMIT = 30f }
}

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
private fun cutWithModel(env: OrtEnvironment, session: OrtSession, src: Bitmap, onProgress: (Float) -> Unit, running: (Boolean) -> Unit): Bitmap {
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
    onProgress(0.3f)
    running(true)
    OnnxTensor.createTensor(env, input, longArrayOf(1, 3, n.toLong(), n.toLong())).use { t ->
        session.run(mapOf(session.inputNames.first() to t)).use { res ->
            (res[0] as OnnxTensor).floatBuffer.get(m, 0, plane)
        }
    }
    running(false)
    onProgress(0.85f)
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
    val w = src.width; val h = src.height
    val sp = IntArray(w * h); src.getPixels(sp, 0, w, 0, 0, w, h)
    val mp = IntArray(w * h); big.getPixels(mp, 0, w, 0, 0, w, h)
    big.recycle()
    if (big !== mask) mask.recycle()
    for (i in sp.indices) {
        // Kurva halus: buang bercak redup di latar, pertegas bagian dalam, tepi tetap lembut.
        val t = (((mp[i] ushr 24) / 255f - 0.12f) / 0.76f).coerceIn(0f, 1f)
        val a = (t * t * (3f - 2f * t) * 255f + 0.5f).toInt()
        sp[i] = (a shl 24) or (sp[i] and 0xFFFFFF)
    }
    return Bitmap.createBitmap(sp, w, h, Bitmap.Config.ARGB_8888)
}

/** Baca foto dari [uri] (orientasi EXIF dihormati). Null = foto tidak terbaca. Foto langsung bisa ditampilkan sebelum dipotong. */
internal suspend fun readPosterPhoto(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.Default) { decodePhoto(context, uri) }

/**
 * Potong objek dari [src] (ukuran hasil sama dengan [src], latar jadi transparan): model ONNX di perangkat, cadangan ML Kit Subject
 * Segmentation (foto tidak dikirim ke server). [onProgress] 0..1 dipanggil per tahap; saat model berjalan nilainya naik pelan
 * supaya persen terus bergerak. Null = pemotongan gagal, foto tetap dipakai utuh.
 */
internal suspend fun cutPosterPhoto(context: Context, src: Bitmap, onProgress: (Float) -> Unit): Bitmap? = withContext(Dispatchers.Default) {
    onProgress(0.05f)
    var running = false
    var floor = 0.05f
    val report: (Float) -> Unit = { floor = it; onProgress(it) }
    kotlinx.coroutines.coroutineScope {
        val ticker = launch {
            var cur = 0f
            while (true) {
                delay(120)
                if (running && floor < 0.82f) {
                    cur = maxOf(cur, floor)
                    cur += (0.82f - cur) * 0.05f
                    onProgress(cur)
                }
            }
        }
        try {
            try {
                val ort = Cutout.get(context)
                report(0.15f)
                if (ort != null) {
                    val fg = cutWithModel(ort.first, ort.second, src, report) { running = it }
                    report(1f)
                    return@coroutineScope fg
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                // lanjut ke cadangan ML Kit
            }
            running = true
            try {
                val segmenter = SubjectSegmentation.getClient(SubjectSegmenterOptions.Builder().enableForegroundBitmap().build())
                try {
                    val result = segmenter.process(InputImage.fromBitmap(src, 0)).awaitTask()
                    val raw = result.foregroundBitmap
                    report(1f)
                    if (raw != null && (raw.width != src.width || raw.height != src.height)) Bitmap.createScaledBitmap(raw, src.width, src.height, true) else raw
                } finally {
                    segmenter.close()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        } finally {
            ticker.cancel()
        }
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
