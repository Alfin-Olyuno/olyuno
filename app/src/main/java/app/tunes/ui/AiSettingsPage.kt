package app.tunes.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tunes.MainViewModel
import app.tunes.data.AiModel
import app.tunes.i18n.t
import app.tunes.player.PlayerState

/**
 * Pengaturan > Olyuno AI: pilihan model, simpan/hapus riwayat chat, dan penjelasan privasi.
 * Memakai gaya MenuGroup/MenuRow yang sama dengan halaman Pengaturan lain.
 */
@Composable
fun AiSettingsPage(
    vm: MainViewModel,
    player: PlayerState,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
) {
    val model by vm.aiPrefs.model.collectAsStateWithLifecycle()
    val saveHistory by vm.aiPrefs.saveHistory.collectAsStateWithLifecycle()
    val history by vm.bedahHistory.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }

    SubPage(title = t("Olyuno AI"), vm = vm, player = player, onBack = onBack, onOpenPlayer = onOpenPlayer) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = LocalTopInset.current, bottom = 16.dp + LocalBottomInset.current),
        ) {
            SectionTitle(t("Model"))
            MenuGroup {
                AiModel.entries.forEachIndexed { i, m ->
                    if (i > 0) MenuDivider()
                    MenuRow(
                        leading = { RadioButton(selected = m == model, onClick = null) },
                        label = m.label,
                        description = t(
                            if (m == AiModel.Olyuno10) "Model buatan Olyuno, berjalan di server Olyuno."
                            else "Model dari Google. Permintaan dikirim ke Google.",
                        ),
                        onClick = { if (m != model) vm.aiPrefs.setModel(m) },
                    )
                }
            }

            SectionTitle(t("Riwayat"))
            MenuGroup {
                SwitchMenuRow(
                    leading = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(24.dp)) },
                    label = t("Simpan riwayat chat"),
                    description = t("Obrolan baru disimpan di perangkat dan muncul di Riwayat chat."),
                    checked = saveHistory,
                    onChange = vm.aiPrefs::setSaveHistory,
                )
                MenuDivider()
                MenuRow(
                    leading = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(24.dp)) },
                    label = t("Hapus riwayat Olyuno AI"),
                    description = if (history.isEmpty()) t("Belum ada obrolan tersimpan") else t("%d obrolan tersimpan", history.size),
                    dimmed = history.isEmpty(),
                    onClick = if (history.isEmpty()) null else ({ confirmDelete = true }),
                )
            }

            SectionTitle(t("Privasi"))
            MenuGroup {
                Text(
                    t("Pertanyaan, judul lagu, nama artis, lirik, dan hasil pencarian yang kamu minta lewat Olyuno AI dikirim ke server Olyuno."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                )
                MenuDivider()
                Text(
                    t("Data itu juga dikirim ke Google kalau kamu memakai Gemini 3.5 Flash, atau kalau Olyuno 1.0 sedang dialihkan ke Gemini. Di paket gratis, Google bisa memakainya untuk mengembangkan produknya."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                )
                MenuDivider()
                Text(
                    t("Server hanya memakai ID acak perangkat untuk membatasi jumlah pemakaian. ID ini tidak ikut dicadangkan."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                )
            }
        }
    }

    if (confirmDelete) {
        ConfirmDeleteDialog(
            title = t("Hapus semua riwayat?"),
            message = t("Semua obrolan akan dihapus dan tidak bisa dikembalikan."),
            onConfirm = {
                confirmDelete = false
                vm.clearBedahHistory()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}
