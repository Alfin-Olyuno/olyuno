package app.tunes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tunes.MainViewModel
import app.tunes.data.LyricsOffsetStore
import app.tunes.i18n.t
import kotlinx.coroutines.delay

/** Lagu diputar mulai sekian ms sebelum baris sasaran, jadi lirik yang meleset sampai ±8 detik masih tertangkap. */
private const val SYNC_LEAD_MS = 8_000L

/** Perkiraan jeda reaksi manusia (ms) yang dikurangkan dari waktu ketukan. */
private const val SYNC_REACTION_MS = 180L

/**
 * Sinkronkan lirik dengan ketukan (r92): lagu diputar dari [SYNC_LEAD_MS] sebelum [line], pengguna mengetuk saat kata
 * pertama baris itu dinyanyikan. Selisih = waktu baris di data lirik - waktu ketukan (setelah dikurangi jeda reaksi);
 * hasilnya dibulatkan ke 10 ms dan dipakai sebagai geser waktu lirik lagu ini lewat [onApply].
 */
@Composable
internal fun LyricsTapSyncSheet(
    vm: MainViewModel,
    line: app.tunes.lyrics.LyricLine,
    onApply: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var round by remember { mutableIntStateOf(0) }
    var measured by remember { mutableStateOf<Int?>(null) }
    var missed by remember { mutableStateOf(false) }
    LaunchedEffect(round) {
        measured = null
        missed = false
        vm.seekTo((line.timeMs - SYNC_LEAD_MS).coerceAtLeast(0L))
        if (!vm.player.value.isPlaying) vm.togglePlay()
        delay(SYNC_LEAD_MS * 2)
        if (measured == null) missed = true
    }
    IosSheet(onDismiss = onDismiss, closeLabel = t("Tutup")) {
        IosCard {
            IosCardTitle(t("Sinkronkan lirik"))
            Text(
                t("Ketuk tombol di bawah tepat saat kata pertama baris ini mulai dinyanyikan."),
                color = sheetInk.copy(alpha = 0.72f),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            )
            Text(
                line.text,
                color = sheetInk,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            )
            val m = measured
            if (m == null) {
                Box(
                    Modifier
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .softClickable(pressedScale = 0.98f) {
                            val tap = vm.positionNow() - SYNC_REACTION_MS
                            val raw = line.timeMs - tap
                            measured = ((raw / 10L) * 10L).toInt()
                                .coerceIn(-LyricsOffsetStore.MAX_MS, LyricsOffsetStore.MAX_MS)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        t("Ketuk saat dinyanyikan"),
                        color = MaterialTheme.colorScheme.onPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (missed) {
                    Text(
                        t("Tidak ada ketukan. Tekan Ulangi."),
                        color = sheetInk.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                    )
                }
            } else {
                Text(
                    String.format(java.util.Locale.ROOT, "%+d ms", m),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    when {
                        m in -49..49 -> t("Lirik sudah pas")
                        m > 0 -> t("Lirik terlambat, akan dimajukan")
                        else -> t("Lirik terlalu cepat, akan dimundurkan")
                    },
                    color = sheetInk.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp),
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ActionTile(Icons.Rounded.Refresh, t("Ulangi"), { round++ }, Modifier.weight(1f))
                if (m != null) ActionTile(Icons.Rounded.Check, t("Terapkan"), { onApply(m) }, Modifier.weight(1f))
            }
        }
    }
}
