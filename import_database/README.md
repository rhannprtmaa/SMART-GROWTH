# Import Data Lama

Script ini mengimpor akun orang tua, data anak, dan riwayat pengukuran lama ke
Supabase. Script ini **bukan** aplikasi Android dan hanya boleh dijalankan dari
komputer lokal dengan service role key.

Status: IMP-01, IMP-02, dan IMP-03 sudah diimplementasikan dan diuji lokal.
Acceptance staging (IMP-01/IMP-04) belum dicentang karena staging Supabase dan
CSV asli belum tersedia saat implementasi.

## Peringatan keamanan

- `SUPABASE_SERVICE_ROLE_KEY` hanya boleh ada di `import_database/.env` lokal.
  File `.env` sudah di-ignore dan tidak boleh di-commit.
- Jangan pernah menaruh service role key di aplikasi Android atau web.
- Script tidak memakai password default dan tidak mencatat password di log.
- Akun baru dibuat dengan password acak. Reset password sebelum akun dipakai
  (IMP-11/IMP-12).
- Laporan import menyamarkan NIK, email, nama, dan nomor telepon, tetapi tetap
  dianggap data sensitif. Folder `reports/` di-ignore.
- Import production diblokir kecuali `IMPORT_TARGET=production` dan
  `CONFIRM_PRODUCTION_IMPORT=YES`. Jalankan staging terlebih dahulu.

## Prasyarat

- Node.js 22 atau lebih baru.
- CSV sumber ada di `import_database/data/` (folder ini di-ignore).
- Database sudah menerima migrasi `202611300001` sampai `202611300009`.
- Role `service_role` memiliki akses tulis dan `BYPASSRLS`.

## Menjalankan

```powershell
cd import_database
npm ci
Copy-Item .env.example .env
# Isi SUPABASE_URL dan SUPABASE_SERVICE_ROLE_KEY di .env

# 1. Dry run: tidak menulis apa pun
npm run import:dry

# 2. Baca laporan di reports/
# 3. Import live setelah laporan dry run disetujui
npm run import

# 4. Jalankan lagi untuk membuktikan idempotensi
npm run import
```

Test otomatis:

```powershell
npm test
```

## Format CSV

### 1. CSV utama (satu baris per anak)

Default: `data/import-data-byname.csv`. Path bisa diganti lewat `IMPORT_CSV`.
Header dibaca case-insensitive.

| Kolom | Alias yang didukung | Wajib | Catatan |
|---|---|---|---|
| `parent_email` | `email`, `email_orang_tua` | Tidak | Jika kosong, email diturunkan dari nama ibu |
| `mom_name` | `parent_name`, `nama_ibu`, `nama_orang_tua`, `ibu` | Ya, kecuali ada email | Nama orang tua |
| `parent_nik` | `nik_ibu`, `nik_orang_tua`, `nik_parent` | Tidak | Harus 16 digit; invalid dilaporkan |
| `father_name` | `nama_ayah`, `ayah` | Tidak | — |
| `no_kk` | `kk`, `nomor_kk` | Tidak | Hanya digit |
| `phone` | `no_hp`, `telepon`, `hp` | Tidak | Hanya digit |
| `address` | `alamat` | Tidak | — |
| `child_name` | `nama_anak`, `nama` | Ya | — |
| `child_birth` | `birth`, `tanggal_lahir`, `tgl_lahir` | Ya | `YYYY-MM-DD` atau `DD/MM/YYYY` |
| `child_nik` | `nik_anak` | Tidak | Harus 16 digit; invalid dilaporkan |
| `child_no` | `anak_ke`, `nomor_anak` | Tidak | Bilangan bulat |
| `child_gender` | `gender`, `jenis_kelamin` | Ya | `L`/`P`, `Laki-laki`/`Perempuan` |
| `child_status` | `status_anak`, `status` | Tidak | Default `Aktif` |
| `weightKg` | `weight`, `berat`, `berat_badan`, `bb` | Tidak | Baseline di `children`, bukan measurement |
| `heightCm` | `height`, `tinggi`, `tinggi_badan`, `tb` | Tidak | Baseline di `children` |
| `headCm` | `head`, `lingkar_kepala`, `lk` | Tidak | Baseline di `children` |
| `armCm` | `arm`, `lingkar_lengan`, `lila` | Tidak | Baseline di `children` |
| `child_created_at` | `tanggal_daftar`, `created_at_anak`, `created_at` | Tidak | `created_at` lama dipertahankan |
| `parent_created_at` | `users_created_at`, `created_at_parent`, `created_at_user` | Tidak | `created_at` lama dipertahankan |

Catatan:

- Baseline antropometri di CSV utama **tidak** otomatis dibuat menjadi baris
  `measurements`. Ini sesuai PRD bagian 11.6. Riwayat pengukuran harus berasal
  dari CSV pengukuran.
- NIK invalid tidak menggagalkan baris; NIK disimpan `null` dan dicatat untuk
  review.
- Anak dengan nama, tanggal lahir, atau gender tidak valid dilewati dan masuk
  laporan review. Baris lain dalam batch tetap diproses.

### 2. CSV pengukuran (opsional)

Default: `data/measurements.csv` jika ada. Path bisa diganti lewat
`IMPORT_MEASUREMENTS_CSV`.

| Kolom | Alias yang didukung | Wajib | Catatan |
|---|---|---|---|
| `child_id` | `children_id`, `id_anak` | Salah satu referensi anak | ID internal `children.id` |
| `child_nik` | `nik_anak` | Salah satu referensi anak | Dicocokkan global |
| `parent_email` | `email`, `email_orang_tua` | Salah satu referensi anak | Dicocokkan ke `users.email` |
| `parent_nik` | `nik_ibu`, `nik_orang_tua` | Salah satu referensi anak | Dicocokkan ke `users.nik` |
| `child_name` | `nama_anak`, `nama` | Bersama `child_birth` | — |
| `child_birth` | `birth`, `tanggal_lahir` | Bersama `child_name` | — |
| `measure_date` | `tanggal_ukur`, `measured_at`, `tanggal_pengukuran` | Ya* | Tanggal atau timestamp; dikonversi ke WITA |
| `weightKg` | `weight`, `berat`, `berat_badan`, `bb` | Ya | 0,5–50 kg |
| `heightCm` | `height`, `tinggi`, `tinggi_badan`, `tb` | Ya | 20–150 cm |
| `headCm` | `head`, `lingkar_kepala`, `lk` | Tidak | 20–60 cm |
| `armCm` | `arm`, `lingkar_lengan`, `lila` | Tidak | 5–30 cm |
| `created_at` | `dibuat_pada` | Tidak | Dipertahankan jika ada |

Referensi anak minimal salah satu dari:

1. `child_id`, atau
2. `child_nik`, atau
3. `parent_email`/`parent_nik` + `child_name` + `child_birth`.

Jika referensi tidak ditemukan, pengukuran masuk laporan **Pengukuran tanpa
anak** dan tidak menggagalkan batch.

\* `measure_date` boleh kosong jika `created_at` tersedia. Sesuai PRD IMP-07,
tanggal pengukuran dihitung dari `measured_at` atau `created_at` pada zona
waktu WITA.

## Aturan yang diterapkan

| Aturan | Implementasi |
|---|---|
| Anak hasil import verified | `validation_status='verified'`, `verified_at=now()`, `verification_note='import'` |
| Riwayat pengukuran | `source='migration'`, `measured_by=null`, `measured_at=measure_date` |
| Tanggal WITA | Timestamp dikonversi ke `Asia/Makassar`; `measure_date` dan `measured_at` sama |
| Idempotensi akun | Dicari berdasarkan email, lalu NIK orang tua |
| Idempotensi anak | NIK anak, atau orang tua + nama + tanggal lahir |
| Idempotensi pengukuran | `children_id` + `measure_date` |
| Duplikat pengukuran dalam CSV | Yang paling baru dipakai; yang lain dicatat di laporan |
| Baris invalid | Dilewati, dicatat, batch tetap lanjut |
| Kegagalan kritis | Exit code 1 (konfigurasi salah: exit code 2) |
| Password | Acak, tidak dicatat; mode `invite` opsional untuk email asli |
| Batch | `IMPORT_BATCH_SIZE`, default 25 |

Email orang tua:

- Jika `parent_email` valid, email itu yang dipakai.
- Jika tidak, email diturunkan dari nama: `siti.aminah@bontoulu.com`.
- Jika bentrok, suffix NIK atau nomor urut ditambahkan.
- Username login Android adalah bagian sebelum `@`.

## Laporan

Setiap run menulis dua file di `reports/`:

- `import-YYYYMMDD-HHMMSS-dry-run.md` / `.json`
- `import-YYYYMMDD-HHMMSS-live.md` / `.json`

Isi laporan:

- Jumlah akun dibuat/ditautkan/dilewati.
- Jumlah anak dibuat/diperbarui/dilewati/perlu review.
- Jumlah pengukuran dibuat/dilewati karena sudah ada/duplikat/perlu review.
- Anak tanpa orang tua, NIK duplikat/tidak valid, tanggal lahir invalid,
  nilai antropometri di luar rentang, pengukuran tanpa anak.
- Jumlah baris sebelum dan sesudah import (live).
- Catatan dry-run dan password.

Laporan menyamarkan NIK (`****1234`), email (`si***@domain`), nama (`S***`),
dan telepon. Tetap perlakukan file laporan sebagai data sensitif.

Dry-run tidak menulis ke database dan tidak bisa mendeteksi baris yang sudah
ada di database. Karena itu, tetap jalankan import live dua kali di staging.

## Verifikasi setelah import

```sql
-- Jumlah data
select 'users' as tabel, count(*) from public.users
union all
select 'children', count(*) from public.children
union all
select 'measurements', count(*) from public.measurements;

-- Anak tanpa orang tua
select c.id, c.name, c.users_id
from public.children c
left join public.users u on u.id_users = c.users_id
where u.id_users is null;

-- Pengukuran tanpa anak
select m.id, m.children_id
from public.measurements m
left join public.children c on c.id = m.children_id
where c.id is null;

-- Duplikat tanggal pengukuran
select children_id, measure_date, count(*)
from public.measurements
group by children_id, measure_date
having count(*) > 1;

-- Nilai di luar rentang wajar
select id, children_id, measure_date,
       "weightKg", "heightCm", "headCm", "armCm"
from public.measurements
where "weightKg" not between 0.5 and 50
   or "heightCm" not between 20 and 150
   or ("headCm" is not null and "headCm" not between 20 and 60)
   or ("armCm" is not null and "armCm" not between 5 and 30);

-- Asal data
select source, count(*) from public.measurements group by source;
select validation_status, verification_note, count(*)
from public.children
group by validation_status, verification_note;
```

## Runbook produksi (IMP-05)

1. **Backup production** dan simpan di luar repository. Catat waktu backup.
2. **Staging**: isi `.env` staging, jalankan `npm run import:dry`, review laporan.
3. **Staging live**: `npm run import`, lalu jalankan lagi untuk membuktikan
   tidak ada duplikat. Bandingkan jumlah data dengan sumber.
4. **Perbaiki anomali** di CSV atau mapping, lalu ulangi dry-run/live staging.
5. **Production dry-run**: set `IMPORT_TARGET=production`, `DRY_RUN=true`,
   jalankan dan review laporan. Konfirmasi belum diperlukan karena tidak ada
   penulisan data.
6. **Production live**: set `DRY_RUN=false`,
   `CONFIRM_PRODUCTION_IMPORT=YES`, jalankan `npm run import`.
7. **Verifikasi** dengan query di atas. Pastikan tidak ada anak tanpa orang tua,
   pengukuran orphan, atau duplikat tanggal.
8. **Reset password** akun hasil import sebelum uji lapangan.
9. **Rollback**: restore backup production. Import hanya menambah baris, tetapi
   penghapusan manual sebagian berisiko karena melibatkan `auth.users`,
   `users`, `children`, dan `measurements`. Restore backup adalah cara yang
   paling aman.

## Batasan

- Tidak ada transaksi lintas tabel. Jika proses berhenti di tengah, jalankan
  ulang; kunci idempotensi akan menautkan data yang sudah ada.
- Akun auth yang sudah dibuat tidak dihapus otomatis jika pembuatan profil
  gagal. Run berikutnya akan menautkan profil ke akun auth tersebut.
- Mode `invite` hanya cocok jika CSV berisi email asli. Email turunan
  `@bontoulu.com` tidak bisa menerima undangan.
- Data antropometri di `children` tidak disalin ke `measurements`.
- Import tidak membuat riwayat kehadiran atau tanggal posyandu.
- Supabase Auth Admin API bisa terkena rate limit. Kecilkan
  `IMPORT_BATCH_SIZE` atau jalankan ulang bila perlu.

## Troubleshooting

| Gejala | Penyebab | Tindakan |
|---|---|---|
| `SUPABASE_SERVICE_ROLE_KEY wajib diisi` | `.env` belum diisi | Salin `.env.example`, isi key |
| `Import production diblokir` | Konfirmasi belum diisi | Set `CONFIRM_PRODUCTION_IMPORT=YES` hanya setelah backup |
| `Gagal membuat auth user` | Email sudah ada tetapi tidak terbaca | Cek Supabase Auth, lalu jalankan ulang |
| Banyak `Pengukuran tanpa anak` | Referensi anak di CSV tidak cocok | Cek NIK/nama/tanggal lahir atau tambahkan `child_id` |
| `measure_date` tidak sesuai | Timestamp tidak berzona WITA | Kirim timestamp dengan offset atau tanggal `YYYY-MM-DD` |
| Laporan tidak muncul | `REPORT_DIR` tidak bisa ditulis | Periksa izin folder atau set path lain |

## Test

`npm test` menjalankan 17 test Node tanpa Supabase:

- Import parent, anak verified, measurement migration.
- Idempotensi dua kali run.
- Dry-run tidak menulis.
- Duplikat pengukuran memilih yang terbaru.
- Fallback `measure_date` dari `created_at`.
- Tanggal tanpa jam ditafsirkan sebagai tengah malam WITA.
- Pencocokan parent lewat NIK lebih dulu daripada email.
- Baris anak dan pengukuran invalid tidak menggagalkan batch.
- Pengukuran orphan.
- Email turunan dan pencocokan pengukuran.
- Nilai opsional di luar rentang.
- Laporan tidak memuat NIK/email lengkap dan tidak memakai password default.
- Kegagalan tulis kritis menghasilkan exit code 1.
- Production live diblokir tanpa konfirmasi; production dry-run diizinkan.
- Util tanggal WITA dan validasi.
