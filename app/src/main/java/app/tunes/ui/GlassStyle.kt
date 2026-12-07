package app.tunes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em

/*
 * Tampilan gaya Kaca untuk kartu, chip, kolom cari, dan teks judul. Semua fungsi di sini
 * HANYA berbeda dari gaya Biasa kalau LocalGlass.enabled; di gaya Biasa hasilnya sama seperti semula.
 * Kaca di sini tanpa blur: gradasi tembus, tepi terang tipis, dan bayangan lembut.
 */

/** Wadah kaca: gradasi atas-bawah, tepi terang tipis, bayangan lembut. Gaya Biasa: [solid] (+ garis tipis kalau [plainBorder]). */
@Composable
fun Modifier.glassCard(
    shape: Shape,
    solid: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    plainBorder: Boolean = false,
): Modifier {
    val scheme = MaterialTheme.colorScheme
    if (!LocalGlass.current.enabled) {
        val m = this.clip(shape).background(solid)
        return if (plainBorder) m.border(1.dp, scheme.outlineVariant.copy(alpha = 0.7f), shape) else m
    }
    val light = glassIsLight()
    val top = if (light) Color.White.copy(alpha = 0.96f) else Color.White.copy(alpha = 0.13f)
    val bottom = if (light) Color.White.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.05f)
    val edgeTop = if (light) Color.White else Color.White.copy(alpha = 0.22f)
    val edgeBottom = if (light) Color.Black.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.06f)
    return this
        .shadow(
            elevation = 6.dp, shape = shape, clip = false,
            ambientColor = Color.Black.copy(alpha = if (light) 0.08f else 0.4f),
            spotColor = Color.Black.copy(alpha = if (light) 0.10f else 0.5f),
        )
        .clip(shape)
        .background(Brush.verticalGradient(listOf(top, bottom)))
        .border(1.dp, Brush.verticalGradient(listOf(edgeTop, edgeBottom)), shape)
}

/** Chip / tombol: terpilih = warna utama dengan kilau tipis di atas (Kaca) atau warna utama datar (Biasa); tidak terpilih = [glassCard]. */
@Composable
fun Modifier.glassChip(shape: Shape, selected: Boolean, plainBorder: Boolean = false): Modifier {
    val scheme = MaterialTheme.colorScheme
    if (!selected) return this.glassCard(shape, scheme.surfaceContainerHigh, plainBorder)
    if (!LocalGlass.current.enabled) return this.clip(shape).background(scheme.primary)
    return this
        .clip(shape)
        .background(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(scheme.primary, Color.White, 0.18f), scheme.primary)))
}

/** Judul bagian: Kaca = 20sp tebal rapat; Biasa = [base] apa adanya. */
@Composable
fun glassSectionStyle(base: TextStyle = MaterialTheme.typography.titleMedium): TextStyle =
    if (LocalGlass.current.enabled) base.copy(fontSize = androidx.compose.ui.unit.TextUnit(20f, androidx.compose.ui.unit.TextUnitType.Sp), fontWeight = FontWeight.Bold, letterSpacing = (-0.02f).em) else base

/** Judul halaman besar (Beranda, Koleksi): Kaca = tebal dan rapat. */
@Composable
fun glassPageTitleStyle(base: TextStyle): TextStyle =
    if (LocalGlass.current.enabled) base.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.03f).em) else base

/** Warna link kecil ("Lihat semua", "Hapus semua"): Kaca = teks utama agak pudar; Biasa = abu-abu seperti semula. */
@Composable
fun glassLinkColor(): Color =
    if (LocalGlass.current.enabled) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f) else MaterialTheme.colorScheme.onSurfaceVariant
