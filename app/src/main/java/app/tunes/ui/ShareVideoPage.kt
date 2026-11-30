package app.tunes.ui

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import app.tunes.share.LyricFrameRenderer
import app.tunes.share.VideoBg
import app.tunes.share.VideoExporter
import app.tunes.share.VideoLine
import app.tunes.share.VideoRatio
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
    val lines = remember(ready, translated) { buildVideoLines(ready, translated) }

    // ---- pilihan
    var ratio by remember { mutableStateOf(VideoRatio.Story) }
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
    val logo = remember { BitmapFactory.decodeResource(context.resources, R.drawable.ic_olyuno_logo) }
    val renderer = remember(lines, palette, useThumbnail, cover, ratio, bg, optTranslation, optLetter, optMeta) {
        LyricFrameRenderer(
            width = ratio.w,
            height = ratio.h,
            title = song.title,
            artist = song.artist,
            lines = lines,
            palette = palette,
            useThumbnail = useThumbnail,
            cover = cover,
            logo = logo,
            style = VideoStyle(bg = bg, translation = optTranslation, perLetter = optLetter, meta = optMeta),
        )
    }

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

    // ---- pembuatan file
    var exporting by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    fun startExport(save: Boolean) {
        if (exporting) return
        if (lines.isEmpty()) {
            Toast.makeText(context, t("Lirik tersinkron belum tersedia untuk lagu ini"), Toast.LENGTH_SHORT).show()
            return
        }
        if (save && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            Toast.makeText(context, t("Simpan butuh Android 10 ke atas, gunakan Bagikan"), Toast.LENGTH_LONG).show()
            return
        }
        exporting = true
        progress = 0f
        val rend = renderer
        val from = clipStartMs
        val to = clipEndMs
        scope.launch {
            val dir = File(context.cacheDir, "share/video").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val name = song.title.replace(Regex("[^\\p{L}\\p{N}]+"), "-").trim('-').ifEmpty { "olyuno" }.take(40)
            val out = File(dir, "olyuno-$name.mp4")
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    VideoExporter.export(
                        context = context,
                        song = song,
                        renderer = rend,
                        startMs = from,
                        endMs = to,
                        out = out,
                        isCancelled = { !isActive },
                        onProgress = { progress = it },
                    )
                }
            }
            exporting = false
            result.onSuccess {
                if (save) {
                    val ok = saveVideoToGallery(context, out, "olyuno-$name")
                    Toast.makeText(
                        context,
                        if (ok) t("Video disimpan ke Galeri") else t("Gagal menyimpan video"),
                        Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    shareVideoFile(context, out, song)
                }
            }.onFailure { e ->
                if (e is CancellationException) throw e
                Toast.makeText(context, t("Gagal membuat video: %s", e.message ?: e.javaClass.simpleName), Toast.LENGTH_LONG).show()
            }
        }
    }

    // ---- tampilan
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.top, palette.bottom))),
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
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t("Kembali"), tint = Color.White)
                }
                Text(
                    t("Bagikan video"),
                    color = Color.White,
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
                        drawIntoCanvas { c ->
                            val nc = c.nativeCanvas
                            nc.save()
                            nc.scale(size.width / renderer.width, size.height / renderer.height)
                            renderer.draw(nc, t0)
                            nc.restore()
                        }
                    }
                    if (lines.isEmpty()) {
                        Text(
                            if (ready == null && lyrics is LyricsState.Loading) t("Memuat lirik…")
                            else t("Lirik tersinkron belum tersedia untuk lagu ini"),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(24.dp),
                        )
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
                        PlayPauseIcon(state.isPlaying, Modifier.fillMaxSize(), tint = Color.White)
                    }
                    val clipLen = (clipEndMs - clipStartMs).coerceAtLeast(1L)
                    Text(
                        fmtSec(((pos - clipStartMs).coerceIn(0L, clipLen) / 1000L).toInt()),
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                    Slider(
                        value = ((pos - clipStartMs).toFloat() / clipLen).coerceIn(0f, 1f),
                        onValueChange = { v ->
                            val p = clipStartMs + (v * clipLen).toLong()
                            pos = p
                            vm.seekTo(p)
                        },
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    )
                    Text(
                        fmtSec((clipLen / 1000L).toInt()),
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }

                // Ukuran video
                VideoSectionLabel(t("Ukuran video"))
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
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(t("Durasi klip"), color = Color.White, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        t("Penuh, atau pilih sendiri bagian lagunya"),
                        color = Color.White.copy(alpha = 0.6f),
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
                    Text(t("Gaya latar"), color = Color.White, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        t("Bawaan sama seperti latar halaman lirik"),
                        color = Color.White.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(10.dp))
                    Segmented(
                        listOf(t("Ikut lirik"), t("Warna"), t("Gradasi")),
                        bg.ordinal,
                    ) { bg = VideoBg.entries[it] }
                    Spacer(Modifier.height(6.dp))
                    if (translated != null) {
                        ToggleRow(t("Terjemahan lirik"), optTranslation) { optTranslation = it }
                    } else {
                        Text(
                            t("Terjemahan lirik"),
                            color = Color.White.copy(alpha = 0.5f),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 4.dp, top = 10.dp),
                        )
                        Text(
                            t("Nyalakan Terjemahkan lirik di menu lirik dulu"),
                            color = Color.White.copy(alpha = 0.5f),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                        )
                    }
                    ToggleRow(t("Teks menyala per huruf"), optLetter) { optLetter = it }
                    ToggleRow(t("Sampul dan judul"), optMeta) { optMeta = it }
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
                        .height(50.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(if (exporting) primary.copy(alpha = 0.35f) else primary)
                        .clickable(enabled = !exporting) { startExport(save = false) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (exporting) {
                        Box(
                            Modifier
                                .align(Alignment.CenterStart)
                                .fillMaxHeight()
                                .fillMaxWidth(progress.coerceIn(0f, 1f))
                                .background(primary),
                        )
                    }
                    Text(
                        if (exporting) t("Membuat video %d%%", (progress * 100).toInt()) else t("Bagikan video"),
                        color = MaterialTheme.colorScheme.onPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Box(
                    Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable(enabled = !exporting) { startExport(save = true) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = t("Simpan ke Galeri"), tint = Color.White)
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
        color = Color.White.copy(alpha = 0.65f),
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp),
    )
}

@Composable
private fun RatioChip(r: VideoRatio, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val tint = if (selected) accent else Color.White.copy(alpha = 0.75f)
    val (iw, ih) = when (r) {
        VideoRatio.Story -> 14.dp to 24.dp
        VideoRatio.Square -> 20.dp to 20.dp
        VideoRatio.Feed -> 18.dp to 22.dp
        VideoRatio.Wide -> 26.dp to 15.dp
    }
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f))
            .border(BorderStroke(1.5.dp, if (selected) accent else Color.White.copy(alpha = 0.12f)), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(26.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(iw, ih).border(BorderStroke(2.dp, tint), RoundedCornerShape(3.dp)))
        }
        Spacer(Modifier.height(4.dp))
        Text(r.label, color = Color.White, style = MaterialTheme.typography.titleSmall)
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
            .background(Color.White.copy(alpha = 0.08f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (on) accent else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else Color.White.copy(alpha = 0.8f),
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
                        Color.White.copy(alpha = 0.2f),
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
                drawLine(Color.White, Offset(px, 0f), Offset(px, size.height), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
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
        Text(label, color = Color.White.copy(alpha = 0.55f), style = MaterialTheme.typography.labelSmall)
        Text(value, color = Color.White, style = MaterialTheme.typography.titleMedium)
    }
}

// ------------------------------------------------------------------- bantuan

private fun fmtSec(sec: Int): String = "${sec / 60}:${(sec % 60).toString().padStart(2, '0')}"

/** Baris lirik yang bisa dijadikan video: harus tersinkron; baris kosong dibuang. */
private fun buildVideoLines(ready: LyricsState.Ready?, translations: List<String>?): List<VideoLine> {
    if (ready == null || !ready.synced) return emptyList()
    val out = ArrayList<VideoLine>()
    ready.lines.forEachIndexed { i, l ->
        val text = l.text.trim()
        if (l.timeMs >= 0 && text.isNotEmpty()) {
            val tr = translations?.getOrNull(i)?.trim()
                ?.takeIf { it.isNotEmpty() && !it.equals(text, ignoreCase = true) }
            out += VideoLine(l.timeMs, text, tr, l.words)
        }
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

private fun shareVideoFile(context: Context, file: File, song: SongItem) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val label = listOf(song.title, song.artist).filter { it.isNotBlank() }.joinToString(" — ")
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, label)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(send, t("Bagikan video")).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
    }.onFailure {
        Toast.makeText(context, t("Tidak ada aplikasi untuk berbagi"), Toast.LENGTH_SHORT).show()
    }
}

/** Simpan ke Galeri (Movies/Olyuno). Hanya Android 10+, tanpa izin penyimpanan. */
private fun saveVideoToGallery(context: Context, file: File, displayName: String): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, "$displayName.mp4")
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Olyuno")
        put(MediaStore.Video.Media.IS_PENDING, 1)
    }
    val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return false
    return try {
        resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
        values.clear()
        values.put(MediaStore.Video.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        true
    } catch (e: Exception) {
        runCatching { resolver.delete(uri, null, null) }
        false
    }
}
