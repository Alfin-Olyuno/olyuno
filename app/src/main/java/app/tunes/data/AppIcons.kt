package app.tunes.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.tunes.R

/**
 * Enam belas pilihan ikon Olyuno (Pengaturan > Tampilan > Ikon aplikasi). Tiap pilihan = satu `activity-alias`
 * (`app.tunes.[alias]`) dengan ikon adaptif sendiri, sekaligus membawa semua gambar logo yang tampil di dalam app,
 * supaya warna logo ikut ikon yang dipilih. Bawaan = ikon asli dan alias bawaan manifest.
 *
 * [label] juga kunci terjemahan (EnglishStrings.kt). [launcher] = ikon adaptif; [fg] dan [bg] sama dengan lapisan ikon
 * adaptif, dipakai juga untuk pratinjau di sheet. Gambar logo di dalam app: [logo] (Informasi, Tentang, watermark
 * Bagikan video; harus PNG karena dibaca BitmapFactory), [ring]/[play]/[bars] (animasi pembuka; selain Bawaan, [ring]
 * sudah berisi cakramnya supaya bar terbaca di latar putih), dan [dark] (warna teks "Olyuno" di animasi pembuka).
 */
enum class AppIcon(
    val alias: String,
    val label: String,
    val launcher: Int,
    val fg: Int,
    val bg: Long,
    val logo: Int,
    val ring: Int,
    val play: Int,
    val bars: List<Int>,
    val dark: Long,
) {
    Bawaan(
        "IconBiru", "Bawaan", R.mipmap.ic_launcher, R.drawable.ic_launcher_foreground, 0xFF000000,
        R.drawable.ic_olyuno_logo, R.drawable.ic_olyuno_ring_open, R.drawable.ic_olyuno_play_open,
        listOf(R.drawable.ic_olyuno_bar1_open, R.drawable.ic_olyuno_bar2_open, R.drawable.ic_olyuno_bar3_open), 0xFF000000,
    ),
    Kaca(
        "IconKaca", "Kaca", R.mipmap.ic_launcher_kaca, R.drawable.ic_launcher_fg_kaca, 0xFFE9EEF4,
        R.drawable.ic_olyuno_logo_kaca, R.drawable.ic_olyuno_ring_open_kaca, R.drawable.ic_olyuno_play_open_kaca,
        listOf(R.drawable.ic_olyuno_bar1_open_kaca, R.drawable.ic_olyuno_bar2_open_kaca, R.drawable.ic_olyuno_bar3_open_kaca), 0xFF22364B,
    ),
    Aurora(
        "IconAurora", "Aurora", R.mipmap.ic_launcher_aurora, R.drawable.ic_launcher_fg_aurora, 0xFF08202A,
        R.drawable.ic_olyuno_logo_aurora, R.drawable.ic_olyuno_ring_open_aurora, R.drawable.ic_olyuno_play_open_aurora,
        listOf(R.drawable.ic_olyuno_bar1_open_aurora, R.drawable.ic_olyuno_bar2_open_aurora, R.drawable.ic_olyuno_bar3_open_aurora), 0xFF08202A,
    ),
    Emas(
        "IconEmas", "Emas", R.mipmap.ic_launcher_emas, R.drawable.ic_launcher_fg_emas, 0xFF14110A,
        R.drawable.ic_olyuno_logo_emas, R.drawable.ic_olyuno_ring_open_emas, R.drawable.ic_olyuno_play_open_emas,
        listOf(R.drawable.ic_olyuno_bar1_open_emas, R.drawable.ic_olyuno_bar2_open_emas, R.drawable.ic_olyuno_bar3_open_emas), 0xFF14110A,
    ),
    Senja(
        "IconSenja", "Senja", R.mipmap.ic_launcher_senja, R.drawable.ic_launcher_fg_senja, 0xFF2A1024,
        R.drawable.ic_olyuno_logo_senja, R.drawable.ic_olyuno_ring_open_senja, R.drawable.ic_olyuno_play_open_senja,
        listOf(R.drawable.ic_olyuno_bar1_open_senja, R.drawable.ic_olyuno_bar2_open_senja, R.drawable.ic_olyuno_bar3_open_senja), 0xFF2A1024,
    ),
    Samudra(
        "IconSamudra", "Samudra", R.mipmap.ic_launcher_samudra, R.drawable.ic_launcher_fg_samudra, 0xFF06233A,
        R.drawable.ic_olyuno_logo_samudra, R.drawable.ic_olyuno_ring_open_samudra, R.drawable.ic_olyuno_play_open_samudra,
        listOf(R.drawable.ic_olyuno_bar1_open_samudra, R.drawable.ic_olyuno_bar2_open_samudra, R.drawable.ic_olyuno_bar3_open_samudra), 0xFF06233A,
    ),
    Rimba(
        "IconRimba", "Rimba", R.mipmap.ic_launcher_rimba, R.drawable.ic_launcher_fg_rimba, 0xFF0E2A1B,
        R.drawable.ic_olyuno_logo_rimba, R.drawable.ic_olyuno_ring_open_rimba, R.drawable.ic_olyuno_play_open_rimba,
        listOf(R.drawable.ic_olyuno_bar1_open_rimba, R.drawable.ic_olyuno_bar2_open_rimba, R.drawable.ic_olyuno_bar3_open_rimba), 0xFF0E2A1B,
    ),
    Bara(
        "IconBara", "Bara", R.mipmap.ic_launcher_bara, R.drawable.ic_launcher_fg_bara, 0xFF1A0A08,
        R.drawable.ic_olyuno_logo_bara, R.drawable.ic_olyuno_ring_open_bara, R.drawable.ic_olyuno_play_open_bara,
        listOf(R.drawable.ic_olyuno_bar1_open_bara, R.drawable.ic_olyuno_bar2_open_bara, R.drawable.ic_olyuno_bar3_open_bara), 0xFF1A0A08,
    ),
    Es(
        "IconEs", "Es", R.mipmap.ic_launcher_es, R.drawable.ic_launcher_fg_es, 0xFFEAF6FB,
        R.drawable.ic_olyuno_logo_es, R.drawable.ic_olyuno_ring_open_es, R.drawable.ic_olyuno_play_open_es,
        listOf(R.drawable.ic_olyuno_bar1_open_es, R.drawable.ic_olyuno_bar2_open_es, R.drawable.ic_olyuno_bar3_open_es), 0xFF0F3A57,
    ),
    Arang(
        "IconArang", "Arang", R.mipmap.ic_launcher_arang, R.drawable.ic_launcher_fg_arang, 0xFF141414,
        R.drawable.ic_olyuno_logo_arang, R.drawable.ic_olyuno_ring_open_arang, R.drawable.ic_olyuno_play_open_arang,
        listOf(R.drawable.ic_olyuno_bar1_open_arang, R.drawable.ic_olyuno_bar2_open_arang, R.drawable.ic_olyuno_bar3_open_arang), 0xFF141414,
    ),
    Pualam(
        "IconPualam", "Pualam", R.mipmap.ic_launcher_pualam, R.drawable.ic_launcher_fg_pualam, 0xFFF4F1EC,
        R.drawable.ic_olyuno_logo_pualam, R.drawable.ic_olyuno_ring_open_pualam, R.drawable.ic_olyuno_play_open_pualam,
        listOf(R.drawable.ic_olyuno_bar1_open_pualam, R.drawable.ic_olyuno_bar2_open_pualam, R.drawable.ic_olyuno_bar3_open_pualam), 0xFF3A342B,
    ),
    Nila(
        "IconNila", "Nila", R.mipmap.ic_launcher_nila, R.drawable.ic_launcher_fg_nila, 0xFF0F1235,
        R.drawable.ic_olyuno_logo_nila, R.drawable.ic_olyuno_ring_open_nila, R.drawable.ic_olyuno_play_open_nila,
        listOf(R.drawable.ic_olyuno_bar1_open_nila, R.drawable.ic_olyuno_bar2_open_nila, R.drawable.ic_olyuno_bar3_open_nila), 0xFF0F1235,
    ),
    Sakura(
        "IconSakura", "Sakura", R.mipmap.ic_launcher_sakura, R.drawable.ic_launcher_fg_sakura, 0xFFFCE9EF,
        R.drawable.ic_olyuno_logo_sakura, R.drawable.ic_olyuno_ring_open_sakura, R.drawable.ic_olyuno_play_open_sakura,
        listOf(R.drawable.ic_olyuno_bar1_open_sakura, R.drawable.ic_olyuno_bar2_open_sakura, R.drawable.ic_olyuno_bar3_open_sakura), 0xFF4A1F31,
    ),
    Pasir(
        "IconPasir", "Pasir", R.mipmap.ic_launcher_pasir, R.drawable.ic_launcher_fg_pasir, 0xFFEFE3D0,
        R.drawable.ic_olyuno_logo_pasir, R.drawable.ic_olyuno_ring_open_pasir, R.drawable.ic_olyuno_play_open_pasir,
        listOf(R.drawable.ic_olyuno_bar1_open_pasir, R.drawable.ic_olyuno_bar2_open_pasir, R.drawable.ic_olyuno_bar3_open_pasir), 0xFF4A2616,
    ),
    Tinta(
        "IconTinta", "Tinta", R.mipmap.ic_launcher_tinta, R.drawable.ic_launcher_fg_tinta, 0xFF0A0A0A,
        R.drawable.ic_olyuno_logo_tinta, R.drawable.ic_olyuno_ring_open_tinta, R.drawable.ic_olyuno_play_open_tinta,
        listOf(R.drawable.ic_olyuno_bar1_open_tinta, R.drawable.ic_olyuno_bar2_open_tinta, R.drawable.ic_olyuno_bar3_open_tinta), 0xFF0A0A0A,
    ),
    Kopi(
        "IconKopi", "Kopi", R.mipmap.ic_launcher_kopi, R.drawable.ic_launcher_fg_kopi, 0xFF1E140E,
        R.drawable.ic_olyuno_logo_kopi, R.drawable.ic_olyuno_ring_open_kopi, R.drawable.ic_olyuno_play_open_kopi,
        listOf(R.drawable.ic_olyuno_bar1_open_kopi, R.drawable.ic_olyuno_bar2_open_kopi, R.drawable.ic_olyuno_bar3_open_kopi), 0xFF1E140E,
    ),
}

object AppIcons {
    /** Ikon yang dipilih: dibaca menu Tampilan, sheet Ikon aplikasi, dan semua logo di dalam app (Informasi, Tentang, pembuka, watermark). */
    var selected by mutableStateOf(AppIcon.Bawaan)
        private set

    /** Ikon yang sudah terpasang di launcher. [selected] bisa lebih baru; [commit] menyamakannya. */
    private var applied = AppIcon.Bawaan

    /**
     * Alias lama (cadangan tersembunyi di manifest) dan ikon baru terdekatnya. Dipakai [migrate] supaya pengguna yang
     * masih memakai ikon lama tidak kehilangan ikon launcher.
     */
    private val legacy: Map<String, AppIcon> = mapOf(
        "IconUngu" to AppIcon.Nila,
        "IconPink" to AppIcon.Sakura,
        "IconMerah" to AppIcon.Bara,
        "IconOranye" to AppIcon.Senja,
        "IconKuning" to AppIcon.Emas,
        "IconHijau" to AppIcon.Rimba,
        "IconTosca" to AppIcon.Aurora,
        "IconIndigo" to AppIcon.Nila,
        "IconMono" to AppIcon.Arang,
        "IconTerangBiru" to AppIcon.Kaca,
        "IconTerangUngu" to AppIcon.Kaca,
        "IconTerangPink" to AppIcon.Sakura,
        "IconTerangOranye" to AppIcon.Pasir,
        "IconTerangHijau" to AppIcon.Es,
        "IconTerangMono" to AppIcon.Pualam,
        "IconSolidBiru" to AppIcon.Samudra,
        "IconSolidUngu" to AppIcon.Nila,
        "IconSolidMerah" to AppIcon.Bara,
        "IconSolidOranye" to AppIcon.Senja,
        "IconSolidHijau" to AppIcon.Rimba,
        "IconSolidHitam" to AppIcon.Tinta,
        "IconGarisBiru" to AppIcon.Samudra,
        "IconGarisPink" to AppIcon.Sakura,
        "IconGarisHijau" to AppIcon.Rimba,
        "IconGarisPutih" to AppIcon.Arang,
    )

    private fun component(ctx: Context, alias: String) = ComponentName(ctx.packageName, "app.tunes.$alias")

    private fun isActive(pm: PackageManager, ctx: Context, alias: String): Boolean {
        val state = pm.getComponentEnabledSetting(component(ctx, alias))
        // IconBiru (Bawaan) aktif lewat manifest selama belum pernah diubah, jadi statusnya DEFAULT dianggap aktif.
        return state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
            (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && alias == AppIcon.Bawaan.alias)
    }

    /** Panggil sekali saat app mulai (OlyunoApp.onCreate): pindahkan alias lama ke ikon baru, lalu samakan state dengan alias yang aktif. */
    fun init(ctx: Context) {
        migrate(ctx)
        val c = current(ctx)
        applied = c
        selected = c
    }

    /** Ikon yang sedang aktif di launcher: alias yang diaktifkan eksplisit, lalu alias lama (kalau belum sempat dipindah), kalau tidak ada Bawaan. */
    fun current(ctx: Context): AppIcon {
        val pm = ctx.packageManager
        return AppIcon.entries.firstOrNull {
            pm.getComponentEnabledSetting(component(ctx, it.alias)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } ?: legacy.entries.firstOrNull {
            pm.getComponentEnabledSetting(component(ctx, it.key)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        }?.value ?: AppIcon.Bawaan
    }

    /**
     * Migrasi: kalau salah satu alias lama masih aktif (pengguna dari versi sebelumnya), aktifkan ikon baru terdekat dulu
     * baru matikan alias lama, jadi launcher tidak pernah kehilangan pintu masuk app. Tidak melakukan apa-apa kalau tidak ada alias lama yang aktif.
     */
    private fun migrate(ctx: Context) {
        try {
            val pm = ctx.packageManager
            val old = legacy.entries.firstOrNull { isActive(pm, ctx, it.key) } ?: return
            switchAliases(ctx, old.value)
        } catch (e: Exception) {
            // Gagal: alias lama tetap aktif dan [current] tetap memetakannya ke ikon baru; dicoba lagi saat app dibuka berikutnya.
        }
    }

    /** Pilih ikon baru: logo di dalam app dan nilai di menu langsung berubah; ikon launcher baru berganti lewat [commit]. */
    fun choose(target: AppIcon) {
        selected = target
    }

    /**
     * Terapkan [selected] ke launcher (dipanggil saat sheet Ikon aplikasi ditutup, karena sebagian launcher menutup app
     * saat alias berganti). Mengembalikan null kalau tidak ada yang berubah, true kalau berhasil, false kalau gagal
     * (pilihan dikembalikan ke ikon yang terpasang).
     */
    fun commit(ctx: Context): Boolean? {
        val target = selected
        if (target == applied) return null
        return try {
            switchAliases(ctx, target)
            applied = target
            true
        } catch (e: Exception) {
            selected = applied
            false
        }
    }

    /**
     * Alias baru diaktifkan dulu baru yang lain dimatikan (hanya yang sedang aktif, supaya launcher memuat ulang
     * seperlunya). DONT_KILL_APP dipakai, tapi sebagian launcher tetap menutup app atau menghapus ikon di layar utama.
     */
    private fun switchAliases(ctx: Context, target: AppIcon) {
        val pm = ctx.packageManager
        pm.setComponentEnabledSetting(component(ctx, target.alias), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        (AppIcon.entries.map { it.alias } + legacy.keys).filter { it != target.alias }.forEach { alias ->
            if (isActive(pm, ctx, alias)) pm.setComponentEnabledSetting(component(ctx, alias), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }
}
