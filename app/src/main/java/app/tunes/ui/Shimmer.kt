package app.tunes.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import app.tunes.data.ShimmerLevel
import app.tunes.i18n.t

/**
 * Satu animasi yang dibagi ke semua kotak skeleton di dalamnya, supaya kilauannya
 * bergerak serempak (dan hemat: hanya satu InfiniteTransition untuk satu daftar).
 */
private val LocalShimmerProgress = compositionLocalOf<State<Float>?> { null }

@Composable
private fun rememberShimmerProgress(): State<Float> {
    val transition = rememberInfiniteTransition(label = "shimmer")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerProgress",
    )
}

/** Pengaturan "Kilau memuat" (Tema): Mati = kotak skeleton diam tanpa kilau. "Animasi smooth" mati juga = diam. */
val LocalShimmerLevel = compositionLocalOf { ShimmerLevel.Soft }

@Composable
fun ProvideShimmer(content: @Composable () -> Unit) {
    // Mati (Kilau memuat mati atau Animasi smooth mati): tidak ada animasi sama sekali, jadi tidak perlu InfiniteTransition.
    if (LocalShimmerLevel.current == ShimmerLevel.Off || !LocalSmoothAnim.current) {
        content()
        return
    }
    val progress = rememberShimmerProgress()
    CompositionLocalProvider(LocalShimmerProgress provides progress, content = content)
}

/**
 * Isi latar dengan kilau yang menyapu dari kiri ke kanan.
 * [color] = warna dasar kilau (default: onSurface tema). Pakai [Color.White] di atas latar gelap.
 */
fun Modifier.shimmer(color: Color? = null): Modifier = composed {
    val tint = color ?: MaterialTheme.colorScheme.onSurface
    val level = LocalShimmerLevel.current
    if (level == ShimmerLevel.Off || !LocalSmoothAnim.current) {
        return@composed Modifier.drawBehind { drawRect(tint.copy(alpha = 0.14f)) }
    }
    val progress = LocalShimmerProgress.current ?: rememberShimmerProgress()
    val base = tint.copy(alpha = if (level == ShimmerLevel.Strong) 0.14f else 0.12f)
    val highlight = tint.copy(alpha = if (level == ShimmerLevel.Strong) 0.42f else 0.26f)
    drawWithCache {
        val band = size.width * 0.8f
        onDrawBehind {
            val x = -band + progress.value * (size.width + band)
            drawRect(
                Brush.linearGradient(
                    colors = listOf(base, highlight, base),
                    start = Offset(x, 0f),
                    end = Offset(x + band, size.height * 0.25f),
                ),
            )
        }
    }
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
    color: Color? = null,
) {
    Box(modifier.clip(shape).shimmer(color))
}

// ------------------------------------------------------------ teks skeleton

/** Tinggi satu baris teks bergaya [style] (tinggi barisnya, atau 1,25 x ukuran huruf kalau tidak diatur); ikut skala font. */
@Composable
fun skeletonLineHeight(style: TextStyle): Dp {
    val density = LocalDensity.current
    return with(density) {
        (if (style.lineHeight.isSpecified) style.lineHeight else style.fontSize * 1.25f).toDp()
    }
}

/**
 * Pengganti teks: tiap elemen [widths] = satu baris. Tiap baris setinggi baris teks aslinya ([style]) dengan batang
 * kilau di tengahnya, jadi tinggi kerangka sama persis dengan teks sungguhan dan tidak ada loncatan saat isi muncul.
 */
@Composable
fun SkeletonText(
    style: TextStyle,
    modifier: Modifier = Modifier,
    widths: List<Float> = listOf(1f),
    centered: Boolean = false,
    color: Color? = null,
) {
    val lineHeight = skeletonLineHeight(style)
    val bar = with(LocalDensity.current) { style.fontSize.toDp() } * 0.8f
    Column(modifier.fillMaxWidth()) {
        widths.forEach { w ->
            Box(
                Modifier.fillMaxWidth().height(lineHeight),
                contentAlignment = if (centered) Alignment.Center else Alignment.CenterStart,
            ) {
                ShimmerBox(Modifier.fillMaxWidth(w).height(bar), RoundedCornerShape(bar / 2), color)
            }
        }
    }
}

// ------------------------------------------------------------ daftar lagu

private val TitleWidths = listOf(0.62f, 0.48f, 0.74f, 0.56f, 0.68f, 0.42f)
private val SubWidths = listOf(0.38f, 0.3f, 0.45f, 0.34f, 0.4f, 0.28f)

/** Bentuknya meniru [SongRow] (sampul 52dp + judul + artis, ruang tombol menu) agar tidak ada loncatan layout. */
@Composable
fun SongRowSkeleton(index: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShimmerBox(Modifier.size(52.dp), RoundedCornerShape(12.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            SkeletonText(MaterialTheme.typography.bodyLarge, widths = listOf(TitleWidths[index % TitleWidths.size]))
            SkeletonText(MaterialTheme.typography.bodySmall, widths = listOf(SubWidths[index % SubWidths.size]))
        }
        Spacer(Modifier.width(48.dp))
    }
}

/** Banyaknya baris dibuat berlebih (hanya yang terlihat yang digambar) supaya layar tinggi pun terisi penuh. */
@Composable
fun SongListSkeleton(count: Int = 20, modifier: Modifier = Modifier) {
    ProvideShimmer {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .semantics { contentDescription = t("Memuat") },
            userScrollEnabled = false,
            contentPadding = PaddingValues(top = LocalTopInset.current),
        ) {
            items(count) { SongRowSkeleton(it) }
        }
    }
}

// ------------------------------------------------------------ kartu lagu

private val CardTitleWidths = listOf(
    listOf(0.92f, 0.6f), listOf(0.8f, 0.45f), listOf(0.95f, 0.72f), listOf(0.7f, 0.5f), listOf(0.88f, 0.38f),
)
private val CardSubWidths = listOf(0.5f, 0.38f, 0.6f, 0.44f, 0.55f)

/**
 * Kerangka satu kartu lagu / rilisan: lebar 140dp, sampul persegi, judul 2 baris, lalu satu baris keterangan.
 * Sama dengan kartu di Beranda (Trending, Lanjutkan, Rilis baru, dst.) dan halaman Genre.
 */
@Composable
fun SongCardSkeleton(index: Int = 0, modifier: Modifier = Modifier) {
    Column(modifier.width(140.dp).padding(start = 8.dp, top = 6.dp, end = 8.dp, bottom = 10.dp)) {
        ShimmerBox(Modifier.fillMaxWidth().aspectRatio(1f), RoundedCornerShape(12.dp))
        Spacer(Modifier.height(6.dp))
        SkeletonText(MaterialTheme.typography.labelLarge, widths = CardTitleWidths[index % CardTitleWidths.size])
        SkeletonText(MaterialTheme.typography.labelSmall, widths = listOf(CardSubWidths[index % CardSubWidths.size]))
    }
}

/**
 * Satu baris kartu yang tidak bisa digeser. Jarak dan tepinya sama dengan baris aslinya, dan kartu di ujung layar
 * terpotong seperti aslinya (bukan menyempit). [row] hanya mengubah variasi lebar batang teks antarbaris.
 */
@Composable
fun SongCardRowSkeleton(modifier: Modifier = Modifier, row: Int = 0) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        userScrollEnabled = false,
    ) {
        items(10) { SongCardSkeleton(index = row * 3 + it) }
    }
}

// ------------------------------------------------------------ hasil Cari

/**
 * Kerangka hasil Cari: baris jumlah hasil lalu baris lagu. Padding dan jarak sama dengan `ResultsBody`
 * (jumlah hasil bodySmall, tepi 16dp, tanpa jarak atas tambahan) supaya tidak ada loncatan saat isi muncul.
 */
@Composable
fun SearchResultsSkeleton(modifier: Modifier = Modifier) {
    ProvideShimmer {
        Column(
            modifier = modifier
                .fillMaxSize()
                .semantics { contentDescription = t("Memuat") },
        ) {
            SkeletonText(
                MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp),
                widths = listOf(0.24f),
            )
            repeat(12) { SongRowSkeleton(it) }
        }
    }
}

// ------------------------------------------------------------------ lirik

private val LyricWidths = listOf(
    listOf(0.82f), listOf(0.6f), listOf(0.92f, 0.45f), listOf(0.7f), listOf(0.86f), listOf(0.52f, 0.3f),
)
private val LyricStyle = TextStyle(fontSize = 30.sp, lineHeight = 38.sp)

/**
 * Baris-baris lirik palsu berwarna putih transparan, cocok di atas latar cover yang gelap.
 * Ukuran dan jaraknya meniru baris lirik asli (huruf 30sp, jarak atas-bawah 11dp, tepi 24dp), dan ada baris yang
 * turun ke baris kedua seperti lirik panjang.
 */
@Composable
fun LyricsSkeleton(modifier: Modifier = Modifier) {
    ProvideShimmer {
        Column(
            modifier = modifier
                .fillMaxSize()
                .clipToBounds()
                .padding(horizontal = 24.dp)
                .semantics { contentDescription = t("Mencari lirik") },
            verticalArrangement = Arrangement.Center,
        ) {
            LyricWidths.forEach { widths ->
                SkeletonText(
                    style = LyricStyle,
                    modifier = Modifier.padding(vertical = 11.dp),
                    widths = widths,
                    color = Color.White,
                )
            }
        }
    }
}
