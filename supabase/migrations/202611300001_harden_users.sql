-- Migration : 202611300001_harden_users
-- Tujuan    : Menghapus policy users yang terlalu longgar dan menutup eskalasi role
-- Depends   : baseline schema public
-- Rollback  : supabase/rollback/202611300001_harden_users.down.sql
--
-- CATATAN:
-- Migrasi ini tidak mencabut grant UPDATE dari authenticated. Parent tetap
-- dapat memperbarui profil sendiri, tetapi policy menolak perubahan role oleh
-- non-admin. Web admin dengan sesi Admin tetap dapat memperbarui semua baris.
-- Register dan update profile Android tetap dapat memakai backend/service role.

-- 1. Hapus policy ALL true yang membuat semua user bisa mengakses semua baris.
drop policy if exists "rls_users" on public.users;

-- 2. Hardening function SECURITY DEFINER.
create or replace function public.is_admin()
returns boolean
language plpgsql
security definer
set search_path = public, pg_temp
as $function$
begin
  return exists (
    select 1
    from public.users
    where id_users = auth.uid()
      and role = 'Admin'
  );
end;
$function$;

-- 3. Helper untuk membaca role user saat ini tanpa memicu rekursi RLS.
create or replace function public.current_user_role()
returns public.user_role
language sql
stable
security definer
set search_path = public, pg_temp
as $function$
  select role
  from public.users
  where id_users = auth.uid();
$function$;

-- 4. Batasi perubahan role: hanya admin yang boleh mengubah role.
--    Parent tetap bisa mengubah kolom profil lain miliknya sendiri.
drop policy if exists "update_users" on public.users;
create policy "update_users"
  on public.users
  for update
  to authenticated
  using (public.is_admin() or id_users = auth.uid())
  with check (
    public.is_admin()
    or (
      id_users = auth.uid()
      and role is not distinct from public.current_user_role()
    )
  );

-- 5. Policy self-insert sebagai jaring pengaman bila profile dibuat dari klien.
--    Role dipaksa Parent; admin tetap bisa insert lewat policy insert_users.
drop policy if exists "users_insert_self" on public.users;
create policy "users_insert_self"
  on public.users
  for insert
  to authenticated
  with check (id_users = auth.uid() and role = 'Parent');

-- Verifikasi setelah migrasi:
--
-- select policyname, cmd, qual, with_check
-- from pg_policies
-- where schemaname = 'public' and tablename = 'users'
-- order by policyname;
--
-- select has_table_privilege('authenticated', 'public.users', 'UPDATE') as table_update,
--        has_column_privilege('authenticated', 'public.users', 'role', 'UPDATE') as role_update;
--
-- select proname, proconfig
-- from pg_proc
-- where pronamespace = 'public'::regnamespace
--   and proname in ('is_admin', 'current_user_role');
