package app.tunes.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import app.tunes.data.UpdateChecker
import app.tunes.data.UpdateResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import app.tunes.MainViewModel
import app.tunes.R
import app.tunes.i18n.t
import app.tunes.player.PlayerState
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

/** Nama pembuat yang tampil di halaman Tentang Olyuno. */
private const val DEVELOPER = "PINZZ"

/** Halaman Privacy Policy Olyuno di web. */
private const val PRIVACY_POLICY_URL = "https://olyuno.my.id/privacy-policy"

/** Akun TikTok pembuat. */
private const val TIKTOK_HANDLE = "@pinzz1018"
private const val TIKTOK_URL = "https://www.tiktok.com/@pinzz1018"

/** Info aplikasi & perangkat yang dibaca langsung dari sistem (bukan teks tetap). */
private data class AboutInfo(
    val versionName: String,
    val versionCode: Long,
    val packageName: String,
    val android: String,
    val device: String,
    val abi: String,
    val updated: String,
)

private fun readAboutInfo(context: Context): AboutInfo {
    val pi = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
    val model = Build.MODEL.orEmpty()
    val maker = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }
    return AboutInfo(
        versionName = pi?.versionName ?: "-",
        versionCode = pi?.let { PackageInfoCompat.getLongVersionCode(it) } ?: 0L,
        packageName = context.packageName,
        android = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        device = if (model.startsWith(maker, ignoreCase = true)) model else "$maker $model".trim(),
        abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "-",
        updated = pi?.let { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it.lastUpdateTime)) } ?: "-",
    )
}

private fun copyText(context: Context, text: String, message: String) {
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return
    cm.setPrimaryClip(ClipData.newPlainText("Olyuno", text))
    // Android 13+ sudah menampilkan konfirmasi salin sendiri.
    if (Build.VERSION.SDK_INT < 33) TopMessages.show(message)
}

/**
 * Halaman Tentang Olyuno: logo + versi, pembuat (PINZZ), info teknis (versi, kode versi, paket, Android,
 * perangkat, arsitektur, terakhir diperbarui; ketuk satu baris untuk menyalin, atau salin semuanya).
 * Dibuka dari Pengaturan maupun tab Anda.
 */
@Composable
fun AboutPage(
    vm: MainViewModel,
    player: PlayerState,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
) {
    val context = LocalContext.current
    val info = remember { readAboutInfo(context) }
    SubPage(title = t("Tentang Olyuno"), vm = vm, player = player, onBack = onBack, onOpenPlayer = onOpenPlayer) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = LocalTopInset.current, bottom = 16.dp + LocalBottomInset.current),
        ) {
            Hero(info.versionName)

            SectionTitle(t("Pembaruan"))
            MenuGroup { UpdateSection(info.versionName) }

            SectionTitle(t("Pembuat"))
            MenuGroup {
                DeveloperCard()
                MenuDivider()
                TikTokRow()
            }

            SectionTitle(t("Olyuno AI"))
            MenuGroup {
                Text(
                    t("Olyuno AI punya dua model: Olyuno 1.0 dan Gemini 3.5 Flash (Google). Pertanyaan dan data lagu dikirim ke server Olyuno, dan ke Google kalau memakai Gemini."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                )
            }

            SectionTitle(t("Info teknis"))
            MenuGroup {
                val copied = t("Disalin")
                InfoRow(Icons.Rounded.NewReleases, t("Versi"), info.versionName, copied)
                MenuDivider()
                InfoRow(Icons.Rounded.Apps, t("Kode versi"), info.versionCode.toString(), copied)
                MenuDivider()
                InfoRow(Icons.Rounded.Inventory2, t("Nama paket"), info.packageName, copied)
                MenuDivider()
                InfoRow(Icons.Rounded.Android, t("Versi Android"), info.android, copied)
                MenuDivider()
                InfoRow(Icons.Rounded.PhoneAndroid, t("Perangkat"), info.device, copied)
                MenuDivider()
                InfoRow(Icons.Rounded.Memory, t("Arsitektur"), info.abi, copied)
                MenuDivider()
                InfoRow(Icons.Rounded.Update, t("Terakhir diperbarui"), info.updated, copied)
                MenuDivider()
                MenuRow(
                    leading = { MenuBadge(Icons.Rounded.ContentCopy) },
                    label = t("Salin semua info"),
                    description = t("Berguna saat melaporkan masalah."),
                    bold = true,
                    onClick = {
                        copyText(
                            context,
                            buildString {
                                appendLine("Olyuno ${info.versionName} (${info.versionCode})")
                                appendLine(info.packageName)
                                appendLine(info.android)
                                appendLine(info.device)
                                append(info.abi)
                            },
                            t("Info aplikasi disalin"),
                        )
                    },
                )
            }

            Footer()
        }
    }
}

/** Kepala halaman: logo Olyuno (tanpa latar), nama, semboyan singkat, dan label versi. */
@Composable
private fun Hero(versionName: String) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(top = 28.dp, start = 24.dp, end = 24.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Logo Olyuno saja (tanpa latar kotak): lingkaran "O" dengan bagian tengah gelap tetap utuh, sisi luarnya transparan.
        Image(
            painter = painterResource(app.tunes.data.AppIcons.selected.logo),
            contentDescription = null,
            modifier = Modifier.size(104.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text("Olyuno", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(14.dp))
        Surface(shape = CircleShape, color = scheme.primaryContainer) {
            Text(
                t("Versi %s", versionName),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun DeveloperCard() {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.ic_pinzz_avatar),
                contentDescription = null,
                modifier = Modifier.size(56.dp).clip(CircleShape),
            )
            Spacer(Modifier.width(16.dp))
            Column {
                Text(DEVELOPER, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    t("Solo developer"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Baris akun TikTok pembuat; diketuk membuka aplikasi TikTok (atau browser kalau belum terpasang). */
@Composable
private fun TikTokRow() {
    val context = LocalContext.current
    MenuRow(
        leading = { MenuBadge(TikTokIcon) },
        label = "TikTok",
        description = TIKTOK_HANDLE,
        onClick = {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(TIKTOK_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        },
    ) {
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Baris info teknis: label, nilainya di bawah, ikon salin di kanan; diketuk = nilai disalin. */
@Composable
private fun InfoRow(icon: ImageVector, label: String, value: String, copiedMessage: String) {
    val context = LocalContext.current
    MenuRow(
        leading = { MenuBadge(icon) },
        label = label,
        description = value,
        onClick = { copyText(context, value, copiedMessage) },
    ) {
        Icon(
            Icons.Rounded.ContentCopy,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun Footer() {
    val year = remember { Calendar.getInstance().get(Calendar.YEAR) }
    Column(
        Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            t("Dibuat oleh %s", DEVELOPER),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val context = LocalContext.current
        Text(
            "Privacy Policy",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textDecoration = TextDecoration.Underline,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
        Text(
            "© $year $DEVELOPER",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        )
    }
}

/** Status kartu Periksa pembaruan. */
private sealed interface UpState {
    data object Idle : UpState
    data object Checking : UpState
    data object Latest : UpState
    data object Failed : UpState
    data class Available(val r: UpdateResult.Available) : UpState
}

/**
 * Kartu Periksa pembaruan: ikon berputar saat mengecek, centang memantul kalau sudah terbaru,
 * panel catatan versi terbuka halus kalau ada versi baru. Unduh membuka situs Olyuno.
 * Sengaja tanpa goyang (gagal) dan tanpa gelombang hijau (ada pembaruan).
 */
@Composable
private fun UpdateSection(versionName: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<UpState>(UpState.Idle) }
    val scheme = MaterialTheme.colorScheme
    val okColor = Color(0xFF1E8E3E)

    fun check() {
        if (state is UpState.Checking) return
        state = UpState.Checking
        scope.launch {
            val started = System.currentTimeMillis()
            val res = UpdateChecker.check(versionName)
            // Minimal 700 ms supaya animasi putar tidak berkedip.
            delay((700 - (System.currentTimeMillis() - started)).coerceAtLeast(0))
            state = when (res) {
                UpdateResult.Latest -> UpState.Latest
                UpdateResult.Failed -> UpState.Failed
                is UpdateResult.Available -> UpState.Available(res)
            }
            when (res) {
                UpdateResult.Latest -> TopMessages.show(t("Olyuno kamu sudah versi terbaru."))
                UpdateResult.Failed -> TopMessages.show(t("Gagal memeriksa pembaruan. Periksa koneksi lalu coba lagi."))
                else -> {}
            }
        }
    }

    val desc = when (val s = state) {
        UpState.Idle -> t("Versi %s", versionName)
        UpState.Checking -> t("Mengecek…")
        UpState.Latest -> t("Sudah terbaru")
        UpState.Failed -> t("Gagal")
        is UpState.Available -> t("Versi %s tersedia", s.r.info.versionName)
    }
    // Header kartu padat: badge | judul + deskripsi (rapat) | panah. Panah otomatis di tengah-kanan karena satu Row.
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { check() }
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) { UpdateBadge(state, okColor) }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(t("Periksa pembaruan"), style = MaterialTheme.typography.titleMedium)
            // Deskripsi bisa berganti dengan animasi dan berwarna.
            AnimatedContent(
                targetState = desc,
                transitionSpec = { (fadeIn(tween(250)) + slideInVertically(tween(250)) { it / 3 }) togetherWith fadeOut(tween(120)) },
                label = "updDesc",
            ) { text ->
                Text(
                    text,
                    style = MaterialTheme.typography.bodySmall,
                    color = when (state) {
                        is UpState.Available -> okColor
                        UpState.Failed -> scheme.error
                        else -> scheme.onSurfaceVariant
                    },
                )
            }
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
        )
    }

    val avail = state as? UpState.Available
    AnimatedVisibility(
        visible = avail != null,
        enter = expandVertically(tween(450)) + fadeIn(tween(350)),
        exit = shrinkVertically(tween(300)) + fadeOut(tween(200)),
    ) {
        val info = (avail ?: return@AnimatedVisibility).r.info
        val notes = info.notes
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 18.dp)) {
            if (info.date.isNotBlank()) {
                Text(
                    t("Dari %s · %s", versionName, info.date),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
            if (notes.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(scheme.surfaceContainer),
                ) {
                    Text(
                        t("Yang baru"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 6.dp),
                    )
                    // Daftar catatan bisa digulir sendiri (tinggi maksimal 190 dp); judul tetap di atas.
                    val noteScroll = rememberScrollState()
                    Box(Modifier.fillMaxWidth().heightIn(max = 190.dp)) {
                        Column(
                            Modifier.verticalScroll(noteScroll).padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            notes.forEachIndexed { i, n ->
                                // Catatan muncul berurutan, 90 ms antar baris.
                                val a = remember { Animatable(0f) }
                                LaunchedEffect(Unit) { delay(120L + i * 90L); a.animateTo(1f, tween(350)) }
                                Text("• $n", style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.alpha(a.value).padding(top = ((1f - a.value) * 6).dp))
                            }
                        }
                        // Pudar tipis di bawah selama masih ada isi yang bisa digulir.
                        if (noteScroll.canScrollForward) {
                            Box(
                                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(28.dp)
                                    .background(Brush.verticalGradient(listOf(Color.Transparent, scheme.surfaceContainer))),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(
                    onClick = { state = UpState.Idle; TopMessages.show(t("Pengingat disembunyikan")) },
                    modifier = Modifier.weight(1f),
                ) { Text(t("Nanti")) }
                Button(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(UpdateChecker.DOWNLOAD_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }.onFailure { TopMessages.show(t("Tidak bisa membuka halaman unduhan.")) }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text(t("Unduh")) }
            }
        }
    }
}

/** Lencana ikon: putar saat mengecek, hijau + centang memantul saat terbaru. */
@Composable
private fun UpdateBadge(state: UpState, okColor: Color) {
    val scheme = MaterialTheme.colorScheme
    val ok = state is UpState.Latest
    val bg by animateColorAsState(if (ok) okColor else scheme.primary, tween(300), label = "updBg")
    val fg = if (ok) Color.White else scheme.onPrimary
    val spin = rememberInfiniteTransition(label = "updSpin")
    val angle by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "angle")
    val pop = remember { Animatable(1f) }
    LaunchedEffect(ok) {
        if (ok) { pop.snapTo(0.6f); pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium)) }
    }
    Box(
        Modifier.size(30.dp).scale(pop.value).clip(RoundedCornerShape(8.dp)).background(bg),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(targetState = ok, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) }, label = "updIcon") { done ->
            Icon(
                if (done) Icons.Rounded.Check else Icons.Rounded.Refresh,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp).then(if (state is UpState.Checking && !done) Modifier.rotate(angle) else Modifier),
            )
        }
    }
}
