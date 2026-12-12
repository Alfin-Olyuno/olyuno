package app.tunes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tunes.i18n.t
import kotlinx.coroutines.launch

/*
 * Bahan bangunan gaya iOS untuk sheet aksi dan menu titik tiga:
 *  - [IosSheet]  : dua kartu melayang (isi + tombol Batal/Tutup terpisah), sama seperti [ChoiceActionSheet].
 *  - [IosCard]   : satu kartu bersudut besar; sheet boleh punya beberapa kartu (mis. aksi dan kontrol).
 *  - [IosRow]    : baris dengan garis tipis di atasnya; label kiri, ikon / kontrol kanan.
 *  - [IosDropdownMenu] + [IosMenuItem]: context menu iOS (sudut 14dp, garis tipis, ikon di kanan, aksi hapus merah).
 * Warna kartu dan teks sheet mengikuti SheetStyle.kt, jadi ikut "Warna tampilan".
 */

/** Sudut kartu sheet; sama dengan [ChoiceActionSheet] supaya semua action sheet seragam. */
val IosCardShape = RoundedCornerShape(28.dp)

private val IosMenuShape = RoundedCornerShape(16.dp)

/**
 * Kerangka sheet: latar transparan, kartu-kartu dari [content] melayang dengan jarak 8dp, lalu kartu terpisah
 * berisi tombol [closeLabel]. [content] menerima `dismiss` yang menutup sheet dengan animasi lalu memanggil [onDismiss].
 * Ketuk di luar atau tarik ke bawah langsung memanggil [onDismiss].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IosSheetBody(
    onDismiss: () -> Unit,
    closeLabel: String = t("Batal"),
    content: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val dismiss: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        scrimColor = ModalScrim,
        // Latar sheet transparan: yang terlihat hanya kartu-kartu melayang di dalamnya.
        shape = RoundedCornerShape(0.dp),
        containerColor = Color.Transparent,
        contentColor = sheetContentColor(),
        tonalElevation = 0.dp,
        dragHandle = null,
    ) {
        SheetThemed {
            Column(
                Modifier
                    .fillMaxWidth()
                    // Landscape: layar pendek, isi sheet harus bisa digulir.
                    .sheetDragGuard()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp)
                    .smoothContentSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                content(dismiss)
                IosCard {
                    Box(
                        Modifier.fillMaxWidth().softClickable(onClick = dismiss).padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            closeLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = sheetInk,
                        )
                    }
                }
            }
        }
    }
}

/** Satu kartu melayang di dalam [IosSheet]. */
@Composable
fun IosCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(IosCardShape).background(sheetContainerColor()).pureEdge(IosCardShape),
        content = content,
    )
}

/** Judul di tengah di bagian atas kartu (mis. "Pemutaran"). */
@Composable
fun IosCardTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = sheetInk.copy(alpha = 0.72f),
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 12.dp),
    )
}

/**
 * Baris di dalam [IosCard]: garis tipis di atas ([divider]; matikan untuk baris pertama setelah kepala kartu
 * yang sudah punya batas sendiri), isi disusun mendatar. [onClick] null = baris tidak bisa diketuk (mis. slider).
 */
@Composable
fun IosRow(
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    divider: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val line = sheetInk.copy(alpha = 0.08f)
    Row(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.softClickable(enabled = enabled, onClick = onClick) else Modifier)
            .drawBehind {
                if (divider) drawRect(line, size = Size(size.width, 1.dp.toPx()))
            }
            .heightIn(min = 52.dp)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Satu baris aksi di [IosCard]: label kiri, ikon kanan; [destructive] = merah (aksi hapus). */
@Composable
fun IosActionRow(
    label: String,
    icon: ImageVector,
    destructive: Boolean = false,
    divider: Boolean = true,
    onClick: () -> Unit,
) {
    val ink = if (destructive) MaterialTheme.colorScheme.error else sheetInk
    IosRow(onClick = onClick, divider = divider) {
        Text(
            label,
            color = ink,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Icon(
            icon,
            contentDescription = null,
            tint = if (destructive) ink else sheetInk.copy(alpha = 0.72f),
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * Menu titik tiga gaya context menu iOS: sudut 14dp, bayangan lembut, lebar tetap 230dp.
 * Isinya [IosMenuItem]; item pertama diberi `divider = false`.
 */
@Composable
fun IosDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    app.tunes.ui.theme.AppSchemeScope {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = Modifier.width(230.dp).then(modifier),
        shape = IosMenuShape,
        containerColor = glassMenuColor(),
        tonalElevation = 0.dp,
        shadowElevation = 12.dp,
        border = glassEdge(),
        content = content,
    )
    }
}

/** Satu pilihan di [IosDropdownMenu]: label kiri, ikon kanan, garis tipis di atas, [destructive] = merah. */
@Composable
fun IosMenuItem(
    label: String,
    icon: ImageVector,
    destructive: Boolean = false,
    divider: Boolean = true,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val ink = if (destructive) scheme.error else scheme.onSurface
    val line = scheme.onSurface.copy(alpha = 0.08f)
    Row(
        Modifier
            .fillMaxWidth()
            .softClickable(onClick = onClick)
            .drawBehind {
                if (divider) drawRect(line, size = Size(size.width, 1.dp.toPx()))
            }
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = ink,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Icon(
            icon,
            contentDescription = null,
            tint = if (destructive) ink else scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Sheet khas Olyuno: di dalam layar pemutar tetap memakai tema aplikasi, tidak ikut warna lagu. */
@Composable
fun IosSheet(
    onDismiss: () -> Unit,
    closeLabel: String = t("Batal"),
    content: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
) {
    app.tunes.ui.theme.AppSchemeScope { IosSheetBody(onDismiss, closeLabel, content) }
}
