// #Poster
package app.tunes.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tunes.i18n.t
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Halaman "Buat poster": preview poster, panel bawah 2 tab, tombol Simpan dan Bagikan */
@Composable
internal fun PosterEditor(state: PosterState, onBack: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { PosterGallery.load(context.applicationContext) }
    // Warna otomatis tiap kartu dari cover lagunya
    LaunchedEffect(state.cards.map { it.song.videoId }) {
        state.cards.forEach { c ->
            app.tunes.ui.PaletteExtractor.load(context.applicationContext, c.song.thumbnail)?.let { c.autoColor = it.top }
        }
    }
    LaunchedEffect(state.tab, state.cards.size) {
        if (state.tab == 1 && (state.sel == null || state.sel !in state.cards)) state.sel = state.cards.firstOrNull()
    }
    val scheme = MaterialTheme.colorScheme
    val typo = MaterialTheme.typography
    val textStyle = androidx.compose.material3.LocalTextStyle.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // 0 = diam, 1 = menyiapkan berbagi, 2 = menyimpan
    var busy by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    // Sheet pilihan hasil: 0 = tertutup, 1 = Bagikan, 2 = Simpan
    var pending by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    // Sheet pengaturan hasil: atau null = tertutup
    var cfg by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Pair<Int, Boolean>?>(null) }
    // Modal nama poster: 0 = tertutup, 1 = Bagikan, 2 = Simpan
    var naming by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var posterName by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    val run = androidx.compose.runtime.remember { PosterRun() }
    var saveJob by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val okGallery = t("Poster disimpan ke Galeri.")
    val okFolder = t("Poster disimpan di folder aplikasi.")
    val fail = t("Gagal menyimpan poster.")
    Column(Modifier.fillMaxSize()) {
        PosterBar(t("Buat poster"), onBack)
        Box(
            Modifier.weight(1f).fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(8.dp),
            contentAlignment = Alignment.Center,
        ) { PosterPreview(state, editing = true, frozen = busy != 0) }
        val panelH = (LocalConfiguration.current.screenHeightDp * 0.4f).dp
        Column(
            Modifier
                .fillMaxWidth()
                .height(panelH)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(MaterialTheme.colorScheme.surface),
        ) {
            PosterTabs(state)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp)) {
                if (state.tab == 0) PosterTabPoster(state) else PosterTabCard(state)
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .softClickable(pressedScale = 0.96f, shape = RoundedCornerShape(28.dp)) { if (busy == 0 && state.photo?.cutting != true) naming = 1 }
                    .clip(RoundedCornerShape(28.dp))
                    .background(solidFill())
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) { PosterButtonLabel(busy == 1, t("Bagikan"), t("Menyiapkan…"), MaterialTheme.colorScheme.onSurface, run.progress) }
            Box(
                Modifier
                    .weight(1.4f)
                    .softClickable(pressedScale = 0.96f, shape = RoundedCornerShape(28.dp)) { if (busy == 0 && state.photo?.cutting != true) naming = 2 }
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) { PosterButtonLabel(busy == 2, t("Simpan"), t("Menyimpan…"), MaterialTheme.colorScheme.onPrimary, run.progress) }
        }
    }
    // Modal progres di tengah layar: render Foto biasa/live dan potong foto
    if (busy != 0) {
        PosterProgressModal(
            title = if (run.progress >= 0.6f) t("Menyimpan…") else t("Menyiapkan…"),
            progress = run.progress,
            paused = run.paused,
            onCancel = { run.paused = false; saveJob?.cancel() },
            onPause = { run.paused = !run.paused },
        )
    }
    state.photo?.takeIf { it.cutting }?.let { p ->
        PosterProgressModal(
            title = t("Memotong latar…"),
            progress = p.progress,
            paused = false,
            onCancel = { p.cutJob?.cancel(); state.photo = null },
            onPause = null,
        )
    }
    if (naming != 0) {
        PosterNameDialog(
            title = t("Nama poster"),
            confirmLabel = if (naming == 1) t("Bagikan") else t("Simpan"),
            initial = t("Poster") + " " + (PosterGallery.items.size + 1),
            requireChange = false,
            onConfirm = { n -> posterName = n; pending = naming; naming = 0 },
            onDismiss = { naming = 0 },
        )
    }
    // Sheet pilihan hasil: Foto biasa atau Foto live
    fun startSave(mode: Int, mime: String, job: suspend () -> PosterSave) {
        if (busy != 0) return
        run.progress = 0f
        run.paused = false
        busy = mode
        saveJob = scope.launch {
            val r = try { job() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Throwable) { PosterSave.Failed } finally { busy = 0 }
            val uri = lastPosterUri
            if (mode == 1) {
                if (r == PosterSave.Gallery && uri != null) {
                    runCatching {
                        context.startActivity(
                            android.content.Intent.createChooser(
                                android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = mime
                                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }, null,
                            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                } else SystemToast.show(fail)
            } else {
                SystemToast.show(when (r) { PosterSave.Gallery -> okGallery; PosterSave.AppFolder -> okFolder; PosterSave.Failed -> fail })
            }
            // Poster sudah tercatat di halaman Poster
            if (r != PosterSave.Failed) onSaved()
        }
    }
    if (pending != 0) {
        val mode = pending
        ChoiceActionSheet(
            title = if (mode == 1) t("Bagikan sebagai") else t("Simpan sebagai"),
            options = listOf(
                ChoiceOption(false, t("Foto biasa"), t("Gambar diam")),
                ChoiceOption(true, t("Foto live"), t("Foto bergerak dengan kilau di kartu")),
            ),
            selected = null,
            onPick = { live -> cfg = mode to live; pending = 0 },
            onDismiss = { pending = 0 },
        )
    }
    cfg?.let { (mode, live) ->
        PosterSaveSheet(
            live = live,
            share = mode == 1,
            state = state,
            onImage = { o ->
                cfg = null
                startSave(mode, if (o.jpg) "image/jpeg" else "image/png") { savePosterPng(context, state, scheme, typo, textStyle, posterName, o, run) }
            },
            onLive = { o ->
                cfg = null
                startSave(mode, "image/jpeg") { savePosterLive(context, state, scheme, typo, textStyle, posterName, o, run) }
            },
            onDismiss = { cfg = null },
        )
    }
}

@Composable
private fun PosterButtonLabel(loading: Boolean, label: String, loadingLabel: String, color: androidx.compose.ui.graphics.Color, progress: Float = 0f) {
    // Saat render tombol hanya menampilkan spinner dan persen progres, mis. "45%"
    val shown by androidx.compose.animation.core.animateFloatAsState(progress.coerceIn(0f, 1f), label = "posterBtnProgress")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (loading) OlyunoSpinner(size = 18.dp, color = color)
        Text(if (loading) (shown * 100f).roundToInt().coerceIn(0, 100).toString() + "%" else label, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PosterTabs(state: PosterState) {
    Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(t("Poster"), t("Kartu")).forEachIndexed { i, label ->
            val on = state.tab == i
            Box(
                Modifier
                    .weight(1f)
                    .softClickable(pressedScale = 0.96f, shape = RoundedCornerShape(20.dp)) {
                        state.tab = i
                    }
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (on) MaterialTheme.colorScheme.primary else solidFill())
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    fontWeight = FontWeight.SemiBold,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
    )
}

@Composable
internal fun PosterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .softClickable(pressedScale = 0.96f, shape = RoundedCornerShape(16.dp), onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else (pureColor() ?: solidFill()))
            .let { if (selected) it else it.pureEdge(RoundedCornerShape(16.dp)) }
            .padding(horizontal = 13.dp, vertical = 9.dp),
    ) {
        Text(
            label,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Tab Poster: tata letak kartu, format, latar, grain */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PosterTabPoster(state: PosterState) {
    SectionLabel(t("Tata letak kartu"))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(PosterLayout.Sebar to t("Sebar"), PosterLayout.Rapi to t("Rapi")).forEach { (v, l) ->
            PosterChip(l, state.layout == v) { state.applyLayout(v) }
        }
    }
    SectionLabel(t("Rasio"))
    // Rasio dikunci 9:16 Story, sama dengan sheet Foto biasa/Foto live
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(solidFill()).padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(t("9:16 Story"), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
        Icon(Icons.Rounded.Lock, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    SectionLabel(t("Latar"))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(
            PosterBg.Cover to t("Warna cover"), PosterBg.Black to t("Hitam"), PosterBg.Dark to t("Abu gelap"), PosterBg.White to t("Putih"),
        ).forEach { (v, l) -> PosterChip(l, state.bg == v) { state.bg = v } }
    }
    SectionLabel(t("Animasi pratinjau"))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PosterChip(t("Nyala"), state.animate) { state.animate = true }
        PosterChip(t("Mati"), !state.animate) { state.animate = false }
    }
    SectionLabel(t("Butiran (grain)"))
    PhotoSliderRow(t("Butiran"), state.grain.toFloat(), 0f..30f) { state.grain = it.roundToInt() }
    SectionLabel(t("Putar 3D pelan"))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PosterChip(t("Nyala"), state.sway) { state.sway = true }
        PosterChip(t("Mati"), !state.sway) { state.sway = false }
    }
    if (state.sway) PhotoSliderRow(t("Kekuatan 3D"), state.swayStr.toFloat(), 0f..100f) { state.swayStr = it.roundToInt() }
    SectionLabel(t("Foto"))
    PosterTabPhoto(state)
}

/** Latar poster */
private fun DrawScope.drawPosterBg(state: PosterState) {
    when (state.bg) {
        PosterBg.Black -> drawRect(Color.Black)
        PosterBg.Dark -> drawRect(Color(0xFF17181C))
        PosterBg.White -> drawRect(Color.White)
        PosterBg.Cover -> {
            // Gradasi dari warna cover kartu pertama dan kedua; dulu 82% hitam sehingga nyaris sama dengan Hitam
            val first = state.cards.firstOrNull()?.tint ?: Color(0xFF222222)
            val second = state.cards.getOrNull(1)?.tint ?: first
            drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(lerp(first, Color.Black, 0.35f), lerp(second, Color.Black, 0.6f))))
        }
    }
}

/** Butiran halus 128 px yang diulang menutup poster */
@Composable
private fun rememberGrainBrush(): ShaderBrush = remember {
    val size = 128
    val rnd = java.util.Random(7)
    val px = IntArray(size * size) { val v = rnd.nextInt(256); (0xFF shl 24) or (v shl 16) or (v shl 8) or v }
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { it.setPixels(px, 0, size, 0, 0, size, size) }
    ShaderBrush(ImageShader(bmp.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
}

/** Poster (rasio sesuai format) yang pas di area yang tersedia */
@Composable
internal fun PosterPreview(state: PosterState, editing: Boolean = false, frozen: Boolean = false) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val r = state.format.ratio
        val w = if (maxWidth / maxHeight < r) maxWidth else maxHeight * r
        val h = w / r
        PosterCanvas(state, w, h, editing, frozen = frozen)
    }
}

@Composable
/** [frozen]: animasi editor dihentikan selama render supaya tidak berebut tenaga dengan proses simpan */
internal fun PosterCanvas(state: PosterState, w: Dp, h: Dp, editing: Boolean = false, export: PosterExport? = null, frozen: Boolean = false) {
    val grain = rememberGrainBrush()
    val density = LocalDensity.current
    val wPx = with(density) { w.toPx() }
    val hPx = with(density) { h.toPx() }
    val u = h * 9f / 16f
    val light = state.bg == PosterBg.White
    Box(
        Modifier
            .size(w, h)
            .then(if (export == null) Modifier.clip(RoundedCornerShape(12.dp)) else Modifier.clipToBounds())
            .then(if (editing && export == null) Modifier.pinchGestures(state, wPx, hPx).photoPan(state, wPx, hPx) else Modifier)
            .drawBehind { drawPosterBg(state) },
    ) {
        // Foto utuh (latarnya tetap ada) di belakang kartu
        state.photo?.let { p ->
            // Latar foto agak diburamkan setelah objeknya terpotong
            val amt = if (p.cut != null) p.blur else 0f
            val base = (if (p.cut != null) p.bgFill else null) ?: p.bitmap
            val bgBmp = androidx.compose.runtime.remember(base, amt) { blurBitmap(base, amt) }
            PosterPhotoLayer(bgBmp, p, wPx, hPx, p.bgOffset(wPx, hPx), p.dim / 100f)
        }
        state.cards.forEachIndexed { ci, c ->
            val cw = u * (c.w / 100f)
            PosterCardView(
                c,
                cw,
                Modifier
                    .offset { IntOffset((c.x / 100f * wPx).roundToInt(), (c.y / 100f * hPx).roundToInt()) }
                    .requiredWidth(cw)
                    // pointerInput sebelum graphicsLayer di kartu
                    .then(if (editing) Modifier.cardGestures(state, c, wPx, hPx) else Modifier),
                selected = editing && state.tab == 1 && state.sel === c,
                artBitmap = export?.art?.get(c.song.thumbnail),
                glow = export == null && state.animate && !frozen,
                lightPhase = export?.lightPhase,
                bobIndex = ci,
                sway = if (state.sway) state.swayStr / 50f else 0f,
            )
        }
        // Objek potongan paling depan, menutupi kartu
        state.photo?.let { p -> p.cut?.let { PosterPhotoLayer(it, p, wPx, hPx, p.fgOffset()) } }
        Canvas(Modifier.fillMaxSize()) {
            drawRect(grain, alpha = state.grain / 160f)
        }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = h * 0.022f).graphicsLayer { alpha = 0.85f },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val ink = if (light) Color.Black else Color.White
            // Logo ikon aplikasi (bawaan) + teks, sebagai watermark
            Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.5.dp)).background(Color(app.tunes.data.AppIcon.Bawaan.bg))) {
                Image(
                    painter = androidx.compose.ui.res.painterResource(app.tunes.data.AppIcon.Bawaan.fg),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f },
                )
            }
            Text("Olyuno", color = ink, fontWeight = FontWeight.SemiBold, fontSize = 9.sp, letterSpacing = 0.4.sp)
        }
        // Handle putar dan ukuran selalu di lapisan paling atas
        if (editing && state.tab == 1) state.sel?.let { PosterHandles(it, wPx, hPx) }
    }
}

@Composable
private fun Dp.asSp(): TextUnit = with(LocalDensity.current) { this@asSp.toSp() }

/** Jarak kamera 3D kartu dalam lebar kartu */
private const val CARD_CAMERA_WIDTHS = 1.8f

/** Putar 3D pelan: amplitudo kiri-kanan dan atas-bawah, dalam derajat */
private const val SWAY_RY = 12f
private const val SWAY_RX = 3f

/** Sudut putar kiri-kanan kartu saat ini */
private fun cardRy(c: PosterCard, sp: androidx.compose.runtime.State<Float>?, sway: Float, bobIndex: Int): Float {
    if (sp == null || sway <= 0f) return c.ry
    val tau2 = 2.0 * Math.PI
    val d2 = bobIndex * 0.1375 + 0.3
    return c.ry + (SWAY_RY * sway * (Math.sin(tau2 * (sp.value * 1.0 + d2)) - Math.sin(tau2 * d2))).toFloat()
}

/** Sudut putar atas-bawah kartu saat ini */
private fun cardRx(c: PosterCard, sp: androidx.compose.runtime.State<Float>?, sway: Float, bobIndex: Int): Float {
    if (sp == null || sway <= 0f) return c.rx
    val tau2 = 2.0 * Math.PI
    val d2 = bobIndex * 0.1375 + 0.3
    return c.rx + (SWAY_RX * sway * (Math.cos(tau2 * (sp.value * 1.0 + d2)) - Math.cos(tau2 * d2))).toFloat()
}

/** Kartu pemutar tanpa header dan ikon hati */
@Composable
internal fun PosterCardView(c: PosterCard, width: Dp, modifier: Modifier = Modifier, selected: Boolean = false, artBitmap: Bitmap? = null, glow: Boolean = false, lightPhase: androidx.compose.runtime.State<Float>? = null, bobIndex: Int = 0, sway: Float = 0f) {
    val em = width / 21f
    // Fase 0..1 per 12 detik: gerak kartu tiap 12 detik, merambat ke kanan menurut posisi kartu
    val phaseT: androidx.compose.runtime.State<Float>? = when {
        lightPhase != null -> lightPhase
        glow -> rememberInfiniteTransition(label = "cardLight").animateFloat(0f, 1f, infiniteRepeatable(tween(12000, easing = LinearEasing)), label = "p")
        else -> null
    }
    val glowT = if (c.light) phaseT else null
    val shape = RoundedCornerShape(em * (c.corner / 10f))
    val tint = c.tint
    val light = (c.color == Color(0xFFF2F2F2) || c.color == Color(0xFFE8E6DF)) && c.style != CardStyle.Glass
    val ink = if (light) Color.Black else Color.White
    val base: Modifier = when (c.style) {
        CardStyle.Glass -> {
            val a = c.opacity / 100f
            Modifier.background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(
                lerp(tint, Color.White, 0.16f).copy(alpha = a), tint.copy(alpha = a), lerp(tint, Color.Black, 0.2f).copy(alpha = a),
            )))
        }
        CardStyle.Solid -> Modifier.background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(
            lerp(tint, Color.White, 0.1f), lerp(tint, Color.Black, 0.12f), lerp(tint, Color.Black, 0.3f),
        )))
    }
    Column(
        modifier
            .onSizeChanged { c.wPx = it.width.toFloat(); c.hPx = it.height.toFloat() }
            .graphicsLayer {
                rotationZ = c.rz
                // Putar 3D pelan: ke kiri-kanan dan sedikit atas-bawah, satu putaran per 12 detik
                val sp = phaseT
                if (sp != null && sway > 0f) {
                    val tau2 = 2.0 * Math.PI
                    val d2 = bobIndex * 0.1375 + 0.3
                    rotationY = c.ry + (SWAY_RY * sway * (Math.sin(tau2 * (sp.value * 1.0 + d2)) - Math.sin(tau2 * d2))).toFloat()
                    rotationX = c.rx + (SWAY_RX * sway * (Math.cos(tau2 * (sp.value * 1.0 + d2)) - Math.cos(tau2 * d2))).toFloat()
                } else {
                    rotationX = c.rx
                    rotationY = c.ry
                }
                // Jarak kamera = 2,5 lebar kartu
                cameraDistance = size.width * CARD_CAMERA_WIDTHS / 72f
                // Naik turun satu putaran per 12 detik, jarak 8% lebar kartu, fase tiap kartu bergeser
                val bt = phaseT
                if (bt != null && c.bob) {
                    val d = bobIndex * 0.1375f
                    val tau = 2.0 * Math.PI
                    translationY = 0.04f * size.width *
                        (Math.cos(tau * (bt.value * 1f + d)) - Math.cos(tau * d)).toFloat()
                }
            }
            .drawBehind {
                // Ketebalan kartu
                val rad = Math.toRadians(cardRy(c, phaseT, sway, bobIndex).toDouble())
                val depth = em.toPx() * 0.65f
                val dx = (Math.sin(rad) * depth).toFloat()
                if (kotlin.math.abs(dx) > 0.5f) {
                    val layers = 8
                    val cr = androidx.compose.ui.geometry.CornerRadius(em.toPx() * c.corner / 10f)
                    for (i in layers downTo 1) {
                        val t = i / layers.toFloat()
                        drawRoundRect(
                            lerp(tint, Color.Black, 0.4f + 0.3f * t).copy(alpha = 1f),
                            Offset(dx * t, depth * 0.15f * t), size, cr,
                        )
                    }
                }
                if (selected) {
                    val o = 3.dp.toPx()
                    drawRoundRect(
                        Color.White, Offset(-o, -o), Size(size.width + 2 * o, size.height + 2 * o),
                        androidx.compose.ui.geometry.CornerRadius(em.toPx() * c.corner / 10f + o), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()),
                    )
                }
            }
            .shadow(em * 3.6f * (c.shadowAmt / 50f), shape, ambientColor = Color.Black, spotColor = lerp(tint, Color.Black, 0.35f))
            .clip(shape)
            .then(base)
            .then(if (c.shine) Modifier.cardShine(em, em * (c.corner / 10f), light) { androidx.compose.ui.geometry.Offset(cardRy(c, phaseT, sway, bobIndex), cardRx(c, phaseT, sway, bobIndex)) } else Modifier)
            .then(if (glowT != null) Modifier.cardLight { ((glowT.value * 3f - c.x / 100f * 0.225f) % 1f + 1f) % 1f } else Modifier)
            .padding(em * 1.35f),
    ) {
        // Isi kartu dibuat satu lapisan tekstur agar tidak digambar ulang tiap frame
        Column(Modifier.graphicsLayer { if (glow) compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }) {
        val coverR = em * (c.corner / 10f) * 0.55f
        val coverShape = RoundedCornerShape(coverR)
        val coverMod = Modifier.fillMaxWidth().aspectRatio(1f).let {
            if (c.shine) it.shadow(em * 1.0f, coverShape).clip(coverShape).coverShine(coverR) else it.clip(coverShape)
        }
        if (artBitmap != null) {
            Image(
                bitmap = artBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = coverMod,
            )
        } else {
            Artwork(c.song.thumbnail, coverMod, coverShape)
        }
        Spacer(Modifier.height(em * 0.9f))
        Text(
            c.song.title,
            color = ink,
            fontSize = (em * 2.0f).asSp(),
            lineHeight = (em * 2.3f).asSp(),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                c.song.artist,
                color = ink.copy(alpha = 0.82f),
                fontSize = (em * 1.2f).asSp(),
                lineHeight = (em * 1.5f).asSp(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (c.showHeart) {
                Spacer(Modifier.width(em * 0.6f))
                Icon(IosIcons.Heart, null, tint = ink, modifier = Modifier.size(em * 1.6f))
            }
        }
        if (c.showProgress) {
            Spacer(Modifier.height(em * 0.85f))
            Canvas(Modifier.fillMaxWidth().height(em * 0.85f)) {
                val bar = em.toPx() * 0.28f
                val cy = size.height / 2f
                drawRoundRect(ink.copy(alpha = 0.26f), Offset(0f, cy - bar / 2), Size(size.width, bar), androidx.compose.ui.geometry.CornerRadius(bar))
                drawRoundRect(ink, Offset(0f, cy - bar / 2), Size(size.width * 0.38f, bar), androidx.compose.ui.geometry.CornerRadius(bar))
                drawCircle(ink.copy(alpha = 0.22f), em.toPx() * 0.62f, Offset(size.width * 0.38f, cy))
                drawCircle(ink, em.toPx() * 0.36f, Offset(size.width * 0.38f, cy))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("1:53", color = ink.copy(alpha = 0.55f), fontSize = (em * 0.75f).asSp(), lineHeight = (em * 0.9f).asSp())
                Text("-1:04", color = ink.copy(alpha = 0.55f), fontSize = (em * 0.75f).asSp(), lineHeight = (em * 0.9f).asSp())
            }
        }
        if (c.showControls) {
            Spacer(Modifier.height(em * 0.5f))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(em * 2.8f, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.FastRewind, null, tint = ink, modifier = Modifier.size(em * 1.9f))
                Box(
                    Modifier.size(em * 3.5f).clip(RoundedCornerShape(50)).background(ink.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(IosIcons.Pause, null, tint = ink, modifier = Modifier.size(em * 2.2f))
                }
                Icon(Icons.Rounded.FastForward, null, tint = ink, modifier = Modifier.size(em * 1.9f))
            }
        }
        // Watermark kecil di bawah tengah kartu
        Spacer(Modifier.height(em * 0.9f))
        Row(
            Modifier.fillMaxWidth().graphicsLayer { alpha = 0.62f },
            horizontalArrangement = Arrangement.spacedBy(em * 0.45f, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(em * 1.25f).clip(RoundedCornerShape(em * 0.35f)).background(Color(app.tunes.data.AppIcon.Bawaan.bg))) {
                Image(
                    painter = androidx.compose.ui.res.painterResource(app.tunes.data.AppIcon.Bawaan.fg),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f },
                )
            }
            Text("Olyuno", color = ink, fontWeight = FontWeight.SemiBold, fontSize = (em * 1.05f).asSp(), lineHeight = (em * 1.2f).asSp(), letterSpacing = 0.3.sp)
        }
        }
    }
}

/** Satu lapisan foto: menutupi poster, rata bawah, digeser [offPct] persen lebar poster */
@Composable
internal fun PosterPhotoLayer(bmp: Bitmap, p: PosterPhoto, pw: Float, ph: Float, offPct: Float, dim: Float = 0f) {
    val density = LocalDensity.current
    val scale = maxOf(pw / bmp.width, ph / bmp.height) * p.s / 100f
    val dw = bmp.width * scale
    val dh = bmp.height * scale
    Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription = null,
        contentScale = androidx.compose.ui.layout.ContentScale.FillBounds,
        colorFilter = if (dim > 0f) androidx.compose.ui.graphics.ColorFilter.tint(Color.Black.copy(alpha = dim), androidx.compose.ui.graphics.BlendMode.SrcOver) else null,
        modifier = Modifier
            // TopStart tanpa batas: requiredSize tidak lagi memusatkan ulang (sebelumnya foto bergeser ke kiri dan sisi kanan hitam)
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .offset { IntOffset((pw / 2f - dw / 2f + offPct / 100f * pw).roundToInt(), (ph - dh).roundToInt()) }
            .requiredSize(with(density) { dw.toDp() }, with(density) { dh.toDp() }),
    )
}
