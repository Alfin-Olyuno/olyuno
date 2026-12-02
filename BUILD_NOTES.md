# Catatan build Olyuno

Catatan singkat untuk build APK di GitHub (bukan Release), terbaru di atas. Pakai `penambahan:` untuk fitur baru dan `perbaikan:` untuk bug atau teks yang dibetulkan; kalau ada dua-duanya, tulis berurutan di baris sendiri. Satu baris saja, singkat, tanpa hal sensitif (kunci, alamat server, rahasia) dan tanpa kalimat yang tidak jelas.

Kalau build diulang karena perbaikan atau fitur yang sama belum berhasil dan tidak ada perubahan baru, pakai catatan build sebelumnya apa adanya. Jangan tulis entri baru dan jangan ganti tanggalnya. Entri baru hanya dibuat kalau ada perbaikan atau fitur yang benar-benar baru. Contoh: catatan "perbaikan: fix tampilan app Olyuno" tetap sama selama build ulang masih untuk perbaikan itu. Aturan yang sama berlaku untuk `penambahan:`.

Ingat itu juga berlaku ke notes ketika build apk Olyuno ke Github.

Kalau build GAGAL (error kompilasi, error Gradle, error workflow, atau gagal karena sebab apa pun) lalu kodenya diperbaiki dan di-push ulang, itu BUKAN perbaikan baru. Perbaikan itu hanya usaha ulang untuk fitur atau perbaikan yang sama. Jadi catatan build tidak diubah sama sekali: tidak ada entri baru, tanggal tidak diganti, tidak ada baris `perbaikan:` tambahan, dan pesan commit sama persis dengan sebelumnya. Entri baru hanya dibuat kalau ada fitur atau perbaikan baru yang benar-benar terlihat oleh pengguna aplikasi.

### 2026-12-02
penambahan: Notifikasi rilis baru dari artis yang diikuti, saklar Simpan riwayat pencarian di Pemutaran, dan tombol Atur ulang tampilan di Dynamic Island.
penambahan: Kualitas audio di Wi-Fi dan Kualitas audio di Data sekarang terpisah, masing-masing berlaku sesuai jaringan yang dipakai.
penambahan: Crossfade jadi satu penggeser 0-12 detik, ada opsi Crossfade saat skip, dan widget kontrol musik di layar utama.
perbaikan: Warna tombol dan pilihan di halaman Bagikan video sekarang menyatu dengan warna lagu.
perbaikan: Warna tampilan Putih dan Ikuti sistem sekarang putih keabu-abuan lembut, sedangkan kartu, menu, dan sheet putih bersih.
perbaikan: Kartu Disukai di Mix untukmu kembali berwarna gradien ungu ke pink.
perbaikan: Kontrol musik dihapus dari halaman Notifikasi.
perbaikan: Transisi crossfade lebih halus dan tampilannya dirapikan.

### 2026-11-30
penambahan: Render Bagikan video bisa jalan di latar belakang dengan notifikasi progres dan hasil, bisa dimatikan di halaman Notifikasi.
penambahan: Bagikan video otomatis tersimpan ke Galeri, unduhan lagu disimpan di Android/data/app.tunes/files.
perbaikan: Terjemahan lirik di Bagikan video tampil sebagai toggle abu-abu kalau terjemahan lirik belum nyala, "Bagikan musik" diganti "Bagikan lagu", dan Andalanmu di Beranda sekarang memakai foto profil artis, bukan sampul lagu terakhir.
perbaikan: Progres render tidak loncat, rasio video persis, tombol utama menjeda dan stop membatalkan, penggeser lebih tipis.
