package app.tunes.ui

import android.widget.Toast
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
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
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t("Kembali")) }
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

/** Halaman "Pilih lagu": cari, pilih maksimal 5 (nomor urut), 5 slot di atas (ketuk untuk melepas), tombol Lanjut. */
@Composable
private fun PosterPickPage(
    vm: MainViewModel,
    current: SongItem,
    picked: MutableList<SongItem>,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val context = LocalContext.current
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
    val clearButton: (@Composable () -> Unit)? = if (query.isEmpty()) null else {
        { SearchFieldIconButton(Icons.Rounded.Close, t("Hapus")) { query = "" } }
    }
    val limitMsg = t("Maksimal 5 lagu")

    Column(Modifier.fillMaxSize()) {
        PosterBar(t("Pilih lagu"), onBack, trailing = "${picked.size}/$POSTER_MAX_SONGS")
        OlyunoSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(t("Cari lagu atau artis"), style = searchFieldTextStyle()) },
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
            leading = { SearchFieldIcon(Icons.Rounded.Search) },
            trailing = clearButton,
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (i in 0 until POSTER_MAX_SONGS) {
                PosterSlot(picked.getOrNull(i), Modifier.weight(1f)) { picked.removeAt(i) }
            }
        }
        Spacer(Modifier.size(8.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (shown.isEmpty() && !loading) {
                Text(
                    t(if (failed) "Gagal mencari" else "Tidak ada hasil"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                LazyColumn(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                    items(shown, key = { it.videoId }) { song ->
                        val pos = picked.indexOfFirst { it.videoId == song.videoId }
                        PosterPickRow(song, pos) {
                            when {
                                pos >= 0 -> picked.removeAt(pos)
                                picked.size >= POSTER_MAX_SONGS ->
                                    Toast.makeText(context, limitMsg, Toast.LENGTH_SHORT).show()
                                else -> picked.add(song)
                            }
                        }
                    }
                }
            }
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 16.dp).size(28.dp),
                    strokeWidth = 3.dp,
                )
            }
        }
        val enabled = picked.isNotEmpty()
        Box(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 1f else 0.3f))
                .softClickable(enabled = enabled, pressedScale = 0.98f, onClick = onNext)
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(t("Lanjut"), color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
        }
    }
}

/** Satu dari 5 slot: kotak putus-putus bila kosong; bila terisi menampilkan cover dengan tanda × dan bisa diketuk untuk melepas. */
@Composable
private fun PosterSlot(song: SongItem?, modifier: Modifier, onRemove: () -> Unit) {
    val line = MaterialTheme.colorScheme.outlineVariant
    val shape = RoundedCornerShape(12.dp)
    if (song == null) {
        Box(
            modifier
                .aspectRatio(1f)
                .drawBehind {
                    drawRoundRect(
                        color = line,
                        cornerRadius = CornerRadius(12.dp.toPx()),
                        style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))),
                    )
                },
        )
    } else {
        Box(modifier.aspectRatio(1f).clip(shape).softClickable(pressedScale = 0.96f, onClick = onRemove)) {
            Artwork(song.thumbnail, Modifier.fillMaxSize(), shape)
            Icon(
                Icons.Rounded.Close,
                contentDescription = t("Hapus"),
                tint = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(3.dp).size(16.dp)
                    .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f), CircleShape)
                    .padding(2.dp),
            )
        }
    }
}

/** Baris lagu: cover, judul, artis, dan lingkaran centang yang berisi nomor urut bila terpilih ([pos] = indeks, -1 = belum). */
@Composable
private fun PosterPickRow(song: SongItem, pos: Int, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val on = pos >= 0
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (on) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f) else androidx.compose.ui.graphics.Color.Transparent)
            .softClickable(pressedScale = 0.985f, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(song.thumbnail, Modifier.size(48.dp), RoundedCornerShape(10.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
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
                .then(if (on) Modifier.background(primary) else Modifier.border(2.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)),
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
