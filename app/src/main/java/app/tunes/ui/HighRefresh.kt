package app.tunes.ui

import android.os.Build
import android.os.SystemClock
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * Penjaga refresh rate tinggi. HP dengan layar adaptif (Xiaomi, Samsung, dll) menurunkan ke 60Hz saat
 * layar terlihat "diam" atau jarang menggambar, sehingga permintaan refresh rate saja sering tidak terasa.
 *
 * Dulu penjaga ini menggambar ulang satu titik di SETIAP frame, selamanya, walau layar tidak disentuh.
 * Akibatnya HP terus bekerja di 120Hz penuh tanpa henti: panas, throttling, dan frame mudah terlewat (lag).
 * Sekarang penjaga hanya "menahan" refresh rate tinggi selama pengguna berinteraksi ([HOLD_MS] setelah
 * sentuhan terakhir, mencakup fling dan animasi yang dipicu sentuhan). Saat layar diam, tidak ada frame
 * paksaan, sistem boleh turun hemat daya, dan saat sentuhan berikutnya langsung naik lagi.
 *
 *  - Android 15+: kategori frame rate jendela diminta TINGGI (tidak butuh menggambar apa pun).
 *  - Semua versi: selama masa tahan, satu titik 1dp hampir transparan digambar ulang tiap frame.
 *  - Mode layar tertinggi tetap dipilih lewat preferredDisplayModeId (lihat Theme.kt), seperti sebelumnya.
 * Mati: tidak ada yang dipasang, perilaku kembali seperti biasa.
 */
private const val HOLD_MS = 2_500L

/** Waktu sentuhan terakhir, dibagi antara pendeteksi sentuhan ([highRefreshTouch]) dan [HighRefreshKeeper]. */
@Stable
class HighRefreshBoost {
    internal var lastTouch by mutableLongStateOf(0L)
        private set

    internal fun poke() {
        val now = SystemClock.uptimeMillis()
        // Tidak perlu menulis state di setiap event gerak; selisih 200 ms sudah jauh di bawah masa tahan.
        if (now - lastTouch > 200L) lastTouch = now
    }
}

@Composable
fun rememberHighRefreshBoost(): HighRefreshBoost = remember { HighRefreshBoost() }

/** Hanya mengamati sentuhan (tidak mengonsumsi), jadi gestur, gulir, dan ketukan tetap normal. */
fun Modifier.highRefreshTouch(boost: HighRefreshBoost, enabled: Boolean): Modifier =
    if (!enabled) this else this.pointerInput(boost) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial)
                boost.poke()
            }
        }
    }

@Composable
fun HighRefreshKeeper(enabled: Boolean, boost: HighRefreshBoost) {
    val view = LocalView.current
    SideEffect {
        if (Build.VERSION.SDK_INT >= 35) {
            view.requestedFrameRate =
                if (enabled) View.REQUESTED_FRAME_RATE_CATEGORY_HIGH else View.REQUESTED_FRAME_RATE_CATEGORY_DEFAULT
        }
    }
    if (!enabled) return

    var frame by remember { mutableLongStateOf(0L) }
    var holding by remember { mutableStateOf(false) }

    // Menyala tiap ada sentuhan, mati sendiri [HOLD_MS] setelah sentuhan terakhir.
    LaunchedEffect(boost) {
        snapshotFlow { boost.lastTouch }.collectLatest { t ->
            if (t == 0L) return@collectLatest
            holding = true
            delay(HOLD_MS)
            holding = false
        }
    }
    // Loop frame hanya berjalan selama masa tahan.
    LaunchedEffect(holding) {
        if (holding) while (true) withFrameNanos { frame = it }
    }
    Box(
        Modifier
            .size(1.dp)
            .drawBehind {
                if (!holding) return@drawBehind
                // Membaca [frame] membuat bagian ini digambar ulang tiap frame; warnanya nyaris tak terlihat.
                val a = 0.004f + (frame % 2L) * 0.002f
                drawRect(Color.White.copy(alpha = a))
            },
    )
}
