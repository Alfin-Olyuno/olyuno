package app.tunes.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tunes.MainViewModel
import app.tunes.data.StreakState
import app.tunes.data.StreakStore
import app.tunes.i18n.AppLanguage
import app.tunes.i18n.I18n
import app.tunes.i18n.t
import app.tunes.player.PlayerState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private val FlameOrange = Color(0xFFFF8A1F)
private val IceBlue = Color(0xFF6CC4F2)

/** Kartu pembungkus: gaya sama dengan kartu menu (solid, atau agak tembus di gaya Kaca). */
@Composable
private fun Modifier.streakCard(corner: Int = 24): Modifier {
    val shape = RoundedCornerShape(corner.dp)
    return this.glassCard(shape)
}

/** Api streak: lihat [FlameLogo]. Animasinya ikut pengaturan animasi smooth. */
@Composable
private fun Flame(on: Boolean, size: Int) {
    FlameLogo(on = on, size = size.dp, animated = LocalSmoothAnim.current)
}

/**
 * Kartu streak di Beranda (di bawah sapaan): api + angka streak, dan 7 titik untuk 7 hari terakhir.
 * Ketuk untuk membuka halaman detail.
 */
@Composable
fun StreakHomeCard(state: StreakState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .streakCard()
            .softClickable(pressedScale = 0.98f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Flame(on = state.countedToday, size = 36)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (state.current > 0) "${state.current} ${t("hari beruntun")}" else t("Streak"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = when {
                    state.current == 0 -> t("Mulai streak dengan mendengarkan musik")
                    state.countedToday -> t("Hari ini sudah terhitung")
                    else -> t("Dengarkan musik hari ini untuk menjaga streak")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            for (offset in 6 downTo 0) {
                val day = state.todayEpochDay - offset
                val counted = day in state.days
                val saved = day in state.saved
                val isToday = offset == 0
                val dot = Modifier.size(8.dp).clip(CircleShape)
                Box(
                    when {
                        counted -> dot.background(FlameOrange)
                        saved -> dot.background(IceBlue)
                        isToday -> dot.border(1.5.dp, FlameOrange, CircleShape)
                        else -> dot.background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f))
                    },
                )
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.ROOT, "%d:%02d", total / 60, total % 60)
}

/**
 * Halaman detail streak: polos, tanpa kartu. Urutan: angka + api, Hari ini (progres nyata, berubah tiap detik saat
 * lagu diputar), Minggu ini, Statistik, lalu kalender bulanan. Tiap bagian punya judul kiri yang sama dan dipisah
 * garis tipis; tidak ada teks aturan statis, semua keterangan mengikuti keadaan sekarang.
 */
@Composable
fun StreakPage(
    vm: MainViewModel,
    player: PlayerState,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
) {
    val s by vm.streak.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refreshStreak() }
    // Selama halaman terbuka, progres diterbitkan tiap detik (waktu nyata).
    androidx.compose.runtime.DisposableEffect(Unit) {
        vm.setStreakLive(true)
        onDispose { vm.setStreakLive(false) }
    }
    var monthOffset by rememberSaveable { mutableIntStateOf(0) }

    SubPage(title = t("Streak"), vm = vm, player = player, onBack = onBack, onOpenPlayer = onOpenPlayer) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = LocalTopInset.current, bottom = 24.dp + LocalBottomInset.current),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item(key = "hero") { WhiteCard {
                val smooth = LocalSmoothAnim.current
                val count = remember { Animatable(if (smooth) 0f else 1f) }
                LaunchedEffect(s.current) {
                    if (smooth) {
                        count.snapTo(0f)
                        count.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
                    } else count.snapTo(1f)
                }
                Column(
                    Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Flame(on = s.countedToday, size = 96)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = (s.current * count.value).toInt().toString(),
                        fontSize = 72.sp,
                        lineHeight = 76.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        t("hari beruntun"),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } }

            item(key = "today") { WhiteCard { TodaySection(s) } }
            item(key = "week") { WhiteCard { WeekStrip(s) } }
            item(key = "stats") { WhiteCard { StatsSection(s) } }
            item(key = "calendar") {
                WhiteCard { StreakCalendar(s, monthOffset, onMonthOffset = { monthOffset = it }) }
            }
        }
    }
}

/** Kartu di halaman Streak dan Lencana: putih asli di tampilan terang; di tampilan gelap memakai abu arang seperti kartu lain. */
@Composable
internal fun WhiteCard(content: @Composable () -> Unit) {
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow),
        ) { content() }
        return
    }
    val ink = Color(0xFF0E0E10)
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(
            surface = Color.White,
            onSurface = ink,
            onSurfaceVariant = Color(0xFF5F5F63),
        ),
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides ink) {
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(28.dp)).background(Color.White),
            ) { content() }
        }
    }
}

/** Judul bagian: rata kiri, sama di semua bagian; [trailing] = keterangan kecil di kanan. */
@Composable
private fun StreakTitle(text: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Bagian "Hari ini": progres nyata. Garis = yang paling dekat selesai antara jalur lagu (80% atau 2 menit) dan
 * jalur total 5 menit. Keterangan di bawahnya berubah menurut keadaan: belum diputar, sedang menghitung (sisa waktu
 * berkurang tiap detik), dijeda, sudah terhitung, atau jam perangkat mencurigakan.
 */
@Composable
private fun TodaySection(s: StreakState) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp)) {
        StreakTitle(t("Hari ini"))
        val songFrac = (s.songMs.toFloat() / s.songNeedMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
        val totalFrac = (s.todayMs.toFloat() / StreakStore.DAY_TOTAL_MS).coerceIn(0f, 1f)
        val remaining = minOf(
            (s.songNeedMs - s.songMs).coerceAtLeast(0L),
            (StreakStore.DAY_TOTAL_MS - s.todayMs).coerceAtLeast(0L),
        )
        if (s.countedToday) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(FlameOrange))
                Spacer(Modifier.width(10.dp))
                Text(t("Hari ini sudah terhitung."), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                t("Total hari ini %s", formatMs(s.todayMs)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val target = maxOf(songFrac, totalFrac)
            val prog by androidx.compose.animation.core.animateFloatAsState(target, tween(400, easing = FastOutSlowInEasing), label = "todayProg")
            LinearProgressIndicator(
                progress = { prog },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                color = FlameOrange,
                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f),
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = when {
                    s.clockSuspicious -> t("Jam perangkat berubah mendadak, jadi hari ini belum dihitung.")
                    s.playing -> t("Menghitung, sisa %s", formatMs(remaining))
                    s.songMs > 0L || s.todayMs > 0L -> t("Dijeda, sisa %s", formatMs(remaining))
                    else -> t("Putar lagu untuk mulai menghitung")
                },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (s.playing && !s.clockSuspicious) FlameOrange else MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth()) {
                TimeStat(t("Lagu ini"), "${formatMs(s.songMs)} / ${formatMs(s.songNeedMs)}", Modifier.weight(1f))
                TimeStat(t("Total hari ini"), "${formatMs(s.todayMs)} / ${formatMs(StreakStore.DAY_TOTAL_MS)}", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TimeStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

/** Bagian "Statistik": rekor, freeze, total hari, dan kapan freeze berikutnya didapat (bukan teks aturan statis). */
@Composable
private fun StatsSection(s: StreakState) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp)) {
        StreakTitle(t("Statistik"))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            StatColumn(t("Rekor terpanjang"), "${s.longest}", Modifier.weight(1f))
            VerticalHairline()
            StatColumn(t("Freeze"), "${s.freezes}/${StreakStore.MAX_FREEZES}", Modifier.weight(1f))
            VerticalHairline()
            StatColumn(t("Total hari"), "${s.days.size}", Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        val untilFreeze = StreakStore.STREAK_PER_FREEZE - (s.current % StreakStore.STREAK_PER_FREEZE)
        Text(
            text = if (s.freezes >= StreakStore.MAX_FREEZES) t("Freeze penuh") else t("Freeze berikutnya dalam %s hari", untilFreeze.toString()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun VerticalHairline() {
    Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)))
}

/** Satu angka ringkas: nilai di atas, keterangan kecil di bawah, rata tengah. */
@Composable
private fun StatColumn(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

/** Strip 7 hari minggu ini (Senin sampai Minggu): terhitung = lingkaran oranye, diselamatkan freeze = biru muda, hari ini = cincin. */
@Composable
private fun WeekStrip(s: StreakState) {
    val locale = if (I18n.effective == AppLanguage.English) Locale.ENGLISH else Locale("id", "ID")
    val today = LocalDate.ofEpochDay(s.todayEpochDay)
    val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
    val countedThisWeek = (0 until 7).count { monday.plusDays(it.toLong()).toEpochDay().let { e -> e in s.days } }
    Column(Modifier.fillMaxWidth().padding(vertical = 20.dp)) {
    Column(Modifier.padding(horizontal = 20.dp)) { StreakTitle(t("Minggu ini"), "$countedThisWeek/7") }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        for (i in 0 until 7) {
            val d = monday.plusDays(i.toLong())
            val epoch = d.toEpochDay()
            val counted = epoch in s.days
            val saved = epoch in s.saved
            val isToday = epoch == s.todayEpochDay
            val future = epoch > s.todayEpochDay
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    d.dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                val base = Modifier.size(38.dp).clip(CircleShape)
                Box(
                    when {
                        counted -> base.background(FlameOrange)
                        saved -> base.background(IceBlue.copy(alpha = 0.25f))
                        isToday -> base.border(1.5.dp, FlameOrange, CircleShape)
                        else -> base
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    if (saved && !counted) {
                        FreezeLogo(size = 22.dp, animated = false)
                    } else {
                        Text(
                            d.dayOfMonth.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (counted || isToday) FontWeight.Bold else FontWeight.Normal,
                            color = when {
                                counted -> Color.White
                                future -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun StreakCalendar(s: StreakState, monthOffset: Int, onMonthOffset: (Int) -> Unit) {
    val locale = if (I18n.effective == AppLanguage.English) Locale.ENGLISH else Locale("id", "ID")
    val today = LocalDate.ofEpochDay(s.todayEpochDay)
    val month = YearMonth.from(today).plusMonths(monthOffset.toLong())
    val earliest = (s.days + s.saved).minOrNull()?.let { YearMonth.from(LocalDate.ofEpochDay(it)) } ?: YearMonth.from(today)
    val canPrev = month.isAfter(earliest)
    val canNext = monthOffset < 0
    val first = month.atDay(1)
    val lead = first.dayOfWeek.value - 1 // Senin = kolom pertama
    val length = month.lengthOfMonth()
    val rows = (lead + length + 6) / 7

    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SmoothIconButton(onClick = { onMonthOffset(monthOffset - 1) }, enabled = canPrev) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = null)
            }
            Text(
                "${month.month.getDisplayName(TextStyle.FULL, locale)} ${month.year}",
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            SmoothIconButton(onClick = { onMonthOffset(monthOffset + 1) }, enabled = canNext) {
                Icon(IosIcons.ChevronRight, contentDescription = null)
            }
        }
        Row(Modifier.fillMaxWidth()) {
            for (dow in DayOfWeek.values()) {
                Text(
                    dow.getDisplayName(TextStyle.SHORT, locale),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                for (c in 0 until 7) {
                    val dayOfMonth = r * 7 + c - lead + 1
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (dayOfMonth in 1..length) {
                            DayCell(
                                dayOfMonth = dayOfMonth,
                                epochDay = first.toEpochDay() + dayOfMonth - 1,
                                s = s,
                            )
                        } else {
                            Spacer(Modifier.size(38.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(FlameOrange))
            Spacer(Modifier.width(6.dp))
            Text(t("Terhitung"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(16.dp))
            FreezeLogo(size = 16.dp, animated = false)
            Spacer(Modifier.width(6.dp))
            Text(t("Diselamatkan freeze"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DayCell(dayOfMonth: Int, epochDay: Long, s: StreakState) {
    val counted = epochDay in s.days
    val saved = epochDay in s.saved
    val isToday = epochDay == s.todayEpochDay
    val future = epochDay > s.todayEpochDay
    val base = Modifier.size(38.dp).clip(CircleShape)
    val mod = when {
        counted -> base.background(FlameOrange)
        saved -> base.background(IceBlue.copy(alpha = 0.25f))
        isToday -> base.border(1.5.dp, FlameOrange, CircleShape)
        else -> base
    }
    Box(mod, contentAlignment = Alignment.Center) {
        if (saved && !counted) {
            FreezeLogo(size = 24.dp, animated = false)
        } else {
            Text(
                dayOfMonth.toString(),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (counted || isToday) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    counted -> Color.White
                    future -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
}
