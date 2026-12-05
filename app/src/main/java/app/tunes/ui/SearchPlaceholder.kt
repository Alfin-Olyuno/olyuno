package app.tunes.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import app.tunes.i18n.t
import kotlinx.coroutines.delay

private const val HINT_INTERVAL_MS = 3400L
private const val HINT_MOVE_MS = 380
private const val HINT_FADE_MS = 240

/**
 * Placeholder kolom cari khas Olyuno: kata depan ([lead], mis. "Cari") tetap diam berwarna redup, lalu satu kata
 * contoh ([words]) berganti pelan dari bawah ke atas dengan warna yang sedikit lebih tegas. Hanya hitam-putih
 * (warna tema), tanpa ikon tambahan, tanpa kursor berkedip, tanpa efek ketik.
 *
 * - [lead] boleh kosong: [words] lalu dipakai sebagai kalimat utuh yang bergantian.
 * - Satu kata saja = diam (tanpa animasi dan tanpa timer).
 * - "Animasi smooth" mati = ganti kata langsung tanpa gerak.
 * - Timer hanya jalan selama placeholder tampil (kolom kosong); begitu mengetik, placeholder lepas dan timer berhenti.
 */
@Composable
fun SearchPlaceholder(
    lead: String,
    words: List<String>,
    modifier: Modifier = Modifier,
) {
    if (words.isEmpty()) return
    val smooth = LocalSmoothAnim.current
    val latest by rememberUpdatedState(words)
    var index by remember { mutableIntStateOf(0) }

    LaunchedEffect(words.size > 1) {
        if (words.size <= 1) return@LaunchedEffect
        while (true) {
            delay(HINT_INTERVAL_MS)
            index = (index + 1) % latest.size
        }
    }

    val body = searchFieldTextStyle()
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val strong = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)

    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (lead.isNotEmpty()) {
            Text(lead + " ", style = body, color = dim, maxLines = 1)
        }
        AnimatedContent(
            targetState = index % latest.size,
            transitionSpec = {
                if (smooth) {
                    (slideInVertically(tween(HINT_MOVE_MS, easing = FastOutSlowInEasing)) { it / 2 } +
                        fadeIn(tween(HINT_FADE_MS, delayMillis = 90))) togetherWith
                        (slideOutVertically(tween(HINT_MOVE_MS, easing = FastOutSlowInEasing)) { -it / 2 } +
                            fadeOut(tween(HINT_FADE_MS)))
                } else {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                }
            },
            label = "searchPlaceholderWord",
        ) { i ->
            Text(
                text = latest.getOrElse(i) { latest.first() },
                style = body,
                color = if (lead.isNotEmpty()) strong else dim,
                fontWeight = if (lead.isNotEmpty()) FontWeight.Medium else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Kata contoh untuk kolom cari di dalam daftar lagu (pasangan kata depan "Cari"):
 * "Cari judul" -> "Cari artis" -> "Cari di 128 lagu". Jumlah lagu hanya ikut kalau sudah ada isinya.
 */
@Composable
fun songSearchWords(count: Int): List<String> = buildList {
    add(t("judul"))
    add(t("artis"))
    if (count > 0) add(t("di %d lagu", count))
}

/** Kata contoh untuk kolom cari di daftar playlist: "Cari nama playlist" -> "Cari di 12 playlist". */
@Composable
fun playlistSearchWords(count: Int): List<String> = buildList {
    add(t("nama playlist"))
    if (count > 0) add(t("di %d playlist", count))
}
