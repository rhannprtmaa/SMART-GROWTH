-- Rollback : 202611300005_measurements_metadata
-- Tujuan   : Menghapus metadata pengukuran dan unique constraint
-- Warning  : Backfill baseline anak tidak dikembalikan ke null.
--            Backup wajib tersedia sebelum rollback di production.

drop trigger if exists measurements_sync_dates on public.measurements;
drop trigger if exists measurements_set_updated_at on public.measurements;
drop function if exists public.sync_measurement_dates();

alter table public.measurements
  drop constraint if exists measurements_children_measure_date_unique;

alter table public.measurements
  drop constraint if exists measurements_source_check;

alter table public.measurements
  drop column if exists created_at,
  drop column if exists updated_by,
  drop column if exists updated_at,
  drop column if exists measured_by,
  drop column if exists device_id,
  drop column if exists source,
  drop column if exists measure_date;
