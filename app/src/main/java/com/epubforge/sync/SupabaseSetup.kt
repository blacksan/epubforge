package com.epubforge.sync

/** Mirrors docs/supabase.sql so the app can copy it to the clipboard. Keep the two in sync. */
object SupabaseSetup {
    val SQL = """-- EpubForge sync setup for your own Supabase project: the sync table and the ebook file bucket.
-- Run once in the Supabase dashboard: SQL Editor -> New query -> paste -> Run.
-- Each signed-in user can only see and change their own row (row-level security).

create table if not exists public.epubforge_sync (
  user_id    uuid primary key default auth.uid() references auth.users (id) on delete cascade,
  data       jsonb       not null,
  version    bigint      not null default 1,
  updated_at timestamptz not null default now()
);

alter table public.epubforge_sync enable row level security;

drop policy if exists "Own sync row" on public.epubforge_sync;
create policy "Own sync row" on public.epubforge_sync
  for all to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

grant select, insert, update, delete on public.epubforge_sync to authenticated;

create or replace function public.epubforge_touch() returns trigger
language plpgsql set search_path = '' as ${"$"}${"$"}
begin
  new.updated_at := now();
  return new;
end ${"$"}${"$"};

drop trigger if exists epubforge_touch on public.epubforge_sync;
create trigger epubforge_touch before update on public.epubforge_sync
  for each row execute function public.epubforge_touch();

-- Imported ebook files (EPUB, PDF, ...) are kept in a private storage bucket, one folder per user.
-- Each signed-in user can only reach the files in their own folder. Safe to run again.
insert into storage.buckets (id, name, public, file_size_limit)
values ('epubforge-books', 'epubforge-books', false, 52428800)
on conflict (id) do nothing;

drop policy if exists "EpubForge books read" on storage.objects;
create policy "EpubForge books read" on storage.objects
  for select to authenticated
  using (bucket_id = 'epubforge-books' and (storage.foldername(name))[1] = (select auth.uid())::text);

drop policy if exists "EpubForge books add" on storage.objects;
create policy "EpubForge books add" on storage.objects
  for insert to authenticated
  with check (bucket_id = 'epubforge-books' and (storage.foldername(name))[1] = (select auth.uid())::text);

drop policy if exists "EpubForge books replace" on storage.objects;
create policy "EpubForge books replace" on storage.objects
  for update to authenticated
  using (bucket_id = 'epubforge-books' and (storage.foldername(name))[1] = (select auth.uid())::text)
  with check (bucket_id = 'epubforge-books' and (storage.foldername(name))[1] = (select auth.uid())::text);

drop policy if exists "EpubForge books delete" on storage.objects;
create policy "EpubForge books delete" on storage.objects
  for delete to authenticated
  using (bucket_id = 'epubforge-books' and (storage.foldername(name))[1] = (select auth.uid())::text);
"""
}
