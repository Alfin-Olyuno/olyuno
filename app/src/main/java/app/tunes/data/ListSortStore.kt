package app.tunes.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Urutan yang bisa dipilih di halaman daftar lagu. [DEFAULT] = urutan asli halaman itu (mis. terakhir disukai). */
enum class SongSort { DEFAULT, TITLE, ARTIST, MOST_PLAYED, DURATION_ASC, DURATION_DESC }

/**
 * Pilihan urutan per halaman daftar (kunci = nama halaman, mis. "liked"), diingat antar sesi.
 * Nilai tak dikenal (mis. dari versi lain) dianggap [SongSort.DEFAULT].
 */
class ListSortStore(context: Context) {
    private val prefs = context.getSharedPreferences("list_sort", Context.MODE_PRIVATE)
    private val flows = HashMap<String, MutableStateFlow<SongSort>>()

    @Synchronized
    fun flow(key: String): StateFlow<SongSort> = flows.getOrPut(key) {
        MutableStateFlow(
            prefs.getString(key, null)?.let { name -> SongSort.entries.firstOrNull { it.name == name } } ?: SongSort.DEFAULT,
        )
    }.asStateFlow()

    @Synchronized
    fun set(key: String, sort: SongSort) {
        if (sort == SongSort.DEFAULT) prefs.edit().remove(key).apply() else prefs.edit().putString(key, sort.name).apply()
        flows.getOrPut(key) { MutableStateFlow(sort) }.value = sort
    }
}
