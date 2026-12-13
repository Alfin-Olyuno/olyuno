// #Koleksi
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

/** Urutkan [this] menurut [sort] */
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

/** Keadaan urutan satu halaman daftar */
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
    /** Daftar [songs] dalam urutan terpilih */
    fun sorted(songs: List<SongItem>): List<SongItem> = songs.sortedFor(sort, counts)

    /** Kunci untuk `remember`: berubah saat urutan berubah */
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

/** @param key nama halaman (urutan diingat per [key]) */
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

/** Tombol bulat Urutkan, sebentuk dengan [SearchCircleButton] */
@Composable
fun SortCircleButton(changed: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .softClickable(pressedScale = 0.97f, shape = CircleShape, onClick = onClick)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = t("Urutkan"))
    }
}

@Composable
private fun SortSheet(
    current: SongSort,
    defaultLabel: String,
    options: List<SongSort>,
    onPick: (SongSort) -> Unit,
    onDismiss: () -> Unit,
) {
    ChoiceActionSheet(
        title = t("Urutkan"),
        options = options.map { ChoiceOption(it, it.label(defaultLabel)) },
        selected = current,
        onPick = onPick,
        onDismiss = onDismiss,
    )
}

/** Saat urutan berganti, daftar tidak boleh ikut "mengejar" lagu yang tadi paling atas ke posisi barunya */
@Composable
fun KeepScrollOnSort(sortState: SortState, listState: LazyListState) {
    val last = remember { arrayOfNulls<Any>(1).also { it[0] = sortState.cacheKey } }
    // SideEffect jalan sebelum tata letak berikutnya
    SideEffect {
        if (last[0] != sortState.cacheKey) {
            last[0] = sortState.cacheKey
            listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
    }
}
