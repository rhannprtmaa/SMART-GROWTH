# Import Data Lama

Script ini mengimpor akun orang tua, data anak, dan riwayat pengukuran lama ke
Supabase. Script ini **bukan** aplikasi Android dan hanya boleh dijalankan dari
komputer lokal dengan service role key.

Status: IMP-01 sampai IMP-05 sudah lulus di staging remote dan production.
Production menerima sembilan migrasi dan koreksi identitas pada 6 Desember
2026, lalu import live pada 7 Desember 2026: 23 parent baru, 26 anak baru,
826 pengukuran, 0 gagal. Run kedua membuat 0 data baru. Total production:
129 users, 135 anak, 832 pengukuran. Backup pre-import dan pasca-import sudah
diuji restore. Password database production masih perlu direset lewat
Supabase Dashboard; `ALTER ROLE` via SQL ditolak.

## Peringatan keamanan

- `SUPABASE_SERVICE_ROLE_KEY` hanya boleh ada di `import_database/.env` atau
  `import_database/.env.production` lokal. Keduanya sudah di-ignore dan tidak
  boleh di-commit.
- Jangan pernah menaruh service role key di aplikasi Android atau web.
- Script tidak memakai password default dan tidak mencatat password di log.
- Akun baru dibuat dengan password acak. Reset password sebelum akun dipakai
  (IMP-11/IMP-12).
- Laporan import menyamarkan NIK, email, nama, dan nomor telepon, tetapi tetap
  dianggap data sensitif. Folder `reports/` di-ignore.
- Import production diblokir kecuali target `production` dan
  `CONFIRM_PRODUCTION_IMPORT=YES`. Jalankan staging terlebih dahulu.
- Kredensial production dipisahkan di `.env.production`. Script menolak target
  production jika file itu belum ada.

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

# 1. Dry run staging: tidak menulis apa pun
npm run import:dry

# 2. Baca laporan di reports/
# 3. Import live staging setelah laporan dry run disetujui
npm run import

# Production memakai file kredensial terpisah:
#   Copy-Item .env.example .env.production
#   # isi kredensial production dan CONFIRM_PRODUCTION_IMPORT=YES
# Perkiraan merge production dibaca dari snapshot live:
node scripts/preflight_production.js --csv data/import-data-byname.production.csv
# Import live (hanya setelah preflight dan backup disetujui):
node import.js --target production
# Jalankan lagi untuk membuktikan idempotensi production:
node import.js --target production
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

### 3. Pembersihan roster

Roster `data/import-data-byname.csv` adalah sumber identitas anak. Sebelum
ekspor, jalankan pembersihan berbasis bukti:

```powershell
python scripts/clean_roster.py          # pratinjau + laporan
python scripts/clean_roster.py --apply  # backup lalu ganti roster
```

Skrip hanya menerapkan perubahan yang sudah dikonfirmasi: perbaikan NIK 15
digit, pengosongan NIK anak yang tidak dapat dipulihkan, pemisahan NIK orang
tua yang dipakai dua rumah tangga, penyeragaman nama orang tua, koreksi dua
tanggal lahir yang mustahil terhadap tanggal pengukuran, penggantian nama
placeholder, dan penghapusan satu baris anak duplikat. File asli disimpan
sebagai `import-data-byname.csv.bak-*`; laporan tersamarkan ditulis ke
`reports/roster-cleanup-*.md`.

### 4. Ekspor riwayat dari Excel Posyandu

`scripts/export_measurements.py` menghasilkan `data/measurements.csv` dari
workbook `data/source/posyandubontoulu2025.xlsx`. Skrip mencocokkan anak lewat
NIK anak, lalu nama + tanggal lahir; hanya anak yang ada di roster yang
diekspor. `MANUAL_MATCHES` menangani pasangan yang nama anak+orang tuanya sama
tetapi tanggal lahir/ejaannya berbeda. Koreksi otomatis terbatas pada
kesalahan satuan/kolom yang jelas (mis. gram vs kg atau BB/TB tertukar).
Pengukuran yang jatuh sebelum tanggal lahir tidak diekspor. Nilai meragukan
dibiarkan dan dicatat di `reports/excel-reconciliation-*.md`.

```powershell
python scripts/export_measurements.py
npm run import:dry
```

Hasil roster bersih 4 Desember 2026: 131 anak, 126 orang tua, 826 pengukuran
untuk 108 anak. Periksa ringkasan, bagian "Pengukuran sebelum tanggal lahir",
dan "Nilai di luar rentang" pada laporan sebelum menjalankan import live.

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

Untuk staging remote tanpa `psql` global, gunakan runner Node yang membaca
`SUPABASE_DB_URL` dari `.env`:

```powershell
node scripts/db_query.js --file scripts/sql/verify_staging.sql
node scripts/db_query.js "select count(*) from public.measurements;"
```

`scripts/sql/reset_staging.sql` mengosongkan data import dan akun auth staging
agar bisa diimpor ulang dari nol. **Jangan jalankan terhadap production.**
Jalankan hanya dengan `--write`:

```powershell
node scripts/db_query.js --write --file scripts/sql/reset_staging.sql
```

Query manual:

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
2. **Staging**: jalankan `python scripts/clean_roster.py` (pratinjau), lalu
   `python scripts/export_measurements.py`; isi `.env` staging dan jalankan
   `npm run import:dry`, review laporan.
3. **Staging live**: jika identitas orang tua/anak berubah, reset data staging
   dengan `node scripts/db_query.js --write --file scripts/sql/reset_staging.sql`
   lebih dulu. Jalankan `npm run import`, lalu jalankan lagi untuk membuktikan
   tidak ada duplikat. Bandingkan jumlah data dengan sumber dan jalankan
   `scripts/sql/verify_staging.sql`.
4. **Perbaiki anomali** di CSV atau mapping, lalu ulangi dry-run/live staging.
5. **Production dry-run**: isi `.env.production` dengan kredensial production,
   lalu jalankan preflight yang membaca snapshot production:

   ```powershell
   node scripts/preflight_production.js --csv data/import-data-byname.production.csv
   ```

   Preflight memakai logika importer yang sama, tetapi mengisi `MemoryStore`
   dari data production sehingga angka dibuat/dilewati adalah perkiraan merge
   yang sebenarnya. **Jangan** memakai `node import.js --target production
   --dry-run` untuk memperkirakan merge production: mode itu memakai
   `MemoryStore` kosong dan akan melaporkan seluruh roster sebagai data baru.
6. **Production live**: pastikan backup production sudah dibuat dan
   `CONFIRM_PRODUCTION_IMPORT=YES` ada di `.env.production`, lalu jalankan
   `node import.js --target production`. Script hanya memuat
   `.env.production` untuk target production; key staging di `.env` tidak
   dipakai sebagai fallback.
7. **Verifikasi** dengan query di atas. Pastikan tidak ada anak tanpa orang tua,
   pengukuran orphan, atau duplikat tanggal. Untuk production, jalankan
   `node scripts/verify_production_state.js --post-import`.
8. **Aktivasi akun hasil import** sebelum uji lapangan. Akun dengan email
   turunan `@bontoulu.com` tidak bisa memakai reset password lewat email.
   Isi `PARENT_SHARED_TEMP_PASSWORD` di `.env.production`, lalu jalankan
   `node scripts/activate_parents.js --shared --force` untuk pratinjau dan
   `node scripts/activate_parents.js --shared --confirm --force` untuk
   memasang satu password sementara bersama plus metadata wajib ganti
   password. Pastikan APK dengan layar wajib ganti password sudah terpasang
   sebelum kredensial dibagikan. Kredensial ditulis ke `reports/`
   (gitignored); bagikan lewat kader/WhatsApp. Reset password database
   production lewat Supabase Dashboard; `ALTER ROLE` langsung ditolak
   Supabase hosted.
9. **Rollback**: restore backup production. Import hanya menambah baris, tetapi
   penghapusan manual sebagian berisiko karena melibatkan `auth.users`,
   `users`, `children`, dan `measurements`. Restore backup adalah cara yang
   paling aman.

## Aktivasi akun parent dan audit auth

### Audit auth tanpa profil

```powershell
node scripts/audit_orphan_auth.js
```

Script ini hanya membaca `auth.users` yang tidak punya profil `public.users`.
Laporan di `reports/orphan-auth-*.md` menyamarkan email, memuat domain,
tanggal dibuat, login terakhir, dan status banned. Jangan menghapus akun
sebelum pemilik data memutuskan; akun `@example.com` yang tidak pernah login
kemungkinan akun uji, sedangkan akun `@gmail.com` yang pernah login bisa milik
pengguna nyata.

### Password sementara parent

```powershell
# Mode password bersama (disarankan): satu password untuk 23 parent baru
# Isi PARENT_SHARED_TEMP_PASSWORD di .env.production sebelum --confirm.
node scripts/activate_parents.js --shared --force          # pratinjau
node scripts/activate_parents.js --shared --confirm --force # terapkan

# Mode password acak per akun (perilaku lama)
node scripts/activate_parents.js                # pratinjau
node scripts/activate_parents.js --confirm      # terapkan
```

Default target adalah profil parent yang dibuat sejak `2026-12-06`, memakai
email `@bontoulu.com`, dan belum pernah login. Opsi `--since=YYYY-MM-DD`
mengubah batas tanggal.

Mode `--shared` membaca `PARENT_SHARED_TEMP_PASSWORD` dari environment atau
`.env.production`. Password minimal 8 karakter, tanpa spasi, dan hanya ditulis
ke `reports/` yang gitignored. Setiap akun juga mendapat metadata
`must_change_password=true`, sehingga aplikasi memaksa parent membuat password
baru saat login pertama. Marker lama dari aktivasi password acak membuat
`--force` diperlukan agar 23 akun tidak dilewati.

Hasil:

- `reports/parent-activation-*-preview.csv` — nama, username, jumlah anak.
- `reports/parent-activation-*-shared-password.txt` — satu password sementara
  dalam teks biasa; gitignored, jangan commit atau kirim ke grup umum.
- `reports/parent-activation-*-distribution.csv` — lembar distribusi 23 baris
  berisi nama, username, jumlah anak, dan status.
- `reports/parent-activation-*-applied.json` — marker ID yang sudah diaktivasi.
- Mode acak lama tetap menulis `reports/parent-activation-*-credentials.csv`.

Menjalankan ulang tanpa `--force` tidak mereset akun yang sudah tercatat di
marker. `--force` membuat password baru dan harus dipakai dengan hati-hati.
Hapus file kredensial setelah distribusi selesai.

Verifikasi setelah aktivasi (read-only):

```powershell
# Segera setelah aktivasi: 23 target, 23 berflag, belum ada yang login.
node scripts/verify_parent_activation.js --expect-total=23 --expect-flagged=23 --expect-logged-in=0 --expect-flagged-outside=0

# Setelah distribusi: pantau jumlah yang sudah pernah login tanpa ekspektasi tetap.
node scripts/verify_parent_activation.js
```

Laporan verifikasi ditulis ke `reports/parent-activation-verify-*.md`.

## Batasan

- Tidak ada transaksi lintas tabel. Jika proses berhenti di tengah, jalankan
  ulang; kunci idempotensi akan menautkan data yang sudah ada.
- Akun auth yang sudah dibuat tidak dihapus otomatis jika pembuatan profil
  gagal. Run berikutnya akan menautkan profil ke akun auth tersebut.
- Mode `invite` hanya cocok jika CSV berisi email asli. Email turunan
  `@bontoulu.com` tidak bisa menerima undangan.
- Data antropometri di `children` tidak disalin ke `measurements`.
- Import tidak membuat riwayat kehadiran atau tanggal posyandu.
- Dua anak nyata di Excel (baris 5 dan 19) belum ada di roster sehingga tidak
  diimpor; penambahannya menunggu konfirmasi pemilik data. Baris 130 juga
  dilewati karena nama anak dan nama orang tua saling bertentangan.
- Lembar `DESEMBER` (riwayat Desember 2024) belum diimpor; fokus import saat
  ini Januari–November 2025.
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
