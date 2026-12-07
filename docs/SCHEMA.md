# Skema Supabase — Baseline Audit

Dokumen ini mencatat kondisi **skema live** Supabase saat audit FND-01. Dokumen ini bukan migration dan tidak boleh dijalankan sebagai SQL.

## Metadata audit

| Item | Nilai |
|---|---|
| Project ref | `zkxrfgbospnavtodhsjv` |
| Tanggal audit | 30 November 2026 |
| Sumber | Supabase MCP read-only (`read_only=true`) + `pg_dump` 17.12 |
| PostgreSQL | 17.11 |
| Baseline DDL | `supabase/schema.sql` (dump otoritatif, termasuk grant) |
| Backup terverifikasi | `supabase/backups/smart-growth-20261130.dump` |
| Database | `postgres` |
| Timezone database | **UTC** (belum WITA) |
| Schema yang diaudit | `public` |
| Jumlah tabel | 11 |
| Migrasi tercatat saat audit | Tidak ada (9 migrasi per 6 Desember 2026) |

> **Status 7 Desember 2026:** bagian 1–9 adalah snapshot live saat audit 30 November 2026. Sembilan migrasi sudah diterapkan ke production pada 6 Desember 2026 dan import data lama selesai 7 Desember 2026. Ringkasan staging ada di [bagian 12](#12-status-migrasi-staging-1-desember-2026); ringkasan production ada di [bagian 12.9](#129-production-6-desember-2026).

## 1. Ringkasan tabel

| Tabel | Baris | RLS | Fungsi |
|---|---:|---|---|
| `users` | 106 | Aktif | Profil pengguna dan role |
| `children` | 109 | Aktif | Data anak |
| `measurements` | 6 | Aktif | Riwayat pengukuran |
| `child_moved` | 0 | Aktif | Riwayat anak pindah |
| `child_deceased` | 1 | Aktif | Riwayat anak meninggal |
| `recipes` | 15 | **Mati** | Data resep MPASI |
| `recipe_ingredients` | 144 | **Mati** | Bahan resep |
| `recipe_steps` | 67 | **Mati** | Langkah resep |
| `recipe_nutritions` | 15 | **Mati** | Nutrisi resep |
| `fruits` | 14 | **Mati** | Buah pada resep |
| `recipe_spice` | 49 | **Mati** | Bumbu pada resep |

## 2. Enum types

| Type | Nilai |
|---|---|
| `gender` | `L`, `P` |
| `status` | `Aktif`, `Tidak Aktif` |
| `status_child` | `Aktif`, `Pindah`, `Meninggal`, `Tidak Aktif` |
| `user_role` | `Admin`, `Parent` |
| `usia` | `6 - 8 Bulan`, `9 - 11 Bulan`, `12 - 23 Bulan`, `2 - 5 Tahun` |

Tidak ada role `Super Admin` di database.

## 3. Detail tabel inti

### `users`

| Kolom | Tipe | Null | Default |
|---|---|---|---|
| `id_users` | `uuid` | Tidak | `auth.uid()` |
| `name` | `text` | Ya | — |
| `nik` | `text` | Ya | — |
| `phone` | `text` | Ya | — |
| `address` | `text` | Ya | — |
| `created_at` | `timestamptz` | Tidak | `now()` |
| `role` | `user_role` | Ya | `'Parent'::user_role` |
| `email` | `text` | Ya | — |
| `is_example_email` | `boolean` | Ya | `false` |
| `father_name` | `text` | Ya | — |
| `kk` | `text` | Ya | — |
| `is_whitout_nik` | `boolean` | Ya | `false` |
| `status_user` | `status` | Ya | `'Aktif'::status` |

Constraint:

- `users_pkey` — `PRIMARY KEY (id_users)`
- `users_id_users_fkey` — `FOREIGN KEY (id_users) REFERENCES auth.users(id)`

### `children`

| Kolom | Tipe | Null | Default |
|---|---|---|---|
| `id` | `integer` identity | Tidak | auto |
| `users_id` | `uuid` | Tidak | — |
| `name` | `text` | Ya | — |
| `nik` | `text` | Ya | — |
| `gender` | `gender` | Ya | — |
| `birth` | `date` | Ya | — |
| `heightCm` | `double precision` | Ya | — |
| `weightKg` | `double precision` | Ya | — |
| `headCm` | `double precision` | Ya | — |
| `created_at` | `timestamptz` | Tidak | `now()` |
| `child_no` | `smallint` | Ya | — |
| `status` | `status_child` | Ya | `'Aktif'::status_child` |

Constraint:

- `children_pkey` — `PRIMARY KEY (id)`
- `children_users_id_fkey` — `FOREIGN KEY (users_id) REFERENCES users(id_users)`

Catatan:

- **Tidak ada** kolom `armCm`.
- **Tidak ada** kolom validasi (`validation_status`, `verified_by`, `verified_at`, `verification_note`).
- **Tidak ada** unique constraint pada `nik`.

### `measurements`

| Kolom | Tipe | Null | Default |
|---|---|---|---|
| `id` | `integer` identity | Tidak | auto |
| `children_id` | `integer` | Ya | — |
| `measured_at` | `date` | Ya | — |
| `heightCm` | `double precision` | Ya | — |
| `weightKg` | `double precision` | Ya | — |
| `headCm` | `double precision` | Ya | — |
| `armCm` | `double precision` | Ya | — |

Constraint:

- `measurements_pkey` — `PRIMARY KEY (id)`
- `measurements_children_id_fkey` — `FOREIGN KEY (children_id) REFERENCES children(id)`

Catatan:

- **Tidak ada** `created_at`.
- **Tidak ada** `measure_date`, `source`, `device_id`, `measured_by`, `updated_at`, atau `updated_by`.
- **Tidak ada** unique constraint `(children_id, measured_at)`.

### `child_moved`

| Kolom | Tipe | Null | Default |
|---|---|---|---|
| `id` | `integer` identity | Tidak | auto |
| `created_at` | `timestamptz` | Tidak | `now()` |
| `child_id` | `integer` | Ya | — |
| `move_date` | `date` | Ya | — |
| `move_to` | `text` | Ya | — |

Constraint:

- `child_moved_pkey` — `PRIMARY KEY (id)`
- `child_moved_child_id_fkey` — `FOREIGN KEY (child_id) REFERENCES children(id)`

### `child_deceased`

| Kolom | Tipe | Null | Default |
|---|---|---|---|
| `id` | `integer` identity | Tidak | auto |
| `created_at` | `timestamptz` | Tidak | `now()` |
| `child_id` | `integer` | Ya | — |
| `death_date` | `date` | Ya | — |
| `reason` | `text` | Ya | — |
| `place` | `text` | Ya | — |

Constraint:

- `child_deceased_pkey` — `PRIMARY KEY (id)`
- `child_deceased_child_id_fkey` — `FOREIGN KEY (child_id) REFERENCES children(id)`

## 4. Tabel resep

Tabel resep berisi data dan **RLS-nya mati**. Grant default Supabase memberi `anon` dan `authenticated` hak `SELECT`, `INSERT`, `UPDATE`, dan `DELETE` pada semua tabel ini. Artinya siapa pun yang memegang anon key dapat mengubah atau menghapus resep sampai RLS dan policy-nya diaktifkan (BL-01).

| Tabel | Kolom |
|---|---|
| `recipes` | `id`, `image_url`, `created_at`, `title`, `age` |
| `recipe_ingredients` | `id`, `recipe_id`, `ingredient`, `order_no`, `created_at` |
| `recipe_steps` | `id`, `recipe_id`, `step`, `order_no`, `created_at` |
| `recipe_nutritions` | `id`, `created_at`, `recipe_id`, `energi_kkal`, `carbohydrate_g`, `fat_g`, `protein_g`, `iron_mg`, `zinc_mg` |
| `fruits` | `id`, `fruit`, `recipe_id`, `order_no` |
| `recipe_spice` | `id`, `recipe_id`, `spice`, `order_no` |

Constraint utama:

- Semua tabel punya primary key `id`.
- Semua `recipe_id` mereferensikan `recipes(id)`.
- Nama PK legacy: `fruit_pkey` untuk `fruits`, `recipe_potion_pkey` untuk `recipe_spice`.

## 5. Index

Tabel berikut mencakup index yang ditambahkan migrasi DB-01 sampai DB-05 (sudah diterapkan ke production pada 6 Desember 2026):

| Tabel | Index |
|---|---|
| `users` | `users_pkey` |
| `children` | `children_pkey`, `children_users_id_idx`, `children_validation_pending_idx` (partial `pending`) |
| `measurements` | `measurements_pkey`, `measurements_children_measure_date_unique`, `measurements_measure_date_idx` |
| `child_moved` | `child_moved_pkey` |
| `child_deceased` | `child_deceased_pkey` |
| `posyandu_dates` | `posyandu_dates_pkey`, `posyandu_dates_date_unique`, `posyandu_dates_single_open` (partial `open`), `posyandu_dates_status_date_idx` |
| `attendance_items` | `attendance_items_pkey`, `attendance_items_date_child_unique`, `attendance_items_date_status_idx`, `attendance_items_child_date_idx`, `attendance_items_measurement_id_idx` |
| `fruits` | `fruit_pkey` |
| `recipes` | `recipes_pkey` |
| `recipe_ingredients` | `recipe_ingredients_pkey` |
| `recipe_steps` | `recipe_steps_pkey` |
| `recipe_nutritions` | `recipe_nutritions_pkey` |
| `recipe_spice` | `recipe_potion_pkey` |

Index `attendance_items_child_date_idx` menggantikan `attendance_items_child_id_idx` agar riwayat absensi per anak juga terurut tanggal. Hasil `EXPLAIN` di staging menunjukkan query daftar hadir memakai index, bukan sequential scan.

## 6. RLS policies

| Tabel | Policy | CMD | Role | Aturan |
|---|---|---|---|---|
| `users` | `rls_users` | ALL | authenticated | `true` / `true` |
| `users` | `select_users` | SELECT | authenticated | `is_admin() OR auth.uid() = id_users` |
| `users` | `insert_users` | INSERT | authenticated | `is_admin()` |
| `users` | `update_users` | UPDATE | authenticated | `is_admin() OR auth.uid() = id_users` |
| `users` | `delete_users` | DELETE | authenticated | `is_admin()` |
| `children` | `admin_full_access` | ALL | authenticated | role `Admin` |
| `children` | `user_access` | SELECT | authenticated | `users_id = auth.uid()` |
| `children` | `users_children_access` | UPDATE | authenticated | `users_id = auth.uid()` |
| `measurements` | `admin_full_access` | ALL | authenticated | role `Admin` |
| `measurements` | `users_access` | SELECT | authenticated | anak milik `auth.uid()` |
| `child_moved` | `Admin Only` | ALL | public | `is_admin()` |
| `child_deceased` | `Admin Only` | ALL | authenticated | `is_admin()` |
| 6 tabel resep | — | — | — | **RLS mati** |

Tabel di atas adalah kondisi live saat audit. Setelah migrasi staging, `rls_users` dihapus dan policy `posyandu_dates`/`attendance_items` ditambahkan; lihat [bagian 12](#12-status-migrasi-staging-1-desember-2026).

### Grant tabel

Grant default Supabase pada seluruh 11 tabel `public`:

| Grantee | Hak |
|---|---|
| `anon` | `SELECT`, `INSERT`, `UPDATE`, `DELETE`, `TRUNCATE`, `REFERENCES`, `TRIGGER` |
| `authenticated` | idem |
| `service_role` | idem (bypass RLS) |

Tidak ada grant per kolom. Untuk `anon` dan `authenticated`, RLS adalah satu-satunya pembatas.

### Temuan keamanan

1. **`rls_users` ALL `true`** membuat setiap user login bisa membaca dan mengubah semua baris `users`.
2. **`update_users` + grant UPDATE tabel** memungkinkan parent mengubah kolom `role` pada profilnya sendiri menjadi `Admin` (ditutup oleh migrasi `harden_users`).
3. **RLS 6 tabel resep mati** sehingga terbuka bagi anon/authenticated.
4. `is_admin()` adalah `SECURITY DEFINER` tanpa `SET search_path`, sehingga perlu di-hardening.
5. Parent belum punya policy INSERT untuk `children`; penulisan harus lewat RPC.
6. Parent belum punya policy INSERT untuk `attendance_items` karena tabelnya belum ada.
7. **Grant default `ALL`** diberikan ke `anon`, `authenticated`, dan `service_role` pada semua tabel `public`. Tanpa RLS, grant ini langsung menjadi akses penuh; ini memperparah temuan resep dan harus ditutup bersama BL-01.

## 7. Function dan trigger

Satu function di schema `public`:

```sql
CREATE OR REPLACE FUNCTION public.is_admin()
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
AS $function$
BEGIN
  RETURN EXISTS (
    SELECT 1
    FROM public.users
    WHERE id_users = auth.uid()
      AND role = 'Admin'
  );
END;
$function$;
```

Tidak ada trigger non-internal di schema `public`.

Setelah migrasi staging, schema memiliki tambahan:

| Function | Jenis | Fungsi |
|---|---|---|
| `is_admin()` | `SECURITY DEFINER` | Cek role `Admin` |
| `is_kader()` | `SECURITY DEFINER` | Alias semantik untuk cek role `Admin` |
| `is_parent()` | `SECURITY DEFINER` | Cek role `Parent` |
| `current_user_role()` | `SECURITY DEFINER` | Role user aktif untuk policy `users` |
| `set_updated_at()` | trigger | Mengisi `updated_at` |
| `sync_measurement_dates()` | trigger | Menjaga `measured_at` dan `measure_date` |
| `guard_child_validation()` | trigger (invoker) | Memblokir Parent mengubah kolom validasi |

Trigger non-internal: `posyandu_dates_set_updated_at`, `attendance_items_set_updated_at`, `measurements_set_updated_at`, `measurements_sync_dates`, dan `children_guard_validation`.

## 8. Snapshot data

| Item | Nilai |
|---|---:|
| Total users | 106 |
| Admin | 2 |
| Parent | 104 |
| Total children | 109 |
| Children tidak aktif | 1 |
| Total measurements | 6 |
| Rentang measurements | 2026-01-02 s/d 2026-03-02 |
| Jumlah tanggal pengukuran | 3 |
| child_moved | 0 |
| child_deceased | 1 |
| auth.users | 129 |
| auth.users tanpa profile | 23 |

Kualitas data:

| Pemeriksaan | Hasil |
|---|---|
| Duplikat `(children_id, measured_at)` | 0 |
| Duplikat NIK anak | 0 |
| NIK anak kosong | 0 |
| Nama anak kosong | 0 |
| Tanggal lahir kosong | 0 |
| Gender kosong | 0 |
| Children tanpa user | 0 |
| Measurements tanpa anak | 0 |
| `children.heightCm` terisi | 109 / 109 |
| `children.weightKg` terisi | 109 / 109 |
| `children.headCm` terisi | 73 / 109 |
| `measurements` lengkap (TB/BB/LK/LILA) | 6 / 6 |

## 9. Perbedaan dengan PRD dan kode Android

| Item | PRD / Android | Skema live | Tindakan |
|---|---|---|---|
| `children.armCm` | Ada di PRD | Tidak ada | Ditambahkan di migrasi `202611300004_children_validation` |
| `measurements.created_at` | Ada di PRD | Tidak ada | Ditambahkan di migrasi `202611300005_measurements_metadata` |
| Status validasi | `validation_status` | Belum ada | Ditambahkan di migrasi `202611300004_children_validation` |
| `posyandu_dates` | Dibutuhkan | Belum ada | Dibuat di migrasi `202611300002_posyandu_dates` |
| `attendance_items` | Dibutuhkan | Belum ada | Dibuat di migrasi `202611300003_attendance_items` |
| Unique pengukuran | `(children_id, measure_date)` | Belum ada | Ditambahkan di migrasi `202611300005_measurements_metadata` |
| Unique absensi | `(attendance_date, child_id)` | Belum ada | Ada di `202611300003_attendance_items` |
| Timezone | WITA | UTC | Ditetapkan `Asia/Makassar` di migrasi `202611300006_indexes_timezone`; default `measure_date` eksplisit WITA |
| Parent insert anak | Lewat RPC | Belum ada policy | Policy `children_parent_insert` menerima anak sendiri sebagai `pending`; koreksi identitas lewat `children_parent_update` |
| Parent insert absensi | Lewat RPC | Tabel belum ada | Tabel dan RLS ada; tulis langsung ditolak; daftar/batal lewat RPC `register_attendance`/`cancel_attendance` |
| Role | `Parent`, `Admin` | Sesuai | Tidak berubah |

## 10. Keputusan audit

| Topik | Keputusan |
|---|---|
| RLS 6 tabel resep | Ditunda, dicatat sebagai `BL-01` |
| `rls_users` | Dihapus pada migrasi `harden_users` |
| Eskalasi role lewat UPDATE | Ditutup dengan policy `update_users` + helper `current_user_role()` |
| Status verifikasi | Memakai `validation_status` sesuai PRD |
| Backfill measurements lama | Histori + backfill baseline |
| Nama kolom pengukuran | Reuse `measured_at` sebagai tanggal, tambah `measure_date`; trigger `sync_measurement_dates` menjaga keduanya |
| Metadata pengukuran | `source`, `device_id`, `measured_by`, `updated_at`, `updated_by`, `created_at`; baris lama `source = 'migration'` |
| Kolom web lama | Tetap diisi; trigger menyinkronkan `measured_at` dan `measure_date` |

## 11. Cara regenerate baseline dan verifikasi backup

Baseline di `supabase/schema.sql` dibuat dengan `pg_dump` 17.12 terhadap database live. Jangan memakai `npx supabase db dump --schema public` tanpa `--remote`; perintah itu menargetkan database lokal.

Prasyarat:

- `pg_dump`/`pg_restore` 17.x (portable PostgreSQL juga cukup)
- Connection string pooler Supabase di `.env.local` (di-ignore Git)
- Backup penuh sebelum perubahan DDL

### 11.1 Dump skema

```powershell
$env:SUPABASE_DB_URL = "<connection-string-pooler>"
pg_dump "$env:SUPABASE_DB_URL" `
  --schema-only --schema=public --no-owner `
  -f supabase/schema.sql
```

Jangan tambahkan `--no-privileges`: grant `anon`/`authenticated`/`service_role` adalah bagian dari baseline keamanan.

### 11.2 Backup penuh

```powershell
New-Item -ItemType Directory -Force supabase/backups | Out-Null
pg_dump "$env:SUPABASE_DB_URL" -Fc `
  -f supabase/backups/smart-growth-YYYYMMDD.dump
```

Folder `supabase/backups/` di-ignore dan berisi data pribadi. Simpan salinan di luar repository.

### 11.3 Uji restore

Restore diuji pada PostgreSQL lokal:

1. Buat role `anon`, `authenticated`, `service_role`, dan `supabase_admin`.
2. Buat schema `auth`, tabel `auth.users(id uuid primary key)`, dan stub `auth.uid()`/`auth.role()`.
3. Isi `auth.users` dengan 129 UUID dari live; jangan menyalin email/password.
4. Restore:

```powershell
pg_restore --schema=public --no-owner --exit-on-error `
  -d "postgresql://postgres@127.0.0.1:55432/smart_growth_staging" `
  supabase/backups/smart-growth-YYYYMMDD.dump
```

Hasil uji 30 November 2026: **0 error**, jumlah baris sama dengan live.

| Tabel | Baris |
|---|---:|
| `users` | 106 |
| `children` | 109 |
| `measurements` | 6 |
| `child_moved` | 0 |
| `child_deceased` | 1 |
| `recipes` | 15 |
| `recipe_ingredients` | 144 |
| `recipe_steps` | 67 |
| `recipe_nutritions` | 15 |
| `fruits` | 14 |
| `recipe_spice` | 49 |
| `auth.users` (stub) | 129 |

### 11.4 Alternatif Supabase CLI

```powershell
npx supabase db dump --remote --schema public -f supabase/schema.sql
```

Perintah ini membutuhkan Docker. Jika jaringan tidak mendukung IPv6, gunakan `--remote=<pooler-db-url>`.

Catatan: dump `pg_dump` 17.12 memakai `\restrict`/`\unrestrict`. Gunakan `psql`/`pg_restore` 17.12+ saat memproses file ini.

## 12. Status migrasi staging (1 Desember 2026)

Production menerima kesembilan migrasi pada 6 Desember 2026 setelah backup dan uji restore. Sebelum itu, semua migrasi diuji di staging lokal `smart_growth_staging` (PostgreSQL 17.12, port 55432) yang direstore dari backup production. Tabel di bawah merangkum bukti uji staging; hasil production ada di bagian 12.9.

| Migrasi | Task | Status | Bukti uji |
|---|---|---|---|
| `202611300001_harden_users` | DB-06 (hardening) | Selesai | Parent tidak bisa menaikkan role; Admin tetap bisa; rollback mengembalikan policy baseline |
| `202611300002_posyandu_dates` | DB-01 | Selesai | Unique tanggal, partial unique satu tanggal `open`, check status |
| `202611300003_attendance_items` | DB-02 | Selesai | Unique `(attendance_date, child_id)`, check status/source, FK cascade |
| `202611300004_children_validation` | DB-03 | Selesai | 109 anak existing `verified`; anak baru default `pending`; `armCm` ada |
| `202611300005_measurements_metadata` | DB-04 | Selesai | Metadata pengukuran, unique `(children_id, measure_date)`, backfill `source = 'migration'` |
| `202611300006_indexes_timezone` | DB-05 | Selesai | Sesi `Asia/Makassar`, `measure_date` eksplisit WITA, enam index dipakai `EXPLAIN` |
| `202611300007_rls` | DB-06 | Selesai | Isolasi Parent, larangan tulis measurement/tanggal/absensi langsung, kunci anak `verified`, Kader penuh, anon ditolak |
| `202611300008_rpc_attendance` | DB-07 | Selesai | Enam RPC tanggal/daftar hadir, validasi role dan kepemilikan, grant tulis langsung dicabut |
| `202611300009_rpc_measurement` | DB-08 | Selesai | Empat RPC validasi/walk-in/pengukuran, transaksi atomik daftar hadir + measurement, koreksi tanpa duplikat, EXECUTE anon dicabut |

### 12.1 Matriks RLS setelah DB-06

| Tabel | Parent | Kader | Anon | Service role |
|---|---|---|---|---|
| `users` | SELECT/UPDATE profil sendiri; role tidak bisa diubah | SELECT semua; kelola role | Tidak bisa | Bypass |
| `children` | SELECT/INSERT anak sendiri (`pending`); UPDATE hanya `pending`/`rejected`; kolom validasi terkunci | SELECT/INSERT/UPDATE semua | Tidak bisa | Bypass |
| `measurements` | SELECT anak sendiri; tidak bisa INSERT/UPDATE/DELETE | SELECT/INSERT/UPDATE semua; jalur Android memakai RPC `save_measurement` | Tidak bisa | Bypass |
| `posyandu_dates` | SELECT tanggal `open` atau tanggal yang diikuti; tulis lewat RPC kader | SELECT semua; tulis lewat RPC kader | Tidak bisa | Bypass |
| `attendance_items` | SELECT milik sendiri; daftar/batal lewat RPC; tulis langsung ditolak | SELECT semua; tulis lewat RPC | Tidak bisa | Bypass |
| 6 tabel resep | RLS mati | RLS mati | Bisa menulis | Bypass |

Catatan:

- `service_role` di staging lokal perlu `alter role service_role bypassrls;`. Di Supabase production, `service_role` sudah `BYPASSRLS`.
- Parent hanya boleh mengirim ulang anak `rejected` menjadi `pending`. Perubahan ke `verified` atau perubahan `verified_by`/`verified_at`/`verification_note` ditolak trigger.
- Policy `users_children_access` diganti `children_parent_update`; rollback memulihkan policy lama.
- Parent dan Kader tidak lagi menulis langsung ke `posyandu_dates`/`attendance_items`. `authenticated` hanya memegang `SELECT`; semua penulisan lewat RPC DB-07.
- Grant default lama (`REFERENCES`, `TRIGGER`, `TRUNCATE`) ikut dicabut dari kedua tabel. Rollback DB-07 hanya memulihkan `SELECT/INSERT/UPDATE/DELETE` sesuai maksud DB-01/DB-02, bukan grant default yang terlalu luas.
- Grant tulis langsung `measurements` untuk `authenticated` sengaja dipertahankan pada DB-08 agar web admin lama tetap berjalan. Android/Kader wajib memakai RPC `save_measurement`; pencabutan grant menunggu verifikasi kontrak web di DB-10.
- Tabel resep tetap menjadi `BL-01`; jangan aktifkan RLS tanpa policy.

### 12.2 Bukti uji DB-06

Uji dijalankan sebagai `postgres` dengan `SET LOCAL ROLE` dan stub `auth.uid()`/`auth.role()`.

| Skenario | Hasil |
|---|---|
| Parent A melihat anak sendiri (1), bukan anak Parent B (0) | Lulus |
| Parent A melihat tanggal `open` dan tanggal lampau yang diikuti | Lulus |
| Parent A melihat absensi dan pengukuran anak sendiri saja | Lulus |
| Parent A insert measurement | Ditolak |
| Parent A insert/update `posyandu_dates` | Ditolak |
| Parent A insert `attendance_items` langsung | Ditolak |
| Parent A insert anak sendiri | Berhasil, `pending` |
| Parent A insert anak `verified` | Ditolak |
| Parent A insert anak untuk Parent B | Ditolak |
| Parent A edit anak `pending` | Berhasil |
| Parent A edit anak `verified` | 0 baris |
| Parent A ubah `pending` menjadi `verified` | Ditolak trigger |
| Parent A ubah `rejected` menjadi `pending` | Berhasil |
| Parent A ubah `verification_note` | Ditolak trigger |
| Kader melihat semua anak/absensi dan mengelola tanggal, absensi, pengukuran, validasi | Lulus |
| Kader insert anak untuk Parent | Berhasil |
| Anon membaca `posyandu_dates`/`attendance_items` | Ditolak |
| Service role import pengukuran dan melihat semua anak | Lulus (bypass RLS) |
| Rollback lalu re-apply migrasi | Lulus; policy baseline kembali dan migrasi idempoten |

### 12.3 RPC DB-07

Semua RPC `SECURITY DEFINER`, `search_path = public, pg_temp`, dan hanya dapat dieksekusi `authenticated`/`service_role`.

| RPC | Siapa | Aturan utama |
|---|---|---|
| `open_posyandu_date(p_date)` | Kader | Tanggal wajib; tidak boleh lampau; tidak boleh sudah punya baris; hanya satu tanggal `open`; pesan menyebut tanggal yang perlu ditutup |
| `update_posyandu_date(p_id, p_new_date)` | Kader | Baris harus ada; ditolak jika sudah ada entri daftar hadir; tanggal baru tidak boleh bentrok dengan baris lain |
| `close_posyandu_date(p_id)` | Kader | Idempoten; mengisi `closed_by`/`closed_at`; entri yang belum diukur tetap boleh ada |
| `reopen_posyandu_date(p_id)` | Kader | Idempoten; ditolak jika masih ada tanggal lain `open`; mengisi ulang `opened_by`/`opened_at` dan membersihkan `closed_*` |
| `register_attendance(p_date, p_child_ids[])` | Parent | Hanya anak sendiri; tanggal harus `open` dan `>= hari ini`; maksimal 50 ID; upsert tanpa duplikat; entri `measured` tidak berubah; entri `canceled` kembali `registered` |
| `cancel_attendance(p_date, p_child_id)` | Parent/Kader | Parent hanya anak sendiri dan hanya saat tanggal `open`; Kader boleh merapikan tanggal `closed`; entri `measured` tidak dapat dibatalkan; idempoten untuk `canceled` |

Catatan:

- `open_posyandu_date` menolak tanggal lampau sesuai PRD. `update_posyandu_date` mengikuti FR-K-02 (boleh diubah selama belum ada entri) tanpa menambah larangan tanggal lampau; `reopen_posyandu_date` boleh membuka kembali tanggal lampau untuk koreksi.
- Error menggunakan pesan Bahasa Indonesia dan SQLSTATE yang dipetakan PostgREST (`42501`, `22023`, `23505`, `23514`, `P0002`), sehingga `message` bisa langsung ditampilkan di UI.
- `authenticated` hanya memegang `SELECT` pada kedua tabel. `TRUNCATE` juga dicabut; RLS saja tidak melindungi `TRUNCATE`.

### 12.4 Bukti uji DB-07

| Skenario | Hasil |
|---|---|
| Parent membuka/menutup/mengubah/membuka kembali tanggal | Ditolak |
| Kader membuka tanggal hari ini | Berhasil, `opened_by` terisi |
| Kader membuka tanggal kedua atau tanggal yang sudah ada | Ditolak |
| Kader membuka tanggal lampau | Ditolak |
| Parent mendaftarkan dua anak sendiri | 2 baris `registered`, `source = parent` |
| Parent mendaftarkan campuran anak sendiri + anak Parent B | Ditolak; tidak ada partial insert |
| Parent submit ulang | Tetap 2 baris; tidak ada duplikat |
| Parent membatalkan lalu mendaftarkan ulang | `canceled` lalu kembali `registered` |
| Parent membatalkan anak Parent B | Ditolak |
| Parent membatalkan anak yang sudah diukur | Ditolak |
| Parent submit ulang anak yang sudah diukur | Tetap `measured` |
| Parent mendaftar/batal saat tanggal `closed` | Ditolak |
| Kader membatalkan entri pada tanggal `closed` | Berhasil |
| Kader mengubah tanggal yang sudah punya entri | Ditolak |
| Kader mengubah tanggal tanpa entri | Berhasil |
| Kader mengubah ke tanggal yang sudah punya baris | Ditolak |
| Kader menutup lalu membuka kembali tanggal | Berhasil |
| Kader membuka tanggal lain saat masih ada yang `open` | Ditolak |
| Parent mendaftar untuk tanggal mendatang yang `open` | Berhasil |
| Parent mendaftar untuk tanggal lampau | Ditolak |
| Parent mengirim daftar anak kosong | Ditolak |
| Authenticated insert/TRUNCATE langsung | Ditolak |
| Service role menulis langsung | Berhasil |
| Authenticated tanpa JWT memanggil RPC | Ditolak |
| Rollback lalu re-apply | Lulus; fungsi hilang saat rollback dan grant tulis dipulihkan |

### 12.5 RPC DB-08

Semua RPC `SECURITY DEFINER`, `search_path = public, pg_temp`, dan hanya dapat dieksekusi `authenticated`/`service_role`. `anon` dicabut eksplisit karena default privilege Supabase memberinya `EXECUTE`.

| RPC | Siapa | Aturan utama |
|---|---|---|
| `verify_child(p_child_id, p_name, p_nik, p_gender, p_birth, p_note)` | Kader | Menyimpan koreksi identitas yang diisi dan set `verified`; nama kosong/tanggal lahir masa depan ditolak; anak `verified` boleh dikoreksi (Q-05); idempoten |
| `reject_child(p_child_id, p_note)` | Kader | Alasan wajib; set `rejected`, `verified_by`, `verified_at`, dan `verification_note` |
| `add_walk_in(p_date, p_child_id)` | Kader | Tanggal harus `open` dan `<= hari ini`; membuat entri `registered` dengan `source = kader`; walk-in ganda/measured ditolak; entri `canceled` diaktifkan kembali |
| `save_measurement(p_date, p_child_id, p_weight, p_height, p_head, p_arm, p_source, p_device_id)` | Kader | Tanggal harus `open` dan `<= hari ini`; anak harus `verified`; entri daftar hadir wajib ada dan tidak `canceled`; rentang BB/TB/LK/LILA divalidasi; insert atau koreksi baris `(children_id, measure_date)` yang sama; update `attendance_items.status = 'measured'` + `measurement_id` dalam satu transaksi |

Catatan:

- `p_head` dan `p_arm` opsional. `p_weight` dan `p_height` wajib.
- `p_source` hanya `manual`/`device`; `migration` ditolak lewat RPC. `device` wajib menyertakan `p_device_id` (fase 2).
- `measure_date` dan `measured_at` diisi dari `p_date`, sehingga kolom web lama tetap sinkron.
- Pengukuran pada tanggal lampau tetap boleh selama tanggal tersebut `open` dan `<= hari ini`, sesuai BR-13. Walk-in juga mengikuti aturan yang sama.
- `verify_child`/`reject_child` mengubah `verified_by`/`verified_at`; trigger `guard_child_validation` tidak menghalangi karena RPC berjalan sebagai pemilik fungsi (`postgres`).
- Grant tulis langsung `measurements` belum dicabut agar web admin lama aman; lihat catatan matriks RLS.

### 12.6 Bukti uji DB-08

| Skenario | Hasil |
|---|---|
| Parent/anon memanggil `verify_child`, `reject_child`, `add_walk_in`, `save_measurement` | Ditolak |
| Kader memvalidasi anak `pending` dengan koreksi nama/NIK/gender/tanggal lahir/catatan | Berhasil, `verified`, metadata terisi |
| Kader memvalidasi anak `verified` tanpa koreksi dan dengan koreksi | Berhasil, idempoten |
| Nama kosong, tanggal lahir masa depan, alasan penolakan kosong | Ditolak |
| Kader menolak anak dengan alasan | Berhasil, `rejected` dan catatan tersimpan |
| Walk-in pada tanggal mendatang/closed | Ditolak |
| Walk-in anak belum terdaftar | Berhasil, `registered`, `source = kader` |
| Walk-in ganda atau anak sudah diukur | Ditolak |
| Walk-in anak `pending`/`rejected` | Berhasil; pengukuran tetap ditolak sampai validasi |
| Pengukuran tanpa entri daftar hadir | Ditolak |
| Pengukuran anak `pending`/`rejected` | Ditolak |
| Pengukuran pada tanggal mendatang/closed | Ditolak |
| Pengukuran di luar rentang BB/TB/LK/LILA | Ditolak |
| `source = migration` atau `device` tanpa `device_id` | Ditolak |
| Simpan pertama | Berhasil; entri menjadi `measured` dan tertaut `measurement_id` |
| Simpan kedua pada tanggal sama | Memperbarui baris yang sama; jumlah tetap 1 |
| Entri `canceled` | Pengukuran ditolak; walk-in dapat mengaktifkan kembali |
| Tanggal lampau yang dibuka kembali | Walk-in dan pengukuran berhasil dengan tanggal posyandu |
| Rollback lalu re-apply | Lulus; empat RPC hilang saat rollback, RPC DB-07 tetap ada, migrasi idempoten |

### 12.7 Seed dan smoke test DB-09

- `supabase/seed.sql` membuat dua Parent, satu Kader, tiga anak (dua `verified`, satu `pending`), satu tanggal `open` hari ini, satu tanggal `closed` kemarin, dan satu entri daftar hadir.
- Seed memakai UUID/ID tetap dan upsert. Dijalankan dua kali di staging: jumlah user seed tetap 3, anak seed tetap 3, tanggal seed tidak duplikat, dan entri daftar hadir tetap 1.
- Seed menutup tanggal seed lama yang masih `open` bila dijalankan pada hari lain, sehingga partial unique index tetap terpenuhi. Seed hanya untuk lokal/staging, bukan production.
- `supabase/tests/posyandu_smoke.sql` adalah suite `psql` tanpa pgTAP. Seluruh uji berada dalam satu transaksi dan diakhiri `ROLLBACK`.
- Cakupan: satu tanggal `open`, duplikat daftar hadir/pengukuran, isolasi Parent, larangan tulis measurement/attendance langsung, kunci anak `verified`, validasi sebelum ukur, koreksi tanpa baris baru, walk-in, entri `canceled`, tanggal `closed`, anon, dan `service_role`.
- Hasil staging: seluruh assertion `PASS` dan `psql` keluar dengan kode 0. Instruksi ada di `supabase/tests/README.md`.

### 12.8 Kontrak web DB-10

- Kolom lama `measurements` tidak berubah; kolom baru nullable/default dan diisi trigger.
- Insert gaya web lama sebagai `authenticated` Admin berhasil; `measure_date`, `source = manual`, dan `created_at` terisi otomatis.
- Query dashboard/ekspor lama membaca pengukuran baru dan baris `source = migration`.
- Grant tulis langsung `measurements` tetap ada agar web lama berjalan; pencabutan menunggu web beralih ke RPC.
- Verifikasi aplikasi web (render dashboard, file ekspor, login) belum dijalankan karena source web tidak ada di repo.
- Detail dan checklist ada di `docs/WEB-CONTRACT.md`; tes otomatis di `supabase/tests/web_contract.sql`.

### 12.9 Production 6 Desember 2026

- Backup pre-migrasi dan pre-import dibuat dengan `pg_dump` 17.11 dan diuji restore ke PostgreSQL lokal sebelum production disentuh.
- Kesembilan migrasi diterapkan dan tercatat 9/9 di `supabase_migrations.schema_migrations`.
- 109 anak lama menjadi `verified` dengan catatan `migrasi`; 6 pengukuran lama tetap utuh dengan `source = 'migration'`.
- Delapan koreksi identitas diterapkan: empat NIK orang tua menjadi 16 digit, tanggal lahir anak 398, nama anak 219 dan 303, serta NIK anak 264 dikosongkan.
- Import live 7 Desember 2026: 23 parent baru, 26 anak baru, 826 pengukuran, 0 gagal. Baris RIMA dilewati karena NIK sudah dipakai anak 284; SQL pasca-import memindahkan anak 284 ke keluarga `rinaldi.irmawati@bontoulu.com`.
- Total production setelah import: 129 users, 135 anak `verified` (109 catatan `migrasi`, 26 `import`), 832 pengukuran. Import kedua membuat 0 data baru.
- Verifikasi pasca-import 32/32 PASS: 0 duplikat, 0 orphan, timezone `Asia/Makassar`, RLS/RPC aktif, dan pemisahan RIMA benar.
- Backup pasca-import 129/135/832 juga lulus restore.
- Password database production masih perlu direset melalui Supabase Dashboard; `ALTER ROLE postgres` lewat SQL ditolak Supabase hosted.
