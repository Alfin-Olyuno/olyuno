// #Olyuno AI
package app.tunes.ai

import app.tunes.innertube.CollectionKind

/** Lagu yang disebut AI di awal jawaban */
data class SongRef(val title: String, val artist: String) {
    val key: String get() = title.trim().lowercase() + "|" + artist.trim().lowercase()
}

/** Artis / album / playlist yang disebut AI */
data class EntityRef(val kind: CollectionKind, val title: String, val by: String = "") {
    val key: String get() = "$kind|" + title.trim().lowercase() + "|" + by.trim().lowercase()
}

/** Satu rujukan di bagian "Ringkasan" */
sealed interface AiRef {
    val key: String

    data class Song(val ref: SongRef) : AiRef {
        override val key: String get() = "s|" + ref.key
    }

    data class Entity(val ref: EntityRef) : AiRef {
        override val key: String get() = ref.key
    }
}

/** Jawaban AI yang sudah dipisah */
data class ParsedReply(val text: String, val items: List<AiRef>) {
    val songs: List<SongRef> get() = items.filterIsInstance<AiRef.Song>().map { it.ref }
}

/** AI diminta menutup jawaban yang membahas sesuatu dengan satu atau lebih blok */
object SongRefs {
    const val OPEN = "[[LAGU]]"
    const val CLOSE = "[[/LAGU]]"
    private const val MAX_ITEMS = 8
    private val OPENERS = listOf("[[LAGU]]", "[[ARTIS]]", "[[ALBUM]]", "[[PLAYLIST]]")
    private val OPEN_RE = Regex("\\[\\[(LAGU|ARTIS|ALBUM|PLAYLIST)\\]\\]")

    /** Baris label yang kadang ikut ditulis AI sebelum blok */
    private val LABEL_LINE = Regex("(?i)^[\\s*_#>-]*(lagu|artis|album|playlist)[\\s*_]*:?[\\s*_]*$")

    private fun stripTrailingLabels(text: String): String {
        var lines = text.trimEnd().lines()
        while (lines.isNotEmpty() && LABEL_LINE.matches(lines.last())) lines = lines.dropLast(1)
        return lines.joinToString("\n").trimEnd()
    }

    /** Penanda yang baru separuh tertulis di ujung teks disembunyikan */
    private fun hidePartialOpener(seg: String): String {
        var drop = 0
        for (o in OPENERS) {
            for (k in minOf(o.length - 1, seg.length) downTo 1) {
                if (seg.endsWith(o.take(k))) {
                    if (k > drop) drop = k
                    break
                }
            }
        }
        return seg.dropLast(drop)
    }

    /** [complete] = jawaban sudah selesai. Blok boleh di awal (disarankan), tengah, atau akhir jawaban */
    fun parse(raw: String, complete: Boolean): ParsedReply {
        val segs = ArrayList<String>()
        val items = ArrayList<AiRef>()
        var pos = 0
        while (pos < raw.length) {
            val m = OPEN_RE.find(raw, pos)
            if (m == null) {
                segs += stripTrailingLabels(hidePartialOpener(raw.substring(pos)))
                break
            }
            segs += stripTrailingLabels(raw.substring(pos, m.range.first))
            val tag = m.groupValues[1]
            val bodyStart = m.range.last + 1
            val closeTok = "[[/$tag]]"
            val closeAt = raw.indexOf(closeTok, bodyStart)
            val nextOpen = OPEN_RE.find(raw, bodyStart)?.range?.first
            // Blok berakhir di penutupnya
            val end = when {
                closeAt >= 0 && (nextOpen == null || closeAt < nextOpen) -> closeAt
                nextOpen != null -> nextOpen
                else -> -1
            }
            val closed = end >= 0
            val body = if (closed) raw.substring(bodyStart, end) else raw.substring(bodyStart)
            var lines = body.lines()
            if (!closed && !complete && lines.isNotEmpty()) lines = lines.dropLast(1)
            for (line in lines) parseLine(tag, line)?.let { items += it }
            if (!closed) break
            pos = if (end == closeAt) closeAt + closeTok.length else end
        }
        val text = segs.map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n\n")
        return ParsedReply(text, items.distinctBy { it.key }.take(MAX_ITEMS))
    }

    private fun parseLine(tag: String, line: String): AiRef? {
        val l = line.trim().trimStart('-', '*', '•').trim()
        if (l.isEmpty() || l.startsWith("[[") || LABEL_LINE.matches(l)) return null
        val bar = l.indexOf('|')
        val first = (if (bar >= 0) l.substring(0, bar) else l).trim().trim('"', '“', '”')
        val second = if (bar >= 0) l.substring(bar + 1).trim() else ""
        if (first.isEmpty()) return null
        return when (tag) {
            "LAGU" -> if (second.isEmpty()) null else AiRef.Song(SongRef(first, second))
            "ARTIS" -> AiRef.Entity(EntityRef(CollectionKind.ARTIST, first))
            "ALBUM" -> AiRef.Entity(EntityRef(CollectionKind.ALBUM, first, second))
            else -> AiRef.Entity(EntityRef(CollectionKind.PLAYLIST, first, second))
        }
    }
}
