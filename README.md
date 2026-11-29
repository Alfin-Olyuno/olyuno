<div align="center">

# Olyuno

**Pemutar musik Android dengan lirik tersinkron, Dynamic Island, dan asisten AI yang menjelaskan makna lagu.**

*An Android music player with synced lyrics, a Dynamic Island card, and an AI assistant that explains what songs mean.*

[English version below](#english)

![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)

</div>

---

Olyuno dikembangkan di Indonesia. Bahasa utama antarmukanya adalah bahasa Indonesia, dan bahasa Inggris juga tersedia.

## Fitur

**Pemutaran dan pencarian musik**
- Beranda berisi rak Pilihan cepat, Sedang trending, Paling sering diputar, Dengarkan lagi, Rilis baru, dan Mirip dengan [artis], ditambah chip genre (Feel good, Sad, Romance, dan lainnya).
- Cari lagu: ucapkan atau nyanyikan potongan lirik, lalu Olyuno mencarikan lagunya.
- Pemutaran lagu yang tersimpan di perangkat, dan unduhan untuk didengarkan secara offline.

**Lirik**
- Lirik tersinkron per baris atau per kata dari beberapa layanan (LRCLIB, Better Lyrics, BiniLyrics, Lyrics Plus, atau mode Otomatis).
- Menu lirik: muat ulang, salin, ikuti per lirik, terjemahkan, bagikan, dan cari lirik.

**Tanya AI (Olyuno AI)**
- Tanyakan makna lagu, minta rekomendasi, atau lihat isi album dan playlist.
- Olyuno AI memakai alat yang nyata (cari lagu, baca lirik, cari artis, album, dan playlist). Indikator aktivitas hanya muncul saat alat tersebut benar-benar berjalan.
- Dua model: Olyuno 1.0 (bawaan) dan Olyuno 2.0, dengan riwayat obrolan dan judul otomatis.

**Pemutar dan suara**
- Kartu Dynamic Island saat aplikasi ditinggalkan.
- Ekualiser, penguat bass, normalisasi volume, lewati bagian hening, dan timer tidur.

**Tampilan dan lainnya**
- Tema Putih, Hitam, atau Kustom, mode Kaca, dan animasi halus yang dapat dimatikan.
- Tampilan skeleton saat memuat, dan tombol "Coba lagi" pada setiap tampilan yang gagal dimuat.
- Halaman Statistik untuk riwayat mendengarkan.
- Pengumuman di halaman Informasi, lengkap dengan notifikasi.
- Tersedia dalam bahasa Indonesia dan Inggris.

## Pemasangan

Unduh APK terbaru dari tab [Releases](../../releases). Jika belum ada rilis, buka tab Actions, pilih workflow Build APK, lalu unduh artifact `Olyuno-apk`.

Membutuhkan Android 8.0 (API 26) atau lebih baru. Izinkan notifikasi agar kontrol media dan pengumuman dapat tampil.

## Build mandiri

Prasyarat: JDK 17 dan Android SDK.

```bash
git clone https://github.com/Alfin-Olyuno/olyuno.git
cd olyuno
./gradlew assembleDebug
```

APK debug berada di `app/build/outputs/apk/debug/`.

Build release membaca keystore dari environment variable atau GitHub Secrets (lihat `.github/workflows/build.yml`). Keystore tidak disimpan di repositori.

## Struktur proyek

| Folder | Isi |
| --- | --- |
| `app/src/main/java/app/tunes/ui` | Layar dan komponen Jetpack Compose |
| `.../player` | Pemutaran (Media3), Dynamic Island, ekualiser, notifikasi |
| `.../lyrics` | Layanan lirik dan pencocokan |
| `.../ai` | Olyuno AI: obrolan, alat (function calling), analisis lirik |
| `.../data` | Penyimpanan lokal (Room), Informasi, statistik |
| `.../i18n` | Terjemahan bahasa Indonesia dan Inggris |

## Teknologi

Kotlin, Jetpack Compose (Material 3), Media3 ExoPlayer, Room, OkHttp, Coil, WorkManager, kotlinx.serialization.

## Catatan perubahan

Lihat [CHANGELOG.md](CHANGELOG.md) (ditulis dalam bahasa Indonesia).

## Kontribusi

Olyuno dikembangkan oleh satu orang. Laporan bug, saran, dan ide fitur diterima melalui [Issues](../../issues).

## Penafian

Olyuno adalah proyek independen dan tidak berafiliasi dengan YouTube, Google, maupun layanan lirik mana pun. Seluruh konten musik dan lirik adalah milik pemegang haknya masing-masing.

---

<a name="english"></a>

## English

Olyuno is developed in Indonesia. Its primary interface language is Indonesian, and English is also available.

## Features

**Playing and finding music**
- The home screen has Quick picks, Trending now, Most played, Listen again, New releases, and Similar to [artist] shelves, plus genre chips (Feel good, Sad, Romance, and more).
- Find a song: say or sing a snippet of the lyrics and Olyuno looks up the track.
- Playback of songs stored on your device, and downloads for offline listening.

**Lyrics**
- Synced lyrics, line by line or word by word, from several providers (LRCLIB, Better Lyrics, BiniLyrics, Lyrics Plus, or Auto mode).
- Lyrics menu: reload, copy, follow along per line, translate, share, and search lyrics.

**Ask AI (Olyuno AI)**
- Ask what a song means, get recommendations, or see what is in an album or playlist.
- Olyuno AI uses real tools (search songs, read lyrics, search artists, albums, and playlists). The activity indicator appears only while a tool is actually running.
- Two models: Olyuno 1.0 (default) and Olyuno 2.0, with chat history and automatic titles.

**Player and sound**
- A Dynamic Island card when you leave the app.
- Equalizer, bass boost, volume normalization, skip silence, and a sleep timer.

**Appearance and more**
- White, Black, or Custom themes, a Glass mode, and smooth animations that can be turned off.
- Skeleton loading views, and a "Try again" button on every view that fails to load.
- A Statistics page for your listening history.
- Announcements on the Information page, with notifications.
- Available in Indonesian and English.

## Installation

Download the latest APK from the [Releases](../../releases) tab. If there is no release yet, open the Actions tab, choose the Build APK workflow, and download the `Olyuno-apk` artifact.

Requires Android 8.0 (API 26) or newer. Allow notifications so that media controls and announcements can appear.

## Building from source

Prerequisites: JDK 17 and the Android SDK.

```bash
git clone https://github.com/Alfin-Olyuno/olyuno.git
cd olyuno
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`.

Release builds read the keystore from environment variables or GitHub Secrets (see `.github/workflows/build.yml`). The keystore is not stored in the repository.

## Project structure

| Folder | Contents |
| --- | --- |
| `app/src/main/java/app/tunes/ui` | Jetpack Compose screens and components |
| `.../player` | Playback (Media3), Dynamic Island, equalizer, notifications |
| `.../lyrics` | Lyrics providers and matching |
| `.../ai` | Olyuno AI: chat, tools (function calling), lyrics analysis |
| `.../data` | Local storage (Room), Information, statistics |
| `.../i18n` | Indonesian and English translations |

## Built with

Kotlin, Jetpack Compose (Material 3), Media3 ExoPlayer, Room, OkHttp, Coil, WorkManager, kotlinx.serialization.

## Changelog

See [CHANGELOG.md](CHANGELOG.md) (written in Indonesian).

## Contributing

Olyuno is developed by one person. Bug reports, suggestions, and feature ideas are welcome through [Issues](../../issues).

## Disclaimer

Olyuno is an independent project and is not affiliated with YouTube, Google, or any lyrics provider. All music and lyrics belong to their respective rights holders.
