// #Olyuno AI
package app.tunes.ai

/** Hal yang sedang "dicari" Olyuno AI */
enum class SearchTopic { Song, Playlist, Artist, Album }

/** Menebak dari kata-kata pertanyaan pengguna apakah pertanyaannya soal lagu, playlist, artis, atau album */
object SearchTopics {
    private val OPT = RegexOption.IGNORE_CASE

    // "playlist lagu" dan "daftar lagu" dihitung sebagai playlist saja
    private val PLAYLIST = Regex("\\b(playlist lagu|playlist|daftar putar|daftar lagu|kumpulan lagu)\\w*", OPT)
    private val ARTIST = Regex(
        "\\b(artis|artist|penyanyi|musisi|vokalis|rapper|singer|solois|band|grup musik|girl ?group|boy ?group)(s|nya)?\\b",
        OPT,
    )
    private val ALBUM = Regex("\\b(album|diskografi|discography)(s|nya)?\\b", OPT)
    private val SONG = Regex("\\b(lagu|song|track|tembang|lirik|lyrics?|makna|maksud)(s|nya)?\\b", OPT)
    private val MUSIC = Regex("\\b(musik|music)\\b", OPT)
    private val ASK = Regex("\\b(rekomendasi\\w*|recommend\\w*|saran\\w*|carikan|cari|putarkan|putar|dengerin|dengarkan)\\b", OPT)

    fun detect(text: String?): List<SearchTopic> {
        if (text.isNullOrBlank()) return emptyList()
        val found = ArrayList<Pair<Int, SearchTopic>>(3)
        PLAYLIST.find(text)?.let { found += it.range.first to SearchTopic.Playlist }
        // Frasa playlist diganti spasi supaya "playlist lagu galau" tidak ikut dihitung sebagai lagu
        val rest = PLAYLIST.replace(text) { " ".repeat(it.value.length) }
        ARTIST.find(rest)?.let { found += it.range.first to SearchTopic.Artist }
        ALBUM.find(rest)?.let { found += it.range.first to SearchTopic.Album }
        val song = SONG.find(rest)
            ?: MUSIC.find(rest)?.takeIf { ASK.containsMatchIn(rest) }
        song?.let { found += it.range.first to SearchTopic.Song }
        return found.sortedBy { it.first }.map { it.second }
    }
}
