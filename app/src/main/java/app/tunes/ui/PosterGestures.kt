package app.tunes.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** Batas ukuran kartu (persen lebar poster 9:16). Bisa dikecilkan sampai [CARD_W_MIN], tidak terkunci di ukuran awal (r118). */
internal const val CARD_W_MIN = 15f
internal const val CARD_W_MAX = 90f

/** Batas ukuran foto (persen lebar poster). */
internal const val PHOTO_S_MIN = 10f
internal const val PHOTO_S_MAX = 250f

/** Lebar kartu = 9/16 x tinggi poster x w/100, jadi dalam persen lebar poster = 9/16 x w / (lebar:tinggi poster). */
private const val CARD_K = 9f / 16f

private fun PosterCard.clampW(v: Float) = v.coerceIn(CARD_W_MIN, maxOf(CARD_W_MAX, w0))

private fun normRot(v: Float): Float = (((v + 540f) % 360f) - 180f).roundToInt().toFloat()

/** Tinggi kartu per lebarnya. Tinggi ikut lebar (semua ukuran kartu memakai satuan em), jadi perbandingan ini tetap. */
private fun PosterCard.aspect() = if (wPx > 0f && hPx > 0f) hPx / wPx else 1.5f

/** Titik tengah kartu dalam persen poster, dihitung dari [x], [y], dan [w] (bukan dari ukuran terukur, jadi tanpa jeda satu frame). */
private fun PosterCard.centerPct(ratio: Float) =
    Offset(x + 0.5f * CARD_K * w / ratio, y + 0.5f * CARD_K * w * aspect())

/** Ubah lebar dengan titik tengah kartu [ctr] (persen poster) tetap di tempat; sebelumnya kartu tumbuh dari sudut kiri atas dan bergeser. */
private fun PosterCard.setWidthAround(newW: Float, ctr: Offset, ratio: Float) {
    val asp = aspect()
    w = newW
    x = ctr.x - 0.5f * CARD_K * newW / ratio
    y = ctr.y - 0.5f * CARD_K * newW * asp
}

/** Ubah lebar dari slider Ukuran: titik tengah kartu tetap. [ratio] = lebar : tinggi poster. */
internal fun PosterCard.resizeKeepCenter(newW: Float, ratio: Float) = setWidthAround(newW, centerPct(ratio), ratio)

/**
 * Gestur satu jari di kartu: seret = pindah (atau miring 3D bila mode Miring 3D). Menyentuh kartu memilihnya dan membuka
 * tab Kartu. Dua jari (ukuran + rotasi) ditangani [pinchGestures] di seluruh poster, supaya jari kedua boleh di luar kartu.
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
                if (down == 1) {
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

/** Gestur satu jari di foto: seret = pindah. Menyentuh foto memilihnya dan membuka tab Poster. */
internal fun Modifier.photoGestures(state: PosterState, p: PosterPhoto, pw: Float, ph: Float): Modifier =
    pointerInput(p, pw, ph) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            state.selPhoto = true
            if (state.tab != 0) state.tab = 0
            do {
                val ev = awaitPointerEvent()
                val down = ev.changes.count { it.pressed }
                if (down == 1) {
                    val pan = ev.calculatePan()
                    p.x = (p.x + pan.x / pw * 100f).coerceIn(-30f, 130f)
                    p.y = (p.y + pan.y / ph * 100f).coerceIn(-30f, 130f)
                }
                ev.changes.forEach { if (it.positionChanged()) it.consume() }
            } while (ev.changes.any { it.pressed })
        }
    }

/**
 * Dua jari di mana pun di poster = ukuran + rotasi untuk kartu atau foto yang terpilih. Dibaca di lapisan Initial, jadi
 * jari kedua tidak harus mendarat di dalam kartu. Zoom dibatasi di dalam hitungan (tidak menumpuk di luar batas), dan titik
 * tengah kartu tetap di tempat.
 */
internal fun Modifier.pinchGestures(state: PosterState, pw: Float, ph: Float): Modifier =
    pointerInput(state, pw, ph) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var pinching = false
            var zoom = 1f
            var turn = 0f
            var apply: ((Float, Float) -> Float)? = null
            do {
                val ev = awaitPointerEvent(PointerEventPass.Initial)
                val down = ev.changes.count { it.pressed }
                if (down >= 2) {
                    if (!pinching) {
                        pinching = true
                        zoom = 1f
                        turn = 0f
                        apply = pinchTarget(state, pw, ph)
                    }
                    zoom *= ev.calculateZoom()
                    turn += ev.calculateRotation()
                    zoom = apply?.invoke(zoom, turn) ?: zoom
                    ev.changes.forEach { it.consume() }
                } else {
                    pinching = false
                }
            } while (ev.changes.any { it.pressed })
        }
    }

/** Fungsi yang menerapkan (zoom, putaran derajat) sejak awal pinch ke item terpilih dan mengembalikan zoom yang berlaku. */
private fun pinchTarget(state: PosterState, pw: Float, ph: Float): ((Float, Float) -> Float)? {
    val ratio = pw / ph
    if (state.selPhoto) {
        val p = state.photo ?: return null
        val s0 = p.s
        val r0 = p.rot
        return { z, t ->
            val s = (s0 * z).coerceIn(PHOTO_S_MIN, PHOTO_S_MAX)
            p.s = s
            p.rot = normRot(r0 + t)
            s / s0
        }
    }
    val c = state.sel ?: return null
    val ctr = c.centerPct(ratio)
    val w0 = c.w
    val r0 = c.rz
    return { z, t ->
        val w = c.clampW(w0 * z)
        c.setWidthAround(w, ctr, ratio)
        c.rz = normRot(r0 + t)
        w / w0
    }
}

/** Yang dibutuhkan handle: kotak benda dalam px poster (titik tengah, setengah lebar, setengah tinggi), sudut, dan cara mengubahnya. */
private class HandleTarget(
    val center: () -> Offset,
    val half: () -> Offset,
    val angle: () -> Float,
    val setAngle: (Float) -> Unit,
    /** Dipanggil saat handle ukuran mulai diseret; hasilnya menerapkan faktor skala relatif terhadap ukuran saat itu. */
    val startResize: () -> (Float) -> Unit,
)

private fun corner(ctr: Offset, hw: Float, hh: Float, deg: Float, sx: Float, sy: Float): Offset {
    val th = Math.toRadians(deg.toDouble())
    val cs = cos(th).toFloat()
    val sn = sin(th).toFloat()
    val lx = sx * hw
    val ly = sy * hh
    return Offset(ctr.x + lx * cs - ly * sn, ctr.y + lx * sn + ly * cs)
}

/**
 * Handle putar (sudut kanan atas) dan ukuran (sudut kanan bawah) tepat di sudut benda yang terpilih, ikut berputar bersama
 * benda, dan dijepit supaya bulatannya tetap utuh di dalam poster. Area sentuh 44dp, bulatan terlihat 28dp.
 */
@Composable
private fun TransformHandles(key: Any, pw: Float, ph: Float, target: HandleTarget) {
    val density = LocalDensity.current
    val touch = with(density) { 44.dp.toPx() }
    val margin = with(density) { 16.dp.toPx() }
    val cur by rememberUpdatedState(target)

    fun place(t: HandleTarget, sy: Float): Offset {
        val h = t.half()
        val p = corner(t.center(), h.x, h.y, t.angle(), 1f, sy)
        return Offset(p.x.coerceIn(margin, maxOf(margin, pw - margin)), p.y.coerceIn(margin, maxOf(margin, ph - margin)))
    }

    val rp = place(target, -1f)
    val sp = place(target, 1f)
    val rotate = Modifier.pointerInput(key, pw, ph) {
        var pos = Offset.Zero
        var ctr = Offset.Zero
        var a0 = 0f
        var r0 = 0f
        detectDragGestures(
            onDragStart = { off ->
                val t = cur
                ctr = t.center()
                pos = place(t, -1f) - Offset(touch / 2f, touch / 2f) + off
                a0 = atan2(pos.y - ctr.y, pos.x - ctr.x)
                r0 = t.angle()
            },
            onDrag = { ch, amt ->
                ch.consume()
                pos += amt
                val d = Math.toDegrees((atan2(pos.y - ctr.y, pos.x - ctr.x) - a0).toDouble()).toFloat()
                cur.setAngle(normRot(r0 + d))
            },
        )
    }
    val resize = Modifier.pointerInput(key, pw, ph) {
        var pos = Offset.Zero
        var ctr = Offset.Zero
        var d0 = 1f
        var apply: (Float) -> Unit = {}
        detectDragGestures(
            onDragStart = { off ->
                val t = cur
                ctr = t.center()
                pos = place(t, 1f) - Offset(touch / 2f, touch / 2f) + off
                d0 = maxOf(1f, hypot(pos.x - ctr.x, pos.y - ctr.y))
                apply = t.startResize()
            },
            onDrag = { ch, amt ->
                ch.consume()
                pos += amt
                apply(hypot(pos.x - ctr.x, pos.y - ctr.y) / d0)
            },
        )
    }
    HandleDot(true, rp, rotate)
    HandleDot(false, sp, resize)
}

@Composable
private fun HandleDot(isRotate: Boolean, pos: Offset, gesture: Modifier) {
    val half = with(LocalDensity.current) { 22.dp.toPx() }
    Box(
        Modifier
            .offset { IntOffset((pos.x - half).roundToInt(), (pos.y - half).roundToInt()) }
            .size(44.dp)
            .then(gesture),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(28.dp).background(Color.White, CircleShape).border(2.dp, Color.Black, CircleShape))
        Canvas(Modifier.size(28.dp)) { if (isRotate) drawRotateIcon() else drawResizeIcon() }
    }
}

/** Panah dua arah menyilang di diagonal kiri atas ke kanan bawah, searah tarikan handle ukuran. Kotak gambar 24 satuan. */
private fun DrawScope.drawResizeIcon() {
    val u = size.minDimension / 24f
    val line = Path().apply {
        moveTo(8f * u, 8f * u); lineTo(16f * u, 16f * u)
        moveTo(16f * u, 11.5f * u); lineTo(16f * u, 16f * u); lineTo(11.5f * u, 16f * u)
        moveTo(8f * u, 12.5f * u); lineTo(8f * u, 8f * u); lineTo(12.5f * u, 8f * u)
    }
    drawPath(line, Color.Black, style = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Panah melingkar searah jarum jam (celah di kanan, kepala panah di kanan atas). */
private fun DrawScope.drawRotateIcon() {
    val u = size.minDimension / 24f
    val st = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val r = 5.5f * u
    val cx = 12f * u
    val cy = 12f * u
    val arc = Path().apply { arcTo(Rect(cx - r, cy - r, cx + r, cy + r), 40f, 280f, true) }
    drawPath(arc, Color.Black, style = st)
    val end = Math.toRadians(-40.0)
    val ex = cx + r * cos(end).toFloat()
    val ey = cy + r * sin(end).toFloat()
    // Arah putaran searah jarum jam di ujung busur; dua kaki kepala panah menyebar 35 derajat ke belakangnya.
    val bx = sin(end).toFloat()
    val by = -cos(end).toFloat()
    val len = 4.2f * u
    fun leg(deg: Double): Offset {
        val a = Math.toRadians(deg)
        return Offset(
            ex + (bx * cos(a) - by * sin(a)).toFloat() * len,
            ey + (bx * sin(a) + by * cos(a)).toFloat() * len,
        )
    }
    val l1 = leg(35.0)
    val l2 = leg(-35.0)
    val headPath = Path().apply { moveTo(l1.x, l1.y); lineTo(ex, ey); lineTo(l2.x, l2.y) }
    drawPath(headPath, Color.Black, style = st)
}

/** Handle putar dan ukuran untuk kartu terpilih. */
@Composable
internal fun PosterHandles(c: PosterCard, pw: Float, ph: Float) {
    val ratio = pw / ph
    val target = HandleTarget(
        center = {
            val wp = CARD_K * c.w / 100f * ph
            Offset(c.x / 100f * pw + wp / 2f, c.y / 100f * ph + wp * c.aspect() / 2f)
        },
        half = {
            val wp = CARD_K * c.w / 100f * ph
            Offset(wp / 2f, wp * c.aspect() / 2f)
        },
        angle = { c.rz },
        setAngle = { c.rz = it },
        startResize = {
            val ctr = c.centerPct(ratio)
            val w0 = c.w
            ({ f -> c.setWidthAround(c.clampW(w0 * f), ctr, ratio) })
        },
    )
    TransformHandles(c, pw, ph, target)
}

/** Handle putar dan ukuran untuk foto terpilih (titik tengah foto = [PosterPhoto.x], [PosterPhoto.y]). */
@Composable
internal fun PosterPhotoHandles(p: PosterPhoto, pw: Float, ph: Float) {
    val target = HandleTarget(
        center = { Offset(p.x / 100f * pw, p.y / 100f * ph) },
        half = {
            val w = pw * p.s / 100f
            Offset(w / 2f, w * p.bitmap.height / p.bitmap.width / 2f)
        },
        angle = { p.rot },
        setAngle = { p.rot = it },
        startResize = {
            val s0 = p.s
            ({ f -> p.s = (s0 * f).coerceIn(PHOTO_S_MIN, PHOTO_S_MAX) })
        },
    )
    TransformHandles(p, pw, ph, target)
}
