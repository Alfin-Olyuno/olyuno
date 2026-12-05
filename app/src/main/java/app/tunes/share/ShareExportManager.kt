package app.tunes.share

import app.tunes.ui.TopMessages
import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.tunes.MainActivity
import app.tunes.OlyunoApp
import app.tunes.R
import app.tunes.data.NotificationPrefsStore
import app.tunes.i18n.t
import app.tunes.i18n.failMessage
import app.tunes.i18n.userMessage
import app.tunes.innertube.SongItem
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Video yang selesai dirender dan tinggal dibagikan lewat menu berbagi (hanya saat halaman Bagikan video terlihat). */
class ExportFinished(val file: File, val song: SongItem)

/** Keadaan pembuatan video untuk halaman Bagikan video dan notifikasi. */
data class ExportState(
    val running: Boolean = false,
    /** Dihentikan pengguna; potongan yang sudah jadi tersimpan dan bisa dilanjutkan. */
    val paused: Boolean = false,
    val progress: Float = 0f,
    val songId: String? = null,
    val songTitle: String? = null,
    /** true = hasilnya disimpan ke Galeri, false = dibagikan. */
    val save: Boolean = false,
    val finished: ExportFinished? = null,
)

/**
 * Pemilik pembuatan video "Bagikan video". Pekerjaannya tidak terikat ke halaman, jadi render tetap jalan walau
 * halaman ditutup atau aplikasi dikirim ke latar belakang. Kalau "Render video" di halaman Notifikasi nyala,
 * [ExportService] (foreground service) menjaga prosesnya tetap hidup dan menampilkan notifikasi progres dan hasil.
 * Kalau dimatikan, tidak ada layanan dan tidak ada notifikasi: render berhenti saat halamannya ditutup.
 */
class ShareExportManager(context: Context, private val prefs: NotificationPrefsStore) {
    private val app = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val main = Handler(Looper.getMainLooper())
    private val nm = NotificationManagerCompat.from(app)

    private val _state = MutableStateFlow(ExportState())
    val state: StateFlow<ExportState> = _state.asStateFlow()

    /** true selama halaman Bagikan video tampil di layar (diisi oleh halamannya). */
    @Volatile
    var uiVisible = false

    private var job: Job? = null
    private var session: VideoExporter.Session? = null

    /** Permintaan terakhir, dipakai tombol \"Lanjutkan\" di notifikasi (semua isinya sudah berupa salinan, aman dipakai ulang). */
    private var lastRequest: Request? = null

    class Request(
        val song: SongItem,
        val save: Boolean,
        val key: Any,
        val startMs: Long,
        val endMs: Long,
        val width: Int,
        val height: Int,
        val rendererFactory: () -> LyricFrameRenderer,
    )

    private val backgroundOn get() = prefs.renderVideo.value

    /** Mulai, atau lanjutkan kalau sesi dengan [Request.key] yang sama masih tersimpan. */
    fun start(req: Request) {
        if (_state.value.running) return
        lastRequest = req
        ensureChannels()
        val previous = job
        _state.value = ExportState(
            running = true,
            progress = _state.value.progress.takeIf { _state.value.paused && _state.value.songId == req.song.videoId && session?.key == req.key } ?: 0f,
            songId = req.song.videoId,
            songTitle = req.song.title,
            save = req.save,
        )
        if (backgroundOn) startService()
        job = scope.launch {
            // Tunggu render sebelumnya (yang dijeda) benar-benar berhenti supaya berkas sementara tidak bentrok.
            previous?.join()
            val dir = File(app.cacheDir, "share/video")
            val existing = session
            val sess: VideoExporter.Session = if (existing != null && existing.key == req.key) {
                existing
            } else {
                // Sesi baru (atau pilihan berubah): buang sisa lama, mulai dari awal.
                withContext(Dispatchers.IO) {
                    existing?.close()
                    dir.deleteRecursively()
                    dir.mkdirs()
                }
                VideoExporter.createSession(
                    context = app,
                    song = req.song,
                    startMs = req.startMs,
                    endMs = req.endMs,
                    width = req.width,
                    height = req.height,
                    key = req.key,
                    workDir = dir,
                    rendererFactory = req.rendererFactory,
                ).also { session = it }
            }
            setProgress(sess.progress())
            val name = req.song.title.replace(Regex("[^\\p{L}\\p{N}]+"), "-").trim('-').ifEmpty { "olyuno" }.take(40)
            val out = File(dir, "olyuno-$name.mp4")
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    VideoExporter.run(
                        session = sess,
                        out = out,
                        isCancelled = { !isActive },
                        onProgress = { setProgress(it) },
                    )
                }
            }
            result.onSuccess {
                session = null // run() sudah menutup sesi dan menghapus potongan sementara
                complete(req, out, name)
            }.onFailure { e ->
                if (e is CancellationException) throw e
                session = null
                withContext(Dispatchers.IO) { sess.close() }
                fail(e)
            }
        }
    }

    private fun setProgress(p: Float) {
        _state.update { if (it.running) it.copy(progress = maxOf(it.progress, p)) else it }
    }

    /** Tombol berhenti: render dijeda, potongan yang sudah jadi tersimpan. */
    fun pause() {
        if (!_state.value.running) return
        job?.cancel()
        _state.update { it.copy(running = false, paused = true) }
    }

    /** Tombol \"Lanjutkan\" di notifikasi: sambung render yang dijeda dari potongan yang sudah jadi. */
    fun resume() {
        val req = lastRequest ?: return
        if (_state.value.paused && !_state.value.running) start(req)
    }

    /** Buang render (berjalan atau dijeda) beserta berkas sementaranya. */
    fun discard() {
        job?.cancel()
        lastRequest = null
        nm.cancel(PROGRESS_ID) // notifikasi \"Dijeda\" tidak lagi dipegang service, jadi dihapus di sini
        val old = session
        session = null
        _state.value = ExportState()
        if (old != null) Thread { old.close() }.start()
    }

    /** Halaman Bagikan video ditutup: render yang berjalan tetap lanjut hanya kalau latar belakang diizinkan. */
    fun onPageClosed() {
        if (_state.value.running && backgroundOn) return
        discard()
    }

    fun consumeFinished() {
        _state.update { if (it.finished != null) it.copy(finished = null) else it }
    }

    // ------------------------------------------------------------------ hasil

    private suspend fun complete(req: Request, out: File, name: String) {
        if (!req.save) {
            // Tombol "Bagikan video": salinan hasil render juga otomatis masuk ke Galeri (Movies/Olyuno).
            val ok = withContext(Dispatchers.IO) {
                runCatching { saveVideoToGallery(app, out, "olyuno-$name") }.getOrDefault(false)
            }
            if (ok) toast(t("Video disimpan ke Galeri"), Toast.LENGTH_SHORT)
        }
        if (req.save) {
            val ok = withContext(Dispatchers.IO) { saveVideoToGallery(app, out, "olyuno-$name") }
            _state.value = ExportState()
            val text = if (ok) t("Video disimpan ke Galeri") else t("Gagal menyimpan video")
            val title = if (ok) t("Video selesai") else t("Video gagal dibuat")
            if (!(backgroundOn && !uiVisible && postResult(title, text, null, failed = !ok))) {
                toast(text, Toast.LENGTH_SHORT)
            }
        } else if (backgroundOn && !uiVisible) {
            // Aplikasi tidak sedang menampilkan halamannya: menu berbagi dibuka dari ketukan notifikasi.
            _state.value = ExportState()
            val chooser = shareVideoChooser(app, out, req.song).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val pi = PendingIntent.getActivity(app, 1, chooser, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            if (!postResult(t("Video siap dibagikan"), req.song.title, pi)) {
                _state.value = ExportState(finished = ExportFinished(out, req.song))
            }
        } else {
            // Halaman terlihat (atau render tanpa notifikasi): halamannya yang membuka menu berbagi.
            _state.value = ExportState(finished = ExportFinished(out, req.song))
        }
    }

    private fun fail(e: Throwable) {
        _state.value = ExportState()
        // Detail teknis hanya ke log; pengguna melihat kalimat yang sudah disaring (tanpa nama class / pesan library).
        android.util.Log.w("ShareExport", "export gagal", e)
        val msg = e.failMessage("Video gagal dibuat", "Video gagal dibuat. Coba lagi.")
        val shown = backgroundOn && !uiVisible && postResult(t("Video gagal dibuat"), msg, null, failed = true)
        if (!shown) toast(msg, Toast.LENGTH_LONG)
    }

    private fun toast(text: String, length: Int) {
        // Aplikasi tampil: pakai banner Olyuno (di atas semua halaman dan sheet); di latar belakang tetap Toast sistem.
        main.post {
            if (uiVisible) TopMessages.show(text) else Toast.makeText(app, text, length).show()
        }
    }

    // ------------------------------------------------------------- notifikasi

    private fun canNotify(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return nm.areNotificationsEnabled()
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        app,
        0,
        Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Notifikasi progres (juga dipakai sebagai notifikasi foreground service). */
    internal fun buildProgress(s: ExportState): Notification {
        val pct = (s.progress * 100).toInt().coerceIn(0, 100)
        fun action(code: Int, name: String) = PendingIntent.getBroadcast(
            app,
            code,
            Intent(app, ExportActionReceiver::class.java).setAction(name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val cancel = action(2, ExportActionReceiver.ACTION_CANCEL)
        val toggle = if (s.paused) {
            action(3, ExportActionReceiver.ACTION_RESUME)
        } else {
            action(4, ExportActionReceiver.ACTION_PAUSE)
        }
        return NotificationCompat.Builder(app, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_notif_video)
            .setContentTitle(if (s.paused) t("Dijeda") + " " + pct + "%" else t("Membuat video %d%%", pct))
            .setContentText(s.songTitle)
            .setProgress(100, pct, false)
            .setOngoing(!s.paused)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openApp())
            .addAction(0, if (s.paused) t("Lanjutkan") else t("Jeda"), toggle)
            .addAction(0, t("Batalkan"), cancel)
            .build()
    }

    /** true kalau notifikasinya benar-benar diposting. */
    private fun postResult(title: String, text: String, tap: PendingIntent?, failed: Boolean = false): Boolean {
        if (!canNotify()) return false
        val n = NotificationCompat.Builder(app, CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_notif_video)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setCategory(if (failed) NotificationCompat.CATEGORY_ERROR else NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(tap ?: openApp())
            .build()
        return try {
            nm.notify(RESULT_ID, n)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun startService() {
        try {
            ContextCompat.startForegroundService(app, Intent(app, ExportService::class.java))
        } catch (_: Exception) {
            // Tidak boleh dijalankan dari sini: render tetap jalan selama proses hidup, tanpa jaminan di latar belakang.
        }
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        mgr.createNotificationChannel(
            NotificationChannel(CHANNEL_PROGRESS, t("Progres render video"), NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
            },
        )
        mgr.createNotificationChannel(
            NotificationChannel(CHANNEL_DONE, t("Hasil render video"), NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    companion object {
        const val CHANNEL_PROGRESS = "render_progress"
        const val CHANNEL_DONE = "render_done"
        const val PROGRESS_ID = 0x3FFF_0010
        private const val RESULT_ID = 0x3FFF_0011
    }
}

/**
 * Foreground service (tipe dataSync) yang menjaga render video tetap hidup di latar belakang. Nyala selama render
 * berjalan, berhenti sendiri begitu selesai, dijeda, atau dibatalkan.
 */
class ExportService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = (application as OlyunoApp).container.shareExport
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        ServiceCompat.startForeground(this, ShareExportManager.PROGRESS_ID, manager.buildProgress(manager.state.value), type)
        if (job == null) {
            job = scope.launch {
                manager.state.collect { s ->
                    if (s.paused && !s.running) {
                        // Dijeda: notifikasi dipertahankan (tombol Lanjutkan), tapi layanan tidak perlu tetap foreground.
                        try {
                            NotificationManagerCompat.from(this@ExportService)
                                .notify(ShareExportManager.PROGRESS_ID, manager.buildProgress(s))
                        } catch (_: SecurityException) {
                        }
                        ServiceCompat.stopForeground(this@ExportService, ServiceCompat.STOP_FOREGROUND_DETACH)
                        stopSelf()
                    } else if (!s.running) {
                        ServiceCompat.stopForeground(this@ExportService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        try {
                            NotificationManagerCompat.from(this@ExportService)
                                .notify(ShareExportManager.PROGRESS_ID, manager.buildProgress(s))
                        } catch (_: SecurityException) {
                        }
                        // Batasi ~2x/detik; StateFlow sendiri sudah menggabung nilai yang menumpuk.
                        delay(500)
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    /** Android 15+: batas waktu foreground service dataSync; berhenti dengan rapi. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

/** Tombol "Jeda" / "Lanjutkan" / "Batalkan" di notifikasi progres render. */
class ExportActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = (context.applicationContext as OlyunoApp).container.shareExport
        when (intent.action) {
            ACTION_CANCEL -> manager.discard()
            ACTION_PAUSE -> manager.pause()
            ACTION_RESUME -> manager.resume()
        }
    }

    companion object {
        const val ACTION_CANCEL = "app.tunes.RENDER_CANCEL"
        const val ACTION_PAUSE = "app.tunes.RENDER_PAUSE"
        const val ACTION_RESUME = "app.tunes.RENDER_RESUME"
    }
}
