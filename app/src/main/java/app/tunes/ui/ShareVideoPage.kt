package app.tunes.ui

import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.graphics.toArgb
import android.graphics.Typeface
import app.tunes.share.VideoFonts
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tunes.MainViewModel
import app.tunes.R
import app.tunes.i18n.t
import app.tunes.innertube.SongItem
import app.tunes.lyrics.LyricsState
import app.tunes.lyrics.TranslationState
import app.tunes.player.PlayerState
import app.tunes.OlyunoApp
import app.tunes.share.LyricFrameRenderer
import app.tunes.share.ShareExportManager
import app.tunes.share.shareVideoFile
import app.tunes.share.VideoBg
import app.tunes.share.VideoExporter
import app.tunes.share.VideoLine
import app.tunes.share.VideoRatio
import app.tunes.share.VideoResolution
import app.tunes.share.sizeFor
import app.tunes.share.VideoStyle
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MIN_CLIP_SEC = 5

/**
 * Halaman "Bagikan video": pratinjau video lirik (diputar dengan audio lagu yang sedang diputar),
 * pilihan ukuran, durasi (Penuh / Kustom), gaya, lalu tombol Bagikan / Simpan yang membuat file MP4.
 */
@Composable
fun ShareVideoPage(
    vm: MainViewModel,
    state: PlayerState,
    song: SongItem,
    palette: SongPalette,
    useThumbnail: Boolean,
    textColor: Color,
    panelColor: Color?,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stateNow by rememberUpdatedState(state)

    // ---- lirik
    val lyrics by vm.lyrics.collectAsStateWithLifecycle()
    val translation by vm.lyricsTranslation.collectAsStateWithLifecycle()
    val translated = (translation as? TranslationState.Done)?.lines
    val ready = lyrics as? LyricsState.Ready
    val lyricsOffset by vm.lyricsOffsetMs.collectAsStateWithLifecycle()
    val lines = remember(ready, translated, lyricsOffset) { buildVideoLines(ready, translated, lyricsOffset) }

    // ---- pilihan
    var ratio by remember { mutableStateOf(VideoRatio.Story) }
    var res by remember { mutableStateOf(VideoResolution.P720) }
    var bg by remember { mutableStateOf(VideoBg.Lyrics) }
    var optTranslation by remember { mutableStateOf(false) }
    var optLetter by remember { mutableStateOf(true) }
    var optMeta by remember { mutableStateOf(true) }
    var full by remember { mutableStateOf(true) }
    var cs by remember { mutableIntStateOf(20) }
    var ce by remember { mutableIntStateOf(50) }

    val totalMs = max(state.durationMs, song.durationSec * 1000L).coerceAtLeast(MIN_CLIP_SEC * 1000L + 1000L)
    val totalSec = (totalMs / 1000L).toInt()
    val csEff = cs.coerceIn(0, totalSec - MIN_CLIP_SEC)
    val ceEff = ce.coerceIn(csEff + MIN_CLIP_SEC, totalSec)
    val clipStartMs = if (full) 0L else csEff * 1000L
    val clipEndMs = if (full) totalMs else ceEff * 1000L

    // ---- bahan gambar
    var cover by remember(song.thumbnail) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(song.thumbnail) { cover = loadCover(context, song.thumbnail) }
    // Watermark memakai logo sesuai ikon aplikasi yang dipilih pengguna.
    val iconColor = app.tunes.data.AppIcons.selected
    val logo = remember(iconColor) { BitmapFactory.decodeResource(context.resources, iconColor.logo) }
    // Font yang sama dengan halaman Lirik: diselesaikan lewat resolver Compose dari font aplikasi.
    val fontResolver = LocalFontFamilyResolver.current
    val fontFamily = MaterialTheme.typography.bodyLarge.fontFamily
    val fonts = remember(fontResolver, fontFamily) {
        fun face(weight: Int): Typeface =
            fontResolver.resolve(fontFamily, FontWeight(weight), FontStyle.Normal, FontSynthesis.All).value as Typeface
        VideoFonts(bold = face(700), semiBold = face(600), medium = face(500))
    }
    val textArgb = textColor.toArgb()
    val panelArgb = panelColor?.toArgb()
    // Tiap pemakai (pratinjau, pembuatan file) memegang renderer sendiri: keadaan gulirnya tidak boleh dibagi.
    fun newRenderer(w: Int, h: Int) = LyricFrameRenderer(
        width = w,
        height = h,
        title = song.title,
        artist = song.artist,
        lines = lines,
        palette = palette,
        useThumbnail = useThumbnail,
        cover = cover,
        logo = logo,
        style = VideoStyle(bg = bg, translation = optTranslation, perLetter = optLetter, meta = optMeta),
        textColor = textArgb,
        panelColor = panelArgb,
        fonts = fonts,
    )
    // Pratinjau digambar setengah ukuran (proporsi dp sama persis, jadi tampilannya identik dengan hasil video).
    val previewW = ratio.w / 2 // ratio.w x ratio.h = ukuran 720p; proporsi sama di semua resolusi
    val previewH = ratio.h / 2
    val previewBmp = remember(ratio) { Bitmap.createBitmap(previewW, previewH, Bitmap.Config.ARGB_8888) }
    val renderer = remember(lines, palette, useThumbnail, cover, ratio, bg, optTranslation, optLetter, optMeta, textArgb, panelArgb, fonts) {
        newRenderer(previewW, previewH)
    }
    DisposableEffect(renderer) { onDispose { renderer.release() } }

    val previewPaint = remember { android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG) }

    // ---- pemutaran pratinjau: lagu yang sedang diputar diulang di dalam rentang klip
    var pos by remember { mutableLongStateOf(0L) }
    val origPos = remember { vm.positionNow() }
    val origPlaying = remember { state.isPlaying }
    val startNow by rememberUpdatedState(clipStartMs)
    val endNow by rememberUpdatedState(clipEndMs)
    DisposableEffect(Unit) {
        onDispose {
            vm.seekTo(origPos)
            if (!origPlaying && stateNow.isPlaying) vm.togglePlay()
        }
    }
    LaunchedEffect(clipStartMs, clipEndMs) {
        pos = clipStartMs
        vm.seekTo(clipStartMs)
        if (!stateNow.isPlaying) vm.togglePlay()
    }
    LaunchedEffect(Unit) {
        var lastSeek = 0L
        while (true) {
            val p = vm.positionNow()
            val now = System.currentTimeMillis()
            if (now - lastSeek > 700L && (p >= endNow || p < startNow - 1500L)) {
                lastSeek = now
                vm.seekTo(startNow)
                pos = startNow
            } else {
                pos = p
            }
            delay(16)
        }
    }

    // ---- pembuatan file: dikerjakan ShareExportManager, jadi tidak ikut berhenti saat halaman ditutup
    // (tetap jalan di latar belakang kalau "Render video" di halaman Notifikasi nyala).
    val manager = remember { (context.applicationContext as OlyunoApp).container.shareExport }
    val exportState by manager.state.collectAsStateWithLifecycle()
    val mine = exportState.songId == song.videoId
    val exporting = exportState.running && mine
    // Tombol utama diketuk saat render: "Dijeda". Potongan yang sudah jadi tersimpan di manager,
    // jadi diketuk lagi = melanjutkan dari titik berhenti. Tombol stop = batalkan (buang semuanya).
    val paused = exportState.paused && mine
    val progress = if (mine) exportState.progress else 0f
    val lastSave = exportState.save

    // Semua pilihan yang mempengaruhi isi video; sesi lama tidak bisa dilanjutkan kalau ada yang berubah.
    val settingsKey = listOf<Any?>(
        ratio, res, bg, optTranslation, optLetter, optMeta, clipStartMs, clipEndMs, textArgb, panelArgb, song.videoId,
    )
    LaunchedEffect(settingsKey) {
        if (!exporting && paused) manager.discard()
    }

    // Halaman terlihat atau tidak: menentukan apakah menu berbagi dibuka di sini atau lewat notifikasi.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var visible by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_START -> { visible = true; manager.uiVisible = true }
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> { visible = false; manager.uiVisible = false }
                else -> {}
            }
        }
        val started = lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
        visible = started
        manager.uiVisible = started
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            manager.uiVisible = false
            manager.onPageClosed()
        }
    }
    // Render selesai saat halaman terlihat: buka menu berbagi.
    val finished = exportState.finished
    LaunchedEffect(finished, visible) {
        if (finished != null && visible) {
            shareVideoFile(context, finished.file, finished.song)
            manager.consumeFinished()
        }
    }

    /** Tombol utama saat render berjalan: jeda (potongan yang sudah jadi tersimpan). */
    fun pauseExport() = manager.pause()
    /** Tombol stop: batalkan render (berjalan atau dijeda) dan buang berkas sementaranya. */
    fun cancelExport() = manager.discard()
    fun startExport(save: Boolean) {
        if (exporting) return
        if (exportState.running) {
            TopMessages.show(t("Video lain masih dibuat"))
            return
        }
        // Tanpa lirik tersinkron video tetap dibuat (sampul, judul, artis, latar, dan watermark); hanya tunggu kalau lirik masih dimuat.
        if (lines.isEmpty() && lyrics is LyricsState.Loading) {
            TopMessages.show(t("Memuat lirik…"))
            return
        }
        if (save && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            SystemToast.show(t("Simpan butuh Android 10 ke atas, gunakan Bagikan"))
            return
        }
        val (rw, rh) = VideoExporter.resolveSize(ratio, res)
        // Salinan semua bahan gambar saat tombol diketuk: render bisa berjalan lama setelah halaman ditutup.
        val sTitle = song.title
        val sArtist = song.artist
        val sLines = lines
        val sPalette = palette
        val sUseThumbnail = useThumbnail
        val sCover = cover
        val sLogo = logo
        val sStyle = VideoStyle(bg = bg, translation = optTranslation, perLetter = optLetter, meta = optMeta)
        val sText = textArgb
        val sPanel = panelArgb
        val sFonts = fonts
        manager.start(
            ShareExportManager.Request(
                song = song,
                save = save,
                key = settingsKey,
                startMs = clipStartMs,
                endMs = clipEndMs,
                width = rw,
                height = rh,
                rendererFactory = {
                    LyricFrameRenderer(
                        width = rw,
                        height = rh,
                        title = sTitle,
                        artist = sArtist,
                        lines = sLines,
                        palette = sPalette,
                        useThumbnail = sUseThumbnail,
                        cover = sCover,
                        logo = sLogo,
                        style = sStyle,
                        textColor = sText,
                        panelColor = sPanel,
                        fonts = sFonts,
                    )
                },
            ),
        )
    }

    // ---- tampilan
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t("Kembali"), tint = MaterialTheme.colorScheme.onBackground)
                }
                Text(
                    t("Bagikan video"),
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }

            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                // Pratinjau
                BoxWithConstraints(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
                    val aspect = ratio.w.toFloat() / ratio.h
                    val boxAspect = maxWidth.value / maxHeight.value
                    val sizeMod = if (aspect > boxAspect) Modifier.width(maxWidth).aspectRatio(aspect)
                    else Modifier.height(maxHeight).aspectRatio(aspect)
                    Canvas(sizeMod.clip(RoundedCornerShape(14.dp))) {
                        val t0 = pos
                        // Digambar ke bitmap lunak dulu (blur & pudar tepi sama dengan hasil video), lalu ditampilkan.
                        renderer.draw(android.graphics.Canvas(previewBmp), t0)
                        drawIntoCanvas { c ->
                            c.nativeCanvas.drawBitmap(
                                previewBmp,
                                null,
                                android.graphics.RectF(0f, 0f, size.width, size.height),
                                previewPaint,
                            )
                        }
                    }
                }

                // Kontrol putar
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    val source = remember { MutableInteractionSource() }
                    Box(
                        Modifier
                            .size(48.dp)
                            .pressScale(source, 0.9f)
                            .pressClickable(source) { vm.togglePlay() },
                    ) {
                        PlayPauseIcon(state.isPlaying, Modifier.fillMaxSize(), tint = MaterialTheme.colorScheme.onBackground)
                    }
                    val clipLen = (clipEndMs - clipStartMs).coerceAtLeast(1L)
                    Text(
                        fmtSec(((pos - clipStartMs).coerceIn(0L, clipLen) / 1000L).toInt()),
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                    val seekSource = remember { MutableInteractionSource() }
                    val seekPressed by seekSource.collectIsPressedAsState()
                    val seekDragged by seekSource.collectIsDraggedAsState()
                    val seekBarH by androidx.compose.animation.core.animateDpAsState(
                        if (seekPressed || seekDragged) 12.dp else 4.dp,
                        androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 700f),
                        label = "shareSeekBarHeight",
                    )
                    Slider(
                        value = ((pos - clipStartMs).toFloat() / clipLen).coerceIn(0f, 1f),
                        onValueChange = { v ->
                            val p = clipStartMs + (v * clipLen).toLong()
                            pos = p
                            vm.seekTo(p)
                        },
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        interactionSource = seekSource,
                        // Tanpa bulatan penanda; garis membesar saat ditekan atau digeser.
                        thumb = { androidx.compose.foundation.layout.Spacer(Modifier.size(0.dp)) },
                        track = { sliderState ->
                            SliderDefaults.Track(
                                sliderState = sliderState,
                                modifier = Modifier.height(seekBarH),
                                colors = SliderDefaults.colors(
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.25f),
                                ),
                                thumbTrackGapSize = 0.dp,
                                trackInsideCornerSize = 0.dp,
                                drawStopIndicator = null,
                            )
                        },
                    )
                    Text(
                        fmtSec((clipLen / 1000L).toInt()),
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }

                // Ukuran video
                VideoSectionLabel(t("Rasio"))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VideoRatio.entries.forEach { r ->
                        RatioChip(r, r == ratio, Modifier.weight(1f)) { ratio = r }
                    }
                }

                // Fitur tambahan
                VideoSectionLabel(t("Fitur tambahan"))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(solidFill())
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(t("Durasi klip"), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        t("Penuh, atau pilih sendiri bagian lagunya"),
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(10.dp))
                    Segmented(listOf(t("Penuh"), t("Kustom")), if (full) 0 else 1) { full = it == 0 }
                    if (!full) {
                        Spacer(Modifier.height(14.dp))
                        ClipRange(
                            totalSec = totalSec,
                            startSec = csEff,
                            endSec = ceEff,
                            playheadSec = (pos / 1000f),
                            accent = MaterialTheme.colorScheme.primary,
                            onCommit = { s, e ->
                                cs = s
                                ce = e
                            },
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(t("Resolusi"), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        t("Lebih tajam, tapi render lebih lama dan file lebih besar"),
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(10.dp))
                    Segmented(
                        VideoResolution.entries.map { it.label },
                        res.ordinal,
                    ) { res = VideoResolution.entries[it] }
                    Spacer(Modifier.height(14.dp))
                    Text(t("Gaya latar"), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        t("Bawaan sama seperti latar halaman lirik"),
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(10.dp))
                    Segmented(
                        listOf(t("Ikut lirik"), t("Warna"), t("Gradasi")),
                        bg.ordinal,
                    ) { bg = VideoBg.entries[it] }
                    Spacer(Modifier.height(6.dp))
                    if (translated != null) {
                        ToggleRow(t("Terjemahan lirik"), optTranslation, ink = MaterialTheme.colorScheme.onBackground) { optTranslation = it }
                    } else {
                        DisabledToggleRow(
                            t("Terjemahan lirik"),
                            t("Nyalakan Terjemahkan lirik di menu lirik dulu"),
                            ink = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    ToggleRow(t("Teks menyala per huruf"), optLetter, ink = MaterialTheme.colorScheme.onBackground) { optLetter = it }
                    ToggleRow(t("Sampul dan judul"), optMeta, ink = MaterialTheme.colorScheme.onBackground) { optMeta = it }
                }
                Spacer(Modifier.height(24.dp))
            }

            // Tombol bawah
            Row(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val primary = MaterialTheme.colorScheme.primary
                Box(
                    Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (exporting || paused) primary.copy(alpha = 0.35f) else primary)
                        .clickable {
                            when {
                                exporting -> pauseExport()
                                paused -> startExport(save = lastSave)
                                else -> startExport(save = false)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (exporting || paused) {
                        Box(
                            Modifier
                                .align(Alignment.CenterStart)
                                .fillMaxHeight()
                                .fillMaxWidth(progress.coerceIn(0f, 1f))
                                .background(primary),
                        )
                    }
                    androidx.compose.foundation.layout.Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (exporting) OlyunoSpinner(size = 18.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Text(
                            when {
                                exporting -> t("Membuat video %d%%", (progress * 100).toInt())
                                paused -> t("Dijeda")
                                else -> t("Bagikan video")
                            },
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                Box(
                    Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            if (exporting || paused) {
                                Brush.verticalGradient(listOf(primary, primary))
                            } else {
                                Brush.verticalGradient(listOf(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f), MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)))
                            },
                        )
                        .clickable { if (exporting || paused) cancelExport() else startExport(save = true) },
                    contentAlignment = Alignment.Center,
                ) {
                    // Saat render berjalan atau dijeda: tombol jadi "stop" yang membatalkan render.
                    if (exporting || paused) {
                        Icon(Icons.Rounded.Stop, contentDescription = t("Berhenti"), tint = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Icon(Icons.Rounded.Download, contentDescription = t("Simpan ke Galeri"), tint = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ bagian UI

@Composable
private fun VideoSectionLabel(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp),
    )
}

@Composable
private fun RatioChip(r: VideoRatio, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val tint = if (selected) accent else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f)
    val (iw, ih) = when (r) {
        VideoRatio.Story -> 14.dp to 24.dp
        VideoRatio.Square -> 20.dp to 20.dp
        VideoRatio.Feed -> 18.dp to 22.dp
        VideoRatio.Wide -> 26.dp to 15.dp
    }
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) accent.copy(alpha = 0.18f) else solidFill())
            .border(BorderStroke(1.5.dp, if (selected) accent else Color.Transparent), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(26.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(iw, ih).border(BorderStroke(2.dp, tint), RoundedCornerShape(3.dp)))
        }
        Spacer(Modifier.height(4.dp))
        Text(r.label, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.titleSmall)
        Text(t(r.sub), color = tint, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (on) accent else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
                )
            }
        }
    }
}

/**
 * Penggeser rentang klip di atas gelombang lagu: pegangan kiri = awal, pegangan kanan = akhir, geser kotaknya
 * untuk memindahkan seluruh bagian. Garis putih = posisi putar, dan mengikuti pegangan kiri saat digeser.
 * Panjang klip minimal [MIN_CLIP_SEC] detik; boleh dipilih sampai seluruh lagu.
 */
@Composable
private fun ClipRange(
    totalSec: Int,
    startSec: Int,
    endSec: Int,
    playheadSec: Float,
    accent: Color,
    onCommit: (Int, Int) -> Unit,
) {
    val inkC = MaterialTheme.colorScheme.onBackground
    var widthPx by remember { mutableFloatStateOf(1f) }
    var dragging by remember { mutableStateOf(false) }
    var ls by remember { mutableIntStateOf(startSec) }
    var le by remember { mutableIntStateOf(endSec) }
    var target by remember { mutableIntStateOf(0) } // 0 tidak ada, 1 kiri, 2 kanan, 3 seluruh kotak
    var anchor by remember { mutableIntStateOf(0) }
    val curStart by rememberUpdatedState(startSec)
    val curEnd by rememberUpdatedState(endSec)
    val commit by rememberUpdatedState(onCommit)
    val heights = remember { FloatArray(60) { i -> 0.2f + abs(sin(i * 1.7f) * cos(i * 0.45f)) * 0.7f } }
    val shownS = if (dragging) ls else startSec
    val shownE = if (dragging) le else endSec
    val padPxState = with(LocalDensity.current) { 8.dp.toPx() }

    Column {
        Box(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
                .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(totalSec) {
                    val slop = 28.dp.toPx()
                    fun secAt(x: Float): Int {
                        val inner = (widthPx - padPxState * 2f).coerceAtLeast(1f)
                        return (((x - padPxState) / inner) * totalSec).roundToInt().coerceIn(0, totalSec)
                    }
                    fun xAt(sec: Int): Float = padPxState + sec.toFloat() / totalSec * (widthPx - padPxState * 2f)
                    detectDragGestures(
                        onDragStart = { p ->
                            ls = curStart
                            le = curEnd
                            val xs = xAt(ls)
                            val xe = xAt(le)
                            val dl = abs(p.x - xs)
                            val dr = abs(p.x - xe)
                            target = when {
                                dl <= slop && dl <= dr -> 1
                                dr <= slop -> 2
                                p.x in xs..xe -> 3
                                else -> 0
                            }
                            if (target == 3) anchor = secAt(p.x) - ls
                            dragging = target != 0
                        },
                        onDragEnd = {
                            if (dragging) onCommitSafe(commit, ls, le)
                            dragging = false
                            target = 0
                        },
                        onDragCancel = {
                            dragging = false
                            target = 0
                        },
                        onDrag = { change, _ ->
                            if (target != 0) {
                                change.consume()
                                val s = secAt(change.position.x)
                                when (target) {
                                    1 -> ls = minOf(s, le - MIN_CLIP_SEC).coerceAtLeast(0)
                                    2 -> le = maxOf(s, ls + MIN_CLIP_SEC).coerceAtMost(totalSec)
                                    else -> {
                                        val len = le - ls
                                        ls = (s - anchor).coerceIn(0, totalSec - len)
                                        le = ls + len
                                    }
                                }
                            }
                        },
                    )
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val padPx = 8.dp.toPx()
                val inner = size.width - padPx * 2f
                fun xAt(sec: Float) = padPx + sec / totalSec * inner
                val n = heights.size
                heights.forEachIndexed { i, hh ->
                    val cx = padPx + (i + 0.5f) / n * inner
                    val bw = inner / n * 0.55f
                    val bh = size.height * hh
                    drawRoundRect(
                        inkC.copy(alpha = 0.2f),
                        Offset(cx - bw / 2f, (size.height - bh) / 2f),
                        Size(bw, bh),
                        CornerRadius(bw / 2f),
                    )
                }
                val xs = xAt(shownS.toFloat())
                val xe = xAt(shownE.toFloat())
                val corner = CornerRadius(10.dp.toPx())
                drawRoundRect(accent.copy(alpha = 0.25f), Offset(xs, 0f), Size(xe - xs, size.height), corner)
                drawRoundRect(accent, Offset(xs, 0f), Size(xe - xs, size.height), corner, style = Stroke(2.dp.toPx()))
                // Garis putih: mengikuti pegangan kiri saat digeser, selain itu posisi putar di dalam kotak.
                val head = if (dragging) shownS.toFloat() else playheadSec.coerceIn(shownS.toFloat(), shownE.toFloat())
                val px = xAt(head)
                drawLine(inkC, Offset(px, 0f), Offset(px, size.height), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                val handleW = 14.dp.toPx()
                val handleH = 34.dp.toPx()
                drawRoundRect(accent, Offset(xs - handleW / 2f, (size.height - handleH) / 2f), Size(handleW, handleH), CornerRadius(handleW / 2f))
                drawRoundRect(accent, Offset(xe - handleW / 2f, (size.height - handleH) / 2f), Size(handleW, handleH), CornerRadius(handleW / 2f))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            RangeStat(t("Mulai"), fmtSec(shownS))
            RangeStat(t("Panjang"), fmtSec(shownE - shownS))
            RangeStat(t("Selesai"), fmtSec(shownE))
        }
    }
}

private fun onCommitSafe(commit: (Int, Int) -> Unit, s: Int, e: Int) = commit(s, e)

@Composable
private fun RangeStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f), style = MaterialTheme.typography.labelSmall)
        Text(value, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.titleMedium)
    }
}

// ------------------------------------------------------------------- bantuan

private fun fmtSec(sec: Int): String = "${sec / 60}:${(sec % 60).toString().padStart(2, '0')}"

/** Baris lirik yang bisa dijadikan video: harus tersinkron; baris kosong dibuang. */
private fun buildVideoLines(ready: LyricsState.Ready?, translations: List<String>?, offsetMs: Int): List<VideoLine> {
    if (ready == null || !ready.synced) return emptyList()
    // Sama dengan halaman Lirik: semua baris tersinkron dipertahankan (teks kosong = jeda "• • •"),
    // terjemahan diambil sesuai nomor barisnya. Pengurutan stabil, jadi nomor baris asli tidak tertukar.
    val out = ArrayList<VideoLine>()
    ready.lines.forEachIndexed { i, l ->
        if (l.timeMs < 0) return@forEachIndexed
        // Geseran lirik per lagu: baris ini dinyanyikan di (waktu lirik - geseran) pada audio.
        val words = if (offsetMs == 0) l.words else l.words.map {
            it.copy(startMs = (it.startMs - offsetMs).coerceAtLeast(0L), endMs = (it.endMs - offsetMs).coerceAtLeast(0L))
        }
        out += VideoLine((l.timeMs - offsetMs).coerceAtLeast(0L), l.text, translations?.getOrNull(i), words)
    }
    return out.sortedBy { it.startMs }
}

private suspend fun loadCover(context: Context, url: String?): Bitmap? {
    if (url == null) return null
    return withContext(Dispatchers.IO) {
        val request = ImageRequest.Builder(context).data(url).size(256).allowHardware(false).build()
        val drawable = (context.imageLoader.execute(request) as? SuccessResult)?.drawable
        runCatching {
            val src = (drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
            src?.copy(Bitmap.Config.ARGB_8888, false)
        }.getOrNull()
    }
}

/** Ikon status bar & navigasi untuk halaman dialog (Dialog punya jendela sendiri): gelap di latar terang, terang di latar gelap. */
@Composable
internal fun DialogSystemBars() {
    val view = androidx.compose.ui.platform.LocalView.current
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    androidx.compose.runtime.SideEffect {
        val w = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window ?: return@SideEffect
        // r91: jendela dialog digambar penuh sampai bawah status bar dan navigasi, bar sistem transparan (tidak ada strip hitam di atas
        // dan celah di bawah yang memperlihatkan layar di belakangnya).
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(w, false)
        w.setLayout(android.view.WindowManager.LayoutParams.MATCH_PARENT, android.view.WindowManager.LayoutParams.MATCH_PARENT)
        w.clearFlags(
            android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS or
                android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION,
        )
        w.addFlags(
            android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS,
        )
        w.statusBarColor = android.graphics.Color.TRANSPARENT
        w.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            w.isStatusBarContrastEnforced = false
            w.isNavigationBarContrastEnforced = false
        }
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            val lp = w.attributes
            lp.layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            w.attributes = lp
        }
        val c = androidx.core.view.WindowCompat.getInsetsController(w, view)
        c.isAppearanceLightStatusBars = !dark
        c.isAppearanceLightNavigationBars = !dark
    }
}
