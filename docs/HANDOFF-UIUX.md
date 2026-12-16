# Handoff UI/UX — Smart Growth

**Status:** siap diserahkan ke agent UI/UX berikutnya (Antigravity)
**Tanggal:** 7 Desember 2026
**Branch:** `main`
**Commit terakhir saat handoff:** `9d3d2d4 docs: record activation verification commit hash`

Dokumen ini adalah pintu masuk untuk pekerjaan **UI/UX menyeluruh**. Aturan visual
utama tetap ada di [`docs/UI-GUIDELINES.md`](UI-GUIDELINES.md); dokumen ini
merangkum konteks, riwayat, kondisi kode, dan urutan kerja yang aman.

---

## 0. Baca ini dulu

1. **Tugasnya UI/UX, bukan ubah data atau auth.** Jangan mengubah route,
   navigasi, aturan bisnis, RLS, atau skema database hanya untuk merapikan
   tampilan.
2. **Production sedang live.** Ada 129 user, 135 anak, dan 832 pengukuran.
   Jangan menjalankan `schema.sql`, migrasi, import, atau script yang menulis
   ke database.
3. **Jangan menampilkan atau meng-commit rahasia.** `.env*`, `local.properties`,
   `import_database/reports/`, dan `supabase/backups/` gitignored. Jangan buka
   isinya di chat/log/commit.
4. **Pertahankan identitas visual yang ada.** Palet pink, card putih, header
   150 dp, dan bottom navigation sudut atas 32 dp dipertahankan. Ini evolusi,
   bukan redesign total.
5. **Setiap perubahan harus bisa dibuktikan.** Build lulus, unit test lulus,
   dan screenshot before/after untuk layar yang diubah.

---

## 1. Kondisi proyek saat handoff

| Item | Nilai |
|---|---|
| Platform | Android Kotlin + Jetpack Compose |
| Application ID | `id.co.mondo.ukhuwah` |
| Namespace | `id.co.raihan.smartgrowth` |
| compileSdk / targetSdk | 36 / 36 |
| minSdk | 26 |
| Versi | `versionCode 3`, `versionName 1.2` |
| Backend | Supabase (production live) |
| Bahasa UI | Indonesia |
| Font | Poppins |
| Tema | Light only; `DarkColorScheme` ada tetapi belum dipakai |
| Entry point | `MainActivity.kt` → `UkhuwahApp.kt` |

### 1.1 Kondisi data production

| Metrik | Nilai |
|---|---:|
| `public.users` | 129 |
| `auth.users` | 152 |
| Auth tanpa profil | 23 (belum dihapus, menunggu keputusan pemilik) |
| Parent baru diaktivasi | 23 |
| Flag `must_change_password` | 23 |
| Parent baru pernah login | 0 |
| Anak | 135 (semua `verified`) |
| Pengukuran | 832 |
| Duplikat / orphan | 0 |
| Migrasi tercatat | 9 |
| Verifikasi production | 32/32 PASS |
| Cek kredensial | 8/8 PASS |

### 1.2 Status build

| Pemeriksaan | Status |
|---|---|
| `.\gradlew.bat testDebugUnitTest` | ✅ Lulus 7 Desember 2026 |
| `.\gradlew.bat assembleDebug` | ✅ Lulus 7 Desember 2026 |
| APK debug | `app/build/outputs/apk/debug/app-debug.apk` |
| Instrumented test | Terakhir lulus di emulator API 36 (2 Desember 2026) |
| Screenshot baseline | ❌ Belum ada; emulator/perangkat belum tersedia |

---

## 2. Riwayat pekerjaan yang sudah selesai

### 2.1 Database dan import production

- Sembilan migrasi production diterapkan dan tercatat 9/9:
  `harden_users`, `posyandu_dates`, `attendance_items`,
  `children_validation`, `measurements_metadata`, `indexes_timezone`,
  `rls`, `rpc_attendance`, `rpc_measurement`.
- Import data lama selesai dan idempotent:
  **129 users, 135 anak, 832 pengukuran**.
- Backup pre-migrasi, pre-import, dan pasca-import dibuat serta diuji restore.
- Koreksi identitas: 4 NIK parent, tanggal lahir/NIK/nama anak, dan
  perpindahan anak RIMA.
- Verifikasi production 32/32 PASS; tidak ada duplikat, orphan, atau anak
  tanpa parent.
- Rotasi password database production selesai dan terverifikasi.

### 2.2 Autentikasi dan keamanan akun

- Menu **Profile > Ubah Password** berfungsi: verifikasi password saat ini,
  password baru minimal 8 karakter, konfirmasi, dan pesan error.
- Login pertama dengan password sementara wajib mengganti password:
  - metadata `must_change_password=true` dibaca dari Supabase Auth;
  - route `force-change-password` tanpa tombol back;
  - back sistem diblokir;
  - flag dihapus setelah password baru tersimpan.
- 23 parent baru diaktivasi dengan satu password sementara bersama:
  **23/23 berhasil, 0 gagal, 0 login, 0 flag di luar target**.
- Unit test `PasswordRulesTest` dan `AuthMetadataTest` lulus.
- Script aktivasi dan verifikasi ada di `import_database/scripts/`:
  `activate_parents.js`, `verify_parent_activation.js`.

### 2.3 Fitur Posyandu

- Parent: daftar hadir, pilih maksimal tiga anak, daftar ulang tanpa duplikat,
  pembatalan sebelum diukur, dan lihat hasil.
- Kader: buka/tutup/ubah tanggal Posyandu, ringkasan status, pencarian,
  filter, validasi identitas anak, form ukur BB/TB/LK/LiLA, koreksi
  pengukuran, dan walk-in.
- Komponen status: `PosyanduDateBanner`, `AttendanceStatusChip`,
  `ValidationStatusChip`, `LoadingState`, `EmptyState`, `ErrorState`.
- Test Compose instrumented untuk alur Parent, Kader, form ukur, walk-in,
  dan validasi anak.

### 2.4 Commit penting

| Commit | Isi |
|---|---|
| `0e5caab` | Import production dan migrasi data |
| `59b4247` | Fitur Ubah Password + aktivasi parent |
| `0a19c5e` | Wajib ganti password saat login pertama |
| `0f0583a` | Verifikasi cakupan flag aktivasi |
| `1952a4e` | Dokumentasi hasil aktivasi |
| `9d3d2d4` | Pencatatan hash commit handoff |

---

## 3. Batasan keras

### Jangan diubah

- `applicationId`, namespace, dan nama package.
- Route, alur navigasi, dan aturan bisnis.
- Skema database, RLS, RPC, dan data production.
- 23 auth user tanpa profil (belum diputuskan pemilik).
- `testTag` yang dipakai test UI: `parent_*`, `kader_*`, `measurement_*`,
  `walkin_*`, `validate_*`.

### Jangan dijalankan

- `schema.sql`, migrasi, `import.js`, `activate_parents.js`, atau script
  yang menulis ke database.
- Perintah yang menampilkan isi `.env`, `local.properties`, laporan
  kredensial, atau backup.
- Reset/rollback production.

### Jangan ditambahkan tanpa diskusi

- Library UI baru.
- Dark mode sebagai bagian MVP.
- Redesign total atau penggantian identitas pink.
- Fitur baru di dalam task UI.

---

## 4. Peta kode UI

| Bagian | Lokasi | Keterangan |
|---|---|---|
| Entry point | `MainActivity.kt` | Splash screen, edge-to-edge, tema |
| Navigasi & scaffold | `UkhuwahApp.kt` | Semua route, bottom bar, guard role |
| Token warna | `ui/theme/Color.kt` | Token semantik + nama lama |
| Tipografi | `ui/theme/Type.kt` | Poppins, 8 style |
| Tema | `ui/theme/Theme.kt` | Light color scheme |
| Spacing/radius/elevation | `ui/theme/Dimens.kt` | `Spacing`, `Radius`, `Elevation` |
| Komponen bersama | `ui/components/` | 39 file |
| Layar | `ui/screen/` | 28 file |
| ViewModel | `ui/viewmodel/` | Auth, User, Child, Measurement, Posyandu, Health |
| Service data | `data/supabase/` | Auth, User, Child, Posyandu, Measurement |
| Unit test | `app/src/test/` | 9 file |
| UI test | `app/src/androidTest/` | 7 file |

### 4.1 Layar per area

| Area | Layar |
|---|---|
| Auth | `LoginScreen`, `RegisterScreen`, `ForgotPasswordScreen` (file `ForgotChangePasswordScreen.kt`), `ChangePasswordScreen` |
| Parent | `HomeParentScreen`, `ParentAttendanceScreen`, `ProfileChildrenScreen`, `HistoryScreen`, `DetailScreen`, `AddChildrenScreen`, `NewMeasureChildrenScreen`, `HealthScreen`, `DetailMpasiScreen`, `NotificationScreen`, `ProfileScreen` |
| Kader | `HomeScreen`, `KaderAttendanceScreen`, `WalkInScreen`, `MeasurementFormScreen`, `ParentScreen`, `ProfileParentScreen`, `ValidateChildDialog` |
| Shared | `ProfileScreen`, `HistoryScreen`, `DetailScreen`, `HealthScreen`, `NotificationScreen` |

### 4.2 Route utama

| Route | Akses |
|---|---|
| `login`, `register`, `forgot-password` | Belum login |
| `home_parent`, `attendance_parent` | Parent |
| `home`, `attendance_kader`, `walk_in/{date}`, `measure_attendance/{date}/{childId}` | Kader |
| `profile`, `change-password` | Login |
| `force-change-password` | Login + flag wajib ganti |
| `detail`, `detail_child/{childId}`, `history`, `health`, `detail-mpasi/{id}` | Login |
| `profile-children/{id}`, `profile-parent/{id}`, `add-children`, `update-children` | Login |
| `notification` | Login |

`update-children` adalah jalur ukur legacy; jalur Posyandu yang aktif adalah
`measure_attendance/{date}/{childId}`.

---

## 5. Design system saat ini

### 5.1 Warna

Token semantik yang sudah ada di `Color.kt`:

| Token | Nilai | Pemakaian |
|---|---|---|
| `Primary` | `#F7718D` | Header, tombol, bottom nav aktif |
| `OnPrimary` | `#FFFFFF` | Teks di atas primary |
| `Secondary` | `#FCB0C0` | Header card, aksen |
| `Surface` | `#FFFFFF` | Card dan latar |
| `SurfaceVariant` | `#F6DEE3` | Card anak/kader |
| `TextPrimary` | `#000000` | Teks utama |
| `TextSecondary` | `#6B6B6B` | Teks sekunder |
| `Outline` | `#D9D9D9` | Border/avatar |
| `ErrorRed` | `#B3261E` | Validasi |
| `Success` / `Warning` | token status | Chip Posyandu |

Warna kategori menu (`statper`, `jalper`, `inkes`, `tpanak`, `bakunparent`,
`exanak`) dipertahankan sebagai warna kategori, bukan warna semantik.

### 5.2 Tipografi

Font Poppins. **Masalah utama:** hampir semua style memakai `lineHeight =
14.sp`, termasuk `titleLarge` 22 sp. Teks panjang terasa sesak dan hierarki
`body`/`title` tidak konsisten. Ada 73 override `fontSize` langsung di layar.

Target perbaikan tetap memakai Poppins:

| Peran | Ukuran | Line height | Weight |
|---|---:|---:|---|
| Judul layar | 22–32 sp | 28–40 sp | Bold |
| Judul section | 16–18 sp | 24 sp | SemiBold |
| Isi utama | 14–16 sp | 20–24 sp | Medium |
| Label | 12 sp | 16 sp | Medium |
| Caption | 10–12 sp | 14–16 sp | Regular |

### 5.3 Spacing, radius, elevation

- Spacing: 4 / 8 / 12 / 16 / 20 / 24 / 32 dp.
- Padding horizontal layar: 20 dp; dalam card: 12–16 dp.
- Radius: tombol 12, field 14, card 12 (kartu grafik/status pertumbuhan memakai `Radius.Card` = 20), header bawah 32, bottom nav atas 32.
- Elevation: card 6–8, bottom nav 12.

### 5.4 Komponen kunci

`ButtonCustom`, `TextFieldCustom`, `TextFieldDateCustom`, `AppTopBar`,
`HeaderParent`, `HeaderKader`, `BottomBar`, `BottomBarParent`,
`CardChild`, `EmptyChildCard`, `CardKader`, `HistoryCard`, `CardAccount`,
`NavItemCard`, `StatItemCard`, `FilterDropdown`, `SearchField`,
`PosyanduDateBanner`, `AttendanceStatusChip`, `ValidationStatusChip`,
`LoadingState`, `EmptyState`, `ErrorState`.

---

## 6. Utang UI/UX terukur (7 Desember 2026)

Dihitung dari **78 file Kotlin** di `ui/`:

| Temuan | Jumlah |
|---|---:|
| Pemakaian warna hardcoded (`Color.White/Black/Gray/LightGray/Red/Transparent`) | 168 |
| Override `fontSize` langsung | 73 |
| `RoundedCornerShape` dengan angka langsung | 32 |
| `Toast.makeText` | 35 |
| `contentDescription` | 45 |

### 6.1 Masalah spesifik yang terlihat

1. **Tipografi sesak** — `lineHeight = 14.sp` di hampir semua style.
2. **Tema belum lengkap** — `Theme.kt` hanya mengisi sebagian color scheme;
   `DarkColorScheme` tidak pernah dipakai.
3. **Bottom bar duplikat** — `BottomBar` dan `BottomBarParent` hampir sama.
4. **Header duplikat** — `HeaderParent` dan `HeaderKader` mengulang tombol aksi;
   offset header berbeda (`-40.dp` vs `-20.dp`).
5. **Avatar kosong** — masih kotak/lingkaran `Color.LightGray`; belum ada
   inisial atau foto.
6. **Feedback lewat Toast** — 35 pemakaian; error/loading/empty belum konsisten
   terlihat di layar.
7. **Lupa Password belum aktif** — route `forgot-password` dan layarnya sudah
   ada, tetapi tautan di `LoginScreen` masih menampilkan Toast
   "Dalam Pengembangan".
8. **Nama file tidak konsisten** — `ForgotChangePasswordScreen.kt` berisi
   composable `ForgotPasswordScreen`.
9. **Warna hardcoded** — 168 pemakaian; banyak layar memakai `Color.White`
   sebagai latar.
10. **Radius/spacing tidak seragam** — 32 radius angka langsung, padding
    angka langsung di beberapa layar.
11. **AppTopBar** — judul 16 sp; aksi search/edit/bookmark ada, tetapi belum
    ada pola subtitle/aksi yang konsisten.
12. **Profil** — avatar belum bisa diubah; tombol kamera hanya dekorasi.
13. **`update-children`** — layar legacy masih ada dan bisa membingungkan
    karena jalur ukur Posyandu sudah aktif.

### 6.2 Yang sudah baik dan harus dipertahankan

- Struktur navigasi dan guard role sudah jelas.
- Layar Posyandu sudah memakai chip status, banner tanggal, dan state
  loading/empty/error standar.
- Komponen bersama sudah cukup banyak; perbaikan bisa bertahap tanpa
  menulis ulang layar dari nol.
- Test UI memakai `testTag` stabil; jangan mengganti nama tag tanpa
  memperbarui test.

---

## 7. Prioritas pekerjaan yang disarankan

### Fase 1 — Token dan tipografi (P0, cepat)

- Perbaiki `Type.kt`: line height 20–40 sp sesuai peran, hierarki
  `title`/`body`/`label` jelas.
- Lengkapi `Theme.kt` dengan seluruh token semantik.
- Ganti `Color.White/Black/Gray/Red` di layar yang disentuh dengan token.
- Ganti `RoundedCornerShape(angka)` di layar yang disentuh dengan `Radius`.
- Naikkan label menu 10 sp menjadi 12 sp.

**Acceptance:** tidak ada `fontSize`/`Color.*` baru di file yang diubah;
build lulus; screenshot before/after.

### Fase 2 — Komponen bersama

- `ButtonCustom`: state loading, disabled, tinggi konsisten.
- `TextFieldCustom` / `TextFieldDateCustom`: border, error, supporting text
  seragam.
- `AppTopBar`: judul 18 sp, pola aksi konsisten, `contentDescription`.
- Satukan `BottomBar` dan `BottomBarParent` dengan satu komponen + daftar item.
- Satukan `HeaderParent` dan `HeaderKader`; samakan offset.
- `CardChild`: avatar inisial/foto, ukuran konsisten dengan `EmptyChildCard`.
- Gunakan `LoadingState`/`EmptyState`/`ErrorState` di semua layar baru.

**Acceptance:** komponen dipakai minimal di 2 layar; tidak ada duplikasi
struktur bottom bar/header.

### Fase 3 — Layar P0

1. Login — error inline, aktifkan tautan Lupa Password, layout aman keyboard.
2. Register — validasi inline, error field, layout scroll.
3. Home Parent — header, card anak, menu, banner Posyandu.
4. Home Kader — header, ringkasan, menu, banner Posyandu.
5. Profil Anak — identitas, status validasi, riwayat.
6. Riwayat — kartu, filter, empty state.
7. Daftar Hadir Posyandu Parent/Kader — banner, chip, aksi, state.

**Acceptance:** setiap layar punya loading/empty/error yang terlihat;
target sentuh 48 dp; teks minimal 12 sp; screenshot before/after.

### Fase 4 — Layar P1/P2

- Tambah/ukur anak, profil parent, detail, kesehatan/MPASI.
- Notifikasi dan Profile.
- Dialog MPASI/AI dan dialog validasi.
- Rapikan layar legacy `update-children` atau beri penanda jelas.

### Fase 5 — Aksesibilitas dan bukti

- Audit `contentDescription` untuk ikon bermakna.
- Cek kontras teks minimal 4.5:1.
- Cek ukuran target sentuh.
- Simpan screenshot before/after di `docs/ui-baseline/`.
- Perbarui `docs/UI-GUIDELINES.md` dan `docs/CHANGELOG.md`.

---

## 8. Cara build, test, dan screenshot

### Build dan test

```powershell
# Unit test
.\gradlew.bat testDebugUnitTest

# Build APK debug
.\gradlew.bat assembleDebug

# UI test (butuh emulator/perangkat API 36)
.\gradlew.bat connectedDebugAndroidTest
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

Test Node hanya diperlukan jika menyentuh script import; bukan bagian UI:

```powershell
cd import_database
npm test
```

### Screenshot

```powershell
# Cek perangkat
adb devices

# Ambil screenshot
adb exec-out screencap -p > docs\ui-baseline\before\login.png
```

Jika emulator belum ada:

```powershell
emulator -list-avds
emulator -avd <nama-avd>
```

Simpan dengan nama yang konsisten:

```
docs/ui-baseline/
  before/
    login.png
    home_parent.png
    home_kader.png
    attendance_parent.png
    attendance_kader.png
  after/
    login.png
    ...
```

---

## 9. Definition of done untuk setiap task UI

- [ ] Build `assembleDebug` lulus.
- [ ] Unit test lulus; UI test terkait lulus bila ada.
- [ ] Tidak ada warna/fontSize/radius hardcoded baru di file yang diubah.
- [ ] Loading, empty, dan error terlihat di layar.
- [ ] Target sentuh minimal 48 dp; teks minimal 12 sp.
- [ ] Ikon penting punya `contentDescription`.
- [ ] Route, navigasi, dan logika bisnis tidak berubah.
- [ ] `testTag` lama tidak berubah tanpa memperbarui test.
- [ ] Screenshot before/after tersedia.
- [ ] `docs/UI-GUIDELINES.md` dan `docs/CHANGELOG.md` diperbarui bila perlu.
- [ ] Tidak ada secret/PII di commit.

---

## 10. Pertanyaan yang perlu dikonfirmasi ke pemilik

1. Apakah identitas pink dan layout header 150 dp tetap dipertahankan?
   Rekomendasi: **ya**.
2. Apakah dark mode masuk scope? Rekomendasi: **tidak untuk MVP**.
3. Apakah foto profil Parent/Anak akan ditambahkan? Jika ya, perlu storage
   dan izin kamera/galeri.
4. Apakah tautan **Lupa Password** harus diaktifkan sekarang? Route dan layar
   sudah ada; tinggal menghubungkan tautan di Login.
5. Layar mana yang paling prioritas untuk uji lapangan pertama?
6. Apakah teks UI harus tetap 100% Indonesia, atau boleh ada istilah
   Inggris untuk istilah teknis?

---

## 11. Referensi

- [`docs/UI-GUIDELINES.md`](UI-GUIDELINES.md) — aturan visual dan audit UI.
- [`docs/PRD.md`](PRD.md) — aturan bisnis, alur, dan teks UI yang disarankan.
- [`docs/PROGRESS-HANDOFF.md`](PROGRESS-HANDOFF.md) — status data, auth, dan
  production.
- [`docs/CHANGELOG.md`](CHANGELOG.md) — riwayat perubahan.
- [`docs/TASK-BREAKDOWN.md`](TASK-BREAKDOWN.md) — task per epic.
- [`import_database/README.md`](../import_database/README.md) — runbook data
  (jangan dijalankan untuk task UI).

---

## 12. Ringkasan satu paragraf

Aplikasi sudah melewati fase data dan auth: production berisi 129 user,
135 anak, dan 832 pengukuran; 23 parent baru sudah diaktivasi dan akan
dipaksa mengganti password saat login pertama. Pekerjaan berikutnya adalah
**perbaikan UI/UX bertahap**: rapikan token tipografi/warna/spacing, satukan
komponen bersama, lalu perbaiki layar P0 tanpa mengubah alur atau data.
Gunakan `docs/UI-GUIDELINES.md` sebagai kontrak visual, ambil screenshot
before/after, dan jangan menyentuh production.
