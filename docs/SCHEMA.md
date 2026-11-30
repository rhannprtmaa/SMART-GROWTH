# Skema Supabase — Baseline Audit

Dokumen ini mencatat kondisi **skema live** Supabase saat audit FND-01. Dokumen ini bukan migration dan tidak boleh dijalankan sebagai SQL.

## Metadata audit

| Item | Nilai |
|---|---|
| Project ref | `zkxrfgbospnavtodhsjv` |
| Tanggal audit | 30 November 2026 |
| Sumber | Supabase MCP read-only (`read_only=true`) |
| PostgreSQL | 17.11 |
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
| `recipes` | 0 | **Mati** | Data resep MPASI |
| `recipe_ingredients` | 0 | **Mati** | Bahan resep |
| `recipe_steps` | 0 | **Mati** | Langkah resep |
| `recipe_nutritions` | 0 | **Mati** | Nutrisi resep |
| `fruits` | 0 | **Mati** | Buah pada resep |
| `recipe_spice` | 0 | **Mati** | Bumbu pada resep |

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

Semua tabel resep saat ini kosong dan **RLS-nya mati**.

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

Saat ini hanya ada index primary key:

| Tabel | Index |
|---|---|
| `users` | `users_pkey` |
| `children` | `children_pkey` |
| `measurements` | `measurements_pkey` |
| `child_moved` | `child_moved_pkey` |
| `child_deceased` | `child_deceased_pkey` |
| `fruits` | `fruit_pkey` |
| `recipes` | `recipes_pkey` |
| `recipe_ingredients` | `recipe_ingredients_pkey` |
| `recipe_steps` | `recipe_steps_pkey` |
| `recipe_nutritions` | `recipe_nutritions_pkey` |
| `recipe_spice` | `recipe_potion_pkey` |

Belum ada index untuk `children.users_id`, `measurements.children_id`, atau tanggal.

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

### Temuan keamanan

1. **`rls_users` ALL `true`** membuat setiap user login bisa membaca dan mengubah semua baris `users`.
2. **`update_users` + grant UPDATE tabel** memungkinkan parent mengubah kolom `role` pada profilnya sendiri menjadi `Admin`.
3. **RLS 6 tabel resep mati** sehingga terbuka bagi anon/authenticated.
4. `is_admin()` adalah `SECURITY DEFINER` tanpa `SET search_path`, sehingga perlu di-hardening.
5. Parent belum punya policy INSERT untuk `children`; penulisan harus lewat RPC.
6. Parent belum punya policy INSERT untuk `attendance_items` karena tabelnya belum ada.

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
| `children.armCm` | Ada di PRD | Tidak ada | Tambah nullable di migrasi |
| `measurements.created_at` | Ada di PRD | Tidak ada | Tambah `not null default now()` |
| Status validasi | `validation_status` | Belum ada | Tambah kolom baru |
| `posyandu_dates` | Dibutuhkan | Belum ada | Buat tabel |
| `attendance_items` | Dibutuhkan | Belum ada | Buat tabel |
| Unique pengukuran | `(children_id, measure_date)` | Belum ada | Tambah setelah backfill |
| Unique absensi | `(attendance_date, child_id)` | Belum ada | Tambah di tabel baru |
| Timezone | WITA | UTC | Set `Asia/Makassar` |
| Parent insert anak | Lewat RPC | Belum ada policy | Buat RPC |
| Parent insert absensi | Lewat RPC | Tabel belum ada | Buat RPC |
| Role | `Parent`, `Admin` | Sesuai | Tidak berubah |

## 10. Keputusan audit

| Topik | Keputusan |
|---|---|
| RLS 6 tabel resep | Ditunda, dicatat sebagai `BL-01` |
| `rls_users` | Dihapus pada migrasi `harden_users` |
| Eskalasi role lewat UPDATE | Ditutup dengan revoke/column grant |
| Status verifikasi | Memakai `validation_status` sesuai PRD |
| Backfill measurements lama | Histori + backfill baseline |
| Nama kolom pengukuran | Reuse `measured_at` sebagai tanggal, tambah `measure_date` |

## 11. Cara regenerate baseline

Baseline otoritatif sebaiknya dibuat dengan Supabase CLI, bukan dokumen ini:

```powershell
npx supabase link --project-ref zkxrfgbospnavtodhsjv
npx supabase db dump --schema public -f supabase/schema.sql
```

Perintah tersebut membutuhkan database password. Jangan menyimpan password di repository atau mengirimkannya ke chat.
