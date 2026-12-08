package app.tunes.data

import android.content.Context
import android.net.ConnectivityManager
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Laporan error anonim untuk Monitor admin: jenis, nama error, lokasi kode, versi. Tanpa pesan error atau data pengguna. */
object ErrorReporter {
    private const val PREFS = "error_report"
    private val http = OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build()
    private val recent = ConcurrentHashMap<String, Long>()

    /** [kind]: crash, playback, atau load. Laporan yang sama dikirim paling banyak sekali per menit. */
    fun report(context: Context, kind: String, name: String, location: String = "") {
        val app = context.applicationContext
        val key = "$kind|$name|$location"
        val now = System.currentTimeMillis()
        if (now - (recent[key] ?: 0L) < 60_000) return
        if (app.getSystemService(ConnectivityManager::class.java)?.activeNetwork == null) return
        recent[key] = now
        thread {
            runCatching {
                val body = JSONObject()
                    .put("p_kind", kind)
                    .put("p_name", name)
                    .put("p_location", location)
                    .put("p_version", app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty())
                val req = Request.Builder()
                    .url("$SUPABASE_URL/rest/v1/rpc/report_error")
                    .header("apikey", SUPABASE_ANON)
                    .post(body.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                http.newCall(req).execute().close()
            }
        }
    }

    /** Nama exception paling dalam dan baris kode Olyuno tempat terjadinya. */
    fun describe(error: Throwable): Pair<String, String> {
        var root = error
        var depth = 0
        while (depth++ < 8) root = root.cause ?: break
        val frame = root.stackTrace.firstOrNull { it.className.startsWith("app.tunes") } ?: root.stackTrace.firstOrNull()
        return root.javaClass.simpleName to (frame?.let { "${it.fileName}:${it.lineNumber}" } ?: "")
    }

    /** Dipakai saat proses sedang mati: disimpan dulu, dikirim saat aplikasi dibuka lagi. */
    fun saveCrash(context: Context, error: Throwable) {
        val (name, location) = describe(error)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("name", name).putString("location", location).commit()
    }

    fun sendSaved(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val name = prefs.getString("name", null) ?: return
        report(context, "crash", name, prefs.getString("location", "").orEmpty())
        prefs.edit().clear().apply()
    }
}
