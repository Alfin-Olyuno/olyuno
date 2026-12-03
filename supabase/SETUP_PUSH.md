# Setup push pengumuman (FCM)

Status di project Supabase `olyuno-backend`:
- [x] Tabel `device_tokens`, `push_config`, trigger `announcements_push`, ekstensi `pg_net` (migration `push_announcements_fcm`).
- [x] Edge Function `push-announcement` ter-deploy (Verify JWT mati; dijaga header x-webhook-secret dari tabel `push_config`).
- [x] `app/google-services.json` terpasang (project Firebase `olyuno-music`, klien `com.oyluno.app`).
- [x] Secret `FIREBASE_SERVICE_ACCOUNT` (isi file JSON service account Firebase) di Supabase > Edge Functions > Secrets.
- [x] Fungsi `register_device_token` (RPC) untuk pendaftaran token dari app (migration `device_token_register_rpc`).

Service account: Firebase > Project settings > Service accounts > Generate new private key. Jangan di-commit.

Tes: buka app sekali (token masuk `device_tokens`), tutup app, terbitkan pengumuman (published = true).
Kalau tidak muncul: Supabase > Edge Functions > push-announcement > Logs.

HP yang app-nya "Paksa berhenti" tidak menerima push sampai app dibuka lagi (aturan Android); cek berkala ~15 menit jadi cadangan.
