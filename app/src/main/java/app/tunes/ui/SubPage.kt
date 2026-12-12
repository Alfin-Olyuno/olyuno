// #Komponen UI
package app.tunes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarColors
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import app.tunes.MainViewModel
import app.tunes.player.PlayerState
import app.tunes.i18n.t

/** Tinggi area pemutar mini di halaman penuh */
private val MINI_AREA = 74.dp

/** Tinggi bar judul yang melayang di halaman penuh */
val LocalTopInset = compositionLocalOf { 0.dp }

/** Bar judul tanpa latar sama sekali */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun translucentBarColors(): TopAppBarColors =
    TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent)

/** Kerangka halaman penuh: [topBar] di atas, isi di bawahnya */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MiniPlayerScaffold(
    /** null = tanpa bar judul (mis. halaman dengan gambar hero) */
    topBar: (@Composable () -> Unit)?,
    bars: BarsCollapseState,
    vm: MainViewModel,
    player: PlayerState,
    onOpenPlayer: () -> Unit,
    /** false = tanpa pemutar mini melayang di bawah */
    showMiniPlayer: Boolean = true,
    /** false = tanpa blur / pemudaran warna di tepi atas layar */
    showTopBlur: Boolean = true,
    /** true = isi naik sampai tepi atas layar di belakang status bar */
    topEdgeToEdge: Boolean = false,
    content: @Composable () -> Unit,
) {
    val backdrop = rememberGlassBackdrop()
    val base = LocalGlass.current
    val glass = remember(base.enabled, backdrop) { GlassConfig(base.enabled, backdrop) }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val inset = navBottom + if (player.current != null && showMiniPlayer) MINI_AREA else 0.dp
    // Halaman tanpa pemutar mini
    if (!showMiniPlayer) NoMiniPlayerPage()

    val density = LocalDensity.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var barHeight by remember { mutableStateOf(statusTop + 64.dp) }

    Scaffold(
        topBar = {},
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) { padding ->
        CompositionLocalProvider(LocalGlass provides glass) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .padding(top = if (topBar == null && !topEdgeToEdge) padding.calculateTopPadding() else 0.dp)
                        .fillMaxSize()
                        .nestedScroll(bars)
                        // Hanya halaman dengan bar judul: isinya menjangkau tepi atas layar
                        .then(
                            if (topBar != null && showTopBlur) {
                                Modifier.topBlurSource(solid = (barHeight - 10.dp).coerceAtLeast(0.dp), fade = 24.dp)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    CompositionLocalProvider(
                        LocalBottomInset provides inset,
                        LocalTopInset provides (if (topBar != null) barHeight else 0.dp),
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            content()
                        }
                    }
                }
                // Blur berwarna di atas layar
                if (!showTopBlur) {
                    // Tanpa blur atas
                } else if (topBar != null) {
                    TopScreenBlurForBar(barHeight = barHeight, modifier = Modifier.align(Alignment.TopCenter))
                } else {
                    TopScreenBlur(modifier = Modifier.align(Alignment.TopCenter))
                }
                if (topBar != null) {
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .onSizeChanged { barHeight = with(density) { it.height.toDp() } },
                    ) { topBar() }
                }
                if (showMiniPlayer) {
                    CollapsingMiniPlayer(
                        player = player,
                        collapsed = bars.collapsed,
                        onOpenPlayer = onOpenPlayer,
                        onToggle = vm::togglePlay,
                        onNext = vm::next,
                        onPrevious = vm::previousItem,
                        onSeek = vm::seekTo,
                        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
                    )
                }
            }
        }
    }
}

/** Halaman penuh dengan panah kembali di kiri atas, judul */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubPage(
    title: String,
    vm: MainViewModel,
    player: PlayerState,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
    showMiniPlayer: Boolean = true,
    showTopBlur: Boolean = true,
    content: @Composable () -> Unit,
) {
    PageBackHandler(onBack = onBack)
    // Scroll ke bawah: pemutar mini mengecil; scroll ke atas: membesar lagi
    val bars = rememberBarsCollapse(countUnconsumed = true)
    PageSurface {
        MiniPlayerScaffold(
            topBar = {
                TopAppBar(
                    colors = translucentBarColors(),
                    title = { Text(title, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
                    navigationIcon = {
                        SmoothIconButton(onClick = onBack) {
                            Icon(IosIcons.ChevronLeft, contentDescription = t("Kembali"))
                        }
                    },
                )
            },
            bars = bars,
            vm = vm,
            player = player,
            onOpenPlayer = onOpenPlayer,
            showMiniPlayer = showMiniPlayer,
            showTopBlur = showTopBlur,
            content = content,
        )
    }
}
