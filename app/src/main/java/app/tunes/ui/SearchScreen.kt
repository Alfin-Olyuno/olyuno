package app.tunes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tunes.MainViewModel
import app.tunes.SearchState
import app.tunes.innertube.SEARCH_SUGGESTION_COUNT
import app.tunes.innertube.SearchHit
import app.tunes.innertube.SongItem
import app.tunes.i18n.t

/** Jumlah riwayat pencarian yang tampil saat kolom cari tidak sedang difokus. */
private const val COLLAPSED_SEARCH_HISTORY = 5

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(vm: MainViewModel, currentId: String?) {
    val query by vm.query.collectAsStateWithLifecycle()
    val state by vm.search.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val searchHistory by vm.searchHistory.collectAsStateWithLifecycle()
    val suggestions by vm.suggestions.collectAsStateWithLifecycle()
    val moods by vm.moods.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    var confirmClear by remember { mutableStateOf(false) }
    var pendingRemove by remember { mutableStateOf<SongItem?>(null) }
    var focused by remember { mutableStateOf(false) }

    // Isi kolom cari disimpan sebagai TextFieldValue supaya posisi kursor bisa diatur (mis. ke ujung teks).
    var field by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    val fieldFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    // Query berubah dari luar (dikosongkan, dipilih dari riwayat, dsb.): ikuti, kursor di ujung teks.
    LaunchedEffect(query) {
        if (field.text != query) field = TextFieldValue(query, TextRange(query.length))
    }
    // Panah di riwayat / saran: isi kolom cari dengan kata itu tanpa mencari, kursor langsung di paling akhir,
    // dan keyboard terbuka supaya bisa langsung dilanjutkan mengetik.
    val fillQuery: (String) -> Unit = { text ->
        val filled = "$text "
        field = TextFieldValue(filled, TextRange(filled.length))
        vm.onQueryChange(filled)
        fieldFocus.requestFocus()
        keyboard?.show()
    }

    // Dikte suara (STT) ke kolom cari: hasil yang dikenali langsung dicari. Bahasa mengikuti pilihan di halaman Cari lagu.
    val dictation = rememberDictation { text, _ ->
        val heard = text.trim()
        field = TextFieldValue(heard, TextRange(heard.length))
        vm.onQueryChange(heard)
        focus.clearFocus()
        vm.submitSearch()
    }

    // Tombol kembali setelah keyboard tertutup: lepas fokus supaya "Terakhir diputar" muncul lagi.
    BackHandler(enabled = focused) { focus.clearFocus() }

    if (confirmClear) {
        ConfirmDeleteDialog(
            title = t("Hapus riwayat?"),
            message = t("Semua lagu di Terakhir diputar akan dihapus."),
            onConfirm = {
                confirmClear = false
                vm.clearHistory()
            },
            onDismiss = { confirmClear = false },
        )
    }

    pendingRemove?.let { song ->
        ConfirmDeleteDialog(
            title = t("Hapus riwayat ini?"),
            message = t("\"%s\" akan dihapus dari Terakhir diputar.", song.title),
            onConfirm = {
                pendingRemove = null
                vm.removeFromHistory(song)
            },
            onDismiss = { pendingRemove = null },
        )
    }

    Column(Modifier.fillMaxSize().padding(top = LocalTabTopInset.current)) {
        if (dictation.listening) {
            // Sedang mendengarkan: batal, gelombang suara + teks sementara, selesai.
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                VoiceRow(dictation, canSend = false)
            }
        } else {
        OlyunoSearchField(
                value = field,
                onValueChange = { new ->
                    val textChanged = new.text != field.text
                    field = new
                    if (textChanged) vm.onQueryChange(new.text)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                fieldModifier = Modifier
                    .focusRequester(fieldFocus)
                    .onFocusChanged { focused = it.isFocused },
                placeholder = {
                    SearchPlaceholder(
                        lead = t("Cari"),
                        words = listOf(t("lagu"), t("artis"), t("album"), t("playlist"), t("potongan lirik")),
                    )
                },
                leading = { SearchFieldIcon(Icons.Rounded.Search) },
                trailing = if (query.isNotEmpty()) {
                    { SearchFieldIconButton(Icons.Rounded.Close, t("Hapus")) { vm.onQueryChange("") } }
                } else if (dictation.available) {
                    { SearchFieldIconButton(Icons.Rounded.Mic, t("Cari lewat suara")) { focus.clearFocus(); dictation.start() } }
                } else null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    focus.clearFocus()
                    vm.submitSearch()
                }),
            )
        }

        val typing = focused && query.isNotBlank()
        // Sudah mulai mengetik: tampilkan saran pencarian (maks. 5). Gagal / offline: cocokkan dengan riwayat pencarian.
        if (typing) {
            val q = query.trim()
            val shown = remember(suggestions, searchHistory, q) {
                suggestions.ifEmpty {
                    searchHistory.filter { it.contains(q, ignoreCase = true) && !it.equals(q, ignoreCase = true) }
                }.take(SEARCH_SUGGESTION_COUNT)
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomInset.current)) {
                items(shown, key = { "suggest_$it" }) { text ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                focus.clearFocus()
                                vm.searchFromHistory(text)
                            }
                            .padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(16.dp))
                        Text(
                            text = text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        // Panah: isi kolom cari dengan saran ini tanpa langsung mencari (untuk diedit lagi).
                        IconButton(onClick = { fillQuery(text) }) {
                            Icon(Icons.Rounded.NorthWest, contentDescription = t("Pakai saran ini"))
                        }
                    }
                }
            }
        } else when (val s = state) {
            SearchState.Idle -> when {
                // Sedang mengetik / mengetuk kolom cari: hanya riwayat pencarian.
                focused -> if (searchHistory.isEmpty()) {
                    CenterMessage(t("Belum ada riwayat pencarian"))
                } else {
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomInset.current)) {
                        searchHistorySection(
                            entries = searchHistory,
                            onClick = { q ->
                                focus.clearFocus()
                                vm.searchFromHistory(q)
                            },
                            onRemove = vm::removeSearchHistory,
                            onFill = fillQuery,
                        )
                    }
                }

                else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomInset.current)) {
                    // Jelajahi genre: chip cepat yang membuka halaman genre (sama seperti di Beranda).
                    if (moods.isNotEmpty()) {
                        item(key = "genre_header") {
                            Text(
                                text = t("Jelajahi genre"),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
                            )
                        }
                        item(key = "genre_chips") {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                moods.forEach { g -> SearchGenreChip(g) { vm.openCollection(g) } }
                            }
                        }
                    }
                    if (searchHistory.isNotEmpty()) {
                        searchHistorySection(
                            entries = searchHistory.take(COLLAPSED_SEARCH_HISTORY),
                            onClick = vm::searchFromHistory,
                            onRemove = vm::removeSearchHistory,
                            onFill = fillQuery,
                        )
                    }
                    if (history.isNotEmpty()) {
                        item(key = "recent_header") {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = t("Terakhir diputar"),
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { confirmClear = true }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = t("Hapus riwayat"))
                                }
                            }
                        }
                        item(key = "recent_row") {
                            // Terbaru di kiri, makin ke kanan makin lama; digeser kalau tidak muat.
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(history, key = { _, song -> song.videoId }) { index, song ->
                                    RecentSongCard(
                                        song = song,
                                        isCurrent = song.videoId == currentId,
                                        onClick = { vm.playList(history, index) },
                                        onRequestDelete = { pendingRemove = song },
                                        vm = vm,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            SearchState.Loading -> SongListSkeleton()
            is SearchState.Error -> CenterMessage(s.message)
            is SearchState.Empty -> EmptySearchResult(s.query)
            is SearchState.Results -> {
                val r = s.results
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomInset.current)) {
                    // Teratas
                    if (r.top.isNotEmpty()) {
                        item(key = "h_top") { ResultHeader(t("Teratas")) }
                        items(r.top, key = { "top_${it.key}" }) { hit ->
                            when (hit) {
                                is SearchHit.Track -> SongRow(
                                    song = hit.song,
                                    isCurrent = hit.song.videoId == currentId,
                                    onClick = { vm.playSong(hit.song) },
                                    menu = { dismiss -> SongMenu(vm, hit.song, dismiss) },
                                )
                                is SearchHit.Entity -> EntityRow(hit.ref) { vm.openCollection(hit.ref) }
                            }
                        }
                    }
                    // Lainnya (lagu)
                    if (r.songs.isNotEmpty()) {
                        item(key = "h_songs") { ResultHeader(t("Lainnya")) }
                        items(r.songs, key = { "song_${it.videoId}" }) { song ->
                            SongRow(
                                song = song,
                                isCurrent = song.videoId == currentId,
                                onClick = { vm.playSong(song) },
                                menu = { dismiss -> SongMenu(vm, song, dismiss) },
                            )
                        }
                    }
                    // Artis
                    if (r.artists.isNotEmpty()) {
                        item(key = "h_artists") { ResultHeader(t("Artis")) }
                        items(r.artists, key = { "artist_${it.browseId}" }) { ref ->
                            EntityRow(ref) { vm.openCollection(ref) }
                        }
                    }
                    // Playlist
                    if (r.playlists.isNotEmpty()) {
                        item(key = "h_playlists") { ResultHeader(t("Playlist")) }
                        items(r.playlists, key = { "playlist_${it.browseId}" }) { ref ->
                            EntityRow(ref) { vm.openCollection(ref) }
                        }
                    }
                    // Album
                    if (r.albums.isNotEmpty()) {
                        item(key = "h_albums") { ResultHeader(t("Album")) }
                        items(r.albums, key = { "album_${it.browseId}" }) { ref ->
                            EntityRow(ref) { vm.openCollection(ref) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchGenreChip(genre: app.tunes.innertube.CollectionRef, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(t(genre.title), style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Hasil kosong: ikon cari dalam lingkaran, judul dengan kata yang dicari, dan satu baris penjelasan. */
@Composable
private fun EmptySearchResult(query: String) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(top = 120.dp, start = 28.dp, end = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(62.dp)
                .clip(CircleShape)
                .background(scheme.surfaceContainerHigh)
                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Search,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.size(14.dp))
        Text(
            text = buildAnnotatedString {
                append(t("Tidak ada hasil untuk "))
                withStyle(SpanStyle(color = scheme.onSurfaceVariant, fontWeight = FontWeight.Normal)) {
                    append("\"$query\"")
                }
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.size(6.dp))
        Text(
            text = t("Belum ketemu yang cocok."),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ResultHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

/** Header "Riwayat pencarian" + daftar kata kunci, dari atas (terbaru) ke bawah (terlama). */
private fun androidx.compose.foundation.lazy.LazyListScope.searchHistorySection(
    entries: List<String>,
    onClick: (String) -> Unit,
    onRemove: (String) -> Unit,
    onFill: (String) -> Unit,
) {
    item(key = "search_header") {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = t("Riwayat pencarian"),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f).padding(vertical = 12.dp),
            )
        }
    }
    items(entries, key = { "search_$it" }) { q ->
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { onClick(q) }
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Rounded.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(16.dp))
            Text(
                text = q,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { onRemove(q) }) {
                Icon(Icons.Rounded.Close, contentDescription = t("Hapus dari riwayat"))
            }
            // Panah: isi kolom cari dengan kata ini (tanpa mencari), kursor di paling akhir.
            IconButton(onClick = { onFill(q) }) {
                Icon(Icons.Rounded.NorthWest, contentDescription = t("Pakai riwayat ini"))
            }
        }
    }
}

/**
 * Kartu lagu untuk deretan horizontal "Terakhir diputar": sampul di atas, judul (2 baris) & artis di bawah.
 * Isi kartu diberi jarak 6dp dari tepi supaya teks tidak terpotong sudut membulat; tombol titik tiga
 * melayang di pojok sampul sehingga judul bisa memakai seluruh lebar kartu.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentSongCard(
    song: SongItem,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onRequestDelete: () -> Unit,
    vm: MainViewModel,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Column(
        Modifier
            .width(140.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(start = 8.dp, top = 6.dp, end = 8.dp, bottom = 10.dp),
    ) {
        Box {
            Artwork(
                song.thumbnail,
                Modifier.fillMaxWidth().aspectRatio(1f),
                RoundedCornerShape(14.dp),
            )
            Box(Modifier.align(Alignment.BottomEnd).padding(6.dp)) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable { menuOpen = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = t("Menu"),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
                if (menuOpen) {
            SongMenuSheet(song = song, onDismiss = { menuOpen = false }) { dismiss ->
                SongMenu(vm, song, dismiss)
            }
        }
            }
        }
        Spacer(Modifier.size(8.dp))
        Text(
            text = song.title,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
            color = songTitleColor(if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface),
            fontWeight = songTitleWeight(),
        )
        Text(
            text = song.artist,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun CenterMessage(text: String) {
    Box(Modifier.fillMaxSize().padding(top = LocalTopInset.current).padding(32.dp), contentAlignment = Alignment.Center) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
