# Supabase — Workflow Migrasi

Folder ini menyimpan baseline skema, migrasi, dan prosedur operasional database SMART GROWTH.

## Status

- Project ref: `zkxrfgbospnavtodhsjv`
- Baseline audit: [`../docs/SCHEMA.md`](../docs/SCHEMA.md)
- Baseline DDL: [`schema.sql`](schema.sql) — dump otoritatif, termasuk grant
- Backup terverifikasi: `backups/smart-growth-20261130.dump`
- Backup pre-migrasi: `backups/production-pre-migration-20261206150514-*.dump`
- Backup pre-import: `backups/production-pre-import-live-20261206235920-*.dump`
- Backup pasca-import: `backups/production-post-import-20261207000417-*.dump`
- Migrasi tercatat di database: 9/9 pada 6 Desember 2026
- Import data lama production: **selesai** 7 Desember 2026 — 129 users,
  135 anak, 832 pengukuran
- Rotasi password database production: **tertunda**, harus lewat Dashboard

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

Semua item di atas lulus di staging lokal pada 1 Desember 2026. Pada 6 Desember 2026 kesembilan migrasi dan koreksi identitas diterapkan ke production setelah backup dan uji restore; smoke test lulus pada salinan restore production. Uji aplikasi dengan dua akun Parent berbeda dan satu akun Admin tetap perlu setelah import.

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

## 10. Status uji staging remote

Project staging terpisah `pghgmwprzlqmtfysoomf` (Tokyo) diuji 4 Desember 2026.

- Baseline `schema.sql` diterapkan ke project kosong. Karena dump `pg_dump`,
  baris `\restrict`/`\unrestrict` dibuang, `CREATE SCHEMA public` diubah
  menjadi `CREATE SCHEMA IF NOT EXISTS public`, dan
  `ALTER DEFAULT PRIVILEGES FOR ROLE supabase_admin` dilewati karena role
  `postgres` tidak berwenang.
- Sembilan migrasi diterapkan dengan
  `npx supabase db push --remote="$env:SUPABASE_DB_URL?sslmode=require" --skip-vault --yes`.
  `sslmode=require` wajib untuk session pooler.
- `posyandu_smoke.sql`: 37 PASS, 0 FAIL.
- `web_contract.sql`: 5 PASS, 0 FAIL.
- Roster dibersihkan dengan `import_database/scripts/clean_roster.py`: empat
  NIK orang tua 15 digit diperbaiki, satu NIK anak 10 digit dikosongkan, satu
  NIK orang tua duplikat dipisah, nama orang tua diseragamkan, dua tanggal
  lahir mustahil dikoreksi, satu nama placeholder diganti, dan satu baris anak
  duplikat dihapus. Roster final: 131 anak, 126 orang tua.
- `export_measurements.py` menambahkan 22 pasangan manual anak+nama orang tua
  yang tanggal lahir/ejaannya berbeda, tanpa mengubah tanggal lahir roster.
  Delapan pengukuran yang jatuh sebelum tanggal lahir dilewati.
- Import live pertama setelah reset: 126 parent, 131 anak, 826 pengukuran,
  0 gagal, 0 item review.
- Import live kedua: 0 dibuat, 126 parent dilewati, 131 anak dilewati,
  826 pengukuran sudah ada, 0 duplikat, 0 gagal.
- Integritas: 0 orphan, 0 duplikat, 0 nilai di luar rentang, 0 pengukuran
  sebelum tanggal lahir; 130/131 anak punya NIK 16 digit (1 NIK sumber hanya
  10 digit dan dikosongkan); 73/126 orang tua punya NIK 16 digit, sisanya
  kosong; semua anak `verified`; semua pengukuran `source='migration'`.
- RLS uji data asli setelah pemisahan orang tua: orang tua AQILA melihat 1 anak
  dan 10 pengukuran, orang tua RIMA melihat 1 anak dan 10 pengukuran, 0 baris
  anak/pengukuran milik keluarga lain.
- 36 baris Excel tidak cocok dengan roster dan tidak diimpor: 15 Lulus,
  3 TIDAK SPM, 3 pindah, 1 Matana, 4 Ganda, dan 10 baris lain (termasuk dua
  anak nyata yang belum ada di roster dan satu nama yang bentrok).
- `posyandu_dates` dan `attendance_items` kosong karena import tidak membuat
  riwayat kehadiran.

## 11. Production — 6 Desember 2026

- Backup pre-migrasi dan pre-import dibuat dengan `pg_dump` 17.11, disertai
  manifest SHA-256. Backup pre-migrasi diuji restore ke PostgreSQL lokal,
  lalu kesembilan migrasi, koreksi identitas, dan smoke test dijalankan pada
  salinan tersebut sebelum production disentuh.
- Backup pre-import juga diuji restore dan menghasilkan 106 users, 109 anak,
  6 pengukuran, serta 109 anak `verified`.
- Migrasi `202611300001`–`202611300009` diterapkan ke production dan tercatat
  9/9 di `supabase_migrations.schema_migrations`.
- Delapan koreksi identitas diterapkan: empat NIK orang tua menjadi 16 digit,
  tanggal lahir anak 398, nama anak 219 dan 303, serta NIK anak 264
  dikosongkan.
- Verifikasi read-only production: 106 users, 109 anak `verified`, 6
  pengukuran `source='migration'`, 0 duplikat tanggal, 0 orphan, timezone
  `Asia/Makassar`, 21 policy, 14 RPC, dan constraint unik pengukuran/daftar
  hadir aktif.
- Preflight merge production: 23 orang tua baru, 103 dilewati; 26 anak baru,
  104 dilewati, 1 review RIMA; 826 pengukuran baru. Hasil import live persis
  sama: 23 parent, 26 anak, 826 pengukuran, 0 gagal.
- Satu-satunya review adalah baris RIMA: NIK anak sudah dipakai anak 284.
  Import melewati baris itu; SQL pasca-import memindahkan anak 284 ke orang
  tua baru `rinaldi.irmawati@bontoulu.com`, sementara anak AQILA tetap di
  keluarga lama.
- Import kedua pada 7 Desember 2026 membuat 0 parent, 0 anak, dan 0
  pengukuran baru. Total tetap 129 users, 135 anak, 832 pengukuran.
- Verifikasi pasca-import 32/32 PASS: 0 duplikat, 0 orphan, semua anak
  `verified`, 109 catatan `migrasi`, 26 catatan `import`, timezone WITA,
  RLS/RPC aktif, dan pemisahan RIMA benar.
- Backup pasca-import 129/135/832 diuji restore ke PostgreSQL lokal dan
  menghasilkan hitungan yang sama.
- Password database production masih perlu direset melalui Supabase
  Dashboard. `ALTER ROLE postgres` lewat SQL ditolak Supabase
  (`permission denied to alter role`), jadi rotasi tidak bisa dilakukan dari
  script lokal.
