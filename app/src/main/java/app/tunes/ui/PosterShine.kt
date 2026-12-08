package app.tunes.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
    val dot = Offset(w - e * 1.2f, e * 1.2f)
    // r86: satu kilau kecil: halo lembut, bulatan cahaya tidak terlalu terang, titik inti, dan sinar tipis agak miring.
    val halo = Brush.radialGradient(
        0f to white.copy(alpha = 0.45f),
        0.35f to white.copy(alpha = 0.2f),
        1f to Color.Transparent,
        center = dot,
        radius = e * 1.3f,
    )
    val disc = Brush.radialGradient(
        0f to white.copy(alpha = 0.7f),
        0.6f to white.copy(alpha = 0.45f),
        1f to white.copy(alpha = 0.25f),
        center = dot,
        radius = e * 0.4f,
    )
    val ray = e * 1.25f
    val thin = e * 0.05f
    val rays = Path().apply {
        moveTo(dot.x, dot.y - ray); lineTo(dot.x + thin, dot.y); lineTo(dot.x, dot.y + ray); lineTo(dot.x - thin, dot.y); close()
        moveTo(dot.x - ray, dot.y); lineTo(dot.x, dot.y - thin); lineTo(dot.x + ray, dot.y); lineTo(dot.x, dot.y + thin); close()
    }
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
        drawCircle(halo, radius = e * 1.3f, center = dot)
        drawCircle(disc, radius = e * 0.4f, center = dot)
        rotate(-14f, pivot = dot) { drawPath(rays, white) }
        drawCircle(white.copy(alpha = 0.9f), radius = e * 0.12f, center = dot)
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

/**
 * Cahaya yang menyapu kartu dari kiri (r88), hanya untuk tampilan editor (tidak ikut PNG). [phase] = 0..1 per putaran 4 detik:
 * sisi kiri kartu menyala lalu redup, bersamaan dengan pita cahaya miring yang bergeser ke kanan. Terang 40%, lebar pita 40% kartu.
 * Dibaca di blok gambar, jadi hanya menggambar ulang, tidak menyusun ulang kartu.
 */
internal fun Modifier.cardLight(phase: () -> Float): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val st = 0.4f
    val bw = w * 0.4f
    val dx = h * 0.325f / 2f
    val edge = Brush.horizontalGradient(
        0f to Color.White.copy(alpha = st),
        0.28f to Color.White.copy(alpha = st * 0.25f),
        0.6f to Color.Transparent,
        startX = 0f,
        endX = w,
    )
    onDrawWithContent {
        drawContent()
        val q = phase()
        val ea = when {
            q < 0.10f -> q / 0.10f
            q < 0.30f -> 1f - (q - 0.10f) / 0.20f * 0.3f
            q < 0.45f -> 0.7f * (1f - (q - 0.30f) / 0.15f)
            else -> 0f
        }
        if (ea > 0f) drawRect(edge, alpha = ea)
        val ba = when {
            q < 0.06f -> q / 0.06f
            q < 0.34f -> 1f
            q < 0.42f -> 1f - (q - 0.34f) / 0.08f
            else -> 0f
        }
        if (ba > 0f) {
            val x = -1.3f * bw + FastOutSlowInEasing.transform((q / 0.42f).coerceIn(0f, 1f)) * 4.6f * bw
            val band = Brush.horizontalGradient(
                0f to Color.Transparent,
                0.5f to Color.White.copy(alpha = st),
                1f to Color.Transparent,
                startX = x,
                endX = x + bw,
            )
            val p = Path().apply {
                moveTo(x + dx, 0f); lineTo(x + bw + dx, 0f); lineTo(x + bw - dx, h); lineTo(x - dx, h); close()
            }
            drawPath(p, band, alpha = ba)
        }
    }
}
