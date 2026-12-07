package app.tunes.ui

import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Badge
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.res.painterResource
import app.tunes.R
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tunes.data.OlyunoUser
import app.tunes.innertube.AccountInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import app.tunes.i18n.t

/**
 * Halaman tab Anda. Paling atas "Akun Olyuno": masuk dengan Google atau nama akun + keluar.
 * Lalu bagian "YouTube Music": "Hubungkan YouTube Music" (belum) atau nama akun (ketuk = Profil Anda) + "Keluar".
 * Di bawahnya: menu dalam tiga kartu (Riwayat+Statistik+Streak+Ekualiser, Ekspor+Impor, Pengaturan+Informasi). Keluar juga ada di Pengaturan.
 */
@Composable
fun AndaScreen(
    olyunoUser: OlyunoUser?,
    olyunoPhase: Int = 0,
    onOlyunoSignIn: () -> Unit,
    onOlyunoSignOut: () -> Unit,
    account: AccountInfo?,
    onOpenProfile: () -> Unit,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenFindSong: () -> Unit,
    onOpenLyricsAnalysis: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenStreak: () -> Unit,
    onOpenBadges: () -> Unit,
    onOpenInfo: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    infoUnread: Int,
    onOpenOlyunoProfile: () -> Unit = {},
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = LocalTabTopInset.current, bottom = LocalBottomInset.current),
    ) {
        // Akun Olyuno (login Google lewat Supabase), terpisah dari akun YouTube Music di bawahnya.
        SectionTitle(t("Akun Olyuno"))
        MenuGroup {
            if (olyunoUser == null) {
                // Satu baris yang berganti sesuai tahap: siap masuk, pemilih akun terbuka, menghubungkan.
                androidx.compose.animation.Crossfade(targetState = olyunoPhase, label = "olyunoLogin") { phase ->
                    if (phase == 0) {
                        MenuRow(
                            leading = { GoogleBadge() },
                            label = t("Masuk dengan Google"),
                            onClick = onOlyunoSignIn,
                            description = t("Pakai akun Google kamu."),
                        )
                    } else {
                        OlyunoLoginSkeleton()
                    }
                }
            } else {
                OlyunoUserRow(olyunoUser, onOpenOlyunoProfile)
                MenuDivider()
                Spacer(Modifier.height(12.dp))
                PressButton(t("Keluar dari akun Olyuno"), onOlyunoSignOut)
                Spacer(Modifier.height(16.dp))
            }
        }
        // YouTube Music: belum terhubung = "Hubungkan YouTube Music"; sudah = nama akun + "Keluar".
        SectionTitle("YouTube Music")
        MenuGroup {
            if (account == null) {
                YouTubeConnectCard(onLogin)
            } else {
                AccountNameRow(account, onOpenProfile)
                MenuDivider()
                MenuItem(Icons.AutoMirrored.Rounded.Logout, t("Keluar"), onLogout)
            }
        }
        // Menu dipisah per kelompok, tiap kelompok satu kartu (gaya sama dengan halaman Pengaturan).
        MenuGroup {
            MenuItem(Icons.Rounded.Mic, t("Cari lagu"), onOpenFindSong)
            MenuDivider()
            MenuItem(OlyunoAiIcon, t("Olyuno AI"), onOpenLyricsAnalysis)
            MenuDivider()
            MenuItem(Icons.Rounded.History, t("Riwayat lagu"), onOpenHistory)
            MenuDivider()
            MenuItem(Icons.Rounded.Insights, t("Statistik & Recap"), onOpenStats)
            MenuDivider()
            MenuItem(Icons.Rounded.LocalFireDepartment, t("Streak"), onOpenStreak)
            MenuDivider()
            MenuItem(Icons.Rounded.EmojiEvents, t("Lencana"), onOpenBadges)
            MenuDivider()
            MenuItem(Icons.Rounded.Equalizer, t("Ekualiser"), onOpenEqualizer)
        }
        MenuGroup {
            MenuItem(Icons.Rounded.FileUpload, t("Ekspor data"), onExport)
            MenuDivider()
            MenuItem(Icons.Rounded.FileDownload, t("Impor data"), onImport)
        }
        MenuGroup {
            MenuItem(Icons.Rounded.Settings, t("Pengaturan"), onOpenSettings)
            MenuDivider()
            MenuItem(Icons.Rounded.Mail, t("Informasi"), onOpenInfo, badge = infoUnread)
            MenuDivider()
            MenuItem(Icons.Rounded.Info, t("Tentang Olyuno"), onOpenAbout)
        }
    }
}

/**
 * Loading masuk Olyuno: kartu akun berkerangka kilau (foto 32dp, nama, email) dengan spinner di kanan, tanpa teks.
 * Ukuran sama dengan [OlyunoUserRow] supaya tidak ada loncatan saat akun muncul. [phase] 1 (pemilih akun) dan 2
 * (menghubungkan) tampil sama. Kilau diam kalau "Animasi smooth" mati.
 */
@Composable
private fun OlyunoLoginSkeleton() {
    ProvideShimmer {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .semantics { contentDescription = t("Memuat") },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShimmerBox(Modifier.size(32.dp), CircleShape)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                SkeletonText(MaterialTheme.typography.bodyLarge, widths = listOf(0.45f))
                SkeletonText(MaterialTheme.typography.bodySmall, widths = listOf(0.7f))
            }
            Spacer(Modifier.size(12.dp))
            if (LocalSmoothAnim.current) {
                CircularProgressIndicator(
                    Modifier.size(22.dp),
                    strokeWidth = 2.5.dp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            } else {
                // Animasi smooth mati: lingkaran diam, tanpa gerak.
                Box(Modifier.size(22.dp).border(2.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
            }
        }
    }
}

/** Kotak putih berlogo G Google untuk baris "Masuk dengan Google". */
@Composable
private fun GoogleBadge() {
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier
            .size(30.dp)
            .clip(shape)
            .background(androidx.compose.ui.graphics.Color.White)
            .border(0.5.dp, androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.12f), shape),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Image(
            painterResource(R.drawable.ic_google_g),
            contentDescription = null,
            modifier = Modifier.size(17.dp),
        )
    }
}

/** Kartu "Hubungkan ke YouTube Music": logo, judul, satu kalimat, dan tombol Hubungkan. */
@Composable
private fun YouTubeConnectCard(onConnect: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Row(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.foundation.Image(
                painterResource(R.drawable.ic_ytm),
                contentDescription = null,
                modifier = Modifier.size(46.dp),
            )
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(t("Hubungkan ke YouTube Music"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    t("Bawa musikmu ke Olyuno."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        PressButton(t("Hubungkan"), onConnect)
    }
}

/**
 * Tombol lebar berisi satu kata, gaya sama dengan "Hubungkan" YouTube Music: warna utama, sudut 14dp, gerak tekan
 * seperti tombol love (mengecil saat ditekan, kembali dengan pegas lembut). Dipakai juga untuk "Keluar dari akun Olyuno".
 */
@Composable
private fun PressButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(
        modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .height(48.dp)
            .pressScale(source, 0.94f)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.primary)
            .pressClickable(source, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = MaterialTheme.colorScheme.onPrimary,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Judul bagian di atas kartu (mis. "Tema"): abu-abu, ukuran sedang, sejajar dengan isi kartu. */
@Composable
internal fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 32.dp, end = 24.dp, top = 20.dp, bottom = 8.dp),
    )
}

/** Kartu pembungkus satu kelompok menu. */
@Composable
internal fun MenuGroup(top: androidx.compose.ui.unit.Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = top)
            .glassCard(RoundedCornerShape(20.dp)),
        content = content,
    )
}

@Composable
internal fun MenuDivider() {
    HorizontalDivider(
        // Garis penuh dari tepi kiri sampai tepi kanan kartu (tidak lagi menyisakan bagian kiri).
        modifier = Modifier,
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
    )
}

/**
 * Satu baris menu: [leading] di kiri, label, lalu [trailing] di kanan. Tinggi minimumnya seragam supaya
 * baris dengan panah, toggle, atau foto akun sama tingginya; [onClick] null = baris hanya informasi.
 */
@Composable
internal fun MenuRow(
    leading: @Composable () -> Unit,
    label: String,
    onClick: (() -> Unit)? = null,
    bold: Boolean = false,
    dimmed: Boolean = false,
    description: String? = null,
    checked: Boolean? = null,
    onChange: ((Boolean) -> Unit)? = null,
    trailing: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    // Dengan checked + onChange baris ini menjadi baris toggle (ketuk baris atau toggle, jalur halus yang sama).
    if (checked != null && onChange != null) {
        SwitchMenuRow(
            leading = leading,
            label = label,
            checked = checked,
            onChange = onChange,
            description = description,
            dimmed = dimmed,
        )
    } else {
        // Di tampilan Hitam, kotak ikon fitur tetap putih asli walau baris diredupkan; hanya teks dan sisi kanan yang redup.
        val keepBadgeSolid = dimmed && isHitamTheme()
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.softClickable(onClick = onClick) else Modifier)
                .then(if (dimmed && !keepBadgeSolid) Modifier.alpha(0.38f) else Modifier)
                .heightIn(min = 54.dp)
                .padding(horizontal = 20.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Slot ikon tetap 30dp supaya label semua baris sejajar (ikon polos, foto, atau lencana).
            Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) { leading() }
            Row(
                Modifier
                    .weight(1f)
                    .then(if (keepBadgeSolid) Modifier.alpha(0.38f) else Modifier),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(
                        label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (bold) FontWeight.SemiBold else null,
                    )
                    if (description != null) {
                        Text(
                            description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                trailing()
            }
        }
    }
}

/** Tampilan Hitam: latar hitam pekat dan aksen putih asli (bukan Kustom, bukan terang). */
@Composable
internal fun isHitamTheme(): Boolean {
    val cs = MaterialTheme.colorScheme
    return cs.background == androidx.compose.ui.graphics.Color.Black &&
        cs.primary == androidx.compose.ui.graphics.Color.White
}

/** Ikon di dalam kotak kecil berwarna aksen (gaya Pengaturan iOS); dipakai sebagai `leading` baris menu. */
@Composable
internal fun MenuBadge(icon: ImageVector, destructive: Boolean = false) {
    // Di tampilan Hitam kotak ikon putih asli dengan ikon hitam.
    val hitam = !destructive && isHitamTheme()
    Box(
        Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    destructive -> MaterialTheme.colorScheme.error
                    hitam -> androidx.compose.ui.graphics.Color.White
                    else -> MaterialTheme.colorScheme.primary
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = when {
                destructive -> MaterialTheme.colorScheme.onError
                hitam -> androidx.compose.ui.graphics.Color.Black
                else -> MaterialTheme.colorScheme.onPrimary
            },
        )
    }
}

/** Menu biasa: ikon dalam lencana berwarna di kiri, label, (badge angka), panah di kanan. */
@Composable
internal fun MenuItem(icon: ImageVector, label: String, onClick: () -> Unit, badge: Int = 0, description: String? = null) {
    MenuRow(
        leading = { MenuBadge(icon) },
        label = label,
        onClick = onClick,
        description = description,
    ) {
        if (badge > 0) {
            Badge(Modifier.padding(end = 10.dp)) { Text(badge.toString()) }
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Baris akun Olyuno: foto + nama + email + panah. Ketuk membuka halaman Profil Anda (edit nama dan foto). */
@Composable
internal fun OlyunoUserRow(user: OlyunoUser, onClick: (() -> Unit)? = null) {
    MenuRow(
        leading = {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                Artwork(url = user.photoUrl, modifier = Modifier.requiredSize(32.dp), shape = CircleShape)
            }
        },
        label = user.name,
        bold = true,
        description = user.email,
        onClick = onClick,
    ) {
        if (onClick != null) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Baris akun: foto + nama + panah. Ketuk membuka halaman Profil Anda (ganti nama ada di sana).
 * Dipakai di tab Anda dan halaman Pengaturan.
 */
@Composable
internal fun AccountNameRow(account: AccountInfo, onOpenProfile: () -> Unit) {
    MenuRow(
        // Foto 32dp di slot 24dp (requiredSize) supaya label sejajar dengan baris di bawahnya.
        leading = {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                Artwork(url = account.photoUrl, modifier = Modifier.requiredSize(32.dp), shape = CircleShape)
            }
        },
        label = account.name,
        description = account.email,
        onClick = onOpenProfile,
        bold = true,
    ) {
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Modal ganti nama akun: satu kolom teks (maks. 30 karakter), Simpan, Batal, dan Atur ulang ke nama asli. */
@Composable
internal fun RenameAccountDialog(current: String, canReset: Boolean, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(current) }
    val clean = text.trim()
    IosDialog(
        onDismiss = onDismiss,
        title = t("Ganti nama"),
        actions = listOf(
            IosAction(t("Batal"), onDismiss, tone = IosTone.Plain),
            IosAction(t("Simpan"), { onSave(clean) }, bold = true, enabled = clean.isNotEmpty() && clean != current),
        ),
    ) {
        Column(Modifier.padding(start = 22.dp, end = 22.dp, bottom = 16.dp)) {
            IosTextField(value = text, onValueChange = { text = it.take(30) }, placeholder = t("Nama"))
            Row(Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp, end = 4.dp)) {
                Text(
                    t("Nama akun Olyuno"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${text.length}/30",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (canReset) {
                Text(
                    t("Pakai nama asli"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 12.dp).clickable { onSave("") },
                )
            }
        }
    }
}
