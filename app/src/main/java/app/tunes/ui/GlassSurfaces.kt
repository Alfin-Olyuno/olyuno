package app.tunes.ui

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp

/*
 * Gaya Kaca untuk permukaan yang tampil di jendela sendiri (menu titik tiga, dialog, bottom sheet) dan
 * kartu menu. Gaya Biasa: semua fungsi di sini mengembalikan warna solid yang sama seperti semula.
 *
 * Dialog dan bottom sheet TIDAK mengaburkan isi di belakangnya: latarnya digelapkan sedikit (dim) seperti
 * aplikasi lain. Karena tidak ada blur di belakang wadah, wadah gaya Kaca dibuat hampir solid.
 */

/** Warna gelap tipis di belakang bottom sheet (scrim). */
val ModalScrim: Color = Color.Black.copy(alpha = 0.5f)

/** Sudut atas bottom sheet: sedikit lebih besar dari dialog supaya terasa lebih lembut. */
val ModalSheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/** Pegangan tarik bottom sheet: pil tipis, warnanya mengikuti warna teks sheet. */
@Composable
fun ModalDragHandle() {
    Box(
        Modifier
            .padding(top = 12.dp, bottom = 8.dp)
            .size(width = 40.dp, height = 4.dp)
            .clip(CircleShape)
            .background(LocalContentColor.current.copy(alpha = 0.32f)),
    )
}

/**
 * Latar baris pilihan di dalam modal: kapsul bersudut 16dp; yang terpilih diberi rona warna utama tipis,
 * supaya pilihan aktif terlihat jelas tanpa hanya bergantung pada radio.
 */
@Composable
fun Modifier.modalOption(selected: Boolean, onClick: () -> Unit): Modifier {
    val tint by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent,
        animationSpec = if (LocalSmoothAnim.current) tween(180) else snap(),
        label = "modalOption",
    )
    return this
        .softClickable(pressedScale = 0.97f, shape = RoundedCornerShape(16.dp), onClick = onClick)
        .clip(RoundedCornerShape(16.dp))
        .background(tint)
}

/** Kepekatan gelap latar di belakang dialog (0..1). */
private const val DIALOG_DIM = 0.5f

/** Kepekatan kaca (0..1). Tinggi = hampir tidak tembus, jadi gambar di belakang bilah tidak terlihat jelas. */
const val GLASS_ALPHA = 0.86f

/** Kepekatan kaca khusus bilah tab & pemutar mini: sedikit lebih tembus dari [GLASS_ALPHA]; cukup pekat supaya warna isi di belakang tidak menempel. */
const val BAR_GLASS_ALPHA = 0.99f

/** true kalau tema sedang terang (latar terang): kaca dibuat putih. Di tema gelap kaca tetap gelap. */
@Composable
fun glassIsLight(): Boolean = MaterialTheme.colorScheme.background.luminance() > 0.5f

/**
 * Warna dasar kaca: putih di tema terang, [solid] (permukaan gelap tema) di tema gelap.
 * Dipakai bilah tab, pemutar mini, dan kartu agar semua bagian kaca seragam.
 */
@Composable
fun glassBase(solid: Color): Color = if (glassIsLight()) Color.White else solid

/**
 * Warna wadah: [solid] untuk gaya Biasa; gaya Kaca = putih (tema terang) / [solid] (tema gelap) yang
 * hanya sedikit tembus. [blurAlpha] dan [plainAlpha] dipertahankan demi kompatibilitas pemanggil;
 * kepekatan kaca sekarang selalu [GLASS_ALPHA] ke atas.
 */
@Composable
fun glassContainer(solid: Color, blurAlpha: Float = 0.80f, plainAlpha: Float = 0.94f): Color {
    if (!LocalGlass.current.enabled) return solid
    val base = if (glassIsLight()) lerp(solid, Color.White, 0.75f) else solid
    return base.copy(alpha = maxOf(plainAlpha, 0.95f))
}

/**
 * Warna wadah untuk jendela sendiri (dialog, bottom sheet, menu titik tiga): selalu SOLID (tidak tembus), supaya teks
 * dan isi halaman di belakangnya tidak terlihat menembus kartu. Warna dasarnya sama seperti [glassContainer].
 */
@Composable
fun windowContainer(solid: Color): Color {
    val base = if (LocalGlass.current.enabled && glassIsLight()) lerp(solid, Color.White, 0.75f) else solid
    return base.copy(alpha = 1f)
}

/** Warna asli tema: hitam #000 di mode Hitam, putih #FFF di mode Putih; null di Kustom dan Ikuti sistem. */
@Composable
fun pureColor(): Color? {
    val context = androidx.compose.ui.platform.LocalContext.current
    val appearance = androidx.compose.runtime.remember(context) { (context.applicationContext as app.tunes.OlyunoApp).container.appearance }
    val mode by appearance.mode.collectAsState()
    return when (mode) {
        app.tunes.data.ColorMode.Dark -> Color.Black
        app.tunes.data.ColorMode.Light -> Color.White
        else -> null
    }
}

/** Warna outline tipis untuk elemen berwarna asli ([pureColor]); null kalau tema bukan Hitam atau Putih. */
@Composable
fun pureEdgeColor(): Color? = pureColor()?.let { if (it == Color.Black) Color.White.copy(alpha = 0.2f) else Color.Black.copy(alpha = 0.18f) }

/** Kartu kecil (chip genre dan suasana): warna asli + outline di Hitam dan Putih, selain itu [glassCard] seperti biasa. */
@Composable
fun Modifier.pureOrGlassCard(shape: androidx.compose.ui.graphics.Shape): Modifier {
    val pure = pureColor()
    return if (pure != null) this.clip(shape).background(pure).pureEdge(shape) else this.glassCard(shape)
}

/** Outline 1dp mengikuti [shape] untuk elemen berwarna asli; tidak berbuat apa-apa di tema lain. */
@Composable
fun Modifier.pureEdge(shape: androidx.compose.ui.graphics.Shape): Modifier =
    pureEdgeColor()?.let { this.border(1.dp, it, shape) } ?: this

/**
 * Warna sheet, modal, dan menu di tampilan gelap: tetap warna klasik (abu #1C1C1C di Hitam, turunan latar di Kustom),
 * bukan Arang Lembut yang dipakai kartu halaman. Tampilan terang memakai [solid] seperti biasa.
 */
@Composable
fun modalSurface(solid: Color, step: Float = 0.17f): Color {
    pureColor()?.let { return it }
    val cs = MaterialTheme.colorScheme
    if (cs.background.luminance() >= 0.5f) return windowContainer(solid)
    val context = androidx.compose.ui.platform.LocalContext.current
    val appearance = androidx.compose.runtime.remember(context) { (context.applicationContext as app.tunes.OlyunoApp).container.appearance }
    val mode by appearance.mode.collectAsState()
    val classic = if (mode == app.tunes.data.ColorMode.Custom) lerp(cs.background, Color.White, step) else Color(0xFF1C1C1C)
    return windowContainer(classic)
}

/** Warna menu titik tiga: solid, sama dengan bawaan Material (gaya Kaca hanya memutihkan di tema terang). */
@Composable
fun glassMenuColor(): Color = modalSurface(MaterialTheme.colorScheme.surfaceContainer, 0.12f)

/** Tanpa garis tepi pada menu / kartu hanya di gaya Kaca (menegaskan tepi kaca); null di gaya Biasa. */
@Composable
fun glassEdge(): BorderStroke? =
    pureEdgeColor()?.let { BorderStroke(1.dp, it) } // outline hanya di tema Hitam dan Putih

/**
 * Panggil di dalam isi dialog: menggelapkan isi di belakang jendela dialog (tanpa blur).
 * Bottom sheet tidak perlu ini: sheet memakai scrim-nya sendiri ([ModalScrim]).
 */
@Composable
fun DialogDim() {
    val view = LocalView.current
    LaunchedEffect(view) {
        runCatching {
            val root = view.rootView
            val lp = root.layoutParams as? WindowManager.LayoutParams ?: return@runCatching
            lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_DIM_BEHIND
            lp.dimAmount = DIALOG_DIM
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                lp.flags = lp.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
                lp.blurBehindRadius = 0
            }
            view.context.getSystemService(WindowManager::class.java).updateViewLayout(root, lp)
        }
    }
}
