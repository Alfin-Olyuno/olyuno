package app.tunes.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import app.tunes.data.IslandColor
import app.tunes.data.IslandButtonStyle
import app.tunes.data.IslandShape
import app.tunes.data.IslandStyle
import app.tunes.i18n.t
import app.tunes.player.Look
import app.tunes.player.islandBackground
import app.tunes.player.islandLook
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Modal "Preview Dynamic Island": dua kotak bersudut membulat. Atas = island kecil, bawah = island besar,
 * keduanya hidup (equalizer menari, seek bar berjalan) dan mengikuti gaya yang sedang dipilih.
 * Selalu memakai lagu contoh: judul "Judul lagu" dan sampul buatan sendiri.
 */
@Composable
internal fun IslandPreviewDialog(
    style: IslandStyle,
    color: IslandColor,
    custom: Int,
    corner: Float = 1f,
    shape: IslandShape = IslandShape.Rounded,
    bigScale: Float = 1f,
    textScale: Float = 1f,
    buttonStyle: IslandButtonStyle = IslandButtonStyle.Filled,
    showButtons: Boolean = true,
    showArtist: Boolean = true,
    showTitle: Boolean = true,
    showLyrics: Boolean = false,
    opacity: Float = 1f,
    onDismiss: () -> Unit,
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val look = remember(style, color, custom, dark, corner) { islandLook(style, color, custom, dark, true, corner) }

    // Pratinjau selalu memakai lagu contoh (judul tetap + sampul buatan sendiri), bukan lagu yang sedang diputar.
    val palette = remember { SongPalette(top = Color(0xFF5A5A62), bottom = Color(0xFF2A2A2F), accent = Color(0xFFF2F2F5)) }
    val (topInt, bottomInt) = remember(look, palette) { islandBackground(look, palette) }
    val raw = palette.accent
    val accent = if (look.lightSurface) androidx.compose.ui.graphics.lerp(raw, Color.Black, 0.5f) else raw

    // Waktu demo yang berputar 0 -> 3:30 terus-menerus.
    val demo = rememberInfiniteTransition(label = "islandDemo")
    val progress by demo.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart),
        label = "demoProgress",
    )

    val data = PreviewData(
        title = t("Judul lagu"),
        artist = t("Nama artis"),
        playing = true,
        progress = progress,
        durationMs = 210_000L,
        look = look,
        top = Color(topInt),
        bottom = Color(bottomInt),
        accent = accent,
        opacity = opacity,
        circle = shape == IslandShape.Circle,
        bigScale = bigScale,
        textScale = textScale,
        outlineButtons = buttonStyle == IslandButtonStyle.Outline,
        showButtons = showButtons,
        showArtist = showArtist,
        showTitle = showTitle,
        showLyrics = showLyrics,
    )

    IosDialog(
        onDismiss = onDismiss,
        title = t("Preview Dynamic Island"),
        actions = listOf(IosAction(t("Tutup"), onDismiss, bold = true)),
    ) {
        // Isi diberi jarak 16dp kiri-kanan (IosDialog tidak memberi), supaya kotak tidak menempel ke tepi dialog
        // dan label sejajar dengan kotaknya.
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
            StageLabel(t("Kartu kecil"))
            Spacer(Modifier.height(8.dp))
            PreviewStage(Modifier.height(76.dp), dark = dark, glow = null, statusLine = true) { IslandMini(data) }
            Spacer(Modifier.height(18.dp))
            StageLabel(t("Kartu diperluas"))
            Spacer(Modifier.height(8.dp))
            PreviewStage(Modifier, dark = dark, glow = data.accent, statusLine = false, extraV = bigExtra(data)) { IslandBig(data) }
        }
    }
}

@Composable
private fun StageLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp),
    )
}

/** Tambahan tinggi di atas dan bawah kotak supaya kartu besar yang diperbesar tidak terpotong. */
private fun bigExtra(d: PreviewData): androidx.compose.ui.unit.Dp {
    val h = (if (d.showButtons) 184f else 132f) + (if (d.showLyrics) 24f else 0f)
    return (h * (d.bigScale - 1f).coerceAtLeast(0f) / 2f).dp
}

private class PreviewData(
    val title: String,
    val artist: String,
    val playing: Boolean,
    val progress: Float,
    val durationMs: Long,
    val look: Look,
    val top: Color,
    val bottom: Color,
    val accent: Color,
    val opacity: Float = 1f,
    val circle: Boolean = false,
    val bigScale: Float = 1f,
    val textScale: Float = 1f,
    val outlineButtons: Boolean = false,
    val showButtons: Boolean = true,
    val showArtist: Boolean = true,
    val showTitle: Boolean = true,
    val showLyrics: Boolean = false,
)

/**
 * Kotak bersudut membulat berlatar gelap tempat island ditaruh. [statusLine] = garis tipis seperti batas
 * status bar (kartu kecil); [glow] = pendar warna cover di sekeliling kartu (kartu diperluas).
 */
@Composable
private fun PreviewStage(
    modifier: Modifier,
    dark: Boolean,
    glow: Color?,
    statusLine: Boolean,
    extraV: androidx.compose.ui.unit.Dp = 0.dp,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(if (dark) listOf(Color(0xFF3C3C41), Color(0xFF28282C)) else listOf(Color(0xFFE6E6EB), Color(0xFFD0D0D6))))
            .border(1.dp, (if (dark) Color.White else Color.Black).copy(alpha = if (dark) 0.08f else 0.06f), RoundedCornerShape(20.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (glow != null) {
            Box(
                Modifier.matchParentSize().background(
                    Brush.radialGradient(listOf(glow.copy(alpha = 0.05f), Color.Transparent)),
                ),
            )
        }
        Box(
            Modifier.padding(horizontal = 14.dp, vertical = if (statusLine) 0.dp else 14.dp + extraV),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

@Composable
private fun islandSurface(d: PreviewData, radiusDp: Float): Modifier {
    val shape = RoundedCornerShape(radiusDp.dp)
    return Modifier
        .alpha(d.opacity)
        .shadow(10.dp, shape, ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.5f))
        .clip(shape)
        .background(Brush.verticalGradient(listOf(d.top, d.bottom)))
        .border(1.dp, Color(d.look.stroke), shape)
}

@Composable
private fun IslandMini(d: PreviewData) {
    if (d.circle) {
        // Bentuk Bulat: lingkaran 40dp, hanya logo lagu di tengah.
        Box(
            Modifier
                .size(40.dp)
                .then(islandSurface(d, 20f)),
            contentAlignment = Alignment.Center,
        ) { PreviewArt(d, 28, 14) }
        return
    }
    Row(
        Modifier
            .width(196.dp)
            .height(40.dp)
            .then(islandSurface(d, d.look.miniR))
            .padding(start = 8.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PreviewArt(d, 24, 7)
        if (d.showTitle) {
            Text(
                d.title,
                color = Color(d.look.main),
                fontSize = (12f * d.textScale).sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        Bars(d.playing, d.accent, Modifier.size(20.dp, 18.dp))
    }
}

@Composable
private fun IslandBig(d: PreviewData) {
    val main = Color(d.look.main)
    Column(
        Modifier
            .graphicsLayer(scaleX = d.bigScale, scaleY = d.bigScale)
            .widthIn(max = 400.dp)
            // Lebar dikecilkan sebesar skala supaya kartu yang diperbesar tetap muat di dalam kotak.
            .fillMaxWidth(1f / d.bigScale.coerceAtLeast(1f))
            // Baris lirik menambah 24dp (sama dengan kartu asli).
            .height((if (d.showButtons) 184.dp else 132.dp) + (if (d.showLyrics) 24.dp else 0.dp))
            .then(islandSurface(d, d.look.bigR))
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PreviewArt(d, 52, 12)
            Column(Modifier.weight(1f).padding(start = 12.dp, end = 10.dp)) {
                if (d.showTitle) {
                    Text(d.title, color = main, fontSize = (16f * d.textScale).sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (d.showArtist) {
                    Text(d.artist, color = Color(d.look.sub), fontSize = (13f * d.textScale).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            // Tombol Love hanya di kartu besar: kotak 40dp, hati 22dp (outline).
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                Icon(IosIcons.Heart, null, tint = main, modifier = Modifier.size(20.dp))
            }
            Bars(d.playing, d.accent, Modifier.size(20.dp, 18.dp).graphicsLayer(scaleX = 1.25f, scaleY = 1.25f, transformOrigin = TransformOrigin(1f, 0.5f)))
        }
        Spacer(Modifier.height(8.dp))
        Canvas(Modifier.fillMaxWidth().height(22.dp)) {
            val h = 4.dp.toPx()
            val cy = size.height / 2
            drawRoundRect(Color(d.look.track), Offset(0f, cy - h / 2), Size(size.width, h), CornerRadius(h / 2))
            drawRoundRect(d.accent, Offset(0f, cy - h / 2), Size(size.width * d.progress, h), CornerRadius(h / 2))
        }
        Row(Modifier.fillMaxWidth()) {
            val timeColor = Color(d.look.time)
            Text(fmt((d.progress * d.durationMs).toLong()), color = timeColor, fontSize = (11f * d.textScale).sp)
            Spacer(Modifier.weight(1f))
            Text(fmt(d.durationMs), color = timeColor, fontSize = (11f * d.textScale).sp)
        }
        if (d.showLyrics) Box(Modifier.fillMaxWidth().height(24.dp), contentAlignment = Alignment.Center) {
            Text(
                t("Baris lirik yang sedang dinyanyikan"),
                color = main,
                fontSize = (14f * d.textScale).sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (d.showButtons) Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            val o = d.outlineButtons
            Icon(
                if (o) IosIcons.SkipPrevious else IosIcons.SkipPrevious,
                null, tint = Color(d.look.icon), modifier = Modifier.size(32.dp),
            )
            Box(
                Modifier
                    .padding(horizontal = 22.dp)
                    .size(48.dp)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    when {
                        o && d.playing -> IosIcons.Pause
                        o -> IosIcons.Play
                        d.playing -> IosIcons.Pause
                        else -> IosIcons.Play
                    },
                    null,
                    tint = Color(d.look.icon),
                    modifier = Modifier.size(28.dp),
                )
            }
            Icon(
                if (o) IosIcons.SkipNext else IosIcons.SkipNext,
                null, tint = Color(d.look.icon), modifier = Modifier.size(32.dp),
            )
        }
    }
}

/** Sampul lagu contoh: kotak abu polos dengan not musik. */
@Composable
private fun PreviewArt(d: PreviewData, sizeDp: Int, radiusDp: Int) {
    Box(
        Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(radiusDp.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF55555C), Color(0xFF2E2E33)))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.size((sizeDp * 0.42f).dp),
        )
    }
}

/** Lima batang equalizer (3dp, ujung bulat, tumbuh dari tengah, 4-18dp, amplitudo berbentuk lonceng); turun jadi titik saat dijeda. */
@Composable
private fun Bars(playing: Boolean, color: Color, modifier: Modifier) {
    val tr = rememberInfiniteTransition(label = "bars")
    val t by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "barsT")
    val env = floatArrayOf(0.6f, 0.85f, 1f, 0.8f, 0.62f)
    Canvas(modifier) {
        val n = 5
        val barW = 3.dp.toPx()
        val step = (size.width - barW) / (n - 1)
        for (i in 0 until n) {
            val w = abs(sin(2.0 * PI * (t + i * 0.19))).toFloat()
            val hDp = if (playing) 4f + 14f * env[i] * (0.2f + 0.8f * w) else 4f
            val h = hDp.dp.toPx()
            drawRoundRect(color, Offset(i * step, (size.height - h) / 2f), Size(barW, h), CornerRadius(barW / 2))
        }
    }
}

private fun fmt(ms: Long): String {
    val s = (ms / 1000).toInt().coerceAtLeast(0)
    return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60)
}
