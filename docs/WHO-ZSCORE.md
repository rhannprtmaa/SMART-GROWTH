# WHO Z-Score (HAZ) di Smart Growth

Dokumen ini menjelaskan **di mana bagian WHO Z-Score berada**, **bagaimana cara kerjanya**, dan **bagaimana membuktikannya** saat aplikasi diuji atau ditanyakan penguji.

## 1. Ringkasan

Aplikasi menghitung **HAZ (Height-for-Age Z-Score / TB/U)** secara lokal memakai:

- tabel **LMS WHO Child Growth Standards 2006** untuk usia 0-60 bulan,
- rumus LMS WHO,
- ambang kategori **Permenkes No. 2 Tahun 2020**.

Hasilnya ditampilkan sebagai **nilai HAZ + kategori stunting** pada kartu status di layar Statistik Pertumbuhan, tepatnya saat grafik **TB / Usia** dipilih.

Perhitungan ini **bukan** hasil AI. AI hanya memberi rekomendasi gizi tambahan. HAZ dihitung deterministik dari tinggi badan, usia, dan jenis kelamin anak.

## 2. Di mana hasilnya terlihat di aplikasi

1. Masuk sebagai Kader atau Parent.
2. Pilih anak.
3. Buka **Statistik Pertumbuhan** / **Laporan Pertumbuhan**.
4. Geser grafik sampai judulnya **TB / Usia**.
5. Kartu status akan menampilkan contoh:

```text
HAZ -2,00 (Pendek)
Status stunting (WHO Z-Score TB/U): Pendek. Nilai HAZ antara -3 SD dan kurang dari -2 SD ...
```

Jika data tidak lengkap, kartu tidak menampilkan kategori palsu. Kartu akan berbunyi:

- `Data tinggi belum tersedia`, atau
- `Di luar cakupan WHO` untuk usia di luar 0-60 bulan.

## 3. Di mana kodenya

| File | Isi |
|---|---|
| `app/src/main/java/id/co/raihan/smartgrowth/data/health/WhoHazLms.kt` | Tabel LMS length/height-for-age WHO 2006 untuk laki-laki dan perempuan, 0-60 bulan |
| `app/src/main/java/id/co/raihan/smartgrowth/data/health/WhoZScore.kt` | Rumus z-score LMS, validasi input, dan klasifikasi HAZ |
| `app/src/main/java/id/co/raihan/smartgrowth/ui/components/GrowthStatus.kt` | Mengubah hasil HAZ menjadi judul/deskripsi kartu status |
| `app/src/main/java/id/co/raihan/smartgrowth/ui/components/GrowthStatusCard.kt` | Kartu status yang dipakai layar statistik; punya preview `PreviewHazStatusCard` |
| `app/src/main/java/id/co/raihan/smartgrowth/ui/screen/detail/StatisticContent.kt` | Menghitung HAZ saat grafik TB/U dipilih dan menampilkannya di kartu |
| `app/src/test/java/id/co/raihan/smartgrowth/data/health/WhoZScoreTest.kt` | Unit test rumus, batas kategori, data tidak valid, dan validasi tabel LMS |

Fungsi utama yang bisa ditunjukkan ke penguji:

```kotlin
// WhoZScore.kt
fun assessHaz(gender: String?, ageMonths: Int, heightCm: Double?): HazAssessment
fun calculateZScore(heightCm: Double, lms: Lms): Double
fun classifyHaz(zScore: Double): HazCategory
```

## 4. Alur perhitungan

```text
tinggi badan (cm) + jenis kelamin + usia saat ukur (bulan)
        |
        v
cari baris LMS sesuai jenis kelamin dan usia (0-60 bulan)
        |
        v
Z = ((TB / M)^L - 1) / (L * S)      jika L != 0
Z = ln(TB / M) / S                  jika L = 0
        |
        v
kategori HAZ
```

Kode memakai usia penuh dalam bulan dari `child.ageResult.totalMonths`, yaitu usia saat tanggal pengukuran, bukan usia saat aplikasi dibuka.

## 5. Sumber tabel LMS

Tabel berasal dari **WHO Child Growth Standards 2006, length/height-for-age**:

- https://www.who.int/tools/child-growth-standards/standards/length-height-for-age
- Tabel LMS yang dipakai diunduh dari:
  https://raw.githubusercontent.com/rcpch/growth-references/main/who2006/WHO2006.csv

Untuk indikator height-for-age, nilai **L = 1,0** pada semua baris. Nilai **M** adalah median tinggi badan dan **S** adalah koefisien variasi.

### Batas length dan height

WHO membedakan:

- **length** untuk anak di bawah 2 tahun (diukur berbaring),
- **height** untuk anak 2 tahun ke atas (diukur berdiri).

Aplikasi belum menyimpan metode pengukuran. Karena itu tabel disusun:

- bulan 0-24 memakai **length-for-age**,
- bulan 25-60 memakai **height-for-age**.

Bulan 24 memakai nilai length agar konsisten dengan grafik TB/U yang sudah ada di aplikasi (median laki-laki 24 bulan = 87,1 cm). Perbedaan length dan height sekitar 0,7 cm. Batas ini perlu ditulis sebagai keterbatasan di artikel.

## 6. Kategori

| HAZ | Kategori |
|---|---|
| < -3 SD | Sangat Pendek (severely stunted) |
| -3 SD sampai < -2 SD | Pendek (stunted) |
| -2 SD sampai +2 SD | Normal |
| > +2 SD | Tinggi |

Ambang stunting utama adalah **HAZ < -2 SD**. Nilai Z memakai referensi WHO 2006, sedangkan ambang kategori mengikuti Permenkes No. 2 Tahun 2020.

## 7. Bukti validasi

Unit test memeriksa dua hal:

1. **Rumus** menghasilkan HAZ yang benar untuk contoh tinggi badan yang diketahui.
2. **Tabel LMS** dapat menghasilkan kembali 7 garis SD pada grafik TB/U yang sudah dipakai aplikasi, untuk kedua jenis kelamin dan usia 0-60 bulan.

Contoh hasil:

| Jenis kelamin | Usia | Tinggi | HAZ | Kategori |
|---|---|---|---|---|
| L | 24 bulan | 87,1 cm | -0,005 | Normal |
| L | 24 bulan | 81,0 cm | -2,002 | Pendek |
| L | 24 bulan | 78,0 cm | -2,984 | Pendek |
| L | 24 bulan | 77,0 cm | -3,311 | Sangat Pendek |
| P | 24 bulan | 85,7 cm | -0,005 | Normal |
| P | 24 bulan | 79,2 cm | -2,019 | Pendek |
| P | 24 bulan | 76,0 cm | -3,011 | Sangat Pendek |

Catatan: tabel lapangan WHO membulatkan garis -2 SD perempuan 24 bulan menjadi 79,3 cm. Dengan nilai LMS penuh, 79,3 cm menghasilkan HAZ -1,988 sehingga masih **Normal** karena ambangnya `< -2`. Contoh 79,2 cm dipakai untuk menunjukkan kategori Pendek.

Cara menjalankan test:

```bat
gradlew.bat testDebugUnitTest --tests "id.co.raihan.smartgrowth.data.health.WhoZScoreTest"
```

Kartu status juga bisa dirender tanpa login lewat preview Compose:

```bat
android preview render :app --fqn id.co.raihan.smartgrowth.ui.components.GrowthStatusCardKt.PreviewHazStatusCard -o out
```

## 8. Jawaban singkat untuk penguji

**Tanya: Di mana bagian WHO Z-Score-nya?**

> Ada di `data/health/WhoZScore.kt` untuk rumus dan kategori, serta `data/health/WhoHazLms.kt` untuk tabel LMS WHO 2006. Hasilnya ditampilkan di kartu status pada grafik TB/U di `StatisticContent.kt`.

**Tanya: Apakah z-score ini hasil AI?**

> Bukan. HAZ dihitung lokal dan deterministik memakai tabel LMS WHO 2006. AI hanya fitur tambahan untuk rekomendasi gizi, bukan sumber nilai z-score.

**Tanya: Bagaimana membuktikan tabelnya benar?**

> Unit test `WhoZScoreTest` mencocokkan tabel LMS dengan 7 garis SD pada grafik TB/U aplikasi untuk usia 0-60 bulan dan kedua jenis kelamin. Ada juga test batas kategori dan data tidak valid.

**Tanya: Mengapa anak 24 bulan memakai length, bukan height?**

> Aplikasi belum mencatat posisi pengukuran. Bulan 24 memakai length agar konsisten dengan grafik yang sudah ada. Ini keterbatasan yang ditulis di artikel; perbedaan length dan height sekitar 0,7 cm.

**Tanya: Apa arti HAZ -2,34?**

> Tinggi anak berada 2,34 simpangan baku di bawah median tinggi anak seusianya menurut WHO 2006. Karena di bawah -2 SD, anak masuk kategori Pendek (stunted).

## 9. Batasan yang perlu ditulis di artikel

1. Perhitungan memakai satu pengukuran terakhir, bukan tren longitudinal.
2. Usia dibulatkan ke bulan penuh.
3. Metode length vs height tidak dibedakan; batas tabel dijelaskan di atas.
4. Tidak ada koreksi prematuritas atau usia gestasi.
5. Kualitas data bergantung pada pengukuran kader.
6. Ini **skrining**, bukan diagnosis medis.
7. HAZ hanya indikator TB/U; WAZ (BB/U) dan WHZ (BB/TB) belum dihitung numerik.
