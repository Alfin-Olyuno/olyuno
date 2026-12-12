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

/**
 * clickable dengan umpan tekan lembut: saat ditekan muncul lapisan tipis yang cepat menebal lalu memudar
 * pelan saat dilepas (opsional isi ikut mengecil sedikit lewat [pressedScale]). Gambar saja lewat
 * `graphicsLayer` / `drawWithContent`, tanpa layout ulang. Untuk chip bersudut bulat: pasang SEBELUM clip / background
 * dan isi [shape] sama dengan bentuk chip supaya lapisan tekan tidak keluar dari sudut. "Animasi smooth" mati = clickable biasa dengan ripple.
 */
@Composable
fun Modifier.softClickable(
    enabled: Boolean = true,
    pressedScale: Float = 1f,
    shape: Shape = RectangleShape,
    role: Role? = null,
    onClick: () -> Unit,
): Modifier {
    // r221: di area gulir bergaris TapGuard, sentuhan untuk menghentikan gulir tidak dihitung ketukan.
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
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = if (pressed) tween(90, easing = FastOutSlowInEasing)
        else spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "softPressScale",
    )
    return this
        .clickable(interactionSource = source, indication = null, enabled = enabled, role = role, onClick = guarded)
        .graphicsLayer {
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

/** Padanan [softClickable] untuk ketuk + tahan lama (mis. kartu lagu yang membuka menu). */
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
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = if (pressed) tween(90, easing = FastOutSlowInEasing)
        else spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "softPressScale",
    )
    return this
        .combinedClickable(interactionSource = source, indication = null, enabled = enabled, onLongClick = onLongClick, onClick = onClick)
        .graphicsLayer {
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

/**
 * Masuk berurutan untuk daftar: memudar + naik 10dp dengan jeda [stepMs] per baris (hanya [index] 0..9;
 * lainnya langsung tampil). Diputar sekali per item (ingatan ikut item, tidak mengulang saat digulir kembali).
 * Mati / [index] di luar 0..9 = tanpa gerak.
 */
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

/** Menggambar lapisan tekan mengikuti bentuk [outline] (persegi, sudut bulat, atau jalur bebas). */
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

/**
 * Tombol dengan gerak tekan [softClickable] (mengecil, kembali dengan pegas, lapisan tipis). Bentuk dan warna sama
 * dengan Button / FilledTonalButton / TextButton Material 3. "Animasi smooth" mati = ripple biasa yang terpotong
 * mengikuti [shape]. Tombol lebar pakai [pressedScale] 0.98, tombol kecil 0.94 sampai 0.96.
 */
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

/** Padanan FilledTonalButton dengan gerak tekan lembut. */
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

/** Padanan TextButton dengan gerak tekan lembut. */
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
