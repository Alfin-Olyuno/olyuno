-- Push pengumuman Olyuno (FCM). Jalankan sekali di Supabase > SQL Editor.

create table if not exists public.device_tokens (
  token       text primary key,
  lang        text,
  updated_at  timestamptz not null default now()
);

alter table public.device_tokens enable row level security;

-- App (anon key) hanya boleh mendaftarkan / menyegarkan token; tidak boleh membaca atau menghapus daftar token.
drop policy if exists "anon register token" on public.device_tokens;
create policy "anon register token" on public.device_tokens
  for insert to anon with check (true);

drop policy if exists "anon refresh token" on public.device_tokens;
create policy "anon refresh token" on public.device_tokens
  for update to anon using (true) with check (true);

revoke select, delete on public.device_tokens from anon;
