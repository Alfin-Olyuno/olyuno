package app.tunes.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import app.tunes.player.CustomEqPreset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tunes.MainViewModel
import app.tunes.player.EqPreset
import app.tunes.player.EqState
import app.tunes.player.PlayerState
import kotlin.math.roundToInt
import app.tunes.i18n.t

private fun freqLabel(hz: Int): String =
    if (hz < 1000) "$hz Hz"
    else {
        val k = hz / 1000f
        if (k % 1f == 0f) "${k.toInt()} kHz" else "${(k * 10).roundToInt() / 10f} kHz"
    }

private fun dbLabel(milliBel: Int): String {
    val db = milliBel / 100f
    val v = (db * 10).roundToInt() / 10f
    // Bilangan bulat tanpa ".0" ("+6 dB", "0 dB"); pecahan (dari preset) tetap satu desimal.
    val text = if (v % 1f == 0f) v.toInt().toString() else v.toString()
    return if (v > 0f) "+$text dB" else "$text dB"
}

/** Langkah penggeser Ekualiser: 1 dB (100 mB), dihitung dari 0 dB, supaya 0 dB dan nilai bulat mudah didapat. */
private const val EQ_STEP_MB = 100

private fun snapEqLevel(raw: Float, min: Int, max: Int): Int =
    ((raw / EQ_STEP_MB).roundToInt() * EQ_STEP_MB).coerceIn(min, max)

/** Halaman Ekualiser: satu penggeser per frekuensi untuk menyesuaikan suara. */
@Composable
fun EqualizerPage(
    vm: MainViewModel,
    state: EqState,
    player: PlayerState,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
) {
    var showSave by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<CustomEqPreset?>(null) }
    SubPage(title = t("Ekualiser"), vm = vm, player = player, onBack = onBack, onOpenPlayer = onOpenPlayer) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .padding(top = LocalTopInset.current, bottom = LocalBottomInset.current),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(t("Aktifkan ekualiser"), style = MaterialTheme.typography.titleMedium)
                SmoothSwitch(checked = state.enabled, onCheckedChange = vm::setEqEnabled)
            }
            if (!state.attached) {
                Text(
                    t("Putar lagu dulu untuk mendengar efeknya."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            // Preset: satu ketukan mengatur semua band; menggeser band manual melepas pilihan preset.
            Text(
                t("Preset"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
            )
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val solid = solidColors()
                EqPreset.values().forEach { p ->
                    val pressSrc1 = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    FilterChip(
                        modifier = Modifier.pressScale(pressSrc1, 0.95f),
                        interactionSource = pressSrc1,
                        selected = state.preset == p.id,
                        onClick = { vm.applyEqPreset(p) },
                        enabled = state.enabled,
                        label = {
                            Text(
                                t(p.label),
                                fontWeight = if (state.preset == p.id) androidx.compose.ui.text.font.FontWeight.Bold else null,
                            )
                        },
                        shape = androidx.compose.foundation.shape.CircleShape,
                        border = null,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f),
                            selectedContainerColor = solid.container,
                            selectedLabelColor = solid.content,
                            selectedTrailingIconColor = solid.content,
                        ),
                    )
                }
                state.customPresets.forEach { cp ->
                    val selected = state.preset == cp.id
                    val pressSrc2 = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    FilterChip(
                        modifier = Modifier.pressScale(pressSrc2, 0.95f),
                        interactionSource = pressSrc2,
                        selected = selected,
                        onClick = { vm.applyCustomEqPreset(cp.id) },
                        enabled = state.enabled,
                        label = {
                            Text(cp.name, fontWeight = if (selected) FontWeight.Bold else null, maxLines = 1)
                        },
                        trailingIcon = {
                            Icon(
                                IosIcons.Close,
                                contentDescription = t("Hapus"),
                                modifier = Modifier.size(18.dp).softClickable(pressedScale = 0.9f, enabled = state.enabled) { deleting = cp },
                            )
                        },
                        shape = androidx.compose.foundation.shape.CircleShape,
                        border = null,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f),
                            selectedContainerColor = solid.container,
                            selectedLabelColor = solid.content,
                            selectedTrailingIconColor = solid.content,
                        ),
                    )
                }
            }
            state.levels.forEachIndexed { i, level ->
                val hz = state.freqsHz.getOrNull(i) ?: 0
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        freqLabel(hz),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.width(64.dp),
                    )
                    // Per 1 dB (bukan per 0,01 dB): jari tidak perlu presisi, 0 dB mudah didapat. Langkah dipakai
                    // hanya kalau rentang perangkat kelipatan 1 dB (umumnya -15..+15 dB); selain itu dibulatkan manual.
                    val gridOk = state.minLevel % EQ_STEP_MB == 0 && state.maxLevel % EQ_STEP_MB == 0
                    CleanSlider(
                        value = level.toFloat(),
                        onValueChange = { vm.setEqBand(i, snapEqLevel(it, state.minLevel, state.maxLevel)) },
                        valueRange = state.minLevel.toFloat()..state.maxLevel.toFloat(),
                        steps = if (gridOk) (state.maxLevel - state.minLevel) / EQ_STEP_MB - 1 else 0,
                        stepDots = false,
                        center = 0f,
                        valueLabel = { dbLabel(it.roundToInt()) },
                        enabled = state.enabled,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        dbLabel(level),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(64.dp),
                    )
                }
            }
            if (state.bassSupported) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        t("Penguat bass"),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.width(96.dp),
                    )
                    CleanSlider(
                        value = state.bass.toFloat(),
                        onValueChange = { vm.setEqBass(it.roundToInt()) },
                        valueRange = 0f..1000f,
                        valueLabel = { "${it.roundToInt() / 10}%" },
                        enabled = state.enabled,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${state.bass / 10}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(48.dp),
                    )
                }
            }
            // Atur ulang di kiri, tombol "Simpan sebagai preset" mengisi sisa lebar. Warna dari solidColors():
            // hitam di tampilan terang, putih di gelap, aksen di Kustom, jadi tidak menyatu dengan latar.
            val solidBtn = solidColors()
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SoftTextButton(onClick = vm::resetEq, enabled = state.enabled) {
                    Text(t("Atur ulang"))
                }
                SoftButton(
                    onClick = { showSave = true },
                    enabled = state.enabled,
                    shape = RoundedCornerShape(50),
                    containerColor = if (state.enabled) solidBtn.container else solidBtn.container.copy(alpha = 0.18f),
                    contentColor = if (state.enabled) solidBtn.content else solidBtn.content.copy(alpha = 0.5f),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Text(t("Simpan sebagai preset"), fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }

    if (showSave) {
        SavePresetDialog(
            existing = state.customPresets.map { it.name },
            onSave = { name ->
                vm.saveEqPreset(name)
                showSave = false
            },
            onDismiss = { showSave = false },
        )
    }
    deleting?.let { cp ->
        ConfirmDeleteDialog(
            title = t("Hapus preset?"),
            message = t("Preset \"%s\" akan dihapus.", cp.name),
            onConfirm = {
                vm.deleteCustomEqPreset(cp.id)
                deleting = null
            },
            onDismiss = { deleting = null },
            confirmText = t("Hapus"),
        )
    }
}

/** Modal khas Olyuno untuk menamai preset ekualiser baru (satu kolom "Nama preset", maks. 24 karakter). */
@Composable
private fun SavePresetDialog(existing: List<String>, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    val clean = name.trim()
    val replacing = existing.any { it.equals(clean, ignoreCase = true) }
    IosDialog(
        onDismiss = onDismiss,
        title = t("Simpan preset"),
        message = if (replacing && clean.isNotEmpty()) t("Preset dengan nama ini akan ditimpa.") else null,
        actions = listOf(
            IosAction(t("Batal"), onDismiss, tone = IosTone.Plain),
            IosAction(t("Simpan"), { onSave(clean) }, bold = true, enabled = clean.isNotEmpty()),
        ),
    ) {
        Column(Modifier.padding(start = 22.dp, end = 22.dp, bottom = 16.dp)) {
            IosTextField(value = name, onValueChange = { name = it.take(24) }, placeholder = t("Nama preset"))
        }
    }
}
