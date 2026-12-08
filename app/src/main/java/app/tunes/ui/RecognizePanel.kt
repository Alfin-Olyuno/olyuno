package app.tunes.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tunes.MainViewModel
import app.tunes.RecognizeState
import app.tunes.i18n.t

/** Mode "Musik" di halaman Cari lagu: dengarkan lagu yang sedang berbunyi, tampilkan judul dan versi YouTube Music-nya. */
@Composable
internal fun RecognizePanel(vm: MainViewModel, currentId: String?, onUseLyrics: () -> Unit) {
    val context = LocalContext.current
    val state by vm.recognizeState.collectAsStateWithLifecycle()
    val listening = state == RecognizeState.Listening
    var denied by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
        if (granted) vm.startRecognize()
    }
    val onMicClick: () -> Unit = {
        when {
            listening -> vm.stopRecognize()
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> {
                denied = false
                vm.startRecognize()
            }
            else -> permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Mikrofon dilepas begitu halaman ditutup atau aplikasi pindah ke latar.
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) vm.stopRecognize() }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            vm.stopRecognize()
        }
    }
    val view = LocalView.current
    DisposableEffect(listening) {
        view.keepScreenOn = listening
        onDispose { if (listening) view.keepScreenOn = false }
    }

    when (val s = state) {
        is RecognizeState.Found -> LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = LocalBottomInset.current),
        ) {
            item(key = "track") {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Artwork(url = s.track.cover, modifier = Modifier.size(200.dp))
                    Spacer(Modifier.height(16.dp))
                    Text(s.track.title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    Text(
                        s.track.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    TextButton(onClick = onMicClick) { Text(t("Kenali lagi")) }
                    if (s.songs.isEmpty()) {
                        Text(t("Tidak ditemukan di YouTube Music"), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            items(s.songs, key = { "rec_${it.videoId}" }) { song ->
                SongRow(
                    song = song,
                    isCurrent = song.videoId == currentId,
                    onClick = { vm.playSong(song) },
                    menu = { dismiss -> SongMenu(vm, song, dismiss) },
                )
            }
        }
        else -> {
            // Level hanya dibaca di sini supaya daftar hasil tidak ikut digambar ulang.
            val level by vm.recognizeLevel.collectAsStateWithLifecycle()
            Column(
                Modifier.fillMaxSize().padding(bottom = LocalBottomInset.current).padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                MicButton(listening = listening, level = level, size = 112.dp, onClick = onMicClick)
                Spacer(Modifier.height(40.dp))
                val title = when {
                    listening -> t("Mendengarkan…")
                    denied -> t("Butuh izin mikrofon untuk mengenali musik")
                    s is RecognizeState.Error -> s.message
                    s == RecognizeState.NotFound -> t("Lagu tidak dikenali")
                    else -> t("Ketuk untuk mengenali musik")
                }
                val hint = when {
                    listening -> t("Ketuk lagi untuk berhenti")
                    s == RecognizeState.NotFound -> t("Coba lagi di tempat yang lebih tenang atau lebih dekat ke sumber suara.")
                    s == RecognizeState.Idle && !denied -> t("Putar atau dekatkan HP ke sumber lagu")
                    else -> null
                }
                Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                if (hint != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        hint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                if (s == RecognizeState.NotFound && !denied) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onUseLyrics) { Text(t("Coba lewat lirik")) }
                }
            }
        }
    }
}
