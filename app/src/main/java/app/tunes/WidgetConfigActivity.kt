package app.tunes

import app.tunes.ui.IosIcons
import kotlin.math.roundToInt
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import app.tunes.ui.SystemToast
import app.tunes.ui.SoftButton
import app.tunes.ui.softClickable
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tunes.i18n.t
import app.tunes.player.OlyunoWidget
import app.tunes.player.OlyunoWidgetSquare
import app.tunes.ui.theme.OlyunoTheme

/**
 * Pengaturan widget Olyuno. Terbuka otomatis saat widget ditaruh di layar utama (peluncur memanggilnya dengan
 * id widget; Selesai = widget jadi, Kembali = batal), dan dari Pengaturan > Widget (tanpa id). Pratinjau di atas
 * langsung mengikuti pilihan; perubahan baru disimpan saat Selesai ditekan.
 */
class WidgetConfigActivity : ComponentActivity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Batal secara bawaan: kalau pengguna keluar tanpa Selesai, peluncur tidak menaruh widget.
        setResult(Activity.RESULT_CANCELED)
        widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val start = OlyunoWidget.look(this)
        // Widget 1x1 yang baru ditaruh langsung membuka pratinjau 1x1.
        val startSquare = widgetId != AppWidgetManager.INVALID_APPWIDGET_ID &&
            AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId)?.provider?.className?.endsWith("OlyunoWidgetSquare") == true
        setContent {
            OlyunoTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    var look by remember { mutableStateOf(start) }
                    var kind by remember { mutableStateOf(if (startSquare) 1 else 0) } // 0 = 4x1, 1 = 1x1
                    var playing by remember { mutableStateOf(true) }
                    Column(Modifier.fillMaxSize().statusBarsPadding()) {
                        // Pratinjau widget yang dipilih, selalu di paling atas.
                        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                            Text(t("Pengaturan widget"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(12.dp))
                            if (kind == 0) WidgetPreview(look, playing) { playing = !playing }
                            else SquarePreview(look, playing) { playing = !playing }
                        }
                        Column(
                            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            // Dari peluncur, jenis widget sudah ditentukan oleh widget yang ditaruh, jadi pilihan disembunyikan.
                            if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
                            Text(t("Pilih widget"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(3.dp),
                            ) {
                                listOf("4×1", "1×1").forEachIndexed { i, label ->
                                    val on = kind == i
                                    Box(
                                        Modifier.weight(1f).height(38.dp).softClickable(pressedScale = 0.95f, shape = RoundedCornerShape(12.dp)) { kind = i }.clip(RoundedCornerShape(12.dp))
                                            .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            label, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                                            color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                            }
                            Spacer(Modifier.height(4.dp))
                            if (kind == 0) {
                                ToggleRow(t("Tampilkan sampul"), look.cover) { look = look.copy(cover = it) }
                                ToggleRow(t("Tampilkan judul lagu"), look.title) { look = look.copy(title = it) }
                                ToggleRow(t("Tampilkan nama artis"), look.artist) { look = look.copy(artist = it) }
                                ToggleRow(t("Tampilkan tombol favorit"), look.like) { look = look.copy(like = it) }
                                ToggleRow(t("Tampilkan tombol sebelumnya / berikutnya"), look.buttons) { look = look.copy(buttons = it) }
                            } else {
                                Text(
                                    t("Ketuk widget untuk memunculkan tombol putar / jeda; hilang sendiri setelah 3 detik."),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(t("Kepekatan latar"), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                                Text("${look.opacity}%", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            app.tunes.ui.CleanSlider(
                                value = look.opacity.toFloat(),
                                onValueChange = { look = look.copy(opacity = it.roundToInt()) },
                                valueRange = 30f..100f,
                                valueLabel = { "${it.roundToInt()}%" },
                            )
                        }
                        SoftButton(
                            onClick = { finishWith(look, kind) },
                            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp).height(52.dp),
                            shape = RoundedCornerShape(28.dp),
                        ) { Text(t("Selesai"), fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
    }

    private fun finishWith(look: OlyunoWidget.Companion.Look, kind: Int) {
        OlyunoWidget.saveLook(this, look)
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        } else {
            // Dibuka dari Pengaturan: kalau jenis yang dipilih belum ada di layar utama, minta peluncur menaruhnya.
            pinIfMissing(this, kind == 1)
        }
        finish()
    }

    companion object {
        /**
         * Dari Pengaturan > Widget: kalau sudah ada widget, buka pengaturannya; kalau belum, minta peluncur
         * menaruhnya (satu ketukan di Android 8+), atau tampilkan petunjuk manual bila peluncur tidak mendukung.
         */
        fun open(ctx: Context) {
            // Selalu buka pengaturan dulu: di sana pengguna memilih 4x1 atau 1x1, lalu Selesai menaruh jenis yang dipilih.
            ctx.startActivity(Intent(ctx, WidgetConfigActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        private fun pinIfMissing(ctx: Context, square: Boolean) {
            val provider = ComponentName(
                ctx, if (square) OlyunoWidgetSquare::class.java else OlyunoWidget::class.java,
            )
            val mgr = AppWidgetManager.getInstance(ctx)
            if (mgr.getAppWidgetIds(provider).isNotEmpty()) return
            if (mgr.isRequestPinAppWidgetSupported) {
                mgr.requestPinAppWidget(provider, null, null)
            } else {
                SystemToast.show(t("Tahan layar utama, pilih Widget, lalu cari Olyuno."), long = true)
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.bodyLarge)
        app.tunes.ui.SmoothSwitch(checked = checked, onCheckedChange = onChange)
    }
}

/** Tiruan widget asli (4x1) dengan data contoh, mengikuti pilihan di bawahnya. */
@Composable
private fun WidgetPreview(look: OlyunoWidget.Companion.Look, playing: Boolean, onPlayPause: () -> Unit) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color(0xFF3A4458).copy(alpha = 0.35f)).padding(14.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(76.dp)
                .alpha(look.opacity / 100f)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF1B1B20))
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (look.cover) {
                Box(
                    Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF3B2A8F), Color(0xFFC2379D), Color(0xFFFF8A5B)))),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.size(56.dp)) {
                        drawCircle(Color(0xFFFFD27A).copy(alpha = 0.9f), size.minDimension * 0.24f, Offset(size.width / 2, size.height * 0.61f))
                        drawRect(Color(0xFF1B1038).copy(alpha = 0.55f), Offset(0f, size.height * 0.72f), androidx.compose.ui.geometry.Size(size.width, size.height * 0.28f))
                    }
                    Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(24.dp))
                }
            }
            Column(Modifier.weight(1f).padding(start = if (look.cover) 12.dp else 6.dp)) {
                if (look.title) Text(t("Judul lagu"), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (look.artist) Text(t("Nama artis"), color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (look.like) Icon(IosIcons.Heart, null, tint = Color.White, modifier = Modifier.size(24.dp))
            if (look.buttons) Icon(IosIcons.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(28.dp))
            Icon(
                if (playing) IosIcons.Pause else IosIcons.Play, null, tint = Color.White,
                modifier = Modifier.size(36.dp).softClickable(pressedScale = 0.9f, shape = CircleShape) { onPlayPause() },
            )
            if (look.buttons) Icon(IosIcons.SkipNext, null, tint = Color.White, modifier = Modifier.size(32.dp))
        }
    }
}

/** Tiruan widget 1x1: ketuk memunculkan tombol putar / jeda, hilang sendiri setelah 3 detik. */
@Composable
private fun SquarePreview(look: OlyunoWidget.Companion.Look, playing: Boolean, onPlayPause: () -> Unit) {
    var show by remember { mutableStateOf(false) }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(tick) {
        if (show) { delay(3000); show = false }
    }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color(0xFF3A4458).copy(alpha = 0.35f)).padding(14.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(76.dp)
                .alpha(look.opacity / 100f)
                .softClickable(pressedScale = 0.97f, shape = RoundedCornerShape(20.dp)) { show = true; tick++ }
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF3B2A8F), Color(0xFFC2379D), Color(0xFFFF8A5B)))),
            contentAlignment = Alignment.Center,
        ) {
            if (!show) Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(28.dp))
            if (show) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)))
                Box(
                    Modifier.size(40.dp).softClickable(pressedScale = 0.95f, shape = CircleShape) { onPlayPause(); tick++ }.clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (playing) IosIcons.Pause else IosIcons.Play, null, tint = Color.White, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}
