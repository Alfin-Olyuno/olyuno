package app.tunes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tunes.CollectionState
import app.tunes.MainViewModel
import app.tunes.innertube.CollectionInfo
import app.tunes.innertube.isLocal
import app.tunes.innertube.CollectionKind
import app.tunes.innertube.CollectionRef
import app.tunes.innertube.SongItem
import app.tunes.player.PlayerState
import app.tunes.i18n.t

/**
 * Halaman penuh untuk satu koleksi (genre, artis, album, playlist). Bagian atas berupa "hero":
 * gambar besar yang memudar ke latar, lalu nama, pemilik, jumlah lagu • durasi, deskripsi, dan tombol
 * Putar. Panah kembali dan pencarian melayang di atas gambar. Mini player tetap tampil di bawah.
 */
@Composable
fun CollectionScreen(
    vm: MainViewModel,
    ref: CollectionRef,
    state: CollectionState,
    player: PlayerState,
    currentId: String?,
    onOpenPlayer: () -> Unit,
) {
    PageBackHandler(onBack = vm::closeCollection)
    var searching by remember(ref.key) { mutableStateOf(false) }
    var query by remember(ref.key) { mutableStateOf("") }
    // Didaftarkan setelah yang di atas, jadi saat mencari "kembali" menutup pencarian dulu.
    PageBackHandler(enabled = searching) {
        searching = false
        query = ""
    }
    // Mode pilih manual untuk unduhan (selain lagu solo).
    var selecting by remember(ref.key) { mutableStateOf(false) }
    var selected by remember(ref.key) { mutableStateOf(emptySet<String>()) }
    PageBackHandler(enabled = selecting) {
        selecting = false
        selected = emptySet()
    }
    val bars = rememberBarsCollapse(countUnconsumed = true)
    // Playlist / album yang sudah diunduh sebagai paket: menu berubah jadi "Hapus unduhan".
    val packs by vm.downloadedCollections.collectAsStateWithLifecycle()
    val followed by vm.followedArtists.collectAsStateWithLifecycle()
    LaunchedEffect(ref.key) { if (ref.kind == app.tunes.innertube.CollectionKind.ARTIST) vm.refreshFollowed() }
    val packDownloaded = packs.any { it.ref.key == ref.key }

    // Surface menahan sentuhan supaya tidak tembus ke layar di belakangnya.
    PageSurface {
        // topBar kosong: gambar hero naik sampai ke bawah status bar.
        MiniPlayerScaffold(
            topBar = null,
            bars = bars,
            vm = vm,
            player = player,
            onOpenPlayer = onOpenPlayer,
            // Foto hero naik sampai tepi atas layar; tombol melayang dan judul tanpa foto sudah memakai statusBarsPadding sendiri.
            topEdgeToEdge = true,
        ) {
            Box(Modifier.fillMaxSize()) {
                when (state) {
                    CollectionState.Loading -> Column(Modifier.fillMaxSize()) {
                        CollectionHeader(ref = ref, info = null, songs = null, onPlay = {}, onShuffle = {}, onAddAll = {}, onDownload = {}, downloaded = false, onRemoveDownload = {})
                        SongListSkeleton(modifier = Modifier.weight(1f))
                    }

                    is CollectionState.Error -> if (state.empty) {
                        EmptyState(EmptyKind.NoSongs, title = state.message)
                    } else {
                        EmptyState(
                            EmptyKind.Error,
                            title = t("Gagal memuat Koleksi"),
                            hint = state.message,
                            onAction = vm::retryCollection,
                        )
                    }

                    is CollectionState.Loaded -> {
                        val songs = state.songs
                        val playMode = rememberPlayButtonMode(player, songs)
                        val shown = remember(songs, query) {
                            val q = query.trim()
                            if (q.isEmpty()) songs
                            else songs.filter { it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true) }
                        }
                        LazyColumn(
                            Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = LocalBottomInset.current),
                        ) {
                            item(key = "header") {
                                CollectionHeader(
                                    ref = ref,
                                    info = state.info,
                                    songs = songs,
                                    onPlay = { vm.playList(songs, 0) },
                                    playMode = playMode,
                                    onTogglePlay = vm::togglePlay,
                                    onShuffle = { vm.playList(songs.shuffled(), 0) },
                                    onAddAll = { vm.addAllToQueue(songs) },
                                    onDownload = {
                                        if (songs.count { !it.isLocal } > 1) {
                                            searching = false
                                            query = ""
                                            selected = emptySet()
                                            selecting = true
                                        } else vm.downloadCollection(ref, state.info, songs)
                                    },
                                    downloaded = packDownloaded,
                                    onRemoveDownload = { vm.removeCollectionDownload(ref.key) },
                                    following = followed.any { it.title.trim().equals(ref.title.trim(), true) || (it.browseId != null && it.browseId == ref.browseId) },
                                    onToggleFollow = { vm.toggleFollow(ref) },
                                )
                            }
                            itemsIndexed(shown, key = { _, s -> s.videoId }) { index, song ->
                                SongRow(
                                    modifier = smoothItem(),
                                    song = song,
                                    enterIndex = index,
                                    isCurrent = song.videoId == currentId,
                                    onClick = {
                                        if (!selecting) vm.playList(shown, index)
                                        else if (!song.isLocal) {
                                            selected = if (song.videoId in selected) selected - song.videoId else selected + song.videoId
                                        }
                                    },
                                    menu = if (selecting) null else ({ dismiss -> SongMenu(vm, song, dismiss) }),
                                    selected = if (selecting && !song.isLocal) song.videoId in selected else null,
                                )
                            }
                        }
                    }
                }

                // Tombol melayang di atas gambar (tetap di tempat saat daftar di-scroll).
                val focus = remember { FocusRequester() }
                LaunchedEffect(searching) { if (searching) focus.requestFocus() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (selecting) {
                        val loaded = state as? CollectionState.Loaded
                        val pickable = loaded?.songs.orEmpty().filter { !it.isLocal }
                        val allSelected = pickable.isNotEmpty() && pickable.all { it.videoId in selected }
                        HeroIconButton(IosIcons.Close, t("Batal")) { selecting = false; selected = emptySet() }
                        Text(
                            t("%d dipilih", selected.size),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        // Pilih semua: ikon saja, tanpa teks. Menyala saat semua terpilih.
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .softClickable(pressedScale = 0.97f, shape = CircleShape) {
                                    selected = if (allSelected) emptySet() else pickable.map { it.videoId }.toSet()
                                }
                                .clip(CircleShape)
                                .background(
                                    if (allSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                SelectAllLinesIcon,
                                contentDescription = t("Pilih semua"),
                                tint = if (allSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (selected.isNotEmpty() && loaded != null) {
                            HeroIconButton(Icons.Rounded.Download, t("Unduh")) {
                                val picked = loaded.songs.filter { it.videoId in selected }
                                val whole = picked.size == pickable.size &&
                                    (ref.kind == CollectionKind.PLAYLIST || ref.kind == CollectionKind.ALBUM)
                                if (whole) vm.downloadCollection(ref, loaded.info, loaded.songs) else vm.downloadAll(picked)
                                selecting = false
                                selected = emptySet()
                            }
                        }
                    } else if (searching) {
                        OlyunoSearchField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.weight(1f),
                            fieldModifier = Modifier.focusRequester(focus),
                            placeholder = {
                                SearchPlaceholder(
                                    lead = t("Cari"),
                                    words = songSearchWords((state as? CollectionState.Loaded)?.songs?.size ?: 0),
                                )
                            },
                            onCancel = {
                                searching = false
                                query = ""
                            },
                            trailing = if (query.isNotEmpty()) {
                                { SearchFieldIconButton(IosIcons.Close, t("Hapus")) { query = "" } }
                            } else null,
                        )
                    } else {
                        HeroIconButton(IosIcons.ChevronLeft, t("Kembali"), plate = false, onClick = vm::closeCollection)
                        Spacer(Modifier.weight(1f))
                        if (state is CollectionState.Loaded) {
                            HeroIconButton(IosIcons.Search, t("Cari"), plate = false) { searching = true }
                        }
                    }
                }
            }
        }
    }
}

/** Tombol bulat semi-transparan supaya ikon tetap terbaca di atas gambar apa pun. */
@Composable
private fun HeroIconButton(icon: ImageVector, description: String, plate: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .softClickable(pressedScale = 0.97f, shape = CircleShape, onClick = onClick)
            .clip(CircleShape)
            .then(if (plate) Modifier.background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description)
    }
}

/**
 * Gambar hero tanpa shimmer dan tanpa memuat ulang: gambar kecil dari [ref] (yang sudah tampil di daftar)
 * tetap terlihat di bawah, jadi saat versi besar dari [url] datang tidak ada kotak kosong atau kedipan.
 */
@Composable
private fun HeroArtwork(url: String, earlyUrl: String?, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val main = remember(url) { coil.request.ImageRequest.Builder(context).data(url).crossfade(false).build() }
    val early = remember(earlyUrl) { earlyUrl?.let { coil.request.ImageRequest.Builder(context).data(it).crossfade(false).build() } }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (early != null && earlyUrl != url) {
            coil.compose.AsyncImage(early, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        }
        coil.compose.AsyncImage(main, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
    }
}

/**
 * Kepala halaman: gambar besar (memudar ke latar di bagian bawah), lalu teks dan tombol yang
 * ditarik naik sedikit supaya judul menimpa bagian bawah gambar. [info] / [songs] null = masih memuat.
 */
@Composable
private fun CollectionHeader(
    ref: CollectionRef,
    info: CollectionInfo?,
    songs: List<SongItem>?,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onAddAll: () -> Unit,
    onDownload: () -> Unit,
    downloaded: Boolean,
    onRemoveDownload: () -> Unit,
    playMode: PlayButtonMode = PlayButtonMode.Play,
    onTogglePlay: () -> Unit = {},
    following: Boolean = false,
    onToggleFollow: (() -> Unit)? = null,
) {
    val bg = MaterialTheme.colorScheme.background
    val thumb = info?.thumbnail ?: ref.thumbnail
    // Genre / suasana / hasil kata kunci tidak punya gambar sendiri: tanpa hero (blok warna kosong yang besar),
    // judul langsung di bawah tombol Kembali / Cari. Hero tetap untuk Artis, Album, Playlist, dan Mix.
    val compact = ref.kind == app.tunes.innertube.CollectionKind.GENRE ||
        ref.kind == app.tunes.innertube.CollectionKind.MOOD ||
        ref.kind == app.tunes.innertube.CollectionKind.QUERY
    Column(Modifier.fillMaxWidth()) {
        if (compact) {
            // Ruang untuk tombol Kembali / Cari yang melayang di atas (44dp + jarak atas dan bawah 8dp) + sedikit napas.
            Spacer(Modifier.fillMaxWidth().statusBarsPadding().height(68.dp))
        } else Box(Modifier.fillMaxWidth().aspectRatio(if (thumb != null) 1f else 1.7f)) {
            if (thumb != null) {
                HeroArtwork(thumb, ref.thumbnail, Modifier.fillMaxSize())
            } else {
                // Genre / kata kunci tidak punya gambar: pakai warna aksen dari YouTube Music kalau ada.
                val tint = ref.accent?.let { Color(it.toInt()).copy(alpha = 1f) } ?: MaterialTheme.colorScheme.primaryContainer
                Box(Modifier.fillMaxSize().background(tint))
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to bg)),
            )
        }

        Column(
            modifier = (
                if (compact) {
                    Modifier
                } else {
                    Modifier.layout { measurable, constraints ->
                        // Tarik ke atas 64dp: tinggi berkurang, posisi naik, sehingga menimpa gambar.
                        val placeable = measurable.measure(constraints)
                        val pull = 64.dp.roundToPx()
                        layout(placeable.width, (placeable.height - pull).coerceAtLeast(0)) {
                            placeable.placeRelative(0, -pull)
                        }
                    }
                }
                )
                .padding(horizontal = 20.dp),
        ) {
            Text(
                text = ref.title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 36.sp,
                    lineHeight = 40.sp,
                ),
            )

            // Nama yang sama dengan judul (mis. halaman artis) tidak diulang.
            info?.owner?.takeIf { !it.trim().equals(ref.title.trim(), ignoreCase = true) }?.let {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = it,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            if (songs != null) {
                val totalSec = songs.sumOf { it.durationSec }
                val summary = buildString {
                    append(t("%d lagu", songs.size))
                    if (totalSec > 0) append(" • ${totalDurationText(totalSec.toLong())}")
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            info?.description?.takeIf { !it.trim().equals(ref.title.trim(), ignoreCase = true) }?.let { desc ->
                var expanded by remember(desc) { mutableStateOf(false) }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = desc,
                    maxLines = if (expanded) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.softClickable(pressedScale = 0.97f) { expanded = !expanded },
                )
            }

            Spacer(Modifier.height(18.dp))
            val scheme = MaterialTheme.colorScheme
            val enabled = songs != null
            val lineColor = scheme.onBackground.copy(alpha = 0.28f)
            // Kiri: Ikuti (khusus artis) dan menu. Kanan: Acak dan tombol Putar bulat besar.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (ref.kind == app.tunes.innertube.CollectionKind.ARTIST && onToggleFollow != null) {
                    val followSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    // Ikuti = berbingkai tipis; Mengikuti = abu-abu tenang tanpa bingkai. Warna berpindah halus.
                    val followBg = smoothTint(scheme.surfaceContainerHigh.copy(alpha = if (following) 1f else 0f))
                    val followInk = smoothTint(if (following) scheme.onSurface else scheme.onBackground)
                    val followLine = smoothTint(scheme.onBackground.copy(alpha = if (following) 0f else 0.28f))
                    Button(
                        onClick = onToggleFollow,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = if (following) followBg else MaterialTheme.colorScheme.surfaceContainerHigh, contentColor = followInk),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        interactionSource = followSource,
                        modifier = Modifier.pressScale(followSource, 0.96f).smoothContentSize().height(40.dp),
                    ) {
                        Text(
                            if (following) t("Mengikuti") else t("Ikuti"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }

                var menuOpen by remember { mutableStateOf(false) }
                Box {
                    val moreSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .pressScale(moreSource, 0.92f)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .pressClickable(moreSource, enabled = enabled) { menuOpen = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(IosIcons.Ellipsis, contentDescription = t("Menu"))
                    }
                    IosDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        IosMenuItem(t("Tambah semua ke antrean"), Icons.Rounded.QueueMusic, divider = false) { onAddAll(); menuOpen = false }
                        if (downloaded) {
                            IosMenuItem(t("Hapus unduhan"), IosIcons.Delete, destructive = true) {
                                onRemoveDownload(); menuOpen = false
                            }
                        } else {
                            IosMenuItem(t("Unduh"), Icons.Rounded.Download) { onDownload(); menuOpen = false }
                        }
                    }
                }

                Spacer(Modifier.weight(1f))

                val shuffleSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .alpha(if (enabled) 1f else 0.5f)
                        .size(48.dp)
                        .pressScale(shuffleSource, 0.92f)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHigh)
                        .pressClickable(shuffleSource, enabled = enabled, onClick = onShuffle),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = t("Putar acak"))
                }

                // Putar / Jeda / Lanjutkan: ikon saja (Putar dan Lanjutkan sama-sama panah), bergantian memudar.
                val playSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                val fill = scheme.onBackground
                val ink = lightFillInk(fill).let { if (it == Color.Unspecified) bg else it }
                Box(
                    modifier = Modifier
                        .alpha(if (enabled) 1f else 0.5f)
                        .size(68.dp)
                        .pressScale(playSource, 0.94f)
                        .shadow(6.dp, CircleShape)
                        .clip(CircleShape)
                        .background(fill)
                        .pressClickable(
                            playSource,
                            enabled = enabled,
                            onClick = if (playMode == PlayButtonMode.Play) onPlay else onTogglePlay,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    PlayPauseIcon(playMode == PlayButtonMode.Pause, Modifier.size(32.dp), tint = ink)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** Total durasi untuk ringkasan koleksi: "5 j 49 m", "49 m"; kurang dari semenit tetap m:dd. */
private fun totalDurationText(totalSec: Long): String {
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    return when {
        h > 0 -> t("%d j %d m", h, m)
        m > 0 -> t("%d m", m)
        else -> formatTime(totalSec * 1000L)
    }
}

/** Baris artis / album / playlist di hasil pencarian. Artis berbentuk lingkaran. */
@Composable
fun EntityRow(ref: CollectionRef, trailing: (@Composable () -> Unit)? = null, enterIndex: Int = -1, enterStepMs: Long = 40L, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .staggerIn(enterIndex, enterStepMs)
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .softClickable(pressedScale = 0.985f, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(
            ref.thumbnail,
            Modifier.size(52.dp),
            if (ref.kind == CollectionKind.ARTIST) CircleShape else RoundedCornerShape(12.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = ref.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge,
            )
            ref.subtitle?.let {
                Text(
                    text = it,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing?.invoke()
    }
}
