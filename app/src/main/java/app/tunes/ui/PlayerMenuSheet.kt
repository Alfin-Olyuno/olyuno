package app.tunes.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.tunes.data.SleepTimerState
import app.tunes.i18n.t

/**
 * Menu singkat di halaman player (tombol titik tiga di sebelah "Sedang diputar"), gaya action sheet iOS.
 * Dua kartu: aksi (Timer tidur, Unduh, Mulai radio, Tambah ke playlist, Olyuno AI) dan kontrol
 * (slider volume perangkat, Normalisasi volume, Jaga layar tetap hidup), lalu kartu Tutup.
 */
@Composable
fun PlayerMenuSheet(
    sleep: SleepTimerState,
    onOpenSleepTimer: () -> Unit,
    downloaded: Boolean,
    downloadProgress: Float?,
    downloadFailed: Boolean,
    onDownload: () -> Unit,
    /** Lagu perangkat: "Mulai radio" disembunyikan (butuh id YouTube). */
    isLocal: Boolean,
    onStartRadio: () -> Unit,
    onAddToPlaylist: () -> Unit,
    /** Alur Pilih lagu > Buat poster. */
    onPoster: () -> Unit,
    /** Buka Olyuno AI untuk lagu yang sedang diputar (dulu ada di menu lirik). */
    onOpenAi: () -> Unit,
    normalizeVolume: Boolean,
    onNormalizeVolumeChange: (Boolean) -> Unit,
    /** Sama dengan "Jaga layar tetap hidup" di menu lirik dan Pengaturan > Lirik (satu pengaturan yang sama). */
    keepAwake: Boolean,
    onKeepAwakeChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    IosSheet(onDismiss = onDismiss, closeLabel = t("Tutup")) {
        IosCard {
            IosCardTitle(t("Pemutaran"))
            SleepTimerButton(sleepTimerLabel(sleep), onOpenSleepTimer, ios = true)
            DownloadButton(downloaded, downloadProgress, downloadFailed, onDownload, ios = true)
            if (!isLocal) {
                IosActionRow(t("Mulai radio"), Icons.Rounded.Radio, onClick = onStartRadio)
            }
            IosActionRow(t("Tambah ke playlist"), Icons.Rounded.LibraryAdd, onClick = onAddToPlaylist)
            IosActionRow(t("Buat poster"), Icons.Rounded.Image, onClick = onPoster)
            IosActionRow(t("Olyuno AI"), OlyunoAiIcon, onClick = onOpenAi)
        }
        IosCard {
            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
                DeviceVolumeSlider()
            }
            ToggleRow(t("Normalisasi volume"), normalizeVolume, ios = true, onChange = onNormalizeVolumeChange)
            ToggleRow(t("Jaga layar tetap hidup"), keepAwake, ios = true, onChange = onKeepAwakeChange)
        }
    }
}
