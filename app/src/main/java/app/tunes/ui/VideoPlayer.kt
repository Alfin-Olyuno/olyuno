package app.tunes.ui

import android.app.Activity
import android.view.ViewGroup
import android.content.pm.ActivityInfo
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import app.tunes.MainViewModel
import app.tunes.i18n.t
import app.tunes.innertube.SongItem
import app.tunes.lyrics.LyricsState
import app.tunes.player.PlayerState
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Mode Video di halaman pemutar. Audio tetap dari pemutar utama (Ekualiser, latar belakang, notifikasi,
 * Dynamic Island tidak berubah). Gambarnya dari satu ExoPlayer kedua yang dibisukan dan diikutkan ke
 * posisi pemutar utama, jadi tidak ada suara ganda dan geser/jeda/ganti lagu selalu searah.
 */
@Stable
class VideoHolder(val player: ExoPlayer) {
    var ready by mutableStateOf(false)      // frame pertama sudah tampil
    var buffering by mutableStateOf(true)
    var failed by mutableStateOf(false)
}

/** Dibuat hanya saat [active]; dilepas otomatis saat tidak aktif, ganti lagu, atau [retryKey] berubah. */
@OptIn(UnstableApi::class)
@Composable
fun rememberVideoHolder(vm: MainViewModel, song: SongItem, active: Boolean, retryKey: Int): VideoHolder? {
    val context = LocalContext.current
    val holder = remember(active, song.videoId, retryKey) {
        if (!active) return@remember null
        val player = ExoPlayer.Builder(context)
            .setMediaSourceFactory(ProgressiveMediaSource.Factory(vm.videoDataSourceFactory()))
            .build()
        val h = VideoHolder(player)
        player.volume = 0f
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
            .build()
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                h.buffering = state == Player.STATE_BUFFERING || state == Player.STATE_IDLE
            }
            override fun onRenderedFirstFrame() { h.ready = true }
            override fun onPlayerError(error: PlaybackException) { h.failed = true }
        })
        player.setMediaItem(MediaItem.fromUri("tunes://${song.videoId}"))
        player.playWhenReady = false
        player.prepare()
        h
    }
    DisposableEffect(holder) { onDispose { holder?.player?.release() } }
    return holder
}

/** Menjaga video searah dengan audio. Berhenti sendiri saat app di latar (hemat data). */
@Composable
fun VideoSyncEffect(vm: MainViewModel, holder: VideoHolder?, isPlaying: Boolean) {
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(holder, isPlaying) {
        val h = holder ?: return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                while (true) {
                    val target = vm.positionNow()
                    if (abs(h.player.currentPosition - target) > 700L) h.player.seekTo(target)
                    h.player.playWhenReady = isPlaying && !h.failed
                    delay(400)
                }
            } finally {
                h.player.playWhenReady = false
            }
        }
    }
}

/** Permukaan gambar. [enabled] false = dilepas (dipakai saat pindah ke layar penuh). */
@Composable
fun VideoSurface(holder: VideoHolder, enabled: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val view = remember { TextureView(context) }
    DisposableEffect(holder, enabled) {
        if (enabled) holder.player.setVideoTextureView(view)
        onDispose { holder.player.clearVideoTextureView(view) }
    }
    AndroidView(factory = { view }, modifier = modifier)
}

/** Tombol polos di atas video: hanya ikon putih (tanpa lingkaran / bingkai). [size] = area ketuk; ikon 80% darinya. */
@Composable
private fun GlassButton(
    icon: ImageVector,
    desc: String,
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Tidak null = tombol putar/jeda: ikon bergantian memudar mengikuti status, [icon] diabaikan. */
    playing: Boolean? = null,
) {
    // Mengecil sedikit saat ditekan (ikut Animasi smooth), lalu kembali dengan pegas lembut.
    val source = remember { MutableInteractionSource() }
    val iconSize = size * 0.8f
    Box(
        modifier
            .pressScale(source, 0.9f)
            .size(size)
            .pressClickable(source, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (playing != null) {
            PlayPauseIcon(playing, Modifier.size(iconSize), tint = Color.White)
        } else {
            Icon(icon, contentDescription = desc, tint = Color.White, modifier = Modifier.size(iconSize))
        }
    }
}

/**
 * Video di halaman pemutar. Awalnya tanpa kontrol. Ketuk video = kontrol muncul; ketuk lagi = langsung hilang (tanpa menunggu).
 * Kalau dibiarkan, kontrol hilang sendiri setelah 3 detik. Cover tetap di bawah sampai frame pertama tampil.
 */
@Composable
fun VideoStage(
    vm: MainViewModel,
    holder: VideoHolder,
    isPlaying: Boolean,
    surfaceEnabled: Boolean,
    onFullscreen: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Awalnya tersembunyi: pindah ke Video tidak langsung memunculkan tombol; ketuk video untuk memunculkan.
    var controls by remember { mutableStateOf(false) }
    var touch by remember { mutableStateOf(0) }
    LaunchedEffect(controls, touch) {
        if (controls) {
            delay(3000)
            controls = false
        }
    }
    Box(
        modifier
            .background(Color.Black)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                controls = !controls
                touch++
            },
    ) {
        VideoSurface(holder, surfaceEnabled, Modifier.fillMaxSize().alpha(if (holder.ready) 1f else 0f))
        if (holder.buffering && !holder.failed) {
            OlyunoSpinner(Modifier.align(Alignment.Center), size = 30.dp)
        }
        if (holder.failed) {
            Column(
                Modifier.align(Alignment.Center).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(t("Video tidak bisa dimuat"), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    t("Ketuk untuk coba lagi"),
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp).softClickable(pressedScale = 0.95f, onClick = onRetry),
                )
            }
        }
        AnimatedVisibility(
            visible = controls && !holder.failed,
            modifier = Modifier.fillMaxSize(),
            enter = smoothEnter(fadeIn(tween(250))),
            exit = smoothExit(fadeOut(tween(200))),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(0.28f), Color.Black.copy(0.14f), Color.Black.copy(0.36f)))),
            ) {
                GlassButton(
                    IosIcons.Play,
                    t("Putar / jeda"), 64.dp,
                    onClick = { vm.togglePlay(); touch++ },
                    modifier = Modifier.align(Alignment.Center),
                    playing = isPlaying,
                )
                GlassButton(
                    Icons.Rounded.Fullscreen, t("Layar penuh"), 40.dp,
                    onClick = onFullscreen,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                )
            }
        }
    }
}

/** Layar penuh miring. Kontrol: Tutup, putar/jeda, sebelum/berikut, slider; lirik yang jalan jadi subtitle. */
@Composable
fun VideoFullscreen(
    vm: MainViewModel,
    holder: VideoHolder,
    song: SongItem,
    state: PlayerState,
    onClose: () -> Unit,
    onRetry: () -> Unit,
) {
    val activity = LocalContext.current.findActivity()
    DisposableEffect(Unit) {
        val old = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose { activity?.requestedOrientation = old }
    }
    // Layar penuh digambar sebagai lapisan di atas jendela Activity (bukan Dialog), karena jendela Dialog
    // di beberapa perangkat tetap menyisakan bingkai (tepi atas/bawah/samping bolong). Jendela Activity
    // sudah edge-to-edge, jadi di sini cukup sembunyikan bar sistem dan izinkan layout sampai area notch.
    DisposableEffect(activity) {
        val act = activity ?: return@DisposableEffect onDispose {}
        val w = act.window
        val oldCutout = if (android.os.Build.VERSION.SDK_INT >= 28) w.attributes.layoutInDisplayCutoutMode else 0
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            w.attributes = w.attributes.apply {
                layoutInDisplayCutoutMode =
                    if (android.os.Build.VERSION.SDK_INT >= 30) {
                        android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    } else {
                        android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
            }
        }
        val ctrl = WindowInsetsControllerCompat(w, w.decorView)
        ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctrl.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            ctrl.show(WindowInsetsCompat.Type.systemBars())
            if (android.os.Build.VERSION.SDK_INT >= 28) {
                w.attributes = w.attributes.apply { layoutInDisplayCutoutMode = oldCutout }
            }
        }
    }
    val parent = rememberCompositionContext()
    val holderNow = rememberUpdatedState(holder)
    val songNow = rememberUpdatedState(song)
    val stateNow = rememberUpdatedState(state)
    val closeNow = rememberUpdatedState(onClose)
    val retryNow = rememberUpdatedState(onRetry)
    DisposableEffect(activity) {
        val act = activity ?: return@DisposableEffect onDispose {}
        val decor = act.window.decorView as? ViewGroup ?: return@DisposableEffect onDispose {}
        val overlay = ComposeView(act).apply {
            setParentCompositionContext(parent)
            setContent {
                BackHandler { closeNow.value() }
                VideoFullscreenBody(
                    vm = vm,
                    holder = holderNow.value,
                    song = songNow.value,
                    state = stateNow.value,
                    onClose = { closeNow.value() },
                    onRetry = { retryNow.value() },
                )
            }
        }
        decor.addView(overlay, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        onDispose { decor.removeView(overlay) }
    }
}

@Composable
private fun VideoFullscreenBody(
    vm: MainViewModel,
    holder: VideoHolder,
    song: SongItem,
    state: PlayerState,
    onClose: () -> Unit,
    onRetry: () -> Unit,
) {
    var controls by remember { mutableStateOf(true) }
    var touch by remember { mutableStateOf(0) }
    // Garis durasi sedang ditekan / digeser: kontrol tidak boleh memudar. Hitungan 3 detik mulai lagi setelah dilepas.
    var scrubbing by remember { mutableStateOf(false) }
    LaunchedEffect(controls, touch, scrubbing) {
        if (controls && !scrubbing) {
            delay(3000)
            controls = false
        }
    }
    val lyrics by vm.lyrics.collectAsStateWithLifecycle()
    val offset by vm.lyricsOffsetMs.collectAsStateWithLifecycle()
    val position by vm.position.collectAsStateWithLifecycle()
    val line = remember(lyrics, position, offset) { currentLyricLine(lyrics, position + offset) }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                controls = !controls
                touch++
            },
    ) {
        VideoSurface(holder, true, Modifier.fillMaxSize().alpha(if (holder.ready) 1f else 0f))
        if (holder.buffering && !holder.failed) {
            OlyunoSpinner(Modifier.align(Alignment.Center), size = 36.dp)
        }
        if (holder.failed) {
            Text(
                t("Ketuk untuk coba lagi"),
                color = Color.White,
                modifier = Modifier.align(Alignment.Center).softClickable(pressedScale = 0.95f, onClick = onRetry).padding(16.dp),
            )
        }
        // Subtitle: naik-turun halus mengikuti kontrol, dan ganti baris dengan pudar silang (ikut Animasi smooth).
        val subtitleBottom by animateDpAsState(
            if (controls) 72.dp else 28.dp,
            smoothSpec(tween(250, easing = FastOutSlowInEasing)),
            label = "fsSubtitleBottom",
        )
        Crossfade(
            targetState = line,
            modifier = Modifier.fillMaxSize(),
            animationSpec = smoothSpec(tween(180)),
            label = "fsSubtitle",
        ) { l ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                if (l.isNotBlank()) {
                    Text(
                        l,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 48.dp, end = 48.dp, bottom = subtitleBottom),
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = controls,
            modifier = Modifier.fillMaxSize(),
            enter = smoothEnter(fadeIn(tween(250))),
            exit = smoothExit(fadeOut(tween(200))),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(0.45f), Color.Black.copy(0.18f), Color.Black.copy(0.18f), Color.Black.copy(0.55f)))),
            ) {
                Row(Modifier.align(Alignment.TopStart).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlassButton(Icons.Rounded.FullscreenExit, t("Tutup"), 44.dp, onClick = onClose)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(song.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(song.artist, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(
                    Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(36.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassButton(IosIcons.SkipPrevious, t("Sebelumnya"), 56.dp, onClick = { vm.previous(); touch++ })
                    GlassButton(
                        IosIcons.Play,
                        t("Putar / jeda"), 76.dp,
                        onClick = { vm.togglePlay(); touch++ },
                        playing = state.isPlaying,
                    )
                    GlassButton(IosIcons.SkipNext, t("Berikutnya"), 56.dp, onClick = { vm.next(); touch++ })
                }
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp)) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.material3.LocalContentColor provides Color.White,
                    ) {
                        SeekBar(
                            positionMs = position,
                            durationMs = state.durationMs,
                            isPlaying = state.isPlaying,
                            accent = Color.White,
                            trackBase = Color.White,
                            baseTrackAlpha = 0.28f,
                            onSeek = { vm.seekTo(it); touch++ },
                            onActiveChange = { scrubbing = it },
                        )
                    }
                }
            }
        }
    }

}

/** Baris lirik yang sedang jalan di [posMs]; kosong kalau belum mulai atau lirik tidak tersinkron. */
private fun currentLyricLine(state: LyricsState, posMs: Long): String {
    val ready = state as? LyricsState.Ready ?: return ""
    if (!ready.synced) return ""
    return ready.lines.lastOrNull { it.timeMs in 0..posMs }?.text.orEmpty()
}

/** Pil "Audio | Video": thumb putih meluncur halus. [enabled] false (lagu perangkat) = Video redup dan tidak bisa diketuk. */
@Composable
fun AudioVideoPill(
    video: Boolean,
    enabled: Boolean,
    checking: Boolean,
    onChange: (Boolean) -> Unit,
    onDisabledClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val itemW = 74.dp
    val shift by animateDpAsState(
        if (video || checking) itemW else 0.dp,
        smoothSpec(tween(450)),
        label = "avPill",
    )
    Box(
        modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .padding(3.dp),
    ) {
        Box(
            Modifier
                .offset(x = shift)
                .width(itemW)
                .size(width = itemW, height = 32.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
        Row {
            PillLabel(t("Audio"), selected = !video && !checking, enabled = true, width = itemW) { onChange(false) }
            PillLabel(
                t("Video"), selected = video || checking, enabled = enabled, width = itemW,
                spinner = checking, onDisabledClick = onDisabledClick,
            ) { onChange(true) }
        }
    }
}

@Composable
private fun PillLabel(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    width: Dp,
    spinner: Boolean = false,
    onDisabledClick: () -> Unit = {},
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(width = width, height = 32.dp)
            .softClickable(pressedScale = 0.95f, shape = CircleShape) { if (enabled) onClick() else onDisabledClick() }
            .clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 13.sp,
            color = when {
                selected -> Color.Black
                enabled -> Color.White.copy(alpha = 0.8f)
                else -> Color.White.copy(alpha = 0.35f)
            },
        )
        if (spinner) OlyunoSpinner(Modifier.padding(start = 6.dp), size = 13.dp, color = Color.Black)
      }
    }
}

/**
 * Spinner khas Olyuno: cincin tipis samar di belakang, busur putih berujung bulat yang berputar halus
 * sambil memanjang dan memendek pelan (bukan lingkaran Material bawaan). Dipakai saat video memuat dan saat coba lagi.
 */
@Composable
fun OlyunoSpinner(modifier: Modifier = Modifier, size: Dp = 30.dp, color: Color = Color.White) {
    val tr = rememberInfiniteTransition(label = "olyunoSpinner")
    val angle by tr.animateFloat(0f, 360f, infiniteRepeatable(tween(950, easing = LinearEasing)), label = "spin")
    val sweep by tr.animateFloat(
        70f, 130f,
        infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sweep",
    )
    Canvas(modifier.size(size)) {
        val w = this.size.minDimension * 0.1f
        val inset = w / 2
        val arcSize = Size(this.size.width - w, this.size.height - w)
        drawArc(color.copy(alpha = 0.22f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w))
        drawArc(color, angle - 90f, sweep, false, Offset(inset, inset), arcSize, style = Stroke(w, cap = StrokeCap.Round))
    }
}
