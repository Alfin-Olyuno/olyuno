package app.tunes.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.lerp
import app.tunes.lyrics.Languages
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.tunes.i18n.t

/**
 * Menu titik tiga di layar lirik: [Muat ulang] [Salin] di atas, garis pemisah, lalu pengaturan
 * "Mengikuti per lirik", "Terjemahkan lirik", dan "Bagikan lirik". Sementara baru tampilan;
 * fungsinya dihubungkan lewat callback.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsMenuSheet(
    followLine: Boolean,
    onFollowLineChange: (Boolean) -> Unit,
    translate: Boolean,
    onTranslateChange: (Boolean) -> Unit,
    romanize: Boolean,
    onRomanizeChange: (Boolean) -> Unit,
    targetLang: String,
    onTargetLangChange: (String) -> Unit,
    sourceLabel: String,
    onOpenSource: () -> Unit,
    keepAwake: Boolean,
    onKeepAwakeChange: (Boolean) -> Unit,
    offsetMs: Int,
    onNudgeOffset: (Int) -> Unit,
    onResetOffset: () -> Unit,
    onRefresh: () -> Unit,
    onCopy: () -> Unit,
    onSearch: () -> Unit,
    onShare: () -> Unit,
    onPoster: () -> Unit,
    onDismiss: () -> Unit,
) {
    IosSheet(onDismiss = onDismiss, closeLabel = t("Tutup")) {
        IosCard {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ActionTile(Icons.Rounded.Refresh, t("Muat ulang"), onRefresh, Modifier.weight(1f))
                ActionTile(Icons.Rounded.ContentCopy, t("Salin lirik"), onCopy, Modifier.weight(1f))
            }
            SearchLyricsButton(onSearch, ios = true)
            ToggleRow(t("Mengikuti per lirik"), followLine, ios = true, onChange = onFollowLineChange)
            ToggleRow(t("Terjemahkan lirik"), translate, ios = true, onChange = onTranslateChange)
            SmoothVisibility(visible = translate) {
                LanguagePicker(targetLang, onTargetLangChange, ios = true)
            }
            ToggleRow(t("Romanisasi lirik"), romanize, ios = true, onChange = onRomanizeChange)
            SourceButton(t(sourceLabel), onOpenSource, ios = true)
            OffsetRow(offsetMs, onNudgeOffset, onResetOffset, ios = true)
            ToggleRow(t("Jaga layar tetap hidup"), keepAwake, ios = true, onChange = onKeepAwakeChange)
            PosterRow(onPoster)
            IosActionRow(t("Bagikan"), Icons.Rounded.Share, onClick = onShare)
        }
    }
}

/** Baris "Buat poster" (di atas "Bagikan"): latar tipis dan lencana "Baru"; membuka alur Pilih lagu > Buat poster. */
@Composable
private fun PosterRow(onClick: () -> Unit) {
    IosRow(onClick = onClick, modifier = Modifier.background(sheetInk.copy(alpha = 0.06f))) {
        Text(
            t("Buat poster"),
            color = sheetInk,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Text(
            t("Baru"),
            color = MaterialTheme.colorScheme.onPrimary,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.primary)
                .padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

/**
 * Tombol "Unduh": mengunduh lagu yang sedang diputar. Setelah selesai lagunya muncul di halaman Diunduh.
 * Status di kanan: ikon unduh (belum), persen (sedang berjalan), "Gagal" (bisa diketuk lagi), atau
 * "Sudah diunduh" (tidak bisa diketuk lagi).
 */
@Composable
internal fun DownloadButton(
    downloaded: Boolean,
    progress: Float?,
    failed: Boolean,
    onClick: () -> Unit,
    /** true = baris gaya iOS (garis tipis di atas, tanpa sudut) untuk sheet Pemutaran. */
    ios: Boolean = false,
) {
    val busy = progress != null
    val enabled = !downloaded && !busy
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val body: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        Text(
            t("Unduh"),
            color = sheetInk,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (ios) FontWeight.Medium else null,
            modifier = Modifier.weight(1f),
        )
        when {
            downloaded -> {
                Text(
                    t("Sudah diunduh"),
                    color = sheetInk.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Rounded.Check, contentDescription = null, tint = sheetInk.copy(alpha = 0.72f))
            }
            busy -> {
                Text(
                    t("Mengunduh %d%%", ((progress ?: 0f) * 100).toInt()),
                    color = sheetInk.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            failed -> {
                Text(
                    t("Gagal, ketuk untuk coba lagi"),
                    color = sheetInk.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            else -> Icon(Icons.Rounded.Download, contentDescription = null, tint = sheetInk.copy(alpha = 0.72f))
        }
    }
    if (ios) {
        IosRow(onClick = onClick, enabled = enabled, content = body)
    } else {
        Row(
            Modifier
                .fillMaxWidth()
                .pressScale(source, 0.97f)
                .clip(RoundedCornerShape(16.dp))
                .pressClickable(source, enabled = enabled, onClick = onClick)
                .heightIn(min = 56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = body,
        )
    }
}

/** Baris "Sumber lirik" (tanpa kotak dan tanpa panah, seperti baris toggle) dengan nama layanan saat ini; diketuk membuka sheet pilihan layanan lirik. */
@Composable
private fun SourceButton(label: String, onClick: () -> Unit, ios: Boolean = false) {
    val body: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        Text(
            t("Sumber lirik"),
            color = sheetInk,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (ios) FontWeight.Medium else null,
            modifier = Modifier.weight(1f),
        )
        Text(
            label,
            color = sheetInk.copy(alpha = 0.72f),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (ios) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = sheetInk.copy(alpha = 0.5f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
    if (ios) {
        IosRow(onClick = onClick, content = body)
    } else {
        Row(
            Modifier
                .fillMaxWidth()
                .softClickable(pressedScale = 0.985f, shape = RoundedCornerShape(16.dp), onClick = onClick)
                .clip(RoundedCornerShape(16.dp))
                .heightIn(min = 56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = body,
        )
    }
}

/** Tombol "Timer tidur" dengan status saat ini (Mati / sisa waktu / Akhir lagu); diketuk membuka sheet timer tidur. */
@Composable
internal fun SleepTimerButton(label: String, onClick: () -> Unit, ios: Boolean = false) {
    val body: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        Text(
            t("Timer tidur"),
            color = sheetInk,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (ios) FontWeight.Medium else null,
            modifier = Modifier.weight(1f),
        )
        Text(
            label,
            color = sheetInk.copy(alpha = 0.72f),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    if (ios) {
        IosRow(onClick = onClick, content = body)
    } else {
        Row(
            Modifier
                .fillMaxWidth()
                .softClickable(pressedScale = 0.985f, shape = RoundedCornerShape(16.dp), onClick = onClick)
                .clip(RoundedCornerShape(16.dp))
                .heightIn(min = 56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = body,
        )
    }
}

/** Tombol "Pilih bahasa" yang membuka dropdown bahasa tujuan terjemahan. */
@Composable
private fun LanguagePicker(selected: String, onSelect: (String) -> Unit, ios: Boolean = false) {
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        val body: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
            Text(
                t("Pilih bahasa"),
                color = sheetInk,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (ios) FontWeight.Medium else null,
                modifier = Modifier.weight(1f),
            )
            Text(
                Languages.nameOf(selected),
                color = sheetInk.copy(alpha = 0.72f),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (ios) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = sheetInk.copy(alpha = 0.5f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (ios) {
            IosRow(onClick = { expanded = true }, content = body)
        } else {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { expanded = true }
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = body,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 320.dp),
            shape = RoundedCornerShape(20.dp),
            containerColor = windowContainer(
                if (sheetIsLight()) lerp(Color.White, MaterialTheme.colorScheme.primary, 0.07f)
                else lerp(MaterialTheme.colorScheme.surfaceContainerHigh, Color.White, 0.12f),
            ),
            border = glassEdge(),
        ) {
            Languages.all.forEach { lang ->
                DropdownMenuItem(
                    text = {
                        Text(
                            lang.name,
                            color = sheetInk,
                            fontWeight = if (lang.code == selected) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    trailingIcon = {
                        if (lang.code == selected) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    onClick = {
                        onSelect(lang.code)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun ActionTile(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(
        modifier
            .pressScale(source, 0.96f)
            .clip(RoundedCornerShape(16.dp))
            .background(sheetInk.copy(alpha = 0.1f))
            .pressClickable(source, onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = sheetInk, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(5.dp))
        Text(label, color = sheetInk, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun ToggleRow(label: String, checked: Boolean, ios: Boolean = false, ink: Color? = null, onChange: (Boolean) -> Unit) {
    val inkC = ink ?: sheetInk
    val toggle = rememberSmoothToggle(checked, onChange)
    val body: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        Text(
            label,
            color = inkC,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (ios) FontWeight.Medium else null,
            modifier = Modifier.weight(1f),
        )
        SmoothSwitch(
            toggle = toggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = inkC.copy(alpha = 0.8f),
                uncheckedTrackColor = inkC.copy(alpha = 0.12f),
                uncheckedBorderColor = inkC.copy(alpha = 0.4f),
            ),
        )
    }
    if (ios) {
        IosRow(onClick = toggle::flip, content = body)
    } else {
        Row(
            Modifier
                .fillMaxWidth()
                .softClickable(pressedScale = 0.985f, shape = RoundedCornerShape(16.dp), onClick = toggle::flip)
                .clip(RoundedCornerShape(16.dp))
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = body,
        )
    }
}

/**
 * Baris toggle yang tidak bisa dipakai (fitur belum aktif / terhalang): tampil abu-abu, posisi mati,
 * tidak bisa diketuk. [hint] menjelaskan kenapa dan apa yang perlu dilakukan.
 */
@Composable
internal fun DisabledToggleRow(label: String, hint: String? = null, ink: Color? = null) {
    val inkC = ink ?: sheetInk
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = inkC.copy(alpha = 0.38f), style = MaterialTheme.typography.bodyLarge)
            if (hint != null) {
                Text(hint, color = inkC.copy(alpha = 0.38f), style = MaterialTheme.typography.bodySmall)
            }
        }
        androidx.compose.foundation.layout.Box(Modifier.alpha(0.38f)) { IosSwitch(checked = false, onCheckedChange = {}) }
    }
}

/** Baris "Cari lirik": membuka sheet pencarian di dalam lirik lagu yang sedang diputar. */
@Composable
internal fun SearchLyricsButton(onClick: () -> Unit, ios: Boolean = false) {
    val body: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        Text(
            t("Cari lirik"),
            color = sheetInk,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (ios) FontWeight.Medium else null,
            modifier = Modifier.weight(1f),
        )
        Icon(
            Icons.Rounded.Search,
            contentDescription = null,
            tint = if (ios) sheetInk.copy(alpha = 0.72f) else sheetInk,
            modifier = Modifier.size(if (ios) 22.dp else 24.dp),
        )
    }
    if (ios) {
        IosRow(onClick = onClick, content = body)
    } else {
        Row(
            Modifier
                .fillMaxWidth()
                .softClickable(pressedScale = 0.985f, shape = RoundedCornerShape(16.dp), onClick = onClick)
                .clip(RoundedCornerShape(16.dp))
                .heightIn(min = 56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = body,
        )
    }
}

/**
 * Geser waktu lirik untuk lagu ini. "+" membuat lirik tampil lebih cepat (untuk lirik yang terlambat),
 * "−" lebih lambat. Tahan tombol untuk menggeser terus. Nilai disimpan per lagu.
 */
@Composable
private fun OffsetRow(offsetMs: Int, onNudge: (Int) -> Unit, onReset: () -> Unit, ios: Boolean = false) {
    val inner: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                t("Geser waktu lirik"),
                color = sheetInk,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (ios) FontWeight.Medium else null,
                modifier = Modifier.weight(1f),
            )
            OffsetControls(offsetMs, sheetInk, onNudge)
        }
        OffsetResetLink(offsetMs, onReset)
    }
    if (ios) {
        IosRow(onClick = null) {
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) { inner() }
        }
    } else {
        Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp)) { inner() }
    }
}

/** Tombol − / nilai / + untuk geser waktu lirik; dipakai di menu layar lirik dan halaman Lirik. */
@Composable
internal fun OffsetControls(offsetMs: Int, ink: Color, onNudge: (Int) -> Unit) {
    val step = app.tunes.data.LyricsOffsetStore.STEP_MS
    val max = app.tunes.data.LyricsOffsetStore.MAX_MS
    Row(verticalAlignment = Alignment.CenterVertically) {
        OffsetStepButton(Icons.Rounded.Remove, t("Lebih lambat"), ink, enabled = offsetMs > -max) { onNudge(-step) }
        Text(
            if (offsetMs == 0) "0 ms" else String.format(java.util.Locale.ROOT, "%+d ms", offsetMs),
            color = if (offsetMs == 0) ink.copy(alpha = 0.72f) else MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.width(72.dp),
        )
        OffsetStepButton(Icons.Rounded.Add, t("Lebih cepat"), ink, enabled = offsetMs < max) { onNudge(step) }
    }
}

/** Tautan "Atur ulang"; muncul hanya kalau geser waktunya bukan 0. */
@Composable
internal fun OffsetResetLink(offsetMs: Int, onReset: () -> Unit) {
    SmoothVisibility(visible = offsetMs != 0) {
        Text(
            t("Atur ulang"),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier
                .softClickable(pressedScale = 0.96f, shape = RoundedCornerShape(12.dp), onClick = onReset)
                .clip(RoundedCornerShape(12.dp))
                .padding(vertical = 8.dp, horizontal = 4.dp),
        )
    }
}

/** Tombol bulat +/−: satu ketukan = satu langkah; ditahan = berulang setelah jeda singkat. */
@Composable
private fun OffsetStepButton(icon: ImageVector, description: String, ink: Color, enabled: Boolean, onStep: () -> Unit) {
    val stepNow by androidx.compose.runtime.rememberUpdatedState(onStep)
    val enabledNow by androidx.compose.runtime.rememberUpdatedState(enabled)
    Box(
        Modifier
            .size(44.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(ink.copy(alpha = if (enabled) 0.12f else 0.05f))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        if (enabledNow) {
                            stepNow()
                            coroutineScope {
                                val repeat = launch {
                                    delay(400)
                                    while (enabledNow) {
                                        stepNow()
                                        delay(60)
                                    }
                                }
                                tryAwaitRelease()
                                repeat.cancel()
                            }
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = ink.copy(alpha = if (enabled) 1f else 0.35f),
            modifier = Modifier.size(22.dp),
        )
    }
}
