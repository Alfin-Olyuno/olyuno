-- Poster akun Olyuno (masuk dengan Google): gambar poster + index.json di bucket privat, satu folder per akun.
-- Jalankan sekali di SQL Editor Supabase project olyuno-backend.
-- Batas: 3 MB per file (JPEG poster biasanya 0,3-0,9 MB). Aplikasi menyimpan maksimal 30 poster terbaru per akun.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('user-posters', 'user-posters', false, 3145728, array['image/jpeg', 'application/json'])
on conflict (id) do update
  set public = false,
      file_size_limit = excluded.file_size_limit,
      allowed_mime_types = excluded.allowed_mime_types;

-- Tiap akun hanya bisa membaca, menulis, dan menghapus file di folder bernama id akunnya sendiri.
create policy "user_posters_select_own" on storage.objects
  for select to authenticated
  using (bucket_id = 'user-posters' and (storage.foldername(name))[1] = (select auth.uid())::text);
create policy "user_posters_insert_own" on storage.objects
  for insert to authenticated
  with check (bucket_id = 'user-posters' and (storage.foldername(name))[1] = (select auth.uid())::text);
create policy "user_posters_update_own" on storage.objects
  for update to authenticated
  using (bucket_id = 'user-posters' and (storage.foldername(name))[1] = (select auth.uid())::text)
  with check (bucket_id = 'user-posters' and (storage.foldername(name))[1] = (select auth.uid())::text);
create policy "user_posters_delete_own" on storage.objects
  for delete to authenticated
  using (bucket_id = 'user-posters' and (storage.foldername(name))[1] = (select auth.uid())::text);
