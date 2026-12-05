package app.tunes.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.view.Surface
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import app.tunes.OlyunoApp
import app.tunes.innertube.SongItem
import app.tunes.innertube.isLocal
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlin.math.max

/**
 * Membuat file MP4 (H.264 + AAC) dari lirik yang sedang diputar.
 *
 * 1. Audio lagu (dari cache pemutar / unduhan / jaringan) disalin ke file sementara.
 * 2. Sumber AAC (m4a/MP4) cukup dipotong tanpa decode/encode ulang; format lain (WebM/Opus) didekode lalu dienkode ke AAC.
 * 3. Tiap frame digambar oleh [LyricFrameRenderer] di thread terpisah (paralel dengan encoder) ke bitmap, dikirim ke
 *    encoder H.264 lewat OpenGL dengan penanda waktu yang tepat, lalu video dan audio digabung oleh MediaMuxer.
 *
 * Fungsi ini memblokir; panggil dari thread latar. Tidak butuh izin penyimpanan.
 */
object VideoExporter {
    private const val FPS = 30

    internal class AacSample(val data: ByteArray, val ptsUs: Long, val flags: Int)
    internal class AacClip(val format: MediaFormat, val samples: List<AacSample>)
    private class Frame(val bmp: Bitmap)
    private const val POOL = 3

    /** Panjang satu potongan render: 10 detik. */
    private const val CHUNK_FRAMES = FPS * 10

    /**
     * Sesi pembuatan video yang bisa dijeda dan dilanjutkan. Video dirender per potongan ([CHUNK_FRAMES] frame,
     * tiap potongan berupa MP4 video sendiri yang diawali keyframe). Potongan yang sudah jadi, audio klip, dan
     * keadaan gulir lirik disimpan di sini; membatalkan [run] hanya membuang potongan yang sedang dikerjakan.
     * Setelah semua potongan jadi, potongan disambung (tanpa encode ulang) bersama audio menjadi satu MP4.
     */
    class Session internal constructor(
        val key: Any,
        internal val context: Context,
        internal val song: SongItem,
        internal val startMs: Long,
        internal val endMs: Long,
        internal val width: Int,
        internal val height: Int,
        internal val rendererFactory: () -> LyricFrameRenderer,
        internal val dir: File,
    ) {
        internal val total = (((endMs - startMs) * FPS) / 1000L).toInt().coerceAtLeast(1)
        internal var nextFrame = 0
        internal val chunks = ArrayList<Chunk>()
        internal var aac: AacClip? = null
        internal var renderer: LyricFrameRenderer? = null
        internal var state: LyricFrameRenderer.RenderState? = null
        @Volatile internal var running = false
        @Volatile internal var closed = false

        /** Kemajuan 0..1 dari pekerjaan yang sudah tersimpan (dipakai saat dilanjutkan). */
        fun progress(): Float = when {
            aac == null -> 0f // audio belum siap: 0..10% dikerjakan prepareAudio, jangan lompat ke 10% dulu
            nextFrame >= total -> 0.95f
            else -> 0.1f + 0.85f * nextFrame / total
        }

        /** Hapus berkas sementara. Aman dipanggil kapan saja; renderer dilepas begitu [run] tidak berjalan. */
        fun close() {
            closed = true
            runCatching { dir.deleteRecursively() }
            if (!running) releaseRenderer()
        }

        internal fun releaseRenderer() {
            runCatching { renderer?.release() }
            renderer = null
        }
    }

    internal class Chunk(val file: File, val startFrame: Int, val frames: Int)

    /** Nama encoder H.264 pertama yang benar-benar mendukung ukuran [w] x [h] persis (null kalau tidak ada). */
    internal fun pickEncoder(w: Int, h: Int): String? = runCatching {
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.firstOrNull { info ->
            info.isEncoder && info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, true) } &&
                runCatching {
                    info.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC).videoCapabilities.isSizeSupported(w, h)
                }.getOrDefault(false)
        }?.name
    }.getOrNull()

    /**
     * Ukuran video untuk [ratio] pada [res] dengan rasio persis (tidak dibulatkan ke kelipatan 16).
     * Kalau perangkat tidak punya encoder untuk ukuran itu, turun ke resolusi di bawahnya (rasio tetap persis).
     */
    fun resolveSize(ratio: VideoRatio, res: VideoResolution): Pair<Int, Int> {
        VideoResolution.entries.sortedByDescending { it.short }.filter { it.short <= res.short }.forEach { r ->
            val (w, h) = ratio.sizeFor(r)
            if (pickEncoder(w, h) != null) return w to h
        }
        return ratio.sizeFor(res)
    }

    fun createSession(
        context: Context,
        song: SongItem,
        startMs: Long,
        endMs: Long,
        width: Int,
        height: Int,
        key: Any,
        workDir: File,
        rendererFactory: () -> LyricFrameRenderer,
    ): Session {
        val dir = File(workDir, "session-${System.nanoTime()}").apply { mkdirs() }
        return Session(key, context, song, startMs, endMs, width, height, rendererFactory, dir)
    }

    /**
     * Mengerjakan (atau melanjutkan) pembuatan video ke [out]. Memblokir; panggil dari thread latar.
     * Kalau dibatalkan lewat [isCancelled] (CancellationException) sesi tetap utuh dan bisa dilanjutkan dengan
     * memanggil [run] lagi. Berhasil = sesi ditutup dan berkas sementaranya dihapus.
     */
    @OptIn(UnstableApi::class)
    fun run(session: Session, out: File, isCancelled: () -> Boolean, onProgress: (Float) -> Unit) {
        val ss = session
        if (ss.closed) throw CancellationException("sesi ditutup")
        ss.running = true
        var ok = false
        try {
            out.parentFile?.mkdirs()
            onProgress(ss.progress())

            // 1. Audio klip (sekali saja; tersimpan untuk jeda berikutnya).
            if (ss.aac == null) ss.aac = prepareAudio(ss, isCancelled) { onProgress(0.1f * it) }
            val aac = ss.aac!!

            // 2. Video per potongan. Renderer yang sama dipakai berurutan; keadaannya dipulihkan ke akhir potongan terakhir yang jadi.
            val renderer = ss.renderer ?: ss.rendererFactory().also { ss.renderer = it }
            renderer.restoreState(ss.state)
            while (ss.nextFrame < ss.total) {
                if (isCancelled() || ss.closed) throw CancellationException("dibatalkan")
                val f0 = ss.nextFrame
                val f1 = minOf(ss.total, f0 + CHUNK_FRAMES)
                val file = File(ss.dir, "c${ss.chunks.size}.mp4")
                try {
                    encodeChunk(renderer, ss.startMs, f0, f1, ss.width, ss.height, file, isCancelled) { frac ->
                        onProgress(0.1f + 0.85f * (f0 + frac * (f1 - f0)) / ss.total)
                    }
                } catch (e: Throwable) {
                    runCatching { file.delete() }
                    throw e
                }
                ss.chunks += Chunk(file, f0, f1 - f0)
                ss.nextFrame = f1
                ss.state = renderer.saveState()
            }

            // 3. Sambung potongan + audio.
            onProgress(0.95f)
            joinChunks(ss.chunks, aac, out, isCancelled)
            ok = true
            onProgress(1f)
        } finally {
            ss.running = false
            if (!ok) runCatching { out.delete() }
            if (ok) ss.close() else if (ss.closed) ss.releaseRenderer()
        }
    }

    /** Menyalin lagu ke berkas sementara lalu memotong bagian klip menjadi sampel AAC (disalin langsung kalau sumbernya AAC). */
    @OptIn(UnstableApi::class)
    private fun prepareAudio(ss: Session, isCancelled: () -> Boolean, onProgress: (Float) -> Unit): AacClip {
        val context = ss.context
        val song = ss.song
        val tmp = File(ss.dir, "audio-src.tmp")
        try {
            val localUri: Uri? = if (song.isLocal) {
                Uri.parse("content://media/external/audio/media/${song.videoId.substringAfter(':')}")
            } else null
            if (localUri == null) {
                val caches = (context.applicationContext as OlyunoApp).container.caches
                val ds = caches.playbackFactory().createDataSource()
                try {
                    val len = ds.open(
                        DataSpec.Builder()
                            .setUri(Uri.parse("tunes://${song.videoId}"))
                            .setKey(song.videoId)
                            .build(),
                    )
                    FileOutputStream(tmp).use { os ->
                        val buf = ByteArray(32 * 1024)
                        var done = 0L
                        while (true) {
                            if (isCancelled()) throw CancellationException("dibatalkan")
                            val n = ds.read(buf, 0, buf.size)
                            if (n == C.RESULT_END_OF_INPUT) break
                            os.write(buf, 0, n)
                            done += n
                            if (len > 0) onProgress(0.5f * (done.toFloat() / len).coerceIn(0f, 1f))
                        }
                    }
                } finally {
                    runCatching { ds.close() }
                }
            }
            onProgress(0.5f)
            val srcPath = if (localUri == null) tmp.absolutePath else null
            val startUs = ss.startMs * 1000L
            val endUs = ss.endMs * 1000L
            val clip = copyAac(context, localUri, srcPath, startUs, endUs)
                ?: transcodeAudio(
                    context = context,
                    uri = localUri,
                    path = srcPath,
                    startUs = startUs,
                    endUs = endUs,
                    isCancelled = isCancelled,
                    onProgress = { onProgress(0.5f + 0.5f * it) },
                )
            onProgress(1f)
            return clip
        } finally {
            runCatching { tmp.delete() }
        }
    }

    /** Menyambung potongan video (tanpa encode ulang) dan audio menjadi satu MP4. */
    private fun joinChunks(chunks: List<Chunk>, aac: AacClip, out: File, isCancelled: () -> Boolean) {
        if (chunks.isEmpty()) throw IOException("Video kosong")
        var muxer: MediaMuxer? = null
        var started = false
        try {
            // Format video dari potongan pertama.
            val first = MediaExtractor()
            val vFormat: MediaFormat = try {
                first.setDataSource(chunks[0].file.absolutePath)
                videoFormatOf(first) ?: throw IOException("Potongan video tidak terbaca")
            } finally {
                runCatching { first.release() }
            }
            val mux = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = mux
            val vTrack = mux.addTrack(vFormat)
            val aTrack = mux.addTrack(aac.format)
            mux.start()
            started = true

            var audioIndex = 0
            fun writeAudioUpTo(ptsUs: Long) {
                while (audioIndex < aac.samples.size && aac.samples[audioIndex].ptsUs <= ptsUs) {
                    val sm = aac.samples[audioIndex++]
                    val bi = MediaCodec.BufferInfo()
                    bi.set(0, sm.data.size, sm.ptsUs, sm.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME)
                    mux.writeSampleData(aTrack, ByteBuffer.wrap(sm.data), bi)
                }
            }

            val buf = ByteBuffer.allocate(4 * 1024 * 1024)
            val info = MediaCodec.BufferInfo()
            for (ch in chunks) {
                val ex = MediaExtractor()
                try {
                    ex.setDataSource(ch.file.absolutePath)
                    val idx = videoTrackOf(ex)
                    if (idx < 0) throw IOException("Potongan video tidak punya jalur video")
                    ex.selectTrack(idx)
                    val offsetUs = ch.startFrame * 1_000_000L / FPS
                    while (true) {
                        if (isCancelled()) throw CancellationException("dibatalkan")
                        buf.clear()
                        val size = ex.readSampleData(buf, 0)
                        if (size < 0) break
                        val pts = ex.sampleTime + offsetUs
                        val key = if ((ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                        writeAudioUpTo(pts)
                        buf.position(0)
                        buf.limit(size)
                        info.set(0, size, pts, key)
                        mux.writeSampleData(vTrack, buf, info)
                        ex.advance()
                    }
                } finally {
                    runCatching { ex.release() }
                }
            }
            writeAudioUpTo(Long.MAX_VALUE)
        } finally {
            if (started) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }

    private fun videoTrackOf(ex: MediaExtractor): Int {
        for (i in 0 until ex.trackCount) {
            if ((ex.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: "").startsWith("video/")) return i
        }
        return -1
    }

    private fun videoFormatOf(ex: MediaExtractor): MediaFormat? = videoTrackOf(ex).takeIf { it >= 0 }?.let { ex.getTrackFormat(it) }

    // ================================================================== audio

    /**
     * Sumber sudah AAC: sampelnya disalin apa adanya (tanpa decode + encode ulang), jauh lebih cepat dan tanpa
     * penurunan kualitas. Mengembalikan null kalau sumbernya bukan AAC atau gagal dibaca; pemanggil lalu transcode.
     */
    private fun copyAac(context: Context, uri: Uri?, path: String?, startUs: Long, endUs: Long): AacClip? {
        val extractor = MediaExtractor()
        try {
            if (uri != null) extractor.setDataSource(context, uri, null) else extractor.setDataSource(path!!)
            var track = -1
            var fmt: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    track = i
                    fmt = f
                    break
                }
            }
            if (track < 0 || fmt == null) return null
            if (fmt.getString(MediaFormat.KEY_MIME) != MediaFormat.MIMETYPE_AUDIO_AAC) return null
            extractor.selectTrack(track)
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val maxIn = if (fmt.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) fmt.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) else 0
            val buf = ByteBuffer.allocate(max(maxIn, 64 * 1024))
            val samples = ArrayList<AacSample>()
            while (true) {
                buf.clear()
                val size = extractor.readSampleData(buf, 0)
                if (size < 0) break
                val pts = extractor.sampleTime
                if (pts > endUs) break
                if (pts >= startUs) {
                    val bytes = ByteArray(size)
                    buf.position(0)
                    buf.get(bytes, 0, size)
                    samples += AacSample(bytes, pts - startUs, MediaCodec.BUFFER_FLAG_KEY_FRAME)
                }
                if (!extractor.advance()) break
            }
            if (samples.isEmpty()) return null
            return AacClip(fmt, samples)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            return null
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun createAacEncoder(rate: Int, channels: Int): MediaCodec {
        val f = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, rate, channels)
        f.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
        f.setInteger(MediaFormat.KEY_BIT_RATE, if (channels == 1) 96_000 else 128_000)
        f.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 64 * 1024)
        val c = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        c.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        c.start()
        return c
    }

    private fun transcodeAudio(
        context: Context,
        uri: Uri?,
        path: String?,
        startUs: Long,
        endUs: Long,
        isCancelled: () -> Boolean,
        onProgress: (Float) -> Unit,
    ): AacClip {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        try {
            if (uri != null) extractor.setDataSource(context, uri, null) else extractor.setDataSource(path!!)
            var track = -1
            var inFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                if ((f.getString(MediaFormat.KEY_MIME) ?: "").startsWith("audio/")) {
                    track = i
                    inFormat = f
                    break
                }
            }
            if (track < 0 || inFormat == null) throw IOException("Lagu ini tidak punya jalur audio")
            val inFmt: MediaFormat = inFormat
            extractor.selectTrack(track)
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)

            val dec = MediaCodec.createDecoderByType(inFmt.getString(MediaFormat.KEY_MIME)!!)
            decoder = dec
            dec.configure(inFmt, null, null, 0)
            dec.start()

            val decInfo = MediaCodec.BufferInfo()
            val encInfo = MediaCodec.BufferInfo()
            val samples = ArrayList<AacSample>()
            var outFormat: MediaFormat? = null
            var sampleRate = 0
            var channels = 0
            var bytesPerFrame = 4
            var framesFed = 0L
            var inputEos = false
            var decoderDone = false
            var encoderEos = false
            val clipUs = (endUs - startUs).coerceAtLeast(1L)

            fun ensureEncoder() {
                if (encoder != null) return
                if (sampleRate == 0) {
                    sampleRate = inFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    channels = inFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                }
                if (channels !in 1..2) throw IOException("Jumlah kanal audio tidak didukung: $channels")
                bytesPerFrame = 2 * channels
                encoder = createAacEncoder(sampleRate, channels)
            }

            fun drainEncoder(timeoutUs: Long) {
                val enc = encoder ?: return
                while (true) {
                    val oi = enc.dequeueOutputBuffer(encInfo, timeoutUs)
                    when {
                        oi == MediaCodec.INFO_TRY_AGAIN_LATER -> return
                        oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> outFormat = enc.outputFormat
                        oi < 0 -> return
                        oi >= 0 -> {
                            val ob = enc.getOutputBuffer(oi)!!
                            if ((encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) encInfo.size = 0
                            if (encInfo.size > 0) {
                                val bytes = ByteArray(encInfo.size)
                                ob.position(encInfo.offset)
                                ob.limit(encInfo.offset + encInfo.size)
                                ob.get(bytes)
                                samples += AacSample(bytes, encInfo.presentationTimeUs, encInfo.flags)
                            }
                            val eos = (encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            enc.releaseOutputBuffer(oi, false)
                            if (eos) {
                                encoderEos = true
                                return
                            }
                        }
                    }
                }
            }

            fun queuePcm(src: ByteBuffer, offset: Int, size: Int) {
                val enc = encoder!!
                var off = offset
                var remaining = size
                while (remaining > 0) {
                    if (isCancelled()) throw CancellationException("dibatalkan")
                    val ii = enc.dequeueInputBuffer(10_000)
                    if (ii < 0) {
                        drainEncoder(0)
                        continue
                    }
                    val inb = enc.getInputBuffer(ii)!!
                    inb.clear()
                    val n = (minOf(remaining, inb.remaining()) / bytesPerFrame) * bytesPerFrame
                    if (n <= 0) throw IOException("Buffer encoder audio terlalu kecil")
                    src.limit(off + n)
                    src.position(off)
                    inb.put(src)
                    enc.queueInputBuffer(ii, 0, n, framesFed * 1_000_000L / sampleRate, 0)
                    framesFed += n / bytesPerFrame
                    off += n
                    remaining -= n
                }
            }

            fun sendEncoderEos() {
                val enc = encoder ?: return
                while (true) {
                    val ii = enc.dequeueInputBuffer(10_000)
                    if (ii >= 0) {
                        enc.queueInputBuffer(ii, 0, 0, framesFed * 1_000_000L / sampleRate, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        return
                    }
                    drainEncoder(0)
                }
            }

            while (!encoderEos) {
                if (isCancelled()) throw CancellationException("dibatalkan")

                // Umpan decoder dari extractor.
                if (!inputEos) {
                    val ii = dec.dequeueInputBuffer(5_000)
                    if (ii >= 0) {
                        val buf = dec.getInputBuffer(ii)!!
                        val size = extractor.readSampleData(buf, 0)
                        val pts = extractor.sampleTime
                        if (size < 0 || pts > endUs) {
                            dec.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputEos = true
                        } else {
                            dec.queueInputBuffer(ii, 0, size, pts, 0)
                            extractor.advance()
                        }
                    }
                }

                // Ambil PCM dari decoder, potong ke rentang klip, kirim ke encoder AAC.
                if (!decoderDone) {
                    val oi = dec.dequeueOutputBuffer(decInfo, 5_000)
                    if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val f = dec.outputFormat
                        sampleRate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        ensureEncoder()
                    } else if (oi >= 0) {
                        ensureEncoder()
                        val ob = dec.getOutputBuffer(oi)!!
                        val eos = (decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        if (decInfo.size > 0) {
                            val chunkPts = decInfo.presentationTimeUs
                            val frames = decInfo.size / bytesPerFrame
                            val chunkEnd = chunkPts + frames * 1_000_000L / sampleRate
                            if (chunkEnd > startUs && chunkPts < endUs) {
                                val skipFrames = if (chunkPts < startUs) ((startUs - chunkPts) * sampleRate / 1_000_000L).toInt() else 0
                                var useFrames = frames - skipFrames
                                if (chunkEnd > endUs) {
                                    useFrames -= ((chunkEnd - endUs) * sampleRate / 1_000_000L).toInt()
                                }
                                if (useFrames > 0) {
                                    queuePcm(ob, decInfo.offset + skipFrames * bytesPerFrame, useFrames * bytesPerFrame)
                                }
                            }
                            onProgress(((chunkPts - startUs).toFloat() / clipUs).coerceIn(0f, 1f))
                            if (chunkEnd >= endUs) decoderDone = true
                        }
                        dec.releaseOutputBuffer(oi, false)
                        if (eos) decoderDone = true
                        if (decoderDone) sendEncoderEos()
                    }
                }
                drainEncoder(0)
            }

            val fmt = outFormat ?: throw IOException("Encoder audio tidak menghasilkan data")
            if (samples.isEmpty()) throw IOException("Audio klip kosong")
            return AacClip(fmt, samples)
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            runCatching { extractor.release() }
        }
    }

    // ================================================================== video

    /** Merender frame [f0] sampai sebelum [f1] menjadi MP4 video saja (penanda waktu mulai dari 0 di tiap potongan). */
    private fun encodeChunk(
        renderer: LyricFrameRenderer,
        startMs: Long,
        f0: Int,
        f1: Int,
        w: Int,
        h: Int,
        out: File,
        isCancelled: () -> Boolean,
        onProgress: (Float) -> Unit,
    ) {
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, (w.toLong() * h * FPS * 0.12).toInt().coerceIn(2_000_000, 10_000_000))
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            // Render lepas (bukan siaran langsung): encoder boleh memakai kecepatan penuh.
            setInteger(MediaFormat.KEY_PRIORITY, 1)
            setInteger(MediaFormat.KEY_OPERATING_RATE, Short.MAX_VALUE.toInt())
        }
        val encName = pickEncoder(w, h)
        val enc = if (encName != null) MediaCodec.createByCodecName(encName)
        else MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        var gl: GlFrameSink? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var producer: Thread? = null
        var stopFlag: AtomicBoolean? = null
        val bitmaps = ArrayList<Bitmap>()
        try {
            enc.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val surface = enc.createInputSurface()
            enc.start()
            val sink = GlFrameSink(surface, w, h)
            gl = sink
            val mux = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = mux

            val info = MediaCodec.BufferInfo()
            var videoTrack = -1
            var videoEos = false

            fun drainVideo(timeoutUs: Long) {
                while (true) {
                    val oi = enc.dequeueOutputBuffer(info, timeoutUs)
                    when {
                        oi == MediaCodec.INFO_TRY_AGAIN_LATER -> return
                        oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            videoTrack = mux.addTrack(enc.outputFormat)
                            mux.start()
                            muxerStarted = true
                        }
                        oi < 0 -> return
                        oi >= 0 -> {
                            val ob = enc.getOutputBuffer(oi)!!
                            if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) info.size = 0
                            if (info.size > 0 && muxerStarted) {
                                ob.position(info.offset)
                                ob.limit(info.offset + info.size)
                                mux.writeSampleData(videoTrack, ob, info)
                            }
                            val eos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            enc.releaseOutputBuffer(oi, false)
                            if (eos) {
                                videoEos = true
                                return
                            }
                        }
                    }
                }
            }

            // Frame digambar di thread sendiri (CPU) sementara thread ini mengunggah ke GPU dan menyuap encoder,
            // jadi keduanya berjalan bersamaan. Bitmap didaur ulang lewat antrean kecil.
            val count = f1 - f0
            val free = ArrayBlockingQueue<Bitmap>(POOL)
            val ready = ArrayBlockingQueue<Frame>(POOL)
            repeat(POOL) { bitmaps += Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b -> free.put(b) } }
            val failure = AtomicReference<Throwable?>(null)
            val stop = AtomicBoolean(false)
            val body = Runnable {
                try {
                    val canvas = Canvas()
                    for (i in f0 until f1) {
                        var b: Bitmap? = null
                        while (b == null) {
                            if (stop.get()) return@Runnable
                            b = free.poll(50, TimeUnit.MILLISECONDS)
                        }
                        canvas.setBitmap(b)
                        // Waktu frame dibulatkan ke milidetik terdekat (bukan dipotong ke bawah).
                        renderer.draw(canvas, startMs + (i * 1000L + FPS / 2) / FPS)
                        val f = Frame(b)
                        while (!ready.offer(f, 50, TimeUnit.MILLISECONDS)) {
                            if (stop.get()) return@Runnable
                        }
                    }
                } catch (e: Throwable) {
                    failure.set(e)
                }
            }
            val th = Thread(body, "olyuno-frame-render")
            producer = th
            stopFlag = stop
            th.start()

            for (i in 0 until count) {
                var f: Frame? = null
                while (f == null) {
                    failure.get()?.let { throw it }
                    if (isCancelled()) throw CancellationException("dibatalkan")
                    f = ready.poll(50, TimeUnit.MILLISECONDS)
                }
                sink.draw(f.bmp, i * 1_000_000_000L / FPS)
                free.put(f.bmp)
                drainVideo(0)
                if (i % 5 == 0) onProgress(i.toFloat() / count)
            }
            enc.signalEndOfInputStream()
            var guard = 0
            while (!videoEos) {
                if (isCancelled()) throw CancellationException("dibatalkan")
                drainVideo(10_000)
                if (++guard > 1500) throw IOException("Encoder video tidak selesai")
            }
            if (!muxerStarted) throw IOException("Video kosong")
            onProgress(1f)
        } finally {
            stopFlag?.set(true)
            producer?.let { th ->
                runCatching { th.join(5_000) }
                // Bitmap hanya didaur ulang kalau thread penggambar benar-benar sudah berhenti.
                if (!th.isAlive) bitmaps.forEach { runCatching { it.recycle() } }
            }
            runCatching { gl?.release() }
            runCatching { enc.stop() }
            runCatching { enc.release() }
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }

    // ============================================================== OpenGL

    /** Menerima bitmap per frame dan menggambarnya ke permukaan input encoder dengan penanda waktu yang tepat. */
    private class GlFrameSink(surface: Surface, private val w: Int, private val h: Int) {
        private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var context: EGLContext = EGL14.EGL_NO_CONTEXT
        private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
        private var program = 0
        private var texture = 0
        private var uploaded = false
        private var aPos = 0
        private var aTex = 0
        private val surf = surface
        private val quad: java.nio.FloatBuffer = ByteBuffer.allocateDirect(16 * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                // x, y, u, v: sisi atas bitmap ada di v = 0.
                put(floatArrayOf(-1f, 1f, 0f, 0f, 1f, 1f, 1f, 0f, -1f, -1f, 0f, 1f, 1f, -1f, 1f, 1f))
                position(0)
            }

        init {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val ver = IntArray(2)
            if (!EGL14.eglInitialize(display, ver, 0, ver, 1)) throw IOException("EGL gagal dimulai")
            val attribs = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                0x3142, 1, // EGL_RECORDABLE_ANDROID
                EGL14.EGL_NONE,
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val num = IntArray(1)
            if (!EGL14.eglChooseConfig(display, attribs, 0, configs, 0, 1, num, 0) || num[0] <= 0) {
                throw IOException("Konfigurasi EGL tidak ditemukan")
            }
            context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
            eglSurface = EGL14.eglCreateWindowSurface(display, configs[0], surf, intArrayOf(EGL14.EGL_NONE), 0)
            if (!EGL14.eglMakeCurrent(display, eglSurface, eglSurface, context)) throw IOException("EGL gagal aktif")

            val vs = compile(GLES20.GL_VERTEX_SHADER, "attribute vec4 aPos;attribute vec2 aTex;varying vec2 vTex;void main(){gl_Position=aPos;vTex=aTex;}")
            val fs = compile(GLES20.GL_FRAGMENT_SHADER, "precision mediump float;varying vec2 vTex;uniform sampler2D uTex;void main(){gl_FragColor=texture2D(uTex,vTex);}")
            program = GLES20.glCreateProgram()
            GLES20.glAttachShader(program, vs)
            GLES20.glAttachShader(program, fs)
            GLES20.glLinkProgram(program)
            aPos = GLES20.glGetAttribLocation(program, "aPos")
            aTex = GLES20.glGetAttribLocation(program, "aTex")
            val tex = IntArray(1)
            GLES20.glGenTextures(1, tex, 0)
            texture = tex[0]
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        }

        private fun compile(type: Int, src: String): Int {
            val s = GLES20.glCreateShader(type)
            GLES20.glShaderSource(s, src)
            GLES20.glCompileShader(s)
            return s
        }

        fun draw(bitmap: Bitmap, ptsNs: Long) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
            if (!uploaded) {
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
                uploaded = true
            } else {
                GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, bitmap)
            }
            GLES20.glViewport(0, 0, w, h)
            GLES20.glUseProgram(program)
            quad.position(0)
            GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 16, quad)
            GLES20.glEnableVertexAttribArray(aPos)
            quad.position(2)
            GLES20.glVertexAttribPointer(aTex, 2, GLES20.GL_FLOAT, false, 16, quad)
            GLES20.glEnableVertexAttribArray(aTex)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            EGLExt.eglPresentationTimeANDROID(display, eglSurface, ptsNs)
            EGL14.eglSwapBuffers(display, eglSurface)
        }

        fun release() {
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, eglSurface)
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                EGL14.eglReleaseThread()
                EGL14.eglTerminate(display)
            }
            display = EGL14.EGL_NO_DISPLAY
            context = EGL14.EGL_NO_CONTEXT
            eglSurface = EGL14.EGL_NO_SURFACE
            surf.release()
        }
    }
}
