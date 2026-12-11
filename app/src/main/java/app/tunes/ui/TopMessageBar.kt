package app.tunes.ui

import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

/**
 * Pintu pesan untuk kode di luar ViewModel (halaman, dialog, efek): pengganti Toast sistem Android.
 * [show] aman dipanggil dari thread mana pun; [OlyunoRoot] meneruskannya ke banner di atas layar.
 * Kalau tidak ada layar yang tampil (aplikasi di latar belakang), pesan dibuang.
 */
object TopMessages {
    private val _flow = kotlinx.coroutines.flow.MutableSharedFlow<String>(
        extraBufferCapacity = 8,
        onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST,
    )
    val flow: kotlinx.coroutines.flow.SharedFlow<String> = _flow

    fun show(text: String) {
        _flow.tryEmit(text)
    }
}

private const val SHOW_MS = 3_200L

/**
 * Banner pesan. Digambar di jendela tersendiri (seperti dialog) yang dibuat tepat saat pesan muncul,
 * jadi berada di atas halaman, sheet, menu, dan dialog apa pun yang sedang terbuka. Jendela hanya
 * setinggi banner dan tidak mengambil fokus, jadi sentuhan di luar banner tetap sampai ke layar di bawahnya.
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

    // Jendela tetap hidup selama animasi keluar; baru dilepas setelah banner benar-benar hilang.
    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = current != null
    val windowAlive = current != null || visibleState.currentState || !visibleState.isIdle
    if (!windowAlive) return

    // Tinggi status bar diambil di luar jendela baru, karena jendela itu digambar mulai dari tepi atas layar.
    val statusTop = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val view = LocalView.current
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            window.setDimAmount(0f)
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window.addFlags(
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            )
            window.setGravity(Gravity.TOP)
            window.setWindowAnimations(0)
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
        }
        Box(Modifier.fillMaxWidth().padding(top = statusTop), contentAlignment = Alignment.TopCenter) {
            AnimatedVisibility(
                visibleState = visibleState,
                enter = slideInVertically(tween(320, easing = FastOutSlowInEasing)) { -it - 48 } +
                    fadeIn(tween(220)),
                exit = slideOutVertically(tween(240, easing = FastOutSlowInEasing)) { -it - 48 } +
                    fadeOut(tween(200)),
            ) {
                // Banner kaca ala notifikasi iOS: latar tembus mengikuti tema, sudut 14dp (kotak, tidak terlalu bulat), bayangan halus.
                val shape = RoundedCornerShape(16.dp)
                val scheme = MaterialTheme.colorScheme
                Box(
                    Modifier
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .fillMaxWidth()
                        .shadow(16.dp, shape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.3f))
                        .clip(shape)
                        .background((pureColor() ?: glassBase(scheme.surfaceContainerHigh)).copy(alpha = if (pureColor() != null) 1f else 0.98f))
                        .pureEdge(shape)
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
                        .padding(horizontal = 18.dp, vertical = 13.dp),
                ) {
                    Text(
                        held,
                        color = scheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
