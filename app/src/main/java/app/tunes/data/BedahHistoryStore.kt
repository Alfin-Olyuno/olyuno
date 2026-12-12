package app.tunes.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Satu percakapan Olyuno AI = satu lagu: lagunya, model terakhir, dan obrolan "Tanya lebih lanjut".
 * Hasil analisisnya sendiri ada di cache LyricsAnalyzer; membuka entri memakai cache itu (atau memanggil AI lagi bila hilang).
 */
data class BedahEntry(
    val videoId: String,
    val title: String,
    val artist: String,
    val durationSec: Int,
    val thumbnail: String?,
    val model: String,
    val updatedAt: Long,
    /** (dariPengguna, teks). */
    val chat: List<Pair<Boolean, String>>,
    /** True kalau [title] sudah dibuat model (judul singkat); false = judul sementara dari pesan pertama. */
    val titled: Boolean = false,
)

/** Riwayat Olyuno AI, disimpan sebagai satu berkas JSON di filesDir (tidak ikut cadangan karena allowBackup mati). */
class BedahHistoryStore(context: Context) {
    private val file = File(context.filesDir, "bedah_history.json")
    private val lock = Any()

    private val _entries = MutableStateFlow(load())
    /** Terbaru di atas. */
    val entries: StateFlow<List<BedahEntry>> = _entries.asStateFlow()

    fun get(videoId: String): BedahEntry? = _entries.value.firstOrNull { it.videoId == videoId }

    fun upsert(entry: BedahEntry) {
        synchronized(lock) {
            // Judul yang sudah dibuat model tidak ditimpa lagi oleh judul sementara.
            val old = _entries.value.firstOrNull { it.videoId == entry.videoId }
            val e = if (old?.titled == true) entry.copy(title = old.title, titled = true) else entry
            val list = (listOf(e) + _entries.value.filter { it.videoId != entry.videoId }).take(MAX)
            _entries.value = list
            save(list)
        }
    }

    /** Pasang judul buatan model tanpa mengubah urutan atau waktu pembaruan. */
    fun setTitle(videoId: String, title: String) {
        synchronized(lock) {
            if (_entries.value.none { it.videoId == videoId }) return
            val list = _entries.value.map { if (it.videoId == videoId) it.copy(title = title, titled = true) else it }
            _entries.value = list
            save(list)
        }
    }

    fun remove(videoId: String) {
        synchronized(lock) {
            val list = _entries.value.filter { it.videoId != videoId }
            _entries.value = list
            save(list)
        }
    }

    /** Semua percakapan (terbaru di atas) untuk disimpan ke akun Olyuno. */
    fun exportAll(): List<BedahEntry> = _entries.value

    /** Gabungkan dari akun: per lagu, yang lebih baru dipakai. Judul buatan model tidak diganti judul sementara. */
    fun mergeImported(incoming: List<BedahEntry>) {
        if (incoming.isEmpty()) return
        synchronized(lock) {
            val byId = LinkedHashMap<String, BedahEntry>()
            _entries.value.forEach { byId[it.videoId] = it }
            incoming.forEach { e ->
                val old = byId[e.videoId]
                if (old == null || e.updatedAt > old.updatedAt) {
                    byId[e.videoId] = if (old?.titled == true && !e.titled) e.copy(title = old.title, titled = true) else e
                }
            }
            val list = byId.values.sortedByDescending { it.updatedAt }.take(MAX)
            if (list == _entries.value) return
            _entries.value = list
            save(list)
        }
    }

    fun clear() {
        synchronized(lock) {
            _entries.value = emptyList()
            runCatching { file.delete() }
        }
    }

    private fun load(): List<BedahEntry> = runCatching {
        if (!file.exists()) return@runCatching emptyList<BedahEntry>()
        val arr = JSONArray(file.readText())
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("videoId")
            if (id.isEmpty()) return@mapNotNull null
            val chat = o.optJSONArray("chat")?.let { c ->
                (0 until c.length()).mapNotNull { j ->
                    val m = c.optJSONObject(j) ?: return@mapNotNull null
                    m.optString("text").takeIf { it.isNotEmpty() }?.let { m.optBoolean("user") to it }
                }
            }.orEmpty()
            BedahEntry(
                videoId = id,
                title = o.optString("title"),
                artist = o.optString("artist"),
                durationSec = o.optInt("durationSec"),
                thumbnail = if (o.isNull("thumbnail")) null else o.optString("thumbnail").takeIf { it.isNotEmpty() },
                model = o.optString("model"),
                updatedAt = o.optLong("updatedAt"),
                chat = chat,
                titled = o.optBoolean("titledV2", false),
            )
        }
    }.getOrDefault(emptyList())

    private fun save(list: List<BedahEntry>) {
        runCatching {
            val arr = JSONArray()
            list.forEach { e ->
                arr.put(
                    JSONObject()
                        .put("videoId", e.videoId).put("title", e.title).put("artist", e.artist)
                        .put("durationSec", e.durationSec).put("thumbnail", e.thumbnail ?: JSONObject.NULL)
                        .put("model", e.model).put("updatedAt", e.updatedAt).put("titledV2", e.titled)
                        .put("chat", JSONArray(e.chat.map { JSONObject().put("user", it.first).put("text", it.second) })),
                )
            }
            file.writeText(arr.toString())
        }
    }

    private companion object { const val MAX = 50 }
}
