package app.tunes.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tunes.MainViewModel
import app.tunes.data.PlayRow
import app.tunes.data.toStats
import app.tunes.i18n.t
import app.tunes.innertube.AccountInfo
import app.tunes.player.PlayerState
import kotlinx.coroutines.flow.map

/**
 * Halaman Profil Anda (andaPage == 19), dibuka dari baris akun di tab Anda atau Pengaturan.
 * Isi: foto + nama + email + status terhubung, tiga angka ringkas (hari streak, lagu diputar, waktu dengar),
 * kartu Akun (Nama Olyuno bisa diganti, Akun Google, Sinkronisasi), dan Keluar di kartu sendiri di bawah.
 */
@Composable
fun ProfilePage(
    account: AccountInfo,
    hasCustomName: Boolean,
    googleLabel: String,
    onRenameAccount: (String) -> Unit,
    hasCustomPhoto: Boolean,
    onPickPhoto: (Uri) -> Unit,
    onResetPhoto: () -> Unit,
    autoSync: Boolean,
    onAutoSyncChange: (Boolean) -> Unit,
    onLogout: () -> Unit,
    vm: MainViewModel,
    player: PlayerState,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
    /** Teks status di bawah email; bawaan untuk akun YouTube Music. */
    statusText: String = t("Terhubung ke YouTube Music"),
    /** Baris Sinkronisasi (riwayat putar ke YouTube Music): hanya untuk akun YouTube Music. */
    showSync: Boolean = true,
) {
    var renaming by rememberSaveable { mutableStateOf(false) }
    // Sheet foto profil: dibuka dari tombol Edit profil atau ketukan di foto.
    var photoSheet by rememberSaveable { mutableStateOf(false) }
    // Pemilih gambar bawaan Android (tanpa izin penyimpanan).
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onPickPhoto(uri)
    }
    val streak by vm.streak.collectAsStateWithLifecycle()
    // Semua waktu (from = 0): jumlah putaran dan perkiraan total waktu dengar.
    val rows: List<PlayRow>? by remember { vm.playRows(0L).map<List<PlayRow>, List<PlayRow>?> { it } }
        .collectAsStateWithLifecycle(initialValue = null)
    val stats = remember(rows) { rows?.toStats(1) }

    SubPage(title = t("Profil Anda"), vm = vm, player = player, onBack = onBack, onOpenPlayer = onOpenPlayer) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = LocalTopInset.current, bottom = 16.dp + LocalBottomInset.current),
        ) {
            // Kepala profil.
            Column(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Foto bisa diketuk (buka sheet foto); lencana kamera kecil di pojok kanan bawah sebagai petunjuk.
                Box(Modifier.size(92.dp)) {
                    Artwork(
                        url = account.photoUrl,
                        modifier = Modifier.size(92.dp).softClickable(pressedScale = 0.97f) { photoSheet = true },
                        shape = CircleShape,
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 2.dp, y = 2.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.PhotoCamera,
                            contentDescription = t("Ubah foto"),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Text(
                    account.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 12.dp),
                )
                if (account.email != null) {
                    Text(
                        account.email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Row(
                    Modifier
                        .padding(top = 10.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(glassContainer(MaterialTheme.colorScheme.surfaceContainerHigh))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF34C759)))
                    Spacer(Modifier.width(6.dp))
                    Text(statusText, style = MaterialTheme.typography.bodySmall)
                }
                // Tombol Edit profil: membuka sheet yang sama dengan ketukan di foto.
                Text(
                    t("Edit profil"),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .softClickable(pressedScale = 0.97f, shape = RoundedCornerShape(20.dp)) { photoSheet = true }
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 20.dp, vertical = 9.dp),
                )
            }

            // Tiga angka ringkas.
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassContainer(MaterialTheme.colorScheme.surfaceContainerHigh))
                    .height(IntrinsicSize.Min)
                    .padding(vertical = 14.dp),
            ) {
                StatCell(streak.current.toString(), t("Hari streak"))
                StatDivider()
                StatCell(stats?.let { formatCount(it.total) } ?: "–", t("Lagu diputar"))
                StatDivider()
                StatCell(stats?.let { formatListen(it.totalSec) } ?: "–", t("Waktu dengar"))
            }

            // Akun.
            SectionTitle(t("Akun"))
            MenuGroup(top = 0.dp) {
                ProfileRow(label = t("Nama Olyuno"), onClick = { renaming = true }) {
                    Text(
                        account.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).padding(start = 12.dp),
                    )
                    Icon(
                        IosIcons.Edit,
                        contentDescription = t("Ganti nama"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 10.dp).size(20.dp),
                    )
                }
                ProfileDivider()
                ProfileRow(label = t("Akun Google")) {
                    Text(
                        googleLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        // Email tampil penuh: tanpa bobot, jadi diukur lebih dulu dan mengambil lebar yang dibutuhkan;
                        // kalau tetap terlalu panjang, turun ke baris berikutnya (rata kanan), tidak dipotong "…".
                        textAlign = TextAlign.End,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
                if (showSync) {
                    ProfileDivider()
                    val toggle = rememberSmoothToggle(autoSync, onAutoSyncChange)
                    ProfileRow(label = t("Sinkronisasi"), onClick = toggle::flip) {
                        SmoothSwitch(toggle)
                    }
                }
            }

            // Keluar: kartu sendiri di bawah. YouTube Music merah; akun Olyuno bergaya baris menu biasa.
            MenuGroup(top = 22.dp) {
                if (showSync) {
                    ProfileRow(
                        label = t("Keluar"),
                        labelColor = MaterialTheme.colorScheme.error,
                        leading = { MenuBadge(Icons.AutoMirrored.Rounded.Logout, destructive = true) },
                        onClick = onLogout,
                    )
                } else {
                    MenuItem(Icons.AutoMirrored.Rounded.Logout, t("Keluar"), onLogout)
                }
            }
        }
    }

    if (photoSheet) {
        ProfilePhotoSheet(
            account = account,
            hasCustomPhoto = hasCustomPhoto,
            onChoose = { pickPhoto.launch("image/*") },
            onReset = onResetPhoto,
            onDismiss = { photoSheet = false },
        )
    }

    if (renaming) {
        RenameAccountDialog(
            current = account.name,
            canReset = hasCustomName,
            onSave = {
                onRenameAccount(it)
                renaming = false
            },
            onDismiss = { renaming = false },
        )
    }
}

/** Sheet foto profil (gaya sheet Olyuno): kepala dengan foto dan nama, lalu Ubah foto (dan Pakai foto asli kalau sudah diganti). */
@Composable
private fun ProfilePhotoSheet(
    account: AccountInfo,
    hasCustomPhoto: Boolean,
    onChoose: () -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    IosSheet(onDismiss = onDismiss) { dismiss ->
        IosCard {
            SheetMenuHeader(title = account.name, subtitle = t("Foto profil")) {
                Artwork(account.photoUrl, Modifier.size(48.dp), CircleShape)
            }
            SheetMenuItem(t("Ubah foto"), Icons.Rounded.AddPhotoAlternate) { onChoose(); dismiss() }
            if (hasCustomPhoto) {
                SheetMenuItem(t("Pakai foto asli"), Icons.Rounded.Restore) { onReset(); dismiss() }
            }
        }
    }
}

/** Satu baris kartu Profil: label di kiri (ikon di depannya opsional), isi kanan lewat [trailing]. */
@Composable
private fun ProfileRow(
    label: String,
    labelColor: Color = Color.Unspecified,
    leading: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    // SpaceBetween: sisi kiri (ikon + label) mepet kiri, sisi kanan ([trailing]) selalu mentok kanan. Dulu pakai
    // Spacer berbobot, tapi label berbobot fill=false meninggalkan sisa ruang yang hilang, jadi toggle berhenti
    // di tengah-kanan dan tidak mepet tepi kartu.
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.softClickable(pressedScale = 0.98f, onClick = onClick) else Modifier)
            .heightIn(min = 54.dp)
            .padding(horizontal = 20.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f, fill = false), verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(14.dp))
            }
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                color = labelColor,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) { trailing() }
    }
}

@Composable
private fun ProfileDivider() {
    androidx.compose.material3.HorizontalDivider(
        modifier = Modifier,
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
    )
}

@Composable
private fun RowScope.StatCell(value: String, label: String) {
    Column(
        Modifier.weight(1f).padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StatDivider() {
    Box(
        Modifier
            .width(1.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    )
}

private fun formatCount(n: Int): String = java.text.NumberFormat.getIntegerInstance().format(n)

/** Total waktu dengar: "86 j" kalau sudah sejam atau lebih, selain itu "N mnt". */
private fun formatListen(totalSec: Long): String {
    val hours = totalSec / 3600
    return if (hours >= 1) "$hours ${t("j")}" else "${totalSec / 60} ${t("mnt")}"
}
