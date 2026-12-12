package app.tunes.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.tunes.i18n.t
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Keadaan proses render poster: persen 0..1 dan jeda. Dipakai [PosterProgressModal] dan fungsi simpan. */
internal class PosterRun {
    var progress by mutableFloatStateOf(0f)
    var paused by mutableStateOf(false)
    suspend fun waitIfPaused() { while (paused) delay(80) }
}

/**
 * Modal progres di tengah layar (render Foto biasa / Foto live dan potong foto): spinner, judul, persen, bar, lalu Batal dan Jeda.
 * [onPause] null = tombol Jeda tidak ada (proses yang tidak bisa dijeda).
 */
@Composable
internal fun PosterProgressModal(title: String, progress: Float, paused: Boolean, onCancel: () -> Unit, onPause: (() -> Unit)?) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), label = "posterProgress")
    val scheme = MaterialTheme.colorScheme
    IosDialog(
        onDismiss = {},
        title = if (paused) t("Dijeda") else title,
        actions = listOfNotNull(
            IosAction(t("Batal"), onCancel, IosTone.Plain),
            onPause?.let { IosAction(if (paused) t("Lanjutkan") else t("Jeda"), it, IosTone.Primary, bold = true) },
        ),
        content = {
            Column(
                Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (paused) Box(Modifier.size(30.dp)) else OlyunoSpinner(size = 30.dp, color = scheme.primary)
                Text("${(p * 100f).roundToInt().coerceIn(0, 100)}%", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(scheme.onSurface.copy(alpha = 0.12f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(p).background(scheme.primary))
                }
            }
        },
    )
}
