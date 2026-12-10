package app.tunes.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.tunes.MainActivity
import app.tunes.OlyunoApp
import app.tunes.R
import app.tunes.data.UpdateChecker
import app.tunes.data.UpdateInfo
import app.tunes.data.UpdateResult
import app.tunes.i18n.t
import java.util.concurrent.TimeUnit

/**
 * Notifikasi pembaruan: pekerja latar belakang (WorkManager) tiap ~6 jam memakai [UpdateChecker] yang sama
 * dengan Periksa pembaruan (rilis terbaru GitHub Olyuno). Satu notifikasi per versi: versi yang sudah diberi tahu
 * dicatat, jadi tidak diulang tiap pemeriksaan. Ketuk membuka Olyuno dan langsung memunculkan modal pembaruan (tanpa pindah ke Tentang Olyuno).
 */
object UpdateNotifier {
    private const val WORK_NAME = "app_update_check"
    private const val CHANNEL = "app_updates"
    private const val PREFS = "update_notifier"
    private const val KEY_NOTIFIED = "notified_version"
    private const val REQ_OPEN = 4401
    private const val NOTIF_ID = 4402

    /** Jadwalkan pemeriksaan berkala (aman dipanggil berulang). */
    fun schedule(context: Context) {
        ensureChannel(context)
        clearIfCurrent(context)
        val req = PeriodicWorkRequestBuilder<UpdateWorker>(6, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        mgr.createNotificationChannel(NotificationChannel(CHANNEL, t("Pembaruan Olyuno"), NotificationManager.IMPORTANCE_DEFAULT))
    }

    /** Hapus notifikasi pembaruan dari bilah notifikasi (mis. versinya sudah terpasang). */
    internal fun dismiss(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIF_ID) }
    }

    /**
     * Setelah Olyuno diperbarui, notifikasi "Olyuno x.y.z sudah tersedia" yang belum diketuk tidak ikut hilang dan
     * menipu seolah masih ada pembaruan. Dipanggil tiap aplikasi dimulai: kalau versi yang diberitahukan sudah
     * terpasang (atau lebih lama), notifikasinya dibuang.
     */
    private fun clearIfCurrent(context: Context) {
        val notified = prefs(context).getString(KEY_NOTIFIED, null) ?: return
        val current = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: return
        if (UpdateChecker.compareNames(notified, current) <= 0) dismiss(context)
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Tampilkan notifikasi untuk [info] kalau versi ini belum pernah diberi tahu. */
    internal fun notifyOnce(context: Context, info: UpdateInfo) {
        if (prefs(context).getString(KEY_NOTIFIED, null) == info.versionName) return
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context,
            REQ_OPEN,
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_UPDATE, true)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = t("Ketuk untuk melihat yang baru.")
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif_announce)
            .setContentTitle(t("Olyuno %s sudah tersedia", info.versionName))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        if (runCatching { NotificationManagerCompat.from(context).notify(NOTIF_ID, n) }.isSuccess) {
            prefs(context).edit().putString(KEY_NOTIFIED, info.versionName).apply()
        }
    }
}

class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val container = (ctx as? OlyunoApp)?.container ?: return Result.success()
        if (!container.notificationPrefs.appUpdates.value || !NotificationManagerCompat.from(ctx).areNotificationsEnabled()) {
            return Result.success()
        }
        val current = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull()
            ?: return Result.success()
        return when (val r = UpdateChecker.check(current)) {
            is UpdateResult.Available -> { UpdateNotifier.notifyOnce(ctx, r.info); Result.success() }
            UpdateResult.Failed -> if (runAttemptCount < 2) Result.retry() else Result.success()
            UpdateResult.Latest -> { UpdateNotifier.dismiss(ctx); Result.success() }
        }
    }
}
