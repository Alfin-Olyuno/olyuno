package app.tunes.data

import android.content.Context
import app.tunes.ui.SystemToast
import app.tunes.i18n.t
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar

enum class BadgeIcon { FlameSmall, FlameMedium, FlameLarge, Note, Notes, Moon, Sunrise, CompassFilled, LyricNote, Playlist, Heart, Spark }

/** Satu lencana. [group]: 0 Streak, 1 Mendengar, 2 Jelajah. Teks dalam bahasa Indonesia, diterjemahkan lewat t(). */
class BadgeDef(
    val id: String,
    val group: Int,
    val name: String,
    val desc: String,
    val goal: Double,
    val unit: String,
    val icon: BadgeIcon,
)

class BadgeProgress(val def: BadgeDef, val current: Double, val earnedDay: Long?) {
    val done: Boolean get() = earnedDay != null
    val fraction: Float get() = if (done) 1f else (current / def.goal).coerceIn(0.0, 1.0).toFloat()
}

/**
 * Lencana pencapaian. Semua dihitung di perangkat (SharedPreferences), tidak ada data baru yang dikirim ke server.
 * - Streak, Penyuka setia, Kolektor playlist: dibaca dari data yang sudah ada; yang sudah terpenuhi saat pertama kali
 *   dihitung dicatat diam-diam (tanpa toast).
 * - Lagu, jam malam, hari pagi, lirik, genre, tanya AI: dihitung mulai fitur ini ada.
 * Saat sebuah lencana baru diraih, muncul toast sistem. Mode privat tidak menghitung apa pun (dijaga pemanggil).
 */
class BadgeStore(context: Context, private val streakLongest: () -> Int) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("olyuno_badges", Context.MODE_PRIVATE)

    private val earned = LinkedHashMap<String, Long>()
    private val lyricSongs = LinkedHashSet<String>()
    private val genres = LinkedHashSet<String>()
    private val mornings = LinkedHashSet<Long>()
    private var songsDone = 0
    private var nightMs = 0L
    private var aiAsked = 0
    private var liked = -1
    private var playlists = -1

    // Pelacak lagu yang sedang diputar dan hari pagi berjalan (tidak disimpan).
    private var curId: String? = null
    private var curMs = 0L
    private var curCounted = false
    private var morningDay = -1L
    private var morningMs = 0L

    private val _state = MutableStateFlow<List<BadgeProgress>>(emptyList())
    val state: StateFlow<List<BadgeProgress>> = _state.asStateFlow()

    init {
        prefs.getString(K_EARNED, null)?.split(',')?.forEach {
            val p = it.split(':')
            if (p.size == 2) p[1].toLongOrNull()?.let { d -> earned[p[0]] = d }
        }
        prefs.getString(K_LYRICS, null)?.split('\n')?.filter { it.isNotBlank() }?.let { lyricSongs.addAll(it) }
        prefs.getString(K_GENRES, null)?.split('\n')?.filter { it.isNotBlank() }?.let { genres.addAll(it) }
        prefs.getString(K_MORNINGS, null)?.split(',')?.mapNotNull { it.toLongOrNull() }?.let { mornings.addAll(it) }
        songsDone = prefs.getInt(K_SONGS, 0)
        nightMs = prefs.getLong(K_NIGHT, 0L)
        aiAsked = prefs.getInt(K_AI, 0)
        liked = prefs.getInt(K_LIKED, -1)
        playlists = prefs.getInt(K_PLAYLISTS, -1)
        // Pertama kali: streak yang sudah ada dicatat diam-diam.
        synchronized(this) { evaluate(silent = !prefs.getBoolean(K_SEEDED, false)) }
        prefs.edit().putBoolean(K_SEEDED, true).apply()
    }

    // ------------------------------------------------------------- pemicu

    /** Dipanggil tiap detik oleh pemutar (hanya saat tidak dalam mode privat dan jam perangkat wajar). */
    fun onTick(playing: Boolean, durationMs: Long, mediaId: String?) {
        if (!playing || mediaId == null) return
        synchronized(this) {
            var changed = false
            if (mediaId != curId) {
                curId = mediaId
                curMs = 0L
                curCounted = false
            }
            curMs += 1_000L
            if (!curCounted) {
                val need = if (durationMs > 0) minOf((durationMs * 0.8).toLong(), 120_000L).coerceAtLeast(30_000L) else 120_000L
                if (curMs >= need) {
                    curCounted = true
                    songsDone++
                    changed = true
                }
            }
            val now = System.currentTimeMillis()
            val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
            if (hour >= 22 || hour < 4) {
                nightMs += 1_000L
                if (nightMs % 60_000L == 0L) changed = true
            }
            if (hour in 4..6) {
                val today = StreakStore.epochDay(now)
                if (morningDay != today) {
                    morningDay = today
                    morningMs = 0L
                }
                morningMs += 1_000L
                if (morningMs == 60_000L && mornings.add(today)) changed = true
            }
            if (changed) commit(silent = false)
        }
    }

    /** Streak baru terhitung: periksa lencana streak. */
    fun onStreakChanged() = synchronized(this) { commit(silent = false) }

    fun onLyricsOpened(videoId: String) = synchronized(this) {
        if (lyricSongs.size < LYRICS_CAP && lyricSongs.add(videoId)) commit(silent = false)
    }

    fun onGenreOpened(key: String) = synchronized(this) {
        if (genres.size < GENRES_CAP && genres.add(key)) commit(silent = false)
    }

    fun onAiAsked() = synchronized(this) {
        if (aiAsked < AI_CAP) {
            aiAsked++
            commit(silent = false)
        }
    }

    /** Jumlah lagu yang di-love. Panggilan pertama (belum ada catatan) tidak memunculkan toast. */
    fun setLiked(n: Int) = synchronized(this) {
        if (n == liked) return@synchronized
        val first = liked < 0
        liked = n
        commit(silent = first)
    }

    fun setPlaylists(n: Int) = synchronized(this) {
        if (n == playlists) return@synchronized
        val first = playlists < 0
        playlists = n
        commit(silent = first)
    }

    /** Kemajuan lencana untuk disimpan ke akun Olyuno. */
    fun toBackup(): BadgeBackup = synchronized(this) {
        BadgeBackup(
            earned = LinkedHashMap(earned),
            lyricSongs = lyricSongs.toList(),
            genres = genres.toList(),
            mornings = mornings.toList().takeLast(400),
            songsDone = songsDone,
            nightMs = nightMs,
            aiAsked = aiAsked,
        )
    }

    /** Gabungkan kemajuan dari akun: lencana yang diraih dan hitungan terbesar dipakai. Tanpa toast. */
    fun mergeBackup(b: BadgeBackup) = synchronized(this) {
        val known = DEFS.map { it.id }.toSet()
        b.earned.forEach { (id, day) ->
            val old = earned[id]
            if (id in known && (old == null || day < old)) earned[id] = day
        }
        b.lyricSongs.forEach { if (lyricSongs.size < LYRICS_CAP) lyricSongs.add(it) }
        b.genres.forEach { if (genres.size < GENRES_CAP) genres.add(it) }
        val sortedMornings = (mornings + b.mornings).sorted().takeLast(400)
        mornings.clear()
        mornings.addAll(sortedMornings)
        songsDone = maxOf(songsDone, b.songsDone)
        nightMs = maxOf(nightMs, b.nightMs)
        aiAsked = maxOf(aiAsked, b.aiAsked.coerceAtMost(AI_CAP))
        prefs.edit().putString(K_EARNED, earned.entries.joinToString(",") { "${it.key}:${it.value}" }).apply()
        commit(silent = true)
    }

    fun clearData() = synchronized(this) {
        earned.clear(); lyricSongs.clear(); genres.clear(); mornings.clear()
        songsDone = 0; nightMs = 0L; aiAsked = 0
        curId = null; curMs = 0L; curCounted = false
        prefs.edit().clear().putBoolean(K_SEEDED, true).apply()
        publish()
    }

    // ------------------------------------------------------------- hitung

    private fun value(id: String): Double = when (id) {
        "streak7", "streak30", "streak100" -> streakLongest().toDouble()
        "songs100", "songs500" -> songsDone.toDouble()
        "night" -> nightMs / 3_600_000.0
        "morning" -> mornings.size.toDouble()
        "genres" -> genres.size.toDouble()
        "lyrics" -> lyricSongs.size.toDouble()
        "playlists" -> playlists.coerceAtLeast(0).toDouble()
        "liked" -> liked.coerceAtLeast(0).toDouble()
        "ai" -> aiAsked.toDouble()
        else -> 0.0
    }

    private fun commit(silent: Boolean) {
        evaluate(silent)
        prefs.edit()
            .putInt(K_SONGS, songsDone).putLong(K_NIGHT, nightMs).putInt(K_AI, aiAsked)
            .putInt(K_LIKED, liked).putInt(K_PLAYLISTS, playlists)
            .putString(K_LYRICS, lyricSongs.joinToString("\n"))
            .putString(K_GENRES, genres.joinToString("\n"))
            .putString(K_MORNINGS, mornings.toList().takeLast(400).joinToString(","))
            .apply()
    }

    private fun evaluate(silent: Boolean) {
        val today = StreakStore.epochDay(System.currentTimeMillis())
        var any = false
        for (d in DEFS) {
            if (d.id in earned || value(d.id) < d.goal) continue
            earned[d.id] = today
            any = true
            if (!silent) {
                val text = t("Lencana baru: %s.", t(d.name))
                SystemToast.show(text)
            }
        }
        if (any) prefs.edit().putString(K_EARNED, earned.entries.joinToString(",") { "${it.key}:${it.value}" }).apply()
        publish()
    }

    private fun publish() {
        _state.value = DEFS.map { BadgeProgress(it, value(it.id), earned[it.id]) }
    }

    companion object {
        private const val K_EARNED = "earned"
        private const val K_LYRICS = "lyrics"
        private const val K_GENRES = "genres"
        private const val K_MORNINGS = "mornings"
        private const val K_SONGS = "songs"
        private const val K_NIGHT = "night_ms"
        private const val K_AI = "ai"
        private const val K_LIKED = "liked"
        private const val K_PLAYLISTS = "playlists"
        private const val K_SEEDED = "seeded"
        private const val LYRICS_CAP = 60
        private const val GENRES_CAP = 20
        private const val AI_CAP = 20

        val DEFS: List<BadgeDef> = listOf(
            BadgeDef("streak7", 0, "Seminggu penuh", "Dengar musik 7 hari berturut-turut.", 7.0, "hari", BadgeIcon.FlameSmall),
            BadgeDef("streak30", 0, "Sebulan konsisten", "Jaga streak sampai 30 hari.", 30.0, "hari", BadgeIcon.FlameMedium),
            BadgeDef("streak100", 0, "Seratus hari", "Streak 100 hari tanpa putus.", 100.0, "hari", BadgeIcon.FlameLarge),
            BadgeDef("songs100", 1, "Mulai berlayar", "Dengar 100 lagu sampai selesai.", 100.0, "lagu", BadgeIcon.Note),
            BadgeDef("songs500", 1, "Lima ratus lagu", "Dengar 500 lagu sampai selesai.", 500.0, "lagu", BadgeIcon.Notes),
            BadgeDef("night", 1, "Pendengar malam", "10 jam musik antara pukul 22.00 dan 04.00.", 10.0, "jam", BadgeIcon.Moon),
            BadgeDef("morning", 1, "Pagi bersemangat", "Putar lagu pukul 04.00 sampai 07.00 selama 14 hari.", 14.0, "hari", BadgeIcon.Sunrise),
            BadgeDef("genres", 2, "Penjelajah genre", "Buka 10 genre cepat yang berbeda.", 10.0, "genre", BadgeIcon.CompassFilled),
            BadgeDef("lyrics", 2, "Pemburu lirik", "Buka layar lirik di 50 lagu berbeda.", 50.0, "lagu", BadgeIcon.LyricNote),
            BadgeDef("playlists", 2, "Kolektor playlist", "Buat atau impor 5 playlist.", 5.0, "playlist", BadgeIcon.Playlist),
            BadgeDef("liked", 2, "Penyuka setia", "Beri love pada 100 lagu.", 100.0, "lagu", BadgeIcon.Heart),
            BadgeDef("ai", 2, "Tanya AI", "Ajukan 10 pertanyaan ke Olyuno AI.", 10.0, "pertanyaan", BadgeIcon.Spark),
        )
    }
}
