package app.tunes.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

/** Status layanan yang diatur dari admin panel. [mode]: normal, gangguan, atau perbaikan. */
data class AppStatus(val mode: String, val message: String) {
    companion object {
        private val http = OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build()

        /** null = status tidak bisa diambil. */
        suspend fun fetch(): AppStatus? = withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("$SUPABASE_URL/rest/v1/app_status?id=eq.1&select=mode,message")
                    .header("apikey", SUPABASE_ANON)
                    .build()
                http.newCall(req).execute().use { r ->
                    check(r.isSuccessful)
                    val row = JSONArray(r.body?.string().orEmpty()).getJSONObject(0)
                    AppStatus(row.optString("mode"), row.optString("message"))
                }
            }.getOrNull()
        }
    }
}
