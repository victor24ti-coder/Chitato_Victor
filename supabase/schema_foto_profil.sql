-- ════════════════════════════════════════════════════════════════════════════
-- SIMANDAT DISNAKER — Foto profil pengguna (kolom + penyimpanan gambar)
-- Jalankan di Supabase → SQL Editor → Run. Aman dijalankan lebih dari sekali.
-- ════════════════════════════════════════════════════════════════════════════

-- Lokasi file foto di bucket `avatar` (null = belum ada foto)
alter table public.users add column if not exists foto_path text;

-- Bucket publik khusus foto profil: maks. 2 MB, hanya gambar
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('avatar', 'avatar', true, 2097152, array['image/jpeg', 'image/png', 'image/webp'])
on conflict (id) do update
    set public = true, file_size_limit = 2097152, allowed_mime_types = array['image/jpeg', 'image/png', 'image/webp'];

-- Aplikasi memakai anon key (tanpa Supabase Auth), jadi anon diberi izin
-- baca / upload / hapus khusus di bucket `avatar`. Cocok untuk proyek kuliah.
drop policy if exists "avatar_baca"  on storage.objects;
drop policy if exists "avatar_tulis" on storage.objects;
drop policy if exists "avatar_hapus" on storage.objects;
create policy "avatar_baca"  on storage.objects for select to anon, authenticated using (bucket_id = 'avatar');
create policy "avatar_tulis" on storage.objects for insert to anon, authenticated with check (bucket_id = 'avatar');
create policy "avatar_hapus" on storage.objects for delete to anon, authenticated using (bucket_id = 'avatar');

notify pgrst, 'reload schema';
