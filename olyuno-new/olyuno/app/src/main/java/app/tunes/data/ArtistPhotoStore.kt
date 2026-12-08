package app.tunes.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * Foto profil artis (dari halaman artis YouTube Music) untuk bagian "Andalanmu" di Beranda.
 * Kuncinya nama artis (huruf kecil, tanpa spasi di ujung). Disimpan di SharedPreferences supaya
 * tidak dicari ulang tiap aplikasi dibuka.
 */
class ArtistPhotoStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("artist_photos", Context.MODE_PRIVATE)

    private val _photos = MutableStateFlow(load())
    val photos: StateFlow<Map<String, String>> = _photos.asStateFlow()

    private fun load(): Map<String, String> = try {
        val o = JSONObject(prefs.getString(KEY, "{}") ?: "{}")
        buildMap { o.keys().forEach { k -> o.optString(k).takeIf { it.isNotBlank() }?.let { put(k, it) } } }
    } catch (e: Exception) {
        emptyMap()
    }

    fun put(name: String, url: String) {
        val next = _photos.value + (key(name) to url)
        _photos.value = next
        prefs.edit().putString(KEY, JSONObject(next).toString()).apply()
    }

    companion object {
        private const val KEY = "photos"
        fun key(name: String): String = name.trim().lowercase()
    }
}
