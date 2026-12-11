package app.tunes.ui

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tunes.MainViewModel
import app.tunes.data.BadgeIcon
import app.tunes.data.BadgeProgress
import app.tunes.i18n.AppLanguage
import app.tunes.i18n.I18n
import app.tunes.i18n.t
import app.tunes.player.PlayerState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

/**
 * Halaman Lencana (tab Anda). Daftar per kelompok (Streak, Mendengar, Jelajah) dalam kartu putih seperti halaman Streak;
 * tiap baris = medali + nama + deskripsi + status, dipisah garis penuh. Lencana yang diraih berupa segel bergerigi hitam.
 * Ketuk baris = sheet detail dengan progres dan tombol Bagikan.
 */
@Composable
fun BadgesPage(
    vm: MainViewModel,
    player: PlayerState,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
) {
    val badges by vm.badges.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val locale = if (I18n.effective == AppLanguage.English) Locale.ENGLISH else Locale("id", "ID")

    SubPage(title = t("Lencana"), vm = vm, player = player, onBack = onBack, onOpenPlayer = onOpenPlayer) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = LocalTopInset.current, bottom = 24.dp + LocalBottomInset.current),
        ) {
            item(key = "head") {
                Column(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp)) {
                    FilterBar(filter) { filter = it }
                }
            }
            val groupNames = listOf("Streak", "Mendengar", "Jelajah")
            var shown = 0
            for (g in 0..2) {
                val all = badges.filter { it.def.group == g }
                val vis = all.filter { filter == 0 || (filter == 1 && it.done) || (filter == 2 && !it.done) }
                if (vis.isEmpty()) continue
                shown += vis.size
                item(key = "g$g") {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(t(groupNames[g]), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(
                            t("%d dari %d", all.count { it.done }, all.size),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item(key = "c$g") {
                    WhiteCard {
                        Column(Modifier.fillMaxWidth()) {
                            vis.forEachIndexed { i, b ->
                                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)))
                                BadgeRow(b, locale) { openId = b.def.id }
                            }
                        }
                    }
                }
            }
            if (shown == 0) {
                item(key = "empty") {
                    Text(
                        t("Belum ada lencana di sini."),
                        modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    val sel = badges.firstOrNull { it.def.id == openId }
    if (sel != null) BadgeSheet(sel, locale) { openId = null }
}

@Composable
private fun FilterBar(selected: Int, onSelect: (Int) -> Unit) {
    val labels = listOf(t("Semua"), t("Diraih"), t("Belum"))
    val solid = solidColors()
    Row(
        Modifier
            .padding(top = 16.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            .padding(3.dp),
    ) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .softClickable(pressedScale = 0.97f, shape = CircleShape) { onSelect(i) }
                    .clip(CircleShape)
                    .background(if (on) solid.container else Color.Transparent)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (on) solid.content else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun BadgeRow(b: BadgeProgress, locale: Locale, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .pressScale(source, 0.97f)
            .pressClickable(source, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Medal(b, 52.dp, 22.dp, fill = Color(0xFF0E0E10), glyph = Color.White)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(t(b.def.name), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(t(b.def.desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(
                statusText(b, locale),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (b.done) MaterialTheme.colorScheme.onSurface else arcColor(),
            )
        }
    }
}

/**
 * Medali: cincin progres (biru langit) kalau belum diraih; segel bergerigi berisian penuh kalau sudah.
 * [fill]/[glyph] dipakai di kartu putih (selalu hitam/putih); kosong = warna kebalikan tema.
 */
@Composable
private fun Medal(b: BadgeProgress, dim: Dp, iconDim: Dp, fill: Color? = null, glyph: Color? = null) {
    val solid = solidColors()
    val sealColor = fill ?: solid.container
    val glyphColor = glyph ?: solid.content
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val arc = arcColor()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val stroke = dim * 0.055f
    Box(Modifier.size(dim), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = stroke.toPx()
            val box = Size(this.size.width - w, this.size.height - w)
            val tl = Offset(w / 2, w / 2)
            if (b.done) {
                val s = this.size.minDimension
                val seal = Path()
                val n = 120
                for (k in 0 until n) {
                    val a = k * 2.0 * PI / n
                    val r = s * (0.48f - 0.016f * (1f + cos(a * 14).toFloat()))
                    val x = s / 2 + r * cos(a).toFloat()
                    val y = s / 2 + r * sin(a).toFloat()
                    if (k == 0) seal.moveTo(x, y) else seal.lineTo(x, y)
                }
                seal.close()
                drawPath(seal, sealColor)
                drawCircle(glyphColor.copy(alpha = 0.28f), radius = s * 0.37f, style = Stroke(s * 0.016f))
            } else {
                drawArc(track, 0f, 360f, false, topLeft = tl, size = box, style = Stroke(w))
                if (b.fraction > 0f) {
                    drawArc(arc, -90f, 360f * b.fraction, false, topLeft = tl, size = box, style = Stroke(w, cap = StrokeCap.Round))
                }
            }
        }
        Icon(iconFor(b.def.icon), null, Modifier.size(iconDim), tint = if (b.done) glyphColor else muted)
    }
}

@Composable
private fun arcColor(): Color =
    if (MaterialTheme.colorScheme.onSurface.luminance() < 0.5f) Color(0xFF2F8FE0) else Color(0xFF5AB4F0)

private fun iconFor(i: BadgeIcon): ImageVector = when (i) {
    BadgeIcon.FlameSmall -> FlameSmallIcon
    BadgeIcon.FlameMedium -> FlameMediumIcon
    BadgeIcon.FlameLarge -> FlameLargeIcon
    BadgeIcon.Note -> Icons.Rounded.MusicNote
    BadgeIcon.Notes -> NotesIcon
    BadgeIcon.Moon -> MoonCloudIcon
    BadgeIcon.Sunrise -> SunriseIcon
    BadgeIcon.CompassFilled -> CompassFilledIcon
    BadgeIcon.LyricNote -> LyricNoteIcon
    BadgeIcon.Playlist -> Icons.Rounded.PlaylistAdd
    BadgeIcon.Heart -> IosIcons.HeartFilled
    BadgeIcon.Spark -> OlyunoAiIcon
}

private fun num(v: Double, locale: Locale): String =
    if (v % 1.0 == 0.0) v.toInt().toString() else String.format(locale, "%.1f", v)

private fun statusText(b: BadgeProgress, locale: Locale): String {
    val day = b.earnedDay
    return if (day != null) {
        t("Diraih %s", LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("d MMM yyyy", locale)))
    } else {
        t("%s dari %s %s", num(b.current, locale), num(b.def.goal, locale), t(b.def.unit))
    }
}

/**
 * Sheet detail lencana, bergaya sheet khas Olyuno (sama dengan [ChoiceActionSheet]): latar transparan, dua kartu
 * melayang; kartu atas berisi medali, nama, deskripsi, progres, dan baris "Bagikan lencana"; kartu bawah "Tutup".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BadgeSheet(b: BadgeProgress, locale: Locale, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val cancel: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) onDismiss()
        }
    }
    val cardShape = RoundedCornerShape(28.dp)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        scrimColor = ModalScrim,
        shape = RoundedCornerShape(0.dp),
        containerColor = Color.Transparent,
        contentColor = sheetContentColor(),
        tonalElevation = 0.dp,
        dragHandle = null,
    ) {
        SheetThemed {
            val card = sheetContainerColor()
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp)
                    .smoothContentSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.fillMaxWidth().clip(cardShape).background(card).pureEdge(cardShape)) {
                    Column(
                        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Medal(b, 96.dp, 38.dp)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            t(b.def.name),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = sheetInk.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            t(b.def.desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = sheetInk.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(16.dp))
                        if (!b.done) {
                            LinearProgressIndicator(
                                progress = { b.fraction },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                                color = arcColor(),
                                trackColor = sheetInk.copy(alpha = 0.12f),
                                gapSize = 0.dp,
                                drawStopIndicator = {},
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                        Text(
                            statusText(b, locale),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = sheetInk,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(sheetInk.copy(alpha = 0.08f)))
                    Box(
                        Modifier.fillMaxWidth().softClickable(enabled = b.done) {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, t("Aku meraih lencana %s di Olyuno.", t(b.def.name)))
                            }
                            runCatching { context.startActivity(Intent.createChooser(send, null)) }
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (b.done) t("Bagikan lencana") else t("Belum diraih"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = sheetInk.copy(alpha = if (b.done) 1f else 0.4f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 56.dp, vertical = 16.dp),
                        )
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .softClickable(pressedScale = 0.98f, shape = cardShape, onClick = cancel)
                        .clip(cardShape)
                        .background(card)
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        t("Tutup"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = sheetInk,
                    )
                }
            }
        }
    }
}
