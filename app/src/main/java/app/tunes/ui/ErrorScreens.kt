package app.tunes.ui

import android.app.Activity
import android.net.ConnectivityManager
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.tunes.data.AppStatus
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import app.tunes.i18n.t
import app.tunes.player.PlaybackFailure

/**
 * Halaman penuh saat admin menyalakan mode gangguan / perbaikan. Berubah seketika lewat Realtime, dicek tiap 15 detik sebagai cadangan.
 * Offline = halaman ditutup, supaya lagu unduhan tetap bisa dibuka.
 */
@Composable
fun ServiceStatusScreen() {
    val owner = LocalLifecycleOwner.current
    val context = LocalContext.current
    // Mulai dari status tersimpan (hanya bila ada jaringan) supaya halaman langsung tampil, tanpa menunggu cek jaringan.
    var status by remember {
        val online = context.getSystemService(ConnectivityManager::class.java)?.activeNetwork != null
        mutableStateOf(if (online) AppStatus.cached(context) else null)
    }
    var checks by remember { mutableIntStateOf(0) }
    LaunchedEffect(owner, checks) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val fresh = AppStatus.fetch()
                val net = context.getSystemService(ConnectivityManager::class.java)
                if (fresh != null) { status = fresh; AppStatus.saveCache(context, fresh) } else if (net?.activeNetwork == null) status = null
                AppStatus.firstCheckDone.value = true
                app.tunes.data.ServiceBlock.update(fresh, net?.activeNetwork == null)
                delay(15_000)
            }
        }
    }
    // Perubahan dari admin masuk seketika lewat Realtime; cek berkala di atas jadi cadangan.
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                runCatching { AppStatus.changes().collect { checks++ } }
                delay(5_000)
            }
        }
    }
    val current = status ?: return
    val kind = when (current.mode) {
        "gangguan" -> EmptyKind.Server
        "perbaikan" -> EmptyKind.Maintenance
        else -> return
    }
    val activity = context as? Activity
    BackHandler { activity?.moveTaskToBack(true) }
    Box(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        EmptyState(kind, hint = current.message.ifBlank { null }, onAction = { checks++ }, instant = true)
    }
}

/** Halaman penuh saat lagu gagal diputar. Tombol kembali menutupnya. */
@Composable
fun PlaybackFailureScreen() {
    val state by PlaybackFailure.current.collectAsState()
    val failure = state ?: return
    BackHandler { PlaybackFailure.current.value = null }
    Box(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            // Sentuhan tidak boleh tembus ke layar di belakangnya.
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        EmptyState(
            EmptyKind.PlaybackFail,
            onAction = failure.retry,
            secondary = t("Lewati lagu"),
            onSecondary = failure.skip,
        )
    }
}
