-- Seed : data lokal untuk pengembangan dan QA manual
-- Tujuan: dua Parent, satu Kader, tiga anak, satu tanggal open, satu closed
--
-- PENTING:
-- File ini hanya untuk database lokal/staging pengembangan. Jangan jalankan di
-- production. `supabase db reset` menjalankan seed ini secara lokal; `db push`
-- tidak menjalankannya ke project hosted.
--
-- Seed memakai UUID/ID tetap dan upsert, sehingga aman dijalankan ulang tanpa
-- membuat duplikat. Tanggal memakai current_date WITA; tanggal seed yang masih
-- open akan ditutup bila seed dijalankan pada hari lain.

begin;

-- 1. Akun auth minimum. Login password tidak dibuat di sini; untuk QA manual
--    yang butuh login, buat password lewat Supabase Auth/dashboard atau CLI.
insert into auth.users (id)
values
  ('11111111-1111-4111-8111-111111111111'),
  ('22222222-2222-4222-8222-222222222222'),
  ('33333333-3333-4333-8333-333333333333')
on conflict (id) do nothing;

-- 2. Profil aplikasi.
insert into public.users (id_users, name, email, role)
values
  ('11111111-1111-4111-8111-111111111111', 'Parent A Seed', 'parent.a@seed.local', 'Parent'),
  ('22222222-2222-4222-8222-222222222222', 'Parent B Seed', 'parent.b@seed.local', 'Parent'),
  ('33333333-3333-4333-8333-333333333333', 'Kader Seed', 'kader@seed.local', 'Admin')
on conflict (id_users) do update
set name = excluded.name,
    email = excluded.email,
    role = excluded.role;

-- 3. Anak seed. Satu anak pending agar alur validasi bisa dicoba.
insert into public.children (
  id,
  users_id,
  name,
  nik,
  gender,
  birth,
  validation_status,
  verified_by,
  verified_at,
  verification_note
)
values
  (
    900001,
    '11111111-1111-4111-8111-111111111111',
    'Aisyah Seed',
    '9000010000000001',
    'P',
    current_date - 730,
    'verified',
    '33333333-3333-4333-8333-333333333333',
    now(),
    'seed'
  ),
  (
    900002,
    '11111111-1111-4111-8111-111111111111',
    'Bilal Seed',
    '9000020000000001',
    'L',
    current_date - 365,
    'pending',
    null,
    null,
    null
  ),
  (
    900003,
    '22222222-2222-4222-8222-222222222222',
    'Fatimah Seed',
    '9000030000000001',
    'P',
    current_date - 1095,
    'verified',
    '33333333-3333-4333-8333-333333333333',
    now(),
    'seed'
  )
on conflict (id) do update
set users_id = excluded.users_id,
    name = excluded.name,
    nik = excluded.nik,
    gender = excluded.gender,
    birth = excluded.birth,
    validation_status = excluded.validation_status,
    verified_by = excluded.verified_by,
    verified_at = excluded.verified_at,
    verification_note = excluded.verification_note;

-- 4. Tanggal posyandu: hari ini open, kemarin closed.
--    Tutup tanggal seed lama yang masih open agar partial unique index terpenuhi.
update public.posyandu_dates
set status = 'closed',
    closed_by = coalesce(closed_by, '33333333-3333-4333-8333-333333333333'),
    closed_at = coalesce(closed_at, now())
where status = 'open'
  and posyandu_date <> current_date;

insert into public.posyandu_dates (posyandu_date, status, opened_by, opened_at)
values (current_date, 'open', '33333333-3333-4333-8333-333333333333', now())
on conflict (posyandu_date) do update
set status = 'open',
    opened_by = excluded.opened_by,
    opened_at = coalesce(public.posyandu_dates.opened_at, excluded.opened_at),
    closed_by = null,
    closed_at = null;

insert into public.posyandu_dates (
  posyandu_date,
  status,
  opened_by,
  opened_at,
  closed_by,
  closed_at
)
values (
  current_date - 1,
  'closed',
  '33333333-3333-4333-8333-333333333333',
  now() - interval '1 day',
  '33333333-3333-4333-8333-333333333333',
  now()
)
on conflict (posyandu_date) do update
set status = 'closed',
    closed_by = excluded.closed_by,
    closed_at = coalesce(public.posyandu_dates.closed_at, excluded.closed_at);

-- 5. Satu entri daftar hadir agar layar Kader tidak kosong.
--    Jangan reset entri yang sudah diukur.
insert into public.attendance_items (attendance_date, child_id, status, source)
values (current_date, 900001, 'registered', 'parent')
on conflict on constraint attendance_items_date_child_unique do update
set status = 'registered',
    source = 'parent'
where public.attendance_items.status = 'canceled'
  and public.attendance_items.measurement_id is null;

commit;
