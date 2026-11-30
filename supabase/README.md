# Supabase — Workflow Migrasi

Folder ini menyimpan baseline skema, migrasi, dan prosedur operasional database SMART GROWTH.

## Status

- Project ref: `zkxrfgbospnavtodhsjv`
- Baseline audit: [`../docs/SCHEMA.md`](../docs/SCHEMA.md)
- Baseline DDL: [`schema.sql`](schema.sql)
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
- Akses database untuk dump dan backup
- Docker hanya diperlukan jika menjalankan stack lokal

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
New-Item -ItemType Directory -Force supabase/backups | Out-Null
npx supabase db dump --remote --schema public -f supabase/schema.sql
```

File `schema.sql` yang sekarang adalah hasil rekonstruksi katalog untuk referensi. Ganti dengan hasil `db dump` sebelum migration pertama dijalankan.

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

Contoh uji restore ke database lokal:

```powershell
createdb smart_growth_restore_test
pg_restore -d smart_growth_restore_test supabase/backups/smart-growth-20261130.dump
```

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

- [ ] Parent A tidak bisa melihat anak Parent B.
- [ ] Parent tidak bisa insert `measurements`.
- [ ] Parent tidak bisa membuka/menutup `posyandu_dates`.
- [ ] Parent tidak bisa mengubah `validation_status`.
- [ ] Parent tidak bisa mengubah `role` sendiri.
- [ ] Kader bisa mengelola data sesuai matriks RLS.
- [ ] Anon tidak bisa membaca tabel yang tidak seharusnya.

Uji dengan dua akun Parent berbeda dan satu akun Admin.

## 8. Urutan migrasi yang direncanakan

1. `harden_users` — hapus policy longgar, tutup eskalasi role.
2. `posyandu_core` — tabel tanggal, absensi, kolom validasi, metadata pengukuran.
3. `posyandu_rpc` — RPC transaksional.
4. `posyandu_rls` — policy untuk tabel baru.

Jangan membuat satu migrasi besar yang mencampur hardening, DDL, dan RPC.
