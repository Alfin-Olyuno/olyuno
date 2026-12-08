-- Data umum untuk halaman olyuno.my.id/status. Hanya mode layanan, pesan, dan jumlah kejadian per hari.
-- Tanpa nama error, lokasi kode, atau versi.
create or replace function public.public_status()
returns json language sql stable security definer set search_path = '' as $$
  with d as (
    select ((now() at time zone 'Asia/Jakarta')::date - i) as day from generate_series(0, 6) i
  ), e as (
    select kind, (created_at at time zone 'Asia/Jakarta')::date as day
    from public.app_errors where created_at > now() - interval '8 days'
  )
  select json_build_object(
    'mode', (select mode from public.app_status where id = 1),
    'message', (select message from public.app_status where id = 1),
    'updated_at', (select updated_at from public.app_status where id = 1),
    'days', (select json_agg(json_build_object(
        'day', d.day,
        'crash', (select count(*) from e where e.day = d.day and kind = 'crash'),
        'playback', (select count(*) from e where e.day = d.day and kind = 'playback'),
        'load', (select count(*) from e where e.day = d.day and kind = 'load')
      ) order by d.day) from d)
  );
$$;
revoke all on function public.public_status() from public;
grant execute on function public.public_status() to anon, authenticated;
