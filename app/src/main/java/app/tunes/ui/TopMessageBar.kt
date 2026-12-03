package app.tunes.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Pesan singkat di atas layar. Satu pesan tampil pada satu waktu; pesan baru menggantikan yang lama
 * dan menghitung ulang waktu tampilnya.
 */
@Stable
class TopMessageState {
    var message by mutableStateOf<String?>(null)
        private set
    private var serial by mutableStateOf(0)

    /** Berubah setiap pesan baru masuk, juga untuk teks yang sama, supaya waktu tampil dihitung ulang. */
    val token: Int get() = serial

    fun show(text: String) {
        message = text
        serial++
    }

    fun dismiss() {
        message = null
    }
}

private const val SHOW_MS = 3_200L

/**
 * Taruh di urutan paling atas dalam Box akar, setelah semua halaman dan layar pemutar,
 * supaya pesan terlihat di halaman mana pun.
 */
@Composable
fun TopMessageHost(state: TopMessageState, modifier: Modifier = Modifier) {
    val current = state.message
    // Teks terakhir ditahan supaya tidak kosong selama animasi keluar.
    var held by remember { mutableStateOf("") }
    if (current != null) held = current

    LaunchedEffect(state.token) {
        if (state.message != null) {
            delay(SHOW_MS)
            state.dismiss()
        }
    }

    Box(modifier.fillMaxWidth().statusBarsPadding(), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            visible = current != null,
            enter = slideInVertically(tween(320, easing = FastOutSlowInEasing)) { -it - 48 } +
                fadeIn(tween(220)),
            exit = slideOutVertically(tween(240, easing = FastOutSlowInEasing)) { -it - 48 } +
                fadeOut(tween(200)),
        ) {
            Box(
                Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.inverseSurface)
                    .pointerInput(Unit) {
                        // Geser ke atas untuk menutup lebih cepat.
                        var dragged = 0f
                        detectVerticalDragGestures(
                            onDragStart = { dragged = 0f },
                            onVerticalDrag = { _, dy ->
                                dragged += dy
                                if (dragged < -24f) {
                                    state.dismiss()
                                    dragged = 0f
                                }
                            },
                        )
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text(
                    held,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                )
            }
        }
    }
}
