package app.tunes.ui

import kotlin.math.roundToInt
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
    val autoDl by vm.autoDownloadFavorites.collectAsStateWithLifecycle()
    val autoDlLimit by vm.autoDownloadLimit.collectAsStateWithLifecycle()
    var showSpeed by rememberSaveable { mutableStateOf(false) }
    var showDataQuality by rememberSaveable { mutableStateOf(false) }
    var showWifiQuality by rememberSaveable { mutableStateOf(false) }
    var showAutoDlLimit by rememberSaveable { mutableStateOf(false) }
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
                    leading = { MenuBadge(Icons.Rounded.QueueMusic) },
                    label = t("Antrean cerdas"),
                    description = t("Menambah lagu serupa saat antrean hampir habis."),
                    checked = autoplay,
                    onChange = vm::setAutoplay,
                )
                MenuDivider()
                SwitchMenuRow(
                    leading = { MenuBadge(Icons.Rounded.History) },
                    label = t("Lanjutkan terakhir diputar"),
                    description = t("Antrean dan posisi lagu kembali seperti terakhir kamu buka."),
                    checked = resumeLast,
                    onChange = vm::setResumeLast,
                )
                MenuDivider()
                // Timer tidur: diketuk membuka sheet pengatur timer.
                SwitchMenuRow(
                    leading = { MenuBadge(Icons.Rounded.Bedtime) },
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
                        IosIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MenuDivider()
                SwitchMenuRow(
                    leading = { MenuBadge(Icons.Rounded.VolumeDown) },
                    label = t("Pudarkan volume saat timer habis"),
                    description = t("Volume turun perlahan sebelum musik berhenti."),
                    checked = sleepFade,
                    onChange = vm::setSleepFade,
                )
            }
            // Crossfade: saklar di atas. Mati = tidak ada yang lain; nyala = durasi dan "Crossfade saat skip" muncul.
            SectionTitle(t("Crossfade"))
            MenuGroup {
                SwitchMenuRow(
                    leading = { MenuBadge(Icons.Rounded.SwapHoriz) },
                    label = t("Crossfade"),
                    description = t("Lagu berganti dengan transisi saling memudar."),
                    checked = crossfade,
                    onChange = vm::setCrossfade,
                )
                SmoothVisibility(visible = crossfade) {
                    Column {
                        MenuDivider()
                        Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    t("Pudar antar lagu"),
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    t("%d detik", crossfadeSec),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            CleanSlider(
                                value = crossfadeSec.toFloat(),
                                valueLabel = { t("%d detik", it.roundToInt()) },
                                onValueChange = { vm.setCrossfadeSec(it.roundToInt()) },
                                valueRange = 1f..12f,
                                steps = 10,
                            )
                            Row(Modifier.fillMaxWidth()) {
                                Text(
                                    t("%d detik", 1),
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
                        }
                        MenuDivider()
                        SwitchMenuRow(
                            leading = { MenuBadge(IosIcons.SkipNext) },
                            label = t("Crossfade saat skip"),
                            description = t("Tombol next ikut memudarkan lagu."),
                            checked = crossfadeSkip,
                            onChange = vm::setCrossfadeSkip,
                        )
                    }
                }
            }
            SectionTitle(t("Privasi"))
            MenuGroup {
                SwitchMenuRow(
                    leading = { MenuBadge(Icons.Rounded.VisibilityOff) },
                    label = t("Mode privat"),
                    description = t("Lagu yang diputar tidak masuk Riwayat, statistik, dan streak."),
                    checked = privateMode,
                    onChange = vm::setPrivateMode,
                )
                MenuDivider()
                SwitchMenuRow(
                    leading = { MenuBadge(IosIcons.Search) },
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
                    leading = { MenuBadge(Icons.Rounded.DataSaverOn) },
                    label = t("Hemat data"),
                    description = t("Kualitas audio rendah dan fitur boros data dimatikan."),
                    checked = dataSaver,
                    onChange = { on -> if (on) showDataSaver = true else vm.setDataSaver(false) },
                )
                MenuDivider()
                // Unduh hanya Wi-Fi: terkunci nyala selama Hemat data aktif (Hemat data sudah mewajibkannya).
                SwitchMenuRow(
                    leading = { MenuBadge(Icons.Rounded.Wifi) },
                    label = t("Unduh hanya lewat Wi-Fi"),
                    description = if (dataSaver) t("Dikunci nyala oleh Hemat data") else t("Unduhan tidak memakai data seluler atau jaringan berkuota."),
                    checked = wifiOnly || dataSaver,
                    onChange = { on -> if (!dataSaver) vm.setWifiOnlyDownloads(on) },
                    dimmed = dataSaver,
                )
                MenuDivider()
                SwitchMenuRow(
                    leading = { MenuBadge(Icons.Rounded.Wifi) },
                    label = t("Unduh Favorit otomatis"),
                    description = t("Mengunduh lagu Favorit terbaru saat tersambung Wi-Fi. Berhenti saat baterai rendah, penghemat daya aktif, atau ruang hampir penuh."),
                    checked = autoDl,
                    onChange = vm::setAutoDownloadFavorites,
                )
                if (autoDl) {
                    MenuDivider()
                    MenuRow(
                        leading = { MenuBadge(Icons.Rounded.Wifi) },
                        label = t("Jumlah Favorit yang diunduh"),
                        description = t("%d lagu terbaru", autoDlLimit),
                        onClick = { showAutoDlLimit = true },
                    ) {
                        Icon(
                            IosIcons.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                MenuDivider()
                // Kualitas audio di Wi-Fi dan di Data berdiri sendiri: yang dipakai tergantung jaringan aktif.
                // Saat Hemat data nyala, keduanya dikunci Rendah.
                MenuRow(
                    leading = { MenuBadge(Icons.Rounded.Wifi) },
                    label = t("Kualitas audio di Wi-Fi"),
                    description = if (dataSaver) t("Dikunci Rendah oleh Hemat data") else wifiQualityLabel(wifiQuality),
                    dimmed = dataSaver,
                    onClick = if (dataSaver) null else ({ showWifiQuality = true }),
                ) {
                    Icon(
                        IosIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MenuDivider()
                MenuRow(
                    leading = { MenuBadge(Icons.Rounded.HighQuality) },
                    label = t("Kualitas audio di Data"),
                    description = if (dataSaver) t("Dikunci Rendah oleh Hemat data") else wifiQualityLabel(dataQuality),
                    dimmed = dataSaver,
                    onClick = if (dataSaver) null else ({ showDataQuality = true }),
                ) {
                    Icon(
                        IosIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MenuDivider()
                MenuRow(
                    leading = { MenuBadge(Icons.Rounded.Speed) },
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
                        IosIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MenuDivider()
                SwitchMenuRow(
                    leading = { MenuBadge(Icons.Rounded.Headphones) },
                    label = t("Lanjut saat headset tersambung"),
                    description = t("Lanjut putar otomatis jika headset tersambung lagi dalam 10 menit."),
                    checked = resumeOnHeadset,
                    onChange = vm::setResumeOnHeadset,
                )
                MenuDivider()
                SwitchMenuRow(
                    leading = { MenuBadge(Icons.Rounded.FastForward) },
                    label = t("Lewati bagian hening"),
                    description = t("Otomatis melompati bagian lagu yang sunyi."),
                    checked = skipSilence,
                    onChange = vm::setSkipSilence,
                )
                MenuDivider()
                SwitchMenuRow(
                    leading = { MenuBadge(Icons.Rounded.GraphicEq) },
                    label = t("Normalisasi volume"),
                    description = t("Menyamakan volume antar lagu."),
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

    if (showAutoDlLimit) {
        ChoiceActionSheet(
            title = t("Jumlah Favorit yang diunduh"),
            options = app.tunes.data.PlaybackPrefsStore.AUTO_DL_OPTIONS.map { ChoiceOption(it, t("%d lagu", it)) },
            selected = autoDlLimit,
            onPick = {
                vm.setAutoDownloadLimit(it)
                showAutoDlLimit = false
            },
            onDismiss = { showAutoDlLimit = false },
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
    WifiQuality.High -> t("Kualitas tertinggi dari YouTube: AAC hingga 256 kbps atau Opus hingga 160 kbps.")
    WifiQuality.Standard -> t("Sekitar 128 kbps. Data sedang.")
    WifiQuality.Saver -> t("Kualitas terendah. Hemat data.")
}

/** Sheet pilihan kualitas audio (Wi-Fi atau Data): Tinggi, Standar, Hemat, tiap pilihan dengan penjelasan singkat. */
@Composable
private fun QualityDialog(
    title: String,
    selected: WifiQuality,
    onSelect: (WifiQuality) -> Unit,
    onDismiss: () -> Unit,
) {
    ChoiceActionSheet(
        title = title,
        options = WifiQuality.values().map { ChoiceOption(it, wifiQualityLabel(it), wifiQualityDescription(it)) },
        selected = selected,
        onPick = onSelect,
        onDismiss = onDismiss,
    )
}

/** Modal pilihan kualitas audio: Otomatis, lalu Tinggi, lalu Rendah. */
/** Modal konfirmasi Hemat data: menjelaskan apa saja yang dimatikan atau dibatasi. */
@Composable
private fun DataSaverDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    IosDialog(
        onDismiss = onDismiss,
        title = t("Aktifkan Hemat data?"),
        message = t("Yang dimatikan atau dibatasi:"),
        actions = listOf(
            IosAction(t("Batal"), onDismiss, tone = IosTone.Plain),
            IosAction(t("Aktifkan"), onConfirm, bold = true),
        ),
    ) {
        listOf(
            t("Kualitas audio dikunci Rendah"),
            t("Antrean cerdas dimatikan"),
            t("Terjemahan lirik dimatikan"),
            t("Unduhan hanya lewat Wi-Fi, bukan data seluler"),
        ).forEachIndexed { i, line -> IosInfoRow(line, first = i == 0) }
    }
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
    IosDialog(
        onDismiss = onDismiss,
        title = t("Kecepatan pemutaran"),
        actions = listOf(IosAction(t("Tutup"), onDismiss, tone = IosTone.Plain, bold = true)),
    ) {
        SPEED_OPTIONS.forEach { v ->
            IosChoiceRow(
                label = if (v == 1f) t("Normal") + " (1x)" else speedLabel(v),
                selected = Math.abs(v - speed) < 0.01f,
            ) { onSpeed(v) }
        }
        IosHairline()
        Row(
            Modifier
                .fillMaxWidth()
                .softClickable(pressedScale = 0.95f) { onKeepPitch(!keepPitch) }
                .padding(horizontal = 22.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(t("Jaga nada"), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                    t("Nada tidak berubah saat kecepatan diubah."),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            IosSwitch(checked = keepPitch, onCheckedChange = onKeepPitch)
        }
    }
}
