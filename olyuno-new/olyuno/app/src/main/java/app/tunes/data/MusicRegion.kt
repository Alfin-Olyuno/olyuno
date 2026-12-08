package app.tunes.data

import android.content.Context
import android.content.res.Resources
import android.telephony.TelephonyManager
import app.tunes.innertube.SongItem
import java.util.Locale

/**
 * Wilayah musik untuk Beranda (Sedang trending, Pilihan cepat, dll): tidak lagi selalu Indonesia.
 * - Pengguna baru (belum ada riwayat putar): negara perangkat (SIM, lalu bahasa sistem), ditambah tangga lagu global.
 * - Sudah punya riwayat: negara/bahasa dari lagu yang paling sering diputar (judul + artis), bisa dua wilayah
 *   sekaligus (mis. Indonesia dan Amerika), ditambah tangga lagu global.
 * Penentuan bahasa lagu memakai aksara dan kata umum di judul / nama artis, jadi hanya perkiraan.
 */
object MusicRegion {
    /** Kode tangga lagu global YouTube Music. */
    const val GLOBAL = "ZZ"

    fun device(ctx: Context): String {
        val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val sim = tm?.simCountryIso?.uppercase().orEmpty()
        if (sim.length == 2) return sim
        val locale = Resources.getSystem().configuration.locales.get(0)?.country.orEmpty()
        if (locale.length == 2) return locale.uppercase()
        val net = tm?.networkCountryIso?.uppercase().orEmpty()
        if (net.length == 2) return net
        return "US"
    }

    /** Nama negara (English) untuk kata kunci pencarian cadangan. */
    fun name(code: String): String =
        if (code == GLOBAL) "global" else Locale("", code).getDisplayCountry(Locale.ENGLISH).ifBlank { code }

    /** Wilayah dari selera putar, urut dari yang paling dominan (maks. 2). Kosong = belum cukup data. */
    fun fromTaste(songs: List<SongItem>): List<String> {
        val tally = HashMap<String, Int>()
        for (s in songs) {
            val r = regionOf("${s.title} ${s.artist}") ?: continue
            tally[r] = (tally[r] ?: 0) + 1
        }
        val total = tally.values.sum()
        if (total < 3) return emptyList()
        return tally.entries.sortedByDescending { it.value }
            .filter { it.value.toFloat() / total >= 0.2f }
            .take(2)
            .map { it.key }
    }

    /** Nama bahasa (English) untuk kata kunci pencarian per wilayah; null = pakai nama negara. */
    fun language(code: String): String? = LANGUAGE[code]

    /** Perkiraan wilayah/bahasa satu lagu dari judul + artis; null = tidak yakin. */
    fun regionOf(song: SongItem): String? = regionOf("${song.title} ${song.artist}")

    /**
     * Lagu atau teks yang jelas berbahasa lain: wilayahnya terdeteksi, bukan salah satu [allowed], dan bukan
     * Inggris (Inggris dianggap bahasa umum yang selalu boleh).
     */
    fun isForeign(text: String, allowed: Collection<String>): Boolean {
        val r = regionOf(text)
        if (r != null && r != "US" && r !in allowed) return true
        if (r == null && "IN" !in allowed && INDIA_HINT.containsMatchIn(text)) return true
        return false
    }

    private val INDIA_HINT = Regex("\\b(bollywood|hindi|punjabi|tamil|telugu|malayalam|bhojpuri|desi)\\b", RegexOption.IGNORE_CASE)

    private val LANGUAGE = mapOf(
        "US" to "English", "GB" to "English", "AU" to "English", "ID" to "Indonesian", "MY" to "Malay",
        "KR" to "Korean", "JP" to "Japanese", "TW" to "Mandarin", "IN" to "Hindi", "TH" to "Thai",
        "SA" to "Arabic", "RU" to "Russian", "VN" to "Vietnamese", "MX" to "Spanish", "ES" to "Spanish",
        "BR" to "Portuguese", "PH" to "Filipino", "FR" to "French", "DE" to "German",
    )

    private fun regionOf(text: String): String? {
        var hangul = 0; var kana = 0; var han = 0; var indic = 0; var thai = 0; var arabic = 0; var cyr = 0; var viet = 0
        for (ch in text) {
            when (Character.UnicodeBlock.of(ch)) {
                Character.UnicodeBlock.HANGUL_SYLLABLES, Character.UnicodeBlock.HANGUL_JAMO,
                Character.UnicodeBlock.HANGUL_COMPATIBILITY_JAMO -> hangul++
                Character.UnicodeBlock.HIRAGANA, Character.UnicodeBlock.KATAKANA -> kana++
                Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS -> han++
                Character.UnicodeBlock.DEVANAGARI, Character.UnicodeBlock.TAMIL, Character.UnicodeBlock.TELUGU,
                Character.UnicodeBlock.BENGALI, Character.UnicodeBlock.GURMUKHI, Character.UnicodeBlock.GUJARATI,
                Character.UnicodeBlock.KANNADA, Character.UnicodeBlock.MALAYALAM -> indic++
                Character.UnicodeBlock.THAI -> thai++
                Character.UnicodeBlock.ARABIC -> arabic++
                Character.UnicodeBlock.CYRILLIC -> cyr++
                else -> if (ch in VIET) viet++
            }
        }
        when {
            hangul >= 2 -> return "KR"
            kana >= 1 -> return "JP"
            han >= 2 -> return "TW"
            indic >= 2 -> return "IN"
            thai >= 2 -> return "TH"
            arabic >= 2 -> return "SA"
            cyr >= 2 -> return "RU"
            viet >= 2 -> return "VN"
        }
        val words = text.lowercase().split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return null
        var best: String? = null
        var bestScore = 0
        var second = 0
        for ((region, set) in WORDS) {
            val score = words.count { it in set }
            if (score > bestScore) { second = bestScore; bestScore = score; best = region }
            else if (score > second) second = score
        }
        return if (bestScore >= 1 && bestScore > second) best else null
    }

    private const val VIET = "ạảãàáâăằắẵẳậươữứừửựềếễểệồốỗổộờớỡởợ"

    private val WORDS: Map<String, Set<String>> = mapOf(
        "US" to setOf("the", "you", "i", "my", "me", "love", "of", "to", "in", "it", "your", "we", "baby", "is", "and", "on", "with", "for", "out", "all", "like", "be", "are", "heart", "night", "girl", "boy", "down", "up", "don", "t", "s", "never", "that", "this", "when", "from", "just", "little", "world", "time"),
        "ID" to setOf("yang", "aku", "kamu", "dan", "cinta", "hati", "untuk", "dengan", "tak", "tidak", "rindu", "kita", "mu", "ku", "sayang", "bukan", "hanya", "jangan", "malam", "pulang", "itu", "ini", "lagi", "seperti", "hujan", "senja", "kenangan", "sempurna", "bahagia", "tentang", "dia", "mereka", "untukmu", "tanpa", "selalu"),
        "MX" to setOf("el", "la", "los", "las", "mi", "tu", "te", "amor", "corazón", "corazon", "vida", "contigo", "conmigo", "quiero", "eres", "que", "una", "por", "con", "baila", "bailando", "noche", "besos", "mía", "como", "sin"),
        "BR" to setOf("você", "voce", "não", "nao", "meu", "minha", "coração", "saudade", "com", "uma", "pra", "tudo", "ela", "ele", "amor", "mais", "é", "só", "vem"),
        "PH" to setOf("ikaw", "ako", "ang", "hindi", "mahal", "tayo", "walang", "mga", "ng", "pag", "ibig", "minsan", "sana", "mo", "ko", "kapag", "naman", "pa"),
        "FR" to setOf("je", "tu", "et", "les", "des", "pour", "avec", "mon", "ma", "amour", "coeur", "cœur", "nuit", "moi", "toi", "une", "est", "pas", "dans"),
        "IN" to setOf("tum", "hai", "hum", "mera", "meri", "tera", "teri", "dil", "pyar", "ishq", "mohabbat", "zindagi", "kabhi", "tujhe", "mujhe", "tujhko", "phir", "kya", "nahi", "saath", "yaar", "jaan", "sanam", "humsafar", "ke", "ki", "ho", "se", "tujh", "tere", "mere", "bhi", "raat", "ve", "wala", "wali"),
        "DE" to setOf("ich", "du", "und", "nicht", "mein", "liebe", "herz", "ist", "ein", "mit", "wir", "nacht", "dich"),
    )
}
