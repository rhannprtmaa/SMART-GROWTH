# Handoff Progress — Smart Growth / Innovillage 6th

**Tanggal:** 7 Desember 2026
**Commit terakhir sebelum handoff UI/UX:** `9d3d2d4 docs: record activation verification commit hash`
**Working tree:** bersih, kecuali `.idea/deploymentTargetSelector.xml` (perubahan IDE lokal, sengaja tidak di-commit)

Dokumen ini merangkum status pekerjaan agar agent atau pengembang berikutnya dapat
melanjutkan tanpa membaca seluruh riwayat percakapan.

## 1. Identitas proyek

| Item | Nilai |
|---|---|
| Application ID | `id.co.mondo.ukhuwah` |
| Namespace | `id.co.raihan.smartgrowth` |
| Platform | Android Kotlin + Jetpack Compose, Supabase |
| Web admin | Ada, tetapi source tidak ada di repo |
| Staging | `pghgmwprzlqmtfysoomf` (Tokyo) |
| Production | `zkxrfgbospnavtodhsjv` |
| Timezone DB production | `Asia/Makassar` (WITA) |

## 2. Status ringkas

| Area | Status |
|---|---|
| Migrasi DB production | ✅ 9/9 diterapkan dan tercatat |
| Koreksi identitas production | ✅ 8 koreksi diterapkan |
| Import data lama | ✅ Selesai, idempotent |
| Backup & uji restore | ✅ Pre-migrasi, pre-import, pasca-import |
| Verifikasi production | ✅ 32/32 PASS |
| Dokumentasi | ✅ Diperbarui dan di-commit |
| Handoff UI/UX | ✅ Siap di `docs/HANDOFF-UIUX.md` |
| Fitur Ubah Password | ✅ Selesai; layar wajib ganti password aktif |
| Aktivasi 23 parent baru | ✅ Password bersama + flag wajib ganti terpasang |
| Audit 23 auth tanpa profil | ✅ Laporan tersedia, penghapusan menunggu keputusan |
| Distribusi kredensial parent | ⚠️ Belum — lembar distribusi siap di `reports/` |
| Rotasi password DB | ✅ Selesai dan terverifikasi |
| QA & rilis Android | ⏳ Belum |
| Backlog eksternal | ⏳ Tertahan |

## 3. Riwayat pekerjaan

### 3.1 Staging dan pembersihan data

- Sembilan migrasi disiapkan:
  - `202611300001_harden_users`
  - `202611300002_posyandu_dates`
  - `202611300003_attendance_items`
  - `202611300004_children_validation`
  - `202611300005_measurements_metadata`
  - `202611300006_indexes_timezone`
  - `202611300007_rls`
  - `202611300008_rpc_attendance`
  - `202611300009_rpc_measurement`
- Staging remote di-reset dan diimpor ulang dari nol:
  - **126 parent, 131 anak, 826 pengukuran**
  - 37 smoke test PASS, 5 web contract PASS
  - Import kedua: 0 data baru
- Roster dibersihkan dengan perubahan eksplisit:
  - 4 NIK parent 15 digit diperbaiki menjadi 16 digit
  - 1 NIK anak 10 digit dikosongkan
  - 1 NIK parent duplikat dipisah
  - 2 tanggal lahir mustahil dikoreksi
  - 1 nama placeholder diganti
  - 1 nama parent diseragamkan
  - 1 baris anak duplikat dihapus
- Excel pengukuran direkonsiliasi:
  - Cakupan **Januari–November 2025**
  - Lembar `DESEMBER` 2024 sengaja **tidak** diimpor
  - 22 pasangan manual nama anak+parent ditambahkan
  - 36 baris Excel di luar roster didokumentasikan, tidak diimpor
  - Baris 5, 19, dan 130 ditahan menunggu konfirmasi pemilik data

### 3.2 Preflight dan backup production

- Backup pre-migrasi: `production-pre-migration-20261206150514`
- Backup pre-DDL: `production-pre-ddl-20261206152421`
- Backup pre-import: `production-pre-import-20261206152642`
- Backup pre-import live: `production-pre-import-live-20261206235920`
- Backup pasca-import: `production-post-import-20261207000417`
- Semua backup berada di `supabase/backups/` (gitignored) dengan manifest SHA-256.
- Backup pre-migrasi dan pre-import diuji restore ke PostgreSQL 17.11 lokal.
- Backup pasca-import juga lulus uji restore: **129 users, 135 anak, 832 pengukuran**.
- Preflight merge production:
  - 23 parent baru, 103 dilewati
  - 26 anak baru, 104 dilewati, 1 review (RIMA)
  - 826 pengukuran baru
  - 0 konflik manual

### 3.3 Migrasi production (6 Desember 2026)

- Sembilan migrasi diterapkan dan tercatat **9/9** di `supabase_migrations.schema_migrations`.
- 109 anak lama menjadi `verified` dengan catatan `migrasi`.
- 6 pengukuran lama tetap utuh dengan `source = 'migration'`.
- Delapan koreksi identitas diterapkan:
  - 4 NIK parent menjadi 16 digit
  - Tanggal lahir anak 398
  - Nama anak 219 dan 303
  - NIK anak 264 dikosongkan
- Verifikasi read-only production PASS.

### 3.4 Import live (7 Desember 2026)

- Run pertama:
  - **23 parent dibuat**, 103 dilewati
  - **26 anak dibuat**, 104 dilewati, 1 review
  - **826 pengukuran dibuat**, 0 gagal
- Run kedua:
  - **0 parent, 0 anak, 0 pengukuran baru**
  - 826 pengukuran sudah ada
  - Membuktikan idempotensi
- Baris RIMA dilewati karena NIK anak sudah dipakai anak 284.
- SQL pasca-import memindahkan anak 284 ke keluarga `rinaldi.irmawati@bontoulu.com`.
- Anak AQILA tetap di parent lama; pemisahan keluarga benar.
- Verifikasi pasca-import **32/32 PASS**:
  - 129 users, 152 auth users, 135 anak, 832 pengukuran
  - 0 duplikat, 0 orphan, 0 `measure_date` null
  - Semua anak `verified`
  - 109 catatan `migrasi`, 26 catatan `import`
  - RLS 5 tabel, 21 policy, 14 RPC
  - Timezone WITA
  - Tidak ada data Posyandu/kehadiran di production (belum dipakai)

### 3.5 Dokumentasi dan commit

Diperbarui:
- `docs/CHANGELOG.md`
- `docs/SCHEMA.md`
- `docs/TASK-BREAKDOWN.md`
- `import_database/README.md`
- `supabase/README.md`
- `import_database/.env.example`
- `import_database/.gitignore`
- `import_database/import.js`
- `import_database/package.json` + lock
- `import_database/scripts/` (14 file baru)

Commit `0e5caab` berisi 24 file, 6.019 insertions, 55 deletions.
17 test Node PASS.

### 3.6 Ubah password dan aktivasi akun (7 Desember 2026)

- Menu **Profile > Ubah Password** yang sebelumnya kosong sekarang berfungsi.
- `AuthService.changePassword()` memverifikasi password saat ini lewat
  sign-in ulang, lalu memanggil `auth.updateUser { password }`.
- Validasi di `PasswordRules`: password saat ini wajib, password baru minimal
  8 karakter, harus berbeda dari password lama, dan konfirmasi harus sama.
- Layar baru `ChangePasswordScreen` terhubung ke route `change-password`;
  setelah berhasil kembali ke Profile dan menampilkan toast.
- `.\gradlew.bat :app:testDebugUnitTest` dan `:app:assembleDebug` lulus.
- `PasswordRulesTest` mencakup 7 kasus validasi.
- Audit auth tanpa profil dijalankan: 23 akun, terdiri dari 14
  `@example.com` (0 login) dan 9 `@gmail.com` (4 pernah login). Laporan
  tersamarkan di `reports/orphan-auth-*.md`; belum ada yang dihapus.
- `scripts/activate_parents.js` membuat password sementara untuk **23 parent
  baru**, 0 gagal, dan menulis kredensial ke
  `reports/parent-activation-*-credentials.csv` (gitignored). Marker
  `*-applied.json` mencegah reset ulang tanpa `--force`.
- Password sementara **tidak** dicetak ke console, laporan, atau commit.
- Rotasi password database production selesai lewat Dashboard; `SUPABASE_DB_URL`
  di `.env.production` dan `.env.local` sudah memakai password baru 19 karakter
  dan lolos verifikasi koneksi.
- `check_production_credentials.js` diperbarui ke angka pasca-import
  **129 users / 135 anak / 832 pengukuran / 9 migrasi** dan lulus semua.

### 3.7 Wajib ganti password saat login pertama (7 Desember 2026)

- Metadata auth `must_change_password` menjadi penanda akun yang masih memakai
  password sementara.
- `activate_parents.js` mendapat mode `--shared`: satu password sementara dari
  `PARENT_SHARED_TEMP_PASSWORD` di `.env.production` (gitignored), dipasang
  bersama `user_metadata.must_change_password = true` untuk 23 parent baru
  saat aktivasi dijalankan.
- Script tetap default dry-run, memerlukan `--confirm`, dan marker lama
  membuat `--force` diperlukan agar 23 akun tidak terlewat.
- Laporan mode bersama menulis lembar distribusi 23 baris dan file password
  terpisah di `reports/` yang gitignored; password tidak pernah dicetak ke
  console.
- Aplikasi membaca flag lewat `AuthMetadata.isPasswordChangeRequired()`.
  Setelah login atau pemulihan sesi, `AuthViewModel` mengekspos
  `mustChangePassword`; `UkhuwahApp` mengarahkan ke route
  `force-change-password`.
- `ChangePasswordScreen(isForced = true)` menyembunyikan tombol back,
  memblokir back sistem, dan setelah berhasil langsung membuka home sesuai
  role. Request perubahan password sekaligus mengirim
  `must_change_password = false`.
- Unit test `AuthMetadataTest` mencakup flag true, false, metadata tanpa flag,
  dan metadata null. Build debug dan unit test dijalankan ulang setelah
  perubahan.
- Aktivasi live dijalankan 7 Desember 2026: **23/23 berhasil, 0 gagal**.
  Verifikasi read-only: 23 target, 23 flag `must_change_password=true`,
  0 pernah login, dan 0 flag di luar target. `verify_production_state.js`
  tetap 32/32 PASS; `check_production_credentials.js` 8/8 PASS.
- Laporan aktivasi:
  `reports/parent-activation-20261207054805.md`, lembar distribusi
  `reports/parent-activation-20261207054805-distribution.csv`, dan file
  password bersama `reports/parent-activation-20261207054805-shared-password.txt`
  (gitignored).

## 4. State production saat ini

| Metrik | Nilai |
|---|---:|
| `public.users` | 129 |
| `auth.users` | 152 |
| Auth tanpa profil | 23 |
| Parent baru diaktivasi | 23 (satu password sementara bersama) |
| Flag `must_change_password` | 23 |
| Parent baru pernah login | 0 |
| `children` | 135 |
| Anak `verified` | 135 |
| Catatan `migrasi` | 109 |
| Catatan `import` | 26 |
| `measurements` | 832 |
| Duplikat pengukuran | 0 |
| Pengukuran orphan | 0 |
| Anak tanpa parent | 0 |
| Migrasi tercatat | 9 |
| `posyandu_dates` | 0 |
| `attendance_items` | 0 |

## 5. Artefak penting

### Laporan

- `import_database/reports/preflight-production-20261207-075912.md`
- `import_database/reports/import-20261207-075958-live.md`
- `import_database/reports/import-20261207-080226-live.md`
- `import_database/reports/production-state-post-20261207001130.md`
- `import_database/reports/backup-restore-20261207000554.md`
- `import_database/reports/production-password-rotation-20261207000527.md` (FAIL)
- `import_database/reports/production-migration-20261206152619.md` (PASS)
- `import_database/reports/orphan-auth-20261207004717.md`
- `import_database/reports/parent-activation-20261207004728.md` (dry-run)
- `import_database/reports/parent-activation-20261207004802.md` (live)
- `import_database/reports/parent-activation-20261207053919.md` (dry-run mode bersama)
- `import_database/reports/parent-activation-20261207054805.md` (live mode bersama)
- `import_database/reports/parent-activation-20261207054805-distribution.csv`
- `import_database/reports/parent-activation-20261207054805-shared-password.txt`
  (password bersama, gitignored, jangan dibuka di chat)
- `import_database/reports/parent-activation-verify-20261207054942.md`
- `import_database/reports/parent-activation-20261207004755-credentials.csv`
  (password acak lama yang sudah tidak berlaku, gitignored)

### Script

- `scripts/preflight_production.js` — simulasi merge production, otoritatif
- `scripts/check_production_credentials.js` — validasi key/URL/Auth/REST/count
- `scripts/activate_parents.js` — password sementara parent; default dry-run,
  mode `--shared` untuk satu password bersama + flag wajib ganti password
- `scripts/verify_parent_activation.js` — verifikasi read-only jumlah target,
  flag wajib ganti password, dan status pernah login
- `scripts/audit_orphan_auth.js` — audit auth tanpa profil, read-only
- `scripts/apply_production_migrations.js`
- `scripts/backup_production.js`
- `scripts/verify_backup_local.js`
- `scripts/verify_production_state.js`
- `scripts/reconcile_production.js`
- `scripts/diagnose_production.js`
- `scripts/inspect_reconciliation.js`
- `scripts/clean_roster.py`
- `scripts/export_measurements.py`
- `scripts/db_query.js`
- `scripts/sql/reset_staging.sql`, `verify_staging.sql`

### Data

- `import_database/data/import-data-byname.production.csv` — roster production dengan override email parent
- `import_database/data/measurements.csv` — 826 pengukuran
- Semua `data/`, `reports/`, `backups/`, `.env`, `.env.production` **gitignored**.

## 6. Keputusan penting

- CSV roster adalah sumber identitas; Excel hanya riwayat pengukuran.
- Jangan ganti roster secara menyeluruh.
- Production harus **merge idempotent**, bukan reset.
- Jangan jalankan ulang `schema.sql`.
- Service role key hanya di env gitignored; staging key tidak boleh jadi fallback untuk production.
- `import.js --dry-run` memakai `MemoryStore` kosong sehingga angka merge menyesatkan; gunakan `preflight_production.js`.
- Empat `invalidRows` preflight adalah catatan email duplikat, bukan kegagalan.
- 64 nama parent berbeda memang diharapkan.
- Ubah password memerlukan password saat ini dan minimal 8 karakter; ini
  jalur pengganti reset email untuk 122 akun ber-email placeholder.
- Password sementara hanya boleh berada di `reports/` yang gitignored;
  `--force` hanya dipakai jika memang ingin mereset ulang akun.
- Aktivasi parent memakai satu password sementara bersama plus flag
  `must_change_password`; password pilihan user disimpan hanya di
  `.env.production` gitignored dan tidak ditampilkan di chat/log.
- 23 auth tanpa profil belum dihapus. Akun `@example.com` kemungkinan uji,
  tetapi 9 akun `@gmail.com` perlu keputusan pemilik.
- Tiga NIK anak lama masih tidak valid dan tidak diperbaiki import:
  - `Anak Pertama` 14 digit
  - `Anak 1` 6 digit
  - `Kiki` 12 digit

## 7. Belum selesai / blocker

1. **Distribusi kredensial 23 parent baru**
   - Aktivasi selesai 7 Desember 2026: 23/23 berflag
     `must_change_password=true`, 0 pernah login.
   - Lembar distribusi:
     `import_database/reports/parent-activation-20261207054805-distribution.csv`.
   - Password bersama:
     `import_database/reports/parent-activation-20261207054805-shared-password.txt`
     (gitignored).
   - Pasang APK terbaru yang memuat layar wajib ganti password sebelum
     kredensial dibagikan.
   - Semua 23 memakai email turunan `@bontoulu.com`; link reset/undangan
     lewat email **tidak akan terkirim**.
   - Login via username tetap bisa karena aplikasi otomatis menambahkan
     `@bontoulu.com`.
   - Kader membagikan username dan satu password sementara; aplikasi langsung
     memaksa parent membuat password baru saat login pertama.
   - Hapus file kredensial setelah distribusi selesai. Total 122 dari 129 user
     memakai email placeholder, jadi reset mandiri hanya tersedia lewat menu
     Ubah Password setelah login.

2. **Keputusan 23 auth user tanpa profil**
   - Audit selesai: 14 `@example.com` (0 login) dan 9 `@gmail.com`
     (4 pernah login).
   - Jangan hapus sebelum pemilik data memutuskan; akun Gmail yang pernah
     login bisa milik pengguna nyata.
   - Laporan: `import_database/reports/orphan-auth-20261207004717.md`.

3. **QA dan rilis Android**
   - AC-01..AC-27 belum dijalankan penuh.
   - Screenshot before/after belum dibuat; emulator `medium_phone` masih mati.
   - `versionCode`/`versionName` belum dinaikkan.
   - Release build bertanda tangan belum dibuat.
   - Runbook kader dan kontak bantuan belum final.

4. **Backlog eksternal**
   - `BL-01` RLS tabel resep masih terbuka sebelum rilis publik.
   - `BL-02` verifikasi register/update backend tertahan karena source backend tidak ada.
   - `DB-10` acceptance dashboard/ekspor web tertahan karena source web admin tidak ada.

5. **Baris data tertunda**
   - Excel baris 5, 19, 130 menunggu konfirmasi pemilik.
   - Lembar `DESEMBER` 2024 belum diimpor.

## 8. Rekomendasi urutan berikutnya

1. **Distribusi dan uji akun**
   - Pasang APK terbaru yang memuat layar wajib ganti password.
   - Bagikan username dan satu password sementara lewat kader/WhatsApp.
   - Minta parent login; aplikasi langsung membuka layar buat password baru.
   - Verifikasi tidak ada akun yang gagal login; hapus file kredensial setelah
     distribusi.
   - Putuskan 23 auth tanpa profil bersama pemilik data.

2. **Uji lapangan**
   - Satu Posyandu: login parent, daftar hadir, validasi anak, ukur, lihat riwayat.
   - Ambil screenshot before/after.

3. **Persiapan rilis**
   - Jalankan release checklist.
   - Naikkan versi, build signed release, finalkan runbook dan kontak.

4. **Backlog eksternal**
   - BL-01 sebelum publik.
   - BL-02 dan DB-10 setelah source tersedia.

## 9. Catatan untuk agent berikutnya

- Baca dulu: `import_database/README.md`, `supabase/README.md`, `docs/SCHEMA.md`, `docs/TASK-BREAKDOWN.md`, `docs/CHANGELOG.md`.
- Untuk pekerjaan UI/UX, mulai dari `docs/HANDOFF-UIUX.md` dan `docs/UI-GUIDELINES.md`.
- Jangan pernah menampilkan service role key atau password DB.
- Jangan memakai key staging untuk production.
- Jangan menjalankan `schema.sql`.
- Untuk estimasi merge production, gunakan `preflight_production.js`, bukan `import.js --dry-run`.
- Test: `cd import_database && npm test`.
- Verifikasi: `node scripts/verify_production_state.js --post-import`.
- Cek kredensial: `node scripts/check_production_credentials.js`.
- Aktivasi parent: sudah dijalankan 7 Desember 2026 mode bersama. Verifikasi:
  `node scripts/verify_parent_activation.js --expect-total=23 --expect-flagged=23 --expect-flagged-outside=0`.
- Audit auth tanpa profil: `node scripts/audit_orphan_auth.js`.
- Backup dan report bersifat gitignored; jangan commit.
- `.idea/deploymentTargetSelector.xml` adalah perubahan lokal yang tidak terkait.
