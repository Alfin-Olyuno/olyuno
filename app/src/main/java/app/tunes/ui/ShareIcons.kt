// #Bagikan
package app.tunes.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Ikon Bagikan lagu: bulatan penuh dengan not berlubang, sejajar bentuk ikon Bagikan video */
val MusicNoteCircleIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "MusicNoteCircle",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = PathParser().parsePathString(
            "M12 2.8 A9.2 9.2 0 1 0 12 21.2 A9.2 9.2 0 1 0 12 2.8 Z " +
                "M10 8.1 C12.6 8.3 14.6 9.1 14.6 11.4 L13.5 11.4 C13.4 10.2 12.5 9.6 11.15 9.4 V13.45 " +
                "A1.7 1.7 0 1 1 10 12.9 Z",
        ).toNodes(),
        pathFillType = PathFillType.EvenOdd,
        fill = SolidColor(Color.Black),
    ).build()
}
