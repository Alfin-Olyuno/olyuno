// #Komponen UI
package app.tunes.ui

import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Status toggle yang langsung bergerak saat disentuh */
@Stable
class SmoothToggle internal constructor(
    initial: Boolean,
    private val scope: CoroutineScope,
    private val truth: State<Boolean>,
    private val onChange: State<(Boolean) -> Unit>,
) {
    /** Posisi yang ditampilkan */
    var shown by mutableStateOf(initial)
        private set

    private var job: Job? = null
    private var pending: Boolean? = null

    fun set(v: Boolean) {
        if (v == shown) return
        shown = v
        pending = v
        job?.cancel()
        job = scope.launch {
            delay(DEFER_MS)
            deliver()
            delay(SETTLE_MS)
            shown = truth.value
        }
    }

    fun flip() = set(!shown)

    /** Nilai sebenarnya berubah dari luar: ikuti, kecuali sedang menunggu */
    internal fun follow(v: Boolean) {
        if (job?.isActive != true) shown = v
    }

    /** Kirim perubahan yang tertunda */
    internal fun deliver() {
        val p = pending ?: return
        pending = null
        if (p != truth.value) onChange.value(p)
    }

    private companion object {
        const val DEFER_MS = 140L
        const val SETTLE_MS = 260L
    }
}

@Composable
fun rememberSmoothToggle(checked: Boolean, onChange: (Boolean) -> Unit): SmoothToggle {
    val truth = rememberUpdatedState(checked)
    val change = rememberUpdatedState(onChange)
    val scope = rememberCoroutineScope()
    val toggle = remember { SmoothToggle(checked, scope, truth, change) }
    LaunchedEffect(checked) { toggle.follow(checked) }
    DisposableEffect(toggle) { onDispose { toggle.deliver() } }
    return toggle
}

/** Toggle Olyuno: trek 52x32dp, jempol 28dp */
@Composable
fun IosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onColor: Color = MaterialTheme.colorScheme.primary,
    @Suppress("UNUSED_PARAMETER") offColor: Color = Color.Unspecified,
) {
    val smooth = LocalSmoothAnim.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()

    val trackOff = if (isDark) Color(0xFF333333) else Color(0xFFD9D9D9)
    val thumbOn = if (onColor.luminance() > 0.35f) Color(0xFF141414) else app.tunes.ui.theme.OlyunoSoftInk
    val thumbOff = if (isDark) Color(0xFF9C9C9C) else Color.White

    val track by animateColorAsState(
        if (checked) onColor else trackOff,
        animationSpec = if (smooth) tween(220) else snap(),
        label = "iosSwitchTrack",
    )
    val thumbColor by animateColorAsState(
        if (checked) thumbOn else thumbOff,
        animationSpec = if (smooth) tween(220) else snap(),
        label = "iosSwitchThumbColor",
    )
    val thumbW by animateDpAsState(
        if (pressed) 34.dp else 28.dp,
        animationSpec = if (smooth) spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium) else snap(),
        label = "iosSwitchThumbW",
    )
    val base by animateDpAsState(
        if (checked) 22.dp else 2.dp,
        animationSpec = if (smooth) spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow) else snap(),
        label = "iosSwitchThumbX",
    )
    // Saat menyala, jempol yang melebar tumbuh ke kiri supaya tepi kanannya tetap menempel di trek
    val x = if (checked) base - (thumbW - 28.dp) else base
    Box(
        modifier
            .size(width = 52.dp, height = 32.dp)
            .clip(CircleShape)
            .background(track)
            .toggleable(
                value = checked,
                role = Role.Switch,
                indication = null,
                interactionSource = source,
                onValueChange = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    onCheckedChange(it)
                },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = x)
                .size(width = thumbW, height = 28.dp)
                .shadow(1.5.dp, CircleShape)
                .background(thumbColor, CircleShape),
        )
    }
}

@Composable
fun SmoothSwitch(
    toggle: SmoothToggle,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") colors: SwitchColors = SwitchDefaults.colors(),
) {
    IosSwitch(checked = toggle.shown, onCheckedChange = toggle::set, modifier = modifier)
}

@Composable
fun SmoothSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    colors: SwitchColors = SwitchDefaults.colors(),
) = SmoothSwitch(rememberSmoothToggle(checked, onCheckedChange), modifier, colors)

/** Baris menu dengan toggle: ketuk baris atau toggle, keduanya lewat jalur halus yang sama */
@Composable
internal fun SwitchMenuRow(
    leading: @Composable () -> Unit,
    label: String,
    checked: Boolean? = null,
    onChange: ((Boolean) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    description: String? = null,
    dimmed: Boolean = false,
    trailing: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    if (checked != null && onChange != null) {
        val toggle = rememberSmoothToggle(checked, onChange)
        MenuRow(
            leading = leading,
            label = label,
            onClick = toggle::flip,
            dimmed = dimmed,
            description = description,
        ) {
            Spacer(Modifier.width(12.dp))
            SmoothSwitch(toggle)
        }
    } else {
        MenuRow(
            leading = leading,
            label = label,
            onClick = onClick,
            dimmed = dimmed,
            description = description,
            trailing = trailing,
        )
    }
}
