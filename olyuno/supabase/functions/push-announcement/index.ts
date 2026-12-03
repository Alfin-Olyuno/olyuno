// Edge Function: kirim push FCM (data-only, prioritas tinggi) ke semua perangkat saat pengumuman diterbitkan.
// Dipicu Database Webhook pada tabel `announcements` (Insert dan Update). App yang menerima "bangun" ini
// mengambil isi pengumuman dari tabel sendiri, jadi pesan push tidak membawa teks pengumuman.
//
// Dipicu trigger `announcements_push` (pg_net) yang mengirim header x-webhook-secret; nilainya disimpan di tabel privat
// `push_config` (key = webhook_secret), jadi tidak perlu secret tambahan.
// Secret yang dibutuhkan: FIREBASE_SERVICE_ACCOUNT = isi file JSON service account Firebase.
// SUPABASE_URL dan SUPABASE_SERVICE_ROLE_KEY disediakan otomatis oleh Supabase.
import { createClient } from "npm:@supabase/supabase-js@2";

const sa = JSON.parse(Deno.env.get("FIREBASE_SERVICE_ACCOUNT") ?? "{}");
const db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);

const b64url = (b: ArrayBuffer | string) => {
  const bytes = typeof b === "string" ? new TextEncoder().encode(b) : new Uint8Array(b);
  let s = "";
  for (const x of bytes) s += String.fromCharCode(x);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
};

async function accessToken(): Promise<string> {
  const now = Math.floor(Date.now() / 1000);
  const head = b64url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claim = b64url(JSON.stringify({
    iss: sa.client_email,
    scope: "https://www.googleapis.com/auth/firebase.messaging",
    aud: "https://oauth2.googleapis.com/token",
    iat: now,
    exp: now + 3600,
  }));
  const pem = String(sa.private_key).replace(/-----[^-]+-----/g, "").replace(/\s+/g, "");
  const key = await crypto.subtle.importKey(
    "pkcs8",
    Uint8Array.from(atob(pem), (c) => c.charCodeAt(0)),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const sig = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(`${head}.${claim}`));
  const res = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion: `${head}.${claim}.${b64url(sig)}`,
    }),
  });
  const json = await res.json();
  if (!json.access_token) throw new Error("oauth gagal: " + JSON.stringify(json));
  return json.access_token;
}

Deno.serve(async (req) => {
  const { data: cfg } = await db.from("push_config").select("value").eq("key", "webhook_secret").maybeSingle();
  const webhookSecret = cfg?.value ?? "";
  if (!webhookSecret || req.headers.get("x-webhook-secret") !== webhookSecret) {
    return new Response("unauthorized", { status: 401 });
  }
  const payload = await req.json();
  const rec = payload.record;
  const old = payload.old_record;
  // Hanya saat pengumuman baru terbit: insert dengan published=true, atau update published false -> true.
  const becamePublished = rec?.published === true && (payload.type === "INSERT" || old?.published !== true);
  if (!becamePublished) return new Response("skip");

  const token = await accessToken();
  const url = `https://fcm.googleapis.com/v1/projects/${sa.project_id}/messages:send`;
  const dead: string[] = [];
  let sent = 0;
  let from = 0;
  const page = 1000;
  while (true) {
    const { data, error } = await db.from("device_tokens").select("token").range(from, from + page - 1);
    if (error) throw error;
    if (!data || data.length === 0) break;
    for (let i = 0; i < data.length; i += 50) {
      await Promise.all(data.slice(i, i + 50).map(async ({ token: t }) => {
        const r = await fetch(url, {
          method: "POST",
          headers: { Authorization: `Bearer ${token}`, "Content-Type": "application/json" },
          body: JSON.stringify({
            message: {
              token: t,
              data: { type: "announcement" },
              android: { priority: "HIGH", ttl: "3600s" },
            },
          }),
        });
        if (r.ok) sent++;
        else if (r.status === 404) dead.push(t); // token tidak berlaku lagi (app dihapus); 400 sengaja tidak dihapus: bisa jadi payload salah
        else await r.body?.cancel();
      }));
    }
    if (data.length < page) break;
    from += page;
  }
  if (dead.length) await db.from("device_tokens").delete().in("token", dead);
  return Response.json({ sent, removed: dead.length });
});
