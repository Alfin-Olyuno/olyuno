package app.tunes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tunes.MainViewModel
import app.tunes.i18n.t
import app.tunes.innertube.SongItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** Jumlah lagu maksimal di satu poster. */
internal const val POSTER_MAX_SONGS = 5

/** Halaman penuh alur poster: langkah -1 daftar Poster ([PosterListPage]), 0 Pilih lagu, 1 editor ([PosterEditor]). */
@Composable
internal fun PosterPage(vm: MainViewModel, current: SongItem, state: PosterState, onClose: () -> Unit) {
    // Surface menetapkan warna teks/ikon bawaan (onBackground) supaya terbaca di tema putih, hitam, maupun kustom.
    androidx.compose.material3.Surface(
        Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        when (state.step) {
            -1 -> PosterListPage(state, onBack = onClose)
            0 -> PosterPickPage(vm, current, state.picked, onBack = { state.step = -1 }, onNext = { state.buildCards(); state.step = 1 })
            else -> PosterEditor(state, onBack = { state.step = 0 }, onSaved = { state.step = -1; state.reset() })
        }
    }
}

@Composable
internal fun PosterBar(title: String, onBack: () -> Unit, trailing: String? = null) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SmoothIconButton(onClick = onBack) { Icon(IosIcons.ChevronLeft, contentDescription = t("Kembali")) }
        Text(
            title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        if (trailing != null) {
            Text(
                trailing,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(end = 14.dp),
            )
        }
    }
}

/**
 * Halaman "Pilih lagu": cari, pilih maksimal 5 (nomor urut = urutan di poster), 5 slot bernomor di atas
 * (ketuk untuk melepas), tombol Lanjut. Sudut, jarak, dan tombol disamakan dengan halaman Poster (r141).
 */
@Composable
private fun PosterPickPage(
    vm: MainViewModel,
    current: SongItem,
    picked: MutableList<SongItem>,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val liked by vm.liked.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SongItem>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    // Tanpa kata kunci: lagu yang sedang diputar, Disukai, lalu Riwayat.
    val base = remember(liked, history, current) {
        (listOf(current) + liked + history).distinctBy { it.videoId }.take(80)
    }
    LaunchedEffect(query) {
        val q = query.trim()
        failed = false
        if (q.isEmpty()) {
            results = null
            loading = false
            return@LaunchedEffect
        }
        delay(450)
        loading = true
        try {
            results = vm.searchSongsOnce(q).distinctBy { it.videoId }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            results = emptyList()
            failed = true
        }
        loading = false
    }
    val shown = results ?: base
    val full = picked.size >= POSTER_MAX_SONGS
    val clearButton: (@Composable () -> Unit)? = if (query.isEmpty()) null else {
        { SearchFieldIconButton(IosIcons.Close, t("Hapus")) { query = "" } }
    }
    val limitMsg = t("Maksimal 5 lagu.")

    Column(Modifier.fillMaxSize()) {
        PosterBar(t("Pilih lagu"), onBack)
        OlyunoSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(t("Cari lagu atau artis"), style = searchFieldTextStyle()) },
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
            leading = { SearchFieldIcon(IosIcons.Search) },
            trailing = clearButton,
        )
        PickSectionLabel(t("Terpilih"), "${picked.size}/$POSTER_MAX_SONGS")
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (i in 0 until POSTER_MAX_SONGS) {
                PosterSlot(i + 1, picked.getOrNull(i), Modifier.weight(1f)) { picked.removeAt(i) }
            }
        }
        Spacer(Modifier.size(24.dp))
        PickSectionLabel(if (query.isBlank()) t("Disukai dan riwayat") else t("Hasil pencarian"))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (shown.isEmpty() && !loading) {
                Box(Modifier.fillMaxSize().padding(horizontal = 32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        t(if (failed) "Gagal mencari" else "Tidak ada hasil"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
                    items(shown, key = { it.videoId }) { song ->
                        val pos = picked.indexOfFirst { it.videoId == song.videoId }
                        PosterPickRow(song, pos, dimmed = full && pos < 0) {
                            when {
                                pos >= 0 -> picked.removeAt(pos)
                                full -> TopMessages.show(limitMsg)
                                else -> picked.add(song)
                            }
                        }
                    }
                }
            }
            if (loading) {
                OlyunoSpinner(Modifier.align(Alignment.TopCenter).padding(top = 16.dp), size = 28.dp, color = MaterialTheme.colorScheme.primary)
            }
        }
        val enabled = picked.isNotEmpty()
        val buttonShape = RoundedCornerShape(28.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                // Sama dengan tombol Buat poster: gerak tekan dipasang sebelum clip / background (r132).
                .softClickable(enabled = enabled, pressedScale = 0.95f, shape = buttonShape, onClick = onNext)
                .clip(buttonShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 1f else 0.3f))
                .padding(vertical = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(t("Lanjut"), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Label bagian di atas slot dan daftar; [trailing] opsional di kanan (hitungan terpilih). */
@Composable
private fun PickSectionLabel(title: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Satu dari 5 slot: kotak berisi nomor urut bila kosong; bila terisi menampilkan cover dengan tanda × dan bisa diketuk untuk melepas. */
@Composable
private fun PosterSlot(number: Int, song: SongItem?, modifier: Modifier, onRemove: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    if (song == null) {
        Box(
            modifier.aspectRatio(1f).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "$number",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
        }
    } else {
        Box(modifier.aspectRatio(1f).clip(shape).softClickable(pressedScale = 0.96f, onClick = onRemove)) {
            Artwork(song.thumbnail, Modifier.fillMaxSize(), shape)
            Icon(
                IosIcons.Close,
                contentDescription = t("Hapus"),
                tint = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(18.dp)
                    .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.5f), CircleShape)
                    .padding(3.dp),
            )
        }
    }
}

/** Baris lagu: cover, judul, artis, dan lingkaran yang berisi nomor urut bila terpilih ([pos] = indeks, -1 = belum). [dimmed] = batas 5 sudah penuh. */
@Composable
private fun PosterPickRow(song: SongItem, pos: Int, dimmed: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val on = pos >= 0
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (dimmed) 0.45f else 1f)
            .softClickable(pressedScale = 0.985f, shape = shape, onClick = onClick)
            .clip(shape)
            .background(if (on) MaterialTheme.colorScheme.surfaceContainerHigh else androidx.compose.ui.graphics.Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(song.thumbnail, Modifier.size(48.dp), RoundedCornerShape(12.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                song.artist,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Box(
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .then(if (on) Modifier.background(primary) else Modifier.border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)),
            contentAlignment = Alignment.Center,
        ) {
            if (on) {
                Text(
                    "${pos + 1}",
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
