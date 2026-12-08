package app.tunes.recognize

import java.text.Normalizer

/**
 * Skor 0..100: seberapa mirip lagu hasil YouTube Music dengan lagu yang dikenali (judul 65%, artis 35%).
 * Shazam tidak memberi persen kecocokan, jadi angkanya dihitung dari kemiripan teks.
 */
object MatchScore {
    /** Skor teratas di atas batas ini dianggap pasti. */
    const val SURE = 85

    private val marks = Regex("\\p{M}+")
    private val separators = Regex("[^\\p{L}\\p{N}]+")

    fun score(title: String, artist: String, songTitle: String, songArtist: String): Int {
        val t = dice(tokens(title), tokens(songTitle))
        val a = recall(tokens(artist), tokens(songArtist))
        return Math.round((t * 0.65 + a * 0.35) * 100).toInt().coerceIn(0, 100)
    }

    private fun tokens(s: String): Set<String> =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(marks, "").lowercase()
            .split(separators).filter { it.isNotEmpty() }.toSet()

    private fun dice(a: Set<String>, b: Set<String>): Double =
        if (a.isEmpty() || b.isEmpty()) 0.0 else 2.0 * a.intersect(b).size / (a.size + b.size)

    /** Bagian nama artis yang dikenali dan ikut ada di hasil (artis tambahan di hasil tidak mengurangi). */
    private fun recall(a: Set<String>, b: Set<String>): Double =
        if (a.isEmpty()) 1.0 else a.intersect(b).size.toDouble() / a.size
}
