// Status aplikasi + data Monitor. Hanya pemilik (admin_owner, wajib 2FA), sama seperti admin-api.
import { createClient } from "npm:@supabase/supabase-js@2";

const sb = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!, {
  auth: { persistSession: false },
});
const res = (status: number, body: unknown) =>
  new Response(JSON.stringify(body), { status, headers: { "content-type": "application/json", "cache-control": "no-store" } });

function aalOf(jwt: string): string {
  try {
    const p = jwt.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
    return JSON.parse(atob(p.padEnd(Math.ceil(p.length / 4) * 4, "="))).aal ?? "";
  } catch {
    return "";
  }
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return res(405, { error: "Metode tidak diizinkan" });
  const jwt = (req.headers.get("authorization") ?? "").replace(/^Bearer\s+/i, "");
  if (!jwt) return res(401, { error: "Belum login" });
  const { data: u, error: ue } = await sb.auth.getUser(jwt);
  if (ue || !u?.user) return res(401, { error: "Sesi tidak valid" });
  const { data: owner } = await sb.from("admin_owner").select("user_id").maybeSingle();
  if (!owner || owner.user_id !== u.user.id) return res(403, { error: "Tidak diizinkan" });
  if (aalOf(jwt) !== "aal2") return res(403, { error: "MFA_REQUIRED" });

  const b = await req.json().catch(() => ({}));
  if (b.action === "monitor") {
    const { data, error } = await sb.rpc("monitor_stats");
    return error ? res(500, { error: "Gagal membaca data" }) : res(200, data);
  }
  if (!["normal", "gangguan", "perbaikan"].includes(b.mode)) return res(400, { error: "Mode tidak dikenal" });
  const { error } = await sb.from("app_status").update({
    mode: b.mode,
    message: String(b.message ?? "").trim().slice(0, 160),
    updated_at: new Date().toISOString(),
  }).eq("id", 1);
  return error ? res(500, { error: "Gagal menyimpan status" }) : res(200, { ok: true });
});
