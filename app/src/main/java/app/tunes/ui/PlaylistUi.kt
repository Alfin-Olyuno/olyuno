package app.tunes.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tunes.MainViewModel
import app.tunes.data.ImportUi
import app.tunes.data.LocalPlaylist
import app.tunes.i18n.t
import app.tunes.innertube.SongItem
import app.tunes.player.PlayerState

// ------------------------------------------------------------ dialog nama

/** Dialog satu kolom untuk nama playlist (buat baru / ganti nama). */
@Composable
private fun PlaylistNameDialog(
    title: String,
    confirmText: String,
    initial: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial) }
    IosDialog(
        onDismiss = onDismiss,
        title = title,
        actions = listOf(
            IosAction(t("Batal"), onDismiss, tone = IosTone.Plain),
            IosAction(confirmText, { onConfirm(name.trim()) }, bold = true, enabled = name.isNotBlank()),
        ),
    ) {
        Column(Modifier.padding(start = 22.dp, end = 22.dp, bottom = 16.dp)) {
            IosTextField(value = name, onValueChange = { name = it.take(60) }, placeholder = t("Nama playlist"))
        }
    }
}

// ------------------------------------------------------------ dialog impor playlist

/**
 * Impor playlist: tempel link Spotify / YouTube Music / YouTube / Deezer (playlist publik) atau daftar lagu / CSV.
 * Tiga keadaan mengikuti [MainViewModel.importUi]: isian, proses, lalu hasil (atau gagal).
 */
@Composable
private fun PlaylistImportDialog(vm: MainViewModel, onClose: () -> Unit) {
    val ui by vm.importUi.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                ctx.contentResolver.openInputStream(uri)?.reader()?.use { r ->
                    val buf = CharArray(200_000)
                    val n = r.read(buf)
                    if (n > 0) String(buf, 0, n) else ""
                }
            }.getOrNull().orEmpty()
            if (text.isNotBlank()) input = text
        }
    }
    val hint = MaterialTheme.colorScheme.onSurfaceVariant

    when (val st = ui) {
        is ImportUi.Idle -> IosDialog(
            onDismiss = onClose,
            title = t("Impor playlist"),
            actions = listOf(
                IosAction(t("Batal"), onClose, tone = IosTone.Plain),
                IosAction(t("Impor"), { vm.startImport(input) }, bold = true, enabled = input.isNotBlank()),
            ),
        ) {
            Column(Modifier.padding(start = 22.dp, end = 22.dp, bottom = 16.dp)) {
                IosTextField(
                    value = input,
                    onValueChange = { input = it.take(50_000) },
                    placeholder = t("Link playlist atau daftar lagu"),
                    minLines = 3,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    t("Bisa dari Spotify, YouTube Music, YouTube, dan Deezer (playlist publik), atau tempel daftar lagu satu per baris."),
                    style = MaterialTheme.typography.bodySmall,
                    color = hint,
                )
                TextButton(onClick = { picker.launch("*/*") }) { Text(t("Pilih file CSV atau teks")) }
            }
        }

        is ImportUi.Running -> IosDialog(
            onDismiss = {},
            title = t("Mengimpor…"),
            message = if (st.total == 0) t("Membaca playlist…") else t("Mencocokkan lagu %d dari %d", st.done, st.total),
            actions = listOf(IosAction(t("Batal"), { vm.cancelImport(); onClose() }, tone = IosTone.Plain)),
        )

        is ImportUi.Done -> IosDialog(
            onDismiss = onClose,
            title = t("Impor selesai"),
            message = t("%d dari %d lagu masuk ke \"%s\".", st.result.matched, st.result.total, st.result.name),
            actions = listOf(IosAction(t("Selesai"), onClose, bold = true)),
        ) {
            if (st.result.missed.isNotEmpty()) {
                Column(Modifier.padding(start = 22.dp, end = 22.dp, bottom = 16.dp)) {
                    Text(t("Tidak ditemukan:"), style = MaterialTheme.typography.labelMedium, color = hint)
                    st.result.missed.take(6).forEach {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = hint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (st.result.missed.size > 6) {
                        Text(t("dan %d lainnya", st.result.missed.size - 6), style = MaterialTheme.typography.bodySmall, color = hint)
                    }
                }
            }
        }

        is ImportUi.Failed -> IosDialog(
            onDismiss = onClose,
            title = t("Impor gagal"),
            message = st.message,
            actions = listOf(
                IosAction(t("Tutup"), onClose, tone = IosTone.Plain),
                IosAction(t("Coba lagi"), vm::closeImport, bold = true),
            ),
        )
    }
}

// ------------------------------------------------------------ pemilih playlist

/**
 * Pemilih "Tambah ke playlist". Terbuka bila [MainViewModel.playlistPicker] berisi lagu: pilih playlist yang ada atau
 * buat yang baru (langsung berisi lagu itu). Digambar sekali di OlyunoRoot supaya bisa dipanggil dari menu lagu mana pun.
 */
@Composable
fun PlaylistPickerHost(vm: MainViewModel) {
    val songs by vm.playlistPicker.collectAsStateWithLifecycle()
    val picked = songs ?: return
    val playlists by vm.localPlaylists.collectAsStateWithLifecycle()
    var creating by remember(picked) { mutableStateOf(false) }

    if (creating || playlists.isEmpty()) {
        PlaylistNameDialog(
            title = t("Playlist baru"),
            confirmText = t("Buat"),
            initial = "",
            onConfirm = { name ->
                vm.createPlaylist(name, picked)
                vm.closePlaylistPicker()
            },
            onDismiss = vm::closePlaylistPicker,
        )
        return
    }
    IosDialog(
        onDismiss = vm::closePlaylistPicker,
        title = t("Tambah ke playlist"),
        actions = listOf(IosAction(t("Batal"), vm::closePlaylistPicker, tone = IosTone.Plain)),
    ) {
        Column(Modifier.padding(horizontal = 22.dp)) {
            PickerRow(icon = Icons.Rounded.Add, label = t("Playlist baru"), sub = null) { creating = true }
            playlists.forEach { pl ->
                PickerRow(
                    icon = Icons.Rounded.QueueMusic,
                    label = pl.name,
                    sub = t("%d lagu", pl.songs.size),
                ) {
                    vm.addToPlaylist(pl, picked)
                    vm.closePlaylistPicker()
                }
            }
        }
    }
}

@Composable
private fun PickerRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, sub: String?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) {
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ------------------------------------------------------------ halaman daftar playlist

/** Halaman "Playlist saya": buat playlist baru, buka, ganti nama, atau hapus. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun LocalPlaylistsPage(
    vm: MainViewModel,
    playlists: List<LocalPlaylist>,
    player: PlayerState,
    onBack: () -> Unit,
    onOpen: (Long) -> Unit,
    onOpenPlayer: () -> Unit,
) {
    PageBackHandler(onBack = onBack)
    val search = rememberListSearch()
    ListSearchBackHandler(search)
    val shown = remember(playlists, search.query) {
        val q = search.query.trim()
        if (q.isEmpty()) playlists else playlists.filter { it.name.contains(q, ignoreCase = true) }
    }
    val bars = rememberBarsCollapse(countUnconsumed = true)
    var showCreate by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<LocalPlaylist?>(null) }
    var deleting by remember { mutableStateOf<LocalPlaylist?>(null) }
    var menuForId by remember { mutableStateOf<Long?>(null) }
    val links by vm.playlistLinks.collectAsStateWithLifecycle()

    PageSurface {
        MiniPlayerScaffold(
            topBar = {
                SearchableTopBar(
                    title = t("Playlist saya"),
                    onBack = onBack,
                    search = search,
                    canSearch = playlists.isNotEmpty(),
                    hintWords = playlistSearchWords(playlists.size),
                )
            },
            bars = bars,
            vm = vm,
            player = player,
            onOpenPlayer = onOpenPlayer,
        ) {
            if (playlists.isEmpty()) Column(Modifier.fillMaxSize().padding(top = LocalTopInset.current)) {
                LibraryMenuRow(Icons.Rounded.FileDownload, t("Impor playlist"), onClick = { showImport = true })
                androidx.compose.foundation.layout.Box(Modifier.weight(1f).fillMaxWidth()) {
                    EmptyState(EmptyKind.Playlists, onAction = { showCreate = true })
                }
            } else LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = LocalTopInset.current, bottom = LocalBottomInset.current),
            ) {
                item(key = "create") {
                    LibraryMenuRow(Icons.Rounded.Add, t("Playlist baru"), onClick = { showCreate = true })
                }
                item(key = "import") {
                    LibraryMenuRow(Icons.Rounded.FileDownload, t("Impor playlist"), onClick = { showImport = true })
                }
                if (playlists.isNotEmpty() && shown.isEmpty()) {
                    item(key = "noresult") {
                        Text(
                            t("Tidak ada hasil"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                        )
                    }
                }
                items(shown, key = { it.id }) { pl ->
                    PlaylistRow(
                        modifier = smoothItem(),
                        playlist = pl,
                        linked = pl.id in links,
                        onClick = { onOpen(pl.id) },
                        onMenu = { menuForId = pl.id },
                    )
                }
            }
        }
    }

    // Titik tiga di tiap baris: bottom sheet (putar, acak, antrean, ganti nama, YouTube Music, hapus).
    val menuPlaylist = playlists.firstOrNull { it.id == menuForId }
    if (menuPlaylist != null) {
        PlaylistMenuSheet(
            vm = vm,
            playlist = menuPlaylist,
            ytId = links[menuPlaylist.id],
            onRename = { renaming = menuPlaylist },
            onDelete = { deleting = menuPlaylist },
            onDismiss = { menuForId = null },
        )
    }
    if (showImport) {
        PlaylistImportDialog(vm = vm, onClose = { showImport = false; vm.closeImport() })
    }
    if (showCreate) {
        PlaylistNameDialog(
            title = t("Playlist baru"),
            confirmText = t("Buat"),
            initial = "",
            onConfirm = {
                vm.createPlaylist(it)
                showCreate = false
            },
            onDismiss = { showCreate = false },
        )
    }
    renaming?.let { pl ->
        PlaylistNameDialog(
            title = t("Ganti nama"),
            confirmText = t("Simpan"),
            initial = pl.name,
            onConfirm = {
                vm.renamePlaylist(pl.id, it)
                renaming = null
            },
            onDismiss = { renaming = null },
        )
    }
    deleting?.let { pl ->
        ConfirmDeleteDialog(
            title = t("Hapus playlist?"),
            message = t("\"%s\" akan dihapus. Lagunya sendiri tidak ikut terhapus.", pl.name),
            onConfirm = {
                vm.deletePlaylist(pl.id)
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun PlaylistRow(
    modifier: Modifier,
    playlist: LocalPlaylist,
    linked: Boolean,
    onClick: () -> Unit,
    onMenu: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlaylistCover(playlist.songs, Modifier.size(52.dp), RoundedCornerShape(12.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(playlist.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                t("%d lagu", playlist.songs.size) + if (linked) " · YouTube Music" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onMenu) {
            Icon(Icons.Rounded.MoreHoriz, contentDescription = t("Menu"))
        }
    }
}

// ------------------------------------------------------------ halaman isi playlist

/** Isi satu playlist: Putar / Acak, lalu daftar lagu dengan menu (naikkan, turunkan, hapus dari playlist). */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun LocalPlaylistDetailPage(
    vm: MainViewModel,
    playlist: LocalPlaylist?,
    player: PlayerState,
    currentId: String?,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
) {
    PageBackHandler(onBack = onBack)
    val search = rememberListSearch()
    ListSearchBackHandler(search)
    val bars = rememberBarsCollapse(countUnconsumed = true)
    // Playlist dihapus saat halaman ini terbuka: kembali ke daftar.
    LaunchedEffect(playlist == null) { if (playlist == null) onBack() }
    val songs: List<SongItem> = playlist?.songs.orEmpty()
    val playMode = rememberPlayButtonMode(player, songs)
    val sortState = rememberSortState(vm, "playlist", t("Urutan playlist"))
    sortState.Sheet()
    val listState = rememberLazyListState()
    KeepScrollOnSort(sortState, listState)
    // Urutan pilihan hanya tampilan; urutan playlist yang sebenarnya (Naikkan / Turunkan) tidak berubah.
    val ordered = remember(songs, sortState.cacheKey) { sortState.sorted(songs) }
    val shown = remember(ordered, search.query) { ordered.filterBySearch(search.query) }
    val filtering = search.query.isNotBlank()
    // Naikkan / Turunkan hanya masuk akal di urutan playlist sendiri, tanpa pencarian.
    val canReorder = !filtering && sortState.sort == app.tunes.data.SongSort.DEFAULT

    PageSurface {
        MiniPlayerScaffold(
            topBar = {
                SearchableTopBar(
                    title = playlist?.name.orEmpty(),
                    onBack = onBack,
                    search = search,
                    canSearch = songs.isNotEmpty(),
                    sort = sortState.takeIf { songs.size > 1 },
                    hintWords = songSearchWords(songs.size),
                )
            },
            bars = bars,
            vm = vm,
            player = player,
            onOpenPlayer = onOpenPlayer,
        ) {
            if (playlist == null) return@MiniPlayerScaffold
            if (songs.isEmpty()) {
                EmptyState(EmptyKind.PlaylistSongs)
            } else if (shown.isEmpty()) {
                CenterMessage(t("Tidak ada hasil"))
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(top = LocalTopInset.current, bottom = LocalBottomInset.current),
                ) {
                    item(key = "actions") {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Button(
                                onClick = { if (playMode == PlayButtonMode.Play) vm.playList(ordered, 0) else vm.togglePlay() },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.weight(1f),
                            ) {
                                // Putar → Jeda saat lagu dari playlist ini sedang diputar → Lanjutkan saat dijeda.
                                PlayButtonContent(playMode, iconSize = 20.dp) { label ->
                                    Text(
                                        label,
                                        color = lightFillInk(MaterialTheme.colorScheme.primary),
                                        fontWeight = lightFillWeight(MaterialTheme.colorScheme.primary),
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = { vm.playList(ordered.shuffled(), 0) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(t("Acak"))
                            }
                        }
                    }
                    itemsIndexed(shown, key = { _, s -> s.videoId }) { index, song ->
                        SongRow(
                            modifier = smoothItem(),
                            song = song,
                            isCurrent = song.videoId == currentId,
                            onClick = { vm.playList(shown, index) },
                            menu = { dismiss ->
                                SongMenu(vm, song, dismiss)
                                if (canReorder && index > 0) {
                                    SheetMenuItem(t("Naikkan"), Icons.Rounded.ArrowUpward) {
                                        vm.moveInPlaylist(playlist.id, song.videoId, -1); dismiss()
                                    }
                                }
                                if (canReorder && index < songs.lastIndex) {
                                    SheetMenuItem(t("Turunkan"), Icons.Rounded.ArrowDownward) {
                                        vm.moveInPlaylist(playlist.id, song.videoId, 1); dismiss()
                                    }
                                }
                                SheetMenuItem(t("Hapus dari playlist"), Icons.Rounded.Delete, destructive = true) {
                                    vm.removeFromPlaylist(playlist.id, song.videoId); dismiss()
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}


/**
 * Sampul playlist ala Spotify: kolase 2x2 dari sampul empat lagu pertama (urutan: kiri atas, kanan atas,
 * kiri bawah, kanan bawah). Bila sampul yang berbeda kurang dari empat (mis. satu album), tampil satu sampul
 * dari lagu pertama. Playlist kosong menampilkan ikon not musik.
 */
@Composable
fun PlaylistCover(
    songs: List<SongItem>,
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(12.dp),
) {
    val covers = remember(songs) { songs.mapNotNull { it.thumbnail }.distinct().take(4) }
    if (covers.size < 4) {
        Artwork(covers.firstOrNull(), modifier, shape)
        return
    }
    val tile = androidx.compose.ui.graphics.RectangleShape
    Column(modifier.clip(shape)) {
        for (row in 0..1) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                for (col in 0..1) {
                    Artwork(covers[row * 2 + col], Modifier.weight(1f).fillMaxSize(), tile)
                }
            }
        }
    }
}
