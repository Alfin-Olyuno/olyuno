// #Komponen UI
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

/* Warna semua bottom sheet */

/** Warna teks / ikon / garis di dalam sheet: putih atau arang */
val LocalSheetInk = compositionLocalOf { app.tunes.ui.theme.OlyunoSoftInk }

private val SheetInkOnLight = Color(0xFF000000)

/** Warna teks sheet saat ini; pakai ini di dalam isi sheet */
val sheetInk: Color @Composable get() = LocalSheetInk.current

/** true kalau Warna tampilan = Ikuti sistem */
@Composable
private fun sheetIsSystemMode(): Boolean {
    val context = LocalContext.current
    val appearance = remember(context) { (context.applicationContext as OlyunoApp).container.appearance }
    val mode by appearance.mode.collectAsState()
    return mode == ColorMode.System
}

/** true kalau sheet berlatar terang */
@Composable
fun sheetIsLight(): Boolean =
    sheetIsSystemMode() || MaterialTheme.colorScheme.onSurface.luminance() < 0.5f

/** Warna latar sheet: putih bersemburat aksen atau permukaan tema */
@Composable
fun sheetContainerColor(): Color =
    if (sheetIsSystemMode()) windowContainer(Color.White)
    else modalSurface(MaterialTheme.colorScheme.surfaceContainerHigh)

/** Warna teks sheet: arang, warna teks tema, atau putih */
@Composable
fun sheetInkColor(): Color = when {
    sheetIsSystemMode() -> SheetInkOnLight
    sheetIsLight() -> MaterialTheme.colorScheme.onSurface
    else -> app.tunes.ui.theme.OlyunoSoftInk
}

/** Nilai contentColor untuk ModalBottomSheet */
@Composable
fun sheetContentColor(): Color = sheetInkColor()

/** Bungkus isi sheet: Ikuti sistem = skema terang */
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
