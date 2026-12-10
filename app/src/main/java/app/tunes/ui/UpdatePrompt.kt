package app.tunes.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.tunes.data.UpdateChecker
import app.tunes.data.UpdateInfo
import app.tunes.data.UpdateResult
import app.tunes.i18n.t

/**
 * Modal versi baru khas Olyuno: judul versi, tanggal, daftar "Yang baru", tombol Nanti dan Unduh.
 * Dipakai di semua jalur: aplikasi dibuka, ketukan notifikasi pembaruan, dan Periksa pembaruan di Tentang Olyuno.
 */
@Composable
fun UpdateDialog(info: UpdateInfo, currentVersion: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val noteContent: (@Composable ColumnScope.() -> Unit)? =
        if (info.notes.isEmpty()) null else {
            {
                Text(
                    t("Yang baru"),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 22.dp, end = 22.dp, bottom = 4.dp),
                )
                info.notes.forEachIndexed { i, n -> IosInfoRow(n, first = i == 0) }
            }
        }
    IosDialog(
        onDismiss = onDismiss,
        title = t("Versi %s tersedia", info.versionName),
        message = if (info.date.isNotBlank()) t("Dari %s · %s", currentVersion, info.date) else null,
        content = noteContent,
        actions = listOf(
            IosAction(t("Nanti"), onDismiss, tone = IosTone.Plain),
            IosAction(
                t("Unduh"),
                {
                    onDismiss()
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(UpdateChecker.DOWNLOAD_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }.onFailure { SystemToast.show(t("Tidak bisa membuka halaman unduhan.")) }
                },
                bold = true,
            ),
        ),
    )
}

/**
 * Pemeriksa pembaruan di tingkat root aplikasi (tanpa pindah halaman):
 *  - Begitu aplikasi dibuka dan layar pembuka selesai ([ready]), cek rilis terbaru sekali; kalau ada versi baru,
 *    modalnya langsung tampil. Gagal cek atau sudah terbaru: diam saja.
 *  - Ketukan notifikasi pembaruan ([forceCheck]): cek lagi dan tampilkan modal di halaman mana pun yang sedang
 *    terbuka. Hasil terbaru atau gagal diberi tahu lewat banner.
 * "Nanti" menutup modal; modal tidak muncul lagi sampai aplikasi dibuka kembali.
 */
@Composable
fun AppUpdatePrompt(ready: Boolean, forceCheck: Boolean, onForceConsumed: () -> Unit) {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    var available by remember { mutableStateOf<UpdateInfo?>(null) }
    var launchChecked by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(ready) {
        if (ready && !launchChecked && version.isNotEmpty()) {
            launchChecked = true
            (UpdateChecker.check(version) as? UpdateResult.Available)?.let { available = it.info }
        }
    }
    LaunchedEffect(forceCheck) {
        if (forceCheck) {
            onForceConsumed()
            if (version.isEmpty()) return@LaunchedEffect
            when (val r = UpdateChecker.check(version)) {
                is UpdateResult.Available -> available = r.info
                UpdateResult.Latest -> TopMessages.show(t("Olyuno kamu sudah versi terbaru."))
                UpdateResult.Failed -> TopMessages.show(t("Gagal memeriksa pembaruan. Periksa koneksi lalu coba lagi."))
            }
        }
    }

    available?.let { info -> UpdateDialog(info, version) { available = null } }
}
