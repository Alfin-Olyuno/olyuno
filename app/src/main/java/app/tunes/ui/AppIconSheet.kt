package app.tunes.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tunes.data.AppIconVariant
import app.tunes.data.AppIcons
import app.tunes.data.IconGroup
import app.tunes.i18n.t

/** Nama ikon untuk tampilan: gaya Warna cukup nama warnanya, gaya lain diawali nama gaya (mis. "Terang Biru"). */
fun iconDisplayName(v: AppIconVariant): String =
    if (v.group == IconGroup.Warna) t(v.label) else t(v.group.label) + " " + t(v.label)

/**
 * Sheet Ikon aplikasi (dibuka dari Tampilan): pilih ikon Olyuno di launcher dari empat gaya (Warna, Terang, Solid,
 * Garis). Ketuk satu pilihan, lalu konfirmasi; ikon berganti lewat activity-alias (lihat [AppIcons]). Hanya mengubah
 * ikon di launcher dan warna logo di dalam app, bukan warna tampilan aplikasi.
 */
@Composable
fun AppIconSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val current = AppIcons.variant
    // Pilihan yang menunggu konfirmasi (nama enum supaya tahan putar layar).
    var pending by rememberSaveable { mutableStateOf<String?>(null) }

    IosSheet(onDismiss = onDismiss) { _ ->
        IosCard {
            IosCardTitle(t("Ikon aplikasi"))
            Text(
                t("Pilih ikon Olyuno di layar utama dan daftar aplikasi."),
                style = MaterialTheme.typography.bodySmall,
                color = sheetInk.copy(alpha = 0.65f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, bottom = 4.dp),
            )
            IconGroup.entries.forEach { group ->
                Text(
                    t(group.label),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = sheetInk.copy(alpha = 0.55f),
                    modifier = Modifier.padding(start = 22.dp, top = 14.dp, bottom = 4.dp),
                )
                Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
                    AppIconVariant.entries.filter { it.group == group }.chunked(4).forEach { rowItems ->
                        Row(Modifier.fillMaxWidth()) {
                            rowItems.forEach { v ->
                                IconChoice(v, selected = v == current, modifier = Modifier.weight(1f)) {
                                    if (v != current) pending = v.name
                                }
                            }
                            repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            Text(
                t("Ikon di launcher berganti beberapa detik setelah dipilih. Di sebagian launcher, ikon yang sudah dipasang di layar utama bisa hilang dan perlu dipasang ulang dari daftar aplikasi."),
                style = MaterialTheme.typography.bodySmall,
                color = sheetInk.copy(alpha = 0.6f),
                modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 16.dp),
            )
        }
    }

    val target = pending?.let { name -> AppIconVariant.entries.firstOrNull { it.name == name } }
    if (target != null) {
        IosDialog(
            onDismiss = { pending = null },
            title = t("Ganti ikon ke %s?", iconDisplayName(target)),
            message = t("Aplikasi bisa tertutup sebentar saat ikon berganti."),
            actions = listOf(
                IosAction(t("Batal"), { pending = null }, tone = IosTone.Plain),
                IosAction(
                    t("Ganti"),
                    {
                        pending = null
                        if (AppIcons.apply(context, target)) {
                            // Widget memakai ikon launcher sebagai gambar cadangan; perbarui supaya ikut ikon baru.
                            app.tunes.player.OlyunoWidget.refresh(context.applicationContext)
                            TopMessages.show(t("Ikon diganti ke %s", iconDisplayName(target)))
                            onDismiss()
                        } else {
                            TopMessages.show(t("Gagal mengganti ikon."))
                        }
                    },
                    bold = true,
                ),
            ),
        )
    }
}

/** Ikon launcher digambar dari lapisan yang sama dengan ikon adaptif (latar + gambar depan), dipotong squircle. */
@Composable
private fun IconTile(v: AppIconVariant, modifier: Modifier) {
    val end = v.bgEnd
    val bg = if (end != null) Modifier.background(Brush.linearGradient(listOf(Color(v.bg), Color(end)))) else Modifier.background(Color(v.bg))
    Box(modifier.clip(RoundedCornerShape(23)).then(bg)) {
        // Kanvas adaptif 108dp, area terlihat 72dp: perbesar 1,5x supaya pas dengan tampilan di launcher.
        Image(
            painter = painterResource(v.fg),
            contentDescription = iconDisplayName(v),
            modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f },
        )
    }
}

@Composable
private fun IconChoice(v: AppIconVariant, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Column(
        modifier
            .padding(2.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) sheetInk.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth(0.8f).aspectRatio(1f)) {
            IconTile(v, Modifier.fillMaxSize())
            if (selected) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 4.dp, y = 4.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(13.dp))
                }
            }
        }
        Text(
            t(v.label),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = sheetInk,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}
