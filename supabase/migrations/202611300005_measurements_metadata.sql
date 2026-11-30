-- Migration : 202611300005_measurements_metadata
-- Tujuan    : Menambah metadata pengukuran, backfill, dedupe, dan unique constraint
-- Depends   : 202611300004_children_validation
-- Rollback  : supabase/rollback/202611300005_measurements_metadata.down.sql
--
-- CATATAN:
-- Kolom lama measured_at tetap dipertahankan untuk kompatibilitas web.
-- Trigger sync_measurement_dates menjaga measured_at dan measure_date tetap sama.
-- Baris lama diberi source = 'migration'. Baris baru default source = 'manual'.

-- 1. Tanggal pengukuran baru.
alter table public.measurements
  add column measure_date date;

update public.measurements
set measure_date = coalesce(
  measured_at,
  (now() at time zone 'Asia/Makassar')::date
);

alter table public.measurements
  alter column measure_date set not null,
  alter column measure_date set default current_date;

-- 2. Metadata pengukuran.
alter table public.measurements
  add column source text not null default 'migration',
  add column device_id text,
  add column measured_by uuid references public.users (id_users) on delete set null,
  add column updated_at timestamptz,
  add column updated_by uuid references public.users (id_users) on delete set null,
  add column created_at timestamptz not null default now();

alter table public.measurements
  alter column source set default 'manual';

alter table public.measurements
  add constraint measurements_source_check
  check (source in ('manual', 'device', 'migration'));

-- 3. Deteksi duplikat sebelum unique constraint.
do $$
declare
  dup_count integer;
begin
  select count(*) into dup_count
  from (
    select children_id, measure_date
    from public.measurements
    group by children_id, measure_date
    having count(*) > 1
  ) d;

  if dup_count > 0 then
    raise exception 'Ditemukan % pasangan (children_id, measure_date) duplikat. Perbaiki manual sebelum migrasi.', dup_count;
  end if;
end $$;

alter table public.measurements
  add constraint measurements_children_measure_date_unique
  unique (children_id, measure_date);

-- 4. Sinkronisasi kolom lama dan baru.
create or replace function public.sync_measurement_dates()
returns trigger
language plpgsql
set search_path = public, pg_temp
as $function$
begin
  if tg_op = 'INSERT' then
    if new.measured_at is null then
      new.measured_at := coalesce(
        new.measure_date,
        (now() at time zone 'Asia/Makassar')::date
      );
    end if;

    if new.measure_date is null then
      new.measure_date := new.measured_at;
    end if;

    -- Web lama menulis measured_at; kolom lama menang saat insert.
    if new.measure_date <> new.measured_at then
      new.measure_date := new.measured_at;
    end if;
  else
    if new.measured_at is distinct from old.measured_at
       and new.measure_date is not distinct from old.measure_date then
      new.measure_date := new.measured_at;
    elsif new.measure_date is distinct from old.measure_date
          and new.measured_at is not distinct from old.measured_at then
      new.measured_at := new.measure_date;
    elsif new.measured_at is distinct from old.measured_at
          and new.measure_date is distinct from old.measure_date
          and new.measure_date <> new.measured_at then
      -- Keduanya berubah tetapi tidak konsisten; measure_date menang.
      new.measured_at := new.measure_date;
    end if;

    if new.measure_date is null then
      new.measure_date := coalesce(
        old.measure_date,
        (now() at time zone 'Asia/Makassar')::date
      );
    end if;

    if new.measured_at is null then
      new.measured_at := new.measure_date;
    end if;
  end if;

  return new;
end;
$function$;

create trigger measurements_sync_dates
  before insert or update on public.measurements
  for each row
  execute function public.sync_measurement_dates();

create trigger measurements_set_updated_at
  before update on public.measurements
  for each row
  execute function public.set_updated_at();

-- 5. Backfill baseline anak dari pengukuran terbaru bila kolom masih kosong.
with latest as (
  select distinct on (children_id)
    children_id,
    "heightCm",
    "weightKg",
    "headCm",
    "armCm"
  from public.measurements
  where children_id is not null
  order by children_id, measure_date desc, id desc
)
update public.children c
set "heightCm" = coalesce(c."heightCm", l."heightCm"),
    "weightKg" = coalesce(c."weightKg", l."weightKg"),
    "headCm" = coalesce(c."headCm", l."headCm"),
    "armCm" = coalesce(c."armCm", l."armCm")
from latest l
where c.id = l.children_id
  and (
    c."heightCm" is null
    or c."weightKg" is null
    or c."headCm" is null
    or c."armCm" is null
  );

-- Verifikasi setelah migrasi:
--
-- select source, count(*) from public.measurements group by source;
-- select count(*) filter (where measure_date is null) as tanpa_measure_date
-- from public.measurements;
-- select count(*) filter (where measure_date <> measured_at) as tidak_sinkron
-- from public.measurements;
-- select count(*) from public.children where "armCm" is not null;
