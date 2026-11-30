-- Rollback : 202611300006_indexes_timezone
-- Tujuan   : Menghapus index baru dan mengembalikan zona waktu baseline
-- Warning  : Rollback mengembalikan timezone database ke default cluster.

drop index if exists public.attendance_items_measurement_id_idx;
drop index if exists public.attendance_items_child_date_idx;
create index attendance_items_child_id_idx
  on public.attendance_items (child_id);

drop index if exists public.posyandu_dates_status_date_idx;
drop index if exists public.measurements_measure_date_idx;
drop index if exists public.children_validation_pending_idx;
drop index if exists public.children_users_id_idx;

alter table public.measurements
  alter column measure_date
  set default current_date;

do $$
begin
  execute format(
    'alter database %I reset timezone',
    current_database()
  );
end $$;
