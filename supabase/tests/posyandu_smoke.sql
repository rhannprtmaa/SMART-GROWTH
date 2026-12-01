\set ON_ERROR_STOP on

-- Smoke test database Posyandu.
-- Jalankan di database lokal/staging yang sudah menerima migrasi DB-01..DB-08:
--
--   psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f supabase/tests/posyandu_smoke.sql
--
-- Seluruh uji berjalan dalam satu transaksi dan diakhiri ROLLBACK, sehingga
-- tidak meninggalkan data uji. Role anon/authenticated/service_role dan fungsi
-- auth.uid()/auth.role() harus tersedia (Supabase lokal atau staging tiruan).

begin;

-- ============================================================
-- Setup data uji (sebagai postgres).
-- ============================================================
delete from public.measurements where children_id between 880001 and 880099;
delete from public.attendance_items where child_id between 880001 and 880099;
delete from public.children where id between 880001 and 880099;

insert into auth.users (id)
values
  ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa'),
  ('bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb'),
  ('cccccccc-cccc-4ccc-8ccc-cccccccccccc')
on conflict (id) do nothing;

insert into public.users (id_users, name, role)
values
  ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 'Parent A Test', 'Parent'),
  ('bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb', 'Parent B Test', 'Parent'),
  ('cccccccc-cccc-4ccc-8ccc-cccccccccccc', 'Kader Test', 'Admin')
on conflict (id_users) do update
set name = excluded.name,
    role = excluded.role;

insert into public.children (id, users_id, name, gender, birth, validation_status)
values
  (880001, 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 'Anak A Verified', 'P', current_date - 730, 'verified'),
  (880002, 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 'Anak A Pending', 'L', current_date - 365, 'pending'),
  (880003, 'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb', 'Anak B Verified', 'P', current_date - 1095, 'verified'),
  (880004, 'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb', 'Anak B Pending', 'L', current_date - 200, 'pending');

update public.posyandu_dates
set status = 'closed',
    closed_at = coalesce(closed_at, now())
where status = 'open';

insert into public.posyandu_dates (posyandu_date, status, opened_by)
values (current_date, 'open', 'cccccccc-cccc-4ccc-8ccc-cccccccccccc')
on conflict (posyandu_date) do update
set status = 'open',
    opened_by = excluded.opened_by,
    opened_at = now(),
    closed_by = null,
    closed_at = null;

insert into public.posyandu_dates (posyandu_date, status, closed_by, closed_at)
values
  (current_date - 1, 'closed', 'cccccccc-cccc-4ccc-8ccc-cccccccccccc', now()),
  (current_date + 1, 'closed', 'cccccccc-cccc-4ccc-8ccc-cccccccccccc', now())
on conflict (posyandu_date) do update
set status = 'closed',
    closed_by = excluded.closed_by,
    closed_at = coalesce(public.posyandu_dates.closed_at, excluded.closed_at);

set local role authenticated;
set local request.jwt.claims = '{"sub":"cccccccc-cccc-4ccc-8ccc-cccccccccccc","role":"authenticated"}';

-- ============================================================
-- 1. Hanya satu tanggal open.
-- ============================================================
do $$
begin
  perform public.open_posyandu_date(current_date + 2);
  raise exception 'FAIL: tanggal open kedua diizinkan';
exception when unique_violation then
  raise notice 'PASS: tanggal open kedua ditolak';
end $$;

do $$
begin
  perform public.open_posyandu_date(current_date + 1);
  raise exception 'FAIL: tanggal yang sudah punya baris diizinkan';
exception when unique_violation then
  raise notice 'PASS: tanggal yang sudah punya baris ditolak';
end $$;

-- ============================================================
-- 2. Parent A mendaftarkan dua anak dan submit ulang.
-- ============================================================
set local request.jwt.claims = '{"sub":"aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa","role":"authenticated"}';

do $$
begin
  perform public.register_attendance(current_date, array[880001, 880002]);
  perform public.register_attendance(current_date, array[880001, 880002]);

  if (select count(*) from public.attendance_items
      where attendance_date = current_date
        and child_id in (880001, 880002)) <> 2 then
    raise exception 'FAIL: submit ulang membuat duplikat daftar hadir';
  end if;

  raise notice 'PASS: submit ulang tidak membuat duplikat daftar hadir';
end $$;

do $$
begin
  perform public.register_attendance(current_date, array[880003]);
  raise exception 'FAIL: Parent A mendaftarkan anak Parent B';
exception when insufficient_privilege then
  raise notice 'PASS: Parent A tidak bisa mendaftarkan anak Parent B';
end $$;

-- Unique constraint daftar hadir juga dijaga di level tabel.
reset role;
do $$
begin
  insert into public.attendance_items (attendance_date, child_id, status, source)
  values (current_date, 880001, 'registered', 'parent');
  raise exception 'FAIL: duplikat daftar hadir langsung diizinkan';
exception when unique_violation then
  raise notice 'PASS: unique constraint daftar hadir bekerja';
end $$;

set local role authenticated;
set local request.jwt.claims = '{"sub":"aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa","role":"authenticated"}';

-- ============================================================
-- 3. Isolasi data Parent.
-- ============================================================
do $$
declare
  v_count integer;
begin
  select count(*) into v_count
  from public.children
  where id between 880001 and 880099;

  if v_count <> 2 then
    raise exception 'FAIL: Parent A melihat % anak uji, harus 2', v_count;
  end if;

  select count(*) into v_count
  from public.children
  where id = 880003;

  if v_count <> 0 then
    raise exception 'FAIL: Parent A melihat anak Parent B';
  end if;

  raise notice 'PASS: Parent A hanya melihat anak sendiri';
end $$;

do $$
begin
  insert into public.measurements (children_id, measured_at, measure_date, "weightKg", "heightCm")
  values (880001, current_date, current_date, 10, 80);
  raise exception 'FAIL: Parent A insert measurement langsung';
exception when insufficient_privilege then
  raise notice 'PASS: Parent A tidak bisa insert measurement langsung';
end $$;

do $$
begin
  perform public.save_measurement(current_date, 880001, 10, 80);
  raise exception 'FAIL: Parent A memanggil save_measurement';
exception when insufficient_privilege then
  raise notice 'PASS: Parent A tidak bisa memanggil save_measurement';
end $$;

do $$
begin
  insert into public.attendance_items (attendance_date, child_id, status, source)
  values (current_date, 880001, 'registered', 'parent');
  raise exception 'FAIL: Parent A insert attendance langsung';
exception when insufficient_privilege then
  raise notice 'PASS: Parent A tidak bisa insert attendance langsung';
end $$;

do $$
declare
  v_count integer;
begin
  update public.children
  set name = 'Diubah Parent'
  where id = 880001;
  get diagnostics v_count = row_count;

  if v_count <> 0 then
    raise exception 'FAIL: Parent A mengubah anak verified';
  end if;

  raise notice 'PASS: anak verified terkunci untuk Parent';
end $$;

do $$
begin
  update public.children
  set validation_status = 'verified'
  where id = 880002;
  raise exception 'FAIL: Parent A mengubah validation_status';
exception when insufficient_privilege then
  raise notice 'PASS: Parent A tidak bisa mengubah validation_status';
end $$;

do $$
begin
  insert into public.children (id, users_id, name, validation_status)
  values (880005, 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 'Anak Verified Palsu', 'verified');
  raise exception 'FAIL: Parent A insert anak verified';
exception when insufficient_privilege then
  raise notice 'PASS: Parent A hanya bisa insert anak pending';
end $$;

-- ============================================================
-- 4. Pengukuran wajib dari daftar hadir dan anak verified.
-- ============================================================
set local request.jwt.claims = '{"sub":"cccccccc-cccc-4ccc-8ccc-cccccccccccc","role":"authenticated"}';

do $$
begin
  perform public.save_measurement(current_date, 880003, 10, 80);
  raise exception 'FAIL: pengukuran tanpa daftar hadir diizinkan';
exception when check_violation then
  raise notice 'PASS: pengukuran tanpa daftar hadir ditolak';
end $$;

set local request.jwt.claims = '{"sub":"bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb","role":"authenticated"}';
do $$
begin
  perform public.register_attendance(current_date, array[880003]);
  if (select count(*) from public.attendance_items
      where attendance_date = current_date and child_id = 880003) <> 1 then
    raise exception 'FAIL: Parent B gagal mendaftarkan anak';
  end if;
  raise notice 'PASS: Parent B mendaftarkan anak sendiri';
end $$;

do $$
declare
  v_count integer;
begin
  select count(*) into v_count
  from public.attendance_items
  where attendance_date = current_date
    and child_id between 880001 and 880099;

  if v_count <> 1 then
    raise exception 'FAIL: Parent B melihat % entri, harus 1', v_count;
  end if;

  raise notice 'PASS: Parent B hanya melihat daftar hadir anak sendiri';
end $$;

set local request.jwt.claims = '{"sub":"aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa","role":"authenticated"}';
do $$
declare
  v_count integer;
begin
  select count(*) into v_count
  from public.attendance_items
  where attendance_date = current_date
    and child_id between 880001 and 880099;

  if v_count <> 2 then
    raise exception 'FAIL: Parent A melihat % entri, harus 2', v_count;
  end if;

  raise notice 'PASS: Parent A hanya melihat daftar hadir anak sendiri';
end $$;

set local request.jwt.claims = '{"sub":"cccccccc-cccc-4ccc-8ccc-cccccccccccc","role":"authenticated"}';

do $$
begin
  perform public.save_measurement(current_date, 880002, 10, 80);
  raise exception 'FAIL: pengukuran anak pending diizinkan';
exception when check_violation then
  raise notice 'PASS: pengukuran anak pending ditolak';
end $$;

-- ============================================================
-- 5. Simpan dan koreksi pengukuran.
-- ============================================================
do $$
declare
  v1 public.measurements;
  v2 public.measurements;
  v_count integer;
  v_att public.attendance_items;
begin
  v1 := public.save_measurement(current_date, 880001, 11.2, 84.5, 44, 13);
  v2 := public.save_measurement(current_date, 880001, 11.4, 85.0, null, null);

  if v2.id <> v1.id then
    raise exception 'FAIL: koreksi membuat baris pengukuran baru';
  end if;

  select count(*) into v_count
  from public.measurements
  where children_id = 880001
    and measure_date = current_date;

  if v_count <> 1 then
    raise exception 'FAIL: jumlah pengukuran = %', v_count;
  end if;

  select * into v_att
  from public.attendance_items
  where attendance_date = current_date
    and child_id = 880001;

  if v_att.status <> 'measured' or v_att.measurement_id <> v1.id then
    raise exception 'FAIL: daftar hadir tidak tertaut ke pengukuran';
  end if;

  raise notice 'PASS: pengukuran pertama dan koreksi memakai baris yang sama';
end $$;

reset role;
do $$
begin
  insert into public.measurements (children_id, measured_at, measure_date, "weightKg", "heightCm")
  values (880001, current_date, current_date, 12, 86);
  raise exception 'FAIL: duplikat pengukuran langsung diizinkan';
exception when unique_violation then
  raise notice 'PASS: unique constraint pengukuran bekerja';
end $$;

set local role authenticated;
set local request.jwt.claims = '{"sub":"cccccccc-cccc-4ccc-8ccc-cccccccccccc","role":"authenticated"}';

-- ============================================================
-- 6. Validasi anak lalu ukur.
-- ============================================================
do $$
declare
  v public.children;
begin
  select * into v from public.verify_child(880002, 'Anak A Sudah Valid', null, null, null, 'validasi test');
  if v.validation_status <> 'verified' then
    raise exception 'FAIL: verify_child tidak mengubah status';
  end if;

  perform public.save_measurement(current_date, 880002, 9.8, 78.5, 43, 12.5);

  if (select count(*) from public.measurements
      where children_id = 880002 and measure_date = current_date) <> 1 then
    raise exception 'FAIL: pengukuran setelah validasi gagal';
  end if;

  raise notice 'PASS: anak pending bisa diukur setelah validasi';
end $$;

-- ============================================================
-- 7. Walk-in, validasi, dan pembatalan.
-- ============================================================
do $$
declare
  v public.attendance_items;
begin
  select * into v from public.add_walk_in(current_date, 880004);
  if v.status <> 'registered' or v.source <> 'kader' then
    raise exception 'FAIL: walk-in tidak sesuai';
  end if;

  raise notice 'PASS: walk-in membuat entri kader';
end $$;

do $$
begin
  perform public.add_walk_in(current_date, 880004);
  raise exception 'FAIL: walk-in ganda diizinkan';
exception when unique_violation then
  raise notice 'PASS: walk-in ganda ditolak';
end $$;

set local request.jwt.claims = '{"sub":"aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa","role":"authenticated"}';
do $$
begin
  perform public.cancel_attendance(current_date, 880004);
  raise exception 'FAIL: Parent A membatalkan anak Parent B';
exception when insufficient_privilege then
  raise notice 'PASS: Parent tidak bisa membatalkan anak orang lain';
end $$;

set local request.jwt.claims = '{"sub":"bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb","role":"authenticated"}';
do $$
declare
  v public.attendance_items;
begin
  select * into v from public.cancel_attendance(current_date, 880004);
  if v.status <> 'canceled' then
    raise exception 'FAIL: Parent B gagal membatalkan anak sendiri';
  end if;
  raise notice 'PASS: Parent B membatalkan anak sendiri';
end $$;

set local request.jwt.claims = '{"sub":"cccccccc-cccc-4ccc-8ccc-cccccccccccc","role":"authenticated"}';
do $$
begin
  perform public.save_measurement(current_date, 880004, 9.5, 76, 42, 12);
  raise exception 'FAIL: pengukuran entri canceled diizinkan';
exception when check_violation then
  raise notice 'PASS: pengukuran entri canceled ditolak';
end $$;

do $$
declare
  v public.children;
begin
  select * into v from public.verify_child(880004);
  if v.validation_status <> 'verified' then
    raise exception 'FAIL: verify_child walk-in gagal';
  end if;

  perform public.add_walk_in(current_date, 880004);

  if (select status from public.attendance_items
      where attendance_date = current_date and child_id = 880004) <> 'registered' then
    raise exception 'FAIL: walk-in tidak mengaktifkan entri canceled';
  end if;

  perform public.save_measurement(current_date, 880004, 9.5, 76, 42, 12);

  raise notice 'PASS: walk-in mengaktifkan entri canceled lalu bisa diukur';
end $$;

set local request.jwt.claims = '{"sub":"aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa","role":"authenticated"}';
do $$
begin
  perform public.cancel_attendance(current_date, 880002);
  raise exception 'FAIL: Parent membatalkan anak yang sudah diukur';
exception when check_violation then
  raise notice 'PASS: anak yang sudah diukur tidak bisa dibatalkan';
end $$;

-- ============================================================
-- 8. Tanggal closed menolak pendaftaran, walk-in, dan pengukuran.
-- ============================================================
reset role;
insert into public.attendance_items (attendance_date, child_id, status, source)
values (current_date - 1, 880001, 'registered', 'parent');

set local role authenticated;
set local request.jwt.claims = '{"sub":"aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa","role":"authenticated"}';
do $$
begin
  perform public.register_attendance(current_date - 1, array[880001]);
  raise exception 'FAIL: pendaftaran tanggal closed diizinkan';
exception when check_violation then
  raise notice 'PASS: pendaftaran tanggal closed ditolak';
end $$;

set local request.jwt.claims = '{"sub":"cccccccc-cccc-4ccc-8ccc-cccccccccccc","role":"authenticated"}';
do $$
begin
  perform public.add_walk_in(current_date - 1, 880001);
  raise exception 'FAIL: walk-in tanggal closed diizinkan';
exception when check_violation then
  raise notice 'PASS: walk-in tanggal closed ditolak';
end $$;

do $$
begin
  perform public.save_measurement(current_date - 1, 880001, 10, 80);
  raise exception 'FAIL: pengukuran tanggal closed diizinkan';
exception when check_violation then
  raise notice 'PASS: pengukuran tanggal closed ditolak';
end $$;

do $$
begin
  perform public.close_posyandu_date(
    (select id from public.posyandu_dates where posyandu_date = current_date)
  );
  raise notice 'PASS: kader menutup tanggal hari ini';
end $$;

set local request.jwt.claims = '{"sub":"bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb","role":"authenticated"}';
do $$
begin
  perform public.register_attendance(current_date, array[880004]);
  raise exception 'FAIL: pendaftaran setelah ditutup diizinkan';
exception when check_violation then
  raise notice 'PASS: pendaftaran setelah ditutup ditolak';
end $$;

do $$
begin
  perform public.cancel_attendance(current_date, 880003);
  raise exception 'FAIL: Parent membatalkan setelah ditutup';
exception when check_violation then
  raise notice 'PASS: Parent tidak bisa membatalkan setelah ditutup';
end $$;

set local request.jwt.claims = '{"sub":"cccccccc-cccc-4ccc-8ccc-cccccccccccc","role":"authenticated"}';
do $$
begin
  perform public.save_measurement(current_date, 880003, 10, 80);
  raise exception 'FAIL: pengukuran setelah ditutup diizinkan';
exception when check_violation then
  raise notice 'PASS: pengukuran setelah ditutup ditolak';
end $$;

do $$
declare
  v public.attendance_items;
begin
  select * into v from public.cancel_attendance(current_date, 880003);
  if v.status <> 'canceled' then
    raise exception 'FAIL: kader gagal merapikan entri tanggal closed';
  end if;
  raise notice 'PASS: kader tetap bisa merapikan entri tanggal closed';
end $$;

-- ============================================================
-- 9. Anon dan service role.
-- ============================================================
set local role anon;
set local request.jwt.claims = '{"role":"anon"}';
do $$
declare
  v_count integer;
begin
  select count(*) into v_count
  from public.children
  where id between 880001 and 880099;

  if v_count <> 0 then
    raise exception 'FAIL: anon melihat % anak uji', v_count;
  end if;

  raise notice 'PASS: anon tidak melihat data anak';
end $$;

reset role;
set local role service_role;
set local request.jwt.claims = '{"role":"service_role"}';
do $$
declare
  v_count integer;
begin
  select count(*) into v_count
  from public.children
  where id between 880001 and 880099;

  if v_count <> 4 then
    raise exception 'FAIL: service role melihat % anak uji, harus 4', v_count;
  end if;

  raise notice 'PASS: service role bypass RLS';
end $$;

rollback;
