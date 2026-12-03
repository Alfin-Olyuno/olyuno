package app.tunes.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tunes.innertube.SongItem

/**
 * Menu titik tiga untuk satu lagu, gaya action sheet iOS: kartu melayang berisi kepala (sampul, judul, artis)
 * dan deretan [SheetMenuItem] di bawahnya, lalu kartu Batal terpisah. [content] menerima `dismiss` yang
 * menutup sheet dengan animasi geser turun lalu memanggil [onDismiss].
 */
@Composable
fun SongMenuSheet(
    song: SongItem,
    onDismiss: () -> Unit,
    content: @Composable (dismiss: () -> Unit) -> Unit,
) {
    IosSheet(onDismiss = onDismiss) { dismiss ->
        IosCard {
            SheetMenuHeader(title = song.title, subtitle = song.artist) {
                Artwork(song.thumbnail, Modifier.size(48.dp), RoundedCornerShape(12.dp))
            }
            content(dismiss)
        }
    }
}

/** Kepala kartu menu: gambar kecil di kiri, judul dan keterangan di kanannya. */
@Composable
fun SheetMenuHeader(title: String, subtitle: String, cover: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        cover()
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = sheetInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                fontWeight = FontWeight.SemiBold,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    color = sheetInk.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                )
            }
        }
    }
}

/**
 * Satu baris aksi di kartu menu: label di kiri, ikon di kanan, garis tipis di atasnya.
 * [destructive] = merah (aksi hapus). Parameter ini sengaja sebelum [onClick] supaya lambda tetap bisa
 * ditulis di luar kurung.
 */
@Composable
fun SheetMenuItem(label: String, icon: ImageVector, destructive: Boolean = false, onClick: () -> Unit) {
    IosActionRow(label, icon, destructive, onClick = onClick)
}
