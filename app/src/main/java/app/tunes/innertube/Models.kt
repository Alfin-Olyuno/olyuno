// #YouTube Music
package app.tunes.innertube

import java.io.IOException

data class SongItem(
    val videoId: String,
    val title: String,
    val artist: String,
    val durationSec: Int,
    val thumbnail: String?,
)

/** Lagu dari perangkat memakai videoId "local:<id MediaStore>" */
const val LOCAL_ID_PREFIX = "local:"

fun String.isLocalId(): Boolean = startsWith(LOCAL_ID_PREFIX)

val SongItem.isLocal: Boolean get() = videoId.isLocalId()

/** Tingkat bitrate yang diminta ke YouTube */
enum class StreamTier { Best, Standard, Low }

data class AudioStream(
    val url: String,
    val mimeType: String,
    val bitrate: Int,
    val userAgent: String,
    val expiresAtMs: Long,
    val clientName: String,
    val itag: Int = 0,
    /** Selisih kerasnya lagu dari patokan YouTube; positif = lebih keras */
    val loudnessDb: Float? = null,
    /** Tingkat yang diminta saat stream ini diambil */
    val tier: StreamTier = StreamTier.Best,
)

/** Turunan IOException supaya ExoPlayer memperlakukannya sebagai error sumber yang bisa di-retry */
class InnerTubeException(message: String, cause: Throwable? = null) : IOException(message, cause)

/** Lagu ini memang tidak punya format video */
class NoVideoException(message: String) : IOException(message)

/** Judul, artis, dan durasi lagu */
data class VideoHint(val title: String, val artist: String, val durationSec: Int)

/** Hasil cek video sebelum mode Video dibuka */
enum class VideoCheck { Available, None, Error }

enum class CollectionKind { ARTIST, ALBUM, PLAYLIST, GENRE, QUERY, MOOD, MIX }

/** Rujukan ke satu "koleksi lagu" yang bisa dibuka di halaman penuh */
data class CollectionRef(
    val kind: CollectionKind,
    val title: String,
    val browseId: String? = null,
    val params: String? = null,
    val subtitle: String? = null,
    val thumbnail: String? = null,
    /** Warna aksen ARGB dari YouTube Music, boleh kosong */
    val accent: Long? = null,
    /** Dipakai oleh [CollectionKind.QUERY] dan [CollectionKind.MOOD] */
    val query: String? = null,
) {
    val key: String get() = "$kind|$browseId|$params|$query|$title"
}

/** Info header halaman koleksi: deskripsi, pemilik, dan gambar besar */
data class CollectionInfo(
    val description: String? = null,
    val owner: String? = null,
    val thumbnail: String? = null,
)

/** Isi satu koleksi: daftar lagu + info header-nya */
data class CollectionData(
    val songs: List<SongItem>,
    val info: CollectionInfo = CollectionInfo(),
    /** Playlist terkait; kosong untuk koleksi lain */
    val playlists: List<CollectionRef> = emptyList(),
)

/** Satu hasil pencarian: lagu, atau artis/album/playlist */
sealed interface SearchHit {
    val key: String

    data class Track(val song: SongItem) : SearchHit {
        override val key: String get() = "s_${song.videoId}"
    }

    data class Entity(val ref: CollectionRef) : SearchHit {
        override val key: String get() = "e_${ref.browseId}"
    }
}

/** Hasil pencarian yang sudah dikelompokkan */
data class SearchResults(
    val top: List<SearchHit>,
    val songs: List<SongItem>,
    val artists: List<CollectionRef>,
    val playlists: List<CollectionRef>,
    val albums: List<CollectionRef>,
) {
    val isEmpty: Boolean
        get() = top.isEmpty() && songs.isEmpty() && artists.isEmpty() && playlists.isEmpty() && albums.isEmpty()
}

/** Satu bagian "Mirip dengan [artis]" di Beranda */
data class SimilarArtists(
    val artist: String,
    val artistThumbnail: String?,
    /** Halaman artis asli, supaya header bisa langsung dibuka */
    val artistRef: CollectionRef,
    val similar: List<CollectionRef>,
)

/** Satu rilisan baru dari artis yang sering didengar, untuk bagian "Rilis baru" di Beranda */
data class NewRelease(
    val ref: CollectionRef,
    val artist: String,
    val year: Int,
    val type: String,
)
