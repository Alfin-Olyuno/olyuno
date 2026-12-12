package app.tunes.ui

import android.os.SystemClock
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Guard ketukan untuk sheet khas Olyuno yang bisa digulir (r221). Satu sentuhan TIDAK dihitung sebagai ketukan kalau:
 *  - menyentuh saat isi masih meluncur (sentuhan untuk menghentikan gulir), atau dalam [TAP_GUARD_MS] setelah gulir berhenti;
 *  - memakai lebih dari satu jari.
 * Geser melewati ambang sentuh sudah ditolak oleh clickable sendiri. Keputusan dibuat saat jari turun dan berlaku sampai
 * sentuhan berikutnya. Dipasang lewat [tapGuard] di area gulir + [LocalTapGuard]; [softClickable] membacanya,
 * jadi semua chip dan tombol di dalam area itu ikut terjaga. Di luar area gulir (mis. tombol Simpan) tidak ada guard.
 */
class TapGuard {
    @Volatile var blocked = false
    @Volatile var lastScrollEnd = 0L
}

const val TAP_GUARD_MS = 100L

val LocalTapGuard = staticCompositionLocalOf<TapGuard?> { null }

@Composable
fun Modifier.tapGuard(scroll: ScrollState, guard: TapGuard): Modifier =
    tapGuardBy(scroll, guard) { scroll.isScrollInProgress }

/** r222: versi untuk daftar malas (LazyColumn), mis. sheet Cari lirik. */
@Composable
fun Modifier.tapGuard(list: LazyListState, guard: TapGuard): Modifier =
    tapGuardBy(list, guard) { list.isScrollInProgress }

@Composable
private fun Modifier.tapGuardBy(key: Any, guard: TapGuard, scrolling: () -> Boolean): Modifier {
    LaunchedEffect(key, guard) {
        snapshotFlow { scrolling() }.collect { if (!it) guard.lastScrollEnd = SystemClock.uptimeMillis() }
    }
    return pointerInput(key, guard) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            guard.blocked = scrolling() || down.uptimeMillis - guard.lastScrollEnd < TAP_GUARD_MS
            while (true) {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                if (e.changes.size > 1) guard.blocked = true
                if (e.changes.none { it.pressed }) break
            }
        }
    }
}
