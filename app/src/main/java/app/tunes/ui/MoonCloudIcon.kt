package app.tunes.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Ikon bulan dengan awan di depannya; ada celah di antara keduanya (bulan dipotong lewat clip). */
val MoonCloudIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "MoonCloud",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )
        .addGroup(clipPathData = addPathNodes("M0 0H24V24H0ZM7.85 22.50L16.15 22.50A4.50 4.50 0 0 0 17.51 13.71A6.00 6.00 0 0 0 6.72 12.63A5.00 5.00 0 0 0 7.85 22.50Z"))
        .addPath(pathData = addPathNodes("M13 1.2a8 8 0 1 0 8 10.5A6.5 6.5 0 0 1 13 1.2z"), fill = SolidColor(Color.Black))
        .clearGroup()
        .addPath(pathData = addPathNodes("M8 21a3.5 3.5 0 0 1-.3-7 4.5 4.5 0 0 1 8.6 1A3 3 0 0 1 16 21z"), fill = SolidColor(Color.Black))
        .build()
}
