package app.tunes.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import org.json.JSONArray
import java.util.concurrent.TimeUnit

/** Status layanan yang diatur dari admin panel. [mode]: normal, gangguan, atau perbaikan. */
data class AppStatus(val mode: String, val message: String) {
    companion object {
        private val http = OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build()

        private val wsHttp = OkHttpClient.Builder().build()

        /**
         * Memberi sinyal seketika setiap [table] berubah (Supabase Realtime). Flow berakhir dengan error
         * kalau koneksi putus; pemanggil mengulang dan tetap punya cek berkala sebagai cadangan.
         */
        fun changes(table: String = "app_status"): Flow<Unit> = callbackFlow {
            val url = SUPABASE_URL.replaceFirst("https://", "wss://") +
                "/realtime/v1/websocket?apikey=$SUPABASE_ANON&vsn=1.0.0"
            val join = JSONObject()
                .put("topic", "realtime:public:$table")
                .put("event", "phx_join")
                .put("ref", "1")
                .put("payload", JSONObject().put("config", JSONObject().put("postgres_changes",
                    org.json.JSONArray().put(JSONObject().put("event", "*").put("schema", "public").put("table", table)))))
                .toString()
            val beat = JSONObject().put("topic", "phoenix").put("event", "heartbeat")
                .put("payload", JSONObject()).put("ref", "2").toString()
            val ws = wsHttp.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    webSocket.send(join)
                    launch { while (true) { delay(25_000); webSocket.send(beat) } }
                }
                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (text.contains("\"postgres_changes\"")) trySend(Unit)
                }
                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { close() }
                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { close(t) }
            })
            awaitClose { ws.cancel() }
        }

        /** Status terakhir yang diterima, disimpan supaya halaman gangguan/perbaikan langsung tampil saat aplikasi dibuka. Null = normal. */
        fun cached(context: android.content.Context): AppStatus? {
            val p = context.getSharedPreferences("service_status", android.content.Context.MODE_PRIVATE)
            val mode = p.getString("mode", null) ?: return null
            return if (mode == "gangguan" || mode == "perbaikan") AppStatus(mode, p.getString("message", "").orEmpty()) else null
        }

        fun saveCache(context: android.content.Context, s: AppStatus) {
            context.getSharedPreferences("service_status", android.content.Context.MODE_PRIVATE).edit()
                .putString("mode", s.mode).putString("message", s.message).apply()
        }

        /** True setelah cek status pertama selesai (berhasil atau gagal); dipakai splash supaya aplikasi tidak terlihat sekejap. */
        val firstCheckDone = kotlinx.coroutines.flow.MutableStateFlow(false)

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
