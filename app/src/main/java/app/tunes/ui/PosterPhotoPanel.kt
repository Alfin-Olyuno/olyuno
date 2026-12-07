package app.tunes.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
private fun PhotoSliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(112.dp))
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
        Text("${value.roundToInt()}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
    }
}

/** Tab Foto (opsional): pilih foto, latar dipotong otomatis di perangkat (ML Kit), lalu ukuran/rotasi/garis tepi/bayangan/letak. */
@Composable
internal fun PosterTabPhoto(state: PosterState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val unreadable = t("Foto tidak bisa dibaca")
    val noCut = t("Latar tidak bisa dipotong, foto dipakai apa adanya")
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                state.busy = true
                val r = try { loadPosterPhoto(context.applicationContext, uri) } finally { state.busy = false }
                if (r == null) {
                    Toast.makeText(context, unreadable, Toast.LENGTH_SHORT).show()
                } else {
                    val p = PosterPhoto(r.bitmap)
                    // Tinggi awal foto dijaga muat di poster 9:16; ukuran ini juga batas terkecilnya.
                    val aspect = r.bitmap.height.toFloat() / r.bitmap.width
                    p.s = (116f / aspect).coerceIn(35f, 80f)
                    p.s0 = p.s
                    state.photo = p
                    state.selPhoto = true
                    if (!r.cut) Toast.makeText(context, noCut, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val p = state.photo
    if (state.busy) {
        Row(Modifier.padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 3.dp)
            Text(t("Memotong latar…"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    if (p == null) {
        Row(Modifier.padding(top = 12.dp)) { PosterChip(t("Pilih foto"), false) { picker.launch("image/*") } }
        Text(
            t("Foto bersifat opsional. Latar dipotong otomatis di perangkatmu, foto tidak dikirim ke server."),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 10.dp),
        )
        return
    }
    Spacer(Modifier.height(6.dp))
    PhotoSliderRow(t("Ukuran"), p.s, p.s0..maxOf(PHOTO_S_MAX, p.s0)) { p.s = it }
    PhotoSliderRow(t("Rotasi"), p.rot, -180f..180f) { p.rot = it.roundToInt().toFloat() }
    PhotoSliderRow(t("Garis tepi putih"), p.stroke, 0f..8f) { p.stroke = it.roundToInt().toFloat() }
    PhotoSliderRow(t("Bayangan"), p.shadow, 0f..30f) { p.shadow = it.roundToInt().toFloat() }
    Text(
        t("Letak").uppercase(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PosterChip(t("Depan kartu"), !p.behind) { p.behind = false }
        PosterChip(t("Belakang kartu"), p.behind) { p.behind = true }
    }
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(t("Balik horizontal"), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = p.flip, onCheckedChange = { p.flip = it })
    }
    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PosterChip(t("Ganti foto"), false) { picker.launch("image/*") }
        PosterChip(t("Hapus foto"), false) {
            state.photo = null
            state.selPhoto = false
        }
    }
}
