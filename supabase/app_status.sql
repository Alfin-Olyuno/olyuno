-- Status aplikasi (satu baris). Semua boleh membaca; menulis hanya lewat Edge Function app-status.
create table if not exists public.app_status (
  id int primary key default 1 check (id = 1),
  mode text not null default 'normal' check (mode in ('normal','gangguan','perbaikan')),
  message text not null default '' check (char_length(message) <= 160),
  updated_at timestamptz not null default now()
);
insert into public.app_status (id) values (1) on conflict do nothing;
alter table public.app_status enable row level security;
drop policy if exists app_status_read on public.app_status;
create policy app_status_read on public.app_status for select using (true);
grant select on public.app_status to anon, authenticated;
-- Realtime: halaman gangguan/perbaikan di aplikasi berubah seketika saat admin mengubah status.
do $$ begin
  alter publication supabase_realtime add table public.app_status;
exception when duplicate_object then null; end $$;
-- Realtime pengumuman (migration "announcements_realtime", sudah diterapkan).
do $$ begin
  alter publication supabase_realtime add table public.announcements;
exception when duplicate_object then null; end $$;
