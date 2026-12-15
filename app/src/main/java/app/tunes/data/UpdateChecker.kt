// #Notifikasi
package app.tunes.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/** Info versi baru dari server Olyuno */
data class UpdateInfo(
    val versionName: String,
    val date: String,
    val notes: List<String>,
)

/** Hasil satu kali pengecekan */
sealed interface UpdateResult {
    data object Latest : UpdateResult
    data class Available(val info: UpdateInfo) : UpdateResult
    data object Failed : UpdateResult
}

/** Cek pembaruan: membaca rilis terbaru GitHub lalu membandingkan nama tag dengan versi terpasang */
object UpdateChecker {
    const val DOWNLOAD_URL = "https://olyuno.my.id"
    private const val CHECK_URL = "https://api.github.com/repos/Alfin-Olyuno/olyuno/releases/latest"

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun check(currentName: String): UpdateResult = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(CHECK_URL)
                .header("Accept", "application/vnd.github+json")
                .header("Cache-Control", "no-cache")
                .build()
            client.newCall(req).execute().use { res ->
                // 404 = repo belum punya rilis sama sekali: tidak ada pembaruan
                if (res.code == 404) return@runCatching UpdateResult.Latest
                if (!res.isSuccessful) return@runCatching UpdateResult.Failed
                val j = JSONObject(res.body?.string().orEmpty())
                val name = versionOf(j.getString("tag_name"))
                if (compareNames(name, currentName) <= 0) return@runCatching UpdateResult.Latest
                UpdateResult.Available(
                    UpdateInfo(name, formatDate(j.optString("published_at")), parseNotes(j.optString("body"))),
                )
            }
        }.getOrDefault(UpdateResult.Failed)
    }

    /** Deskripsi rilis -> isi bagian "Catatan Perubahan" tanpa baris Versi; tanpa bagian itu, 8 baris pertama */
    internal fun parseNotes(body: String): List<String> {
        val lines = body.lines().map { it.trim() }
        val start = lines.indexOfFirst { it.startsWith("#") && it.trimStart('#', ' ').equals("Catatan Perubahan", ignoreCase = true) }
        val changes = if (start < 0) emptyList() else {
            cleanNotes(lines.drop(start + 1).takeWhile { !it.startsWith("## ") })
                .filterNot { it.startsWith("Versi:", ignoreCase = true) }
        }
        return changes.ifEmpty { cleanNotes(lines).take(8) }
    }

    private fun cleanNotes(lines: List<String>): List<String> = lines
        .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("---") && !it.startsWith("```") }
        .map { it.trimStart('-', '*', '•', ' ').replace("**", "").trim() }
        .filter { it.isNotEmpty() }

    private fun formatDate(iso: String): String = runCatching {
        val d = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT).apply { timeZone = TimeZone.getTimeZone("UTC") }.parse(iso)!!
        DateFormat.getDateInstance(DateFormat.MEDIUM).format(d)
    }.getOrDefault("")

    private val VERSION_RE = Regex("""\d+(?:\.\d+)*""")

    /** Ambil angka versinya saja dari nama tag atau versionName */
    internal fun versionOf(raw: String): String = VERSION_RE.find(raw)?.value ?: raw.trim()

    /** Bandingkan "1.0.10" vs "1.0.9" per angka; >0 kalau [a] lebih baru */
    internal fun compareNames(a: String, b: String): Int {
        val x = versionOf(a).split('.').map { it.toIntOrNull() ?: 0 }
        val y = versionOf(b).split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }
            if (d != 0) return d
        }
        return 0
    }
}
