// #Pengaturan
package app.tunes.ui

import kotlin.math.roundToInt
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tunes.MainViewModel
import app.tunes.data.AppFont
import app.tunes.data.ShimmerLevel
import app.tunes.player.PlayerState
import app.tunes.i18n.t

/** Halaman Tema (dibuka dari Tampilan): dua kartu besar putih */
@Composable
fun ThemePage(
    vm: MainViewModel,
    player: PlayerState,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
) {
    val font by vm.appFont.collectAsStateWithLifecycle()
    val weight by vm.fontWeight.collectAsStateWithLifecycle()

    SubPage(title = t("Tema"), vm = vm, player = player, onBack = onBack, onOpenPlayer = onOpenPlayer) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = LocalTopInset.current, bottom = 16.dp + LocalBottomInset.current),
        ) {
            // #Font
            ThemeCard {
                CardTitle(t("Font"))
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppFont.entries.forEach { option ->
                        FontChip(t(option.label), selected = option == font) { vm.setAppFont(option) }
                    }
                }
                Spacer(Modifier.height(24.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        t("Ketebalan"),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        when {
                            weight < 4 -> t("Tipis")
                            weight > 4 -> t("Tebal")
                            else -> t("Default")
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // 9 posisi (0..8); tengah = Default
                CleanSlider(
                    value = weight.toFloat(),
                    onValueChange = { vm.setFontWeight(it.roundToInt()) },
                    valueRange = 0f..8f,
                    steps = 7,
                    valueLabel = {
                        when {
                            it < 3.5f -> t("Tipis")
                            it > 4.5f -> t("Tebal")
                            else -> t("Default")
                        }
                    },
                )
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        t("Tipis"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        t("Tebal"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(20.dp))
                SoftButton(
                    onClick = vm::resetFont,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.primary,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text(t("Atur ulang font"), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

/** Kartu putih besar pembungkus satu bagian */
@Composable
private fun ThemeCard(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(20.dp),
    ) { content() }
}

@Composable
private fun CardTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

/** Pilihan font berbentuk pil */
@Composable
private fun FontChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val solid = solidColors()
    Box(
        Modifier
            .softClickable(pressedScale = 0.96f, shape = CircleShape, onClick = onClick)
            .clip(CircleShape)
            .background(if (selected) solid.container else (pureColor() ?: MaterialTheme.colorScheme.surfaceContainerHighest))
            .let { if (selected) it else it.pureEdge(CircleShape) }
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) solid.content else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.Bold else null,
        )
    }
}
