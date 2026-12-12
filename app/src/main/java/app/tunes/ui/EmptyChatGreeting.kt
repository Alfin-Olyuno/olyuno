// #Olyuno AI
package app.tunes.ui

import app.tunes.i18n.t

/** Sapaan di tengah layar saat obrolan Olyuno AI masih kosong */
private val GREETINGS: Map<DayPart?, List<String>> = mapOf(
    DayPart.Pagi to listOf(
        "Pagi. Mau dengerin apa?",
        "Butuh lagu buat mulai hari?",
        "Mau lagu apa buat sarapan?",
    ),
    DayPart.Siang to listOf(
        "Siang. Mau dengerin apa?",
        "Butuh lagu buat fokus?",
        "Mau lagu apa buat istirahat?",
    ),
    DayPart.Sore to listOf(
        "Sore. Mau dengerin apa?",
        "Mau lagu apa buat pulang?",
        "Butuh lagu santai?",
    ),
    DayPart.Malam to listOf(
        "Malam. Mau dengerin apa?",
        "Butuh lagu yang tenang?",
        "Mau lagu apa sebelum istirahat?",
    ),
    DayPart.LarutMalam to listOf(
        "Belum tidur? Mau dengerin apa?",
        "Butuh lagu pengantar tidur?",
        "Mau lagu yang pelan?",
    ),
    null to listOf(
        "Mau dengerin apa hari ini?",
        "Lagi cari lagu apa?",
        "Tanya apa saja soal musik",
    ),
)

/** Pilih satu sapaan untuk [part] dari kumpulan khusus bagian hari itu + sapaan umum */
fun emptyChatGreeting(part: DayPart, seed: Int): String {
    val pool = GREETINGS.getValue(part) + GREETINGS.getValue(null)
    return t(pool[Math.floorMod(seed, pool.size)])
}
