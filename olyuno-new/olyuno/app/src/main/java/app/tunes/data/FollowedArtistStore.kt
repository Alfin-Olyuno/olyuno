package app.tunes.data

import android.content.Context
import app.tunes.innertube.CollectionKind
import app.tunes.innertube.CollectionRef
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Artis yang diikuti. Tanpa login ini satu-satunya penyimpanan (lokal). Setelah login, isinya jadi cermin
 * daftar langganan akun YouTube Music supaya tombol Ikuti langsung tahu statusnya tanpa memuat ulang.
 */
class FollowedArtistStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("followed_artists", Context.MODE_PRIVATE)

    private val _artists = MutableStateFlow(load())
    val artists: StateFlow<List<CollectionRef>> = _artists.asStateFlow()

    private fun load(): List<CollectionRef> = try {
        val a = JSONArray(prefs.getString(KEY, "[]") ?: "[]")
        (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i)
            val title = o.optString("t").ifBlank { return@mapNotNull null }
            CollectionRef(
                CollectionKind.ARTIST, title, o.optString("id").takeIf { it.isNotBlank() }, null,
                null, o.optString("th").takeIf { it.isNotBlank() },
            )
        }
    } catch (e: Exception) {
        emptyList()
    }

    private fun save(list: List<CollectionRef>) {
        _artists.value = list
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("id", it.browseId ?: "").put("t", it.title).put("th", it.thumbnail ?: "")) }
        prefs.edit().putString(KEY, a.toString()).apply()
    }

    fun isFollowing(ref: CollectionRef): Boolean = _artists.value.any { matches(it, ref) }

    fun add(ref: CollectionRef) {
        if (!isFollowing(ref)) save(listOf(ref.copy(kind = CollectionKind.ARTIST)) + _artists.value)
    }

    fun remove(ref: CollectionRef) = save(_artists.value.filterNot { matches(it, ref) })

    /** Ganti seluruh isi dengan daftar dari akun (akun = sumber kebenaran saat login). */
    fun replaceAll(list: List<CollectionRef>) = save(list.distinctBy { it.browseId ?: it.title.lowercase() })

    private fun matches(a: CollectionRef, b: CollectionRef): Boolean =
        (a.browseId != null && a.browseId == b.browseId) || a.title.trim().equals(b.title.trim(), ignoreCase = true)

    companion object {
        private const val KEY = "list"
    }
}
