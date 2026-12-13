package app.tunes.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.tunes.i18n.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/** Baca foto pilihan, putar sesuai EXIF, kecilkan ke maks 1600 px. null = gagal */
private suspend fun decodeForCrop(ctx: android.content.Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val r = ctx.contentResolver
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        r.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, b) }
        var sample = 1
        while (max(b.outWidth, b.outHeight) / sample > 1600) sample *= 2
        val o = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = r.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) } ?: return@runCatching null
        val deg = runCatching {
            r.openInputStream(uri)?.use {
                when (android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
                    android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)
        if (deg == 0f) bmp else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(deg) }, true)
    }.getOrNull()
}

/**
 * Layar atur foto profil: geser dan cubit/zoom foto di dalam lingkaran,
 * bagian di dalam lingkaran itulah yang jadi foto profil.
 */
@Composable
fun ProfilePhotoCropper(uri: Uri, onDone: (Bitmap) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var bmp by remember(uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(uri) {
        val b = decodeForCrop(ctx, uri)
        if (b == null) {
            SystemToast.show(t("Foto tidak bisa dipakai."))
            onDismiss()
        } else bmp = b
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // Jendela dialog dibuat layar penuh sampai ke bawah bar sistem, tanpa dim dan bar abu-abu
        val view = androidx.compose.ui.platform.LocalView.current
        androidx.compose.runtime.SideEffect {
            (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window?.let { w ->
                w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
                w.setDimAmount(0f)
                androidx.core.view.WindowCompat.setDecorFitsSystemWindows(w, false)
                w.statusBarColor = android.graphics.Color.TRANSPARENT
                w.navigationBarColor = android.graphics.Color.TRANSPARENT
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    w.isNavigationBarContrastEnforced = false
                    w.isStatusBarContrastEnforced = false
                }
            }
        }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            val b = bmp
            if (b != null) CropBody(b, onDone, onDismiss)
        }
    }
}

@Composable
private fun CropBody(bmp: Bitmap, onDone: (Bitmap) -> Unit, onDismiss: () -> Unit) {
    val density = LocalDensity.current
    // zoom relatif terhadap skala "pas lingkaran"; pan = geseran pusat foto (px layar)
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val img = remember(bmp) { bmp.asImageBitmap() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val d = minOf(wPx, hPx) - with(density) { 48.dp.toPx() }
        val r = d / 2f
        val cx = wPx / 2f
        val cy = hPx / 2f
        val fit = d / minOf(bmp.width, bmp.height) // skala pas lingkaran
        fun clampPan(p: Offset, z: Float): Offset {
            val halfW = bmp.width * fit * z / 2f
            val halfH = bmp.height * fit * z / 2f
            return Offset(p.x.coerceIn(-(halfW - r), halfW - r), p.y.coerceIn(-(halfH - r), halfH - r))
        }
        // Foto digambar di seluruh layar; judul dan tombol di bawah ini menimpanya
        Canvas(
            Modifier.fillMaxSize().pointerInput(bmp) {
                detectTransformGestures { _, gPan, gZoom, _ ->
                    val nz = (zoom * gZoom).coerceIn(1f, 6f)
                    zoom = nz
                    pan = clampPan(pan + gPan, nz)
                }
            },
        ) {
            val s = fit * zoom
            val dw = (bmp.width * s).toInt()
            val dh = (bmp.height * s).toInt()
            drawImage(
                img,
                dstOffset = IntOffset((cx + pan.x - dw / 2f).toInt(), (cy + pan.y - dh / 2f).toInt()),
                dstSize = IntSize(dw, dh),
            )
            val hole = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
                addOval(androidx.compose.ui.geometry.Rect(cx - r, cy - r, cx + r, cy + r))
            }
            drawPath(hole, Color.Black.copy(alpha = 0.62f))
            drawCircle(Color.White.copy(alpha = 0.9f), radius = r, center = Offset(cx, cy), style = Stroke(width = 2f))
        }
        // Judul tetap tampil di atas foto walau di-zoom atau digeser
        Text(
            t("Atur foto profil"),
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(top = 16.dp),
        )
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
        ) {
            CropButton(t("Batal"), primary = false, modifier = Modifier.weight(1f), onClick = onDismiss)
            CropButton(t("Pakai"), primary = true, modifier = Modifier.weight(1f)) {
                // bagian foto di dalam lingkaran, dalam piksel bitmap
                val s = fit * zoom
                val side = (d / s).coerceAtMost(minOf(bmp.width, bmp.height).toFloat())
                val left = (bmp.width / 2f - pan.x / s - side / 2f).coerceIn(0f, bmp.width - side)
                val top = (bmp.height / 2f - pan.y / s - side / 2f).coerceIn(0f, bmp.height - side)
                val crop = Bitmap.createBitmap(bmp, left.toInt(), top.toInt(), side.toInt().coerceAtLeast(1), side.toInt().coerceAtLeast(1))
                val out = if (crop.width > 512) Bitmap.createScaledBitmap(crop, 512, 512, true) else crop
                onDone(out)
            }
        }
    }
}

@Composable
private fun CropButton(label: String, primary: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        // softClickable di depan supaya skala tekan dan glow berlaku ke seluruh tombol (latar ikut mengecil)
        modifier
            .height(50.dp)
            .softClickable(shape = RoundedCornerShape(14.dp), onClick = onClick)
            .clip(RoundedCornerShape(14.dp))
            .background(if (primary) Color.White else Color.White.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (primary) Color.Black else Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}
