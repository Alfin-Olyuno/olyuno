// #Poster
package app.tunes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tunes.i18n.t
import kotlinx.coroutines.launch

/** Sheet pengaturan hasil poster */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun PosterSaveSheet(
    live: Boolean,
    share: Boolean,
    state: PosterState,
    onImage: (PosterImageOpts) -> Unit,
    onLive: (PosterLiveOpts) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // Pilihan digulir di area terbatas
    val listMaxH = (LocalConfiguration.current.screenHeightDp * 0.4f).dp
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { sheetState.hide() }.invokeOnCompletion { if (!sheetState.isVisible) onDismiss() } }
    val saveScroll = rememberScrollState()
    val tapGuard = remember { TapGuard() }
    var res by remember { mutableIntStateOf(1) }
    var jpg by remember { mutableStateOf(false) }
    var jq by remember { mutableIntStateOf(90) }
    var fpsI by remember { mutableIntStateOf(1) }
    var durI by remember { mutableIntStateOf(1) }
    var qualI by remember { mutableIntStateOf(1) }
    var sound by remember { mutableStateOf(true) }
    var songI by remember { mutableIntStateOf(0) }
    var start by remember { mutableIntStateOf(0) }
    var pickSong by remember { mutableStateOf(false) }
    val songs = remember(state.cards.size) { state.cards.map { it.song }.distinctBy { it.videoId } }
    val widths = if (live) listOf(480, 720, 1080) else listOf(480, 720, 1080)
    val fpsList = listOf(24, 30, 60)
    val durList = listOf(4, 8, 12)
    val w = widths[res]
    val ratio = state.format.ratio
    val h = if (live) Math.round(w / ratio / 2f) * 2 else Math.round(w / ratio)
    val song = if (live && sound) songs.getOrNull(songI) else null
    // durI == durList.size berarti sepanjang lagu (butuh lagu yang durasinya diketahui)
    val songSec = song?.durationSec ?: 0
    val full = durI == durList.size && songSec > 0
    val secs = if (full) songSec.coerceAtMost(LIVE_FULL_MAX_SEC) else durList[durI.coerceAtMost(durList.lastIndex)]
    val maxStart = if (full) 0 else (songSec - secs).coerceAtLeast(0)
    val startSec = start.coerceAtMost(maxStart)
    val info = if (!live) "$w × $h px · " + (if (jpg) "JPG" else "PNG") else {
        val mb = (liveFileBitrate(w, h, fpsList[fpsI], qualI, full) / 8.0 * secs + (if (song != null) 16_000.0 * secs else 0.0)) / 1_000_000.0
        "$w × $h px · ${fpsList[fpsI]} fps · $secs " + t("dtk") + " · ± " + Math.max(1, Math.round(mb)) + " MB"
    }
    val ratioLabel = when (state.format) { PosterFormat.Story -> t("9:16 Story"); PosterFormat.Feed -> t("4:5 Feed"); PosterFormat.Square -> t("1:1 Kotak") }
    if (!pickSong) ModalBottomSheet(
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
            val cardShape = RoundedCornerShape(28.dp)
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.fillMaxWidth().clip(cardShape).background(card).pureEdge(cardShape).padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 16.dp)) {
                    Text(
                        if (live) t("Foto live") else t("Foto biasa"),
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = sheetInk.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center,
                    )
                    CompositionLocalProvider(LocalTapGuard provides tapGuard) {
                    Column(Modifier.fillMaxWidth().heightIn(max = listMaxH).sheetDragGuard().verticalScroll(saveScroll).tapGuard(saveScroll, tapGuard)) {
                    SheetLabel(t("Resolusi"))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        widths.forEachIndexed { i, v -> PosterChip(if (live) "${v}p" else "$v px", res == i) { res = i } }
                    }
                    SheetLabel(t("Rasio"))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(solidFill()).padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(ratioLabel, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                        Icon(Icons.Rounded.Lock, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!live) {
                        SheetLabel(t("Format"))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PosterChip("PNG", !jpg) { jpg = false }
                            PosterChip("JPG", jpg) { jpg = true }
                        }
                        if (jpg) {
                            SheetLabel(t("Kualitas JPG"))
                            PhotoSliderRow(t("Kualitas"), jq.toFloat(), 50f..100f) { jq = Math.round(it) }
                        }
                    } else {
                        SheetLabel(t("FPS"))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            fpsList.forEachIndexed { i, v -> PosterChip("$v", fpsI == i) { fpsI = i } }
                        }
                        SheetLabel(t("Durasi"))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            durList.forEachIndexed { i, v -> PosterChip("$v " + t("dtk"), durI == i || (!full && i == durList.lastIndex && durI > i)) { durI = i } }
                            if (songSec > 0) PosterChip(t("Sepanjang lagu"), full) { durI = durList.size }
                        }
                        SheetLabel(t("Kualitas video"))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(t("Hemat"), t("Normal"), t("Tinggi")).forEachIndexed { i, l -> PosterChip(l, qualI == i) { qualI = i } }
                        }
                        SheetLabel(t("Suara"))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PosterChip(t("Lagu"), sound) { sound = true }
                            PosterChip(t("Tanpa suara"), !sound) { sound = false }
                        }
                        if (sound && songs.isNotEmpty()) {
                            SheetLabel(t("Lagu"))
                            val cur = songs.getOrNull(songI) ?: songs.first()
                            Row(
                                Modifier.fillMaxWidth()
                                    .softClickable(pressedScale = 0.98f, shape = RoundedCornerShape(16.dp)) { pickSong = true }
                                    .clip(RoundedCornerShape(16.dp)).background(solidFill())
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(cur.title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    if (cur.artist.isNotBlank()) Text(cur.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                }
                                Icon(IosIcons.UpDown, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (maxStart > 0) PhotoSliderRow(t("Mulai dari"), startSec.toFloat(), 0f..maxStart.toFloat(), format = { clock(Math.round(it)) }) { start = Math.round(it) }
                        }
                    }
                    }
                    }
                    Text(
                        info,
                        modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = sheetInk.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .softClickable(pressedScale = 0.96f, shape = RoundedCornerShape(24.dp)) {
                                if (live) onLive(PosterLiveOpts(w, fpsList[fpsI], secs, qualI, song, startSec, full))
                                else onImage(PosterImageOpts(w, jpg, jq))
                            }
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(if (share) t("Bagikan") else t("Simpan"), color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold) }
                }
                Box(
                    Modifier.fillMaxWidth().softClickable(pressedScale = 0.98f, shape = cardShape, onClick = close).clip(cardShape).background(card).pureEdge(cardShape).padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(t("Batal"), color = sheetInk, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
    // Sheet pilih lagu memakai sheet pilihan khas Olyuno
    if (pickSong) ChoiceActionSheet(
        title = t("Pilih lagu"),
        options = songs.mapIndexed { i, s -> ChoiceOption(i, s.title, s.artist.takeIf { it.isNotBlank() }) },
        selected = songI,
        onPick = { songI = it; start = 0; pickSong = false },
        onDismiss = { pickSong = false },
    )
}

@Composable
private fun SheetLabel(text: String) {
    Text(
        text.uppercase(),
        color = sheetInk.copy(alpha = 0.6f),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
    )
}

/** Detik jadi menit:detik, mis. 106 jadi 1:46 */
private fun clock(sec: Int): String = (sec / 60).toString() + ":" + (sec % 60).toString().padStart(2, '0')
