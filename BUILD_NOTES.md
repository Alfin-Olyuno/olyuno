# Catatan build Olyuno

Catatan singkat untuk build APK di GitHub (bukan Release), terbaru di atas. Pakai `penambahan:` untuk fitur baru dan `perbaikan:` untuk bug atau teks yang dibetulkan; kalau ada dua-duanya, tulis berurutan di baris sendiri. Satu baris saja, singkat, tanpa hal sensitif (kunci, alamat server, rahasia) dan tanpa kalimat yang tidak jelas.

Kalau build diulang karena perbaikan atau fitur yang sama belum berhasil dan tidak ada perubahan baru, pakai catatan build sebelumnya apa adanya. Jangan tulis entri baru dan jangan ganti tanggalnya. Entri baru hanya dibuat kalau ada perbaikan atau fitur yang benar-benar baru. Contoh: catatan "perbaikan: fix tampilan app Olyuno" tetap sama selama build ulang masih untuk perbaikan itu. Aturan yang sama berlaku untuk `penambahan:`.

Ingat itu juga berlaku ke notes ketika build apk Olyuno ke Github.

Catatan build harus pendek. Sebut hanya apa yang diperbaiki atau fitur barunya, tanpa penjelasan detail (cara kerja, nama file, angka, atau isi teknis) dan tanpa hal sensitif. Satu fitur atau satu perbaikan cukup satu kalimat pendek.

Kalau build GAGAL (error kompilasi, error Gradle, error workflow, atau gagal karena sebab apa pun) lalu kodenya diperbaiki dan di-push ulang, itu BUKAN perbaikan baru. Perbaikan itu hanya usaha ulang untuk fitur atau perbaikan yang sama. Jadi catatan build tidak diubah sama sekali: tidak ada entri baru, tanggal tidak diganti, tidak ada baris `perbaikan:` tambahan, dan pesan commit sama persis dengan sebelumnya. Entri baru hanya dibuat kalau ada fitur atau perbaikan baru yang benar-benar terlihat oleh pengguna aplikasi.

## Repo GitHub

- Akun GitHub: `Alfin-Olyuno`
- Nama repo: `olyuno`
- URL remote: `https://github.com/Alfin-Olyuno/olyuno.git`
- Push ke branch `main`, build APK jalan lewat workflow `Build APK` di tab Actions.

### 2026-12-06
penambahan: Akun TikTok pembuat kini ada di halaman Tentang.
penambahan: Pemberitahuan sekali saat pertama dibuka bahwa Olyuno gratis dan unduhan resmi hanya di olyuno.my.id.
penambahan: Tautan Privacy Policy kini ada di halaman Tentang.
perbaikan: Warna tampilan kini konsisten bergaya iOS, kartu dan isinya tidak lagi menyatu.
perbaikan: Penggeser Ekualiser kini bergerak per 1 dB, lebih mudah diatur.
perbaikan: Halaman Artis, Album, dan Playlist lebih rapi, foto sampai atas dan tombol Putar jadi bulat.
penambahan: Animasi halus di Antrean dan video layar penuh, ikut pengaturan Animasi smooth.
perbaikan: Kontrol video kini ikut pengaturan Animasi smooth.
perbaikan: Video layar penuh kini benar-benar penuh, tidak ada tepi di atas dan bawah.
penambahan: Lirik kini punya Romanisasi, cara baca huruf Latin untuk lagu Jepang, Korea, dan Arab.
perbaikan: Tombol bulat di Hasil teratas kini berpanah untuk artis, album, dan playlist.
perbaikan: Menghapus riwayat pencarian kini rapi, teksnya tidak bertumpuk lagi.
perbaikan: Pengaturan Lirik kini dibagi per bagian supaya lebih rapi.
perbaikan: Romanisasi lirik kini lebih jarang gagal.
perbaikan: Animasi saat ditekan kini konsisten di lebih banyak baris.
perbaikan: Beberapa judul dan teks yang masih Indonesia kini ikut bahasa English.

### 2026-12-05
penambahan: Saran pencarian saat mengetik kini punya animasi saat ditekan, sama seperti riwayat pencarian.
penambahan: Terjemahan lirik kini bisa memakai Gemini, lengkap dengan prompt gaya terjemahan sendiri.
perbaikan: Pesan error Olyuno AI, ekspor, impor, radio, tautan, dan video kini singkat dan jelas, tanpa "kesalahan tidak dikenal".
perbaikan: Pesan gagal membuat video dan error alat AI kini ramah dibaca, tidak lagi menampilkan teks teknis.
perbaikan: Saat offline, lagu tidak lagi ganti-ganti sendiri dan tombol putar tidak langsung menyala sebelum lagunya bisa bunyi.
perbaikan: Pindah dari mode Video kembali ke Audio di pemutar tidak lagi membuat aplikasi tertutup sendiri.
penambahan: Gambar bagikan Recap kini punya logo Olyuno sesuai ikon pilihan di kiri nama Olyuno.
perbaikan: Recap kini menutupi seluruh layar, tidak ada lagi bagian bawah yang bolong.
perbaikan: Tombol bulat di Hasil teratas kini berubah jadi Jeda saat lagunya diputar.
perbaikan: Video di pemutar kini dicoba lewat lebih banyak jalur, dan lagu yang punya video tidak lagi salah disebut tanpa video.
perbaikan: Riwayat pencarian kini punya animasi saat ditekan.
penambahan: Pemutar kini punya pil Audio | Video, video 16:9 di halaman pemutar dan layar penuh.
perbaikan: Tombol putar dan berikutnya di pemutar mini kini lebih tebal, ukuran love disamakan.
perbaikan: Tombol putar tidak lagi berkedip skeleton saat memuat, dan memutar lagu saat offline tidak membuat aplikasi tertutup sendiri.
perbaikan: Hapus semua riwayat pencarian kini memakai dialog khas Olyuno.
perbaikan: Tampilan gaya Kaca di Cari, Beranda, Koleksi, dan Anda lebih terasa seperti kaca.
penambahan: Tab Cari kini punya filter, kartu Hasil teratas, dan cari lagu di Perangkat.
penambahan: Koreksi salah ketik, Hapus semua riwayat pencarian, dan saran ketik lebih lengkap.
penambahan: Baris menu, chip, dan hasil cari kini punya gerak halus, ikut Animasi smooth.

### 2026-12-04
penambahan: Panah > di kartu Periksa pembaruan.
penambahan: Animasi halus di menu dan daftar lagu, bisa dimatikan lewat Animasi smooth.
penambahan: Periksa pembaruan di Tentang Olyuno, tombol Unduh membuka situs Olyuno.
perbaikan: Teratas di hasil cari kini hanya 1 lagu, versi aslinya dengan durasi paling pendek.
perbaikan: Halaman Recap kini menutupi seluruh layar, bagian bawahnya tidak bolong lagi.
perbaikan: Tombol Bagikan Recap kini berfungsi.
perbaikan: Menu Statistik kini bernama Statistik & Recap.
perbaikan: Pemutar kini langsung muncul saat dibuka dari kartu Dynamic Island, tidak perlu diketuk dulu.
penambahan: Placeholder semua kolom cari kini hidup dan berganti pelan (judul, artis, jumlah lagu, dan lainnya).
perbaikan: Tampilan modal Cari lirik dirapikan, kini bergaya dialog Olyuno dengan tombol Tutup.
perbaikan: Lirik BiniLyrics, Lyrics Plus, dan LRCLIB kini memilih versi lagu yang benar, tidak salah ke versi live atau medley.
perbaikan: Lagu versi video klip yang lebih panjang kini tetap dapat lirik versi resminya, tidak kosong lagi.
perbaikan: Teks lirik per kata di Lyrics Plus dirapikan supaya spasi dan tanda bacanya sesuai baris aslinya.
perbaikan: Slider durasi di pemutar tidak lagi memberi getaran saat digeser atau diketuk.
perbaikan: Judul lagu di kartu Dynamic Island tidak bergetar lagi saat kartu membesar atau mengecil.
penambahan: Baris lirik di kartu besar Dynamic Island kini bergeser sendiri kalau kepanjangan dan bisa digeser manual.
penambahan: Layanan lirik yang mendukung per kata kini ikut tersorot per kata di kartu besar Dynamic Island.
perbaikan: Slider di Tema, pemilih warna, Ekualiser, Crossfade, dan lainnya tampil lebih bersih dan rapi.
penambahan: Semua slider kini bisa diketuk atau disentuh lalu digeser dari bagian mana pun, langsung loncat ke jari.
perbaikan: Slider durasi di pemutar lebih halus, tidak kedip mundur setelah digeser, dan tidak penuh saat durasi belum ada.
penambahan: Ketuk tombol Lirik yang sedang aktif lagi untuk kembali ke halaman pemutar.
perbaikan: Lirik Otomatis kini mengutamakan versi lagu dengan durasi yang pas, tidak sinkron ke versi lain lagi.
perbaikan: Recap kini putih modern, dan di tampilan Hitam tetap hitam tapi tidak menyatu lagi.
perbaikan: Tombol dan chip terpilih kini hitam (putih di tampilan gelap), tidak abu-abu atau menyatu lagi.
penambahan: Halaman Recap baru yang hidup dan beranimasi, dibuka dari tombol Recap di Statistik.
perbaikan: Statistik dan Streak tampil lebih bersih dan rapi.
penambahan: Tombol Simpan sebagai preset di Ekualiser, simpan pengaturan sendiri dengan nama preset.
penambahan: Kartu besar Dynamic Island menampilkan baris lirik yang sedang dinyanyikan, bisa dimatikan di pengaturan Dynamic Island.
perbaikan: Toggle Sinkronisasi di Profil Anda kini mepet kanan.
perbaikan: Kartu kecil Dynamic Island tidak bergeser ke kiri lagi setelah kartu besar menutup.
perbaikan: Tombol di layar pemutar menyesuaikan warna latar pemutar supaya tidak menyatu.
perbaikan: Ganti ikon aplikasi kini tetap berhasil walau langsung keluar ke layar utama sebelum menutup sheet.
perbaikan: Kartu besar Dynamic Island tidak terpotong lagi di layar utama.
perbaikan: Email di Profil Anda tampil penuh, tidak terpotong lagi.
perbaikan: Bagikan video tetap bisa dibuat walau lagu tidak punya lirik, dan semua pesan muncul di atas halaman, sheet, dan dialog.
penambahan: Pemilihan lirik Otomatis lebih pintar: per kata yang sehat diutamakan, lalu per baris, lalu polos.
perbaikan: Sheet di mode Putih tidak kosong lagi, Akun Google di Profil Anda menampilkan email, dan lagu di pencarian tidak muncul dua kali.
penambahan: Dynamic Island punya tombol Love di kartu besar dan equalizer lima batang yang baru.
perbaikan: Animasi Dynamic Island (buka tutup, masuk keluar, geser ganti lagu) lebih halus dan tidak terlalu mantul.
perbaikan: Teks pengaturan, notifikasi streak, dan pesan Olyuno AI diringkas.
perbaikan: Aplikasi lebih lancar dan tidak mudah lag saat refresh rate tinggi aktif.
perbaikan: Teks Kilau skeleton dan Kilau memuat diganti jadi Loading skeleton.
penambahan: Ikon aplikasi kini berupa ikon bertema (Bawaan, Kaca, Aurora, Emas, dan lainnya) dan sheet tidak menutup sendiri saat ganti ikon.
penambahan: Ikon aplikasi kini berupa sheet dengan 26 pilihan ikon (Warna, Terang, Solid, Garis).

### 2026-12-03
perbaikan: Logo Olyuno di dalam app (Informasi, Tentang, animasi pembuka, watermark Bagikan video, widget) kini ikut warna ikon yang dipilih.
penambahan: Ikon aplikasi di Tampilan, ganti warna ikon Olyuno di layar utama (Biru, Ungu, Pink, Merah, Oranye, Hijau, Mono).
penambahan: Tombol Edit profil di Profil Anda, dan ketuk foto profil, membuka sheet untuk Ubah foto.
penambahan: Halaman Profil Anda, dibuka dari nama akun di tab Anda atau Pengaturan: ringkasan, ganti nama, sinkronisasi, dan Keluar.
perbaikan: Keluar dihapus dari halaman Pengaturan dan pindah ke Profil Anda.
penambahan: Halaman Gaya UI di menu Tampilan, pilih satu gaya (iOS Kaca, Solid Klasik, AMOLED Hemat, Material You, Minimal Putih, Neon) dan tampilan langsung berubah.
perbaikan: Notifikasi Unduhan selesai kini nyala secara bawaan.
perbaikan: Baris Progres unduhan dihapus dari halaman Notifikasi.
perbaikan: Lanjutkan di Beranda dan halaman Terakhir dilihat kini langsung memuat lagu yang baru diputar walau sudah login akun.
penambahan: Tombol Putar di Album, Playlist, Artis, dan sejenisnya berubah jadi Jeda dan Lanjutkan saat lagu dari daftar itu sedang diputar.
perbaikan: Logo di halaman Informasi kini memakai logo aplikasi Olyuno.
perbaikan: Toggle menyala di tampilan Hitam kini jempolnya terlihat jelas, tidak lagi putih di atas putih.
perbaikan: Kotak ikon fitur di tampilan Hitam kini putih asli, juga pada baris yang diredupkan.
perbaikan: Salah ketik di pesan Selamat Datang dibetulkan menjadi "Halo, Olyuners!".
perbaikan: Dialog, sheet, dan menu kini terbaca jelas di semua warna tampilan, tidak lagi menyatu dengan teks atau tembus ke isi di belakangnya.
perbaikan: Slider durasi kini tanpa bulatan dan membesar saat ditekan atau digeser.
perbaikan: Tombol love di mini player tidak lagi muncul dengan animasi pop saat membuka halaman baru, dan animasinya lebih halus.
perbaikan: Sheet pilihan (kualitas audio, Urutkan, Timer tidur, sumber lirik, batas cache) kini tampil sebagai kartu melayang dengan tombol Batal terpisah.
perbaikan: Tampilan skeleton loading kini sama dengan bentuk aslinya, jadi layar tidak melonjak saat isi muncul.
perbaikan: Halaman Informasi lebih rapi: ada tanggal, bagian Baru dan Sebelumnya, dan isi pesan tanpa ikon amplop besar.
penambahan: Tombol love di mini player untuk menyukai lagu.
perbaikan: Judul lagu kini tebal: hitam di tampilan Putih dan Ikuti sistem terang, putih di tampilan gelap.
perbaikan: Teks di tombol dan pilihan kini tebal: hitam di latar terang, putih di latar gelap.
penambahan: Notifikasi Pengumuman instan lewat push.
perbaikan: Kartu Dynamic Island kecil lebih mudah ditutup dengan sapuan cepat ke atas.
perbaikan: Notifikasi pengingat streak dan rilis baru artis kini muncul tepat waktu, tidak telat.
penambahan: Geser waktu lirik per lagu.
penambahan: Tombol Urutkan di daftar lagu.
penambahan: Playlist pintar di Koleksi.
penambahan: Garis durasi di mini player bisa digeser untuk pindah posisi lagu.
penambahan: Daftar baru di Playlist pintar: disukai baru-baru ini, favorit pagi, favorit malam, dan diunduh belum pernah diputar.
penambahan: Menu titik tiga di tiap artis pada Artis diikuti: putar acak, tambah ke antrean, bagikan, dan berhenti ikuti.
perbaikan: Status gagal terjemahan lirik kini punya tombol tutup (X).
perbaikan: Daftar Artis diikuti tidak lagi tertimpa judul, urutan daftar tidak lagi auto scroll, dan titik di tombol Urutkan dihapus.
perbaikan: Pesan singkat (mis. "Sudah ada di playlist") kini muncul di atas layar dengan animasi halus dan tampil di halaman mana pun.
perbaikan: Deskripsi di daftar Playlist pintar dihapus supaya tampilan lebih ringkas.
perbaikan: Ikon Favorit malam diganti jadi bulan dan awan.
perbaikan: Halaman Genre (Gaming, Focus, dll.) tidak lagi menyisakan kotak kosong di daftar Lagu dan Playlist.

### 2026-12-02
penambahan: Notifikasi rilis baru dari artis yang diikuti, saklar Simpan riwayat pencarian di Pemutaran, dan tombol Atur ulang tampilan di Dynamic Island.
penambahan: Kualitas audio di Wi-Fi dan Kualitas audio di Data sekarang terpisah, masing-masing berlaku sesuai jaringan yang dipakai.
penambahan: Crossfade jadi satu penggeser 0-12 detik, ada opsi Crossfade saat skip, dan widget kontrol musik di layar utama.
perbaikan: Warna tombol dan pilihan di halaman Bagikan video sekarang menyatu dengan warna lagu.
perbaikan: Warna tampilan Putih dan Ikuti sistem sekarang putih keabu-abuan lembut, sedangkan kartu, menu, dan sheet putih bersih.
perbaikan: Kartu Disukai di Mix untukmu kembali berwarna gradien ungu ke pink.
perbaikan: Kontrol musik dihapus dari halaman Notifikasi.
perbaikan: Transisi crossfade lebih halus dan tampilannya dirapikan.
perbaikan: Pengaturan widget sekarang punya satu pratinjau di atas dengan pilihan 4×1 atau 1×1, dan kepekatan latar juga berlaku untuk widget 1×1.
perbaikan: Warna tampilan Putih dan Ikuti sistem lebih putih (tidak keabu-abuan), dan di mode gelap kartu, menu, serta bilah bawah lebih terlihat terpisah dari latar hitam.
perbaikan: Garis tipis di tepi kartu, bilah bawah, menu, dan kartu analisis lirik dihapus supaya tampilan lebih bersih.
perbaikan: Widget 1×1 tidak lagi gagal dimuat, bisa diatur dari Pengaturan widget, dan tombol putar/jeda muncul serta hilang dengan fade halus.
perbaikan: Pesan gagal memutar lagu sekarang ramah (mis. "Tidak ada koneksi internet"), tidak lagi menampilkan kode error, nama client, atau alamat server.
penambahan: Lagu di Beranda sekarang global: mengikuti negara perangkat untuk pengguna baru dan bahasa lagu yang sering diputar untuk pengguna lama, ditambah tangga lagu global.
penambahan: Ketuk nama artis di layar pemutar dan lirik untuk membuka halaman artisnya.

### 2026-11-30
penambahan: Render Bagikan video bisa jalan di latar belakang dengan notifikasi progres dan hasil, bisa dimatikan di halaman Notifikasi.
penambahan: Bagikan video otomatis tersimpan ke Galeri, unduhan lagu disimpan di Android/data/app.tunes/files.
perbaikan: Terjemahan lirik di Bagikan video tampil sebagai toggle abu-abu kalau terjemahan lirik belum nyala, "Bagikan musik" diganti "Bagikan lagu", dan Andalanmu di Beranda sekarang memakai foto profil artis, bukan sampul lagu terakhir.
perbaikan: Progres render tidak loncat, rasio video persis, tombol utama menjeda dan stop membatalkan, penggeser lebih tipis.
