// #Komponen UI
package app.tunes.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tunes.i18n.t
import kotlinx.coroutines.launch

/* Sheet pilihan gaya "action sheet" */

/** Satu pilihan di [ChoiceActionSheet] */
class ChoiceOption<T>(val value: T, val label: String, val subtitle: String? = null)

private val ActionCardShape = RoundedCornerShape(28.dp)

/** Sheet pilihan satu dari beberapa */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> ChoiceActionSheetBody(
    title: String,
    options: List<ChoiceOption<T>>,
    selected: T?,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit,
    message: String? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    showFooter: Boolean = footer != null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val cancel: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) onDismiss()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        scrimColor = ModalScrim,
        // Latar sheet transparan: yang terlihat hanya dua kartu melayang di dalamnya
        shape = RoundedCornerShape(0.dp),
        containerColor = Color.Transparent,
        contentColor = sheetContentColor(),
        tonalElevation = 0.dp,
        dragHandle = null,
    ) {
        SheetThemed {
            val card = sheetContainerColor()
            val sheetScroll = rememberScrollState()
            val tapGuard = remember { TapGuard() }
            CompositionLocalProvider(LocalTapGuard provides tapGuard) {
            Column(
                Modifier
                    .fillMaxWidth()
                    // Landscape: layar pendek, isi sheet harus bisa digulir
                    .sheetDragGuard()
                    .verticalScroll(sheetScroll)
                    .tapGuard(sheetScroll, tapGuard)
                    .navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp)
                    .smoothContentSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.fillMaxWidth().clip(ActionCardShape).background(card).pureEdge(ActionCardShape)) {
                    Column(
                        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = sheetInk.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center,
                        )
                        if (message != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                message,
                                style = MaterialTheme.typography.bodySmall,
                                color = sheetInk.copy(alpha = 0.7f),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    options.forEach { option ->
                        ActionDivider()
                        ChoiceRow(option.label, option.subtitle, option.value == selected) { onPick(option.value) }
                    }
                    if (footer != null && showFooter) {
                        ActionDivider()
                        footer()
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .softClickable(pressedScale = 0.98f, shape = ActionCardShape, onClick = cancel)
                        .clip(ActionCardShape)
                        .background(card)
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        t("Batal"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = sheetInk,
                    )
                }
            }
            }
        }
    }
}

/** Garis pemisah tipis antarbaris di dalam kartu */
@Composable
private fun ActionDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(sheetInk.copy(alpha = 0.08f)))
}

@Composable
private fun ChoiceRow(label: String, subtitle: String?, selected: Boolean, onClick: () -> Unit) {
    // Pilihan aktif netral, bukan warna aksen
    val tint by animateColorAsState(
        if (selected) sheetInk.copy(alpha = 0.12f) else Color.Transparent,
        animationSpec = if (LocalSmoothAnim.current) tween(180) else snap(),
        label = "choiceRow",
    )
    Box(Modifier.fillMaxWidth().softClickable(pressedScale = 0.98f, onClick = onClick).background(tint)) {
        // Tepi kiri-kanan 56dp: teks tetap di tengah dan tidak menabrak lencana centang di kanan
        Column(
            Modifier.align(Alignment.Center).padding(horizontal = 56.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = sheetInk,
                textAlign = TextAlign.Center,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = sheetInk.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (selected) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 18.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(sheetInk.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    IosIcons.Check,
                    contentDescription = null,
                    tint = sheetInk,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/** Baris tambahan di dasar kartu [ChoiceActionSheet] */
@Composable
fun ActionSheetFooterRow(
    label: String,
    onClick: () -> Unit,
    emphasized: Boolean = false,
    chevron: Boolean = false,
) {
    Box(Modifier.fillMaxWidth().softClickable(onClick = onClick)) {
        Text(
            label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Medium,
            color = if (emphasized) MaterialTheme.colorScheme.error else sheetInk,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 56.dp, vertical = 16.dp),
        )
        if (chevron) {
            Icon(
                IosIcons.ChevronRight,
                contentDescription = null,
                tint = sheetInk.copy(alpha = 0.6f),
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp).size(24.dp),
            )
        }
    }
}

/** Sheet pilihan khas Olyuno */
@Composable
fun <T> ChoiceActionSheet(
    title: String,
    options: List<ChoiceOption<T>>,
    selected: T?,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit,
    message: String? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    showFooter: Boolean = footer != null,
) {
    app.tunes.ui.theme.AppSchemeScope { ChoiceActionSheetBody(title, options, selected, onPick, onDismiss, message, footer, showFooter) }
}
