-- Data penting akun Olyuno (masuk dengan Google): satu baris per akun, hanya bisa dibaca dan diubah pemiliknya.
-- Jalankan sekali di SQL Editor Supabase project olyuno-backend.
create table if not exists public.user_backups (
  user_id uuid primary key references auth.users(id) on delete cascade,
  data jsonb not null,
  updated_at timestamptz not null default now()
);

alter table public.user_backups enable row level security;

create policy "user_backups_select_own" on public.user_backups
  for select to authenticated using ((select auth.uid()) = user_id);
create policy "user_backups_insert_own" on public.user_backups
  for insert to authenticated with check ((select auth.uid()) = user_id);
create policy "user_backups_update_own" on public.user_backups
  for update to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "user_backups_delete_own" on public.user_backups
  for delete to authenticated using ((select auth.uid()) = user_id);
