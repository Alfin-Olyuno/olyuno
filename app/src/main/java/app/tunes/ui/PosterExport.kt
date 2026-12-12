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
import app.tunes.OlyunoApp
import app.tunes.player.ChunkedYoutubeDataSource
import app.tunes.innertube.SongItem
import app.tunes.i18n.t
import app.tunes.innertube.isLocal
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

/** Pilihan Foto biasa: lebar px (tinggi mengikuti rasio), format PNG/JPG, kualitas JPG 50..100. */
internal class PosterImageOpts(val width: Int, val jpg: Boolean, val quality: Int)

/** Pilihan Foto live: lebar video px, fps, durasi detik, kualitas 0..2 (Hemat/Normal/Tinggi), lagu (null = tanpa suara) dan detik mulainya. */
internal class PosterLiveOpts(val width: Int, val fps: Int, val seconds: Int, val quality: Int, val song: SongItem?, val startSec: Int)

/** Bitrate video H.264 menurut ukuran, fps, dan kualitas (dibatasi 20 Mbps supaya file tidak membengkak). */
internal fun liveBitrate(w: Int, h: Int, fps: Int, quality: Int): Int =
    (w.toLong() * h * fps * doubleArrayOf(0.10, 0.20, 0.35)[quality.coerceIn(0, 2)]).toInt().coerceIn(1_000_000, 20_000_000)

/** Tata letak selalu dihitung di lebar 360 dp; lebar hasil (px) diatur lewat kepadatan layar render. */
private const val EXPORT_DP_W = 360f

private fun Context.activity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

/**
 * Render poster ke PNG/JPG (lebar sesuai pilihan) lalu simpan ke Galeri (Pictures/Olyuno, Android 10+ tanpa izin).
 * Android 9 ke bawah: disimpan di folder aplikasi (tanpa izin penyimpanan).
 */
internal suspend fun savePosterPng(
    context: Context,
    state: PosterState,
    scheme: ColorScheme,
    typo: Typography,
    textStyle: TextStyle,
    name: String,
    opts: PosterImageOpts,
    run: PosterRun? = null,
): PosterSave {
    run?.progress = 0.1f
    val bmp = renderPosterBitmap(context, state, scheme, typo, textStyle, opts.width) ?: return PosterSave.Failed
    run?.progress = 0.6f
    run?.waitIfPaused()
    val r = withContext(Dispatchers.IO) { writePosterImage(context.applicationContext, bmp, opts) }
    run?.progress = 1f
    if (r != PosterSave.Failed) PosterGallery.add(context.applicationContext, name, bmp)
    return r
}

private suspend fun renderPosterBitmap(
    context: Context,
    state: PosterState,
    scheme: ColorScheme,
    typo: Typography,
    textStyle: TextStyle,
    width: Int,
): Bitmap? = withPosterLayer(context, state, scheme, typo, textStyle, null, width) { captureLayer(it) }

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
 * Pasang poster ukuran asli ([exportW] px) di belakang isi layar, jalankan [block] dengan layer-nya, lalu lepas lagi.
 * [phase] != null = cahaya kartu dikendalikan dari luar (0..1) untuk Foto live; null = tanpa cahaya (PNG).
 */
private suspend fun <T> withPosterLayer(
    context: Context,
    state: PosterState,
    scheme: ColorScheme,
    typo: Typography,
    textStyle: TextStyle,
    phase: androidx.compose.runtime.State<Float>?,
    exportW: Int,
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
    val photoComp: Bitmap? = null
    val ex = PosterExport(art, photoComp, phase)
    val density = exportW / EXPORT_DP_W
    val wDp = EXPORT_DP_W
    val hDp = wDp / state.format.ratio
    val hPx = Math.round(hDp * density)
    val holder = arrayOfNulls<GraphicsLayer>(1)
    val ready = CompletableDeferred<Unit>()
    val view = ComposeView(activity).apply {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(density, 1f)) {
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
    // Di belakang isi layar (tidak terlihat), ukuran asli sesuai pilihan supaya hasilnya tajam di perangkat apa pun.
    decor.addView(view, 0, FrameLayout.LayoutParams(exportW, hPx))
    try {
        withTimeoutOrNull(5000) { ready.await() } ?: return null
        val layer = holder[0] ?: return null
        return block(layer)
    } finally {
        decor.removeView(view)
    }
}

// ---------- Foto live (r89): Motion Photo = JPEG + video MP4 pendek di belakangnya ----------

/** Satu putaran cahaya = 4 detik, sama dengan tampilan editor, jadi video bisa diulang mulus (durasi 8/12 detik = 2/3 putaran). */
private const val LIVE_LOOP_SEC = 12f

/**
 * Render Foto live: gambar diam (tanpa cahaya) + video cahaya berdurasi [PosterLiveOpts.seconds], digabung jadi satu file JPEG Motion Photo
 * (metadata XMP Google, video ditempel di akhir file). Muncul sebagai foto gerak di Google Foto dan galeri yang mendukung.
 */
internal suspend fun savePosterLive(
    context: Context,
    state: PosterState,
    scheme: ColorScheme,
    typo: Typography,
    textStyle: TextStyle,
    name: String,
    opts: PosterLiveOpts,
    run: PosterRun? = null,
): PosterSave {
    run?.progress = 0.05f
    var thumb: Bitmap? = null
    val phase = androidx.compose.runtime.mutableFloatStateOf(0.9f)
    val app = context.applicationContext
    val file = java.io.File(app.cacheDir, "olyuno-live-" + System.currentTimeMillis() + ".mp4")
    val fps = opts.fps
    val total = fps * opts.seconds
    val audio: AudioClip? = opts.song?.let { song ->
        withContext(Dispatchers.IO) { runCatching { readAudioClip(app, song, opts.startSec * 1_000_000L, opts.seconds * 1_000_000L) }.getOrNull() }
    }
    if (opts.song != null && audio == null) SystemToast.show(t("Lagu tidak bisa diambil, disimpan tanpa suara."))
    val jpg: ByteArray? = try { withPosterLayer(context, state, scheme, typo, textStyle, phase, opts.width) { layer ->
        val still = captureLayer(layer) ?: return@withPosterLayer null
        run?.progress = 0.1f
        thumb = still
        // Encoder HP tertentu menolak 1440p: coba turun ke 1080 lalu 720 (bingkai diperkecil saat ditulis).
        var enc0: LiveEncoder? = null
        var vw0 = opts.width
        var vh0 = Math.round(vw0 / state.format.ratio / 2f) * 2
        for (cand in listOf(opts.width, 1080, 720).distinct().filter { it <= opts.width }) {
            val ch = Math.round(cand / state.format.ratio / 2f) * 2
            enc0 = withContext(Dispatchers.IO) { runCatching { LiveEncoder(file, cand, ch, fps, liveBitrate(cand, ch, fps, opts.quality), audio) }.getOrNull() }
            if (enc0 != null) { vw0 = cand; vh0 = ch; break }
        }
        val enc = enc0 ?: return@withPosterLayer null
        val vw = vw0
        val vh = vh0
        try {
            for (i in 0 until total) {
                run?.waitIfPaused()
                run?.progress = 0.1f + 0.8f * i / total
                phase.floatValue = ((i / fps.toFloat()) % LIVE_LOOP_SEC) / LIVE_LOOP_SEC
                delay(45)
                val full = runCatching { layer.toImageBitmap().asAndroidBitmap() }.getOrNull() ?: throw java.io.IOException("capture")
                withContext(Dispatchers.IO) {
                    val small = if (full.width == vw && full.height == vh) full else Bitmap.createScaledBitmap(full, vw, vh, true)
                    enc.add(small)
                    if (small !== full) full.recycle()
                    small.recycle()
                }
            }
            run?.progress = 0.92f
            val done = withContext(Dispatchers.IO) { enc.finish() }
            if (!done) return@withPosterLayer null
        } catch (e: Exception) {
            withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { enc.abort() }
            if (e is kotlinx.coroutines.CancellationException) throw e
            return@withPosterLayer null
        }
        withContext(Dispatchers.IO) {
            val bos = java.io.ByteArrayOutputStream()
            still.compress(Bitmap.CompressFormat.JPEG, 95, bos)
            motionPhotoBytes(bos.toByteArray(), file.readBytes())
        }
    } } catch (e: kotlinx.coroutines.CancellationException) {
        file.delete()
        throw e
    }
    val r = withContext(Dispatchers.IO) {
        try {
            if (jpg == null) PosterSave.Failed else writePosterFile(app, jpg, "olyuno-live-" + System.currentTimeMillis(), "jpg", "image/jpeg")
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }
    run?.progress = 1f
    val t = thumb
    try {
        if (r != PosterSave.Failed && t != null) PosterGallery.add(app, name, t, file.takeIf { it.exists() })
    } finally {
        file.delete()
    }
    return r
}

// ---------- Suara Foto live: potongan lagu (dekode lalu AAC) yang ditempel ke video ----------

private class AudioSample(val data: ByteArray, val ptsUs: Long)
private class AudioClip(val format: android.media.MediaFormat, val samples: List<AudioSample>)

/**
 * Ambil potongan [durUs] mikrodetik dari lagu mulai [startUs], diubah ke AAC. Lagu perangkat dibaca langsung.
 * Lagu YouTube (r217): diunduh dulu ke file sementara lewat jalur yang sama dengan pemutar (per potongan, otomatis
 * diulang dan minta URL baru), baru dibaca. Sebelumnya MediaExtractor membuka URL googlevideo langsung dan sering ditolak.
 * Gagal sekali diulang satu kali dengan URL baru.
 */
private suspend fun readAudioClip(app: Context, song: SongItem, startUs: Long, durUs: Long): AudioClip? {
    if (song.isLocal) {
        val ex = android.media.MediaExtractor()
        try {
            ex.setDataSource(app, android.net.Uri.parse("content://media/external/audio/media/" + song.videoId.substringAfter(':')), null)
            return transcodeAudio(ex, startUs, durUs)
        } finally {
            runCatching { ex.release() }
        }
    }
    val resolver = (app as OlyunoApp).container.streamResolver
    for (attempt in 0..1) {
        val f = java.io.File(app.cacheDir, "olyuno-song-" + System.nanoTime() + ".tmp")
        val ex = android.media.MediaExtractor()
        try {
            downloadSongFile(app, song.videoId, f)
            ex.setDataSource(f.absolutePath)
            transcodeAudio(ex, startUs, durUs)?.let { return it }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            android.util.Log.w("PosterAudio", "lagu ${song.videoId} gagal (percobaan ${attempt + 1}): " + e)
        } finally {
            runCatching { ex.release() }
            f.delete()
        }
        resolver.invalidate(song.videoId)
    }
    return null
}

/** Unduh seluruh audio lagu YouTube ke [dest] lewat [app.tunes.player.ChunkedYoutubeDataSource] (batas 60 MB). */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private fun downloadSongFile(app: Context, videoId: String, dest: java.io.File) {
    val client = okhttp3.OkHttpClient.Builder()
        .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
        .build()
    val ds = ChunkedYoutubeDataSource(client, (app as OlyunoApp).container.streamResolver)
    try {
        ds.open(androidx.media3.datasource.DataSpec(android.net.Uri.parse("tunes://$videoId")))
        dest.outputStream().use { out ->
            val buf = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = ds.read(buf, 0, buf.size)
                if (n < 0) break
                out.write(buf, 0, n)
                total += n
                if (total > 60L * 1024 * 1024) break
            }
        }
    } finally {
        runCatching { ds.close() }
    }
}

private fun transcodeAudio(ex: android.media.MediaExtractor, startUs: Long, durUs: Long): AudioClip? {
    var dec: android.media.MediaCodec? = null
    var enc: android.media.MediaCodec? = null
    try {
        var idx = -1
        for (i in 0 until ex.trackCount) if (ex.getTrackFormat(i).getString(android.media.MediaFormat.KEY_MIME)?.startsWith("audio/") == true) { idx = i; break }
        if (idx < 0) return null
        val inFmt = ex.getTrackFormat(idx)
        ex.selectTrack(idx)
        ex.seekTo(startUs, android.media.MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        val endUs = startUs + durUs
        val d = android.media.MediaCodec.createDecoderByType(inFmt.getString(android.media.MediaFormat.KEY_MIME)!!)
        dec = d
        d.configure(inFmt, null, null, 0)
        d.start()
        val di = android.media.MediaCodec.BufferInfo()
        val ei = android.media.MediaCodec.BufferInfo()
        val out = ArrayList<AudioSample>()
        var outFmt: android.media.MediaFormat? = null
        var rate = if (inFmt.containsKey(android.media.MediaFormat.KEY_SAMPLE_RATE)) inFmt.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE) else 44100
        var ch = if (inFmt.containsKey(android.media.MediaFormat.KEY_CHANNEL_COUNT)) inFmt.getInteger(android.media.MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2) else 2
        var pcmBytes = 0L
        var inDone = false
        var decDone = false
        var encEos = false
        var encDone = false
        fun drainEnc() {
            val e = enc ?: return
            while (true) {
                val o = e.dequeueOutputBuffer(ei, 0)
                if (o == android.media.MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    outFmt = e.outputFormat
                } else if (o >= 0) {
                    val b = e.getOutputBuffer(o)
                    if (b != null && ei.size > 0 && ei.flags and android.media.MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                        val bytes = ByteArray(ei.size)
                        b.position(ei.offset); b.limit(ei.offset + ei.size); b.get(bytes)
                        out.add(AudioSample(bytes, ei.presentationTimeUs))
                    }
                    if (ei.flags and android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) encDone = true
                    e.releaseOutputBuffer(o, false)
                    if (encDone) return
                } else return
            }
        }
        var guard = 0
        while (!encDone && guard++ < 400_000) {
            if (!inDone) {
                val ii = d.dequeueInputBuffer(0)
                if (ii >= 0) {
                    val b = d.getInputBuffer(ii)!!
                    val n = ex.readSampleData(b, 0)
                    val t = ex.sampleTime
                    if (n < 0 || t > endUs) {
                        d.queueInputBuffer(ii, 0, 0, 0, android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true
                    } else {
                        d.queueInputBuffer(ii, 0, n, t, 0); ex.advance()
                    }
                }
            }
            if (!decDone) {
                val o = d.dequeueOutputBuffer(di, 5_000)
                if (o == android.media.MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val f = d.outputFormat
                    rate = f.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE)
                    ch = f.getInteger(android.media.MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)
                } else if (o >= 0) {
                    if (enc == null) {
                        val ef = android.media.MediaFormat.createAudioFormat(android.media.MediaFormat.MIMETYPE_AUDIO_AAC, rate, ch).apply {
                            setInteger(android.media.MediaFormat.KEY_AAC_PROFILE, android.media.MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                            setInteger(android.media.MediaFormat.KEY_BIT_RATE, 128_000)
                            setInteger(android.media.MediaFormat.KEY_MAX_INPUT_SIZE, 65536)
                        }
                        val e = android.media.MediaCodec.createEncoderByType(android.media.MediaFormat.MIMETYPE_AUDIO_AAC)
                        enc = e
                        e.configure(ef, null, null, android.media.MediaCodec.CONFIGURE_FLAG_ENCODE)
                        e.start()
                    }
                    val e = enc!!
                    val pcm = d.getOutputBuffer(o)
                    val frameBytes = 2 * ch
                    var off = di.offset
                    var left = di.size
                    // Buang bagian sebelum detik mulai (seek jatuh di sinkron sebelumnya) dan batasi sepanjang durasi.
                    if (di.presentationTimeUs < startUs) {
                        val dropB = minOf(left, ((startUs - di.presentationTimeUs) * rate / 1_000_000L).toInt() * frameBytes)
                        off += dropB; left -= dropB
                    }
                    val cap = (durUs * rate / 1_000_000L) * frameBytes
                    if (pcmBytes + left > cap) left = maxOf(0L, cap - pcmBytes).toInt()
                    while (pcm != null && left > 0) {
                        val ib = e.dequeueInputBuffer(10_000)
                        if (ib < 0) { drainEnc(); continue }
                        val eb = e.getInputBuffer(ib)!!
                        eb.clear()
                        val n = minOf(left, eb.remaining())
                        pcm.position(off); pcm.limit(off + n)
                        eb.put(pcm)
                        e.queueInputBuffer(ib, 0, n, pcmBytes / frameBytes * 1_000_000L / rate, 0)
                        pcmBytes += n; off += n; left -= n
                        drainEnc()
                    }
                    d.releaseOutputBuffer(o, false)
                    if (di.flags and android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) decDone = true
                }
            }
            if (decDone && !encEos) {
                val e = enc ?: return null
                val ib = e.dequeueInputBuffer(10_000)
                if (ib >= 0) {
                    e.queueInputBuffer(ib, 0, 0, pcmBytes / (2 * ch) * 1_000_000L / rate, android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    encEos = true
                }
            }
            drainEnc()
        }
        val f = outFmt ?: return null
        return if (out.isEmpty()) null else AudioClip(f, out)
    } finally {
        runCatching { dec?.stop() }; runCatching { dec?.release() }
        runCatching { enc?.stop() }; runCatching { enc?.release() }
    }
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
private class LiveEncoder(file: java.io.File, w: Int, h: Int, private val fps: Int, bitrate: Int, private val audio: AudioClip?) {
    private val codec = android.media.MediaCodec.createEncoderByType("video/avc")
    private val surface: android.view.Surface = try {
        val fmt = android.media.MediaFormat.createVideoFormat("video/avc", w, h).apply {
            setInteger(android.media.MediaFormat.KEY_COLOR_FORMAT, android.media.MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(android.media.MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(android.media.MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(android.media.MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        codec.configure(fmt, null, null, android.media.MediaCodec.CONFIGURE_FLAG_ENCODE)
        val s = codec.createInputSurface()
        codec.start()
        s
    } catch (e: Throwable) {
        runCatching { codec.release() }
        throw e
    }
    private val muxer = android.media.MediaMuxer(file.absolutePath, android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    private val info = android.media.MediaCodec.BufferInfo()
    private var track = -1
    private var audioTrack = -1
    private var frames = 0

    fun add(bmp: Bitmap) {
        val c = surface.lockHardwareCanvas()
        try { c.drawBitmap(bmp, 0f, 0f, null) } finally { surface.unlockCanvasAndPost(c) }
        drain(false)
    }

    fun finish(): Boolean {
        return try {
            codec.signalEndOfInputStream()
            drain(true)
            writeAudio()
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
                i == android.media.MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> { track = muxer.addTrack(codec.outputFormat); if (audio != null) audioTrack = muxer.addTrack(audio.format); muxer.start() }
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

    /** Suara ditulis setelah semua bingkai video; stempel waktunya sudah mulai dari 0 seperti video. */
    private fun writeAudio() {
        val a = audio ?: return
        if (audioTrack < 0) return
        val bi = android.media.MediaCodec.BufferInfo()
        for (s in a.samples) {
            bi.set(0, s.data.size, s.ptsUs, android.media.MediaCodec.BUFFER_FLAG_KEY_FRAME)
            muxer.writeSampleData(audioTrack, java.nio.ByteBuffer.wrap(s.data), bi)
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

private fun writePosterImage(app: Context, bmp: Bitmap, opts: PosterImageOpts): PosterSave {
    val bos = java.io.ByteArrayOutputStream()
    val ok = if (opts.jpg) bmp.compress(Bitmap.CompressFormat.JPEG, opts.quality.coerceIn(50, 100), bos) else bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
    if (!ok) return PosterSave.Failed
    return writePosterFile(app, bos.toByteArray(), "olyuno-poster-" + System.currentTimeMillis(), if (opts.jpg) "jpg" else "png", if (opts.jpg) "image/jpeg" else "image/png")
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
