package app.tunes.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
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
import app.tunes.data.SMART_TOP_DAYS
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
    ;

    val title: String
        get() = when (this) {
            Top -> t("Paling sering %d hari terakhir", SMART_TOP_DAYS.toInt())
            Forgotten -> t("Disukai, lama tidak diputar")
            Unplayed -> t("Disukai, belum pernah diputar")
        }

    val description: String
        get() = when (this) {
            Top -> t("Yang paling banyak kamu putar belakangan ini")
            Forgotten -> t("Lagu yang kamu sukai tapi belum diputar lebih dari %d hari", SMART_FORGOTTEN_DAYS.toInt())
            Unplayed -> t("Lagu yang kamu sukai tapi belum pernah diputar di sini")
        }

    val emptyText: String
        get() = when (this) {
            Top -> t("Belum ada lagu yang diputar dalam %d hari terakhir", SMART_TOP_DAYS.toInt())
            Forgotten -> t("Tidak ada lagu disukai yang sudah lama tidak diputar")
            Unplayed -> t("Semua lagu yang kamu sukai sudah pernah diputar")
        }

    /** Nama urutan asli di sheet Urutkan. */
    val sortLabel: String
        get() = when (this) {
            Top -> t("Paling sering")
            Forgotten -> t("Dulu paling sering diputar")
            Unplayed -> t("Terbaru disukai")
        }

    companion object {
        fun fromId(id: String): SmartList = entries.firstOrNull { it.id == id } ?: Top
    }
}

/** Daftar tiga playlist pintar beserta jumlah lagunya. Mengetuk salah satunya memanggil [onOpen]. */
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
    SubPage(title = t("Playlist pintar"), vm = vm, player = player, onBack = onBack, onOpenPlayer = onOpenPlayer) {
        Column(Modifier.fillMaxSize().padding(top = LocalTopInset.current + 8.dp)) {
            SmartList.entries.forEach { list ->
                val count = when (list) {
                    SmartList.Top -> top.size
                    SmartList.Forgotten -> forgotten.size
                    SmartList.Unplayed -> unplayed.size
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
    )
}
