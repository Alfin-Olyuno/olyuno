// #Komponen UI
package app.tunes.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.tunes.player.PlayerState
import kotlin.math.abs
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import app.tunes.i18n.t
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Status mengecil / membesarnya bilah bawah, digerakkan oleh scroll isi halaman */
@Stable
class BarsCollapseState(
    private val collapseAtPx: Float,
    private val expandAtPx: Float,
    // Halaman tanpa bilah tab sering pendek / tidak bisa di-scroll
    private val countUnconsumed: Boolean = false,
) : NestedScrollConnection {
    var collapsed by mutableStateOf(false)
        private set
    private var acc = 0f

    fun expand() {
        collapsed = false
        acc = 0f
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        val dy = if (countUnconsumed) consumed.y + available.y else consumed.y
        if (dy == 0f) return Offset.Zero
        // Ganti arah = hitung ulang dari nol
        if (acc != 0f && (dy < 0f) != (acc < 0f)) acc = 0f
        acc += dy
        if (acc <= -collapseAtPx) collapsed = true else if (acc >= expandAtPx) collapsed = false
        return Offset.Zero
    }
}

@Composable
fun rememberBarsCollapse(countUnconsumed: Boolean = false): BarsCollapseState {
    val density = LocalDensity.current.density
    return remember(density, countUnconsumed) {
        BarsCollapseState(collapseAtPx = 24f * density, expandAtPx = 12f * density, countUnconsumed = countUnconsumed)
    }
}

private val BarShape = RoundedCornerShape(28.dp)

// Ukuran (dp)
private const val NAV_H = 80
private const val MINI_H = 60
private const val DOT = 56
private const val SIDE = 12
private const val BOTTOM = 8
private const val GAP = 8

// Lama menahan tab sebelum gelembung nama tab muncul (ms)
private const val TIP_HOLD_MS = 100L

/** Seberapa jauh jari menarik halaman dari tab yang menempel (0,20 = 20% dari selisih jari ke pusat tab) */
private const val TAB_PULL = 0.20f

private fun lerpI(a: Int, b: Int, t: Float): Int = (a + (b - a) * t).toInt()

/** Latar bilah: kaca kalau gaya Kaca, selain itu warna solid */
@Composable
private fun Modifier.barSurface(
    shape: Shape,
    solid: Color,
    tintAlpha: Float,
    config: GlassConfig,
    motion: () -> Float = { 0f },
): Modifier {
    val sheet = LocalPlayerSheet.current
    val fill = pureColor() ?: solid
    val base = if (config.enabled) {
        glass(
            shape, glassBase(fill).copy(alpha = BAR_GLASS_ALPHA), config, minAlpha = BAR_GLASS_ALPHA,
            motion = { (sheet?.progress?.value ?: 0f) + motion() },
        )
    } else clip(shape).background(fill)
    return base.pureEdge(shape)
}

// Seberapa jauh isi pil memudar saat digeser tanpa lagu tetangga untuk ditampilkan
private const val SWIPE_OUT = 0.6f

/** Isi pil pemutar mini: versi penuh dan versi ringkas saling memudar mengikuti [progress] */
@Composable
private fun MiniPillContent(
    player: PlayerState,
    song: app.tunes.innertube.SongItem,
    progress: Animatable<Float, AnimationVector1D>,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: ((Long) -> Unit)? = null,
) {

    val smooth = LocalSmoothAnim.current
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    var widthPx by remember { mutableFloatStateOf(1f) }
    // Arah yang sedang digeser: -1 = kiri, 1 = kanan, 0 = tidak ada
    var swipeDir by remember { mutableIntStateOf(0) }
    // Arah swipe yang sudah dikomit dan sedang menunggu lagu berganti
    var committed by remember { mutableIntStateOf(0) }
    var committedFrom by remember { mutableStateOf("") }
    val canNext by rememberUpdatedState(player.hasNext)
    val canPrev by rememberUpdatedState(player.hasPrevious)
    val nextAction by rememberUpdatedState(onNext)
    val prevAction by rememberUpdatedState(onPrevious)
    val currentId by rememberUpdatedState(song.videoId)
    val maxResistPx = with(LocalDensity.current) { 24.dp.toPx() }
    val flingPx = with(LocalDensity.current) { 700.dp.toPx() }

    // Lagu sudah berganti setelah swipe dikomit
    val stale = committed != 0 && song.videoId != committedFrom
    LaunchedEffect(song.videoId) {
        if (committed != 0 || swipeDir != 0 || offsetX.value != 0f) {
            offsetX.snapTo(0f)
            committed = 0
            swipeDir = 0
        }
    }

    // Lagu tetangga yang ikut terlihat saat digeser
    val neighbor: app.tunes.innertube.SongItem? = when {
        stale || player.shuffle -> null
        swipeDir < 0 && canNext -> player.queue.getOrNull(player.currentIndex + 1)
        swipeDir > 0 && canPrev -> player.queue.getOrNull(player.currentIndex - 1)
        else -> null
    }

    fun springBack() {
        scope.launch {
            if (smooth) offsetX.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium))
            else offsetX.snapTo(0f)
            if (committed == 0) swipeDir = 0
        }
    }

    fun commit(dir: Int) {
        scope.launch {
            if (!smooth) {
                offsetX.snapTo(0f)
                swipeDir = 0
                if (dir < 0) nextAction() else prevAction()
                return@launch
            }
            committed = dir
            committedFrom = currentId
            offsetX.animateTo(dir * widthPx, tween(200, easing = FastOutSlowInEasing))
            if (dir < 0) nextAction() else prevAction()
            // Pengaman: kalau lagu tak kunjung berganti, kembalikan kartu ke tempatnya
            delay(1200)
            if (committed != 0) {
                committed = 0
                offsetX.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow))
                swipeDir = 0
            }
        }
    }

    fun settle(velocity: Float) {
        val x = offsetX.value
        val threshold = widthPx * 0.25f
        val goLeft = (x < -threshold || (velocity < -flingPx && x < 0f)) && canNext
        val goRight = (x > threshold || (velocity > flingPx && x > 0f)) && canPrev
        when {
            goLeft -> commit(-1)
            goRight -> commit(1)
            else -> springBack()
        }
    }

    val dragState = rememberDraggableState { dx ->
        if (committed == 0) {
            val x = offsetX.value
            val wanted = x + dx
            // Kiri butuh lagu berikutnya, kanan butuh lagu sebelumnya
            val blocked = (wanted < 0f && !canNext) || (wanted > 0f && !canPrev)
            val target = if (blocked) (x + dx * 0.3f).coerceIn(-maxResistPx, maxResistPx) else wanted
            val dir = if (target < 0f) -1 else if (target > 0f) 1 else 0
            if (dir != 0 && dir != swipeDir) swipeDir = dir
            scope.launch(start = CoroutineStart.UNDISPATCHED) { offsetX.snapTo(target) }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .draggable(
                state = dragState,
                orientation = Orientation.Horizontal,
                onDragStarted = { if (committed == 0) offsetX.stop() },
                onDragStopped = { velocity -> if (committed == 0) settle(velocity) },
            )
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val x = if (stale) 0f else offsetX.value
                    translationX = x
                    alpha = when {
                        stale -> 1f
                        neighbor != null -> (1f - 0.45f * abs(x) / size.width).coerceIn(0f, 1f)
                        else -> (1f - abs(x) / (size.width * SWIPE_OUT)).coerceIn(0f, 1f)
                    }
                },
        ) {
            // Satu isi untuk dua bentuk
            Box(
                Modifier
                    .fillMaxWidth()
                    .requiredHeight(MINI_H.dp)
                    .align(Alignment.Center),
            ) {
                MiniPlayerBody(
                    player, song, onToggle, onNext, onSeek = onSeek, showLike = true,
                    collapse = { progress.value },
                )
            }
        }
        // Lagu tetangga: meluncur masuk dari sisi berlawanan mengikuti geseran, berhenti di posisi 0
        if (neighbor != null) {
            run {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .requiredHeight(MINI_H.dp)
                        .align(Alignment.Center)
                        .graphicsLayer {
                            val w = size.width
                            translationX = offsetX.value + if (swipeDir < 0) w else -w
                            alpha = (0.55f + 0.45f * abs(offsetX.value) / w).coerceIn(0f, 1f)
                        },
                ) {
                    MiniPlayerBody(
                        player, neighbor, {}, {}, showProgress = false, reserveLike = true,
                        collapse = { progress.value },
                    )
                }
            }
        }
    }
}

// Jarak pemutar mini di halaman penuh
private const val PAGE_TOP = 4
private const val PAGE_BOTTOM = 10

/** Selisih tinggi pemutar mini di bilah utama dan di halaman penuh */
private val TAB_RISE = (BOTTOM + NAV_H + GAP - PAGE_BOTTOM).dp

/** Pemutar mini untuk halaman penuh (halaman tanpa bilah tab) */
@Composable
fun CollapsingMiniPlayer(
    player: PlayerState,
    collapsed: Boolean,
    onOpenPlayer: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier,
    onSeek: ((Long) -> Unit)? = null,
) {
    val song = player.current
    val glass = LocalGlass.current
    val density = LocalDensity.current

    val smooth = LocalSmoothAnim.current
    // Pemutar mini tanpa bilah tab di sampingnya tidak pernah mengecil
    val shrink = false
    val progress = remember { Animatable(0f) }
    LaunchedEffect(shrink, smooth) {
        val target = if (shrink) 1f else 0f
        if (smooth) progress.animateTo(target, tween(320, easing = FastOutSlowInEasing))
        else progress.snapTo(target)
    }
    // Halaman baru dibuka dari tab dasar
    val fromTabs = LocalMiniFromTabs.current
    val tabRise = remember { Animatable(if (fromTabs && smooth) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (tabRise.value > 0f) tabRise.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
    }
    val areaHeight by animateDpAsState(
        targetValue = if (song != null) (PAGE_TOP + MINI_H + PAGE_BOTTOM).dp else 0.dp,
        animationSpec = if (smooth) tween(260, easing = FastOutSlowInEasing) else snap(),
        label = "pageMiniHeight",
    )

    val side = with(density) { SIDE.dp.roundToPx() }
    val bottom = with(density) { PAGE_BOTTOM.dp.roundToPx() }
    val gap = with(density) { GAP.dp.roundToPx() }
    val miniH = with(density) { MINI_H.dp.roundToPx() }
    val dot = with(density) { DOT.dp.roundToPx() }

    Box(modifier.fillMaxWidth().height(areaHeight)) {
        if (song != null) {
            // Pembungkus diam yang menangkap tarikan
            Box(
                Modifier
                    .layout { measurable, c ->
                        val p = progress.value
                        val full = c.maxWidth - 2 * side
                        // Lebar akhir sama dengan pil di bilah utama
                        val w = lerpI(full, full - dot - gap, p)
                        val h = lerpI(miniH, dot, p)
                        val placeable = measurable.measure(Constraints.fixed(w, h))
                        layout(c.maxWidth, c.maxHeight) { placeable.place(side, c.maxHeight - bottom - h) }
                    }
                    .graphicsLayer { translationY = -tabRise.value * TAB_RISE.toPx() }
                    .dragToOpenPlayer(),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .followPlayerSheet(-1f)
                        .softClickable(pressedScale = 0.98f, shape = BarShape, onClick = onOpenPlayer)
                        .barSurface(
                            BarShape, MaterialTheme.colorScheme.surfaceContainerHigh, 0.55f, glass,
                            motion = { tabRise.value },
                        ),
                ) {
                    MiniPillContent(player, song, progress, onToggle, onNext, onPrevious, onSeek)
                }
            }
        }
    }
}

/** Bilah bawah melayang */
@Composable
fun FloatingBars(
    player: PlayerState,
    collapsed: Boolean,
    selectedTab: Int,
    tabs: List<Pair<ImageVector, String>>,
    infoUnread: Int,
    onTab: (Int) -> Unit,
    /** Selama menekan-tahan / menggeser di bilah: tab di bawah jari dan tarikan jari (satuan tab); null kalau jari tidak di bilah */
    onTabDrag: (Int?, Float) -> Unit = { _, _ -> },
    onExpand: () -> Unit,
    onOpenPlayer: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier,
    onSeek: ((Long) -> Unit)? = null,
    /** Ada halaman penuh yang menutupi bilah ini */
    pageOpen: Boolean = false,
) {
    val song = player.current
    val glass = LocalGlass.current
    val density = LocalDensity.current

    val smooth = LocalSmoothAnim.current
    // Mengecil hanya kalau pemutar mini DAN bilah tab sama-sama ada
    val shrink = collapsed && smooth && song != null
    val progress = remember { Animatable(if (shrink) 1f else 0f) }
    LaunchedEffect(shrink, smooth) {
        val target = if (shrink) 1f else 0f
        if (smooth) progress.animateTo(target, tween(320, easing = FastOutSlowInEasing))
        else progress.snapTo(target)
    }
    val showFull by remember { derivedStateOf { progress.value < 0.999f } }
    val showDot by remember { derivedStateOf { progress.value > 0.001f } }
    // Halaman penuh ditutup: pemutar mini mulai dari posisinya di halaman lalu meluncur naik ke atas bilah tab, keluar dari balik bilah
    val pageDrop by animateFloatAsState(
        targetValue = if (pageOpen) 1f else 0f,
        animationSpec = if (pageOpen || !smooth) snap() else tween(320, easing = FastOutSlowInEasing),
        label = "pageDrop",
    )
    val barHeight by animateDpAsState(
        targetValue = if (song != null) (BOTTOM + NAV_H + GAP + MINI_H).dp else (BOTTOM + NAV_H).dp,
        animationSpec = if (smooth) tween(260, easing = FastOutSlowInEasing) else snap(),
        label = "barHeight",
    )

    val side = with(density) { SIDE.dp.roundToPx() }
    val bottom = with(density) { BOTTOM.dp.roundToPx() }
    val gap = with(density) { GAP.dp.roundToPx() }
    val navH = with(density) { NAV_H.dp.roundToPx() }
    val miniH = with(density) { MINI_H.dp.roundToPx() }
    val dot = with(density) { DOT.dp.roundToPx() }

    // Tekan-tahan di bilah tab: gelembung nama tab muncul di atas tab itu
    val tabCount = tabs.size
    var tipIndex by remember { mutableIntStateOf(-1) }
    var tipLast by remember { mutableIntStateOf(0) }
    val tipAlpha by animateFloatAsState(
        targetValue = if (tipIndex >= 0) 1f else 0f,
        animationSpec = if (smooth) tween(140) else snap(),
        label = "tabTipAlpha",
    )
    val tipPos = remember { Animatable(0f) }
    LaunchedEffect(tipIndex) {
        if (tipIndex >= 0) {
            tipLast = tipIndex
            if (!smooth || tipAlpha < 0.05f) tipPos.snapTo(tipIndex.toFloat())
            else tipPos.animateTo(tipIndex.toFloat(), tween(300, easing = FastOutSlowInEasing))
        }
    }
    val haptic = LocalHapticFeedback.current
    val onTabNow by rememberUpdatedState(onTab)
    val onDragNow by rememberUpdatedState(onTabDrag)

    Box(modifier.fillMaxWidth().height(barHeight)) {
        if (song != null) {
            // Pembungkus diam yang menangkap tarikan
            Box(
                Modifier
                    .layout { measurable, c ->
                        val p = progress.value
                        val full = c.maxWidth - 2 * side
                        val w = lerpI(full, full - dot - gap, p)
                        val h = lerpI(miniH, dot, p)
                        val bottomY = lerpI(bottom + navH + gap, bottom, p)
                        val placeable = measurable.measure(Constraints.fixed(w, h))
                        layout(c.maxWidth, c.maxHeight) { placeable.place(side, c.maxHeight - bottomY - h) }
                    }
                    .graphicsLayer { translationY = pageDrop * (1f - progress.value) * TAB_RISE.toPx() }
                    .dragToOpenPlayer(),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .followPlayerSheet(-1f)
                        .softClickable(pressedScale = 0.98f, shape = BarShape, onClick = onOpenPlayer)
                        .barSurface(
                            BarShape, MaterialTheme.colorScheme.surfaceContainerHigh, 0.55f, glass,
                            motion = { pageDrop * (1f - progress.value) + progress.value },
                        ),
                ) {
                    MiniPillContent(player, song, progress, onToggle, onNext, onPrevious, onSeek)
                }
            }
        }

        Box(
            Modifier
                .layout { measurable, c ->
                    val p = progress.value
                    val w = lerpI(c.maxWidth - 2 * side, dot, p)
                    val h = lerpI(navH, dot, p)
                    val placeable = measurable.measure(Constraints.fixed(w, h))
                    layout(c.maxWidth, c.maxHeight) {
                        placeable.place(c.maxWidth - side - w, c.maxHeight - bottom - h)
                    }
                }
                .followPlayerSheet(1f)
                .barSurface(
                    BarShape, MaterialTheme.colorScheme.surfaceContainer, 0.6f, glass,
                    motion = { progress.value },
                ),
        ) {
            if (showFull) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .requiredHeight(NAV_H.dp)
                        .align(Alignment.Center)
                        .graphicsLayer { alpha = (1f - progress.value * 2.4f).coerceIn(0f, 1f) },
                ) {
                    Row(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(tabCount) {
                                val padPx = 8.dp.toPx()
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    val tabW = (size.width - 2 * padPx) / tabCount
                                    fun at(x: Float) = ((x - padPx) / tabW).toInt().coerceIn(0, tabCount - 1)
                                    var idx = at(down.position.x)
                                    var lastX = down.position.x
                                    fun pullOf(x: Float) = (((x - padPx) / tabW - 0.5f) - idx).coerceIn(-0.5f, 0.5f) * TAB_PULL
                                    // 0 = ditahan, 1 = dilepas sebelum ditahan, 2 = jari pindah ke tab lain
                                    var phase = 0
                                    withTimeoutOrNull(TIP_HOLD_MS) {
                                        var go = true
                                        while (go) {
                                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                                            val c = ev.changes.firstOrNull { it.id == down.id }
                                            if (c == null || !c.pressed) {
                                                phase = 1
                                                go = false
                                            } else {
                                                lastX = c.position.x
                                                val i = at(c.position.x)
                                                if (i != idx) {
                                                    idx = i
                                                    phase = 2
                                                    go = false
                                                }
                                            }
                                        }
                                    }
                                    // Ketukan biasa dipilih oleh tab itu sendiri, tanpa gelembung
                                    if (phase == 1) return@awaitEachGesture
                                    try {
                                        tipIndex = idx
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onDragNow(idx, pullOf(lastX))
                                        var go = true
                                        while (go) {
                                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                                            val c = ev.changes.firstOrNull { it.id == down.id }
                                            if (c == null) {
                                                go = false
                                            } else {
                                                c.consume()
                                                if (!c.pressed) {
                                                    onTabNow(idx)
                                                    // Getar lebih kuat saat halaman menempel di tab pilihan
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    go = false
                                                } else {
                                                    val i = at(c.position.x)
                                                    if (i != idx) {
                                                        idx = i
                                                        tipIndex = i
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                    onDragNow(idx, pullOf(c.position.x))
                                                }
                                            }
                                        }
                                    } finally {
                                        tipIndex = -1
                                        onDragNow(null, 0f)
                                    }
                                }
                            }
                            .padding(horizontal = 8.dp),
                    ) {
                        tabs.forEachIndexed { index, (icon, label) ->
                            NavTabItem(
                                selected = (if (tipIndex >= 0) tipIndex else selectedTab) == index,
                                icon = icon,
                                label = label,
                                onClick = { onTab(index) },
                                modifier = Modifier.weight(1f),
                                // Tab Anda memuat menu Informasi
                                badgeCount = if (index == 3) infoUnread else 0,
                            )
                        }
                    }
                }
            }
            if (showDot) {
                val (icon, label) = tabs[selectedTab]
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = (progress.value * 2.4f - 1.4f).coerceIn(0f, 1f) }
                        .softClickable(pressedScale = 0.98f, onClick = onExpand),
                    contentAlignment = Alignment.Center,
                ) {
                    BadgedBox(badge = {
                        if (selectedTab == 3 && infoUnread > 0) Badge { Text(infoUnread.toString()) }
                    }) {
                        Icon(icon, contentDescription = t("Buka bilah navigasi (%s)", label), tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Gelembung nama tab: putih di tampilan gelap, hitam di tampilan terang
        if (showFull && (tipIndex >= 0 || tipAlpha > 0.001f)) {
            val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            Box(
                Modifier
                    .layout { measurable, c ->
                        val p = measurable.measure(c.copy(minWidth = 0, minHeight = 0))
                        val edge = 8.dp.roundToPx()
                        val tabW = (c.maxWidth - 2 * side - 2 * edge).toFloat() / tabCount
                        val cx = side + edge + tabW * (tipPos.value + 0.5f)
                        val maxX = (c.maxWidth - edge - p.width).coerceAtLeast(edge)
                        val x = (cx - p.width / 2f).roundToInt().coerceIn(edge, maxX)
                        val navTop = c.maxHeight - bottom - navH
                        layout(c.maxWidth, c.maxHeight) { p.place(x, navTop - p.height - 8.dp.roundToPx()) }
                    }
                    .graphicsLayer { alpha = tipAlpha }
                    .animateContentSize(if (smooth) tween(300, easing = FastOutSlowInEasing) else snap())
                    .background(if (dark) Color.White else Color.Black, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = tabs[tipLast.coerceIn(0, tabCount - 1)].second,
                    color = if (dark) Color.Black else Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

private const val FAB = 48

/** Tombol bulat "muat ulang" di atas kanan pemutar mini / bilah tab */
@Composable
fun RefreshFab(
    visible: Boolean,
    bottomInset: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Ikon tombol; bawaannya panah menyilang (muat ulang) */
    icon: ImageVector = Icons.Rounded.Shuffle,
    description: String = t("Muat ulang"),
    /** 0 = paling bawah, 1 = satu tombol di atasnya, dst */
    slot: Int = 0,
) {
    val smooth = LocalSmoothAnim.current
    val glass = LocalGlass.current
    val shown by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (smooth) tween(if (visible) 280 else 220, easing = FastOutSlowInEasing) else snap(),
        label = "refreshFab$slot",
    )
    val spin = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    if (shown <= 0.001f) return

    Box(
        modifier
            .padding(end = SIDE.dp, bottom = bottomInset + GAP.dp + ((FAB + GAP) * slot).dp)
            .size(FAB.dp)
            .graphicsLayer {
                // Hilang = meluncur ke bawah + memudar
                translationY = (1f - shown) * (FAB.dp.toPx() + (GAP + 12).dp.toPx())
                alpha = shown
            }
            .followPlayerSheet(-1f)
            // softClickable di depan barSurface supaya latar bulat ikut mengecil dan menyala saat ditekan, bukan ikonnya saja
            .softClickable(shape = CircleShape) {
                onClick()
                scope.launch {
                    spin.snapTo(0f)
                    if (smooth) spin.animateTo(360f, tween(520, easing = FastOutSlowInEasing))
                }
            }
            .barSurface(CircleShape, MaterialTheme.colorScheme.surfaceContainerHigh, 0.55f, glass, motion = { shown })
            .clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.graphicsLayer { rotationZ = spin.value },
        )
    }
}
