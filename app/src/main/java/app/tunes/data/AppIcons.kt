package app.tunes.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.tunes.R

/**
 * Tujuh warna logo Olyuno. Tiap warna membawa semua gambar logo di dalam app; ikon launcher dipilih lewat [AppIconVariant].
 * Biru = ikon asli dan alias bawaan.
 * [label] juga kunci terjemahan (EnglishStrings.kt).
 *
 * Selain ikon launcher, tiap warna membawa semua gambar logo Olyuno yang tampil di dalam app, supaya semuanya ikut
 * warna pilihan: [logo] (Informasi, Tentang, watermark Bagikan video), [ring]/[play]/[bars] + [dark] (animasi
 * pembuka), dan [launcher] (gambar cadangan widget).
 */
enum class AppIconColor(
    val alias: String,
    val label: String,
    val preview: Int,
    val logo: Int,
    val ring: Int,
    val play: Int,
    val bars: List<Int>,
    val launcher: Int,
    /** Warna latar ikon (cakram gelap di tengah logo); dipakai juga untuk teks "Olyuno" di animasi pembuka. */
    val dark: Long,
) {
    Biru(
        "IconBiru", "Biru", R.drawable.ic_icon_preview_biru, R.drawable.ic_olyuno_logo,
        R.drawable.ic_olyuno_ring_open, R.drawable.ic_olyuno_play_open,
        listOf(R.drawable.ic_olyuno_bar1_open, R.drawable.ic_olyuno_bar2_open, R.drawable.ic_olyuno_bar3_open),
        R.mipmap.ic_launcher, 0xFF010D2D,
    ),
    Ungu(
        "IconUngu", "Ungu", R.drawable.ic_icon_preview_ungu, R.drawable.ic_olyuno_logo_ungu,
        R.drawable.ic_olyuno_ring_open_ungu, R.drawable.ic_olyuno_play_open_ungu,
        listOf(R.drawable.ic_olyuno_bar1_open_ungu, R.drawable.ic_olyuno_bar2_open_ungu, R.drawable.ic_olyuno_bar3_open_ungu),
        R.mipmap.ic_launcher_ungu, 0xFF2C012D,
    ),
    Pink(
        "IconPink", "Pink", R.drawable.ic_icon_preview_pink, R.drawable.ic_olyuno_logo_pink,
        R.drawable.ic_olyuno_ring_open_pink, R.drawable.ic_olyuno_play_open_pink,
        listOf(R.drawable.ic_olyuno_bar1_open_pink, R.drawable.ic_olyuno_bar2_open_pink, R.drawable.ic_olyuno_bar3_open_pink),
        R.mipmap.ic_launcher_pink, 0xFF2D0106,
    ),
    Merah(
        "IconMerah", "Merah", R.drawable.ic_icon_preview_merah, R.drawable.ic_olyuno_logo_merah,
        R.drawable.ic_olyuno_ring_open_merah, R.drawable.ic_olyuno_play_open_merah,
        listOf(R.drawable.ic_olyuno_bar1_open_merah, R.drawable.ic_olyuno_bar2_open_merah, R.drawable.ic_olyuno_bar3_open_merah),
        R.mipmap.ic_launcher_merah, 0xFF2D1601,
    ),
    Oranye(
        "IconOranye", "Oranye", R.drawable.ic_icon_preview_oranye, R.drawable.ic_olyuno_logo_oranye,
        R.drawable.ic_olyuno_ring_open_oranye, R.drawable.ic_olyuno_play_open_oranye,
        listOf(R.drawable.ic_olyuno_bar1_open_oranye, R.drawable.ic_olyuno_bar2_open_oranye, R.drawable.ic_olyuno_bar3_open_oranye),
        R.mipmap.ic_launcher_oranye, 0xFF2D2801,
    ),
    Hijau(
        "IconHijau", "Hijau", R.drawable.ic_icon_preview_hijau, R.drawable.ic_olyuno_logo_hijau,
        R.drawable.ic_olyuno_ring_open_hijau, R.drawable.ic_olyuno_play_open_hijau,
        listOf(R.drawable.ic_olyuno_bar1_open_hijau, R.drawable.ic_olyuno_bar2_open_hijau, R.drawable.ic_olyuno_bar3_open_hijau),
        R.mipmap.ic_launcher_hijau, 0xFF012D28,
    ),
    Mono(
        "IconMono", "Mono", R.drawable.ic_icon_preview_mono, R.drawable.ic_olyuno_logo_mono,
        R.drawable.ic_olyuno_ring_open_mono, R.drawable.ic_olyuno_play_open_mono,
        listOf(R.drawable.ic_olyuno_bar1_open_mono, R.drawable.ic_olyuno_bar2_open_mono, R.drawable.ic_olyuno_bar3_open_mono),
        R.mipmap.ic_launcher_mono, 0xFF0A0A0A,
    ),
}


/** Gaya ikon launcher; urutannya = urutan bagian di sheet Ikon aplikasi. [label] juga kunci terjemahan. */
enum class IconGroup(val label: String) { Warna("Warna"), Terang("Terang"), Solid("Solid"), Garis("Garis") }

/**
 * Satu pilihan ikon launcher di sheet Ikon aplikasi. Tiap pilihan = satu `activity-alias` (`app.tunes.IconXxx`) dengan
 * ikon adaptif sendiri; tepat satu alias yang aktif. [base] = warna yang dipakai semua logo di dalam app (lihat
 * [AppIconColor]). [fg] dan [bg]/[bgEnd] sama dengan lapisan ikon adaptif, dipakai juga untuk pratinjau di sheet.
 */
enum class AppIconVariant(
    val alias: String,
    val group: IconGroup,
    val label: String,
    val base: AppIconColor,
    val launcher: Int,
    val fg: Int,
    val bg: Long,
    val bgEnd: Long? = null,
) {
    WarnaBiru("IconBiru", IconGroup.Warna, "Biru", AppIconColor.Biru, R.mipmap.ic_launcher, R.drawable.ic_launcher_foreground, AppIconColor.Biru.dark),
    WarnaUngu("IconUngu", IconGroup.Warna, "Ungu", AppIconColor.Ungu, R.mipmap.ic_launcher_ungu, R.drawable.ic_launcher_fg_ungu, AppIconColor.Ungu.dark),
    WarnaPink("IconPink", IconGroup.Warna, "Pink", AppIconColor.Pink, R.mipmap.ic_launcher_pink, R.drawable.ic_launcher_fg_pink, AppIconColor.Pink.dark),
    WarnaMerah("IconMerah", IconGroup.Warna, "Merah", AppIconColor.Merah, R.mipmap.ic_launcher_merah, R.drawable.ic_launcher_fg_merah, AppIconColor.Merah.dark),
    WarnaOranye("IconOranye", IconGroup.Warna, "Oranye", AppIconColor.Oranye, R.mipmap.ic_launcher_oranye, R.drawable.ic_launcher_fg_oranye, AppIconColor.Oranye.dark),
    WarnaKuning("IconKuning", IconGroup.Warna, "Kuning", AppIconColor.Oranye, R.mipmap.ic_launcher_kuning, R.drawable.ic_launcher_fg_kuning, 0xFF2A2200),
    WarnaHijau("IconHijau", IconGroup.Warna, "Hijau", AppIconColor.Hijau, R.mipmap.ic_launcher_hijau, R.drawable.ic_launcher_fg_hijau, AppIconColor.Hijau.dark),
    WarnaTosca("IconTosca", IconGroup.Warna, "Tosca", AppIconColor.Hijau, R.mipmap.ic_launcher_tosca, R.drawable.ic_launcher_fg_tosca, 0xFF012B2A),
    WarnaIndigo("IconIndigo", IconGroup.Warna, "Indigo", AppIconColor.Biru, R.mipmap.ic_launcher_indigo, R.drawable.ic_launcher_fg_indigo, 0xFF0B0E33),
    WarnaMono("IconMono", IconGroup.Warna, "Mono", AppIconColor.Mono, R.mipmap.ic_launcher_mono, R.drawable.ic_launcher_fg_mono, AppIconColor.Mono.dark),
    TerangBiru("IconTerangBiru", IconGroup.Terang, "Biru", AppIconColor.Biru, R.mipmap.ic_launcher_terang_biru, R.drawable.ic_launcher_fg_terang_biru, 0xFFEEF1F6),
    TerangUngu("IconTerangUngu", IconGroup.Terang, "Ungu", AppIconColor.Ungu, R.mipmap.ic_launcher_terang_ungu, R.drawable.ic_launcher_fg_terang_ungu, 0xFFEEF1F6),
    TerangPink("IconTerangPink", IconGroup.Terang, "Pink", AppIconColor.Pink, R.mipmap.ic_launcher_terang_pink, R.drawable.ic_launcher_fg_terang_pink, 0xFFEEF1F6),
    TerangOranye("IconTerangOranye", IconGroup.Terang, "Oranye", AppIconColor.Oranye, R.mipmap.ic_launcher_terang_oranye, R.drawable.ic_launcher_fg_terang_oranye, 0xFFEEF1F6),
    TerangHijau("IconTerangHijau", IconGroup.Terang, "Hijau", AppIconColor.Hijau, R.mipmap.ic_launcher_terang_hijau, R.drawable.ic_launcher_fg_terang_hijau, 0xFFEEF1F6),
    TerangMono("IconTerangMono", IconGroup.Terang, "Mono", AppIconColor.Mono, R.mipmap.ic_launcher_terang_mono, R.drawable.ic_launcher_fg_terang_mono, 0xFFEEF1F6),
    SolidBiru("IconSolidBiru", IconGroup.Solid, "Biru", AppIconColor.Biru, R.mipmap.ic_launcher_solid_biru, R.drawable.ic_launcher_fg_solid_biru, 0xFF3D8BFF, 0xFF1647D9),
    SolidUngu("IconSolidUngu", IconGroup.Solid, "Ungu", AppIconColor.Ungu, R.mipmap.ic_launcher_solid_ungu, R.drawable.ic_launcher_fg_solid_ungu, 0xFF9A6BFF, 0xFF5B21FF),
    SolidMerah("IconSolidMerah", IconGroup.Solid, "Merah", AppIconColor.Merah, R.mipmap.ic_launcher_solid_merah, R.drawable.ic_launcher_fg_solid_merah, 0xFFFF5A5A, 0xFFC81E1E),
    SolidOranye("IconSolidOranye", IconGroup.Solid, "Oranye", AppIconColor.Oranye, R.mipmap.ic_launcher_solid_oranye, R.drawable.ic_launcher_fg_solid_oranye, 0xFFFF9A3D, 0xFFE65A00),
    SolidHijau("IconSolidHijau", IconGroup.Solid, "Hijau", AppIconColor.Hijau, R.mipmap.ic_launcher_solid_hijau, R.drawable.ic_launcher_fg_solid_hijau, 0xFF2DD28F, 0xFF0A7F5A),
    SolidHitam("IconSolidHitam", IconGroup.Solid, "Hitam", AppIconColor.Mono, R.mipmap.ic_launcher_solid_hitam, R.drawable.ic_launcher_fg_solid_hitam, 0xFF2B2B30, 0xFF000000),
    GarisBiru("IconGarisBiru", IconGroup.Garis, "Biru", AppIconColor.Biru, R.mipmap.ic_launcher_garis_biru, R.drawable.ic_launcher_fg_garis_biru, 0xFF0B0C10),
    GarisPink("IconGarisPink", IconGroup.Garis, "Pink", AppIconColor.Pink, R.mipmap.ic_launcher_garis_pink, R.drawable.ic_launcher_fg_garis_pink, 0xFF0B0C10),
    GarisHijau("IconGarisHijau", IconGroup.Garis, "Hijau", AppIconColor.Hijau, R.mipmap.ic_launcher_garis_hijau, R.drawable.ic_launcher_fg_garis_hijau, 0xFF0B0C10),
    GarisPutih("IconGarisPutih", IconGroup.Garis, "Putih", AppIconColor.Mono, R.mipmap.ic_launcher_garis_putih, R.drawable.ic_launcher_fg_garis_putih, 0xFF0B0C10);
}

object AppIcons {
    /**
     * Warna logo di dalam app (Informasi, Tentang, animasi pembuka, watermark Bagikan video): ikut [variant].
     * Diisi dari alias yang aktif saat app mulai ([init]) dan diperbarui oleh [apply].
     */
    var selected by mutableStateOf(AppIconColor.Biru)
        private set

    /** Ikon launcher yang dipilih, sebagai state Compose (dibaca menu Tampilan dan sheet Ikon aplikasi). */
    var variant by mutableStateOf(AppIconVariant.WarnaBiru)
        private set

    /** Panggil sekali saat app mulai (OlyunoApp.onCreate): samakan state dengan alias launcher yang aktif. */
    fun init(ctx: Context) {
        val v = current(ctx)
        variant = v
        selected = v.base
    }

    private fun component(ctx: Context, v: AppIconVariant) = ComponentName(ctx.packageName, "app.tunes.${v.alias}")

    /** Ikon yang sedang aktif: alias yang diaktifkan eksplisit; kalau belum pernah diganti, Biru (bawaan manifest). */
    fun current(ctx: Context): AppIconVariant {
        val pm = ctx.packageManager
        return AppIconVariant.entries.firstOrNull {
            pm.getComponentEnabledSetting(component(ctx, it)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } ?: AppIconVariant.WarnaBiru
    }

    /**
     * Ganti ikon ke [target]. Alias baru diaktifkan dulu baru yang lain dimatikan, jadi launcher tidak pernah
     * kehilangan pintu masuk app. DONT_KILL_APP dipakai, tapi sebagian launcher tetap menutup app atau
     * menghapus ikon yang dipasang di layar utama. Mengembalikan false kalau gagal.
     */
    fun apply(ctx: Context, target: AppIconVariant): Boolean = try {
        val pm = ctx.packageManager
        pm.setComponentEnabledSetting(component(ctx, target), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        AppIconVariant.entries.filter { it != target }.forEach {
            pm.setComponentEnabledSetting(component(ctx, it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
        variant = target
        selected = target.base
        true
    } catch (e: Exception) {
        false
    }
}
