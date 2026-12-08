package app.tunes.recognize

import java.io.IOException
import java.util.Base64
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

data class RecognizedTrack(val title: String, val artist: String, val cover: String?)

/**
 * Pencocokan sidik jari ke layanan Shazam (jalur tidak resmi, bisa berubah sewaktu-waktu). Yang dikirim hanya
 * sidik jari (bukan rekaman suara), tanpa akun; lokasi dan zona waktu diisi angka tetap, bukan milik pengguna.
 */
class ShazamClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .build()

    /** null = tidak ada yang cocok; [IOException] = jaringan / layanan bermasalah. */
    suspend fun match(signature: ByteArray, durationMs: Int): RecognizedTrack? {
        val now = System.currentTimeMillis()
        val body = buildJsonObject {
            putJsonObject("geolocation") {
                put("altitude", 0)
                put("latitude", 0)
                put("longitude", 0)
            }
            putJsonObject("signature") {
                put("samplems", durationMs)
                put("timestamp", now)
                put("uri", "data:audio/vnd.shazam.sig;base64," + Base64.getEncoder().encodeToString(signature))
            }
            put("timestamp", now)
            put("timezone", "Europe/London")
        }.toString()
        val url = "https://amp.shazam.com/discovery/v5/en/US/android/-/tag/" +
            "${UUID.randomUUID().toString().uppercase()}/${UUID.randomUUID()}" +
            "?sync=true&webv3=true&sampling=true&connected=&shazamapiversion=v3&sharehub=true&video=v3"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Dalvik/2.1.0 (Linux; U; Android 10; Pixel 4)")
            .header("Content-Language", "en_US")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        return parse(fetch(request))
    }

    /** Dibatalkan = panggilan jaringan ikut diputus, supaya mikrofon bisa langsung dilepas. */
    private suspend fun fetch(request: Request): String = suspendCancellableCoroutine { cont ->
        val call = http.newCall(request)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    response.use {
                        if (!it.isSuccessful) throw IOException("HTTP ${it.code}")
                        cont.resume(it.body?.string().orEmpty())
                    }
                } catch (e: IOException) {
                    cont.resumeWithException(e)
                }
            }
        })
    }

    private fun parse(text: String): RecognizedTrack? {
        val root = runCatching { Json.parseToJsonElement(text) as? JsonObject }.getOrNull()
            ?: throw IOException("Jawaban tidak dikenali")
        val track = root["track"] as? JsonObject ?: return null
        val title = track.string("title") ?: return null
        val images = track["images"] as? JsonObject
        return RecognizedTrack(
            title = title,
            artist = track.string("subtitle").orEmpty(),
            cover = images?.string("coverarthq") ?: images?.string("coverart"),
        )
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
}
