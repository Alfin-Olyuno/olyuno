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
import android.view.View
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
        if (action == ACTION_SHOW_CONTROLS) {
            revealControls(context.applicationContext)
            return
        }
        if (action != ACTION_PLAY_PAUSE && action != ACTION_NEXT && action != ACTION_PREV && action != ACTION_LIKE) return
        val pending = goAsync()
        val future = MediaController.Builder(
            context.applicationContext,
            SessionToken(context, ComponentName(context, PlaybackService::class.java)),
        ).buildAsync()
        future.addListener({
            try {
                val c = future.get()
                when (action) {
                    ACTION_PLAY_PAUSE -> {
                        if (c.playWhenReady) c.pause() else c.play()
                        // Widget 1x1: tombol tetap terlihat sebentar setelah ditekan.
                        if (controlsVisible(context)) revealControls(context.applicationContext)
                    }
                    ACTION_NEXT -> c.seekToNext()
                    ACTION_PREV -> c.seekToPrevious()
                    ACTION_LIKE -> likeCurrent(context.applicationContext, c.currentMediaItem)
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

    /** Suka / batal suka lagu yang sedang diputar, sama seperti tombol hati di layar pemutar (termasuk sinkron ke akun). */
    private fun likeCurrent(app: Context, item: androidx.media3.common.MediaItem?) {
        item ?: return
        val container = (app as app.tunes.OlyunoApp).container
        val song = item.toSongItem()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val nowLiked = container.songs.toggleLike(song)
            setLiked(app, nowLiked)
            runCatching { container.sync.pushLike(song.videoId, nowLiked) }
        }
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "app.tunes.widget.PLAY_PAUSE"
        const val ACTION_NEXT = "app.tunes.widget.NEXT"
        const val ACTION_PREV = "app.tunes.widget.PREV"
        const val ACTION_LIKE = "app.tunes.widget.LIKE"
        const val ACTION_SHOW_CONTROLS = "app.tunes.widget.SHOW_CONTROLS"
        private const val CONTROLS_MS = 3_000L
        private const val PREFS = "widget_state"
        private const val COVER_FILE = "widget_cover.jpg"

        /** Pengaturan tampilan widget (dipakai [app.tunes.WidgetConfigActivity]); berlaku untuk semua widget Olyuno. */
        data class Look(
            val cover: Boolean = true,
            val title: Boolean = true,
            val artist: Boolean = true,
            val buttons: Boolean = true,
            val like: Boolean = true,
            /** Kepekatan latar 30..100 (%). */
            val opacity: Int = 90,
        )

        fun look(ctx: Context): Look {
            val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return Look(
                cover = p.getBoolean("show_cover", true),
                title = p.getBoolean("show_title", true),
                artist = p.getBoolean("show_artist", true),
                buttons = p.getBoolean("show_buttons", true),
                like = p.getBoolean("show_like", true),
                opacity = p.getInt("opacity", 90).coerceIn(30, 100),
            )
        }

        fun saveLook(ctx: Context, l: Look) {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean("show_cover", l.cover).putBoolean("show_title", l.title)
                .putBoolean("show_artist", l.artist).putBoolean("show_buttons", l.buttons).putBoolean("show_like", l.like)
                .putInt("opacity", l.opacity).apply()
            refresh(ctx)
        }

        /** Status suka lagu sekarang (diisi service dari database) supaya hati di widget ikut terisi / kosong. */
        fun setLiked(ctx: Context, liked: Boolean) {
            val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (p.getBoolean("liked", false) == liked) return
            p.edit().putBoolean("liked", liked).apply()
            refresh(ctx)
        }

        fun hasWidgets(ctx: Context): Boolean {
            val m = AppWidgetManager.getInstance(ctx)
            return m.getAppWidgetIds(ComponentName(ctx, OlyunoWidget::class.java)).isNotEmpty() ||
                m.getAppWidgetIds(ComponentName(ctx, OlyunoWidgetSquare::class.java)).isNotEmpty()
        }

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
            refreshSquare(ctx, manager)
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
            val look = look(ctx)
            views.setViewVisibility(R.id.widget_cover, if (look.cover) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.widget_title, if (look.title) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.widget_artist, if (look.artist) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.widget_prev, if (look.buttons) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.widget_next, if (look.buttons) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.widget_like, if (look.like && hasSong) View.VISIBLE else View.GONE)
            views.setImageViewResource(
                R.id.widget_like,
                if (prefs.getBoolean("liked", false)) R.drawable.ic_widget_heart_filled else R.drawable.ic_widget_heart,
            )
            views.setOnClickPendingIntent(R.id.widget_like, broadcast(ctx, ACTION_LIKE))
            views.setInt(R.id.widget_bg, "setImageAlpha", look.opacity * 255 / 100)
            views.setImageViewResource(R.id.widget_play, if (playing) R.drawable.ic_island_pause else R.drawable.ic_island_play)

            val cover = File(ctx.cacheDir, COVER_FILE)
            if (hasSong && prefs.getBoolean("cover_ready", false) && cover.exists()) {
                BitmapFactory.decodeFile(cover.path)?.let { views.setImageViewBitmap(R.id.widget_cover, it) }
            } else {
                views.setImageViewResource(R.id.widget_cover, app.tunes.data.AppIcons.current(ctx).launcher)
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

        private fun controlsVisible(ctx: Context): Boolean =
            System.currentTimeMillis() < ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("controls_until", 0L)

        private val ui = Handler(Looper.getMainLooper())
        private var sqAlpha = 0f // 0 = tombol tersembunyi, 1 = terlihat penuh
        private var sqOn = false
        private var fadeToken = 0
        private var hideTask: Runnable? = null
        private const val FADE_STEPS = 8
        private const val FADE_STEP_MS = 32L

        /** Widget 1x1: munculkan tombol putar / jeda di tengah dengan fade, lalu hilang dengan fade setelah [CONTROLS_MS]. */
        private fun revealControls(app: Context) {
            val until = System.currentTimeMillis() + CONTROLS_MS
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong("controls_until", until).apply()
            hideTask?.let { ui.removeCallbacks(it) }
            // Ketukan berikutnya memperpanjang waktu: jadwal sembunyi lama diganti yang baru.
            val task = Runnable {
                if (!controlsVisible(app)) { sqOn = false; fadeSquare(app, 0f) }
            }
            hideTask = task
            ui.postDelayed(task, CONTROLS_MS + 100L)
            if (!sqOn) { sqOn = true; fadeSquare(app, 1f) } else refresh(app)
        }

        private fun fadeSquare(app: Context, to: Float) {
            val token = ++fadeToken
            val from = sqAlpha
            val manager = AppWidgetManager.getInstance(app)
            refreshSquare(app, manager) // memasang ketukan sesuai status (tombol aktif / hanya memunculkan)
            val ids = manager.getAppWidgetIds(ComponentName(app, OlyunoWidgetSquare::class.java))
            if (ids.isEmpty()) { sqAlpha = to; return }
            fun step(i: Int) {
                if (token != fadeToken) return
                val f = i / FADE_STEPS.toFloat()
                sqAlpha = from + (to - from) * (f * f * (3f - 2f * f)) // smoothstep
                val v = RemoteViews(app.packageName, R.layout.widget_square)
                v.setFloat(R.id.widget_sq_scrim, "setAlpha", sqAlpha)
                v.setFloat(R.id.widget_sq_play, "setAlpha", sqAlpha)
                manager.partiallyUpdateAppWidget(ids, v)
                if (i < FADE_STEPS) ui.postDelayed({ step(i + 1) }, FADE_STEP_MS) else refreshSquare(app, manager)
            }
            step(1)
        }

        private fun refreshSquare(ctx: Context, manager: AppWidgetManager) {
            val component = ComponentName(ctx, OlyunoWidgetSquare::class.java)
            if (manager.getAppWidgetIds(component).isEmpty()) return
            val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val hasSong = !prefs.getString("title", null).isNullOrBlank()
            val playing = prefs.getBoolean("playing", false) && hasSong
            val opacity = look(ctx).opacity
            val views = RemoteViews(ctx.packageName, R.layout.widget_square)
            val cover = File(ctx.cacheDir, COVER_FILE)
            val hasCover = hasSong && prefs.getBoolean("cover_ready", false) && cover.exists()
            if (hasCover) {
                BitmapFactory.decodeFile(cover.path)?.let { views.setImageViewBitmap(R.id.widget_sq_cover, it) }
            }
            views.setImageViewResource(R.id.widget_sq_icon, app.tunes.data.AppIcons.current(ctx).launcher)
            views.setInt(R.id.widget_sq_bg, "setImageAlpha", opacity * 255 / 100)
            views.setFloat(R.id.widget_sq_cover, "setAlpha", opacity / 100f)
            views.setViewVisibility(R.id.widget_sq_cover, if (hasCover) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.widget_sq_icon, if (hasCover) View.GONE else View.VISIBLE)
            // Scrim dan tombol selalu ada tetapi transparan; munculnya lewat fade ([fadeSquare]).
            val a = if (hasSong) sqAlpha else 0f
            views.setFloat(R.id.widget_sq_scrim, "setAlpha", a)
            views.setFloat(R.id.widget_sq_play, "setAlpha", a)
            views.setImageViewResource(R.id.widget_sq_play, if (playing) R.drawable.ic_island_pause else R.drawable.ic_island_play)
            // Tombol tersembunyi hanya memunculkan kontrol (tidak ikut memutar / menjeda tanpa sengaja).
            views.setOnClickPendingIntent(R.id.widget_sq_play, broadcast(ctx, if (sqOn) ACTION_PLAY_PAUSE else ACTION_SHOW_CONTROLS))
            // Belum ada lagu: ketuk membuka aplikasi. Ada lagu: ketuk memunculkan tombol putar / jeda.
            val tap = if (hasSong) broadcast(ctx, ACTION_SHOW_CONTROLS) else PendingIntent.getActivity(
                ctx, 1, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.widget_sq_root, tap)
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
