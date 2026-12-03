package app.tunes.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tunes.MainViewModel
import app.tunes.i18n.t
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
                items(list, key = { it.key }) { ref -> EntityRow(ref, onClick = { vm.openCollection(ref) }) }
            }
        }
    }
}
