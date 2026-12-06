package app.tunes.player

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.os.BatteryManager
import android.os.PowerManager
import android.os.StatFs
import app.tunes.data.PlaybackPrefsStore
import app.tunes.innertube.SongItem
import app.tunes.innertube.isLocal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Unduh otomatis lagu Favorit supaya bisa diputar offline. Dibuat ringan: bawaan MATI, hanya jalan saat
 * aplikasi hidup (tanpa layanan latar / WorkManager), hanya di jaringan tak berkuota (Wi-Fi), tidak saat baterai
 * rendah (<30% dan tidak mengisi) atau Penghemat daya aktif, tidak saat ruang kosong kurang dari 1,5 GB, dan
 * tidak saat Hemat data nyala. Hanya 2 lagu sekaligus, menunggu unduhan lain (buatan pengguna) selesai dulu.
 * Yang diperhatikan hanya [limit] Favorit terbaru; lagu yang gagal tidak diulang terus-menerus.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class AutoDownloader(
    private val context: Context,
    private val downloads: SongDownloads,
    private val prefs: PlaybackPrefsStore,
    private val liked: Flow<List<SongItem>>,
    private val scope: CoroutineScope,
) {
    fun start() {
        scope.launch {
            combine(liked, prefs.autoDownloadFavorites, prefs.autoDownloadLimit, downloads.online) { l, on, lim, online ->
                if (on && online) l.take(lim) else emptyList()
            }
                .debounce(30_000) // jangan membebani saat aplikasi baru dibuka atau saat Favorit berubah beruntun
                .collectLatest { wanted -> if (wanted.isNotEmpty()) run(wanted) }
        }
    }

    private suspend fun run(wanted: List<SongItem>) {
        var rounds = 0
        while (scope.isActive && rounds < MAX_ROUNDS) {
            if (!allowed()) return
            val known = downloads.entries.value.map { it.song.videoId }.toSet()
            val todo = wanted.filter { it.videoId.isNotBlank() && !it.isLocal && it.videoId !in known }
            if (todo.isEmpty()) return
            todo.take(BATCH).forEach { downloads.enqueue(it) }
            rounds++
            delay(3_000)
            withTimeoutOrNull(10 * 60_000L) { downloads.progress.first { it.isEmpty() } }
        }
    }

    private fun allowed(): Boolean {
        if (!prefs.autoDownloadFavorites.value || prefs.dataSaver.value) return false
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            if (cm.isActiveNetworkMetered) return false
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            if (pm.isPowerSaveMode) return false
            val b: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (b != null) {
                val level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                val status = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
                if (!charging && level >= 0 && level * 100 / scale < MIN_BATTERY_PERCENT) return false
            }
            StatFs(context.filesDir.path).availableBytes >= MIN_FREE_BYTES
        } catch (e: Exception) {
            false
        }
    }

    private companion object {
        const val BATCH = 2
        const val MAX_ROUNDS = 200
        const val MIN_BATTERY_PERCENT = 30
        const val MIN_FREE_BYTES = 1_500L * 1024 * 1024
    }
}
