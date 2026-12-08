package app.tunes.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp

/**
 * Tampilan realistis kartu poster: gradasi tebal-tipis, kilap miring, tepi yang menangkap cahaya, dan satu titik terang
 * di sudut kanan atas. Semuanya gambar biasa (gradasi + lingkaran), tanpa blur dan tanpa RenderEffect, jadi ikut
 * tertangkap utuh saat poster disimpan sebagai PNG. Brush dibuat sekali per ukuran kartu (drawWithCache), bukan setiap frame.
 */
internal fun Modifier.cardShine(em: Dp, radius: Dp, light: Boolean): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val e = em.toPx()
    val r = radius.toPx()
    val white = Color.White
    val body = Brush.linearGradient(
        0f to white.copy(alpha = if (light) 0.35f else 0.14f),
        0.5f to Color.Transparent,
        1f to Color.Black.copy(alpha = 0.22f),
        start = Offset.Zero,
        end = Offset(w, h),
    )
    val sheen = Brush.linearGradient(
        0f to white.copy(alpha = 0.24f),
        0.32f to white.copy(alpha = 0.05f),
        0.55f to Color.Transparent,
        start = Offset.Zero,
        end = Offset(w * 0.8f, h * 0.9f),
    )
    val edge = Brush.linearGradient(
        0f to white.copy(alpha = 0.55f),
        0.45f to white.copy(alpha = 0.08f),
        1f to Color.Black.copy(alpha = 0.22f),
        start = Offset.Zero,
        end = Offset(w, h),
    )
    val sw = (e * 0.09f).coerceAtLeast(1f)
    val dot = Offset(w - e * 1.1f, e * 1.1f)
    val halo = Brush.radialGradient(
        0f to white.copy(alpha = 0.8f),
        0.14f to white.copy(alpha = 0.46f),
        0.34f to white.copy(alpha = 0.15f),
        0.62f to Color.Transparent,
        center = dot,
        radius = e * 3.5f,
    )
    val glow = Brush.radialGradient(
        0f to white.copy(alpha = 0.9f),
        0.5f to white.copy(alpha = 0.5f),
        1f to Color.Transparent,
        center = dot,
        radius = e * 1.8f,
    )
    onDrawWithContent {
        drawRect(body)
        drawRect(sheen)
        drawContent()
        drawRoundRect(
            brush = edge,
            topLeft = Offset(sw / 2f, sw / 2f),
            size = Size(w - sw, h - sw),
            cornerRadius = CornerRadius((r - sw / 2f).coerceAtLeast(0f)),
            style = Stroke(sw),
        )
        drawCircle(halo, radius = e * 3.5f, center = dot)
        drawCircle(glow, radius = e * 1.8f, center = dot)
        drawCircle(white, radius = e * 0.75f, center = dot)
    }
}

/** Kilap dan cincin tipis di cover kartu (dipakai bersama [cardShine]). Cover harus sudah di-clip oleh pemanggil. */
internal fun Modifier.coverShine(radius: Dp): Modifier = drawWithCache {
    val gloss = Brush.linearGradient(
        0f to Color.White.copy(alpha = 0.32f),
        0.34f to Color.White.copy(alpha = 0.06f),
        0.52f to Color.Transparent,
        1f to Color.Black.copy(alpha = 0.16f),
        start = Offset.Zero,
        end = Offset(size.width, size.height),
    )
    val r = radius.toPx()
    val ring = Stroke((size.width * 0.006f).coerceAtLeast(1f))
    onDrawWithContent {
        drawContent()
        drawRect(gloss)
        drawRoundRect(color = Color.White.copy(alpha = 0.18f), cornerRadius = CornerRadius(r), style = ring)
    }
}
