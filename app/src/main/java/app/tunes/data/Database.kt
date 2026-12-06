package app.tunes.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import app.tunes.innertube.CollectionRef
import app.tunes.innertube.SongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val artist: String,
    val durationSec: Int,
    val thumbnail: String?,
    val liked: Boolean = false,
    val likedAt: Long = 0,
    val lastPlayedAt: Long = 0,
    val playCount: Int = 0,
    /** Kapan status suka terakhir berubah (suka ATAU batal suka); dipakai saat menggabung antar perangkat. 0 = data lama. */
    val likedChangedAt: Long = 0,
)

/**
 * Satu kali putar (log untuk halaman Statistik). Kolom ctx* terisi bila lagu diputar dari halaman album / playlist
 * (lihat [PlayContext]); kosong untuk pemutaran dari tempat lain.
 */
@Entity(tableName = "plays", indices = [Index("playedAt")])
data class PlayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val videoId: String,
    val playedAt: Long,
    val ctxKind: String? = null,
    val ctxTitle: String? = null,
    val ctxBrowseId: String? = null,
    val ctxParams: String? = null,
    val ctxThumb: String? = null,
)

/** Satu putaran digabung dengan info lagunya (hasil query untuk statistik). */
/** Satu lagu dan jumlah putarnya. */
data class PlayCountRow(val videoId: String, val playCount: Int)

data class PlayRow(
    val videoId: String,
    val playedAt: Long,
    val ctxKind: String?,
    val ctxTitle: String?,
    val ctxBrowseId: String?,
    val ctxParams: String?,
    val ctxThumb: String?,
    val title: String,
    val artist: String,
    val durationSec: Int,
    val thumbnail: String?,
)

/**
 * Koleksi (album / playlist) tempat antrean yang sedang berjalan dimulai. Diisi saat pengguna memutar dari
 * halaman koleksi, dikosongkan saat memutar dari tempat lain; dibaca layanan pemutar saat mencatat putaran.
 */
object PlayContext {
    @Volatile var current: CollectionRef? = null
}

/** Versi 1 -> 2: tabel log putaran. Riwayat lama dibawa sebagai satu putaran per lagu (waktu terakhir diputar). */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `plays` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`videoId` TEXT NOT NULL, `playedAt` INTEGER NOT NULL, `ctxKind` TEXT, `ctxTitle` TEXT, " +
                "`ctxBrowseId` TEXT, `ctxParams` TEXT, `ctxThumb` TEXT)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_plays_playedAt` ON `plays` (`playedAt`)")
        db.execSQL("INSERT INTO plays (videoId, playedAt) SELECT videoId, lastPlayedAt FROM songs WHERE lastPlayedAt > 0")
    }
}

/** Playlist buatan pengguna (lokal, tidak terhubung ke akun YouTube Music). */
@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
    /** Kapan playlist terakhir diubah (dibuat, ganti nama, tambah/hapus/geser lagu). */
    val updatedAt: Long = 0,
)

/** Catatan \"sudah dihapus\": playlist bernama [nameKey] (huruf kecil) dihapus pada [deletedAt]. Ikut tersimpan di cadangan. */
@Entity(tableName = "deleted_playlists")
data class DeletedPlaylistEntity(
    @PrimaryKey val nameKey: String,
    val deletedAt: Long,
)

/**
 * Isi playlist: satu baris per lagu, urut menurut [position]. Info lagu disimpan di sini (bukan di tabel songs)
 * supaya playlist tetap tampil lengkap walau offline dan tidak ikut mencemari riwayat.
 */
@Entity(tableName = "playlist_songs", primaryKeys = ["playlistId", "videoId"], indices = [Index("playlistId")])
data class PlaylistSongEntity(
    val playlistId: Long,
    val videoId: String,
    val title: String,
    val artist: String,
    val durationSec: Int,
    val thumbnail: String?,
    val position: Int,
    val addedAt: Long,
)

/** Versi 2 -> 3: tabel playlist lokal. Data yang ada tidak disentuh. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `playlist_songs` (`playlistId` INTEGER NOT NULL, `videoId` TEXT NOT NULL, " +
                "`title` TEXT NOT NULL, `artist` TEXT NOT NULL, `durationSec` INTEGER NOT NULL, `thumbnail` TEXT, " +
                "`position` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`playlistId`, `videoId`))",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_songs_playlistId` ON `playlist_songs` (`playlistId`)")
    }
}

/**
 * Versi 3 -> 4: waktu ubah suka di lagu, waktu ubah di playlist, dan tabel catatan playlist terhapus.
 * Data lama dibawa: waktu ubah suka = waktu suka (yang sedang disukai), waktu ubah playlist = waktu dibuat.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `songs` ADD COLUMN `likedChangedAt` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE `songs` SET `likedChangedAt` = `likedAt` WHERE `liked` = 1")
        db.execSQL("ALTER TABLE `playlists` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE `playlists` SET `updatedAt` = `createdAt`")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `deleted_playlists` (`nameKey` TEXT NOT NULL, `deletedAt` INTEGER NOT NULL, PRIMARY KEY(`nameKey`))",
        )
    }
}

/** Lagu baru masuk "Paling sering diputar" setelah diputar sebanyak ini. */
const val MOST_PLAYED_MIN_COUNT = 3

/** "Dengarkan lagi": minimal putaran, dan berapa hari lagu harus tidak diputar supaya masuk. */
const val REPLAY_MIN_COUNT = 2
const val REPLAY_GAP_DAYS = 14L

/** Playlist pintar: jendela waktu "paling sering" dan batas "lama tidak diputar" (hari), serta batas panjang daftar. */
const val SMART_TOP_DAYS = 30L
const val SMART_FORGOTTEN_DAYS = 30L
const val SMART_LIMIT = 200
const val SMART_TOP_LIMIT = 50

/** Playlist pintar tambahan: jendela "disukai baru-baru ini" (hari), serta jendela, batas minimal putaran, dan panjang daftar "favorit pagi / malam". */
const val SMART_NEW_LIKED_DAYS = 30L
const val SMART_DAYPART_DAYS = 90L
const val SMART_DAYPART_MIN_PLAYS = 2
const val SMART_DAYPART_LIMIT = 50
private const val DAY_MS = 24L * 60L * 60L * 1000L

@Dao
interface SongDao {
    @Query("SELECT * FROM songs WHERE liked = 1 ORDER BY likedAt DESC")
    fun liked(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT 200")
    fun history(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE playCount >= $MOST_PLAYED_MIN_COUNT ORDER BY playCount DESC, lastPlayedAt DESC LIMIT 60")
    fun mostPlayed(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE playCount >= $REPLAY_MIN_COUNT AND lastPlayedAt > 0 ORDER BY playCount DESC LIMIT 200")
    fun replayPool(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs")
    suspend fun all(): List<SongEntity>

    /** Jumlah putar tiap lagu yang pernah diputar (untuk urutan "Paling sering diputar"). */
    @Query("SELECT videoId, playCount FROM songs WHERE playCount > 0")
    fun playCounts(): Flow<List<PlayCountRow>>

    /** Disukai tapi terakhir diputar sebelum [before]; yang dulu paling sering diputar lebih dulu. */
    @Query(
        "SELECT * FROM songs WHERE liked = 1 AND lastPlayedAt > 0 AND lastPlayedAt < :before " +
            "ORDER BY playCount DESC, lastPlayedAt ASC LIMIT $SMART_LIMIT",
    )
    fun forgottenLiked(before: Long): Flow<List<SongEntity>>

    /** Disukai tapi belum pernah diputar di Olyuno (mis. suka dari akun YouTube Music), yang terbaru disukai dulu. */
    @Query("SELECT * FROM songs WHERE liked = 1 AND lastPlayedAt = 0 ORDER BY likedAt DESC LIMIT $SMART_LIMIT")
    fun unplayedLiked(): Flow<List<SongEntity>>

    /** Disukai sejak [since], yang terbaru disukai dulu. */
    @Query("SELECT * FROM songs WHERE liked = 1 AND likedAt >= :since ORDER BY likedAt DESC LIMIT $SMART_LIMIT")
    fun likedSince(since: Long): Flow<List<SongEntity>>

    /** Lagu yang paling sering diputar sejak [since], dihitung dari log putaran (bukan hitungan seumur hidup). */
    @Query(
        "SELECT s.* FROM songs s INNER JOIN (" +
            "SELECT videoId, COUNT(*) AS c, MAX(playedAt) AS m FROM plays WHERE playedAt >= :since " +
            "GROUP BY videoId ORDER BY c DESC, m DESC LIMIT $SMART_TOP_LIMIT" +
            ") p ON s.videoId = p.videoId ORDER BY p.c DESC, p.m DESC",
    )
    fun topSince(since: Long): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE liked = 1")
    suspend fun likedNow(): List<SongEntity>

    @Query("SELECT liked FROM songs WHERE videoId = :id")
    fun isLiked(id: String): Flow<Boolean?>

    @Query("SELECT * FROM songs WHERE videoId = :id")
    suspend fun get(id: String): SongEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(song: SongEntity)

    @Query("UPDATE songs SET lastPlayedAt = 0, playCount = 0 WHERE lastPlayedAt > 0")
    suspend fun clearHistory()

    @Query("UPDATE songs SET lastPlayedAt = 0, playCount = 0 WHERE videoId = :id")
    suspend fun removeFromHistory(id: String)

    /** [at] = waktu suka (0 kalau batal suka); [changedAt] = kapan perubahan ini terjadi. */
    @Query("UPDATE songs SET liked = :liked, likedAt = :at, likedChangedAt = :changedAt WHERE videoId = :id")
    suspend fun setLiked(id: String, liked: Boolean, at: Long, changedAt: Long)

    @Insert
    suspend fun insertPlay(play: PlayEntity)

    @Query(
        "SELECT p.videoId AS videoId, p.playedAt AS playedAt, p.ctxKind AS ctxKind, p.ctxTitle AS ctxTitle, " +
            "p.ctxBrowseId AS ctxBrowseId, p.ctxParams AS ctxParams, p.ctxThumb AS ctxThumb, " +
            "s.title AS title, s.artist AS artist, s.durationSec AS durationSec, s.thumbnail AS thumbnail " +
            "FROM plays p INNER JOIN songs s ON s.videoId = p.videoId " +
            "WHERE p.playedAt >= :since ORDER BY p.playedAt DESC",
    )
    fun plays(since: Long): Flow<List<PlayRow>>

    @Query("SELECT * FROM plays")
    suspend fun allPlays(): List<PlayEntity>

    @Query("SELECT COUNT(*) FROM plays WHERE videoId = :id AND playedAt = :at")
    suspend fun countPlay(id: String, at: Long): Int

    @Query("DELETE FROM plays")
    suspend fun clearPlays()

    @Query("DELETE FROM songs")
    suspend fun clearSongs()

    @Query("DELETE FROM plays WHERE videoId = :id")
    suspend fun removePlays(id: String)
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC, id DESC")
    fun playlists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_songs ORDER BY playlistId, position")
    fun entries(): Flow<List<PlaylistSongEntity>>

    @Insert
    suspend fun insertPlaylist(p: PlaylistEntity): Long

    /** Lagu yang sudah ada di playlist itu diabaikan (hasil -1). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSongs(items: List<PlaylistSongEntity>): List<Long>

    @Query("UPDATE playlists SET name = :name, updatedAt = :at WHERE id = :id")
    suspend fun rename(id: Long, name: String, at: Long)

    @Query("UPDATE playlists SET updatedAt = :at WHERE id = :id")
    suspend fun touch(id: Long, at: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeleted(d: DeletedPlaylistEntity)

    @Query("SELECT * FROM deleted_playlists")
    suspend fun allDeleted(): List<DeletedPlaylistEntity>

    @Query("DELETE FROM deleted_playlists WHERE nameKey = :key")
    suspend fun clearDeleted(key: String)

    @Query("DELETE FROM deleted_playlists WHERE nameKey NOT IN (SELECT nameKey FROM deleted_playlists ORDER BY deletedAt DESC LIMIT :keep)")
    suspend fun pruneDeleted(keep: Int)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :id")
    suspend fun deleteSongs(id: Long)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :id AND videoId = :videoId")
    suspend fun deleteSong(id: Long, videoId: String)

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_songs WHERE playlistId = :id")
    suspend fun maxPosition(id: Long): Int

    @Query("SELECT * FROM playlist_songs WHERE playlistId = :id ORDER BY position")
    suspend fun songsOf(id: Long): List<PlaylistSongEntity>

    @Query("UPDATE playlist_songs SET position = :pos WHERE playlistId = :id AND videoId = :videoId")
    suspend fun setPosition(id: Long, videoId: String, pos: Int)

    @Query("SELECT * FROM playlists ORDER BY id")
    suspend fun allPlaylists(): List<PlaylistEntity>

    @Query("SELECT * FROM playlist_songs ORDER BY playlistId, position")
    suspend fun allEntries(): List<PlaylistSongEntity>

    @Query("DELETE FROM playlist_songs")
    suspend fun clearAllEntries()

    @Query("DELETE FROM playlists")
    suspend fun clearAllPlaylists()

    @Query("DELETE FROM deleted_playlists")
    suspend fun clearAllDeleted()
}

@Database(
    entities = [SongEntity::class, PlayEntity::class, PlaylistEntity::class, PlaylistSongEntity::class, DeletedPlaylistEntity::class],
    version = 4,
    exportSchema = false,
)
abstract class OlyunoDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun playlistDao(): PlaylistDao
}

fun SongEntity.toSong() = SongItem(videoId, title, artist, durationSec, thumbnail)

private fun SongItem.toEntity() = SongEntity(videoId, title, artist, durationSec, thumbnail)

/** Satu baris riwayat: lagu dan kapan terakhir diputar (ms). */
data class HistoryEntry(val song: SongItem, val playedAt: Long)

class SongRepository(private val dao: SongDao) {
    val liked: Flow<List<SongItem>> = dao.liked().map { l -> l.map { it.toSong() } }
    val history: Flow<List<SongItem>> = dao.history().map { l -> l.map { it.toSong() } }
    val historyEntries: Flow<List<HistoryEntry>> =
        dao.history().map { l -> l.map { HistoryEntry(it.toSong(), it.lastPlayedAt) } }
    val mostPlayed: Flow<List<SongItem>> = dao.mostPlayed().map { l -> l.map { it.toSong() } }

    val playCounts: Flow<Map<String, Int>> = dao.playCounts().map { l -> l.associate { it.videoId to it.playCount } }

    // Batas waktu playlist pintar dihitung ulang tiap jam, supaya aplikasi yang dibiarkan terbuka berhari-hari tidak basi.
    private val hourly: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60L * 60L * 1000L)
        }
    }

    /** Paling sering diputar dalam [SMART_TOP_DAYS] hari terakhir. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val smartTop: Flow<List<SongItem>> =
        hourly.flatMapLatest { now -> dao.topSince(now - SMART_TOP_DAYS * DAY_MS) }.map { l -> l.map { it.toSong() } }

    /** Disukai tapi sudah lebih dari [SMART_FORGOTTEN_DAYS] hari tidak diputar. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val smartForgotten: Flow<List<SongItem>> =
        hourly.flatMapLatest { now -> dao.forgottenLiked(now - SMART_FORGOTTEN_DAYS * DAY_MS) }.map { l -> l.map { it.toSong() } }

    /** Disukai dalam [SMART_NEW_LIKED_DAYS] hari terakhir, yang terbaru dulu. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val smartRecentLiked: Flow<List<SongItem>> =
        hourly.flatMapLatest { now -> dao.likedSince(now - SMART_NEW_LIKED_DAYS * DAY_MS) }.map { l -> l.map { it.toSong() } }

    /** Favorit pagi (05.00-11.59), dari log putaran [SMART_DAYPART_DAYS] hari terakhir, jam menurut zona waktu perangkat. */
    val smartMorning: Flow<List<SongItem>> = daypartFavorites { hour -> hour in 5..11 }

    /** Favorit malam (18.00-04.59), dengan dasar yang sama seperti [smartMorning]. */
    val smartNight: Flow<List<SongItem>> = daypartFavorites { hour -> hour >= 18 || hour < 5 }

    /** Lagu paling sering diputar pada jam-jam yang lolos [inPart]; minimal [SMART_DAYPART_MIN_PLAYS] putaran di jam itu. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun daypartFavorites(inPart: (Int) -> Boolean): Flow<List<SongItem>> =
        hourly.flatMapLatest { now -> dao.plays(now - SMART_DAYPART_DAYS * DAY_MS) }
            .map { rows ->
                val cal = java.util.Calendar.getInstance() // zona waktu default perangkat
                val counts = HashMap<String, Int>()
                val latest = HashMap<String, Long>()
                val songs = HashMap<String, SongItem>()
                for (r in rows) {
                    cal.timeInMillis = r.playedAt
                    if (!inPart(cal.get(java.util.Calendar.HOUR_OF_DAY))) continue
                    counts[r.videoId] = (counts[r.videoId] ?: 0) + 1
                    if (r.playedAt > (latest[r.videoId] ?: 0L)) latest[r.videoId] = r.playedAt
                    songs.getOrPut(r.videoId) { SongItem(r.videoId, r.title, r.artist, r.durationSec, r.thumbnail) }
                }
                counts.entries
                    .filter { it.value >= SMART_DAYPART_MIN_PLAYS }
                    .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenByDescending { latest[it.key] ?: 0L })
                    .take(SMART_DAYPART_LIMIT)
                    .mapNotNull { songs[it.key] }
            }
            .flowOn(Dispatchers.Default)

    /** Disukai tapi belum pernah diputar. */
    val smartUnplayed: Flow<List<SongItem>> = dao.unplayedLiked().map { l -> l.map { it.toSong() } }

    /** Lagu yang dulu sering diputar tapi sudah lama tidak, paling sering lebih dulu. Dihitung ulang tiap tabel lagu berubah. */
    val replay: Flow<List<SongItem>> = dao.replayPool().map { l ->
        val cutoff = System.currentTimeMillis() - REPLAY_GAP_DAYS * 24L * 60L * 60L * 1000L
        l.filter { it.lastPlayedAt < cutoff }.take(30).map { it.toSong() }
    }

    fun isLiked(videoId: String): Flow<Boolean> = dao.isLiked(videoId).map { it == true }

    /** Log putaran untuk halaman Statistik, terbaru di depan; hanya yang sejak [from] (ms). */
    fun plays(from: Long): Flow<List<PlayRow>> = dao.plays(from)

    suspend fun markPlayed(song: SongItem) {
        if (song.videoId.isBlank()) return
        val old = dao.get(song.videoId)
        val base = old ?: song.toEntity()
        dao.upsert(
            base.copy(
                title = song.title.ifBlank { base.title },
                artist = song.artist.ifBlank { base.artist },
                durationSec = if (song.durationSec > 0) song.durationSec else base.durationSec,
                thumbnail = song.thumbnail ?: base.thumbnail,
                lastPlayedAt = System.currentTimeMillis(),
                playCount = (old?.playCount ?: 0) + 1,
            ),
        )
        val ctx = PlayContext.current
        dao.insertPlay(
            PlayEntity(
                videoId = song.videoId,
                playedAt = System.currentTimeMillis(),
                ctxKind = ctx?.kind?.name,
                ctxTitle = ctx?.title,
                ctxBrowseId = ctx?.browseId,
                ctxParams = ctx?.params,
                ctxThumb = ctx?.thumbnail,
            ),
        )
    }

    suspend fun clearHistory() {
        dao.clearHistory()
        dao.clearPlays()
    }

    suspend fun removeFromHistory(videoId: String) {
        dao.removeFromHistory(videoId)
        dao.removePlays(videoId)
    }

    suspend fun exportPlays(): List<PlayEntity> = dao.allPlays()

    /** Kosongkan semua lagu (suka, riwayat, hitungan putar) dan log putaran. Dipakai saat pindah ke akun Olyuno lain. */
    suspend fun clearAll() {
        dao.clearSongs()
        dao.clearPlays()
    }

    /** Gabungkan log putaran dari cadangan; putaran yang sama persis (lagu + waktu) tidak ditambah dua kali. */
    suspend fun mergePlays(items: List<PlayEntity>) {
        for (p in items) {
            if (dao.countPlay(p.videoId, p.playedAt) == 0) dao.insertPlay(p.copy(id = 0))
        }
    }

    /** Balik status suka; mengembalikan status barunya. */
    suspend fun toggleLike(song: SongItem): Boolean {
        val now = System.currentTimeMillis()
        val old = dao.get(song.videoId)
        return if (old == null) {
            dao.upsert(song.toEntity().copy(liked = true, likedAt = now, likedChangedAt = now))
            true
        } else {
            val newLiked = !old.liked
            dao.setLiked(song.videoId, newLiked, if (newLiked) now else 0L, now)
            newLiked
        }
    }

    suspend fun exportAll(): List<SongEntity> = dao.all()

    /**
     * Gabungkan lagu dari file cadangan. Status suka: yang perubahannya paling baru menang (jadi batal suka di satu
     * perangkat ikut terbawa). Data lama tanpa waktu ubah (0 di kedua sisi) memakai aturan lama: suka kalau salah
     * satunya suka. Waktu dan hitungan putar diambil yang terbesar, info lagu yang sudah ada dipertahankan.
     */
    suspend fun mergeImported(items: List<SongEntity>) {
        for (n in items) {
            val old = dao.get(n.videoId)
            if (old == null) {
                dao.upsert(n)
            } else {
                val (liked, likedAt, changedAt) = when {
                    n.likedChangedAt > old.likedChangedAt -> Triple(n.liked, if (!n.liked) 0L else if (n.likedAt > 0) n.likedAt else n.likedChangedAt, n.likedChangedAt)
                    n.likedChangedAt < old.likedChangedAt -> Triple(old.liked, old.likedAt, old.likedChangedAt)
                    else -> Triple(old.liked || n.liked, maxOf(old.likedAt, n.likedAt), old.likedChangedAt)
                }
                dao.upsert(
                    old.copy(
                        title = old.title.ifBlank { n.title },
                        artist = old.artist.ifBlank { n.artist },
                        durationSec = if (old.durationSec > 0) old.durationSec else n.durationSec,
                        thumbnail = old.thumbnail ?: n.thumbnail,
                        liked = liked,
                        likedAt = likedAt,
                        likedChangedAt = changedAt,
                        lastPlayedAt = maxOf(old.lastPlayedAt, n.lastPlayedAt),
                        playCount = maxOf(old.playCount, n.playCount),
                    ),
                )
            }
        }
    }

    suspend fun likedSnapshot(): List<SongItem> = dao.likedNow().map { it.toSong() }

    /**
     * Terapkan daftar "Disukai" dari akun YouTube Music. [remote] terbaru di depan, jadi urutan di sini
     * mengikuti akun. [unlikeIds] = lagu yang hanya disukai di sini dan sudah dicabut di akun.
     */
    suspend fun applyRemoteLikes(remote: List<SongItem>, unlikeIds: Collection<String>) {
        val base = System.currentTimeMillis()
        remote.forEachIndexed { i, song ->
            val at = base - i * 1000L
            if (dao.get(song.videoId) == null) {
                dao.upsert(song.toEntity().copy(liked = true, likedAt = at, likedChangedAt = base))
            } else {
                dao.setLiked(song.videoId, true, at, base)
            }
        }
        unlikeIds.forEach { dao.setLiked(it, false, 0L, base) }
    }
}
