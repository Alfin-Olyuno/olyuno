package app.tunes.recognize

import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sin

/**
 * Pembuat "sidik jari" audio berformat Shazam (PCM 16 kHz mono 16-bit): FFT 2048 titik tiap 128 sampel,
 * lalu hanya puncak frekuensi 250-5500 Hz yang disimpan. Mengikuti protokol yang didokumentasikan proyek
 * SongRec. Kotlin murni (tanpa Android), satu objek untuk satu rekaman, tidak aman dipakai dua thread.
 */
class ShazamSignature {
    private class Peak(val pass: Int, val magnitude: Int, val bin: Int)

    private val ring = ShortArray(FFT)
    private var ringPos = 0
    private var pending = 0
    private val ffts = Array(HISTORY) { FloatArray(BINS) }
    private val spreads = Array(HISTORY) { FloatArray(BINS) }
    private var fftPos = 0
    private var spreadPos = 0
    private var spreadCount = 0
    private val re = DoubleArray(FFT)
    private val im = DoubleArray(FFT)
    private val bands = Array(4) { ArrayList<Peak>() }

    var sampleCount = 0
        private set
    val durationMs: Int get() = (sampleCount * 1000L / SAMPLE_RATE).toInt()
    val peakCount: Int get() = bands.sumOf { it.size }

    fun feed(samples: ShortArray, length: Int = samples.size) {
        for (i in 0 until length) {
            ring[ringPos] = samples[i]
            ringPos = (ringPos + 1) % FFT
            sampleCount++
            if (++pending == STEP) {
                pending = 0
                doFft()
                spreadPeaks()
                if (spreadCount >= 46) findPeaks()
            }
        }
    }

    private fun doFft() {
        for (i in 0 until FFT) {
            re[i] = ring[(ringPos + i) % FFT] * WINDOW[i]
            im[i] = 0.0
        }
        fft(re, im)
        val out = ffts[fftPos]
        for (i in 0 until BINS) out[i] = max((re[i] * re[i] + im[i] * im[i]) / 131072.0, 1e-10).toFloat()
        fftPos = (fftPos + 1) % HISTORY
    }

    private fun spreadPeaks() {
        val spread = spreads[spreadPos]
        ffts[(fftPos - 1 + HISTORY) % HISTORY].copyInto(spread)
        for (p in 0 until BINS - 2) spread[p] = max(spread[p], max(spread[p + 1], spread[p + 2]))
        for (p in 0 until BINS) {
            var m = spread[p]
            for (back in SPREAD_BACK) {
                val former = spreads[(spreadPos - back + HISTORY) % HISTORY]
                m = max(m, former[p])
                former[p] = m
            }
        }
        spreadPos = (spreadPos + 1) % HISTORY
        spreadCount++
    }

    private fun findPeaks() {
        val fft = ffts[(fftPos - 46 + HISTORY) % HISTORY]
        val near = spreads[(spreadPos - 49 + HISTORY) % HISTORY]
        for (bin in 10..1014) {
            val v = fft[bin]
            if (v < MIN_VALUE || v < near[bin - 1]) continue
            var limit = 0f
            for (o in FREQ_OFFSETS) limit = max(limit, near[bin + o])
            if (v <= limit) continue
            for (o in TIME_OFFSETS) limit = max(limit, spreads[(spreadPos + o + HISTORY) % HISTORY][bin - 1])
            if (v <= limit) continue

            val mag = magnitude(v)
            val before = magnitude(fft[bin - 1])
            val after = magnitude(fft[bin + 1])
            val curve = mag * 2 - before - after
            if (curve <= 0f) continue
            val corrected = bin * 64 + ((after - before) * 32 / curve).toInt()
            val hz = corrected * (SAMPLE_RATE / 2f / 1024f / 64f)
            val band = when {
                hz < 250f -> continue
                hz < 520f -> 0
                hz < 1450f -> 1
                hz < 3500f -> 2
                hz <= 5500f -> 3
                else -> continue
            }
            bands[band].add(Peak(spreadCount - 46, mag.toInt(), corrected))
        }
    }

    private fun magnitude(v: Float): Float = ln(max(v, MIN_VALUE)) * 1477.3f + 6144f

    /** Bentuk biner signature (header 48 byte + puncak per pita), little-endian, dengan CRC32. */
    fun encode(): ByteArray {
        val body = ByteArrayOutputStream()
        body.le32(0x40000000)
        body.le32(0) // ukuran, diisi di bawah
        for (band in bands.indices) {
            val peaks = bands[band]
            if (peaks.isEmpty()) continue
            val data = ByteArrayOutputStream()
            var pass = 0
            for (p in peaks) {
                if (p.pass - pass >= 255) {
                    data.write(0xff)
                    data.le32(p.pass)
                    pass = p.pass
                }
                data.write(p.pass - pass)
                data.le16(p.magnitude)
                data.le16(p.bin)
                pass = p.pass
            }
            body.le32(0x60030040 + band)
            body.le32(data.size())
            data.writeTo(body)
            repeat((4 - data.size() % 4) % 4) { body.write(0) }
        }
        val contents = body.toByteArray()

        val out = ByteArrayOutputStream()
        out.le32(0xcafe2580.toInt())
        out.le32(0) // CRC32, diisi di bawah
        out.le32(contents.size)
        out.le32(0x94119c00.toInt())
        repeat(3) { out.le32(0) }
        out.le32(3 shl 27) // id sample rate 16000 Hz
        repeat(2) { out.le32(0) }
        out.le32(sampleCount + (SAMPLE_RATE * 0.24).toInt())
        out.le32((15 shl 19) + 0x40000)
        out.write(contents)
        val bytes = out.toByteArray()
        putLe32(bytes, 52, contents.size)
        val crc = CRC32().apply { update(bytes, 8, bytes.size - 8) }
        putLe32(bytes, 4, crc.value.toInt())
        return bytes
    }

    private fun ByteArrayOutputStream.le16(v: Int) {
        write(v and 0xff)
        write((v ushr 8) and 0xff)
    }

    private fun ByteArrayOutputStream.le32(v: Int) {
        le16(v and 0xffff)
        le16(v ushr 16)
    }

    private fun putLe32(b: ByteArray, at: Int, v: Int) {
        for (i in 0..3) b[at + i] = (v ushr (8 * i)).toByte()
    }

    companion object {
        const val SAMPLE_RATE = 16000
        private const val FFT = 2048
        private const val BINS = FFT / 2 + 1
        private const val STEP = 128
        private const val HISTORY = 256
        private const val MIN_VALUE = 1f / 64f
        private val SPREAD_BACK = intArrayOf(1, 3, 6)
        private val FREQ_OFFSETS = intArrayOf(-10, -7, -4, -3, 1, 2, 5, 8)
        private val TIME_OFFSETS = intArrayOf(-53, -45, 165, 172, 179, 186, 193, 200, 214, 221, 228, 235, 242, 249)

        private val WINDOW = DoubleArray(FFT) { 0.5 * (1 - cos(2 * PI * (it + 1) / (FFT + 1))) }
        private val COS = DoubleArray(FFT / 2) { cos(-2 * PI * it / FFT) }
        private val SIN = DoubleArray(FFT / 2) { sin(-2 * PI * it / FFT) }

        /** FFT radix-2 di tempat untuk panjang [FFT]. */
        private fun fft(re: DoubleArray, im: DoubleArray) {
            var j = 0
            for (i in 1 until FFT) {
                var bit = FFT shr 1
                while (j and bit != 0) {
                    j = j xor bit
                    bit = bit shr 1
                }
                j = j or bit
                if (i < j) {
                    re[i] = re[j].also { re[j] = re[i] }
                    im[i] = im[j].also { im[j] = im[i] }
                }
            }
            var len = 2
            while (len <= FFT) {
                val half = len / 2
                val stride = FFT / len
                for (start in 0 until FFT step len) {
                    for (k in 0 until half) {
                        val a = start + k
                        val b = a + half
                        val wr = COS[k * stride]
                        val wi = SIN[k * stride]
                        val tr = re[b] * wr - im[b] * wi
                        val ti = re[b] * wi + im[b] * wr
                        re[b] = re[a] - tr
                        im[b] = im[a] - ti
                        re[a] += tr
                        im[a] += ti
                    }
                }
                len = len shl 1
            }
        }
    }
}
