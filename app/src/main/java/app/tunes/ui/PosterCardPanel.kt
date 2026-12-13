// #Poster
package app.tunes.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tunes.i18n.t
import kotlin.math.roundToInt

private val CARD_SWATCHES = listOf(0xFF4A5C33, 0xFF35476A, 0xFF6B3A52, 0xFF2F5A5A, 0xFF222222, 0xFFF2F2F2).map { Color(it) }

@Composable
private fun PanelLabel(text: String) {
    Text(
        text.uppercase(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
    )
}

@Composable
private fun PosterSliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, center: Float? = null, onChange: (Float) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            // background berbentuk, bukan clip: gelembung angka slider menjorok ke atas baris
            .background(solidFill(), RoundedCornerShape(16.dp))
            .padding(start = 14.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(104.dp))
        // CleanSlider; center != null = isian mulai dari titik tengah
        CleanSlider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range, center = center, valueLabel = { "${it.roundToInt()}" }, modifier = Modifier.weight(1f))
        Text(
            "${value.roundToInt()}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.width(34.dp),
        )
    }
}

@Composable
private fun PosterSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(solidFill())
            .padding(start = 14.dp, end = 12.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        SmoothSwitch(checked = checked, onCheckedChange = onChange)
    }
}

/** Tab Kartu: pilih kartu, mode geser, gaya, warna, ukuran/rotasi/miring/sudut, toggle tampilan, aksi */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PosterTabCard(state: PosterState) {
    val c = state.sel ?: return
    val minMsg = t("Minimal 1 kartu.")
    val appliedMsg = t("Gaya diterapkan.")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
        state.cards.forEach { x ->
            val on = x === c
            Artwork(
                x.song.thumbnail,
                Modifier
                    .size(44.dp)
                    .border(2.dp, if (on) MaterialTheme.colorScheme.onSurface else Color.Transparent, RoundedCornerShape(12.dp))
                    .softClickable(pressedScale = 0.95f, shape = RoundedCornerShape(12.dp)) { state.sel = x },
                RoundedCornerShape(12.dp),
            )
        }
    }
    PanelLabel(t("Mode geser"))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PosterChip(t("Pindah"), !state.tilt) { state.tilt = false }
        PosterChip(t("Miring 3D"), state.tilt) { state.tilt = true }
    }
    PanelLabel(t("Gaya"))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PosterChip(t("Kaca"), c.style == CardStyle.Glass) { c.style = CardStyle.Glass }
        PosterChip(t("Solid"), c.style == CardStyle.Solid) { c.style = CardStyle.Solid }
    }
    if (c.style == CardStyle.Glass) {
        PosterSliderRow(t("Kepekatan"), c.opacity.toFloat(), 25f..100f) { c.opacity = it.roundToInt() }
    }
    PanelLabel(t("Warna"))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PosterChip(t("Dari cover"), c.color == null) { c.color = null }
        CARD_SWATCHES.forEach { sw ->
            Spacer(
                Modifier
                    .size(30.dp)
                    .softClickable(pressedScale = 0.92f, shape = CircleShape) { c.color = sw }
                    .clip(CircleShape)
                    .background(sw)
                    .border(2.dp, if (c.color == sw) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant, CircleShape),
            )
        }
    }
    PanelLabel(t("Posisi dan bentuk"))
    PosterSliderRow(t("Ukuran"), c.w, c.w0..maxOf(CARD_W_MAX, c.w0)) { c.resizeKeepCenter(it, state.format.ratio) }
    PosterSliderRow(t("Rotasi"), c.rz, -180f..180f, center = 0f) { c.rz = it.roundToInt().toFloat() }
    PosterSliderRow(t("Miring kiri-kanan"), c.ry, -45f..45f, center = 0f) { c.ry = it.roundToInt().toFloat() }
    PosterSliderRow(t("Miring atas-bawah"), c.rx, -45f..45f, center = 0f) { c.rx = it.roundToInt().toFloat() }
    PosterSliderRow(t("Bayangan"), c.shadowAmt.toFloat(), 0f..100f) { c.shadowAmt = it.roundToInt() }
    PosterSliderRow(t("Sudut"), c.corner.toFloat(), 4f..36f) { c.corner = it.roundToInt() }
    PanelLabel(t("Tampilkan"))
    PosterSwitchRow(t("Progress dan waktu"), c.showProgress) { c.showProgress = it }
    PosterSwitchRow(t("Tombol kontrol"), c.showControls) { c.showControls = it }
    PosterSwitchRow(t("Ikon hati"), c.showHeart) { c.showHeart = it }
    PosterSwitchRow(t("Kilau dan titik terang"), c.shine) { c.shine = it }
    PosterSwitchRow(t("Cahaya menyapu"), c.light) { c.light = it }
    PosterSwitchRow(t("Kartu naik turun"), c.bob) { c.bob = it }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PosterChip(t("Reset miring"), false) { c.rx = 0f; c.ry = 0f; c.rz = 0f }
        PosterChip(t("Gaya ke semua"), false) {
            state.cards.forEach { x ->
                x.style = c.style; x.opacity = c.opacity; x.color = c.color; x.corner = c.corner
                x.showProgress = c.showProgress; x.showControls = c.showControls; x.showHeart = c.showHeart; x.bob = c.bob; x.shine = c.shine; x.light = c.light
                x.shadowAmt = c.shadowAmt
            }
            SystemToast.show(appliedMsg)
        }
    }
    Spacer(Modifier.height(8.dp))
    PosterChip(t("Hapus kartu"), false) {
        if (state.cards.size < 2) {
            TopMessages.show(minMsg)
        } else {
            state.cards.remove(c)
            state.picked.removeAll { it.videoId == c.song.videoId }
            state.sel = state.cards.firstOrNull()
        }
    }
}
