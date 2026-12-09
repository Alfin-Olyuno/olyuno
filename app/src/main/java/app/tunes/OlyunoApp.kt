package app.tunes

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.content.Context
import androidx.room.Room
import app.tunes.data.AccountStore
import app.tunes.data.AppearanceStore
import app.tunes.data.DownloadStore
import app.tunes.data.InfoStore
import app.tunes.data.LyricsPrefsStore
import app.tunes.data.LyricsSourceStore
import app.tunes.data.SearchHistoryStore
import app.tunes.data.SongRepository
import app.tunes.data.YtSync
import app.tunes.data.OlyunoDatabase
import app.tunes.innertube.InnerTube
import app.tunes.innertube.StreamResolver
import app.tunes.innertube.StreamTier
import app.tunes.lyrics.LyricsRepository
import app.tunes.lyrics.TranslationRepository
import app.tunes.player.EqualizerController
import app.tunes.player.MediaCaches
import app.tunes.player.SongDownloads
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Wiring manual (tanpa Hilt) supaya build tetap sederhana. */
class AppContainer(context: Context) {
    val innerTube = InnerTube().also { it.gl = app.tunes.data.MusicRegion.device(context) }
    val playbackPrefs = app.tunes.data.PlaybackPrefsStore(context)
    val streamResolver = StreamResolver(innerTube, onLoudness = playbackPrefs::saveLoudness) { effectiveQuality(context.applicationContext) }

    private val db = Room.databaseBuilder(context, OlyunoDatabase::class.java, "tunes.db")
        .addMigrations(app.tunes.data.MIGRATION_1_2, app.tunes.data.MIGRATION_2_3, app.tunes.data.MIGRATION_3_4)
        .build()
    val songs = SongRepository(db.songDao())
    val playlists = app.tunes.data.PlaylistRepository(db)
    val localSongs = app.tunes.data.LocalSongs(context)
    val lyrics = LyricsRepository(context.cacheDir)
    val lyricsSource = LyricsSourceStore(context)
    val lyricsPrefs = LyricsPrefsStore(context)
    val lyricsOffsets = app.tunes.data.LyricsOffsetStore(context)
    val listSort = app.tunes.data.ListSortStore(context)
    val aiPrefs = app.tunes.data.AiPrefsStore(context)
    val bedahHistory = app.tunes.data.BedahHistoryStore(context)
    val lyricsAnalyzer = app.tunes.ai.LyricsAnalyzer(context.cacheDir)
    val sleepTimer = app.tunes.data.SleepTimerStore()
    val streak = app.tunes.data.StreakStore(context)
    val badges = app.tunes.data.BadgeStore(context) { streak.state.value.longest }
    val islandPrefs = app.tunes.data.IslandPrefsStore(context)
    val storagePrefs = app.tunes.data.StoragePrefsStore(context)
    val notificationPrefs = app.tunes.data.NotificationPrefsStore(context)
    val translations = TranslationRepository(
        context.cacheDir,
        gemini = { system, user ->
            lyricsAnalyzer.generate(aiPrefs.deviceId, app.tunes.lyrics.TranslationPrompt.MODEL, system, user)
        },
    )
    val info = InfoStore(context)
    val searchHistory = SearchHistoryStore(context)
    val artistPhotos = app.tunes.data.ArtistPhotoStore(context)
    val followedArtists = app.tunes.data.FollowedArtistStore(context)
    val shareExport = app.tunes.share.ShareExportManager(context, notificationPrefs)
    val account = AccountStore(context)
    val olyunoAuth = app.tunes.data.OlyunoAuth(context)
    val olyunoSync = app.tunes.data.OlyunoSync(context, olyunoAuth)
    val appearance = AppearanceStore(context)
    val playlistLinks = app.tunes.data.PlaylistLinkStore(context)
    val sync = YtSync(innerTube, account, songs, playlistLinks)
    val aiTools = app.tunes.ai.AiTools(innerTube, lyrics, playlists, sync)
    val equalizer = EqualizerController(context)
    /** Level suara asli lagu (dari jalur audio pemutar) untuk gelombang di Dynamic Island. */
    val audioLevels = app.tunes.player.AudioLevels()

    private val appContext = context.applicationContext

    /**
     * Tingkat bitrate yang benar-benar dipakai. Hemat data -> Rendah. Jaringan berkuota (data seluler/hotspot)
     * memakai "Kualitas audio di Data"; Wi-Fi/ethernet memakai "Kualitas audio di Wi-Fi". Kalau status jaringan
     * tak terbaca, dianggap Wi-Fi.
     */
    private fun effectiveQuality(ctx: Context): StreamTier {
        if (playbackPrefs.dataSaver.value) return StreamTier.Low
        val metered = try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            cm.isActiveNetworkMetered
        } catch (e: Exception) {
            false
        }
        val choice = if (metered) playbackPrefs.dataQuality.value else playbackPrefs.wifiQuality.value
        return when (choice) {
            app.tunes.data.WifiQuality.High -> StreamTier.Best
            app.tunes.data.WifiQuality.Standard -> StreamTier.Standard
            app.tunes.data.WifiQuality.Saver -> StreamTier.Low
        }
    }

    // Dibuat saat pertama dipakai (bukan saat aplikasi dibuka) supaya startup tetap cepat.
    private val cachesLazy = lazy { MediaCaches(appContext, streamResolver, storagePrefs.audioCacheLimitMb.value.toLong() * 1024 * 1024) }
    val caches: MediaCaches get() = cachesLazy.value
    val storage: app.tunes.data.StorageManager by lazy { app.tunes.data.StorageManager(appContext, this) }
    val downloads: SongDownloads by lazy {
        SongDownloads(
            appContext,
            DownloadStore(appContext),
            app.tunes.data.DownloadedCollectionStore(appContext),
            java.io.File(appContext.filesDir, "download_thumbs"),
            cachesLazy,
        )
    }

    /** Notifikasi progres & gagal unduhan; mulai mengamati unduhan begitu dibuat (lihat MainViewModel.resumePending). */
    val downloadNotifier: app.tunes.player.DownloadNotifier by lazy {
        app.tunes.player.DownloadNotifier(appContext, downloads, notificationPrefs).also { it.start() }
    }
}

class OlyunoApp : Application() {
    lateinit var container: AppContainer
        private set

    /** true selama ada layar Olyuno yang tampil. Dynamic Island disembunyikan saat aplikasi sendiri dibuka. */
    private val _appVisible = MutableStateFlow(false)
    val appVisible: StateFlow<Boolean> = _appVisible.asStateFlow()
    private var startedActivities = 0

    /**
     * Saat offline, pekerjaan latar (muat sampul, lirik, sinkron, dll.) yang gagal karena jaringan tidak boleh
     * menutup aplikasi. Error jaringan di thread selain utama diabaikan; error lain tetap diteruskan.
     */
    private fun installNetworkErrorGuard() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            val isMain = thread === android.os.Looper.getMainLooper().thread
            if (!isMain && isNetworkError(error)) return@setDefaultUncaughtExceptionHandler
            val visible = startedActivities > 0
            // Latar: simpan, kirim saat dibuka lagi. Layar tampil: dikirim oleh halaman crash.
            if (!visible) runCatching { app.tunes.data.ErrorReporter.saveCrash(this, error) }
            // Layar sedang tampil: ganti dialog bawaan Android dengan halaman Olyuno.
            if (visible) {
                android.util.Log.e("Olyuno", "Aplikasi berhenti", error)
                val shown = runCatching {
                    startActivity(
                        android.content.Intent(this, CrashActivity::class.java)
                            .putExtra("name", app.tunes.data.ErrorReporter.describe(error).first)
                            .putExtra("location", app.tunes.data.ErrorReporter.describe(error).second)
                            .addFlags(
                            android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK,
                        ),
                    )
                }.isSuccess
                if (shown) {
                    android.os.Process.killProcess(android.os.Process.myPid())
                    return@setDefaultUncaughtExceptionHandler
                }
            }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun isNetworkError(e: Throwable): Boolean {
        var c: Throwable? = e
        var depth = 0
        while (c != null && depth++ < 8) {
            if (c is java.net.UnknownHostException || c is java.net.SocketException ||
                c is java.net.SocketTimeoutException || c is javax.net.ssl.SSLException ||
                c is java.io.InterruptedIOException || c is app.tunes.innertube.InnerTubeException ||
                c is androidx.media3.datasource.HttpDataSource.HttpDataSourceException
            ) return true
            c = c.cause
        }
        return false
    }

    override fun onCreate() {
        super.onCreate()
        // Proses halaman crash hanya butuh bahasa; jangan jalankan pekerjaan aplikasi di sana.
        val process = runCatching { java.io.File("/proc/self/cmdline").readText().trim('\u0000') }.getOrDefault("")
        if (process.endsWith(":crash")) {
            app.tunes.i18n.I18n.init(this)
            return
        }
        installNetworkErrorGuard()
        app.tunes.ui.SystemToast.init(this)
        app.tunes.data.ErrorReporter.sendSaved(this)
        // Samakan warna ikon di dalam app (logo, animasi pembuka, watermark) dengan ikon launcher yang aktif.
        app.tunes.data.AppIcons.init(this)
        app.tunes.i18n.I18n.init(this)
        container = AppContainer(this)
        app.tunes.player.StreakReminder.schedule(this, container.notificationPrefs)
        app.tunes.player.AnnouncementNotifier.schedule(this)
        app.tunes.player.ReleaseNotifier.schedule(this)
        app.tunes.player.UpdateNotifier.schedule(this)
        app.tunes.player.PushRegistrar.init(this)
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                startedActivities++
                _appVisible.value = true
            }

            override fun onActivityStopped(activity: Activity) {
                startedActivities = (startedActivities - 1).coerceAtLeast(0)
                // Rotasi layar = stop lalu start lagi: jangan berkedip memunculkan island.
                if (startedActivities == 0 && !activity.isChangingConfigurations) _appVisible.value = false
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }
}
