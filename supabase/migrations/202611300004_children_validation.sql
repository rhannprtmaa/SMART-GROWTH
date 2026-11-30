-- Migration : 202611300004_children_validation
-- Tujuan    : Menambah status validasi anak dan kolom armCm
-- Depends   : 202611300002_posyandu_dates
-- Rollback  : supabase/rollback/202611300004_children_validation.down.sql
--
-- CATATAN:
-- Semua anak existing dianggap sudah diverifikasi karena berasal dari data
-- lama/import. Anak baru dari Parent akan memakai default 'pending'.

alter table public.children
  add column validation_status text not null default 'pending',
  add column verified_by uuid references public.users (id_users) on delete set null,
  add column verified_at timestamptz,
  add column verification_note text,
  add column "armCm" double precision;

alter table public.children
  add constraint children_validation_status_check
  check (validation_status in ('pending', 'verified', 'rejected'));

update public.children
set validation_status = 'verified',
    verified_at = coalesce(created_at, now()),
    verification_note = 'migrasi'
where validation_status = 'pending';

-- Verifikasi setelah migrasi:
--
-- select validation_status, count(*)
-- from public.children
-- group by validation_status;
--
-- select count(*) filter (where verified_at is null) as tanpa_verified_at
-- from public.children;
--
-- insert into public.children (users_id, name, nik, gender, birth)
-- values ('<uuid-parent>', 'Tes', '9999999999999999', 'L', '2025-01-01')
-- returning validation_status; -- harus 'pending'
