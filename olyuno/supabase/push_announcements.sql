-- Push pengumuman Olyuno (FCM). SUDAH diterapkan ke project olyuno-backend (migration "push_announcements_fcm").
-- Disimpan di sini sebagai catatan; jalankan ulang hanya kalau memindah ke project Supabase lain.
create extension if not exists pg_net with schema extensions;

create table if not exists public.device_tokens (
  token       text primary key,
  lang        text,
  updated_at  timestamptz not null default now()
);
alter table public.device_tokens enable row level security;

-- Anon tidak punya akses langsung ke tabel ini. Pendaftaran token lewat fungsi register_device_token (migration
-- "device_token_register_rpc"), karena upsert langsung dari anon butuh hak SELECT yang tidak mau kita buka.
drop policy if exists "anon register token" on public.device_tokens;
drop policy if exists "anon refresh token" on public.device_tokens;
revoke all on public.device_tokens from anon, authenticated;

create or replace function public.register_device_token(p_token text, p_lang text default null)
returns void
language plpgsql
security definer
set search_path = public
as $$
begin
  if p_token is null or length(p_token) < 20 or length(p_token) > 4096 then
    return;
  end if;
  insert into public.device_tokens (token, lang, updated_at)
  values (p_token, left(p_lang, 16), now())
  on conflict (token) do update set lang = excluded.lang, updated_at = now();
end;
$$;

revoke execute on function public.register_device_token(text, text) from public;
grant execute on function public.register_device_token(text, text) to anon, authenticated;

-- Konfigurasi privat (RLS aktif tanpa policy = hanya service role yang bisa baca).
create table if not exists public.push_config (
  key   text primary key,
  value text not null
);
alter table public.push_config enable row level security;
revoke all on public.push_config from anon, authenticated;

insert into public.push_config (key, value)
values ('webhook_secret', replace(gen_random_uuid()::text || gen_random_uuid()::text, '-', ''))
on conflict (key) do nothing;

-- Saat pengumuman diterbitkan, panggil Edge Function push-announcement. Gagal kirim tidak menggagalkan penyimpanan pengumuman.
-- (ganti URL kalau project Supabase-nya lain)
create or replace function public.notify_announcement_push()
returns trigger
language plpgsql
security definer
set search_path = public, extensions
as $$
begin
  if new.published is true and (tg_op = 'INSERT' or old.published is not true) then
    begin
      perform net.http_post(
        url := 'https://wiglnpjlzawejqohqqlk.supabase.co/functions/v1/push-announcement',
        headers := jsonb_build_object(
          'Content-Type', 'application/json',
          'x-webhook-secret', (select value from public.push_config where key = 'webhook_secret')
        ),
        body := jsonb_build_object(
          'type', tg_op,
          'record', to_jsonb(new),
          'old_record', case when tg_op = 'UPDATE' then to_jsonb(old) else null end
        )
      );
    exception when others then
      raise warning 'push-announcement gagal dipanggil: %', sqlerrm;
    end;
  end if;
  return new;
end;
$$;

revoke execute on function public.notify_announcement_push() from public, anon, authenticated;

drop trigger if exists announcements_push on public.announcements;
create trigger announcements_push
  after insert or update of published on public.announcements
  for each row execute function public.notify_announcement_push();
