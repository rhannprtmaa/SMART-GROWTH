-- Migration : 202611300007_rls
-- Tujuan    : Helper role, proteksi validasi anak, dan RLS tabel posyandu
-- Depends   : 202611300006_indexes_timezone
-- Rollback  : supabase/rollback/202611300007_rls.down.sql
--
-- CATATAN:
-- service_role di Supabase memiliki BYPASSRLS. Di staging lokal, role tersebut
-- dibuat manual dan harus diberi bypassrls sebelum uji import.
-- Tabel resep tidak disentuh; RLS-nya tetap ditunda sebagai BL-01.
--
-- Kader masih boleh menulis langsung ke posyandu_dates/attendance_items pada
-- tahap ini. DB-07 akan memindahkan aturan bisnis ke RPC dan mencabut grant
-- tulis langsung agar aturan tidak bisa dilewati dari klien.

-- 1. Helper role.
create or replace function public.is_kader()
returns boolean
language sql
stable
security definer
set search_path = public, pg_temp
as $function$
  select exists (
    select 1
    from public.users
    where id_users = auth.uid()
      and role = 'Admin'
  );
$function$;

create or replace function public.is_parent()
returns boolean
language sql
stable
security definer
set search_path = public, pg_temp
as $function$
  select exists (
    select 1
    from public.users
    where id_users = auth.uid()
      and role = 'Parent'
  );
$function$;

-- 2. Cegah Parent mengubah kolom validasi anak.
--    RLS tidak bisa membatasi kolom, jadi perubahan kolom validasi dijaga
--    trigger. Kader, service role, dan fungsi security definer (current_user
--    bukan role klien) tetap boleh.
--
--    Pengecualian: Parent boleh mengirim ulang anak rejected menjadi pending.
create or replace function public.guard_child_validation()
returns trigger
language plpgsql
set search_path = public, pg_temp
as $function$
begin
  if current_user not in ('authenticated', 'anon')
     or public.is_kader()
     or coalesce(auth.role(), '') = 'service_role'
  then
    return new;
  end if;

  if new.verified_by is distinct from old.verified_by
     or new.verified_at is distinct from old.verified_at
     or new.verification_note is distinct from old.verification_note
  then
    raise exception 'Hanya kader yang dapat mengubah metadata validasi anak'
      using errcode = '42501';
  end if;

  if new.validation_status is distinct from old.validation_status
     and not (old.validation_status = 'rejected'
              and new.validation_status = 'pending')
  then
    raise exception 'Hanya kader yang dapat mengubah status validasi anak'
      using errcode = '42501';
  end if;

  return new;
end;
$function$;

drop trigger if exists children_guard_validation on public.children;
create trigger children_guard_validation
  before update on public.children
  for each row
  execute function public.guard_child_validation();

-- 3. Parent boleh menambah anak sendiri, tetapi hanya sebagai pending.
drop policy if exists "children_parent_insert" on public.children;
create policy "children_parent_insert"
  on public.children
  for insert
  to authenticated
  with check (
    users_id = auth.uid()
    and validation_status = 'pending'
    and verified_by is null
    and verified_at is null
    and verification_note is null
  );

-- 4. Parent hanya boleh mengubah anak yang belum verified.
--    Policy lama users_children_access terlalu longgar karena tidak melihat
--    validation_status. Ganti, jangan biarkan keduanya aktif.
drop policy if exists "users_children_access" on public.children;
drop policy if exists "children_parent_update" on public.children;
create policy "children_parent_update"
  on public.children
  for update
  to authenticated
  using (
    users_id = auth.uid()
    and validation_status <> 'verified'
  )
  with check (
    users_id = auth.uid()
    and validation_status <> 'verified'
  );

-- 5. Tabel yang sudah ber-RLS: pastikan tetap aktif.
alter table public.users enable row level security;
alter table public.children enable row level security;
alter table public.measurements enable row level security;

-- 6. Tabel baru: aktifkan RLS.
alter table public.posyandu_dates enable row level security;
alter table public.attendance_items enable row level security;

-- 7. Policy posyandu_dates.
drop policy if exists "posyandu_dates_kader_select" on public.posyandu_dates;
create policy "posyandu_dates_kader_select"
  on public.posyandu_dates
  for select
  to authenticated
  using (public.is_kader());

drop policy if exists "posyandu_dates_kader_insert" on public.posyandu_dates;
create policy "posyandu_dates_kader_insert"
  on public.posyandu_dates
  for insert
  to authenticated
  with check (public.is_kader());

drop policy if exists "posyandu_dates_kader_update" on public.posyandu_dates;
create policy "posyandu_dates_kader_update"
  on public.posyandu_dates
  for update
  to authenticated
  using (public.is_kader())
  with check (public.is_kader());

drop policy if exists "posyandu_dates_parent_select" on public.posyandu_dates;
create policy "posyandu_dates_parent_select"
  on public.posyandu_dates
  for select
  to authenticated
  using (
    status = 'open'
    or exists (
      select 1
      from public.attendance_items ai
      join public.children c on c.id = ai.child_id
      where ai.attendance_date = posyandu_dates.posyandu_date
        and c.users_id = auth.uid()
    )
  );

-- 8. Policy attendance_items.
drop policy if exists "attendance_items_kader_select" on public.attendance_items;
create policy "attendance_items_kader_select"
  on public.attendance_items
  for select
  to authenticated
  using (public.is_kader());

drop policy if exists "attendance_items_kader_insert" on public.attendance_items;
create policy "attendance_items_kader_insert"
  on public.attendance_items
  for insert
  to authenticated
  with check (public.is_kader());

drop policy if exists "attendance_items_kader_update" on public.attendance_items;
create policy "attendance_items_kader_update"
  on public.attendance_items
  for update
  to authenticated
  using (public.is_kader())
  with check (public.is_kader());

drop policy if exists "attendance_items_parent_select" on public.attendance_items;
create policy "attendance_items_parent_select"
  on public.attendance_items
  for select
  to authenticated
  using (
    exists (
      select 1
      from public.children c
      where c.id = attendance_items.child_id
        and c.users_id = auth.uid()
    )
  );

-- Verifikasi setelah migrasi:
--
-- select tablename, policyname, cmd, roles
-- from pg_policies
-- where schemaname = 'public'
--   and tablename in ('children', 'measurements', 'posyandu_dates', 'attendance_items')
-- order by tablename, policyname;
--
-- select relname, relrowsecurity
-- from pg_class
-- where relnamespace = 'public'::regnamespace
--   and relname in ('posyandu_dates', 'attendance_items');
