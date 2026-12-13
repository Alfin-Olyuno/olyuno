// #Komponen UI
package app.tunes.ui

import app.tunes.i18n.t
import app.tunes.i18n.withPeriod
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Pesan singkat di atas layar */
@Stable
class TopMessageState {
    var message by mutableStateOf<String?>(null)
        private set
    private var serial by mutableStateOf(0)

    /** Aksi coba lagi untuk pesan yang sedang tampil, null kalau pesan tidak punya tombol retry */
    var retry by mutableStateOf<(() -> Unit)?>(null)
        private set

    /** Berubah setiap pesan baru masuk, juga untuk teks yang sama */
    val token: Int get() = serial

    fun show(text: String, onRetry: (() -> Unit)? = null) {
        // Ada tombol retry: kalimat "coba lagi" di ujung pesan dibuang
        message = if (onRetry != null) text.withoutRetryHint() else text
        retry = onRetry
        serial++
    }

    fun dismiss() {
        message = null
        retry = null
    }
}

private val RetryHint = Regex("""[,.]?\s*(lalu\s+|then\s+|and\s+)?(coba lagi|try again)\.?$""", RegexOption.IGNORE_CASE)

/** Buang "coba lagi" di ujung kalimat, karena tombol retry sudah menggantikannya */
fun String.withoutRetryHint(): String {
    val cut = replace(RetryHint, "").trimEnd()
    return if (cut.isEmpty()) this else cut.withPeriod()
}

/** Satu pesan beserta aksi coba lagi (kalau ada) */
class TopMsg(val text: String, val onRetry: (() -> Unit)? = null)

/** Pintu pesan untuk kode di luar ViewModel */
object TopMessages {
    private val _flow = kotlinx.coroutines.flow.MutableSharedFlow<TopMsg>(
        extraBufferCapacity = 8,
        onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST,
    )
    val flow: kotlinx.coroutines.flow.SharedFlow<TopMsg> = _flow

    fun show(text: String, onRetry: (() -> Unit)? = null) {
        _flow.tryEmit(TopMsg(text, onRetry))
    }
}

// Pesan pendek 3 detik, pesan panjang 5 detik
private const val SHOW_SHORT_MS = 3_000L
private const val SHOW_LONG_MS = 5_000L
private const val SHORT_TEXT_MAX = 40

/** Banner pesan */
@Composable
fun TopMessageHost(state: TopMessageState, modifier: Modifier = Modifier) {
    val current = state.message
    // Teks terakhir ditahan supaya tidak kosong selama animasi keluar
    var held by remember { mutableStateOf("") }
    if (current != null) held = current
    var heldRetry by remember { mutableStateOf<(() -> Unit)?>(null) }
    if (current != null) heldRetry = state.retry

    LaunchedEffect(state.token) {
        val text = state.message
        if (text != null) {
            delay(if (text.length <= SHORT_TEXT_MAX && state.retry == null) SHOW_SHORT_MS else SHOW_LONG_MS)
            state.dismiss()
        }
    }

    // Jendela tetap hidup selama animasi keluar
    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = current != null
    val windowAlive = current != null || visibleState.currentState || !visibleState.isIdle
    if (!windowAlive) return

    // Tinggi status bar diambil di luar jendela baru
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
                // Banner kaca ala notifikasi iOS
                val shape = RoundedCornerShape(16.dp)
                val scheme = MaterialTheme.colorScheme
                Row(
                    Modifier
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .fillMaxWidth()
                        .shadow(16.dp, shape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.3f))
                        .clip(shape)
                        .background((pureColor() ?: glassBase(scheme.surfaceContainerHigh)).copy(alpha = if (pureColor() != null) 1f else 0.98f))
                        .pureEdge(shape)
                        .pointerInput(Unit) {
                            // Geser ke atas untuk menutup lebih cepat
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
                        .padding(start = 18.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        held,
                        color = scheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 3,
                        modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                    )
                    // Tombol coba lagi: panah melingkar, hanya untuk pesan gagal yang bisa diulang
                    heldRetry?.let { retry ->
                        Box(
                            Modifier
                                .padding(start = 10.dp)
                                .size(26.dp)
                                .softClickable(pressedScale = 0.95f, shape = CircleShape, onClick = {
                                    state.dismiss()
                                    retry()
                                })
                                .clip(CircleShape)
                                .background(scheme.onSurface.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                IosIcons.Refresh,
                                contentDescription = t("Coba lagi"),
                                tint = scheme.onSurface,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                    // Tombol tutup, sama seperti di status terjemahan
                    Box(
                        Modifier
                            .padding(start = 10.dp)
                            .size(26.dp)
                            .softClickable(pressedScale = 0.95f, shape = CircleShape, onClick = { state.dismiss() })
                            .clip(CircleShape)
                            .background(scheme.onSurface.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            IosIcons.Close,
                            contentDescription = t("Tutup"),
                            tint = scheme.onSurface.copy(alpha = 0.85f),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}
