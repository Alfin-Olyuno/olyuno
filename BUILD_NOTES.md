# Catatan build Olyuno

Catatan singkat untuk build APK di GitHub (bukan Release), terbaru di atas. Pakai `penambahan:` untuk fitur baru dan `perbaikan:` untuk bug atau teks yang dibetulkan; kalau ada dua-duanya, tulis berurutan di baris sendiri. Satu baris saja, singkat, tanpa hal sensitif (kunci, alamat server, rahasia) dan tanpa kalimat yang tidak jelas.

Kalau build diulang karena perbaikan atau fitur yang sama belum berhasil dan tidak ada perubahan baru, pakai catatan build sebelumnya apa adanya. Jangan tulis entri baru dan jangan ganti tanggalnya. Entri baru hanya dibuat kalau ada perbaikan atau fitur yang benar-benar baru. Contoh: catatan "perbaikan: fix tampilan app Olyuno" tetap sama selama build ulang masih untuk perbaikan itu. Aturan yang sama berlaku untuk `penambahan:`.

Ingat itu juga berlaku ke notes ketika build apk Olyuno ke Github.

Catatan build harus pendek. Sebut hanya apa yang diperbaiki atau fitur barunya, tanpa penjelasan detail (cara kerja, nama file, angka, atau isi teknis) dan tanpa hal sensitif. Satu fitur atau satu perbaikan cukup satu kalimat pendek.

Kalau build GAGAL (error kompilasi, error Gradle, error workflow, atau gagal karena sebab apa pun) lalu kodenya diperbaiki dan di-push ulang, itu BUKAN perbaikan baru. Perbaikan itu hanya usaha ulang untuk fitur atau perbaikan yang sama. Jadi catatan build tidak diubah sama sekali: tidak ada entri baru, tanggal tidak diganti, tidak ada baris `perbaikan:` tambahan, dan pesan commit sama persis dengan sebelumnya. Entri baru hanya dibuat kalau ada fitur atau perbaikan baru yang benar-benar terlihat oleh pengguna aplikasi.

### 2026-12-03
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
