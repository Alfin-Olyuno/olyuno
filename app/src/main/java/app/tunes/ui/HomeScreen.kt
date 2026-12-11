package app.tunes.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Refresh
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.tunes.MixStatus
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.ui.graphics.Brush
import app.tunes.innertube.AccountInfo
import app.tunes.innertube.MixPlaylist
import app.tunes.innertube.NewRelease
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Alignment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tunes.innertube.CollectionRef
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tunes.MainViewModel
import app.tunes.innertube.SongItem
import kotlinx.coroutines.delay
import java.util.Calendar
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.style.TextAlign
import app.tunes.i18n.t
import app.tunes.data.StatArtist

// ------------------------------------------------------------------ sapaan

/** Sapaan menurut jam di perangkat (lihat [dayPartOf]): 05.00 pagi, 12.00 siang, 15.00 sore, 18.00 malam (sampai 04.59). */
private fun greetingFor(nowMs: Long): String = when (dayPartOf(nowMs)) {
    DayPart.Pagi -> t("Selamat pagi")
    DayPart.Siang -> t("Selamat siang")
    DayPart.Sore -> t("Selamat sore")
    DayPart.Malam, DayPart.LarutMalam -> t("Selamat malam")
}

// ----------------------------------------------------------------- layar

/** Jumlah lagu per kolom di "Pilihan cepat". */
private const val QUICK_PICKS_PER_COLUMN = 4

@Composable
fun HomeScreen(
    vm: MainViewModel,
    mostPlayed: List<SongItem>,
    currentId: String?,
    onOpenLiked: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenStreak: () -> Unit = {},
    /** Buka Olyuno AI; [String] = pertanyaan yang langsung dikirim, null = obrolan kosong. */
    onOpenAi: (String?) -> Unit = {},
) {
    // Jam perangkat: berganti tiap menit dan langsung saat jam / zona waktu diubah di pengaturan perangkat.
    val now by rememberDeviceNow()
    val greeting = greetingFor(now)
    val quickPicks by vm.quickPicks.collectAsStateWithLifecycle()
    val genres by vm.genres.collectAsStateWithLifecycle()
    val moods by vm.moods.collectAsStateWithLifecycle()
    val similar by vm.similar.collectAsStateWithLifecycle()
    val replayAll by vm.replay.collectAsStateWithLifecycle()
    val newReleases by vm.newReleases.collectAsStateWithLifecycle()
    // Yang sudah tampil di "Paling sering diputar" tidak diulang di "Dengarkan lagi".
    val replay = remember(replayAll, mostPlayed) {
        val shown = mostPlayed.mapTo(HashSet()) { it.videoId }
        replayAll.filter { it.videoId !in shown }
    }
    val trending by vm.trending.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val topArtists by vm.anchorArtists.collectAsStateWithLifecycle()
    val account by vm.shownAccount.collectAsStateWithLifecycle()
    val customName by vm.customAccountName.collectAsStateWithLifecycle()
    val mixOwner by vm.mixOwner.collectAsStateWithLifecycle()
    val mixPlaylists by vm.mixPlaylists.collectAsStateWithLifecycle()
    val mixStatus by vm.mixStatus.collectAsStateWithLifecycle()
    val likedSongs by vm.liked.collectAsStateWithLifecycle()
    val streak by vm.streak.collectAsStateWithLifecycle()
    // Tombol muat ulang ditekan: semua bagian tampil sebagai skeleton shimmer sampai selesai dimuat.
    val refreshing by vm.homeRefreshing.collectAsStateWithLifecycle()
    val aiSeed by vm.aiSuggestSeed.collectAsStateWithLifecycle()
    // Kembali ke aplikasi / Beranda: Mix dimuat ulang kalau sudah lama atau sebelumnya gagal.
    LifecycleResumeEffect(account?.name) {
        vm.refreshMix()
        vm.refreshStreak()
        onPauseOrDispose { }
    }

    // Tarik ke bawah dari paling atas: Beranda dimuat ulang, bagian-bagiannya tampil sebagai skeleton shimmer.
    val pullHaptic = LocalHapticFeedback.current
    val pullPx = with(androidx.compose.ui.platform.LocalDensity.current) { 96.dp.toPx() }
    val pullConnection = remember(refreshing) {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            var pulled = 0f
            override fun onPostScroll(
                consumed: androidx.compose.ui.geometry.Offset,
                available: androidx.compose.ui.geometry.Offset,
                source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
            ): androidx.compose.ui.geometry.Offset {
                if (source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput) {
                    pulled = if (available.y > 0f) pulled + available.y else 0f
                }
                return androidx.compose.ui.geometry.Offset.Zero
            }

            override suspend fun onPostFling(
                consumed: androidx.compose.ui.unit.Velocity,
                available: androidx.compose.ui.unit.Velocity,
            ): androidx.compose.ui.unit.Velocity {
                if (pulled >= pullPx && !refreshing) {
                    pullHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    vm.refreshHome()
                }
                pulled = 0f
                return androidx.compose.ui.unit.Velocity.Zero
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().nestedScroll(pullConnection),
        contentPadding = PaddingValues(top = LocalTabTopInset.current + 8.dp, bottom = 16.dp + LocalBottomInset.current),
    ) {
        item(key = "greeting") {
            Text(
                text = greeting,
                style = glassPageTitleStyle(MaterialTheme.typography.headlineMedium),
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp),
            )
        }

        // ---- Streak: kartu kecil tepat di bawah sapaan; ketuk membuka halaman detail.
        item(key = "streak") { if (refreshing) StreakSkeleton() else StreakHomeCard(streak, onClick = onOpenStreak) }

        // ---- Genre cepat: kotak kecil berjejer ke kanan, bisa digeser; ketuk membuka halaman genre.
        item(key = "mood_row") {
            if (refreshing) {
                MoodChipsSkeleton()
            } else LazyRow(
                modifier = Modifier.staggerIn(0, 70L).padding(top = 8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(moods, key = { it.key }) { g ->
                    MoodChip(g, onClick = {
                        vm.onGenreOpened(g)
                        vm.openCollection(g)
                    })
                }
            }
        }

        // ---- Tanya Olyuno AI: kartu dengan saran pertanyaan; ketuk saran = obrolan baru yang langsung dikirim.
        item(key = "ai_card") { AiHomeCard(now = now, lastSong = recent.firstOrNull(), seed = aiSeed, onOpenAi = onOpenAi) }

        // ---- Lanjutkan: lagu yang terakhir diputar, 2 baris tumbuh ke kanan seperti "Sedang trending".
        // Disembunyikan sepenuhnya kalau belum ada riwayat putar.
        if (recent.isNotEmpty()) {
            item(key = "continue_header") { HomeSectionTitle(t("Lanjutkan")) }
            item(key = "continue_row") {
                val list = remember(recent) { recent.take(20) }
                // Baris mengikuti jumlah lagu (maks. 2): satu lagu = satu baris, tanpa ruang kosong di bawahnya.
                val rowCount = list.size.coerceIn(1, 2)
                if (refreshing) TrendingSkeleton(rows = rowCount) else LazyHorizontalGrid(
                    rows = GridCells.Fixed(rowCount),
                    modifier = Modifier.staggerIn(1, 70L).fillMaxWidth().height(gridHeight(rowCount, TRENDING_CARD_HEIGHT)),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    gridItems(list, key = { "c_" + it.videoId }) { song ->
                        Box(Modifier.width(140.dp)) {
                            HomeSongCard(
                                song = song,
                                isCurrent = song.videoId == currentId,
                                onClick = { vm.playList(list, list.indexOf(song).coerceAtLeast(0)) },
                                vm = vm,
                            )
                        }
                    }
                }
            }
        }

        // ---- Pilihan cepat: kolom isi 4 lagu (atas ke bawah), kolom berikutnya ke kanan; bisa digeser.
        item(key = "quick_header") { HomeSectionTitle(t("Pilihan cepat")) }
        item(key = "quick_row") {
            val picks = quickPicks
            when {
                refreshing || picks == null -> QuickPicksSkeleton()
                picks.isEmpty() -> HomeRetry(
                    text = t("Pilihan cepat gagal dimuat."),
                    onClick = { vm.loadQuickPicks(force = true) },
                )
                else -> {
                    val columns = remember(picks) { picks.take(20).chunked(QUICK_PICKS_PER_COLUMN) }
                    // Lebar kolom ~ 88% layar supaya kolom berikutnya mengintip dan jelas bisa digeser.
                    // Landscape: dibatasi 420dp supaya baris lagu tidak melebar sepanjang layar.
                    val colWidth = minOf(LocalConfiguration.current.screenWidthDp * 0.88f, 420f).dp
                    LazyRow(
                        modifier = Modifier.staggerIn(2, 70L),
                        contentPadding = PaddingValues(horizontal = 4.dp),
                    ) {
                        items(columns.size, key = { columns[it].first().videoId }) { c ->
                            Column(Modifier.width(colWidth)) {
                                columns[c].forEachIndexed { r, song ->
                                    val index = c * QUICK_PICKS_PER_COLUMN + r
                                    SongRow(
                                        song = song,
                                        isCurrent = song.videoId == currentId,
                                        onClick = { vm.playList(picks, index) },
                                        menu = { dismiss -> SongMenu(vm, song, dismiss) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ---- Mix untukmu: hanya kalau sudah masuk akun. Header akun (ketuk = buka Koleksi), lalu kartu persegi
        // berjejer ke kanan: Disukai dulu, lalu Mix asli YouTube Music, lalu playlist buatan akun (sampul asli).
        account?.let { acc ->
            item(key = "mix_header") {
                // Nama + foto dari header rak Mix di YouTube Music kalau sudah terbaca, selain itu dari data akun.
                val shown = AccountInfo(
                    name = customName ?: mixOwner?.name?.takeIf { it.isNotBlank() } ?: acc.name,
                    photoUrl = mixOwner?.photoUrl ?: acc.photoUrl,
                )
                MixHeader(shown, onClick = onOpenAccount)
            }
            item(key = "mix_row") {
                if (refreshing) {
                    MixSkeletonRow()
                } else LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "mix_liked") { MixLikedCard(likedCount = likedSongs.size, onClick = onOpenLiked) }
                    items(mixPlaylists, key = { "mix_" + it.ref.key }) { mix ->
                        MixPlaylistCard(mix, accountName = acc.name, onClick = { vm.openCollection(mix.ref) })
                    }
                    // Belum ada isi: kerangka saat memuat, atau kartu "Coba lagi" kalau gagal.
                    if (mixPlaylists.isEmpty()) {
                        if (mixStatus == MixStatus.Error) {
                            item(key = "mix_error") { MixErrorCard(onRetry = vm::retryMix) }
                        } else if (mixStatus == MixStatus.Loading) {
                            items(3, key = { "mix_skel_$it" }) { MixSkeletonCard() }
                        }
                    }
                }
            }
        }

        // ---- Paling sering diputar: disembunyikan sepenuhnya kalau belum ada data.
        if (mostPlayed.isNotEmpty()) {
            item(key = "most_header") { HomeSectionTitle(t("Paling sering diputar")) }
            item(key = "most_row") {
                if (refreshing) TrendingSkeleton(rows = 1) else LazyRow(
                    modifier = Modifier.staggerIn(0, 70L),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(mostPlayed, key = { it.videoId }) { song ->
                        Box(Modifier.width(140.dp)) {
                            HomeSongCard(
                                song = song,
                                isCurrent = song.videoId == currentId,
                                onClick = { vm.playList(mostPlayed, mostPlayed.indexOf(song).coerceAtLeast(0)) },
                                vm = vm,
                            )
                        }
                    }
                }
            }
        }

        // ---- Dengarkan lagi: lagu yang dulu sering diputar tapi sudah lama tidak (lihat [replay] di atas).
        // Disembunyikan sepenuhnya kalau tidak ada yang memenuhi syarat.
        if (replay.isNotEmpty()) {
            item(key = "replay_header") { HomeSectionTitle(t("Dengarkan lagi")) }
            item(key = "replay_row") {
                if (refreshing) TrendingSkeleton(rows = 1) else LazyRow(
                    modifier = Modifier.staggerIn(0, 70L),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(replay, key = { "r_" + it.videoId }) { song ->
                        Box(Modifier.width(140.dp)) {
                            HomeSongCard(
                                song = song,
                                isCurrent = song.videoId == currentId,
                                onClick = { vm.playList(replay, replay.indexOf(song).coerceAtLeast(0)) },
                                vm = vm,
                            )
                        }
                    }
                }
            }
        }

        // ---- Andalanmu: artis yang paling sering kamu putar, avatar bulat berjejer ke kanan.
        // Ketuk membuka halaman artis itu (foto + lagunya). Disembunyikan sepenuhnya kalau belum ada riwayat putar.
        if (topArtists.isNotEmpty()) {
            item(key = "anchor_header") { HomeSectionTitle(t("Andalanmu")) }
            item(key = "anchor_row") {
                if (refreshing) ArtistRowSkeleton() else LazyRow(
                    modifier = Modifier.staggerIn(0, 70L),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(topArtists, key = { "a_" + it.name }) { artist ->
                        AnchorArtistCard(
                            artist = artist,
                            onClick = {
                                vm.openArtist(artist.name, artist.thumbnail)
                            },
                        )
                    }
                }
            }
        }

        // ---- Rilis baru: album / single / EP tahun ini dari artis yang paling sering kamu putar.
        // Skeleton shimmer selama memuat; disembunyikan sepenuhnya kalau belum ada riwayat putar / tidak ada rilisan baru.
        if (refreshing || newReleases?.isEmpty() != true) {
            item(key = "new_header") { HomeSectionTitle(t("Rilis baru")) }
            item(key = "new_row") {
                val list = newReleases
                if (refreshing || list == null) {
                    NewReleasesSkeleton()
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(list, key = { "n_" + it.ref.browseId }) { release ->
                            Box(Modifier.width(140.dp)) {
                                NewReleaseCard(release, onClick = { vm.openCollection(release.ref) })
                            }
                        }
                    }
                }
            }
        }

        // ---- Mirip dengan [artis]: sampai 3 bagian berurutan. Tiap bagian = label kecil "Mirip dengan", nama artis
        // yang sering kamu dengar di bawahnya (ketuk = buka halaman artis), lalu artis-artis yang mirip berjejer ke kanan.
        // Disembunyikan sepenuhnya kalau belum ada riwayat putar / belum ada hasil.
        // Selama masih memuat (null) tampil satu bagian skeleton shimmer dengan bentuk yang sama.
        if (refreshing || similar == null) {
            item(key = "sim_skeleton") { SimilarSkeleton() }
        }
        if (!refreshing) similar?.forEachIndexed { idx, sim ->
            item(key = "sim_header_$idx") {
                MixHeader(
                    account = AccountInfo(name = sim.artist, photoUrl = sim.artistThumbnail),
                    label = t("Mirip dengan"),
                    onClick = { vm.openCollection(sim.artistRef) },
                )
            }
            item(key = "sim_row_$idx") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(sim.similar, key = { "sim_${idx}_" + it.key }) { ref ->
                        SimilarArtistCard(ref, onClick = { vm.openCollection(ref) })
                    }
                }
            }
        }

        // ---- Sedang trending: kartu lagu yang bisa digeser ke kanan, tepat di bawah "Paling sering diputar".
        item(key = "trending_header") { HomeSectionTitle(t("Sedang trending")) }
        item(key = "trending_row") {
            val list = trending
            when {
                refreshing || list == null -> TrendingSkeleton()
                list.isEmpty() -> HomeRetry(
                    text = t("Trending gagal dimuat."),
                    onClick = { vm.loadTrending(force = true) },
                )
                else -> LazyHorizontalGrid(
                    // Maks. 2 baris lagu, tumbuh ke kanan; digeser kalau tidak muat. Lagu sedikit = baris lebih sedikit.
                    rows = GridCells.Fixed(list.size.coerceIn(1, 2)),
                    modifier = Modifier.staggerIn(0, 70L).fillMaxWidth().height(gridHeight(list.size.coerceIn(1, 2), TRENDING_CARD_HEIGHT)),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    gridItems(list, key = { "t_" + it.videoId }) { song ->
                        Box(Modifier.width(140.dp)) {
                            HomeSongCard(
                                song = song,
                                isCurrent = song.videoId == currentId,
                                onClick = { vm.playList(list, list.indexOf(song).coerceAtLeast(0)) },
                                vm = vm,
                            )
                        }
                    }
                }
            }
        }

        // ---- Genre: ketuk untuk membuka halaman penuh berisi daftar lagunya.
        item(key = "genre_header") {
            HomeSectionTitle(t("Genre"))
        }
        item(key = "genre_grid") {
            val list = genres
            if (refreshing || list == null) {
                GenreSkeleton()
            } else {
                // 3 baris, tumbuh ke kanan; digeser kalau tidak muat.
                val genreRows = list.size.coerceIn(1, 3)
                LazyHorizontalGrid(
                    rows = GridCells.Fixed(genreRows),
                    modifier = Modifier.staggerIn(0, 70L).fillMaxWidth().height(gridHeight(genreRows, GENRE_CHIP_HEIGHT)),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    gridItems(list, key = { it.key }) { g ->
                        GenreChip(g, onClick = { vm.openCollection(g) })
                    }
                }
            }
        }
    }
}

/** Tinggi grid horizontal dengan [rows] baris setinggi [cell] dan jarak antarbaris [gap]. */
private fun gridHeight(rows: Int, cell: androidx.compose.ui.unit.Dp, gap: androidx.compose.ui.unit.Dp = 8.dp) =
    cell * rows + gap * (rows - 1)

/** Tinggi satu kartu lagu (sampul 124dp + judul 2 baris + artis + padding). */
private val TRENDING_CARD_HEIGHT = 204.dp
private val GENRE_CHIP_HEIGHT = 52.dp
// Semua chip genre berukuran sama persis (tidak mengikuti panjang teks).
private val GENRE_CHIP_WIDTH = 132.dp

@Composable
private fun HomeSectionTitle(text: String) {
    Text(
        text = text,
        style = glassSectionStyle(),
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
    )
}

private val MIX_CARD_SIZE = 156.dp

/**
 * Gaya tinggi baris untuk teks Mix: tanpa pemangkasan ruang atas/bawah baris (Trim.None) dan teks di tengah baris.
 * Bawaan Compose memangkas ascent baris pertama, sehingga bagian atas huruf besar, angka, dan "p" ikut terpotong
 * di teks satu baris yang dipangkas (maxLines + ellipsis) pada font aplikasi.
 */
private val MixLineHeight = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

/**
 * Header bergaya "Mix untukmu": foto (atau huruf pertama), label kecil ([label]), nama tebal di bawahnya, panah di kanan.
 * Dipakai juga oleh "Mirip dengan [artis]".
 */
@Composable
private fun MixHeader(account: AccountInfo, onClick: () -> Unit, label: String = t("Mix untukmu")) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .softClickable(pressedScale = 0.98f, onClick = onClick)
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (account.photoUrl != null) {
            Artwork(url = account.photoUrl, modifier = Modifier.size(44.dp), shape = CircleShape)
        } else {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = account.name.take(1).lowercase(),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(lineHeight = 24.sp, lineHeightStyle = MixLineHeight),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = account.name,
                style = MaterialTheme.typography.titleLarge.copy(lineHeight = 34.sp, lineHeightStyle = MixLineHeight),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MixCardText(title: String, subtitle: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(lineHeight = 26.sp, lineHeightStyle = MixLineHeight),
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp),
    )
    // lineHeight dilonggarkan: bawaan labelMedium (16sp) terlalu rapat untuk font aplikasi, sehingga bagian atas
    // huruf besar / "p" terpotong saat teks dipangkas (maxLines + ellipsis memotong ke batas barisnya).
    Text(
        text = subtitle,
        style = MaterialTheme.typography.labelMedium.copy(lineHeight = 24.sp, lineHeightStyle = MixLineHeight),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        // Padding bawah + samping: kartu dipotong sudut membulat 16dp (untuk ripple), tanpa ini huruf paling kiri
        // di baris terbawah ikut terpotong sudut itu.
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 0.dp, bottom = 10.dp),
    )
}

/** Kartu "Disukai": isian solid warna aplikasi dengan ikon hati (sama dengan tombol suka). */
@Composable
private fun MixLikedCard(likedCount: Int, onClick: () -> Unit) {
    val solid = solidColors()
    Column(Modifier.width(MIX_CARD_SIZE).softClickable(pressedScale = 0.97f, shape = RoundedCornerShape(16.dp), onClick = onClick).clip(RoundedCornerShape(16.dp))) {
        Box(
            modifier = Modifier
                .size(MIX_CARD_SIZE)
                .clip(RoundedCornerShape(16.dp))
                .background(solid.container),
            contentAlignment = Alignment.Center,
        ) {
            Icon(IosIcons.HeartFilled, contentDescription = null, tint = solid.content, modifier = Modifier.size(64.dp))
        }
        MixCardText(t("Disukai"), if (likedCount > 0) t("%d lagu", likedCount) else t("Belum ada lagu"))
    }
}

/** Kerangka kartu Mix saat daftar dari YouTube Music masih dimuat: tingginya sama dengan [MixPlaylistCard] (sampul + judul + keterangan). */
@Composable
private fun MixSkeletonCard() {
    ProvideShimmer {
        Column(Modifier.width(MIX_CARD_SIZE)) {
            ShimmerBox(Modifier.size(MIX_CARD_SIZE), RoundedCornerShape(16.dp))
            SkeletonText(
                style = MaterialTheme.typography.titleSmall.copy(lineHeight = 26.sp),
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp),
                widths = listOf(0.7f),
            )
            SkeletonText(
                style = MaterialTheme.typography.labelMedium.copy(lineHeight = 24.sp),
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 10.dp),
                widths = listOf(0.5f),
            )
        }
    }
}

/** Deretan kerangka kartu Mix saat Beranda dimuat ulang; kartu di ujung layar terpotong seperti aslinya. */
@Composable
private fun MixSkeletonRow() {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false,
    ) {
        items(4) { MixSkeletonCard() }
    }
}

/** Kartu saat Mix gagal dimuat: ketuk untuk mencoba lagi. */
@Composable
private fun MixErrorCard(onRetry: () -> Unit) {
    Column(Modifier.width(MIX_CARD_SIZE).softClickable(pressedScale = 0.97f, shape = RoundedCornerShape(16.dp), onClick = onRetry).clip(RoundedCornerShape(16.dp))) {
        Column(
            modifier = Modifier
                .size(MIX_CARD_SIZE)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(IosIcons.Refresh, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        MixCardText(t("Mix gagal dimuat"), t("Ketuk untuk coba lagi"))
    }
}

/** Kartu Mix / playlist akun: sampul asli dari YouTube Music, keterangan aslinya (mis. "Playlist • pinzz • 8 lagu"). */
@Composable
private fun MixPlaylistCard(mix: MixPlaylist, accountName: String, onClick: () -> Unit) {
    Column(Modifier.width(MIX_CARD_SIZE).softClickable(pressedScale = 0.97f, shape = RoundedCornerShape(16.dp), onClick = onClick).clip(RoundedCornerShape(16.dp))) {
        Artwork(
            url = mix.ref.thumbnail,
            modifier = Modifier.size(MIX_CARD_SIZE),
            shape = RoundedCornerShape(16.dp),
        )
        MixCardText(mix.ref.title, mix.ref.subtitle ?: accountName)
    }
}

/** Satu artis di "Andalanmu": avatar bulat, nama, dan jumlah putaran. */
@Composable
private fun AnchorArtistCard(artist: StatArtist, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(112.dp)
            .softClickable(pressedScale = 0.97f, shape = RoundedCornerShape(16.dp), onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .padding(start = 8.dp, top = 6.dp, end = 8.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Artwork(
            url = artist.thumbnail,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            shape = CircleShape,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = artist.name,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = t("%d kali diputar", artist.count),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Satu artis mirip di "Mirip dengan": avatar bulat + nama (dan keterangan dari YouTube Music kalau ada). */
@Composable
private fun SimilarArtistCard(ref: CollectionRef, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(112.dp)
            .softClickable(pressedScale = 0.97f, shape = RoundedCornerShape(16.dp), onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .padding(start = 8.dp, top = 6.dp, end = 8.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Artwork(
            url = ref.thumbnail,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            shape = CircleShape,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = ref.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.fillMaxWidth(),
        )
        ref.subtitle?.let { sub ->
            Text(
                text = sub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun GenreChip(genre: CollectionRef, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .size(width = GENRE_CHIP_WIDTH, height = GENRE_CHIP_HEIGHT)
            .softClickable(pressedScale = 0.94f, shape = RoundedCornerShape(16.dp), onClick = onClick)
            .pureOrGlassCard(RoundedCornerShape(16.dp)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = t(genre.title),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}

/** Kotak kecil bersudut membulat (bukan lancip) untuk genre cepat. */
@Composable
private fun MoodChip(genre: CollectionRef, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .softClickable(pressedScale = 0.94f, shape = RoundedCornerShape(12.dp), onClick = onClick)
            .pureOrGlassCard(RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = t(genre.title),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
        )
    }
}

// --------------------------------------------------------------- Olyuno AI

/** Satu saran di kartu Olyuno AI: [label] tampil di chip, [prompt] dikirim ke Olyuno AI. */
private class AiSuggestion(val label: String, val prompt: String)

/** Jumlah chip saran yang tampil di kartu Olyuno AI. */
private const val AI_SUGGESTION_COUNT = 5

/**
 * Saran untuk kartu Olyuno AI: kumpulan saran menurut jam, yang berdasar lagu terakhir diputar (kalau ada), dan umum,
 * diacak dengan [seed] lalu diambil beberapa. Seed baru (aplikasi dibuka / Beranda dimuat ulang) = pilihan saran berubah.
 */
private fun aiSuggestions(nowMs: Long, last: SongItem?, seed: Int): List<AiSuggestion> {
    val byTime = when (dayPartOf(nowMs)) {
        DayPart.Pagi -> listOf(
            AiSuggestion(t("Lagu penyemangat pagi"), t("Carikan lagu penyemangat untuk pagi hari")),
            AiSuggestion(t("Musik teman sarapan"), t("Carikan lagu santai untuk menemani sarapan")),
        )
        DayPart.Siang -> listOf(
            AiSuggestion(t("Lagu buat fokus"), t("Carikan lagu yang cocok untuk fokus bekerja")),
            AiSuggestion(t("Lagu semangat siang"), t("Carikan lagu yang bikin semangat di siang hari")),
        )
        DayPart.Sore -> listOf(
            AiSuggestion(t("Lagu santai sore"), t("Carikan lagu santai untuk sore hari")),
            AiSuggestion(t("Lagu perjalanan pulang"), t("Carikan lagu enak buat perjalanan pulang")),
        )
        else -> listOf(
            AiSuggestion(t("Lagu tenang malam"), t("Carikan lagu tenang untuk malam hari")),
            AiSuggestion(t("Lagu pengantar tidur"), t("Carikan lagu pengantar tidur")),
        )
    }
    val byLast = if (last != null && last.title.isNotBlank()) buildList {
        add(AiSuggestion(t("Mirip lagu terakhir"), t("Carikan lagu yang mirip dengan \"%s\" oleh %s", last.title, last.artist)))
        add(AiSuggestion(t("Makna lagu terakhir"), t("Jelaskan makna lagu \"%s\" oleh %s.", last.title, last.artist)))
        if (last.artist.isNotBlank()) {
            add(AiSuggestion(t("Lagu lain dari artisnya"), t("Carikan lagu lain dari %s", last.artist)))
        }
    } else emptyList()
    val general = listOf(
        AiSuggestion(t("Buatkan playlist"), t("Buatkan playlist dari lagu-lagu baru yang mungkin kusukai")),
        AiSuggestion(t("Lagu galau"), t("Carikan lagu galau yang enak didengar")),
        AiSuggestion(t("Lagu hits sekarang"), t("Carikan lagu yang lagi hits sekarang")),
        AiSuggestion(t("Lagu buat olahraga"), t("Carikan lagu penyemangat untuk olahraga")),
        AiSuggestion(t("Lagu akustik"), t("Carikan lagu akustik yang menenangkan")),
        AiSuggestion(t("Artis baru"), t("Rekomendasikan artis baru yang mungkin kusukai")),
        AiSuggestion(t("Lagu nostalgia"), t("Carikan lagu nostalgia yang enak didengar")),
    )
    return (byTime + byLast + general).shuffled(kotlin.random.Random(seed)).take(AI_SUGGESTION_COUNT)
}

/**
 * Kartu "Olyuno AI" di Beranda: judul + panah (ketuk = buka Olyuno AI dengan obrolan kosong) dan deretan chip saran
 * yang bisa digeser (ketuk = obrolan baru yang langsung mengirim saran itu).
 */
@Composable
private fun AiHomeCard(now: Long, lastSong: SongItem?, seed: Int, onOpenAi: (String?) -> Unit) {
    val suggestions = remember(now / 60_000, lastSong?.videoId, lastSong?.title, lastSong?.artist, seed, app.tunes.i18n.I18n.effective) {
        aiSuggestions(now, lastSong, seed)
    }
    val shape = RoundedCornerShape(28.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .glassCard(shape),
    ) {
        Row(
            Modifier.fillMaxWidth().softClickable(pressedScale = 0.98f) { onOpenAi(null) }.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    OlyunoAiIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = t("Olyuno AI"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Text(
                    text = t("Mau dengar apa hari ini?"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = t("Olyuno AI"),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        LazyRow(
            modifier = Modifier.padding(bottom = 14.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(suggestions, key = { it.label }) { sug ->
                Box(
                    modifier = Modifier
                        .glassCard(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.surfaceContainerHighest)
                        .softClickable(pressedScale = 0.97f) { onOpenAi(sug.prompt) }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = sug.label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }
        }
    }
}

/** Dua kolom isi 4 baris, lebar dan tepinya sama dengan "Pilihan cepat" asli (kolom kedua mengintip). */
@Composable
private fun QuickPicksSkeleton() {
    val colWidth = minOf(LocalConfiguration.current.screenWidthDp * 0.88f, 420f).dp
    ProvideShimmer {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 4.dp),
            userScrollEnabled = false,
        ) {
            items(2) { c ->
                Column(Modifier.width(colWidth)) {
                    repeat(QUICK_PICKS_PER_COLUMN) { SongRowSkeleton(c * QUICK_PICKS_PER_COLUMN + it) }
                }
            }
        }
    }
}

/** Kerangka baris kartu lagu (Trending, Lanjutkan, dst.): tinggi tiap baris dan jarak antarbaris sama dengan grid aslinya. */
@Composable
private fun TrendingSkeleton(rows: Int = 2) {
    ProvideShimmer {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(rows) { r -> SongCardRowSkeleton(Modifier.height(TRENDING_CARD_HEIGHT), row = r) }
        }
    }
}

/** Kerangka "Rilis baru" saat memuat: satu baris kartu yang sama bentuknya dengan [NewReleaseCard]. */
@Composable
private fun NewReleasesSkeleton() {
    ProvideShimmer { SongCardRowSkeleton() }
}

/** Satu rilisan di "Rilis baru": sampul persegi, judul, lalu "Jenis • Artis". Ketuk membuka halaman albumnya. */
@Composable
private fun NewReleaseCard(release: NewRelease, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .softClickable(pressedScale = 0.98f, shape = RoundedCornerShape(16.dp), onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .padding(start = 8.dp, top = 6.dp, end = 8.dp, bottom = 10.dp),
    ) {
        Artwork(
            url = release.ref.thumbnail,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            shape = RoundedCornerShape(12.dp),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = release.ref.title,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelLarge,
        )
        Text(
            text = release.type + " • " + release.artist,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val ArtistNameWidths = listOf(0.8f, 0.62f, 0.9f, 0.7f, 0.76f)

/** Kerangka satu artis bulat: avatar, nama, dan satu baris keterangan (sama dengan [AnchorArtistCard] / [SimilarArtistCard]). */
@Composable
private fun ArtistCardSkeleton(index: Int) {
    Column(
        modifier = Modifier
            .width(112.dp)
            .padding(start = 8.dp, top = 6.dp, end = 8.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ShimmerBox(Modifier.fillMaxWidth().aspectRatio(1f), CircleShape)
        Spacer(Modifier.height(8.dp))
        SkeletonText(
            MaterialTheme.typography.labelLarge,
            widths = listOf(ArtistNameWidths[index % ArtistNameWidths.size]),
            centered = true,
        )
        SkeletonText(MaterialTheme.typography.labelSmall, widths = listOf(0.55f), centered = true)
    }
}

/** Satu baris avatar artis yang tidak bisa digeser; avatar di ujung layar terpotong seperti aslinya. */
@Composable
private fun ArtistRowSkeletonLine() {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        userScrollEnabled = false,
    ) {
        items(8) { ArtistCardSkeleton(it) }
    }
}

/** Kerangka "Mirip dengan [artis]" saat memuat: header (avatar + label + nama, tinggi sama dengan [MixHeader]) dan deretan avatar bulat. */
@Composable
private fun SimilarSkeleton() {
    ProvideShimmer {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShimmerBox(Modifier.size(44.dp), CircleShape)
                Column(Modifier.padding(start = 12.dp)) {
                    SkeletonText(
                        style = MaterialTheme.typography.labelMedium.copy(lineHeight = 24.sp),
                        modifier = Modifier.width(84.dp),
                    )
                    SkeletonText(
                        style = MaterialTheme.typography.titleLarge.copy(lineHeight = 34.sp),
                        modifier = Modifier.width(150.dp),
                    )
                }
            }
            ArtistRowSkeletonLine()
        }
    }
}

/** Kerangka kartu streak di bawah sapaan: tinggi dan sudutnya sama dengan [StreakHomeCard]. */
@Composable
private fun StreakSkeleton() {
    val textBlock = skeletonLineHeight(MaterialTheme.typography.titleMedium) +
        skeletonLineHeight(MaterialTheme.typography.bodySmall)
    ProvideShimmer {
        ShimmerBox(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .height(maxOf(textBlock, 36.dp) + 24.dp),
            RoundedCornerShape(28.dp),
        )
    }
}

private val MoodChipWidths = listOf(92.dp, 76.dp, 104.dp, 88.dp, 96.dp, 80.dp, 100.dp, 84.dp)

/** Kerangka deretan chip genre cepat di bawah streak: tinggi chip = satu baris teks + padding 10dp atas-bawah, seperti [MoodChip]. */
@Composable
private fun MoodChipsSkeleton() {
    val chipHeight = skeletonLineHeight(MaterialTheme.typography.labelLarge) + 20.dp
    ProvideShimmer {
        LazyRow(
            modifier = Modifier.padding(top = 8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            userScrollEnabled = false,
        ) {
            items(MoodChipWidths.size) {
                ShimmerBox(Modifier.size(width = MoodChipWidths[it], height = chipHeight), RoundedCornerShape(12.dp))
            }
        }
    }
}

/** Kerangka deretan avatar artis bulat ("Andalanmu"). */
@Composable
private fun ArtistRowSkeleton() {
    ProvideShimmer { ArtistRowSkeletonLine() }
}

/** Kerangka grid genre: 3 baris seperti grid aslinya, jadi tinggi bagian ini tidak melonjak saat genre tampil. */
@Composable
private fun GenreSkeleton() {
    ProvideShimmer {
        LazyHorizontalGrid(
            rows = GridCells.Fixed(3),
            modifier = Modifier.fillMaxWidth().height(gridHeight(3, GENRE_CHIP_HEIGHT)),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            userScrollEnabled = false,
        ) {
            items(12) {
                ShimmerBox(Modifier.size(width = GENRE_CHIP_WIDTH, height = GENRE_CHIP_HEIGHT), RoundedCornerShape(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeSongCard(
    song: SongItem,
    isCurrent: Boolean,
    onClick: () -> Unit,
    vm: MainViewModel,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    Box {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .softCombinedClickable(
                    pressedScale = 0.97f,
                    shape = RoundedCornerShape(16.dp),
                    onClick = onClick,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        menuOpen = true
                    },
                )
                .clip(RoundedCornerShape(16.dp))
                .padding(start = 8.dp, top = 6.dp, end = 8.dp, bottom = 10.dp),
        ) {
            Artwork(
                url = song.thumbnail,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                shape = RoundedCornerShape(12.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = song.title,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge,
                color = songTitleColor(if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface),
                fontWeight = songTitleWeight(),
            )
            Text(
                text = song.artist,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (menuOpen) {
            SongMenuSheet(song = song, onDismiss = { menuOpen = false }) { dismiss ->
                SongMenu(vm, song, dismiss)
            }
        }
    }
}


/** Pesan gagal muat di beranda: teks + ikon panah melingkar; seluruh baris bisa diketuk untuk coba lagi. */
@Composable
private fun HomeRetry(text: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .softClickable(pressedScale = 0.98f, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier
                .defaultMinSize(minHeight = 40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(t("Coba lagi"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
