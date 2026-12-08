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
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.PersonAddAlt
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SearchOff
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
import androidx.compose.ui.platform.LocalContext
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
    Liked(Icons.Rounded.FavoriteBorder, "Belum ada lagu Disukai", "Ketuk tombol suka di lagu mana pun, nanti tersimpan di sini.", "Cari lagu", 1),
    History(Icons.Rounded.History, "Riwayat masih kosong", "Lagu yang kamu putar akan muncul di sini.", "Mulai memutar", 0),
    Downloads(Icons.Rounded.Download, "Belum ada unduhan", "Unduh lagu untuk didengar tanpa internet.", "Jelajahi lagu", 0),
    PlaylistSongs(Icons.Rounded.LibraryMusic, "Playlist ini masih kosong", "Tambahkan lagu lewat menu titik tiga.", null, -1),
    Artists(Icons.Rounded.PersonAddAlt, "Belum ada artis diikuti", "Artis yang kamu ikuti akan muncul di sini.", "Cari artis", 1),
    DeviceSongs(Icons.Rounded.PhoneAndroid, "Tidak ada lagu di perangkat", "Lagu yang tersimpan di HP akan muncul di sini.", null, -1),
    NoResults(Icons.Rounded.SearchOff, "Tidak ada hasil", "Belum ketemu yang cocok.", null, -1),
    NoSongs(Icons.Rounded.LibraryMusic, "Tidak ada lagu di sini", "", null, -1),
    SearchHistory(Icons.Rounded.History, "Belum ada riwayat pencarian", "", null, -1),
    Error(Icons.Rounded.CloudOff, "Gagal memuat", "Terjadi masalah saat memuat.", "Coba lagi", -1),
    Server(Icons.Rounded.CloudOff, "Layanan sedang gangguan", "Coba beberapa saat lagi.", "Coba lagi", -1),
    PlaybackFail(Icons.Rounded.MusicOff, "Lagu tidak bisa diputar", "Mungkin sudah dihapus atau dibatasi.", "Coba lagi", -1),
    Crash(Icons.Rounded.Warning, "Olyuno berhenti tiba-tiba", "Data kamu tetap aman.", "Buka ulang", -1),
    Maintenance(Icons.Rounded.Build, "Sedang dalam perbaikan", "Olyuno akan segera bisa digunakan lagi.", "Periksa lagi", -1),
}

private const val STATUS_URL = "https://olyuno.my.id/status"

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
    secondary: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    if (kind == EmptyKind.Error) {
        val context = LocalContext.current
        LaunchedEffect(Unit) { app.tunes.data.ErrorReporter.report(context, "load", "Gagal memuat") }
    }
    // Gagal karena server (bukan koneksi pengguna): tampilkan halaman gangguan layanan.
    if (kind == EmptyKind.Error && (hint == t("Server sedang bermasalah, coba lagi nanti") ||
            hint == t("YouTube Music menolak permintaan, coba lagi nanti"))
    ) {
        EmptyState(EmptyKind.Server, modifier, onAction = onAction)
        return
    }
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
                    .background(scheme.surfaceContainerHigh),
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
                    fontSize = 15.sp,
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
            // Halaman gangguan dan perbaikan: tautan ke halaman status di situs Olyuno.
            val statusLink = kind == EmptyKind.Server || kind == EmptyKind.Maintenance
            val linkContext = LocalContext.current
            val secondaryLabel = secondary ?: if (statusLink) t("Lihat status layanan") else null
            val secondaryClick: (() -> Unit)? = onSecondary ?: if (statusLink) {
                {
                    runCatching {
                        linkContext.startActivity(
                            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(STATUS_URL))
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }
            } else null
            if (secondaryLabel != null && secondaryClick != null) {
                val shape = RoundedCornerShape(999.dp)
                Box(
                    Modifier
                        .padding(top = 6.dp)
                        .softClickable(pressedScale = 0.94f, shape = shape, onClick = secondaryClick)
                        .clip(shape)
                        .heightIn(min = 44.dp)
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(secondaryLabel, color = scheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}
