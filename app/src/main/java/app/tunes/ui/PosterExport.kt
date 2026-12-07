package app.tunes.ui

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ProvideTextStyle
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Bahan siap pakai untuk render hasil simpan: sampul sudah didekode dan foto sudah punya garis tepi + bayangan, jadi tidak ada yang dimuat saat render. */
internal class PosterExport(val art: Map<String, Bitmap>, val photoComp: Bitmap?)

internal enum class PosterSave { Gallery, AppFolder, Failed }

/** Lebar hasil simpan (px). Tinggi mengikuti format: Story 1080x1920, Feed 1080x1350, Kotak 1080x1080. */
private const val EXPORT_W = 1080
private const val EXPORT_DENSITY = 3f

private fun Context.activity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

/**
 * Render poster ke PNG 1080 px lalu simpan ke Galeri (Pictures/Olyuno, Android 10+ tanpa izin).
 * Android 9 ke bawah: disimpan di folder aplikasi (tanpa izin penyimpanan).
 */
internal suspend fun savePosterPng(
    context: Context,
    state: PosterState,
    scheme: ColorScheme,
    typo: Typography,
    textStyle: TextStyle,
): PosterSave {
    val bmp = renderPosterBitmap(context, state, scheme, typo, textStyle) ?: return PosterSave.Failed
    return withContext(Dispatchers.IO) { writePosterPng(context.applicationContext, bmp) }
}

private suspend fun renderPosterBitmap(
    context: Context,
    state: PosterState,
    scheme: ColorScheme,
    typo: Typography,
    textStyle: TextStyle,
): Bitmap? {
    val activity = context.activity() ?: return null
    val loader = Coil.imageLoader(context)
    val art = HashMap<String, Bitmap>()
    for (c in state.cards) {
        val url = c.song.thumbnail ?: continue
        if (url in art) continue
        val req = ImageRequest.Builder(context).data(url).allowHardware(false).size(900).build()
        ((loader.execute(req) as? SuccessResult)?.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap?.let { art[url] = it }
    }
    val photoComp = state.photo?.let { p ->
        withContext(Dispatchers.Default) { renderPhotoComposite(p.bitmap, p.stroke, p.shadow) }
    }
    val ex = PosterExport(art, photoComp)
    val wDp = EXPORT_W / EXPORT_DENSITY
    val hDp = wDp / state.format.ratio
    val hPx = Math.round(hDp * EXPORT_DENSITY)
    val holder = arrayOfNulls<GraphicsLayer>(1)
    val ready = CompletableDeferred<Unit>()
    val view = ComposeView(activity).apply {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(EXPORT_DENSITY, 1f)) {
                MaterialTheme(colorScheme = scheme, typography = typo) {
                    ProvideTextStyle(textStyle) {
                        val layer = rememberGraphicsLayer()
                        Box(
                            Modifier
                                .size(wDp.dp, hDp.dp)
                                .drawWithContent {
                                    layer.record { this@drawWithContent.drawContent() }
                                    drawLayer(layer)
                                },
                        ) { PosterCanvas(state, wDp.dp, hDp.dp, editing = false, export = ex) }
                        LaunchedEffect(Unit) { holder[0] = layer; ready.complete(Unit) }
                    }
                }
            }
        }
    }
    val decor = activity.window.decorView as ViewGroup
    // Di belakang isi layar (tidak terlihat), ukuran asli 1080 px supaya hasilnya tajam di perangkat apa pun.
    decor.addView(view, 0, FrameLayout.LayoutParams(EXPORT_W, hPx))
    try {
        withTimeoutOrNull(5000) { ready.await() } ?: return null
        val layer = holder[0] ?: return null
        var out: Bitmap? = null
        for (i in 0 until 20) {
            delay(100)
            if (layer.size == IntSize.Zero) continue
            out = runCatching { layer.toImageBitmap().asAndroidBitmap() }.getOrNull()
            if (out != null) break
        }
        return out
    } finally {
        decor.removeView(view)
    }
}

/** Uri PNG terakhir yang disimpan ke Galeri (dipakai tombol Bagikan). */
internal var lastPosterUri: android.net.Uri? = null

private fun writePosterPng(app: Context, bmp: Bitmap): PosterSave {
    val name = "olyuno-poster-" + System.currentTimeMillis()
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = app.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "$name.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Olyuno")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return PosterSave.Failed
            try {
                val ok = resolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: false
                if (!ok) throw java.io.IOException("compress")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                lastPosterUri = uri
                PosterSave.Gallery
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                PosterSave.Failed
            }
        } else {
            val dir = java.io.File(app.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: app.filesDir, "Olyuno").apply { mkdirs() }
            java.io.File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            PosterSave.AppFolder
        }
    } catch (e: Exception) {
        PosterSave.Failed
    }
}
