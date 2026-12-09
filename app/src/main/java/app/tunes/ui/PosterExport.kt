package app.tunes.ui

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ProvideTextStyle
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Bahan siap pakai untuk render hasil simpan: sampul sudah didekode dan foto sudah punya garis tepi + bayangan, jadi tidak ada yang dimuat saat render. */
internal class PosterExport(val art: Map<String, Bitmap>, val photoComp: Bitmap?, val lightPhase: androidx.compose.runtime.State<Float>? = null)

internal enum class PosterSave { Gallery, AppFolder, Failed }

/** Lebar hasil simpan (px). Tinggi mengikuti format: Story 1080x1920, Feed 1080x1350, Kotak 1080x1080. */
private const val EXPORT_W = 1080
private const val EXPORT_DENSITY = 3f

private fun Context.activity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

/**
 * Render poster ke PNG 1080 px lalu simpan ke Galeri (Pictures/Olyuno, Android 10+ tanpa izin).
 * Android 9 ke bawah: disimpan di folder aplikasi (tanpa izin penyimpanan).
 */
internal suspend fun savePosterPng(
    context: Context,
    state: PosterState,
    scheme: ColorScheme,
    typo: Typography,
    textStyle: TextStyle,
    name: String,
): PosterSave {
    val bmp = renderPosterBitmap(context, state, scheme, typo, textStyle) ?: return PosterSave.Failed
    val r = withContext(Dispatchers.IO) { writePosterPng(context.applicationContext, bmp) }
    if (r != PosterSave.Failed) PosterGallery.add(context.applicationContext, name, bmp)
    return r
}

private suspend fun renderPosterBitmap(
    context: Context,
    state: PosterState,
    scheme: ColorScheme,
    typo: Typography,
    textStyle: TextStyle,
): Bitmap? = withPosterLayer(context, state, scheme, typo, textStyle, null) { captureLayer(it) }

/** Ambil gambar dari layer (dicoba sampai 2 detik, karena layer baru terisi setelah bingkai pertama tergambar). */
private suspend fun captureLayer(layer: GraphicsLayer): Bitmap? {
    for (i in 0 until 20) {
        delay(100)
        if (layer.size == IntSize.Zero) continue
        val out = runCatching { layer.toImageBitmap().asAndroidBitmap() }.getOrNull()
        if (out != null) return out
    }
    return null
}

/**
 * Pasang poster ukuran asli (1080 px) di belakang isi layar, jalankan [block] dengan layer-nya, lalu lepas lagi.
 * [phase] != null = cahaya kartu dikendalikan dari luar (0..1) untuk Foto live; null = tanpa cahaya (PNG).
 */
private suspend fun <T> withPosterLayer(
    context: Context,
    state: PosterState,
    scheme: ColorScheme,
    typo: Typography,
    textStyle: TextStyle,
    phase: androidx.compose.runtime.State<Float>?,
    block: suspend (GraphicsLayer) -> T?,
): T? {
    val activity = context.activity() ?: return null
    val loader = Coil.imageLoader(context)
    val art = HashMap<String, Bitmap>()
    for (c in state.cards) {
        val url = c.song.thumbnail ?: continue
        if (url in art) continue
        val req = ImageRequest.Builder(context).data(url).allowHardware(false).size(900).build()
        ((loader.execute(req) as? SuccessResult)?.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap?.let { art[url] = it }
    }
    val photoComp = state.photo?.let { p ->
        withContext(Dispatchers.Default) { renderPhotoComposite(p.bitmap, p.stroke, p.shadow) }
    }
    val ex = PosterExport(art, photoComp, phase)
    val wDp = EXPORT_W / EXPORT_DENSITY
    val hDp = wDp / state.format.ratio
    val hPx = Math.round(hDp * EXPORT_DENSITY)
    val holder = arrayOfNulls<GraphicsLayer>(1)
    val ready = CompletableDeferred<Unit>()
    val view = ComposeView(activity).apply {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(EXPORT_DENSITY, 1f)) {
                MaterialTheme(colorScheme = scheme, typography = typo) {
                    ProvideTextStyle(textStyle) {
                        val layer = rememberGraphicsLayer()
                        Box(
                            Modifier
                                .size(wDp.dp, hDp.dp)
                                .drawWithContent {
                                    layer.record { this@drawWithContent.drawContent() }
                                    drawLayer(layer)
                                },
                        ) { PosterCanvas(state, wDp.dp, hDp.dp, editing = false, export = ex) }
                        LaunchedEffect(Unit) { holder[0] = layer; ready.complete(Unit) }
                    }
                }
            }
        }
    }
    val decor = activity.window.decorView as ViewGroup
    // Di belakang isi layar (tidak terlihat), ukuran asli 1080 px supaya hasilnya tajam di perangkat apa pun.
    decor.addView(view, 0, FrameLayout.LayoutParams(EXPORT_W, hPx))
    try {
        withTimeoutOrNull(5000) { ready.await() } ?: return null
        val layer = holder[0] ?: return null
        return block(layer)
    } finally {
        decor.removeView(view)
    }
}

// ---------- Foto live (r89): Motion Photo = JPEG + video MP4 pendek di belakangnya ----------

/** Lebar video (px); tinggi mengikuti format dan selalu genap (720x1280, 720x900, 720x720). */
private const val LIVE_W = 720
private const val LIVE_FPS = 24
/** Satu putaran cahaya = 4 detik, sama dengan tampilan editor, jadi video bisa diulang mulus. */
private const val LIVE_FRAMES = 96

/**
 * Render Foto live: gambar diam (tanpa cahaya) + video satu putaran cahaya, digabung jadi satu file JPEG Motion Photo
 * (metadata XMP Google, video ditempel di akhir file). Muncul sebagai foto gerak di Google Foto dan galeri yang mendukung.
 */
internal suspend fun savePosterLive(
    context: Context,
    state: PosterState,
    scheme: ColorScheme,
    typo: Typography,
    textStyle: TextStyle,
    name: String,
): PosterSave {
    var thumb: Bitmap? = null
    val phase = androidx.compose.runtime.mutableFloatStateOf(0.9f)
    val app = context.applicationContext
    val file = java.io.File(app.cacheDir, "olyuno-live-" + System.currentTimeMillis() + ".mp4")
    val jpg: ByteArray? = withPosterLayer(context, state, scheme, typo, textStyle, phase) { layer ->
        val still = captureLayer(layer) ?: return@withPosterLayer null
        thumb = still
        val vw = LIVE_W
        val vh = Math.round(vw / state.format.ratio / 2f) * 2
        val enc = withContext(Dispatchers.IO) { runCatching { LiveEncoder(file, vw, vh, LIVE_FPS) }.getOrNull() }
            ?: return@withPosterLayer null
        try {
            for (i in 0 until LIVE_FRAMES) {
                phase.floatValue = i / LIVE_FRAMES.toFloat()
                delay(45)
                val full = runCatching { layer.toImageBitmap().asAndroidBitmap() }.getOrNull() ?: return@withPosterLayer null
                withContext(Dispatchers.IO) {
                    val small = Bitmap.createScaledBitmap(full, vw, vh, true)
                    enc.add(small)
                    small.recycle()
                }
            }
            val done = withContext(Dispatchers.IO) { enc.finish() }
            if (!done) return@withPosterLayer null
        } catch (e: Exception) {
            withContext(Dispatchers.IO) { enc.abort() }
            return@withPosterLayer null
        }
        withContext(Dispatchers.IO) {
            val bos = java.io.ByteArrayOutputStream()
            still.compress(Bitmap.CompressFormat.JPEG, 95, bos)
            motionPhotoBytes(bos.toByteArray(), file.readBytes())
        }
    }
    val r = withContext(Dispatchers.IO) {
        try {
            if (jpg == null) PosterSave.Failed else writePosterFile(app, jpg, "olyuno-live-" + System.currentTimeMillis(), "jpg", "image/jpeg")
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }
    val t = thumb
    try {
        if (r != PosterSave.Failed && t != null) PosterGallery.add(app, name, t, file.takeIf { it.exists() })
    } finally {
        file.delete()
    }
    return r
}

/** Sisipkan XMP Motion Photo setelah penanda SOI JPEG, lalu tempel video di akhir file. */
private fun motionPhotoBytes(jpeg: ByteArray, mp4: ByteArray): ByteArray {
    val xmp = """<?xpacket begin="" id="W5M0MpCehiHzreSzNTczkc9d"?><x:xmpmeta xmlns:x="adobe:ns:meta/" x:xmptk="Olyuno"><rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#"><rdf:Description rdf:about="" xmlns:GCamera="http://ns.google.com/photos/1.0/camera/" xmlns:Container="http://ns.google.com/photos/1.0/container/" xmlns:Item="http://ns.google.com/photos/1.0/container/item/" GCamera:MotionPhoto="1" GCamera:MotionPhotoVersion="1" GCamera:MotionPhotoPresentationTimestampUs="0"><Container:Directory><rdf:Seq><rdf:li rdf:parseType="Resource"><Container:Item Item:Mime="image/jpeg" Item:Semantic="Primary" Item:Length="0" Item:Padding="0"/></rdf:li><rdf:li rdf:parseType="Resource"><Container:Item Item:Mime="video/mp4" Item:Semantic="MotionPhoto" Item:Length="${mp4.size}" Item:Padding="0"/></rdf:li></rdf:Seq></Container:Directory></rdf:Description></rdf:RDF></x:xmpmeta><?xpacket end="w"?>"""
    val head = "http://ns.adobe.com/xap/1.0/\u0000".toByteArray(Charsets.ISO_8859_1) + xmp.toByteArray(Charsets.UTF_8)
    val len = head.size + 2
    val out = java.io.ByteArrayOutputStream(jpeg.size + len + mp4.size + 4)
    out.write(jpeg, 0, 2) // FF D8
    out.write(0xFF); out.write(0xE1); out.write(len shr 8); out.write(len and 0xFF)
    out.write(head)
    out.write(jpeg, 2, jpeg.size - 2)
    out.write(mp4)
    return out.toByteArray()
}

/**
 * Penyandi H.264 dengan input Surface. Stempel waktu keluaran ditulis ulang dari nomor bingkai (1/[fps] detik),
 * karena menggambar ke Surface memakai jam sistem yang tidak rata.
 */
private class LiveEncoder(file: java.io.File, w: Int, h: Int, private val fps: Int) {
    private val codec = android.media.MediaCodec.createEncoderByType("video/avc")
    private val surface: android.view.Surface
    private val muxer = android.media.MediaMuxer(file.absolutePath, android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    private val info = android.media.MediaCodec.BufferInfo()
    private var track = -1
    private var frames = 0

    init {
        val fmt = android.media.MediaFormat.createVideoFormat("video/avc", w, h).apply {
            setInteger(android.media.MediaFormat.KEY_COLOR_FORMAT, android.media.MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(android.media.MediaFormat.KEY_BIT_RATE, 5_000_000)
            setInteger(android.media.MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(android.media.MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        codec.configure(fmt, null, null, android.media.MediaCodec.CONFIGURE_FLAG_ENCODE)
        surface = codec.createInputSurface()
        codec.start()
    }

    fun add(bmp: Bitmap) {
        val c = surface.lockHardwareCanvas()
        try { c.drawBitmap(bmp, 0f, 0f, null) } finally { surface.unlockCanvasAndPost(c) }
        drain(false)
    }

    fun finish(): Boolean {
        return try {
            codec.signalEndOfInputStream()
            drain(true)
            release(true)
            track >= 0 && frames > 0
        } catch (e: Exception) {
            release(false)
            false
        }
    }

    fun abort() = release(false)

    private fun drain(end: Boolean) {
        var idle = 0
        while (true) {
            val i = codec.dequeueOutputBuffer(info, 10_000)
            when {
                i == android.media.MediaCodec.INFO_TRY_AGAIN_LATER -> { if (!end || ++idle > 300) return }
                i == android.media.MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> { track = muxer.addTrack(codec.outputFormat); muxer.start() }
                i >= 0 -> {
                    val buf = codec.getOutputBuffer(i)
                    val isConfig = info.flags and android.media.MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                    if (buf != null && info.size > 0 && !isConfig && track >= 0) {
                        info.presentationTimeUs = frames * 1_000_000L / fps
                        frames++
                        buf.position(info.offset); buf.limit(info.offset + info.size)
                        muxer.writeSampleData(track, buf, info)
                    }
                    val eos = info.flags and android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                    codec.releaseOutputBuffer(i, false)
                    if (eos) return
                }
            }
        }
    }

    private fun release(ok: Boolean) {
        runCatching { codec.stop() }
        runCatching { codec.release() }
        runCatching { surface.release() }
        runCatching { if (track >= 0 && ok) muxer.stop() }
        runCatching { muxer.release() }
    }
}

/** Uri PNG terakhir yang disimpan ke Galeri (dipakai tombol Bagikan). */
internal var lastPosterUri: android.net.Uri? = null

private fun writePosterPng(app: Context, bmp: Bitmap): PosterSave {
    val bos = java.io.ByteArrayOutputStream()
    if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)) return PosterSave.Failed
    return writePosterFile(app, bos.toByteArray(), "olyuno-poster-" + System.currentTimeMillis(), "png", "image/png")
}

/** Simpan [bytes] ke Galeri (Pictures/Olyuno, Android 10+) atau folder aplikasi (Android 9 ke bawah). */
private fun writePosterFile(app: Context, bytes: ByteArray, name: String, ext: String, mime: String): PosterSave {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = app.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "$name.$ext")
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Olyuno")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return PosterSave.Failed
            try {
                val ok = resolver.openOutputStream(uri)?.use { it.write(bytes); true } ?: false
                if (!ok) throw java.io.IOException("write")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                lastPosterUri = uri
                PosterSave.Gallery
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                PosterSave.Failed
            }
        } else {
            val dir = java.io.File(app.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: app.filesDir, "Olyuno").apply { mkdirs() }
            java.io.File(dir, "$name.$ext").outputStream().use { it.write(bytes) }
            PosterSave.AppFolder
        }
    } catch (e: Exception) {
        PosterSave.Failed
    }
}
