package app.tunes.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Ikon tebal untuk pemutar mini (putar, jeda, berikutnya). Semuanya bentuk isi penuh (tanpa garis tepi)
 * yang lebih besar dan lebih gemuk dari ikon Material, dengan sudut membulat. Warna ditentukan oleh `tint`
 * di Icon, jadi warna di sini tidak berpengaruh.
 */
internal object BoldIcons {
    private const val PLAY = "M5.50,5.80 Q5.50,3.50 7.52,4.61 L18.98,10.89 Q21.00,12.00 18.98,13.11 L7.52,19.39 Q5.50,20.50 5.50,18.20 Z"
    private const val PAUSE = "M4.50,5.70 Q4.50,3.80 6.40,3.80 L7.90,3.80 Q9.80,3.80 9.80,5.70 L9.80,18.30 Q9.80,20.20 7.90,20.20 L6.40,20.20 Q4.50,20.20 4.50,18.30 Z M14.20,5.70 Q14.20,3.80 16.10,3.80 L17.60,3.80 Q19.50,3.80 19.50,5.70 L19.50,18.30 Q19.50,20.20 17.60,20.20 L16.10,20.20 Q14.20,20.20 14.20,18.30 Z"
    private const val NEXT = "M3.80,6.30 Q3.80,4.20 5.60,5.28 L15.00,10.92 Q16.80,12.00 15.00,13.08 L5.60,18.72 Q3.80,19.80 3.80,17.70 Z M18.00,5.70 Q18.00,4.20 19.50,4.20 L19.50,4.20 Q21.00,4.20 21.00,5.70 L21.00,18.30 Q21.00,19.80 19.50,19.80 L19.50,19.80 Q18.00,19.80 18.00,18.30 Z"

    private fun solid(name: String, data: String, evenOdd: Boolean = false): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes(data),
                pathFillType = if (evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
                fill = SolidColor(Color.Black),
            )
        }.build()

    val Play: ImageVector by lazy { solid("BoldPlay", PLAY) }
    val Pause: ImageVector by lazy { solid("BoldPause", PAUSE) }
    val SkipNext: ImageVector by lazy { solid("BoldSkipNext", NEXT) }
}
