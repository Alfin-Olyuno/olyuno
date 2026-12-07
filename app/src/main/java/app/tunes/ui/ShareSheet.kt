package app.tunes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.tunes.i18n.t

/**
 * Sheet "Bagikan" di menu lirik, gaya action sheet iOS: pilih mau membagikan musik (tautan), lirik (teks),
 * atau video lirik. Satu kartu berjudul + kartu Batal terpisah.
 */
@Composable
fun ShareChoiceSheet(
    onShareMusic: () -> Unit,
    onShareLyrics: () -> Unit,
    onShareVideo: () -> Unit,
    onDismiss: () -> Unit,
) {
    IosSheet(onDismiss = onDismiss) {
        IosCard {
            IosCardTitle(t("Bagikan"))
            IosActionRow(t("Bagikan lagu"), Icons.Rounded.MusicNote, onClick = onShareMusic)
            IosActionRow(t("Bagikan lirik"), Icons.Rounded.Lyrics, onClick = onShareLyrics)
            IosActionRow(t("Bagikan video"), Icons.Rounded.PlayCircle, onClick = onShareVideo)
        }
    }
}
