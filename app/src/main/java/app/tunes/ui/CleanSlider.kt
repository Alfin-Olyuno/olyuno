package app.tunes.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Slider bersih, gayanya sama dengan garis durasi pemutar: garis membulat 6dp yang membesar jadi 14dp saat
 * ditekan, isian mengikuti warna tombol terpilih ([solidColors]: hitam di tampilan terang, putih di gelap), tanpa
 * bulatan penanda. Ketuk dan geser memakai guard yang sama dengan [GuardedSlider] ([sliderGuard]).
 *
 *  - [steps] > 0: titik di tiap langkah (kecuali [stepDots] false); titik di dalam isian membalik warna.
 *  - [center] != null: isian mulai dari nilai itu (mis. 0 dB di Ekualiser) ke kiri atau kanan, dengan penanda
 *    tengah. Ujung di titik tengah rata; hanya ujung yang mengikuti jari yang membulat.
 *  - [valueLabel] != null: gelembung nilai di atas jari saat ditekan atau digeser.
 *  - [gradient] != null: garis berupa gradasi warna (pemilih warna) dengan gagang cincin berwarna [thumbColor].
 */
@Composable
fun CleanSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    /** false = langkah tetap berlaku tapi titiknya tidak digambar (banyak langkah); gagang meluncur singkat antar langkah. */
    stepDots: Boolean = true,
    center: Float? = null,
    valueLabel: ((Float) -> String)? = null,
    gradient: List<Color>? = null,
    thumbColor: Color? = null,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val solid = solidColors()
    val fillColor = solid.container
    val onFill = solid.content
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
    val markColor = MaterialTheme.colorScheme.onSurfaceVariant
    val ring = gradient != null
    val inset = if (ring) 12.dp else 0.dp

    var active by remember { mutableStateOf(false) }
    val span = valueRange.endInclusive - valueRange.start
    val target = if (span > 0f) ((value - valueRange.start) / span).coerceIn(0f, 1f) else 0f
    // Saat jari menyentuh, ikut jari tanpa animasi; ketukan (nilai berubah lalu jari terangkat) bergeser halus.
    val glide = steps > 0 && !stepDots
    val frac by animateFloatAsState(
        target,
        if (active && !glide) snap() else tween(if (active) 70 else 120, easing = FastOutSlowInEasing),
        label = "cleanSliderFrac",
    )
    val thick by animateFloatAsState(
        if (ring) (if (active) 16f else 12f) else (if (active) 14f else 6f),
        spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
        label = "cleanSliderThick",
    )
    val ringScale by animateFloatAsState(
        if (active) 1.18f else 1f,
        spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
        label = "cleanSliderRing",
    )
    val bubbleAlpha by animateFloatAsState(if (active) 1f else 0f, tween(120), label = "cleanSliderBubble")
    val centerFrac = center?.let { if (span > 0f) ((it - valueRange.start) / span).coerceIn(0f, 1f) else 0f }

    Box(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(valueRange.start, valueRange.endInclusive), valueRange, steps)
                if (enabled) {
                    setProgress(action = { v ->
                        onValueChange(v.coerceIn(valueRange.start, valueRange.endInclusive))
                        onValueChangeFinished?.invoke()
                        true
                    })
                }
            }
            .sliderGuard(
                valueRange = valueRange,
                steps = steps,
                enabled = enabled,
                inset = inset,
                onValueChange = { v ->
                    // Getar halus tiap pindah langkah (hanya slider berlangkah).
                    if (steps > 0 && v != value) {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    }
                    onValueChange(v)
                },
                onValueChangeFinished = onValueChangeFinished,
                onActiveChange = { active = it },
            ),
    ) {
        // Posisi dan tebal dibaca di fase gambar: geseran tidak merekomposisi tiap frame.
        Canvas(Modifier.fillMaxSize()) {
            val insetPx = inset.toPx()
            val trackW = (size.width - 2f * insetPx).coerceAtLeast(1f)
            val h = thick.dp.toPx()
            val top = (size.height - h) / 2f
            val r = h / 2f
            if (gradient != null) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(gradient, startX = insetPx, endX = insetPx + trackW),
                    topLeft = Offset(insetPx, top),
                    size = Size(trackW, h),
                    cornerRadius = CornerRadius(r),
                )
            } else {
                drawRoundRect(trackColor, Offset(insetPx, top), Size(trackW, h), CornerRadius(r))
                val x = insetPx + frac * trackW
                if (centerFrac != null) {
                    // Isian dari titik tengah: ujung di tengah rata, hanya ujung di jari yang membulat.
                    val mid = insetPx + centerFrac * trackW
                    val left = min(mid, x)
                    val right = max(mid, x)
                    if (right - left > 0.5f) {
                        val round = CornerRadius(r)
                        val flat = CornerRadius.Zero
                        val toRight = x >= mid
                        val path = Path().apply {
                            addRoundRect(
                                RoundRect(
                                    left, top, right, top + h,
                                    topLeftCornerRadius = if (toRight) flat else round,
                                    topRightCornerRadius = if (toRight) round else flat,
                                    bottomRightCornerRadius = if (toRight) round else flat,
                                    bottomLeftCornerRadius = if (toRight) flat else round,
                                ),
                            )
                        }
                        drawPath(path, fillColor)
                    }
                } else if (frac > 0f) {
                    // Lebar minimal setebal garis supaya ujung tetap bulat di awal.
                    val w = max(frac * trackW, h).coerceAtMost(trackW)
                    drawRoundRect(fillColor, Offset(insetPx, top), Size(w, h), CornerRadius(r))
                }
                if (steps > 0 && stepDots) {
                    val n = steps + 1
                    for (i in 0..n) {
                        val f = i / n.toFloat()
                        val nudge = when (i) {
                            0 -> 3.dp.toPx()
                            n -> -3.dp.toPx()
                            else -> 0f
                        }
                        val cx = insetPx + f * trackW + nudge
                        val on = if (centerFrac != null) {
                            f >= min(centerFrac, frac) - 1e-4f && f <= max(centerFrac, frac) + 1e-4f
                        } else {
                            f <= frac + 1e-4f
                        }
                        drawCircle(
                            color = if (on) onFill.copy(alpha = 0.55f) else fillColor.copy(alpha = 0.45f),
                            radius = 2.dp.toPx(),
                            center = Offset(cx, size.height / 2f),
                        )
                    }
                }
                if (centerFrac != null) {
                    val mid = insetPx + centerFrac * trackW
                    val mh = 18.dp.toPx()
                    val mw = 2.dp.toPx()
                    drawRoundRect(
                        markColor.copy(alpha = 0.7f),
                        Offset(mid - mw / 2f, (size.height - mh) / 2f),
                        Size(mw, mh),
                        CornerRadius(mw / 2f),
                    )
                }
            }
            if (ring) {
                val cx = insetPx + frac * trackW
                val cy = size.height / 2f
                val rr = 12.dp.toPx() * ringScale
                val border = 3.dp.toPx()
                drawCircle(Color.Black.copy(alpha = 0.28f), rr + 1.dp.toPx(), Offset(cx, cy + 1.dp.toPx()))
                drawCircle(Color.White, rr, Offset(cx, cy))
                drawCircle(thumbColor ?: fillColor, rr - border, Offset(cx, cy))
            }
        }
        if (valueLabel != null && bubbleAlpha > 0.01f) {
            val labelText = valueLabel(value)
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .offset(y = (-14).dp)
                    .graphicsLayer {
                        alpha = bubbleAlpha
                        val s = 0.85f + 0.15f * bubbleAlpha
                        scaleX = s
                        scaleY = s
                    }
                    .layout { measurable, constraints ->
                        val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                        val insetPx = inset.roundToPx()
                        layout(constraints.maxWidth, p.height) {
                            val track = (constraints.maxWidth - 2 * insetPx).coerceAtLeast(1)
                            val cx = insetPx + frac * track
                            val x = (cx - p.width / 2f).roundToInt().coerceIn(0, max(0, constraints.maxWidth - p.width))
                            p.place(x, 0)
                        }
                    },
            ) {
                Text(
                    labelText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = onFill,
                    maxLines = 1,
                    modifier = Modifier
                        .background(fillColor, CircleShape)
                        .padding(horizontal = 9.dp, vertical = 2.dp),
                )
            }
        }
    }
}
