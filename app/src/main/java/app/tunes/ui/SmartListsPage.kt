package app.tunes.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tunes.MainViewModel
import app.tunes.data.SMART_FORGOTTEN_DAYS
import app.tunes.data.SMART_NEW_LIKED_DAYS
import app.tunes.data.SMART_TOP_DAYS
import app.tunes.data.SongSort
import app.tunes.i18n.t
import app.tunes.innertube.SongItem
import app.tunes.player.PlayerState

/**
 * Playlist pintar: daftar lagu yang disusun otomatis dari riwayat putar dan Disukai, tanpa jaringan.
 * [id] disimpan di state halaman (rememberSaveable), jadi jangan ubah nilainya.
 */
enum class SmartList(val id: String, val icon: ImageVector) {
    /** Paling sering diputar dalam [SMART_TOP_DAYS] hari terakhir, dari log putaran (bukan hitungan seumur hidup). */
    Top("top", Icons.Rounded.BarChart),

    /** Disukai tapi sudah lebih dari [SMART_FORGOTTEN_DAYS] hari tidak diputar. */
    Forgotten("forgotten", Icons.Rounded.Schedule),

    /** Disukai tapi belum pernah diputar di Olyuno (mis. suka dari akun YouTube Music). */
    Unplayed("unplayed", Icons.Rounded.FavoriteBorder),

    /** Disukai dalam [SMART_NEW_LIKED_DAYS] hari terakhir. */
    RecentLiked("recent_liked", Icons.Rounded.Favorite),

    /** Paling sering diputar di pagi hari (05.00-11.59), dari log putaran 90 hari terakhir. */
    Morning("morning", Icons.Rounded.WbSunny),

    /** Paling sering diputar di malam hari (18.00-04.59), dari log putaran 90 hari terakhir. */
    Night("night", Icons.Rounded.NightsStay),

    /** Sudah diunduh tapi belum pernah diputar. */
    DownloadedUnplayed("downloaded_unplayed", Icons.Rounded.DownloadDone),
    ;

    val title: String
        get() = when (this) {
            Top -> t("Paling sering %d hari terakhir", SMART_TOP_DAYS.toInt())
            Forgotten -> t("Disukai, lama tidak diputar")
            Unplayed -> t("Disukai, belum pernah diputar")
            RecentLiked -> t("Disukai %d hari terakhir", SMART_NEW_LIKED_DAYS.toInt())
            Morning -> t("Favorit pagi")
            Night -> t("Favorit malam")
            DownloadedUnplayed -> t("Diunduh, belum pernah diputar")
        }

    val description: String
        get() = when (this) {
            Top -> t("Yang paling banyak kamu putar belakangan ini")
            Forgotten -> t("Lagu yang kamu sukai tapi belum diputar lebih dari %d hari", SMART_FORGOTTEN_DAYS.toInt())
            Unplayed -> t("Lagu yang kamu sukai tapi belum pernah diputar di sini")
            RecentLiked -> t("Lagu yang baru kamu sukai belakangan ini")
            Morning -> t("Yang paling sering kamu putar di pagi hari (05.00–11.59)")
            Night -> t("Yang paling sering kamu putar di malam hari (18.00–04.59)")
            DownloadedUnplayed -> t("Lagu yang sudah kamu unduh tapi belum pernah diputar")
        }

    val emptyText: String
        get() = when (this) {
            Top -> t("Belum ada lagu yang diputar dalam %d hari terakhir", SMART_TOP_DAYS.toInt())
            Forgotten -> t("Tidak ada lagu disukai yang sudah lama tidak diputar")
            Unplayed -> t("Semua lagu yang kamu sukai sudah pernah diputar")
            RecentLiked -> t("Belum ada lagu yang kamu sukai dalam %d hari terakhir", SMART_NEW_LIKED_DAYS.toInt())
            Morning -> t("Belum cukup riwayat putar di pagi hari")
            Night -> t("Belum cukup riwayat putar di malam hari")
            DownloadedUnplayed -> t("Semua lagu yang kamu unduh sudah pernah diputar")
        }

    /** Nama urutan asli di sheet Urutkan. */
    val sortLabel: String
        get() = when (this) {
            Top -> t("Paling sering")
            Forgotten -> t("Dulu paling sering diputar")
            Unplayed -> t("Terbaru disukai")
            RecentLiked -> t("Terbaru disukai")
            Morning, Night -> t("Paling sering")
            DownloadedUnplayed -> t("Terbaru diunduh")
        }

    /**
     * Urutan yang ditawarkan di sheet Urutkan. "Paling sering diputar" (hitungan seumur hidup) disembunyikan di daftar
     * yang urutan aslinya sudah menurut putaran, atau yang semua lagunya belum pernah diputar; hanya "Disukai 30 hari
     * terakhir" yang tetap menawarkannya.
     */
    val sortOptions: List<SongSort>
        get() = when (this) {
            RecentLiked -> SongSort.entries
            else -> SongSort.entries.filter { it != SongSort.MOST_PLAYED }
        }

    companion object {
        fun fromId(id: String): SmartList = entries.firstOrNull { it.id == id } ?: Top
    }
}

/** Daftar playlist pintar beserta jumlah lagunya. Mengetuk salah satunya memanggil [onOpen]. */
@Composable
fun SmartListsPage(
    vm: MainViewModel,
    player: PlayerState,
    onBack: () -> Unit,
    onOpen: (SmartList) -> Unit,
    onOpenPlayer: () -> Unit,
) {
    val top by vm.smartTop.collectAsStateWithLifecycle()
    val forgotten by vm.smartForgotten.collectAsStateWithLifecycle()
    val unplayed by vm.smartUnplayed.collectAsStateWithLifecycle()
    val recentLiked by vm.smartRecentLiked.collectAsStateWithLifecycle()
    val morning by vm.smartMorning.collectAsStateWithLifecycle()
    val night by vm.smartNight.collectAsStateWithLifecycle()
    val dlUnplayed by vm.smartDownloadedUnplayed.collectAsStateWithLifecycle()
    SubPage(title = t("Playlist pintar"), vm = vm, player = player, onBack = onBack, onOpenPlayer = onOpenPlayer) {
        Column(Modifier.fillMaxSize().padding(top = LocalTopInset.current + 8.dp)) {
            SmartList.entries.forEach { list ->
                val count = when (list) {
                    SmartList.Top -> top.size
                    SmartList.Forgotten -> forgotten.size
                    SmartList.Unplayed -> unplayed.size
                    SmartList.RecentLiked -> recentLiked.size
                    SmartList.Morning -> morning.size
                    SmartList.Night -> night.size
                    SmartList.DownloadedUnplayed -> dlUnplayed.size
                }
                MenuItem(
                    icon = list.icon,
                    label = list.title,
                    onClick = { onOpen(list) },
                    description = if (count > 0) t("%d lagu", count) + " · " + list.description else list.description,
                )
            }
        }
    }
}

/** Isi satu playlist pintar: daftar lagu yang sama dengan halaman daftar lain (urutkan, cari, putar). */
@Composable
fun SmartListDetailPage(
    list: SmartList,
    vm: MainViewModel,
    player: PlayerState,
    currentId: String?,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
) {
    val songs: List<SongItem> by when (list) {
        SmartList.Top -> vm.smartTop
        SmartList.Forgotten -> vm.smartForgotten
        SmartList.Unplayed -> vm.smartUnplayed
        SmartList.RecentLiked -> vm.smartRecentLiked
        SmartList.Morning -> vm.smartMorning
        SmartList.Night -> vm.smartNight
        SmartList.DownloadedUnplayed -> vm.smartDownloadedUnplayed
    }.collectAsStateWithLifecycle()
    SongListPage(
        title = list.title,
        songs = songs,
        emptyText = list.emptyText,
        vm = vm,
        player = player,
        currentId = currentId,
        onBack = onBack,
        onOpenPlayer = onOpenPlayer,
        sortKey = "smart_" + list.id,
        defaultSortLabel = list.sortLabel,
        sortOptions = list.sortOptions,
    )
}
