package app.tunes.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

/**
 * Riwayat kata kunci pencarian: yang terbaru paling depan, tanpa duplikat.
 * Maksimal 10 entri; kalau lebih, yang paling lama otomatis dihapus.
 * Disimpan di SharedPreferences supaya tidak perlu mengubah skema database lagu.
 */
class SearchHistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("search_history", Context.MODE_PRIVATE)

    private val _items = MutableStateFlow(load())
    val items: StateFlow<List<String>> = _items.asStateFlow()

    private fun load(): List<String> = try {
        val arr = JSONArray(prefs.getString(KEY, "[]") ?: "[]")
        List(arr.length()) { arr.getString(it) }.take(MAX)
    } catch (e: Exception) {
        emptyList()
    }

    private fun save(list: List<String>) {
        prefs.edit().putString(KEY, JSONArray(list).toString()).apply()
        _items.value = list
    }

    /** Catat kata kunci yang dicari. Bawaan nyala; kalau mati, pencarian baru tidak disimpan (yang sudah ada tetap sampai dihapus). */
    private val _recording = MutableStateFlow(prefs.getBoolean(RECORDING, true))
    val recording: StateFlow<Boolean> = _recording.asStateFlow()

    fun setRecording(on: Boolean) {
        prefs.edit().putBoolean(RECORDING, on).apply()
        _recording.value = on
    }

    fun add(query: String) {
        if (!_recording.value) return
        val q = query.trim()
        if (q.isEmpty()) return
        save((listOf(q) + _items.value.filterNot { it.equals(q, ignoreCase = true) }).take(MAX))
    }

    /** Gabung dari cadangan: yang sudah ada tetap di depan, sisanya menyusul tanpa duplikat. */
    fun mergeIn(queries: List<String>) {
        val cur = _items.value
        val extra = queries.map { it.trim() }
            .filter { q -> q.isNotEmpty() && cur.none { it.equals(q, ignoreCase = true) } }
            .distinctBy { it.lowercase() }
        if (extra.isNotEmpty()) save((cur + extra).take(MAX))
    }

    fun remove(query: String) = save(_items.value.filterNot { it == query })

    fun clear() = save(emptyList())

    private companion object {
        const val KEY = "items"
        const val RECORDING = "recording"
        const val MAX = 10
    }
}
