-- Laporan error anonim: tanpa akun, ID perangkat, pesan error, atau lagu. Disimpan 30 hari.
create table if not exists public.app_errors (
  id bigint generated always as identity primary key,
  kind text not null check (kind in ('crash','playback','load')),
  name text not null,
  location text not null default '',
  version text not null default '',
  created_at timestamptz not null default now()
);
create index if not exists app_errors_time on public.app_errors (created_at desc);
alter table public.app_errors enable row level security;
revoke all on public.app_errors from anon, authenticated;

create or replace function public.report_error(p_kind text, p_name text, p_location text, p_version text)
returns void language plpgsql security definer set search_path = '' as $$
begin
  if p_kind not in ('crash','playback','load') or coalesce(p_name,'') = '' then return; end if;
  -- Pembatas banjir: maksimal 120 laporan per menit.
  if (select count(*) from public.app_errors where created_at > now() - interval '1 minute') >= 120 then return; end if;
  delete from public.app_errors where created_at < now() - interval '30 days';
  insert into public.app_errors (kind, name, location, version)
  values (p_kind, left(p_name, 80), left(coalesce(p_location,''), 120), left(coalesce(p_version,''), 20));
end $$;
revoke all on function public.report_error(text,text,text,text) from public;
grant execute on function public.report_error(text,text,text,text) to anon, authenticated;

create or replace function public.monitor_stats()
returns json language sql stable security definer set search_path = '' as $$
  with d as (
    select ((now() at time zone 'Asia/Jakarta')::date - i) as day from generate_series(0, 6) i
  ), e as (
    select kind, name, location, version, (created_at at time zone 'Asia/Jakarta')::date as day
    from public.app_errors where created_at > now() - interval '8 days'
  )
  select json_build_object(
    'days', (select json_agg(json_build_object(
        'day', d.day,
        'crash', (select count(*) from e where e.day = d.day and kind = 'crash'),
        'playback', (select count(*) from e where e.day = d.day and kind = 'playback'),
        'load', (select count(*) from e where e.day = d.day and kind = 'load')
      ) order by d.day) from d),
    'top', coalesce((select json_agg(t) from (
        select name, location, version, count(*) as total from e
        where kind = 'crash' and day >= (select min(day) from d)
        group by 1,2,3 order by total desc limit 5) t), '[]'::json)
  );
$$;
revoke all on function public.monitor_stats() from public, anon, authenticated;
grant execute on function public.monitor_stats() to service_role;
