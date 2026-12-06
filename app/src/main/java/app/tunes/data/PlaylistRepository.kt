package app.tunes.data

import androidx.room.withTransaction
import app.tunes.innertube.SongItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Playlist buatan pengguna beserta lagu-lagunya (urut). */
data class LocalPlaylist(val id: Long, val name: String, val createdAt: Long, val songs: List<SongItem>)

/** Satu playlist di file cadangan. [updatedAt] 0 = cadangan lama (dianggap sama dengan [createdAt]). */
data class BackupPlaylist(val name: String, val createdAt: Long, val songs: List<SongItem>, val updatedAt: Long = 0)

/** Catatan playlist yang sudah dihapus di file cadangan: [nameKey] = nama huruf kecil, [deletedAt] = kapan dihapus (ms). */
data class BackupDeletedPlaylist(val nameKey: String, val deletedAt: Long)

private fun nameKeyOf(name: String) = name.trim().lowercase()

/** Batas catatan playlist terhapus yang disimpan (yang terlama dibuang). */
private const val MAX_DELETED = 1_000

/**
 * Playlist lokal di database Room (tabel playlists + playlist_songs). Semua perubahan lebih dari satu langkah
 * berjalan dalam satu transaksi supaya tidak setengah jadi.
 */
class PlaylistRepository(private val db: OlyunoDatabase) {
    private val dao = db.playlistDao()

    /** Semua playlist (terbaru dulu), tiap playlist dengan lagunya urut menurut posisi. */
    val playlists: Flow<List<LocalPlaylist>> = combine(dao.playlists(), dao.entries()) { ps, es ->
        val byPlaylist = es.groupBy { it.playlistId }
        ps.map { p ->
            LocalPlaylist(
                id = p.id,
                name = p.name,
                createdAt = p.createdAt,
                songs = byPlaylist[p.id].orEmpty().map { SongItem(it.videoId, it.title, it.artist, it.durationSec, it.thumbnail) },
            )
        }
    }

    /** Buat playlist baru (opsional langsung berisi [songs]); mengembalikan id-nya. */
    suspend fun create(
        name: String,
        songs: List<SongItem> = emptyList(),
        createdAt: Long = System.currentTimeMillis(),
        updatedAt: Long = System.currentTimeMillis(),
    ): Long =
        db.withTransaction {
            val id = dao.insertPlaylist(PlaylistEntity(name = name.trim(), createdAt = createdAt, updatedAt = updatedAt))
            append(id, songs, touch = false)
            id
        }

    /** Tambah lagu ke akhir playlist; yang sudah ada dilewati. Mengembalikan jumlah lagu yang benar-benar masuk. */
    suspend fun addSongs(id: Long, songs: List<SongItem>): Int = db.withTransaction { append(id, songs) }

    /** [touch] = true: waktu ubah playlist ikut diperbarui kalau ada lagu yang benar-benar masuk. */
    private suspend fun append(id: Long, songs: List<SongItem>, touch: Boolean = true): Int {
        if (songs.isEmpty()) return 0
        var pos = dao.maxPosition(id) + 1
        val now = System.currentTimeMillis()
        val rows = songs.distinctBy { it.videoId }.map {
            PlaylistSongEntity(id, it.videoId, it.title, it.artist, it.durationSec, it.thumbnail, pos++, now)
        }
        val added = dao.insertSongs(rows).count { it != -1L }
        if (touch && added > 0) dao.touch(id, now)
        return added
    }

    suspend fun rename(id: Long, name: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        db.withTransaction {
            val old = dao.allPlaylists().firstOrNull { it.id == id } ?: return@withTransaction
            val now = System.currentTimeMillis()
            dao.rename(id, n, now)
            // Nama lama dicatat terhapus, supaya perangkat lain tidak menghidupkannya lagi dengan nama lama.
            if (nameKeyOf(old.name) != nameKeyOf(n)) markDeleted(old.name, now)
        }
    }

    /** Hapus playlist dan catat "sudah dihapus" supaya tidak hidup lagi dari perangkat lain saat sinkron. */
    suspend fun delete(id: Long) = db.withTransaction {
        val old = dao.allPlaylists().firstOrNull { it.id == id }
        dao.deleteSongs(id)
        dao.deletePlaylist(id)
        if (old != null) markDeleted(old.name, System.currentTimeMillis())
    }

    private suspend fun markDeleted(name: String, at: Long) {
        val key = nameKeyOf(name)
        if (key.isEmpty()) return
        val prev = dao.allDeleted().firstOrNull { it.nameKey == key }?.deletedAt ?: 0L
        dao.upsertDeleted(DeletedPlaylistEntity(key, maxOf(prev, at)))
        dao.pruneDeleted(MAX_DELETED)
    }

    suspend fun removeSong(id: Long, videoId: String) = db.withTransaction {
        dao.deleteSong(id, videoId)
        dao.touch(id, System.currentTimeMillis())
    }

    /** Geser satu lagu ke atas ([delta] = -1) atau ke bawah (+1) dengan menukar posisinya dengan tetangganya. */
    suspend fun moveSong(id: Long, videoId: String, delta: Int) = db.withTransaction {
        val list = dao.songsOf(id)
        val i = list.indexOfFirst { it.videoId == videoId }
        val j = i + delta
        if (i < 0 || j !in list.indices) return@withTransaction
        dao.setPosition(id, list[i].videoId, list[j].position)
        dao.setPosition(id, list[j].videoId, list[i].position)
        dao.touch(id, System.currentTimeMillis())
    }

    /** Kosongkan semua playlist beserta catatan terhapusnya. Dipakai saat pindah ke akun Olyuno lain. */
    suspend fun clearAll() = db.withTransaction {
        dao.clearAllEntries()
        dao.clearAllPlaylists()
        dao.clearAllDeleted()
    }

    // ------------------------------------------------ cadangan

    suspend fun exportAll(): List<BackupPlaylist> {
        val byPlaylist = dao.allEntries().groupBy { it.playlistId }
        return dao.allPlaylists().map { p ->
            BackupPlaylist(
                p.name,
                p.createdAt,
                byPlaylist[p.id].orEmpty().map { SongItem(it.videoId, it.title, it.artist, it.durationSec, it.thumbnail) },
                p.updatedAt,
            )
        }
    }

    /** Catatan playlist yang sudah dihapus, untuk ikut disimpan di cadangan. */
    suspend fun exportDeleted(): List<BackupDeletedPlaylist> = dao.allDeleted().map { BackupDeletedPlaylist(it.nameKey, it.deletedAt) }

    /**
     * Gabungkan playlist dari cadangan. Yang paling baru menang: playlist yang dihapus lebih baru daripada
     * perubahan terakhirnya ikut terhapus (di sini maupun di cadangan), dan dihidupkan lagi hanya kalau diubah
     * setelah penghapusan. Nama yang sama (tanpa peduli huruf besar) ditambah lagunya, selain itu dibuat baru.
     * Cadangan lama tanpa waktu ubah memakai waktu dibuat; tanpa catatan terhapus, tidak ada yang dihapus.
     */
    suspend fun mergeImported(items: List<BackupPlaylist>, deleted: List<BackupDeletedPlaylist> = emptyList()) = db.withTransaction {
        // 1. Catatan terhapus: ambil yang terbaru per nama.
        for (d in deleted) {
            val key = nameKeyOf(d.nameKey)
            if (key.isEmpty() || d.deletedAt <= 0) continue
            val prev = dao.allDeleted().firstOrNull { it.nameKey == key }?.deletedAt ?: 0L
            if (d.deletedAt > prev) dao.upsertDeleted(DeletedPlaylistEntity(key, d.deletedAt))
        }
        dao.pruneDeleted(MAX_DELETED)
        val tomb = dao.allDeleted().associate { it.nameKey to it.deletedAt }
        // 2. Playlist lokal yang kalah dari catatan terhapus ikut dihapus (tanpa membuat catatan baru).
        for (p in dao.allPlaylists()) {
            val at = tomb[nameKeyOf(p.name)] ?: continue
            if (at >= maxOf(p.updatedAt, p.createdAt)) {
                dao.deleteSongs(p.id)
                dao.deletePlaylist(p.id)
            }
        }
        // 3. Playlist dari cadangan: lewati yang sudah dihapus lebih baru, selain itu gabungkan.
        for (b in items) {
            if (b.name.isBlank()) continue
            val key = nameKeyOf(b.name)
            val bTime = maxOf(b.updatedAt, b.createdAt)
            val at = tomb[key]
            if (at != null && at >= bTime) continue
            val existing = dao.allPlaylists().firstOrNull { nameKeyOf(it.name) == key }
            if (existing != null) {
                append(existing.id, b.songs, touch = false)
                if (b.updatedAt > existing.updatedAt) dao.touch(existing.id, b.updatedAt)
            } else {
                create(b.name, b.songs, b.createdAt, bTime)
            }
        }
    }
}
