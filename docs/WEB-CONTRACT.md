# Kontrak Web Admin dengan Skema Posyandu

Status: **verifikasi level skema lulus di staging; verifikasi aplikasi web belum dijalankan.**

Source code web admin tidak ada di repository ini. Karena itu DB-10 hanya dapat
memverifikasi kontrak database dan query lama yang umum dipakai dashboard/ekspor.
Dashboard web, ekspor puskesmas, dan login web tetap harus diuji oleh pemilik web
sebelum migrasi production.

## 1. Jaminan kompatibilitas

### Kolom lama `measurements`

Kolom berikut tidak diubah nama, tipe, atau artinya:

| Kolom | Tipe | Status |
|---|---|---|
| `id` | integer | Tetap |
| `children_id` | integer | Tetap |
| `measured_at` | date | Tetap; tetap diisi untuk web lama |
| `heightCm` | double precision | Tetap |
| `weightKg` | double precision | Tetap |
| `headCm` | double precision | Tetap |
| `armCm` | double precision | Tetap |
| `created_at` | timestamptz | Tetap |

### Kolom baru `measurements`

| Kolom | Nullable | Default | Dampak ke web lama |
|---|---|---|---|
| `measure_date` | Tidak | `current_date` WITA | Diisi trigger dari `measured_at`; web lama tidak perlu mengirim |
| `source` | Tidak | `manual` | Web lama otomatis `manual`; baris historis `migration` |
| `device_id` | Ya | null | Tidak dipakai web |
| `measured_by` | Ya | null | Boleh null untuk insert web lama |
| `updated_at` | Ya | null | Null sampai koreksi |
| `updated_by` | Ya | null | Null sampai koreksi |

Trigger `measurements_sync_dates` menjaga `measured_at` dan `measure_date` tetap
sama. Jika web lama hanya menulis `measured_at`, `measure_date` ikut terisi.
`source` default `manual`; data lama tetap `migration`.

### Constraint baru

- `UNIQUE (children_id, measure_date)`.
- `CHECK (source IN ('manual', 'device', 'migration'))`.

Web lama yang mengirim satu pengukuran per anak per tanggal tetap berjalan.
Pengukuran ganda pada tanggal yang sama akan ditolak constraint; web harus
memperbarui baris lama (koreksi), bukan insert baru.

## 2. Jalur tulis

| Klien | Jalur | Status |
|---|---|---|
| Web admin lama | `INSERT/UPDATE public.measurements` sebagai `authenticated` role `Admin` | Masih diizinkan; diuji di staging |
| Android Kader | RPC `save_measurement(...)` | Wajib; atomik dengan daftar hadir |
| Import/service | `service_role` | Bypass RLS; tetap boleh |
| Parent | Tidak ada jalur tulis measurement | Ditolak RLS |

Grant tulis langsung `measurements` untuk `authenticated` sengaja dipertahankan
agar web lama tidak putus. Konsekuensinya, web lama dapat menulis pengukuran tanpa
entri daftar hadir. Pencabutan grant baru boleh dilakukan setelah web memakai RPC
atau setelah alur web dipastikan tidak menulis measurement langsung.

## 3. Jalur baca yang perlu diuji web

Query berikut harus dijalankan terhadap staging setelah migrasi:

1. **Dashboard pengukuran terbaru per anak**
   ```sql
   select distinct on (children_id)
     children_id, measured_at, "heightCm", "weightKg", "headCm", "armCm"
   from public.measurements
   order by children_id, measured_at desc, id desc;
   ```
2. **Grafik pertumbuhan per anak**
   ```sql
   select measured_at, "heightCm", "weightKg", "headCm", "armCm"
   from public.measurements
   where children_id = $1
   order by measured_at, id;
   ```
3. **Ekspor puskesmas**
   ```sql
   select c.id, c.name, c.birth, c.gender,
          m.measured_at, m."heightCm", m."weightKg", m."headCm", m."armCm"
   from public.children c
   join public.measurements m on m.children_id = c.id
   where m.measured_at between $1 and $2
   order by m.measured_at, c.id;
   ```
4. **Daftar anak dan status gizi** — pastikan kolom `children.validation_status`
   tidak ikut ditampilkan ke dashboard lama atau ditampilkan sebagai informasi
   tambahan, bukan pengganti data lama.
5. **Login/otorisasi web** — pastikan user `Admin` masih memetakan ke Kader dan
   user `Parent` tetap Parent. Nilai role tidak berubah (`Admin`, `Parent`).

## 4. Hasil verifikasi

| Pemeriksaan | Hasil | Bukti |
|---|---|---|
| Insert gaya web lama (kolom lama saja) | Lulus | `measure_date`, `source`, `created_at` terisi otomatis |
| Query dashboard lama membaca pengukuran baru | Lulus | `supabase/tests/web_contract.sql` |
| Baris `source = 'migration'` tetap terbaca | Lulus | Query kolom lama mengembalikan baris migration |
| Query ekspor lama (join children + measurements) | Lulus | Test membaca baris manual + migration |
| Parent membaca pengukuran anak sendiri | Lulus | RLS `users_access` |
| Dashboard web benar-benar merender data | **Belum** | Web source/app tidak tersedia |
| Ekspor puskesmas benar-benar menghasilkan file | **Belum** | Web source/app tidak tersedia |
| Login/otorisasi web tidak berubah | **Belum** | Hanya level role database yang diverifikasi |

Tes otomatis: `supabase/tests/web_contract.sql`.

## 5. Checklist sebelum production

- [ ] Jalankan dashboard web terhadap staging dan buka satu anak dengan pengukuran baru.
- [ ] Buka grafik pertumbuhan dan pastikan tidak ada titik ganda.
- [ ] Jalankan ekspor puskesmas untuk rentang yang memuat baris `migration` dan `manual`.
- [ ] Simpan satu pengukuran dari form web lama; pastikan berhasil dan `source = manual`.
- [ ] Koreksi pengukuran yang sama dari web; pastikan memperbarui baris, bukan insert baru.
- [ ] Login sebagai Admin dan Parent; pastikan menu serta data sesuai role.
- [ ] Setelah web tidak lagi menulis measurement langsung, cabut grant tulis `authenticated` dan arahkan ke RPC.
- [ ] Baru setelah semua di atas lulus, terapkan migrasi ke production.
