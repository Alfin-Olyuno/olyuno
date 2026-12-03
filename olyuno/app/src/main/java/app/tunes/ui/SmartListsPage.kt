package app.tunes.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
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

/** Ikon Favorit malam: bulan sabit kecil di kiri atas, awan di kanan bawah (gaya Material, 24 x 24). */
private val NightCloudIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "NightCloud",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        addGroup(scaleX = 0.55f, scaleY = 0.55f, translationX = 0f, translationY = -1.2f)
        addPath(
            pathData = addPathNodes(
                "M12 3a9 9 0 1 0 9 9c0-.46-.04-.92-.1-1.36a5.389 5.389 0 0 1-4.4 2.26 5.403 5.403 0 0 1-3.14-9.8c-.44-.06-.9-.1-1.36-.1z",
            ),
            fill = SolidColor(Color.Black),
        )
        clearGroup()
        addGroup(scaleX = 0.85f, scaleY = 0.85f, translationX = 3.2f, translationY = 3.8f)
        addPath(
            pathData = addPathNodes("M7.5 20.5a4 4 0 0 1-.4-7.98 5.6 5.6 0 0 1 10.7-1A4.5 4.5 0 0 1 17.5 20.5z"),
            fill = SolidColor(Color.Black),
        )
        clearGroup()
    }.build()
}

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
    Night("night", NightCloudIcon),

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

/** Daftar playlist pintar (judul saja, tanpa deskripsi). Mengetuk salah satunya memanggil [onOpen]. */
@Composable
fun SmartListsPage(
    vm: MainViewModel,
    player: PlayerState,
    onBack: () -> Unit,
    onOpen: (SmartList) -> Unit,
    onOpenPlayer: () -> Unit,
) {
    SubPage(title = t("Playlist pintar"), vm = vm, player = player, onBack = onBack, onOpenPlayer = onOpenPlayer) {
        Column(Modifier.fillMaxSize().padding(top = LocalTopInset.current + 8.dp)) {
            SmartList.entries.forEach { list ->
                MenuItem(
                    icon = list.icon,
                    label = list.title,
                    onClick = { onOpen(list) },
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
