package app.tunes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/**
 * Dulu dipakai bagian layar pemutar yang tidak bisa di-scroll supaya ikut menarik sheet. Sekarang seluruh
 * layar pemutar sudah bisa ditarik ([PlayerSheetHost]), jadi modifier ini tidak perlu berbuat apa-apa.
 * Dipertahankan hanya supaya pemanggil di NowPlayingScreen tidak perlu diubah.
 */
@Composable
fun Modifier.sheetDraggable(): Modifier = this

/** Kecepatan lempar (px/detik) yang dianggap sengaja membuka / menutup, apa pun posisinya. */
private const val FLING_PX = 900f

private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/** Pegas yang sama dengan preview animasi: sedikit teredam, tanpa mantul berlebihan. */
private val OPEN_SPRING = spring<Float>(dampingRatio = 0.92f, stiffness = 230f, visibilityThreshold = 0.0005f)

/** Elemen layar pemutar yang berpindah dari posisinya di pemutar mini ke posisi akhirnya. */
enum class MorphSlot { COVER, TITLE, PLAY, COVER_L, TITLE_L } // *_L = versi kecil di header halaman lirik

/** Posisi sementara elemen: geser ([dx], [dy]) dari posisi akhir, skala dari pojok kiri atas, dan kemajuan [t] 0..1. */
class MorphPose(val dx: Float, val dy: Float, val scale: Float, val t: Float)

/**
 * Status layar pemutar: [progress] 0 = tertutup, 1 = terbuka penuh. Layar pemutar mengembang dari pil pemutar mini
 * (sheet dan sampul memimpin, judul dan tombol putar menyusul, bilah atas, garis durasi, lalu tombol muncul berurutan)
 * dan menutup dengan urutan terbalik. Ditarik dari pemutar mini (naik) atau dari layar pemutar sendiri (turun).
 */
@Stable
class PlayerSheetState(private val scope: CoroutineScope) {
    val progress = Animatable(0f)

    /** Dipakai bilah tab untuk turun saat layar pemutar naik. */
    var rangePx: Float = 1f

    /** Dipanggil saat gestur memutuskan terbuka (true) atau tertutup (false). */
    var onSetOpen: (Boolean) -> Unit = {}

    /** Kotak pil pemutar mini di layar (px), dicatat saat tertutup; titik awal animasi. */
    var miniRect: Rect = Rect.Zero

    /** Kotak tombol putar / jeda di pemutar mini (px), dicatat saat tertutup; titik awal gerak tombol putar. */
    var miniPlayRect: Rect = Rect.Zero
    var screenW = 0f
    var screenH = 0f
    var density = 1f
    // State (bukan array biasa): posisi akhir sampul / judul / tombol putar baru tercatat setelah layar pemutar
    // pertama kali ditata. Kalau hanya array, lapisan gambar yang sudah terlanjur memakai nilai kosong
    // (transparan) tidak pernah digambar ulang saat progres sudah berhenti di 1, jadi ketiganya hilang
    // sampai pemutar ditarik lagi.
    private val finals = Array(MorphSlot.values().size) { mutableStateOf<Rect?>(null) }

    fun e(): Float = progress.value.coerceIn(0f, 1f)

    /** Kemajuan satu tahap: 0 sebelum [start], 1 setelah [start] + [len]. */
    fun stage(start: Float, len: Float = 0.2f): Float = ((e() - start) / len).coerceIn(0f, 1f)

    /** Jarak tarik: tepi atas pil sampai tepi atas layar, supaya tepi atas sheet bergerak 1:1 dengan jari. */
    private val travel: Float get() = if (miniRect.top > 1f) miniRect.top else rangePx

    fun mini(): Rect =
        if (miniRect.width > 1f) miniRect
        else Rect(12f * density, screenH - 160f * density, screenW - 12f * density, screenH - 100f * density)

    fun setFinal(slot: MorphSlot, r: Rect) { finals[slot.ordinal].value = r }

    fun pose(slot: MorphSlot): MorphPose? {
        val fin = finals[slot.ordinal].value ?: return null
        if (fin.width < 1f) return null
        val e = e()
        val m = mini()
        val d = density
        val t = if (slot == MorphSlot.COVER || slot == MorphSlot.COVER_L) e else ((e - 0.1f) / 0.9f).coerceIn(0f, 1f)
        val (x0, y0, s0) = when (slot) {
            MorphSlot.COVER, MorphSlot.COVER_L -> Triple(m.left + 10f * d, m.top + 10f * d, 40f * d / fin.width)
            MorphSlot.TITLE -> Triple(m.left + 62f * d, m.top + 13f * d, 0.6f)
            // Judul di header lirik (16sp) ke judul mini (14sp).
            MorphSlot.TITLE_L -> Triple(m.left + 62f * d, m.top + 13f * d, 0.875f)
            MorphSlot.PLAY -> {
                // Mulai tepat di atas tombol putar mini yang sebenarnya, dengan ikon seukuran ikon mini (24dp dari
                // ikon 48dp di layar pemutar), jadi tidak ada lonjakan ukuran atau tempat di awal / akhir gerak.
                val s = 36f * d / fin.width
                val pr = miniPlayRect
                if (pr.width > 1f) Triple(pr.center.x - fin.width * s / 2f, pr.center.y - fin.width * s / 2f, s)
                else Triple(m.right - 88f * d - fin.width * s / 2f, m.top + 30f * d - fin.width * s / 2f, s)
            }
        }
        return MorphPose(mix(x0, fin.left, t) - fin.left, mix(y0, fin.top, t) - fin.top, mix(s0, 1f, t), t)
    }

    /** [dy] > 0 = jari turun (menutup), < 0 = jari naik (membuka). */
    fun dragBy(dy: Float) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            progress.snapTo((progress.value - dy / travel).coerceIn(0f, 1f))
        }
    }

    /** Jari dilepas dengan kecepatan [velocityY] (px/detik, positif = ke bawah): selesaikan ke terbuka / tertutup. */
    fun release(velocityY: Float) {
        val open = when {
            velocityY <= -FLING_PX -> true
            velocityY >= FLING_PX -> false
            else -> progress.value >= 0.5f
        }
        onSetOpen(open)
        animateTo(open, -velocityY / travel)
    }

    /** Langsung ke terbuka / tertutup tanpa animasi (dibuka dari luar app, saat jendela mungkin belum tergambar). */
    fun jumpTo(open: Boolean) {
        scope.launch { progress.snapTo(if (open) 1f else 0f) }
    }

    /** Tanpa [velocity], pegas melanjutkan kecepatan yang sedang berjalan. */
    fun animateTo(open: Boolean, velocity: Float = progress.velocity) {
        scope.launch { progress.animateTo(if (open) 1f else 0f, OPEN_SPRING, velocity) }
    }
}

/** Layar pemutar yang bisa ditarik dari pemutar mini; null di luar akar aplikasi. */
val LocalPlayerSheet = compositionLocalOf<PlayerSheetState?> { null }

/**
 * Tarik ke atas pada pemutar mini (dalam bentuk apa pun) untuk membuka layar pemutar, mengikuti jari.
 * Geser ke samping tetap dipakai untuk ganti lagu.
 */
@Composable
fun Modifier.dragToOpenPlayer(): Modifier {
    val sheet = LocalPlayerSheet.current ?: return this
    val state = rememberDraggableState { dy -> sheet.dragBy(dy) }
    return onGloballyPositioned { c ->
        // Dicatat hanya saat tertutup: titik awal animasi mengembang.
        if (sheet.progress.value <= 0.001f && c.size.width > 0 && c.size.height > 0) {
            val p = c.positionInRoot()
            sheet.miniRect = Rect(p.x, p.y, p.x + c.size.width, p.y + c.size.height)
        }
    }.draggable(
        state = state,
        orientation = Orientation.Vertical,
        onDragStopped = { velocity -> sheet.release(velocity) },
    )
}

/** Setelah sekian persen tarikan, bilah (pemutar mini & tab) mulai memudar; hilang total di [FOLLOW_GONE]. */
private const val FOLLOW_FADE_START = 0.08f
private const val FOLLOW_GONE = 0.22f

/**
 * Bilah yang ikut bergerak saat layar pemutar ditarik: [direction] -1 = naik mengikuti jari (pemutar mini),
 * +1 = turun (bilah tab). Jaraknya sama dengan jari, lalu memudar dan hilang setelah beberapa persen tarikan;
 * saat pemutar ditutup, geraknya berbalik. Pasang SEBELUM latar bilah supaya latarnya ikut bergerak, dan
 * jangan pasang di node yang menangkap gestur tarik (pembungkusnya harus diam).
 */
@Composable
fun Modifier.followPlayerSheet(direction: Float): Modifier {
    val sheet = LocalPlayerSheet.current ?: return this
    return graphicsLayer {
        val p = sheet.progress.value
        if (direction < 0f) {
            // Pil pemutar mini diam di tempat (sheet mengembang dari situ), lalu hilang di bawah sheet.
            alpha = 1f - ((p - 0.02f) / 0.08f).coerceIn(0f, 1f)
        } else {
            translationY = direction * p * sheet.rangePx
            alpha = 1f - ((p - FOLLOW_FADE_START) / (FOLLOW_GONE - FOLLOW_FADE_START)).coerceIn(0f, 1f)
        }
    }
}

/** Elemen layar pemutar bergerak dari posisinya di pemutar mini ke posisi akhirnya (sampul, judul, tombol putar). */
@Composable
fun Modifier.morphFromMini(slot: MorphSlot): Modifier {
    val sheet = LocalPlayerSheet.current ?: return this
    return this
        .onGloballyPositioned { c ->
            val p = c.positionInRoot()
            sheet.setFinal(slot, Rect(p.x, p.y, p.x + c.size.width, p.y + c.size.height))
        }
        .graphicsLayer {
            val pose = sheet.pose(slot)
            if (pose == null) {
                alpha = 0f
            } else {
                transformOrigin = TransformOrigin(0f, 0f)
                translationX = pose.dx
                translationY = pose.dy
                scaleX = pose.scale
                scaleY = pose.scale
            }
        }
}

/** Muncul bertahap saat layar pemutar membuka: transparan lalu jelas antara [start] dan [start] + [len] (naik/geser tipis). */
@Composable
fun Modifier.playerStage(start: Float, len: Float = 0.2f, riseDp: Float = 0f, slideDp: Float = 0f): Modifier {
    val sheet = LocalPlayerSheet.current ?: return this
    return graphicsLayer {
        val s = sheet.stage(start, len)
        alpha = s
        translationY = (1f - s) * riseDp * density
        translationX = (1f - s) * slideDp * density
    }
}

/** Jendela kemajuan layar pemutar tempat nama artis memudar (muncul setelah judul hampir sampai, hilang lebih dulu saat menutup). */
const val ARTIST_FADE_START = 0.72f
const val ARTIST_FADE_LEN = 0.23f

/**
 * Muncul atau hilang di tempat, tanpa bergeser dan tanpa berubah ukuran: transparansi mengikuti kemajuan layar pemutar
 * antara [start] dan [start] + [len] dengan kurva halus (smoothstep). Dipakai nama artis di layar pemutar dan header lirik.
 */
@Composable
fun Modifier.playerFade(start: Float, len: Float = 0.2f): Modifier {
    val sheet = LocalPlayerSheet.current ?: return this
    return graphicsLayer {
        val x = sheet.stage(start, len)
        alpha = x * x * (3f - 2f * x)
    }
}

/** Bentuk sheet: persegi membulat yang tumbuh dari kotak pil pemutar mini ke seluruh layar. */
private class MorphShape(val from: Rect, val e: Float, val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = radius * (1f - e)
        return Outline.Rounded(
            RoundRect(
                left = mix(from.left, 0f, e), top = mix(from.top, 0f, e),
                right = mix(from.right, size.width, e), bottom = mix(from.bottom, size.height, e),
                cornerRadius = CornerRadius(r, r),
            ),
        )
    }
}

/**
 * Wadah layar pemutar penuh. Tampil selama progres > 0: memudar masuk dan naik tipis, lapisan gelap di
 * belakangnya menebal. Bisa ditarik ke bawah dari mana saja (lewat gestur langsung dan lewat scroll
 * bersarang dengan daftar di dalamnya) untuk menutup, dengan efek yang sama berbalik.
 */
@Composable
fun PlayerSheetHost(
    sheet: PlayerSheetState,
    fill: Color,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    // Didaftarkan sebelum isi, jadi Kembali di dalam layar pemutar (mis. tutup lirik) didahulukan.
    BackHandler(onBack = onDismiss)

    val connection = remember(sheet) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Sedang tertarik sebagian: gerak naik dipakai dulu untuk mengembalikan layar ke penuh.
                if (available.y < 0f && sheet.progress.value < 1f) {
                    sheet.dragBy(available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // Daftar sudah di ujung atas dan jari masih turun: sisanya menarik layar pemutar.
                if (available.y > 0f && source == NestedScrollSource.UserInput) {
                    sheet.dragBy(available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (sheet.progress.value < 1f) {
                    sheet.release(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }
    val dragState = rememberDraggableState { dy -> sheet.dragBy(dy) }

    sheet.density = LocalDensity.current.density

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { sheet.screenW = it.width.toFloat(); sheet.screenH = it.height.toFloat() },
    ) {
        // Lapisan gelap di belakang: menebal seiring layar pemutar mengembang.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = sheet.e() * 0.4f }
                .background(Color.Black),
        )
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Tumbuh dari kotak pil pemutar mini; isi tetap berukuran penuh, hanya dipotong bentuk ini.
                    shape = MorphShape(sheet.mini(), sheet.e(), 28.dp.toPx())
                    clip = true
                }
                // Warna pil, supaya awal gerakan menyambung dengan pemutar mini.
                .background(fill)
                // Sentuhan tidak tembus ke halaman di belakang.
                .pointerInput(Unit) { detectTapGestures { } }
                .nestedScroll(connection)
                .draggable(
                    state = dragState,
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity -> sheet.release(velocity) },
                ),
        ) {
            content()
        }
    }
}
