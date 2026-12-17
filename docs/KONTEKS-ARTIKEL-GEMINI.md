# KONTEKS RESMI SISTEM SMART GROWTH & PANDUAN PENYUSUNAN ARTIKEL (UNTUK GEMINI)

Gunakan dokumen ini sebagai **satu-satunya sumber kebenaran teknis (*source of truth*)** untuk menyusun, merevisi, dan melengkapi artikel ilmiah saya agar **100% sesuai dengan sistem aplikasi Smart Growth yang benar-benar saya bangun**, siap dipertanggungjawabkan ke penguji, dan memenuhi pedoman **Jurnal Algoritma (SINTA 3)**.

---

## 0. ATURAN KETAT UNTUK GEMINI (WAJIB DIIKUTI)

1. **DILARANG mengarang fitur yang tidak ada di kode.**
   - Jangan mengklaim aplikasi Android sudah terintegrasi sensor/alat ukur IoT aktif. (Kenyataannya: baru tabel `measurements` yang menyiapkan kolom `source` dan `device_id` untuk kesiapan integrasi perangkat di masa mendatang).
   - Jangan mengklaim aplikasi memakai **WebSockets / Supabase Realtime** (`realtime-kt`). Aplikasi berkomunikasi melalui **HTTP RESTful API (PostgREST)**, Auth, Storage, dan Edge Functions.
   - Jangan menyebut **Kotlin Native** atau **XML Layout**. Aplikasi dibangun dengan **Kotlin untuk Android** dan **Jetpack Compose (Material 3)**.
   - Jangan mengklaim nilai Z-Score disimpan ke tabel database. Nilai **HAZ (TB/U)** dihitung **secara lokal (*on-the-fly*) di aplikasi** saat data statistik ditampilkan.
   - Jangan mengklaim aplikasi sudah menghitung Z-Score numerik untuk **BB/U (WAZ)** atau **BB/TB (WHZ)**. Saat ini Z-Score numerik WHO metode LMS diterapkan khusus untuk **TB/U (HAZ)** sebagai fokus deteksi dini risiko stunting.
   - Jangan mengklaim AI menghitung Z-Score atau mendiagnosis stunting. Layanan AI eksternal hanyalah fitur pendukung opsional untuk rekomendasi gizi (saat ini endpoint eksternal masih tidak stabil 500/503) dan **tidak terlibat sama sekali** dalam perhitungan WHO Z-Score.
2. **DILARANG mengarang referensi, penulis, jurnal, atau nomor DOI.** Jika menyarankan tambahan referensi, cantumkan hanya saran kata kunci pencarian atau beri penanda `[PERLU VERIFIKASI PENULIS]` jika DOI tidak dapat diverifikasi langsung.
3. **Untuk data yang belum tersedia** (misalnya tangkapan layar aplikasi terbaru atau tabel hasil *Black-Box Testing* / *UAT* dari pengguna), sisipkan penanda jelas `[SISIPKAN GAMBAR / DATA UJI PENULIS]` — **jangan membuat angka kuesioner/UAT fiktif**.
4. **Gunakan Bahasa Indonesia ilmiah baku**, kalimat lugas, konsisten dengan istilah pada kode dan standar **Permenkes No. 2 Tahun 2020** serta **WHO Child Growth Standards 2006**.

---

## 1. IDENTITAS ARTIKEL & PEDOMAN TARGET JURNAL

- **Judul Artikel:** Perancangan Sistem Monitoring Tumbuh Kembang Bayi dan Balita Berbasis Mobile Menggunakan WHO Z-Score pada Posyandu Desa untuk Deteksi Dini Risiko Stunting
- **Penulis:**
  1. Laode Raihan Pratama¹* (Penulis korespondensi — email: `[ISI EMAIL PENULIS]`)
  2. Irawati²
  3. A Ulfah Tenripada Syahar³
- **Afiliasi:** Program Studi Teknik Informatika, Fakultas Ilmu Komputer, Universitas Muslim Indonesia, Makassar, Indonesia
- **Lokasi Studi Kasus:** Posyandu Dusun Bontoulu, Kabupaten Maros, Sulawesi Selatan
- **Target Jurnal:** **Jurnal Algoritma** — Institut Teknologi Garut (Terakreditasi **SINTA 3**, `https://jurnal.itg.ac.id/index.php/algoritma`)
- **Syarat Teknis Wajib Jurnal Algoritma:**
  - Format: Microsoft Word (`.doc`/`.docx`) mengikuti Template Jurnal Algoritma, ukuran kertas A4, font **Times New Roman**, spasi tunggal, rata kiri-kanan (*justified*).
  - **Panjang naskah:** minimal **6 halaman**, maksimal **12 halaman** termasuk seluruh gambar, diagram, tabel, dan daftar pustaka.
  - **Abstrak:** paragraf tunggal, **100–300 kata**, mencakup latar belakang, metode, dan hasil utama, **tanpa sitasi**.
  - **Kata kunci:** maksimal 7 kata/frasa, **diurutkan alfabet**, dipisahkan titik koma (`;`), contoh: `Aplikasi Mobile; Deteksi Dini; Posyandu; Stunting; WHO Z-Score.`
  - **Struktur wajib:**
    1. Pendahuluan (latar belakang, kajian literatur singkat, celah penelitian/alasan, tujuan)
    2. Metode Penelitian (analisis, perancangan, algoritma, arsitektur, pengujian)
    3. Hasil dan Pembahasan
    4. Kesimpulan
    - Ucapan Terima Kasih
    - Referensi
  - **Referensi:**
    - Minimal **15 referensi**, gaya sitasi **IEEE** (disarankan dikelola dengan Mendeley).
    - Minimal **80%** dari artikel jurnal bereputasi ber-**DOI** terbitan **5 tahun terakhir** (2021–2026).
    - Maksimal **20%** dari sumber non-jurnal (buku, standar WHO, regulasi Kemenkes seperti Permenkes No. 2 Tahun 2020).

---

## 2. GAMBARAN UMUM & ARSITEKTUR AKTUAL APLIKASI SMART GROWTH

### 2.1 Identitas & Stack Teknis Aplikasi Android (`app/build.gradle.kts`)
- **Nama Aplikasi:** Smart Growth (`versionName = "1.2"`, `versionCode = 3`)
- **Namespace / Application ID:** `id.co.raihan.smartgrowth` / `id.co.mondo.ukhuwah`
- **Target Platform:** Android (`minSdk = 26` / Android 8.0 Oreo, `compileSdk = 36`, `targetSdk = 36`)
- **Bahasa & UI:** **Kotlin** (JVM 11) + **Jetpack Compose** (Material 3) — antarmuka 100% deklaratif, **tidak ada file layout XML** dan **bukan Kotlin Native**.
- **Pola Arsitektur:** **MVVM (*Model–View–ViewModel*)** dengan pemisahan lapisan:
  - `ui/screen` & `ui/components`: antarmuka Compose (Login, Home Kader, Home Orang Tua, Kehadiran & Penjadwalan Posyandu, Pendaftaran & Verifikasi Anak, Input Pengukuran, Riwayat Pengukuran, Statistik & Grafik Pertumbuhan, Edukasi/Resep MPASI, Profil).
  - `ui/viewmodel`: `AuthViewModel`, `UserViewModel`, `ChildViewModel`, `PosyanduViewModel`, `MeasurementViewModel`, `HealthViewModel` menggunakan Kotlin Coroutines & `StateFlow<UiState<T>>`.
  - `data/health`: lapisan domain perhitungan **WHO Z-Score (HAZ)** (`WhoHazLms.kt`, `WhoZScore.kt`).
  - `data/supabase`: klien layanan backend (`AuthService`, `UserService`, `ChildService`, `PosyanduService`, `HealthService`).
  - `data/retrofit`: klien HTTP opsional (`AiApiService`, `ApiConfig`) untuk fitur tambahan rekomendasi gizi AI.
  - `data/utils`: aturan validasi & utilitas (usia bulan penuh pada tanggal pengukuran `calculateAgeFromBirthToMeasure`, usia pecahan untuk posisi grafik `calculateAgeInMonths`, zona waktu WITA `WitaDate`, aturan NIK 16 digit `NikRules`, aturan sandi `PasswordRules`, aturan sesi Posyandu `PosyanduRules`).
- **Pemuatan Gambar:** Coil Compose (`coil-compose`) memuat foto resep MPASI dari kolom `recipes.image_url` (Supabase Storage) pada kartu daftar dan layar detail resep, dengan fallback foto lokal `bubur` saat URL kosong atau gagal dimuat.
- **Visualisasi Grafik:** Pustaka **Vico Compose M3** (`LineChartItem.kt`, `GrowthChartMapper.kt`, `ProvideChart.kt`) menampilkan 4 indikator pertumbuhan dengan chip **BB/TB, BB/U, TB/U, LK/U** dan **TB/U sebagai pilihan awal**. Seluruh indikator tetap menampilkan 7 garis standar WHO (`-3 SD`, `-2 SD`, `-1 SD`, `Median`, `+1 SD`, `+2 SD`, `+3 SD`):
  1. `BB / TB` (Berat Badan menurut Tinggi Badan)
  2. `BB / Usia` (Berat Badan menurut Umur)
  3. `TB / Usia` (Tinggi/Panjang Badan menurut Umur — **terintegrasi perhitungan numerik HAZ WHO Z-Score**)
  4. `LK / Usia` (Lingkar Kepala menurut Umur)

  Grafik TB/U menambahkan pita zona **Normal**, **Pendek**, **Sangat Pendek**, dan **Tinggi**; garis batas `-3`, `-2`, dan `+3 SD` ditebalkan. Grafik menampilkan **seluruh riwayat pengukuran** anak sebagai garis dan titik, dengan titik terbaru diperbesar. Indikator BB/U, LK/U, dan BB/TB tetap memakai kurva referensi netral tanpa klaim status WAZ/WHZ. Kartu status BB/TB juga netral: menyatakan bahwa perhitungan WHZ (BB/TB) numerik belum tersedia dan mengarahkan pengguna ke TB/U untuk status stunting, bukan label "Kurus/Gemuk". Kartu status TB/U menampilkan indikator bahasa awam di atas nilai HAZ: "Terindikasi stunting berat", "Terindikasi stunting", atau "Tidak terindikasi stunting (tinggi)", sementara nilai HAZ dan kategori Permenkes tetap ditampilkan. Legenda kurva referensi WHO dan penanda data anak selalu terlihat.

  Pemilih profil anak di layar Statistik Pertumbuhan dan Riwayat Pertumbuhan memakai komponen `SelectChildren`: mode Kader/Admin langsung menampilkan daftar anak yang dikelompokkan dengan header nama orang tua dan pencarian nama anak/orang tua; mode Parent menampilkan daftar anak milik akun sendiri (tanpa kelompok orang tua, query dibatasi `users_id`) dengan pencarian nama anak. Keduanya bukan dropdown. Selama belum ada anak dipilih, daftar mengisi sisa layar sampai bawah; setelah anak dipilih, pemilih menyusut menjadi bar ringkas berisi nama anak dan tombol "Ganti" yang membuka kembali daftar penuh, sehingga grafik/riwayat mendapat ruang penuh.

  Layar Notifikasi memakai palet proyek: latar `PageBackground`, header bagian `SurfaceVariant`/`Primary`, kartu putih berborder dengan indikator status semantik (`SuccessContainer`, `ErrorContainer`, `WarningContainer`), serta label "Hari Ini" dan "Kemarin".

  Layar Detail Resep memakai latar `PageBackground`, top bar "Detail Resep", hero foto resep (Coil + fallback `bubur`), judul resep dengan chip usia `SurfaceVariant`, serta kartu `SectionCard` putih berborder untuk Bahan, Bumbu, Cara Membuat (langkah bernomor), Buah, dan Kandungan Gizi per Porsi; section kosong disembunyikan dan state loading/error menampilkan umpan balik yang jelas.

### 2.2 Backend, Komunikasi Data, & Keamanan (Supabase Cloud)
- **Platform Backend:** **Supabase Cloud** berbasis **PostgreSQL**.
- **Modul Supabase Kotlin SDK (BOM `3.3.0`):**
  - `postgrest-kt`: operasi CRUD & pemanggilan RPC melalui **HTTP RESTful API** berformat JSON.
  - `auth-kt`: autentikasi pengguna berbasis email/kata sandi dan manajemen sesi token JWT.
  - `storage-kt`: penyimpanan berkas media (mis. gambar artikel/resep).
  - `functions-kt`: pemanggilan **Supabase Edge Functions** (contoh: `create-parent` untuk pembuatan akun orang tua oleh kader tanpa menimpa sesi login kader).
  - *(Tidak menggunakan `realtime-kt` / WebSockets).*
- **Isolasi Hak Akses (RBAC + RLS):**
  - Diterapkan ganda pada **navigasi aplikasi** (`UkhuwahApp.kt`) dan **Row Level Security (RLS)** aktif di seluruh tabel inti PostgreSQL (`users`, `children`, `measurements`).
  - **Peran `Admin` (Kader Posyandu):**
    - Login dan mengelola profil kader.
    - Membuka sesi tanggal Posyandu (`posyandu_dates`), mengelola daftar hadir & *walk-in* (`attendance_items`).
    - Mendaftarkan akun orang tua (via Edge Function `create-parent`) dan biodata anak baru.
    - Memverifikasi / menyetujui / menolak pendaftaran anak yang diajukan orang tua (`validation_status`: `pending` → `verified` / `rejected`) melalui menu **Daftar Profil Anak**.
    - **Daftar Hadir Posyandu** hanya dipakai untuk pendaftaran kehadiran, walk-in, dan pengukuran; validasi identitas anak tidak dilakukan dari daftar hadir.
    - Menginput dan memperbarui pengukuran antropometri berkala (berat badan, tinggi/panjang badan, lingkar kepala, lingkar lengan atas).
    - Melihat riwayat pengukuran, grafik pertumbuhan, dan hasil skrining **WHO Z-Score (HAZ)** seluruh anak terdaftar.
  - **Peran `Parent` (Orang Tua):**
    - Login menggunakan akun yang terikat ke `auth.uid()`.
    - Mengajukan penambahan data anak sendiri (masuk status `pending` untuk diverifikasi kader; setelah `verified`, identitas anak terkunci dari edit orang tua).
    - Mengakses data anak dan riwayat pengukuran **khusus milik sendiri** (`users_id = auth.uid()`).
    - Memantau grafik pertumbuhan dan kartu status **WHO Z-Score (HAZ)** anak.
    - Melihat informasi jadwal/kehadiran posyandu serta katalog panduan dan resep MPASI.

---

## 3. SKEMA BASIS DATA AKTUAL (POSTGRESQL SUPABASE)

Database produksi saat ini memiliki **13 tabel publik**, dengan **3 tabel inti pemantauan tumbuh kembang** yang membentuk relasi satu-ke-banyak (*one-to-many*) berjenjang:
`users (1) ──── (N) children (1) ──── (N) measurements`

Skala data aktual pada lingkungan produksi Posyandu Dusun Bontoulu (data agregat, tanpa data pribadi):
- **129 akun profil (`users`):** 2 Kader (`Admin`) dan 127 Orang Tua (`Parent`)
- **135 data bayi/balita (`children`)**
- **832 catatan pengukuran antropometri (`measurements`)**

Tabel pendukung lainnya:
- Operasional Posyandu: `posyandu_dates`, `attendance_items`
- Status khusus anak: `child_moved`, `child_deceased`
- Edukasi & MPASI: `recipes`, `recipe_ingredients`, `recipe_nutritions`, `recipe_spice`, `recipe_steps`, `fruits`

### 3.1 Kamus Data 3 Tabel Inti (Sesuai Skema PostgreSQL Aktual)

#### A. Tabel `users` (Profil Kader & Orang Tua)
| Kolom | Tipe Data | Batasan / Default | Keterangan |
|---|---|---|---|
| `id_users` | `UUID` | Primary Key, Foreign Key → `auth.users(id)`, `NOT NULL`, Default `auth.uid()` | Identitas unik pengguna terikat akun autentikasi |
| `name` | `TEXT` | Nullable | Nama lengkap kader atau orang tua |
| `nik` | `TEXT` | Nullable | Nomor Induk Kependudukan |
| `phone` | `TEXT` | Nullable | Nomor telepon |
| `address` | `TEXT` | Nullable | Alamat domisili |
| `role` | `user_role` (ENUM: `'Admin'`, `'Parent'`) | Default `'Parent'` | Peran pengguna untuk RBAC dan RLS |
| `email` | `TEXT` | Nullable | Alamat email akun |
| `father_name` | `TEXT` | Nullable | Nama ayah |
| `kk` | `TEXT` | Nullable | Nomor Kartu Keluarga |
| `status_user` | `status` (ENUM: `'Aktif'`, `'Tidak Aktif'`) | Default `'Aktif'` | Status keaktifan akun |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL`, Default `now()` | Waktu pembuatan profil |

#### B. Tabel `children` (Biodata Bayi dan Balita)
| Kolom | Tipe Data | Batasan / Default | Keterangan |
|---|---|---|---|
| `id` | `INTEGER` (Identity) | Primary Key, `NOT NULL` | Identitas unik anak |
| `users_id` | `UUID` | Foreign Key → `users(id_users)`, `NOT NULL` | Relasi ke akun orang tua |
| `name` | `TEXT` | Nullable | Nama lengkap anak |
| `nik` | `TEXT` | Nullable *(validasi 16 digit di aplikasi; tanpa constraint `UNIQUE` di DB)* | NIK anak (opsional bila belum terbit) |
| `gender` | `gender` (ENUM: `'L'`, `'P'`) | Nullable | Jenis kelamin (`L` = Laki-laki, `P` = Perempuan) |
| `birth` | `DATE` | Nullable | Tanggal lahir (`YYYY-MM-DD`) |
| `heightCm` | `DOUBLE PRECISION` | Nullable | Panjang/tinggi badan awal/lahir (cm) |
| `weightKg` | `DOUBLE PRECISION` | Nullable | Berat badan awal/lahir (kg) |
| `headCm` | `DOUBLE PRECISION` | Nullable | Lingkar kepala awal (cm) |
| `armCm` | `DOUBLE PRECISION` | Nullable | Lingkar lengan atas awal (cm) |
| `child_no` | `SMALLINT` | Nullable | Urutan anak ke- |
| `status` | `status_child` (ENUM: `'Aktif'`, `'Pindah'`, `'Meninggal'`, `'Tidak Aktif'`) | Default `'Aktif'` | Status kepesertaan anak di posyandu |
| `validation_status` | `TEXT` | `NOT NULL`, `CHECK ('pending','verified','rejected')`, Default `'pending'` | Status verifikasi identitas anak oleh kader |
| `verified_by` | `UUID` | Foreign Key → `users(id_users)` | ID kader yang memverifikasi |
| `verified_at` | `TIMESTAMPTZ` | Nullable | Waktu verifikasi |
| `verification_note` | `TEXT` | Nullable | Catatan verifikasi/penolakan |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL`, Default `now()` | Waktu pendaftaran |

#### C. Tabel `measurements` (Riwayat Pengukuran Antropometri Berkala)
| Kolom | Tipe Data | Batasan / Default | Keterangan |
|---|---|---|---|
| `id` | `INTEGER` (Identity) | Primary Key, `NOT NULL` | Identitas unik transaksi pengukuran |
| `children_id` | `INTEGER` | Foreign Key → `children(id)` | Relasi menuju entitas anak |
| `measure_date` | `DATE` | `NOT NULL`, Default tanggal WITA (`Asia/Makassar`), `UNIQUE(children_id, measure_date)` | Tanggal pengukuran (mencegah duplikat di hari yang sama) |
| `measured_at` | `DATE` | Nullable *(disinkronkan otomatis oleh trigger `sync_measurement_dates` dengan `measure_date`)* | Kolom tanggal pengukuran untuk kompatibilitas klien |
| `heightCm` | `DOUBLE PRECISION` | Nullable | Hasil ukur panjang/tinggi badan (cm) |
| `weightKg` | `DOUBLE PRECISION` | Nullable | Hasil ukur berat badan (kg) |
| `headCm` | `DOUBLE PRECISION` | Nullable | Hasil ukur lingkar kepala (cm) |
| `armCm` | `DOUBLE PRECISION` | Nullable | Hasil ukur lingkar lengan atas / LILA (cm) |
| `source` | `TEXT` | `NOT NULL`, `CHECK ('manual','device','migration')`, Default `'manual'` | Sumber data pengukuran (siap untuk pengembangan perangkat IoT) |
| `device_id` | `TEXT` | Nullable | Identitas perangkat ukur (untuk integrasi alat di masa depan) |
| `measured_by` | `UUID` | Foreign Key → `users(id_users)` | ID kader penginput |
| `updated_by` | `UUID` | Foreign Key → `users(id_users)` | ID pengguna pengubah terakhir |
| `updated_at` | `TIMESTAMPTZ` | Nullable | Waktu perubahan terakhir |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL`, Default `now()` | Waktu pembuatan catatan |

> **Catatan penting untuk artikel:** Tabel `measurements` **tidak menyimpan kolom Z-Score**. Nilai HAZ dihitung secara lokal dan deterministik di aplikasi saat data anak dibuka pada layar Statistik Pertumbuhan.

---

## 4. IMPLEMENTASI INTI: WHO Z-SCORE (HAZ / TB/U) UNTUK DETEKSI DINI STUNTING

### 4.1 Lokasi Kode Sumber (Bisa Ditunjukkan Langsung ke Penguji)
| File | Peran & Isi Utama |
|---|---|
| `app/src/main/java/id/co/raihan/smartgrowth/data/health/WhoHazLms.kt` | Tabel referensi **LMS WHO Child Growth Standards 2006** untuk *length/height-for-age* usia **0–60 bulan** (61 baris laki-laki + 61 baris perempuan = 122 entri) |
| `app/src/main/java/id/co/raihan/smartgrowth/data/health/WhoZScore.kt` | Fungsi inti: `assessHaz(gender, ageMonths, heightCm)` (validasi + orkestrasi), `calculateZScore(heightCm, lms)` (rumus LMS), dan `classifyHaz(zScore)` (klasifikasi Permenkes) |
| `app/src/main/java/id/co/raihan/smartgrowth/ui/components/GrowthStatus.kt` | Konversi hasil `HazClassification` menjadi kartu status (`growthStatusFromHaz`) dengan indikator bahasa awam (mis. "Terindikasi stunting") dan format judul `HAZ -2,34 (Pendek)` + perbaikan ambang `lines[2]` (−1 SD) → `lines[1]` (−2 SD) dan `lines[6]` (+3 SD) |
| `app/src/main/java/id/co/raihan/smartgrowth/ui/components/GrowthStatusCard.kt` | Komponen UI kartu status (terisolasi dari ViewModel, memiliki preview Compose `PreviewHazStatusCard`) |
| `app/src/main/java/id/co/raihan/smartgrowth/ui/screen/detail/StatisticContent.kt` | Chip indikator, kartu grafik putih, ringkasan pengukuran terbaru, dan integrasi `assessHaz()` ketika grafik **TB / Usia** dipilih menggunakan usia saat tanggal pengukuran (`child.ageResult.totalMonths`) |
| `app/src/main/java/id/co/raihan/smartgrowth/ui/screen/detail/GrowthChartMapper.kt` | Pemetaan riwayat pengukuran menjadi titik grafik sesuai indikator (BB/TB memakai tinggi badan sebagai sumbu-x) serta penentuan titik terbaru |
| `app/src/main/java/id/co/raihan/smartgrowth/ui/components/LineChartItem.kt` | Grafik Vico 2.4.0: 7 kurva WHO, pita zona TB/U, riwayat garis + titik, titik terbaru diperbesar, dan legenda |
| `app/src/test/java/id/co/raihan/smartgrowth/ui/screen/detail/GrowthChartMapperTest.kt` | 6 unit test untuk urutan riwayat, fallback pengukuran terbaru, penyaringan nilai tidak valid, pemetaan BB/TB, dedupe usia, dan titik terbaru kosong |
| `app/src/test/java/id/co/raihan/smartgrowth/data/health/WhoZScoreTest.kt` | 14 unit test otomatis JUnit untuk rumus, batas kategori, guard input, kelengkapan tabel, dan validasi silang 7 kurva SD WHO |
| `docs/WHO-ZSCORE.md` | Dokumentasi teknis & daftar Q&A penguji |

### 4.2 Rumus Matematis (Metode LMS WHO 2006)
Masukan algoritma:
1. Jenis kelamin (`L` untuk laki-laki, `P` untuk perempuan).
2. Usia anak dalam **bulan penuh (`0..60`)** dihitung dari tanggal lahir hingga **tanggal pengukuran** (`calculateAgeFromBirthToMeasure(birth, measuredAt)`), sesuai kaidah Permenkes No. 2 Tahun 2020 (mis. 2 bulan 29 hari dihitung 2 bulan).
3. Panjang atau tinggi badan aktual anak dalam cm ($X$).

Rumus Z-Score metode LMS (*Lambda–Mu–Sigma*) standar WHO 2006:
- Untuk $L \neq 0$:
  $$Z = \frac{\left(\frac{X}{M}\right)^L - 1}{L \times S}$$
- Untuk $L = 0$:
  $$Z = \frac{\ln\left(\frac{X}{M}\right)}{S}$$

Keterangan:
- $X$ = panjang atau tinggi badan aktual anak (cm)
- $M$ = nilai median (*Mu*) tinggi badan referensi WHO sesuai jenis kelamin dan usia
- $S$ = koefisien variasi (*Sigma*)
- $L$ = parameter transformasi Box-Cox (*Lambda* / *power*)

Pada indikator *length/height-for-age* WHO 2006, nilai **$L = 1{,}0$** untuk seluruh usia 0–60 bulan, sehingga persamaan di atas secara matematis ekuivalen dengan:
$$Z = \frac{(X / M) - 1}{S}$$

**Aturan transisi tabel *length* vs *height*:**
- Usia **0–24 bulan**: memakai tabel *length-for-age* (panjang badan terlentang).
- Usia **25–60 bulan**: memakai tabel *height-for-age* (tinggi badan berdiri).
- Usia **24 bulan** memakai nilai *length* agar konsisten dengan grafik TB/U yang digunakan aplikasi (median laki-laki 24 bulan = 87,1 cm). Karena aplikasi belum menyimpan posisi pengukuran, selisih standar sekitar 0,7 cm pada titik transisi 24 bulan dicatat sebagai keterbatasan penelitian.

### 4.3 Klasifikasi Status Stunting (Permenkes No. 2 Tahun 2020 — SUDAH SELARAS DENGAN KODE)
Kode `classifyHaz()` di `WhoZScore.kt` dan **Lampiran Permenkes No. 2 Tahun 2020 (hlm. 14)** kini **100% sinkron**:

| Ambang Batas Z-Score (HAZ / TB/U) | Kategori Status Gizi | Kode Enum di Aplikasi |
|---|---|---|
| $Z < -3\text{ SD}$ | Sangat Pendek (*Severely Stunted*) | `HazCategory.SEVERELY_STUNTED` |
| $-3\text{ SD} \le Z < -2\text{ SD}$ | Pendek (*Stunted*) | `HazCategory.STUNTED` |
| $-2\text{ SD} \le Z \le +3\text{ SD}$ | Normal | `HazCategory.NORMAL` |
| $Z > +3\text{ SD}$ | Tinggi | `HazCategory.TALL` |

Ambang utama deteksi dini risiko stunting: **$Z < -2\text{ SD}$** (mencakup kategori *Pendek* dan *Sangat Pendek*).

### 4.4 Mekanisme Penjagaan Data Tidak Valid (*Input Guards*)
Untuk mencegah kesalahan klasifikasi (misalnya data tinggi kosong `0.0` terklasifikasi palsu sebagai *Sangat Pendek*), `assessHaz()` mengembalikan tipe `HazAssessment.Unavailable` pada kondisi berikut:
- Tinggi badan `null`, `<= 0.0`, `NaN`, atau `Infinity` → `"Data tinggi belum tersedia"` (titik tidak diplot pada grafik).
- Usia `< 0` atau `> 60` bulan → `"Di luar cakupan WHO"`.
- Jenis kelamin selain `L` atau `P` → `"Data jenis kelamin tidak valid"`.

### 4.5 Simulasi Perhitungan Manual Dua Sampel (Menggunakan Parameter LMS Aktual `WhoHazLms.kt`)
Menggantikan perhitungan pendekatan `(SIS − SMSA) / SDSA` dan BB/U di draf artikel lama:

| Sampel | Jenis Kelamin | Usia (Bulan) | Tinggi Badan $X$ (cm) | $L$ | $M$ (cm) | $S$ | Nilai HAZ | Kategori |
|---|---|---|---|---|---|---|---|---|
| 1 | Laki-laki (`L`) | 18 | 70,0 | 1,0 | 82,2587 | 0,03279 | **−4,54 SD** | Sangat Pendek (*Severely Stunted*) |
| 2 | Perempuan (`P`) | 31 | 95,0 | 1,0 | 91,4430 | 0,03913 | **+0,99 SD** | Normal |

Langkah perhitungan:
- **Sampel 1:** $Z = \frac{(70{,}0 / 82{,}2587)^{1{,}0} - 1}{1{,}0 \times 0{,}03279} = \frac{0{,}85097 - 1}{0{,}03279} = -4{,}54\text{ SD}$ → **Sangat Pendek**.
- **Sampel 2:** $Z = \frac{(95{,}0 / 91{,}4430)^{1{,}0} - 1}{1{,}0 \times 0{,}03913} = \frac{1{,}03890 - 1}{0{,}03913} = +0{,}99\text{ SD}$ → **Normal**.

---

## 5. HASIL PENGUJIAN & TEMUAN PEMBAHASAN AKTUAL (UNTUK BAB 3)

### 5.1 Hasil Pengujian Unit Otomatis (`./gradlew.bat testDebugUnitTest`)
Total seluruh unit test di proyek Smart Growth: **95 dari 95 test LULUS (100%, 0 failure, 0 error)** di 15 test suite, meliputi:

| Suite Pengujian | Jumlah Test | Cakupan Utama | Hasil |
|---|---:|---|---|
| `WhoZScoreTest` | **14** | Rumus LMS HAZ, batas kategori Permenkes (`-3`, `-2`, `+3` SD), guard data tidak valid, kelengkapan 122 entri tabel LMS 0–60 bln, validasi silang 7 garis SD grafik TB/U | **Lulus (14/14)** |
| `ChildListFilterTest` | 5 | Filter Daftar Profil Anak: pencarian nama anak/orang tua, filter perlu validasi/terverifikasi/ditolak, dan urutan prioritas validasi | Lulus (5/5) |
| `PosyanduRulesTest` | 12 | Aturan operasional jadwal, kehadiran, dan status sesi posyandu | Lulus (12/12) |
| `PosyanduErrorsTest` | 9 | Pemetaan pesan kesalahan layanan posyandu | Lulus (9/9) |
| `PosyanduModelTest` | 8 | Mapping model data & helper peran (`Admin`/`Parent`) | Lulus (8/8) |
| `PasswordRulesTest` | 7 | Validasi keamanan kata sandi | Lulus (7/7) |
| `WitaDateTest` | 6 | Format & konversi tanggal zona waktu WITA (`Asia/Makassar`) | Lulus (6/6) |
| `AuthMetadataTest` | 4 | Ekstraksi metadata autentikasi pengguna | Lulus (4/4) |
| `NikRulesTest` | 4 | Validasi format NIK 16 digit | Lulus (4/4) |
| `MeasurementInputTest` | 4 | Validasi form masukan pengukuran antropometri | Lulus (4/4) |
| `GrowthChartMapperTest` | 6 | Urutan riwayat grafik, fallback pengukuran terbaru, penyaringan nilai/usia tidak valid, pemetaan BB/TB, dan titik terbaru | Lulus (6/6) |
| `CalculateAgeInMonthsTest` | 4 | Usia pecahan (hari / 30,4375) untuk posisi riwayat grafik, pembatasan usia negatif, dan penanganan tanggal tidak valid | Lulus (4/4) |
| `GrowthStatusTest` | 4 | Kartu status BB/TB netral tanpa klaim WHZ, indikator stunting pada HAZ Pendek/Sangat Pendek/Normal/Tinggi, serta BB/U dan LK/U tetap "Belum didukung" | Lulus (4/4) |
| `ChildPickerTest` | 7 | Pengelompokan anak per orang tua, pencarian nama anak/orang tua, daftar datar Parent, fallback tanpa nama orang tua, dan hasil kosong | Lulus (7/7) |
| `ExampleUnitTest` | 1 | Pengujian dasar proyek | Lulus (1/1) |
| **Total** | **95** | Seluruh lapisan domain, validasi, dan WHO Z-Score | **Lulus (95/95)** |

### 5.2 Detail Verifikasi Nilai HAZ pada `WhoZScoreTest` (Usia 24 Bulan)
| Jenis Kelamin | Usia (Bulan) | Tinggi Badan (cm) | Nilai HAZ (LMS) | Kategori Sistem | Status |
|---|---|---|---|---|---|
| Laki-laki (`L`) | 24 | 87,1 | −0,01 (−0,005) | Normal | Lulus |
| Laki-laki (`L`) | 24 | 81,0 | −2,00 (−2,002) | Pendek | Lulus |
| Laki-laki (`L`) | 24 | 78,0 | −2,98 (−2,984) | Pendek | Lulus |
| Laki-laki (`L`) | 24 | 77,0 | −3,31 (−3,311) | Sangat Pendek | Lulus |
| Perempuan (`P`) | 24 | 85,7 | −0,00 (−0,005) | Normal | Lulus |
| Perempuan (`P`) | 24 | 79,2 | −2,02 (−2,019) | Pendek | Lulus |
| Perempuan (`P`) | 24 | 76,0 | −3,01 (−3,011) | Sangat Pendek | Lulus |

*(Catatan ilmiah: tabel lapangan WHO membulatkan garis −2 SD perempuan 24 bulan menjadi 79,3 cm; dengan nilai parameter LMS penuh tanpa pembulatan, 79,3 cm menghasilkan HAZ −1,988 sehingga masuk Normal karena ambang Pendek adalah `< −2,0 SD`. Nilai 79,2 cm menghasilkan −2,019 dan masuk kategori Pendek).*

Selain 7 kasus tersebut, test `lms table reproduces the WHO chart lines used by the app` membuktikan bahwa tabel LMS lokal dapat merekonstruksi ulang seluruh **7 garis SD (`−3, −2, −1, 0, +1, +2, +3 SD`)** pada grafik TB/U aplikasi untuk **kedua jenis kelamin usia 0–60 bulan** (854 titik referensi) dengan deviasi $\le 0{,}1\text{ cm}$.

### 5.3 Verifikasi Build & Tampilan UI
- Kompilasi debug (`assembleDebug`) berhasil menghasilkan APK (`app-debug.apk`).
- Render *Jetpack Compose Preview* (`GrowthStatusCardKt.PreviewHazStatusCard`) terverifikasi menampilkan kartu status:
  - Indikator: `Terindikasi stunting`
  - Judul: `HAZ -2,34 (Pendek)`
  - Deskripsi: `Status stunting (WHO Z-Score TB/U): Pendek. Nilai HAZ antara -3 SD dan kurang dari -2 SD dari median tinggi badan anak seusianya.`
- Uji UI Compose instrumented: **40 test lulus** di emulator API 30, termasuk `GrowthChartSwitchTest` yang berpindah-pindah chip grafik **BB/TB, BB/U, TB/U, LK/U** berulang kali dengan data lengkap maupun tanpa titik data (regresi crash/OOM grafik pertumbuhan).
- Jika layanan Rekomendasi AI opsional gagal/tidak tersedia, aplikasi menampilkan pesan **"Rekomendasi AI belum terhubung. Coba lagi nanti."**; perhitungan HAZ tetap berjalan lokal dari tabel LMS WHO 2006 dan tidak bergantung pada AI.
- Verifikasi langsung pada emulator dengan akun login pengguna & pengambilan tangkapan layar akhir untuk Bab 3: `[SISIPKAN SCREENSHOT & TABEL BLACK-BOX TESTING PENULIS]`.

### 5.4 Poin Pembahasan Kuat (Nilai Tambah Ilmiah)
1. **Temuan & perbaikan bug ambang kategori stunting:**
   - Pada versi awal kode (`GrowthStatus.kt`), klasifikasi *Pendek* sempat membandingkan tinggi anak terhadap indeks array `lines[2]` (**−1 SD**), bukan `lines[1]` (**−2 SD**), dan batas atas *Normal* terhadap `+2 SD` (`lines[5]`), bukan `+3 SD` (`lines[6]`).
   - Kesalahan ambang −1 SD tersebut berpotensi menimbulkan *false positive* (anak bertinggi normal di rentang −2 SD s.d. −1 SD salah diklasifikasikan *Pendek*). Implementasi modul WHO Z-Score LMS sekaligus mengoreksi seluruh ambang agar 100% sesuai **Permenkes No. 2 Tahun 2020**.
2. **Keandalan perhitungan lokal (*on-device*):**
   - Perhitungan HAZ berjalan lokal dan deterministik di perangkat Android tanpa bergantung pada jaringan/API AI eksternal, sehingga hasil deteksi dini stunting tetap akurat, konsisten, dan tahan terhadap gangguan layanan pihak ketiga.
3. **Keterbatasan sistem (wajib dicantumkan secara jujur di Pembahasan):**
   - Perhitungan Z-Score numerik saat ini difokuskan pada **TB/U (HAZ)**; **BB/U (WAZ)** dan **BB/TB (WHZ)** baru divisualisasikan pada kurva pertumbuhan dan menjadi pengembangan lanjutan.
   - Evaluasi menggunakan satu pengukuran terakhir (belum analisis tren longitudinal/*length increment*).
   - Usia dibulatkan ke bulan penuh sesuai Permenkes; belum terdapat koreksi usia gestasi/prematuritas.
   - Metode pengukuran (*length* berbaring vs *height* berdiri) belum dicatat terpisah pada formulir pengukuran (selisih ±0,7 cm pada usia transisi 24 bulan).
   - Akurasi akhir bergantung pada ketepatan alat dan teknik pengukuran kader di lapangan.
   - Aplikasi berfungsi sebagai **alat bantu skrining dini risiko stunting**, bukan alat diagnosis medis klinis.

---

## 6. DAFTAR PERBAIKAN SPESIFIK DARI DRAF ARTIKEL LAMA (`Artikel_SmartGrowth_Format_Algoritma.pdf`)

Saat merevisi draf artikel lama saya (13 halaman), pastikan seluruh masalah berikut dibenahi:

1. **Kelengkapan struktur:**
   - Isi **Bab 3 (Hasil dan Pembahasan)** yang sebelumnya masih kosong (berisi teks placeholder `"Djarum"`).
   - Tambahkan **Bab 4 (Kesimpulan)** yang sebelumnya belum ada.
2. **Batas halaman Jurnal Algoritma (6–12 halaman):**
   - Draf lama sudah 13 halaman walau Bab 3–4 kosong. Padatkan narasi berulang di Bab 2 dan beri catatan agar penulis memperkecil/menggabungkan ukuran gambar diagram (Gambar 1–6) supaya total naskah final beserta Bab 3 & 4 berada di rentang **10–12 halaman**.
3. **Metadata template:**
   - Ganti `[isi email penulis korespondensi]` di halaman 1 dan ganti header `Nama Penulis` di halaman 2–13.
   - Urutkan kata kunci sesuai alfabet.
4. **Penyelarasan teks Bab 1–2 terhadap kode aktual:**
   - Hapus/ubah klaim IoT aktif → ubah menjadi kesiapan skema database (`source`, `device_id`) untuk integrasi perangkat di masa mendatang.
   - Ubah *Kotlin Native + XML* → **Kotlin Android + Jetpack Compose (Material 3)**.
   - Ubah *WebSockets* → **HTTP RESTful API (PostgREST)**, Supabase Auth, dan Edge Functions.
   - Ubah teks 2.2a/2.3a yang menyebut Z-Score disimpan ke DB → dihitung lokal saat statistik ditampilkan.
   - Ganti Subbab 2.4–2.5 dari rumus `(SIS − SMSA) / SDSA` + BB/U → **rumus LMS WHO 2006** khusus **TB/U (HAZ)** dengan 2 sampel aktual (`−4,54 SD` dan `+0,99 SD`).
   - Perbarui Subbab 2.6 (ERD & kamus data) menjadi 3 entitas inti (`users`, `children`, `measurements`) beserta tipe data & constraint aktual.
   - Perbarui Subbab 2.8 (Pengujian) agar mencakup **Unit Testing** (95 test, 14 test WHO Z-Score) dan **Black-Box Testing** (serta posisikan UAT secara realistis hanya jika benar-benar dilakukan).
5. **Perbaikan kritis sitasi & Daftar Pustaka:**
   - Draf lama hanya memiliki **13 referensi** (syarat minimal **15**, 80% jurnal ber-DOI maksimal 5 tahun terakhir).
   - Perbaiki seluruh sitasi yang salah sambung pada draf lama:
     - `[11]` (Sobieski 2022, paper fisika *granular porous media*) **bukan** referensi Model Waterfall RPL — harus diganti.
     - `[6]` (Azriani 2024), `[7]` (Torlesse 2016 — sudah >5 tahun), `[8]` (Siramaneerat 2024) adalah paper epidemiologi/determinan stunting, **bukan** paper aplikasi *"Gizi Pantau"* / *"e-Posyandu"* — selaraskan kalimat Bab 1 dengan referensi yang benar atau ganti referensinya.
     - `[10]` (Ayele 2025, *machine learning* Ethiopia) **bukan** referensi Use Case, Flowchart, atau rumus WHO Z-Score — ganti sitasi rumus Z-Score ke **WHO Child Growth Standards (2006)** dan **Permenkes No. 2 Tahun 2020** (`[9]`).
     - `[13]` (Payyanadan 2025, *COVID Support App*) tidak tepat untuk dasar *Black-Box Testing* — ganti ke referensi pengujian perangkat lunak yang relevan.

---

## 7. CARA KERJA YANG SAYA MINTA DARI GEMINI

Tolong bantu saya menyusun dan merevisi artikel ini **bertahap per bagian** (agar rapi dan tidak terpotong):
1. Tahap 1: Revisi **Abstrak + Kata Kunci + Bab 1 (Pendahuluan)**.
2. Tahap 2: Revisi **Bab 2 (Metode Penelitian)** — termasuk Subbab 2.4–2.5 (WHO Z-Score LMS), 2.6 (Database 3 tabel), 2.7 (Arsitektur Kotlin + Jetpack Compose + Supabase REST), dan 2.8 (Metode Pengujian).
3. Tahap 3: Susun **Bab 3 (Hasil dan Pembahasan)** lengkap dengan tabel hasil unit test, pembahasan bug −1 SD → −2 SD, keterbatasan, serta template tabel *Black-Box Testing* dan placeholder gambar.
4. Tahap 4: Susun **Bab 4 (Kesimpulan)** + **Checklist Daftar Pustaka** (daftar topik referensi yang perlu saya cari di Google Scholar/Mendeley agar memenuhi ≥15 referensi, 80% jurnal ber-DOI 2021–2026, gaya IEEE).
