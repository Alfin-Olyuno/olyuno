package app.tunes.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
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
import app.tunes.recognize.MatchScore

/** Mode "Musik" di halaman Cari lagu: dengarkan lagu yang sedang berbunyi, tampilkan judul dan versi YouTube Music-nya. */
@Composable
internal fun RecognizePanel(vm: MainViewModel, currentId: String?, isPlaying: Boolean = false) {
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
        is RecognizeState.Found -> {
            val top = s.scores.firstOrNull() ?: 0
            val sure = top >= MatchScore.SURE
            val pill = RoundedCornerShape(50)
            LazyColumn(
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
                        Text(
                            s.track.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = songTitleColor(MaterialTheme.colorScheme.onSurface),
                            fontWeight = songTitleWeight(),
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            s.track.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        if (!sure) {
                            Spacer(Modifier.height(10.dp))
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                Text(
                                    t("Kecocokan %d%%", top),
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                                )
                            }
                        }
                        if (s.songs.isEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(t("Tidak ditemukan di YouTube Music"), style = MaterialTheme.typography.bodySmall)
                        } else {
                            Spacer(Modifier.height(16.dp))
                            // Lagu ini sedang diputar: tombol jadi Jeda lagu; kalau dijeda, Putar lagu melanjutkannya.
                            val first = s.songs.first()
                            val isCurrentSong = first.videoId == currentId
                            val pausing = isCurrentSong && isPlaying
                            // Pil seperti tombol aksi di layar kosong, dengan gerak tekan lembut (softClickable).
                            Row(
                                Modifier
                                    .softClickable(pressedScale = 0.94f, shape = pill, onClick = { if (isCurrentSong) vm.togglePlay() else vm.playSong(first) })
                                    .clip(pill)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .heightIn(min = 44.dp)
                                    .padding(horizontal = 34.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(if (pausing) IosIcons.Pause else IosIcons.Play, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                                Text(t(if (pausing) "Jeda lagu" else "Putar lagu"), color = MaterialTheme.colorScheme.onPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                        Box(
                            Modifier
                                .padding(top = 4.dp)
                                .softClickable(pressedScale = 0.96f, shape = pill, onClick = onMicClick)
                                .clip(pill)
                                .heightIn(min = 40.dp)
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(t("Kenali lagi"), color = MaterialTheme.colorScheme.primary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                // Pasti: cukup sampul dan tombol putar. Kurang pasti: daftar kemungkinan lengkap dengan persen.
                if (!sure) {
                    itemsIndexed(s.songs, key = { _, song -> "rec_${song.videoId}" }) { i, song ->
                        SongRow(
                            song = song,
                            isCurrent = song.videoId == currentId,
                            onClick = { vm.playSong(song) },
                            menu = { dismiss -> SongMenu(vm, song, dismiss) },
                            trailing = {
                                Text(
                                    "${s.scores[i]}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                )
                            },
                        )
                    }
                }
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
                // Kotak MicButton sudah punya ruang kosong ~50dp di bawah tombol untuk cincin denyut, jadi jarak teks tidak perlu besar.
                Spacer(Modifier.height(16.dp))
                val title = when {
                    listening -> t("Mendengarkan…")
                    denied -> t("Butuh izin mikrofon untuk mengenali musik")
                    s is RecognizeState.Error -> s.message
                    s == RecognizeState.NotFound -> t("Lagu tidak dikenali")
                    else -> t("Ketuk untuk mengenali musik")
                }
                val hint = when {
                    listening -> t("Dekatkan sumber lagu")
                    s == RecognizeState.NotFound -> t("Coba lagi lebih dekat ke sumber lagu.")
                    else -> null
                }
                // Teks ajakan dan "Mendengarkan…" dibuat besar; pesan lain (tidak dikenali, izin, gagal) ukuran biasa tapi tebal.
                val big = listening || (s == RecognizeState.Idle && !denied)
                // Teks digeser 24dp ke atas lewat offset (hanya menggeser gambar) supaya lebih dekat ke tombol mikrofon.
                Column(Modifier.offset(y = (-24).dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        title,
                        // LineBreak.Heading: kalau jadi dua baris, panjangnya dibuat seimbang.
                        style = if (big) MaterialTheme.typography.headlineMedium.copy(lineBreak = LineBreak.Heading, fontWeight = FontWeight.Bold) else MaterialTheme.typography.titleLarge.copy(lineBreak = LineBreak.Heading, fontWeight = FontWeight.Bold),
                        textAlign = TextAlign.Center,
                    )
                    if (hint != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            hint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
