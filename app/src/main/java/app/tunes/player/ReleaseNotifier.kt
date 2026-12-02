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
import app.tunes.innertube.CollectionRef
import app.tunes.innertube.NewRelease
import app.tunes.innertube.newReleases
import app.tunes.i18n.t
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * Notifikasi rilis baru dari artis yang diikuti (album, single, EP). Tanpa server tambahan: pekerja latar belakang
 * (WorkManager) tiap ~12 jam membuka halaman tiap artis yang diikuti lewat [newReleases] (yang sama dengan bagian
 * "Rilis baru" di Beranda) dan memberi notifikasi untuk rilisan yang belum pernah dilihat.
 *
 * Supaya tidak membanjiri notifikasi: rilisan yang sudah ada saat sebuah artis pertama kali dicek (atau saat saklarnya
 * baru dinyalakan) hanya dicatat sebagai "sudah dilihat", dan baru rilisan sesudahnya yang diberi tahu.
 */
object ReleaseNotifier {
    private const val WORK_NAME = "new_release_check"
    private const val CHANNEL = "new_releases"
    private const val PREFS = "release_notifier"
    private const val KEY_SEEN = "seen"
    private const val KEY_SEEDED = "seeded"
    private const val REQ_OPEN = 4301

    /** Artis yang dicek tiap pemeriksaan (daftar diikuti: yang terbaru diikuti di depan). */
    internal const val MAX_ARTISTS = 30
    private const val MAX_SHOWN = 3
    private const val MAX_SEEN = 400

    /** Jadwalkan pemeriksaan berkala (aman dipanggil berulang: yang sudah terjadwal dipertahankan). */
    fun schedule(context: Context) {
        ensureChannel(context)
        val req = PeriodicWorkRequestBuilder<ReleaseWorker>(12, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .setRequiresBatteryNotLow(true)
                    .build(),
            )
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        mgr.createNotificationChannel(NotificationChannel(CHANNEL, t("Rilis baru"), NotificationManager.IMPORTANCE_DEFAULT))
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun readSet(context: Context, key: String): LinkedHashSet<String> =
        (prefs(context).getString(key, "") ?: "").split('\n').filter { it.isNotBlank() }.toCollection(LinkedHashSet())

    internal fun readSeen(context: Context): LinkedHashSet<String> = readSet(context, KEY_SEEN)

    internal fun readSeeded(context: Context): LinkedHashSet<String> = readSet(context, KEY_SEEDED)

    internal fun save(context: Context, seen: Set<String>, seeded: Set<String>) {
        prefs(context).edit()
            .putString(KEY_SEEN, seen.toList().takeLast(MAX_SEEN).joinToString("\n"))
            .putString(KEY_SEEDED, seeded.joinToString("\n"))
            .apply()
    }

    /**
     * Lupakan artis mana yang sudah "diawali": pemeriksaan berikutnya mencatat ulang rilisan yang ada tanpa notifikasi.
     * Dipanggil saat saklar dinyalakan (dan oleh pekerja selama saklar mati / notifikasi dilarang), supaya rilisan yang
     * muncul selama dimatikan tidak tiba-tiba dikirim sekaligus.
     */
    fun forgetSeeded(context: Context) {
        prefs(context).edit().remove(KEY_SEEDED).apply()
    }

    internal fun artistKey(ref: CollectionRef): String = (ref.browseId ?: ref.title.trim().lowercase()).replace('\n', ' ')

    /** Tahun terendah yang dihitung "baru": tahun ini (Januari-Februari: sejak tahun lalu), sama dengan Beranda. */
    internal fun minYear(): Int {
        val now = Calendar.getInstance()
        val year = now.get(Calendar.YEAR)
        return if (now.get(Calendar.MONTH) <= Calendar.FEBRUARY) year - 1 else year
    }

    /**
     * Satu notifikasi per rilisan (maksimal 3 sekaligus); ketuk membuka Olyuno. Mengembalikan browseId rilisan yang
     * benar-benar tampil; sisanya dibiarkan belum dilihat supaya diberi tahu pada pemeriksaan berikutnya.
     */
    internal fun post(context: Context, releases: List<NewRelease>): List<String> {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return emptyList()
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context,
            REQ_OPEN,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val shown = ArrayList<String>()
        for (r in releases.take(MAX_SHOWN)) {
            val id = r.ref.browseId ?: continue
            val text = "${r.type} • ${r.ref.title}"
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notif_announce)
                .setContentTitle(t("Rilis baru dari %s", r.artist))
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
                .setAutoCancel(true)
                .setContentIntent(open)
                .build()
            if (runCatching { NotificationManagerCompat.from(context).notify(id.hashCode(), n) }.isSuccess) shown += id
        }
        return shown
    }
}

class ReleaseWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val container = (ctx as? OlyunoApp)?.container ?: return Result.success()
        if (!container.notificationPrefs.newReleases.value || !NotificationManagerCompat.from(ctx).areNotificationsEnabled()) {
            ReleaseNotifier.forgetSeeded(ctx)
            return Result.success()
        }
        val artists = container.followedArtists.artists.value.take(ReleaseNotifier.MAX_ARTISTS)
        if (artists.isEmpty()) return Result.success()

        val year = Calendar.getInstance().get(Calendar.YEAR)
        val minYear = ReleaseNotifier.minYear()
        val seen = ReleaseNotifier.readSeen(ctx)
        val seeded = ReleaseNotifier.readSeeded(ctx)
        val fresh = ArrayList<NewRelease>()
        var failed = 0
        for ((i, artist) in artists.withIndex()) {
            if (i > 0) delay(400) // jangan menembak banyak permintaan sekaligus
            val found = try {
                container.innerTube.newReleases(artist.title, minYear, year + 1)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed++
                continue // gagal sesaat: artis ini dicoba lagi di pemeriksaan berikutnya
            }
            val key = ReleaseNotifier.artistKey(artist)
            if (key !in seeded) {
                // Pertama kali artis ini dicek: rilisan yang sudah ada dianggap lama.
                found.forEach { r -> r.ref.browseId?.let { seen += it } }
                seeded += key
            } else {
                found.filterTo(fresh) { r -> r.ref.browseId?.let { it !in seen } == true }
            }
        }
        val shown = if (fresh.isEmpty()) emptyList() else ReleaseNotifier.post(ctx, fresh.sortedByDescending { it.year })
        seen += shown
        ReleaseNotifier.save(ctx, seen, seeded)
        // Semua artis gagal (biasanya jaringan putus): coba lagi sebentar lagi, jangan menunggu 12 jam.
        return if (failed == artists.size && runAttemptCount < 3) Result.retry() else Result.success()
    }
}
