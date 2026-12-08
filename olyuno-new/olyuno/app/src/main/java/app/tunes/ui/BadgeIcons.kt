package app.tunes.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Ikon khusus halaman Lencana (kotak 24x24, warna mengikuti tint dari Icon). Isian penuh, atau garis 2 dengan ujung
 * membulat, supaya setara dengan ikon lencana lain.
 */

private fun icon(name: String, build: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .apply(build).build()

private fun ImageVector.Builder.fill(d: String, evenOdd: Boolean = false) = addPath(
    pathData = PathParser().parsePathString(d).toNodes(),
    pathFillType = if (evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
    fill = SolidColor(Color.Black),
)

private fun ImageVector.Builder.line(d: String) = addPath(
    pathData = PathParser().parsePathString(d).toNodes(),
    stroke = SolidColor(Color.Black),
    strokeLineWidth = 2f,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
)

/** Bentuk api yang sama dengan halaman Streak (`FlamePath` di StreakIcons.kt), kotak 100x100. */
private const val STREAK_FLAME =
    "M50 4C52 22 80 36 82 64C83 82 69 95 50 95C31 95 17 82 18 64C18.5 52 26 44 32 36C34 46 38 50 42 52C40 36 44 18 50 4Z"

private fun flame(name: String, scale: Float) =
    ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 100f, viewportHeight = 100f)
        .apply {
            addGroup(scaleX = scale, scaleY = scale, pivotX = 50.5f, pivotY = 49.5f, translationX = -0.5f, translationY = 0.5f)
            fill(STREAK_FLAME)
            clearGroup()
        }.build()

/** Api yang makin besar: bentuk Streak yang sama, hanya skalanya (7, 30, 100 hari). */
val FlameSmallIcon: ImageVector by lazy { flame("FlameSmall", 0.43f) }
val FlameMediumIcon: ImageVector by lazy { flame("FlameMedium", 0.61f) }
val FlameLargeIcon: ImageVector by lazy { flame("FlameLarge", 0.86f) }

/** Api Streak ukuran menu (menu Streak di halaman Anda). */
val FlameIcon: ImageVector by lazy { flame("Flame", 0.88f) }

/** Segel bergerigi berbintang untuk menu Lencana (menggantikan piala). */
val MedalIcon: ImageVector by lazy {
    icon("Medal") {
        fill("M22.73,12.00L22.81,12.57L23.01,13.16L23.20,13.77L23.24,14.39L23.06,14.96L22.68,15.47L22.23,15.93L21.83,16.38L21.58,16.88L21.46,17.46L21.39,18.10L21.24,18.72L20.94,19.24L20.45,19.61L19.86,19.86L19.27,20.07L18.75,20.34L18.35,20.74L18.01,21.25L17.65,21.79L17.21,22.23L16.66,22.48L16.04,22.52L15.40,22.46L14.79,22.41L14.23,22.50L13.70,22.75L13.17,23.09L12.60,23.39L12.00,23.50L11.40,23.39L10.83,23.09L10.30,22.75L9.77,22.50L9.21,22.41L8.60,22.46L7.96,22.52L7.34,22.48L6.79,22.23L6.35,21.79L5.99,21.25L5.65,20.74L5.25,20.34L4.73,20.07L4.14,19.86L3.55,19.61L3.06,19.24L2.76,18.72L2.61,18.10L2.54,17.46L2.42,16.88L2.17,16.38L1.77,15.93L1.32,15.47L0.94,14.96L0.76,14.39L0.80,13.77L0.99,13.16L1.19,12.57L1.27,12.00L1.19,11.43L0.99,10.84L0.80,10.23L0.76,9.61L0.94,9.04L1.32,8.53L1.77,8.07L2.17,7.62L2.42,7.12L2.54,6.54L2.61,5.90L2.76,5.28L3.06,4.76L3.55,4.39L4.14,4.14L4.73,3.93L5.25,3.66L5.65,3.26L5.99,2.75L6.35,2.21L6.79,1.77L7.34,1.52L7.96,1.48L8.60,1.54L9.21,1.59L9.77,1.50L10.30,1.25L10.83,0.91L11.40,0.61L12.00,0.50L12.60,0.61L13.17,0.91L13.70,1.25L14.23,1.50L14.79,1.59L15.40,1.54L16.04,1.48L16.66,1.52L17.21,1.77L17.65,2.21L18.01,2.75L18.35,3.26L18.75,3.66L19.27,3.93L19.86,4.14L20.45,4.39L20.94,4.76L21.24,5.28L21.39,5.90L21.46,6.54L21.58,7.12L21.83,7.62L22.23,8.07L22.68,8.53L23.06,9.04L23.24,9.61L23.20,10.23L23.01,10.84L22.81,11.43ZM12.00,6.80L13.29,10.22L16.95,10.39L14.09,12.68L15.06,16.21L12.00,14.20L8.94,16.21L9.91,12.68L7.05,10.39L10.71,10.22Z", evenOdd = true)
    }
}

/** Dua not bersambung (lencana 500 lagu). */
val NotesIcon: ImageVector by lazy {
    icon("Notes") {
        line("M9 18V6l11-2v12M9 10l11-2")
        fill("M3.8 18a2.7 2.7 0 1 0 5.4 0a2.7 2.7 0 1 0-5.4 0z")
        fill("M14.8 16a2.7 2.7 0 1 0 5.4 0a2.7 2.7 0 1 0-5.4 0z")
    }
}

/** Not kecil dan tiga baris lirik. */
val LyricNoteIcon: ImageVector by lazy {
    icon("LyricNote") {
        line("M8.8 16.5V5.5l3 1.5M14.5 8H21M14.5 12.5H21M14.5 17H21")
        fill("M4.1 16.5a2.4 2.4 0 1 0 4.8 0a2.4 2.4 0 1 0-4.8 0z")
    }
}

/** Matahari terbit di garis horizon (lencana jam 04.00 sampai 07.00). */
val SunriseIcon: ImageVector by lazy {
    icon("Sunrise") {
        fill("M6.5 16a5.5 5.5 0 0 1 11 0z")
        line("M3 19.5h18M12 4v2.5M4.7 8.7l1.8 1.8M19.3 8.7l-1.8 1.8M2.5 15.5h2M19.5 15.5h2")
    }
}

/** Kompas berisi penuh, jarum dilubangi. */
val CompassFilledIcon: ImageVector by lazy {
    icon("CompassFilled") {
        fill("M12 2.5a9.5 9.5 0 1 0 0 19 9.5 9.5 0 0 0 0-19zM16.2 7.8l-2.2 6.2-6.2 2.2 2.2-6.2z", evenOdd = true)
    }
}
