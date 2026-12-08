package app.tunes.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.tunes.lyrics.LyricsKind
import app.tunes.lyrics.LyricsSource
import app.tunes.i18n.t

/**
 * Sheet pendek untuk memilih layanan lirik. Awalnya hanya "Otomatis" + "Lainnya ›"; setelah "Lainnya"
 * diketuk, sheet melebar secukupnya dan menampilkan LRCLIB, Better Lyrics, Lyrics Plus, dan BiniLyrics.
 */
@Composable
fun LyricsSourceSheet(
    current: LyricsSource,
    availability: Map<LyricsSource, LyricsKind>,
    onSelect: (LyricsSource) -> Unit,
    onDismiss: () -> Unit,
) {
    var expanded by remember { mutableStateOf(current != LyricsSource.Auto) }
    val sources = if (expanded) {
        listOf(LyricsSource.Auto, LyricsSource.Lrclib, LyricsSource.BetterLyrics, LyricsSource.LyricsPlus, LyricsSource.BiniLyrics)
    } else {
        listOf(LyricsSource.Auto)
    }
    ChoiceActionSheet(
        title = t("Lirik"),
        options = sources.map { ChoiceOption(it, t(it.label), sourceDescription(it, availability)) },
        selected = current,
        onPick = onSelect,
        onDismiss = onDismiss,
        footer = { ActionSheetFooterRow(t("Lainnya"), chevron = true, onClick = { expanded = true }) },
        showFooter = !expanded,
    )
}

/**
 * Deskripsi per layanan untuk lagu ini; Otomatis tetap "Pemilihan lirik yang cocok".
 * Belum / gagal dicek (mis. tanpa jaringan) = "Lirik tersedia".
 */
private fun sourceDescription(source: LyricsSource, availability: Map<LyricsSource, LyricsKind>): String =
    t(
        if (source == LyricsSource.Auto) source.description else when (availability[source]) {
            LyricsKind.None -> "Lirik tidak tersedia"
            LyricsKind.Word -> "Menampilkan lirik per kata"
            LyricsKind.Line -> "Menampilkan lirik per baris"
            LyricsKind.Plain -> "Lirik tidak sinkron"
            null -> "Lirik tersedia"
        },
    )

/** Handle sheet yang dipakai semua sheet di layar lirik (putih transparan di atas latar gelap). */
@Composable
internal fun LyricsSheetHandle() {
    Box(
        Modifier
            .padding(vertical = 12.dp)
            .width(36.dp)
            .height(4.dp)
            .clip(CircleShape)
            .background(sheetInk.copy(alpha = 0.4f)),
    )
}
