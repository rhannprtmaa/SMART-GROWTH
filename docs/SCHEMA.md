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
| Migrasi tercatat | Tidak ada |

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

Tabel berikut mencakup index yang ditambahkan migrasi DB-01 sampai DB-05 (belum dijalankan ke production):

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
| Unique absensi | `(attendance_date, child_id)` | Belum ada | Tambah di tabel baru |
| Timezone | WITA | UTC | Ditetapkan `Asia/Makassar` di migrasi `202611300006_indexes_timezone`; default `measure_date` eksplisit WITA |
| Parent insert anak | Lewat RPC | Belum ada policy | Buat RPC |
| Parent insert absensi | Lewat RPC | Tabel belum ada | Buat RPC |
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
