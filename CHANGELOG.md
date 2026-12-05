# Changelog Olyuno

Catatan semua perubahan, perbaikan, dan fitur baru Olyuno, dari yang terbaru ke yang lama.

Nomor versi di sini dan di nama zip = `versionName` APK di `app/build.gradle.kts` (sekarang **V1.1.0**). Tidak ada nomor versi lain.

---

Catatan singkat per build APK di GitHub (bukan Release) ada di `BUILD_NOTES.md`, terpisah dari file ini.

---

## V1.1.0 (2026-12-06)

Rilis besar. Versi APK dinaikkan ke 1.1.0 (`versionName`) dan `versionCode` dari 2 ke 3 di `app/build.gradle.kts`; User-Agent lirik di `LyricsRepository.kt` ikut `Olyuno/1.1.0`. Nama zip: `olyuno-V1.1.0.zip`.

### Penambahan: akun TikTok pembuat di halaman Tentang
- Kartu Pembuat di halaman Tentang kini punya baris "TikTok" (`@pinzz1018`) di bawah PINZZ, dipisah garis tipis, bergaya sama dengan baris Info teknis, dengan panah di kanan. Diketuk membuka https://www.tiktok.com/@pinzz1018 (aplikasi TikTok kalau terpasang, kalau tidak browser; tidak crash kalau keduanya tidak ada).
- Ikon TikTok dibuat sebagai vektor sendiri (`TikTokIcon`), mengikuti warna lencana menu.
- File: `ui/AboutPage.kt`, `ui/TikTokIcon.kt` (baru). Nama zip: `olyuno-V1_1_0-r13.zip`.
- Catatan: belum dibuild dan diuji di perangkat. Cek: baris dan ikon rapi di tema Terang, Gelap, dan Hitam; ketuk membuka TikTok atau browser.

### Perbaikan: kalimat penutup pemberitahuan Unduh resmi memakai nama PINZZ
- Kalimat penutup kini "...itu bukan dari PINZZ." (sebelumnya "pembuatnya"), Indonesia dan Inggris. Hanya teks.
- File: `ui/OlyunoRoot.kt`, `i18n/EnglishStrings.kt`. Nama zip: `olyuno-V1_1_0-r12.zip`.

### Perbaikan: kata "kami" di pemberitahuan Unduh resmi diganti "pembuatnya"
- Olyuno dikembangkan satu orang, jadi kalimat penutup kini "...itu bukan dari pembuatnya." (Indonesia dan Inggris). Hanya teks.
- File: `ui/OlyunoRoot.kt`, `i18n/EnglishStrings.kt`. Nama zip: `olyuno-V1_1_0-r11.zip`.

### Penambahan: pemberitahuan "Unduh resmi dan gratis" saat pertama kali dibuka
- Saat Olyuno dibuka pertama kali (setelah splash), muncul dialog gaya iOS yang ringkas: Olyuno gratis, hanya dibagikan lewat olyuno.my.id, dan kalau didapat dari tempat lain atau berbayar itu bukan dari pembuatnya. Tombol: Buka situs resmi (membuka olyuno.my.id) dan Mengerti. Muncul sekali saja; menutup lewat tombol, ketuk di luar, atau Kembali sama-sama dianggap sudah dilihat.
- Memakai `IosDialog` yang sudah ada. Penanda sudah dilihat: SharedPreferences `welcome` (`free_notice_seen`). Teks Inggris ditambahkan di `EnglishStrings.kt`.
- File: `ui/OlyunoRoot.kt`, `MainActivity.kt`, `i18n/EnglishStrings.kt`. Nama zip: `olyuno-V1_1_0-r10.zip`.
- Catatan: belum dibuild dan diuji di perangkat. Cek: muncul setelah splash dan hanya sekali (pasang ulang atau hapus data untuk mengulang), tema Terang dan Gelap, ukuran dialog pas, dua tombol muat sejajar, Buka situs resmi membuka browser, bahasa Inggris.

### Penambahan: tautan Privacy Policy di halaman Tentang
- Footer halaman Tentang Olyuno kini punya teks "Privacy Policy" bergaris bawah, di antara "Dibuat oleh PINZZ" dan "© tahun PINZZ". Diketuk membuka https://olyuno.my.id/privacy-policy di browser; ada efek tekan halus.
- File: `ui/AboutPage.kt`. Nama zip: `olyuno-V1_1_0-r9.zip`.
- Catatan: belum dibuild dan diuji di perangkat. Cek: tampil rapi di tema Terang dan Gelap, ketuk membuka halaman yang benar, tidak crash kalau tidak ada browser.

### Perbaikan: warna tampilan konsisten gaya iOS, tidak ada lagi yang menyatu dengan wadahnya
- **Sebelumnya:** tema terang memakai putih yang sama untuk sheet, kartu, dan kartu di dalamnya (kontras 1,0), dan halaman `#F5F5F5` nyaris sama dengan kartu. Tema gelap memakai `#242424` untuk kartu, sheet, dan sampul kosong, jadi sampul kosong di kartu hilang.
- **Sekarang:** satu aturan tingkat. Halaman, lalu kartu/sheet, lalu isi di dalamnya (`surfaceVariant`, `Highest`); tiap lapis bersarang naik satu langkah. Gelap: `#000000`, `#1C1C1C`, `#2C2C2C`. Terang: `#F2F2F2`, `#FFFFFF`, `#F2F2F2` (isian chip `#E5E5E5`). Garis pemisah terang `#C6C6C6` (`outlineVariant`).
- Sheet, dialog, menu, garis action sheet, slider, dan tema Kustom tidak diubah. Preset Klasik Solid ikut halaman `#F2F2F2`.
- File: `theme/Theme.kt`, `StylePage.kt`. Nama zip: `olyuno-V1_1_0-r8.zip`.
- Catatan: belum dibuild dan diuji di perangkat. Cek: tema Terang dan Gelap di Beranda, Cari, Statistik, Profil, Analisis Lirik, Tema; sheet dan dialog; chip di Beranda dan Gaya; garis tepi terang tidak terlalu tebal.

### Perbaikan: penggeser Ekualiser kini per 1 dB
- **Sebelumnya:** tiap penggeser frekuensi bergerak mulus per 0,01 dB (1 milibel), padahal jalurnya hanya sekitar 210dp untuk rentang -15 sampai +15 dB, jadi satu geseran kecil berarti sekitar 0,1 dB. Nilai bulat (terutama 0 dB) sulit didapat, dan label menampilkan pecahan seperti "+6.3 dB".
- **Sekarang:** penggeser menempel per 1 dB, dihitung dari 0 dB, untuk geser maupun ketuk. Gagang meluncur singkat (70 ms) antar langkah. Titik langkah tidak digambar (30 titik terlalu ramai). Label bulat tanpa ".0" ("+6 dB", "0 dB"); nilai pecahan dari preset tetap satu desimal. Kalau rentang perangkat bukan kelipatan 1 dB, nilai dibulatkan manual ke 1 dB tanpa langkah bawaan.
- `CleanSlider` dapat parameter baru `stepDots` (bawaan true, slider lain tidak berubah). Penguat bass tidak diubah.
- File: `CleanSlider.kt`, `EqualizerScreen.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Cek: geser tiap penggeser (loncat per 1 dB, mudah berhenti di 0 dB), ketuk jalur, label gelembung dan label kanan sama, pilih preset lalu geser (preset berpecahan tetap tampil benar), Atur ulang, Simpan sebagai preset, tema Terang dan Gelap.

### Perbaikan: halaman Artis, Album, dan Playlist lebih rapi (Opsi B, Putar bulat)
- **Sebelumnya:** foto hero berhenti di bawah status bar (strip kosong di atas, tepi atas terpotong); tombol Kembali dan Cari turun sekitar 37dp karena tinggi status bar terhitung dua kali (scaffold + `statusBarsPadding()` tombolnya); durasi total tampil seperti jam ("5:49:31"); nama artis tampil dua kali (judul + deskripsi/owner yang isinya sama); Putar dan Ikuti sama-sama hitam pekat; tombol ⋮ putih di atas latar hampir putih.
- **Sekarang:**
  - Foto naik sampai tepi atas layar (parameter baru `topEdgeToEdge` di `MiniPlayerScaffold`, dipakai `CollectionScreen`); pemucat atas-layar yang sudah ada menjaga jam dan ikon status tetap terbaca. Tombol Kembali dan Cari naik ke posisi semestinya. Judul halaman tanpa foto (genre, suasana, kata kunci) ikut naik 37dp ke posisi yang benar.
  - Durasi total jadi "5 j 49 m" / "49 m" (di bawah semenit tetap m:dd). Terjemahan English: "5 hr 49 min" / "49 min".
  - Owner atau deskripsi yang sama dengan judul tidak ditampilkan lagi.
  - Baris aksi disusun ulang: kiri Ikuti (khusus artis, berbingkai tipis; Mengikuti = abu-abu tanpa bingkai, warna berpindah halus) dan ⋮ berbingkai; kanan tombol Acak (bulat 48dp) dan tombol Putar bulat besar 68dp (ikon saja, Putar/Jeda/Lanjutkan bergantian memudar). Tinggi Ikuti dan ⋮ jadi 42dp.
  - "Putar acak" dipindah dari menu ⋮ jadi tombol sendiri, jadi dihapus dari menu (sisa: Tambah semua ke antrean, Unduh/Hapus unduhan).
- Pratinjau: `Preview__Halaman_artis.html` (opsi B).
- File: `SubPage.kt`, `CollectionScreen.kt`, `EnglishStrings.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Cek: buka halaman Artis (foto sampai tepi atas, tombol Kembali/Cari di posisi benar, tidak ada nama ganda, durasi "j m"), Ikuti dan Mengikuti, Putar lalu Jeda lalu Lanjutkan, Acak, menu ⋮; halaman Album dan Playlist (tanpa tombol Ikuti); halaman Genre/Suasana tanpa foto (judul tidak terlalu naik); tema Terang dan Gelap; status bar saat daftar digulir.

### Ditambahkan: animasi halus di Antrean, penanda lagu aktif, dan video layar penuh [Ikut Animasi smooth]
- **Sebelumnya:** baris Antrean di pemutar langsung loncat saat lagu dihapus, ditambah, atau dipindah (satu-satunya daftar tanpa `smoothItem()`); penanda lagu yang sedang diputar langsung ganti warna; di layar penuh video subtitle melompat (72dp ke 28dp) saat kontrol muncul/hilang, ganti baris tanpa transisi, ikon putar/jeda berganti langsung, tombol bulat tanpa gerak tekan, dan kontrol video tetap memudar walau Animasi smooth mati.
- **Sekarang:**
  - Antrean: baris bergeser halus saat dihapus/ditambah/dipindah. Kunci baris diganti dari `indeks-videoId` jadi `videoId#urutan kemunculan` supaya perpindahan bisa dilacak (lagu kembar tetap unik).
  - Penanda lagu aktif (`SongRow`, dipakai di antrean) memudar 220 ms lewat `smoothSpec`.
  - Layar penuh video: subtitle naik-turun 250 ms mengikuti kontrol, ganti baris dengan pudar silang 180 ms; ikon putar/jeda memakai `PlayPauseIcon` (pudar silang); tombol bulat memakai `pressScale` (mengecil 0.9 lalu kembali dengan pegas lembut).
  - Kontrol video (kotak 16:9 dan layar penuh) kini memakai `smoothEnter`/`smoothExit`, jadi langsung muncul/hilang kalau Animasi smooth mati.
- Animasi smooth mati: semuanya berganti seketika seperti sebelumnya.
- Pratinjau: `Preview__Animasi_smooth_tambahan.html`.
- File: `Components.kt` (`SongRow`), `NowPlayingScreen.kt` (antrean), `VideoPlayer.kt` (`GlassButton`, `VideoStage`, `VideoFullscreen`).
- Catatan: belum dibuild dan diuji di perangkat. Cek: hapus/tambah/pindah lagu di Antrean (baris tidak boleh loncat atau berkedip), ketuk lagu lain di Antrean (penanda memudar), lagu yang sama dua kali di antrean, video layar penuh dengan lirik tersinkron (subtitle naik-turun, ganti baris, ikon putar/jeda, tekan tombol), dan matikan Animasi smooth lalu ulangi (semua harus seketika).

### Perbaikan: video layar penuh kini benar-benar menutupi seluruh layar
- **Sebelumnya:** di layar penuh (miring), video punya bingkai: bagian atas, bawah, dan sisi kiri (area notch) tidak ikut penuh, dan tampilan aplikasi di belakang (mis. "Antrean", "Simpan", "Bersihkan") terlihat di tepi.
- **Sekarang:** jendela dialog layar penuh dipaksa menutupi seluruh layar sampai ke bawah status bar, bar navigasi, dan notch kamera (`MATCH_PARENT`, `FLAG_LAYOUT_NO_LIMITS`, `FLAG_LAYOUT_IN_SCREEN`, mode cutout `ALWAYS` di Android 11+ dan `SHORT_EDGES` di Android 9-10), latar jendela hitam. Tampilan portrait tidak berubah.
- File: `VideoPlayer.kt` (`VideoFullscreen`).
- Catatan: belum dibuild dan diuji di perangkat. Cek: putar lagu bervideo, ketuk Layar penuh (tidak boleh ada tepi/UI belakang yang kelihatan di atas, bawah, atau kiri), geser dari tepi untuk bar sementara, lalu Tutup dan pastikan kembali ke portrait normal.

### Ditambahkan: Romanisasi lirik [Toggle]
- **Sekarang:** menu titik tiga di layar lirik dan Pengaturan > Lirik punya toggle "Romanisasi lirik" (satu pengaturan yang sama, bawaan mati). Kalau nyala, lagu berlirik Jepang, Korea, Arab, atau Mandarin menampilkan cara baca huruf Latin (miring, redup) tepat di bawah baris asli, di atas terjemahan. Bisa dipakai bersama Terjemahkan lirik.
- Cara kerja: Gemini lewat ai-proxy yang sama dengan terjemahan (`TranslationPrompt.MODEL`), `TranslationRepository.romanize`. Jepang = Hepburn, Korea = Revised Romanization, Arab = transliterasi sederhana, Mandarin = pinyin. Aturan di kode: satu baris masuk satu baris keluar, teks Latin disalin apa adanya, tidak menerjemahkan.
- Lirik tanpa aksara itu tidak memanggil Gemini sama sekali. Hasil disimpan di cache terjemahan (kunci terpisah). Mode hemat data mematikannya, sama seperti terjemahan. Tidak ada cadangan Google: kalau Gemini gagal atau jumlah baris beda, muncul pil "gagal" yang sama dengan terjemahan (ketuk untuk coba lagi).
- Terjemahan English: "Romanize lyrics".
- File: `Translation.kt`, `LyricsPrefsStore.kt`, `MainViewModel.kt`, `LyricsView.kt`, `LyricsMenuSheet.kt`, `LyricsSettingsPage.kt`, `NowPlayingScreen.kt`, `EnglishStrings.kt`.

### Perbaikan: tombol bulat Hasil teratas tidak lagi menyesatkan untuk artis, album, playlist
- **Sebelumnya:** kartu Hasil teratas di tab Cari selalu memakai ikon Putar (▶), padahal untuk Artis, Album, dan Playlist tombolnya hanya membuka halamannya, tidak memutar apa pun.
- **Sekarang:** Lagu tetap Putar/Jeda. Artis, Album, dan Playlist memakai ikon panah (›). Perilaku ketukan tidak berubah (tombol dan kartu sama-sama membuka halaman).
- Pratinjau: `Preview__Hasil_teratas.html` (opsi 1).
- File: `SearchScreen.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Cek: cari "alan walker" (kartu artis harus berpanah dan membuka halaman artis), cari judul lagu (tetap Putar/Jeda), cari nama album dan playlist.

### Perbaikan: animasi hapus Riwayat pencarian tidak bertumpuk lagi
- **Sebelumnya:** saat satu riwayat dihapus, barisnya tetap di tempat sambil memudar (`animateItem` bawaan), sementara baris di bawahnya sudah naik, jadi teksnya saling menimpa.
- **Sekarang:** baris memudar dan menciut tingginya dulu (200 ms), baris di bawahnya naik bersama, lalu datanya dihapus sesudah animasi selesai. Ketukan ganda pada X, serta ketukan baris atau panah selama animasi, diabaikan. Animasi smooth mati: langsung dihapus seperti sebelumnya. Logika hapus (`removeSearchHistory`) tidak berubah.
- Pratinjau: `Preview__Hapus_riwayat_pencarian.html`.
- File: `SearchScreen.kt` (`SearchHistoryRow` baru).
- Catatan: belum dibuild dan diuji di perangkat. Cek: di tab Cari ketuk X pada riwayat di tengah daftar (tidak boleh ada teks bertumpuk), hapus beruntun cepat, hapus saat daftar lebih dari 5 (entri ke-6 muncul), dan matikan Animasi smooth lalu hapus.

### Perbaikan: Pengaturan Lirik dibagi per bagian
- **Sebelumnya:** semua pengaturan lirik (9 baris, bisa 11 saat terjemahan dibuka) ada di satu grup berjudul "Lirik".
- **Sekarang:** tiga bagian, sama seperti halaman Pemutaran. **Tampilan** (Warna teks lirik, Mengikuti per lirik, Jaga layar tetap hidup), **Terjemahan & Romanisasi** (Terjemahkan lirik beserta Pilih bahasa/Mesin/Prompt, Romanisasi lirik), **Sumber & waktu** (Sumber lirik, Geser waktu lirik). Isi dan perilaku tiap baris tidak berubah, hanya pengelompokan dan urutan "Jaga layar tetap hidup" (pindah ke Tampilan).
- Terjemahan English: "Translation & Romanization", "Source & timing".
- File: `LyricsSettingsPage.kt`, `EnglishStrings.kt`.

### Perbaikan: Romanisasi lirik gagal total karena satu baris
- **Sebelumnya:** semua baris lirik dikirim ke Gemini, termasuk baris Latin atau simbol (mis. "♪", "(oh oh)"). Kalau Gemini mengosongkan atau menambah satu baris saja, seluruh romanisasi gagal (pil "gagal"). Jawaban yang dibungkus pagar kode atau diawali baris kosong juga ditolak.
- **Sekarang:** hanya baris beraksara Jepang/Korea/Arab/Mandarin yang dikirim (lebih hemat token, lebih jarang gagal); pagar kode dan baris kosong di awal/akhir jawaban diabaikan. Deteksi aksara ditambah: Katakana tambahan, Hanzi Ekstensi A, dan Arab tambahan (bentuk setengah/penuh lebar sengaja tidak dimasukkan karena memuat huruf Latin dan tanda baca). Format cache tidak berubah, jadi cache lama tetap terpakai.
- File: `Translation.kt`.

### Perbaikan: animasi tekan konsisten
- **Sebelumnya:** beberapa baris masih memakai `clickable` biasa (tanpa gerak atau ripple lain), beda dengan baris yang sudah halus.
- **Sekarang:** memakai `softClickable` (ikut Animasi smooth): baris menu lirik versi non-iOS (tombol, toggle, "Atur ulang"), Pilih bahasa (`LanguagePage`), Notifikasi, Info, baris aksi di `ActionSheet`, baris Akun, dan chip tema (`ThemePage`). Baris lirik sendiri tidak diubah (sudah punya animasi skala sendiri).
- File: `LyricsMenuSheet.kt`, `LanguagePage.kt`, `NotificationsPage.kt`, `InfoPage.kt`, `ActionSheet.kt`, `AccountPage.kt`, `ThemePage.kt`.

### Perbaikan: teks yang belum mendukung bahasa (i18n)
- **Sebelumnya:** judul halaman "Lagu perangkat" dan "Diunduh", teks "Aktifkan ekualiser", judul "Masuk", dan tombol "Atur ulang font" tetap Indonesia saat aplikasi berbahasa English. Judul/cuplikan notifikasi pengumuman bawaan juga tidak diterjemahkan.
- **Sekarang:** semuanya dibungkus `t()` (terjemahannya sudah ada di `EnglishStrings.kt`); `InfoMessage.shownTitle/shownPreview` memakai `t()` saat tidak ada terjemahan dari server.
- File: `DeviceSongsPage.kt`, `DownloadsScreen.kt`, `EqualizerScreen.kt`, `LoginScreen.kt`, `ThemePage.kt`, `InfoStore.kt`.
- Sengaja tidak diubah: nama bahasa di pilihan Bahasa, prompt AI, dan kata kunci pencarian.

- Catatan: belum dibuild dan diuji di perangkat. Cek: putar lagu Jepang/Korea/Arab, nyalakan Romanisasi lirik (baris Latin harus muncul, mode pesawat harus memunculkan pil gagal), lagu berhuruf Latin tidak berubah, lalu tekan baris-baris di atas untuk cek animasi.

---

## Penambahan: animasi tekan di saran pencarian

- **Sebelumnya:** saran saat mengetik di tab Cari (lagu, saran YouTube Music, riwayat yang cocok) memakai `clickable` biasa, jadi ditekan tanpa gerak, beda dengan baris Riwayat pencarian.
- **Sekarang:** `SuggestionRow` memakai `softClickable(pressedScale = 0.985f)` (lapisan tipis dan sedikit mengecil saat ditekan), dan tombol panah isi-kolom memakai `SmoothIconButton`, sama dengan baris riwayat. Ikut pengaturan Animasi smooth.
- File: `SearchScreen.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Cek: ketik "cinnamon" di Cari lalu tekan tiap saran dan panahnya.

---

## Penambahan: mesin terjemahan lirik Gemini

- **Sekarang:** Pengaturan > Lirik, di bawah "Pilih bahasa" (muncul saat Terjemahkan lirik nyala), ada baris "Mesin terjemahan" (Google Terjemahan / Gemini, bawaan Google Terjemahan). Kalau Gemini dipilih, muncul baris "Prompt terjemahan" (Bawaan / Kustom) yang membuka `IosDialog` dengan tombol Simpan, Bawaan, Batal. Tampilan mengikuti `Pratinjau_Pengaturan_Lirik.html`.
- Isi dialog hanya gaya terjemahan, maksimal 500 karakter. Kosong atau sama dengan teks bawaan disimpan sebagai Bawaan.
- Aturan inti ada di kode (`TranslationRepository.geminiSystem`), tidak tampil di UI: bahasa tujuan, satu baris masuk satu baris keluar, nama artis dan judul tidak diterjemahkan, tidak mengarang, keluaran hanya daftar baris. Teks pengguna ditambahkan sesudahnya dengan catatan tidak boleh menimpa aturan inti.
- Gemini lewat ai-proxy yang sama dengan Olyuno AI (`LyricsAnalyzer.generate`) dengan model khusus terjemahan `gemini-3.5-flash-lite` (`TranslationPrompt.MODEL`), terpisah dari model Olyuno AI. Parameter `temperature` tidak dikirim (sudah deprecated di model baru), thinking memakai bawaan model. Kalau ai-proxy membatasi daftar model, tambahkan model ini di sana. Kalau gagal, jumlah baris beda, atau ada baris kosong di hasil, otomatis memakai Google Terjemahan tanpa pesan error, dan hasilnya tidak disimpan di cache Gemini.
- Cache dipisah per mesin; Gemini juga per hash prompt dan bahasa. Kunci cache Google tidak berubah, jadi cache lama tetap terpakai.
- Terjemahan English ditambahkan di `EnglishStrings.kt`. Versi tetap V1.0.3.
- File: `Translation.kt`, `LyricsPrefsStore.kt`, `LyricsAnalyzer.kt`, `OlyunoApp.kt`, `MainViewModel.kt`, `LyricsSettingsPage.kt`, `IosDialog.kt` (IosTextField dapat `minLines`), `EnglishStrings.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Cek: pilih Gemini lalu putar lagu berlirik (terjemahan harus tampil), ubah prompt lalu cek terjemahan berubah, matikan internet atau pakai mode pesawat (harus jatuh ke Google tanpa error), dan ganti bahasa ke English untuk cek teks.

---

## Perbaikan: teks error dipersingkat dan dijelaskan

- **Sebelumnya:** error Olyuno AI memakai 22 kalimat acak yang santai dan kurang jelas (mis. "Jawaban kali ini berantakan", "Ada yang tidak beres di sisi AI"). Gagal ekspor, impor, radio, buka tautan, dan buat video menampilkan "Gagal ...: kesalahan tidak dikenal".
- **Sekarang:** satu kalimat tetap per jenis error AI (belum tersedia, model, kuota, jaringan, diblokir, server, jawaban rusak). Pesan gagal lain memakai bentuk "Ekspor gagal. Coba lagi."; alasan hanya ditambahkan kalau dikenali (mis. "Ekspor gagal. Tidak ada koneksi internet"). Fungsi baru `failMessage` dan `userMessageOrNull` di `ErrorText.kt`.
- Teks kecil dirapikan: "Trending gagal dimuat", "Gagal memeriksa pembaruan. Periksa koneksi lalu coba lagi.", "Izin ditolak. Buka pengaturan untuk mengizinkan.", "Foto tidak bisa dipakai."
- Terjemahan English ikut diperbarui di `EnglishStrings.kt`; kalimat lama yang tidak terpakai dihapus.
- **Tidak diubah:** kata "Anda" di "tab Anda" (itu nama tab), pesan "Server lirik membalas HTTP ...", dan prompt AI.
- File: `LyricsAnalysisPage.kt`, `ErrorText.kt`, `MainViewModel.kt`, `ShareExportManager.kt`, `HomeScreen.kt`, `AboutPage.kt`, `DeviceSongsPage.kt`, `EnglishStrings.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Cek: putuskan internet lalu ekspor cadangan (harus "Ekspor gagal. Tidak ada koneksi internet"), dan buka pengaturan Olyuno AI untuk memicu tiap jenis error.

---

## Perbaikan: pesan error mentah tidak lagi ditampilkan

- **Sebelumnya:** dua tempat menampilkan teks teknis apa adanya. (1) Gagal membuat video bagikan: toast dan notifikasi memakai `e.message` atau nama class (mis. `OutOfMemoryError`, `Unable to resolve host ...`, `MediaCodec$CodecException ...`). Pesan buatan `VideoExporter` juga tidak ada di kamus sehingga tidak diterjemahkan, dan satu pesan memuat angka kanal audio. (2) Alat Obrolan AI (`AiTools.run`) mengembalikan `e.message` ke model, yang bisa dikutip ke pengguna.
- **Sekarang:** kedua tempat memakai `userMessage(...)` (jaringan putus jadi "Tidak ada koneksi internet", error teknis jadi "kesalahan tidak dikenal"). Detail teknis hanya ke log (`ShareExport`, `AiTools`). Semua pesan `VideoExporter` didaftarkan di `EnglishStrings.kt`, dan pesan kanal audio tidak lagi memuat angka.
- **Tidak diubah:** pesan "Server lirik membalas HTTP ..." (kode HTTP sengaja ditampilkan), error AI di chat (sudah berdasarkan jenis error), dan semua tempat lain yang sudah memakai `userMessage`.
- File: `ShareExportManager.kt`, `VideoExporter.kt`, `AiTools.kt`, `EnglishStrings.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Cek: putuskan internet saat bagikan video (harus "Tidak ada koneksi internet"), dan tanya AI yang butuh alat (Wikipedia) saat offline.

---

## Perbaikan: lagu ganti-ganti sendiri saat offline dan tombol play tidak lagi langsung menyala

- **Sebelumnya (lagu ganti sendiri):** offline lalu memutar lagu streaming yang belum diunduh, lagu macet memuat. Setelah jeda 10 detik (`STALL_GRACE_MS`) atau saat error, `PlaybackService` mencoba pindah ke lagu unduhan, tapi kalau tidak ada unduhan lain di antrean ia tetap memanggil `seekToNextMediaItem()` ke lagu streaming berikutnya. Lagu itu macet lagi, lalu pindah lagi, berulang sendiri.
- **Sekarang:** pindah ke lagu berikutnya hanya kalau lagu berikutnya itu bisa diputar offline (unduhan / lagu perangkat), dicek lewat `nextPlayableOffline`. Kalau tidak ada, pemutar dijeda di lagu itu dan lanjut lewat tombol putar setelah online. Berlaku di pemeriksaan macet (`stallCheck`) dan di penanganan error pemutar.
- **Sebelumnya (tombol play):** offline lalu ketuk lagu streaming, tombol langsung berubah jadi Jeda (menyala) padahal belum bisa bunyi, karena status "memutar" ikut dihitung saat buffering.
- **Sekarang:** `PlayerConnection` memakai `playableOffline` (diisi dari `MainViewModel`: lagu perangkat atau unduhan selesai). Saat offline, buffering, dan lagunya tidak bisa diputar offline, `isPlaying` dan `isBuffering` tetap false, jadi tombol tetap Putar. Status disinkronkan ulang saat jaringan putus / kembali. `togglePlay` memakai status yang sama supaya ketukan pertama tidak malah menjeda. Lagu unduhan dan keadaan online tidak berubah.
- **Tidak diubah:** peralihan ke lagu unduhan saat ada unduhan, lanjut antrean asli saat online lagi (`resumeOriginalQueue`), toast offline.
- File: `PlaybackService.kt`, `PlayerConnection.kt`, `MainViewModel.kt`. Pratinjau tombol sebelum dan sesudah: `Preview__Tombol_play_offline.html`.
- Catatan: belum dibuild dan diuji di perangkat. Cek dengan mode pesawat: (1) ketuk lagu streaming yang belum diunduh, tombol tetap Putar dan lagu tidak loncat-loncat; (2) ketuk lagu unduhan, tombol langsung Jeda dan bunyi; (3) ada beberapa lagu unduhan di antrean, pindah ke lagu unduhan setelah macet; (4) nyalakan internet lagi lalu ketuk Putar, lagu lanjut.

---

## Perbaikan: crash saat pindah dari mode Video kembali ke Audio

- **Sebelumnya:** di halaman pemutar, tap Video lalu tap Audio membuat app crash (`NullPointerException`). Saat `videoMode` jadi false, `videoHolder` langsung `null` dan player dilepas, padahal `AnimatedVisibility` masih menampilkan `VideoStage` selama animasi keluar (300 ms) dan memakai `videoHolder!!`.
- **Sekarang:** `NowPlayingScreen` menyimpan holder terakhir (`lastHolder`) selama animasi keluar dan `VideoStage` memakainya, tanpa `!!`. Player tetap dilepas seperti biasa; `VideoStage` tidak memanggil player pada fase itu.
- **Tidak diubah:** cabang landscape (sudah aman, pakai `if` tanpa animasi), logika cek video, layar penuh.
- File: `NowPlayingScreen.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Cek: Video lalu Audio berkali-kali cepat di portrait, ganti lagu saat mode Video, dan Video lalu Audio saat lagu tanpa video.

---

## Penambahan: logo ikon aplikasi di gambar bagikan Recap

- **Sekarang:** di pojok kiri bawah gambar Recap (`olyuno-recap.png`), tepat di kiri tulisan "Olyuno" dan "Pemutar musik Android", ada logo aplikasi 88px berbentuk squircle. Logonya mengikuti pilihan Ikon aplikasi di Tampilan (`AppIcons.selected`), sama dengan logo di dalam app. Teks digeser ke kanan mengikuti logo.
- Digambar dari lapisan yang sama dengan ikon launcher (latar `bg` + gambar depan `fg` diperbesar 1,5x, dipotong squircle) lewat `drawAppIcon` di `RekapCard.kt`, dengan garis tepi tipis supaya ikon berlatar terang tetap terlihat di gambar putih.
- **Tidak diubah:** isi dan susunan gambar lainnya, tema terang / gelap gambar, dan menu berbagi.
- File: `RekapCard.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Cek gambar bagikan dengan beberapa ikon (Bawaan, Kaca yang berlatar terang, dan satu ikon gelap) di tema terang dan gelap: logo tidak terpotong, sejajar dengan dua baris teks, dan tidak menabrak nama artis di atasnya.

---

## Perbaikan: Recap tidak lagi bolong di bawah dan atas

- **Sebelumnya:** di HP tertentu, Recap berhenti di atas bilah navigasi dan di bawah status bar. Di bawahnya terlihat mini player dan halaman Olyuno di belakang, di atasnya strip hitam. Perbaikan lewat pengaturan jendela dialog sebelumnya tidak berhasil di perangkat ini.
- **Penyebab:** Recap dibuka lewat jendela `Dialog` terpisah, dan sistem HP menaruh jendela itu di dalam batas status bar dan bilah navigasi walau sudah diminta penuh.
- **Sekarang:** Recap digambar langsung di dalam layar utama Olyuno (di atas semua halaman, mini player, dan layar pemutar), cara yang sama dengan layar pemutar penuh yang sudah sampai ke tepi layar. Tombol Kembali menutup Recap. Ikon status bar dan bilah navigasi tetap mengikuti terang / gelapnya Recap, lalu dikembalikan seperti semula saat Recap ditutup.
- **Tidak diubah:** isi slide, animasi, ketuk kiri / kanan, geser, periode, tombol Bagikan Recap, dan tombol tutup.
- File: `RecapPage.kt` (hapus `Dialog`, tambah `BackHandler` dan pengaturan ikon bilah lewat jendela aplikasi), `OlyunoRoot.kt` (panggilan `RecapDialog` dipindah ke lapisan paling atas, di bawah pesan singkat).
- Catatan: belum dibuild dan diuji di perangkat. Cek di Recap: bawah dan atas penuh tanpa strip, ikon jam dan baterai terbaca di mode terang dan gelap, tombol Kembali menutup Recap lalu ikon bilah kembali normal, ketuk kiri / kanan dan tombol Bagikan Recap masih jalan, mini player tidak bisa diketuk saat Recap terbuka.

---

## Perbaikan: tombol bulat Hasil teratas ikut keadaan pemutar

- **Sebelumnya:** tombol bulat di kartu Hasil teratas (tab Cari) selalu berikon Putar, meski lagunya sedang diputar, dan mengetuknya memutar ulang lagu dari awal.
- **Sekarang:** kalau Hasil teratas adalah lagu yang sedang aktif, ikon jadi Jeda saat diputar dan Putar saat dijeda, dan ketukan di tombol itu menjeda atau melanjutkan tanpa mengulang. Lagu lain tetap diputar dari awal seperti biasa. Ikon berganti dengan animasi yang sama seperti tombol di pemutar (ikut Animasi smooth).
- **Hasil teratas berupa Artis, Album, atau Playlist:** tidak berubah, tombolnya tetap membuka halamannya.
- Kode: `TopResultCard` di `ui/SearchScreen.kt` membaca `vm.player` lewat flow turunan (`videoId` aktif dan `isPlaying`), jadi kartu tidak ikut tergambar ulang tiap kemajuan lagu. Memakai `PlayPauseIcon` dan `vm.togglePlay()` yang sudah ada.
- Belum diuji build dan dijalankan di perangkat dari sini.

---

## Perbaikan: mode Video tidak lagi salah menyebut semua lagu tanpa video

- **Sebelumnya:** ketuk Video di pemutar untuk lagu apa pun (mis. "bad guy") menampilkan "Lagu ini tidak punya video". Penyebab: mode Video hanya memakai format progresif, dan client VISIONOS, ANDROID_VR, dan IOS sekarang hampir tidak memberi format itu. Daftar format kosong dianggap "tidak punya video".
- **Sekarang:** (1) mode Video mencoba dua client tambahan, ANDROID dan TV embed, yang masih bisa memberi format progresif. Urutan untuk audio tidak berubah. (2) "Tidak punya video" hanya muncul kalau tak satu pun client menyebut format video. Kalau ada format video tapi tidak ada yang bisa diputar, tampil kotak video dengan "coba lagi", bukan pesan tidak punya video. (3) Saat video gagal, alasan tiap client dicatat di logcat (tag `InnerTube`).
- **Tidak diubah:** pemutaran audio, pil Video redup untuk lagu Perangkat, layar penuh.
- File: `innertube/Clients.kt` (`ANDROID`, `TV_EMBEDDED`, `VIDEO_CHAIN`, parameter `embedUrl`), `innertube/InnerTube.kt` (`resolveStream`, `hasAnyVideo`, `thirdParty` di context).
- Catatan: belum dibuild dan diuji di perangkat; nilai versi client ANDROID dan TV embed belum diverifikasi. Cek: ketuk Video di beberapa lagu YouTube. Kalau masih gagal, kirim logcat tag `InnerTube` (`adb logcat -s InnerTube`), baris "video ... gagal" menunjukkan alasan tiap client.

---

## Perbaikan: riwayat pencarian punya animasi saat ditekan

- **Sebelumnya:** mengetuk baris riwayat pencarian, ikon × dan ↖, atau "Hapus semua" / "Lihat semua" hanya memunculkan riak bawaan; riwayat yang dihapus langsung hilang.
- **Sekarang:** baris riwayat mengecil sedikit saat ditekan dengan lapisan tipis yang memudar pelan, lalu kembali dengan pegas lembut. Ikon × dan ↖ mengecil dan memantul halus. "Hapus semua" dan "Lihat semua" ikut gerak tekan. Riwayat yang dihapus membuat baris di bawahnya bergeser halus. Semua ikut **Animasi smooth** (mati = riak biasa, tanpa gerak).
- **Tidak diubah:** logika riwayat (simpan, hapus, isi kolom cari), dialog Hapus semua, saran ketik.
- File: `ui/SearchScreen.kt` (`searchHistorySection`). Pakai `softClickable`, `SmoothIconButton`, `smoothItem`. Preview: `Preview__Riwayat_pencarian_animasi_tekan.html`.
- Catatan: belum dibuild dan diuji di perangkat. Cek: tekan-tahan baris riwayat, ×, ↖, Hapus semua, Lihat semua; hapus satu riwayat (baris bawah bergeser); matikan Animasi smooth (tanpa gerak).

---

## Fitur baru: Audio | Video di halaman pemutar (video 16:9, layar penuh)

- **Sebelumnya:** halaman pemutar hanya menampilkan sampul lagu; tidak ada video.
- **Sekarang:** (1) Pil **Audio | Video** menggantikan tulisan "Sedang diputar" di baris atas (thumb putih meluncur halus). (2) Ketuk Video: sampul berubah mulus (rasio, sudut, jarak samping beranimasi) jadi video 16:9; judul, slider, kontrol, dan Antrean ikut bergeser. (3) Audio tetap dari pemutar utama (Ekualiser, latar belakang, notifikasi, Dynamic Island tidak berubah); gambar dari pemutar kedua yang dibisukan dan diikutkan ke posisi audio (geser, jeda, ganti lagu searah; selisih >0,7 detik dikoreksi). (4) Di atas video ada tombol kaca putar/jeda dan layar penuh; saat baru pindah ke Video tombolnya belum muncul. Ketuk video = kontrol muncul, ketuk lagi = langsung hilang tanpa menunggu; kalau dibiarkan hilang sendiri setelah 3 detik. (5) Layar penuh: miring otomatis, bilah sistem disembunyikan, ada Tutup, sebelumnya/putar/berikutnya, slider, dan lirik yang sedang jalan jadi subtitle. (6) Tidak ada teks resolusi di mana pun.
- **Lagu tanpa video:** ketuk Video = cek dulu (thumb pil pindah, spinner Olyuno kecil di pil) sebelum layout berubah. Ada video: sampul membesar jadi video. Tidak ada video (YouTube tidak punya format video): thumb balik ke Audio, pesan "Lagu ini tidak punya video", pil Video redup untuk lagu itu sampai app ditutup (ketuk lagi = hanya pesan). Gagal karena jaringan: kotak video tampil dengan "coba lagi" dan spinner Olyuno. Ganti lagu saat mode Video: lagu baru dicek, kalau tidak punya video otomatis ke Audio. File tambahan: `innertube/Models.kt` (`NoVideoException`, `VideoCheck`).
- **Pengaman:** lagu dari Perangkat tidak punya video, pil Video redup dan tidak bisa diketuk. Video gagal dimuat (offline, ditolak YouTube) = tulisan "Video tidak bisa dimuat, ketuk untuk coba lagi" dan audio tetap jalan. Video berhenti saat app di latar atau halaman lirik dibuka (hemat data), dan dibuat ulang saat kembali.
- **Spinner:** saat video memuat dan saat "coba lagi" dipakai spinner khas Olyuno (`OlyunoSpinner`: cincin tipis + busur berujung bulat yang berputar dan memanjang-memendek pelan), bukan spinner Material bawaan.
- **Catatan data:** mode Video memakai stream video progresif YouTube (hanya format yang lolos tanpa PO token), jadi lebih boros data daripada audio saja. Tidak disimpan di cache disk.
- **Tidak diubah:** halaman lirik, mini player, Dynamic Island, widget, unduhan.
- File: `ui/VideoPlayer.kt` (baru: `VideoHolder`, `rememberVideoHolder`, `VideoSyncEffect`, `VideoSurface`, `VideoStage`, `VideoFullscreen`, `AudioVideoPill`), `ui/NowPlayingScreen.kt`, `MainViewModel.kt` (`videoDataSourceFactory`), `innertube/InnerTube.kt` (`resolveStream(video = true)`), `innertube/StreamResolver.kt` (`resolveVideo`, cache video), `player/ChunkedYoutubeDataSource.kt` (param `video`), `player/MediaCaches.kt` (`videoFactory`), `i18n/EnglishStrings.kt`. Preview: `Preview__Audio_Video_halaman_player_v2.html`.
- Catatan: belum dibuild dan diuji di perangkat. Cek: putar lagu YouTube > Video (video muncul, suara tidak dobel); geser slider, jeda, next saat Video; ketuk video dua kali berturut-turut (kontrol muncul lalu langsung hilang); layar penuh (miring, subtitle lirik, Tutup, tombol back); buka Lirik lalu kembali; lagu Perangkat (pil Video redup); matikan internet (pesan gagal, audio jalan); tampilan landscape; Animasi smooth mati (tanpa transisi).

---

## Perbaikan: tombol putar dan berikutnya di pemutar mini lebih tebal, ukuran love disamakan

- **Sebelumnya:** ikon putar/jeda, berikutnya, dan love di pemutar mini memakai ikon Material standar; love tampak lebih besar daripada play dan skip.
- **Sekarang:** putar/jeda dan berikutnya memakai ikon tebal buatan sendiri (bentuk isi penuh, lebih besar dan gemuk, sudut membulat). Love kembali ke ikon Material aslinya (garis tepi saat belum disukai, isi saat disukai), hanya ukurannya diperkecil jadi 21dp supaya sejajar dengan play dan skip.
- **Tidak diubah:** ikon di layar pemutar penuh, Dynamic Island, widget, dan tombol Putar di halaman daftar lagu. Animasi pop love dan pergantian putar/jeda tetap.
- File: `ui/BoldIcons.kt` (baru: Play, Pause, SkipNext), `ui/Components.kt` (`PlayPauseIcon` punya parameter `bold`, `LikedIcon` punya parameter `iconSize`, `MiniPlayerBody`, `MiniLikeButton`). Preview: `Preview__Mini_player_tombol_tebal.html`.
- Catatan: belum dibuild dan diuji di perangkat. Cek: mini player di tampilan Putih, Hitam, Kustom, dan Kaca; ketuk love (suka dan batal), play/jeda, dan next; pastikan love sejajar dengan play dan skip.

---

## Perbaikan: tombol putar tanpa skeleton, dan app tidak force close saat memutar lagu offline

- **Sebelumnya:** (1) saat lagu memuat (buffering), ikon putar/jeda di mini player dan layar pemutar diganti kotak skeleton shimmer (bulatan abu-abu berkilau). (2) saat Offline lalu memutar lagu streaming, lagu memuat lalu beberapa saat kemudian aplikasi tertutup sendiri; offline tanpa memutar lagu tidak bermasalah.
- **Sekarang:** (1) ikon putar/jeda selalu tampil, tanpa skeleton. (2) pengaman di jalur putar offline: error tak terduga saat mengambil stream diubah jadi error biasa yang ditangani pemutar; penanganan error pemutar dan cek macet dibungkus supaya tidak melempar error; pekerjaan latar di service punya penangkap error; error jaringan yang lolos di thread latar tidak lagi menutup aplikasi (error lain tetap diteruskan seperti biasa).
- **Tidak diubah:** skeleton di kartu, daftar, dan sampul; perpindahan otomatis ke lagu unduhan saat offline.
- File: `ui/Components.kt` (`PlayPauseButton`), `ui/NowPlayingScreen.kt`, `player/ChunkedYoutubeDataSource.kt`, `player/PlaybackService.kt`, `OlyunoApp.kt`, `i18n/EnglishStrings.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Penyebab pasti force close belum dikonfirmasi lewat logcat, jadi ini pengaman berlapis. Cek: matikan internet, putar lagu streaming, tunggu 1-2 menit (app tidak boleh tertutup); lalu putar lagu unduhan offline; nyalakan internet lagi dan putar lagu. Kalau masih tertutup, kirim logcat (`adb logcat -b crash`).

---

## Perbaikan: Hapus semua riwayat pencarian memakai dialog khas Olyuno

- **Sebelumnya:** ketuk "Hapus semua" di Riwayat pencarian memunculkan baris konfirmasi kecil di tempat ("Hapus semua riwayat?" + Batal / Hapus) yang beda dengan konfirmasi hapus di bagian lain app.
- **Sekarang:** muncul dialog khas Olyuno (`ConfirmDeleteDialog`, gaya iOS: kartu bulat di tengah, judul "Hapus semua riwayat?", keterangan "Semua kata kunci di Riwayat pencarian akan dihapus.", tombol Batal dan Hapus merah) sama seperti konfirmasi hapus Terakhir diputar. Baris konfirmasi di tempat dihapus.
- **Tidak diubah:** isi riwayat, tombol X per kata, panah isi kolom, "Lihat semua".
- File: `ui/SearchScreen.kt` (dialog dipasang di `SearchScreen`; param `confirmClear` dan `onCancelClear` di `searchHistorySection` dibuang), `i18n/EnglishStrings.kt` (teks keterangan baru).
- Catatan: belum dibuild dan diuji di perangkat. Cek: Cari > Hapus semua > dialog muncul; Batal menutup tanpa menghapus; Hapus mengosongkan riwayat; ulangi di tampilan terang dan gelap.

---

## Poles: tampilan gaya Kaca lebih terasa di Cari, Beranda, Koleksi, dan Anda

- **Sebelumnya:** gaya Kaca hampir sama dengan Biasa: kartu, chip, dan kolom cari tetap solid datar, dan semua judul bagian berukuran sama.
- **Sekarang (hanya saat Gaya UI = Kaca, yaitu iOS Kaca dan Neon):** (1) kartu, chip, kolom cari, kartu streak, kartu menu Anda, dan kartu AI di Beranda memakai gradasi kaca dengan tepi terang tipis dan bayangan lembut, tanpa blur. (2) Chip dan tombol putar yang terpilih punya kilau tipis di atas. (3) Judul bagian (Jelajahi genre, Riwayat pencarian, Terakhir diputar, Lagu, dan judul bagian Beranda) jadi 20sp tebal rapat; judul halaman Beranda dan Koleksi lebih tebal; link "Lihat semua" dan "Hapus semua" lebih jelas. (4) Baris daftar (riwayat, lagu, playlist) tetap datar.
- **Gaya Biasa:** tidak berubah.
- **Belum dikerjakan:** layar pemutar, bilah navigasi dan pemutar mini (sudah punya gaya kaca sendiri), semburat warna latar halaman.
- File: `ui/GlassStyle.kt` (baru: `glassCard`, `glassChip`, `glassSectionStyle`, `glassPageTitleStyle`, `glassLinkColor`), `ui/SearchField.kt`, `ui/SearchScreen.kt`, `ui/HomeScreen.kt`, `ui/LibraryScreen.kt`, `ui/AndaScreen.kt`, `ui/StreakUi.kt`. Preview: `Preview__UI_Kaca_sebelum_vs_sesudah.html`.
- Catatan: belum dibuild dan diuji di perangkat. Cek: pilih iOS Kaca lalu buka Cari, Beranda, Koleksi, Anda (tema terang dan gelap); lalu pilih Solid Klasik dan pastikan tampilannya sama seperti semula.

---

## Fitur baru: Tab Cari lebih lengkap (filter, Hasil teratas, mode Perangkat, koreksi salah ketik)

- **Sebelumnya:** hasil cari berupa daftar Teratas / Lainnya / Artis / Playlist / Album tanpa filter; saran saat mengetik hanya teks; riwayat pencarian tidak bisa dihapus sekaligus; tidak ada cari di lagu perangkat.
- **Sekarang:**
  1. **Pilihan sumber** YouTube / Perangkat di bawah kolom cari (hanya di tampilan awal). Perangkat: minta izin audio kalau belum ada (kalau sudah ditolak permanen, tombolnya membuka pengaturan aplikasi), daftar lagu perangkat, dan pencarian lokal langsung saat mengetik (Lagu + Artis, tanpa jaringan). Ketuk artis = filter lagu artis itu. Album tidak ada di mode Perangkat karena data lagu perangkat tidak punya album.
  2. **Chip filter** Semua / Lagu / Artis / Album / Playlist di atas hasil (Perangkat: Semua / Lagu / Artis). Pilihan direset tiap pencarian baru.
  3. **Kartu Hasil teratas** (sampul besar, nama, info, tombol putar bulat) menggantikan baris Teratas. Urutan bagian: Lagu (4), Artis (3), Album (3), Playlist (3), masing-masing punya "Lihat semua" yang membuka filter-nya. Judul "Lainnya" jadi "Lagu".
  4. **Baris info** "N hasil" (+ "dari cache" kalau hasil diambil dari cache sesi).
  5. **Koreksi salah ketik:** kalau hasil kosong, dicari kata terdekat dari saran YouTube Music + riwayat; hasilnya tampil dengan catatan "Menampilkan hasil untuk ...", ketuk "Ya, cari itu" untuk mencari persis yang diketik.
  6. **Filter Lagu:** gulir sampai bawah memuat lagu tambahan (maks. 3 halaman, tanpa duplikat), lalu "Sudah semua".
  7. **Saran saat mengetik:** lagu dari Terakhir diputar yang cocok (dengan sampul, ketuk = putar), saran YouTube Music, lalu riwayat yang cocok; bagian yang diketik dicetak tebal; panah tetap mengisi kolom.
  8. **Riwayat pencarian:** "Hapus semua" dengan konfirmasi di tempat (Batal / Hapus), 5 teratas + "Lihat semua (N)" / "Tampilkan lebih sedikit".
- **Tidak diubah:** versi APK (tetap V1.0.3), Jelajahi genre, Terakhir diputar, placeholder bergerak, cari lewat suara.
- File: `ui/SearchScreen.kt`, `MainViewModel.kt` (`SearchState.Results` punya `fixed` / `original` / `fromCache`; cache cari, `loadMoreSongs`, `searchLiteral`, `clearAllSearchHistory`), `ui/DeviceSongsPage.kt` (helper izin jadi `internal`), `i18n/EnglishStrings.kt`. Preview: `Preview__Tab_Cari_Olyuno_hasil.html`.
- Catatan: belum dibuild dan diuji di perangkat. Cek: ganti sumber ke Perangkat dan izinkan, cari lagu, ketuk artis; cari kata salah ketik (mis. "kagen"); filter Lagu lalu gulir ke bawah; Hapus semua riwayat; saran saat mengetik.

---

## Poles: umpan tekan lembut di baris menu & chip, hasil cari masuk berurutan (ikut "Animasi smooth")

- **Sebelumnya:** baris menu (Anda, Pengaturan, Tentang, dan lainnya), baris artis / album / playlist, dan chip genre hanya punya ripple bawaan; hasil cari langsung penuh.
- **Sekarang:** (1) baris `MenuRow` memakai umpan tekan lembut (lapisan tipis memudar pelan). (2) `EntityRow` (artis / album / playlist) ikut umpan tekan + mengecil tipis (0.985). (3) Chip genre di Home (kotak genre, chip mood) dan Cari mengecil tipis (0.94) saat ditekan; lapisan tekan mengikuti bentuk chip (tidak keluar dari sudut bulat). (4) Hasil cari (Teratas, Lagu, Artis, Playlist, Album) masuk berurutan: memudar + naik, 10 baris pertama per bagian, sekali per item.
- **Animasi smooth mati:** kembali ke ripple bawaan dan hasil cari langsung tampil.
- **Tidak diubah:** tombol Suka (sudah memantul).
- File: `ui/SoftMotion.kt` (`softClickable` kini punya parameter `shape`), `ui/AndaScreen.kt`, `ui/CollectionScreen.kt` (`EntityRow` param `enterIndex`), `ui/SearchScreen.kt`, `ui/HomeScreen.kt`. Preview: `Preview__Poles_animasi_dan_UI.html`.
- Catatan: belum dibuild dan diuji di perangkat. Cek: ketuk-tahan baris di halaman Anda / Tentang, chip genre, cari sesuatu lalu lihat hasilnya, lalu matikan Animasi smooth dan ulangi.

---

## Penambahan: Panah > di kartu Periksa pembaruan

- **Sebelumnya:** kartu Periksa pembaruan tidak punya penanda di kanan, beda dengan baris menu lain.
- **Sekarang:** ada panah `>` di tengah-kanan kartu. Kartu dibuat lebih pendek: judul dan "Versi ..." dirapatkan jadi satu blok dengan jarak atas-bawah 12dp (sebelumnya baris judul 54dp + deskripsi terpisah, ~80dp). Lebar kiri-kanan tidak diubah. Panah ikut di tengah vertikal karena satu Row.
- File: `ui/AboutPage.kt`. Preview: `Preview__Periksa_pembaruan_panah.html`.
- Catatan: belum dibuild dan diuji di perangkat.

---

## Fitur baru: Animasi halus di menu, sheet, dan daftar lagu (ikut "Animasi smooth")

- **Sebelumnya:** baris menu / pilihan / lagu hanya punya ripple bawaan, dan daftar lagu langsung penuh.
- **Sekarang:** (1) **Dialog** tetap muncul seperti sebelumnya (tanpa animasi pop-in, sesuai permintaan). (2) **Umpan tekan lembut** di tombol dialog, baris pilihan dialog, baris kartu sheet, item menu titik tiga, dan tombol tutup sheet: lapisan tipis menebal cepat lalu memudar pelan, tanpa ripple. (3) **Baris lagu** ikut mengecil tipis (0.985) saat ditekan. (4) **Daftar lagu** (Perpustakaan, Unduhan, halaman koleksi) masuk berurutan: memudar + naik 10dp, jeda 40 ms per baris, hanya 10 baris pertama dan hanya sekali per item (tidak mengulang saat digulir balik).
- **Animasi smooth mati:** semuanya kembali ke perilaku lama (ripple bawaan, daftar langsung tampil). Semua gerak lewat `graphicsLayer` / `drawWithContent`, tanpa layout ulang.
- File: `ui/SoftMotion.kt` (baru: `softClickable`, `staggerIn`, `popIn`), `ui/IosDialog.kt`, `ui/IosMenu.kt`, `ui/Components.kt` (`SongRow` param `enterIndex`), `ui/LibraryScreen.kt`, `ui/DownloadsScreen.kt`, `ui/CollectionScreen.kt`. Preview: `Preview__Animasi_halus_UI.html`.
- Catatan: belum dibuild dan diuji di perangkat. Cek: dialog (mis. hapus playlist), menu titik tiga, sheet lagu, buka Perpustakaan, lalu matikan Animasi smooth dan ulangi.

---

## Fitur baru: Periksa pembaruan di Tentang Olyuno (Unduh membuka olyuno.my.id)

- **Sebelumnya:** Tentang Olyuno tidak punya cara mengecek versi baru.
- **Sekarang:** ada bagian **Pembaruan** dengan kartu **Periksa pembaruan** sesuai preview HTML. Status: Belum dicek, Mengecek (ikon berputar), Sudah terbaru (ikon hijau + centang memantul), Ada pembaruan (teks hijau "Versi X tersedia", panel catatan "Yang baru" terbuka halus, catatan muncul berurutan, tombol Nanti / Unduh), dan Gagal (ikon diam). Hasil terbaru / gagal juga muncul di banner atas.
- **Logic:** app membaca rilis terbaru GitHub `Alfin-Olyuno/olyuno` (bagian Releases, `releases/latest`) dan membandingkan nama tag (mis. `v1.0.4`, awalan `v` diabaikan, dibandingkan per angka) dengan `versionName` terpasang. Tag lebih tinggi = ada pembaruan; sama / lebih rendah, atau repo belum punya rilis (404) = sudah terbaru; jaringan mati / error / kena batas API = Gagal. Tanggal diambil dari tanggal rilis; catatan "Yang baru" dari deskripsi rilis (maks 8 baris, judul `#` dan baris kosong dibuang, awalan `-` / `*` dilepas). **Unduh selalu membuka `https://olyuno.my.id`**, bukan aset rilis GitHub. **Nanti** menyembunyikan panel sampai dicek lagi. Timeout 8 detik; minimal 700 ms animasi putar supaya tidak berkedip.
- **Cara merilis versi baru:** naikkan `versionName` di `app/build.gradle.kts`, lalu buat Release di GitHub dengan tag `v<versionName>` (bukan draft / pre-release) dan isi deskripsi dengan butir perubahan satu per baris. Deskripsi rilis selalu tampil dalam bahasa yang ditulis (tidak ada terjemahan otomatis).
- **Tanpa:** animasi goyang saat gagal dan gelombang hijau saat ada pembaruan (sesuai perbaikan sebelumnya). Animasi mati otomatis kalau pengaturan animasi sistem dimatikan.
- File: `data/UpdateChecker.kt` (baru), `ui/AboutPage.kt`, `i18n/EnglishStrings.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Cek: tanpa internet (Gagal), rilis tag sama (Sudah terbaru), rilis tag lebih tinggi (panel + Unduh membuka olyuno.my.id), Nanti.

---

## Perbaikan: Ikon "Periksa pembaruan" tidak lagi bergoyang saat gagal

- **Sebelumnya:** saat status "Gagal", ikon di kartu Periksa pembaruan bergoyang kiri-kanan.
- **Sekarang:** animasi goyang dihapus. Ikon tampil diam; teks status Gagal tidak berubah.
- File: `Preview__Periksa_pembaruan___Tentang_Olyuno.html` (animasi `shake` dan `@keyframes sh` dihapus). Saat layar ini dibuat di app Kotlin, jangan pasang animasi goyang di status gagal.
- Catatan: hanya preview, belum dibuild.

---

## Perbaikan: Ikon "Periksa pembaruan" tidak lagi berdenyut hijau saat ada pembaruan

- **Sebelumnya:** saat status "Ada pembaruan" (Versi 1.0.4 tersedia), ikon di kartu Periksa pembaruan punya efek gelombang lingkaran hijau yang membesar dan memudar.
- **Sekarang:** efek gelombang hijau dihapus. Ikon tampil diam; teks hijau "Versi ... tersedia" dan tombol Nanti / Unduh tidak berubah.
- File: `Preview__Periksa_pembaruan___Tentang_Olyuno.html` (animasi `pulse` dan `@keyframes pl` dihapus). Kode Kotlin di zip belum punya layar Periksa pembaruan, jadi saat fitur itu dibuat, jangan pasang animasi gelombang di status ini.
- Catatan: hanya preview, belum dibuild.

---

## Perbaikan: Teratas di hasil cari kini hanya 1 lagu, versi aslinya dengan durasi paling pendek

- **Sebelumnya:** mencari judul lagu (mis. "the one that got away") menampilkan sampai 4 lagu di Teratas, tercampur versi video klip, unggahan orang lain (lirik / fan edit), dan versi live, jadi hasil teratas terasa acak.
- **Sekarang:** kalau hasil teratasnya sebuah lagu, Teratas hanya berisi 1 lagu: yang judul dan artisnya sama dengan hasil teratas, bukan versi live / remix / slowed / nightcore / acoustic / instrumental / karaoke / cover / radio edit / dll, dan durasinya paling pendek (minimal 1 menit supaya potongan pendek tidak terpilih). Kalau kata versi itu memang diketik pengguna (mis. "... acoustic"), versi tersebut boleh terpilih. Lagu lain yang tadinya di Teratas turun ke "Lainnya".
- **Tidak diubah:** pencarian artis / album / playlist (Teratas tetap seperti sebelumnya kalau hasil teratasnya bukan lagu), bagian Artis / Playlist / Album, urutan "Lainnya", halaman artis.
- File: `innertube/Browse.kt` (`searchAll`).
- Catatan: belum dibuild dan diuji di perangkat. Cek cari "the one that got away", lagu populer lain, judul yang ada banyak versinya, pencarian dengan kata versi ("... live", "... acoustic"), dan pencarian nama artis (Teratas tetap artis + lagunya).

---

## Perbaikan: Pemutar dari kartu Dynamic Island tidak lagi tertinggal gelap (percobaan kedua)

- **Sebelumnya:** meski sudah menunggu RESUMED + 80 ms, mengetuk kartu besar Dynamic Island masih kadang menghasilkan layar abu-abu rata (peredup 40% penuh, tab dan pemutar mini hilang) tanpa layar pemutar sampai disentuh. Dari screenshot, progres sheet sudah 1 tapi isinya tidak tergambar.
- **Dugaan penyebab:** animasi buka tetap bisa habis tanpa ada frame yang benar-benar tergambar (jam animasi Compose jalan lewat Choreographer walau jendela belum tampil), jadi isi pemutar yang baru dikomposisi tidak ikut tergambar. Belum dikonfirmasi di perangkat.
- **Sekarang:** buka dari luar app (Dynamic Island, widget, notifikasi) memasang pemutar langsung terbuka tanpa animasi (`PlayerSheetState.jumpTo`), jadi tidak ada animasi yang bisa habis tanpa terlihat. Gambar ulang dipaksa tiap 50 ms selama ~0,8 detik (sebelumnya sekali). Ketuk pemutar mini di dalam app, tarik, dan tutup tetap beranimasi seperti biasa.
- **Tidak diubah:** `IslandOverlay.openApp`, gestur sheet, urutan menunggu RESUMED + satu frame + 80 ms.
- File: `OlyunoRoot.kt`, `PlayerSheet.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Cek ketuk kartu besar Dynamic Island berulang kali dari beranda, halaman lain, layar baru menyala, dan app dimatikan dari recent. Kalau masih abu-abu rata tanpa pemutar, kirim logcat saat kejadian (filter `app.tunes`): berarti penyebabnya bukan di animasi.

---

## Perbaikan: Recap menutupi seluruh layar, tombol Bagikan Recap berfungsi, menu jadi "Statistik & Recap"

- **Sebelumnya:**
  - Halaman Recap tidak sampai ke tepi layar: status bar dan bilah navigasi tampak abu-abu gelap, dan di bawahnya terlihat halaman Olyuno di belakang (sampul lagu) seperti bolong.
  - Tombol "Bagikan Recap" tidak bereaksi. Ketukan malah ditangkap zona ketuk kiri / kanan (pindah slide) yang digambar di atas isi slide, jadi tombol tidak pernah menerima ketukan. Di separuh kanan, ketukan itu bahkan menutup Recap karena itu slide terakhir.
  - Menu dan judul halaman hanya "Statistik", padahal di dalamnya ada Recap.
- **Sekarang:**
  - Jendela Recap digambar penuh sampai ke tepi atas dan bawah layar, tanpa peredup, dengan status bar dan bilah navigasi transparan (juga di area poni). Ikon bilah tetap mengikuti terang / gelapnya Recap.
  - Zona ketuk kiri / kanan dipindah menjadi pendeteksi ketukan di pembungkus pager (bukan lapisan di atasnya). Tombol di dalam slide menerima ketukan lebih dulu, jadi "Bagikan Recap" berfungsi. Ketuk kiri / kanan untuk pindah slide tetap sama (di luar 150dp atas dan bawah), begitu juga geser dan ketuk kanan di slide terakhir untuk menutup.
  - Nama menu di tab Anda dan judul halamannya jadi "Statistik & Recap" (English: "Statistics & Recap"). Deskripsi menu untuk Olyuno AI ikut diperbarui.
- **Tidak diubah:** pembuatan gambar dan menu berbagi (`shareRekapImage`, FileProvider), isi dan animasi slide, bilah atas (progres, pilih periode, tombol tutup).
- File: `RecapPage.kt`, `AndaScreen.kt`, `StatisticsScreen.kt`, `EnglishStrings.kt`, `LyricsAnalyzer.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Cek Recap di keempat warna tampilan (bawah dan atas tidak lagi tampak halaman belakang, ikon status dan navigasi terbaca), navigasi 3 tombol dan gestur, layar berponi, ketuk kiri / kanan di tengah layar, tombol periode dan tutup, tombol Bagikan Recap (menu berbagi muncul dan gambar terkirim), serta judul "Statistik & Recap" di menu dan di halamannya (tidak terpotong) dalam bahasa Indonesia dan English.

---

## Perbaikan: Pemutar langsung muncul saat dibuka dari kartu Dynamic Island (tidak perlu diketuk dulu)

- **Sebelumnya:** mengetuk kartu besar Dynamic Island saat Olyuno ada di latar kadang hanya membuka halaman gelap (lapisan peredup tanpa layar pemutar, tab dan pemutar mini hilang) dan pemutar baru muncul setelah layar disentuh.
- **Dugaan penyebab:** permintaan buka pemutar dari Dynamic Island langsung memulai animasi buka sementara aplikasi belum tampil. Animasi (320 ms) bisa selesai saat jendela belum tergambar, jadi layar tertinggal di keadaan akhir yang belum digambar sampai ada sentuhan yang memicu gambar ulang. Penyebabnya belum dikonfirmasi di perangkat.
- **Sekarang:** buka pemutar menunggu aplikasi benar-benar tampil (RESUMED), satu frame tergambar, jeda singkat 80 ms, baru animasi buka dimulai, lalu gambar ulang didorong. Berlaku sama untuk buka dari widget dan notifikasi (jalurnya satu: `openPlayerRequest`).
- **Tidak diubah:** `IslandOverlay.openApp`, animasi dan gestur sheet pemutar, ketukan di dalam aplikasi.
- File: `OlyunoRoot.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Cek ketuk kartu besar Dynamic Island dari beranda, dari halaman lain, saat layar baru dinyalakan, dan saat app dimatikan dari recent lalu dibuka lewat Dynamic Island; juga widget dan notifikasi. Kalau masih gelap tanpa pemutar, kirim logcat saat kejadian (filter `app.tunes`).

---

## Perubahan: Placeholder kolom cari kini hidup dan khas Olyuno, kolom di tab Cari dan Daftar lagu jadi pil tipis

- **Sebelumnya:** kolom cari memakai teks placeholder polos satu warna: "Cari lagu, artis…" di tab Cari, "Cari di sini" di Disukai / Terakhir dilihat / Playlist / Diunduh / Lagu perangkat / Koleksi, "Ketik bagian lirik…" di dialog Cari lirik, dan kolom ubah teks di Cari lagu (mikrofon) tanpa placeholder sama sekali.
- **Sekarang:** satu komponen baru `SearchPlaceholder` dipakai di semua kolom cari. Kata depan ("Cari") diam berwarna redup, lalu satu kata contoh berganti pelan dari bawah ke atas (sekitar tiap 3,4 detik, kecuali dialog Cari lirik yang tetap) dengan warna sedikit lebih tegas. Hanya hitam-putih mengikuti tema, tanpa ikon tambahan, tanpa efek ketik, tanpa kursor palsu.
  - **Tab Cari:** "Cari lagu" > "Cari artis" > "Cari album" > "Cari playlist" > "Cari potongan lirik".
  - **Daftar lagu** (Disukai, Terakhir dilihat, Playlist, Diunduh, Lagu perangkat, Koleksi): "Cari judul" > "Cari artis" > "Cari di 128 lagu" (jumlah lagu sungguhan di halaman itu; tidak tampil kalau daftar kosong).
  - **Playlist saya:** "Cari nama playlist" > "Cari di 12 playlist".
  - **Dialog Cari lirik:** tidak bergantian, teks tetap "Cari bagian lirik…" (sebelumnya "Ketik bagian lirik…").
  - **Bentuk dan ukuran kolom (tab Cari, daftar lagu, Playlist saya, Koleksi, Cari lagu mikrofon):** kolom tidak lagi `OutlinedTextField` / `TextField` Material setinggi 56dp. Kini kolom buatan sendiri `OlyunoSearchField` (`SearchField.kt`): pil berlatar tipis setinggi 44dp, teks dan ikon sedikit lebih kecil (15sp, ikon 20dp), garis tepi super tipis yang tidak menebal saat fokus. Lebar kiri-kanan tetap sama seperti sebelumnya. Dialog Cari lirik tidak berubah ukuran.
  - **Cari lagu (mikrofon), saat teks diedit:** placeholder baru "Judul atau potongan lirik" (diam, tidak bergantian).
- **Perilaku:** kalau "Animasi smooth" mati, kata berganti langsung tanpa gerak. Timer hanya jalan selama kolom kosong; begitu mengetik, placeholder lepas dan timer berhenti, jadi tidak membebani baterai. Ganti bahasa Indonesia / English ikut otomatis.
- **Tidak diubah:** bentuk kolom dialog Cari lirik dan kolom ubah teks di Cari lagu, pencarian, saran, riwayat, "Tanya Olyuno" (itu kolom obrolan AI, bukan pencarian).
- File: `SearchPlaceholder.kt` (baru: `SearchPlaceholder`, `songSearchWords`, `playlistSearchWords`), `SearchField.kt` (baru: `OlyunoSearchField`, `SearchFieldIcon`, `SearchFieldIconButton`), `SearchScreen.kt`, `ListSearch.kt` (`SearchableTopBar` dapat parameter opsional `hintWords`; pembantu warna dan garis tepi lama dihapus), `CollectionScreen.kt`, `LyricsSearchSheet.kt`, `SongFinderPage.kt`, `IosDialog.kt` (`IosTextField` dapat parameter opsional `placeholderContent`, bawaannya sama jadi pemakai lain tidak berubah), `PlaylistUi.kt`, `LibraryScreen.kt`, `DeviceSongsPage.kt`, `DownloadsScreen.kt`, `EnglishStrings.kt` (10 teks baru, "Ketik bagian lirik…" diganti "Cari bagian lirik…"). Teks lama "Cari lagu, artis…" dan "Cari di sini" di `EnglishStrings.kt` sekarang tidak terpakai (dibiarkan).
- Catatan: belum dibuild dan diuji di perangkat. Cek di keempat warna tampilan (kata contoh terbaca, pil tidak menyatu dengan latar, terutama Putih dan Ikuti sistem), tinggi 44dp nyaman diketuk, kursor dan seleksi teks, teks panjang tidak menabrak tombol hapus, font iOS dan font sistem dengan ketebalan besar, dan kolom di bar atas daftar tidak terpotong, kata berganti mulus tanpa kolom melompat, kata panjang ("Cari di 1234 lagu", English) tidak terpotong di bar atas yang sempit dan landscape, font iOS dan font sistem, "Animasi smooth" mati, placeholder hilang saat mengetik dan muncul lagi saat dihapus, dan bahasa English.

---

## Perubahan: Modal "Cari lirik" kini memakai gaya dialog Olyuno yang bersih

- **Sebelumnya:** modal "Cari lirik" berupa kartu putih dengan kolom isian bergaris tebal hitam (OutlinedTextField), ikon kaca pembesar, judul rata kiri, dan tanpa tombol tutup. Warnanya memakai gaya sheet (putih bersemburat aksen di mode Ikuti sistem), beda dengan dialog Olyuno lain.
- **Sekarang:** bahasa desain yang sama dengan dialog Olyuno lain (`IosDialog`): kartu membulat 22dp berwarna permukaan tema, judul di tengah, kolom isian berlatar tipis tanpa garis tepi (`IosTextField`, dengan tombol hapus kecil di kanan saat ada tulisan), garis tipis pemisah, hasil dipisah garis tipis berinset, jumlah hasil sebagai keterangan kecil di atas daftar, keterangan kosong ("Ketik kata atau kalimat ..." / "Tidak ditemukan") di tengah area hasil, dan tombol "Tutup" penuh lebar di bawah. Kata yang cocok tetap ditebalkan berwarna aksen, waktu baris dan terjemahan tetap tampil.
- **Ukuran kartu:** pendek secukupnya saat belum ada hasil (kosong atau tidak ditemukan), lalu tumbuh dengan halus sesuai jumlah hasil sampai maksimal 2/3 tinggi layar; sesudah itu hanya daftar hasil yang bergulir. Sebelumnya tinggi kartu selalu tetap.
- **Tidak diubah:** pencarian (`searchLyricLines`), fokus otomatis ke kolom isian, tombol cari di keyboard menutup keyboard, memilih hasil membawa lirik ke baris itu, dan teks (semua sudah ada terjemahan Inggris-nya).
- File: `LyricsSearchSheet.kt`, `IosDialog.kt` (`IosButton` jadi `internal`; `IosTextField` dapat parameter opsional `trailingIcon`, `keyboardOptions`, `keyboardActions` yang bawaannya sama seperti sebelumnya, jadi pemakai lain tidak berubah).
- Catatan: belum dibuild dan diuji di perangkat. Cek di keempat warna tampilan (terutama Ikuti sistem yang sebelumnya putih), keyboard terbuka (kartu tidak tertutup), kartu memendek lagi saat tulisan dihapus, hasil banyak (tinggi berhenti di 2/3 layar, gulir mulus, garis pemisah rapi), hasil dengan terjemahan, lagu tanpa waktu per baris (tanpa kolom waktu), landscape, tombol hapus, dan tombol Tutup.

---

## Perbaikan: Lirik BiniLyrics, Lyrics Plus, dan LRCLIB memilih versi lagu yang benar (bukan versi live, remix, atau medley)

- **Sebelumnya:** lagu yang durasinya di pemutar jauh beda dari versi album (mis. Despacito video klip 4:42 vs album 3:50) hanya bisa cocok dengan versi lain yang kebetulan durasinya dekat. BiniLyrics memakai "Despacito (Live)" atau medley dengan penyanyi lain (liriknya beda susunan dan tidak lengkap), sedangkan versi resminya dibuang karena selisih durasi lebih dari 8 detik. Lagu yang tidak punya kandidat sedekat itu jadi kosong ("Lirik tidak tersedia"). Lyrics Plus menerima balasan server apa adanya, termasuk versi lain.
- **Sekarang:**
  - **BiniLyrics:** judul yang persis sama diutamakan. Versi lain (Live, Remix, Versión ..., Acoustic, Cover, Karaoke, Instrumental, Medley, dst.) dan gabungan "Lagu A & Lagu B" dibuang walau durasinya dekat. Waktu per kata diutamakan di atas per baris, dan entri tanpa waktu (`timing_type` none) diturunkan. Kalau tidak ada yang durasinya pas, versi resmi dengan judul persis dan artis cocok tetap dipakai (hanya saat longgar: pilihan layanan manual atau tahap kedua Otomatis, selisih durasi maksimal sekitar 40% sampai 70%). Geseran waktu lirik per lagu bisa merapikan sisanya.
  - **LRCLIB:** aturan versi lain dan cadangan durasi jauh yang sama. Kandidat yang durasinya pas tetap selalu menang.
  - **Lyrics Plus:** balasan ditolak kalau judul pilihan server jelas versi lain, atau kalau waktu liriknya berjalan lebih dari 15 detik melewati akhir lagu. Teks tiap potongan kata kini diambil dari teks baris aslinya (spasi dan tanda baca persis), dan baris yang potongannya tidak cocok dengan teks barisnya jadi per baris saja, bukan menampilkan kata yang rusak. Aksen disatukan ke satu bentuk Unicode (NFC) di Lyrics Plus dan BiniLyrics supaya cocok.
  - Cache lirik lama diabaikan (versi cache 4 ke 5), supaya lagu yang sebelumnya tersimpan dengan versi live dimuat ulang.
- **Tidak diubah:** mode Otomatis tahap ketat (hanya durasi pas), Better Lyrics, pemilihan pemenang Otomatis (`pickBest`), geseran waktu per lagu.
- File: `LyricsRepository.kt` (`fetchBiniOnce`, `pickBest` LRCLIB, `fetchLyricsPlusOnce`, `isAltVersion`, `TtmlParser.decode`, `LyricsPlusParser`).
- Catatan: belum dibuild dan diuji di perangkat. Peringkat BiniLyrics sudah disimulasikan dengan daftar hasil asli untuk Despacito (durasi 282 detik: versi resmi 230 detik per kata terpilih; live dan medley tidak lagi). Cek Despacito di BiniLyrics, Lyrics Plus, dan Otomatis, lagu dengan versi live atau remix, lagu yang tadinya kosong di BiniLyrics, geseran waktu per lagu, dan apakah teks seperti "mirándote" sudah utuh. Penyebab spasi di tengah kata itu belum terkonfirmasi (bisa dari data sumber); kalau masih muncul, kirim balasan mentah layanannya.

---

## Perbaikan: Slider durasi di pemutar tidak lagi bergetar (getaran haptic dihapus)

- **Sebelumnya:** garis durasi di halaman pemutar memberi getaran haptic saat mulai digeser, saat dilepas, dan saat diketuk.
- **Sekarang:** tidak ada getaran sama sekali di garis durasi (mulai geser, lepas, ketuk). Perilaku seek-nya sama persis.
- **Tidak diubah:** slider lain (CleanSlider, GuardedSlider, volume, slider Bagikan video) memang tidak pernah memberi getaran. Getaran tekan lama di Beranda dan Mood tidak disentuh.
- File: `SeekBar.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Cek geser, lepas, dan ketuk di garis durasi, tidak boleh ada getaran.

---

## Perbaikan: Judul lagu di kartu Dynamic Island tidak bergetar saat kartu membesar atau mengecil

- **Sebelumnya:** selama animasi kecil ke besar dan sebaliknya, ukuran font judul diganti tiap frame (12sp ke 16sp) bersama lebar teks, sehingga huruf bergetar dan titik "..." loncat.
- **Sekarang:** font judul dipasang sekali di ukuran besar dan mengecil ke ukuran mini lewat skala (pivot di kiri tengah). Lebar tata letak dibagi skala, jadi lebar yang terlihat tetap sama seperti dulu (120dp saat mini sampai lebar kartu dikurangi 168dp saat besar), dan posisi atas judul dikoreksi supaya tidak bergeser. Ukuran font hanya diganti kalau pengaturan skala teks berubah.
- **Tidak diubah:** posisi, lebar, warna, marquee judul saat kartu besar terbuka penuh, artis, cover, dan equalizer.
- File: `IslandOverlay.kt` (`applyFraction`, `titleSizeSp`).
- Catatan: belum dibuild dan diuji di perangkat. Cek buka dan tutup kartu berkali-kali dengan judul pendek dan panjang, skala teks Dynamic Island kecil dan besar, judul mini tetap tajam, dan marquee saat kartu besar terbuka penuh.

---

## Perubahan: Baris lirik kartu besar Dynamic Island bergeser otomatis, bisa digeser manual, dan menyorot per kata

- **Sebelumnya:** baris lirik di kartu besar dipotong dengan "..." kalau kepanjangan, dan hanya mengganti baris per baris (tidak pernah per kata).
- **Sekarang (`IslandLyricView`, baru):**
  - **Tidak ada "...":** baris yang muat tampil di tengah; baris yang kepanjangan bergeser ke kanan sendiri mengikuti nyanyian, dengan pudar halus di tepi kiri dan kanan.
  - **Geser otomatis:** kalau layanan lirik punya waktu per kata, geseran menjaga sorotan sekitar 40% dari kiri; kalau hanya per baris, geseran merata sepanjang durasi baris (mulai sedikit setelah baris tampil, selesai sebelum baris berikutnya).
  - **Geser manual:** baris panjang bisa digeser dengan jari (ada luncuran sesudah dilepas). Geser otomatis lanjut lagi 3 detik setelah jari dilepas. Gerakan menegak tetap diserahkan ke kartu (tarik turun / sapu naik), ketukan tanpa geser tetap diteruskan ke kartu, dan baris pendek tidak menangkap sentuhan sama sekali.
  - **Sinkron per kata:** kalau layanan lirik mendukung waktu per kata / suku kata (mis. Lyrics Plus, atau hasil Otomatis yang memilih per kata), sorotan menyapu huruf demi huruf di kartu besar, dengan rumus waktu huruf yang sama dengan layar lirik. Layanan per baris tetap tampil terang penuh seperti sebelumnya.
- **Tidak diubah:** pemilihan dan pemuatan lirik, geseran waktu lirik per lagu, animasi ganti baris (naik 7dp sambil muncul), tinggi baris kartu, dan saklar "Tampilkan lirik".
- Teks deskripsi saklar "Tampilkan lirik" di pengaturan Dynamic Island diperbarui (Indonesia dan English).
- File: `IslandLyricView.kt` (baru), `IslandOverlay.kt` (TextView diganti `IslandLyricView`, `updateLyric` mengirim kata dan akhir baris, ticker memanggil `kick()`), `DynamicIslandPage.kt`, `EnglishStrings.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Cek baris pendek (tetap di tengah, tidak menangkap sentuhan), baris panjang per baris dan per kata, geser manual lalu lepas (lanjut otomatis setelah 3 detik), geser menegak dari baris (kartu tetap bisa ditarik / disapu), ketukan di baris, jeda dan lanjut putar, ganti lagu saat menggeser, baris sama berurutan, dan keempat gaya serta warna kartu (pudar tepi di gaya Kaca).

---

## Perubahan: Slider bawaan Material diganti slider bersih (gaya garis durasi)

- **Sebelumnya:** slider di Tema, pemilih warna, Ekualiser, Crossfade, widget, dan Dynamic Island memakai tampilan bawaan Material (bulatan 20dp dengan garis tipis polos).
- **Sekarang (`CleanSlider`):** garis membulat 6dp yang membesar jadi 14dp saat ditekan, isian mengikuti warna tombol terpilih (hitam di tampilan terang, putih di gelap), tanpa bulatan, dan gelembung nilai muncul di atas jari saat digeser.
  - **Ketebalan font dan Crossfade (bertahap):** titik di tiap langkah; titik di dalam isian membalik warna.
  - **Ekualiser:** isian mulai dari 0 dB ke kiri atau kanan dengan penanda tengah. Ujung di titik tengah rata, hanya ujung yang mengikuti jari yang membulat (sesuai permintaan). Penguat bass memakai isian biasa.
  - **Pemilih warna:** garis berupa gradasi warna asli (Rona pelangi; Kejenuhan dan Kecerahan mengikuti rona dan warna saat ini) dengan gagang cincin putih berisi warna terpilih.
  - **Dynamic Island:** garis bersih tanpa gelembung (nilai sudah tampil di kapsul atas).
- **Perilaku sentuh sama:** ketuk dan geser dari mana saja dengan guard yang sama; gestur dipisah jadi `sliderGuard` (dipakai `GuardedSlider` dan `CleanSlider`). Slider yang dinonaktifkan tampil redup dan tidak bisa disentuh. Pembaca layar mendapat nilai dan bisa menggeser.
- **Tidak diubah:** garis durasi pemutar, volume perangkat, garis progres mini player, dan slider klip di Bagikan video.
- File: `CleanSlider.kt` (baru), `GuardedSlider.kt` (gestur dipisah ke `sliderGuard`), `ThemePage.kt`, `AppearancePage.kt`, `EqualizerScreen.kt`, `PlaybackSettingsPage.kt`, `DynamicIslandPage.kt`, `WidgetConfigActivity.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Cek di keempat warna tampilan, terutama gelembung nilai di dekat tepi layar, titik langkah (font, Crossfade), isian Ekualiser ke kiri dan kanan (ujung tengah rata), gradasi pemilih warna, Ekualiser mati (redup), dan widget (Activity terpisah, tema sendiri).

---

## Perubahan: Slider bisa disentuh lalu digeser dari mana saja (loncat ke jari, tetap ada guard)

- **Sebelumnya:** ketuk sudah melompat, tapi geser hanya bisa dimulai dari dekat gagang; sentuh di tempat lain lalu geser tidak melakukan apa-apa, dan ketukan yang jarinya sedikit bergeser ditolak.
- **Sekarang:** sentuh bagian mana pun pada slider lalu geser mendatar: begitu geseran jelas (melewati ambang sentuh dan lebih mendatar daripada menegak), slider langsung loncat ke jari dan mengikutinya sampai dilepas. Ketuk tetap melompat.
- **Cara kerja:** nilai sekarang dihitung dari posisi jari oleh gestur `GuardedSlider` sendiri (callback slider Material tidak dipakai lagi), jadi ketuk dan geser memakai guard yang sama dan bisa menempel ke langkah pada slider bertahap. Kalau sentuhan dibatalkan di tengah geseran, nilai terakhir tetap disimpan.
- **Guard tetap ada:** gerakan menegak lebih dulu (scroll) tidak menggeser slider, sentuhan dua jari, tekan lama, dan sentuhan yang diambil scroll induk (termasuk menyentuh untuk menghentikan scroll yang meluncur) tidak mengubah nilai. Loncat ke jari baru terjadi setelah geseran mendatar terbukti disengaja, bukan saat jari baru menyentuh.
- **Garis durasi pemutar:** geseran kini juga loncat ke jari (dulu relatif); lagu pindah saat jari dilepas.
- **Tidak berubah:** `Slider` Material biasa (Crossfade, Bagikan video, Widget) dan garis progres mini player.
- File: `GuardedSlider.kt`, `SeekBar.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Cek sentuh di ujung lalu geser ke tengah (harus loncat dan mengikuti), geser vertikal dari atas slider di halaman yang bisa di-scroll (tidak boleh mengubah nilai), geser mendatar sedikit miring, slider bertahap (font), dan Ekualiser mati.

---

## Perubahan: Slider bisa diketuk di mana saja untuk langsung loncat ke titik itu (tetap ada guard)

- **Sebelumnya:** slider yang memakai `GuardedSlider` dan garis durasi pemutar tidak bereaksi pada ketukan; nilai hanya berubah lewat geseran dari dekat gagang.
- **Sekarang:** ketuk bagian mana pun pada slider = nilai langsung loncat ke titik itu (garis durasi: lagu langsung pindah ke titik itu, dengan getar halus). Slider bertahap (mis. ketebalan font) menempel ke langkah terdekat.
- **Guard tetap ada.** Ketukan hanya dihitung kalau: satu jari, jari tidak bergeser lebih dari ambang sentuh, dilepas sebelum batas tekan lama, dan sentuhan tidak diambil scroll induk (menyentuh untuk menghentikan scroll yang masih meluncur tidak dihitung). Gerakan menegak, sentuhan dua jari, dan tekan lama tetap tidak mengubah nilai. Geser tetap hanya boleh dimulai di dekat gagang (garis durasi: geseran relatif dari mana saja, seperti sebelumnya).
- **Dipakai di:** garis durasi pemutar, volume perangkat, ketebalan font (Tema), Rona/Kejenuhan/Kecerahan (pemilih warna), band Ekualiser dan Penguat bass, serta slider Dynamic Island.
- **Perbaikan kecil:** titik gagang di `GuardedSlider` sekarang memperhitungkan lebar gagang (volume memakai gagang 14dp), jadi area pegang gagang lebih pas. Slider yang dinonaktifkan (mis. Ekualiser mati) tidak bisa diketuk.
- **Tidak berubah:** `Slider` Material biasa (Crossfade, Bagikan video, Widget) memang sudah bisa diketuk dan tidak punya guard, jadi tidak disentuh. Garis progres mini player tidak diberi ketuk-loncat karena ketukan di sana membuka pemutar.
- File: `GuardedSlider.kt` (parameter baru `thumbWidth`), `SeekBar.kt`, `DeviceVolume.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Cek ketuk di awal, tengah, dan ujung tiap slider; ketuk saat daftar masih meluncur (tidak boleh lompat); geser vertikal dari atas slider di halaman yang bisa di-scroll; slider bertahap (font) menempel ke langkah; Ekualiser mati.

---

## Perbaikan: Slider durasi di halaman pemutar lebih halus dan bebas bug

- **Bug yang diperbaiki:**
  - **Kedip mundur setelah digeser:** begitu jari dilepas, garis langsung kembali ke posisi lama lalu melompat maju (posisi pemutar baru terbaca setelah sampai 500 ms). Sekarang posisi hasil geseran ditahan sampai pemutar benar-benar pindah (maks. 1,5 detik).
  - **Garis penuh saat lagu belum punya durasi:** posisi dipaksa ke angka 1 sehingga garis terisi penuh. Sekarang garis kosong, waktu tampil `-:--`, dan garis tidak bisa digeser.
  - **Progres melompat tiap setengah detik:** pemutar hanya melapor tiap 500 ms dan garis langsung loncat. Sekarang progres bergeser linear mulus, dan tidak ada sapuan mundur saat ganti lagu.
  - **Posisi geser terbawa ke lagu berikutnya:** kalau lagu berganti saat jari masih menggeser, nilai lama ikut. Sekarang keadaan geser di-reset per lagu.
  - **Gagang tak terlihat sulit dipegang dan bisa melompat:** slider Material hanya bisa digeser kalau sentuhan jatuh dalam 24dp dari gagang yang tidak tampak, dan posisi bisa meloncat ke jari. Sekarang geseran relatif (seperti garis progres mini player): sentuh di mana saja pada strip, garis tidak melompat.
  - **Tidak ada petunjuk aksesibilitas:** sekarang ada deskripsi "Durasi lagu" dan nilai progres untuk pembaca layar, yang juga bisa menggeser.
- **Tampilan:** ujung isian membulat (di awal lagu tetap bulat), garis membesar 4dp ke 12dp saat ditekan atau digeser, waktu di bawahnya ikut posisi jari dan menebal saat aktif (angka lebar tetap, tidak bergoyang), getar halus saat mulai dan selesai menggeser.
- **Tidak berubah:** ketukan biasa dulu tidak memindahkan posisi (sekarang melompat, lihat perubahan di atas), gerakan menegak (scroll dan tarik tutup pemutar) tetap tidak menggeser, warna mengikuti tampilan seperti sebelumnya, tinggi area sentuh tetap 48dp.
- File: `SeekBar.kt` (baru), `NowPlayingScreen.kt` (`SeekSection` memakai `SeekBar`), `EnglishStrings.kt`. `GuardedSlider.kt` tidak diubah (masih dipakai Ekualiser, volume, dll).
- Catatan: belum dibuild dan diuji di perangkat. Cek geser lalu lepas (tidak boleh kedip mundur), geser di tengah scroll daftar (halaman pemutar potret), tarik tutup pemutar dari dekat garis, ganti lagu saat menggeser, lagu tanpa durasi, mode lanskap, dan keempat warna tampilan.

---

## Perubahan: Ketuk tombol Lirik lagi untuk kembali ke halaman pemutar

- **Sebelumnya:** di halaman lirik, tombol Lirik (paling kiri di bilah bawah pemutar) yang sedang aktif tidak melakukan apa-apa saat diketuk lagi; kembali ke pemutar hanya lewat tombol Kembali atau mengetuk Antrean.
- **Sekarang:** ketuk Lirik saat halaman lirik terbuka = tutup lirik dan kembali ke halaman pemutar (sampul, kontrol, daftar), sorotan tombol hilang. Persis sama dengan tombol Kembali. Ketuk Lirik dari halaman pemutar tetap membuka lirik dan menyorot tombolnya, jadi tombolnya berfungsi sebagai saklar buka/tutup.
- **Tidak berubah:** Antrean (dari lirik menutup lirik lalu menggulir ke antrean), Bagikan (aksi sekali ketuk), tombol Kembali, dan perilaku layar penuh lirik (bilah bawah tersembunyi saat tidak disentuh).
- File: `NowPlayingScreen.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Cek ketuk Lirik berkali-kali (buka-tutup-buka) di mode potret dan lanskap, dan sorotan tombol setelah kembali.

---

## Perbaikan: Lirik Otomatis tidak lagi memakai waktu versi lagu lain

- **Gejala:** lagu yang punya beberapa versi (contoh: "Love Me Not" Ravyn Lenae 3:39 dan unggahan lain 3:34 / 4:12 / slowed) kadang dapat lirik yang sinkronnya milik versi satunya, jadi baris lirik tidak pas dengan suara.
- **Penyebab:** tiap layanan lirik punya percobaan kedua **tanpa durasi** (server memilih versi apa saja), dan pencarian cadangan menerima selisih durasi sampai 8 detik. Di mode Otomatis, hasil seperti itu bisa menang atas lirik yang durasinya pas.
- **Perbaikan:** Otomatis sekarang dua tahap. Tahap 1 (ketat): semua layanan ditanya hanya dengan durasi lagu, tanpa percobaan ulang tanpa durasi, dan selisih durasi yang diterima maksimal 3 detik (LRCLIB dan BiniLyrics). Kalau ada hasil, pemenangnya dipilih dari situ. Tahap 2 (longgar, perilaku lama): hanya dipakai kalau tahap 1 kosong, supaya lagu yang durasinya agak beda di sumber tetap punya lirik (selisih sampai 8 detik, geser waktu per lagu masih bisa merapikan).
- **Tidak berubah:** memilih satu layanan secara manual tetap memakai perilaku longgar seperti sebelumnya; aturan penilaian di `pickBest` (per kata, per baris, dibuang kalau menyimpang) tidak diubah.
- **Cache:** kunci cache lirik Otomatis naik dari `auto2` ke `auto3`, jadi lirik Otomatis yang sudah tersimpan (termasuk yang salah versi) diunduh ulang sekali saat lagunya diputar. Cache layanan yang dipilih manual tidak terpengaruh.
- File: `LyricsRepository.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Batasan: kalau tidak ada layanan yang punya lirik untuk durasi pas dan hanya versi lain yang ada, lirik versi lain tetap tampil (tahap 2); layanan seperti Better Lyrics dan Lyrics Plus tidak mengembalikan durasi, jadi cocoknya hanya bergantung parameter durasi yang dikirim. Cek terutama "Love Me Not" 3:39 dan 3:34, serta lagu yang durasi YouTube Music-nya beda 1-3 detik dari sumber lirik.

---

## Perbaikan: Recap putih modern, hitam tidak menyatu di tampilan gelap

- **Sebelumnya:** Recap, tombol Recap di Statistik, dan gambar bagikan selalu navy gelap, tidak peduli Warna tampilan yang dipilih.
- **Sekarang ikut Warna tampilan:**
  - **Putih / Ikuti sistem terang:** Recap putih bersih (gradasi sangat tipis ke abu kebiruan), teks hitam, kartu abu sangat muda berbingkai garis tipis, aksen hitam (batang, progres, tombol terpilih), kilau latar biru langit sangat lembut.
  - **Hitam / Ikuti sistem gelap:** tetap hitam, tapi berlapis: latar arang hampir hitam, kartu lebih terang (`#1C1D21`) dengan garis tepi putih tipis, jadi kartu, chip periode, tombol tutup, dan daftar tidak menyatu dengan latar. Aksen putih, tombol terpilih putih berteks hitam, kilau latar putih redup.
  - **Kustom:** ikut skema warna aktif (latar, kartu, teks, aksen), terang atau gelap otomatis.
- **Isi slide:** daftar Artis teratas dan 5 lagu teratas sekarang berupa kartu (bukan baris polos); tiga angka di slide waktu dan lencana "kali diputar" juga kartu; ikon pembuka dan tombol Bagikan Recap memakai warna kebalikan latar. Sampul lagu nomor 1 diberi garis tepi tipis.
- **Ikon status bar dan bilah navigasi** di Recap ikut terang/gelap Recap (jendela dialog punya pengaturan sendiri), jadi jam dan baterai tidak hilang di latar putih.
- **Tombol Recap di Statistik:** tidak lagi navy; kartu `surfaceContainerHigh` + garis tepi tipis, lingkaran ikon memakai `solidColors()`, kilau tipis tetap bergeser (diam bila Animasi smooth mati).
- **Gambar bagikan (`olyuno-recap.png`):** ikut terang/gelap yang sedang dipakai saat Recap dibuka (`RekapData.dark`): putih bersih dengan kartu abu muda, atau arang berlapis dengan kartu lebih terang.
- **Tidak berubah:** isi, animasi, urutan slide, perhitungan data, dan teks.
- File: `RecapPage.kt`, `StatisticsScreen.kt`, `RekapCard.kt`.
- Catatan: belum dibuild dan diuji di perangkat (Gradle tidak bisa jalan tanpa Android SDK). Cek di keempat mode (Ikuti sistem terang/gelap, Putih, Hitam, Kustom), terutama keterbacaan jam/baterai di status bar Recap putih, kontras kartu di mode Hitam, dan gambar bagikan di kedua tema.

---

## Perbaikan: Tombol dan chip terpilih hitam, menyesuaikan tampilan

- **Gejala:** chip terpilih (mis. "Datar" di Ekualiser) dan beberapa tombol berwarna abu-abu terang di tampilan terang; di tampilan lain ada yang putih di atas latar hitam sehingga menyatu.
- **Perbaikan:** helper baru `solidColors()` (`Components.kt`) memberi isian + warna isi dari skema warna aktif (`primary` / `onPrimary`): hitam di tampilan terang (Putih / Ikuti sistem terang), putih di tampilan gelap (Hitam / Ikuti sistem gelap), aksen turunan latar di Kustom. Selalu berlawanan dengan latar, jadi tidak pernah menyatu; teks di atas isian terang hitam tebal. Di layar pemutar mengikuti latar pemutar.
- **Dipakai di:** chip preset Ekualiser (terpilih, termasuk preset buatan sendiri) dan tombol "Simpan sebagai preset"; chip periode di Statistik (terpilih); tombol "Ikuti" di halaman artis (setelah mengikuti: abu-abu "Mengikuti"); chip pilihan di Dynamic Island (bayangan putih diganti isian); chip font di Tampilan (bingkai tebal diganti isian).
- **Sengaja tidak diubah:** kapsul tab navigasi (abu-abu transparan sesuai permintaan sebelumnya), tombol Acak (tetap abu-abu supaya Putar menonjol), dropdown bahasa Cari lagu, tombol "Atur ulang font" (garis tepi), avatar dan gelembung chat, serta kontrol di atas latar lirik/pemutar.
- File: `Components.kt`, `EqualizerScreen.kt`, `StatisticsScreen.kt`, `CollectionScreen.kt`, `DynamicIslandPage.kt`, `ThemePage.kt`.
- Catatan: belum dibuild dan diuji di perangkat. Cek di keempat mode (Ikuti sistem terang/gelap, Putih, Hitam, Kustom) terutama chip preset Ekualiser dan chip Dynamic Island.

---

## Fitur baru + perombakan: Statistik dan Recap dipisah, Recap baru, Statistik dan Streak lebih bersih

- **Dipisah:** menu di tab Anda sekarang bernama "Statistik" (dulu "Statistik & Rekap") dan membuka halaman Statistik. Di paling atas halaman ada tombol "Recap" (kartu bergradasi dengan kilau pelan yang bergeser); diketuk membuka Recap layar penuh. Kartu Rekap dan kartu Wrapped lama dihapus dari halaman Statistik (`WrappedPage.kt` dihapus, `RekapCard.kt` tinggal data + gambar bagikan).
- **Recap baru (`RecapPage.kt`, `RecapDialog`):** layar penuh ala story, enam slide: pembuka, waktu dengar (menit menghitung naik + batang equalizer bergerak + tiga angka), lagu nomor 1 (sampul "bernapas" dengan cahaya), tiga artis teratas (batang proporsi terisi), 5 lagu teratas, streak terpanjang + tombol Bagikan Recap. Latar satu lapis yang hidup: gradasi berganti halus tiap slide dan tiga cahaya melayang. Isi tiap slide muncul bertahap saat slide-nya dibuka, dan diputar ulang tiap kali dikunjungi. Ruas atas: segmen progres animasi, pilihan periode (Minggu ini / Bulan ini / Tahun ini / Semuanya, bawaan Tahun ini; ganti periode kembali ke slide pertama), dan tombol tutup. Ketuk kiri/kanan atau geser untuk pindah slide; ketuk kanan di slide terakhir menutup.
- **Animasi smooth:** saat dimatikan, gerakan yang berulang terus (cahaya latar, napas sampul, batang equalizer, kilau tombol) diam; hanya muncul bertahap yang tetap ada.
- **Statistik:** tombol Recap di atas, lalu kartu ringkasan periode (menit mendengarkan naik dari nol, Lagu, Hari aktif, kali diputar), baru daftar teratas. Kartu daftar muncul bertahap; tiga lagu teratas diberi lencana peringkat 1-3. Dropdown cakupan dan chip periode tidak berubah.
- **Streak:** hero dengan cahaya api yang berdenyut saat hari ini terhitung, angka naik dari nol, dan pil status (mulai / sudah terhitung / dengarkan musik); strip 7 hari minggu ini (Senin-Minggu); tiga kartu angka (Rekor terpanjang, Freeze, Total hari); progres hari ini beranimasi dan lebih tebal. Kalender bulanan, legenda, dan aturan freeze tetap.
- **Warna:** tanpa gradasi ungu-pink-oranye. Recap memakai keluarga navy (serumpun dengan logo) dengan satu aksen biru langit lembut untuk cahaya latar, batang equalizer, dan batang isi; tombol Recap di Statistik navy polos dengan kilau tipis; gambar bagikan ikut palet navy. Api Streak tetap oranye (warna api) dengan cahaya lebih redup.
- **Gambar bagikan:** judul gambar jadi "Recap", tombol "Bagikan Recap", file `olyuno-recap.png`.
- **Teks lain:** Olyuno AI (`LyricsAnalyzer.kt`) menyebut menu Statistik (berisi tombol Recap); kamus Inggris diperbarui.
- **File:** `RecapPage.kt` (baru), `WrappedPage.kt` (dihapus), `StatisticsScreen.kt`, `StreakUi.kt`, `RekapCard.kt`, `OlyunoRoot.kt`, `AndaScreen.kt`, `LyricsAnalyzer.kt`, `EnglishStrings.kt`.
- Catatan: belum dibuild dan diuji di perangkat (Gradle tidak bisa jalan tanpa Android SDK). Cek terutama: lancar tidaknya animasi latar Recap di HP lama, slide kosong saat periode tanpa data, dan tampilan hero Streak di mode Hitam/Kustom.

---

## Fitur baru: Simpan sebagai preset di Ekualiser

- **Apa:** di halaman Ekualiser ada tombol hitam "Simpan sebagai preset" di bawah slider, dengan teks "Atur ulang" di sisi kirinya (satu baris; tombol mengisi sisa lebar). Diketuk membuka modal khas Olyuno (`IosDialog`) berjudul "Simpan preset" dengan kolom "Nama preset" (maks. 24 karakter), tombol Batal dan Simpan (nonaktif kalau nama kosong). Preset yang tersimpan muncul sebagai chip di baris Preset, sesudah preset bawaan, dan langsung terpilih.
- **Isi preset:** level semua band + penguat bass (bass hanya kalau perangkat mendukung). Memilih chip menerapkan semuanya; kalau jumlah band perangkat beda, kurva diinterpolasi. Nama sama (tanpa membedakan huruf besar/kecil) menimpa preset lama, modal menampilkan keterangan "Preset dengan nama ini akan ditimpa.".
- **Hapus:** chip preset sendiri punya ikon silang kecil; diketuk membuka konfirmasi "Hapus preset?". Menghapus preset yang sedang dipilih mengosongkan pilihan preset (band tidak berubah).
- **Warna:** tombol hitam di tampilan terang; di tampilan gelap (Hitam/Kustom gelap) dibalik jadi putih dengan teks hitam supaya tidak lenyap di latar hitam. Chip terpilih memakai warna kebalikan yang sama dengan chip preset bawaan.
- **Penyimpanan:** SharedPreferences `equalizer`, kunci `custom_presets` (JSON). Tidak mengubah kunci lama.
- **File:** `EqualizerController.kt` (`CustomEqPreset`, `saveCustomPreset`, `applyCustomPreset`, `deleteCustomPreset`), `MainViewModel.kt`, `EqualizerScreen.kt`, `EnglishStrings.kt`.
- Catatan: belum dibuild dan diuji di perangkat (Gradle tidak bisa jalan tanpa Android SDK). Cek terutama: lebar tombol di layar sempit, chip nama panjang di baris yang bisa digeser, dan tampilan di mode Hitam/Kustom.

---

## Fitur baru: Baris lirik di kartu besar Dynamic Island

- **Apa:** kartu besar Dynamic Island menampilkan baris lirik yang sedang dinyanyikan, satu baris di bawah waktu seek bar dan di atas tombol kontrol (opsi B dari preview). Teks 14sp (ikut skala ukuran teks), warna teks utama kartu, satu baris dengan "…" kalau terlalu panjang. Ganti baris: baris baru naik 7dp sambil muncul (~320 ms). Baris jeda / instrumental tampil sebagai ♪.
- **Tinggi kartu:** bertambah 24dp (diskalakan mengikuti lebar kartu) hanya saat lagu punya lirik tersinkron; isi dan tombol turun 24dp lewat pegas baru `sL` (muncul dan hilang halus). Tanpa lirik tersinkron (tidak ditemukan, tidak sinkron, gagal muat) kartu tetap setinggi semula dan tidak ada baris. Jendela overlay ditambah 24dp di `windowH` supaya kartu yang lebih tinggi tidak terpotong.
- **Sumber dan waktu:** memakai `LyricsRepository.load` dengan layanan lirik yang dipilih pengguna, dan rumus baris aktif yang sama dengan layar lirik (`LrcParser.activeIndex`, lead 250 ms, ditambah geseran waktu per lagu dari `LyricsOffsetStore`). Pembaruan lewat ticker 250 ms yang sudah ada, jadi hanya jalan saat kartu besar terbuka.
- **Hemat data:** lirik hanya dimuat saat kartu besar dibuka (kartu kecil tidak mengunduh apa pun). Lagu yang sama tidak dimuat dua kali; ganti lagu membatalkan muat lama dan menutup baris lama. Kalau muat gagal atau belum ada, dicoba lagi di pembukaan kartu berikutnya.
- **Pengaturan:** saklar baru "Tampilkan lirik" di halaman Dynamic Island (setelah "Tampilkan nama lagu"), bawaan nyala, ikut "Reset tampilan". Mati = kartu besar seperti semula dan lirik tidak dimuat. Pratinjau kartu di halaman itu ikut menampilkan baris contoh dan tinggi tambahan.
- **File:** `IslandPrefsStore.kt` (pref `show_lyrics`), `MainViewModel.kt`, `DynamicIslandPage.kt`, `IslandPreview.kt`, `EnglishStrings.kt`, `IslandOverlay.kt` (parameter `showLyrics`, `loadLyrics`, `lyricsOffsetMs`), `PlaybackService.kt`.
- Catatan: belum dibuild dan diuji di perangkat (Gradle tidak bisa jalan tanpa Android SDK). Cek terutama: tinggi kartu saat lirik muncul/hilang, tombol tidak terpotong di lebar kartu kecil, dan baris panjang.

---

## Perbaikan: Toggle Sinkronisasi di Profil Anda tidak mepet kanan

- **Gejala:** di halaman Profil Anda, toggle Sinkronisasi berhenti sekitar 49dp sebelum tepi kanan kartu, tidak sejajar dengan email Akun Google dan ikon pensil di atasnya.
- **Penyebab:** `ProfileRow` (`ProfilePage.kt`) memakai label `weight(1f, fill = false)` ditambah `Spacer(weight(1f))`. Label pendek tidak memakai jatah ruangnya dan sisanya tidak dibagikan ke Spacer, jadi baris tidak terisi penuh dan toggle tidak terdorong ke tepi kanan.
- **Perbaikan:** `ProfileRow` sekarang memakai `Arrangement.SpaceBetween`: ikon dan label dikelompokkan di kiri (`weight(1f, fill = false)`), isi kanan (`trailing`) dibungkus `Row` sendiri dan selalu mentok kanan. Spacer berbobot dihapus. Berlaku untuk semua baris kartu Profil (Nama Olyuno, Akun Google, Sinkronisasi, Keluar).
- Catatan: belum dibuild dan diuji di perangkat; cek tampilan Nama Olyuno panjang dan email panjang setelah build.

---

## Perbaikan: Kartu kecil Dynamic Island bergeser ke kiri sesaat setelah kartu besar menutup

- **Gejala:** saat kartu besar menutup jadi kecil, kartu kecil terlihat meluncur ke kiri beberapa saat lalu kembali ke tengah.
- **Dugaan penyebab (belum diuji di perangkat):** di akhir penutupan, jendela overlay mengecil (lebar dan tinggi). Sebagian ROM (mis. MIUI) menganimasikan perubahan ukuran/posisi jendela overlay, jadi isi jendela tampak bergeser dulu baru menetap di tengah.
- **Perbaikan (`IslandOverlay.kt`):** `noMoveAnimation()` memasang `PRIVATE_FLAG_NO_MOVE_ANIMATION` (lewat refleksi, diabaikan kalau ROM tidak mengizinkan) dan `windowAnimations = 0` pada jendela island, di `attach()` dan setiap `syncWindow()` sebelum `updateViewLayout`. Ukuran jendela tetap hanya diubah saat kartu berganti mode, tidak tiap frame. Kalau masih bergeser setelah ini, penyebabnya bukan animasi jendela dan perlu rekaman layar untuk diperiksa lebih lanjut.

---

## Perbaikan: Tombol di layar pemutar mengikuti warna latar pemutar

- **Gejala:** Warna tampilan Putih membuat ikon tombol hitam, tapi latar layar pemutar berwarna gelap dari cover lagu, jadi tombol (acak, sebelumnya, putar/jeda, berikutnya, ulang, slider volume, tombol Lirik/Antrean/Bagikan, panah tutup, titik tiga) menyatu dengan latar.
- **Perbaikan:** `NowPlayingScreen.kt` mengisi `LocalPlayerBackdrop` (rata-rata gradien `palette.top` ke `palette.bottom`, dari cover lagu atau warna latar kustom). `playCircleColors()` di `Components.kt` memakainya hanya di dalam layar pemutar: latar gelap = ikon putih, latar terang = ikon hitam. Warna tampilan Hitam dan Putih sama-sama mengikuti latar di sini; Kustom tetap pakai warna aksen kalau kontrasnya terhadap latar minimal 3:1, kalau tidak hitam/putih; Ikuti sistem tidak berubah. Warna di luar layar pemutar (mini player, halaman lain) tidak berubah. Tombol di halaman lirik ikut karena memakai fungsi warna yang sama.
- Catatan: warna latar dihitung dari rata-rata gradien, bukan dari piksel sampul yang terlihat, jadi cover yang sangat terang di sebagian area tetap bisa kurang kontras di titik tertentu.

---

## Perbaikan: Ganti ikon aplikasi kadang tidak berubah di launcher

- **Penyebab:** ikon launcher baru hanya diterapkan saat sheet Ikon aplikasi ditutup (`DisposableEffect` di `AppIconSheet.kt`). Pesan "Ikon diganti ke …" muncul begitu ikon dipilih, tapi kalau sheet masih terbuka lalu pengguna langsung ke layar utama atau app lain, sheet tidak pernah ditutup, jadi launcher tidak pernah diberi tahu. Kalau sheet ditutup dulu, ikon berhasil; itu sebabnya hasilnya kadang berhasil kadang tidak.
- **Perbaikan:** `MainActivity.onStop()` sekarang juga memanggil `AppIcons.commit()` (dan menyegarkan widget) saat app tidak lagi terlihat. Penerapan saat sheet ditutup tetap ada; `commit()` tidak melakukan apa-apa kalau tidak ada yang berubah.
- Catatan: sebagian launcher (mis. MIUI) bisa butuh beberapa detik untuk memuat ulang ikon setelah alias berganti.

---

## Perbaikan: Kartu besar Dynamic Island terpotong di kiri, kanan, dan atas

- **Gejala:** di layar utama (terlihat di MIUI), kartu besar Dynamic Island terpotong: sampul terpotong di kiri, equalizer terpotong di kanan, sudut kartu tampak kotak, dan teks waktu seek bar terpotong.
- **Penyebab (dugaan kuat dari gejalanya, belum diuji di perangkat):** jendela overlay memakai `WRAP_CONTENT`, dan ukurannya tidak ikut membesar saat kartu melebar lewat `layoutParams` pada tiap frame animasi pegas, jadi kartu digambar lebih lebar dari jendelanya dan dipotong tepi jendela.
- **Perbaikan (`IslandOverlay.kt`):** jendela sekarang berukuran pasti. `windowW`/`windowH` menghitung ukuran: besar (lebar kartu besar + ruang geser 44dp di tiap sisi, tinggi kartu besar + ruang tarik ke bawah) selama kartu terbuka atau masih bergerak, kecil (kartu mini) kalau sudah diam dan tertutup. `syncWindow()` dipanggil dari `renderAll()` dan hanya memanggil `updateViewLayout` saat mode berganti (bukan tiap frame). Ukuran juga dihitung ulang saat layar diputar. Animasi, pegas, dan geser tidak berubah.
- Efek samping: selama kartu terbuka, area sentuh jendela setinggi kartu besar plus sekitar 86dp di bawahnya (ruang tarik ke bawah); begitu kartu menutup dan diam, area sentuh kembali kecil.

---

## Perbaikan: Email di Profil Anda tampil penuh

- Baris **Akun Google** di `ProfilePage.kt` tidak lagi memotong email dengan "…". Teks email diukur lebih dulu (tanpa bobot, tanpa batas satu baris) dan rata kanan; email yang sangat panjang turun ke baris berikutnya, bukan terpotong.

---

## Perbaikan: Bagikan video tanpa lirik, dan pesan (toast) selalu di atas semua layar

- **Bagikan video (`ShareVideoPage.kt`):** teks "Lirik tersinkron belum tersedia untuk lagu ini" di pratinjau dan toast penolakan saat ketuk Bagikan/Simpan dihapus. Lagu tanpa lirik tersinkron tetap bisa dijadikan video (latar, sampul, judul, artis, watermark Olyuno); `LyricFrameRenderer` memang sudah mendukung nol baris. Kalau lirik masih dimuat, ketuk Bagikan hanya menampilkan "Memuat lirik…" supaya video tidak jadi tanpa lirik karena terlalu cepat. String lama dihapus dari `EnglishStrings.kt`.
- **Pesan (`TopMessageBar.kt`):** banner pesan sekarang digambar di jendela tersendiri (Dialog transparan, setinggi banner, tanpa fokus), dibuat saat pesan muncul, sehingga tampil di atas halaman, sheet, menu, dan dialog yang sedang terbuka. Sentuhan di luar banner tetap sampai ke layar di bawahnya. Geser ke atas untuk menutup tetap ada. Batas: dialog yang baru dibuka saat banner masih tampil (maks 3,2 detik) bisa menutupinya.
- **Toast sistem diganti banner** di `ShareExportManager.kt` (video disimpan/gagal, hanya saat aplikasi tampil; di latar belakang tetap Toast sistem) dan `ShareVideoActions.kt` ("Tidak ada aplikasi untuk berbagi"). Toast di `PlaybackService` dan `WidgetConfigActivity` tidak diubah (bukan bagian layar aplikasi).
- **Perbaikan build:** nama variabel `app` bentrok dengan nama package `app.tunes` (error "Unresolved reference 'tunes'") di `ShareExportManager.kt` (diperbaiki dengan `import app.tunes.ui.TopMessages`) dan `AppIconSheet.kt` (variabel `app` diganti `appCtx`, bug dari build sebelumnya).
- Tidak dikompilasi di sini (jaringan build mati); perlu dicek lewat build GitHub Actions.

---

## Perbaikan: Pemilihan layanan lirik Otomatis lebih pintar

- Urutan pilihan: per kata yang sehat, lalu per baris, lalu lirik polos. Per kata yang waktunya janggal tidak dipakai per kata (sorotan huruf dimatikan) dan kalah dari layanan per baris yang sehat.
- Layanan yang waktu barisnya menyimpang jauh dari beberapa layanan lain yang saling sepakat dianggap geser, dan kalah dari lirik polos. Lirik terpotong, baris bertumpuk, dan sinkron palsu hasil bagi rata ikut dinilai turun. Semua di `LyricsRepository.kt`.
- Pilihan Otomatis lama di cache dihitung ulang sekali.

---

## Perbaikan: Sheet kosong di mode Putih / Minimal Putih, dan "Akun Google" sekarang menampilkan email

- **Sheet (Ubah foto, menu titik tiga, pilihan, dll):** di Warna tampilan Putih (termasuk gaya Minimal Putih) dan Kustom terang, latar sheet putih tapi teks dan ikonnya ikut putih, jadi kosong. Sekarang warna teks sheet mengikuti terang/gelapnya tema (`SheetStyle.kt`). Ikuti sistem dan tema gelap tidak berubah.
- **Pencarian:** lagu yang sama (judul dan artis sama, beda videoId) tidak muncul dua kali lagi di Teratas dan Lainnya.
- **Profil Anda > Akun Google:** menampilkan email akun yang dipakai login, bukan nama akun. Kalau email belum terbaca saat login, akun lama mengambilnya sekali saat aplikasi dibuka (`Account.kt`, `AccountStore.kt`, `MainViewModel.kt`). Kalau tetap gagal, tampil "–".

---

## Penambahan: Animasi Dynamic Island berbasis pegas, geser karet, equalizer lima batang, tombol Love

Acuan perilaku dan tampilan: `island-preview.html` mode "Baru". Semua di `IslandOverlay.kt` (View, bukan Compose), plus `PlaybackService.kt` (penyambung Love) dan `IslandPreview.kt` (pratinjau di pengaturan). `DynamicIslandPage.kt` dan `IslandPrefsStore.kt` tidak berubah: toggle **Geser ganti lagu** (`swipeToSkip`) tetap ada dan berfungsi sama.

- **Sebelumnya** buka kartu memakai `OvershootInterpolator(0.85)` pada lebar dan tinggi (melewati target lalu mantul, patah kalau dipotong), isi hanya crossfade alpha, masuk memakai skala 0.7 + Overshoot(1.2), keluar memakai `AccelerateInterpolator`, dan geser mendatar kembali memakai Overshoot(1.6).
- **Pegas fisika** (kelas `Spring` di `IslandOverlay.kt`, ditulis sendiri karena `androidx.dynamicanimation` belum jadi dependensi dan jaringan build tidak ada). Empat kanal, satu pemacu `Choreographer`: **F** buka/tutup (kekakuan 380, redaman 0.88), **E** masuk/keluar kartu (320, 0.86), **X** geser mendatar (430, 0.74), **P** tarikan ke bawah (400, 0.82). Mengganti target (`go`) tidak menghentikan kecepatan, jadi buka/tutup yang dipotong di tengah jalan tetap lanjut mulus. Kalau animasi sistem dimatikan (skala 0), redaman jadi 1 (tanpa pantulan). Hardware layer dipakai hanya saat kartu cuma bergeser atau masuk/keluar (ukuran tetap).
- **Satu nilai f** menggerakkan semuanya. Elemen bersama berubah bentuk langsung dari kartu kecil ke besar (tanpa crossfade, satu `ImageView` cover, satu judul, satu equalizer): cover 24dp ke 52dp (x 8 ke 16, y 8 ke 14, radius 7 ke 12), judul 12sp ke 16sp (x 40 ke 80, y 13 ke 23, lebar 120 ke lebar kartu - 168dp), equalizer pindah ke kanan dan membesar 1.25x. Artis (0.35-0.8, naik 5dp), seek bar dan waktu (0.45-0.85), tombol prev/play/next (0.5-0.88, 0.56-0.92, 0.62-0.96, skala 0.7 ke 1), tombol Love, dan handle (0.6-1) muncul bertahap dengan easeOutCubic per segmen. Isi besar tetap berukuran tetap di tengah dan dipotong kartu (tidak di-reflow). Lebar kartu kustom tetap berlaku: nilai besar dikali skala. Bentuk mini Bulat: cover 28dp di tengah, judul dan equalizer baru muncul saat membesar.
- **Masuk kartu** memakai pegas (skala 0.8 ke 1, turun 10dp, alpha cepat); **keluar** memakai pegas yang sama ke 0, jendela dilepas saat pegas diam (tidak ada akselerasi mendadak). Animasi `animate()` di root dan `ValueAnimator` lama dihapus.
- **Geser mendatar**: kartu mengikuti jari dengan tarikan karet (maks sekitar 34dp kalau ada lagu di arah itu, 9dp kalau tidak). "Tirai" di tepi sisi yang terbuka (gradien dari warna kartu, ikon prev di kiri / next di kanan): ikon membesar mengikuti progres dan menyala dengan warna aksen (1.2x) begitu jarak cukup (sekitar 40dp di jari); tidak muncul kalau tidak ada lagu di arah itu. Setelah lepas kartu kembali dengan pegas membawa kecepatan jari (maks 350dp/detik). Lagu diganti di pemutar saat lepas, tapi cover, judul, dan artis lama keluar searah geseran (18dp, alpha 0, 110 ms), lalu yang baru masuk dari arah sebaliknya (340 ms, decelerate); isi kartu baru ditahan sampai animasi keluar selesai. Tombol prev/next di kartu besar memakai animasi yang sama, hanya kalau lagunya benar-benar berganti (prev saat posisi lagu lebih dari 3 detik hanya mengulang lagu, tanpa animasi).
- **Tarik ke bawah** (menuju layar pemutar) sekarang juga karet (maks 70dp) dan kembali dengan pegas; syarat membuka layar pemutar tetap jarak jari 70dp.
- **Jendela island**: `SWIPE_PAD_DP` dari 16 ke 44 supaya kartu yang bergeser sampai 34dp plus sisa pegas tidak terpotong, dan ada ruang 12dp di atas (`TOP_PAD_DP`) untuk kartu yang naik 10dp saat masuk/keluar (posisi jendela digeser -12dp, posisi kartu di layar sama). Efek samping: area sentuh jendela island sekarang 44dp lebih lebar di kiri dan kanan kartu (sebelumnya 16dp); sentuhan di sana tidak diteruskan ke aplikasi di bawahnya.
- **Equalizer baru** (`EqualizerView`): 5 batang lebar 3dp ujung bulat, tumbuh dari tengah, tinggi 4 sampai 18dp, amplitudo per batang berbentuk lonceng (0.6, 0.85, 1.0, 0.8, 0.62). Tetap digerakkan level suara asli dari `AudioLevels` (4 pita, diinterpolasi ke 5 batang). Penghalusan naik cepat (0.35 per frame) dan turun pelan (0.12 per frame), dihitung per 60 fps supaya sama di layar 90/120 Hz. Saat dijeda semua batang turun halus jadi titik. Satu equalizer dipakai di kartu kecil dan besar (20x18dp).
- **Tombol Love di kartu besar** (kotak 40dp, hati 22dp outline, sudah disukai = merah #FF4D6D terisi), di antara judul dan equalizer; tidak ada di kartu kecil. Status mengikuti lagu yang sedang diputar lewat `isLiked` (`SongRepository`), dan menekan memanggil fungsi yang sama dengan mini player dan widget (`toggleLike` lalu `sync.pushLike`), disambungkan lewat dua parameter baru `IslandOverlay` (`isLikedFlow`, `toggleLike`) dari `PlaybackService`. Animasi: disukai 0.86 ke 1.1 ke 1 (400 ms), batal suka 1 ke 0.92 ke 1 (300 ms), saat ditekan mengecil 0.9; tidak ada efek lingkaran atau gelombang. Sentuhan yang mulai di Love (juga di prev/play/next) tidak memicu geseran, tarikan, atau penutupan kartu (`IslandCard.exempt`); sentuhan tetap dihitung sebagai interaksi biasa untuk timer tutup otomatis. Judul dan artis di kartu besar dipersempit supaya tidak menabrak Love.
- **Pratinjau di pengaturan** (`IslandPreview.kt`): equalizer 5 batang berbentuk lonceng dan tombol Love outline di kartu besar (statis, tanpa gerakan pegas).
- Perubahan kecil yang ikut: cover tidak lagi memakai crossfade Coil (pergantian ditangani animasi ganti lagu), judul di kartu besar memakai marquee hanya setelah kartu selesai membesar (selama animasi memakai titik-titik).
- Perlu diperhatikan: **belum diuji build di sini** (tidak ada Android SDK dan jaringan untuk Gradle). Yang bisa dicek: berkas lolos penguraian sintaks oleh kompiler Kotlin 2.0.21 (tanpa error sintaks), tetapi pengecekan tipe dan referensi Android belum jalan. Cek di HP: (1) buka dan tutup kartu berkali-kali, termasuk dipotong di tengah jalan (ketuk, ketuk lagi sebelum selesai); (2) geser kiri dan kanan dengan dan tanpa lagu di arah itu (tirai muncul hanya kalau ada lagu, ikon menyala sekitar 40dp); (3) matikan Geser ganti lagu di pengaturan Dynamic Island lalu pastikan kartu tidak ikut bergeser; (4) Love: suka, batal suka, ganti lagu (status ikut lagu), dan pastikan menekannya tidak menggeser atau menutup kartu; (5) equalizer saat putar dan jeda (turun jadi titik), di kartu kecil dan besar; (6) gaya iPhone, Kaca, dan Biasa, bentuk mini Persegi membulat dan Bulat, mode terang dan gelap; (7) tarik kartu besar ke bawah (karet lalu pegas, sampai membuka layar pemutar), sapu cepat ke atas, jeda lama sampai kartu menghilang lalu muncul lagi, dan lebar kartu kustom di pengaturan.

## Perbaikan: Teks yang bertele-tele diringkas

- **Teks pengaturan dan deskripsi** diringkas dan dibuat lebih langsung: Normalisasi volume, Tombol next memudar, Antrean otomatis, Timer tidur, kualitas audio (Tinggi dan Sedang), Cache streaming, Render di latar, Reset Dynamic Island, Notifikasi rilis artis, dan keterangan ganti ikon (`PlaybackSettingsPage.kt`, `StoragePage.kt`, `NotificationsPage.kt`, `DynamicIslandPage.kt`, `AppIconSheet.kt`).
- **Notifikasi streak** (`StreakReminder.kt`) dan keterangan pengingat terakhir di `NotificationsPage.kt` dipersingkat. Urutan argumen `%d` tidak berubah.
- **Pesan error dan penjelasan data Olyuno AI** (`LyricsAnalysisPage.kt`, `AboutPage.kt`, `AiSettingsPage.kt`) dirapikan tanpa mengubah maknanya, termasuk penjelasan pengiriman data ke server Olyuno dan Google.
- Kunci teks di `EnglishStrings.kt` ikut disesuaikan, jadi terjemahan Inggris tetap muncul. Satu entri Inggris lama ("Selalu memutar dengan kualitas suara tertinggi...") sudah tidak dipakai di kode dan tidak diubah.
- Perlu diperhatikan: **belum diuji build di sini**. Cek di HP: halaman Pemutaran, Notifikasi, Dynamic Island, Ikon aplikasi, dan Olyuno AI tampil dengan teks baru, baik dalam bahasa Indonesia maupun Inggris.

## Perbaikan: Performa lebih lancar di refresh rate tinggi, label Loading skeleton

- **Posisi lagu dipisah dari `PlayerState`** (`PlayerConnection.kt`, `MainViewModel.kt`, `Components.kt`, `NowPlayingScreen.kt`, `OlyunoRoot.kt`). Sebelumnya posisi ikut di `PlayerState` dan berubah tiap 500 ms, jadi seluruh layar yang membaca state itu direkomposisi terus selama lagu diputar (patah-patah berkala). Sekarang ada `PlayerConnection.position` / `MainViewModel.position`; hanya garis progres mini player (lewat `LocalPlayerPosition`) dan slider di layar pemutar yang membacanya. Antrean pemutar juga hanya dibangun ulang saat timeline atau metadata berubah, bukan di setiap event.
- **`HighRefreshKeeper` tidak lagi menggambar ulang tiap frame selamanya** (`HighRefresh.kt`). Sekarang refresh tinggi ditahan selama ada interaksi dan 2,5 detik setelah sentuhan terakhir (`HOLD_MS`); saat layar diam tidak ada frame paksaan. Mode layar tertinggi tetap dikunci lewat `preferredDisplayModeId` di `Theme.kt`, dan Android 15+ tetap meminta kategori frame rate tinggi. `applyRefreshRate` kini dilewati kalau nilainya sudah sama (menghindari `updateViewLayout` berulang).
- **Progres mini player** dibaca di fase gambar (Canvas), bukan di komposisi, jadi tidak direkomposisi tiap frame selama lagu jalan.
- **Lirik** (`LyricsView.kt`): hanya baris karaoke di sekitar baris aktif (jarak <= 2) yang membaca posisi dan digambar ulang tiap frame; kotak huruf dihitung sekali per tata letak dan `Path` dipakai ulang; loop pengikut gulir tidur (60 ms) saat lagu jeda, "Mengikuti per lirik" mati, atau pengguna sedang menggulir.
- **Lain-lain**: request sampul di `Artwork` di-`remember` per url; progres unduhan (`SongDownloads.kt`) hanya dikirim ke UI tiap naik minimal 1%.
- **Teks**: label "Kilau skeleton" (dialog Penghemat baterai) dan "Kilau memuat" (halaman Tema) diganti jadi **Loading skeleton** (Inggris: Skeleton loading) di `AppearancePage.kt`, `ThemePage.kt`, dan `EnglishStrings.kt`.
- Perlu diperhatikan: **belum diuji build di sini** (tidak ada Android SDK), kompilasi Kotlin belum dicoba. Cek di HP dengan refresh rate tinggi: (1) putar lagu lalu gulir Beranda dan buka layar pemutar, pastikan tidak ada patah tiap setengah detik; (2) garis progres mini player dan slider layar pemutar tetap bergerak dan bisa digeser; (3) lirik karaoke tetap menyapu huruf demi huruf dan gulir otomatis tetap mulus; (4) saat layar diam lalu disentuh, refresh rate langsung naik lagi; (5) unduh lagu dan pastikan progres di halaman Unduhan tetap jalan.

## Penambahan: Ikon aplikasi jadi 16 ikon bertema, modal tidak menutup otomatis

- **Sebelumnya** Ikon aplikasi berisi 26 pilihan bernama warna dalam empat bagian (Warna, Terang, Solid, Garis).
- **Sekarang** 16 ikon bernama tema, tanpa bagian: **Bawaan** (ikon asli, sebelumnya Default atau Biru), **Kaca**, **Aurora**, **Emas**, **Senja**, **Samudra**, **Rimba**, **Bara**, **Es**, **Arang**, **Pualam**, **Nila**, **Sakura**, **Pasir**, **Tinta**, **Kopi**. Tiap ikon beda karakter, bukan sekadar ganti rona: cincin tebal (Kaca, Aurora, dst.), cincin tipis (Samudra, Pasir, Kopi), atau tanpa cincin (Es, Tinta); latar gelap atau terang; maksimal tiga warna, dan bar serta segitiga play satu keluarga rona dengan cincinnya. Logonya tetap logo Olyuno: cakram, segitiga play, tiga bar gelombang dengan proporsi dan posisi diukur dari logo asli. Nilai di kanan baris Ikon aplikasi menampilkan nama ikon aktif.
- **Sheet** tetap `IosSheet` (kartu melayang, daftar digulir maksimal 52% layar, Batal terpisah, dialog "Ganti ikon ke ...?"), kini 4 ikon per baris dengan nama di bawah. Tiap ikon di dalam bingkai kotak sudut tumpul (radius 14 dp) berlatar putih agak hangat (`#F9F9F6`, bukan krem pekat, supaya tidak menyatu dengan tampilan putih maupun Pualam dan Pasir yang berwarna krem) dan garis tipis 1 dp di tepi ikon. Ikon aktif: bingkai tebal, nama tebal, centang kecil di pojok. Bingkai dan garis hanya di sheet, bukan di ikon launcher.
- **Sheet tidak menutup otomatis** setelah Ganti: dialog menutup, ikon aktif pindah, nilai di Tampilan dan logo di dalam app langsung berubah, posisi gulir tidak lompat. Penutup berubah dari **Batal** jadi **Tutup** setelah ada ikon yang diganti. Ikon di launcher baru berganti **saat sheet ditutup** (`AppIcons.commit`, juga dipanggil kalau halaman Tampilan ditinggalkan), karena sebagian launcher menutup app saat activity-alias berganti dan itu akan memotong sheet. Widget ikut diperbarui setelah itu.
- **Logo dalam app** (Informasi, Tentang, animasi pembuka, watermark Bagikan video, widget) ikut ikon yang dipilih. Keputusan: tiap ikon punya **set PNG sendiri** (`ic_olyuno_logo_<id>`, `ic_olyuno_{ring,play,bar1,bar2,bar3}_open_<id>`, `ic_launcher_fg_<id>`), tidak berbagi, karena tidak ada dua ikon yang paletnya sama. Semua dibuat dari satu pipeline datar (geometri yang sama, tanpa kilap), sedangkan Bawaan tetap memakai gambar asli. Untuk ikon terang (Kaca, Es, Pualam, Sakura) logo dalam app memakai **cakram gelap** dengan warna cincin yang sama supaya terbaca di permukaan terang; Tinta memakai cincin hitam dan cakram putih. Di animasi pembuka (latar putih), gambar cincin ikon baru sudah berisi cakramnya (Bawaan tetap transparan di tengah) karena bar berwarna muda tidak terbaca di atas putih. Warna teks "Olyuno" di pembuka = warna gelap tiap ikon.
- **Migrasi**: alias lama (IconUngu, IconTerangBiru, IconSolidHitam, dst., 25 alias) **tidak dihapus**, tetap ada di manifest sebagai cadangan tersembunyi (mati secara bawaan, ikonnya sudah ikon baru terdekat). Saat app dibuka (`AppIcons.init` > `migrate`), kalau salah satu alias lama masih aktif, ikon baru terdekat diaktifkan dulu baru alias lama dimatikan. Peta: Ungu, Indigo, Terang Ungu, Solid Ungu > Nila (Terang Ungu > Kaca); Pink, Terang Pink, Garis Pink > Sakura; Merah, Solid Merah > Bara; Oranye, Solid Oranye > Senja; Kuning > Emas; Hijau, Solid Hijau, Garis Hijau > Rimba; Tosca > Aurora; Mono, Garis Putih > Arang; Terang Biru > Kaca; Terang Oranye > Pasir; Terang Hijau > Es; Terang Mono > Pualam; Solid Biru, Garis Biru > Samudra; Solid Hitam > Tinta. Kalau migrasi gagal, alias lama tetap aktif dan app tetap menganggapnya ikon baru terdekat, lalu dicoba lagi saat app dibuka berikutnya. Alias **IconBiru** sekarang = Bawaan dan tetap alias default di manifest (namanya tidak diganti supaya pintasan di layar utama tidak putus).
- **Kode**: `AppIconColor`, `AppIconVariant`, dan `IconGroup` diganti satu enum `AppIcon` (16 entri, tiap entri membawa alias, ikon launcher, gambar sheet, dan semua gambar logo). `AppIcons.selected` bertipe `AppIcon` (sebelumnya `AppIconColor`), `AppIcons.variant` dihapus, dan ada `choose` serta `commit`. `AppIconSheet.kt`, `AppearancePage.kt`, `LaunchSplash.kt`, teks bantuan Olyuno AI, dan `EnglishStrings.kt` disesuaikan (nama ikon dan kalimat baru ada terjemahannya, teks warna lama dihapus).
- **Resource**: 15 ikon adaptif baru `mipmap-anydpi-v26/ic_launcher_<id>.xml` (latar di `colors.xml`, gambar depan PNG 432 px; lingkaran logo 256 px, sama seperti ikon asli, jadi Bawaan dan ikon lain tampak sama besar di launcher). Dihapus 110 file yang tidak terpakai: 9 set logo dan gambar depan launcher lama (63 PNG: Ungu, Pink, Merah, Oranye, Hijau, Mono, Kuning, Tosca, Indigo), 16 gambar depan vector Terang, Solid, Garis, 6 gradien latar Solid, 25 ikon adaptif lama, dan warna latar lama. Ikon tema (monochrome) tetap satu untuk semua. Ukuran seluruh folder `res` turun dari 2,9 MB ke 2,2 MB.
- **Beda dengan pratinjau**: di pratinjau logo digambar 62% dari kotak ikon, sedangkan di launcher memakai proporsi ikon asli (kira-kira 89% dari area yang terlihat), jadi ikon baru tampak lebih besar daripada di pratinjau dan setara Bawaan. Gambar Bawaan di pratinjau perkiraan gradien; di app memakai PNG asli.
- Perlu diperhatikan: **belum diuji build di sini** (tidak ada akses jaringan untuk Gradle, jadi kompilasi Kotlin belum dicoba). Hanya yang bisa dicek tanpa build yang sudah dicek: semua referensi resource (`R.drawable`, `R.mipmap`, manifest, warna) ada, manifest valid XML, dan 15 ikon sudah dilihat langsung dalam lembar gambar. Cek di HP: (1) update dari versi sebelumnya yang memakai ikon lama, buka app, pastikan ikon launcher berganti ke ikon baru terdekat tanpa hilang; (2) buka sheet, pastikan 4 ikon per baris, bingkai terlihat jelas di tampilan putih dan hitam (terutama Pualam, Pasir, Kaca, Es), daftar bisa digulir, Batal terpisah; (3) pilih ikon, konfirmasi Ganti, pastikan sheet tetap terbuka, nilai di Tampilan dan logo di Informasi/Tentang langsung berubah, penutup jadi Tutup; (4) tutup sheet, pastikan ikon di launcher berganti dan tidak menyisakan dua ikon, pintasan tekan-lama masih ada; (5) pilih beberapa ikon lalu tutup dan buka app lagi: animasi pembuka (bar terbaca di latar putih, teks Olyuno terbaca), Informasi, Tentang, watermark Bagikan video, dan widget memakai logo ikon itu, terutama Kaca, Es, Pualam, Sakura, Pasir, Tinta (kontras di permukaan gelap dan terang); (6) kembali ke Bawaan dan pastikan semuanya seperti semula.

## Penambahan: Ikon aplikasi jadi sheet Olyuno dengan 26 pilihan ikon

- **Sebelumnya** Ikon aplikasi (Pengaturan > Tampilan > Ikon aplikasi) membuka halaman penuh berisi tujuh warna.
- **Sekarang** ketuk **Ikon aplikasi** membuka sheet gaya Olyuno (`IosSheet`: kartu melayang dengan tombol Batal terpisah, sama seperti sheet lain), berisi 26 ikon dalam empat bagian: **Warna** (10: Default, Ungu, Pink, Merah, Oranye, Kuning, Hijau, Tosca, Indigo, Mono; "Default" = ikon asli, sebelumnya bernama Biru), **Terang** (6), **Solid** (6), dan **Garis** (4). Ikon aktif ditandai latar abu-abu, nama tebal, dan centang bulat. Ketuk satu ikon, konfirmasi "Ganti ikon ke ...?", lalu ikon di launcher berganti dan sheet menutup. Sheet tidak memenuhi layar: daftar ikon digulir di dalam kartu setinggi paling banyak 52% layar, sedangkan judul, kalimat pengantar, dan tombol Batal tetap terlihat. Nilai di kanan baris Ikon aplikasi ikut berubah (mis. "Terang Biru").
- **Cara kerja**: file baru `AppIconSheet.kt` menggantikan `AppIconPage.kt` (dihapus; halaman `andaPage == 20` dan parameter `onOpenAppIcon` ikut dihapus dari `OlyunoRoot.kt` dan `AppearancePage.kt`). `AppIcons.kt` kini punya `AppIconVariant` (26 pilihan, tiap satu = satu `activity-alias` di `AndroidManifest.xml`) dan `IconGroup`. `AppIconColor` (tujuh warna) tetap dipakai untuk semua logo di dalam app lewat `AppIconVariant.base`; `AppIcons.selected` tetap bertipe `AppIconColor`, `AppIcons.variant` baru menyimpan pilihan ikon launcher, dan `AppIcons.current` kini mengembalikan `AppIconVariant`.
- **Resource baru**: 19 ikon adaptif di `mipmap-anydpi-v26/ic_launcher_<id>.xml`. Kuning, Tosca, dan Indigo dibuat dengan geser rona dari gambar asli (cara yang sama dengan Ungu, Pink, dst.), jadi bentuk dan kilapnya sama persis dengan tujuh warna lama, dan masing-masing punya set logo sendiri (`ic_olyuno_logo_<warna>.png`, `ic_olyuno_{ring,play,bar1,bar2,bar3}_open_<warna>.png`, `ic_launcher_fg_<warna>.png`; 21 file). Gaya Terang, Solid, dan Garis (16 ikon) digambar sebagai vector (`drawable/ic_launcher_fg_<id>.xml`) dari bentuk logo asli: cakram, segitiga play, tiga bar. Latar ada di `colors.xml` (`ic_launcher_bg_<id>`) dan, untuk gaya Solid, gradien di `drawable/ic_launcher_bgg_<id>.xml`. Pratinjau di sheet digambar dari lapisan yang sama dengan ikon launcher. Ikon tema (monochrome) tetap sama di semua pilihan. `ic_icon_preview_<warna>.png` (7 file) dihapus karena tidak terpakai lagi.
- **Logo di dalam app** (Informasi, Tentang, pembuka, watermark, widget) mengikuti warna ikon yang dipilih, bukan gayanya: Default = Biru, gaya Terang, Solid, dan Garis memakai logo warna yang sama, Hitam dan Putih memakai Mono. Gaya hanya mengubah ikon di launcher.
- **Penyempurnaan**: setelah ikon diganti, sheet menutup dengan animasi turun (sebelumnya langsung hilang). Tinggi daftar minimal 220 dp supaya tetap bisa dipakai di layar pendek. Saat ikon diganti, hanya alias yang sedang aktif yang dimatikan (sebelumnya 25 alias dimatikan satu per satu), jadi launcher memuat ulang lebih sedikit.
- Teks baru di `EnglishStrings.kt`: Kuning, Tosca, Indigo, Solid, Garis, dan kalimat pengantar sheet.
- Perlu diperhatikan: belum diuji build di sini (tidak ada akses jaringan untuk Gradle). Cek: buka sheet dari Tampilan, ganti ke satu ikon tiap gaya dan pastikan ikon di launcher berganti, nilai baris Ikon aplikasi ikut berubah, pratinjau di sheet mirip ikon di launcher (terutama gradien gaya Solid dan cincin gaya Garis), lalu kembali ke Warna Biru. Alias lama tetap dipakai, jadi pengguna yang sudah memilih warna lama tidak berubah.

## Perbaikan: Semua logo Olyuno di dalam app ikut warna ikon yang dipilih

- **Sebelumnya** ganti warna di Pengaturan > Tampilan > Ikon aplikasi hanya mengubah ikon di launcher; logo di dalam app tetap biru.
- **Sekarang ikut warna pilihan**: logo di halaman Informasi dan Tentang, watermark logo "Olyuno" di video Bagikan video, animasi pembuka (bunderan, tombol play, tiga garis gelombang, dan warna teks "Olyuno"), serta gambar cadangan widget 4x1 dan 1x1 (saat belum ada sampul lagu). Widget langsung diperbarui begitu warna diganti.
- **Cara kerja**: `AppIconColor` (`AppIcons.kt`) kini membawa semua gambar per warna (`logo`, `ring`, `play`, `bars`, `launcher`, `dark`), dan `AppIcons.selected` adalah state Compose yang diisi dari alias aktif saat app mulai (`OlyunoApp.onCreate`) lalu diperbarui `AppIcons.apply`. Halaman Informasi, Tentang, dan pembuka langsung membacanya; Bagikan video memuat ulang bitmap logo saat warna berubah.
- **Gambar baru** di `drawable-nodpi/`: `ic_olyuno_logo_<warna>.png` dan `ic_olyuno_{ring,play,bar1,bar2,bar3}_open_<warna>.png` untuk Ungu, Pink, Merah, Oranye, Hijau, Mono (36 file). Dibuat dengan geser rona yang sama persis dengan `ic_launcher_fg_<warna>.png` (selisih maksimal 1 dari 255), jadi cakram gelap di tengah logo juga sama dengan latar ikon launcher. Biru tetap memakai gambar asli.
- **Tidak berubah**: ikon kecil notifikasi (monokrom, diwarnai sistem), ikon pintasan tekan-lama, pratinjau widget di pemilih widget Android (gambar statis biru), serta ikon app di menu Bagikan, Pengaturan Android, dan Terbaru (Android memakai ikon bawaan manifest, tidak bisa diganti saat app berjalan).
- Perlu diperhatikan: belum diuji build di sini (tidak ada akses jaringan untuk Gradle). Cek: ganti ke tiap warna lalu buka Informasi, Tentang, tutup dan buka app lagi (animasi pembuka), buat video Bagikan video (watermark), dan lihat widget di layar utama; terakhir kembali ke Biru dan pastikan semuanya biru lagi.

## Penambahan: Ganti warna ikon aplikasi (Pengaturan > Tampilan > Ikon aplikasi)

- Menu baru **Ikon aplikasi** di Tampilan > Tampilan aplikasi (nilai kanan = warna aktif), membuka halaman `AppIconPage.kt` (`andaPage == 20`) berisi tujuh warna: Biru (asli), Ungu, Pink, Merah, Oranye, Hijau, Mono. Ketuk satu warna, konfirmasi "Ganti ikon ke ...?", lalu ikon di launcher berganti. Hanya mengubah ikon di launcher, bukan warna di dalam aplikasi.
- Cara kerja: tiap warna = satu `activity-alias` di `AndroidManifest.xml` (`IconBiru`, `IconUngu`, dst.), dengan ikon adaptif sendiri (`mipmap-anydpi-v26/ic_launcher_<warna>.xml`, latar `ic_launcher_bg_<warna>` di `colors.xml`, gambar depan hasil geser rona dari ikon asli di `drawable-nodpi/ic_launcher_fg_<warna>.png`). Tepat satu alias aktif; Biru bawaan. `AppIcons.kt` mengaktifkan alias baru dulu baru mematikan yang lain, jadi launcher tidak pernah kehilangan pintu masuk app. Ikon tema (monochrome) tetap sama di semua warna.
- **Pintu launcher pindah**: `MainActivity` tidak lagi punya filter LAUNCHER, pindah ke alias. Pintasan tekan-lama (Putar Disukai, Acak Disukai, Cari) ditaruh di tiap alias. Intent yang menunjuk `MainActivity` (notifikasi, widget, tautan YouTube, Bagikan) tidak berubah.
- Pratinjau tiap warna di halaman memakai gambar jadi (`ic_icon_preview_<warna>.png`). Nama warna dan teks halaman sudah ada terjemahan Inggrisnya; teks bantuan Olyuno AI ikut diperbarui.
- **Perlu diperhatikan**: belum diuji build di sini. (1) Pada update pertama yang membawa perubahan ini, ikon yang sudah dipasang di layar utama bisa hilang di sebagian launcher karena pintu launchernya pindah ke alias; ikon di daftar aplikasi tetap ada. Begitu juga saat ganti warna, launcher bisa butuh beberapa detik dan sebagian menutup app sebentar. (2) Widget masih memakai ikon Biru sebagai gambar cadangan. (3) Cek ikon berubah di daftar aplikasi dan layar utama, pintasan tekan-lama masih ada, dan ganti-ganti warna berulang tidak menyisakan dua ikon.

## Penambahan: Tombol Edit profil dan sheet Ubah foto di Profil Anda

- **Tombol Edit profil** di bawah penanda "Terhubung ke YouTube Music" (`ProfilePage.kt`), dan **ketukan di foto profil** (ada lencana kamera kecil di pojok foto), sama-sama membuka sheet foto bergaya sheet Olyuno (`IosSheet`: kartu melayang dengan kepala foto + nama, tombol Batal terpisah).
- Isi sheet: **Ubah foto** membuka pemilih gambar bawaan Android (tanpa izin penyimpanan). **Pakai foto asli** hanya muncul kalau foto sudah pernah diganti, untuk kembali ke foto akun Google (sejalan dengan "Pakai nama asli").
- Foto pilihan dipotong persegi di tengah, diputar sesuai EXIF, dikecilkan maksimal 512 px, lalu disimpan di penyimpanan internal app (`MainViewModel.setAccountPhoto`, `AccountStore.customPhoto`). Hanya berlaku di Olyuno; foto akun Google tidak berubah. Foto baru langsung ikut tampil di tempat lain yang memakai foto akun (tab Anda, Pengaturan, Beranda) karena lewat `shownAccount`.
- Foto kustom dihapus saat Keluar dan tidak ikut cadangan Ekspor data. Kalau gambar gagal dibaca, muncul pesan singkat dan foto lama tetap.
- Perlu diperhatikan: belum diuji build di sini; cek tombol Edit profil dan ketuk foto membuka sheet yang sama, Ubah foto dengan foto berbeda (termasuk foto miring dari kamera), Pakai foto asli, foto ikut berubah di tab Anda dan Pengaturan, serta foto hilang setelah Keluar.

## Penambahan: Halaman Profil Anda, Keluar dihapus dari Pengaturan

- **Halaman baru Profil Anda** (`ProfilePage.kt`, `andaPage == 19` di `OlyunoRoot.kt`), mengikuti pratinjau HTML. Isi: foto, nama, email (kalau terbaca), penanda "Terhubung ke YouTube Music"; tiga angka (Hari streak, Lagu diputar, Waktu dengar, dihitung dari seluruh riwayat putar); kartu Akun berisi Nama Olyuno (ketuk untuk ganti nama, ikon pensil), Akun Google, dan saklar Sinkronisasi; lalu **Keluar** di kartu merah sendiri di bawah.
- **Cara membuka**: ketuk baris nama akun di tab Anda atau di Pengaturan. Baris itu kini berpanah dan tidak lagi membuka modal ganti nama; ganti nama pindah ke Profil Anda. Tombol kembali dari Profil mengikuti asalnya (tab Anda atau Pengaturan, lewat `profileBackTo`).
- **Keluar dihapus dari Pengaturan** (`SettingsPage.kt`, parameter `onLogout` ikut dihapus). Keluar sekarang ada di Profil Anda; dialog "Keluar dari akun?" dan alur ekspor dulu tidak berubah. Baris Keluar di tab Anda tidak diubah (sesuai pratinjau, grup Akun Anda masih memuatnya).
- **Email akun** (`AccountInfo.email`, `Account.kt`, `AccountStore.kt`): dibaca dari header akun saat login dan disimpan. Pengguna yang sudah login sebelum update belum punya email tersimpan sampai masuk ulang; selama itu subjudul email disembunyikan dan baris Akun Google menampilkan nama akun Google asli.
- Teks bantuan Olyuno AI (`LyricsAnalyzer.kt`) ikut diperbarui: Keluar tidak lagi disebut di Pengaturan, Profil Anda disebut di bagian Anda. Terjemahan Inggris ditambah di `EnglishStrings.kt`.
- Perlu diperhatikan: belum diuji build di sini; cek ketuk nama akun dari tab Anda dan Pengaturan, tombol kembali dari Profil, ganti nama dan "Pakai nama asli", saklar Sinkronisasi, Keluar (dengan dan tanpa ekspor), serta angka statistik. Pembacaan email dari server belum bisa dicoba di sini, jadi cek apakah email muncul setelah masuk ulang.

## Penambahan: Gaya UI (pilih satu gaya, tampilan langsung berubah)

- Menu baru **Gaya UI** di paling atas Pengaturan > Tampilan > Tampilan aplikasi, membuka halaman `StylePage.kt` berisi enam kartu pratinjau: iOS Kaca, Solid Klasik, AMOLED Hemat, Material You, Minimal Putih, Neon. Nilai di kolom kanan menu menunjukkan gaya aktif, atau "Kustom" kalau pengaturannya sudah diubah satu per satu.
- Satu gaya = paket pengaturan yang diterapkan sekaligus (`UiPreset` di `AppearanceStore.kt`): Warna tampilan, warna latar kustom, aksen, Gaya tampilan (Kaca/Biasa), Font, dan kilau skeleton. Ketuk kartu untuk menerapkan; tidak ada tombol simpan.
- Aksen baru (`accent` di `AppearanceStore.kt`) dipakai tema hanya pada mode Kustom (`Theme.kt`); mengganti Warna tampilan atau warna Kustom secara manual melepas aksen itu.
- Saat Penghemat baterai menyala, kartu diredupkan dan diketuk memunculkan pesan "Matikan Penghemat baterai".
- Cara pakai: Anda > Pengaturan > Tampilan > Gaya UI, pilih kartu. Pengaturan Warna tampilan, Gaya tampilan, dan Font masih bisa diubah sendiri sesudahnya.
- Perlu diperhatikan: belum diuji build di sini; cek tiap gaya di HP (terutama Material You dan Neon pada halaman putih/gelap), dan bahwa sudut bentuk serta bilah navigasi melayang/menempel dari pratinjau HTML belum dibuat karena banyak komponen memakai sudut tetap.

## Perubahan: Notifikasi Unduhan selesai nyala bawaan, baris Progres unduhan dihapus

- **Unduhan selesai** kini nyala secara bawaan (`NotificationPrefsStore.kt`, bawaan `downloadDone` dari mati jadi nyala). Pengguna yang belum pernah mengubah saklar ini ikut nyala setelah update; yang sudah pernah mengubahnya tetap memakai pilihannya.
- **Progres unduhan** dihapus dari halaman Notifikasi (`NotificationsPage.kt`). Baris itu hanya keterangan tanpa saklar karena notifikasi progres memang selalu tampil selama mengunduh; perilaku notifikasinya tidak berubah. Teks keterangannya dihapus dari `EnglishStrings.kt`.
- Perlu diperhatikan: belum diuji build di sini; cek halaman Notifikasi (bagian Unduhan hanya berisi Unduhan gagal dan Unduhan selesai) dan unduh satu playlist untuk melihat notifikasi selesai.

## Perbaikan: Terakhir dilihat dan Lanjutkan langsung memuat lagu baru saat sudah login

- **Penyebab**: kalau sudah login akun YouTube Music, daftar `recent` di `MainViewModel.kt` memakai riwayat akun saja. Daftar itu dipakai bagian Lanjutkan di Beranda, halaman **Terakhir dilihat**, dan kartu Tanya Olyuno AI. Riwayat akun terlambat memuat lagu yang baru diputar, atau tidak memuatnya sama sekali, jadi lagu yang kamu putar tidak pernah muncul dan tidak menggeser lagu terlama.
- **Perbaikan**: `recent` kini menaruh lagu yang diputar di perangkat dalam 24 jam terakhir (`RECENT_LOCAL_WINDOW_MS`) di depan riwayat akun, lalu membuang duplikat. Lagu terbaru selalu paling depan, riwayat akun tetap mengisi sisanya dan riwayat dari perangkat lain. Lanjutkan tetap maksimal 20 lagu.
- Tanpa login, atau riwayat akun kosong / gagal dimuat: tetap memakai riwayat lokal seperti sebelumnya. Mode privat tetap tidak mencatat lagu.
- **Sudah dicek, tidak ada yang serupa**: tempat lain yang memilih antara data akun dan data lokal (Disukai, jumlah putar, Mix, Streak, Riwayat lagu) memakai satu sumber saja atau sudah menggabung perubahan lokal yang masih antre, jadi tidak ikut diubah.
- Perlu diperhatikan: belum diuji build di sini; cek di Beranda dan Terakhir dilihat: putar lagu baru lalu buka lagi, lagu itu harus paling atas, juga setelah beberapa kali buka ulang halaman.

## Penambahan: Tombol Putar jadi Jeda / Lanjutkan

- **Halaman daftar lagu** (Album, Playlist, Artis, Mix, Genre, Suasana, hasil kata kunci di `CollectionScreen.kt`, dan isi Playlist lokal di `PlaylistUi.kt`): tombol utama kini punya tiga keadaan. **Putar** (lagu aktif bukan dari daftar ini) memutar daftar dari awal seperti sebelumnya; **Jeda** (lagu aktif ada di daftar ini dan sedang diputar) menjeda; **Lanjutkan** (lagu aktif ada di daftar ini tapi sedang dijeda) melanjutkan dari posisi terakhir.
- Keadaan ditentukan oleh `rememberPlayButtonMode` (`Components.kt`): lagu yang sedang aktif dicocokkan dengan `videoId` lagu di daftar. Jeda dan Lanjutkan memakai `vm.togglePlay()`, jadi tidak mengulang antrean.
- Ikon dan label (`PlayButtonContent`) bergantian memudar 180 ms, dan lebar tombol tetap. Mati bersama pengaturan Animasi smooth. Tombol Acak, Ikuti, dan menu titik tiga tidak berubah.
- Label baru memakai teks yang sudah ada ("Jeda", "Lanjutkan"), jadi terjemahan Inggris tetap muncul (Pause, Continue).
- Perlu diperhatikan: belum diuji build di sini; cek di Album, Playlist, dan Artis: putar, jeda, lanjutkan, lalu ganti ke daftar lain dan pastikan tombol kembali jadi Putar.

## Perbaikan: Logo halaman Informasi

- Penutup pesan "Olyuno / Dibuat di Indonesia" kini memakai logo aplikasi Olyuno (`ic_olyuno_logo`, lingkaran yang sama dengan halaman Tentang) di sampingnya, bukan huruf "O" di lingkaran polos. Ukuran 40 dp.

## Perbaikan: Toggle dan kotak ikon fitur di tampilan Hitam

- **Toggle**: di tampilan Hitam aksen adalah putih, jadi toggle menyala berjalur putih dengan jempol putih sehingga jempolnya tidak terlihat. `IosSwitch` (`SmoothSwitch.kt`) kini memilih warna jempol dari terang-gelapnya jalur: jalur terang (luminance di atas 0,6) memakai jempol gelap (`#1C1C1E`), selain itu tetap putih. Warna jempol ikut beranimasi bersama jalur. Tampilan Putih, Ikuti sistem terang, dan Kustom tidak berubah tampilannya.
- **Kotak ikon fitur** (`MenuBadge` di `AndaScreen.kt`): di tampilan Hitam latarnya putih asli (`#FFFFFF`) dengan ikon hitam asli. Pengecekan lewat `isHitamTheme()` (latar hitam pekat dan aksen putih). Warna di tampilan lain tidak diubah.
- **Baris yang diredupkan** (mis. "Kustom warna background" saat toggle di atasnya nyala): di tampilan Hitam kotak ikon tetap putih penuh, hanya teks dan sisi kanan yang diredupkan (`MenuRow`). Di tampilan lain seluruh baris tetap diredupkan seperti sebelumnya.
- Perlu diperhatikan: belum diuji build di sini; cek toggle menyala dan mati di tampilan Hitam, Putih, dan Kustom, serta baris yang diredupkan di halaman Tampilan.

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
