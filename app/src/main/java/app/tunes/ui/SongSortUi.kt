package app.tunes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tunes.MainViewModel
import app.tunes.data.SongSort
import app.tunes.i18n.t
import app.tunes.innertube.SongItem

/**
 * Urutkan [this] menurut [sort]. [SongSort.DEFAULT] mengembalikan urutan aslinya. Semua pengurutan stabil, jadi
 * lagu yang nilainya sama tetap dalam urutan asli (mis. "Paling sering diputar": yang sama sering tetap terbaru dulu).
 * Lagu tanpa durasi (0) selalu di akhir untuk urutan durasi, supaya tidak dikira "terpendek".
 */
fun List<SongItem>.sortedFor(sort: SongSort, playCounts: Map<String, Int>): List<SongItem> = when (sort) {
    SongSort.DEFAULT -> this
    SongSort.TITLE -> sortedWith(
        compareBy(String.CASE_INSENSITIVE_ORDER) { s: SongItem -> s.title }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { s: SongItem -> s.artist },
    )
    SongSort.ARTIST -> sortedWith(
        compareBy(String.CASE_INSENSITIVE_ORDER) { s: SongItem -> s.artist }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { s: SongItem -> s.title },
    )
    SongSort.MOST_PLAYED -> sortedByDescending { playCounts[it.videoId] ?: 0 }
    SongSort.DURATION_ASC -> sortedWith(compareBy<SongItem> { it.durationSec <= 0 }.thenBy { it.durationSec })
    SongSort.DURATION_DESC -> sortedWith(compareBy<SongItem> { it.durationSec <= 0 }.thenByDescending { it.durationSec })
}

private fun SongSort.label(defaultLabel: String): String = when (this) {
    SongSort.DEFAULT -> defaultLabel
    SongSort.TITLE -> t("Judul (A–Z)")
    SongSort.ARTIST -> t("Artis (A–Z)")
    SongSort.MOST_PLAYED -> t("Paling sering diputar")
    SongSort.DURATION_ASC -> t("Durasi terpendek")
    SongSort.DURATION_DESC -> t("Durasi terpanjang")
}

/**
 * Keadaan urutan satu halaman daftar: urutan terpilih, penerapannya ke daftar, dan sheet pemilihnya.
 * Dibuat lewat [rememberSortState]; panggil [Sheet] sekali di halaman, dan beri objek ini ke [SearchableTopBar].
 */
@Stable
class SortState internal constructor(
    val sort: SongSort,
    private val counts: Map<String, Int>,
    private val defaultLabel: String,
    private val options: List<SongSort>,
    private val showSheet: Boolean,
    val open: () -> Unit,
    private val close: () -> Unit,
    private val pick: (SongSort) -> Unit,
) {
    /** Daftar [songs] dalam urutan terpilih. */
    fun sorted(songs: List<SongItem>): List<SongItem> = songs.sortedFor(sort, counts)

    /** Kunci untuk `remember`: berubah saat urutan berubah, dan (hanya untuk "Paling sering") saat jumlah putar berubah. */
    val cacheKey: Any get() = if (sort == SongSort.MOST_PLAYED) counts else sort

    @Composable
    fun Sheet() {
        if (showSheet) {
            SortSheet(
                current = sort,
                defaultLabel = defaultLabel,
                options = options,
                onPick = { pick(it); close() },
                onDismiss = close,
            )
        }
    }
}

/**
 * @param key nama halaman (urutan diingat per [key])
 * @param defaultLabel nama urutan asli halaman ini, mis. "Terakhir disukai"
 * @param options urutan yang ditawarkan; harus memuat [SongSort.DEFAULT]
 */
@Composable
fun rememberSortState(
    vm: MainViewModel,
    key: String,
    defaultLabel: String,
    options: List<SongSort> = SongSort.entries,
): SortState {
    val saved by vm.songSort(key).collectAsStateWithLifecycle()
    val counts by vm.playCounts.collectAsStateWithLifecycle()
    var show by remember { mutableStateOf(false) }
    return SortState(
        sort = if (saved in options) saved else SongSort.DEFAULT,
        counts = counts,
        defaultLabel = defaultLabel,
        options = options,
        showSheet = show,
        open = { show = true },
        close = { show = false },
        pick = { vm.setSongSort(key, it) },
    )
}

/** Tombol bulat Urutkan, sebentuk dengan [SearchCircleButton]. [changed] dipertahankan demi pemanggil lama; tidak ada penanda titik lagi. */
@Composable
fun SortCircleButton(changed: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = t("Urutkan"))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SortSheet(
    current: SongSort,
    defaultLabel: String,
    options: List<SongSort>,
    onPick: (SongSort) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        scrimColor = ModalScrim,
        shape = ModalSheetShape,
        dragHandle = { ModalDragHandle() },
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetContainerColor(),
        contentColor = sheetContentColor(),
    ) {
        SheetThemed {
            Column(
                Modifier
                    .fillMaxWidth()
                    // Landscape: layar pendek, isi sheet harus bisa digulir.
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding(),
            ) {
                Text(
                    t("Urutkan"),
                    color = sheetInk,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )
                Spacer(Modifier.height(4.dp))
                options.forEach { option ->
                    SortOption(option.label(defaultLabel), selected = option == current) { onPick(option) }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SortOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 1.dp)
            .modalOption(selected, onClick)
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = sheetInk,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = MaterialTheme.colorScheme.primary,
                unselectedColor = sheetInk.copy(alpha = 0.72f),
            ),
        )
    }
}

/**
 * Saat urutan berganti, daftar tidak boleh ikut "mengejar" lagu yang tadi paling atas ke posisi barunya
 * (perilaku bawaan LazyColumn untuk item ber-key, terasa seperti auto scroll). Posisi gulir (indeks + offset)
 * dikunci seperti sebelum urutan berganti; animasi pindah antar baris tetap berjalan.
 * Dipanggil sekali per halaman, dengan [listState] yang sama dengan yang dipakai LazyColumn-nya.
 */
@Composable
fun KeepScrollOnSort(sortState: SortState, listState: LazyListState) {
    val last = remember { arrayOfNulls<Any>(1).also { it[0] = sortState.cacheKey } }
    // SideEffect jalan sebelum tata letak berikutnya, jadi nilai listState masih posisi sebelum daftar berganti urutan.
    SideEffect {
        if (last[0] != sortState.cacheKey) {
            last[0] = sortState.cacheKey
            listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
    }
}
