package app.tunes.player

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.tunes.MainActivity
import app.tunes.R
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.File

/**
 * Widget layar utama: sampul, judul, artis, dan tombol sebelumnya / putar-jeda / berikutnya.
 * Service pemutar memanggil [publish] tiap lagu atau status putar berubah; tombol mengirim perintah ke sesi
 * media lewat [MediaController], jadi skip dari widget ikut aturan yang sama dengan tombol di notifikasi.
 */
class OlyunoWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        refresh(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action != ACTION_PLAY_PAUSE && action != ACTION_NEXT && action != ACTION_PREV) return
        val pending = goAsync()
        val future = MediaController.Builder(
            context.applicationContext,
            SessionToken(context, ComponentName(context, PlaybackService::class.java)),
        ).buildAsync()
        future.addListener({
            try {
                val c = future.get()
                when (action) {
                    ACTION_PLAY_PAUSE -> if (c.playWhenReady) c.pause() else c.play()
                    ACTION_NEXT -> c.seekToNext()
                    ACTION_PREV -> c.seekToPrevious()
                }
                // Beri waktu perintah sampai ke service sebelum koneksi ditutup.
                Handler(Looper.getMainLooper()).postDelayed({
                    c.release()
                    pending.finish()
                }, 600L)
            } catch (e: Exception) {
                pending.finish()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "app.tunes.widget.PLAY_PAUSE"
        const val ACTION_NEXT = "app.tunes.widget.NEXT"
        const val ACTION_PREV = "app.tunes.widget.PREV"
        private const val PREFS = "widget_state"
        private const val COVER_FILE = "widget_cover.jpg"

        /** Simpan status terbaru lalu perbarui widget. Sampul dimuat di belakang layar kalau URL-nya berganti. */
        fun publish(ctx: Context, scope: CoroutineScope, title: String?, artist: String?, playing: Boolean, coverUrl: String?) {
            val app = ctx.applicationContext
            val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val urlChanged = prefs.getString("cover_url", null) != coverUrl
            val edit = prefs.edit()
                .putString("title", title)
                .putString("artist", artist)
                .putBoolean("playing", playing)
                .putString("cover_url", coverUrl)
            if (urlChanged) edit.putBoolean("cover_ready", false)
            edit.apply()
            refresh(app)
            if (!urlChanged || coverUrl == null) return
            scope.launch {
                val bmp = runCatching {
                    val res = app.imageLoader.execute(
                        ImageRequest.Builder(app).data(coverUrl).size(256).allowHardware(false).build(),
                    )
                    (res as? SuccessResult)?.drawable?.toBitmap()
                }.getOrNull() ?: return@launch
                // Lagu sudah berganti saat sampul selesai dimuat: abaikan.
                if (prefs.getString("cover_url", null) != coverUrl) return@launch
                runCatching {
                    File(app.cacheDir, COVER_FILE).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
                    prefs.edit().putBoolean("cover_ready", true).apply()
                    refresh(app)
                }
            }
        }

        fun refresh(ctx: Context) {
            val manager = AppWidgetManager.getInstance(ctx)
            val component = ComponentName(ctx, OlyunoWidget::class.java)
            if (manager.getAppWidgetIds(component).isEmpty()) return
            val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val title = prefs.getString("title", null)
            val hasSong = !title.isNullOrBlank()
            val playing = prefs.getBoolean("playing", false) && hasSong

            val views = RemoteViews(ctx.packageName, R.layout.widget_player)
            views.setTextViewText(R.id.widget_title, if (hasSong) title else ctx.getString(R.string.app_name))
            views.setTextViewText(
                R.id.widget_artist,
                if (hasSong) prefs.getString("artist", "").orEmpty() else ctx.getString(R.string.widget_idle_hint),
            )
            views.setImageViewResource(R.id.widget_play, if (playing) R.drawable.ic_island_pause else R.drawable.ic_island_play)

            val cover = File(ctx.cacheDir, COVER_FILE)
            if (hasSong && prefs.getBoolean("cover_ready", false) && cover.exists()) {
                BitmapFactory.decodeFile(cover.path)?.let { views.setImageViewBitmap(R.id.widget_cover, it) }
            } else {
                views.setImageViewResource(R.id.widget_cover, R.mipmap.ic_launcher)
            }

            views.setOnClickPendingIntent(R.id.widget_play, broadcast(ctx, ACTION_PLAY_PAUSE))
            views.setOnClickPendingIntent(R.id.widget_next, broadcast(ctx, ACTION_NEXT))
            views.setOnClickPendingIntent(R.id.widget_prev, broadcast(ctx, ACTION_PREV))
            val open = PendingIntent.getActivity(
                ctx,
                0,
                Intent(ctx, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(MainActivity.EXTRA_OPEN_PLAYER, hasSong),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)
            manager.updateAppWidget(component, views)
        }

        private fun broadcast(ctx: Context, action: String): PendingIntent =
            PendingIntent.getBroadcast(
                ctx,
                action.hashCode(),
                Intent(ctx, OlyunoWidget::class.java).setAction(action),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
    }
}
