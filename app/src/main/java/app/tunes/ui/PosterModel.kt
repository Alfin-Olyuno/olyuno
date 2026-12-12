package app.tunes.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import app.tunes.innertube.SongItem

internal enum class PosterLayout { Sebar, Rapi }

/** [ratio] = lebar / tinggi poster. */
internal enum class PosterFormat(val ratio: Float) { Story(9f / 16f), Feed(4f / 5f), Square(1f) }

internal enum class PosterBg { Black, Dark, White, Cover }

internal enum class CardStyle { Glass, Solid }

/** Lebar awal kartu (persen dari lebar poster 9:16; ukuran kartu tetap sama di semua format). */
internal const val CARD_W = 36f

/** Kartu poster diperkecil ke 85% dari ukuran awal (r131, sebelumnya 75%); pusat kartu tetap di tempat yang sama. */
internal const val CARD_SCALE = 0.85f

/** Penempatan awal satu kartu: x, y dalam persen poster; rotasi dalam derajat; w dalam persen. */
internal data class CardPlace(val x: Float, val y: Float, val rz: Float, val rx: Float, val ry: Float, val w: Float = CARD_W)

/** Satu kartu lagu di poster. Semua nilai bisa diubah dari panel Kartu dan gestur (r66). */
internal class PosterCard(val song: SongItem) {
    var x by mutableFloatStateOf(0f)
    var y by mutableFloatStateOf(0f)
    var w by mutableFloatStateOf(CARD_W)
    /** Ukuran minimum = ukuran awal menurut tata letak yang dipilih; kartu tidak bisa dikecilkan dari ini (r131). */
    var w0 by mutableFloatStateOf(CARD_W)
    var rz by mutableFloatStateOf(0f)
    var rx by mutableFloatStateOf(0f)
    var ry by mutableFloatStateOf(0f)
    /** null = warna dari cover ([autoColor]). */
    var color by mutableStateOf<Color?>(null)
    var autoColor by mutableStateOf(Color(0xFF3A3A40))
    var style by mutableStateOf(CardStyle.Glass)
    var opacity by mutableIntStateOf(70)
    var corner by mutableIntStateOf(22)
    var showProgress by mutableStateOf(true)
    var showControls by mutableStateOf(true)
    /** Ikon hati di sebelah kanan nama artis. */
    var showHeart by mutableStateOf(true)
    /** Tampilan realistis: kilap, tepi bercahaya, dan titik terang di kanan atas. */
    var shine by mutableStateOf(true)
    /** Kartu melayang naik turun pelan (r90), tampil di editor dan masuk ke video Foto live. */
    var bob by mutableStateOf(true)
    /** Cahaya menyapu dan kekuatan bayangan 0..100. Watermark Olyuno selalu tampil di kartu (tanpa pengaturan). */
    var light by mutableStateOf(true)
    var shadowAmt by mutableIntStateOf(50)

    /** Ukuran terukur (px, sebelum rotasi); dipakai untuk posisi handle putar/ukuran. */
    var wPx by mutableFloatStateOf(0f)
    var hPx by mutableFloatStateOf(0f)

    val tint: Color get() = color ?: autoColor

    fun place(p: CardPlace) {
        x = p.x; y = p.y; w = p.w; w0 = p.w; rz = p.rz; rx = p.rx; ry = p.ry
    }
}

/** Tata letak awal kartu untuk [n] lagu (1..5), sama dengan preview. */
internal fun posterPlaces(layout: PosterLayout, n: Int, format: PosterFormat): List<CardPlace> =
    shrinkPlaces(if (format == PosterFormat.Story) storyPlaces(layout, n) else gridPlaces(layout, n, format.ratio), format.ratio)

/** Kecilkan kartu ke [CARD_SCALE] dengan pusat tetap. Satuan tinggi poster = 1; lebar kartu = 9/16 * w/100, tinggi kartu ≈ 1,5 x lebar (r86). */
private fun shrinkPlaces(list: List<CardPlace>, ratio: Float): List<CardPlace> = list.map { p ->
    val w2 = p.w * CARD_SCALE
    val dw = 9f / 16f * (p.w - w2) / 100f
    p.copy(x = p.x + dw / 2f / ratio * 100f, y = p.y + dw * 1.5f / 2f * 100f, w = w2)
}

/** 4:5 dan 1:1: kartu disusun per baris supaya mengisi kanvas yang lebih lebar. */
private fun gridPlaces(layout: PosterLayout, n: Int, ratio: Float): List<CardPlace> {
    val rows = when (n) { 1 -> listOf(1); 2 -> listOf(2); 3 -> if (ratio < 1f) listOf(2, 1) else listOf(3); 4 -> listOf(2, 2); else -> listOf(3, 2) }
    val cols = rows.max()
    // Semua ukuran dalam satuan tinggi poster.
    val cw = minOf(ratio * 0.84f / cols, 0.66f / rows.size, if (n == 1) ratio * 0.6f else 0.36f)
    val ch = cw * 1.5f
    val gx = (ratio - cols * cw) / (cols + 1)
    val gy = (0.95f - rows.size * ch) / (rows.size + 1)
    val out = ArrayList<CardPlace>(n)
    rows.forEachIndexed { row, k ->
        val left = (ratio - k * cw - (k - 1) * gx) / 2f
        repeat(k) { j ->
            val scatter = layout == PosterLayout.Sebar
            val d = if (out.size % 2 == 1) 1f else -1f
            out.add(
                CardPlace(
                    x = (left + j * (cw + gx)) / ratio * 100f,
                    y = (gy + row * (ch + gy) + if (scatter && n > 1) d * 0.012f else 0f) * 100f,
                    rz = if (!scatter) 0f else when {
                        k > 1 && j < (k - 1) / 2f -> 4f
                        k > 1 && j > (k - 1) / 2f -> -4f
                        else -> d * 4f
                    },
                    rx = if (scatter) 6f else 3f,
                    // r216: arah miring dibalik. Kartu kiri menghadap ke kiri, kartu kanan ke kanan; yang di tengah lurus.
                    ry = if (k > 1) when {
                        j < (k - 1) / 2f -> if (scatter) 12f else 6f
                        j > (k - 1) / 2f -> if (scatter) -12f else -6f
                        else -> 0f
                    } else 0f,
                    w = cw / (9f / 16f) * 100f,
                ),
            )
        }
    }
    return out
}

private fun storyPlaces(layout: PosterLayout, n: Int): List<CardPlace> = when (layout) {
    // Urutan lagu: 1 kiri atas, 2 kanan atas, 3 kiri bawah, 4 kanan bawah, 5 tengah (digambar paling atas, menimpa sudut kartu lain).
    // Tengah lurus; empat sudut miring ringan, sisi kiri menghadap kiri dan sisi kanan menghadap kanan (r216).
    PosterLayout.Sebar -> when (n) {
        1 -> listOf(f(32, 28))
        2 -> listOf(f(5, 12, 4, 12), f(59, 46, -5, -12))
        3 -> listOf(f(4, 9, 4, 12), f(61, 7, -5, -12), f(32, 50))
        4 -> listOf(f(4, 9, 4, 12), f(61, 7, -5, -12), f(3, 58, 6, 12), f(63, 53, -5, -12))
        else -> listOf(f(4, 9, 4, 12), f(61, 7, -5, -12), f(3, 58, 6, 12), f(63, 53, -5, -12), f(32, 28))
    }.map { it.copy(rx = if (it.ry == 0f) 3f else 6f) }
    PosterLayout.Rapi -> when (n) {
        1 -> listOf(f(32, 34))
        2 -> listOf(f(32, 12), f(32, 50))
        3 -> listOf(f(8, 8, 0, 8), f(56, 8, 0, -8), f(32, 48))
        4 -> listOf(f(8, 10, 0, 8), f(56, 10, 0, -8), f(8, 50, 0, 8), f(56, 50, 0, -8))
        else -> listOf(f(6, 5, 0, 8), f(58, 5, 0, -8), f(6, 59, 0, 8), f(58, 59, 0, -8), f(32, 32))
    }.map { it.copy(rx = 3f) }
}

private fun f(x: Int, y: Int, rz: Int = 0, ry: Int = 0) = CardPlace(x.toFloat(), y.toFloat(), rz.toFloat(), 0f, ry.toFloat())

/**
 * Status alur "Buat poster" (dibuka dari menu lirik). Disimpan di luar halaman supaya tombol kembali
 * milik dialog bisa memundurkan langkah: 0 = Pilih lagu, 1 = Buat poster.
 */
internal class PosterState {
    /** -1 = halaman Poster (daftar), 0 = Pilih lagu, 1 = Buat poster (editor). */
    var step by mutableIntStateOf(-1)
    /** Poster yang sedang dibuka penuh dari halaman Poster (null = tidak ada); tombol kembali menutupnya dulu. */
    var viewing by mutableStateOf<SavedPoster?>(null)
    val picked = mutableStateListOf<SongItem>()

    var layout by mutableStateOf(PosterLayout.Sebar)
    var format by mutableStateOf(PosterFormat.Story)
    var bg by mutableStateOf(PosterBg.Cover)
    var grain by mutableIntStateOf(6)
    /** Tab panel: 0 Poster (termasuk foto), 1 Kartu. */
    var tab by mutableIntStateOf(0)
    val cards = mutableStateListOf<PosterCard>()
    /** Kartu yang dipilih (tab Kartu). */
    var sel by mutableStateOf<PosterCard?>(null)
    /** Foto opsional (tab Foto); [selPhoto] = foto yang sedang dipilih, bukan kartu. [busy] = sedang memotong latar. */
    var photo by mutableStateOf<PosterPhoto?>(null)
    var selPhoto by mutableStateOf(false)
    /** Putar 3D pelan (editor dan Foto live): nyala/mati dan kekuatannya 0..100. */
    var sway by mutableStateOf(true)
    var swayStr by mutableIntStateOf(50)
    /** Animasi di editor (cahaya, naik turun, putar 3D). Mati = pratinjau diam. */
    var animate by mutableStateOf(true)
    var busy by mutableStateOf(false)
    /** Mode geser: false = Pindah, true = Miring 3D. */
    var tilt by mutableStateOf(false)

    /** Kosongkan hasil buatan sebelumnya supaya poster baru mulai dari awal (dipakai setelah simpan/bagikan dan saat Buat poster). */
    fun reset() {
        picked.clear()
        cards.clear()
        sel = null
        photo = null
        selPhoto = false
        sway = true
        swayStr = 50
        animate = true
        busy = false
        layout = PosterLayout.Sebar
        format = PosterFormat.Story
        bg = PosterBg.Cover
        grain = 6
        tab = 0
        tilt = false
    }

    /** Susun kartu dari lagu terpilih; kartu yang sudah ada dipertahankan (posisi dan gayanya tidak hilang). */
    fun buildCards() {
        val old = cards.toList()
        val places = posterPlaces(layout, picked.size, format)
        cards.clear()
        picked.forEachIndexed { i, s ->
            cards.add(old.firstOrNull { it.song.videoId == s.videoId } ?: PosterCard(s).also { it.place(places[i]) })
        }
        if (sel !in cards) sel = cards.firstOrNull()
    }

    /** Ganti rasio: posisi, ukuran, dan kemiringan kartu disusun ulang; gaya dan warna tetap. */
    fun applyFormat(f: PosterFormat) {
        if (f == format) return
        format = f
        applyLayout(layout)
    }

    /** Ganti tata letak: semua kartu kembali ke posisi awal layout baru (ukuran minimum ikut berubah). */
    fun applyLayout(l: PosterLayout) {
        layout = l
        val places = posterPlaces(l, cards.size, format)
        cards.forEachIndexed { i, c -> c.place(places[i]) }
    }
}
