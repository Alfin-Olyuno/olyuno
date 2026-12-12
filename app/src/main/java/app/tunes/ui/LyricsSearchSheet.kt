package app.tunes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.tunes.i18n.t
import app.tunes.lyrics.LyricLine
import kotlinx.coroutines.delay

/**
 * Permintaan untuk membawa tampilan lirik ke baris [index] (dari hasil pencarian). [token] dibuat baru
 * setiap kali supaya memilih baris yang sama dua kali tetap memicu gulir.
 */
data class LyricsJump(val index: Int, val token: Long)

/** Indeks baris lirik (atau terjemahannya) yang memuat [query], tanpa membedakan huruf besar-kecil. */
internal fun searchLyricLines(lines: List<LyricLine>, translations: List<String>?, query: String): List<Int> {
    val q = query.trim().replace(Regex("""\s+"""), " ")
    if (q.isEmpty()) return emptyList()
    val out = ArrayList<Int>()
    for ((i, line) in lines.withIndex()) {
        if (line.text.isBlank()) continue
        val tr = translations?.getOrNull(i).orEmpty()
        if (line.text.contains(q, ignoreCase = true) || tr.contains(q, ignoreCase = true)) out += i
    }
    return out
}

private fun highlighted(text: String, q: String, color: Color): AnnotatedString = buildAnnotatedString {
    if (q.isEmpty()) {
        append(text)
        return@buildAnnotatedString
    }
    var i = 0
    while (true) {
        val j = text.indexOf(q, i, ignoreCase = true)
        if (j < 0) {
            append(text.substring(i))
            break
        }
        append(text.substring(i, j))
        withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) { append(text.substring(j, j + q.length)) }
        i = j + q.length
    }
}

/**
 * Modal "Cari lirik" bergaya dialog Olyuno (kartu membulat 22dp, garis tipis pemisah, kolom isian berlatar tipis,
 * tombol "Tutup" penuh lebar, sama seperti [IosDialog]): ketik bagian lirik, hasilnya daftar baris yang memuat
 * tulisan itu (kata yang cocok ditebalkan). Memilih satu hasil memanggil [onPick] dengan indeks barisnya.
 *
 * Ukuran modal mengikuti isi: pendek saat belum ada hasil (kosong / tidak ditemukan), tumbuh dengan halus sesuai
 * jumlah hasil sampai maksimal 2/3 tinggi layar. Judul + kolom cari menempel di atas, tombol "Tutup" menempel di
 * bawah, hanya daftar hasil di tengah yang bisa digulir.
 */
@Composable
private fun LyricsSearchSheetBody(
    lines: List<LyricLine>,
    translations: List<String>?,
    synced: Boolean,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val q = query.trim().replace(Regex("""\s+"""), " ")
    val matches = remember(lines, translations, q) { searchLyricLines(lines, translations, q) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val scheme = MaterialTheme.colorScheme
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        DialogDim()
        LaunchedEffect(Unit) {
            delay(150)
            runCatching { focus.requestFocus() }
        }
        // Dialog tampil di jendela sendiri: warna teks harus ditetapkan di sini (sama seperti IosDialog).
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 24.dp), contentAlignment = Alignment.Center) {
                Column(
                    Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        // Kartu pendek (secukupnya) saat belum ada hasil; tumbuh mengikuti jumlah hasil sampai
                        // maksimal 2/3 tinggi layar, sesudah itu hanya daftar hasil yang bergulir.
                        .heightIn(max = (LocalConfiguration.current.screenHeightDp * 2f / 3f).dp)
                        .smoothContentSize()
                        .clip(RoundedCornerShape(28.dp))
                        .background(modalSurface(scheme.surfaceContainerHigh))
                        .pureEdge(RoundedCornerShape(28.dp)),
                ) {
                    // ---- Bagian atas: judul + kolom cari, tetap, tidak ikut tergulir ----
                    Text(
                        t("Cari lirik"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 14.dp),
                    )
                    IosTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = t("Cari bagian lirik…"),
                        modifier = Modifier
                            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                            .focusRequester(focus),
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                SmoothIconButton(onClick = { query = "" }) {
                                    Icon(IosIcons.Close, contentDescription = t("Hapus"))
                                }
                            }
                        } else null,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    )
                    IosHairline()
                    // ---- Bagian tengah: mengisi sisa tinggi, hanya daftar ini yang digulir ----
                    Box(Modifier.weight(1f, fill = false).fillMaxWidth()) {
                        when {
                            q.isEmpty() -> CenteredHint(t("Ketik kata atau kalimat dari lirik yang ingin dicari."))
                            matches.isEmpty() -> CenteredHint(t("Tidak ditemukan"))
                            else -> Column(Modifier.fillMaxWidth()) {
                                Text(
                                    if (matches.size == 1) t("1 hasil") else t("%d hasil", matches.size),
                                    color = scheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 10.dp, bottom = 2.dp),
                                )
                                val accent = scheme.primary
                                val searchList = rememberLazyListState()
                                val tapGuard = remember { TapGuard() }
                                CompositionLocalProvider(LocalTapGuard provides tapGuard) {
                                LazyColumn(
                                    state = searchList,
                                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).tapGuard(searchList, tapGuard),
                                ) {
                                    itemsIndexed(matches, key = { _, index -> index }) { pos, index ->
                                        val line = lines[index]
                                        val tr = translations?.getOrNull(index)
                                            ?.takeIf { it.isNotBlank() && !it.equals(line.text, true) }
                                        if (pos > 0) IosHairline(Modifier.padding(horizontal = 22.dp))
                                        Row(
                                            Modifier
                                                .fillMaxWidth()
                                                .softClickable(pressedScale = 0.98f) { onPick(index) }
                                                .padding(horizontal = 22.dp, vertical = 11.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            if (synced && line.timeMs >= 0) {
                                                Text(
                                                    formatTime(line.timeMs),
                                                    color = scheme.onSurfaceVariant,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    modifier = Modifier.width(36.dp).padding(top = 3.dp),
                                                )
                                            }
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    highlighted(line.text, q, accent),
                                                    style = MaterialTheme.typography.bodyLarge,
                                                )
                                                if (tr != null) {
                                                    Text(
                                                        highlighted(tr, q, accent),
                                                        color = scheme.onSurfaceVariant,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        modifier = Modifier.padding(top = 2.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                }
                            }
                        }
                    }
                    // ---- Bagian bawah: tombol Tutup penuh lebar, tetap ----
                    IosHairline()
                    IosButton(
                        IosAction(t("Tutup"), onDismiss, tone = IosTone.Plain),
                        Modifier.fillMaxWidth().height(50.dp),
                    )
                }
            }
        }
    }
}

/** Keterangan di tengah kartu yang pendek (belum mengetik / tidak ditemukan). */
@Composable
private fun CenteredHint(text: String) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 28.dp), contentAlignment = Alignment.Center) {
        Text(
            text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
}

/** Modal cari lirik: di dalam layar pemutar tetap memakai tema aplikasi, tidak ikut warna lagu. */
@Composable
fun LyricsSearchSheet(
    lines: List<LyricLine>,
    translations: List<String>?,
    synced: Boolean,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    app.tunes.ui.theme.AppSchemeScope { LyricsSearchSheetBody(lines, translations, synced, onPick, onDismiss) }
}
