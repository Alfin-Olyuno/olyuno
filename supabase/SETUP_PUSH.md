# Setup push pengumuman (FCM)

Sekali saja. Tanpa langkah ini app tetap jalan (pengumuman dicek tiap ~15 menit).

1. **Firebase**: buat project di console.firebase.google.com (gratis, Analytics boleh dimatikan) > Add app > Android,
   package name `com.oyluno.app`. Unduh `google-services.json`, taruh di folder `app/` (sejajar `app/build.gradle.kts`),
   lalu commit. Build berikutnya otomatis memakai FCM.
2. **Service account**: Firebase > Project settings > Service accounts > Generate new private key (file JSON).
3. **Tabel token**: Supabase > SQL Editor, jalankan isi `supabase/push_announcements.sql`.
4. **Edge Function**: deploy `supabase/functions/push-announcement` (`supabase functions deploy push-announcement --no-verify-jwt`),
   lalu set secret:
   - `supabase secrets set FIREBASE_SERVICE_ACCOUNT="$(cat service-account.json)"`
   - `supabase secrets set PUSH_WEBHOOK_SECRET=<string-acak-panjang>`
5. **Database Webhook**: Supabase > Database > Webhooks > Create: tabel `announcements`, event Insert dan Update,
   tipe Supabase Edge Functions > `push-announcement`, tambahkan HTTP header `x-webhook-secret` = nilai secret tadi.

Catatan: HP yang aplikasinya "Paksa berhenti" dari pengaturan Android tidak menerima push sampai app dibuka lagi
(aturan Android); pemeriksaan berkala tetap jadi cadangan.
