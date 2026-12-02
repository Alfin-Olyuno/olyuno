package app.tunes.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tunes.MainViewModel
import app.tunes.data.WifiQuality
import app.tunes.i18n.t
import app.tunes.player.PlayerState

/** Halaman Pemutaran: pengaturan pemutaran dan audio (termasuk kualitas audio). */
@Composable
fun PlaybackSettingsPage(
    vm: MainViewModel,
    player: PlayerState,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
) {
    val autoplay by vm.autoplay.collectAsStateWithLifecycle()
    val resumeLast by vm.resumeLast.collectAsStateWithLifecycle()
    val sleep by vm.sleepTimer.collectAsStateWithLifecycle()
    val skipSilence by vm.skipSilence.collectAsStateWithLifecycle()
    val normalizeVolume by vm.normalizeVolume.collectAsStateWithLifecycle()
    val dataQuality by vm.dataQuality.collectAsStateWithLifecycle()
    val wifiQuality by vm.wifiQuality.collectAsStateWithLifecycle()
    val dataSaver by vm.dataSaver.collectAsStateWithLifecycle()
    var showDataSaver by rememberSaveable { mutableStateOf(false) }
    val speed by vm.playbackSpeed.collectAsStateWithLifecycle()
    val resumeOnHeadset by vm.resumeOnHeadset.collectAsStateWithLifecycle()
    val keepPitch by vm.keepPitch.collectAsStateWithLifecycle()
    val crossfade by vm.crossfade.collectAsStateWithLifecycle()
    val crossfadeSec by vm.crossfadeSec.collectAsStateWithLifecycle()
    val crossfadeSkip by vm.crossfadeSkip.collectAsStateWithLifecycle()
    val sleepFade by vm.sleepFade.collectAsStateWithLifecycle()
    val privateMode by vm.privateMode.collectAsStateWithLifecycle()
    val recordSearch by vm.recordSearchHistory.collectAsStateWithLifecycle()
    val wifiOnly by vm.wifiOnlyDownloads.collectAsStateWithLifecycle()
    var showSpeed by rememberSaveable { mutableStateOf(false) }
    var showDataQuality by rememberSaveable { mutableStateOf(false) }
    var showWifiQuality by rememberSaveable { mutableStateOf(false) }
    var showSleep by rememberSaveable { mutableStateOf(false) }
    SubPage(title = t("Pemutaran"), vm = vm, player = player, onBack = onBack, onOpenPlayer = onOpenPlayer) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = LocalTopInset.current, bottom = 16.dp + LocalBottomInset.current),
        ) {
            SectionTitle(t("Pemutaran"))
            MenuGroup {
                SwitchMenuRow(
                    leading = {
                        Icon(Icons.Rounded.QueueMusic, contentDescription = null, modifier = Modifier.size(24.dp))
                    },
                    label = t("Antrean cerdas"),
                    description = t("Saat antrean hampir habis, otomatis menambah lagu serupa agar musik tidak berhenti."),
                    checked = autoplay,
                    onChange = vm::setAutoplay,
                )
                MenuDivider()
                SwitchMenuRow(
                    leading = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(24.dp)) },
                    label = t("Lanjutkan terakhir diputar"),
                    description = t("Antrean dan posisi lagu kembali seperti terakhir kamu buka."),
                    checked = resumeLast,
                    onChange = vm::setResumeLast,
                )
                MenuDivider()
                // Timer tidur: diketuk membuka sheet pengatur timer.
                SwitchMenuRow(
                    leading = { Icon(Icons.Rounded.Bedtime, contentDescription = null, modifier = Modifier.size(24.dp)) },
                    label = t("Timer tidur"),
                    onClick = { showSleep = true },
                ) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        sleepTimerLabel(sleep),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MenuDivider()
                SwitchMenuRow(
                    leading = { Icon(Icons.Rounded.VolumeDown, contentDescription = null, modifier = Modifier.size(24.dp)) },
                    label = t("Pudarkan volume saat timer habis"),
                    description = t("Volume turun perlahan beberapa detik sebelum musik berhenti."),
                    checked = sleepFade,
                    onChange = vm::setSleepFade,
                )
            }
            // Transisi antar lagu: durasi hanya tampil saat Pudar antar lagu nyala.
            SectionTitle(t("Crossfade"))
            MenuGroup {
                val crossfadeValue = if (crossfade) crossfadeSec else 0
                Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(24.dp))
                        Text(
                            t("Pudar antar lagu"),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f).padding(start = 16.dp),
                        )
                        Text(
                            if (crossfadeValue == 0) t("Mati") else t("%d detik", crossfadeValue),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (crossfadeValue == 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                        )
                    }
                    androidx.compose.material3.Slider(
                        value = crossfadeValue.toFloat(),
                        onValueChange = {
                            val v = it.toInt()
                            if (v == 0) {
                                if (crossfade) vm.setCrossfade(false)
                            } else {
                                vm.setCrossfadeSec(v)
                                if (!crossfade) vm.setCrossfade(true)
                            }
                        },
                        valueRange = 0f..12f,
                        steps = 11,
                    )
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            t("Mati"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            t("%d detik", 12),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        t("Lagu berikutnya mulai sebelum lagu sekarang selesai, lalu keduanya saling memudar."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                androidx.compose.animation.AnimatedVisibility(visible = crossfadeValue > 0) {
                    Column {
                        MenuDivider()
                        SwitchMenuRow(
                            leading = { Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(24.dp)) },
                            label = t("Crossfade saat skip"),
                            description = t("Tombol next juga memudarkan lagu, bukan memotongnya langsung."),
                            checked = crossfadeSkip,
                            onChange = vm::setCrossfadeSkip,
                        )
                    }
                }
            }
            SectionTitle(t("Privasi"))
            MenuGroup {
                SwitchMenuRow(
                    leading = { Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(24.dp)) },
                    label = t("Mode privat"),
                    description = t("Lagu yang diputar tidak masuk Riwayat, statistik, dan streak."),
                    checked = privateMode,
                    onChange = vm::setPrivateMode,
                )
                MenuDivider()
                SwitchMenuRow(
                    leading = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(24.dp)) },
                    label = t("Simpan riwayat pencarian"),
                    description = t("Kata kunci yang kamu cari muncul sebagai saran di kolom pencarian."),
                    checked = recordSearch,
                    onChange = vm::setRecordSearchHistory,
                )
            }
            // Audio: kartu terpisah (beda jenis dengan Putar otomatis dan Timer tidur).
            SectionTitle(t("Audio"))
            MenuGroup {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 20.dp)) {
                    DeviceVolumeSlider(
                        Modifier,
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        t("Mengatur volume musik perangkat."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                MenuDivider()
                // Hemat data: menyalakan menampilkan modal berisi apa saja yang dimatikan; mematikan langsung.
                SwitchMenuRow(
                    leading = { Icon(Icons.Rounded.DataSaverOn, contentDescription = null, modifier = Modifier.size(24.dp)) },
                    label = t("Hemat data"),
                    description = t("Kualitas audio rendah dan fitur boros data dimatikan."),
                    checked = dataSaver,
                    onChange = { on -> if (on) showDataSaver = true else vm.setDataSaver(false) },
                )
                MenuDivider()
                // Unduh hanya Wi-Fi: terkunci nyala selama Hemat data aktif (Hemat data sudah mewajibkannya).
                SwitchMenuRow(
                    leading = { Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(24.dp)) },
                    label = t("Unduh hanya lewat Wi-Fi"),
                    description = if (dataSaver) t("Dikunci nyala oleh Hemat data") else t("Unduhan tidak memakai data seluler atau jaringan berkuota."),
                    checked = wifiOnly || dataSaver,
                    onChange = { on -> if (!dataSaver) vm.setWifiOnlyDownloads(on) },
                    dimmed = dataSaver,
                )
                MenuDivider()
                // Kualitas audio di Wi-Fi dan di Data berdiri sendiri: yang dipakai tergantung jaringan aktif.
                // Saat Hemat data nyala, keduanya dikunci Rendah.
                MenuRow(
                    leading = { Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(24.dp)) },
                    label = t("Kualitas audio di Wi-Fi"),
                    description = if (dataSaver) t("Dikunci Rendah oleh Hemat data") else wifiQualityLabel(wifiQuality),
                    dimmed = dataSaver,
                    onClick = if (dataSaver) null else ({ showWifiQuality = true }),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MenuDivider()
                MenuRow(
                    leading = { Icon(Icons.Rounded.HighQuality, contentDescription = null, modifier = Modifier.size(24.dp)) },
                    label = t("Kualitas audio di Data"),
                    description = if (dataSaver) t("Dikunci Rendah oleh Hemat data") else wifiQualityLabel(dataQuality),
                    dimmed = dataSaver,
                    onClick = if (dataSaver) null else ({ showDataQuality = true }),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MenuDivider()
                MenuRow(
                    leading = { Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(24.dp)) },
                    label = t("Kecepatan pemutaran"),
                    description = if (keepPitch) t("Nada tetap saat kecepatan berubah") else t("Nada ikut berubah"),
                    onClick = { showSpeed = true },
                ) {
                    Text(
                        speedLabel(speed),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MenuDivider()
                SwitchMenuRow(
                    leading = { Icon(Icons.Rounded.Headphones, contentDescription = null, modifier = Modifier.size(24.dp)) },
                    label = t("Lanjut saat headset tersambung"),
                    description = t("Lanjut putar otomatis jika headset tersambung lagi dalam 10 menit."),
                    checked = resumeOnHeadset,
                    onChange = vm::setResumeOnHeadset,
                )
                MenuDivider()
                SwitchMenuRow(
                    leading = { Icon(Icons.Rounded.FastForward, contentDescription = null, modifier = Modifier.size(24.dp)) },
                    label = t("Lewati bagian hening"),
                    description = t("Otomatis melompati bagian lagu yang sunyi."),
                    checked = skipSilence,
                    onChange = vm::setSkipSilence,
                )
                MenuDivider()
                SwitchMenuRow(
                    leading = { Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(24.dp)) },
                    label = t("Normalisasi volume"),
                    description = t("Menyamakan kerasnya tiap lagu agar tidak ada yang terlalu keras."),
                    checked = normalizeVolume,
                    onChange = vm::setNormalizeVolume,
                )
            }
        }
    }

    if (showDataSaver) {
        DataSaverDialog(
            onConfirm = {
                vm.setDataSaver(true)
                showDataSaver = false
            },
            onDismiss = { showDataSaver = false },
        )
    }

    if (showSpeed) {
        SpeedDialog(
            speed = speed,
            keepPitch = keepPitch,
            onSpeed = vm::setPlaybackSpeed,
            onKeepPitch = vm::setKeepPitch,
            onDismiss = { showSpeed = false },
        )
    }

    if (showWifiQuality) {
        QualityDialog(
            title = t("Kualitas audio di Wi-Fi"),
            selected = wifiQuality,
            onSelect = {
                vm.setWifiQuality(it)
                showWifiQuality = false
            },
            onDismiss = { showWifiQuality = false },
        )
    }

    if (showDataQuality) {
        QualityDialog(
            title = t("Kualitas audio di Data"),
            selected = dataQuality,
            onSelect = {
                vm.setDataQuality(it)
                showDataQuality = false
            },
            onDismiss = { showDataQuality = false },
        )
    }

    if (showSleep) {
        SleepTimerSheet(
            state = sleep,
            onMinutes = vm::setSleepTimerMinutes,
            onTrackEnd = vm::setSleepTimerUntilTrackEnd,
            onCancel = vm::cancelSleepTimer,
            onDismiss = { showSleep = false },
            forceDark = true,
        )
    }
}

/** Nama pilihan kualitas audio (dipakai di baris halaman dan di modal). */
/** Penjelasan singkat tiap pilihan kualitas audio. */
private fun wifiQualityLabel(q: WifiQuality): String = when (q) {
    WifiQuality.High -> t("Tinggi (hingga 256 kbps)")
    WifiQuality.Standard -> t("Standar (128 kbps)")
    WifiQuality.Saver -> t("Hemat (kbps terendah)")
}

private fun wifiQualityDescription(q: WifiQuality): String = when (q) {
    WifiQuality.High -> t("Bitrate tertinggi yang tersedia dari YouTube (AAC hingga 256 kbps atau Opus hingga 160 kbps). Format lossy, bukan MP3/FLAC.")
    WifiQuality.Standard -> t("Sekitar 128 kbps. Kualitas bagus dengan pemakaian data sedang.")
    WifiQuality.Saver -> t("Bitrate terendah yang tersedia. Hemat data, kualitas suara berkurang.")
}

/** Modal pilihan kualitas audio (Wi-Fi atau Data): Tinggi, Standar, Hemat. */
@Composable
private fun QualityDialog(
    title: String,
    selected: WifiQuality,
    onSelect: (WifiQuality) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = glassContainer(scheme.surfaceContainerHigh),
        title = {
            DialogDim()
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column {
                WifiQuality.values().forEach { q ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(q) }
                            .heightIn(min = 56.dp)
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = q == selected, onClick = { onSelect(q) })
                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                            Text(wifiQualityLabel(q), style = MaterialTheme.typography.titleMedium)
                            Text(
                                wifiQualityDescription(q),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(t("Batal")) }
        },
    )
}

/** Modal pilihan kualitas audio: Otomatis, lalu Tinggi, lalu Rendah. */
/** Modal konfirmasi Hemat data: menjelaskan apa saja yang dimatikan atau dibatasi. */
@Composable
private fun DataSaverDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = glassContainer(scheme.surfaceContainerHigh),
        title = {
            DialogDim()
            Text(t("Aktifkan Hemat data?"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column {
                Text(
                    t("Yang dimatikan atau dibatasi:"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
                listOf(
                    t("Kualitas audio dikunci Rendah"),
                    t("Antrean cerdas dimatikan"),
                    t("Terjemahan lirik dimatikan"),
                    t("Unduhan hanya lewat Wi-Fi, bukan data seluler"),
                ).forEach { line ->
                    Row(Modifier.padding(vertical = 4.dp)) {
                        Text("•", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 10.dp))
                        Text(line, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(t("Batal")) }
        },
        confirmButton = {
            Button(onClick = onConfirm, shape = RoundedCornerShape(50)) { Text(t("Aktifkan")) }
        },
    )
}


private val SPEED_OPTIONS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

/** "1x", "1.25x", "0.5x". */
private fun speedLabel(v: Float): String {
    val r = Math.round(v * 100) / 100f
    return (if (r % 1f == 0f) r.toInt().toString() else r.toString().trimEnd('0')) + "x"
}

/** Modal kecepatan pemutaran: pilihan 0.5x-2x + toggle Jaga nada. Berlaku langsung. */
@Composable
private fun SpeedDialog(
    speed: Float,
    keepPitch: Boolean,
    onSpeed: (Float) -> Unit,
    onKeepPitch: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = glassContainer(scheme.surfaceContainerHigh),
        title = {
            DialogDim()
            Text(t("Kecepatan pemutaran"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SPEED_OPTIONS.forEach { v ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onSpeed(v) }
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = Math.abs(v - speed) < 0.01f, onClick = { onSpeed(v) })
                        Text(
                            if (v == 1f) t("Normal") + " (1x)" else speedLabel(v),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clickable { onKeepPitch(!keepPitch) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t("Jaga nada"), style = MaterialTheme.typography.titleMedium)
                        Text(
                            t("Nada tidak berubah saat kecepatan diubah."),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(checked = keepPitch, onCheckedChange = onKeepPitch)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(t("Tutup")) }
        },
    )
}
