package app.tunes.ui

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tunes.MainViewModel
import app.tunes.i18n.t
import app.tunes.innertube.CollectionRef
import app.tunes.player.PlayerState

/** Daftar artis yang diikuti: lokal bila belum login, cermin langganan YouTube Music bila sudah login. */
@Composable
fun FollowedArtistsPage(
    vm: MainViewModel,
    player: PlayerState,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
) {
    val list by vm.followedArtists.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refreshFollowed() }
    SubPage(title = t("Artis diikuti"), vm = vm, player = player, onBack = onBack, onOpenPlayer = onOpenPlayer) {
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = t("Belum ada artis yang diikuti"),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = LocalTopInset.current + 8.dp, bottom = LocalBottomInset.current)) {
                items(list, key = { it.key }) { ref ->
                    EntityRow(
                        ref,
                        trailing = { ArtistMenu(vm, ref) },
                        onClick = { vm.openCollection(ref) },
                    )
                }
            }
        }
    }
}

/** Titik tiga di kanan tiap artis: putar acak, tambah ke antrean, bagikan, berhenti ikuti. */
@Composable
private fun ArtistMenu(vm: MainViewModel, ref: CollectionRef) {
    var open by remember { mutableStateOf(false) }
    val context = LocalContext.current
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Rounded.MoreVert, contentDescription = t("Menu"))
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = glassMenuColor(),
            border = glassEdge(),
        ) {
            DropdownMenuItem(
                text = { Text(t("Putar acak")) },
                leadingIcon = { Icon(Icons.Rounded.Shuffle, null) },
                onClick = { open = false; vm.shuffleArtist(ref) },
            )
            DropdownMenuItem(
                text = { Text(t("Tambah ke antrean")) },
                leadingIcon = { Icon(Icons.Rounded.QueueMusic, null) },
                onClick = { open = false; vm.queueArtist(ref) },
            )
            DropdownMenuItem(
                text = { Text(t("Bagikan artis")) },
                leadingIcon = { Icon(Icons.Rounded.Share, null) },
                onClick = { open = false; shareArtist(context, ref) },
            )
            DropdownMenuItem(
                text = { Text(t("Berhenti ikuti"), color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Rounded.PersonRemove, null, tint = MaterialTheme.colorScheme.error) },
                onClick = { open = false; vm.toggleFollow(ref) },
            )
        }
    }
}

/** Bagikan nama artis + tautan YouTube Music lewat menu berbagi bawaan Android. */
private fun shareArtist(context: Context, ref: CollectionRef) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, ref.title)
        putExtra(
            Intent.EXTRA_TEXT,
            ref.browseId?.let { "${ref.title}\nhttps://music.youtube.com/channel/$it" } ?: ref.title,
        )
    }
    try {
        context.startActivity(Intent.createChooser(send, t("Bagikan artis")))
    } catch (e: Exception) {
        Toast.makeText(context, t("Tidak ada aplikasi untuk berbagi"), Toast.LENGTH_SHORT).show()
    }
}
