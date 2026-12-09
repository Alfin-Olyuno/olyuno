package app.tunes.data

import android.content.Context
import android.net.ConnectivityManager
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * true selama admin menyalakan mode gangguan atau perbaikan. Dipakai pemutar (service) untuk menghentikan dan menolak
 * semua pemutaran, termasuk dari Dynamic Island, notifikasi, widget, dan tombol headset.
 * Offline = tidak diblokir, supaya lagu unduhan tetap bisa dibuka (sama seperti halaman status).
 */
object ServiceBlock {
    val blocked = MutableStateFlow(false)

    /** Diperbarui dari hasil cek status. [fresh] null = status tidak bisa diambil. */
    fun update(fresh: AppStatus?, offline: Boolean) {
        if (fresh != null) blocked.value = fresh.mode == "gangguan" || fresh.mode == "perbaikan"
        else if (offline) blocked.value = false
    }

    /** Dijalankan selama service pemutar hidup: perubahan dari admin masuk lewat Realtime, dicek tiap 15 detik sebagai cadangan. */
    suspend fun watch(context: Context) = coroutineScope {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        suspend fun check() = update(AppStatus.fetch(), cm?.activeNetwork == null)
        launch {
            while (true) {
                runCatching { AppStatus.changes().collect { check() } }
                delay(5_000)
            }
        }
        while (true) {
            check()
            delay(15_000)
        }
    }
}
