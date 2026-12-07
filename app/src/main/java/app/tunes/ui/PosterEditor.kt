package app.tunes.ui

import android.graphics.Bitmap
import android.widget.Toast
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
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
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

/** Halaman "Buat poster": preview poster, panel bawah 3 tab (Poster, Kartu, Foto) dan tombol Simpan. */
@Composable
internal fun PosterEditor(state: PosterState, onBack: () -> Unit) {
    val context = LocalContext.current
    // Warna otomatis tiap kartu dari cover lagunya.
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
    var saving by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val okGallery = t("Poster disimpan ke Galeri")
    val okFolder = t("Poster disimpan di folder aplikasi")
    val fail = t("Gagal menyimpan poster")
    Column(Modifier.fillMaxSize()) {
        PosterBar(t("Buat poster"), onBack)
        Box(
            Modifier.weight(1f).fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(8.dp),
            contentAlignment = Alignment.Center,
        ) { PosterPreview(state, editing = true) }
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
                when (state.tab) {
                    0 -> PosterTabPoster(state)
                    1 -> PosterTabCard(state)
                    else -> PosterTabPhoto(state)
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(MaterialTheme.colorScheme.primary)
                .softClickable(pressedScale = 0.98f) {
                    if (saving) return@softClickable
                    saving = true
                    scope.launch {
                        val r = try { savePosterPng(context, state, scheme, typo, textStyle) } finally { saving = false }
                        TopMessages.show(when (r) { PosterSave.Gallery -> okGallery; PosterSave.AppFolder -> okFolder; PosterSave.Failed -> fail })
                    }
                }
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) { Text(t(if (saving) "Menyimpan…" else "Simpan"), color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun PosterTabs(state: PosterState) {
    Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(t("Poster"), t("Kartu"), t("Foto")).forEachIndexed { i, label ->
            val on = state.tab == i
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (on) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
                    .softClickable(pressedScale = 0.97f) {
                        state.tab = i
                        state.selPhoto = i == 2 && state.photo != null
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    fontWeight = FontWeight.SemiBold,
                    color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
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
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .softClickable(pressedScale = 0.96f, onClick = onClick)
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

/** Tab Poster: tata letak kartu, format, latar, grain. Watermark Olyuno selalu ada (tanpa pengaturan). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PosterTabPoster(state: PosterState) {
    SectionLabel(t("Tata letak kartu"))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(PosterLayout.Sebar to t("Sebar"), PosterLayout.Rapi to t("Rapi"), PosterLayout.Tumpuk to t("Tumpuk")).forEach { (v, l) ->
            PosterChip(l, state.layout == v) { state.applyLayout(v) }
        }
    }
    SectionLabel(t("Format"))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(PosterFormat.Story to t("9:16 Story"), PosterFormat.Feed to t("4:5 Feed"), PosterFormat.Square to t("1:1 Kotak")).forEach { (v, l) ->
            PosterChip(l, state.format == v) { state.format = v }
        }
    }
    SectionLabel(t("Latar"))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(
            PosterBg.Black to t("Hitam"), PosterBg.Dark to t("Abu gelap"), PosterBg.White to t("Putih"),
            PosterBg.Cover to t("Warna cover"), PosterBg.Gradient to t("Gradien"),
        ).forEach { (v, l) -> PosterChip(l, state.bg == v) { state.bg = v } }
    }
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(t("Grain"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(92.dp))
        Slider(
            value = state.grain.toFloat(),
            onValueChange = { state.grain = it.roundToInt() },
            valueRange = 0f..40f,
            modifier = Modifier.weight(1f),
        )
        Text("${state.grain}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(30.dp), textAlign = TextAlign.End)
    }
}

private fun posterBgBrush(state: PosterState): Brush {
    val c = state.cards.firstOrNull()?.tint ?: Color(0xFF222222)
    return when (state.bg) {
        PosterBg.Black -> Brush.verticalGradient(listOf(Color.Black, Color.Black))
        PosterBg.Dark -> Brush.verticalGradient(listOf(Color(0xFF17181C), Color(0xFF17181C)))
        PosterBg.White -> Brush.verticalGradient(listOf(Color(0xFFF1F0EC), Color(0xFFF1F0EC)))
        PosterBg.Cover -> lerp(c, Color.Black, 0.55f).let { Brush.verticalGradient(listOf(it, it)) }
        PosterBg.Gradient -> Brush.verticalGradient(0f to c, 0.78f to Color.Black, 1f to Color.Black)
    }
}

/** Butiran halus 128 px yang diulang menutup poster (opasitas = nilai Grain / 160). */
@Composable
private fun rememberGrainBrush(): ShaderBrush = remember {
    val size = 128
    val rnd = java.util.Random(7)
    val px = IntArray(size * size) { val v = rnd.nextInt(256); (0xFF shl 24) or (v shl 16) or (v shl 8) or v }
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { it.setPixels(px, 0, size, 0, 0, size, size) }
    ShaderBrush(ImageShader(bmp.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
}

/** Poster (rasio sesuai format) yang pas di area yang tersedia. Lebar kartu mengikuti tinggi poster (basis 9:16). */
@Composable
internal fun PosterPreview(state: PosterState, editing: Boolean = false) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val r = state.format.ratio
        val w = if (maxWidth / maxHeight < r) maxWidth else maxHeight * r
        val h = w / r
        PosterCanvas(state, w, h, editing)
    }
}

@Composable
internal fun PosterCanvas(state: PosterState, w: Dp, h: Dp, editing: Boolean = false, export: PosterExport? = null) {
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
            .background(posterBgBrush(state))
            .then(if (export == null) Modifier.border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp)) else Modifier),
    ) {
        state.photo?.takeIf { it.behind }?.let { PosterPhotoView(state, it, wPx, hPx, editing, export?.photoComp) }
        state.cards.forEach { c ->
            val cw = u * (c.w / 100f)
            PosterCardView(
                c,
                cw,
                Modifier
                    .offset { IntOffset((c.x / 100f * wPx).roundToInt(), (c.y / 100f * hPx).roundToInt()) }
                    .requiredWidth(cw)
                    // pointerInput sebelum graphicsLayer di kartu: gestur dibaca di ruang poster (tidak ikut berputar).
                    .then(if (editing) Modifier.cardGestures(state, c, wPx, hPx) else Modifier),
                selected = editing && state.tab == 1 && !state.selPhoto && state.sel === c,
                artBitmap = export?.art?.get(c.song.thumbnail),
            )
        }
        state.photo?.takeIf { !it.behind }?.let { PosterPhotoView(state, it, wPx, hPx, editing, export?.photoComp) }
        Canvas(Modifier.fillMaxSize()) {
            drawRect(grain, alpha = state.grain / 160f)
        }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = h * 0.025f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val ink = if (light) Color(0xFF111111) else Color.White
            Icon(Icons.Rounded.Headphones, contentDescription = null, tint = ink, modifier = Modifier.size(16.dp))
            Text("Olyuno", color = ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        // Handle putar dan ukuran selalu di lapisan paling atas.
        if (editing && state.tab == 1 && !state.selPhoto) state.sel?.let { PosterHandles(it, wPx, hPx) }
        if (editing && state.tab == 2 && state.selPhoto) state.photo?.let { PosterPhotoHandles(it, wPx, hPx) }
    }
}

@Composable
private fun Dp.asSp(): TextUnit = with(LocalDensity.current) { this@asSp.toSp() }

/**
 * Kartu pemutar tanpa header dan ikon hati: cover, judul, artis, progress dan tombol kontrol.
 * Semua ukuran memakai "em" = lebar kartu / 21, seperti di preview, jadi kartu mengecil/membesar utuh.
 */
@Composable
internal fun PosterCardView(c: PosterCard, width: Dp, modifier: Modifier = Modifier, selected: Boolean = false, artBitmap: Bitmap? = null) {
    val em = width / 21f
    val shape = RoundedCornerShape(em * (c.corner / 10f))
    val tint = c.tint
    val light = c.color == Color(0xFFE8E6DF) && c.style != CardStyle.Glass
    val ink = if (light) Color(0xFF111111) else Color.White
    val base: Modifier = when (c.style) {
        CardStyle.Glass -> Modifier
            .background(tint.copy(alpha = c.opacity / 100f))
            .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.02f), Color.Black.copy(alpha = 0.16f))))
        CardStyle.Solid -> Modifier
            .background(tint)
            .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.11f), Color.Transparent, Color.Black.copy(alpha = 0.18f))))
        CardStyle.Gradient -> Modifier
            .background(Brush.linearGradient(listOf(lerp(tint, Color.White, 0.2f), lerp(tint, Color.Black, 0.45f))))
    }
    Column(
        modifier
            .onSizeChanged { c.wPx = it.width.toFloat(); c.hPx = it.height.toFloat() }
            .graphicsLayer {
                rotationZ = c.rz
                rotationX = c.rx
                rotationY = c.ry
                cameraDistance = 16f * density
            }
            .drawBehind {
                if (selected) {
                    val o = 3.dp.toPx()
                    drawRoundRect(
                        Color.White, Offset(-o, -o), Size(size.width + 2 * o, size.height + 2 * o),
                        androidx.compose.ui.geometry.CornerRadius(em.toPx() * c.corner / 10f + o), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()),
                    )
                }
            }
            .shadow(em * 1.2f, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .then(base)
            .border(1.dp, ink.copy(alpha = 0.23f), shape)
            .padding(horizontal = em * 1.7f, vertical = em * 1.2f),
    ) {
        if (artBitmap != null) {
            Image(
                bitmap = artBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(1.06f).clip(RoundedCornerShape(em * 0.8f)),
            )
        } else {
            Artwork(c.song.thumbnail, Modifier.fillMaxWidth().aspectRatio(1.06f), RoundedCornerShape(em * 0.8f))
        }
        Spacer(Modifier.height(em * 0.75f))
        Text(
            c.song.title,
            color = ink,
            fontSize = (em * 1.4f).asSp(),
            lineHeight = (em * 1.6f).asSp(),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            c.song.artist,
            color = ink.copy(alpha = 0.66f),
            fontSize = em.asSp(),
            lineHeight = (em * 1.2f).asSp(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (c.showProgress) {
            Spacer(Modifier.height(em * 0.85f))
            Canvas(Modifier.fillMaxWidth().height(em * 0.85f)) {
                val bar = em.toPx() * 0.28f
                val cy = size.height / 2f
                drawRoundRect(ink.copy(alpha = 0.26f), Offset(0f, cy - bar / 2), Size(size.width, bar), androidx.compose.ui.geometry.CornerRadius(bar))
                drawRoundRect(ink, Offset(0f, cy - bar / 2), Size(size.width * 0.38f, bar), androidx.compose.ui.geometry.CornerRadius(bar))
                drawCircle(ink, em.toPx() * 0.425f, Offset(size.width * 0.38f, cy))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("1:53", color = ink.copy(alpha = 0.65f), fontSize = (em * 0.62f).asSp())
                Text("-1:04", color = ink.copy(alpha = 0.65f), fontSize = (em * 0.62f).asSp())
            }
        }
        if (c.showControls) {
            Spacer(Modifier.height(em * 0.55f))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(em * 1.9f, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.SkipPrevious, null, tint = ink, modifier = Modifier.size(em * 1.5f))
                Icon(Icons.Rounded.Pause, null, tint = ink, modifier = Modifier.size(em * 2.1f))
                Icon(Icons.Rounded.SkipNext, null, tint = ink, modifier = Modifier.size(em * 1.5f))
            }
        }
    }
}

/** Foto di poster (di depan atau belakang kartu): garis tepi dan bayangan dihitung di latar, lalu bitmap-nya diskalakan. */
@Composable
internal fun PosterPhotoView(state: PosterState, p: PosterPhoto, pw: Float, ph: Float, editing: Boolean, compOverride: Bitmap? = null) {
    val density = LocalDensity.current
    // Selama dihitung ulang, hasil sebelumnya tetap tampil (ukuran subjek sama, hanya tepinya yang berbeda).
    val comp by androidx.compose.runtime.produceState<Bitmap?>(null, p.bitmap, p.stroke, p.shadow) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { renderPhotoComposite(p.bitmap, p.stroke, p.shadow) }
    }
    val bmp = compOverride ?: comp ?: p.bitmap
    val scale = pw * p.s / 100f / p.bitmap.width
    val dw = bmp.width * scale
    val dh = bmp.height * scale
    Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription = null,
        contentScale = androidx.compose.ui.layout.ContentScale.FillBounds,
        modifier = Modifier
            .offset { IntOffset((p.x / 100f * pw - dw / 2f).roundToInt(), (p.y / 100f * ph - dh / 2f).roundToInt()) }
            .requiredSize(with(density) { dw.toDp() }, with(density) { dh.toDp() })
            .then(if (editing) Modifier.photoGestures(state, p, pw, ph) else Modifier)
            .graphicsLayer {
                rotationZ = p.rot
                scaleX = if (p.flip) -1f else 1f
            },
    )
}
