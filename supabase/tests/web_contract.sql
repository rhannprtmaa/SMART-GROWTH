\set ON_ERROR_STOP on

-- Verifikasi kontrak web terhadap skema pengukuran.
-- Mensimulasikan web admin lama yang menulis kolom lama langsung sebagai
-- authenticated Admin, lalu membaca dengan query dashboard/ekspor lama.
--
-- psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f supabase/tests/web_contract.sql

begin;

delete from public.measurements where children_id = 880101;
delete from public.children where id = 880101;

insert into auth.users (id)
values
  ('dddddddd-dddd-4ddd-8ddd-dddddddddddd'),
  ('eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee')
on conflict (id) do nothing;

insert into public.users (id_users, name, role)
values
  ('dddddddd-dddd-4ddd-8ddd-dddddddddddd', 'Kader Web Test', 'Admin'),
  ('eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee', 'Parent Web Test', 'Parent')
on conflict (id_users) do update
set name = excluded.name,
    role = excluded.role;

insert into public.children (id, users_id, name, gender, birth, validation_status)
values (
  880101,
  'eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee',
  'Anak Web Test',
  'L',
  current_date - 800,
  'verified'
);

-- Web lama menulis kolom lama saja. source, measure_date, measured_by,
-- created_at, updated_at harus terisi default/trigger.
set local role authenticated;
set local request.jwt.claims = '{"sub":"dddddddd-dddd-4ddd-8ddd-dddddddddddd","role":"authenticated"}';

do $$
declare
  v public.measurements;
begin
  insert into public.measurements (
    children_id,
    measured_at,
    "heightCm",
    "weightKg",
    "headCm",
    "armCm"
  )
  values (880101, current_date, 82.5, 10.8, 44.0, 13.0)
  returning * into v;

  if v.measure_date <> current_date
     or v.measured_at <> current_date
     or v.source <> 'manual'
     or v.created_at is null
     or v.measured_by is not null
     or v.updated_at is not null
  then
    raise exception 'FAIL: kolom baru tidak kompatibel dengan insert web lama: %', row_to_json(v);
  end if;

  raise notice 'PASS: insert web lama mengisi measure_date/source/created_at';
end $$;

-- Query dashboard lama: pengukuran terbaru per anak memakai kolom lama.
do $$
declare
  v_count integer;
  v_weight double precision;
begin
  select count(*), max("weightKg")
  into v_count, v_weight
  from (
    select distinct on (children_id)
      children_id,
      "weightKg"
    from public.measurements
    where children_id = 880101
    order by children_id, measured_at desc, id desc
  ) latest;

  if v_count <> 1 or v_weight <> 10.8 then
    raise exception 'FAIL: query dashboard lama tidak membaca pengukuran baru';
  end if;

  raise notice 'PASS: query dashboard lama membaca pengukuran baru';
end $$;

-- Web harus tetap bisa membaca baris historis source = 'migration'.
reset role;
insert into public.measurements (
  children_id,
  measured_at,
  measure_date,
  "heightCm",
  "weightKg",
  source
)
values (880101, current_date - 30, current_date - 30, 80.0, 10.2, 'migration');

set local role authenticated;
set local request.jwt.claims = '{"sub":"dddddddd-dddd-4ddd-8ddd-dddddddddddd","role":"authenticated"}';

do $$
declare
  v_count integer;
begin
  select count(*) into v_count
  from public.measurements
  where children_id = 880101
    and source = 'migration';

  if v_count <> 1 then
    raise exception 'FAIL: baris migration tidak terbaca';
  end if;

  raise notice 'PASS: baris source = migration tetap terbaca';
end $$;

-- Query ekspor puskesmas memakai kolom lama; tidak boleh error.
do $$
declare
  v_count integer;
begin
  select count(*) into v_count
  from public.measurements m
  join public.children c on c.id = m.children_id
  where m.children_id = 880101
    and m.measured_at is not null
    and m."heightCm" is not null
    and m."weightKg" is not null;

  if v_count <> 2 then
    raise exception 'FAIL: query ekspor lama mendapat % baris, harus 2', v_count;
  end if;

  raise notice 'PASS: query ekspor lama membaca pengukuran manual + migration';
end $$;

-- Parent tetap bisa membaca pengukuran anak sendiri dengan kolom lama.
set local request.jwt.claims = '{"sub":"eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee","role":"authenticated"}';

do $$
declare
  v_count integer;
begin
  select count(*) into v_count
  from public.measurements
  where children_id = 880101;

  if v_count <> 2 then
    raise exception 'FAIL: Parent membaca % pengukuran, harus 2', v_count;
  end if;

  raise notice 'PASS: Parent membaca pengukuran anak sendiri';
end $$;

rollback;
