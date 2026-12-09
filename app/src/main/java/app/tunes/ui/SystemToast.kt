package app.tunes.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Toast bawaan perangkat untuk hasil aksi yang selesai (disimpan, disalin, ditambahkan, gagal) dan
 * pesan yang harus tetap tampil saat aplikasi di latar belakang. Proses, petunjuk layar, status, dan
 * pesan yang butuh tindakan memakai banner Olyuno ([TopMessages]). Semua teks diakhiri titik,
 * kecuali yang berakhir …, ? atau !.
 * Aman dipanggil dari thread mana pun; toast baru menggantikan yang lama supaya tidak mengantre.
 */
object SystemToast {
    private var app: Context? = null
    private val main = Handler(Looper.getMainLooper())
    private var last: Toast? = null

    fun init(context: Context) {
        app = context.applicationContext
    }

    fun show(text: String, long: Boolean = false) {
        val ctx = app ?: return
        main.post {
            last?.cancel()
            last = Toast.makeText(ctx, text, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).also { it.show() }
        }
    }
}

/** Wadah pilihan, kartu, dan baris pengaturan: putih asli di tema terang, hitam asli di tema gelap. */
@Composable
fun solidFill(): Color = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) Color.White else Color(0xFF1C1C1C)

/** Garis tepi tipis untuk wadah [solidFill] supaya tetap terlihat di atas latar halaman. */
@Composable
fun solidHairline(): Color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.16f)
