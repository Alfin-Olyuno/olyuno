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

/** Piala untuk menu Lencana: cangkir isi penuh, gagang garis, batang dan alas. */
val MedalIcon: ImageVector by lazy {
    icon("Medal") {
        fill("M7 3h10v6a5 5 0 0 1-10 0z")
        line("M7 5H4v2a3 3 0 0 0 3 3M17 5h3v2a3 3 0 0 1-3 3")
        fill("M10.5 13.5h3V17h-3z")
        fill("M8.5 18h7a1 1 0 0 1 1 1v2h-9v-2a1 1 0 0 1 1-1z")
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
