package app.tunes.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tunes.MainViewModel
import app.tunes.data.UiPreset
import app.tunes.data.activeUiPreset
import app.tunes.i18n.t
import app.tunes.player.PlayerState

/** Warna mini untuk pratinjau kartu; hanya gambaran kasar, bukan warna final aplikasi. */
private class PreviewColors(val bg: Color, val card: Color, val nav: Color, val accent: Color, val ink: Color)

private fun previewOf(p: UiPreset): PreviewColors = when (p) {
    UiPreset.Default -> PreviewColors(Color(0xFFF2F2F7), Color(0xFFFFFFFF), Color(0xFFE4E4EA), Color(0xFF000000), Color(0xFF000000))
    UiPreset.IosGlass -> PreviewColors(Color(0xFFF2F2F7), Color(0xFFFFFFFF), Color(0xFFE4E4EA), Color(0xFF000000), Color(0xFF000000))
    UiPreset.ClassicSolid -> PreviewColors(Color(0xFFF2F2F2), Color(0xFFFFFFFF), Color(0xFFFFFFFF), Color(0xFF000000), Color(0xFF000000))
    UiPreset.AmoledSaver -> PreviewColors(Color(0xFF000000), Color(0xFF151515), Color(0xFF0C0C0C), Color(0xFFFFFFFF), Color(0xFFFFFFFF))
    UiPreset.MaterialYou -> PreviewColors(Color(0xFFFEF7FF), Color(0xFFF3EDF7), Color(0xFFF3EDF7), Color(0xFF6750A4), Color(0xFF1D1B20))
    UiPreset.MinimalWhite -> PreviewColors(Color(0xFFFFFFFF), Color(0xFFF1F1F1), Color(0xFFF1F1F1), Color(0xFF000000), Color(0xFF000000))
    UiPreset.Neon -> PreviewColors(Color(0xFF0B0618), Color(0xFF28164E), Color(0xFF1E1040), Color(0xFFFF3DF0), Color(0xFFF5EEFF))
}

/**
 * Halaman Gaya UI (dibuka dari Tampilan): kartu pratinjau per gaya. Memilih satu kartu langsung menerapkan
 * kaca, font, kilau, dan aksen; warna ikut berubah hanya untuk gaya yang punya warna sendiri (AMOLED Hemat,
 * Material You, Minimal Putih, Neon). Gaya tetap dikenali di Warna tampilan apa pun; kalau kaca, font, kilau,
 * atau aksen diubah satu per satu setelahnya, gaya aktif tampil sebagai "Kustom".
 */
@Composable
fun StylePage(
    vm: MainViewModel,
    player: PlayerState,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
) {
    val style by vm.uiStyle.collectAsStateWithLifecycle()
    val font by vm.appFont.collectAsStateWithLifecycle()
    val accent by vm.uiAccent.collectAsStateWithLifecycle()
    val shimmer by vm.shimmerLevel.collectAsStateWithLifecycle()
    val saver by vm.batterySaver.collectAsStateWithLifecycle()
    val active = activeUiPreset(style, font, accent, shimmer)

    SubPage(title = t("Gaya UI"), vm = vm, player = player, onBack = onBack, onOpenPlayer = onOpenPlayer) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = LocalTopInset.current, bottom = 16.dp + LocalBottomInset.current),
        ) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text(
                    t("Pilih satu gaya, tampilan aplikasi langsung berubah."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    t("Gaya saat ini") + ": " + (active?.let { t(it.label) } ?: t("Kustom")),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(8.dp))

            Column(
                Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                UiPreset.entries.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { p ->
                            PresetCard(
                                preset = p,
                                selected = p == active,
                                dimmed = saver,
                                modifier = Modifier.weight(1f),
                            ) {
                                if (saver) TopMessages.show(t("Matikan Penghemat baterai."))
                                else vm.applyUiPreset(p)
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            if (saver) {
                Text(
                    t("Penghemat baterai sedang menyala, jadi gaya dikunci."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun PresetCard(
    preset: UiPreset,
    selected: Boolean,
    dimmed: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val ink = MaterialTheme.colorScheme.onSurface
    Column(
        modifier
            .alpha(if (dimmed) 0.5f else 1f)
            .softClickable(pressedScale = 0.97f, shape = shape, onClick = onClick)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(
                if (selected) BorderStroke(2.5.dp, ink) else BorderStroke(1.dp, androidx.compose.ui.graphics.Color.Transparent),
                shape,
            )
            .padding(10.dp),
    ) {
        PresetThumb(previewOf(preset))
        Spacer(Modifier.height(10.dp))
        Text(t(preset.label), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(2.dp))
        Text(
            t(preset.description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Layar mini: dua baris lagu, lalu pemutar mini dan bilah navigasi di bagian bawah. */
@Composable
private fun PresetThumb(c: PreviewColors) {
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1.35f)
            .clip(RoundedCornerShape(12.dp))
            .background(c.bg)
            .padding(8.dp),
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(2) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.card)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(9.dp).clip(RoundedCornerShape(3.dp)).background(c.accent.copy(alpha = 0.55f)))
                    Spacer(Modifier.width(5.dp))
                    Box(Modifier.width(34.dp).height(4.dp).clip(CircleShape).background(c.ink.copy(alpha = 0.35f)))
                }
            }
            Spacer(Modifier.weight(1f))
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(c.nav)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(Modifier.width(26.dp).height(4.dp).clip(CircleShape).background(c.ink.copy(alpha = 0.35f)))
                Box(Modifier.size(9.dp).clip(CircleShape).background(c.accent))
            }
        }
    }
}
