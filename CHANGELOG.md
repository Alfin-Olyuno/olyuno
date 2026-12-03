# Changelog Olyuno

Catatan semua perubahan, perbaikan, dan fitur baru Olyuno, dari yang terbaru ke yang lama.

Nomor versi di sini dan di nama zip = `versionName` APK di `app/build.gradle.kts` (sekarang **V1.0.3**). Tidak ada nomor versi lain.

---

Catatan singkat per build APK di GitHub (bukan Release) ada di `BUILD_NOTES.md`, terpisah dari file ini.

---

## Perbaikan: Salah ketik "Olyners" di pesan Selamat Datang

- Salam di pesan bawaan halaman Informasi tertulis "Halo, Olyners!"; kini "Halo, Olyuners!" (`InfoStore.kt`). Kunci terjemahan Inggris di `EnglishStrings.kt` ikut disamakan ("Hello, Olyuners!") supaya terjemahannya tetap muncul.
- Pesan yang dikirim dari server (Supabase) tidak ikut berubah; kalau ada yang masih salah ketik di sana, perbaiki di tabel pengumuman.

## Perbaikan: Dialog, sheet, dan bilah tidak lagi menyatu atau tembus teks

- **Penyebab teks hitam di dialog gelap** (mis. dialog Warna tampilan di tampilan Hitam): `IosDialog` tampil di jendela sendiri dan teks tanpa warna jatuh ke hitam bawaan, jadi menyatu dengan kartu gelap. Kini `IosDialog` menetapkan `LocalContentColor` ke `onSurface` tema, jadi semua judul, pilihan, dan baris info di semua dialog yang memakainya terbaca di Putih, Hitam, Ikuti sistem, dan Kustom.
- **Isi di belakang tidak lagi tembus**: dialog, bottom sheet, kartu sheet, dan menu titik tiga kini solid (`windowContainer()` di `GlassSurfaces.kt`; `glassMenuColor()` dan `sheetContainerColor()` memakainya). Menu bahasa di menu lirik dan dialog Preview Dynamic Island juga.
- **Bilah dan banner**: pemutar mini dan bilah tab dari 94% jadi 99% pekat (`BAR_GLASS_ALPHA`), banner pesan di atas layar dari 90% jadi 98%, dan pil status terjemahan dari 88% jadi 97%, supaya teks halaman di belakangnya tidak terlihat menembus.
- Kartu di dalam halaman (Beranda, Anda, Streak, Analisis lirik) tidak diubah.
- Perlu diperhatikan: belum diuji build di sini; cek dialog Warna tampilan di keempat warna tampilan, sheet pilihan, dan pemutar mini di atas daftar yang berteks.

## Perbaikan: Slider durasi tanpa bulatan dan membesar saat disentuh

- **Berlaku di semua slider durasi**: garis posisi di mini player, penggeser durasi di layar pemutar (portrait dan landscape), dan penggeser posisi di Bagikan video. Slider volume dan slider pengaturan lain tidak diubah.
- **Tanpa bulatan penanda**: gagang bulat dihapus (di mini player bulatan yang muncul saat digeser juga dihapus). Di layar pemutar dan Bagikan video gagangnya diganti elemen kosong berukuran 0, jadi area sentuh dan penjaga geser (`GuardedSlider`) tidak berubah.
- **Warna tetap mengikuti lagu/tema seperti sebelumnya**: mini player memakai warna utama, layar pemutar memakai warna tombol putar yang mengikuti sampul (`invertedIconColor()`) atau warna utama, Bagikan video memakai warna utama. Tidak ada warna hitam/putih tetap.
- **Membesar saat ditekan atau digeser**: garis mini player 2 dp menjadi 10 dp (sebelumnya 6 dp, hanya saat digeser, kini juga saat ditekan di garis); garis di layar pemutar dan Bagikan video 4 dp menjadi 12 dp. Perubahan tebal memakai spring halus.
- **Garis mini player tidak menempel ke sampul**: saat garis membesar (10 dp dari tepi atas), isi pil (sampul, judul, tombol) turun 5 dp dengan spring yang sama, lalu kembali saat dilepas. Sebelumnya garis menyentuh sampul yang mulai 10 dp dari atas. Status ditekan/digeser dikirim dari `MiniProgressLine` lewat `onActiveChange` ke `MiniPlayerBody`.
- `GuardedSlider` punya parameter baru `interactionSource` (opsional) supaya status ditekan/digeser bisa dibaca pemanggil.
- Perlu diperhatikan: belum diuji build di sini; cek di semua warna tampilan dan landscape.

## Perbaikan: Animasi love di mini player

- Penyebab pop saat buka halaman: `MiniLikeButton` memakai `collectAsState(initial = false)`, jadi status berubah false lalu true di tiap halaman baru dan terbaca sebagai "baru disukai". Kini nilai awal diambil dari memo status suka terakhir per lagu.
- `LikedIcon` punya parameter `settled`: perubahan status yang hanya karena data selesai dimuat tidak dianimasikan.
- Animasi: suka = mengecil lalu memantul halus, batal suka = tekan ringan tanpa pantulan, isi ikon bertukar dengan Crossfade 180 ms. Mati kalau animasi smooth dimatikan.
- Perlu diperhatikan: belum diuji build di sini; cek di mini player dan layar pemutar.

## Perbaikan: Error kompilasi build

- `NowPlayingScreen.kt` kurang import `collectIsDraggedAsState` (dipakai di `SeekSection`).
- `PlaylistMenuSheet.kt` kurang import `Modifier`.
- `ToggleRow`: parameter `ios` dipindah sebelum `onChange` supaya lambda di akhir tetap masuk ke `onChange` (sebelumnya masuk ke `ios` dan memecah `ShareVideoPage` dan `WidgetConfigActivity`). Pemanggil yang memakai `ios = true` kini menulis `onChange =` bernama.

## Perubahan: Sheet pilihan bergaya action sheet

Sheet/modal yang isinya memilih satu dari beberapa kini tampil sebagai dua kartu melayang, terinspirasi gaya action sheet iOS tapi dibedakan sedikit.

- **Komponen baru** `ChoiceActionSheet` (+ `ChoiceOption`, `ActionSheetFooterRow`) di `ActionSheet.kt`. Kartu atas: judul di tengah, keterangan kecil opsional, lalu pilihan dengan nama di tengah dan keterangan di bawahnya. Kartu bawah terpisah: tombol **Batal** tebal (menutup dengan animasi; ketuk di luar atau tarik ke bawah juga menutup). Latar sheet transparan, jarak 12 dp ke tepi layar dan 8 dp antarkartu, sudut 26 dp.
- **Bedanya dengan acuan**: pilihan aktif diberi latar abu-abu muda netral (arang 8% di sheet putih, putih 8% di sheet gelap; bukan warna aksen), nama tebal, dan lencana centang bulat abu-abu di kanan (acuan hanya centang polos). Hanya "Matikan timer" yang tetap berwarna utama karena itu aksi, bukan pilihan. Garis pemisah antarbaris sangat tipis.
- Warna kartu dan teks memakai `sheetContainerColor` / `sheetInk`, jadi ikut Warna tampilan seperti sheet lain.
- **Dipasang di**: Kualitas audio di Wi-Fi dan di Data (sebelumnya dialog; penjelasan tiap kualitas tetap), Urutkan, Timer tidur ("Matikan timer" jadi baris tebal berwarna di dasar kartu, status sisa waktu di bawah judul), Sumber lirik (baris "Lainnya" dengan panah di dasar kartu, melebar seperti sebelumnya), dan Batas cache audio di Penyimpanan (sebelumnya dialog).
- Tidak diubah: sheet menu titik tiga (lagu, playlist, antrean, pemutar, lirik) karena isinya aksi dengan ikon, bukan pilihan; dialog dengan kontrol tambahan (Kecepatan pemutaran dengan toggle Jaga nada, Warna tampilan dengan pemilih warna, dan dialog Dynamic Island).
- Perlu diperhatikan: belum diuji build di sini (tidak ada Android SDK); cek tampilan di mode Ikuti sistem (putih), Hitam, dan Kustom, serta di landscape.

## Perbaikan: Skeleton shimmer loading lebih tepat

Kerangka loading kini memakai ukuran, jumlah baris teks, dan jarak yang sama dengan komponen aslinya, jadi layar tidak melonjak atau bergeser saat isi muncul.

- **Teks**: `SkeletonText` (baru, `Shimmer.kt`) membuat tiap baris setinggi baris teks aslinya dengan gaya yang sama (`labelLarge`, `bodyLarge`, dst.), jadi tinggi kerangka ikut skala font pengguna. `skeletonLineHeight` dipakai untuk menghitung tinggi chip dan kartu streak.
- **Kartu lagu** (`SongCardSkeleton` / `SongCardRowSkeleton`, dipakai Beranda dan halaman Genre): lebar 140 dp, judul 2 baris + 1 baris keterangan (sebelumnya hanya 1 baris judul), jarak antarkartu 8 dp (sebelumnya 16/24 dp), tepi 12 dp. Baris kini `LazyRow` tanpa geser, jadi kartu di ujung layar terpotong seperti aslinya, tidak lagi menyempit.
- **Pilihan cepat**: dua kolom selebar kolom asli (88% layar, maks. 420 dp) dengan tepi 4 dp, jadi sampul sejajar dengan aslinya dan kolom kedua mengintip.
- **Mix untukmu**: kartu kini setinggi aslinya (judul + keterangan + padding bawah; sebelumnya kurang ±22 dp), dan baris tidak lagi menyempitkan kartu ketiga.
- **Mirip dengan / Andalanmu**: tiap avatar kini punya baris nama + baris keterangan (Andalanmu sebelumnya hanya satu baris), header setinggi `MixHeader`, deretan avatar tidak menyempit.
- **Streak**: tinggi mengikuti kartu asli dan sudut diubah dari 18 dp ke 24 dp.
- **Chip genre cepat**: tinggi chip = satu baris teks + 20 dp, lebar bervariasi, deretannya memenuhi lebar layar.
- **Grid Genre**: kerangka kini 3 baris seperti aslinya (sebelumnya 1 baris, sehingga bagian ini melonjak ±120 dp saat genre tampil).
- **Halaman Genre cepat (Mood)**: judul bagian dan kartu memakai ukuran asli; isi yang melebihi layar dipotong.
- **Daftar lagu**: judul dan artis memakai tinggi baris `bodyLarge` / `bodySmall`; jumlah baris bawaan 10 jadi 20 supaya layar tinggi terisi penuh (hanya baris yang terlihat yang digambar).
- **Lirik**: huruf 30sp, jarak 11 dp, tepi 24 dp seperti baris lirik asli, dengan beberapa baris yang turun ke baris kedua.
- Animasi kilau dan pengaturan Kilau memuat (Mati / Lembut / Kuat) tidak diubah.
- Perlu diperhatikan: belum diuji build di sini (tidak ada Android SDK); cek tampilan skeleton di Beranda, Genre, Pencarian, dan Lirik setelah build.

## Perbaikan: Halaman Informasi lebih rapi

- **Daftar**: pesan dipisah jadi bagian **Baru** (belum dibuka) dan **Sebelumnya**; tiap baris punya tanggal singkat di kanan (mis. "3 Des", English "Dec 3"), pesan yang sudah dibuka dipudarkan. Pesan bawaan (tanpa waktu dari server) tampil tanpa tanggal.
- **Isi pesan**: kotak ikon amplop besar dihapus, diganti tanggal lengkap kecil di atas judul. Ikon butir fitur lebih sesuai isi (ditambah Playlist dan Notifikasi/Pengumuman, label lain tetap ikon centang). Penutup "Dari Olyuno" diganti logo bulat "O" + "Olyuno" + "Dibuat di Indonesia".
- Latar halaman tidak diubah (tetap mengikuti Warna tampilan seperti halaman lain).
- `MenuGroup` punya parameter `top` (bawaan 16 dp, tidak mengubah halaman lain). Teks baru ditambahkan ke `EnglishStrings.kt`: "Baru", "Dibuat di Indonesia".

## Fitur: Tombol love di mini player

- Mini player punya tombol love (hati) di sebelah kiri tombol putar/jeda untuk menyukai atau batal menyukai lagu yang sedang diputar, tanpa membuka layar pemutar. Memakai `toggleLike` yang sama dengan layar pemutar, jadi lagu masuk ke Disukai dan ikut tersimpan di akun YouTube Music kalau sedang login.
- Ikon dan animasinya sama dengan di layar pemutar (`LikedIcon`). Kartu lagu tetangga saat mini player digeser hanya menyisakan ruang kosong di tempat tombol, supaya judul tidak melompat.
- Mini player yang mengecil menjadi satu titik tetap hanya punya tombol putar/jeda (tanpa love).

## Perbaikan: Judul lagu dan teks tombol/chip tebal

- **Judul lagu** kini tebal di semua tampilan: hitam di Putih dan Ikuti sistem terang, putih (warna bawaan) di Hitam, Kustom, dan Ikuti sistem gelap. Berlaku di baris lagu, kartu lagu di Beranda, Mood dan Pencarian, daftar Unduhan, dan mini player. Layar pemutar dan lirik tidak diubah karena warnanya mengikuti sampul lagu. Aturan di `Components.kt`: `isWhiteAppearance`, `songTitleColor`, `songTitleWeight`.
- **Teks tombol dan chip berisian** kini selalu tebal: hitam di isian putih/terang, putih di isian gelap (mis. tampilan Putih). Berlaku di chip terpilih Statistik, chip preset Equalizer terpilih, tombol Putar (Koleksi dan Playlist), Ekspor data & keluar, konfirmasi dialog playlist, Aktifkan di Pemutaran, dan Izinkan di Lagu di perangkat. Aturan di `Components.kt`: `isLightFill`, `lightFillInk`, `lightFillWeight`.
- Teks di luar tombol/chip dan judul lagu tidak diubah.

## Fitur: Notifikasi Pengumuman instan (push FCM)

- Saat pengumuman diterbitkan di Supabase, server mengirim push FCM prioritas tinggi ke semua perangkat. Pesan push hanya "bangun" tanpa isi; app langsung mengambil pengumuman dan memunculkan notifikasi lewat jalur yang sama dengan pekerja berkala (`checkAnnouncementsNow`), jadi aturan "tidak menampilkan yang lama" dan saklar Pengumuman tetap berlaku.
- App mendaftarkan token FCM ke tabel `device_tokens` (`AnnouncementPush.kt`, `PushRegistrar`) saat dibuka dan saat token berganti. Pemeriksaan tiap ~15 menit tetap ada sebagai cadangan.
- Server: tabel `device_tokens` + trigger `announcements_push` (pg_net) dan Edge Function `push-announcement` sudah terpasang di Supabase `olyuno-backend`; salinan di `supabase/push_announcements.sql` dan `supabase/functions/push-announcement`, status dan sisa langkah di `supabase/SETUP_PUSH.md`.
- Build: Firebase BoM 33.7.0 + `firebase-messaging`; plugin Google Services hanya dipasang kalau `app/google-services.json` ada, jadi build tanpa file itu tetap jalan (push belum aktif).
- `app/google-services.json` (project olyuno-music, klien `com.oyluno.app`) sudah dipasang, jadi FCM aktif di build ini. Tinggal secret `FIREBASE_SERVICE_ACCOUNT` di Supabase.
- Pendaftaran token lewat fungsi database `register_device_token` (RPC), bukan upsert langsung ke tabel: upsert dari anon butuh hak baca tabel sehingga token tidak pernah masuk. Anon tidak punya akses langsung ke `device_tokens`.
- Perlu diperhatikan: push belum jalan sebelum langkah server selesai dan langkah di `SETUP_PUSH.md` dikerjakan. HP yang app-nya "Paksa berhenti" tidak menerima push sampai app dibuka lagi.

## Perbaikan: Kartu Dynamic Island kecil lebih mudah ditutup

- Kartu kecil ditutup dengan sapuan cepat ke atas: syaratnya dilonggarkan dari jarak 20 dp dan kecepatan 900 dp/detik jadi 14 dp dan 500 dp/detik. Tidak sampai terlalu sensitif: sentuhan pelan atau sambil lalu tetap tidak menutup.
- Kartu besar tidak diubah (tetap 20 dp dan 900 dp/detik, sapuan pelan hanya mengecilkan), dan sapuan ke bawah di kartu kecil untuk membuka kartu besar juga tetap.

## Perbaikan: Notifikasi tidak telat

- **Pengingat streak** sekarang memakai alarm tepat waktu (`setExactAndAllowWhileIdle`), jadi berbunyi pas jam pilihan dan pas "Tunda 1 jam" habis, tidak lagi molor saat HP Doze. Izin `USE_EXACT_ALARM` (dan `SCHEDULE_EXACT_ALARM` untuk Android 12L ke bawah) ditambahkan; kalau izin tidak ada, jatuh ke alarm biasa. Alarm dipasang ulang saat izin alarm tepat berubah.
- **Rilis baru artis diikuti** dicek tiap ~1 jam (sebelumnya ~12 jam), dan tidak lagi menunggu baterai tidak lemah. Jadwal lama di HP yang sudah terpasang diganti (`ExistingPeriodicWorkPolicy.UPDATE`).
- Pengumuman tetap dicek tiap ~15 menit (batas terkecil WorkManager) dan langsung saat aplikasi dibuka. Yang benar-benar instan butuh push server (FCM), belum ada.

## Fitur: Menu titik tiga di tiap artis (Artis diikuti)

- Tiap baris di **Koleksi > Artis diikuti** punya tombol titik tiga di kanan. Isinya:
  - **Putar acak**: muat lagu artis lalu putar dalam urutan acak.
  - **Tambah ke antrean**: semua lagu artis masuk ke antrean, dengan pesan konfirmasi.
  - **Bagikan artis**: nama dan tautan YouTube Music lewat menu berbagi Android.
  - **Berhenti ikuti**: langsung unfollow (saat login ikut unsubscribe di akun YouTube Music).
- `EntityRow` punya slot `trailing` opsional (sebelum `onClick`, supaya pemanggil dengan lambda akhir tetap valid).

## Perbaikan: Daftar Playlist pintar lebih ringkas

- Baris di **Koleksi > Playlist pintar** sekarang hanya menampilkan ikon dan judul. Deskripsi dan jumlah lagu di bawah judul dihapus.
- Ikon **Favorit malam** diganti dari bulan-bintang bawaan jadi ikon sendiri: bulan sabit kecil dengan awan (vektor 24 × 24, `NightCloudIcon`).

## Perbaikan: Grid Genre tidak bolong

- Halaman Genre cepat (Gaming, Focus, dst.): jumlah item Lagu dan Playlist dibuat genap, jadi grid 2 baris tidak menyisakan kotak kosong di kolom terakhir. Satu item tetap tampil satu baris.
- Bagian **Lagu** dilengkapi dari hasil pencarian umum bila hasil "lagu saja" kurang dari 8, supaya tidak cuma 5 item.

## Fitur: Geser waktu lirik

- Menu lirik punya baris **Geser waktu lirik** dengan tombol − dan +, langkah 100 ms, rentang ±10 detik. Tahan tombol untuk menggeser terus.
- Tersimpan per lagu. Berlaku di tampilan lirik, ketuk baris untuk lompat, karaoke per kata, dan Bagikan video.
- Ikut di cadangan JSON. Saat impor, lagu yang sudah punya geseran di perangkat tidak ditimpa.

## Fitur: Urutkan daftar lagu

- Tombol **Urutkan** di sebelah Cari pada Terakhir dilihat, Disukai, Diunduh, Lagu perangkat, dan isi playlist saya.
- Pilihan: urutan asli halaman, judul A–Z, artis A–Z, paling sering diputar, durasi terpendek, durasi terpanjang. Diingat per halaman.
- Di playlist saya urutan hanya mengubah tampilan; Naikkan / Turunkan hanya aktif di urutan playlist asli.

## Fitur: Playlist pintar

- Menu baru **Koleksi > Playlist pintar**: Paling sering 30 hari terakhir (dari log putaran), Disukai yang lama tidak diputar (lebih dari 30 hari), dan Disukai yang belum pernah diputar.
- Dihitung dari riwayat putar dan Disukai di perangkat, tanpa jaringan. Batas waktu dihitung ulang tiap jam.
- Daftar tambahan: **Disukai 30 hari terakhir**, **Favorit pagi** (05.00–11.59), **Favorit malam** (18.00–04.59), dan **Diunduh, belum pernah diputar**.
- Favorit pagi / malam dihitung dari log putaran 90 hari terakhir menurut jam perangkat; lagu masuk setelah diputar minimal 2 kali di waktu itu (maks. 50 lagu).

## Fitur: Ikuti artis

- Halaman artis punya tombol **Ikuti / Mengikuti** di samping tombol Putar.
- **Sudah login YouTube Music**: Ikuti = subscribe sungguhan ke akun (innertube `subscription/subscribe`). Daftar diikuti disamakan dengan langganan akun saat halaman dibuka.
- **Belum login**: disimpan lokal di perangkat saja (tidak sinkron ke akun).
- Menu baru **Koleksi > Artis diikuti** menampilkan daftarnya.
- Saat login pertama di sebuah akun, artis yang diikuti secara lokal otomatis dikirim ke akun (lihat V1.0.3 > Ditambahkan).

---

## Cara pakai file ini

### 1. Catat setiap perubahan
Tiap ada perubahan kode, tulis satu baris di bagian versi yang paling atas (lihat bagian 2 untuk menentukan versinya), di kategori yang cocok.

| Kategori | Dipakai untuk |
| --- | --- |
| Ditambahkan | Fitur atau bagian baru |
| Diubah | Perilaku atau tampilan lama yang berubah |
| Diperbaiki | Bug yang sudah dibereskan |
| Dihapus | Fitur atau pengaturan yang dibuang |
| Perlu diperhatikan | Hal penting: perubahan database, ekspor/impor, pengaturan tersimpan, atau belum diuji |

Aturan penulisan:
- Satu baris = satu perubahan, bahasa sederhana, tulis dampaknya bagi pengguna.
- Sebut nama file dalam tanda kutip balik, misalnya `HomeScreen.kt`.
- Tulis teks UI persis seperti di aplikasi, misalnya "Dengarkan lagi".

### 2. Nama zip dan nomor versi
**Versi APK hanya diubah kalau pengguna memintanya secara langsung** (misalnya "naikkan ke 1.0.2" atau "ubah versi apk"). Tanpa permintaan itu, anggap versi **tidak dinaikkan**: `versionName` dan `versionCode` tetap, perubahan dicatat di bagian versi yang sedang berjalan, dan nama zip tetap. Fitur atau perbaikan sebesar apa pun tidak menjadi alasan untuk menaikkan versi sendiri.

**Versi APK dinaikkan** (`versionName` di `app/build.gradle.kts` diubah, misalnya 1.0.1 menjadi 1.0.2):
1. Buat bagian baru di paling atas dengan judul `V1.0.2 (tanggal)`.
2. Ubah nama zip menjadi `olyuno-V1.0.2.zip`.
3. Naikkan juga `versionCode`, supaya APK baru bisa menimpa yang lama.

**Versi APK tidak dinaikkan** (hanya perbaikan atau tambahan kecil di versi yang sama):
1. Jangan buat bagian versi baru. Tambahkan baris perubahan ke bagian versi yang sudah ada (misalnya `V1.0.1`).
2. Nama zip **tidak diubah**, tetap `olyuno-V1.0.1.zip`.
3. Jangan ubah `versionName` maupun `versionCode`.

Aturan singkat: nama zip dan judul versi di sini selalu sama dengan `versionName` APK. Jangan pernah memakai nomor yang tidak ada di APK.

### Template bagian versi
```markdown
## V1.0.2 (2026-12-01)

### Ditambahkan
- ...

### Diubah
- ...

### Diperbaiki
- ...

### Dihapus
- ...

### Perlu diperhatikan
- ...
```

---

## V1.0.3 (2026-11-29)

### Ditambahkan
- Notifikasi **Rilis baru artis yang diikuti**: tiap ~12 jam `player/ReleaseNotifier.kt` (`ReleaseWorker`, WorkManager) membuka halaman maksimal 30 artis yang diikuti lewat `newReleases()` (sama dengan bagian "Rilis baru" di Beranda) dan memberi notifikasi (maksimal 3 sekaligus) untuk album, single, atau EP tahun ini yang belum pernah dilihat. Rilisan yang sudah ada saat sebuah artis pertama kali dicek, atau saat saklar baru dinyalakan, hanya dicatat dan tidak diberi notifikasi, jadi tidak ada banjir notifikasi. Saklar di Pengaturan > Notifikasi, bagian "Pengumuman & rilis" (sebelumnya "Pengumuman"), bawaan nyala; data di `data/NotificationPrefsStore.kt` (`newReleases`), `MainViewModel.kt`, `ui/NotificationsPage.kt`, jadwal di `OlyunoApp.kt`, kanal baru `new_releases`, terjemahan English di `EnglishStrings.kt`. Ketuk notifikasi membuka Olyuno (belum langsung ke halaman album) dan memakai ikon `ic_notif_announce`. Belum diuji build dan belum dijalankan di perangkat: perlu dicek di HP (ikuti artis, nyalakan saklar, tunggu pemeriksaan atau picu lewat WorkManager, cek notifikasi muncul hanya untuk rilisan baru).
- Saklar **Simpan riwayat pencarian** di Pengaturan > Pemutaran > Privasi (bawaan nyala). Kalau dimatikan, kata kunci yang dicari tidak lagi disimpan (`data/SearchHistoryStore.kt`: `recording`, `setRecording`; `MainViewModel.kt`: `recordSearchHistory`); riwayat yang sudah ada tetap sampai dihapus dari Penyimpanan atau dari daftarnya. Memulihkan cadangan tetap menggabungkan riwayat pencarian. Belum diuji build di sini.
- Tombol **Atur ulang tampilan** di Pengaturan > Tampilan > Dynamic Island (bagian "Preview & atur ulang", dengan dialog konfirmasi). Mengembalikan gaya, warna (termasuk warna kustom), bentuk, sudut, opasitas, lebar kartu, ukuran teks, gaya dan tampil/sembunyi tombol, artis, judul, serta perilaku kartu (hanya saat diputar, sembunyi setelah dijeda, mengecil otomatis) ke bawaan. Saklar "Aktifkan Dynamic Island" tidak diubah. Kode di `data/IslandPrefsStore.kt` (`resetAppearance`), `MainViewModel.kt` (`resetIslandAppearance`), `ui/DynamicIslandPage.kt`. Belum diuji build di sini.
- Baris "Masuk dengan Google" di tab Anda (saat belum login) sekarang punya keterangan "Sinkronkan lagu disukai, riwayat, dan playlist dengan YouTube Music." `MenuItem` di `ui/AndaScreen.kt` menerima parameter `description` baru. Belum diuji build di sini.
- Notifikasi progres render Bagikan video sekarang punya tombol **Jeda** (di samping Batalkan). Setelah dijeda, judulnya jadi "Dijeda N%" dan tombolnya berubah jadi **Lanjutkan**, yang menyambung render dari potongan yang sudah jadi. Notifikasi "Dijeda" bisa digeser dan tidak lagi memegang foreground service (layanan berhenti, notifikasinya dipertahankan); Batalkan atau menutup halaman Bagikan video saat dijeda menghapusnya. Kode di `share/ShareExportManager.kt` (`resume`, `lastRequest`, `buildProgress`, `ExportService`, `ExportActionReceiver` dengan `ACTION_PAUSE` / `ACTION_RESUME`). Memakai string yang sudah ada ("Jeda", "Lanjutkan", "Dijeda"). Belum diuji build dan belum dijalankan di perangkat: perlu dicek di HP (Jeda, Lanjutkan, Batalkan dari notifikasi, dan sinkron dengan tombol di halamannya).
- Artis yang diikuti secara lokal (sebelum login) sekarang ikut terbawa saat login pertama ke akun YouTube Music, tidak lagi hilang ditimpa daftar langganan akun. Urutan di `MainViewModel.kt` (`migrateLocalFollows`, dipanggil dari `completeLogin` setelah cookie tersimpan): ambil daftar lokal, ambil langganan akun, kirim `setSubscribe` untuk tiap artis lokal yang belum ada di akun (cocok `browseId` atau nama tanpa beda huruf besar/kecil; `browseId` kosong di-resolve lewat `artistRef(nama)`; jeda 400 ms per permintaan), ambil ulang langganan akun, baru `replaceAll()`. Artis yang gagal (tidak ketemu / error) dilewati dan tetap ada di daftar lokal. Kalau sesi ditolak (`isAuthError`) atau jaringan putus, `replaceAll()` tidak dijalankan dan daftar lokal dibiarkan. `refreshFollowed()` ditahan selama migrasi berjalan. Penanda "sudah dimigrasi" disimpan per akun di `data/AccountStore.kt` (`followMigrated`, `markFollowMigrated`; file prefs `account_flags`, tidak terhapus saat keluar), jadi login berikutnya di akun yang sama tidak kirim ulang. Toast "N artis diikuti dikirim ke YouTube Music" (hanya kalau N > 0), terjemahan English di `EnglishStrings.kt`. Belum diuji build dan belum dijalankan di perangkat: perlu dicek di HP (ikuti beberapa artis tanpa login, login, cek langganan di YouTube Music; coba juga artis yang namanya tidak ketemu).
- Alat baru **song_credits** untuk Olyuno AI: kredit sebuah lagu dari MusicBrainz (pemain dan instrumennya, vokalis, penulis, produser, engineer, mixing, mastering). Dipakai untuk pertanyaan seperti "lagu X pakai instrumen apa" atau "siapa yang menulis lagu X". Kalau kreditnya tidak tercatat, hasilnya `found = false` dan AI diminta bilang datanya tidak ada. Lagu dicari dengan cara yang sama seperti `music_facts` (judul persis, bukan live/demo/remix) dan sampai 3 rekaman dicoba sampai ada yang punya kredit. Kode di `ai/AiTools.kt` (`songCredits`, `mbCredits`, `creditsOf`).
- `music_info` (Wikipedia) sekarang mengembalikan artikel yang lebih panjang (sampai 3000 karakter, termasuk bagian latar belakang, komposisi, produksi, dan personel; sebelumnya hanya paragraf pembuka 1200 karakter), dipotong sebelum Referensi / Pranala luar, supaya jawaban tentang sebuah lagu bisa lebih mendalam. Kode di `ai/AiTools.kt` (`wikiLookup`). Belum diuji build dan belum dijalankan di perangkat.
- Tombol "Bagikan video" sekarang juga otomatis menyimpan salinan videonya ke Galeri (Movies/Olyuno) setelah render selesai, lewat `ShareExportManager.kt`.
- Render **Bagikan video** sekarang bisa jalan di latar belakang. Pembuatan video dipegang `share/ShareExportManager.kt` (bukan halamannya), jadi tidak berhenti saat halaman ditutup atau aplikasi dikirim ke latar belakang. Selama render ada notifikasi progres dari Olyuno dengan tombol "Batalkan" (foreground service `ExportService`, tipe dataSync). Setelah selesai: kalau halamannya sedang terbuka, menu berbagi langsung muncul seperti biasa; kalau tidak, ada notifikasi "Video siap dibagikan" (ketuk untuk membuka menu berbagi) atau "Video selesai" untuk Simpan ke Galeri, dan notifikasi "Video gagal dibuat" kalau gagal. Saklar **Render video di latar belakang** ada di Pengaturan > Notifikasi (bagian "Bagikan video", bawaan nyala). Kalau dimatikan, tidak ada layanan dan tidak ada notifikasi, dan render berhenti saat halaman Bagikan video ditutup seperti sebelumnya. Hanya satu render yang berjalan sekali waktu. Kode: `share/ShareExportManager.kt` (baru, berisi manager, `ExportService`, `ExportActionReceiver`), `share/ShareVideoActions.kt` (baru, fungsi berbagi dan simpan dipindah dari `ShareVideoPage.kt`), `ui/ShareVideoPage.kt`, `data/NotificationPrefsStore.kt` (`renderVideo`), `ui/NotificationsPage.kt`, `MainViewModel.kt`, `OlyunoApp.kt`, `AndroidManifest.xml`, ikon `ic_notif_video.xml`, `EnglishStrings.kt`. Belum diuji build dan belum dijalankan di perangkat: perlu dicek di HP (render lanjut saat layar dikunci / pindah aplikasi, notifikasi progres, tombol Batalkan, notifikasi hasil, saklar di Notifikasi).
- Fitur **Bagikan video** di menu lirik (titik tiga > Bagikan). Baris "Bagikan lirik" di menu diganti "Bagikan" yang membuka sheet berisi **Bagikan musik** (tautan lagu, sama seperti sebelumnya), **Bagikan lirik** (teks lirik, sama seperti sebelumnya), dan **Bagikan video** yang membuka halaman baru. Halaman video berisi: pratinjau video lirik di atas (diputar bersama audio lagu yang sedang diputar, diulang di dalam rentang klip, lalu posisi lagu dikembalikan saat halaman ditutup), pilihan ukuran 9:16 / 1:1 / 4:5 / 16:9, **Durasi klip** (Penuh atau Kustom: penggeser rentang di atas gelombang lagu dengan pegangan kiri/kanan, minimal 5 detik, boleh sampai seluruh lagu; garis putih mengikuti pegangan kiri saat digeser), **Gaya latar** (Ikut lirik = sama dengan latar halaman lirik, Warna, Gradasi), Terjemahan lirik (hanya aktif kalau terjemahan lirik sedang menyala), Teks menyala per huruf, dan Sampul dan judul. Watermark logo Olyuno + tulisan "Olyuno" selalu tampil di kanan bawah. Tombol "Bagikan video" membuat MP4 (H.264 + AAC, 30 fps) lalu membuka menu berbagi; tombol unduh menyimpannya ke Galeri (Movies/Olyuno, Android 10 ke atas). Hanya untuk lagu dengan lirik tersinkron. Audio diambil dari cache pemutar / unduhan / jaringan lewat jalur yang sama dengan pemutar, dikodekan ulang ke AAC supaya format apa pun aman. Gambar tiap frame memakai satu penggambar yang sama untuk pratinjau dan hasil, jadi hasil video sama dengan pratinjau. Kode baru di `share/LyricFrameRenderer.kt`, `share/VideoExporter.kt`, `ui/ShareVideoPage.kt`, `ui/ShareSheet.kt`; perubahan di `NowPlayingScreen.kt`, `LyricsMenuSheet.kt`, `LyricsActions.kt` (`shareSongLink`), `EnglishStrings.kt`. Hasil file ada di `cacheDir/share/video/` (sudah tercakup `file_paths.xml`). Belum diuji build dan belum dijalankan di perangkat: perlu dicek di HP (pratinjau, ekspor di beberapa ukuran, audio ikut terdengar, Bagikan dan Simpan).
- Judul riwayat chat di halaman Olyuno AI sekarang dibuat otomatis oleh model Olyuno 1.0 setelah jawaban pertama selesai: singkat (2-5 kata, maksimal 36 karakter) dan jelas seperti judul obrolan di aplikasi AI lain, mis. "Makna lagu Snowman", bukan lagi potongan panjang dari pesan pertama. Selalu memakai Olyuno 1.0 walau model yang dipilih Olyuno 2.0. Perintah judul ditulis sebagai pesan pengguna lengkap dengan contoh (few-shot) karena Olyuno 1.0 sering mengabaikan perintah sistem dan malah menjawab pertanyaannya; keluaran yang bukan judul (lebih dari 6 kata / 40 karakter) ditolak, bukan dipotong, dan dicoba sekali lagi. Sebelum judulnya siap (atau kalau gagal dibuat), dipakai pesan pertama yang dipendekkan jadi 40 karakter dan akan dicoba lagi pada jawaban berikutnya. Obrolan lama ikut mendapat judul baru saat dilanjutkan. Penanda judul disimpan di kunci `titledV2`, jadi judul jelek dari uji awal (jawaban AI yang terpotong) ikut dibuat ulang. Kode di `LyricsAnalyzer.kt` (`chatTitle`), `MainViewModel.kt` (`maybeGenerateTitle`), `BedahHistoryStore.kt` (kolom `titled`). Belum diuji build di sini.

### Diubah
- Warna tampilan **Putih** dan **Ikuti sistem** (terang): latar jadi putih keabu-abuan lembut (EEEEEE), sedangkan kartu, menu, dialog, bilah bawah, dan sheet putih bersih. Diubah di `LightScheme` (`ui/theme/Theme.kt`) dan `ui/SheetStyle.kt`. Mode Hitam dan Kustom tidak berubah.
- Di halaman Bagikan video, tombol utama ("Membuat video %" / "Dijeda") sekarang yang menjeda dan melanjutkan render. Tombol ikon stop di sebelah kanannya sekarang membatalkan render sepenuhnya (berjalan atau sedang dijeda), membuang potongan sementara, dan tombol kembali jadi "Bagikan video" + unduh. Sebelumnya stop hanya menjeda. Kode di `ShareVideoPage.kt`. Belum diuji build di sini.
- Di halaman Bagikan video, teks "Ukuran video" diganti "Rasio". Ukuran video hasil sekarang memakai rasio persis 9:16, 1:1, 4:5, dan 16:9 di semua resolusi (mis. 9:16 = 486x864 / 720x1280 / 1080x1920, 4:5 = 480x600 / 720x900 / 1080x1350), tidak lagi dibulatkan ke kelipatan 16. Encoder dipilih yang benar-benar mendukung ukuran itu; kalau perangkat tidak mendukung, turun ke resolusi di bawahnya dengan rasio tetap sama. Kode di `LyricFrameRenderer.kt` (`sizeFor`), `VideoExporter.kt` (`pickEncoder`, `resolveSize`), `ShareVideoPage.kt`, `EnglishStrings.kt`. Belum diuji build dan belum dijalankan di perangkat.
- Unduhan lagu sekarang disimpan di `Android/data/app.tunes/files/downloads_cache` (bukan penyimpanan internal), lewat `MediaCaches.kt`. Unduhan lama dipindahkan otomatis.
- "Andalanmu" di Beranda sekarang menampilkan foto profil artis, bukan sampul lagu terakhir yang diputar dari artis itu. Foto diambil dari halaman artis YouTube Music (nama harus sama persis), disimpan di perangkat supaya tidak dicari ulang, dan sampai fotonya siap gambarnya kosong dulu. Kalau halaman artisnya tidak ketemu, dipakai sampul lagu seperti sebelumnya. Kartu artis yang diketuk juga membawa foto itu ke halaman artis. Halaman Statistik tidak berubah. Kode di `MainViewModel.kt` (`anchorArtists`), `data/ArtistPhotoStore.kt` (baru), `innertube/Browse.kt` (`artistPhoto`), `OlyunoApp.kt`, `ui/HomeScreen.kt`. Belum diuji build di sini.
- Di halaman Bagikan video, baris Terjemahan lirik sekarang selalu tampil sebagai toggle. Kalau terjemahan lirik belum nyala, toggle abu-abu, mati, dan tidak bisa diketuk, dengan petunjuk "Nyalakan Terjemahkan lirik di menu lirik dulu" di bawahnya. Teks "Bagikan musik" di sheet Bagikan diganti "Bagikan lagu". Kode di `ShareVideoPage.kt`, `LyricsMenuSheet.kt` (`DisabledToggleRow`), `ShareSheet.kt`, `EnglishStrings.kt`. Belum diuji build di sini.
- Judul riwayat chat di halaman Olyuno AI sekarang dibuat langsung setelah pesan pertama dikirim (paralel dengan jawaban Olyuno), bukan sesudah jawaban selesai. Bahasa judul mengikuti bahasa pesan pertama, dan kalau bahasanya tidak jelas dipakai Inggris (perintah judul di `LyricsAnalyzer.kt` kini berbahasa Inggris dengan contoh Inggris dan Indonesia). Kalau pembuatan judul gagal, judulnya tetap "Obrolan baru" (disimpan kosong dan ditampilkan lewat `t()`, jadi jadi "New chat" saat aplikasi berbahasa Inggris) dan tidak dicoba lagi pada jawaban berikutnya. Kode di `MainViewModel.kt` (`sendMessage`, `generateTitle`, `fallbackTitle`). Menggantikan cara lama yang disebut di bagian "Ditambahkan" di atas (judul setelah jawaban pertama, judul sementara dari pesan pertama, dicoba ulang di jawaban berikutnya). Obrolan lama yang judulnya belum dibuat model tidak lagi mendapat judul baru saat dilanjutkan. Belum diuji build di sini.
- Versi APK dinaikkan ke 1.0.3 (`versionName`) dan `versionCode` dari 1 ke 2 di `app/build.gradle.kts`, supaya APK baru bisa menimpa yang lama. User-Agent permintaan lirik di `LyricsRepository.kt` ikut menjadi `Olyuno/1.0.3`. Nama zip: `olyuno-V1.0.3.zip`.
- Teks Olyuno AI di halaman Tentang (`AboutPage.kt`, terjemahan di `EnglishStrings.kt`) dan panduan aplikasi untuk Olyuno AI (`LyricsAnalyzer.kt`) dibuat lebih umum: tidak lagi menyebut model lokal, server lokal, atau model buatan sendiri. Sebutan Gemini/Google dan pernyataan bahwa data dikirim ke server Olyuno dan ke Google tetap ada.

### Diperbaiki
- Build gagal karena import yang kurang: `getValue` dan `setValue` di `AndaScreen.kt`, ikon `Person` di `LibraryScreen.kt`.
- Kartu **Disukai** di Beranda > Mix untukmu kembali bergradien ungu ke pink (`MixLikedCard` di `HomeScreen.kt`), tidak lagi kotak abu-abu polos.
- Halaman **Bagikan video**: tombol, pilihan, dan penggeser memakai warna aksen lagu seperti pemutar, tidak lagi hitam. `ShareVideoPage` dibungkus skema warna pemutar di `NowPlayingScreen.kt`.
- Splash Olyuno tidak lagi terlihat dobel di Android 12 ke atas: ikon splash sistem dikosongkan dan latar jendela dibuat putih, jadi yang tampil hanya animasi logo `LaunchSplash`. Kode di `res/values-v31/themes.xml`, `res/values-night-v31/themes.xml`, `res/drawable/splash_empty.xml` (baru). Belum diuji di perangkat.
- Build gagal di `MainViewModel.kt` ("Unresolved reference 'tunes'") karena `app` tertutup parameter konstruktor; sekarang memakai `import app.tunes.data.ArtistPhotoStore`.
- Build gagal di `ShareExportManager.kt` karena `conflate()` pada StateFlow sudah dilarang (error); dihapus karena StateFlow memang sudah menggabung nilai.
- Progres render Bagikan video tidak lagi melompat ke 10% lalu turun ke 5% saat dimulai atau dilanjutkan setelah dijeda. Sekarang mulai dari 0% selama audio disiapkan, dan angkanya tidak pernah turun dalam satu render. Kode di `VideoExporter.kt` (`progress`), `ShareExportManager.kt`. Belum diuji build di sini.

### Dihapus
- Bagian **Pemutaran > Kontrol musik** dihapus dari halaman Pengaturan > Notifikasi (`ui/NotificationsPage.kt`). Notifikasi kontrol musik saat lagu diputar tidak diubah.

### Perlu diperhatikan
- Warna tema terang, warna tombol Bagikan video, dan gradien kartu Disukai belum diuji build di sini. Warna ungu (7C4DFF) dan pink (FF4F9A) kartu Disukai ditebak dari komentar di kode, bukan dari versi lamanya.
- Tidak ada perubahan fitur di versi ini selain nomor versi. Belum diuji build di sini.

## V1.0.2 (2026-11-26)

### Ditambahkan
- Kartu "Olyuno AI" di Beranda, di bawah deretan genre dan di atas "Lanjutkan". Judul + panah membuka Olyuno AI dengan obrolan kosong. Di bawahnya ada chip saran yang bisa digeser: saran menurut jam (pagi/siang/sore/malam, sama dengan sapaan), "Mirip lagu terakhir" dan "Makna lagu terakhir" (hanya kalau sudah ada riwayat putar), dan "Buatkan playlist". Mengetuk chip membuka obrolan baru yang langsung mengirim pertanyaannya; ketukan ganda cepat tidak membuat obrolan kedua. Teks saran ikut bahasa aplikasi (terjemahan English ditambahkan). Kode di `HomeScreen.kt` (`AiHomeCard`), `OlyunoRoot.kt`, `EnglishStrings.kt`. Belum diuji build di sini: perlu dicek di perangkat.
- Model AI buatan sendiri **Olyuno 1.0** di pilihan model Olyuno AI (kanan atas). Berjalan di server Olyuno sendiri (hasil fine-tune), dan kalau server itu tidak tersedia, permintaan otomatis dialihkan ke Gemini tanpa perlu berbuat apa-apa. Kode di `AiPrefsStore.kt`.
- Pengumuman di halaman Informasi. Pengumuman yang dikirim dari aplikasi admin (tab "Pengumuman") muncul di daftar Informasi, terbaru di atas, dengan titik "belum dibaca" dan ikut hitungan badge. Daftar diambil dari server saat aplikasi dibuka dan saat halaman Informasi dibuka, disimpan di cache supaya tetap tampil saat offline, dan pesan "Selamat Datang" tetap ada di bawahnya. Kalau bahasa aplikasi English, yang tampil versi terjemahannya; kalau terjemahan tidak ada, tampil teks Indonesia. Kode di `InfoStore.kt`, `InfoPage.kt`, `OlyunoRoot.kt`, `MainViewModel.kt`.
- Notifikasi pengumuman. Saat kamu mengirim pengumuman dari aplikasi admin, pengguna Olyuno mendapat notifikasi "Pengumuman" (judul + cuplikan isi); diketuk membuka halaman Informasi. Tanpa Firebase: `AnnouncementWorker` (WorkManager) memeriksa server tiap sekitar 15 menit, jadi notifikasi bisa terlambat beberapa menit (lebih lama kalau HP hemat daya). Tidak muncul kalau aplikasi sedang terbuka (titik "belum dibaca" sudah terlihat), dan pengumuman lama tidak dimunculkan saat pertama kali. Kode di `AnnouncementNotifier.kt`, `InfoStore.kt` (`takeUnnotified`), `OlyunoApp.kt`, `MainActivity.kt`, `OlyunoRoot.kt`, ikon `ic_notif_announce.xml`. Dependensi baru: `androidx.work:work-runtime-ktx` 2.9.1.
- Saklar "Pengumuman baru" di Pengaturan > Notifikasi (bagian "Pengumuman", bawaan nyala) untuk mematikan notifikasi pengumuman. Terjemahan English ditambahkan di `EnglishStrings.kt`.
- Terjemahan bahasa Inggris "Ketuk mikrofon" ("Tap the microphone") di `EnglishStrings.kt`.
- Bagian "Rilis baru" di Beranda, di bawah "Andalanmu" dan di atas "Mirip dengan". Isinya album, single, dan EP tahun ini (Januari-Februari: sejak tahun lalu) dari 8 artis yang paling sering kamu putar, diambil dari halaman artis YouTube Music. Terbaru di depan, maksimal 3 rilisan per artis dan 16 kartu. Ketuk kartu membuka halaman albumnya. Memakai skeleton shimmer saat memuat, dan disembunyikan kalau belum ada riwayat putar atau tidak ada rilisan baru. Ikut dimuat ulang oleh tombol muat ulang Beranda. Terjemahan "New releases" ditambahkan di `EnglishStrings.kt`.
- Bagian "Dengarkan lagi" di Beranda, tepat di bawah "Paling sering diputar". Isinya lagu yang pernah diputar minimal 2 kali tapi terakhir diputar lebih dari 14 hari lalu, paling sering diputar di depan, maksimal 30 lagu. Lagu yang sudah tampil di "Paling sering diputar" tidak diulang. Disembunyikan kalau tidak ada yang memenuhi syarat.
- Terjemahan bahasa Inggris "Listen again" untuk "Dengarkan lagi" di `EnglishStrings.kt`.

### Diperbaiki
- Olyuno AI: alat baca lirik tidak lagi memaksa nama artis (opsional), sehingga AI tidak perlu menebak artis dan salah menyebut artis lagu saat ditanya makna lagu.
- Olyuno AI: saat membaca lirik, lagu yang dipilih sekarang harus cocok dengan artis yang diminta. Sebelumnya, kalau judul ditulis berbeda (mis. "Playdate" vs "Play Date"), aplikasi bisa mengambil lagu artis lain (mis. "Playdates Song" CoComelon) dan AI menjelaskan lagu yang salah. Sekarang lagu dari hasil pencarian sebelumnya dipakai lebih dulu, judul dibandingkan tanpa spasi/tanda baca, dan kalau tidak ada yang cocok, alat mengembalikan "lagu tidak ditemukan". Kode di `AiTools.kt` (`resolveSong`, `recall`).
- Notifikasi pengumuman dari aplikasi admin sering tidak muncul. Penyebab: saat Olyuno dibuka (dan saat halaman Informasi dibuka) pengumuman baru langsung ditandai "sudah ditangani" tanpa notifikasi, jadi pekerja latar belakang (~15 menit sekali) tidak punya apa-apa lagi untuk diberitahukan; notifikasi juga sengaja ditahan selama aplikasi terbuka. Sekarang pengumuman baru diperiksa tiap menit selama Olyuno tampil dan langsung muncul sebagai notifikasi, saat membuka Olyuno pengumuman yang belum diberi notifikasi ikut dimunculkan, dan pekerja latar belakang tidak lagi menahannya saat aplikasi terbuka. Membuka halaman Informasi tetap hanya menandai (tanpa notifikasi). Kode di `MainViewModel.kt` (`refreshInfo`), `OlyunoRoot.kt`, `AnnouncementNotifier.kt`.
- Kanal notifikasi "Pengumuman" dinaikkan ke kepentingan tinggi (kanal baru `announcements_v2`, kanal lama dihapus) supaya muncul sebagai pop-up, bukan hanya ikon di bilah status.
- Indikator "Mencari lagu" / "Mencari playlist" / "Mencari artis" / "Mencari album" di Tanya AI tidak lagi muncul hanya karena pertanyaan memuat kata seperti "lagu" atau "makna". Indikator kini hanya tampil saat Olyuno benar-benar menjalankan alat, dengan nama kegiatan yang sesuai (mis. "Membaca lirik", "Mencari lagu dari lirik"), dan padam begitu alat selesai. Indikator tebakan di samping "Ringkasan" juga dihapus. Kode di `LyricsAnalysisPage.kt`, `LyricsAnalyzer.kt`.

### Diubah
- Halaman Olyuno AI: kolom "Tanya Olyuno" di bawah sekarang dibatasi garis melengkung tipis (warna outline tema, sudut 28dp) supaya area isi pesan terlihat jelas. Kode di `LyricsAnalysisPage.kt` (`AskBar`).
- "Olyuno AI" dipindah dari menu titik tiga di layar lirik ke menu titik tiga "Sedang diputar" (sheet Pemutaran), tepat di bawah "Tambah ke playlist". Menu lirik tidak lagi punya baris Olyuno AI. Kode di `LyricsMenuSheet.kt`, `PlayerMenuSheet.kt`, `NowPlayingScreen.kt`.
- Deskripsi model Olyuno AI diperjelas supaya tidak salah paham: Olyuno 1.0 = model buatan Olyuno sendiri yang berjalan lokal di server Olyuno (Gemini hanya sebagai cadangan kalau server mati), Olyuno 2.0 = bukan buatan Olyuno sendiri, memakai Gemini dari Google. Pernyataan data dikirim ke Google dipertegas: hanya saat memakai Olyuno 2.0 atau saat dialihkan. Kode di `AboutPage.kt`, `EnglishStrings.kt`, `LyricsAnalyzer.kt`.
- Nama model **Olyuno 3.5** diganti menjadi **Olyuno 2.0** di pilihan model Olyuno AI (kanan atas), teks halaman Tentang (dan terjemahan English), serta panduan aplikasi di `LyricsAnalyzer.kt`. ID model Gemini (`gemini-3.5-flash`) tidak berubah. Kunci penyimpanan internal tetap `Olyuno35`, jadi pengguna yang sebelumnya memilih model ini tetap memakainya. Kode di `AiPrefsStore.kt`, `AboutPage.kt`, `EnglishStrings.kt`, `LyricsAnalyzer.kt`.
- Teks Olyuno AI di halaman Tentang (dan terjemahan English) diperbarui: menjelaskan dua model dan bahwa data dikirim ke server Olyuno, serta ke Google hanya bila memakai Olyuno 3.5 atau saat dialihkan. Panduan aplikasi untuk Olyuno AI di `LyricsAnalyzer.kt` ikut disesuaikan. Kode di `AboutPage.kt`, `EnglishStrings.kt`.
- Model bawaan Olyuno AI sekarang **Olyuno 1.0**. Pilihan model tinggal dua: Olyuno 1.0 dan Olyuno 3.5. Pengguna yang sebelumnya memilih Olyuno 3.5 tetap memakai 3.5; yang sebelumnya memilih 3.8 atau 4 pindah ke Olyuno 1.0. Kode di `AiPrefsStore.kt`.
- Tanya AI (Olyuno AI): setiap pertanyaan tentang lagu, artis, album, playlist, atau lirik sekarang diarahkan agar dijawab setelah Olyuno memakai alat (mis. "apa arti lagu Snowman" membaca liriknya dulu lewat alat lirik), bukan dari ingatan. Alat yang dipakai dipilih sendiri oleh Olyuno. Pertanyaan umum yang tidak soal musik tetap dijawab langsung. Kode di `LyricsAnalyzer.kt` (`SYSTEM_TOOLS`).
- Halaman Cari lagu (`SongFinderPage.kt`): teks "Cari lagu" yang besar di tengah dihapus, dan teks kecil "Ketuk mikrofon, lalu nyanyikan atau ucapkan lirik lagunya" diganti "Ketuk mikrofon" dengan ukuran dan posisi teks "Cari lagu" tadi. Saat mendengarkan, teks di posisi itu menjadi "Mendengarkan…" dan teks "Ketuk lagi kalau sudah selesai" dihapus (teks kecil di bawahnya hanya muncul untuk hasil suara sementara atau petunjuk coba lagi). Judul "Cari lagu" di bar atas tidak berubah.
- Halaman Cari lagu: tiga tombol bahasa suara (Otomatis, Indonesia, English) digabung menjadi satu tombol "Otomatis >" di bawah teks "Ketuk mikrofon". Diketuk membuka dropdown berisi tiga pilihan dengan centang di yang aktif. Pilihan tetap tersimpan antar-sesi, dan tombol yang sama dipakai di tampilan hasil.
- "Mirip dengan [artis]" di Beranda sekarang menampilkan skeleton shimmer (header + deretan avatar bulat) selama memuat, sebelumnya kosong sampai datanya siap. Ukurannya sama dengan tampilan asli sehingga tidak ada loncatan layout, dan mengikuti pengaturan "Kilau memuat" di Tema.
- Nama zip dan nomor versi di changelog disamakan dengan versi APK (V1.0.2).
- Versi APK (`versionName`) dinaikkan ke 1.0.2 di `app/build.gradle.kts`; `versionCode` tetap 1.
- Kategori notifikasi "Pengumuman" sekarang dibuat sejak aplikasi dibuka (`AnnouncementNotifier.kt`), jadi langsung terlihat di pengaturan notifikasi sistem, tidak menunggu pengumuman pertama.

### Dihapus
- Pilihan model Olyuno 3.8 dan Olyuno 4 dari Olyuno AI.

### Perlu diperhatikan
- Id model `olyuno-1.0` harus ada di `app_settings.allowed_models` dan `app_settings.local_llm_models`, dan edge function `ai-proxy` v7 (cadangan `olyuno-1.0` ke `gemini-3.5-flash`). Sudah dipasang di server. Olyuno 3.5 sekarang murni Gemini (tidak lagi lewat server lokal).
- Tanda tangan APK diganti ke keystore tetap yang baru (disimpan di GitHub Secrets repo Olyuno dan Olyuno Admin). Build sebelumnya memakai debug key sementara yang berubah di setiap build. Karena itu pemasangan V1.0.2 pertama kali **harus menghapus Olyuno lama dulu** (cadangkan data lewat ekspor), dan sesudahnya update berikutnya bisa langsung menimpa tanpa hapus. File keystore dan kata sandinya wajib disimpan: kalau hilang, update tanpa hapus tidak mungkin lagi.
- Pengumuman memakai tabel `announcements` di Supabase (kolom terjemahan `title_en`, `preview_en`, `blocks_en` ditambahkan) dan edge function `admin-api` v2 (aksi `announce_send`, `announce_list`, `announce_delete`). Aplikasi admin terpisah dan perlu dipasang ulang untuk tab "Pengumuman" (kolom Judul, kosong = "Pengumuman"; edge function `admin-api` sekarang v3). Terjemahan English dibuat otomatis lewat Gemini saat pengumuman dikirim; kalau gagal, pengumuman tetap terkirim tanpa English.
- Tidak ada perubahan skema database: "Dengarkan lagi" hanya menambah query baru (`replayPool`) di `Database.kt`, jadi data lama aman dan tidak perlu migrasi.
- Batas "Dengarkan lagi" bisa diatur lewat `REPLAY_MIN_COUNT` (minimal putaran) dan `REPLAY_GAP_DAYS` (hari tidak diputar) di `Database.kt`.
- "Rilis baru" hanya memakai tahun rilis dari YouTube Music (tanggal lengkap tidak tersedia di halaman artis), jadi urutannya per tahun, lalu menurut artis yang lebih sering diputar. Kartu yang tidak punya tahun dilewati. Batas jumlah artis, kartu, dan rilisan per artis ada di `NEW_RELEASE_ARTISTS`, `MAX_NEW_RELEASES` (`MainViewModel.kt`) dan `MAX_NEW_RELEASES_PER_ARTIST` (`Browse.kt`).
- Belum diuji build di perangkat saat catatan ini ditulis.
