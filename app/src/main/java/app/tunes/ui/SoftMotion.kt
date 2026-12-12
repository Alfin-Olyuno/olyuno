// #Komponen UI
package app.tunes.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay

/** Skala tekan otomatis: mengecil sekitar 10dp, dibatasi 0,94..0,985 (tombol kecil lebih terasa, baris lebar tetap halus) */
internal fun autoPressScale(w: Float, h: Float, density: Float): Float {
    val m = maxOf(w, h)
    if (m <= 0f) return 1f
    return (1f - 10f * density / m).coerceIn(0.94f, 0.985f)
}

/** clickable dengan umpan tekan lembut */
@Composable
fun Modifier.softClickable(
    enabled: Boolean = true,
    pressedScale: Float = 1f,
    shape: Shape = RectangleShape,
    role: Role? = null,
    onClick: () -> Unit,
): Modifier {
    // Di area gulir bergaris TapGuard, sentuhan untuk menghentikan gulir tidak dihitung ketukan
    val tapGuard = LocalTapGuard.current
    val guarded: () -> Unit = { if (tapGuard?.blocked != true) onClick() }
    if (!LocalSmoothAnim.current) return this.clickable(enabled = enabled, role = role, onClick = guarded)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val tint = MaterialTheme.colorScheme.onSurface
    val glow by animateFloatAsState(
        targetValue = if (pressed) 0.09f else 0f,
        animationSpec = if (pressed) tween(70) else tween(320, easing = FastOutSlowInEasing),
        label = "softPressGlow",
    )
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = if (pressed) tween(90, easing = FastOutSlowInEasing)
        else spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "softPressScale",
    )
    return this
        .clickable(interactionSource = source, indication = null, enabled = enabled, role = role, onClick = guarded)
        .graphicsLayer {
            // pressedScale 1 (bawaan) = skala otomatis menurut ukuran, supaya semua tombol terasa tertekan
            val target = if (pressedScale < 1f) pressedScale else autoPressScale(size.width, size.height, density)
            val scale = 1f - (1f - target) * press
            scaleX = scale
            scaleY = scale
        }
        .drawWithContent {
            drawContent()
            if (glow > 0.001f) {
                if (shape === RectangleShape) drawRect(tint.copy(alpha = glow))
                else drawShapeOverlay(shape.createOutline(size, layoutDirection, this), tint.copy(alpha = glow))
            }
        }
}

/** Padanan [softClickable] untuk ketuk + tahan lama */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.softCombinedClickable(
    enabled: Boolean = true,
    pressedScale: Float = 1f,
    shape: Shape = RectangleShape,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier {
    if (!LocalSmoothAnim.current) return this.combinedClickable(enabled = enabled, onLongClick = onLongClick, onClick = onClick)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val tint = MaterialTheme.colorScheme.onSurface
    val glow by animateFloatAsState(
        targetValue = if (pressed) 0.09f else 0f,
        animationSpec = if (pressed) tween(70) else tween(320, easing = FastOutSlowInEasing),
        label = "softPressGlow",
    )
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = if (pressed) tween(90, easing = FastOutSlowInEasing)
        else spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "softPressScale",
    )
    return this
        .combinedClickable(interactionSource = source, indication = null, enabled = enabled, onLongClick = onLongClick, onClick = onClick)
        .graphicsLayer {
            // pressedScale 1 (bawaan) = skala otomatis menurut ukuran, supaya semua tombol terasa tertekan
            val target = if (pressedScale < 1f) pressedScale else autoPressScale(size.width, size.height, density)
            val scale = 1f - (1f - target) * press
            scaleX = scale
            scaleY = scale
        }
        .drawWithContent {
            drawContent()
            if (glow > 0.001f) {
                if (shape === RectangleShape) drawRect(tint.copy(alpha = glow))
                else drawShapeOverlay(shape.createOutline(size, layoutDirection, this), tint.copy(alpha = glow))
            }
        }
}

/** Masuk berurutan untuk daftar */
@Composable
fun Modifier.staggerIn(index: Int, stepMs: Long = 40L): Modifier {
    if (!LocalSmoothAnim.current || index < 0 || index > 9) return this
    var played by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (played) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!played) {
            delay(index * stepMs)
            progress.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
            played = true
        }
    }
    return this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 10f * density
    }
}

/** Menggambar lapisan tekan mengikuti bentuk [outline] */
private fun DrawScope.drawShapeOverlay(outline: Outline, color: Color) {
    when (outline) {
        is Outline.Rectangle -> drawRect(
            color = color,
            topLeft = Offset(outline.rect.left, outline.rect.top),
            size = outline.rect.size,
        )
        is Outline.Rounded -> drawPath(Path().apply { addRoundRect(outline.roundRect) }, color)
        is Outline.Generic -> drawPath(outline.path, color)
    }
}

/** Tombol dengan gerak tekan [softClickable] */
@Composable
fun SoftButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    pressedScale: Float = 0.98f,
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val base = if (LocalSmoothAnim.current) {
        modifier.softClickable(enabled = enabled, pressedScale = pressedScale, shape = shape, onClick = onClick)
            .clip(shape).background(containerColor)
    } else {
        modifier.clip(shape).background(containerColor).clickable(enabled = enabled, onClick = onClick)
    }
    Row(
        base.heightIn(min = 40.dp).padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
        }
    }
}

/** Padanan FilledTonalButton dengan gerak tekan lembut */
@Composable
fun SoftTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    pressedScale: Float = 0.98f,
    content: @Composable RowScope.() -> Unit,
) = SoftButton(
    onClick, modifier, enabled, shape,
    MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer,
    pressedScale, content = content,
)

/** Padanan TextButton dengan gerak tekan lembut */
@Composable
fun SoftTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    content: @Composable RowScope.() -> Unit,
) = SoftButton(
    onClick, modifier, enabled, CircleShape,
    Color.Transparent,
    if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.38f),
    pressedScale, PaddingValues(horizontal = 12.dp, vertical = 8.dp), content,
)
