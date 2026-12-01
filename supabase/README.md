# Supabase — Workflow Migrasi

Folder ini menyimpan baseline skema, migrasi, dan prosedur operasional database SMART GROWTH.

## Status

- Project ref: `zkxrfgbospnavtodhsjv`
- Baseline audit: [`../docs/SCHEMA.md`](../docs/SCHEMA.md)
- Baseline DDL: [`schema.sql`](schema.sql) — dump otoritatif, termasuk grant
- Backup terverifikasi: `backups/smart-growth-20261130.dump`
- Migrasi tercatat di database: belum ada

## Struktur

```text
supabase/
  README.md              prosedur ini
  config.jsonc           konfigurasi Supabase CLI
  schema.sql             baseline skema public (referensi)
  migrations/            migrasi forward-only
  rollback/              SQL rollback manual per migrasi
  backups/               backup lokal, tidak di-commit
```

## Prasyarat

- Node.js 22+
- Supabase CLI melalui `npx supabase` (teruji versi 3.4.0)
- PostgreSQL client 17.x (`pg_dump`, `pg_restore`, `psql`)
- Akses database untuk dump dan backup
- Docker hanya diperlukan jika memakai `npx supabase db dump` atau stack lokal

Jangan pernah menyimpan password, connection string, atau service role key di repository.

## 1. Link project

Gunakan database password dari environment variable, bukan dari file yang di-commit:

```powershell
$env:SUPABASE_DB_PASSWORD = "<password-database>"
npx supabase link --project-ref zkxrfgbospnavtodhsjv
```

Jika password tidak tersedia, gunakan Supabase Access Token yang punya izin `database_write` sesuai kebutuhan CLI.

## 2. Baseline schema

Baseline otoritatif dibuat dari database, bukan ditulis tangan:

```powershell
$env:SUPABASE_DB_URL = "<connection-string-pooler>"
pg_dump "$env:SUPABASE_DB_URL" `
  --schema-only --schema=public --no-owner `
  -f supabase/schema.sql
```

`schema.sql` di repo adalah hasil dump otoritatif 30 November 2026 dan sudah memuat grant. Jangan menambahkan `--no-privileges`, karena grant `anon`/`authenticated`/`service_role` adalah bagian dari baseline keamanan.

Alternatif Supabase CLI (butuh Docker):

```powershell
npx supabase db dump --remote --schema public -f supabase/schema.sql
```

## 3. Backup sebelum DDL

Backup penuh (schema + data) dengan format custom:

```powershell
$env:SUPABASE_DB_URL = "<connection-string-database>"
pg_dump $env:SUPABASE_DB_URL -Fc -f supabase/backups/smart-growth-20261130.dump
```

Backup data saja:

```powershell
npx supabase db dump --remote --data-only -f supabase/backups/data-20261130.sql
```

Aturan:

- Folder `supabase/backups/` tidak boleh di-commit karena berisi data pribadi.
- Simpan backup di lokasi aman, minimal satu salinan di luar laptop.
- Uji restore sebelum menganggap backup valid.

Uji restore ke database lokal:

1. Buat role `anon`, `authenticated`, `service_role`, dan `supabase_admin`.
2. Buat schema `auth`, tabel `auth.users(id uuid primary key)`, dan stub `auth.uid()`/`auth.role()`.
3. Isi `auth.users` dengan UUID dari live (tanpa email/password).
4. Restore:

```powershell
createdb smart_growth_restore_test
pg_restore --schema=public --no-owner --exit-on-error `
  -d smart_growth_restore_test supabase/backups/smart-growth-20261130.dump
```

Prosedur lengkap dan hasil verifikasi ada di [`../docs/SCHEMA.md`](../docs/SCHEMA.md) bagian 11.3.

## 4. Membuat migrasi

Gunakan nama tanggal dan deskripsi singkat:

```powershell
npx supabase migration new harden_users
```

File akan dibuat di `supabase/migrations/`. Setiap migrasi wajib punya:

1. Header tujuan dan dependensi.
2. Perubahan forward.
3. Catatan rollback.
4. Query verifikasi.

Contoh header:

```sql
-- Migration : 202611300001_harden_users
-- Tujuan    : Menghapus policy users yang terlalu longgar
-- Depends   : baseline schema
-- Rollback  : supabase/rollback/202611300001_harden_users.down.sql
```

## 5. Staging sebelum production

Jangan jalankan migrasi langsung ke production.

Pilihan yang aman:

1. Supabase branch/preview database.
2. Project Supabase staging terpisah.
3. Database lokal yang direstore dari backup production.

Alur:

```powershell
# arahkan CLI ke staging/branch
npx supabase link --project-ref <staging-ref>

# cek migrasi yang akan dijalankan
npx supabase db push --dry-run

# jalankan
npx supabase db push
```

Setelah staging lulus, baru ulangi ke production dengan backup yang sudah diverifikasi.

## 6. Rollback

Supabase migration bersifat forward-only. Rollback dilakukan manual:

- Simpan SQL rollback di `supabase/rollback/`.
- Rollback harus mengembalikan struktur tanpa menghapus data yang masih dipakai.
- Untuk perubahan yang menghapus kolom, backup wajib tersedia.
- Catat rollback yang sudah dijalankan di laporan rilis.

## 7. Verifikasi RLS

Minimal sebelum rilis:

- [x] Parent A tidak bisa melihat anak Parent B.
- [x] Parent tidak bisa insert `measurements`.
- [x] Parent tidak bisa membuka/menutup `posyandu_dates`.
- [x] Parent tidak bisa mengubah `validation_status`.
- [x] Parent tidak bisa mengubah `role` sendiri.
- [x] Parent tidak bisa mengubah identitas anak `verified`.
- [x] Parent tidak bisa INSERT/UPDATE `attendance_items` langsung.
- [x] Hanya kader yang bisa membuka/menutup/mengubah/membuka kembali tanggal.
- [x] Parent hanya bisa mendaftarkan/membatalkan anak sendiri lewat RPC.
- [x] Parent tidak bisa mendaftar saat tanggal `closed` atau sudah lewat.
- [x] Submit ulang tidak membuat duplikat; entri `measured` tidak berubah.
- [x] Hanya kader yang bisa memvalidasi/menolak anak dan menambah walk-in.
- [x] Walk-in hanya untuk tanggal `open` dan `<= hari ini`; walk-in ganda ditolak.
- [x] Pengukuran wajib dari entri daftar hadir dan anak `verified`.
- [x] Pengukuran kedua pada tanggal sama masuk mode koreksi, bukan baris baru.
- [x] Kader bisa mengelola data sesuai matriks RLS.
- [x] Anon tidak bisa membaca tabel yang tidak seharusnya dan tidak bisa memanggil RPC.
- [x] `service_role` tetap bisa import (bypass RLS).

Semua item di atas lulus di staging lokal pada 1 Desember 2026. Production belum menerima migrasi. Uji dengan dua akun Parent berbeda dan satu akun Admin.

## 8. Urutan migrasi yang direncanakan

Mengikuti `docs/TASK-BREAKDOWN.md`:

1. `harden_users` — DB-06: hapus policy longgar, tutup eskalasi role.
2. `posyandu_dates` — DB-01.
3. `attendance_items` — DB-02.
4. `children_validation` — DB-03.
5. `measurements_metadata` — DB-04.
6. `indexes_timezone` — DB-05.
7. `rls` — DB-06: policy tabel baru.
8. `rpc_attendance` — DB-07.
9. `rpc_measurement` — DB-08.

Jangan membuat satu migrasi besar yang mencampur hardening, DDL, dan RPC.

## 9. Status uji staging lokal

Staging lokal dibuat dari backup production yang sudah diverifikasi:

- `202611300001_harden_users` diterapkan pada staging lokal.
- `202611300002_posyandu_dates` diterapkan; unique tanggal dan partial unique satu tanggal `open` lulus uji.
- `202611300003_attendance_items` diterapkan; unique anak/tanggal, check status/source, FK cascade, dan index lulus uji.
- `202611300004_children_validation` diterapkan; 109 anak existing menjadi `verified`, anak baru default `pending`, dan `armCm` tersedia.
- `202611300005_measurements_metadata` diterapkan; metadata pengukuran, unique `(children_id, measure_date)`, sinkronisasi `measured_at`/`measure_date`, dan backfill baseline lulus uji.
- `202611300006_indexes_timezone` diterapkan; timezone sesi `Asia/Makassar`, default `measure_date` eksplisit WITA, dan query daftar hadir terbukti memakai index.
- `202611300007_rls` diterapkan; Parent hanya melihat anak, tanggal, absensi, dan pengukuran miliknya; tulis `measurements`/`posyandu_dates`/`attendance_items` langsung ditolak; anak `verified` terkunci untuk Parent; anak `rejected` bisa dikirim ulang menjadi `pending`; Kader tetap penuh; anon ditolak; `service_role` bypass.
- Rollback `202611300007_rls` mengembalikan policy `users_children_access` baseline; migrasi idempoten saat dipasang ulang.
- `202611300008_rpc_attendance` diterapkan; enam RPC tanggal/daftar hadir, Parent hanya bisa mendaftarkan anak sendiri, tanggal terkunci setelah ada entri, upsert tanpa duplikat, entri `measured` tidak berubah, dan grant tulis langsung dicabut.
- Rollback `202611300008_rpc_attendance` menghapus RPC dan memulihkan grant `SELECT/INSERT/UPDATE/DELETE`; migrasi idempoten saat dipasang ulang.
- `202611300009_rpc_measurement` diterapkan; `verify_child`, `reject_child`, `add_walk_in`, dan `save_measurement` menjaga validasi, walk-in, rentang ukur, serta atomisitas daftar hadir + pengukuran. Koreksi memakai baris yang sama dan EXECUTE anon dicabut.
- Rollback `202611300009_rpc_measurement` menghapus empat RPC tanpa mengubah grant tabel; RPC DB-07 dan hardening anon tetap ada. Migrasi idempoten saat dipasang ulang.
- Grant tulis langsung `measurements` untuk `authenticated` masih dipertahankan agar web admin lama tetap berjalan; Android/Kader memakai RPC. Pencabutan menunggu DB-10.
- `supabase/seed.sql` diterapkan dua kali tanpa duplikat; berisi dua Parent, satu Kader, tiga anak, tanggal `open` hari ini, dan tanggal `closed` kemarin.
- `supabase/tests/posyandu_smoke.sql` lulus seluruh assertion di staging; lihat `supabase/tests/README.md` untuk cara menjalankan.
- `supabase/tests/web_contract.sql` lulus untuk insert gaya web lama, query dashboard/ekspor, dan baris `migration`. Verifikasi aplikasi web tetap pending; lihat `docs/WEB-CONTRACT.md`.
- Parent hanya melihat baris `users` miliknya sendiri.
- Parent tidak bisa mengubah `role` sendiri.
- Admin tetap bisa melihat semua baris dan mengubah `role`.
- User tanpa profil bisa insert profil sendiri sebagai `Parent`, tetapi tidak sebagai `Admin`.
- Rollback mengembalikan policy baseline; setelah rollback, eskalasi role kembali terbuka.
- Anon tidak melihat `users`, tetapi masih bisa menulis tabel resep karena RLS mati (BL-01).
