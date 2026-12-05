package app.tunes.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tunes.MainViewModel
import app.tunes.OlyunoApp
import app.tunes.data.ColorMode
import app.tunes.data.PlayRow
import app.tunes.data.StreakStore
import app.tunes.data.toStats
import app.tunes.i18n.t
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Recap: halaman layar penuh ala story. Tampilan terang (Putih / Ikuti sistem terang) = putih modern dengan kartu abu
 * sangat muda dan aksen hitam. Tampilan gelap (Hitam / Ikuti sistem gelap) = tetap hitam, tapi latar, kartu, dan garis
 * tepi dibuat berlapis supaya tiap elemen terpisah dan tidak menyatu. Kustom ikut skema warna aktif.
 * Satu latar hidup (cahaya lembut yang melayang pelan, nuansa berganti halus tiap slide), isi tiap slide muncul
 * bertahap, angka menghitung naik, dan batang equalizer bergerak.
 * Periode dipilih di atas (Minggu ini / Bulan ini / Tahun ini / Semuanya). Ketuk kiri/kanan atau geser untuk pindah.
 */

private enum class RecapPeriod(val label: String) {
    Week("Minggu ini"), Month("Bulan ini"), Year("Tahun ini"), All("Semuanya"),
}

private fun periodStart(p: RecapPeriod): Long {
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    when (p) {
        RecapPeriod.Week -> {
            cal.firstDayOfWeek = Calendar.MONDAY
            cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        }
        RecapPeriod.Month -> cal.set(Calendar.DAY_OF_MONTH, 1)
        RecapPeriod.Year -> cal.set(Calendar.DAY_OF_YEAR, 1)
        RecapPeriod.All -> return 0L
    }
    return cal.timeInMillis
}

private fun longestRun(days: Set<Long>, saved: Set<Long>, fromDay: Long, toDay: Long): Int {
    var best = 0; var run = 0; var d = fromDay
    while (d <= toDay) {
        if (d in days) { run++; if (run > best) best = run } else if (d !in saved) run = 0
        d++
    }
    return best
}

private fun num(n: Long): String = NumberFormat.getIntegerInstance(Locale.getDefault()).format(n)

private const val SLIDES = 6

/** Seluruh warna Recap untuk satu tampilan (terang / gelap / kustom); dibaca tiap slide lewat [LocalRecap]. */
@Immutable
private class RecapColors(
    val dark: Boolean,
    val bgTops: List<Color>,
    val bgBottoms: List<Color>,
    val text: Color,
    val sub: Color,
    val faint: Color,
    /** Isian kartu: abu sangat muda di terang, abu arang di gelap (selalu beda dari latar). */
    val card: Color,
    val border: Color,
    val track: Color,
    /** Isian batang, segmen progres, dan kilau: hitam di terang, putih di gelap. */
    val accent: Color,
    val glow: Color,
    val glowStrength: Float,
    val solid: Color,
    val onSolid: Color,
)

private val LocalRecap = staticCompositionLocalOf<RecapColors> { error("RecapColors belum disediakan") }

private fun buildRecapColors(custom: Boolean, light: Boolean, cs: ColorScheme): RecapColors {
    if (custom) {
        val bg = cs.background
        val on = cs.onSurface
        val top = if (light) bg else lerp(bg, on, 0.06f)
        val bottom = if (light) lerp(bg, on, 0.04f) else bg
        return RecapColors(
            dark = !light,
            bgTops = List(SLIDES) { top }, bgBottoms = List(SLIDES) { bottom },
            text = on, sub = cs.onSurfaceVariant, faint = cs.onSurfaceVariant.copy(alpha = 0.75f),
            card = cs.surfaceContainerHigh, border = on.copy(alpha = 0.12f), track = on.copy(alpha = 0.12f),
            accent = cs.primary, glow = cs.primary, glowStrength = if (light) 0.12f else 0.09f,
            solid = cs.primary, onSolid = cs.onPrimary,
        )
    }
    return if (light) RecapColors(
        dark = false,
        bgTops = List(SLIDES) { Color(0xFFFFFFFF) },
        bgBottoms = listOf(
            Color(0xFFF6F8FC), Color(0xFFF4F8FA), Color(0xFFF7F6FC), Color(0xFFF4F9F7), Color(0xFFF7F7FA), Color(0xFFF6F8FC),
        ),
        text = Color(0xFF0A0A0B), sub = Color(0xFF5C5F66), faint = Color(0xFF8E9199),
        card = Color(0xFFF2F3F6), border = Color(0x14000000), track = Color(0x14000000),
        accent = Color(0xFF0A0A0B), glow = Color(0xFF8AB4FF), glowStrength = 0.20f,
        solid = Color(0xFF0A0A0B), onSolid = Color.White,
    ) else RecapColors(
        dark = true,
        bgTops = listOf(
            Color(0xFF141518), Color(0xFF121518), Color(0xFF151416), Color(0xFF121614), Color(0xFF141417), Color(0xFF141518),
        ),
        bgBottoms = List(SLIDES) { Color(0xFF050506) },
        text = Color(0xFFF5F5F7), sub = Color(0xFFB0B3BA), faint = Color(0xFF7C7F86),
        // Kartu jelas lebih terang dari latar + garis tepi tipis, supaya hitam tidak menyatu dengan hitam.
        card = Color(0xFF1C1D21), border = Color(0x24FFFFFF), track = Color(0x24FFFFFF),
        accent = Color(0xFFFFFFFF), glow = Color(0xFFFFFFFF), glowStrength = 0.07f,
        solid = Color(0xFFFFFFFF), onSolid = Color(0xFF0A0A0B),
    )
}

@Composable
private fun rememberRecapColors(): RecapColors {
    val context = LocalContext.current
    val appearance = remember(context) { (context.applicationContext as OlyunoApp).container.appearance }
    val mode by appearance.mode.collectAsState()
    val cs = MaterialTheme.colorScheme
    return buildRecapColors(custom = mode == ColorMode.Custom, light = cs.background.luminance() > 0.5f, cs = cs)
}

/** Kartu Recap: isian + garis tepi tipis. */
private fun Modifier.recapCard(rc: RecapColors, radius: Dp = 20.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this.background(rc.card, shape).border(1.dp, rc.border, shape)
}

/** 0..1 yang naik halus setelah [delayMs] saat [active]; kembali 0 saat tidak aktif, jadi tiap kunjungan memutar ulang. */
@Composable
private fun rememberReveal(active: Boolean, delayMs: Int = 0, durationMs: Int = 650): Float {
    val a = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            a.snapTo(0f)
            delay(delayMs.toLong())
            a.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing))
        } else {
            a.snapTo(0f)
        }
    }
    return a.value
}

/** Muncul: transparan -> penuh sambil naik sedikit. */
private fun Modifier.reveal(p: Float, rise: Float = 22f): Modifier =
    this.graphicsLayer {
        alpha = p
        translationY = (1f - p) * rise * density
    }

@Composable
private fun rememberCountUp(target: Long, active: Boolean, delayMs: Int = 150, durationMs: Int = 1100): Long {
    val a = remember { Animatable(0f) }
    LaunchedEffect(active, target) {
        if (active) {
            a.snapTo(0f)
            delay(delayMs.toLong())
            a.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing))
        } else {
            a.snapTo(0f)
        }
    }
    return (target * a.value).toLong()
}

/** Latar hidup: gradasi tipis yang berganti halus + tiga cahaya lembut yang melayang (diam bila Animasi smooth mati). */
@Composable
private fun RecapBackground(page: Int, moving: Boolean) {
    val rc = LocalRecap.current
    val idx = page.coerceIn(0, SLIDES - 1)
    val topT = rc.bgTops[idx]
    val botT = rc.bgBottoms[idx]
    val top by animateColorAsState(topT, tween(900), label = "bgTop")
    val bottom by animateColorAsState(botT, tween(900), label = "bgBottom")
    val phase = if (moving) {
        val t = rememberInfiniteTransition(label = "bgLoop")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(22000, easing = LinearEasing), RepeatMode.Restart), label = "p").value
    } else 0f
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(top, bottom)))
        val w = size.width
        val h = size.height
        val a = phase * 2f * PI.toFloat()
        fun glow(cx: Float, cy: Float, r: Float, c: Color) = drawCircle(
            Brush.radialGradient(listOf(c, Color.Transparent), center = Offset(cx, cy), radius = r),
            radius = r, center = Offset(cx, cy),
        )
        val g = rc.glowStrength
        glow(w * (0.25f + 0.12f * sin(a)), h * (0.22f + 0.06f * cos(a)), w * 0.75f, rc.glow.copy(alpha = g))
        glow(w * (0.8f + 0.10f * cos(a)), h * (0.55f + 0.08f * sin(a)), w * 0.7f, rc.glow.copy(alpha = g * 0.45f))
        glow(w * (0.35f + 0.10f * sin(a + 2f)), h * (0.92f + 0.04f * cos(a)), w * 0.8f, rc.glow.copy(alpha = g * 0.5f))
    }
}

/** Batang equalizer kecil yang bergerak naik turun. */
@Composable
private fun LiveBars(moving: Boolean, modifier: Modifier = Modifier, bars: Int = 24) {
    val rc = LocalRecap.current
    val lo = if (rc.dark) 0.14f else 0.07f
    val range = if (rc.dark) 0.22f else 0.12f
    val phase = if (moving) {
        val t = rememberInfiniteTransition(label = "bars")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), label = "p").value
    } else 0f
    Canvas(modifier) {
        val gap = 6.dp.toPx()
        val bw = (size.width - gap * (bars - 1)) / bars
        for (i in 0 until bars) {
            val k = 0.5f + 0.5f * sin(phase * 2f * PI.toFloat() * (1 + i % 3) + i * 0.7f)
            val hh = size.height * (0.18f + 0.82f * k)
            val x = i * (bw + gap)
            drawRoundRect(
                rc.accent.copy(alpha = lo + range * k),
                topLeft = Offset(x, size.height - hh),
                size = androidx.compose.ui.geometry.Size(bw, hh),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(bw / 2f, bw / 2f),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecapDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    var periodIdx by rememberSaveable { mutableIntStateOf(RecapPeriod.Year.ordinal) }
    val period = RecapPeriod.values()[periodIdx]
    val from = remember(period) { periodStart(period) }
    val rows: List<PlayRow>? by remember(from) { vm.playRows(from).map<List<PlayRow>, List<PlayRow>?> { it } }
        .collectAsStateWithLifecycle(initialValue = null)
    val stats = remember(rows) { rows?.toStats(5) }
    val streak by vm.streak.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val moving = LocalSmoothAnim.current
    val periodText = t(period.label)

    val rc = rememberRecapColors()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // Ikon status bar dan bilah navigasi mengikuti terang / gelapnya Recap (jendela dialog punya pengaturan sendiri).
        val dialogView = LocalView.current
        SideEffect {
            val window = (dialogView.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, dialogView)
            controller.isAppearanceLightStatusBars = !rc.dark
            controller.isAppearanceLightNavigationBars = !rc.dark
            // Jendela dialog digambar sampai ke tepi layar (di bawah status bar dan bilah navigasi), tanpa peredup,
            // supaya tidak ada celah yang menampakkan halaman di belakang Recap.
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window.setDimAmount(0f)
            window.addFlags(
                android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    android.view.WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            )
            window.setLayout(
                android.view.WindowManager.LayoutParams.MATCH_PARENT,
                android.view.WindowManager.LayoutParams.MATCH_PARENT,
            )
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }
        CompositionLocalProvider(LocalRecap provides rc) {
        val s = stats
        val pager = rememberPagerState(pageCount = { SLIDES })
        // Ganti periode: kembali ke slide pertama supaya animasi pembuka diputar ulang.
        LaunchedEffect(periodIdx) { if (pager.currentPage != 0) pager.scrollToPage(0) }
        val minutes = if (s != null && s.totalSec > 0) maxOf(1L, (s.totalSec + 30) / 60) else 0L
        val longest = if (from == 0L) streak.longest
        else longestRun(streak.days, streak.saved, StreakStore.epochDay(from), streak.todayEpochDay)

        Box(Modifier.fillMaxSize().background(rc.bgBottoms[0])) {
            RecapBackground(page = pager.currentPage, moving = moving)

            // Ketuk kiri / kanan untuk pindah slide. Dipasang di pembungkus pager (bukan lapisan di atasnya) supaya
            // tombol di dalam slide, seperti Bagikan Recap, menerima ketukan lebih dulu dan tidak tertelan.
            Box(
                Modifier.fillMaxSize().pointerInput(pager, onDismiss) {
                    val edge = 150.dp.toPx()
                    detectTapGestures { off ->
                        if (off.y < edge || off.y > size.height - edge) return@detectTapGestures
                        if (off.x < size.width / 2f) {
                            scope.launch { if (pager.currentPage > 0) pager.animateScrollToPage(pager.currentPage - 1) }
                        } else {
                            scope.launch { if (pager.currentPage < SLIDES - 1) pager.animateScrollToPage(pager.currentPage + 1) else onDismiss() }
                        }
                    }
                },
            ) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                val active = pager.currentPage == page
                Box(
                    Modifier.fillMaxSize().padding(horizontal = 28.dp).padding(top = 110.dp, bottom = 40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        s == null -> Text(t("Memuat…"), color = rc.sub, fontSize = 16.sp)
                        s.total == 0 -> Text(
                            t("Belum ada data untuk periode ini"),
                            color = rc.text, fontSize = 18.sp, textAlign = TextAlign.Center,
                            modifier = Modifier.reveal(rememberReveal(active)),
                        )
                        else -> when (page) {
                            0 -> RecapIntro(periodText, s.total.toLong(), active, moving)
                            1 -> RecapTime(minutes, s.uniqueSongs, s.activeDays, s.total, active, moving)
                            2 -> RecapTopSong(s.songs.firstOrNull(), active, moving)
                            3 -> RecapArtists(s.artists.take(3).map { Triple(it.name, it.thumbnail, it.count) }, active)
                            4 -> RecapSongs(s.songs.take(5).map { Triple(it.song.title + "\u0000" + it.song.artist, it.song.thumbnail, it.count) }, active)
                            else -> RecapStreak(
                                longest = longest,
                                active = active,
                                onShare = {
                                    scope.launch {
                                        val ok = shareRekapImage(
                                            context,
                                            RekapData(
                                                periodLabel = periodText,
                                                dark = rc.dark,
                                                minutes = minutes,
                                                songs = s.uniqueSongs,
                                                activeDays = s.activeDays,
                                                longestStreak = longest,
                                                topSongs = s.songs.take(3).map { RekapEntry(it.song.title, it.song.artist, it.song.thumbnail) },
                                                topArtists = s.artists.take(3).map { RekapEntry(it.name, null, it.thumbnail) },
                                            ),
                                        )
                                        if (!ok) TopMessages.show(t("Tidak ada aplikasi untuk berbagi"))
                                    }
                                },
                            )
                        }
                    }
                }
            }

            }

            Column(Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    repeat(SLIDES) { i ->
                        val fill by androidx.compose.animation.core.animateFloatAsState(
                            if (i <= pager.currentPage) 1f else 0f, tween(420), label = "seg$i",
                        )
                        Box(
                            Modifier.weight(1f).height(3.dp).clip(CircleShape).background(rc.track),
                        ) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(rc.accent))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        RecapPeriod.values().forEach { p ->
                            val sel = p == period
                            Box(
                                Modifier
                                    .clip(CircleShape)
                                    .then(if (sel) Modifier.background(rc.solid) else Modifier.recapCard(rc, 50.dp))
                                    .clickable { periodIdx = p.ordinal }
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    t(p.label),
                                    color = if (sel) rc.onSolid else rc.text,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(
                        Modifier.size(34.dp).clip(CircleShape).recapCard(rc, 50.dp).clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Close, t("Tutup"), tint = rc.text, modifier = Modifier.size(20.dp)) }
                }
            }
            Spacer(Modifier.navigationBarsPadding())
        }
        }
    }
}

// ------------------------------------------------------------------ slide

@Composable
private fun RecapIntro(periodText: String, plays: Long, active: Boolean, moving: Boolean) {
    val rc = LocalRecap.current
    val icon = rememberReveal(active, 0, 800)
    val title = rememberReveal(active, 250, 800)
    val sub = rememberReveal(active, 600)
    val pulse = if (moving) {
        rememberInfiniteTransition(label = "intro").animateFloat(
            0.94f, 1.06f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse",
        ).value
    } else 1f
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(96.dp).scale(pulse).reveal(icon).clip(CircleShape).background(rc.solid),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.AutoAwesome, null, tint = rc.onSolid, modifier = Modifier.size(46.dp)) }
        Spacer(Modifier.height(28.dp))
        Text("Recap", color = rc.text, fontSize = 56.sp, fontWeight = FontWeight.Bold, modifier = Modifier.reveal(title, 30f))
        Spacer(Modifier.height(8.dp))
        Text(
            periodText, color = rc.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.reveal(sub).recapCard(rc, 50.dp).padding(horizontal = 16.dp, vertical = 7.dp),
        )
        Spacer(Modifier.height(18.dp))
        Text(
            t("Perjalanan musikmu, dalam beberapa ketukan"),
            color = rc.sub, fontSize = 15.sp, textAlign = TextAlign.Center,
            modifier = Modifier.reveal(sub),
        )
    }
}

@Composable
private fun RecapTime(minutes: Long, songs: Int, days: Int, plays: Int, active: Boolean, moving: Boolean) {
    val rc = LocalRecap.current
    val head = rememberReveal(active, 0)
    val shown = rememberCountUp(minutes, active)
    val unit = rememberReveal(active, 900)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        LiveBars(moving, Modifier.fillMaxWidth().height(150.dp).align(Alignment.BottomCenter).alpha(if (active) 1f else 0f))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(t("Kamu mendengarkan selama"), color = rc.sub, fontSize = 16.sp, modifier = Modifier.reveal(head))
            Text(num(shown), color = rc.text, fontSize = 80.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(t("menit"), color = rc.sub, fontSize = 22.sp, fontWeight = FontWeight.Medium, modifier = Modifier.reveal(unit))
            Spacer(Modifier.height(28.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RecapStat(num(songs.toLong()), t("lagu berbeda"), Modifier.weight(1f).reveal(rememberReveal(active, 1100)))
                RecapStat(num(days.toLong()), t("hari aktif"), Modifier.weight(1f).reveal(rememberReveal(active, 1250)))
                RecapStat(num(plays.toLong()), t("kali diputar"), Modifier.weight(1f).reveal(rememberReveal(active, 1400)))
            }
        }
    }
}

@Composable
private fun RecapTopSong(top: app.tunes.data.StatSong?, active: Boolean, moving: Boolean) {
    if (top == null) return
    val rc = LocalRecap.current
    val head = rememberReveal(active, 0)
    val art = rememberReveal(active, 200, 800)
    val text = rememberReveal(active, 700)
    val count = rememberCountUp(top.count.toLong(), active, 900, 800)
    val breathe = if (moving) {
        rememberInfiniteTransition(label = "art").animateFloat(
            1f, 1.035f, infiniteRepeatable(tween(3200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b",
        ).value
    } else 1f
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(t("Lagu nomor 1 mu"), color = rc.sub, fontSize = 16.sp, modifier = Modifier.reveal(head))
        Spacer(Modifier.height(22.dp))
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(250.dp).scale(breathe * (0.9f + 0.1f * art)).alpha(art * 0.6f).clip(RoundedCornerShape(36.dp))
                    .background(rc.glow.copy(alpha = if (rc.dark) 0.08f else 0.16f)),
            )
            Artwork(
                url = top.song.thumbnail,
                modifier = Modifier.size(224.dp).scale(breathe * (0.85f + 0.15f * art)).alpha(art)
                    .border(1.dp, rc.border, RoundedCornerShape(26.dp)),
                shape = RoundedCornerShape(26.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
        Column(Modifier.reveal(text), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(top.song.title, color = rc.text, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(top.song.artist, color = rc.sub, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(12.dp))
            Text(
                t("%d kali diputar", count.toInt()), color = rc.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.recapCard(rc, 50.dp).padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun RecapArtists(items: List<Triple<String, String?, Int>>, active: Boolean) {
    val rc = LocalRecap.current
    val head = rememberReveal(active, 0)
    val max = (items.maxOfOrNull { it.third } ?: 1).coerceAtLeast(1)
    Column(Modifier.fillMaxWidth()) {
        Text(t("Artis teratas"), color = rc.sub, fontSize = 16.sp, modifier = Modifier.reveal(head))
        Spacer(Modifier.height(18.dp))
        items.forEachIndexed { i, (name, thumb, count) ->
            val p = rememberReveal(active, 250 + i * 220, 700)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp).reveal(p, 30f).recapCard(rc, 24.dp).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${i + 1}", color = rc.text, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(34.dp))
                Artwork(url = thumb, modifier = Modifier.size(if (i == 0) 72.dp else 58.dp).scale(0.8f + 0.2f * p), shape = CircleShape)
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(name, color = rc.text, fontSize = if (i == 0) 20.sp else 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(rc.track)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(p * count / max.toFloat()).clip(CircleShape).background(rc.accent))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(t("%d kali diputar", count), color = rc.sub, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun RecapSongs(items: List<Triple<String, String?, Int>>, active: Boolean) {
    val rc = LocalRecap.current
    val head = rememberReveal(active, 0)
    Column(Modifier.fillMaxWidth()) {
        Text(t("5 lagu teratas"), color = rc.sub, fontSize = 16.sp, modifier = Modifier.reveal(head))
        Spacer(Modifier.height(14.dp))
        items.forEachIndexed { i, (titleArtist, thumb, count) ->
            val p = rememberReveal(active, 200 + i * 170, 650)
            val title = titleArtist.substringBefore('\u0000')
            val artist = titleArtist.substringAfter('\u0000', "")
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp).reveal(p, 26f).recapCard(rc, 20.dp).padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${i + 1}", color = rc.faint, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(26.dp))
                Artwork(url = thumb, modifier = Modifier.size(50.dp), shape = RoundedCornerShape(11.dp))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(title, color = rc.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(artist, color = rc.sub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("$count×", color = rc.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun RecapStreak(longest: Int, active: Boolean, onShare: () -> Unit) {
    val rc = LocalRecap.current
    val flame = rememberReveal(active, 0, 800)
    val shown = rememberCountUp(longest.toLong(), active, 300, 900)
    val label = rememberReveal(active, 200)
    val button = rememberReveal(active, 1100)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FlameLogo(on = true, size = 96.dp, animated = LocalSmoothAnim.current, modifier = Modifier.reveal(flame).scale(0.7f + 0.3f * flame))
        Spacer(Modifier.height(8.dp))
        Text(t("Streak terpanjang"), color = rc.sub, fontSize = 16.sp, modifier = Modifier.reveal(label))
        Text(t("%d hari", shown.toInt()), color = rc.text, fontSize = 52.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(34.dp))
        Row(
            Modifier
                .reveal(button)
                .clip(RoundedCornerShape(18.dp))
                .background(rc.solid)
                .clickable(onClick = onShare)
                .padding(horizontal = 30.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Share, null, tint = rc.onSolid, modifier = Modifier.size(18.dp))
            Text(t("Bagikan Recap"), color = rc.onSolid, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun RecapStat(value: String, label: String, modifier: Modifier) {
    val rc = LocalRecap.current
    Column(
        modifier.recapCard(rc, 20.dp).padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = rc.text, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = rc.sub, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 2)
    }
}
