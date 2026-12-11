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
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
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

/**
 * Status toggle yang langsung bergerak saat disentuh. Pekerjaan berat (simpan pengaturan, recompose halaman,
 * pasang/lepas island, dll.) ditunda sebentar sampai animasi geser berjalan, supaya animasi tidak patah.
 * Setelah itu tampilan disamakan lagi dengan nilai sebenarnya, jadi toggle yang ditolak (mis. izin belum
 * diberikan) kembali ke posisi semula dan tidak pernah "nyangkut" di posisi salah.
 */
@Stable
class SmoothToggle internal constructor(
    initial: Boolean,
    private val scope: CoroutineScope,
    private val truth: State<Boolean>,
    private val onChange: State<(Boolean) -> Unit>,
) {
    /** Posisi yang ditampilkan (bisa mendahului nilai sebenarnya selama beberapa milidetik). */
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

    /** Nilai sebenarnya berubah dari luar (mis. diubah halaman lain): ikuti, kecuali sedang menunggu. */
    internal fun follow(v: Boolean) {
        if (job?.isActive != true) shown = v
    }

    /** Kirim perubahan yang tertunda (juga dipanggil saat halaman ditutup supaya tidak ada yang hilang). */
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

/**
 * Toggle gaya iOS: trek 51x31dp, jempol putih bulat 27dp berbayangan, tanpa garis tepi. Menyala = warna aksen
 * tema; mati = warna teks sekitar yang sangat tipis (jadi terbaca di sheet gelap maupun putih).
 * Parameter warna lama (SwitchColors) tidak dipakai lagi; semua toggle seragam.
 */
@Composable
fun IosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onColor: Color = MaterialTheme.colorScheme.primary,
    offColor: Color = LocalContentColor.current.copy(alpha = 0.16f),
) {
    val smooth = LocalSmoothAnim.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    // Tampilan gelap, toggle mati: jalur hitam bergaris, jempol putih lembut (bukan putih murni).
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val offDark = !checked && isDark
    // Kebalikannya (tampilan terang atau selain gelap): jalur putih bergaris, jempol hitam lembut.
    val offLight = !checked && !isDark
    val track by animateColorAsState(
        if (checked) onColor else if (offDark) Color.Black else if (offLight) Color.White else offColor,
        animationSpec = if (smooth) tween(200) else snap(),
        label = "iosSwitchTrack",
    )
    val x by animateDpAsState(
        if (checked) 22.dp else 2.dp,
        animationSpec = if (smooth) tween(200) else snap(),
        label = "iosSwitchThumb",
    )
    // Jalur terang (mis. putih di tampilan Hitam) → jempol gelap supaya tetap terlihat; selain itu jempol putih.
    val thumbColor by animateColorAsState(
        if (offDark) Color(0xFFD6D6D6) else if (offLight) Color(0xFF2B2B2B) else if (track.luminance() > 0.35f) Color(0xFF141414) else app.tunes.ui.theme.OlyunoSoftInk,
        animationSpec = if (smooth) tween(200) else snap(),
        label = "iosSwitchThumbColor",
    )
    Box(
        modifier
            .size(width = 51.dp, height = 31.dp)
            .clip(CircleShape)
            .background(track)
            .border(2.dp, if (offDark) Color(0xFF6E6E6E) else if (offLight) Color(0xFF8E8E8E) else Color.Transparent, CircleShape)
            .toggleable(
                value = checked,
                role = Role.Switch,
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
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
                .size(27.dp)
                .shadow(2.dp, CircleShape)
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

/**
 * Baris menu dengan toggle (checked + onChange): ketuk baris atau toggle, keduanya lewat jalur halus yang sama.
 * Tanpa checked/onChange, baris berperilaku seperti MenuRow biasa dengan [onClick] dan [trailing].
 */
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
