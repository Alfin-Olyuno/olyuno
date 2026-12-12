package app.tunes.ui

import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.key
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import app.tunes.OlyunoApp
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.roundToInt
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import app.tunes.MainViewModel
import app.tunes.innertube.SongItem
import app.tunes.innertube.isLocal
import app.tunes.player.PlayerState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.ImageRequest
import app.tunes.i18n.t

/** Tinggi bagian bawah yang tertutup mini player + bilah navigasi; daftar memberi ruang ini di ujungnya. */
val LocalBottomInset = androidx.compose.runtime.compositionLocalOf { 0.dp }

fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

@Composable
fun Artwork(
    url: String?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
) {
    val context = LocalContext.current
    var loading by remember(url) { mutableStateOf(url != null) }
    // Request dibuat sekali per url, bukan di setiap rekomposisi (daftar panjang punya banyak sampul).
    val request = remember(url) {
        url?.let { ImageRequest.Builder(context).data(it).crossfade(true).build() }
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onState = { s ->
                    loading = s is AsyncImagePainter.State.Loading || s is AsyncImagePainter.State.Empty
                },
            )
            // Sampul belum selesai dimuat: tampilkan kotak shimmer di atasnya.
            if (loading) Box(Modifier.fillMaxSize().shimmer())
        } else {
            Icon(Icons.Rounded.MusicNote, contentDescription = null)
        }
    }
}

@Composable
fun SongRow(
    modifier: Modifier = Modifier,
    song: SongItem,
    onClick: () -> Unit,
    isCurrent: Boolean = false,
    /** Beri latar warna aksen (dari cover lagu) 75% transparan pada lagu yang sedang diputar (dipakai di antrean). */
    highlightCurrent: Boolean = false,
    menu: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
    /** null = mode biasa; true/false = mode pilih manual (centang menggantikan menu titik tiga). */
    selected: Boolean? = null,
    /** Urutan baris untuk gerak masuk berurutan (0..9); -1 = tanpa gerak masuk. */
    enterIndex: Int = -1,
    /** Jeda antarbaris untuk [enterIndex] (ms). Hasil Cari memakai 70. */
    enterStepMs: Long = 40L,
    /** Isi tambahan di kanan, sebelum menu titik tiga (dipakai persen kecocokan di Pengenal lagu). */
    trailing: (@Composable () -> Unit)? = null,
) {
    var menuOpen by remember { mutableStateOf(false) }
    // Penanda lagu aktif memudar halus saat berpindah (Animasi smooth mati: langsung berganti).
    val primary = MaterialTheme.colorScheme.primary
    val highlight by animateColorAsState(
        targetValue = primary.copy(alpha = if (isCurrent && highlightCurrent) 0.25f else 0f),
        animationSpec = smoothSpec(tween(220, easing = FastOutSlowInEasing)),
        label = "songRowHighlight",
    )
    Row(
        modifier = modifier
            .staggerIn(enterIndex, enterStepMs)
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(highlight)
            .softClickable(pressedScale = 0.985f, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(song.thumbnail, Modifier.size(52.dp), RoundedCornerShape(12.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = song.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge,
                color = songTitleColor(if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface),
                fontWeight = songTitleWeight(),
            )
            val sub = buildString {
                append(song.artist)
                if (song.durationSec > 0) {
                    if (isNotEmpty()) append(" • ")
                    append(formatTime(song.durationSec * 1000L))
                }
            }
            Text(
                text = sub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        trailing?.invoke()
        if (selected != null) {
            Icon(
                if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp),
            )
        } else if (menu != null) {
            SmoothIconButton(onClick = { menuOpen = true }) {
                Icon(IosIcons.Ellipsis, contentDescription = t("Menu"))
            }
            if (menuOpen) {
                SongMenuSheet(song = song, onDismiss = { menuOpen = false }) { dismiss ->
                    menu(dismiss)
                }
            }
        }
    }
}

/** Isi menu titik tiga standar untuk satu lagu (dipakai di dalam [SongMenuSheet]). */
@Composable
fun SongMenu(vm: MainViewModel, song: SongItem, dismiss: () -> Unit) {
    SheetMenuItem(t("Putar berikutnya"), Icons.Rounded.PlaylistAdd) { vm.playNext(song); dismiss() }
    SheetMenuItem(t("Tambah ke antrean"), Icons.Rounded.QueueMusic) { vm.addToQueue(song); dismiss() }
    // Radio butuh id YouTube, jadi tidak untuk lagu perangkat.
    if (!song.isLocal) {
        SheetMenuItem(t("Mulai radio"), Icons.Rounded.Radio) { vm.startRadio(song); dismiss() }
    }
    SheetMenuItem(t("Tambah ke playlist"), Icons.Rounded.LibraryAdd) { vm.openPlaylistPicker(listOf(song)); dismiss() }
    val liked by remember(song.videoId) { vm.isLiked(song.videoId) }
        .collectAsStateWithLifecycle(initialValue = false)
    SheetMenuItem(
        if (liked) t("Batal suka") else t("Suka"),
        if (liked) IosIcons.HeartFilled else IosIcons.Heart,
    ) { vm.toggleLike(song); dismiss() }
    if (!song.isLocal) {
        val downloaded by remember(song.videoId) { vm.isDownloaded(song.videoId) }
            .collectAsStateWithLifecycle(initialValue = false)
        SheetMenuItem(
            if (downloaded) t("Hapus unduhan") else t("Unduh"),
            if (downloaded) IosIcons.Delete else Icons.Rounded.Download,
            destructive = downloaded,
        ) {
            if (downloaded) vm.removeDownload(song) else vm.download(song)
            dismiss()
        }
    }
}

@Composable
fun MiniPlayer(
    state: PlayerState,
    onClick: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
) {
    val song = state.current ?: return
    val glass = LocalGlass.current
    // Kartu melayang: ada jarak ke tepi dan ke bilah navigasi di bawahnya.
    val miniSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = miniSource,
        shape = RoundedCornerShape(28.dp),
        // Kaca: latar transparan; blur + lapisan tipis digambar oleh Modifier.glass.
        color = if (glass.enabled) androidx.compose.ui.graphics.Color.Transparent
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = null,
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(miniSource, 0.98f)
            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 10.dp)
            .glass(
                RoundedCornerShape(28.dp),
                glassBase(MaterialTheme.colorScheme.surfaceContainerHigh).copy(alpha = GLASS_ALPHA),
                glass,
            ),
    ) {
        MiniPlayerBody(state, song, onToggle, onNext, showLike = true)
    }
}

/**
 * Isi pemutar mini ukuran penuh: sampul, judul / artis, jeda & berikutnya, dengan garis tipis di tepi atas
 * yang menandakan sejauh mana lagu sudah diputar ([showProgress] = false untuk kartu lagu tetangga saat digeser,
 * karena posisinya bukan milik lagu itu). Tingginya 60dp, sama dengan MINI_H di FloatingBars.
 */
@Composable
internal fun MiniPlayerBody(
    state: PlayerState,
    song: SongItem,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    showProgress: Boolean = true,
    onSeek: ((Long) -> Unit)? = null,
    /** Tombol love (suka) di sebelah tombol putar. Kartu tetangga saat digeser hanya menyisakan ruangnya ([reserveLike]). */
    showLike: Boolean = false,
    reserveLike: Boolean = false,
    /** 0 = penuh, 1 = ringkas (pil mengecil). Dibaca di fase layout / gambar supaya tidak merekomposisi tiap frame. */
    collapse: () -> Float = { 0f },
) {
    // Saat garis durasi ditekan/digeser, garis membesar ke bawah; isi pil (sampul, judul, tombol) ikut turun sedikit
    // supaya garis tidak menempel ke sampul dan teks.
    var scrubbing by remember { mutableStateOf(false) }
    val contentShift by animateFloatAsState(
        if (scrubbing) 5f else 0f,
        spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
        label = "miniContentShift",
    )
    Box(Modifier.fillMaxWidth().height(60.dp)) {
    if (showProgress) {
        // Dibuat ulang tiap ganti lagu supaya garis langsung mulai dari kosong (tidak menyapu mundur).
        key(song.videoId) {
            MiniProgressLine(
                state, onSeek,
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 26.dp)
                    .graphicsLayer { alpha = (1f - collapse() * 2f).coerceIn(0f, 1f) },
                onActiveChange = { scrubbing = it },
            )
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .graphicsLayer { translationY = contentShift.dp.toPx() }
            .padding(start = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(song.thumbnail, Modifier.size(40.dp), RoundedCornerShape(12.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                color = songTitleColor(Color.Unspecified),
                fontWeight = songTitleWeight(),
            )
            Text(
                song.artist,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Love dan Berikutnya menyempit ke lebar nol saat pil mengecil. Tombol putar / jeda tetap satu komposabel
        // dengan ukuran tetap dan hanya ikut bergeser halus bersama tepi kanan pil (tanpa salinan yang saling memudar).
        if (showLike || reserveLike) {
            CollapseSlot(collapse) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(12.dp))
                    if (showLike) MiniLikeButton(song) else Spacer(Modifier.size(48.dp))
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        // Posisi tombol ini dicatat (saat layar pemutar tertutup) sebagai titik awal gerak tombol putar di layar pemutar.
        val sheet = LocalPlayerSheet.current
        PlayPauseButton(
            state, onToggle,
            if (showLike && sheet != null) Modifier.onGloballyPositioned { c ->
                if (sheet.progress.value <= 0.001f && c.size.width > 0) {
                    val p = c.positionInRoot()
                    sheet.miniPlayRect = androidx.compose.ui.geometry.Rect(p.x, p.y, p.x + c.size.width, p.y + c.size.height)
                }
            } else Modifier,
        )
        CollapseSlot(collapse) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(12.dp))
                SmoothIconButton(onClick = onNext, enabled = state.hasNext) {
                    Icon(BoldIcons.SkipNext, contentDescription = t("Berikutnya"))
                }
            }
        }
    }
    }
}

/** Slot selebar isi (60dp: celah 12 + tombol 48) yang menyempit ke nol dan memudar mengikuti [collapse]. */
@Composable
private fun CollapseSlot(collapse: () -> Float, content: @Composable () -> Unit) {
    Box(
        Modifier
            .layout { measurable, c ->
                val full = 60.dp.roundToPx()
                val placeable = measurable.measure(Constraints(full, full, 0, c.maxHeight))
                val w = (full * (1f - collapse().coerceIn(0f, 1f))).roundToInt()
                layout(w, placeable.height) { placeable.place(0, 0) }
            }
            .clipToBounds()
            .graphicsLayer { alpha = (1f - collapse() * 1.6f).coerceIn(0f, 1f) },
    ) { content() }
}

/** Status suka terakhir per lagu, supaya mini player yang dibuat ulang di halaman baru langsung tahu statusnya (tanpa berkedip). */
private val likedMemo = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

/** Tombol love di pemutar mini: sama seperti di layar pemutar, ikut tersimpan ke Disukai (dan akun YouTube Music bila login). */
@Composable
private fun MiniLikeButton(song: SongItem) {
    val vm: app.tunes.MainViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    // Nilai awal dari memo, bukan false: kalau tidak, tiap halaman baru status berubah false -> true dan terbaca sebagai "baru disukai".
    val liked: Boolean? by remember(song.videoId) { vm.isLiked(song.videoId) }
        .collectAsState(initial = likedMemo[song.videoId])
    LaunchedEffect(liked) { liked?.let { likedMemo[song.videoId] = it } }
    SmoothIconButton(onClick = { vm.toggleLike(song) }) { LikedIcon(liked ?: false, settled = liked != null, iconSize = 21.dp) }
}

/**
 * Garis tipis penanda posisi lagu. Kalau [onSeek] ada, garis ini bisa digeser untuk pindah posisi, dengan
 * penjaga supaya tidak bentrok dengan gestur lain di pil pemutar mini (ketuk = buka pemutar, geser mendatar di
 * pil = ganti lagu, tarik ke atas = buka pemutar penuh):
 *  - sentuhan harus dimulai di strip sempit di sekitar garis (bukan di seluruh pil);
 *  - baru aktif kalau gerakannya jelas mendatar (melewati ambang sentuh dan lebih mendatar daripada menegak);
 *  - gerakan menegak lebih dulu, sentuhan dua jari, atau gestur yang sudah diambil induk = batal, tidak mengubah posisi;
 *  - setelah aktif, semua gerakan dan lepasan dikonsumsi, jadi geser-ganti-lagu dan ketuk-buka-pemutar tidak ikut jalan;
 *  - ketukan biasa tidak mengubah apa pun (tetap membuka pemutar);
 *  - posisi hanya dikirim sekali, saat jari dilepas (bukan tiap frame), dan geseran bersifat relatif sehingga tidak melompat.
 */
/** Posisi lagu terkini (ms). Dibaca hanya oleh komponen yang menampilkannya; disediakan dari akar aplikasi. */
val LocalPlayerPosition = androidx.compose.runtime.compositionLocalOf<androidx.compose.runtime.State<Long>> {
    androidx.compose.runtime.mutableStateOf(0L)
}

@Composable
private fun MiniProgressLine(
    state: PlayerState,
    onSeek: ((Long) -> Unit)?,
    modifier: Modifier = Modifier,
    onActiveChange: (Boolean) -> Unit = {},
) {
    val duration = state.durationMs
    val position = LocalPlayerPosition.current.value
    val target = if (duration > 0L) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    var dragFrac by remember { mutableStateOf<Float?>(null) }
    // Setelah dilepas, tahan posisi hasil geseran sebentar sampai pemutar benar-benar pindah (hindari kedip mundur).
    var held by remember { mutableStateOf<Float?>(null) }
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(if (state.isPlaying) 500 else 150, easing = LinearEasing),
        label = "miniProgress",
    )
    var pressed by remember { mutableStateOf(false) }
    val dragging = dragFrac != null
    val active = dragging || pressed
    LaunchedEffect(active) { onActiveChange(active) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { onActiveChange(false) } }
    // Dibaca di fase gambar (di dalam Canvas), bukan di komposisi: animasi progres tidak merekomposisi tiap frame.
    val fractionNow = { dragFrac ?: held ?: animated }
    // Garis tipis saat diam, membesar jelas saat ditekan atau digeser. Tanpa bulatan penanda.
    val thick by animateFloatAsState(
        if (active) 10f else 2f,
        spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
        label = "miniProgressThick",
    )
    // Warna mengikuti lagu/tema (warna utama), bukan hitam/putih tetap.
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = if (active) 0.24f else 0.12f)
    val fill = MaterialTheme.colorScheme.primary

    val slop = LocalViewConfiguration.current.touchSlop
    val scope = rememberCoroutineScope()
    val currentDuration = rememberUpdatedState(duration)
    val currentTarget = rememberUpdatedState(target)
    val seek = rememberUpdatedState(onSeek)

    val gate = if (onSeek == null) Modifier else Modifier.pointerInput(slop) {
        val zone = 16.dp.toPx() // tinggi strip sentuh di tepi atas pil
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = true, pass = PointerEventPass.Main)
            // Sentuhan jauh dari garis, atau lagu belum punya durasi: abaikan seluruh gestur ini (biarkan gestur lain jalan).
            if (down.position.y > zone || currentDuration.value <= 0L) return@awaitEachGesture
            pressed = true
            val width = size.width.toFloat().coerceAtLeast(1f)
            var total = Offset.Zero
            var armed = false
            var aborted = false
            var baseFrac = 0f
            var lastX = down.position.x
            var armX = 0f
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (change.changedToUpIgnoreConsumed()) {
                    if (armed) {
                        change.consume()
                        val f = (baseFrac + (lastX - armX) / width).coerceIn(0f, 1f)
                        dragFrac = null
                        held = f
                        seek.value?.invoke((f * currentDuration.value).toLong())
                        scope.launch { delay(900); held = null }
                    }
                    break
                }
                if (!armed) {
                    // Jari kedua, atau induk sudah mengambil gestur: batalkan, jangan ubah posisi.
                    if (event.changes.size > 1 || change.isConsumed) aborted = true
                    if (aborted) break
                    total += change.positionChange()
                    val ax = kotlin.math.abs(total.x)
                    val ay = kotlin.math.abs(total.y)
                    if (ay > slop && ay >= ax) break // menegak = tarik buka pemutar, bukan seek
                    if (ax > slop && ax > ay * 1.5f) {
                        armed = true
                        baseFrac = currentTarget.value
                        armX = change.position.x
                        dragFrac = baseFrac
                    }
                    lastX = change.position.x
                    if (armed) change.consume()
                } else {
                    if (event.changes.size > 1) { // jari kedua saat menggeser: batalkan tanpa seek
                        dragFrac = null
                        break
                    }
                    lastX = change.position.x
                    dragFrac = (baseFrac + (lastX - armX) / width).coerceIn(0f, 1f)
                    change.consume()
                }
            }
            // Gestur batal / selesai tanpa seek: pastikan keadaan geser bersih.
            pressed = false
            if (dragFrac != null && !armed) dragFrac = null
        }
    }

    // Area sentuh lebih tinggi daripada garis (16dp), garisnya sendiri tetap tipis dan di tengah atas.
    Box(modifier.fillMaxWidth().height(16.dp).then(gate)) {
        Canvas(Modifier.fillMaxWidth().height(2.dp).align(Alignment.TopCenter)) {
            val h = thick.dp.toPx()
            val r = CornerRadius(h / 2f)
            val fraction = fractionNow()
            drawRoundRect(track, size = Size(size.width, h), cornerRadius = r)
            if (fraction > 0f) drawRoundRect(fill, size = Size(size.width * fraction, h), cornerRadius = r)
        }
    }
}

/** Pemutar mini ringkas (bilah mengecil): sampul, judul / artis, dan satu tombol jeda / putar. */
@Composable
internal fun MiniPlayerCompact(state: PlayerState, song: SongItem, onToggle: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxSize().padding(start = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Artwork(song.thumbnail, Modifier.size(40.dp), RoundedCornerShape(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                color = songTitleColor(Color.Unspecified),
                fontWeight = songTitleWeight(),
            )
            Text(
                song.artist,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        PlayPauseButton(state, onToggle)
    }
}

/** Warna bulatan tombol putar/jeda ([circle]) dan ikon di dalamnya ([icon]). */
class PlayCircleColors(val circle: Color, val icon: Color)

/**
 * Bulatan di belakang tombol putar/jeda mengikuti Warna tampilan:
 * Hitam = bulatan putih + ikon hitam; Putih = bulatan hitam + ikon putih;
 * Kustom = bulatan warna aksen yang diturunkan dari latar kustom (selalu serasi dan terbaca);
 * Ikuti sistem = tanpa bulatan (null), seperti semula.
 */
@Composable
fun playCircleColors(): PlayCircleColors? {
    val context = LocalContext.current
    val appearance = remember(context) { (context.applicationContext as OlyunoApp).container.appearance }
    val mode by appearance.mode.collectAsState()
    val scheme = MaterialTheme.colorScheme
    // Di dalam layar pemutar, warna tombol mengikuti warna latar pemutar (dari cover lagu), bukan Warna tampilan app,
    // supaya tombol hitam tidak lenyap di latar gelap dan tombol putih tidak lenyap di latar terang.
    val backdrop = LocalPlayerBackdrop.current
    if (backdrop != null) {
        val bgLum = backdrop.luminance()
        val onBg = if (bgLum > 0.5f) Color.Black else Color.White
        val onBgInv = if (bgLum > 0.5f) Color.White else Color.Black
        return when (mode) {
            app.tunes.data.ColorMode.System -> null
            app.tunes.data.ColorMode.Dark, app.tunes.data.ColorMode.Light -> PlayCircleColors(onBg, onBgInv)
            // Kustom: tetap warna aksen kalau kontrasnya cukup terhadap latar pemutar, kalau tidak hitam/putih.
            app.tunes.data.ColorMode.Custom ->
                if (contrastRatio(scheme.primary, backdrop) >= 3f) PlayCircleColors(scheme.primary, scheme.onPrimary)
                else PlayCircleColors(onBg, onBgInv)
        }
    }
    return when (mode) {
        app.tunes.data.ColorMode.System -> null
        app.tunes.data.ColorMode.Dark -> PlayCircleColors(scheme.primary, scheme.onPrimary)
        app.tunes.data.ColorMode.Light -> PlayCircleColors(Color.Black, Color.White)
        app.tunes.data.ColorMode.Custom -> PlayCircleColors(scheme.primary, scheme.onPrimary)
    }
}

/**
 * Warna latar layar pemutar (rata-rata gradien dari cover lagu atau warna kustom). Diisi NowPlayingScreen; null di
 * luar layar pemutar, jadi bagian app lain tidak terpengaruh.
 */
val LocalPlayerBackdrop = androidx.compose.runtime.compositionLocalOf<Color?> { null }

/** Rasio kontras WCAG antara dua warna (1 sampai 21). */
fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

/**
 * Warna ikon tombol (tanpa bulatan) mengikuti Warna tampilan:
 * Hitam = putih; Putih = hitam; Kustom = warna aksen turunan latar kustom;
 * Ikuti sistem = null (pakai warna bawaan).
 */
@Composable
fun invertedIconColor(): Color? = playCircleColors()?.circle

/** Isian tombol/chip berisian ([container]) dan warna isi di atasnya ([content]). */
class SolidColors(val container: Color, val content: Color)

/**
 * Warna tombol dan chip berisian yang dipilih: hitam di tampilan terang (Putih / Ikuti sistem terang), putih di
 * tampilan gelap (Hitam / Ikuti sistem gelap), aksen turunan latar di Kustom. Semuanya diambil dari skema warna
 * aktif (primary / onPrimary), jadi selalu berlawanan dengan latar dan tidak pernah menyatu. Di layar pemutar,
 * warnanya mengikuti latar pemutar (lihat [playCircleColors]). Teks di atas isian terang dibuat hitam.
 */
@Composable
fun solidColors(): SolidColors {
    val scheme = MaterialTheme.colorScheme
    val pc = if (LocalPlayerBackdrop.current != null) playCircleColors() else null
    val container = pc?.circle ?: scheme.primary
    val content = if (isLightFill(container)) Color.Black else (pc?.icon ?: scheme.onPrimary)
    return SolidColors(container, content)
}

/** Tampilan terang: Putih, atau Ikuti sistem saat sistem terang (Kustom dan gelap tidak termasuk). */
@Composable
fun isWhiteAppearance(): Boolean {
    val context = LocalContext.current
    val appearance = remember(context) { (context.applicationContext as OlyunoApp).container.appearance }
    val mode by appearance.mode.collectAsState()
    return mode != app.tunes.data.ColorMode.Custom && MaterialTheme.colorScheme.background.luminance() > 0.5f
}

/** Judul lagu: tebal di semua tampilan; hitam di tampilan Putih / Ikuti sistem terang, selain itu warna bawaan (putih di tampilan gelap). */
@Composable
fun songTitleColor(default: Color): Color = if (isWhiteAppearance()) Color.Black else default

@Composable
fun songTitleWeight(): androidx.compose.ui.text.font.FontWeight = androidx.compose.ui.text.font.FontWeight.Bold

/** Isian dianggap putih/terang bila cukup cerah; teks di atasnya dibuat hitam tebal. */
fun isLightFill(container: Color): Boolean =
    container.luminance() > 0.6f

/** Teks di tombol/chip berisian: selalu tebal (hitam di isian terang, putih di isian gelap). */
@Suppress("UNUSED_PARAMETER")
fun lightFillWeight(container: Color): androidx.compose.ui.text.font.FontWeight = androidx.compose.ui.text.font.FontWeight.Bold

/** Warna teks di atas isian putih/terang: hitam; di isian gelap tidak diubah (Unspecified). */
fun lightFillInk(container: Color): Color =
    if (isLightFill(container)) Color.Black else Color.Unspecified

@Composable
private fun PlayPauseButton(state: PlayerState, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val tint = invertedIconColor()
    SmoothIconButton(onClick = onToggle, modifier = modifier) {
        PlayPauseIcon(state.isPlaying, tint = tint ?: androidx.compose.material3.LocalContentColor.current, bold = true)
    }
}

/** Keadaan tombol utama di halaman daftar lagu (Album, Playlist, Artis, dll.). */
internal enum class PlayButtonMode { Play, Pause, Resume }

/**
 * Tombol utama halaman daftar lagu: kalau lagu yang sedang aktif berasal dari [songs] dan sedang diputar jadi
 * [PlayButtonMode.Pause] (Jeda); aktif tapi sedang dijeda jadi [PlayButtonMode.Resume] (Lanjutkan); selain itu
 * [PlayButtonMode.Play] (Putar dari awal).
 */
@Composable
internal fun rememberPlayButtonMode(player: app.tunes.player.PlayerState, songs: List<app.tunes.innertube.SongItem>?): PlayButtonMode {
    val currentId = player.current?.videoId
    val fromHere = remember(songs, currentId) {
        currentId != null && songs != null && songs.any { it.videoId == currentId }
    }
    return when {
        !fromHere -> PlayButtonMode.Play
        player.isPlaying -> PlayButtonMode.Pause
        else -> PlayButtonMode.Resume
    }
}

/** Isi tombol utama (ikon + label) yang bergantian memudar saat [mode] berubah; lebar tombol tidak berubah. */
@Composable
internal fun PlayButtonContent(mode: PlayButtonMode, iconSize: androidx.compose.ui.unit.Dp?, label: @Composable (String) -> Unit) {
    val smooth = LocalSmoothAnim.current
    Crossfade(
        targetState = mode,
        animationSpec = if (smooth) tween(180) else snap(),
        label = "playButtonMode",
    ) { m ->
        androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Icon(
                if (m == PlayButtonMode.Pause) IosIcons.Pause else IosIcons.Play,
                contentDescription = null,
                modifier = if (iconSize != null) Modifier.size(iconSize) else Modifier,
            )
            androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
            label(
                when (m) {
                    PlayButtonMode.Play -> t("Putar")
                    PlayButtonMode.Pause -> t("Jeda")
                    PlayButtonMode.Resume -> t("Lanjutkan")
                },
            )
        }
    }
}

/**
 * Ikon putar / jeda. Animasi smooth nyala: bergantian memudar (180 ms); mati: langsung berganti.
 */
@Composable
fun PlayPauseIcon(playing: Boolean, modifier: Modifier = Modifier, tint: Color = androidx.compose.material3.LocalContentColor.current, bold: Boolean = false) {
    val smooth = LocalSmoothAnim.current
    Crossfade(
        targetState = playing,
        animationSpec = if (smooth) tween(180) else snap(),
        label = "playPauseIcon",
    ) { p ->
        Icon(
            if (bold) (if (p) BoldIcons.Pause else BoldIcons.Play) else if (p) IosIcons.Pause else IosIcons.Play,
            contentDescription = if (p) t("Jeda") else t("Putar"),
            modifier = modifier,
            tint = tint,
        )
    }
}

/**
 * Modifier item daftar: saat lagu ditambah, dihapus, atau berpindah urutan, baris bergeser halus.
 * Animasi smooth mati: baris langsung berubah.
 */
@Composable
fun LazyItemScope.smoothItem(): Modifier =
    if (LocalSmoothAnim.current) Modifier.animateItem() else Modifier

/**
 * Ikon love. Animasi hanya jalan saat status benar-benar berubah karena pengguna (bukan saat ikon baru tampil
 * atau saat status baru selesai dimuat, lihat [settled]). Suka: ikon mengecil sedikit lalu memantul halus ke ukuran
 * normal sambil bertukar isi; batal suka: menekan ringan lalu kembali tanpa pantulan.
 */
@Composable
fun LikedIcon(liked: Boolean, settled: Boolean = true, iconSize: androidx.compose.ui.unit.Dp? = null) {
    val smooth = LocalSmoothAnim.current
    val inv = invertedIconColor()
    val scale = remember { Animatable(1f) }
    // Status pertama yang sudah pasti jadi acuan; hanya perubahan sesudahnya yang dianimasikan.
    var baseline by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(liked, settled) {
        if (!settled) return@LaunchedEffect
        val prev = baseline
        baseline = liked
        if (prev == null || prev == liked || !smooth) {
            scale.snapTo(1f)
            return@LaunchedEffect
        }
        if (liked) {
            scale.snapTo(0.72f)
            scale.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 260f))
        } else {
            scale.snapTo(0.86f)
            scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow))
        }
    }
    Box(
        Modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        },
    ) {
        Crossfade(
            targetState = liked,
            animationSpec = if (smooth) tween(180) else snap(),
            label = "likedIcon",
        ) { isLiked ->
            Icon(
                if (isLiked) IosIcons.HeartFilled else IosIcons.Heart,
                contentDescription = t("Suka"),
                modifier = if (iconSize != null) Modifier.size(iconSize) else Modifier,
                // Warna tampilan Hitam = love putih, Putih = love hitam, Kustom = warna aksen (sama seperti ikon tombol lain);
                // Ikuti sistem tetap warna bawaan. Suka atau belum dibedakan oleh bentuk ikon (penuh / garis).
                tint = inv ?: if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}


/** Tombol "Coba lagi" dengan ikon panah melingkar, dipakai di semua halaman yang gagal dimuat. */
@androidx.compose.runtime.Composable
fun RetryTextButton(onClick: () -> Unit) {
    SoftTextButton(onClick = onClick) {
        androidx.compose.material3.Icon(
            IosIcons.Refresh,
            contentDescription = null,
            modifier = androidx.compose.ui.Modifier.size(18.dp),
        )
        androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.width(8.dp))
        androidx.compose.material3.Text(app.tunes.i18n.t("Coba lagi"))
    }
}
