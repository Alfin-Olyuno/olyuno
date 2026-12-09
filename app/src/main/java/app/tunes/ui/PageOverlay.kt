package app.tunes.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Tempat halaman layar penuh yang dibuka dari layar pemutar (Poster, Bagikan video). Digambar langsung di
 * jendela utama (di atas semua halaman, mini player, dan layar pemutar), bukan di jendela `Dialog`, karena
 * jendela dialog di sebagian HP tidak mau menembus status bar dan bilah navigasi (strip hitam di atas dan bawah).
 * Diisi lewat [LocalPageOverlay] dan digambar di `OlyunoRoot`.
 */
val LocalPageOverlay = compositionLocalOf<MutableState<(@Composable () -> Unit)?>?> { null }

/** Lapisan penuh yang menahan sentuhan supaya tidak tembus ke halaman di bawahnya. */
@Composable
fun PageOverlayHost(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().pointerInput(Unit) {}) { content() }
}

/**
 * Ikon status bar dan bilah navigasi mengikuti terang / gelapnya latar halaman ([darkBackground]); nilai
 * sebelumnya dikembalikan saat halaman ditutup.
 */
@Composable
fun OverlaySystemBars(darkBackground: Boolean) {
    val hostView = LocalView.current
    DisposableEffect(darkBackground) {
        val window = generateSequence(hostView.context) { (it as? android.content.ContextWrapper)?.baseContext }
            .filterIsInstance<android.app.Activity>().firstOrNull()?.window
        if (window == null) {
            onDispose { }
        } else {
            val controller = WindowCompat.getInsetsController(window, hostView)
            val oldStatus = controller.isAppearanceLightStatusBars
            val oldNav = controller.isAppearanceLightNavigationBars
            controller.isAppearanceLightStatusBars = !darkBackground
            controller.isAppearanceLightNavigationBars = !darkBackground
            onDispose {
                controller.isAppearanceLightStatusBars = oldStatus
                controller.isAppearanceLightNavigationBars = oldNav
            }
        }
    }
}
