-- Rollback : 202611300007_rls
-- Tujuan   : Menghapus policy dan helper RLS dari DB-06
-- Warning  : Setelah rollback, posyandu_dates dan attendance_items tidak lagi
--            dilindungi RLS. Gunakan hanya untuk keadaan darurat di staging.

drop policy if exists "attendance_items_parent_select" on public.attendance_items;
drop policy if exists "attendance_items_kader_update" on public.attendance_items;
drop policy if exists "attendance_items_kader_insert" on public.attendance_items;
drop policy if exists "attendance_items_kader_select" on public.attendance_items;
alter table public.attendance_items disable row level security;

drop policy if exists "posyandu_dates_parent_select" on public.posyandu_dates;
drop policy if exists "posyandu_dates_kader_update" on public.posyandu_dates;
drop policy if exists "posyandu_dates_kader_insert" on public.posyandu_dates;
drop policy if exists "posyandu_dates_kader_select" on public.posyandu_dates;
alter table public.posyandu_dates disable row level security;

drop policy if exists "children_parent_insert" on public.children;

-- Pulihkan policy UPDATE baseline yang diganti migrasi ini.
drop policy if exists "children_parent_update" on public.children;
drop policy if exists "users_children_access" on public.children;
create policy "users_children_access"
  on public.children
  for update
  to authenticated
  using (users_id = auth.uid())
  with check (users_id = auth.uid());

drop trigger if exists children_guard_validation on public.children;
drop function if exists public.guard_child_validation();

drop function if exists public.is_parent();
drop function if exists public.is_kader();
