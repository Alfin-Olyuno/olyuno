package app.tunes.ui

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp

/**
 * Guard tutup sheet (r223, r224, dikencangkan lagi di r225). Sheet Olyuno (ModalBottomSheet) menutup kalau ditarik ke bawah.
 * Kalau isi sheet yang bisa digulir baru saja digulir (satu gerakan jari + luncurannya) lalu mentok di atas dan jari masih
 * turun, sisa gerakan itu ditahan KAKU, bukan lembek:
 *  - [DEAD_ZONE_DP] pertama dimakan habis: sheet sama sekali tidak bergerak (tidak ada gerak setengah-tertutup);
 *  - setelah lewat itu, sisa tarikan diteruskan [PASS_DRAG] (1 = ikut jari apa adanya), jadi sheet baru bergerak kalau
 *    memang sengaja ditarik jauh;
 *  - luncuran (fling) hanya diteruskan [PASS_FLING] (0 = tidak pernah menutup lewat lemparan dari gulir isi).
 * Tarikan baru dari ujung atas (isi tidak digulir) atau dari pegangan/judul memakai perilaku normal. Ubah tiga angka di atas
 * untuk mengatur rasa.
 *
 * Pasang SEBELUM verticalScroll / LazyColumn di rantai modifier: `.sheetDragGuard().verticalScroll(...)`.
 */
private const val DEAD_ZONE_DP = 120f
private const val PASS_DRAG = 1f
private const val PASS_FLING = 0f
private const val GESTURE_GAP_MS = 250L

private class SheetDragGuardConnection(private val deadZonePx: Float) : NestedScrollConnection {
    private var touchedContent = false
    private var absorbed = 0f
    private var last = 0L

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val now = SystemClock.uptimeMillis()
        if (now - last > GESTURE_GAP_MS) {
            touchedContent = false
            absorbed = 0f
        }
        last = now
        return Offset.Zero
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        last = SystemClock.uptimeMillis()
        if (consumed.y != 0f) touchedContent = true
        // Hanya tarikan ke bawah (y > 0) sisa setelah isi mentok di atas yang diredam; sisanya dilepas ke sheet.
        if (!touchedContent || available.y <= 0f) return Offset.Zero
        val dead = (deadZonePx - absorbed).coerceAtLeast(0f).coerceAtMost(available.y)
        absorbed += dead
        val passed = (available.y - dead) * PASS_DRAG
        return Offset(0f, available.y - passed)
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        val soften = touchedContent && available.y > 0f
        touchedContent = false
        absorbed = 0f
        return if (soften) Velocity(0f, available.y * (1f - PASS_FLING)) else Velocity.Zero
    }
}

@Composable
fun Modifier.sheetDragGuard(): Modifier {
    val px = with(LocalDensity.current) { DEAD_ZONE_DP.dp.toPx() }
    val conn = remember(px) { SheetDragGuardConnection(px) }
    return nestedScroll(conn)
}
