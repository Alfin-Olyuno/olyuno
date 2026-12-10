package app.tunes.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.Display
import android.view.Window
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import app.tunes.OlyunoApp
import app.tunes.data.ColorMode
import app.tunes.data.UiStyle
import app.tunes.ui.GlassConfig
import app.tunes.ui.LocalGlass
import app.tunes.ui.LocalShimmerLevel
import app.tunes.ui.LocalSmoothAnim
import app.tunes.ui.LocalTopTint
import androidx.compose.runtime.CompositionLocalProvider

/**
 * Palet Olyuno: hitam & putih netral, tanpa semburat warna (bukan warna wallpaper).
 * Gelap = latar hitam pekat, permukaan dan aksen abu netral (Arang Lembut), tanpa putih murni. Terang = latar putih bersih, aksen hitam.
 * Permukaan bertingkat gaya iOS: halaman -> kartu/sheet (Low, Container, High) -> isi di dalamnya (surfaceVariant, Highest).
 * Tiap lapis bersarang naik satu langkah, jadi tidak ada yang sama warnanya dengan wadahnya.
 */
/** Teks utama dan aksen tampilan gelap: abu terang lembut, bukan putih murni. */
internal val OlyunoSoftInk = Color(0xFFE4E4E4)
internal val OlyunoSoftAccent = Color(0xFFBDBDBD)
private val SoftActive = Color(0xFF3A3A3A)

private val DarkScheme = darkColorScheme(
    primary = OlyunoSoftAccent,
    onPrimary = Color(0xFF141414),
    primaryContainer = SoftActive,
    onPrimaryContainer = Color(0xFFECECEC),
    secondary = Color(0xFFA8A8A8),
    onSecondary = Color(0xFF141414),
    secondaryContainer = SoftActive,
    onSecondaryContainer = Color(0xFFECECEC),
    tertiary = Color(0xFFA8A8A8),
    onTertiary = Color(0xFF141414),
    tertiaryContainer = SoftActive,
    onTertiaryContainer = Color(0xFFECECEC),
    background = Color(0xFF000000),
    onBackground = OlyunoSoftInk,
    surface = Color(0xFF000000),
    onSurface = OlyunoSoftInk,
    surfaceVariant = Color(0xFF242424),
    onSurfaceVariant = Color(0xFF8C8C8C),
    surfaceTint = OlyunoSoftAccent,
    inverseSurface = OlyunoSoftInk,
    inverseOnSurface = Color(0xFF141414),
    inversePrimary = SoftActive,
    outline = Color(0xFF555555),
    outlineVariant = Color(0xFF303030),
    surfaceDim = Color(0xFF000000),
    surfaceBright = Color(0xFF2E2E2E),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF181818),
    surfaceContainer = Color(0xFF181818),
    surfaceContainerHigh = Color(0xFF181818),
    surfaceContainerHighest = Color(0xFF242424),
)

/**
 * Tampilan gelap "Arang Lembut": permukaan (kartu, menu, sheet) selalu abu netral, tanpa semburat warna latar,
 * dan dihitung dari kecerahan [bg] supaya selalu lebih terang dari latar (tidak menyatu), apa pun warna latarnya.
 */
private fun ColorScheme.softOn(bg: Color): ColorScheme {
    val g = bg.red * 0.2126f + bg.green * 0.7152f + bg.blue * 0.0722f
    fun gray(d: Float): Color { val v = (g + d).coerceIn(0f, 1f); return Color(v, v, v) }
    val low = gray(0.094f)
    val high = gray(0.141f)
    return copy(
        background = bg,
        surface = bg,
        surfaceDim = bg,
        surfaceContainerLowest = bg,
        surfaceContainerLow = low,
        surfaceContainer = low,
        surfaceContainerHigh = low,
        surfaceContainerHighest = high,
        surfaceVariant = high,
        surfaceBright = gray(0.18f),
        outlineVariant = gray(0.19f),
    )
}

private val LightScheme = lightColorScheme(
    primary = Color(0xFF000000),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE0E0E0),
    onPrimaryContainer = Color(0xFF000000),
    secondary = Color(0xFF000000),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0E0E0),
    onSecondaryContainer = Color(0xFF000000),
    tertiary = Color(0xFF000000),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE0E0E0),
    onTertiaryContainer = Color(0xFF000000),
    background = Color(0xFFF2F2F2),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFF2F2F2),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFF2F2F2),
    onSurfaceVariant = Color(0xFF5E5E5E),
    surfaceTint = Color(0xFF000000),
    inverseSurface = Color(0xFF000000),
    inverseOnSurface = Color(0xFFFFFFFF),
    inversePrimary = Color(0xFFFFFFFF),
    outline = Color(0xFF8C8C8C),
    outlineVariant = Color(0xFFC6C6C6),
    surfaceDim = Color(0xFFF2F2F2),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFE5E5E5),
)

/** Sudut seragam dan tidak berlebihan (menu, snackbar, kartu, dialog, dll). */
private val OlyunoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val Ink = Color(0xFF000000)
private val Paper = Color(0xFFFFFFFF)

/**
 * Mengganti warna latar skema dengan [bg]; permukaan kartu / menu / sheet diturunkan dari [bg]
 * (digeser ke putih kalau latarnya gelap, ke hitam kalau terang) supaya tetap terbaca bertingkat.
 * Warna aksen (primary dll) tetap dari skema dasar.
 */
private fun ColorScheme.withBackground(
    bg: Color,
    onBg: Color,
    dark: Boolean,
    toward: Color = if (dark) Color.White else Color.Black,
    strength: Float = 1f,
): ColorScheme {
    fun step(f: Float) = lerp(bg, toward, f * strength)
    return copy(
        background = bg,
        onBackground = onBg,
        surface = bg,
        onSurface = onBg,
        surfaceVariant = step(0.10f),
        surfaceDim = bg,
        surfaceBright = step(0.16f),
        surfaceContainerLowest = bg,
        surfaceContainerLow = step(0.04f),
        surfaceContainer = step(0.07f),
        surfaceContainerHigh = step(0.10f),
        surfaceContainerHighest = step(0.13f),
    )
}


private fun contrast(a: Color, b: Color): Float {
    val l1 = a.luminance()
    val l2 = b.luminance()
    return (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
}

/** Menggeser [c] ke putih (latar gelap) / hitam (latar terang) sampai kontrasnya ke [bg] cukup untuk komponen UI. */
private fun ensureContrast(c: Color, bg: Color, dark: Boolean, min: Float = 3.5f): Color {
    var out = c
    val toward = if (dark) Color.White else Color.Black
    var i = 0
    while (contrast(out, bg) < min && i < 12) {
        out = lerp(out, toward, 0.12f)
        i++
    }
    return out
}

/** Warna teks yang paling terbaca di atas [bg]. */
private fun readableOn(bg: Color): Color = if (contrast(bg, Paper) >= contrast(bg, Ink)) Paper else Ink

/** Aksen selaras latar: warna sama dengan latar (kalau berwarna), cukup terang / gelap supaya kontras. */
private fun accentFor(bg: Color, dark: Boolean, fallback: Color, override: Color? = null): Color {
    if (override != null) return ensureContrast(override, bg, dark, min = 3.5f)
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(bg.toArgb(), hsv)
    val raw = if (hsv[1] < 0.15f) fallback
    else if (dark) Color.hsv(hsv[0], 0.45f, 0.95f)
    else Color.hsv(hsv[0], 0.85f, 0.42f)
    return ensureContrast(raw, bg, dark, min = 4.5f)
}

/**
 * Untuk mode Hitam dan Kustom: aksen, tombol, penanda tab terpilih, toggle, teks abu-abu, garis, dan
 * snackbar ikut diturunkan dari latar yang dipilih (bukan warna wallpaper), dengan kontras teks dijaga.
 */
private fun ColorScheme.tunedTo(bg: Color, onBg: Color, dark: Boolean, accentFallback: Color, accentOverride: Color? = null): ColorScheme {
    val accent = accentFor(bg, dark, accentFallback, accentOverride)
    val onAccent = readableOn(accent)
    val container = lerp(bg, accent, if (dark) 0.30f else 0.22f)
    val onContainer = readableOn(container)
    val secondary = ensureContrast(lerp(accent, onBg, 0.35f), bg, dark, min = 4.5f)
    return copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = container,
        onPrimaryContainer = onContainer,
        secondary = secondary,
        onSecondary = readableOn(secondary),
        secondaryContainer = container,
        onSecondaryContainer = onContainer,
        tertiary = secondary,
        onTertiary = readableOn(secondary),
        tertiaryContainer = container,
        onTertiaryContainer = onContainer,
        surfaceTint = accent,
        onSurfaceVariant = ensureContrast(lerp(onBg, bg, 0.22f), bg, dark, min = 6f),
        outline = ensureContrast(lerp(onBg, bg, 0.50f), bg, dark, min = 3f),
        outlineVariant = lerp(onBg, bg, 0.68f),
        inverseSurface = onBg,
        inverseOnSurface = bg,
        inversePrimary = accent,
    )
}

/**
 * Untuk mode Ikuti sistem / Putih / Hitam: hanya aksen (tombol, toggle, penanda terpilih) yang diganti dengan [override]
 * dari Gaya UI; latar dan teks tetap dari skema dasar. Dengan ini aksen Gaya UI berlaku di warna tampilan apa pun.
 */
private fun ColorScheme.withAccent(bg: Color, onBg: Color, dark: Boolean, override: Color): ColorScheme {
    val accent = ensureContrast(override, bg, dark, min = 3.5f)
    val container = lerp(bg, accent, if (dark) 0.30f else 0.22f)
    val onContainer = readableOn(container)
    val secondary = ensureContrast(lerp(accent, onBg, 0.35f), bg, dark, min = 4.5f)
    return copy(
        primary = accent,
        onPrimary = readableOn(accent),
        primaryContainer = container,
        onPrimaryContainer = onContainer,
        secondary = secondary,
        onSecondary = readableOn(secondary),
        secondaryContainer = container,
        onSecondaryContainer = onContainer,
        tertiary = secondary,
        onTertiary = readableOn(secondary),
        tertiaryContainer = container,
        onTertiaryContainer = onContainer,
        surfaceTint = accent,
        inversePrimary = accent,
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun applyRefreshRate(window: Window, display: Display?, high: Boolean) {
    val attrs = window.attributes
    val best = if (high && display != null) {
        val cur = display.mode
        display.supportedModes
            .filter { it.physicalWidth == cur.physicalWidth && it.physicalHeight == cur.physicalHeight }
            .maxByOrNull { it.refreshRate }
    } else null
    val modeId = best?.modeId ?: 0
    val rate = best?.refreshRate ?: 0f
    // Fungsi ini dipanggil dari SideEffect (tiap rekomposisi tema). Menetapkan window.attributes memanggil
    // WindowManager.updateViewLayout (IPC ke sistem), jadi lewati kalau nilainya sudah sama.
    if (attrs.preferredDisplayModeId == modeId && attrs.preferredRefreshRate == rate) return
    attrs.preferredDisplayModeId = modeId
    attrs.preferredRefreshRate = rate
    window.attributes = attrs
}

/** Skema terang (putih bersih, netral) untuk bottom sheet saat Warna tampilan = Ikuti sistem. */
@Composable
fun systemLightScheme(): ColorScheme = LightScheme

/** Skema warna aplikasi yang asli. Diisi layar pemutar (yang memakai skema berwarna lagu) supaya sheet dan modal tetap memakai tema Olyuno. Null di luar pemutar. */
val LocalAppColorScheme = androidx.compose.runtime.staticCompositionLocalOf<ColorScheme?> { null }

/** Jalankan [content] dengan skema warna aplikasi (bukan skema berwarna lagu); tidak berpengaruh di luar layar pemutar. */
@Composable
fun AppSchemeScope(content: @Composable () -> Unit) {
    val app = LocalAppColorScheme.current
    if (app == null) content()
    else MaterialTheme(colorScheme = app, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes, content = content)
}

@Composable
fun OlyunoTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val appearance = remember(context) { (context.applicationContext as OlyunoApp).container.appearance }
    val mode by appearance.mode.collectAsState()
    val custom by appearance.custom.collectAsState()
    val uiStyle by appearance.style.collectAsState()
    val accentOverride by appearance.accent.collectAsState()
    val smoothAnim by appearance.smoothAnim.collectAsState()
    val shimmer by appearance.shimmer.collectAsState()
    val appFont by appearance.font.collectAsState()
    val fontWeight by appearance.weight.collectAsState()
    val highRefresh by appearance.highRefresh.collectAsState()
    val typography = remember(appFont, fontWeight) { buildTypography(context, appFont, fontWeight) }
    val systemDark = isSystemInDarkTheme()

    val dark = when (mode) {
        ColorMode.System -> systemDark
        ColorMode.Light -> false
        ColorMode.Dark -> true
        // Terang / gelap ditentukan oleh teks mana yang lebih terbaca di atas warna kustom (bukan batas kecerahan tetap).
        ColorMode.Custom -> readableOn(Color(custom)) == Paper
    }
    // Ikuti sistem hanya mengikuti terang/gelap sistem; warnanya selalu hitam-putih netral (tanpa warna wallpaper).
    val base = if (dark) DarkScheme else LightScheme
    val fixedBase = base
    // Aksen netral bila latarnya tidak berwarna (hitam / abu-abu): putih keabuan di latar gelap, arang di latar terang.
    val neutralAccent = if (dark) Color(0xFFFFFFFF) else Color(0xFF000000)
    val scheme = when (mode) {
        ColorMode.System, ColorMode.Light, ColorMode.Dark ->
            accentOverride?.let { base.withAccent(base.background, base.onBackground, dark, Color(it)) } ?: base
        ColorMode.Custom -> {
            val bg = Color(custom)
            if (dark) {
                // Gelap: permukaan abu netral dan aksen abu (kecuali aksen pilihan Gaya UI), tidak berwarna seperti latar.
                val soft = DarkScheme.softOn(bg)
                accentOverride?.let { soft.withAccent(bg, OlyunoSoftInk, true, Color(it)) } ?: soft
            } else {
                val onBg = Ink
                fixedBase.withBackground(bg, onBg, dark = false, strength = 1.3f)
                    .tunedTo(bg, onBg, false, accentFallback = neutralAccent, accentOverride = accentOverride?.let { Color(it) })
            }
        }
    }

    // Refresh rate tinggi: kunci layar di refresh rate tertinggi yang didukung HP (resolusi tetap); mati = bawaan sistem.
    val refreshView = LocalView.current
    if (!refreshView.isInEditMode) {
        SideEffect {
            val window = refreshView.context.findActivity()?.window ?: return@SideEffect
            applyRefreshRate(window, refreshView.display, highRefresh)
        }
    }

    // Ikon status bar & bilah navigasi mengikuti terang/gelapnya latar yang dipilih (bukan sistem).
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
            // Latar jendela = warna latar yang dipilih: tanpa ini jendela memakai warna tema sistem (putih / abu-abu)
            // dan tampak di tepi, saat transisi halaman, dan saat keyboard muncul, jadi Hitam / Kustom terasa tidak nyambung.
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(scheme.background.toArgb()))
            // Bilah status & navigasi benar-benar transparan (tanpa scrim abu-abu bawaan navigasi 3 tombol).
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        }
    }

    // Gaya Kaca/Biasa untuk seluruh aplikasi; latar yang di-blur (backdrop) diisi oleh layar yang punya bilah.
    val glass = remember(uiStyle) { GlassConfig(enabled = uiStyle == UiStyle.Glass, backdrop = null) }
    // Tanpa semburat warna di atas layar: latar polos supaya bersih.
    val topTint = Color.Unspecified
    CompositionLocalProvider(
        LocalTopTint provides topTint,
        LocalGlass provides glass,
        LocalSmoothAnim provides smoothAnim,
        LocalShimmerLevel provides shimmer,
    ) {
        MaterialTheme(colorScheme = scheme, typography = typography, shapes = OlyunoShapes, content = content)
    }
}

/** Halaman Olyuno AI: putih asli di mode terang (Ikuti sistem / Terang); mode lain tidak berubah. */
@Composable
fun AiWhiteTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val appearance = remember(context) { (context.applicationContext as OlyunoApp).container.appearance }
    val mode by appearance.mode.collectAsState()
    val cs = MaterialTheme.colorScheme
    val white = mode != ColorMode.Custom && cs.background.luminance() > 0.5f
    val scheme = if (!white) cs else cs.copy(
        background = Color.White,
        surface = Color.White,
        surfaceDim = Color.White,
        surfaceVariant = Color(0xFFEFEFEF),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF7F7F7),
        surfaceContainer = Color(0xFFF3F3F3),
        surfaceContainerHigh = Color(0xFFF0F0F0),
        surfaceContainerHighest = Color(0xFFEAEAEA),
        outlineVariant = Color(0xFFE2E2E2),
    )
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes, content = content)
}
