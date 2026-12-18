# Changelog

Semua perubahan penting pada aplikasi Smart Growth dicatat di dokumen ini.
Format mengikuti [Keep a Changelog](https://keepachangelog.com/id/1.1.0/)
dan versi mengikuti [Semantic Versioning](https://semver.org/lang/id/).
Tanggal rilis memakai zona waktu WITA (`Asia/Makassar`).

Bagian `Unreleased` berisi perubahan yang sudah ada di branch pengembangan
tetapi belum dirilis ke Play Store.

## [Unreleased]

### Ditambahkan

- Avatar balita: `ChildAvatar` menampilkan template chibi lokal berdasarkan jenis
  kelamin (`L` laki-laki, `P` perempuan, fallback netral) di kartu anak beranda
  (`CardChild`), header `ProfileChildrenScreen`, riwayat pertumbuhan
  (`HistoryCard`), dan kartu anak di detail profil orang tua / form tambah
  pengukuran (`CardListChild`). `ListMeasure` dan `ListChild` ikut membawa
  `gender` (read-only, tanpa perubahan DB).
- Avatar Parent: `ProfileScreen` menyediakan **12 preset avatar chibi**
  (Ayah, Ibu, Netral, Ibu Hijab, Hijab Krem, Ayah Peci, Ayah Kacamata, Ibu
  Kuncir, Ibu Kacamata, Ayah Kumis, Nenek, Kakek) dalam dialog grid
  **Pilih Foto Profil**. Pilihan disimpan lokal per akun di perangkat
  (`ProfileAvatarStore`, SharedPreferences), bukan diunggah ke Storage/DB.
- Perbaikan placeholder abu-abu kosong: daftar Orang Tua (`ParentCard`) dan
  header detail Profile Orang Tua (`ProfileParentScreen`) kini menampilkan
  avatar chibi default deterministik (`defaultParentAvatar`) agar tidak blank
  di perangkat Kader.
- Header beranda Parent: tombol kanan samping notifikasi kini menampilkan
  avatar preset Parent (chibi) dan membuka layar Profile, menggantikan
  lingkaran abu-abu kosong.
- Form ukur anak: label lingkar kepala dan lengan diseragamkan menjadi
  `LK (cm)` dan `LiLA (cm)` agar dua field sejajar/simetris; label
  `TextFieldCustom` dibatasi satu baris dengan elipsis sebagai pengaman.
- Redesign grafik pertumbuhan bergaya **Buku Posyandu Modern**: chip
  indikator **BB/TB, BB/U, TB/U, LK/U** dengan **TB/U sebagai pilihan
  awal**, kartu grafik putih, riwayat seluruh pengukuran sebagai garis dan
  titik, titik terbaru diperbesar, serta legenda yang selalu terlihat.
  Grafik TB/U menampilkan pita zona Normal, Pendek, Sangat Pendek, dan
  Tinggi dengan garis batas `-3`, `-2`, dan `+3 SD` yang lebih tegas.
- Kartu status pertumbuhan memakai container warna lembut, teks gelap,
  dan aksi **Lihat rekomendasi gizi**.
- Mapper `GrowthChartMapper` untuk memetakan riwayat pengukuran ke titik
  grafik per indikator, termasuk BB/TB yang memakai tinggi badan sebagai
  sumbu-x.
- Test unit `GrowthChartMapperTest` (6 test) untuk urutan riwayat, fallback
  pengukuran terbaru, penyaringan nilai/usia tidak valid, pemetaan BB/TB,
  dedupe usia, dan titik terbaru kosong. Test `CalculateAgeInMonthsTest`
  (4 test) mengunci usia pecahan untuk posisi riwayat grafik. Test
  `GrowthStatusTest` (4 test) memastikan kartu status BB/TB netral,
  indikator stunting pada kategori HAZ, dan BB/U/LK/U tetap "Belum
  didukung". Test `ChildPickerTest` (7 test) mengunci pengelompokan anak per
  orang tua, pencarian nama anak/orang tua, daftar datar Parent, dan fallback
  tanpa nama orang tua. Total unit test menjadi 95/95 lulus di 15 suite.
- Test instrumented `GrowthChartSwitchTest` (2 test) untuk berpindah chip
  grafik pertumbuhan berulang kali, baik dengan titik data lengkap maupun
  tanpa titik data, agar regresi crash/OOM tidak terulang. Total test
  instrumented menjadi 40 test.
- Modul Posyandu Android untuk Parent: daftar hadir, pilih maksimal tiga
  anak, daftar ulang tanpa duplikat, pembatalan sebelum diukur, dan tombol
  Lihat Hasil.
- Layar kerja Kader: tanggal dan status Posyandu, ringkasan Terdaftar /
  Belum diukur / Sudah diukur / Dibatalkan, pencarian, filter status
  pengukuran, dan daftar yang dikelompokkan per orang tua.
- Menu **Daftar Profil Anak** untuk melihat seluruh profil anak, mencari
  nama anak/orang tua, memfilter status validasi, dan membuka form tambah
  profil anak. Validasi identitas tidak lagi dilakukan dari Daftar Hadir.
- Aksi Kader untuk membuka, menutup, membuka kembali, dan mengubah tanggal
  Posyandu sesuai aturan satu tanggal aktif.
- Dialog verifikasi identitas anak dari Daftar Profil Anak, termasuk koreksi
  data, verifikasi, dan penolakan dengan catatan. Setelah berhasil, kader
  kembali ke daftar dan dapat melanjutkan pengukuran dari Daftar Hadir.
- Form pengukuran manual BB, TB, LK, dan LILA yang hanya dibuka dari entri
  daftar hadir. Tidak ada input tanggal atau pencarian anak di form.
- Mode koreksi pengukuran: menyimpan ulang pada tanggal yang sama
  memperbarui baris yang sama, bukan membuat pengukuran baru.
- Alur walk-in untuk anak yang datang tanpa terdaftar, dengan pembuatan
  entri daftar hadir terlebih dahulu.
- Banner tanggal Posyandu aktif di Home Parent dan Home Kader.
- Route baru `attendance_parent`, `attendance_kader`, `children_kader`,
  `walk_in/{date}`, dan `measure_attendance/{date}/{childId}` beserta guard
  role.
- Util `WitaDate` untuk seluruh keputusan tanggal bisnis agar tidak
  bergantung pada zona waktu perangkat.
- Test Compose instrumented untuk alur Parent (empty state, dua anak, submit
  ulang, batal, lihat hasil), Kader (buka/tutup tanggal, aksi menuju Daftar
  Profil Anak, ukur, walk-in, koreksi), form ukur, dan kartu walk-in. Seluruh
  test berjalan di emulator API 36 tanpa memanggil Supabase live.
- Validasi NIK 16 digit angka bila diisi, dengan pesan error yang konsisten
  pada registrasi, profil orang tua, tambah/ubah anak, dan validasi kader.
  NIK anak tetap boleh kosong untuk anak yang belum memiliki NIK.
- Test unit `NikRulesTest` untuk NIK kosong, tepat 16 digit, panjang salah,
  dan karakter non-angka.
- Test Compose `ValidateChildDialogTest` untuk NIK kosong, NIK valid, dan
  NIK tidak valid yang menampilkan error tanpa memanggil verifikasi.
- Layar **Ubah Password** untuk pengguna yang sudah login: verifikasi password
  saat ini, password baru minimal 8 karakter, konfirmasi, dan pesan error yang
  jelas. Menu yang sebelumnya kosong di Profile sekarang berfungsi.
  Fitur ini memungkinkan akun dengan email placeholder `@bontoulu.com`
  mengganti password tanpa bergantung pada email reset.
- Test unit `PasswordRulesTest` untuk password kosong, terlalu pendek, sama
  dengan password lama, konfirmasi berbeda, dan kombinasi valid.
- Login pertama dengan password sementara sekarang wajib mengganti password.
  Flag `must_change_password` dibaca dari metadata auth; aplikasi membuka
  layar aktivasi tanpa tombol back dan menghapus flag setelah password baru
  tersimpan. Test unit `AuthMetadataTest` mencakup pembacaan flag.

### Diubah

- Aksi tengah bottom bar Kader sekarang membuka Daftar Hadir Posyandu,
  bukan layar ukur lama `update-children`.
- Menu Parent dan Kader mendapat item Daftar Hadir Posyandu.
- Parent yang menambah anak otomatis memakai akun yang sedang masuk dan
  tidak perlu memilih dirinya sendiri.
- Anak baru dari Parent tersimpan dengan status `pending`.
- Identitas anak berstatus `verified` terkunci untuk Parent; perubahan
  hanya dapat dilakukan Kader.
- Anak berstatus `rejected` dapat diperbaiki dan dikirim ulang sebagai
  `pending`.
- Query anak, statistik, dan riwayat untuk Parent dibatasi ke anak milik
  akun tersebut.
- Data lahir pada form tambah anak diberi label terpisah agar tidak
  dianggap sebagai pengukuran Posyandu.
- Kartu status indikator **BB/TB** kini netral: menampilkan pesan bahwa
  perhitungan WHZ (BB/TB) numerik belum tersedia dan mengarahkan pengguna
  ke TB/U untuk status stunting, bukan label "Sangat Kurus/Kurus/Normal/
  Gemuk". Grafik kurva WHO BB/TB tetap ditampilkan sebagai referensi.
- Kartu status TB/U kini menampilkan indikator bahasa awam di atas nilai
  HAZ: "Terindikasi stunting berat", "Terindikasi stunting", atau
  "Tidak terindikasi stunting (tinggi)". Nilai HAZ dan kategori Permenkes
  tetap ditampilkan agar informasi tetap transparan dan bukan diagnosis
  medis final.
- Pemilih profil anak di Statistik Pertumbuhan dan Riwayat Pertumbuhan kini
  langsung menampilkan daftar anak tanpa membuka ikon pencarian lebih dulu.
  Mode Kader/Admin mengelompokkan anak dengan header nama orang tua dan
  mencari nama anak/orang tua; mode Parent menampilkan daftar anak miliknya
  sendiri (tanpa header orang tua) dengan pencarian nama anak. Daftar
  mengisi sisa layar sampai bawah selama belum ada anak dipilih sehingga
  tidak terpotong. Setelah anak dipilih, pemilih menyusut menjadi bar ringkas
  berisi nama anak dan tombol "Ganti" agar grafik/riwayat mendapat ruang
  penuh; tombol "Ganti" membuka kembali daftar penuh. Teks tengah "Silahkan
  pilih Profile Anak" dihapus. Data orang tua diambil dari relasi `users`
  pada query anak.

### Diperbaiki

- Tombol pencarian pada `AppTopBar` sekarang benar-benar membuka mode
  pencarian, dan tombol bookmark memanggil aksi bookmark sendiri.
- Menu Perjalanan Pertumbuhan membuka layar riwayat pertumbuhan, bukan
  layar statistik yang sama dengan menu Statistik Pertumbuhan.
- Log debug tidak lagi mencetak password, access token, NIK, email, atau
  data pribadi lain saat login, registrasi, dan pengambilan data pengguna.
- Navigasi kembali dari layar hasil pengukuran yang dibuka dari daftar
  hadir.
- Navigasi walk-in menuju form pengukuran agar tidak kembali ke layar
  walk-in.
- Penanganan nilai opsional saat memperbarui profil anak.
- Layar riwayat dan detail tidak lagi bergantung pada daftar anak global
  untuk akun Parent.
- Tombol "Buka Kembali" memakai tanggal yang sedang ditampilkan sehingga
  tetap berfungsi saat tanggal terakhir sudah ditutup.
- Form ukur menonaktifkan input dan tombol simpan sampai pemeriksaan
  pengukuran lama selesai, agar koreksi tidak menimpa data sebelum terlihat.
- Crash/OOM saat berpindah chip indikator grafik pertumbuhan (terutama saat
  indikator belum memiliki titik data): `pointSpacing` grafik tidak lagi
  `0.dp` sehingga `xSpacing` Vico selalu positif, jumlah seri model dan
  `lineProvider` selalu selaras, dan animasi diff antar-indikator
  dinonaktifkan agar perpindahan chip langsung dan ringan.
- Pesan kegagalan fitur Rekomendasi AI diubah menjadi
  "Rekomendasi AI belum terhubung. Coba lagi nanti." agar tidak disalahartikan
  sebagai kegagalan data pengukuran atau HAZ.
- Kartu Resep MPASI dan layar Detail Resep tidak lagi menampilkan kotak
  placeholder/gambar tetap: foto dimuat dari `recipes.image_url` melalui
  Coil, dengan fallback foto lokal `bubur` saat URL kosong atau gagal dimuat.
- UI Notifikasi dirapikan mengikuti palet proyek: latar `PageBackground`,
  header bagian memakai `SurfaceVariant` + `Primary`, item berbentuk kartu
  putih berborder dengan indikator status semantik
  (`SuccessContainer/Success`, `ErrorContainer/ErrorRed`,
  `WarningContainer/Warning`), serta label "Notifikasi", "Hari Ini", dan
  "Kemarin".
- Token tipografi global `Type.kt` diperbaiki: `lineHeight` sebelumnya 14 sp
  (lebih kecil dari `fontSize`) untuk `titleLarge`, `titleMedium`,
  `titleSmall`, `bodyLarge`, `bodyMedium`, dan `bodySmall`. Kini proporsional
  (28/22/20 sp), sehingga judul multi-baris seperti judul Detail Resep
  ("Bubur Kanji Rumbi Ayam dan Udang") serta heading/teks rekomendasi gizi
  ("Hasil Analisis Gizi") tidak lagi saling dempet. Nilai angka 32 sp di
  `StatItemCard` dan `DetailItemCard` diberi `lineHeight` eksplisit.
- Tampilan layar Detail Resep diselaraskan dengan style proyek: latar
  `PageBackground`, foto resep dalam kartu bersudut `Radius.Card`, chip
  usia `SurfaceVariant`, bagian Bahan/Bumbu/Cara Membuat/Buah/Kandungan
  Gizi dalam kartu `SectionCard` putih berborder, langkah memasak bernomor,
  tabel gizi zebra bertoken tema, state loading/error dengan tombol
  "Coba Lagi", serta section kosong disembunyikan. Label top bar menjadi
  "Detail Resep" dan dialog panduan MPASI memakai `HorizontalDivider`.

### Import data lama

- Script `import_database/import.js` ditulis ulang menjadi CLI dengan modul
  `lib/`: pembacaan CSV, validasi, laporan, dan store Supabase/in-memory.
- Import mencakup akun auth, `users`, `children`, dan `measurements` dengan
  kunci idempotensi email/NIK orang tua, NIK atau orang tua + nama + tanggal
  lahir anak, serta anak + `measure_date` untuk pengukuran.
- Anak hasil import disimpan `verified` dengan catatan `import`; pengukuran
  lama memakai `source = 'migration'`, `measured_by = null`, dan tanggal WITA.
- `measure_date` diambil dari kolom tanggal pengukuran atau `created_at` bila
  kolom tanggal tidak tersedia.
- Duplikat pengukuran pada tanggal yang sama memilih baris terbaru dan
  mencatat baris yang dilewati.
- Baris invalid, anak tanpa orang tua, pengukuran tanpa anak, NIK duplikat,
  dan nilai antropometri ekstrem masuk laporan review tanpa menghentikan batch.
- Akun baru memakai password acak dari Supabase Auth Admin API atau mode
  undangan; tidak ada password default dan password tidak ditulis ke log.
- Laporan JSON/Markdown menyamarkan NIK, email, nama, dan telepon.
- Import production diblokir tanpa `CONFIRM_PRODUCTION_IMPORT=YES`; dry-run
  production tetap diizinkan. Kredensial production dipisahkan di
  `.env.production` dan dipilih lewat `node import.js --target production`.
  Target production hanya memuat `.env.production`; key/URL staging di `.env`
  tidak dipakai sebagai fallback.
- `scripts/preflight_production.js` membaca snapshot production dan
  mensimulasikan merge dengan logika importer yang sama, sehingga angka
  dibuat/dilewati sebelum import sesuai kondisi live. `import.js --dry-run`
  tetap memakai `MemoryStore` kosong dan tidak dipakai untuk memperkirakan
  merge production.
- `scripts/backup_production.js`, `scripts/verify_backup_local.js`,
  `scripts/check_production_credentials.js`, dan
  `scripts/verify_production_state.js` mendukung backup, uji restore,
  pemeriksaan kredensial, serta verifikasi pre/post-import tanpa mencetak
  rahasia atau PII.
- `scripts/audit_orphan_auth.js` melaporkan akun `auth.users` tanpa profil
  dengan email tersamarkan; 23 akun lama teridentifikasi (14 `@example.com`,
  9 `@gmail.com`, 4 pernah login) dan belum dihapus.
- `scripts/activate_parents.js` membuat password sementara untuk 23 parent
  hasil import yang memakai email `@bontoulu.com`. Password hanya ditulis ke
  `reports/` (gitignored), marker mencegah reset ulang, dan menu Ubah Password
  di aplikasi dipakai untuk mengganti password setelah login pertama. Mode
  `--shared` memakai satu password dari `PARENT_SHARED_TEMP_PASSWORD`,
  memasang metadata `must_change_password=true`, dan menghasilkan lembar
  distribusi 23 baris tanpa mencetak password ke console. Aktivasi live
  7 Desember 2026 berhasil 23/23; verifikasi menunjukkan 23 flag aktif,
  0 login, dan 0 flag di luar target.
- `scripts/verify_parent_activation.js` memeriksa secara read-only jumlah
  target, akun berflag `must_change_password`, status pernah login, dan akun
  berflag di luar target, lalu menulis laporan tersamarkan ke `reports/`.
- Production `zkxrfgbospnavtodhsjv` menerima 9/9 migrasi dan 8 koreksi
  identitas pada 6 Desember 2026. Backup pre-migrasi dan pre-import diuji
  restore. Import live pada 7 Desember 2026 membuat 23 parent, 26 anak, dan
  826 pengukuran, 0 gagal; run kedua membuat 0 data baru. Total production:
  129 users, 135 anak `verified`, 832 pengukuran. Anak RIMA 284 dipindahkan
  ke keluarga `rinaldi.irmawati@bontoulu.com`. Verifikasi pasca-import
  32/32 PASS dan backup pasca-import lulus restore.
- `import_database/README.md` memuat mapping CSV, perintah dry-run/live,
  query verifikasi, runbook staging/production, peringatan preflight
  production, dan rollback.
- 17 test Node lokal mencakup dry-run, idempotensi, dedupe pengukuran,
  fallback tanggal, isolasi baris invalid, masking laporan, dan exit code.
- Ekspor riwayat pengukuran dari workbook Posyandu
  (`scripts/export_measurements.py`) mencocokkan NIK/nama+tanggal lahir,
  menambahkan 22 pasangan manual nama anak+orang tua saat tanggal lahir atau
  ejaan berbeda, mengoreksi satuan atau kolom yang jelas tertukar, dan
  menghasilkan laporan rekonsiliasi tersamarkan.
- `scripts/clean_roster.py` membersihkan roster dengan perubahan eksplisit:
  empat NIK orang tua 15 digit diperbaiki, satu NIK anak 10 digit dikosongkan,
  satu NIK orang tua duplikat dipisah, dua tanggal lahir mustahil dikoreksi,
  satu nama placeholder diganti, satu nama orang tua diseragamkan, dan satu
  baris anak duplikat dihapus. Semua perubahan masuk laporan tersamarkan.
- `scripts/db_query.js` dan SQL reset/verifikasi dipakai untuk mengulang import
  staging dari nol dan memeriksa integritas tanpa `psql` global.
- Staging remote `pghgmwprzlqmtfysoomf` lulus 37 smoke test, 5 web contract,
  dan import live dua kali setelah reset: 126 parent, 131 anak, 826 pengukuran,
  0 duplikat, 0 orphan, 0 nilai di luar rentang. Tujuh item review NIK roster
  sudah diselesaikan; 36 baris Excel di luar roster didokumentasikan.

### Database

- Migrasi DB-01 sampai DB-09: tabel `posyandu_dates` dan
  `attendance_items`, kolom validasi anak, metadata pengukuran, index,
  constraint, zona waktu WITA, RLS, RPC, dan seed data.
- DB-10: dokumentasi kontrak data web dan test kompatibilitas pengukuran.
- RPC tanggal dan daftar hadir untuk Kader serta Parent.
- RPC `verify_child`, `reject_child`, `add_walk_in`, dan `save_measurement`
  dengan validasi status anak, tanggal, dan transaksi daftar hadir.
- Grant tulis langsung pada `measurements` dipertahankan untuk kompatibilitas
  dashboard web lama; Android tetap memakai RPC.
- Pengukuran lama tetap tersedia sebagai riwayat dengan `source = 'migration'`.
- Migrasi production diterapkan 6 Desember 2026 dan tercatat 9/9 di
  `supabase_migrations.schema_migrations`; 109 anak lama menjadi `verified`
  dengan catatan `migrasi`, 6 pengukuran lama tetap utuh, dan RLS/RPC aktif.

### Dokumen

- `docs/SCHEMA.md` — skema aktual dan catatan migrasi.
- `docs/WEB-CONTRACT.md` — kontrak data untuk dashboard dan ekspor web.
- `docs/UI-GUIDELINES.md` — token, komponen, route, dan pola layar Posyandu.
- `docs/HANDOFF-UIUX.md` — pintu masuk pekerjaan UI/UX untuk agent berikutnya:
  kondisi production, riwayat pekerjaan, batasan keras, peta kode UI, utang UI
  terukur, prioritas fase, dan definition of done.
- `docs/ui-baseline/README.md` — struktur, aturan, dan perintah pengambilan
  screenshot before/after.
- `docs/PRD.md` — Q-06 disinkronkan dengan keputusan histori + backfill
  baseline: baseline `children` diisi dari pengukuran terbaru bila kosong,
  tetapi baseline anak tidak dibuat menjadi pengukuran baru. Q-07 diperjelas
  menjadi NIK 16 digit bila diisi dan NIK anak boleh kosong.
- `docs/CHANGELOG.md` — catatan perubahan ini.

### Diketahui belum selesai

- Import data asli sudah lulus di staging remote dan production. Import
  production selesai 7 Desember 2026; lihat ringkasan di bagian Import data
  lama.
- Password database production sudah dirotasi dan diverifikasi pada
  7 Desember 2026; nilai baru hanya tersimpan di `.env.production` dan
  `.env.local` yang gitignored.
- Verifikasi dashboard dan ekspor web belum dapat diselesaikan penuh karena
  source web admin tidak tersedia di repository ini.
- Perangkat/IoT dan mode offline ditunda ke fase 2.
- RLS tabel resep masih ditunda sebagai `BL-01`.
- Uji UI Compose sudah berjalan di emulator Android (API 30 dan API 36,
  40 test); baseline screenshot before/after belum dibuat.

## Riwayat rilis sebelumnya

Rilis `1.2` dan versi sebelumnya belum memiliki catatan changelog terpisah.
Entri akan ditambahkan saat rilis berikutnya disiapkan.
