package app.tunes.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tunes.i18n.t

/**
 * Isi keadaan kosong yang seragam. Teks disimpan sebagai kunci Indonesia dan baru diterjemahkan lewat [t] saat
 * digambar, supaya ikut bahasa yang aktif. [tab] = tab tujuan tombol (0 Beranda, 1 Cari); -1 = tanpa tombol bawaan.
 */
enum class EmptyKind(
    val icon: ImageVector,
    val title: String,
    val hint: String,
    val action: String?,
    val tab: Int,
) {
    Liked(Icons.Outlined.FavoriteBorder, "Belum ada lagu Disukai", "Ketuk tombol suka di lagu mana pun, nanti tersimpan di sini.", "Cari lagu", 1),
    History(Icons.Outlined.History, "Riwayat masih kosong", "Lagu yang kamu putar akan muncul di sini.", "Mulai memutar", 0),
    Downloads(Icons.Outlined.Download, "Belum ada unduhan", "Unduh lagu untuk didengar tanpa internet.", "Jelajahi lagu", 0),
    PlaylistSongs(Icons.Outlined.LibraryMusic, "Playlist ini masih kosong", "Tambahkan lagu lewat menu titik tiga.", null, -1),
    Artists(Icons.Outlined.PersonAddAlt, "Belum ada artis diikuti", "Artis yang kamu ikuti akan muncul di sini.", "Cari artis", 1),
    DeviceSongs(Icons.Outlined.PhoneAndroid, "Tidak ada lagu di perangkat", "Lagu yang tersimpan di HP akan muncul di sini.", null, -1),
    NoResults(Icons.Outlined.SearchOff, "Tidak ada hasil", "Belum ketemu yang cocok.", null, -1),
    NoSongs(Icons.Outlined.LibraryMusic, "Tidak ada lagu di sini", "", null, -1),
    SearchHistory(Icons.Outlined.History, "Belum ada riwayat pencarian", "", null, -1),
    Error(Icons.Outlined.CloudOff, "Gagal memuat", "Terjadi masalah saat memuat.", "Coba lagi", -1),
}

private val RiseEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

/**
 * Keadaan kosong: lingkaran 84dp berbingkai tipis berisi ikon garis, judul, penjelasan, lalu tombol (opsional).
 * Gaya lingkaran sama dengan ikon HP di layar Perangkat (tab Cari). Muncul dengan fade naik 8dp; "Animasi smooth"
 * mati = langsung tampil tanpa gerak.
 */
@Composable
fun EmptyState(
    kind: EmptyKind,
    modifier: Modifier = Modifier,
    title: String? = null,
    hint: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val smooth = LocalSmoothAnim.current
    val progress = remember { Animatable(if (smooth) 0f else 1f) }
    LaunchedEffect(smooth) {
        if (smooth) progress.animateTo(1f, tween(400, easing = RiseEasing)) else progress.snapTo(1f)
    }
    Box(
        modifier.fillMaxSize().padding(top = LocalTopInset.current).padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.graphicsLayer {
                alpha = progress.value
                translationY = (1f - progress.value) * 8f * density
            },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHigh)
                    .border(1.5.dp, scheme.outlineVariant.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(kind.icon, null, tint = scheme.onSurface, modifier = Modifier.size(34.dp)) }
            Spacer(Modifier.size(20.dp))
            Text(
                title ?: t(kind.title),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )
            val hintText = hint ?: if (kind.hint.isBlank()) "" else t(kind.hint)
            if (hintText.isNotBlank()) {
                Text(
                    hintText,
                    fontSize = 14.5.sp,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp).widthIn(max = 300.dp),
                )
            }
            if (kind.action != null && onAction != null) {
                Spacer(Modifier.size(22.dp))
                val shape = RoundedCornerShape(999.dp)
                Box(
                    Modifier
                        .softClickable(pressedScale = 0.94f, shape = shape, onClick = onAction)
                        .clip(shape)
                        .background(scheme.primary)
                        .heightIn(min = 44.dp)
                        .padding(horizontal = 34.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(t(kind.action), color = scheme.onPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}
