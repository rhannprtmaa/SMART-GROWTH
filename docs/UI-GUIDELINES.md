# UI Guidelines — Smart Growth

Status: baseline awal + layar Posyandu + aktivasi akun
Terakhir diperbarui: 7 Desember 2026
Cakupan: aplikasi Android Parent dan Kader

Dokumen ini adalah patokan visual untuk perbaikan UI. **UI aplikasi yang sekarang menjadi referensi**, bukan diganti dengan desain baru. Perbaikan dilakukan bertahap: evolution, bukan redesign.

## 1. Prinsip

1. **Pertahankan identitas yang sudah ada** — palet pink, card putih dengan sudut membulat, header pink 150 dp, bottom navigation dengan sudut atas 32 dp.
2. **Jangan mengubah alur** — navigasi, route, dan logika bisnis tidak berubah hanya karena perbaikan visual.
3. **Satu sumber token** — warna, tipografi, spacing, radius, dan elevation diambil dari `ui/theme`, bukan ditulis ulang di layar.
4. **Perbaiki yang terlihat, bukan menambah fitur** — fitur posyandu masuk lewat task fitur, bukan lewat task UI.
5. **Aksesibilitas minimum** — target sentuh 48 dp, teks minimum 12 sp, kontras teks minimal 4.5:1.
6. **Setiap perubahan harus bisa dibandingkan** — screenshot before/after dan build yang lolos.

## 2. Sumber acuan

| Sumber | Lokasi |
|---|---|
| Palet warna | `app/src/main/java/id/co/raihan/smartgrowth/ui/theme/Color.kt` |
| Tipografi | `app/src/main/java/id/co/raihan/smartgrowth/ui/theme/Type.kt` |
| Tema Compose | `app/src/main/java/id/co/raihan/smartgrowth/ui/theme/Theme.kt` |
| Navigasi & bottom bar | `UkhuwahApp.kt` |
| Komponen bersama | `ui/components/` |
| Layar | `ui/screen/` |

Status baseline 7 Desember 2026:

- `.\gradlew.bat testDebugUnitTest` dan `.\gradlew.bat assembleDebug` **berhasil**.
- APK debug: `app/build/outputs/apk/debug/app-debug.apk`.
- UI test terakhir lulus di emulator API 36 (2 Desember 2026).
- Screenshot belum diambil: `adb` tersedia, tetapi tidak ada perangkat terpasang
  dan belum ada AVD. Screenshot akan disimpan di `docs/ui-baseline/` saat
  perangkat/emulator tersedia.

## 3. Design token

### 3.1 Warna yang sudah dipakai

| Token | Nilai | Pemakaian saat ini |
|---|---|---|
| `Pink1` | `#F7718D` | primary: header, button, bottom nav aktif |
| `Pink2` | `#FCB0C0` | secondary: header card riwayat |
| `Pink3` | `#FCB0C0` | tertiary; nilainya sama dengan `Pink2` |
| `Pink4` | `#F6DEE3` | surface card anak, card kader |
| `statper` | `#CFDDFD` | card menu statistik |
| `jalper` | `#B3FBDD` | card menu perjalanan |
| `inkes` | `#DAB6FF` | card menu info kesehatan |
| `tpanak` | `#F6DEE3` | card menu tambah anak; sama dengan `Pink4` |
| `bakunparent` | `#F2CCA2` | card menu akun orang tua |
| `exanak` | `#FFF18B` | card menu data anak |
| `abu` | `#B2B2B2B2` | aksen abu transparan |

Warna netral yang banyak ditulis langsung di layar: `Color.White`, `Color.Black`, `Color.Gray`, `Color.LightGray`, `Color.Red`.

### 3.2 Pemetaan warna yang disarankan

Token semantik berikut ditambahkan ke `Color.kt` tanpa menghapus nama lama:

| Token semantik | Nilai usulan | Menggantikan |
|---|---|---|
| `Primary` | `#F7718D` | `Pink1` |
| `OnPrimary` | `#FFFFFF` | `Color.White` pada tombol/header |
| `Secondary` | `#FCB0C0` | `Pink2` / `Pink3` |
| `Surface` | `#FFFFFF` | `Color.White` pada card |
| `SurfaceVariant` | `#F6DEE3` | `Pink4` / `tpanak` |
| `TextPrimary` | `#000000` | `Color.Black` |
| `TextSecondary` | `#6B6B6B` | `Color.Gray` |
| `Outline` | `#D9D9D9` | `Color.LightGray` pada border/avatar |
| `Error` | `#B3261E` | `Color.Red` pada validasi |

Warna menu (`statper`, `jalper`, `inkes`, `bakunparent`, `exanak`) tetap dipertahankan sebagai warna kategori, bukan warna semantik.

### 3.3 Tipografi

Font yang dipakai: **Poppins** (`poppinsmedium`, `poppinssemibold`, `poppinsbold`).

Kondisi saat ini (diperbarui):

| Style | Ukuran | Line height | Catatan |
|---|---:|---:|---|
| `titleLarge` | 22 sp | 28 sp | judul multi-baris tidak dempet |
| `titleMedium` | 16 sp | 22 sp | dipakai untuk banyak hal |
| `titleSmall` | 14 sp | 20 sp | — |
| `bodyLarge` | 22 sp | 28 sp | sama besar dengan `titleLarge` |
| `bodyMedium` | 16 sp | 22 sp | semi-bold |
| `bodySmall` | 14 sp | 20 sp | — |

Sebelumnya semua style memakai `lineHeight = 14.sp` sehingga teks panjang/multi-baris (mis. judul resep) saling dempet. Line height kini proporsional; override `fontSize` besar (mis. angka 32 sp di `StatItemCard`/`DetailItemCard`) wajib menetapkan `lineHeight` eksplisit. Masih ada banyak override `fontSize` langsung di layar.

Target perbaikan (tetap memakai Poppins dan ukuran yang sudah ada):

| Peran | Ukuran | Line height | Weight |
|---|---:|---:|---|
| Judul layar | 22–32 sp | 28–40 sp | Bold |
| Judul section | 16–18 sp | 24 sp | SemiBold |
| Isi utama | 14–16 sp | 20–24 sp | Medium |
| Label | 12 sp | 16 sp | Medium |
| Caption | 10–12 sp | 14–16 sp | Regular |

Aturan: jangan memakai `.copy(fontSize = ...)` di layar baru. Jika butuh ukuran berbeda, tambahkan style di `Type.kt`.

### 3.4 Spacing

Gunakan skala 4 dp:

| Token | Nilai | Pemakaian |
|---|---:|---|
| `SpaceXS` | 4 dp | jarak ikon–teks |
| `SpaceS` | 8 dp | jarak di dalam card |
| `SpaceM` | 12 dp | jarak antar item |
| `SpaceL` | 16 dp | jarak antar section kecil |
| `SpaceXL` | 20 dp | padding horizontal layar |
| `Space2XL` | 24 dp | jarak antar section besar |
| `Space3XL` | 32 dp | jarak header/bottom bar |

Padding horizontal layar yang disepakati: **20 dp**. Padding dalam card: **12–16 dp**.

### 3.5 Radius dan elevation

| Elemen | Radius | Elevation |
|---|---:|---:|
| Tombol | 12 dp | 0 |
| Text field | 14 dp | 0 |
| Card anak/history | 12 dp | 6–8 dp |
| Card akun/kader | 12 dp | 8–12 dp |
| Ikon menu | 8 dp | 0 |
| Header layar | bawah 32 dp | 0 |
| Bottom navigation | atas 32 dp | 12 dp |

### 3.6 Ukuran tetap yang dipertahankan

| Elemen | Ukuran |
|---|---|
| Header beranda | tinggi 150 dp |
| Card anak | 215 × 110 dp |
| Ikon menu | 75 × 75 dp |
| App top bar | tinggi 55–56 dp |
| Bottom bar | sudut atas 32 dp |

## 4. Inventaris komponen

| Komponen | File | Peran | Keputusan |
|---|---|---|---|
| `ButtonCustom` | `ButtonCustom.kt` | Tombol utama | Pertahankan; tambah state loading/disabled dan tinggi konsisten |
| `TextFieldCustom` | `TextFieldCustom.kt` | Input teks | Pertahankan; ganti warna hardcoded dengan token |
| `AppTopBar` | `AppTopBar.kt` | Top bar halaman | Pertahankan; title 16–18 sp; aksi search dan bookmark sudah berfungsi |
| `HeaderParent` | `HeaderParent.kt` | Header beranda Parent | Pertahankan layout; tombol notifikasi + avatar preset Parent menuju Profile |
| `HeaderKader` | `HeaderKader.kt` | Header beranda Kader | Pertahankan layout; ekstrak tombol aksi |
| `BottomBar` | `BottomBar.kt` | Navigasi Kader | Satukan struktur dengan `BottomBarParent` |
| `BottomBarParent` | `BottomBarParent.kt` | Navigasi Parent | Satukan struktur dengan `BottomBar` |
| `CardChild` | `CardChild.kt` | Kartu anak | Pertahankan ukuran; avatar memakai `ChildAvatar` sesuai gender (`L`/`P`/netral) |
| `ChildAvatar` | `Avatar.kt` | Avatar template chibi balita | Template lokal `avatar_child_boy`/`avatar_child_girl`/`avatar_child_neutral` berdasarkan `gender` |
| `ParentAvatarImage` | `Avatar.kt` | Avatar preset chibi Parent | 12 preset `avatar_parent_*`; pilihan Parent disimpan lokal per akun lewat `ProfileAvatarStore`, tampilan Kader memakai `defaultParentAvatar` deterministik |
| `EmptyChildCard` | `CardChild.kt` | Kartu anak kosong | Satukan ukuran dengan `CardChild` |
| `NavItemCard` | `NavItemCard.kt` | Menu ikon | Pertahankan; label 10 sp dinaikkan ke 12 sp |
| `CardKader` | `CardKader.kt` | Ringkasan Kader | Pertahankan; tinggi dibuat lebih fleksibel |
| `HistoryCard` | `HistoryCard.kt` | Riwayat pengukuran | Pertahankan; kurangi override font |
| `CardAccount` | `CardAccount.kt` | Menu akun | Pertahankan |
| `StatItemCard` | `StatItemCard.kt` | Angka statistik | Pertahankan |
| `ArticleItemCard` | `ArticleItemCard.kt` | Kartu artikel | Pertahankan |
| `CardMpasiGuide` | `CardMpasiGuide.kt` | Kartu MPASI | Pertahankan |
| `MpasiItemCard` | `MpasiItemCard.kt` | Kartu Resep MPASI | Foto dari `recipes.image_url` via Coil; fallback foto lokal `bubur` saat URL kosong/gagal |
| `SectionCard` | `DescriptionContent.kt` | Kartu section detail | Permukaan putih berborder lembut untuk mengelompokkan konten (bahan, langkah, gizi) |
| `DetailMpasiScreen` | `ui/screen/health/DetailMpasiScreen.kt` | Detail Resep MPASI | Latar `PageBackground`, hero foto, chip usia, section `SectionCard`, langkah bernomor, state loading/error + “Coba Lagi” |
| `NutritionContent` | `NutritionContent.kt` | Tabel gizi resep | Kartu `SectionCard` dengan baris zebra bertoken tema (`surfaceVariant`) |
| `SelectChildren` | `SelectChildren.kt` | Pilih anak | Kader: daftar terkelompok per orang tua + pencarian; Parent: daftar anak sendiri + pencarian; mengisi layar saat memilih, lalu menyusut jadi bar ringkas + tombol “Ganti” setelah anak dipilih |
| `TextFieldDateCustom` | `TextFieldDateCustom.kt` | Input tanggal | Pertahankan; samakan border dengan `TextFieldCustom` |
| `FilterDropdown` | `FilterDropdown.kt` | Filter | Pertahankan |
| `NotifItem` | `NotifItem.kt` | Item notifikasi | Kartu putih berborder + indikator status semantik; memakai token warna proyek |
| `TitleNotif` | `TitleNotif.kt` | Header bagian notifikasi | Latar `SurfaceVariant` (pink lembut) + teks `Primary` |
| `SettingItem` | `SettingItem.kt` | Item pengaturan | Pertahankan |
| Dialog MPASI/AI | `ui/screen/health/` | Dialog | Pertahankan; samakan radius dan padding |
| `PosyanduDateBanner` | `ui/components/PosyanduDateBanner.kt` | Tanggal aktif dan status buka/tutup | Dipakai di Home Parent, Home Kader, dan daftar hadir; opsional klik |
| `AttendanceStatusChip` | `ui/components/PosyanduStatusChips.kt` | Status `registered`, `measured`, `canceled` | Warna dari token status di `Color.kt` |
| `ValidationStatusChip` | `ui/components/PosyanduStatusChips.kt` | Status `pending`, `verified`, `rejected` | Selalu tampil di kartu anak Posyandu |
| `LoadingState` / `EmptyState` / `ErrorState` | `ui/components/PosyanduStateViews.kt` | State standar layar baru | Gunakan ini, bukan spinner/teks ad hoc |
| `OpenPosyanduDateDialog` | `ui/screen/attendance/` | Buka/ubah tanggal | Default hari ini WITA; tanggal lampau ditolak |
| `ValidateChildDialog` | `ui/screen/attendance/` | Validasi identitas anak | Koreksi identitas, verifikasi, atau tolak dengan catatan |

Komponen baru yang dibutuhkan untuk fitur posyandu (sudah dibuat pada fase 5):

- `PosyanduDateBanner` — status tanggal buka/tutup.
- `AttendanceStatusChip` — `registered`, `measured`, `canceled`.
- `ValidationStatusChip` — status `pending`, `verified`, `rejected`.
- `MeasurementForm` — BB, TB, LK, LiLA.
- `EmptyState`, `LoadingState`, `ErrorState` — state standar.

## 5. Inventaris layar dan prioritas

### 5.1 Auth

| Layar | Route | Prioritas |
|---|---|---|
| Login | `login` | P0 |
| Register | `register` | P0 |
| Lupa password | `forgot-password` | P2 — layar ada, tautan di Login belum aktif |
| Ubah Password | `change-password` | P0 — sudah berfungsi |
| Wajib ganti password | `force-change-password` | P0 — login pertama tanpa tombol back |

### 5.2 Parent

| Layar | Route | Prioritas |
|---|---|---|
| Beranda Parent | `home_parent` | P0 |
| Profil anak | `profile-children/{id}` | P0 |
| Riwayat | `history` | P0 |
| Tambah anak | `add-children` | P1 |
| Ukur anak | `update-children` | P1 |
| Profil Parent | `profile-parent/{id}` | P1 |
| Detail | `detail` | P1 |
| Kesehatan/MPASI | `health`, `detail-mpasi/{id}` | P1 |
| Notifikasi | `notification` | P2 |
| Profil | `profile` | P2 |
| Daftar Hadir Posyandu | `attendance_parent` | P0 |
| Hasil pengukuran anak | `detail_child/{childId}` | P1 |

### 5.3 Kader

| Layar | Route | Prioritas |
|---|---|---|
| Beranda Kader | `home` | P0 |
| Daftar Parent | `parent` | P0 |
| Profil anak | `profile-children/{id}` | P0 |
| Riwayat | `history` | P0 |
| Detail | `detail` | P1 |
| Tambah anak | `add-children` | P1 |
| Ukur anak (legacy) | `update-children` | P1 |
| Profil Parent | `profile-parent/{id}` | P1 |
| Kesehatan/MPASI | `health`, `detail-mpasi/{id}` | P1 |
| Notifikasi | `notification` | P2 |
| Daftar Hadir Posyandu | `attendance_kader` | P0 |
| Walk-in | `walk_in/{date}` | P0 |
| Form pengukuran | `measure_attendance/{date}/{childId}` | P0 |

`update-children` tetap ada untuk kompatibilitas, tetapi bukan jalur pengukuran Posyandu. Tombol tengah bottom bar Kader sekarang membuka `attendance_kader`.

### 5.4 Pola layar Posyandu

- Urutan layar Kader: banner tanggal → ringkasan (Terdaftar / Belum ukur / Sudah ukur / Validasi) → aksi tanggal → pencarian dan filter → daftar per orang tua.
- Urutan layar Parent: banner tanggal → pilihan anak → tombol daftar → status per anak.
- Aksi yang tidak diizinkan aturan bisnis tidak ditampilkan sebagai tombol aktif; jika perlu dijelaskan, tampilkan teks alasan dari `PosyanduRules`.
- Form pengukuran tidak memiliki field tanggal, pencarian anak, atau opsi alat. Tanggal berasal dari entri daftar hadir.
- Status memakai chip, bukan warna latar kartu penuh, agar kartu tetap konsisten dengan kartu anak yang sudah ada.
- Semua tanggal yang ditampilkan memakai `WitaDate`; jangan memformat `LocalDate.now()` perangkat.
- Saat pengukuran lama sedang dimuat, input dan tombol simpan dinonaktifkan serta tampil teks "Memuat pengukuran sebelumnya...". Ini mencegah koreksi menimpa data sebelum nilainya terlihat.
- Elemen yang diuji UI memakai `testTag` stabil: `parent_*`, `kader_*`, `measurement_*`, `walkin_*`, dan `validate_*`. Jangan mengganti nama tag tanpa memperbarui test di `app/src/androidTest`.

## 6. Temuan audit UI

Angka di bawah dihitung dari 78 file Kotlin di `ui/` pada 7 Desember 2026.

| Temuan | Jumlah | Dampak |
|---|---:|---|
| Warna hardcoded (`Color.White/Black/Gray/LightGray/Red/Transparent`) | 168 | Sulit konsisten dan sulit diubah |
| Override `fontSize` langsung | 73 | Hierarki tipografi tidak terkontrol |
| `RoundedCornerShape` dengan angka langsung | 32 | Radius tidak seragam |
| `Toast.makeText` | 35 | Error/feedback tidak selalu terlihat di UI |
| `contentDescription` | 45 | Sebagian ikon belum punya label aksesibilitas |

Temuan lain:

1. `Theme.kt` hanya mengisi `primary`, `secondary`, dan `tertiary`. `DarkColorScheme` didefinisikan tetapi tidak pernah dipakai.
2. `Pink2` dan `Pink3` bernilai sama; beberapa nama warna masih nama lama (`statper`, `jalper`, `inkes`, `tpanak`, `bakunparent`, `exanak`).
3. `Type.kt` sebelumnya memakai `lineHeight = 14.sp` untuk semua style, termasuk `titleLarge` 22 sp; kini line height sudah proporsional (28/22/20 sp), tetapi override `fontSize` di layar masih perlu dirapikan bertahap.
4. `AppTopBar` memakai judul 16 sp; target berikutnya 18 sp dengan pola aksi yang konsisten.
5. `BottomBar` dan `BottomBarParent` menduplikasi struktur yang sama.
6. `HeaderParent` dan `HeaderKader` menduplikasi tombol aksi 32 dp.
7. Offset header memakai angka berbeda: `-40.dp` di Home Parent dan `-20.dp` di Home Kader.
8. Avatar kartu anak, riwayat pertumbuhan, daftar/detail orang tua, dan profil Parent sudah memakai avatar chibi lokal/preset (12 pilihan Parent); foto asli anak dan upload foto Parent belum ada (butuh keputusan Storage/DB).
9. Login menampilkan error lewat `Toast`; tautan lupa password masih menampilkan “Dalam Pengembangan” meskipun route dan layar `forgot-password` sudah ada.
10. `ForgotChangePasswordScreen.kt` berisi composable `ForgotPasswordScreen`; nama file perlu disamakan.
11. `update-children` masih ada sebagai jalur ukur legacy di samping `measure_attendance/{date}/{childId}`.

## 7. Aturan perubahan

### Wajib

- Tambahkan token ke `ui/theme` sebelum memakainya di layar.
- Gunakan `MaterialTheme.colorScheme` dan `MaterialTheme.typography`; jangan menulis `Color.*` baru di layar tanpa alasan.
- Gunakan spacing 4/8/12/16/20/24/32 dan radius yang ada di tabel.
- Pertahankan route, navigasi, dan logika bisnis.
- Sediakan state loading, empty, dan error yang terlihat di layar.
- Validasi input berformat (misalnya NIK 16 digit) memakai `isError` dan
  `supportingText` pada `TextFieldCustom`, bukan hanya `Toast`.
- Beri `contentDescription` untuk ikon yang bermakna.
- Ambil screenshot before/after untuk layar yang diubah.
- Jalankan build sebelum menandai task selesai.

### Dilarang

- Mengganti `applicationId` atau namespace.
- Mengubah alur navigasi hanya untuk merapikan tampilan.
- Menghapus komponen lama sebelum penggantinya dipakai.
- Menambah library UI baru tanpa diskusi.
- Menambah dark mode sebagai bagian MVP (skema gelap tetap disimpan, belum diaktifkan).

### Konvensi penamaan

- Warna semantik: `Primary`, `OnPrimary`, `Surface`, `SurfaceVariant`, `TextPrimary`, `TextSecondary`, `Outline`, `Error`.
- Spacing: `SpaceXS` sampai `Space3XL`.
- Komponen baru: nama peran, bukan nama layar (`AttendanceStatusChip`, bukan `KaderHomeChip`).

## 8. Urutan eksekusi UI

| Fase | Isi | Output |
|---|---|---|
| 0 | Build baseline + screenshot layar utama | Build debug dan unit test lolos 7 Des 2026; UI test emulator API 36 lolos 2 Des 2026; baseline screenshot belum dibuat |
| 1 | Token warna, tipografi, spacing, radius, elevation | `ui/theme` rapi |
| 2 | Komponen bersama: button, field, top bar, header, bottom bar, card | Komponen konsisten |
| 3 | Layar P0: Login, Register, Home Parent, Home Kader, Profil Anak, Riwayat | Layar utama membaik |
| 4 | Layar P1: tambah/ukur anak, profil, detail, kesehatan | Konsistensi menyeluruh |
| 5 | Layar posyandu baru | Banner, daftar hadir Parent/Kader, validasi, form ukur, walk-in sudah memakai guideline ini |

Fase 0–2 boleh berjalan paralel dengan pekerjaan database. Fase 3–4 menunggu komponen bersama selesai. Fase 5 menunggu DATA Android dan DB-08.

## 9. Checklist review UI

- [ ] Warna dari token, bukan hardcoded.
- [ ] Tipografi dari `MaterialTheme`, tanpa override ukuran.
- [ ] Spacing dan radius mengikuti tabel.
- [ ] Target sentuh minimal 48 dp.
- [ ] Teks minimal 12 sp dan kontras cukup.
- [ ] Loading, empty, dan error terlihat.
- [ ] Ikon penting punya `contentDescription`.
- [ ] Navigasi dan logika tidak berubah.
- [ ] Screenshot before/after tersedia.
- [ ] Build lolos.

## 10. Non-goals

- Redesign total atau mengganti identitas pink.
- Mengubah web admin.
- Menambah fitur baru dalam task UI.
- Mengaktifkan dark mode di MVP.
- Mengubah `applicationId` atau namespace package.

## 11. Cara memperbarui dokumen ini

- Perbarui saat token atau aturan komponen berubah.
- Tambahkan screenshot layar kunci ke `docs/ui-baseline/` saat perangkat tersedia.
- Catat pengecualian (jika ada) beserta alasannya.
- Jangan menduplikasi aturan bisnis dari `docs/PRD.md`; dokumen ini hanya mengatur visual.
