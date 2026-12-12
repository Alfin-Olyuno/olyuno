// #Pemutar
package app.tunes.innertube

import java.util.concurrent.ConcurrentHashMap

/** Cache URL stream di memori; URL YouTube kedaluwarsa dalam beberapa jam */
class StreamResolver(
    private val innerTube: InnerTube,
    private val onLoudness: (String, Float) -> Unit = { _, _ -> },
    private val quality: () -> StreamTier = { StreamTier.Best },
) {
    private val cache = ConcurrentHashMap<String, AudioStream>()
    private val videoCache = ConcurrentHashMap<String, AudioStream>()

    /** Id versi video tiap lagu */
    private val counterparts = ConcurrentHashMap<String, String>()

    /** Stream video progresif untuk mode Video di pemutar */
    suspend fun resolveVideo(videoId: String, hint: VideoHint? = null): AudioStream {
        val now = System.currentTimeMillis()
        videoCache[videoId]?.takeIf { it.expiresAtMs > now }?.let { return it }
        val alt = counterparts[videoId] ?: try {
            (innerTube.videoCounterpart(videoId, hint) ?: "").also { counterparts[videoId] = it }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            "" // gagal mencari: coba id sendiri, dan cari lagi lain kali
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

    /** Tingkat yang akan dipakai untuk [videoId] */
    fun tierFor(videoId: String): StreamTier {
        val now = System.currentTimeMillis()
        return cache[videoId]?.takeIf { it.expiresAtMs > now }?.tier ?: quality()
    }

    fun invalidate(videoId: String) {
        cache.remove(videoId)
    }

    /** Buang semua stream di cache kecuali lagu [keepId], setelah kualitas diganti */
    fun dropExcept(keepId: String?) {
        cache.keys.filter { it != keepId }.forEach { cache.remove(it) }
        videoCache.keys.filter { it != keepId }.forEach { videoCache.remove(it) }
    }
}
