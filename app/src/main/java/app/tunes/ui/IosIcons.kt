package app.tunes.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp

/** Ikon bergaya iOS (garis bulat, chevron, ellipsis). Warna ditentukan oleh `tint` di Icon. */
internal object IosIcons {
    private fun stroke(name: String, data: String, w: Float, alpha: Float = 1f): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes(data),
                stroke = SolidColor(Color.Black),
                strokeAlpha = alpha,
                strokeLineWidth = w,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()

    private fun fill(name: String, data: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            addPath(pathData = addPathNodes(data), fill = SolidColor(Color.Black))
        }.build()

    val ChevronLeft: ImageVector by lazy { stroke("IosChevronLeft", "M15,5 L8,12 L15,19", 2.4f) }
    val ChevronRight: ImageVector by lazy { stroke("IosChevronRight", "M9.5,6 L15.5,12 L9.5,18", 2.2f, 0.5f) }
    val UpDown: ImageVector by lazy { stroke("IosUpDown", "M8,9.5 L12,5.5 L16,9.5 M8,14.5 L12,18.5 L16,14.5", 2.1f) }
    val Ellipsis: ImageVector by lazy {
        fill(
            "IosEllipsis",
            "M5,10.1 A1.9,1.9 0 1 1 5,13.9 A1.9,1.9 0 1 1 5,10.1 Z " +
                "M12,10.1 A1.9,1.9 0 1 1 12,13.9 A1.9,1.9 0 1 1 12,10.1 Z " +
                "M19,10.1 A1.9,1.9 0 1 1 19,13.9 A1.9,1.9 0 1 1 19,10.1 Z",
        )
    }
    val Close: ImageVector by lazy { stroke("IosClose", "M6.5,6.5 L17.5,17.5 M17.5,6.5 L6.5,17.5", 2.2f) }
    val Add: ImageVector by lazy { stroke("IosAdd", "M12,5 L12,19 M5,12 L19,12", 2.3f) }
    val Search: ImageVector by lazy { stroke("IosSearch", "M16.5,10.5 A6,6 0 1 1 4.5,10.5 A6,6 0 1 1 16.5,10.5 M15,15 L20,20", 2.2f) }
    val Delete: ImageVector by lazy {
        stroke("IosTrash", "M4.5,6.5 L19.5,6.5 M9.5,6.5 L9.5,4.5 L14.5,4.5 L14.5,6.5 M6.5,6.5 L7.3,18.7 A1.6,1.6 0 0 0 8.9,20.2 L15.1,20.2 A1.6,1.6 0 0 0 16.7,18.7 L17.5,6.5 M10,10.5 L10,16.5 M14,10.5 L14,16.5", 2f)
    }
    val Share: ImageVector by lazy {
        stroke("IosShare", "M12,15 L12,4 M8,7.5 L12,3.5 L16,7.5 M7,10.5 L6.2,10.5 A1.7,1.7 0 0 0 4.5,12.2 L4.5,18.3 A1.7,1.7 0 0 0 6.2,20 L17.8,20 A1.7,1.7 0 0 0 19.5,18.3 L19.5,12.2 A1.7,1.7 0 0 0 17.8,10.5 L17,10.5", 2f)
    }
    val Refresh: ImageVector by lazy { stroke("IosRefresh", "M19,12 A7,7 0 1 1 16.9,7 M19,4.5 L19,8 L15.5,8", 2.1f) }
    val Edit: ImageVector by lazy {
        stroke("IosEdit", "M5,19 L5.8,15.2 L16.6,4.4 A1.7,1.7 0 0 1 19,4.4 L19.6,5 A1.7,1.7 0 0 1 19.6,7.4 L8.8,18.2 Z M14.8,6.2 L17.8,9.2", 2f)
    }
    private const val HEART = "M12,20.3 L10.8,19.2 C6.2,15.1 3.2,12.4 3.2,9.1 C3.2,6.5 5.2,4.5 7.8,4.5 C9.3,4.5 10.7,5.2 11.6,6.3 L12,6.8 L12.4,6.3 C13.3,5.2 14.7,4.5 16.2,4.5 C18.8,4.5 20.8,6.5 20.8,9.1 C20.8,12.4 17.8,15.1 13.2,19.2 Z"
    val Heart: ImageVector by lazy { stroke("IosHeart", HEART, 2f) }
    val HeartFilled: ImageVector by lazy {
        ImageVector.Builder("IosHeartFilled", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes(HEART),
                fill = SolidColor(Color.Black),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.2f,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }
    val Check: ImageVector by lazy { stroke("IosCheck", "M5,12.5 L9.5,17 L19,7.5", 2.6f) }
    val Play: ImageVector get() = BoldIcons.Play
    val Pause: ImageVector get() = BoldIcons.Pause
    val SkipNext: ImageVector get() = BoldIcons.SkipNext
    val SkipPrevious: ImageVector by lazy {
        fill("IosSkipPrev", "M18.2,6.3 Q18.2,4.2 16.4,5.28 L7.0,10.92 Q5.2,12.0 7.0,13.08 L16.4,18.72 Q18.2,19.8 18.2,17.7 Z M3.0,5.7 Q3.0,4.2 4.5,4.2 Q6.0,4.2 6.0,5.7 L6.0,18.3 Q6.0,19.8 4.5,19.8 Q3.0,19.8 3.0,18.3 Z")
    }
}

/** Pengganti RadioButton gaya iOS: centang di baris yang dipilih, kosong di baris lain. */
@androidx.compose.runtime.Composable
internal fun IosCheck(selected: Boolean, onClick: (() -> Unit)? = null) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val base = androidx.compose.ui.Modifier.size(40.dp)
    val checkSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    androidx.compose.foundation.layout.Box(
        modifier = if (onClick != null) base.pressScale(checkSource, 0.82f).clickable(
            interactionSource = checkSource,
            indication = null,
            onClick = {
                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                onClick()
            },
        ) else base,
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        if (selected) {
            androidx.compose.material3.Icon(
                IosIcons.Check,
                contentDescription = null,
                tint = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                modifier = androidx.compose.ui.Modifier.size(22.dp),
            )
        }
    }
}

/** Segmented control gaya iOS, pengganti tab bergaris bawah. */
@androidx.compose.runtime.Composable
internal fun IosSegmented(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
) {
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
    androidx.compose.foundation.layout.Row(
        modifier = modifier
            .clip(shape)
            .background(pureColor() ?: cs.onSurface.copy(alpha = 0.08f))
            .pureEdge(shape)
            .padding(2.dp),
    ) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            val segSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            androidx.compose.foundation.layout.Box(
                modifier = androidx.compose.ui.Modifier
                    .weight(1f)
                    .pressScale(segSource, 0.94f)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                    .background(if (on) (if (pureColor() != null) cs.surfaceContainerHighest else cs.surface) else Color.Transparent)
                    .clickable(
                        interactionSource = segSource,
                        indication = null,
                    ) { onSelect(i) }
                    .padding(vertical = 7.dp),
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
                androidx.compose.material3.Text(
                    label,
                    maxLines = 1,
                    style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
                    fontWeight = if (on) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal,
                    color = if (on) cs.onSurface else cs.onSurfaceVariant,
                )
            }
        }
    }
}
