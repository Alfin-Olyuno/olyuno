// #Komponen UI
package app.tunes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/** True kalau halaman ini yang sedang paling atas dan aktif */
val LocalPageActive = compositionLocalOf { true }

/** True hanya saat halaman penuh pertama baru saja dibuka dari tab dasar */
val LocalMiniFromTabs = compositionLocalOf { false }

/** BackHandler untuk isi halaman penuh */
@Composable
fun PageBackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    BackHandler(enabled = enabled && LocalPageActive.current, onBack = onBack)
}

/** Menahan semua sentuhan, dipakai saat halaman tertutup halaman lain */
private fun Modifier.blockTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.forEach { it.consume() }
        }
    }
}

private val NoCover = mutableStateOf(0f)

/** Tidak ada lagi efek tertutup */
@Composable
fun rememberCoverProgress(covered: Boolean): State<Float> = NoCover

/** Dipertahankan agar pemanggil lama tetap jalan */
@Suppress("UNUSED_PARAMETER")
fun Modifier.pageCover(progress: () -> Float): Modifier = this

/** Halaman penuh bertumpuk TANPA animasi */
@Composable
fun PageTransition(visible: Boolean, covered: Boolean = false, content: @Composable () -> Unit) {
    if (!visible) return
    val active = !covered
    CompositionLocalProvider(LocalPageActive provides active) {
        Box(
            Modifier
                .fillMaxSize()
                .then(if (active) Modifier else Modifier.blockTouches()),
        ) { content() }
    }
}

/**
 * Pergantian tab bawah: halaman tab tersusun berjajar seperti pager. Saat jari menekan-tahan / menggeser di
 * bilah tab, halaman menempel (pegas tanpa memantul) ke tab di bawah jari dan hanya ditarik sedikit oleh jari
 * (pull); halaman yang pergi memutih. Ketuk biasa memakai geseran yang sama.
 */
@Composable
fun TabEnter(tab: Int, hover: State<Int?>, pull: State<Float>, count: Int, content: @Composable (Int) -> Unit) {
    // Animasi smooth mati: tab langsung berganti, tanpa geser
    val smooth = LocalSmoothAnim.current
    if (!smooth) {
        androidx.compose.runtime.key(tab) {
            Box(Modifier.fillMaxSize()) { content(tab) }
        }
        return
    }
    val pos = remember { Animatable(tab.toFloat()) }
    val tabNow by androidx.compose.runtime.rememberUpdatedState(tab)
    LaunchedEffect(Unit) {
        androidx.compose.runtime.snapshotFlow { hover.value ?: tabNow }.collectLatest { target ->
            // Lompat jauh: mulai dari tab di sebelah tujuan, tab di tengah tidak ikut tersusun
            val diff = target - pos.value
            if (kotlin.math.abs(diff) > 1f) pos.snapTo(target - kotlin.math.sign(diff))
            pos.animateTo(
                target.toFloat(),
                androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 420f),
            )
        }
    }
    val lo by remember { androidx.compose.runtime.derivedStateOf { kotlin.math.floor(pos.value + pull.value).toInt().coerceAtLeast(0) } }
    val hi by remember { androidx.compose.runtime.derivedStateOf { kotlin.math.ceil(pos.value + pull.value).toInt().coerceAtMost(count - 1) } }
    Box(Modifier.fillMaxSize()) {
        for (i in lo..hi) {
            androidx.compose.runtime.key(i) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val d = i - (pos.value + pull.value)
                            translationX = d * size.width
                            alpha = 1f - kotlin.math.min(1f, kotlin.math.abs(d)) * 0.9f
                        },
                ) { content(i) }
            }
        }
    }
}
