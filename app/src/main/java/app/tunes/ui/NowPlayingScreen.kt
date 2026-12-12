@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package app.tunes.ui

import androidx.compose.ui.graphics.graphicsLayer
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import app.tunes.MainViewModel
import app.tunes.innertube.SongItem
import app.tunes.innertube.isLocal
import app.tunes.innertube.isLocalId
import app.tunes.player.PlayerState
import coil.compose.AsyncImage
import kotlinx.coroutines.flow.first
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import app.tunes.i18n.t

@Composable
fun NowPlayingScreen(
    vm: MainViewModel,
    state: PlayerState,
    liked: Boolean,
    onClose: () -> Unit,
) {
    val song = state.current ?: return
    val songPalette = rememberSongPalette(song.thumbnail)
    val bgThumbnail by vm.bgThumbnail.collectAsStateWithLifecycle()
    val customBg by vm.playerBgColor.collectAsStateWithLifecycle()
    // Kustom warna background (hanya saat Background thumbnail mati): menggantikan warna dari cover lagu.
    val palette = customBg?.takeIf { !bgThumbnail }?.let { argb ->
        val top = Color(argb)
        val bottom = lerp(top, Color.Black, 0.5f)
        songPalette.copy(top = top, bottom = bottom, extra1 = top, extra2 = top, extra3 = top)
    } ?: songPalette
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    // Mode Video (Audio | Video di halaman pemutar). Lagu perangkat tidak punya video, jadi otomatis balik ke Audio.
    var videoMode by rememberSaveable { mutableStateOf(false) }
    var videoFullscreen by remember { mutableStateOf(false) }
    var videoRetry by remember { mutableStateOf(0) }
    // Lagu yang sudah ketahuan tidak punya video (diingat sampai app ditutup).
    val noVideo = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    var videoChecking by remember { mutableStateOf(false) }
    var checkJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val videoScope = androidx.compose.runtime.rememberCoroutineScope()
    val videoAvailable = !song.videoId.isLocalId() && song.videoId !in noVideo
    val noVideoMsg = t("Lagu ini tidak punya video.")
    LaunchedEffect(song.videoId) {
        checkJob?.cancel()
        videoChecking = false
        if (!videoAvailable) {
            videoMode = false; videoFullscreen = false
        } else if (videoMode) {
            // Ganti lagu saat mode Video: cek lagu baru; kalau tidak punya video, balik ke Audio.
            if (vm.checkVideo(song.videoId, app.tunes.innertube.VideoHint(song.title, song.artist, song.durationSec)) == app.tunes.innertube.VideoCheck.None) {
                noVideo.add(song.videoId); videoMode = false; videoFullscreen = false
                TopMessages.show(noVideoMsg)
            }
        }
    }
    // Ketuk Video: cek dulu (spinner di pil), baru layout berubah. Tidak ada video = pesan dan tetap Audio.
    val onVideoPick: (Boolean) -> Unit = { want ->
        if (!want) {
            checkJob?.cancel(); videoChecking = false; videoMode = false; videoFullscreen = false
        } else if (!videoMode && !videoChecking) {
            val id = song.videoId
            val hint = app.tunes.innertube.VideoHint(song.title, song.artist, song.durationSec)
            videoChecking = true
            checkJob = videoScope.launch {
                val r = vm.checkVideo(id, hint)
                videoChecking = false
                if (r == app.tunes.innertube.VideoCheck.None) {
                    noVideo.add(id); TopMessages.show(noVideoMsg)
                } else {
                    videoMode = true // Available atau Error (kotak video + coba lagi)
                }
            }
        }
    }
    // ExoPlayer video baru dibuat setelah layar pemutar terbuka penuh (jangan di frame awal animasi buka);
    // sekali terbuka tetap true, jadi ditarik turun tidak membuangnya.
    val openSheet = LocalPlayerSheet.current
    var sheetOpened by remember { mutableStateOf(openSheet == null) }
    if (openSheet != null && !sheetOpened) {
        LaunchedEffect(openSheet) {
            androidx.compose.runtime.snapshotFlow { openSheet.progress.value >= 0.999f }.first { it }
            sheetOpened = true
        }
    }
    val videoHolder = rememberVideoHolder(vm, song, active = sheetOpened && videoAvailable && videoMode && (!showLyrics || videoFullscreen), retryKey = videoRetry)
    VideoSyncEffect(vm, videoHolder, state.isPlaying)
    // Halaman "Bagikan video" (dibuka dari menu lirik > Bagikan > Bagikan video).
    var showShareVideo by remember { mutableStateOf(false) }
    // Alur "Buat poster" (menu pemutar > Buat poster): Pilih lagu, lalu editor poster.
    var showPoster by remember { mutableStateOf(false) }
    // Background tampilan lirik: nyala = tanpa panel; mati = panel warna di sekitar teks lirik (thumbnail tetap ada).
    val lyricsBg by vm.lyricsBg.collectAsStateWithLifecycle()
    val lyricsPanelCustom by vm.lyricsPanelCustom.collectAsStateWithLifecycle()
    val lyricsPanelPref by vm.lyricsPanelColor.collectAsStateWithLifecycle()
    // Otomatis: preset yang paling cocok dengan warna cover; berganti halus saat lagu berubah.
    val smoothNav = LocalSmoothAnim.current
    val autoPanel by animateColorAsState(autoLyricsPanel(songPalette.top), smoothSpec(tween<Color>(500)), label = "lyricsPanelAuto")
    val lyricsPanelColor = if (lyricsPanelCustom) Color(lyricsPanelPref) else autoPanel
    // Layar penuh lirik: kalau lama tidak disentuh, semua bagian selain panah & handle sheet disembunyikan.
    // Warna teks lirik (Pengaturan > Lirik) untuk video: sama dengan yang dipakai halaman lirik.
    val shareTextMode by vm.lyricsTextMode.collectAsStateWithLifecycle()
    val shareTextCustom by vm.lyricsTextCustom.collectAsStateWithLifecycle()
    val shareTextColor = when (shareTextMode) {
        app.tunes.data.ColorMode.Dark -> Color.Black
        app.tunes.data.ColorMode.Custom -> Color(shareTextCustom)
        else -> Color.White
    }
    var lyricsImmersive by remember { mutableStateOf(false) }
    // Layar penuh lirik tidak lagi otomatis setelah diam; hanya masuk lewat tombol layar penuh dan keluar saat disentuh.
    LaunchedEffect(showLyrics) {
        if (!showLyrics) lyricsImmersive = false
    }
    // Tombol bilah bawah yang terakhir diketuk; sorotannya menetap sampai tombol lain diketuk.
    var selectedTab by rememberSaveable { mutableStateOf<NavTab?>(null) }

    // Seluruh layar pemutar berwarna sesuai lagu: teks putih, aksen terang dari cover.
    val base = MaterialTheme.colorScheme
    val scheme = base.copy(
        primary = Color.White,
        onPrimary = palette.bottom,
        background = palette.bottom,
        surface = palette.bottom,
        onBackground = Color.White,
        onSurface = Color.White,
        onSurfaceVariant = Color.White.copy(alpha = 0.72f),
        surfaceVariant = Color.White.copy(alpha = 0.12f),
        outlineVariant = Color.White.copy(alpha = 0.28f),
        secondaryContainer = Color.White.copy(alpha = 0.20f),
        onSecondaryContainer = Color.White,
        surfaceContainerHigh = lerp(palette.bottom, Color.White, 0.14f),
    )

    LightSystemBarIcons()
    BackHandler(enabled = showLyrics) {
        showLyrics = false
        selectedTab = null // halaman lirik ditutup, tidak ada tombol yang aktif lagi
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    // Bagikan: judul, artis, dan tautan YouTube Music lewat menu berbagi bawaan Android.
    val shareSong = {
        val label = listOf(song.title, song.artist).filter { it.isNotBlank() }.joinToString(" — ")
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, song.title)
            putExtra(
                Intent.EXTRA_TEXT,
                if (song.videoId.startsWith(app.tunes.innertube.LOCAL_ID_PREFIX)) label
                else "$label\nhttps://music.youtube.com/watch?v=${song.videoId}",
            )
        }
        try {
            context.startActivity(Intent.createChooser(send, t("Bagikan lagu")))
        } catch (e: Exception) {
            SystemToast.show(t("Tidak ada aplikasi untuk berbagi."))
        }
    }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val landscape = isLandscape()
    val queueIndex = if (landscape) QUEUE_HEADER_INDEX_LANDSCAPE else QUEUE_HEADER_INDEX

    androidx.compose.runtime.CompositionLocalProvider(
        LocalPlayerBackdrop provides lerp(palette.top, palette.bottom, 0.7f),
        app.tunes.ui.theme.LocalAppColorScheme provides base,
    ) {
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        Surface(Modifier.fillMaxSize(), color = Color.Transparent, contentColor = Color.White) {
            Box(
                Modifier
                    .fillMaxSize()
                    // Hanya mengamati sentuhan (tidak mengonsumsi): sentuhan/gulir apa pun memunculkan kembali kontrol.
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent(PointerEventPass.Initial)
                                if (lyricsImmersive) lyricsImmersive = false
                            }
                        }
                    },
            ) {
                // Latar memekat seiring sheet mengembang dari pil pemutar mini (warna pil -> warna lagu).
                val backdropSheet = LocalPlayerSheet.current
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = backdropSheet?.e() ?: 1f }
                        .background(palette.bottom),
                ) {
                    NowPlayingBackdrop(song.thumbnail, palette, bgThumbnail)
                }

                // Latar tetap penuh layar; isi menjauhi lekuk kamera / bilah navigasi di sisi saat landscape.
                BoxWithConstraints(Modifier.fillMaxSize().safeHorizontalPadding()) {
                val paneWidth = maxWidth * LEFT_PANE

                // Sampul pemutar dan sampul kecil di header lirik berbagi satu elemen: membesar / mengecil saat pindah halaman.
                androidx.compose.animation.SharedTransitionLayout(Modifier.fillMaxSize()) {
                val sharedScope = this
                AnimatedVisibility(
                    visible = !showLyrics,
                    enter = smoothEnter(fadeIn(tween(320, delayMillis = 80))),
                    exit = smoothExit(fadeOut(tween(160))),
                ) {
                    PlayerPage(
                        sharedScope = sharedScope,
                        visScope = this@AnimatedVisibility,
                        vm = vm,
                        onPoster = { showPoster = true },
                        state = state,
                        song = song,
                        liked = liked,
                        onClose = onClose,
                        listState = listState,
                        navBottom = navBottom,
                        videoMode = videoMode,
                        videoAvailable = videoAvailable,
                        videoChecking = videoChecking,
                        onVideoMode = onVideoPick,
                        onVideoDisabled = { TopMessages.show(noVideoMsg) },
                        videoHolder = videoHolder,
                        videoFullscreen = videoFullscreen,
                        onVideoFullscreen = { videoFullscreen = true },
                        onVideoRetry = { videoRetry++ },
                    )
                }

                AnimatedVisibility(
                    visible = showLyrics,
                    enter = smoothEnter(fadeIn(tween(320, delayMillis = 80))),
                    exit = smoothExit(fadeOut(tween(160))),
                ) {
                    LyricsPage(
                        sharedScope = sharedScope,
                        visScope = this@AnimatedVisibility,
                        vm = vm,
                        state = state,
                        song = song,
                        liked = liked,
                        onClose = onClose,
                        navBottom = navBottom,
                        immersive = lyricsImmersive,
                        panelColor = if (lyricsBg) null else lyricsPanelColor,
                        onShareVideo = { showShareVideo = true },
                        onFullscreen = { lyricsImmersive = true },
                    )
                }
                }

                // Bilah tombol melayang di bawah: Lirik (kiri), Antrean, Bagikan.
                AnimatedVisibility(
                    visible = !(showLyrics && lyricsImmersive),
                    modifier = Modifier.align(if (landscape) Alignment.BottomStart else Alignment.BottomCenter).playerStage(0.8f, 0.2f, 12f),
                    enter = smoothEnter(fadeIn(tween(250)) + slideInVertically(tween(300)) { it / 2 }),
                    exit = smoothExit(fadeOut(tween(200)) + slideOutVertically(tween(250)) { it / 2 }),
                ) {
                    Surface(
                        modifier = Modifier
                            .padding(bottom = navBottom + 12.dp)
                            .padding(horizontal = if (landscape) 12.dp else 20.dp)
                            // Landscape: bilah tombol hanya selebar kolom kiri, jadi tidak menutupi daftar / lirik di kanan.
                            .then(if (landscape) Modifier.width(paneWidth) else Modifier.fillMaxWidth())
                            .shadow(10.dp, RoundedCornerShape(28.dp))
                            .sheetDraggable(),
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PillButton(
                                LyricsBubbleIcon,
                                t("Lirik"),
                                selected = selectedTab == NavTab.Lyrics,
                                onClick = {
                                    if (showLyrics) {
                                        // Sudah di halaman lirik: ketuk lagi = kembali ke halaman pemutar (sama seperti tombol Kembali).
                                        showLyrics = false
                                        selectedTab = null
                                    } else {
                                        selectedTab = NavTab.Lyrics
                                        showLyrics = true
                                    }
                                },
                            )
                            PillButton(
                                Icons.Rounded.QueueMusic,
                                t("Antrean"),
                                selected = selectedTab == NavTab.Queue,
                                onClick = {
                                    selectedTab = NavTab.Queue
                                    if (showLyrics) {
                                        // Daftar pemutar sedang tidak tampil: lompat ke Antrean lebih dulu, baru kembali.
                                        // Sampul / seek / kontrol tidak terbang melintasi daftar yang sedang digulir.
                                        scope.launch {
                                            listState.scrollToItem(queueIndex)
                                            showLyrics = false
                                        }
                                    } else {
                                        scope.launch {
                                            if (smoothNav) listState.animateScrollToItem(queueIndex) else listState.scrollToItem(queueIndex)
                                        }
                                    }
                                },
                            )
                            PillButton(
                                IosIcons.Share,
                                t("Bagikan"),
                                // Aksi sekali ketuk, bukan halaman: tab yang aktif tidak berubah.
                                selected = false,
                                onClick = shareSong,
                            )
                        }
                    }
                }
                }
            }
        }
    }
    }
    if (videoFullscreen && videoHolder != null) {
        VideoFullscreen(
            vm = vm,
            holder = videoHolder,
            song = song,
            state = state,
            onClose = { videoFullscreen = false },
            onRetry = { videoRetry++ },
        )
    }
    // Poster dan Bagikan video digambar di lapisan atas jendela utama (bukan Dialog): jendela dialog tidak mau
    // menembus status bar dan bilah navigasi di sebagian HP. Isinya selalu versi terbaru lewat rememberUpdatedState.
    val pageOverlay = LocalPageOverlay.current
    val overlayActive = showPoster || showShareVideo
    val latestOverlay by androidx.compose.runtime.rememberUpdatedState<@Composable () -> Unit> {
        MaterialTheme(colorScheme = base, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
            OverlaySystemBars(darkBackground = base.background.luminance() < 0.5f)
            if (showPoster) {
                val posterState = remember { PosterState() }
                // Kembali memundurkan langkah dulu (editor -> Pilih lagu -> daftar Poster), baru menutup alur.
                BackHandler {
                    if (posterState.viewing != null) posterState.viewing = null
                    else if (posterState.step >= 0) posterState.step--
                    else showPoster = false
                }
                PosterPage(vm = vm, current = song, state = posterState, onClose = { showPoster = false })
            } else if (showShareVideo) {
                BackHandler { showShareVideo = false }
                ShareVideoPage(
                    vm = vm,
                    state = state,
                    song = song,
                    palette = palette,
                    useThumbnail = bgThumbnail,
                    textColor = shareTextColor,
                    panelColor = if (lyricsBg) null else lyricsPanelColor,
                    onClose = { showShareVideo = false },
                )
            }
        }
    }
    DisposableEffect(overlayActive) {
        if (overlayActive) pageOverlay?.value = { latestOverlay() }
        onDispose { if (overlayActive) pageOverlay?.value = null }
    }
}

private const val QUEUE_HEADER_INDEX = 5

/** Landscape: indeks judul "Antrean" bergeser satu karena sampul pindah ke kolom kiri (bukan item daftar). */
private const val QUEUE_HEADER_INDEX_LANDSCAPE = QUEUE_HEADER_INDEX - 1

/** Landscape: lebar kolom kiri (sampul / kontrol) sebagai pecahan lebar layar; sisanya kolom kanan (daftar / lirik). */
private const val LEFT_PANE = 0.46f

/** Tombol di bilah bawah layar pemutar. */
private enum class NavTab { Lyrics, Queue, Share }

// ------------------------------------------------------------------ latar

/**
 * Latar dari lagu: gradien warna cover + cover itu sendiri yang dikecilkan lalu dibentangkan
 * (efek blur yang jalan di semua versi Android), ditutup gradien gelap supaya teks tetap terbaca.
 */
@Composable
private fun NowPlayingBackdrop(thumbnail: String?, palette: SongPalette, showThumbnail: Boolean) {
    val context = LocalContext.current
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(palette.top, palette.bottom))),
        )
        Crossfade(targetState = if (showThumbnail) thumbnail else null, animationSpec = smoothSpec(tween(900)), label = "backdropArt") { url ->
            if (url != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(url).size(40).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Low,
                    alpha = 0.55f,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            palette.top.copy(alpha = 0.45f),
                            palette.bottom.copy(alpha = 0.92f),
                        ),
                    ),
                ),
        )
    }
}

// --------------------------------------------------------- halaman pemutar

/** Lagu YouTube dengan nama artis terisi bisa membuka halaman artis (lagu perangkat tidak). */
private fun canOpenArtist(song: SongItem): Boolean =
    song.artist.isNotBlank() && !song.videoId.startsWith(app.tunes.innertube.LOCAL_ID_PREFIX)

/** Beberapa artis ("A, B & C", "A feat. B", "A x B"): yang dibuka artis pertama. */
private fun leadArtist(artist: String): String =
    artist.split(Regex("""\s*(?:,|&|\bfeat\.?|\bft\.?|\bx\b)\s*""", RegexOption.IGNORE_CASE))
        .firstOrNull { it.isNotBlank() }?.trim() ?: artist

@Composable
private fun PlayerPage(
    sharedScope: androidx.compose.animation.SharedTransitionScope,
    visScope: androidx.compose.animation.AnimatedVisibilityScope,
    vm: MainViewModel,
    state: PlayerState,
    song: SongItem,
    liked: Boolean,
    onClose: () -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState,
    navBottom: androidx.compose.ui.unit.Dp,
    videoMode: Boolean,
    videoAvailable: Boolean,
    videoChecking: Boolean,
    onVideoMode: (Boolean) -> Unit,
    onVideoDisabled: () -> Unit,
    videoHolder: VideoHolder?,
    videoFullscreen: Boolean,
    onVideoFullscreen: () -> Unit,
    onVideoRetry: () -> Unit,
    onPoster: () -> Unit,
) {
    // Animasi smooth nyala: cover mengecil sedikit saat dijeda dan kembali penuh saat diputar. Mati: ukuran tetap.
    val smoothAnim = LocalSmoothAnim.current
    val coverScale = animateFloatAsState(
        targetValue = if (!smoothAnim || state.isPlaying) 1f else 0.92f,
        animationSpec = if (smoothAnim) androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 200f) else androidx.compose.animation.core.snap(),
        label = "coverScale",
    )
    // Menu halaman player: Timer tidur (tombol titik tiga di pojok kanan atas).
    val sleepState by vm.sleepTimer.collectAsStateWithLifecycle()
    val normalizeVolume by vm.normalizeVolume.collectAsStateWithLifecycle()
    val keepAwake by vm.keepScreenAwake.collectAsStateWithLifecycle()
    var showPlayerMenu by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var showClearQueue by remember { mutableStateOf(false) }
    var showQueueMenu by remember { mutableStateOf(false) }
    // Status unduhan lagu ini untuk tombol "Unduh" di menu Pemutaran.
    val playerContext = LocalContext.current
    val songDownloaded by remember(song.videoId) { vm.isDownloaded(song.videoId) }
        .collectAsStateWithLifecycle(initialValue = false)
    val allDownloadProgress by vm.downloadProgress.collectAsStateWithLifecycle()
    val allDownloadFailed by vm.downloadFailed.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()) {
    val landscape = isLandscape()
    val playerItems: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
        item {
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .playerStage(0.55f, 0.2f, -8f)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SmoothIconButton(onClick = onClose, modifier = Modifier.sharedEl("close", sharedScope, visScope)) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = t("Tutup"), tint = invertedIconColor() ?: LocalContentColor.current)
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    AudioVideoPill(
                        video = videoMode, enabled = videoAvailable, checking = videoChecking,
                        onChange = onVideoMode, onDisabledClick = onVideoDisabled,
                    )
                }
                SmoothIconButton(onClick = { showPlayerMenu = true }, modifier = Modifier.sharedEl("more", sharedScope, visScope)) {
                    Icon(Icons.Rounded.MoreHoriz, contentDescription = t("Pemutaran"), tint = invertedIconColor() ?: LocalContentColor.current)
                }
            }
        }

        // Portrait: sampul selebar layar di dalam daftar; mode Video: berubah mulus jadi video 16:9.
        if (!landscape) item {
            val showVideo = videoMode && videoHolder != null
            // Simpan holder terakhir selama animasi keluar (balik ke Audio): videoHolder sudah null saat itu.
            var lastHolder by remember { mutableStateOf<VideoHolder?>(null) }
            if (videoHolder != null) lastHolder = videoHolder
            val aspect by animateFloatAsState(if (showVideo) 16f / 9f else 1f, smoothSpec(tween(550)), label = "stageAspect")
            val sidePad by androidx.compose.animation.core.animateDpAsState(if (showVideo) 16.dp else 28.dp, smoothSpec(tween(550)), label = "stagePad")
            val corner by androidx.compose.animation.core.animateDpAsState(if (showVideo) 20.dp else 28.dp, smoothSpec(tween(550)), label = "stageCorner")
            // Saat sheet mengembang, sampul tumbuh dari sampul kecil pemutar mini; sudutnya ikut dari 12dp ke 28dp.
            val coverPose = LocalPlayerSheet.current?.pose(MorphSlot.COVER)
            val shape = if (coverPose != null && coverPose.t < 0.999f) RoundedCornerShape(((12f + 16f * coverPose.t) / coverPose.scale).dp)
            else RoundedCornerShape(corner)
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = sidePad, vertical = 16.dp)
                    .coverShared(sharedScope, visScope)
                    .aspectRatio(aspect)
                    .morphFromMini(MorphSlot.COVER)
                    .graphicsLayer {
                        scaleX = coverScale.value
                        scaleY = coverScale.value
                    }
            ) {
                // Tata letak (kotak 16:9 di mode Video) tidak berubah selama gerak ke/dari pemutar mini. Yang tampil
                // dipotong jadi persegi (sampul) di awal gerak lalu melebar ke 16:9 di akhir, dan video memudar
                // lebih dulu, jadi yang masuk ke pemutar mini selalu sampul persegi, bukan frame video.
                val morphSheet = LocalPlayerSheet.current
                Box(
                    Modifier
                        .layout { measurable, c ->
                            val t = morphSheet?.pose(MorphSlot.COVER)?.t ?: 1f
                            val h = (c.maxWidth + (c.maxHeight - c.maxWidth) * t).roundToInt()
                            val p = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(c.maxWidth, h))
                            layout(c.maxWidth, c.maxHeight) { p.place(0, 0) }
                        }
                        .shadow(14.dp, shape)
                        .clip(shape),
                ) {
                    Artwork(url = song.thumbnail, modifier = Modifier.fillMaxSize(), shape = shape)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showVideo,
                        enter = smoothEnter(fadeIn(tween(450))),
                        exit = smoothExit(fadeOut(tween(300))),
                    ) {
                        lastHolder?.let { h ->
                            VideoStage(
                                vm = vm,
                                holder = h,
                                isPlaying = state.isPlaying,
                                surfaceEnabled = !videoFullscreen,
                                onFullscreen = onVideoFullscreen,
                                onRetry = onVideoRetry,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { alpha = (((morphSheet?.e() ?: 1f) - 0.75f) / 0.2f).coerceIn(0f, 1f) },
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        song.title,
                        modifier = Modifier.morphFromMini(MorphSlot.TITLE).sharedText("title", sharedScope, visScope),
                        style = MaterialTheme.typography.headlineSmall.copy(textMotion = androidx.compose.ui.text.style.TextMotion.Animated),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        song.artist,
                        style = MaterialTheme.typography.bodyLarge.copy(textMotion = androidx.compose.ui.text.style.TextMotion.Animated),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        // Ketuk nama artis: tutup pemutar dan buka halaman artisnya.
                        // Nama artis tidak ikut bergerak atau berubah ukuran: hanya memudar di tempatnya, setelah judul hampir sampai.
                        modifier = Modifier.playerFade(ARTIST_FADE_START, ARTIST_FADE_LEN).sharedText("artist", sharedScope, visScope).softClickable(pressedScale = 0.98f, enabled = canOpenArtist(song)) {
                            vm.openArtist(leadArtist(song.artist))
                            onClose()
                        },
                    )
                }
                Box(Modifier.playerStage(0.55f, 0.2f)) {
                    SmoothIconButton(onClick = { vm.toggleLike(song) }, modifier = Modifier.sharedEl("like", sharedScope, visScope)) { LikedIcon(liked) }
                }
            }
        }

        item { Box(Modifier.playerStage(0.65f, 0.2f, 10f)) { SeekSection(vm, state, modifier = Modifier.sharedEl("seek", sharedScope, visScope)) } }
        item { ControlsRow(vm, state, Modifier.sharedEl("controls", sharedScope, visScope)) }
        // Volume perangkat: tepat di bawah tombol kontrol, selebar slider durasi tapi lebih sempit
        // di kiri-kanan supaya terbaca sebagai kontrol sekunder.
        item {
            val inv = invertedIconColor()
            if (inv != null) {
                DeviceVolumeSlider(Modifier.playerStage(0.8f).padding(start = 36.dp, end = 36.dp, top = 20.dp), tint = inv, accent = inv, solid = true)
            } else {
                DeviceVolumeSlider(Modifier.playerStage(0.8f).padding(start = 36.dp, end = 36.dp, top = 20.dp))
            }
        }

        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    // 16dp = tepi kiri/kanan sampul di baris lagu di bawahnya, supaya satu garis lurus.
                    .playerStage(0.8f)
                    .padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(t("Antrean"), style = MaterialTheme.typography.titleMedium)
                    Text(
                        t("%d lagu", state.queue.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // Menu antrean: titik tiga horizontal (beda dari titik tiga vertikal di tiap lagu), isinya Simpan dan Bersihkan.
                if (state.queue.isNotEmpty()) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .softClickable(pressedScale = 0.98f, shape = CircleShape) { showQueueMenu = true }
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.MoreHoriz, contentDescription = t("Menu antrean"), modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // Kunci = id lagu + urutan kemunculannya (bukan indeks), supaya baris yang dihapus atau dipindah bisa bergeser halus.
        val queueKeys = run {
            val seen = HashMap<String, Int>()
            state.queue.map { q -> val n = seen[q.videoId] ?: 0; seen[q.videoId] = n + 1; "${q.videoId}#$n" }
        }
        itemsIndexed(state.queue, key = { index, _ -> queueKeys[index] }) { index, s ->
            SongRow(
                modifier = smoothItem().playerStage(0.8f),
                song = s,
                isCurrent = index == state.currentIndex,
                highlightCurrent = true,
                onClick = { vm.skipTo(index) },
                menu = { dismiss ->
                    QueueMenu(vm, song = s, index = index, current = state.currentIndex, size = state.queue.size, dismiss = dismiss)
                },
            )
        }
    }
    if (landscape) {
        // Landscape: sampul di kiri (sebesar yang muat di tinggi layar), daftar kontrol & antrean di kanan.
        Row(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(
                Modifier
                    .weight(LEFT_PANE)
                    .fillMaxHeight()
                    .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 92.dp + navBottom),
                contentAlignment = Alignment.Center,
            ) {
                if (videoMode && videoHolder != null) {
                    VideoStage(
                        vm = vm,
                        holder = videoHolder,
                        isPlaying = state.isPlaying,
                        surfaceEnabled = !videoFullscreen,
                        onFullscreen = onVideoFullscreen,
                        onRetry = onVideoRetry,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .shadow(14.dp, RoundedCornerShape(20.dp))
                            .clip(RoundedCornerShape(20.dp)),
                    )
                } else {
                    Artwork(
                        url = song.thumbnail,
                        modifier = Modifier
                            .playerStage(0.1f, 0.4f)
                            .aspectRatio(1f)
                            .graphicsLayer {
                                scaleX = coverScale.value
                                scaleY = coverScale.value
                            }
                            .shadow(14.dp, RoundedCornerShape(28.dp)),
                        shape = RoundedCornerShape(28.dp),
                    )
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f - LEFT_PANE).fillMaxHeight(),
                contentPadding = PaddingValues(start = 4.dp, end = 8.dp, bottom = 24.dp + navBottom),
                content = playerItems,
            )
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 104.dp + navBottom),
            content = playerItems,
        )
    }
    if (showPlayerMenu) {
        PlayerMenuSheet(
            sleep = sleepState,
            onOpenSleepTimer = {
                showPlayerMenu = false
                showSleepSheet = true
            },
            downloaded = songDownloaded,
            downloadProgress = allDownloadProgress[song.videoId],
            downloadFailed = song.videoId in allDownloadFailed,
            isLocal = song.isLocal,
            onStartRadio = {
                showPlayerMenu = false
                // Kabar "Memulai radio ..." sudah dikirim ViewModel (bilah pesan Olyuno); jangan dobel dengan Toast.
                vm.startRadio(song)
            },
            onAddToPlaylist = {
                showPlayerMenu = false
                vm.openPlaylistPicker(listOf(song))
            },
            onPoster = {
                showPlayerMenu = false
                onPoster()
            },
            onOpenAi = {
                showPlayerMenu = false
                vm.requestLyricsAnalysis(song)
            },
            onDownload = {
                showPlayerMenu = false
                // Kabar "Mengunduh ..." sudah dikirim ViewModel (bilah pesan Olyuno di atas); jangan dobel dengan Toast.
                vm.download(song)
            },
            normalizeVolume = normalizeVolume,
            onNormalizeVolumeChange = vm::setNormalizeVolume,
            keepAwake = keepAwake,
            onKeepAwakeChange = vm::setKeepScreenAwake,
            onDismiss = { showPlayerMenu = false },
        )
    }
    if (showQueueMenu) {
        IosSheet(onDismiss = { showQueueMenu = false }) { dismiss ->
            IosCard {
                SheetMenuHeader(title = t("Antrean"), subtitle = t("%d lagu", state.queue.size)) {
                    Box(
                        Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(sheetInk.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = sheetInk) }
                }
                SheetMenuItem(t("Simpan sebagai playlist"), Icons.Rounded.PlaylistAdd) {
                    vm.openPlaylistPicker(state.queue); dismiss()
                }
                if (state.currentIndex in 0 until state.queue.lastIndex) {
                    SheetMenuItem(t("Bersihkan antrean"), IosIcons.Delete, destructive = true) {
                        showClearQueue = true; dismiss()
                    }
                }
            }
        }
    }
    if (showClearQueue) {
        ConfirmDeleteDialog(
            title = t("Bersihkan antrean?"),
            confirmText = t("Bersihkan"),
            message = t("Semua lagu setelah yang sedang diputar akan dihapus dari antrean."),
            onConfirm = {
                vm.clearUpcomingQueue()
                showClearQueue = false
            },
            onDismiss = { showClearQueue = false },
        )
    }
    if (showSleepSheet) {
        SleepTimerSheet(
            state = sleepState,
            onMinutes = vm::setSleepTimerMinutes,
            onTrackEnd = vm::setSleepTimerUntilTrackEnd,
            onCancel = vm::cancelSleepTimer,
            onDismiss = { showSleepSheet = false },
        )
    }
    }
}

// ------------------------------------------------------------ halaman lirik

@Composable
private fun LyricsPage(
    sharedScope: androidx.compose.animation.SharedTransitionScope,
    visScope: androidx.compose.animation.AnimatedVisibilityScope,
    vm: MainViewModel,
    state: PlayerState,
    song: SongItem,
    liked: Boolean,
    onClose: () -> Unit,
    navBottom: androidx.compose.ui.unit.Dp,
    immersive: Boolean,
    panelColor: Color?,
    onShareVideo: () -> Unit,
    onFullscreen: () -> Unit,
) {
    // Hanya dikoleksi saat halaman lirik tampil, jadi lirik baru diunduh ketika benar-benar dibuka.
    val lyrics by vm.lyrics.collectAsStateWithLifecycle()
    // Warna teks lirik (Pengaturan > Lirik): Ikuti sistem = putih seperti bawaan.
    val textMode by vm.lyricsTextMode.collectAsStateWithLifecycle()
    val textCustom by vm.lyricsTextCustom.collectAsStateWithLifecycle()
    val lyricsTextColor = when (textMode) {
        app.tunes.data.ColorMode.Dark -> Color.Black
        app.tunes.data.ColorMode.Custom -> Color(textCustom)
        else -> Color.White
    }
    // 1 = kontrol penuh tampil, 0 = layar penuh (hanya panah & handle sheet).
    val chrome by animateFloatAsState(if (immersive) 0f else 1f, smoothSpec(tween(300)), label = "lyricsChrome")
    val bottomGap by animateDpAsState(if (immersive) navBottom + 12.dp else 0.dp, smoothSpec(tween(300)), label = "lyricsGap")

    // Pilihan layanan lirik: teks "Lirik <layanan> ›" di bagian atas, ketuk untuk membuka sheet pilihan.
    val source by vm.lyricsSource.collectAsStateWithLifecycle()
    var showSourceSheet by remember { mutableStateOf(false) }
    // Ketersediaan lirik per layanan untuk lagu ini (true/false), diperiksa saat sheet dibuka.
    var availability by remember(song.videoId) {
        mutableStateOf<Map<app.tunes.lyrics.LyricsSource, app.tunes.lyrics.LyricsKind>>(emptyMap())
    }
    LaunchedEffect(showSourceSheet, song.videoId) {
        if (!showSourceSheet) return@LaunchedEffect
        kotlinx.coroutines.coroutineScope {
            listOf(
                app.tunes.lyrics.LyricsSource.Lrclib,
                app.tunes.lyrics.LyricsSource.BetterLyrics,
                app.tunes.lyrics.LyricsSource.LyricsPlus,
                app.tunes.lyrics.LyricsSource.BiniLyrics,
            ).forEach { src ->
                launch {
                    vm.lyricsKind(song, src)?.let { k -> availability = availability + (src to k) }
                }
            }
        }
    }
    // Menu titik tiga: muat ulang, salin, mengikuti per lirik, terjemahan, bagikan.
    var showMenuSheet by remember { mutableStateOf(false) }
    // Sheet "Bagikan": musik, lirik, atau video.
    var showShareSheet by remember { mutableStateOf(false) }
    // Cari lirik: sheet pencarian + permintaan gulir ke baris hasil yang dipilih.
    var showSearchSheet by remember { mutableStateOf(false) }
    var lyricsJump by remember(song.videoId) { mutableStateOf<LyricsJump?>(null) }
    // Status unduhan lagu ini untuk tombol "Unduh" di menu.
    val songDownloaded by remember(song.videoId) { vm.isDownloaded(song.videoId) }
        .collectAsStateWithLifecycle(initialValue = false)
    val allDownloadProgress by vm.downloadProgress.collectAsStateWithLifecycle()
    val allDownloadFailed by vm.downloadFailed.collectAsStateWithLifecycle()
    val followLine by vm.lyricsFollowLine.collectAsStateWithLifecycle()
    val lyricsOffset by vm.lyricsOffsetMs.collectAsStateWithLifecycle()
    val translateOn by vm.lyricsTranslate.collectAsStateWithLifecycle()
    val targetLang by vm.lyricsTargetLang.collectAsStateWithLifecycle()
    val translation by vm.lyricsTranslation.collectAsStateWithLifecycle()
    val translatedLines = (translation as? app.tunes.lyrics.TranslationState.Done)?.lines
    val romanizeOn by vm.lyricsRomanize.collectAsStateWithLifecycle()
    val romanization by vm.lyricsRomanization.collectAsStateWithLifecycle()
    val romanLines = (romanization as? app.tunes.lyrics.TranslationState.Done)?.lines
    // Ulang bagian lagu (hanya lirik tersinkron). Pilih baris -> Selesai -> bagian itu diulang lewat mesin loop
    // (PlayerConnection.AbLoop). Pilihan saat berulang disimpan di AbLoop supaya bertahan kalau halaman ditutup.
    val abLoop by vm.abLoop.collectAsStateWithLifecycle()
    val syncedLines = (lyrics as? app.tunes.lyrics.LyricsState.Ready)?.takeIf { it.synced }?.lines
    var picking by remember(song.videoId) { mutableStateOf(false) }
    var pickSel by remember(song.videoId) { mutableStateOf<IntRange?>(null) }
    val looping = abLoop.open && abLoop.active && abLoop.lineStart != null && abLoop.lineEnd != null
    val repeatActive = looping || picking
    val repeatSel: IntRange? = if (looping) abLoop.lineStart!!..abLoop.lineEnd!! else pickSel
    val lyricsOffsetNow = lyricsOffset
    // Rentang lagu (ms) untuk baris terpilih: awal = waktu baris pertama, akhir = awal baris berikutnya (null = akhir lagu).
    val rangeOf: (List<app.tunes.lyrics.LyricLine>, IntRange) -> Pair<Long, Long?> = { lines, r ->
        val off = lyricsOffsetNow.toLong()
        val start = ((lines.getOrNull(r.first)?.timeMs ?: 0L) - off).coerceAtLeast(0L)
        val end = lines.getOrNull(r.last + 1)?.timeMs?.let { it - off }
        start to end
    }
    val pausePlayer = { if (state.isPlaying) vm.togglePlay() }
    val exitRepeat = {
        picking = false
        pickSel = null
        vm.abClear()
    }
    // Lirik diganti (muat ulang / ganti layanan): indeks baris lama tidak berlaku lagi.
    var seenLines by remember { mutableStateOf(syncedLines) }
    LaunchedEffect(syncedLines) {
        if (seenLines != null && seenLines !== syncedLines) exitRepeat()
        seenLines = syncedLines
    }
    // Mode pilih. Ketuk baris: di luar pilihan = memperluas; tepi = menyusut; tengah = batal beserta semua
    // sesudahnya; satu-satunya baris = kosong.
    val tapLine: (Int) -> Unit = { i ->
        val cur = pickSel
        pickSel = when {
            cur == null -> i..i
            i < cur.first -> i..cur.last
            i > cur.last -> cur.first..i
            cur.first == cur.last -> null
            i == cur.first -> (cur.first + 1)..cur.last
            else -> cur.first..(i - 1)
        }
    }
    val startRepeat: () -> Unit = start@{
        val lines = syncedLines ?: return@start
        val r = pickSel ?: return@start
        val (st, en) = rangeOf(lines, r)
        vm.abSetRange(st, en, r.first, r.last)
        vm.seekTo(st)
        picking = false
        if (!state.isPlaying) vm.togglePlay()
    }
    // "Ubah": kembali memilih dengan pilihan yang sedang diulang.
    val editRepeat: () -> Unit = {
        pickSel = repeatSel
        picking = true
        vm.abClear()
        pausePlayer()
    }
    val readyNow = lyrics as? app.tunes.lyrics.LyricsState.Ready
    val onRepeatClick: () -> Unit = {
        when {
            repeatActive -> exitRepeat()
            readyNow == null -> TopMessages.show(t("Lagu ini belum punya lirik."))
            !readyNow.synced -> TopMessages.show(t("Hanya untuk lirik tersinkron."))
            else -> {
                picking = true
                pickSel = null
                pausePlayer()
            }
        }
    }
    val lyricsContext = LocalContext.current
    // Teks lirik (+ terjemahan) untuk disalin / dibagikan; null kalau lirik belum siap.
    val readyText = {
        (lyrics as? app.tunes.lyrics.LyricsState.Ready)
            ?.let { lyricsAsText(it.lines, translatedLines) }
            ?.takeIf { it.isNotBlank() }
    }
    val sourceName = (lyrics as? app.tunes.lyrics.LyricsState.Ready)?.source
        ?: source.label.takeIf { source != app.tunes.lyrics.LyricsSource.Auto }
    if (showMenuSheet) {
        LyricsMenuSheet(
            followLine = followLine,
            onFollowLineChange = vm::setLyricsFollowLine,
            translate = translateOn,
            onTranslateChange = vm::setLyricsTranslate,
            romanize = romanizeOn,
            onRomanizeChange = vm::setLyricsRomanize,
            targetLang = targetLang,
            onTargetLangChange = vm::setLyricsTargetLang,
            sourceLabel = sourceName ?: source.label,
            onOpenSource = {
                showMenuSheet = false
                showSourceSheet = true
            },
            offsetMs = lyricsOffset,
            onNudgeOffset = vm::nudgeLyricsOffset,
            onResetOffset = vm::resetLyricsOffset,
            onRefresh = {
                showMenuSheet = false
                vm.refreshLyrics()
            },
            onCopy = {
                showMenuSheet = false
                val text = readyText()
                if (text == null) {
                    TopMessages.show(t("Lirik belum tersedia."))
                } else {
                    copyLyrics(lyricsContext, text)
                }
            },
            onSearch = {
                showMenuSheet = false
                if (lyrics is app.tunes.lyrics.LyricsState.Ready) {
                    showSearchSheet = true
                } else {
                    TopMessages.show(t("Lirik belum tersedia."))
                }
            },
            onShare = {
                showMenuSheet = false
                showShareSheet = true
            },
            onDismiss = { showMenuSheet = false },
        )
    }
    if (showShareSheet) {
        ShareChoiceSheet(
            onShareMusic = {
                showShareSheet = false
                shareSongLink(lyricsContext, song.title, song.artist, song.videoId)
            },
            onShareLyrics = {
                showShareSheet = false
                val text = readyText()
                if (text == null) {
                    TopMessages.show(t("Lirik belum tersedia."))
                } else {
                    shareLyrics(lyricsContext, song.title, song.artist, text)
                }
            },
            onShareVideo = {
                showShareSheet = false
                onShareVideo()
            },
            onDismiss = { showShareSheet = false },
        )
    }
    if (showSearchSheet) {
        val ready = lyrics as? app.tunes.lyrics.LyricsState.Ready
        if (ready == null) {
            showSearchSheet = false
        } else {
            LyricsSearchSheet(
                lines = ready.lines,
                translations = translatedLines,
                synced = ready.synced,
                onPick = { index ->
                    showSearchSheet = false
                    val line = ready.lines.getOrNull(index)
                    // Hasil di luar bagian yang diulang: pengulangan dihentikan supaya barisnya bisa tampil.
                    if (repeatActive && repeatSel?.contains(index) != true) exitRepeat()
                    // Lirik tersinkron: lagu loncat ke baris itu (sama seperti mengetuk barisnya); polos: hanya digulir.
                    if (ready.synced && line != null && line.timeMs >= 0) vm.seekTo(line.timeMs)
                    if (!looping || repeatSel?.contains(index) != true) lyricsJump = LyricsJump(index, System.nanoTime())
                },
                onDismiss = { showSearchSheet = false },
            )
        }
    }
    if (showSourceSheet) {
        LyricsSourceSheet(
            current = source,
            availability = availability,
            onSelect = {
                vm.setLyricsSource(it)
                showSourceSheet = false
            },
            onDismiss = { showSourceSheet = false },
        )
    }

    // Potongan halaman lirik; portrait menyusunnya satu kolom, landscape dua kolom (kontrol kiri, lirik kanan).
    // Baris alat di atas garis durasi: sumber lirik di kiri, layar penuh dan ulang bagian di kanan.
    val toolRow: @Composable () -> Unit = {
        Row(
            Modifier
                .playerStage(0.65f, 0.2f)
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .padding(start = 12.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .softClickable(pressedScale = 0.98f, shape = RoundedCornerShape(50)) { showSourceSheet = true }
                    .clip(RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (sourceName != null) t("Lirik %s", sourceName) else t("Lirik"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    IosIcons.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.weight(1f))
            SmoothIconButton(onClick = onFullscreen) {
                Icon(Icons.Rounded.Fullscreen, contentDescription = t("Layar penuh"))
            }
            SmoothIconButton(
                onClick = onRepeatClick,
                modifier = Modifier.alpha(if (syncedLines != null) 1f else 0.4f),
            ) {
                Icon(Icons.Rounded.Repeat, contentDescription = t("Ulang bagian lagu"))
            }
        }
    }
    val headerBox: @Composable () -> Unit = {
        Box(
            Modifier
                .fillMaxWidth()
                .sheetDraggable(),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SmoothIconButton(onClick = onClose, modifier = Modifier.playerStage(0.55f, 0.2f).sharedEl("close", sharedScope, visScope)) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = t("Tutup"))
                }
                Artwork(song.thumbnail, Modifier.coverShared(sharedScope, visScope).size(44.dp).morphFromMini(MorphSlot.COVER_L).alpha(chrome), RoundedCornerShape(12.dp))
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                        .alpha(chrome),
                ) {
                    Text(
                        song.title,
                        modifier = Modifier.morphFromMini(MorphSlot.TITLE_L).sharedText("title", sharedScope, visScope),
                        style = MaterialTheme.typography.titleMedium.copy(textMotion = androidx.compose.ui.text.style.TextMotion.Animated),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        song.artist,
                        style = MaterialTheme.typography.bodySmall.copy(textMotion = androidx.compose.ui.text.style.TextMotion.Animated),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.playerFade(ARTIST_FADE_START, ARTIST_FADE_LEN).sharedText("artist", sharedScope, visScope).softClickable(pressedScale = 0.98f, enabled = !immersive && canOpenArtist(song)) {
                            vm.openArtist(leadArtist(song.artist))
                            onClose()
                        },
                    )
                }
                SmoothIconButton(
                    onClick = { vm.toggleLike(song) },
                    enabled = !immersive,
                    modifier = Modifier.playerStage(0.55f, 0.2f).sharedEl("like", sharedScope, visScope).alpha(chrome),
                ) { LikedIcon(liked) }
                SmoothIconButton(
                    onClick = { showMenuSheet = true },
                    enabled = !immersive,
                    modifier = Modifier.playerStage(0.55f, 0.2f).sharedEl("more", sharedScope, visScope).alpha(chrome),
                ) {
                    Icon(Icons.Rounded.MoreHoriz, contentDescription = t("Menu lirik"))
                }
            }
        }

    }
    // Status terjemahan: kapsul di atas layar (di bawah bilah status), tidak menggeser isi layar.
    // Pil gagal bisa ditutup dengan X (hanya untuk lagu ini); coba lagi mengembalikannya kalau masih gagal.
    var errorDismissedFor by remember { mutableStateOf<String?>(null) }
    val translationFailed = translation is app.tunes.lyrics.TranslationState.Error ||
        romanization is app.tunes.lyrics.TranslationState.Error
    // Pill "Menerjemahkan…" baru tampil kalau proses lebih dari 0,7 detik, jadi lagu yang sudah di-cache
    // atau berbahasa sama dengan tujuan tidak memunculkan apa pun.
    val loadingNow = translation is app.tunes.lyrics.TranslationState.Loading ||
        romanization is app.tunes.lyrics.TranslationState.Loading
    var loadingLate by remember { mutableStateOf(false) }
    LaunchedEffect(loadingNow, song.videoId) {
        if (loadingNow) {
            kotlinx.coroutines.delay(700)
            loadingLate = true
        } else {
            loadingLate = false
        }
    }
    val pillKind = when {
        loadingNow && loadingLate -> TranslationPillKind.Loading
        loadingNow -> null
        translationFailed && errorDismissedFor != song.videoId -> TranslationPillKind.Error
        else -> null
    }
    val lyricsBox: @Composable (Modifier) -> Unit = { mod ->
        Box(
            mod
                .playerStage(0.5f, 0.3f)
                .fillMaxWidth()
                // Panel warna hanya di sekitar area teks lirik, bukan seluruh layar.
                .then(
                    if (panelColor != null) {
                        Modifier
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(panelColor.copy(alpha = 0.92f))
                    } else Modifier,
                ),
        ) {
            // Daftar lirik (berat) baru disusun setelah dua frame pertama transisi, lalu memudar masuk, supaya gerak
            // sampul / kontrol di awal transisi tidak tersendat.
            val smoothReveal = LocalSmoothAnim.current
            var ready by remember { mutableStateOf(!smoothReveal) }
            if (!ready) {
                LaunchedEffect(Unit) {
                    androidx.compose.runtime.withFrameNanos { }
                    androidx.compose.runtime.withFrameNanos { }
                    ready = true
                }
            }
            val reveal by animateFloatAsState(if (ready) 1f else 0f, smoothSpec(tween(260)), label = "lyricsReveal")
            if (ready) LyricsView(
                state = lyrics,
                songKey = song.videoId,
                isPlaying = state.isPlaying,
                positionProvider = vm::positionNow,
                onSeek = vm::seekTo,
                onRetry = vm::retryLyrics,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = reveal },
                follow = followLine,
                translations = translatedLines,
                romanization = romanLines,
                textColor = lyricsTextColor,
                jump = lyricsJump,
                onJumpHandled = { lyricsJump = null },
                offsetMs = lyricsOffset.toLong(),
                repeat = if (picking && syncedLines != null) LyricsRepeatUi(pickSel, tapLine) else null,
                section = if (looping) repeatSel else null,
            )
        }

    }
    val controlsBlock: @Composable () -> Unit = {
        // Area bawah tidak bisa di-scroll, jadi geserannya langsung menarik sheet.
        // Disembunyikan saat layar penuh supaya lirik mengisi layar.
        AnimatedVisibility(
            visible = !immersive,
            enter = smoothEnter(fadeIn(tween(250)) + expandVertically(tween(300))),
            exit = smoothExit(fadeOut(tween(200)) + shrinkVertically(tween(300))),
        ) {
            Column(Modifier.sheetDraggable()) {
                if (repeatActive && syncedLines != null) {
                    val r = repeatSel
                    val range = r?.let { rangeOf(syncedLines, it) }
                    RepeatInfoRow(
                        lineCount = r?.let { it.last - it.first + 1 } ?: 0,
                        startMs = range?.first,
                        endMs = range?.let { it.second ?: state.durationMs },
                        looping = looping,
                        onDone = startRepeat,
                        onEdit = editRepeat,
                        onStop = exitRepeat,
                    )
                } else {
                    toolRow()
                }
                Box(Modifier.playerStage(0.65f, 0.2f, 10f)) { SeekSection(vm, state, segment = true, modifier = Modifier.sharedEl("seek", sharedScope, visScope)) }
                ControlsRow(vm, state, Modifier.sharedEl("controls", sharedScope, visScope))
                // Ruang untuk bilah tombol melayang (tinggi 68dp + jarak).
                Spacer(Modifier.height(navBottom + 12.dp + 68.dp + 8.dp))
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        if (isLandscape()) {
            Row(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                Column(Modifier.weight(LEFT_PANE).fillMaxHeight()) {
                    headerBox()
                    Spacer(Modifier.weight(1f))
                    controlsBlock()
                    Spacer(Modifier.height(bottomGap))
                }
                Column(Modifier.weight(1f - LEFT_PANE).fillMaxHeight()) {
                    lyricsBox(Modifier.weight(1f))
                    Spacer(Modifier.height(navBottom + 8.dp))
                }
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                headerBox()
                lyricsBox(Modifier.weight(1f))
                controlsBlock()
                Spacer(Modifier.height(bottomGap))
            }
        }
        TranslationStatusPill(
            kind = pillKind,
            onRetry = {
                errorDismissedFor = null
                vm.retryTranslation()
            },
            onDismiss = { errorDismissedFor = song.videoId },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 8.dp),
        )
    }
}

// ---------------------------------------------------------- bagian bersama

/**
 * Baris ringkas di atas garis durasi halaman lirik, menggantikan baris alat. Memilih: Batal, lalu Selesai.
 * Mengulang: Ubah dan Berhenti.
 */
@Composable
private fun RepeatInfoRow(
    lineCount: Int,
    startMs: Long?,
    endMs: Long?,
    looping: Boolean,
    onDone: () -> Unit,
    onEdit: () -> Unit,
    onStop: () -> Unit,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .padding(start = 24.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (startMs == null || endMs == null) {
                androidx.compose.ui.text.AnnotatedString(t("Pilih baris yang mau diulang"))
            } else {
                androidx.compose.ui.text.buildAnnotatedString {
                    pushStyle(androidx.compose.ui.text.SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold))
                    append(t("%d baris", lineCount))
                    pop()
                    append("  \u00B7  ${formatTime(startMs)} - ${formatTime(endMs)}")
                }
            },
            style = MaterialTheme.typography.bodySmall,
            color = muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        when {
            looping -> {
                RepeatAction(t("Ubah"), muted, onEdit)
                RepeatAction(t("Berhenti"), accent, onStop)
            }
            startMs == null -> RepeatAction(t("Batal"), accent, onStop)
            else -> {
                RepeatAction(t("Batal"), muted, onStop)
                RepeatAction(t("Selesai"), accent, onDone)
            }
        }
    }
}

@Composable
private fun RepeatAction(label: String, color: Color, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = color,
        modifier = Modifier
            .softClickable(pressedScale = 0.98f, shape = RoundedCornerShape(50), onClick = onClick)
            .clip(RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}

/**
 * [segment] = true (halaman lirik): saat bagian lagu diulang, garis durasi dan waktunya hanya mencakup bagian itu.
 * Di halaman pemutar biasa garis tetap penuh dan bagian yang diulang ditandai dengan dua penanda.
 */
@Composable
private fun SeekSection(vm: MainViewModel, state: PlayerState, segment: Boolean = false, modifier: Modifier = Modifier) {
    val position by vm.position.collectAsStateWithLifecycle()
    val abLoop by vm.abLoop.collectAsStateWithLifecycle()
    val inv = invertedIconColor()
    val accent = inv ?: MaterialTheme.colorScheme.primary
    val trackBase = inv ?: Color.White
    val segStart = abLoop.startMs.takeIf { segment && abLoop.open && abLoop.active }
    val segLen = if (segStart != null) abLoop.endMs!! - segStart else 0L
    // key(lagu): animasi dan posisi tertahan tidak terbawa ke lagu berikutnya.
    Box(modifier) { androidx.compose.runtime.key(state.current?.videoId) {
        SeekBar(
            positionMs = if (segStart != null) (position - segStart).coerceIn(0L, segLen) else position,
            durationMs = if (segStart != null) segLen else state.durationMs,
            isPlaying = state.isPlaying,
            accent = accent,
            trackBase = trackBase,
            baseTrackAlpha = if (inv != null) 0.35f else 0.24f,
            onSeek = { vm.seekTo(if (segStart != null) segStart + it else it) },
            loopStartMs = if (segment) null else abLoop.startMs.takeIf { abLoop.open },
            loopEndMs = if (segment) null else abLoop.endMs.takeIf { abLoop.open },
        )
    } }
}

@Composable
private fun ControlsRow(
    vm: MainViewModel,
    state: PlayerState,
    modifier: Modifier = Modifier,
) {
    // Warna tampilan Hitam = ikon putih, Putih = ikon hitam, Kustom = warna aksen; Ikuti sistem = bawaan (null).
    val inv = invertedIconColor()
    val base = inv ?: Color.White
    val active = inv ?: MaterialTheme.colorScheme.primary
    val inactive = base.copy(alpha = if (inv != null) 0.6f else 0.65f)
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.playerStage(0.75f, 0.2f)) {
        SmoothIconButton(onClick = vm::toggleShuffle) {
            Icon(
                Icons.Rounded.Shuffle,
                contentDescription = t("Acak"),
                tint = smoothTint(if (state.shuffle) active else inactive),
            )
        }
        }
        Box(Modifier.playerStage(0.75f, 0.2f, slideDp = 44f)) {
        SmoothIconButton(onClick = vm::previous) {
            Icon(IosIcons.SkipPrevious, contentDescription = t("Sebelumnya"), tint = base, modifier = Modifier.size(36.dp))
        }
        }
        // Tombol putar/jeda tanpa bulatan penuh; bulatan hanya tampak (memudar) saat ditekan, selain ripple bawaan.
        val playSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        val playPressed by playSource.collectIsPressedAsState()
        val pressGlow by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (playPressed) 0.22f else 0f,
            animationSpec = smoothSpec(androidx.compose.animation.core.tween(if (playPressed) 90 else 260)),
            label = "playPressGlow",
        )
        IconButton(
            onClick = vm::togglePlay,
            interactionSource = playSource,
            modifier = Modifier
                .size(72.dp)
                .morphFromMini(MorphSlot.PLAY)
                .pressScale(playSource, 0.92f)
                .background(base.copy(alpha = pressGlow), CircleShape),
        ) {
            PlayPauseIcon(state.isPlaying, Modifier.size(48.dp), tint = base)
        }
        Box(Modifier.playerStage(0.75f, 0.2f, slideDp = -44f)) {
        SmoothIconButton(onClick = vm::next, enabled = state.hasNext) {
            Icon(
                IosIcons.SkipNext,
                contentDescription = t("Berikutnya"),
                tint = if (state.hasNext) base else base.copy(alpha = 0.38f),
                modifier = Modifier.size(36.dp),
            )
        }
        }
        Box(Modifier.playerStage(0.75f, 0.2f)) {
        SmoothIconButton(onClick = vm::cycleRepeat) {
            val one = state.repeatMode == Player.REPEAT_MODE_ONE
            androidx.compose.animation.Crossfade(
                targetState = one,
                animationSpec = if (LocalSmoothAnim.current) androidx.compose.animation.core.tween(160) else androidx.compose.animation.core.snap(),
                label = "repeatIcon",
            ) { isOne ->
                Icon(
                    if (isOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = t("Ulangi"),
                    tint = smoothTint(if (state.repeatMode == Player.REPEAT_MODE_OFF) inactive else active),
                )
            }
        }
        }
    }
}

@Composable
private fun PillButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    /** Gerak tekan (mengecil lalu memantul) untuk semua tombol di bilah bawah: Lirik, Antrean, dan Bagikan. */
    pressAnimated: Boolean = true,
) {
    val inv = invertedIconColor()
    val container = if (selected) (if (inv != null) inv.copy(alpha = 0.16f) else MaterialTheme.colorScheme.secondaryContainer) else Color.Transparent
    val tint = if (inv != null) inv
    else if (selected) MaterialTheme.colorScheme.onSecondaryContainer
    else MaterialTheme.colorScheme.onSurfaceVariant
    val source = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(
        Modifier
            .width(72.dp)
            .height(48.dp)
            .then(if (pressAnimated) Modifier.pressScale(source, 0.9f) else Modifier)
            .clip(RoundedCornerShape(28.dp))
            .background(container)
            .clickable(
                interactionSource = source,
                indication = androidx.compose.foundation.LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
    }
}

/** Sampul layar pemutar dan header lirik: satu elemen yang berpindah ukuran dan posisi. */
@Composable
private fun Modifier.coverShared(
    sharedScope: androidx.compose.animation.SharedTransitionScope,
    visScope: androidx.compose.animation.AnimatedVisibilityScope,
): Modifier = sharedEl("player-cover", sharedScope, visScope)

private val sharedBoundsSpec = tween<androidx.compose.ui.geometry.Rect>(480, easing = androidx.compose.animation.core.CubicBezierEasing(0.22f, 0f, 0.1f, 1f))

/** Elemen yang sama persis di kedua halaman (ikon, sampul): berpindah tanpa berubah isi. */
@Composable
private fun Modifier.sharedEl(
    key: String,
    sharedScope: androidx.compose.animation.SharedTransitionScope,
    visScope: androidx.compose.animation.AnimatedVisibilityScope,
): Modifier {
    val smooth = LocalSmoothAnim.current
    return with(sharedScope) {
        this@sharedEl.sharedElement(
            rememberSharedContentState(key = key),
            visScope,
            boundsTransform = { _, _ -> if (smooth) sharedBoundsSpec else androidx.compose.animation.core.snap() },
        )
    }
}

/**
 * Teks yang ukurannya beda di tiap halaman: kotaknya berpindah dan teksnya diskalakan dari sisi kiri (bukan ditarik
 * melebar), dengan pertukaran tipis di awal supaya tidak terlihat dua salinan. `TextMotion.Animated` di stylenya
 * menjaga huruf tetap tajam saat diskalakan.
 */
@Composable
private fun Modifier.sharedText(
    key: String,
    sharedScope: androidx.compose.animation.SharedTransitionScope,
    visScope: androidx.compose.animation.AnimatedVisibilityScope,
): Modifier {
    val smooth = LocalSmoothAnim.current
    return with(sharedScope) {
        this@sharedText.sharedBounds(
            rememberSharedContentState(key = key),
            visScope,
            enter = fadeIn(tween(180, delayMillis = 90)),
            exit = fadeOut(tween(140)),
            boundsTransform = { _, _ -> if (smooth) sharedBoundsSpec else androidx.compose.animation.core.snap() },
            resizeMode = androidx.compose.animation.SharedTransitionScope.ResizeMode.ScaleToBounds(
                androidx.compose.ui.layout.ContentScale.FillWidth,
                androidx.compose.ui.Alignment.CenterStart,
            ),
        )
    }
}

// ------------------------------------------------------------- status bar

/** Layar pemutar selalu gelap, jadi ikon status/navigasi harus terang walau tema aplikasi terang. */
@Composable
private fun LightSystemBarIcons() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        if (window == null) {
            onDispose { }
        } else {
            val controller = WindowCompat.getInsetsController(window, view)
            val prevStatus = controller.isAppearanceLightStatusBars
            val prevNav = controller.isAppearanceLightNavigationBars
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
            onDispose {
                controller.isAppearanceLightStatusBars = prevStatus
                controller.isAppearanceLightNavigationBars = prevNav
            }
        }
    }
}
