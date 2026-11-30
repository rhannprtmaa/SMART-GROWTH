-- Migration : 202611300006_indexes_timezone
-- Tujuan    : Menambah index query posyandu dan menetapkan zona waktu WITA
-- Depends   : 202611300005_measurements_metadata
-- Rollback  : supabase/rollback/202611300006_indexes_timezone.down.sql
--
-- CATATAN:
-- Zona waktu database diset ke Asia/Makassar agar current_date dan tampilan
-- timestamp konsisten WITA. Default measure_date tetap eksplisit WITA supaya
-- tidak bergantung pada timezone sesi.

-- 1. Zona waktu database.
do $$
begin
  execute format(
    'alter database %I set timezone = %L',
    current_database(),
    'Asia/Makassar'
  );
end $$;

-- 2. Default measure_date eksplisit WITA.
alter table public.measurements
  alter column measure_date
  set default ((now() at time zone 'Asia/Makassar')::date);

-- 3. Index untuk query Parent dan Kader.
create index children_users_id_idx
  on public.children (users_id);

create index children_validation_pending_idx
  on public.children (validation_status)
  where validation_status = 'pending';

create index measurements_measure_date_idx
  on public.measurements (measure_date desc);

create index posyandu_dates_status_date_idx
  on public.posyandu_dates (status, posyandu_date desc);

-- Index child_id lama diganti composite agar riwayat absensi per anak
-- sekaligus terurut tanggal.
drop index if exists public.attendance_items_child_id_idx;
create index attendance_items_child_date_idx
  on public.attendance_items (child_id, attendance_date desc);

create index attendance_items_measurement_id_idx
  on public.attendance_items (measurement_id);

-- Verifikasi setelah migrasi:
--
-- show timezone; -- sesi baru harus Asia/Makassar
-- select ('2026-11-30 16:30:00+00'::timestamptz)::date; -- harus 2026-12-01
--
-- select pg_get_expr(adbin, adrelid)
-- from pg_attrdef
-- where adrelid = 'public.measurements'::regclass
--   and adnum = (
--     select attnum from pg_attribute
--     where attrelid = 'public.measurements'::regclass
--       and attname = 'measure_date'
--   );
--
-- set enable_seqscan = off;
-- explain select *
-- from public.attendance_items
-- where attendance_date = current_date
-- order by status;
