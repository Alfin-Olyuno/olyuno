package app.tunes.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import app.tunes.OlyunoApp
import app.tunes.data.ColorMode
import app.tunes.ui.theme.systemLightScheme

/*
 * Warna semua bottom sheet. Bawaannya gelap berteks putih (mengikuti layar pemutar). Kalau Warna tampilan =
 * "Ikuti sistem", semua sheet jadi putih berteks gelap: putihnya sedikit bersemburat warna aksen wallpaper
 * (sama seperti mode Putih), dan semua komponen di dalamnya (toggle, radio, menu) memakai skema terang.
 */

/** Warna teks / ikon / garis di dalam sheet: putih (sheet gelap) atau arang (sheet putih). */
val LocalSheetInk = compositionLocalOf { app.tunes.ui.theme.OlyunoSoftInk }

private val SheetInkOnLight = Color(0xFF000000)

/** Warna teks sheet saat ini; pakai ini (bukan Color.White) di dalam isi sheet. */
val sheetInk: Color @Composable get() = LocalSheetInk.current

/** true kalau Warna tampilan = Ikuti sistem: sheet selalu putih bersemburat aksen, skema terang dipasang di dalamnya. */
@Composable
private fun sheetIsSystemMode(): Boolean {
    val context = LocalContext.current
    val appearance = remember(context) { (context.applicationContext as OlyunoApp).container.appearance }
    val mode by appearance.mode.collectAsState()
    return mode == ColorMode.System
}

/**
 * true kalau sheet berlatar terang: Ikuti sistem, ATAU tema terang apa pun (Putih, Kustom terang / Minimal Putih).
 * Dulu hanya Ikuti sistem yang dihitung, jadi di mode Putih latar sheet putih tapi teksnya tetap putih (tak terbaca).
 * Penentu terang/gelap = warna teks tema (gelap = tema terang), sama seperti yang dipakai OlyunoTheme.
 */
@Composable
fun sheetIsLight(): Boolean =
    sheetIsSystemMode() || MaterialTheme.colorScheme.onSurface.luminance() < 0.5f

/** Warna latar sheet: putih bersemburat aksen (Ikuti sistem) atau permukaan tema (lainnya; putih di mode Putih). */
@Composable
fun sheetContainerColor(): Color =
    if (sheetIsSystemMode()) windowContainer(Color.White)
    else modalSurface(MaterialTheme.colorScheme.surfaceContainerHigh)

/** Warna teks sheet: arang (Ikuti sistem), warna teks tema (tema terang lain), atau putih (tema gelap). */
@Composable
fun sheetInkColor(): Color = when {
    sheetIsSystemMode() -> SheetInkOnLight
    sheetIsLight() -> MaterialTheme.colorScheme.onSurface
    else -> app.tunes.ui.theme.OlyunoSoftInk
}

/** Nilai contentColor untuk ModalBottomSheet. */
@Composable
fun sheetContentColor(): Color = sheetInkColor()

/** Bungkus isi sheet: Ikuti sistem = skema terang; tema terang lain / gelap = skema tema dengan teks yang terbaca. */
@Composable
fun SheetThemed(content: @Composable () -> Unit) {
    val ink = sheetInkColor()
    if (sheetIsSystemMode()) {
        MaterialTheme(
            colorScheme = systemLightScheme(),
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
        ) {
            CompositionLocalProvider(
                LocalSheetInk provides ink,
                LocalContentColor provides ink,
                content = content,
            )
        }
    } else {
        CompositionLocalProvider(
            LocalSheetInk provides ink,
            LocalContentColor provides ink,
            content = content,
        )
    }
}
