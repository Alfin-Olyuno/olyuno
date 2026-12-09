package app.tunes.ui

import coil.imageLoader
import coil.request.ImageRequest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.tunes.MainViewModel
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import app.tunes.i18n.t

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OlyunoRoot(
    openPlayerRequest: Boolean = false,
    onOpenPlayerConsumed: () -> Unit = {},
    openSearchRequest: Boolean = false,
    onOpenSearchConsumed: () -> Unit = {},
    openInfoRequest: Boolean = false,
    onOpenInfoConsumed: () -> Unit = {},
    openAboutRequest: Boolean = false,
    onOpenAboutConsumed: () -> Unit = {},
    welcomeReady: Boolean = true,
    vm: MainViewModel = viewModel(),
) {
    val player by vm.player.collectAsStateWithLifecycle()
    val liked by vm.liked.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val downloads by vm.downloads.collectAsStateWithLifecycle()
    val deviceSongs by vm.deviceSongs.collectAsStateWithLifecycle()
    val downloadProgress by vm.downloadProgress.collectAsStateWithLifecycle()
    val downloadFailed by vm.downloadFailed.collectAsStateWithLifecycle()
    val downloadedCollections by vm.downloadedCollections.collectAsStateWithLifecycle()
    val mostPlayed by vm.mostPlayed.collectAsStateWithLifecycle()
    val currentLiked by vm.currentLiked.collectAsStateWithLifecycle()
    val openCollection by vm.openCollection.collectAsStateWithLifecycle()
    val collectionState by vm.collection.collectAsStateWithLifecycle()
    val account by vm.shownAccount.collectAsStateWithLifecycle()
    val hasCustomName = vm.customAccountName.collectAsStateWithLifecycle().value != null
    val hasCustomPhoto = vm.customAccountPhoto.collectAsStateWithLifecycle().value != null
    // Akun apa adanya (nama asli Google), untuk baris "Akun Google" di Profil Anda.
    val rawAccount by vm.account.collectAsStateWithLifecycle()
    val olyunoUser by vm.shownOlyunoUser.collectAsStateWithLifecycle()
    val autoSync by vm.autoSync.collectAsStateWithLifecycle()
    val historyEntries by vm.historyEntries.collectAsStateWithLifecycle()
    val eqState by vm.equalizer.collectAsStateWithLifecycle()
    // "Jaga layar tetap hidup" (menu lirik): layar tidak mati selama aplikasi terbuka.
    val keepAwake by vm.keepScreenAwake.collectAsStateWithLifecycle()
    val rootView = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(keepAwake, rootView) {
        rootView.keepScreenOn = keepAwake
        onDispose { rootView.keepScreenOn = false }
    }
    OfflineToastEffect()
    val infoRead by vm.infoReadIds.collectAsStateWithLifecycle()
    val infoMessages by vm.infoMessages.collectAsStateWithLifecycle()
    val infoUnread = infoMessages.count { it.id !in infoRead }
    // Ambil pengumuman terbaru dari server begitu aplikasi dibuka, lalu periksa lagi tiap menit selama aplikasi tampil.
    // Pengumuman baru langsung diberi notifikasi (pekerja latar belakang baru berjalan ~15 menit sekali).
    val infoLifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.LaunchedEffect(infoLifecycle) {
        infoLifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) {
                vm.refreshInfo(notify = true)
                delay(60_000L)
            }
        }
    }

    // Pengumuman baru atau yang dihapus admin masuk seketika lewat Realtime; cek tiap menit di atas jadi cadangan.
    androidx.compose.runtime.LaunchedEffect(infoLifecycle) {
        infoLifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) {
                runCatching { app.tunes.data.AppStatus.changes("announcements").collect { vm.refreshInfo(notify = true) } }
                delay(5_000L)
            }
        }
    }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    // Halaman penuh dari tab Koleksi: -1 tidak ada, 0 Terakhir dilihat, 1 Disukai.
    var libraryPage by rememberSaveable { mutableIntStateOf(-1) }
    // libraryPage 4 = daftar Playlist saya, 5 = isi satu playlist (id-nya di sini).
    var localPlaylistId by rememberSaveable { mutableLongStateOf(-1L) }
    // libraryPage 7 = daftar Playlist pintar, 8 = isi satu playlist pintar (id-nya di sini).
    var smartListId by rememberSaveable { mutableStateOf(SmartList.Top.id) }
    val localPlaylists by vm.localPlaylists.collectAsStateWithLifecycle()
    // Halaman penuh dari tab Anda: -1 tidak ada, 0 Ekualiser, 1 Riwayat lagu, 2 Informasi, 3 Pengaturan, 4 Tampilan, 11 Statistik (tombol Recap di dalamnya membuka Recap layar penuh), 14 Streak, 15 Cari lagu (suara), 16 Olyuno AI, 19 Profil Anda, 20 Ikon aplikasi, 21 Lencana.
    var andaPage by rememberSaveable { mutableIntStateOf(-1) }
    // Recap layar penuh, dibuka dari tombol Recap di halaman Statistik.
    var showRecap by rememberSaveable { mutableStateOf(false) }
    // Halaman Tentang Olyuno (andaPage == 12) bisa dibuka dari tab Anda atau Pengaturan; ini halaman tujuan saat kembali (-1 atau 3).
    var aboutBackTo by rememberSaveable { mutableIntStateOf(-1) }
    var aboutOpenUpdate by rememberSaveable { mutableStateOf(false) }
    // Halaman Profil Anda (andaPage == 19) bisa dibuka dari tab Anda atau Pengaturan; ini halaman tujuan saat kembali (-1 atau 3).
    var profileBackTo by rememberSaveable { mutableIntStateOf(-1) }
    var showLogin by rememberSaveable { mutableStateOf(false) }
    // Halaman "Akun" (perpustakaan akun YouTube Music), dibuka dari panah di "Mix untukmu" di Beranda.
    var accountPage by rememberSaveable { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    var showPlayer by rememberSaveable { mutableStateOf(false) }
    // Layar pemutar: progres 0..1 yang bisa ditarik dari pemutar mini mana pun (lihat PlayerSheet.kt).
    val sheetScope = rememberCoroutineScope()
    val playerSheet = remember { PlayerSheetState(sheetScope) }
    playerSheet.onSetOpen = { showPlayer = it }
    run {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val screenH = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp
        // 1:1 dengan jari: layar pemutar naik / turun sejauh jari bergeser (jarak penuh = tinggi layar).
        playerSheet.rangePx = with(density) { screenH.dp.toPx() }
    }
    // Dibuka dari luar app (kartu Dynamic Island, widget, notifikasi): pemutar dipasang langsung terbuka tanpa animasi,
    // supaya tidak ada animasi yang habis selagi jendela belum tergambar (layar tertinggal gelap tanpa pemutar).
    var openInstantly by remember { mutableStateOf(false) }
    LaunchedEffect(showPlayer) {
        if (showPlayer && openInstantly) playerSheet.jumpTo(true) else playerSheet.animateTo(showPlayer)
        openInstantly = false
    }
    // Siapkan warna dan latar sampul lagu yang sedang diputar sejak lagu berganti, supaya saat layar pemutar
    // dibuka warnanya sudah benar dari frame pertama (tidak berubah dari abu bawaan di tengah animasi).
    val warmThumb = player.current?.thumbnail
    LaunchedEffect(warmThumb) {
        if (warmThumb != null) {
            runCatching { PaletteExtractor.load(context, warmThumb) }
            // Permintaan sama dengan latar di NowPlayingScreen (ukuran 40), mengisi cache memori Coil.
            context.imageLoader.enqueue(ImageRequest.Builder(context).data(warmThumb).size(40).build())
        }
    }
    // Permintaan "Olyuno AI" dari menu lirik di layar pemutar: tutup pemutar, buka halamannya, mulai analisis.
    val analysisRequest by vm.lyricsAnalysisRequest.collectAsStateWithLifecycle()
    LaunchedEffect(analysisRequest) {
        analysisRequest?.let { song ->
            showPlayer = false
            andaPage = 16
            vm.askAboutPlayingSong(song)
            vm.consumeLyricsAnalysisRequest()
        }
    }
    val topMessage = remember { TopMessageState() }
    // Masuk akun Olyuno dengan Google.
    // 0 = diam, 1 = pemilih akun terbuka, 2 = menghubungkan ke Olyuno (dipakai baris login di tab Anda).
    var olyunoPhase by remember { mutableStateOf(0) }
    fun signInOlyunoWith() {
        if (olyunoPhase != 0) return
        val activity = context.findActivity() ?: return
        olyunoPhase = 1
        vm.signInOlyuno(activity, onPicked = { olyunoPhase = 2 }) { outcome ->
            olyunoPhase = 0
            when (outcome) {
                app.tunes.data.SignInOutcome.Success -> {
                    val first = vm.shownOlyunoUser.value?.name?.trim()?.substringBefore(' ').orEmpty()
                    topMessage.show(if (first.isBlank()) t("Berhasil masuk.") else t("Halo, %s.", first))
                }
                app.tunes.data.SignInOutcome.Cancelled -> Unit
                app.tunes.data.SignInOutcome.NoAccount -> topMessage.show(t("Tidak ada akun Google di perangkat ini."))
                app.tunes.data.SignInOutcome.Offline -> topMessage.show(t("Tidak ada koneksi, coba lagi."))
                app.tunes.data.SignInOutcome.Failed -> topMessage.show(t("Gagal masuk, coba lagi."))
            }
        }
    }
    val currentId = player.current?.videoId

    // Dari ketukan notifikasi: buka layar pemutar begitu lagu sudah terhubung.
    // Dari kartu Dynamic Island / widget, aplikasi baru kembali dari latar: animasi buka harus dimulai setelah
    // aplikasi benar-benar tampil (RESUMED) dan satu frame tergambar. Kalau dimulai lebih awal, animasinya habis
    // selagi jendela belum tergambar dan layar tertinggal gelap tanpa pemutar sampai disentuh.
    val openView = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(openPlayerRequest, currentId) {
        if (openPlayerRequest && currentId != null) {
            infoLifecycle.currentStateFlow.first { it.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) }
            androidx.compose.runtime.withFrameNanos { }
            delay(80)
            openInstantly = true
            showPlayer = true
            // Dorong gambar ulang berkali-kali (~0,8 detik) sampai jendela benar-benar tergambar, tanpa menunggu sentuhan.
            repeat(16) {
                openView.invalidate()
                openView.postInvalidateOnAnimation()
                delay(50)
            }
            onOpenPlayerConsumed()
        }
    }
    // Pintasan ikon "Cari": tutup halaman yang terbuka, lalu ke tab Cari.
    // Tombol di keadaan kosong (Cari lagu, Mulai memutar, Jelajahi lagu): tutup halaman yang terbuka, lalu ke tab tujuan.
    val goTab: (Int) -> Unit = { target ->
        showPlayer = false
        libraryPage = -1
        andaPage = -1
        showLogin = false
        accountPage = false
        vm.closeCollection()
        tab = target
    }
    LaunchedEffect(openSearchRequest) {
        if (openSearchRequest) {
            goTab(1)
            onOpenSearchConsumed()
        }
    }
    // Ketukan notifikasi versi baru: tutup halaman yang terbuka, lalu buka Tentang Olyuno.
    LaunchedEffect(openAboutRequest) {
        if (openAboutRequest) {
            showPlayer = false
            libraryPage = -1
            showLogin = false
            accountPage = false
            vm.closeCollection()
            aboutBackTo = -1
            aboutOpenUpdate = true
            andaPage = 12
            onOpenAboutConsumed()
        }
    }
    // Ketukan notifikasi pengumuman: tutup halaman yang terbuka, lalu buka halaman Informasi.
    LaunchedEffect(openInfoRequest) {
        if (openInfoRequest) {
            showPlayer = false
            libraryPage = -1
            showLogin = false
            accountPage = false
            vm.closeCollection()
            andaPage = 2
            onOpenInfoConsumed()
        }
    }
    // Permintaan basi (tidak ada lagu) dibuang supaya tidak membuka pemutar belakangan.
    LaunchedEffect(openPlayerRequest) {
        if (openPlayerRequest) {
            delay(3_000)
            onOpenPlayerConsumed()
        }
    }

    // Cadangan: pemilih file bawaan Android (tanpa izin penyimpanan).
    var showLogoutConfirm by rememberSaveable { mutableStateOf(false) }
    var showOlyunoSignOutConfirm by rememberSaveable { mutableStateOf(false) }
    var logoutAfterExport by rememberSaveable { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val thenLogout = logoutAfterExport
        logoutAfterExport = false
        if (uri != null) {
            // Keluar hanya setelah cadangan benar-benar tersimpan; kalau gagal, tetap masuk.
            vm.exportTo(uri) { ok -> if (ok && thenLogout) { vm.logout(); andaPage = -1 } }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) vm.importFrom(uri) }

    // Pesan dari sinkron akun (mis. sesi habis).
    LaunchedEffect(Unit) {
        vm.messages.collect { topMessage.show(it) }
    }
    // Pesan dari halaman dan dialog (dulu Toast sistem).
    LaunchedEffect(Unit) {
        TopMessages.flow.collect { topMessage.show(it) }
    }

    // Buka "Terakhir dilihat": muat ulang riwayat dari akun (kalau sudah masuk).
    LaunchedEffect(libraryPage) {
        if (libraryPage == 0) vm.refreshRecent()
    }

    // Keluar akun: halaman Akun ditutup.
    LaunchedEffect(account) {
        if (account == null) {
            accountPage = false
            // Profil Anda hanya ada saat masuk (mis. sesi habis): tutup.
            if (andaPage == 19) andaPage = profileBackTo
        }
    }

    // Tutup layar pemutar kalau tidak ada lagu lagi.
    LaunchedEffect(currentId) {
        if (currentId == null) showPlayer = false
    }

    // Error sesaat (saat auto-retry di service) diabaikan; baru tampil kalau bertahan 1,5 detik.
    LaunchedEffect(player.error) {
        val message = player.error
        if (message != null) {
            delay(1_500)
            topMessage.show(message)
        }
    }

    // Gaya Kaca: isi halaman direkam supaya bilah di bawahnya bisa menampilkannya dengan blur.
    val backdrop = rememberGlassBackdrop()
    val barsCollapse = rememberBarsCollapse()
    // Pindah tab: bilah kembali membesar.
    LaunchedEffect(tab) { barsCollapse.expand() }
    val glass = LocalGlass.current.let { remember(it.enabled, backdrop) { GlassConfig(it.enabled, backdrop) } }

    // Tab dasar tertutup kalau ada halaman penuh di atasnya: bergeser tipis + meredup, dan tidak menerima sentuhan.
    val baseCovered = openCollection != null || libraryPage >= 0 || andaPage >= 0 || showLogin || accountPage
    // Halaman penuh pertama baru dibuka dari tab dasar: pemutar mini di halaman itu meluncur turun dari posisi di atas bilah tab.
    val prevCovered = remember { booleanArrayOf(baseCovered) }
    val miniFromTabs = baseCovered && !prevCovered[0] && !barsCollapse.collapsed
    androidx.compose.runtime.SideEffect { prevCovered[0] = baseCovered }

    // Latar akar berwarna sama dengan latar halaman: celah di tepi saat halaman bergeser tidak menampakkan jendela.
    val highRefresh by vm.highRefresh.collectAsStateWithLifecycle()
    val highRefreshBoost = rememberHighRefreshBoost()
    // Hanya State-nya yang dibagikan (tidak dibaca di sini), jadi tick posisi tidak merekomposisi akar.
    val positionState = vm.position.collectAsStateWithLifecycle()
    // Halaman layar penuh dari layar pemutar (Poster, Bagikan video), digambar di bawah.
    val pageOverlay = remember { androidx.compose.runtime.mutableStateOf<(@androidx.compose.runtime.Composable () -> Unit)?>(null) }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalPageOverlay provides pageOverlay,
        LocalPlayerSheet provides playerSheet,
        LocalMiniFromTabs provides miniFromTabs,
        LocalPlayerPosition provides positionState,
    ) {
    Box(Modifier.fillMaxSize().pageBackdrop().highRefreshTouch(highRefreshBoost, highRefresh)) {
        // Landscape: sisi kiri/kanan menjauhi lekuk kamera & bilah navigasi sisi; di portrait tidak ada efeknya.
        Box(Modifier.fillMaxSize().safeHorizontalPadding()) {
        HighRefreshKeeper(enabled = highRefresh, boost = highRefreshBoost)
        androidx.compose.runtime.CompositionLocalProvider(LocalGlass provides glass) {
        Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            bottomBar = {
                // Bilah bawah melayang; mengecil jadi bulatan di kanan bawah saat isi di-scroll ke bawah.
                FloatingBars(
                    modifier = Modifier.navigationBarsPadding(),
                    pageOpen = baseCovered,
                    player = player,
                    collapsed = barsCollapse.collapsed,
                    selectedTab = tab,
                    tabs = listOf(
                        Icons.Rounded.Home to t("Beranda"),
                        IosIcons.Search to t("Cari"),
                        Icons.Rounded.LibraryMusic to t("Koleksi"),
                        Icons.Rounded.Person to t("Anda"),
                    ),
                    infoUnread = infoUnread,
                    onTab = { tab = it },
                    onExpand = barsCollapse::expand,
                    onOpenPlayer = { showPlayer = true },
                    onToggle = vm::togglePlay,
                    onNext = vm::next,
                    onPrevious = vm::previousItem,
                    onSeek = vm::seekTo,
                )
            },
        ) { padding ->
            // Isi menjangkau sampai ke belakang mini player & bilah navigasi (latar di situ transparan);
            // ruang bawahnya diberikan lewat LocalBottomInset supaya ujung daftar tetap bisa terbaca.
            // Isi tab memanjang sampai ke belakang status bar (tanpa padding atas) supaya blur atas-layar
            // menampakkan isi yang digulir; ruang atasnya diberikan lewat LocalTabTopInset.
            Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .nestedScroll(barsCollapse)
                    // Blur atas-layar digambar di dalam container isi ini (satu pass), jadi tidak bisa tidak sinkron.
                    .topBlurSource(solid = (statusBarHeight() - 2.dp).coerceAtLeast(0.dp)),
            ) {
              androidx.compose.runtime.CompositionLocalProvider(
                LocalBottomInset provides padding.calculateBottomPadding(),
                LocalTabTopInset provides padding.calculateTopPadding(),
              ) {
                TabEnter(tab) {
                when (tab) {
                    0 -> HomeScreen(vm, mostPlayed, currentId, onOpenLiked = { libraryPage = 1 }, onOpenAccount = { accountPage = true }, onOpenStreak = { andaPage = 14 }, onOpenAi = { prompt ->
                        // Saran dari Beranda: obrolan baru yang langsung mengirim pertanyaannya; null = halaman kosong.
                        // Ketukan ganda cepat tidak membuat obrolan kedua.
                        if (andaPage != 16) {
                            if (prompt != null) {
                                vm.newChat()
                                vm.sendMessage(prompt)
                            }
                            andaPage = 16
                        }
                    })
                    1 -> SearchScreen(vm, currentId)
                    2 -> CollectionHomeScreen(
                        onOpenRecent = { libraryPage = 0 },
                        onOpenLiked = { libraryPage = 1 },
                        onOpenDownloads = { libraryPage = 2 },
                        onOpenDeviceSongs = { libraryPage = 3 },
                        onOpenPlaylists = { libraryPage = 4 },
                        onOpenFollowed = { libraryPage = 6 },
                        onOpenSmart = { libraryPage = 7 },
                    )
                    else -> AndaScreen(
                        olyunoUser = olyunoUser,
                        olyunoPhase = olyunoPhase,
                        onOlyunoSignIn = { signInOlyunoWith() },
                        onOlyunoSignOut = { showOlyunoSignOutConfirm = true },
                        onOpenOlyunoProfile = { andaPage = 20 },
                        account = account,
                        onOpenProfile = {
                            profileBackTo = -1
                            andaPage = 19
                        },
                        onLogin = { showLogin = true },
                        onLogout = { showLogoutConfirm = true },
                        onExport = {
                            val day = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
                            exportLauncher.launch("olyuno-cadangan-$day.json")
                        },
                        onImport = { importLauncher.launch(arrayOf("*/*")) },
                        onOpenEqualizer = { andaPage = 0 },
                        onOpenFindSong = { andaPage = 15 },
                        onOpenLyricsAnalysis = { andaPage = 16 },
                        onOpenHistory = { andaPage = 1 },
                        onOpenStats = { andaPage = 11 },
                        onOpenStreak = { andaPage = 14 },
                        onOpenBadges = { andaPage = 21 },
                        onOpenInfo = { andaPage = 2 },
                        onOpenSettings = { andaPage = 3 },
                        onOpenAbout = {
                            aboutBackTo = -1
                            andaPage = 12
                        },
                        infoUnread = infoUnread,
                    )
                }
                }
              }
            }
            TopScreenBlur(modifier = Modifier.align(androidx.compose.ui.Alignment.TopCenter))
            // Tombol muat ulang di atas kanan pemutar mini (hanya Beranda & Cari): turun hilang saat scroll ke bawah, naik lagi saat scroll ke atas.
            RefreshFab(
                visible = (tab == 0 || tab == 1) && !barsCollapse.collapsed && !baseCovered,
                bottomInset = padding.calculateBottomPadding(),
                onClick = { if (tab == 0) vm.refreshHome() else vm.refreshSearch() },
                modifier = Modifier.align(androidx.compose.ui.Alignment.BottomEnd),
            )
            // Tombol mikrofon tepat di atas tombol muat ulang: membuka halaman Cari lagu (sama dengan menu di tab Anda).
            RefreshFab(
                visible = (tab == 0 || tab == 1) && !barsCollapse.collapsed && !baseCovered,
                bottomInset = padding.calculateBottomPadding(),
                onClick = { andaPage = 15 },
                icon = Icons.Rounded.Mic,
                description = t("Kenali musik"),
                slot = 1,
                modifier = Modifier.align(androidx.compose.ui.Alignment.BottomEnd),
            )
            }
        }
        // Penghalang sentuhan: selama halaman penuh terbuka, tab di belakangnya tidak bisa terketuk.
        if (baseCovered) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                            }
                        }
                    },
            )
        }
        }
        }

        val heldLibraryPage = remember { mutableIntStateOf(0) }
        if (libraryPage >= 0) heldLibraryPage.intValue = libraryPage

        // Akun: tertutup saat halaman artis / album / playlist dibuka dari daftarnya, atau halaman Disukai dibuka dari baris Disukai.
        PageTransition(visible = accountPage, covered = openCollection != null || libraryPage >= 0) {
            AccountPage(
                vm = vm,
                player = player,
                onBack = { accountPage = false },
                onOpenLiked = { libraryPage = 1 },
                onOpenPlayer = { showPlayer = true },
            )
        }

        PageTransition(visible = libraryPage in 0..1) {
            SongListPage(
                title = if (heldLibraryPage.intValue == 0) t("Terakhir dilihat") else t("Disukai"),
                songs = if (heldLibraryPage.intValue == 0) recent else liked,
                empty = if (heldLibraryPage.intValue == 0) EmptyKind.History else EmptyKind.Liked,
                onGoTab = goTab,
                vm = vm,
                player = player,
                currentId = currentId,
                onBack = { libraryPage = -1 },
                onOpenPlayer = { showPlayer = true },
                sortKey = if (heldLibraryPage.intValue == 0) "recent" else "liked",
                defaultSortLabel = if (heldLibraryPage.intValue == 0) t("Terakhir dilihat") else t("Terakhir disukai"),
            )
        }

        PageTransition(visible = libraryPage == 2, covered = openCollection != null) {
            DownloadsPage(
                vm = vm,
                entries = downloads,
                collections = downloadedCollections,
                progress = downloadProgress,
                failed = downloadFailed,
                player = player,
                currentId = currentId,
                onBack = { libraryPage = -1 },
                onOpenPlayer = { showPlayer = true },
                onGoTab = goTab,
            )
        }

        PageTransition(visible = libraryPage == 4 || libraryPage == 5, covered = libraryPage == 5 || openCollection != null) {
            // Daftar tetap ada di belakang isi playlist, jadi "kembali" dari isi memperlihatkannya tanpa memuat ulang.
            LocalPlaylistsPage(
                vm = vm,
                playlists = localPlaylists,
                player = player,
                onBack = { libraryPage = -1 },
                onOpen = {
                    localPlaylistId = it
                    libraryPage = 5
                },
                onOpenPlayer = { showPlayer = true },
            )
        }

        PageTransition(visible = libraryPage == 5, covered = openCollection != null) {
            LocalPlaylistDetailPage(
                vm = vm,
                playlist = localPlaylists.firstOrNull { it.id == localPlaylistId },
                player = player,
                currentId = currentId,
                onBack = { libraryPage = 4 },
                onOpenPlayer = { showPlayer = true },
            )
        }

        PageTransition(visible = libraryPage == 7 || libraryPage == 8, covered = libraryPage == 8 || openCollection != null) {
            // Daftar tetap ada di belakang isi, jadi "kembali" dari isi memperlihatkannya tanpa memuat ulang.
            SmartListsPage(
                vm = vm,
                player = player,
                onBack = { libraryPage = -1 },
                onOpen = {
                    smartListId = it.id
                    libraryPage = 8
                },
                onOpenPlayer = { showPlayer = true },
            )
        }

        PageTransition(visible = libraryPage == 8, covered = openCollection != null) {
            SmartListDetailPage(
                list = SmartList.fromId(smartListId),
                vm = vm,
                player = player,
                currentId = currentId,
                onBack = { libraryPage = 7 },
                onOpenPlayer = { showPlayer = true },
            )
        }

        PageTransition(visible = libraryPage == 6, covered = openCollection != null) {
            FollowedArtistsPage(
                vm = vm,
                player = player,
                onBack = { libraryPage = -1 },
                onOpenPlayer = { showPlayer = true },
                onGoTab = goTab,
            )
        }

        PageTransition(visible = libraryPage == 3) {
            DeviceSongsPage(
                vm = vm,
                state = deviceSongs,
                player = player,
                currentId = currentId,
                onBack = { libraryPage = -1 },
                onOpenPlayer = { showPlayer = true },
            )
        }

        PageTransition(visible = andaPage == 0) {
            EqualizerPage(
                vm = vm,
                state = eqState,
                player = player,
                onBack = { andaPage = -1 },
                onOpenPlayer = { showPlayer = true },
            )
        }
        PageTransition(visible = andaPage == 16) {
            LyricsAnalysisPage(
                vm = vm,
                player = player,
                onBack = {
                    andaPage = -1
                    vm.newChat()
                },
                onOpenPlayer = { showPlayer = true },
            )
        }
        PageTransition(visible = andaPage == 15) {
            SongFinderPage(
                vm = vm,
                player = player,
                currentId = currentId,
                onBack = {
                    andaPage = -1
                    vm.clearFind()
                    vm.clearRecognize()
                },
                onOpenPlayer = { showPlayer = true },
            )
        }
        PageTransition(visible = andaPage == 1) {
            SongHistoryPage(
                vm = vm,
                entries = historyEntries,
                player = player,
                onBack = { andaPage = -1 },
                onOpenPlayer = { showPlayer = true },
                onGoTab = goTab,
            )
        }

        // Statistik: tertutup saat halaman album / playlist / artis dibuka dari daftarnya.
        PageTransition(visible = andaPage == 11, covered = openCollection != null) {
            StatisticsPage(
                vm = vm,
                player = player,
                currentId = currentId,
                onBack = { andaPage = -1 },
                onOpenPlayer = { showPlayer = true },
                onOpenRecap = { showRecap = true },
            )
        }

        // Streak: dibuka dari kartu di Beranda atau menu di tab Anda.
        PageTransition(visible = andaPage == 14) {
            StreakPage(
                vm = vm,
                player = player,
                onBack = { andaPage = -1 },
                onOpenPlayer = { showPlayer = true },
            )
        }

        // Lencana: dibuka dari menu di tab Anda.
        PageTransition(visible = andaPage == 21) {
            BadgesPage(
                vm = vm,
                player = player,
                onBack = { andaPage = -1 },
                onOpenPlayer = { showPlayer = true },
            )
        }

        PageTransition(visible = andaPage == 2) {
            InfoPage(
                messages = infoMessages,
                readIds = infoRead,
                onMarkRead = vm::markInfoRead,
                vm = vm,
                player = player,
                onBack = { andaPage = -1 },
                onOpenPlayer = { showPlayer = true },
            )
        }

        PageTransition(visible = andaPage in 3..10 || andaPage == 13 || andaPage == 17 || andaPage == 18 || (andaPage == 12 && aboutBackTo == 3) || (andaPage == 19 && profileBackTo == 3), covered = andaPage >= 4) {
            SettingsPage(
                account = account,
                onOpenProfile = {
                    profileBackTo = 3
                    andaPage = 19
                },
                autoSync = autoSync,
                onAutoSyncChange = vm::setAutoSync,
                onOpenAppearance = { andaPage = 4 },
                onOpenLanguage = { andaPage = 6 },
                onOpenPlayback = { andaPage = 8 },
                onOpenLyrics = { andaPage = 7 },
                onOpenAi = { andaPage = 17 },
                onOpenStorage = { andaPage = 10 },
                onOpenNotifications = { andaPage = 13 },
                onOpenAbout = {
                    aboutBackTo = 3
                    andaPage = 12
                },
                vm = vm,
                player = player,
                onBack = { andaPage = -1 },
                onOpenPlayer = { showPlayer = true },
            )
        }

        // Profil Anda: foto, nama, angka ringkas, ganti nama, sinkronisasi, dan Keluar. Isi terakhir ditahan supaya
        // halaman tetap utuh selama animasi keluar (mis. setelah Keluar).
        val heldProfileAccount = remember { mutableStateOf(account) }
        if (account != null) heldProfileAccount.value = account
        PageTransition(visible = andaPage == 19) {
            heldProfileAccount.value?.let { shown ->
                ProfilePage(
                    account = shown,
                    hasCustomName = hasCustomName,
                    googleLabel = shown.email ?: rawAccount?.email ?: "–",
                    onRenameAccount = vm::setAccountName,
                    hasCustomPhoto = hasCustomPhoto,
                    onPickPhoto = vm::setAccountPhoto,
                    onResetPhoto = vm::resetAccountPhoto,
                    autoSync = autoSync,
                    onAutoSyncChange = vm::setAutoSync,
                    onLogout = { showLogoutConfirm = true },
                    vm = vm,
                    player = player,
                    onBack = { andaPage = profileBackTo },
                    onOpenPlayer = { showPlayer = true },
                )
            }
        }

        // Profil akun Olyuno (login Google): sama dengan Profil Anda, tanpa status YouTube Music dan Sinkronisasi.
        val heldOlyunoUser = remember { mutableStateOf(olyunoUser) }
        if (olyunoUser != null) heldOlyunoUser.value = olyunoUser
        val hasOlyunoCustomName = vm.olyunoCustomName.collectAsStateWithLifecycle().value != null
        val hasOlyunoCustomPhoto = vm.olyunoCustomPhoto.collectAsStateWithLifecycle().value != null
        LaunchedEffect(olyunoUser) { if (olyunoUser == null && andaPage == 20) andaPage = -1 }
        PageTransition(visible = andaPage == 20) {
            heldOlyunoUser.value?.let { u ->
                ProfilePage(
                    account = app.tunes.innertube.AccountInfo(u.name, u.photoUrl, u.email),
                    hasCustomName = hasOlyunoCustomName,
                    googleLabel = u.email ?: "–",
                    onRenameAccount = vm::setOlyunoName,
                    hasCustomPhoto = hasOlyunoCustomPhoto,
                    onPickPhoto = vm::setOlyunoPhoto,
                    onResetPhoto = vm::resetOlyunoPhoto,
                    autoSync = false,
                    onAutoSyncChange = {},
                    onLogout = { showOlyunoSignOutConfirm = true },
                    vm = vm,
                    player = player,
                    onBack = { andaPage = -1 },
                    onOpenPlayer = { showPlayer = true },
                    statusText = t("Masuk dengan Google"),
                    showSync = false,
                )
            }
        }

        PageTransition(visible = andaPage in 4..5 || andaPage == 9 || andaPage == 18, covered = andaPage == 5 || andaPage == 9 || andaPage == 18) {
            AppearancePage(
                vm = vm,
                player = player,
                onBack = { andaPage = 3 },
                onOpenPlayer = { showPlayer = true },
                onOpenTheme = { andaPage = 5 },
                onOpenStyle = { andaPage = 18 },
                onOpenDynamicIsland = { andaPage = 9 },
            )
        }

        PageTransition(visible = andaPage == 9) {
            DynamicIslandPage(
                vm = vm,
                player = player,
                onBack = { andaPage = 4 },
                onOpenPlayer = { showPlayer = true },
            )
        }

        PageTransition(visible = andaPage == 6) {
            LanguagePage(
                vm = vm,
                player = player,
                onBack = { andaPage = 3 },
                onOpenPlayer = { showPlayer = true },
            )
        }

        PageTransition(visible = andaPage == 8) {
            PlaybackSettingsPage(
                vm = vm,
                player = player,
                onBack = { andaPage = 3 },
                onOpenPlayer = { showPlayer = true },
            )
        }

        PageTransition(visible = andaPage == 12) {
            AboutPage(
                vm = vm,
                player = player,
                onBack = { andaPage = aboutBackTo },
                onOpenPlayer = { showPlayer = true },
                openUpdate = aboutOpenUpdate,
                onUpdateOpened = { aboutOpenUpdate = false },
            )
        }

        PageTransition(visible = andaPage == 10) {
            StoragePage(
                vm = vm,
                player = player,
                onBack = { andaPage = 3 },
                onOpenPlayer = { showPlayer = true },
            )
        }

        PageTransition(visible = andaPage == 13) {
            NotificationsPage(
                vm = vm,
                player = player,
                onBack = { andaPage = 3 },
                onOpenPlayer = { showPlayer = true },
            )
        }

        PageTransition(visible = andaPage == 17) {
            AiSettingsPage(
                vm = vm,
                player = player,
                onBack = { andaPage = 3 },
                onOpenPlayer = { showPlayer = true },
            )
        }

        PageTransition(visible = andaPage == 7) {
            LyricsSettingsPage(
                vm = vm,
                player = player,
                onBack = { andaPage = 3 },
                onOpenPlayer = { showPlayer = true },
            )
        }

        PageTransition(visible = andaPage == 18) {
            StylePage(
                vm = vm,
                player = player,
                onBack = { andaPage = 4 },
                onOpenPlayer = { showPlayer = true },
            )
        }

        PageTransition(visible = andaPage == 5) {
            ThemePage(
                vm = vm,
                player = player,
                onBack = { andaPage = 4 },
                onOpenPlayer = { showPlayer = true },
            )
        }

        // Halaman penuh genre / artis / album / playlist; di atas halaman lain (termasuk Diunduh, tempat paket playlist dibuka) tetapi di bawah layar pemutar.
        // Isi terakhir ditahan supaya halaman tetap utuh selama animasi keluar.
        val heldCollection = remember { mutableStateOf(openCollection) }
        val heldCollectionState = remember { mutableStateOf(collectionState) }
        if (openCollection != null) {
            heldCollection.value = openCollection
            heldCollectionState.value = collectionState
        }
        PageTransition(visible = openCollection != null) {
            heldCollection.value?.let { ref ->
                if (ref.kind == app.tunes.innertube.CollectionKind.MOOD) {
                    MoodScreen(
                        vm = vm,
                        ref = ref,
                        state = heldCollectionState.value,
                        player = player,
                        currentId = currentId,
                        onOpenPlayer = { showPlayer = true },
                    )
                } else {
                    CollectionScreen(
                        vm = vm,
                        ref = ref,
                        state = heldCollectionState.value,
                        player = player,
                        currentId = currentId,
                        onOpenPlayer = { showPlayer = true },
                    )
                }
            }
        }

        // Pemilih "Tambah ke playlist" (dibuka dari menu lagu mana pun).
        PlaylistPickerHost(vm)

        // Pemberitahuan sekali saat pertama kali dibuka: Olyuno gratis dan hanya dibagikan lewat situs resmi.
        val welcomePrefs = remember { context.getSharedPreferences("welcome", android.content.Context.MODE_PRIVATE) }
        var showWelcome by rememberSaveable { mutableStateOf(!welcomePrefs.getBoolean("free_notice_seen", false)) }
        if (showWelcome && welcomeReady) {
            val closeWelcome = {
                welcomePrefs.edit().putBoolean("free_notice_seen", true).apply()
                showWelcome = false
            }
            IosDialog(
                onDismiss = closeWelcome,
                title = t("Unduh resmi dan gratis"),
                message = t("Olyuno gratis dan hanya dibagikan lewat olyuno.my.id. Kalau kamu mendapatkannya dari tempat lain atau membayar, itu bukan dari PINZZ."),
                actions = listOf(
                    IosAction(
                        t("Buka situs resmi"),
                        {
                            runCatching {
                                context.startActivity(
                                    android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://olyuno.my.id"))
                                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                            closeWelcome()
                        },
                        tone = IosTone.Plain,
                    ),
                    IosAction(t("Mengerti"), closeWelcome, bold = true),
                ),
            )
        }

        if (showOlyunoSignOutConfirm) {
            IosDialog(
                onDismiss = { showOlyunoSignOutConfirm = false },
                title = t("Keluar dari akun Olyuno?"),
                message = t("Data di perangkat ini tetap ada. Kamu bisa masuk lagi kapan saja."),
                actions = listOf(
                    IosAction(t("Batal"), { showOlyunoSignOutConfirm = false }, tone = IosTone.Plain),
                    IosAction(
                        t("Keluar"),
                        {
                            showOlyunoSignOutConfirm = false
                            context.findActivity()?.let { vm.signOutOlyuno(it) }
                            topMessage.show(t("Berhasil keluar dari akun Olyuno."))
                        },
                        tone = IosTone.Destructive,
                    ),
                ),
            )
        }

        if (showLogoutConfirm) {
            IosDialog(
                onDismiss = { showLogoutConfirm = false },
                title = t("Keluar dari akun?"),
                message = t("Data yang belum tersinkron bisa hilang. Ekspor dulu sebelum keluar."),
                actions = listOf(
                    IosAction(
                        t("Ekspor data & keluar"),
                        {
                            showLogoutConfirm = false
                            logoutAfterExport = true
                            val day = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
                            exportLauncher.launch("olyuno-cadangan-$day.json")
                        },
                        bold = true,
                    ),
                    IosAction(
                        t("Keluar tanpa ekspor"),
                        {
                            showLogoutConfirm = false
                            vm.logout()
                            andaPage = -1
                        },
                        tone = IosTone.Destructive,
                    ),
                    IosAction(t("Batal"), { showLogoutConfirm = false }, tone = IosTone.Plain),
                ),
            )
        }

        PageTransition(visible = showLogin) {
            LoginScreen(
                onCookie = { cookie ->
                    vm.completeLogin(cookie) { ok ->
                        showLogin = false
                        topMessage.show(if (ok) t("Berhasil masuk.") else t("Gagal masuk, coba lagi."))
                    }
                },
                onBack = { showLogin = false },
            )
        }

        }

        // Layar pemutar: sheet buatan sendiri yang progresnya (0..1) mengikuti jari. Ditarik naik dari pemutar mini
        // (dalam bentuk apa pun) atau diketuk: tampil utuh tapi transparan lalu makin jelas sampai biasa.
        // Ditarik turun dari mana saja / tombol Kembali menutupnya dengan efek berbalik; setelah tertutup
        // komposisinya dibuang, sehingga dibuka lagi selalu mulus.
        val sheetVisible by remember { androidx.compose.runtime.derivedStateOf { playerSheet.progress.value > 0.001f } }
        if (sheetVisible && player.current != null) {
            PlayerSheetHost(
                sheet = playerSheet,
                fill = MaterialTheme.colorScheme.surfaceContainerHigh,
                onDismiss = { showPlayer = false },
            ) {
                NowPlayingScreen(
                    vm = vm,
                    state = player,
                    liked = currentLiked,
                    onClose = { showPlayer = false },
                )
            }
        }

        // Poster / Bagikan video: di atas layar pemutar, di bawah Recap dan pesan singkat.
        pageOverlay.value?.let { content -> PageOverlayHost(content) }

        // Recap layar penuh: di atas semua halaman, mini player, dan layar pemutar; di bawah pesan singkat.
        if (showRecap) RecapDialog(vm = vm, onDismiss = { showRecap = false })

        // Pesan singkat di atas layar; paling akhir supaya berada di atas halaman dan layar pemutar.
        TopMessageHost(topMessage, Modifier.align(androidx.compose.ui.Alignment.TopCenter))
    }
    }
}
