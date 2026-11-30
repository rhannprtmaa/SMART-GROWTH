-- Migration : 202611300001_harden_users
-- Tujuan    : Menghapus policy users yang terlalu longgar dan menutup eskalasi role
-- Depends   : baseline schema public
-- Rollback  : supabase/rollback/202611300001_harden_users.down.sql
--
-- CATATAN:
-- Migrasi ini mengasumsikan register/update profile Android berjalan melalui
-- backend yang memakai service role. Verifikasi asumsi tersebut sebelum
-- menjalankan migrasi di staging.

-- 1. Hapus policy ALL true yang membuat semua user bisa mengakses semua baris.
drop policy if exists "rls_users" on public.users;

-- 2. Cabut UPDATE langsung dari authenticated.
--    Update profile tetap dilayani backend /users/update-profile/{id}.
--    Ini juga menutup jalur parent mengubah kolom role menjadi Admin.
revoke update on table public.users from authenticated;

-- 3. Policy self-insert sebagai jaring pengaman bila profile dibuat dari klien.
--    Role dipaksa Parent; admin tetap bisa insert lewat policy insert_users.
drop policy if exists "users_insert_self" on public.users;
create policy "users_insert_self"
  on public.users
  for insert
  to authenticated
  with check (id_users = auth.uid() and role = 'Parent');

-- 4. Hardening function SECURITY DEFINER.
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
-- where pronamespace = 'public'::regnamespace and proname = 'is_admin';
