package app.tunes.data

import android.content.Context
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

/** Keadaan sinkron untuk baris "Sinkronkan sekarang" di tab Anda. */
data class OlyunoSyncStatus(val running: Boolean = false, val lastOkMs: Long = 0L)

/**
 * Simpan data penting akun Olyuno ke Supabase: satu baris per akun di tabel `user_backups` (isinya format cadangan
 * [Backup]). Tabel dilindungi RLS, jadi tiap akun hanya bisa membaca dan mengubah barisnya sendiri.
 * Semua fungsi melempar [IOException] kalau sesi, jaringan, atau server bermasalah.
 */
class OlyunoSync(context: Context, private val auth: OlyunoAuth) {
    private val appCtx = context.applicationContext
    private val prefs = context.applicationContext.getSharedPreferences("olyuno_sync", Context.MODE_PRIVATE)

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(40, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    /** Sidik isi yang terakhir terkirim; sama dengan isi sekarang = tidak perlu kirim lagi. */
    fun lastHash(): String? = prefs.getString("hash", null)
    fun setLastHash(hash: String) = prefs.edit().putString("hash", hash).apply()

    /** Akun terakhir yang datanya disinkronkan di perangkat ini (untuk mendeteksi ganti akun). */
    fun lastUid(): String? = prefs.getString("uid", null)
    fun setLastUid(uid: String) = prefs.edit().putString("uid", uid).apply()

    /** Waktu (ms) sinkron terakhir yang berhasil; 0 = belum pernah. */
    fun lastOk(): Long = prefs.getLong("ok", 0L)
    fun setLastOk(ms: Long) = prefs.edit().putLong("ok", ms).apply()

    /** true = data lokal baru dikosongkan untuk akun ini dan belum diisi dari server; wajib ambil data akun sebelum mengirim apa pun. */
    fun needPull(): Boolean = prefs.getBoolean("need_pull", false)
    fun setNeedPull(v: Boolean) = prefs.edit().putBoolean("need_pull", v).apply()

    // Salinan data akun lama yang disimpan di perangkat saat pindah akun, dipakai lagi saat masuk ke akun itu.
    private fun pendingFile(uid: String) =
        java.io.File(java.io.File(appCtx.filesDir, "olyuno_pending"), uid.replace(Regex("[^A-Za-z0-9-]"), "_") + ".json")

    /** Simpan data lokal sebagai cadangan akun [uid]. Melempar [IOException] kalau gagal (jangan lanjut mengosongkan data). */
    suspend fun savePending(uid: String, json: String) = withContext(Dispatchers.IO) {
        val f = pendingFile(uid)
        f.parentFile?.mkdirs()
        val tmp = java.io.File(f.parentFile, f.name + ".tmp")
        tmp.writeText(json)
        if (!tmp.renameTo(f)) {
            f.delete()
            if (!tmp.renameTo(f)) throw IOException("pending save")
        }
    }

    /** Isi cadangan perangkat untuk akun [uid]; null = tidak ada. */
    suspend fun pending(uid: String): String? = withContext(Dispatchers.IO) {
        pendingFile(uid).takeIf { it.isFile }?.let { runCatching { it.readText() }.getOrNull() }
    }

    suspend fun clearPending(uid: String) = withContext(Dispatchers.IO) {
        pendingFile(uid).delete()
        Unit
    }

    /** Keluar akun atau gabung ke akun baru: sidik dan waktu terakhir dihapus supaya data dikirim ulang. Akun terakhir tetap diingat. */
    fun reset() = prefs.edit().remove("hash").remove("ok").apply()

    /** Isi cadangan akun; null = belum ada. */
    suspend fun fetch(): String? = withContext(Dispatchers.IO) {
        val token = auth.accessToken() ?: throw IOException("no session")
        val req = Request.Builder()
            .url("$SUPABASE_URL/rest/v1/user_backups?select=data&limit=1")
            .header("apikey", SUPABASE_ANON)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .get()
            .build()
        http.newCall(req).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw IOException("fetch ${r.code}")
            val arr = JSONArray(text)
            if (arr.length() == 0) null else arr.getJSONObject(0).optJSONObject("data")?.toString()
        }
    }

    /** Ganti isi cadangan akun dengan [json] (baris dibuat kalau belum ada). */
    suspend fun upload(json: String) {
        withContext(Dispatchers.IO) {
            val token = auth.accessToken() ?: throw IOException("no session")
            val uid = auth.user.value?.id ?: throw IOException("no user")
            val body = JSONObject()
                .put("user_id", uid)
                .put("data", JSONObject(json))
                .put("updated_at", java.time.Instant.now().toString())
                .toString()
            val req = Request.Builder()
                .url("$SUPABASE_URL/rest/v1/user_backups?on_conflict=user_id")
                .header("apikey", SUPABASE_ANON)
                .header("Authorization", "Bearer $token")
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(body.toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) throw IOException("upload ${r.code}")
            }
        }
    }
}
