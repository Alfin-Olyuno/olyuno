package app.tunes.player

import android.content.Context
import app.tunes.OlyunoApp
import app.tunes.data.SUPABASE_ANON
import app.tunes.data.SUPABASE_URL
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * Push pengumuman lewat Firebase Cloud Messaging. Server (Supabase) hanya mengirim "bangun" tanpa isi pengumuman;
 * isinya tetap diambil dari tabel pengumuman lewat [checkAnnouncementsNow], jadi logika notifikasi cuma ada satu.
 * Kalau google-services.json belum dipasang saat build, semua ini dilewati dan pemeriksaan berkala yang jalan.
 */
class AnnouncementPushService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        PushRegistrar.register(applicationContext, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val app = applicationContext as? OlyunoApp ?: return
        // Layanan FCM hanya punya ~20 detik; batasi supaya tidak digantung jaringan lambat (pekerja berkala jadi cadangan).
        runCatching { runBlocking { withTimeoutOrNull(15_000L) { checkAnnouncementsNow(app) } } }
    }
}

object PushRegistrar {
    private val io = Executors.newSingleThreadExecutor()
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /** Ambil token FCM perangkat ini lalu daftarkan ke server. Aman dipanggil tiap app dibuka. */
    fun init(context: Context) {
        val app = context.applicationContext
        if (runCatching { FirebaseApp.getApps(app).isEmpty() }.getOrDefault(true)) return // belum ada google-services.json
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token -> if (!token.isNullOrBlank()) register(app, token) }
        }
    }

    fun register(context: Context, token: String) {
        val lang = context.resources.configuration.locales.get(0)?.language.orEmpty()
        io.execute {
            runCatching {
                val body = JSONObject().put("p_token", token).put("p_lang", lang)
                val req = Request.Builder()
                    .url("$SUPABASE_URL/rest/v1/rpc/register_device_token")
                    .header("apikey", SUPABASE_ANON)
                    .post(body.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                http.newCall(req).execute().close()
            }
        }
    }
}
