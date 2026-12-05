package app.tunes.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Gestur ketuk dan geser dengan guard, dipakai bersama oleh [GuardedSlider] dan [CleanSlider].
 * Aturannya ada di KDoc [GuardedSlider]. [inset] = jarak sisi kiri / kanan jalur ke tepi komponen (setengah lebar
 * gagang). [onActiveChange] true saat jari menyentuh, false saat gestur selesai atau batal (dipakai untuk animasi tekan).
 */
@Composable
internal fun Modifier.sliderGuard(
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    enabled: Boolean,
    inset: Dp,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)?,
    onActiveChange: (Boolean) -> Unit = {},
): Modifier {
    val slop = LocalViewConfiguration.current.touchSlop
    val tapTimeout = LocalViewConfiguration.current.longPressTimeoutMillis
    val currentEnabled = rememberUpdatedState(enabled)
    val currentSteps = rememberUpdatedState(steps)
    val currentValueChange = rememberUpdatedState(onValueChange)
    val currentFinished = rememberUpdatedState(onValueChangeFinished)
    val currentRange = rememberUpdatedState(valueRange)
    val currentActive = rememberUpdatedState(onActiveChange)

    return this.pointerInput(slop, inset) {
        val insetPx = inset.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (!currentEnabled.value) return@awaitEachGesture
            currentActive.value(true)
            try {
                val r = currentRange.value
                val span = r.endInclusive - r.start
                val trackW = (size.width - 2f * insetPx).coerceAtLeast(1f)
                // Nilai di titik x (menempel ke langkah terdekat kalau slider bertahap).
                fun valueAt(x: Float): Float {
                    var f = ((x - insetPx) / trackW).coerceIn(0f, 1f)
                    val st = currentSteps.value
                    if (st > 0) f = (f * (st + 1)).roundToInt() / (st + 1f)
                    return r.start + f * span
                }
                var last = Float.NaN
                fun emit(x: Float) {
                    val v = valueAt(x)
                    if (v != last) {
                        last = v
                        currentValueChange.value(v)
                    }
                }
                var armed = false
                // Menyentuh untuk menghentikan scroll yang masih meluncur sudah dikonsumsi induk: bukan ketukan.
                var tapOk = !down.isConsumed
                var total = Offset.Zero
                var aborted = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null) { // sentuhan dibatalkan di tengah geseran: tetap simpan nilai terakhir
                        if (armed) currentFinished.value?.invoke()
                        break
                    }
                    if (change.changedToUpIgnoreConsumed()) {
                        if (armed) {
                            emit(change.position.x)
                            currentFinished.value?.invoke()
                        } else if (tapOk && !aborted && !change.isConsumed &&
                            (change.position - down.position).getDistance() <= slop &&
                            change.uptimeMillis - down.uptimeMillis <= tapTimeout
                        ) {
                            emit(down.position.x)
                            currentFinished.value?.invoke()
                        }
                        break
                    }
                    total += change.positionChange()
                    // Jari kedua, atau induk (scroll) sudah mengambil gestur: bukan ketukan dan tidak boleh menggeser.
                    if (!armed && (event.changes.size > 1 || change.isConsumed)) {
                        aborted = true
                        tapOk = false
                    }
                    if (total.getDistance() > slop) tapOk = false
                    if (aborted) continue
                    if (!armed) {
                        val ax = abs(total.x)
                        val ay = abs(total.y)
                        // Gerakan menegak lebih dulu = scroll: gestur ini tidak boleh menggeser slider.
                        if (ay > slop && ay >= ax) aborted = true
                        // Gerakan mendatar yang jelas, dari bagian mana pun: loncat ke jari lalu mengikutinya.
                        else if (ax > slop && ax > ay * 1.5f) {
                            armed = true
                            emit(change.position.x)
                        }
                    } else {
                        emit(change.position.x)
                    }
                }
            } finally {
                currentActive.value(false)
            }
        }
    }
}

/**
 * Slider yang tidak berubah kalau tersentuh sambil scroll atau diketuk tidak sengaja.
 *
 * Ketuk: ketukan di bagian mana pun pada slider langsung melompat ke titik itu, tapi hanya kalau benar-benar
 * ketukan: satu jari, jari tidak bergeser lebih dari ambang sentuh, dilepas sebelum batas tekan lama, dan
 * sentuhannya tidak diambil scroll induk (menyentuh untuk menghentikan scroll yang masih meluncur tidak dihitung).
 *
 * Geser: sentuh di bagian mana pun lalu geser mendatar dengan jelas (melewati ambang sentuh dan lebih mendatar
 * daripada menegak): slider langsung loncat ke jari dan mengikutinya sampai dilepas. Nilai selalu dihitung dari
 * posisi jari oleh gestur ini sendiri (callback slider Material tidak dipakai), jadi guard berlaku untuk semuanya.
 *
 * Gerakan menegak lebih dulu (scroll), sentuhan dua jari, tekan lama, dan sentuhan yang sudah diambil scroll
 * tidak pernah mengubah nilai.
 *
 * [thumbWidth] = lebar gagang yang dipakai slider (bawaan Material 20dp; gagang kustom: isi sesuai ukurannya,
 * tanpa gagang: 0.dp), dipakai untuk mencocokkan posisi jari dengan jalur slider.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuardedSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    thumb: (@Composable (SliderState) -> Unit)? = null,
    track: (@Composable (SliderState) -> Unit)? = null,
    interactionSource: androidx.compose.foundation.interaction.MutableInteractionSource? = null,
    thumbWidth: Dp = 20.dp,
) {
    val source = interactionSource ?: remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val gate = Modifier.sliderGuard(
        valueRange = valueRange,
        steps = steps,
        enabled = enabled,
        inset = thumbWidth / 2,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
    )
    // Semua perubahan nilai (ketuk dan geser) datang dari gestur di atas, bukan dari slider Material,
    // jadi nilainya selalu mengikuti jari dan guard berlaku untuk semuanya.
    val change: (Float) -> Unit = {}
    val finished: () -> Unit = {}
    if (thumb != null && track != null) {
        Slider(
            value = value,
            onValueChange = change,
            modifier = modifier.then(gate),
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = finished,
            interactionSource = source,
            thumb = thumb,
            track = track,
        )
    } else {
        Slider(
            value = value,
            onValueChange = change,
            modifier = modifier.then(gate),
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = finished,
            interactionSource = source,
        )
    }
}
