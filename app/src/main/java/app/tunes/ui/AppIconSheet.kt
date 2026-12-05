package app.tunes.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tunes.data.AppIcon
import app.tunes.data.AppIcons
import app.tunes.i18n.t

/** Nama ikon untuk tampilan (juga nilai di kanan baris Ikon aplikasi di Tampilan). */
fun iconDisplayName(v: AppIcon): String = t(v.label)

/** Bingkai tiap ikon di sheet: putih agak hangat (bukan krem pekat) supaya tidak menyatu dengan sheet putih maupun ikon yang berwarna krem. */
private val FramePlate = Color(0xFFF9F9F6)
private val FrameLine = Color(0xFFD3D3CD)

/**
 * Sheet Ikon aplikasi (dibuka dari Tampilan): pilih salah satu dari 16 ikon bertema, empat per baris. Ketuk satu
 * pilihan, lalu konfirmasi. Sheet TIDAK menutup sendiri setelah ikon dipilih, jadi bisa mencoba ikon lain; logo di
 * dalam app dan nilai di Tampilan langsung berubah, sedangkan ikon launcher diganti lewat activity-alias saat sheet
 * ditutup (sebagian launcher menutup app saat alias berganti; lihat [AppIcons.commit]).
 */
@Composable
fun AppIconSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val current = AppIcons.selected
    // Pilihan yang menunggu konfirmasi (nama enum supaya tahan putar layar).
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    // Sudah ada ikon yang diganti di sheet ini: tombol penutup berubah dari Batal jadi Tutup.
    var changed by rememberSaveable { mutableStateOf(false) }
    // Daftar ikon digulir di dalam kartu setinggi paling banyak 52% layar; judul dan tombol Batal tetap terlihat.
    // Minimal 220dp supaya di layar pendek (landscape) daftarnya tetap bisa dipakai; kartu luar ikut bisa digulir.
    val listMaxHeight = (LocalConfiguration.current.screenHeightDp * 0.52f).coerceAtLeast(220f).dp

    // Terapkan ke launcher begitu sheet hilang dari layar (ditutup, atau halaman Tampilan ditinggalkan).
    DisposableEffect(Unit) {
        onDispose {
            val appCtx = context.applicationContext
            when (AppIcons.commit(appCtx)) {
                true -> app.tunes.player.OlyunoWidget.refresh(appCtx)
                false -> TopMessages.show(t("Gagal mengganti ikon."))
                null -> Unit
            }
        }
    }

    IosSheet(onDismiss = onDismiss, closeLabel = if (changed) t("Tutup") else t("Batal")) {
        IosCard {
            IosCardTitle(t("Ikon aplikasi"))
            Text(
                t("Pilih ikon Olyuno di layar utama."),
                style = MaterialTheme.typography.bodySmall,
                color = sheetInk.copy(alpha = 0.65f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, bottom = 4.dp),
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = listMaxHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                AppIcon.entries.chunked(4).forEach { rowItems ->
                    Row(Modifier.fillMaxWidth()) {
                        rowItems.forEach { v ->
                            IconChoice(v, selected = v == current, modifier = Modifier.weight(1f)) {
                                if (v != current) pending = v.name
                            }
                        }
                        repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Text(
                    t("Ikon berganti saat sheet ditutup. Di sebagian launcher, ikon di layar utama bisa hilang dan perlu dipasang ulang."),
                    style = MaterialTheme.typography.bodySmall,
                    color = sheetInk.copy(alpha = 0.6f),
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
                )
            }
        }
    }

    val target = pending?.let { name -> AppIcon.entries.firstOrNull { it.name == name } }
    if (target != null) {
        IosDialog(
            onDismiss = { pending = null },
            title = t("Ganti ikon ke %s?", iconDisplayName(target)),
            message = t("Ikon di layar utama berganti saat sheet ditutup. Aplikasi bisa tertutup sebentar."),
            actions = listOf(
                IosAction(t("Batal"), { pending = null }, tone = IosTone.Plain),
                IosAction(
                    t("Ganti"),
                    {
                        pending = null
                        AppIcons.choose(target)
                        changed = true
                        TopMessages.show(t("Ikon diganti ke %s", iconDisplayName(target)))
                    },
                    bold = true,
                ),
            ),
        )
    }
}

/** Ikon launcher digambar dari lapisan yang sama dengan ikon adaptif (latar + gambar depan), dipotong squircle. */
@Composable
private fun IconTile(v: AppIcon, modifier: Modifier) {
    val shape = RoundedCornerShape(30)
    Box(modifier.clip(shape).background(Color(v.bg)).border(1.dp, Color.Black.copy(alpha = 0.14f), shape)) {
        // Kanvas adaptif 108dp, area terlihat 72dp: perbesar 1,5x supaya pas dengan tampilan di launcher.
        Image(
            painter = painterResource(v.fg),
            contentDescription = iconDisplayName(v),
            modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f },
        )
    }
}

@Composable
private fun IconChoice(v: AppIcon, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val ink = sheetInk
    Column(
        modifier
            .padding(horizontal = 3.dp, vertical = 4.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Bingkai kotak sudut tumpul berlatar putih hangat; ikon aktif: garis tebal dan centang di pojok.
        Box {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(FramePlate)
                    .border(if (selected) 2.5.dp else 1.5.dp, if (selected) ink else FrameLine, RoundedCornerShape(14.dp))
                    .padding(5.dp),
            ) {
                IconTile(v, Modifier.fillMaxWidth().aspectRatio(1f))
            }
            if (selected) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 5.dp, y = (-5).dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(ink),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = sheetContainerColor(), modifier = Modifier.size(12.dp))
                }
            }
        }
        Text(
            iconDisplayName(v),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = ink,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(top = 5.dp),
        )
    }
}
