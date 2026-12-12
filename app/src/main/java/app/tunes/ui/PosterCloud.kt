package app.tunes.ui

import android.content.Context
import app.tunes.data.OlyunoAuth
import app.tunes.data.SUPABASE_ANON
import app.tunes.data.SUPABASE_URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Simpan poster (gambar JPEG) ke akun Olyuno: bucket privat `user-posters`, folder `<id akun>/`, plus `index.json`
 * (nama, waktu, dan catatan poster yang dihapus). Video Foto live tidak ikut. Maksimal [MAX_SYNC] poster terbaru.
 * Melempar [IOException] kalau sesi, jaringan, atau server bermasalah (tidak ada yang dihapus kalau gagal di tengah).
 */
internal class PosterCloud(private val auth: OlyunoAuth) {
    private class Entry(val id: String, val name: String, val time: Long)
    private class RemoteIndex(val posters: List<Entry>, val deleted: Set<String>, val raw: String?)

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(40, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    private fun request(url: String, token: String) =
        Request.Builder().url(url).header("apikey", SUPABASE_ANON).header("Authorization", "Bearer $token")

    /** Isi berkas; null = tidak ada (atau terlalu besar). */
    private fun getBytes(path: String, token: String): ByteArray? {
        val req = request("$SUPABASE_URL/storage/v1/object/authenticated/$BUCKET/$path", token).get().build()
        http.newCall(req).execute().use { r ->
            if (r.code == 404 || r.code == 400) return null
            if (!r.isSuccessful) throw IOException("poster get ${r.code}")
            val body = r.body ?: throw IOException("poster empty")
            if (body.contentLength() > MAX_BYTES) return null
            return body.bytes().takeIf { it.size <= MAX_BYTES }
        }
    }

    private fun put(path: String, token: String, bytes: ByteArray, mime: String) {
        val req = request("$SUPABASE_URL/storage/v1/object/$BUCKET/$path", token)
            .header("x-upsert", "true")
            .post(bytes.toRequestBody(mime.toMediaType()))
            .build()
        http.newCall(req).execute().use { r -> if (!r.isSuccessful) throw IOException("poster put ${r.code}") }
    }

    /** Hapus berkas; kegagalan diabaikan (akan dicoba lagi pada sinkron berikutnya). */
    private fun delete(path: String, token: String) {
        runCatching {
            val req = request("$SUPABASE_URL/storage/v1/object/$BUCKET/$path", token).delete().build()
            http.newCall(req).execute().use { }
        }
    }

    private fun fetchIndex(uid: String, token: String): RemoteIndex {
        val bytes = getBytes("$uid/index.json", token) ?: return RemoteIndex(emptyList(), emptySet(), null)
        val raw = String(bytes, Charsets.UTF_8)
        return try {
            val o = JSONObject(raw)
            val posters = ArrayList<Entry>()
            o.optJSONArray("posters")?.let { a ->
                for (i in 0 until a.length()) {
                    if (posters.size >= MAX_SYNC) break
                    val p = a.optJSONObject(i) ?: continue
                    val id = p.optString("id")
                    if (!ID.matches(id)) continue
                    posters += Entry(id, p.optString("name").take(100), p.optLong("time", 0).coerceAtLeast(0))
                }
            }
            val deleted = LinkedHashSet<String>()
            o.optJSONArray("deleted")?.let { a ->
                for (i in 0 until a.length()) {
                    if (deleted.size >= MAX_DELETED) break
                    val id = a.optString(i)
                    if (ID.matches(id)) deleted += id
                }
            }
            RemoteIndex(posters, deleted, raw)
        } catch (e: Exception) {
            RemoteIndex(emptyList(), emptySet(), raw)
        }
    }

    private fun indexJson(posters: List<Entry>, deleted: Collection<String>): String =
        JSONObject()
            .put("v", 1)
            .put("posters", JSONArray().also { a -> posters.forEach { a.put(JSONObject().put("id", it.id).put("name", it.name).put("time", it.time)) } })
            .put("deleted", JSONArray(deleted.toList()))
            .toString()

    /** Samakan poster perangkat ini dengan akun: unduh yang baru, unggah yang belum ada, dan terapkan penghapusan. */
    suspend fun sync(app: Context) {
        val uid = auth.user.value?.id ?: return
        val token = auth.accessToken() ?: throw IOException("no session")
        PosterGallery.load(app)
        val remote = withContext(Dispatchers.IO) { fetchIndex(uid, token) }

        // Catatan penghapusan gabungan (akun + perangkat ini), batas terbaru.
        val deleted = LinkedHashSet<String>().apply { addAll(remote.deleted); addAll(PosterGallery.deletedIds(app)) }
        while (deleted.size > MAX_DELETED) deleted.remove(deleted.first())

        // Dihapus di perangkat lain: hapus di sini juga.
        PosterGallery.items.toList().filter { it.id in deleted }.forEach { PosterGallery.removeLocalOnly(app, it.id) }

        // Unduh poster akun yang belum ada di perangkat ini.
        val have = PosterGallery.items.map { it.id }.toHashSet()
        val missingRemote = HashSet<String>()
        for (e in remote.posters.sortedByDescending { it.time }) {
            if (e.id in have || e.id in deleted) continue
            val bytes = withContext(Dispatchers.IO) { getBytes("$uid/${e.id}.jpg", token) }
            if (bytes == null) {
                missingRemote += e.id
                continue
            }
            if (PosterGallery.importRemote(app, e.id, e.name, e.time, bytes)) have += e.id else missingRemote += e.id
        }

        // Daftar akhir: poster di perangkat ini (nama dari perangkat ini menang), terbaru dulu, dibatasi.
        val final = PosterGallery.items.toList()
            .filter { it.id !in deleted }
            .map { Entry(it.id, it.name, it.time) }
            .sortedByDescending { it.time }
            .take(MAX_SYNC)
        val onServer = remote.posters.map { it.id }.toHashSet() - missingRemote

        withContext(Dispatchers.IO) {
            for (e in final) {
                if (e.id in onServer) continue
                val f = PosterGallery.jpgFile(app, e.id)
                if (f.isFile && f.length() in 1..MAX_BYTES.toLong()) put("$uid/${e.id}.jpg", token, f.readBytes(), "image/jpeg")
            }
            if (final.isNotEmpty() || deleted.isNotEmpty() || remote.raw != null) {
                val json = indexJson(final, deleted)
                if (json != remote.raw) put("$uid/index.json", token, json.toByteArray(Charsets.UTF_8), "application/json")
            }
            // Bersihkan berkas di server yang sudah dihapus atau melewati batas.
            val keep = final.map { it.id }.toHashSet()
            for (id in onServer + missingRemote) if (id !in keep) delete("$uid/$id.jpg", token)
        }
        PosterGallery.saveDeleted(app, deleted)
    }

    private companion object {
        const val BUCKET = "user-posters"
        const val MAX_SYNC = 30
        const val MAX_DELETED = 300
        const val MAX_BYTES = 3 * 1024 * 1024
        val ID = Regex("^[0-9]{10,16}$")
    }
}
