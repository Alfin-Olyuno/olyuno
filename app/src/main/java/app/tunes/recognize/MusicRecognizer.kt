package app.tunes.recognize

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.IOException
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Mikrofon tidak bisa dibuka atau sedang dipakai aplikasi lain. */
class MicUnavailableException : Exception()

/**
 * Merekam dari mikrofon lalu mencocokkan di detik ke-4, 8, dan 12; berhenti begitu ketemu. Rekaman hanya ada
 * di memori dan tidak disimpan. Membatalkan coroutine langsung melepas mikrofon.
 */
class MusicRecognizer(private val client: ShazamClient = ShazamClient()) {

    /** Pemanggil wajib sudah memegang izin RECORD_AUDIO. [onLevel] = volume 0..1 untuk animasi. */
    @SuppressLint("MissingPermission")
    suspend fun recognize(onLevel: (Float) -> Unit): RecognizedTrack? = withContext(Dispatchers.IO) {
        val rate = ShazamSignature.SAMPLE_RATE
        val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (min <= 0) throw MicUnavailableException()
        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION, // paling sedikit diolah (tanpa peredam bising)
                rate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                max(min, rate * 2), // 1 detik, supaya tidak ada sampel hilang saat menunggu jaringan
            )
        } catch (e: IllegalArgumentException) {
            throw MicUnavailableException()
        }
        try {
            if (record.state != AudioRecord.STATE_INITIALIZED) throw MicUnavailableException()
            runCatching { record.startRecording() }
            if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) throw MicUnavailableException()

            coroutineScope<RecognizedTrack?> {
                val signature = ShazamSignature()
                val buffer = ShortArray(1600) // 0,1 detik
                var networkError: IOException? = null
                var answered = false
                for (second in intArrayOf(4, 8, 12)) {
                    while (signature.sampleCount < second * rate) {
                        ensureActive()
                        val n = record.read(buffer, 0, buffer.size)
                        if (n <= 0) throw MicUnavailableException()
                        signature.feed(buffer, n)
                        onLevel(level(buffer, n))
                    }
                    if (signature.peakCount == 0) continue // hening
                    val bytes = signature.encode()
                    val ms = signature.durationMs
                    val request = async { runCatching { client.match(bytes, ms) } }
                    // Selama menunggu jawaban, mikrofon tetap dibaca supaya sidik jari berikutnya utuh.
                    while (!request.isCompleted && signature.sampleCount < 12 * rate) {
                        ensureActive()
                        val n = record.read(buffer, 0, buffer.size)
                        if (n <= 0) break
                        signature.feed(buffer, n)
                        onLevel(level(buffer, n))
                    }
                    val result = request.await()
                    ensureActive()
                    result.onSuccess { track ->
                        answered = true
                        if (track != null) return@coroutineScope track
                    }.onFailure { networkError = it as? IOException ?: IOException(it) }
                }
                if (!answered) networkError?.let { throw it }
                null
            }
        } finally {
            runCatching { record.stop() }
            record.release()
        }
    }

    private fun level(buffer: ShortArray, n: Int): Float {
        var sum = 0.0
        for (i in 0 until n) sum += buffer[i].toDouble() * buffer[i]
        val db = 20 * log10(sqrt(sum / n) / 32768.0 + 1e-9)
        return ((db + 55) / 45).toFloat().coerceIn(0f, 1f)
    }
}
