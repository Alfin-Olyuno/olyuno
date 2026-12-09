package app.tunes.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tunes.i18n.t
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Pemilih jam gaya roda (jam 00-23 dan menit 00-59, berputar tanpa ujung) dalam [IosSheet] khas Olyuno.
 * Pengganti dialog jam bawaan Android. [minuteOfDay] = nilai awal (jam * 60 + menit);
 * [onConfirm] dipanggil saat "Simpan" diketuk. "Batal" / ketuk di luar menutup tanpa menyimpan.
 */
@Composable
fun TimeWheelSheet(
    title: String,
    minuteOfDay: Int,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit,
) {
    val startH = (minuteOfDay / 60).coerceIn(0, 23)
    val startM = (minuteOfDay % 60).coerceIn(0, 59)
    var hour by remember { mutableIntStateOf(startH) }
    var minute by remember { mutableIntStateOf(startM) }

    IosSheet(onDismiss = onDismiss) { dismiss ->
        IosCard {
            IosCardTitle(title)
            Box(
                Modifier.fillMaxWidth().height(WheelHeight).padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Pita sorot baris terpilih.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(WheelItemHeight)
                        .clip(RoundedCornerShape(16.dp))
                        .background(sheetInk.copy(alpha = 0.10f)),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    TimeWheel(count = 24, initial = startH, onValue = { hour = it }, modifier = Modifier.width(92.dp).fillMaxHeight())
                    Text(
                        ":",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = sheetInk,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                    TimeWheel(count = 60, initial = startM, onValue = { minute = it }, modifier = Modifier.width(92.dp).fillMaxHeight())
                }
            }
            IosRow(onClick = {
                onConfirm(hour, minute)
                dismiss()
            }) {
                Text(
                    t("Simpan"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = sheetInk,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(vertical = 16.dp),
                )
            }
        }
    }
}

private val WheelItemHeight = 44.dp
private val WheelHeight = WheelItemHeight * 5

/** Satu roda: daftar angka 00..[count]-1 yang diulang ribuan kali supaya terasa berputar tanpa ujung. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimeWheel(count: Int, initial: Int, onValue: (Int) -> Unit, modifier: Modifier = Modifier) {
    val repeat = 1000
    val base = count * repeat
    // 5 baris terlihat; item terpilih di tengah, jadi item pertama yang terlihat = terpilih - 2.
    val state = rememberLazyListState(initialFirstVisibleItemIndex = base + initial - 2)
    val fling = rememberSnapFlingBehavior(state)
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    // Posisi tengah roda dalam satuan indeks item (pecahan saat sedang bergeser).
    val centerPos by remember(state) {
        derivedStateOf {
            val info = state.layoutInfo
            val first = info.visibleItemsInfo.firstOrNull()
            if (first == null) {
                state.firstVisibleItemIndex + 2f
            } else {
                val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                first.index + (mid - (first.offset + first.size / 2f)) / first.size
            }
        }
    }
    val selected by remember(state) { derivedStateOf { centerPos.roundToInt() } }

    LaunchedEffect(state) {
        snapshotFlow { selected % count }
            .distinctUntilChanged()
            .drop(1) // nilai awal sudah dipegang pemanggil
            .collect { v ->
                onValue(v)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
    }

    LazyColumn(state = state, flingBehavior = fling, modifier = modifier) {
        items(count * repeat * 2) { i ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(WheelItemHeight)
                    .graphicsLayer {
                        val d = abs(i - centerPos)
                        alpha = (1f - d * 0.38f).coerceIn(0.18f, 1f)
                        val s = if (d < 0.5f) 1.06f else 1f
                        scaleX = s
                        scaleY = s
                    }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        scope.launch { state.animateScrollToItem(i - 2) }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    String.format(java.util.Locale.ROOT, "%02d", i % count),
                    fontSize = 26.sp,
                    fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Normal,
                    color = sheetInk,
                )
            }
        }
    }
}
