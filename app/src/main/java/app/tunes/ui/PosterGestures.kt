package app.tunes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** Batas ukuran kartu (persen lebar poster 9:16); batas bawah = ukuran awal ([PosterCard.w0]). */
private const val CARD_W_MAX = 90f

private fun PosterCard.clampW(v: Float) = v.coerceIn(w0, maxOf(CARD_W_MAX, w0))

private fun normRot(v: Float): Float = (((v + 540f) % 360f) - 180f).roundToInt().toFloat()

/**
 * Gestur di kartu: seret = pindah (atau miring 3D bila mode Miring 3D), dua jari = ukuran + rotasi.
 * Menyentuh kartu memilihnya dan membuka tab Kartu.
 */
internal fun Modifier.cardGestures(state: PosterState, c: PosterCard, pw: Float, ph: Float): Modifier =
    pointerInput(c, pw, ph) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            state.sel = c
            state.selPhoto = false
            if (state.tab != 1) state.tab = 1
            do {
                val ev = awaitPointerEvent()
                val down = ev.changes.count { it.pressed }
                if (down >= 2) {
                    c.w = c.clampW(c.w * ev.calculateZoom())
                    c.rz = normRot(c.rz + ev.calculateRotation())
                } else if (down == 1) {
                    val pan = ev.calculatePan()
                    if (state.tilt) {
                        c.ry = (c.ry + pan.x * 0.4f).coerceIn(-60f, 60f)
                        c.rx = (c.rx - pan.y * 0.4f).coerceIn(-60f, 60f)
                    } else {
                        c.x = (c.x + pan.x / pw * 100f).coerceIn(-30f, 115f)
                        c.y = (c.y + pan.y / ph * 100f).coerceIn(-30f, 115f)
                    }
                }
                ev.changes.forEach { if (it.positionChanged()) it.consume() }
            } while (ev.changes.any { it.pressed })
        }
    }

/** Handle putar (kanan atas) dan ukuran (kanan bawah) di sudut kartu terpilih, selalu di atas semua lapisan. */
@Composable
internal fun PosterHandles(c: PosterCard, pw: Float, ph: Float) {
    val hs = with(LocalDensity.current) { 24.dp.toPx() }
    // Pusat kartu, posisi handle putar, posisi handle ukuran (kotak pembatas kartu setelah rotasi, dijepit di dalam poster).
    fun geom(): Triple<Offset, Offset, Offset> {
        val cx = c.x / 100f * pw + c.wPx / 2f
        val cy = c.y / 100f * ph + c.hPx / 2f
        val th = Math.toRadians(c.rz.toDouble())
        val ca = abs(cos(th)).toFloat()
        val sa = abs(sin(th)).toFloat()
        val bw = c.wPx * ca + c.hPx * sa
        val bh = c.wPx * sa + c.hPx * ca
        val x = (cx + bw / 2f - hs / 2f).coerceIn(0f, maxOf(0f, pw - hs))
        return Triple(
            Offset(cx, cy),
            Offset(x, (cy - bh / 2f - hs / 2f).coerceIn(0f, maxOf(0f, ph - hs))),
            Offset(x, (cy + bh / 2f - hs / 2f).coerceIn(0f, maxOf(0f, ph - hs))),
        )
    }
    val (_, rp, sp) = geom()
    val rotate = Modifier.pointerInput(c, pw, ph) {
        var abs = Offset.Zero
        var ctr = Offset.Zero
        var a0 = 0f
        var r0 = 0f
        detectDragGestures(
            onDragStart = { off ->
                val g = geom()
                ctr = g.first
                abs = g.second + off
                a0 = atan2(abs.y - ctr.y, abs.x - ctr.x)
                r0 = c.rz
            },
            onDrag = { ch, amt ->
                ch.consume()
                abs += amt
                c.rz = normRot(r0 + Math.toDegrees((atan2(abs.y - ctr.y, abs.x - ctr.x) - a0).toDouble()).toFloat())
            },
        )
    }
    val resize = Modifier.pointerInput(c, pw, ph) {
        var abs = Offset.Zero
        var ctr = Offset.Zero
        var d0 = 1f
        var w0 = 1f
        detectDragGestures(
            onDragStart = { off ->
                val g = geom()
                ctr = g.first
                abs = g.third + off
                d0 = maxOf(1f, hypot(abs.x - ctr.x, abs.y - ctr.y))
                w0 = c.w
            },
            onDrag = { ch, amt ->
                ch.consume()
                abs += amt
                c.w = c.clampW(w0 * hypot(abs.x - ctr.x, abs.y - ctr.y) / d0)
            },
        )
    }
    HandleDot("↻", rp, rotate)
    HandleDot("⤡", sp, resize)
}

@Composable
internal fun HandleDot(glyph: String, pos: Offset, gesture: Modifier) {
    Box(
        Modifier
            .offset { IntOffset(pos.x.roundToInt(), pos.y.roundToInt()) }
            .size(24.dp)
            .background(Color.White, CircleShape)
            .border(2.dp, Color(0xFF111111), CircleShape)
            .then(gesture),
        contentAlignment = Alignment.Center,
    ) { Text(glyph, color = Color(0xFF111111), fontSize = 13.sp, fontWeight = FontWeight.Bold) }
}

/** Gestur di foto: seret = pindah, dua jari = ukuran + rotasi. Menyentuh foto memilihnya dan membuka tab Foto. */
internal fun Modifier.photoGestures(state: PosterState, p: PosterPhoto, pw: Float, ph: Float): Modifier =
    pointerInput(p, pw, ph) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            state.selPhoto = true
            if (state.tab != 2) state.tab = 2
            do {
                val ev = awaitPointerEvent()
                val down = ev.changes.count { it.pressed }
                if (down >= 2) {
                    p.s = (p.s * ev.calculateZoom()).coerceIn(p.s0, maxOf(PHOTO_S_MAX, p.s0))
                    p.rot = normRot(p.rot + ev.calculateRotation())
                } else if (down == 1) {
                    val pan = ev.calculatePan()
                    p.x = (p.x + pan.x / pw * 100f).coerceIn(-30f, 130f)
                    p.y = (p.y + pan.y / ph * 100f).coerceIn(-30f, 130f)
                }
                ev.changes.forEach { if (it.positionChanged()) it.consume() }
            } while (ev.changes.any { it.pressed })
        }
    }

internal const val PHOTO_S_MAX = 250f

/** Handle putar dan ukuran untuk foto terpilih (titik tengah foto = [PosterPhoto.x], [PosterPhoto.y]). */
@Composable
internal fun PosterPhotoHandles(p: PosterPhoto, pw: Float, ph: Float) {
    val hs = with(LocalDensity.current) { 24.dp.toPx() }
    fun geom(): Triple<Offset, Offset, Offset> {
        val w = pw * p.s / 100f
        val h = w * p.bitmap.height / p.bitmap.width
        val cx = p.x / 100f * pw
        val cy = p.y / 100f * ph
        val th = Math.toRadians(p.rot.toDouble())
        val ca = abs(cos(th)).toFloat()
        val sa = abs(sin(th)).toFloat()
        val bw = w * ca + h * sa
        val bh = w * sa + h * ca
        val x = (cx + bw / 2f - hs / 2f).coerceIn(0f, maxOf(0f, pw - hs))
        return Triple(
            Offset(cx, cy),
            Offset(x, (cy - bh / 2f - hs / 2f).coerceIn(0f, maxOf(0f, ph - hs))),
            Offset(x, (cy + bh / 2f - hs / 2f).coerceIn(0f, maxOf(0f, ph - hs))),
        )
    }
    val (_, rp, sp) = geom()
    val rotate = Modifier.pointerInput(p, pw, ph) {
        var abs = Offset.Zero
        var ctr = Offset.Zero
        var a0 = 0f
        var r0 = 0f
        detectDragGestures(
            onDragStart = { off ->
                val g = geom()
                ctr = g.first
                abs = g.second + off
                a0 = atan2(abs.y - ctr.y, abs.x - ctr.x)
                r0 = p.rot
            },
            onDrag = { ch, amt ->
                ch.consume()
                abs += amt
                p.rot = normRot(r0 + Math.toDegrees((atan2(abs.y - ctr.y, abs.x - ctr.x) - a0).toDouble()).toFloat())
            },
        )
    }
    val resize = Modifier.pointerInput(p, pw, ph) {
        var abs = Offset.Zero
        var ctr = Offset.Zero
        var d0 = 1f
        var s0 = 1f
        detectDragGestures(
            onDragStart = { off ->
                val g = geom()
                ctr = g.first
                abs = g.third + off
                d0 = maxOf(1f, hypot(abs.x - ctr.x, abs.y - ctr.y))
                s0 = p.s
            },
            onDrag = { ch, amt ->
                ch.consume()
                abs += amt
                p.s = (s0 * hypot(abs.x - ctr.x, abs.y - ctr.y) / d0).coerceIn(p.s0, maxOf(PHOTO_S_MAX, p.s0))
            },
        )
    }
    HandleDot("↻", rp, rotate)
    HandleDot("⤡", sp, resize)
}
