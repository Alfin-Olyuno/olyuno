package app.tunes.ui

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tunes.i18n.t

/**
 * Dialog konfirmasi hapus yang seragam: judul & keterangan di tengah, tombol Batal (teks) dan Oke (merah, membulat).
 */
@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmText: String = t("Hapus"),
    dismissText: String = t("Batal"),
) {
    val scheme = MaterialTheme.colorScheme
    IosDialog(
        onDismiss = onDismiss,
        title = title,
        message = message,
        actions = listOf(
            IosAction(dismissText, onDismiss, tone = IosTone.Plain),
            IosAction(confirmText, onConfirm, tone = IosTone.Destructive, bold = true),
        ),
    )
}
