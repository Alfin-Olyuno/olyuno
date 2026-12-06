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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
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
import app.tunes.DeviceSongsState
import app.tunes.innertube.CollectionKind
import app.tunes.innertube.CollectionRef
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn

/** Jumlah riwayat pencarian yang tampil saat kolom cari tidak sedang difokus. */
private const val COLLAPSED_SEARCH_HISTORY = 5

/** Lama animasi baris riwayat yang dihapus (memudar + menciut), dalam ms. Data baru dihapus sesudahnya. */
private const val SEARCH_HISTORY_REMOVE_MS = 200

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

    // Sumber cari: YouTube Music (bawaan) atau lagu di perangkat. Mode Perangkat mencari lokal, tanpa jaringan.
    var deviceMode by rememberSaveable { mutableStateOf(false) }
    var deviceQuery by remember { mutableStateOf("") }
    var filter by remember(state) { mutableStateOf(SearchFilter.All) }
    var historyAll by remember { mutableStateOf(false) }
    var confirmClearSearch by remember { mutableStateOf(false) }
    val deviceState by vm.deviceSongs.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasAudioPermission(context)) }
    var askedBefore by rememberSaveable { mutableStateOf(false) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        askedBefore = true
    }
    LaunchedEffect(deviceMode, granted) { if (deviceMode && granted) vm.loadDeviceSongs() }
    val activity = context.findActivity()
    val canAskAgain = !askedBefore ||
        (activity != null && androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(activity, AudioPermission))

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
        focus.clearFocus()
        if (deviceMode) deviceQuery = heard else {
            vm.onQueryChange(heard)
            vm.submitSearch()
        }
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

    if (confirmClearSearch) {
        ConfirmDeleteDialog(
            title = t("Hapus semua riwayat?"),
            message = t("Semua kata kunci di Riwayat pencarian akan dihapus."),
            confirmText = t("Hapus"),
            onConfirm = {
                confirmClearSearch = false
                vm.clearAllSearchHistory()
            },
            onDismiss = { confirmClearSearch = false },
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
                    if (textChanged) { if (deviceMode) deviceQuery = new.text else vm.onQueryChange(new.text) }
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
                        words = if (deviceMode) listOf(t("lagu di perangkat"), t("artis")) else listOf(t("lagu"), t("artis"), t("album"), t("playlist"), t("potongan lirik")),
                    )
                },
                leading = { SearchFieldIcon(Icons.Rounded.Search) },
                trailing = if ((if (deviceMode) deviceQuery else query).isNotEmpty()) {
                    {
                        SearchFieldIconButton(Icons.Rounded.Close, t("Hapus")) {
                            if (deviceMode) { deviceQuery = ""; field = TextFieldValue("") } else vm.onQueryChange("")
                        }
                    }
                } else if (dictation.available) {
                    { SearchFieldIconButton(Icons.Rounded.Mic, t("Cari lewat suara")) { focus.clearFocus(); dictation.start() } }
                } else null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    focus.clearFocus()
                    if (!deviceMode) vm.submitSearch()
                }),
            )
        }

        val setSource: (Boolean) -> Unit = { dev ->
            if (dev != deviceMode) {
                deviceMode = dev
                deviceQuery = ""
                field = TextFieldValue("")
                vm.onQueryChange("")
                filter = SearchFilter.All
            }
        }

        val typing = !deviceMode && focused && query.isNotBlank()
        val q0 = if (deviceMode) deviceQuery else query

        // Pilihan sumber (YouTube / Perangkat): hanya di tampilan awal, sebelum mengetik.
        if (q0.isBlank() && (deviceMode || (state is SearchState.Idle && !typing))) {
            SourceChips(deviceMode, setSource)
        }
        // Chip filter hasil: Semua / Lagu / Artis / Album / Playlist (Perangkat: tanpa Album dan Playlist).
        if (deviceMode) {
            if (granted && q0.isNotBlank() && deviceState is DeviceSongsState.Loaded) {
                SearchFilterChips(listOf(SearchFilter.All, SearchFilter.Songs, SearchFilter.Artists), filter) { filter = it }
            }
        } else if (!typing && state is SearchState.Results) {
            SearchFilterChips(SearchFilter.entries, filter) { filter = it }
        }

        if (deviceMode) {
            DeviceBody(
                vm = vm,
                state = deviceState,
                granted = granted,
                canAskAgain = canAskAgain,
                query = deviceQuery,
                filter = filter,
                currentId = currentId,
                onFilter = { filter = it },
                onAllow = {
                    if (canAskAgain) permLauncher.launch(AudioPermission)
                    else context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                },
                onPickArtist = { name ->
                    deviceQuery = name
                    field = TextFieldValue(name, TextRange(name.length))
                    filter = SearchFilter.Songs
                },
            )
        } else if (typing) {
            // Saran saat mengetik: lagu yang pernah diputar (dengan sampul), saran YouTube Music, lalu riwayat yang cocok.
            val q = query.trim()
            val recent = remember(history, q) { history.filter { it.title.contains(q, ignoreCase = true) }.take(3) }
            val ytSuggest = remember(suggestions, q) { suggestions.take(SEARCH_SUGGESTION_COUNT) }
            val fromHistory = remember(searchHistory, ytSuggest, q) {
                searchHistory.filter { h ->
                    h.contains(q, ignoreCase = true) && ytSuggest.none { it.equals(h, ignoreCase = true) }
                }.take(2)
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomInset.current)) {
                items(recent, key = { "recent_${it.videoId}" }) { song ->
                    SuggestionRow(
                        leading = { Artwork(song.thumbnail, Modifier.size(44.dp), RoundedCornerShape(10.dp)) },
                        text = highlight(song.title, q),
                        subtitle = t("Lagu") + " • " + song.artist,
                        onClick = { focus.clearFocus(); vm.playSong(song) },
                        onFill = { fillQuery(song.title) },
                    )
                }
                items(ytSuggest, key = { "suggest_$it" }) { text ->
                    SuggestionRow(
                        leading = { SuggestIcon(Icons.Rounded.Search) },
                        text = highlight(text, q),
                        onClick = { focus.clearFocus(); vm.searchFromHistory(text) },
                        onFill = { fillQuery(text) },
                    )
                }
                items(fromHistory, key = { "suggest_hist_$it" }) { text ->
                    SuggestionRow(
                        leading = { SuggestIcon(Icons.Rounded.History) },
                        text = highlight(text, q),
                        onClick = { focus.clearFocus(); vm.searchFromHistory(text) },
                        onFill = { fillQuery(text) },
                    )
                }
                if (recent.isEmpty() && ytSuggest.isEmpty() && fromHistory.isEmpty()) {
                    item(key = "suggest_literal") {
                        SuggestionRow(
                            leading = { SuggestIcon(Icons.Rounded.Search) },
                            text = AnnotatedString(t("Cari \u201c%s\u201d", q)),
                            onClick = { focus.clearFocus(); vm.searchFromHistory(q) },
                            onFill = null,
                        )
                    }
                }
            }
        } else when (val s = state) {
            SearchState.Idle -> when {
                // Mengetuk kolom cari (belum mengetik): hanya riwayat pencarian.
                focused -> if (searchHistory.isEmpty()) {
                    CenterMessage(t("Belum ada riwayat pencarian"))
                } else {
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomInset.current)) {
                        searchHistorySection(
                            entries = searchHistory,
                            expanded = historyAll,
                            onToggleExpanded = { historyAll = !historyAll },
                            onAskClear = { confirmClearSearch = true },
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
                                style = glassSectionStyle(),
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
                            entries = searchHistory,
                            expanded = historyAll,
                            onToggleExpanded = { historyAll = !historyAll },
                            onAskClear = { confirmClearSearch = true },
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
                                    style = glassSectionStyle(),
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
            SearchState.Loading -> SearchResultsSkeleton()
            is SearchState.Error -> CenterMessage(s.message)
            is SearchState.Empty -> EmptySearchResult(s.query)
            is SearchState.Results -> ResultsBody(vm, s, filter, currentId) { filter = it }
        }
    }
}

enum class SearchFilter(val label: String) {
    All("Semua"), Songs("Lagu"), Artists("Artis"), Albums("Album"), Playlists("Playlist"),
}

private fun fmtDur(sec: Int): String = "%d:%02d".format(sec / 60, sec % 60)

private fun highlight(text: String, q: String): AnnotatedString {
    val i = if (q.isBlank()) -1 else text.indexOf(q, ignoreCase = true)
    if (i < 0) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text.substring(0, i))
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(text.substring(i, i + q.length)) }
        append(text.substring(i + q.length))
    }
}

@Composable
private fun SearchChip(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier
            .softClickable(pressedScale = 0.94f, shape = shape, onClick = onClick)
            .glassChip(shape, selected)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Dua chip lebar sama di bawah kolom cari: YouTube / Perangkat. */
@Composable
private fun SourceChips(deviceMode: Boolean, onSelect: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(false to ("YouTube" to Icons.Rounded.SmartDisplay), true to (t("Perangkat") to Icons.Rounded.PhoneAndroid)).forEach { (dev, pair) ->
            val on = dev == deviceMode
            SearchChip(on, { onSelect(dev) }, Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(pair.second, null, tint = if (on) scheme.onPrimary else scheme.onSurface, modifier = Modifier.size(18.dp))
                    Text(pair.first, style = MaterialTheme.typography.labelLarge, color = if (on) scheme.onPrimary else scheme.onSurface, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SearchFilterChips(filters: List<SearchFilter>, selected: SearchFilter, onSelect: (SearchFilter) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        filters.forEach { f ->
            val on = f == selected
            SearchChip(on, { onSelect(f) }) {
                Text(t(f.label), style = MaterialTheme.typography.labelLarge, color = if (on) scheme.onPrimary else scheme.onSurface, maxLines = 1)
            }
        }
    }
}

@Composable
private fun SuggestIcon(icon: ImageVector) {
    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Satu baris saran: ikon / sampul, teks (bagian yang diketik tebal), dan panah isi-kolom. */
@Composable
private fun SuggestionRow(
    leading: @Composable () -> Unit,
    text: AnnotatedString,
    onClick: () -> Unit,
    onFill: (() -> Unit)?,
    subtitle: String? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .softClickable(pressedScale = 0.985f, onClick = onClick)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (onFill != null) {
            SmoothIconButton(onClick = onFill) { Icon(Icons.Rounded.NorthWest, contentDescription = t("Pakai saran ini")) }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.sectionHeader(key: String, title: String, onSeeAll: (() -> Unit)?) {
    item(key = key) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = glassSectionStyle(), modifier = Modifier.weight(1f))
            if (onSeeAll != null) {
                Text(
                    t("Lihat semua"),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = glassLinkColor(),
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onSeeAll).padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/** Kartu \"Hasil teratas\": sampul besar, nama, info, dan tombol putar/jeda untuk lagu dan tombol Ikuti untuk artis. */
@Composable
private fun TopResultCard(hit: SearchHit, vm: MainViewModel) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val (name, meta, thumb, round) = when (hit) {
        is SearchHit.Track -> TopInfo(hit.song.title, t("Lagu") + " • " + hit.song.artist + " • " + fmtDur(hit.song.durationSec), hit.song.thumbnail, false)
        is SearchHit.Entity -> TopInfo(
            hit.ref.title,
            when (hit.ref.kind) {
                CollectionKind.ARTIST -> t("Artis")
                CollectionKind.ALBUM -> t("Album") + (hit.ref.subtitle?.let { " • $it" } ?: "")
                else -> t("Playlist") + (hit.ref.subtitle?.let { " • $it" } ?: "")
            },
            hit.ref.thumbnail,
            hit.ref.kind == CollectionKind.ARTIST,
        )
    }
    val open = { when (hit) { is SearchHit.Track -> vm.playSong(hit.song); is SearchHit.Entity -> vm.openCollection(hit.ref) } }
    // Tombol bulat ikut keadaan pemutar: lagu hasil teratas sedang diputar -> Jeda, dijeda -> Putar (lanjut).
    val trackId = (hit as? SearchHit.Track)?.song?.videoId
    val isThisTrack by remember(trackId) { vm.player.map { trackId != null && it.current?.videoId == trackId }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = false)
    val isPlayingNow by remember { vm.player.map { it.isPlaying }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = false)
    val showPause = isThisTrack && isPlayingNow
    val onRound = { if (isThisTrack) vm.togglePlay() else open() }
    val isArtist = (hit as? SearchHit.Entity)?.ref?.kind == CollectionKind.ARTIST
    val followed by vm.followedArtists.collectAsStateWithLifecycle()
    val following = isArtist && (hit as SearchHit.Entity).ref.let { r ->
        followed.any { it.title.trim().equals(r.title.trim(), true) || (it.browseId != null && it.browseId == r.browseId) }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .glassCard(shape, plainBorder = true)
            .softClickable(pressedScale = 0.985f, shape = shape, onClick = { open() })
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Artwork(thumb, Modifier.size(72.dp), if (round) CircleShape else RoundedCornerShape(14.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.size(2.dp))
            Text(meta, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        // Artis: tombol Ikuti / Mengikuti di kanan, tampilan sama di kedua keadaan (hanya teks yang berganti).
        if (isArtist) {
            val followSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            androidx.compose.material3.Button(
                onClick = { vm.toggleFollow((hit as SearchHit.Entity).ref) },
                shape = CircleShape,
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = scheme.onBackground),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, scheme.onBackground.copy(alpha = 0.28f)),
                contentPadding = PaddingValues(horizontal = 16.dp),
                interactionSource = followSource,
                modifier = Modifier.pressScale(followSource, 0.96f).smoothContentSize().height(36.dp),
            ) {
                Text(
                    if (following) t("Mengikuti") else t("Ikuti"),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
        // Lagu: Putar/Jeda sungguhan. Album dan playlist: seluruh kartu bisa diketuk, tanpa tombol tambahan.
        if (hit is SearchHit.Track) {
            Box(
                Modifier.size(44.dp).glassChip(CircleShape, selected = true).clickable { onRound() },
                contentAlignment = Alignment.Center,
            ) {
                PlayPauseIcon(showPause, tint = scheme.onPrimary, modifier = Modifier.size(24.dp))
            }
        }
    }
}

private data class TopInfo(val name: String, val meta: String, val thumb: String?, val round: Boolean)

/** Catatan koreksi salah ketik + ketuk \"Ya, cari itu\" untuk mencari persis yang diketik. */
@Composable
private fun DidYouMeanNote(fixed: String, original: String, onLiteral: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .glassCard(shape, plainBorder = true)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(
            buildAnnotatedString {
                append(t("Menampilkan hasil untuk "))
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("\u201c$fixed\u201d") }
                append(".")
            },
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            buildAnnotatedString {
                append(t("Cari \u201c%s\u201d saja? ", original))
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline)) { append(t("Ya, cari itu")) }
            },
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.clickable(onClick = onLiteral),
        )
    }
}

@Composable
private fun ResultsBody(vm: MainViewModel, s: SearchState.Results, filter: SearchFilter, currentId: String?, onFilter: (SearchFilter) -> Unit) {
    val r = s.results
    val more by vm.moreSongs.collectAsStateWithLifecycle()
    val moreDone by vm.moreDone.collectAsStateWithLifecycle()
    val topHit = r.top.firstOrNull()
    val topEntities = r.top.filterIsInstance<SearchHit.Entity>().map { it.ref }
    val songsAll = remember(r) { (r.top.filterIsInstance<SearchHit.Track>().map { it.song } + r.songs).distinctBy { it.videoId } }
    val artists = remember(r) { (topEntities.filter { it.kind == CollectionKind.ARTIST } + r.artists).distinctBy { it.key } }
    val albums = remember(r) { (topEntities.filter { it.kind == CollectionKind.ALBUM } + r.albums).distinctBy { it.key } }
    val playlists = remember(r) { (topEntities.filter { it.kind == CollectionKind.PLAYLIST } + r.playlists).distinctBy { it.key } }
    val total = songsAll.size + artists.size + albums.size + playlists.size
    val topSongId = (topHit as? SearchHit.Track)?.song?.videoId
    val topEntKey = (topHit as? SearchHit.Entity)?.ref?.key

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomInset.current)) {
        item(key = "fixed_note") {
            if (s.fixed != null && s.original != null) DidYouMeanNote(s.fixed, s.original) { vm.searchLiteral(s.original) }
        }
        item(key = "meta") {
            Text(
                text = if (s.fromCache) t("%d hasil • dari cache", total) else t("%d hasil", total),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.staggerIn(0, 70L).padding(start = 16.dp, end = 16.dp, top = 2.dp),
            )
        }
        if (filter == SearchFilter.All) {
            if (topHit != null) {
                sectionHeader("h_top", t("Hasil teratas"), null)
                item(key = "top_card") { TopResultCard(topHit, vm) }
            }
            val restSongs = songsAll.filter { it.videoId != topSongId }
            val restArtists = artists.filter { it.key != topEntKey }
            val restAlbums = albums.filter { it.key != topEntKey }
            val restPlaylists = playlists.filter { it.key != topEntKey }
            if (restSongs.isNotEmpty()) {
                sectionHeader("h_songs", t("Lagu"), if (restSongs.size > 4) ({ onFilter(SearchFilter.Songs) }) else null)
                itemsIndexed(restSongs.take(4), key = { _, it -> "song_${it.videoId}" }) { index, song ->
                    SongRow(song = song, isCurrent = song.videoId == currentId, onClick = { vm.playSong(song) }, menu = { dismiss -> SongMenu(vm, song, dismiss) }, enterIndex = index, enterStepMs = 70L)
                }
            }
            entitySection("artist", t("Artis"), restArtists, vm) { onFilter(SearchFilter.Artists) }
            entitySection("album", t("Album"), restAlbums, vm) { onFilter(SearchFilter.Albums) }
            entitySection("playlist", t("Playlist"), restPlaylists, vm) { onFilter(SearchFilter.Playlists) }
        } else when (filter) {
            SearchFilter.Songs -> {
                if (songsAll.isEmpty()) item(key = "none") { NoneOfType(t("lagu")) }
                val list = songsAll + more
                itemsIndexed(list, key = { _, it -> "song_${it.videoId}" }) { index, song ->
                    SongRow(song = song, isCurrent = song.videoId == currentId, onClick = { vm.playSong(song) }, menu = { dismiss -> SongMenu(vm, song, dismiss) }, enterIndex = index, enterStepMs = 70L)
                }
                item(key = "more_footer") {
                    if (moreDone) {
                        Text(t("Sudah semua"), Modifier.fillMaxWidth().padding(20.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        // Footer ini tampil = sudah sampai bawah: muat halaman berikutnya.
                        LaunchedEffect(more.size) { vm.loadMoreSongs() }
                        Text(t("Memuat lagi…"), Modifier.fillMaxWidth().padding(20.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            SearchFilter.Artists -> entityList(artists, vm, t("artis"))
            SearchFilter.Albums -> entityList(albums, vm, t("album"))
            else -> entityList(playlists, vm, t("playlist"))
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.entitySection(
    key: String, title: String, list: List<CollectionRef>, vm: MainViewModel, onSeeAll: () -> Unit,
) {
    if (list.isEmpty()) return
    sectionHeader("h_$key", title, if (list.size > 3) onSeeAll else null)
    itemsIndexed(list.take(3), key = { _, it -> "${key}_${it.key}" }) { index, ref ->
        EntityRow(ref, enterIndex = index, enterStepMs = 70L) { vm.openCollection(ref) }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.entityList(list: List<CollectionRef>, vm: MainViewModel, word: String) {
    if (list.isEmpty()) item(key = "none") { NoneOfType(word) }
    itemsIndexed(list, key = { _, it -> "ent_${it.key}" }) { index, ref ->
        EntityRow(ref, enterIndex = index, enterStepMs = 70L) { vm.openCollection(ref) }
    }
}

@Composable
private fun NoneOfType(word: String) {
    Column(Modifier.fillMaxWidth().padding(top = 80.dp, start = 28.dp, end = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(t("Tidak ada %s", word), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.size(6.dp))
        Text(t("Coba filter lain di atas."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Isi tab Cari saat sumbernya Perangkat: izin, daftar lagu, dan pencarian lokal (lagu + artis). */
@Composable
private fun DeviceBody(
    vm: MainViewModel,
    state: DeviceSongsState,
    granted: Boolean,
    canAskAgain: Boolean,
    query: String,
    filter: SearchFilter,
    currentId: String?,
    onFilter: (SearchFilter) -> Unit,
    onAllow: () -> Unit,
    onPickArtist: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    if (!granted) {
        Column(Modifier.fillMaxWidth().padding(top = 90.dp, start = 28.dp, end = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(62.dp).clip(CircleShape).background(scheme.surfaceContainerHigh).border(1.dp, scheme.outlineVariant.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.PhoneAndroid, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(28.dp)) }
            Spacer(Modifier.size(14.dp))
            Text(t("Izinkan akses lagu di perangkat"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Spacer(Modifier.size(6.dp))
            Text(t("Olyuno perlu izin untuk membaca lagu yang tersimpan di HP."), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.size(18.dp))
            val shape = RoundedCornerShape(999.dp)
            Box(
                Modifier.softClickable(pressedScale = 0.95f, shape = shape, onClick = onAllow).clip(shape).background(scheme.primary).padding(horizontal = 28.dp, vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) { Text(if (canAskAgain) t("Izinkan") else t("Buka pengaturan"), color = scheme.onPrimary, style = MaterialTheme.typography.labelLarge) }
        }
        return
    }
    when (state) {
        DeviceSongsState.Loading -> SongListSkeleton()
        DeviceSongsState.Error -> CenterMessage(t("Gagal memuat lagu perangkat"))
        is DeviceSongsState.Loaded -> {
            val songs = state.songs
            val words = remember(query) { query.lowercase().split(' ').filter { it.isNotBlank() } }
            val matched = remember(songs, words) {
                if (words.isEmpty()) songs else songs.filter { sg -> val h = (sg.title + " " + sg.artist).lowercase(); words.all { h.contains(it) } }
            }
            if (words.isNotEmpty() && matched.isEmpty()) {
                EmptySearchResult(query.trim(), t("Belum ketemu yang cocok di perangkat."))
                return
            }
            val artists = remember(matched) {
                matched.filter { it.artist.isNotBlank() && it.artist.lowercase() !in setOf("<unknown>", "unknown", "tidak diketahui") }
                    .distinctBy { it.artist }
                    .map { CollectionRef(kind = CollectionKind.ARTIST, title = it.artist, thumbnail = it.thumbnail) }
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomInset.current)) {
                if (words.isEmpty()) {
                    item(key = "dev_head") {
                        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(t("Lagu perangkat"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text(t("%d lagu", songs.size), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                        }
                    }
                    itemsIndexed(songs, key = { _, it -> "dev_${it.videoId}" }) { index, song ->
                        SongRow(song = song, isCurrent = song.videoId == currentId, onClick = { vm.playList(songs, index) }, menu = { dismiss -> SongMenu(vm, song, dismiss) }, enterIndex = index)
                    }
                } else {
                    item(key = "dev_meta") {
                        Text(t("%d lagu cocok di perangkat", matched.size), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp))
                    }
                    val showSongs = filter != SearchFilter.Artists
                    val showArtists = filter != SearchFilter.Songs
                    if (showSongs) {
                        sectionHeader("dev_h_songs", t("Lagu"), if (filter == SearchFilter.All && matched.size > 4) ({ onFilter(SearchFilter.Songs) }) else null)
                        val shown = if (filter == SearchFilter.All) matched.take(4) else matched
                        itemsIndexed(shown, key = { _, it -> "dev_${it.videoId}" }) { index, song ->
                            SongRow(song = song, isCurrent = song.videoId == currentId, onClick = { vm.playList(matched, matched.indexOf(song)) }, menu = { dismiss -> SongMenu(vm, song, dismiss) }, enterIndex = index)
                        }
                    }
                    if (showArtists && artists.isNotEmpty()) {
                        sectionHeader("dev_h_artists", t("Artis"), if (filter == SearchFilter.All && artists.size > 3) ({ onFilter(SearchFilter.Artists) }) else null)
                        val shown = if (filter == SearchFilter.All) artists.take(3) else artists
                        itemsIndexed(shown, key = { _, it -> "dev_a_${it.title}" }) { index, ref ->
                            EntityRow(ref, enterIndex = index) { onPickArtist(ref.title) }
                        }
                    } else if (filter == SearchFilter.Artists) {
                        item(key = "dev_none") { NoneOfType(t("artis")) }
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
            .softClickable(pressedScale = 0.94f, shape = RoundedCornerShape(999.dp), onClick = onClick)
            .glassChip(RoundedCornerShape(999.dp), selected = false)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(t(genre.title), style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Hasil kosong: ikon cari dalam lingkaran, judul dengan kata yang dicari, dan satu baris penjelasan. */
@Composable
private fun EmptySearchResult(query: String, message: String = t("Belum ketemu yang cocok.")) {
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
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Header "Riwayat pencarian" (+ Hapus semua, konfirmasi lewat dialog Olyuno) dan daftar kata kunci,
 * terbaru di atas. Awalnya 5 teratas; "Lihat semua" membuka sisanya.
 */
private fun androidx.compose.foundation.lazy.LazyListScope.searchHistorySection(
    entries: List<String>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onAskClear: () -> Unit,
    onClick: (String) -> Unit,
    onRemove: (String) -> Unit,
    onFill: (String) -> Unit,
) {
    item(key = "search_header") {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = t("Riwayat pencarian"),
                style = glassSectionStyle(),
                modifier = Modifier.weight(1f).padding(vertical = 12.dp),
            )
            Text(
                t("Hapus semua"),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = glassLinkColor(),
                modifier = Modifier.softClickable(pressedScale = 0.94f, shape = RoundedCornerShape(8.dp), onClick = onAskClear).clip(RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
    }
    val shown = if (expanded) entries else entries.take(COLLAPSED_SEARCH_HISTORY)
    items(shown, key = { "search_$it" }) { q ->
        SearchHistoryRow(q, smoothItem(), onClick, onRemove, onFill)
    }
    if (entries.size > COLLAPSED_SEARCH_HISTORY) {
        item(key = "search_toggle") {
            Text(
                text = if (expanded) t("Tampilkan lebih sedikit") else t("Lihat semua (%d)", entries.size),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().softClickable(onClick = onToggleExpanded).padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }
    }
}

/**
 * Satu baris Riwayat pencarian. Saat dihapus, baris memudar dan menciut dulu ([SEARCH_HISTORY_REMOVE_MS]) baru datanya
 * dihapus, supaya baris di bawahnya naik bersama dan teksnya tidak saling menimpa. Animasi smooth mati: langsung dihapus.
 */
@Composable
private fun SearchHistoryRow(
    q: String,
    modifier: Modifier,
    onClick: (String) -> Unit,
    onRemove: (String) -> Unit,
    onFill: (String) -> Unit,
) {
    val smooth = LocalSmoothAnim.current
    var removing by remember { mutableStateOf(false) }
    LaunchedEffect(removing) {
        if (removing) {
            delay(SEARCH_HISTORY_REMOVE_MS + 20L)
            onRemove(q)
        }
    }
    AnimatedVisibility(
        visible = !removing,
        modifier = modifier,
        exit = shrinkVertically(tween(SEARCH_HISTORY_REMOVE_MS)) + fadeOut(tween(130)),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .softClickable(pressedScale = 0.985f) { if (!removing) onClick(q) }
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
            SmoothIconButton(onClick = {
                if (!removing) {
                    if (smooth) removing = true else onRemove(q)
                }
            }) {
                Icon(Icons.Rounded.Close, contentDescription = t("Hapus dari riwayat"))
            }
            // Panah: isi kolom cari dengan kata ini (tanpa mencari), kursor di paling akhir.
            SmoothIconButton(onClick = { if (!removing) onFill(q) }) {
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
