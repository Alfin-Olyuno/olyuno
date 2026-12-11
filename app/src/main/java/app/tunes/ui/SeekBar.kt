package app.tunes.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import app.tunes.i18n.t
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.delay

/**
 * Garis durasi lagu di halaman pemutar (pengganti slider Material).
 *
 * Perilaku:
 *  - geser dari mana saja pada strip sentuhnya: begitu geseran mendatar jelas, garis langsung loncat ke jari lalu
 *    mengikutinya, dan nilai baru dikirim sekali saat jari dilepas;
 *  - ketuk di mana saja pada strip: langsung loncat ke titik itu, hanya kalau benar-benar ketukan (satu jari, tidak
 *    bergeser lebih dari ambang sentuh, dilepas sebelum batas tekan lama, dan tidak diambil scroll induk);
 *  - gerakan menegak (scroll / tarik tutup pemutar), sentuhan dua jari, tekan lama, dan gestur yang sudah
 *    diambil induk tidak mengubah posisi;
 *  - setelah dilepas, posisi hasil geseran ditahan sampai pemutar benar-benar pindah, jadi garis tidak kedip mundur;
 *  - progres bergeser mulus (pemutar hanya melapor tiap 500 ms) dan ujungnya membulat;
 *  - garis membesar saat ditekan atau digeser, waktu di bawahnya mengikuti jari dan menebal;
 *  - lagu tanpa durasi: garis kosong dan tidak bisa digeser (sebelumnya penuh).
 *
 * Panggil di dalam `key(idLagu)` supaya animasi dan posisi tertahan tidak terbawa ke lagu berikutnya.
 */
@Composable
internal fun SeekBar(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    accent: Color,
    trackBase: Color,
    baseTrackAlpha: Float,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    /** Awal dan akhir bagian lagu yang diulang: disorot di garis dengan dua penanda. null = tidak ada. */
    loopStartMs: Long? = null,
    loopEndMs: Long? = null,
    /** Dipanggil true saat garis ditekan / digeser dan false saat dilepas (mis. supaya kontrol video tidak memudar saat menggeser). */
    onActiveChange: (Boolean) -> Unit = {},
) {
    val duration = durationMs.coerceAtLeast(0L)
    val hasDuration = duration > 0L
    val target = if (hasDuration) (positionMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val latestTarget by rememberUpdatedState(target)

    val anim = remember { Animatable(target) }
    var dragFrac by remember { mutableStateOf<Float?>(null) }
    var held by remember { mutableStateOf<Float?>(null) }
    var pressed by remember { mutableStateOf(false) }
    val active = pressed || dragFrac != null
    val activeChanged by rememberUpdatedState(onActiveChange)
    DisposableEffect(active) {
        activeChanged(active)
        onDispose { if (active) activeChanged(false) }
    }

    // Pemutar melapor tiap 500 ms: geser linear selama diputar supaya garis jalan mulus, bukan melompat per setengah detik.
    LaunchedEffect(target, isPlaying) {
        anim.animateTo(target, tween(if (isPlaying) 500 else 150, easing = LinearEasing))
    }
    // Lepas tahanan begitu pemutar sudah dekat dengan tujuan seek, atau paling lama 1,5 detik.
    LaunchedEffect(held, target) {
        val h = held ?: return@LaunchedEffect
        if (hasDuration && abs(target - h) * duration <= 1000f) {
            held = null
            anim.snapTo(target)
        }
    }
    LaunchedEffect(held) {
        if (held == null) return@LaunchedEffect
        delay(1500)
        held = null
        anim.snapTo(latestTarget)
    }

    val thick by animateFloatAsState(
        if (active) 12f else 4f,
        spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
        label = "seekThick",
    )
    val fractionNow = { dragFrac ?: held ?: anim.value }

    val slop = LocalViewConfiguration.current.touchSlop
    val tapTimeout = LocalViewConfiguration.current.longPressTimeoutMillis
    val currentDuration by rememberUpdatedState(duration)
    val seek by rememberUpdatedState(onSeek)

    val gate = Modifier.pointerInput(slop) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = true, pass = PointerEventPass.Main)
            // Lagu belum punya durasi: abaikan seluruh gestur ini.
            if (currentDuration <= 0L) return@awaitEachGesture
            pressed = true
            val width = size.width.toFloat().coerceAtLeast(1f)
            var total = Offset.Zero
            var armed = false
            var lastX = down.position.x
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                // Jari kedua: batalkan tanpa seek.
                if (event.changes.size > 1) {
                    dragFrac = null
                    break
                }
                if (change.changedToUpIgnoreConsumed()) {
                    if (armed) {
                        change.consume()
                        val f = (lastX / width).coerceIn(0f, 1f)
                        dragFrac = null
                        held = f
                        seek((f * currentDuration).toLong())
                    } else if (!change.isConsumed &&
                        (change.position - down.position).getDistance() <= slop &&
                        change.uptimeMillis - down.uptimeMillis <= tapTimeout
                    ) {
                        // Ketukan murni: loncat ke titik yang diketuk.
                        change.consume()
                        val f = (down.position.x / width).coerceIn(0f, 1f)
                        dragFrac = null
                        held = f
                        seek((f * currentDuration).toLong())
                    }
                    break
                }
                if (!armed) {
                    if (change.isConsumed) break // induk (scroll) sudah mengambil gestur
                    total += change.positionChange()
                    val ax = abs(total.x)
                    val ay = abs(total.y)
                    if (ay > slop && ay >= ax) break // menegak = scroll / tarik tutup, bukan seek
                    if (ax > slop && ax > ay * 1.5f) {
                        armed = true
                        // Loncat ke jari lalu mengikutinya (bukan relatif).
                        dragFrac = (change.position.x / width).coerceIn(0f, 1f)
                    }
                    lastX = change.position.x
                    if (armed) change.consume()
                } else {
                    lastX = change.position.x
                    dragFrac = (lastX / width).coerceIn(0f, 1f)
                    change.consume()
                }
            }
            pressed = false
            if (dragFrac != null) dragFrac = null
        }
    }

    val trackColor = trackBase.copy(
        alpha = (baseTrackAlpha + if (active) 0.06f else 0f) * if (hasDuration) 1f else 0.6f,
    )
    val description = t("Durasi lagu")

    Column(modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .semantics {
                    contentDescription = description
                    progressBarRangeInfo = ProgressBarRangeInfo(target, 0f..1f)
                    if (hasDuration) {
                        setProgress(action = { v ->
                            seek((v.coerceIn(0f, 1f) * currentDuration).toLong())
                            true
                        })
                    }
                }
                .then(gate),
            contentAlignment = Alignment.Center,
        ) {
            // Fraksi dan tebal dibaca di fase gambar: progres yang bergerak tidak merekomposisi tiap frame.
            Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                val h = thick.dp.toPx()
                val top = (size.height - h) / 2f
                val r = CornerRadius(h / 2f)
                drawRoundRect(trackColor, topLeft = Offset(0f, top), size = Size(size.width, h), cornerRadius = r)
                // Bagian yang diulang disorot di bawah progres.
                if (hasDuration && loopStartMs != null && loopEndMs != null && loopEndMs > loopStartMs) {
                    val x0 = size.width * (loopStartMs.toFloat() / duration).coerceIn(0f, 1f)
                    val x1 = size.width * (loopEndMs.toFloat() / duration).coerceIn(0f, 1f)
                    drawRoundRect(
                        accent.copy(alpha = 0.32f),
                        topLeft = Offset(x0, top),
                        size = Size((x1 - x0).coerceAtLeast(2f), h),
                        cornerRadius = r,
                    )
                }
                val fraction = fractionNow().coerceIn(0f, 1f)
                if (fraction > 0f) {
                    // Lebar minimal setebal garis supaya ujung tetap bulat di awal lagu.
                    val w = max(size.width * fraction, h).coerceAtMost(size.width)
                    drawRoundRect(accent, topLeft = Offset(0f, top), size = Size(w, h), cornerRadius = r)
                }
                // Penanda awal dan akhir bagian: batang tipis yang lebih tinggi dari garis, jadi tetap terlihat di atas progres.
                if (hasDuration) {
                    val tickW = 2.dp.toPx()
                    listOf(loopStartMs, loopEndMs).forEach { m ->
                        if (m != null) {
                            val x = (size.width * (m.toFloat() / duration).coerceIn(0f, 1f) - tickW / 2f)
                                .coerceIn(0f, size.width - tickW)
                            drawRoundRect(
                                trackBase.copy(alpha = 0.95f),
                                topLeft = Offset(x, 0f),
                                size = Size(tickW, size.height),
                                cornerRadius = CornerRadius(tickW / 2f),
                            )
                        }
                    }
                }
            }
        }
        val labelAlpha by animateFloatAsState(if (active) 1f else 0.72f, label = "seekLabelAlpha")
        val shownMs = (dragFrac ?: held)?.let { (it * duration).toLong() } ?: positionMs
        val labelStyle = MaterialTheme.typography.labelSmall.copy(
            color = LocalContentColor.current.copy(alpha = labelAlpha),
            fontFeatureSettings = "tnum",
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                if (hasDuration) formatTime(shownMs.coerceIn(0L, duration)) else "-:--",
                style = if (active) labelStyle.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) else labelStyle,
            )
            Text(if (hasDuration) formatTime(duration) else "-:--", style = labelStyle)
        }
    }
}
