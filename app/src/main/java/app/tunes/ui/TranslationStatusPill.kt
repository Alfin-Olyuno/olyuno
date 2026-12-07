package app.tunes.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tunes.i18n.t

/** Keadaan yang ditampilkan [TranslationStatusPill]. */
enum class TranslationPillKind { Loading, Error }

/**
 * Status terjemahan lirik, gaya iOS: kapsul gelap tembus pandang di atas layar, di bawah bilah status.
 * Memuat = indikator putar kecil + "Menerjemahkan…". Gagal = judul
 * "Gagal menerjemahkan" dengan keterangan "Ketuk untuk coba lagi" (seluruh bagian kiri bisa diketuk),
 * dan tombol X bulat di kanan untuk menutupnya. [kind] null = disembunyikan (dengan animasi).
 * Warnanya tetap gelap di atas lirik apa pun, jadi tidak ikut tema.
 */
@Composable
fun TranslationStatusPill(
    kind: TranslationPillKind?,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Keadaan terakhir ditahan supaya isi tidak berubah di tengah animasi keluar.
    var held by remember { mutableStateOf(TranslationPillKind.Loading) }
    if (kind != null) held = kind

    val smooth = LocalSmoothAnim.current
    AnimatedVisibility(
        visible = kind != null,
        modifier = modifier,
        enter = if (smooth) fadeIn(tween(200)) + scaleIn(tween(240), initialScale = 0.92f) +
            slideInVertically(tween(300)) { -it - 48 } else fadeIn(tween(1)),
        exit = if (smooth) fadeOut(tween(160)) + scaleOut(tween(180), targetScale = 0.94f) +
            slideOutVertically(tween(220)) { -it - 48 } else fadeOut(tween(1)),
    ) {
        val shape = RoundedCornerShape(22.dp)
        Row(
            Modifier
                .widthIn(max = 320.dp)
                .shadow(14.dp, shape, ambientColor = Color.Black.copy(alpha = 0.3f), spotColor = Color.Black.copy(alpha = 0.35f))
                .clip(shape)
                .background(PillSurface)
                .border(0.5.dp, Color.White.copy(alpha = 0.14f), shape),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (held) {
                TranslationPillKind.Loading -> LoadingContent()
                TranslationPillKind.Error -> {
                    Row(
                        Modifier
                            .weight(1f, fill = false)
                            .clickable(onClick = onRetry)
                            .padding(start = 18.dp, top = 9.dp, bottom = 9.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column {
                            Text(
                                t("Gagal menerjemahkan"),
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                t("Ketuk untuk coba lagi"),
                                color = Color.White.copy(alpha = 0.62f),
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Box(
                        Modifier
                            .padding(end = 10.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = t("Tutup"),
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingContent() {
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(15.dp),
            color = Color.White.copy(alpha = 0.9f),
            strokeWidth = 2.dp,
        )
        Text(
            t("Menerjemahkan…"),
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

private val PillSurface = Color(0xFF1C1C1E).copy(alpha = 0.97f)
