package app.tunes.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import app.tunes.innertube.SongItem

internal enum class PosterLayout { Sebar, Rapi, Tumpuk }

/** [ratio] = lebar / tinggi poster. */
internal enum class PosterFormat(val ratio: Float) { Story(9f / 16f), Feed(4f / 5f), Square(1f) }

internal enum class PosterBg { Black, Dark, White, Cover, Gradient }

internal enum class CardStyle { Glass, Solid, Gradient }

/** Lebar awal kartu (persen dari lebar poster 9:16; ukuran kartu tetap sama di semua format). */
internal const val CARD_W = 36f

/** Penempatan awal satu kartu: x, y dalam persen poster; rotasi dalam derajat; w dalam persen. */
internal data class CardPlace(val x: Float, val y: Float, val rz: Float, val rx: Float, val ry: Float, val w: Float = CARD_W)

/** Satu kartu lagu di poster. Semua nilai bisa diubah dari panel Kartu dan gestur (r66). */
internal class PosterCard(val song: SongItem) {
    var x by mutableFloatStateOf(0f)
    var y by mutableFloatStateOf(0f)
    var w by mutableFloatStateOf(CARD_W)
    /** Ukuran minimum = ukuran awal menurut tata letak yang dipilih. */
    var w0 by mutableFloatStateOf(CARD_W)
    var rz by mutableFloatStateOf(0f)
    var rx by mutableFloatStateOf(0f)
    var ry by mutableFloatStateOf(0f)
    /** null = warna dari cover ([autoColor]). */
    var color by mutableStateOf<Color?>(null)
    var autoColor by mutableStateOf(Color(0xFF3A3A40))
    var style by mutableStateOf(CardStyle.Glass)
    var opacity by mutableIntStateOf(70)
    var corner by mutableIntStateOf(17)
    var showProgress by mutableStateOf(true)
    var showControls by mutableStateOf(true)

    /** Ukuran terukur (px, sebelum rotasi); dipakai untuk posisi handle putar/ukuran. */
    var wPx by mutableFloatStateOf(0f)
    var hPx by mutableFloatStateOf(0f)

    val tint: Color get() = color ?: autoColor

    fun place(p: CardPlace) {
        x = p.x; y = p.y; w = p.w; w0 = p.w; rz = p.rz; rx = p.rx; ry = p.ry
    }
}

/** Tata letak awal kartu untuk [n] lagu (1..5), sama dengan preview. */
internal fun posterPlaces(layout: PosterLayout, n: Int): List<CardPlace> = when (layout) {
    PosterLayout.Sebar -> when (n) {
        1 -> listOf(f(32, 34, -4, 10))
        2 -> listOf(f(6, 14, -5, 12), f(58, 46, 5, -12))
        3 -> listOf(f(5, 10, -5, 12), f(59, 32, 5, -12), f(8, 60, -4, 10))
        4 -> listOf(f(4, 10, -5, 12), f(60, 8, 5, -12), f(5, 54, -4, 10), f(61, 56, 5, -10))
        else -> listOf(f(3, 8, -5, 12), f(61, 5, 5, -14), f(32, 30, 0, 0), f(3, 62, -5, 10), f(61, 63, 5, -10))
    }.map { it.copy(rx = 6f) }
    PosterLayout.Rapi -> when (n) {
        1 -> listOf(f(32, 34))
        2 -> listOf(f(32, 12), f(32, 50))
        3 -> listOf(f(8, 10), f(56, 10), f(32, 46))
        4 -> listOf(f(8, 12), f(56, 12), f(8, 48), f(56, 48))
        else -> listOf(f(6, 6), f(58, 6), f(6, 34), f(58, 34), f(32, 63))
    }
    PosterLayout.Tumpuk -> List(n) { i ->
        CardPlace(if (i % 2 == 1) 46f else 12f, 6f + i * minOf(17f, 66f / n), if (i % 2 == 1) 4f else -4f, 0f, 0f)
    }
}

private fun f(x: Int, y: Int, rz: Int = 0, ry: Int = 0) = CardPlace(x.toFloat(), y.toFloat(), rz.toFloat(), 0f, ry.toFloat())

/**
 * Status alur "Buat poster" (dibuka dari menu lirik). Disimpan di luar halaman supaya tombol kembali
 * milik dialog bisa memundurkan langkah: 0 = Pilih lagu, 1 = Buat poster.
 */
internal class PosterState {
    var step by mutableIntStateOf(0)
    val picked = mutableStateListOf<SongItem>()

    var layout by mutableStateOf(PosterLayout.Sebar)
    var format by mutableStateOf(PosterFormat.Story)
    var bg by mutableStateOf(PosterBg.Black)
    var grain by mutableIntStateOf(10)
    /** Tab panel: 0 Poster, 1 Kartu, 2 Foto. */
    var tab by mutableIntStateOf(0)
    val cards = mutableStateListOf<PosterCard>()
    /** Kartu yang dipilih (tab Kartu). */
    var sel by mutableStateOf<PosterCard?>(null)
    /** Foto opsional (tab Foto); [selPhoto] = foto yang sedang dipilih, bukan kartu. [busy] = sedang memotong latar. */
    var photo by mutableStateOf<PosterPhoto?>(null)
    var selPhoto by mutableStateOf(false)
    var busy by mutableStateOf(false)
    /** Mode geser: false = Pindah, true = Miring 3D. */
    var tilt by mutableStateOf(false)

    /** Susun kartu dari lagu terpilih; kartu yang sudah ada dipertahankan (posisi dan gayanya tidak hilang). */
    fun buildCards() {
        val old = cards.toList()
        val places = posterPlaces(layout, picked.size)
        cards.clear()
        picked.forEachIndexed { i, s ->
            cards.add(old.firstOrNull { it.song.videoId == s.videoId } ?: PosterCard(s).also { it.place(places[i]) })
        }
        if (sel !in cards) sel = cards.firstOrNull()
    }

    /** Ganti tata letak: semua kartu kembali ke posisi awal layout baru (ukuran minimum ikut berubah). */
    fun applyLayout(l: PosterLayout) {
        layout = l
        val places = posterPlaces(l, cards.size)
        cards.forEachIndexed { i, c -> c.place(places[i]) }
    }
}
