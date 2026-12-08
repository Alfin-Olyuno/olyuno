package app.tunes.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Geseran waktu lirik per lagu (ms), kunci = videoId. Positif = lirik tampil lebih cepat dari aslinya,
 * negatif = lebih lambat. Nol tidak disimpan. Rentang dibatasi ±[MAX_MS].
 */
class LyricsOffsetStore(context: Context) {
    private val prefs = context.getSharedPreferences("lyrics_offsets", Context.MODE_PRIVATE)

    private val _all = MutableStateFlow(
        prefs.all.mapNotNull { (k, v) -> (v as? Int)?.takeIf { it != 0 }?.let { k to it } }.toMap(),
    )
    val all: StateFlow<Map<String, Int>> = _all.asStateFlow()

    fun set(videoId: String, ms: Int) {
        val v = ms.coerceIn(-MAX_MS, MAX_MS)
        if (v == 0) {
            prefs.edit().remove(videoId).apply()
            _all.value = _all.value - videoId
        } else {
            prefs.edit().putInt(videoId, v).apply()
            _all.value = _all.value + (videoId to v)
        }
    }

    /** Hapus semua geseran (pindah ke akun Olyuno lain). */
    fun clear() {
        prefs.edit().clear().apply()
        _all.value = emptyMap()
    }

    /** Gabungkan dari cadangan: lagu yang sudah punya geseran di perangkat ini tidak ditimpa. */
    fun mergeImported(incoming: Map<String, Int>) {
        incoming.forEach { (id, ms) -> if (id !in _all.value) set(id, ms) }
    }

    companion object {
        const val MAX_MS = 10_000
        const val STEP_MS = 100
    }
}
