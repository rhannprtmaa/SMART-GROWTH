-- Migration : 202611300009_rpc_measurement
-- Tujuan    : RPC validasi anak, walk-in, dan simpan/koreksi pengukuran
-- Depends   : 202611300008_rpc_attendance
-- Rollback  : supabase/rollback/202611300009_rpc_measurement.down.sql
--
-- CATATAN:
-- Semua fungsi adalah SECURITY DEFINER milik postgres, sehingga melewati RLS.
-- Setiap fungsi memeriksa auth.uid(), role kader, status tanggal, dan data
-- anak/daftar hadir secara manual.
--
-- Grant tulis langsung pada public.measurements TIDAK dicabut pada migrasi ini
-- karena web admin lama masih dapat menulis measurements secara langsung.
-- Pencabutan menunggu verifikasi kontrak web pada DB-10. RPC di bawah adalah
-- jalur resmi Android/Kader dan menjaga atomisitas daftar hadir + pengukuran.
--
-- Pengukuran selalu memakai p_date dari tanggal posyandu yang dipilih, lalu
-- divalidasi terhadap jam server WITA. Tanggal tidak boleh di masa depan.

-- 1. Validasi identitas anak dan set verified.
--    p_name/p_nik/p_gender/p_birth boleh null; nilai yang diisi akan
--    menggantikan identitas lama (koreksi inline oleh kader).
create or replace function public.verify_child(
  p_child_id integer,
  p_name text default null,
  p_nik text default null,
  p_gender public.gender default null,
  p_birth date default null,
  p_note text default null
)
returns public.children
language plpgsql
security definer
set search_path = public, pg_temp
as $function$
declare
  v_today date := (now() at time zone 'Asia/Makassar')::date;
  v_row public.children;
  v_name text;
  v_nik text;
  v_note text;
begin
  if auth.uid() is null then
    raise exception 'Sesi login tidak valid' using errcode = '42501';
  end if;

  if not public.is_kader() then
    raise exception 'Hanya kader yang dapat memvalidasi anak'
      using errcode = '42501';
  end if;

  if p_child_id is null then
    raise exception 'Anak wajib dipilih' using errcode = '22023';
  end if;

  select * into v_row
  from public.children
  where id = p_child_id
  for update;

  if not found then
    raise exception 'Data anak tidak ditemukan' using errcode = 'P0002';
  end if;

  if p_name is not null then
    v_name := trim(p_name);
    if v_name = '' then
      raise exception 'Nama anak wajib diisi' using errcode = '22023';
    end if;
  end if;

  if p_nik is not null then
    v_nik := nullif(trim(p_nik), '');
  end if;

  if p_birth is not null and p_birth > v_today then
    raise exception 'Tanggal lahir tidak boleh di masa depan'
      using errcode = '22023';
  end if;

  if p_note is not null then
    v_note := nullif(trim(p_note), '');
  end if;

  update public.children
  set name = coalesce(v_name, name),
      nik = case when p_nik is null then nik else v_nik end,
      gender = coalesce(p_gender, gender),
      birth = coalesce(p_birth, birth),
      validation_status = 'verified',
      verified_by = auth.uid(),
      verified_at = now(),
      verification_note = case when p_note is null then verification_note else v_note end
  where id = p_child_id
  returning * into v_row;

  return v_row;
end;
$function$;

-- 2. Tolak data anak dengan alasan yang wajib diisi.
create or replace function public.reject_child(
  p_child_id integer,
  p_note text
)
returns public.children
language plpgsql
security definer
set search_path = public, pg_temp
as $function$
declare
  v_row public.children;
  v_note text;
begin
  if auth.uid() is null then
    raise exception 'Sesi login tidak valid' using errcode = '42501';
  end if;

  if not public.is_kader() then
    raise exception 'Hanya kader yang dapat menolak data anak'
      using errcode = '42501';
  end if;

  if p_child_id is null then
    raise exception 'Anak wajib dipilih' using errcode = '22023';
  end if;

  v_note := nullif(trim(coalesce(p_note, '')), '');
  if v_note is null then
    raise exception 'Alasan penolakan wajib diisi' using errcode = '22023';
  end if;

  select * into v_row
  from public.children
  where id = p_child_id
  for update;

  if not found then
    raise exception 'Data anak tidak ditemukan' using errcode = 'P0002';
  end if;

  update public.children
  set validation_status = 'rejected',
      verified_by = auth.uid(),
      verified_at = now(),
      verification_note = v_note
  where id = p_child_id
  returning * into v_row;

  return v_row;
end;
$function$;

-- 3. Walk-in: kader mendaftarkan anak pada tanggal aktif.
--    Walk-in selalu membuat/mengaktifkan entri daftar hadir lebih dahulu.
create or replace function public.add_walk_in(
  p_date date,
  p_child_id integer
)
returns public.attendance_items
language plpgsql
security definer
set search_path = public, pg_temp
as $function$
declare
  v_today date := (now() at time zone 'Asia/Makassar')::date;
  v_date public.posyandu_dates;
  v_child public.children;
  v_row public.attendance_items;
begin
  if auth.uid() is null then
    raise exception 'Sesi login tidak valid' using errcode = '42501';
  end if;

  if not public.is_kader() then
    raise exception 'Hanya kader yang dapat menambah walk-in'
      using errcode = '42501';
  end if;

  if p_date is null or p_child_id is null then
    raise exception 'Tanggal dan anak wajib diisi' using errcode = '22023';
  end if;

  select * into v_date
  from public.posyandu_dates
  where posyandu_date = p_date;

  if not found then
    raise exception 'Tanggal posyandu tidak ditemukan' using errcode = 'P0002';
  end if;

  if v_date.status <> 'open' then
    raise exception 'Pendaftaran posyandu sudah ditutup'
      using errcode = '23514';
  end if;

  if p_date > v_today then
    raise exception 'Walk-in belum dapat dilakukan sebelum tanggal posyandu'
      using errcode = '23514';
  end if;

  select * into v_child
  from public.children
  where id = p_child_id;

  if not found then
    raise exception 'Data anak tidak ditemukan' using errcode = 'P0002';
  end if;

  select * into v_row
  from public.attendance_items
  where attendance_date = p_date
    and child_id = p_child_id
  for update;

  if found then
    if v_row.status = 'measured' then
      raise exception 'Anak sudah diukur pada tanggal ini'
        using errcode = '23505';
    end if;

    if v_row.status = 'registered' then
      raise exception 'Anak sudah terdaftar pada tanggal ini; gunakan entri yang ada'
        using errcode = '23505';
    end if;

    -- Entri canceled boleh diaktifkan kembali sebagai walk-in.
    update public.attendance_items
    set status = 'registered',
        source = 'kader',
        measurement_id = null
    where id = v_row.id
    returning * into v_row;

    return v_row;
  end if;

  begin
    insert into public.attendance_items (attendance_date, child_id, status, source)
    values (p_date, p_child_id, 'registered', 'kader')
    returning * into v_row;
  exception when unique_violation then
    raise exception 'Anak sudah terdaftar pada tanggal ini; gunakan entri yang ada'
      using errcode = '23505';
  end;

  return v_row;
end;
$function$;

-- 4. Simpan atau koreksi pengukuran, lalu tautkan ke daftar hadir.
--    Satu anak hanya punya satu pengukuran per tanggal; pemanggilan kedua
--    memperbarui baris yang sama (mode koreksi).
create or replace function public.save_measurement(
  p_date date,
  p_child_id integer,
  p_weight double precision,
  p_height double precision,
  p_head double precision default null,
  p_arm double precision default null,
  p_source text default 'manual',
  p_device_id text default null
)
returns public.measurements
language plpgsql
security definer
set search_path = public, pg_temp
as $function$
declare
  v_today date := (now() at time zone 'Asia/Makassar')::date;
  v_date public.posyandu_dates;
  v_child public.children;
  v_attendance public.attendance_items;
  v_measurement public.measurements;
  v_source text := lower(trim(coalesce(p_source, 'manual')));
  v_device_id text := nullif(trim(coalesce(p_device_id, '')), '');
begin
  if auth.uid() is null then
    raise exception 'Sesi login tidak valid' using errcode = '42501';
  end if;

  if not public.is_kader() then
    raise exception 'Hanya kader yang dapat menyimpan pengukuran'
      using errcode = '42501';
  end if;

  if p_date is null or p_child_id is null then
    raise exception 'Tanggal dan anak wajib diisi' using errcode = '22023';
  end if;

  if p_weight is null or p_height is null then
    raise exception 'Berat badan dan tinggi badan wajib diisi'
      using errcode = '22023';
  end if;

  if p_weight < 0.5 or p_weight > 50 then
    raise exception 'Berat badan harus berada di antara 0,5 dan 50 kg'
      using errcode = '22023';
  end if;

  if p_height < 20 or p_height > 150 then
    raise exception 'Tinggi badan harus berada di antara 20 dan 150 cm'
      using errcode = '22023';
  end if;

  if p_head is not null and (p_head < 20 or p_head > 60) then
    raise exception 'Lingkar kepala harus berada di antara 20 dan 60 cm'
      using errcode = '22023';
  end if;

  if p_arm is not null and (p_arm < 5 or p_arm > 30) then
    raise exception 'Lingkar lengan harus berada di antara 5 dan 30 cm'
      using errcode = '22023';
  end if;

  if v_source not in ('manual', 'device') then
    raise exception 'Sumber pengukuran tidak valid'
      using errcode = '22023';
  end if;

  if v_source = 'device' and v_device_id is null then
    raise exception 'Device ID wajib diisi untuk pengukuran perangkat'
      using errcode = '22023';
  end if;

  select * into v_date
  from public.posyandu_dates
  where posyandu_date = p_date;

  if not found then
    raise exception 'Tanggal posyandu tidak ditemukan' using errcode = 'P0002';
  end if;

  if v_date.status <> 'open' then
    raise exception 'Pendaftaran posyandu sudah ditutup'
      using errcode = '23514';
  end if;

  if p_date > v_today then
    raise exception 'Pengukuran belum dapat dilakukan sebelum tanggal posyandu'
      using errcode = '23514';
  end if;

  select * into v_child
  from public.children
  where id = p_child_id;

  if not found then
    raise exception 'Data anak tidak ditemukan' using errcode = 'P0002';
  end if;

  if v_child.validation_status <> 'verified' then
    raise exception 'Validasi identitas anak terlebih dahulu sebelum mengukur'
      using errcode = '23514';
  end if;

  select * into v_attendance
  from public.attendance_items
  where attendance_date = p_date
    and child_id = p_child_id
  for update;

  if not found then
    raise exception 'Anak belum terdaftar pada tanggal ini; tambahkan walk-in terlebih dahulu'
      using errcode = '23514';
  end if;

  if v_attendance.status = 'canceled' then
    raise exception 'Pendaftaran anak dibatalkan; daftarkan ulang sebelum mengukur'
      using errcode = '23514';
  end if;

  select * into v_measurement
  from public.measurements
  where children_id = p_child_id
    and measure_date = p_date
  for update;

  if found then
    update public.measurements
    set measured_at = p_date,
        measure_date = p_date,
        "weightKg" = p_weight,
        "heightCm" = p_height,
        "headCm" = p_head,
        "armCm" = p_arm,
        source = v_source,
        device_id = case when v_source = 'device' then v_device_id else null end,
        measured_by = coalesce(measured_by, auth.uid()),
        updated_by = auth.uid(),
        updated_at = now()
    where id = v_measurement.id
    returning * into v_measurement;
  else
    insert into public.measurements (
      children_id,
      measured_at,
      measure_date,
      "weightKg",
      "heightCm",
      "headCm",
      "armCm",
      source,
      device_id,
      measured_by
    )
    values (
      p_child_id,
      p_date,
      p_date,
      p_weight,
      p_height,
      p_head,
      p_arm,
      v_source,
      case when v_source = 'device' then v_device_id else null end,
      auth.uid()
    )
    returning * into v_measurement;
  end if;

  update public.attendance_items
  set status = 'measured',
      measurement_id = v_measurement.id
  where id = v_attendance.id;

  return v_measurement;
end;
$function$;

-- 5. Hak akses RPC.
--    Default privilege Supabase memberi EXECUTE eksplisit ke anon. Revoke dari
--    public saja tidak cukup; anon harus dicabut eksplisit.
revoke all on function public.verify_child(integer, text, text, public.gender, date, text) from public, anon;
revoke all on function public.reject_child(integer, text) from public, anon;
revoke all on function public.add_walk_in(date, integer) from public, anon;
revoke all on function public.save_measurement(date, integer, double precision, double precision, double precision, double precision, text, text) from public, anon;

grant execute on function public.verify_child(integer, text, text, public.gender, date, text) to authenticated, service_role;
grant execute on function public.reject_child(integer, text) to authenticated, service_role;
grant execute on function public.add_walk_in(date, integer) to authenticated, service_role;
grant execute on function public.save_measurement(date, integer, double precision, double precision, double precision, double precision, text, text) to authenticated, service_role;

-- 6. Hardening RPC DB-07: cabut EXECUTE anon yang tertinggal dari default
--    privilege Supabase. Fungsi DB-07 sendiri sudah menolak auth.uid() null,
--    tetapi grant ini tetap tidak diperlukan.
revoke execute on function public.open_posyandu_date(date) from anon;
revoke execute on function public.update_posyandu_date(bigint, date) from anon;
revoke execute on function public.close_posyandu_date(bigint) from anon;
revoke execute on function public.reopen_posyandu_date(bigint) from anon;
revoke execute on function public.register_attendance(date, integer[]) from anon;
revoke execute on function public.cancel_attendance(date, integer) from anon;

-- Verifikasi setelah migrasi:
--
-- select p.proname, pg_get_function_identity_arguments(p.oid) as args, p.prosecdef
-- from pg_proc p
-- where p.pronamespace = 'public'::regnamespace
--   and p.proname in ('verify_child', 'reject_child', 'add_walk_in', 'save_measurement')
-- order by p.proname;
