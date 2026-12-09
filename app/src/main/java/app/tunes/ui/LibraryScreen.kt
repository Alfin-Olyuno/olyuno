package app.tunes.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.runtime.remember
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import app.tunes.MainViewModel
import app.tunes.innertube.SongItem
import app.tunes.i18n.t

/** Daftar lagu sederhana, dipakai untuk "Disukai" dan "Riwayat". */
@Composable
fun SongListScreen(
    title: String,
    songs: List<SongItem>,
    emptyText: String,
    vm: MainViewModel,
    currentId: String?,
) {
    Column(Modifier.fillMaxSize()) {
        Text(
            text = title,
            style = glassPageTitleStyle(MaterialTheme.typography.headlineSmall),
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp),
        )
        if (songs.isEmpty()) {
            EmptyState(EmptyKind.NoSongs, title = emptyText)
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = LocalBottomInset.current),
            ) {
                itemsIndexed(songs, key = { _, s -> s.videoId }) { index, song ->
                    SongRow(
                        modifier = smoothItem(),
                        song = song,
                        isCurrent = song.videoId == currentId,
                        onClick = { vm.playList(songs, index) },
                        menu = { dismiss -> SongMenu(vm, song, dismiss) },
                    )
                }
            }
        }
    }
}

/** Halaman tab Koleksi: judul, lalu daftar menu polos (Terakhir dilihat, Disukai, Playlist saya, Diunduh, Lagu perangkat). */
@Composable
fun CollectionHomeScreen(
    onOpenRecent: () -> Unit,
    onOpenLiked: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenDeviceSongs: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenFollowed: () -> Unit = {},
    onOpenSmart: () -> Unit = {},
) {
    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().padding(top = LocalTabTopInset.current)) {
        Text(
            text = t("Koleksi"),
            style = glassPageTitleStyle(MaterialTheme.typography.headlineSmall),
            modifier = Modifier.padding(start = 20.dp, top = 16.dp, end = 16.dp, bottom = 8.dp),
        )
        // Daftar polos: ikon tanpa lingkaran / kartu, label, dan panah di kanan; latar halaman sendiri.
        androidx.compose.foundation.layout.Column(Modifier.padding(top = 8.dp)) {
            MenuItem(androidx.compose.material.icons.Icons.Rounded.History, t("Terakhir dilihat"), onOpenRecent)
            MenuItem(IosIcons.HeartFilled, t("Disukai"), onOpenLiked)
            MenuItem(androidx.compose.material.icons.Icons.Rounded.QueueMusic, t("Playlist saya"), onOpenPlaylists)
            MenuItem(androidx.compose.material.icons.Icons.Rounded.PlaylistPlay, t("Playlist pintar"), onOpenSmart)
            MenuItem(androidx.compose.material.icons.Icons.Rounded.Person, t("Artis diikuti"), onOpenFollowed)
            MenuItem(androidx.compose.material.icons.Icons.Rounded.Download, t("Diunduh"), onOpenDownloads)
            MenuItem(androidx.compose.material.icons.Icons.Rounded.PhoneAndroid, t("Lagu perangkat"), onOpenDeviceSongs)
        }
    }
}

@Composable
fun LibraryMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .softClickable(pressedScale = 0.98f, shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp), onClick = onClick)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier
                .size(44.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = androidx.compose.ui.Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        androidx.compose.foundation.layout.Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** Halaman penuh berisi daftar lagu (Terakhir dilihat / Disukai) dengan panah kembali di kiri atas. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SongListPage(
    title: String,
    songs: List<SongItem>,
    /** Teks kosong sederhana (daftar pintar punya kalimat sendiri). Kalau [empty] diisi, keadaan kosong seragam dipakai. */
    emptyText: String = "",
    empty: EmptyKind? = null,
    onGoTab: (Int) -> Unit = {},
    vm: MainViewModel,
    player: app.tunes.player.PlayerState,
    currentId: String?,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
    /** Kunci penyimpanan urutan halaman ini (tiap daftar punya pilihan sendiri) dan nama urutan aslinya. */
    sortKey: String,
    defaultSortLabel: String,
    /** Urutan yang ditawarkan di sheet Urutkan; harus memuat [app.tunes.data.SongSort.DEFAULT]. */
    sortOptions: List<app.tunes.data.SongSort> = app.tunes.data.SongSort.entries,
) {
    PageBackHandler(onBack = onBack)
    val search = rememberListSearch()
    ListSearchBackHandler(search)
    val sortState = rememberSortState(vm, sortKey, defaultSortLabel, sortOptions)
    val ordered = remember(songs, sortState.cacheKey) { sortState.sorted(songs) }
    val shown = remember(ordered, search.query) { ordered.filterBySearch(search.query) }
    sortState.Sheet()
    val listState = rememberLazyListState()
    KeepScrollOnSort(sortState, listState)
    val bars = rememberBarsCollapse(countUnconsumed = true)
    PageSurface {
        MiniPlayerScaffold(
            topBar = {
                SearchableTopBar(
                    title = title,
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
                if (songs.isEmpty()) {
                    if (empty != null) EmptyState(empty, onAction = { onGoTab(empty.tab) }) else EmptyState(EmptyKind.NoSongs, title = emptyText)
                } else if (shown.isEmpty()) {
                    EmptyState(EmptyKind.NoResults)
                } else {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        state = listState,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = LocalTopInset.current, bottom = LocalBottomInset.current),
                    ) {
                        itemsIndexed(shown, key = { _, s -> s.videoId }) { index, song ->
                            SongRow(
                                modifier = smoothItem(),
                                song = song,
                                isCurrent = song.videoId == currentId,
                                onClick = { vm.playList(shown, index) },
                                enterIndex = index,
                                menu = { dismiss -> SongMenu(vm, song, dismiss) },
                            )
                        }
                    }
                }
        }
    }
}
