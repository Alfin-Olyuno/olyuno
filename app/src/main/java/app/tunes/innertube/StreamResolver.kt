package app.tunes.innertube

import java.util.concurrent.ConcurrentHashMap

/**
 * Cache URL stream di memori; URL YouTube kedaluwarsa dalam beberapa jam.
 *
 * [quality] memberi tingkat bitrate yang berlaku saat ini (sudah diputuskan dari pengaturan + jaringan).
 * Stream yang sudah ada di cache tetap dipakai apa adanya supaya satu lagu tidak berganti format di
 * tengah pemutaran; pengaturan baru berlaku untuk lagu berikutnya lewat [dropExcept].
 */
class StreamResolver(
    private val innerTube: InnerTube,
    private val onLoudness: (String, Float) -> Unit = { _, _ -> },
    private val quality: () -> StreamTier = { StreamTier.Best },
) {
    private val cache = ConcurrentHashMap<String, AudioStream>()
    private val videoCache = ConcurrentHashMap<String, AudioStream>()

    /** Id versi video tiap lagu ("" = sudah dicari dan memang tidak ada). Hasilnya tetap dipakai saat URL kedaluwarsa. */
    private val counterparts = ConcurrentHashMap<String, String>()

    /**
     * Stream video progresif (gambar + suara) untuk mode Video di pemutar; suaranya tidak dipakai.
     * Id lagu sering hanya trek audio (sampul diam), jadi dicari dulu id klip videonya; kalau tidak ada
     * dipakai id lagu itu sendiri. Hasil di-cache atas id lagu supaya pemutar video tidak perlu tahu bedanya.
     */
    suspend fun resolveVideo(videoId: String, hint: VideoHint? = null): AudioStream {
        val now = System.currentTimeMillis()
        videoCache[videoId]?.takeIf { it.expiresAtMs > now }?.let { return it }
        val alt = counterparts[videoId] ?: try {
            (innerTube.videoCounterpart(videoId, hint) ?: "").also { counterparts[videoId] = it }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            "" // gagal mencari (mis. jaringan): coba id sendiri, dan cari lagi lain kali
        }
        val stream = if (alt.isNotEmpty()) {
            try {
                innerTube.resolveStream(alt, quality(), video = true)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                innerTube.resolveStream(videoId, quality(), video = true)
            }
        } else {
            innerTube.resolveStream(videoId, quality(), video = true)
        }
        return stream.also { videoCache[videoId] = it }
    }

    fun invalidateVideo(videoId: String) {
        videoCache.remove(videoId)
    }

    suspend fun resolve(videoId: String): AudioStream {
        val now = System.currentTimeMillis()
        cache[videoId]?.takeIf { it.expiresAtMs > now }?.let { return it }
        return innerTube.resolveStream(videoId, quality()).also {
            cache[videoId] = it
            it.loudnessDb?.let { db -> onLoudness(videoId, db) }
        }
    }

    /**
     * Tingkat yang akan dipakai untuk [videoId]: milik stream yang sedang di-cache (supaya sama dengan
     * format yang benar-benar diputar), kalau belum ada, tingkat yang berlaku sekarang. Dipakai sebagai
     * bagian kunci cache audio supaya byte dari format berbeda tidak tercampur.
     */
    fun tierFor(videoId: String): StreamTier {
        val now = System.currentTimeMillis()
        return cache[videoId]?.takeIf { it.expiresAtMs > now }?.tier ?: quality()
    }

    fun invalidate(videoId: String) {
        cache.remove(videoId)
    }

    /** Buang semua stream di cache kecuali lagu [keepId] (yang sedang diputar), setelah kualitas diganti. */
    fun dropExcept(keepId: String?) {
        cache.keys.filter { it != keepId }.forEach { cache.remove(it) }
        videoCache.keys.filter { it != keepId }.forEach { videoCache.remove(it) }
    }
}
