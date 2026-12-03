package app.tunes.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.tunes.MainViewModel
import app.tunes.data.LocalPlaylist
import app.tunes.i18n.t

/**
 * Menu titik tiga satu playlist di "Playlist saya", tampil sebagai bottom sheet (sama gayanya dengan menu lagu).
 * Isi: Putar, Acak, Tambah ke antrean, Ganti nama, bagian YouTube Music (kirim / perbarui / buka / bagikan tautan /
 * lepas tautan), lalu Hapus playlist. [ytId] != null = playlist ini sudah dikirim ke akun YouTube Music.
 * Mengirim ke YouTube Music butuh login: kalau belum masuk, yang muncul hanya pesan untuk masuk dulu.
 */
@Composable
fun PlaylistMenuSheet(
    vm: MainViewModel,
    playlist: LocalPlaylist,
    ytId: String?,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val songs = playlist.songs
    val link = ytId?.let { "https://music.youtube.com/playlist?list=" + it.removePrefix("VL") }.orEmpty()

    IosSheet(onDismiss = onDismiss) { dismiss ->
        IosCard {
            SheetMenuHeader(
                title = playlist.name,
                subtitle = t("%d lagu", songs.size) + if (ytId != null) " · YouTube Music" else "",
            ) {
                PlaylistCover(songs, Modifier.size(48.dp), RoundedCornerShape(12.dp))
            }
            if (songs.isNotEmpty()) {
                SheetMenuItem(t("Putar"), Icons.Rounded.PlayArrow) { vm.playList(songs, 0); dismiss() }
                SheetMenuItem(t("Acak"), Icons.Rounded.Shuffle) { vm.playList(songs.shuffled(), 0); dismiss() }
                SheetMenuItem(t("Tambah semua ke antrean"), Icons.Rounded.QueueMusic) {
                    vm.addAllToQueue(songs)
                    TopMessages.show(t("%d lagu ditambahkan ke antrean", songs.size))
                    dismiss()
                }
            }
            SheetMenuItem(t("Ganti nama"), Icons.Rounded.Edit) { onRename(); dismiss() }

            if (ytId == null) {
                SheetMenuItem(t("Tambahkan ke YouTube Music"), Icons.Rounded.CloudUpload) {
                    vm.pushPlaylistToYt(playlist); dismiss()
                }
            } else {
                SheetMenuItem(t("Perbarui di YouTube Music"), Icons.Rounded.Sync) {
                    vm.pushPlaylistToYt(playlist); dismiss()
                }
                SheetMenuItem(t("Buka di YouTube Music"), Icons.Rounded.Link) {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }.onFailure { TopMessages.show(t("Tidak ada aplikasi untuk membuka tautan")) }
                    dismiss()
                }
                SheetMenuItem(t("Bagikan tautan"), Icons.Rounded.Share) {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, link)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }.onFailure { TopMessages.show(t("Tidak ada aplikasi untuk berbagi")) }
                    dismiss()
                }
                SheetMenuItem(t("Lepas tautan YouTube Music"), Icons.Rounded.LinkOff) {
                    vm.unlinkPlaylist(playlist.id); dismiss()
                }
            }
            SheetMenuItem(t("Hapus playlist"), Icons.Rounded.Delete, destructive = true) { onDelete(); dismiss() }
        }
    }
}
