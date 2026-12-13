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
        // Tab terakhir yang ditunjuk jari. Saat jari dilepas, hover jadi null lebih dulu daripada tabNow
        // (tabNow baru ikut setelah komposisi ulang), jadi tanpa penahan ini halaman sempat balik ke tab lama lalu meluncur lagi ke tab tujuan
        var lastHover: Int? = null
        androidx.compose.runtime.snapshotFlow { hover.value to tabNow }.collectLatest { (h, t) ->
            if (h != null) lastHover = h
            else {
                val held = lastHover
                if (held != null && t != held) {
                    // Tunggu tabNow menyusul; kalau emisi baru datang, blok ini dibatalkan dan diulang dengan nilai baru
                    androidx.compose.runtime.withFrameNanos { }
                    androidx.compose.runtime.withFrameNanos { }
                }
                lastHover = null
            }
            val target = h ?: t
            // Lompat jauh: mulai dari tab di sebelah tujuan, tab di tengah tidak ikut tersusun
            val diff = target - pos.value
            if (kotlin.math.abs(diff) > 1f) pos.snapTo(target - kotlin.math.sign(diff))
            pos.animateTo(
                target.toFloat(),
                androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 1000f),
            )
        }
    }
    // Halaman yang sudah pernah dibuka tetap tersusun (tidak dibuat ulang tiap lewat), jadi geser tidak patah-patah
    val kept = remember { androidx.compose.runtime.mutableStateListOf(tab) }
    LaunchedEffect(tab) { if (tab !in kept) kept.add(tab) }
    // Setelah layar tenang, siapkan tab lain satu per satu supaya geser pertama kali sudah mulus
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(900)
        for (i in (0 until count).sortedBy { kotlin.math.abs(it - tabNow) }) {
            if (i !in kept) {
                androidx.compose.runtime.withFrameNanos { }
                kept.add(i)
                kotlinx.coroutines.delay(350)
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        for (i in kept.toList().sorted()) {
            androidx.compose.runtime.key(i) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val d = i - (pos.value + pull.value)
                            val ad = kotlin.math.abs(d)
                            // Halaman yang jauh tidak digambar sama sekali
                            alpha = if (ad >= 1f) 0f else 1f - ad * 0.9f
                            translationX = d * size.width
                            // Tanpa buffer terpisah: jauh lebih ringan saat dua halaman bertumpuk
                            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                        },
                ) { content(i) }
            }
        }
    }
}
