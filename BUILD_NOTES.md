# Catatan build Olyuno

Catatan singkat untuk build APK di GitHub (bukan Release), terbaru di atas. Pakai `penambahan:` untuk fitur baru dan `perbaikan:` untuk bug atau teks yang dibetulkan; kalau ada dua-duanya, tulis berurutan di baris sendiri. Satu baris saja, singkat, tanpa hal sensitif (kunci, alamat server, rahasia) dan tanpa kalimat yang tidak jelas.

Kalau build diulang karena perbaikan atau fitur yang sama belum berhasil dan tidak ada perubahan baru, pakai catatan build sebelumnya apa adanya. Jangan tulis entri baru dan jangan ganti tanggalnya. Entri baru hanya dibuat kalau ada perbaikan atau fitur yang benar-benar baru. Contoh: catatan "perbaikan: fix tampilan app Olyuno" tetap sama selama build ulang masih untuk perbaikan itu. Aturan yang sama berlaku untuk `penambahan:`.

Ingat itu juga berlaku ke notes ketika build apk Olyuno ke Github.

### 2026-12-02
penambahan: Notifikasi rilis baru dari artis yang diikuti, saklar Simpan riwayat pencarian di Pemutaran, dan tombol Atur ulang tampilan di Dynamic Island.

### 2026-11-30
penambahan: Render Bagikan video bisa jalan di latar belakang dengan notifikasi progres dan hasil, bisa dimatikan di halaman Notifikasi.
penambahan: Bagikan video otomatis tersimpan ke Galeri, unduhan lagu disimpan di Android/data/app.tunes/files.
perbaikan: Terjemahan lirik di Bagikan video tampil sebagai toggle abu-abu kalau terjemahan lirik belum nyala, "Bagikan musik" diganti "Bagikan lagu", dan Andalanmu di Beranda sekarang memakai foto profil artis, bukan sampul lagu terakhir.
perbaikan: Progres render tidak loncat, rasio video persis, tombol utama menjeda dan stop membatalkan, penggeser lebih tipis.
