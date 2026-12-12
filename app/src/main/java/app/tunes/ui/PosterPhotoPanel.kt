package app.tunes.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.border
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tunes.i18n.t
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
internal fun PhotoSliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, format: ((Float) -> String)? = null, onChange: (Float) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(solidFill())
            .padding(start = 14.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(104.dp))
        CleanSlider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range, valueLabel = { format?.invoke(it) ?: "${it.roundToInt()}" }, modifier = Modifier.weight(1f))
        Text(format?.invoke(value) ?: "${value.roundToInt()}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End, modifier = Modifier.widthIn(min = 34.dp))
    }
}

/** Proses potong jalan di scope sendiri supaya tetap selesai walau panel Foto tertutup (pindah tab). */
private val photoScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main)

/**
 * Tab Foto (opsional): pilih foto lalu foto langsung tampil di belakang poster dan latarnya dipotong di perangkat dengan progres persen.
 * Latar foto tetap ada; objek potongan tampil paling depan. Setelah dipotong foto terkunci, yang digeser adalah editornya.
 */
@Composable
internal fun PosterTabPhoto(state: PosterState) {
    val context = LocalContext.current
    val unreadable = t("Foto tidak bisa dibaca.")
    val noCut = t("Latar tidak bisa dipotong, foto dipakai apa adanya.")
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val app = context.applicationContext
            photoScope.launch {
                val src = readPosterPhoto(app, uri)
                if (src == null) {
                    SystemToast.show(unreadable)
                    return@launch
                }
                val p = PosterPhoto(src)
                p.cutJob = kotlin.coroutines.coroutineContext[kotlinx.coroutines.Job]
                state.photo = p
                val fg = try {
                    cutPosterPhoto(app, src) { p.progress = it }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    null
                }
                p.progress = 1f
                // Latar diisi dulu (objek dihapus dari latar) baru objek potongan dipasang, supaya objek tidak sempat tampil dua kali.
                if (fg != null) p.bgFill = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { runCatching { inpaintBackground(src, fg) }.getOrNull() }
                p.cut = fg
                p.cutting = false
                if (fg == null && state.photo === p) SystemToast.show(noCut, long = true)
            }
        }
    }
    val p = state.photo
    if (p == null) {
        Row(Modifier.padding(top = 2.dp)) { PosterChip(t("Pilih foto"), false) { picker.launch("image/*") } }
        return
    }
    // Progres potong tidak ditampilkan di sini; ada di atas poster.
    if (p.cutting) return
    Spacer(Modifier.height(6.dp))
    PhotoSliderRow(t("Ukuran"), p.s, 100f..200f) { p.s = it.roundToInt().toFloat() }
    PhotoSliderRow(t("Gelapkan latar"), p.dim, 0f..70f) { p.dim = it.roundToInt().toFloat() }
    if (p.cut != null) PhotoSliderRow(t("Blur latar"), p.blur, 0f..100f) { p.blur = it.roundToInt().toFloat() }
    if (p.cut == null) Text(
        t("Seret area kosong di poster untuk menggeser foto."),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(top = 8.dp),
    )
    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PosterChip(t("Tengahkan"), false) { p.centerAll() }
        PosterChip(t("Ganti foto"), false) { picker.launch("image/*") }
        PosterChip(t("Hapus foto"), false) { state.photo = null }
    }
}
