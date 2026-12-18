# QA Checklist — Smart Growth 1.2

Gunakan akun QA sementara. Semua uji tulis di **staging**
(`pghgmwprzlqmtfysoomf`). Production hanya boleh dibaca, kecuali operasi resmi
yang sudah disetujui pemilik.

## A. Persiapan

- [ ] Build yang diuji adalah release build, bukan debug.
- [ ] `local.properties` menunjuk ke staging untuk uji tulis.
- [ ] Akun Kader QA tersedia.
- [ ] Akun Parent QA tersedia.
- [ ] Data QA dicatat agar bisa dihapus setelah selesai.

## B. Login dan sesi

- [ ] Kader login dengan email lengkap.
- [ ] Parent login dengan email/username yang benar.
- [ ] Password salah menampilkan pesan aman, bukan crash.
- [ ] Logout lalu login ulang berhasil.
- [ ] Sesi kedaluwarsa/token invalid menampilkan pesan yang sesuai.

## C. Tanggal Posyandu (Kader)

- [ ] Buka tanggal baru berhasil.
- [ ] Ubah tanggal yang belum punya daftar hadir berhasil.
- [ ] Tutup tanggal berhasil.
- [ ] Buka ulang tanggal berhasil tanpa error palsu.
- [ ] Ubah tanggal yang **sudah punya** `attendance_items` ditolak dengan pesan jelas.
- [ ] Tanggal masa depan tidak bisa dipakai untuk daftar hadir/pengukuran.

## D. Pendaftaran anak (Parent)

- [ ] Menu “Tambah Anak” muncul untuk Parent.
- [ ] `childNo` terisi otomatis dan tidak bentrok.
- [ ] Simpan anak berhasil dan kembali ke Home.
- [ ] Anak baru muncul di daftar anak Parent.
- [ ] Anak baru berstatus pending di sisi Kader.
- [ ] Data anak yang tidak lengkap ditolak dengan pesan jelas.

## E. Validasi anak (Kader)

- [ ] Menu “Daftar Profil Anak” tampil di Home Kader; menu “Tambah Profile Anak” sudah tidak ada.
- [ ] Daftar menampilkan seluruh anak beserta chip status validasi.
- [ ] Filter “Perlu validasi” menampilkan anak `pending` dan `rejected`.
- [ ] Pencarian nama anak/orang tua bekerja.
- [ ] Validasi anak berhasil dari Daftar Profil Anak.
- [ ] Penolakan mewajibkan alasan.
- [ ] `verified_by` dan `verified_at` terisi benar.
- [ ] Anak yang sudah divalidasi tidak muncul lagi di filter “Perlu validasi”.
- [ ] Tombol “+ Tambah Profil Anak” membuka form dan kembali ke daftar setelah simpan.
- [ ] Daftar Hadir Posyandu tidak menampilkan tombol/dialog validasi.
- [ ] Anak belum verified di daftar hadir hanya menampilkan arahan ke Daftar Profil Anak.
- [ ] Setelah validasi, tombol “Ukur” muncul di daftar hadir.

## F. Daftar hadir dan pengukuran

- [ ] Parent bisa mendaftarkan lebih dari satu anak ke tanggal yang sama.
- [ ] Daftar hadir menampilkan dua anak dengan benar.
- [ ] Kader bisa menyimpan pengukuran pada tanggal pelaksanaan.
- [ ] Pengukuran menolak tanggal masa depan.
- [ ] Riwayat pengukuran menampilkan data yang baru disimpan.
- [ ] Grafik/riwayat tidak crash saat data kosong.

## F1. Grafik pertumbuhan

- [ ] Grafik default **TB/U**; chip **BB/TB, BB/U, TB/U, LK/U** bisa dipilih dan tidak crash.
- [ ] Mode Kader di Statistik/Riwayat Pertumbuhan: daftar anak langsung tampil memenuhi layar sampai bawah (tidak terpotong, tanpa teks “Silahkan pilih Profile Anak”), dikelompokkan dengan header nama orang tua, dan pencarian nama anak/orang tua berfungsi.
- [ ] Setelah anak dipilih dari daftar, pemilih menyusut menjadi bar ringkas berisi nama anak + tombol “Ganti” (tanpa label “Pilih Profile Anak”, search, atau daftar) dan grafik/riwayat menampilkan data anak tersebut.
- [ ] Menekan “Ganti” membuka kembali daftar penuh sampai bawah; memilih anak lain menyusut kembali ke bar ringkas.
- [ ] Mode Parent: daftar anak milik sendiri (tanpa header orang tua) + pencarian nama anak, bukan dropdown.
- [ ] Pindah-pindah chip bolak-balik (termasuk indikator yang belum punya data pengukuran) tidak lag, stuck, atau menutup aplikasi.
- [ ] Grafik TB/U menampilkan pita zona Normal, Pendek, Sangat Pendek, dan Tinggi.
- [ ] Seluruh riwayat pengukuran tampil sebagai garis dan titik; titik terbaru lebih besar.
- [ ] Grafik BB/U, LK/U, dan BB/TB memakai kurva referensi netral tanpa pita zona.
- [ ] Legenda “Kurva referensi WHO” dan “Data anak” selalu terlihat.
- [ ] Kartu status TB/U menampilkan indikator bahasa awam (“Terindikasi stunting berat”, “Terindikasi stunting”, atau “Tidak terindikasi stunting (tinggi)”) di atas HAZ dan kategori Permenkes; aksi “Lihat rekomendasi gizi” membuka dialog.
- [ ] Kartu status BB/TB menampilkan pesan netral “status numerik belum tersedia” (bukan label Kurus/Gemuk), sedangkan grafik kurva WHO BB/TB tetap tampil.
- [ ] Jika Rekomendasi AI gagal/tidak tersedia, dialog menampilkan “Rekomendasi AI belum terhubung. Coba lagi nanti.”

## F2. Informasi Kesehatan dan Notifikasi

- [ ] Daftar Resep MPASI menampilkan foto resep sesuai item dari `recipes.image_url`, bukan kotak placeholder abu-abu.
- [ ] Detail Resep menampilkan foto resep yang dipilih; saat offline/gagal dimuat, tampil fallback foto lokal tanpa crash.
- [ ] Detail Resep memakai latar `PageBackground`, top bar “Detail Resep”, judul resep + chip usia, dan kartu section untuk Bahan, Bumbu, Cara Membuat (langkah bernomor), Buah, serta Kandungan Gizi; section kosong tidak tampil.
- [ ] Saat memuat, Detail Resep menampilkan indikator loading di tengah; saat gagal, tampil pesan + tombol “Coba Lagi” yang memuat ulang resep.
- [ ] Layar Notifikasi memakai latar `PageBackground`, header bagian pink lembut, kartu putih berborder, indikator status semantik (hijau/kuning/merah lembut), serta label “Notifikasi”, “Hari Ini”, dan “Kemarin”.
- [ ] Teks notifikasi dan waktu tetap terbaca dan tidak terpotong aneh pada ukuran layar kecil.

## G. Akun Parent oleh Kader

- [ ] Form “Buat Akun” mewajibkan NIK 16 digit, telepon, dan alamat.
- [ ] Tombol simpan nonaktif jika data belum lengkap.
- [ ] Kader berhasil membuat akun Parent.
- [ ] Profil `public.users` memiliki role `Parent`.
- [ ] `must_change_password=true` di metadata auth.
- [ ] Parent baru bisa login dengan password awal.
- [ ] Login pertama memaksa ganti password.
- [ ] Parent tidak bisa membuat akun Parent lain (403).
- [ ] Email duplikat ditolak dengan pesan “sudah terdaftar”.
- [ ] Field wajib kurang / format email salah ditolak dengan pesan jelas.

## H. Edit profil

- [ ] Form ukur anak menampilkan label `LK (cm)` dan `LiLA (cm)` sejajar/simetris (tidak wrapping berbeda).
- [ ] Header beranda Parent menampilkan avatar preset Parent di samping ikon notifikasi (bukan lingkaran abu-abu) dan mengetuknya membuka layar Profile.
- [ ] Avatar kartu anak di beranda, header Profile Anak, riwayat pertumbuhan, dan kartu anak di detail orang tua tampil sesuai gender (`L` laki-laki / `P` perempuan / netral) dan tidak ada lingkaran abu-abu kosong.
- [ ] Daftar Orang Tua (Kader) dan detail Profile Orang Tua menampilkan avatar chibi (tidak blank).
- [ ] Avatar Parent di layar Profile dapat diketuk → dialog "Pilih Foto Profil" menampilkan grid 12 preset chibi (Ayah, Ibu, Netral, Ibu Hijab, Hijab Krem, Ayah Peci, Ayah Kacamata, Ibu Kuncir, Ibu Kacamata, Ayah Kumis, Nenek, Kakek) dan bisa di-scroll.
- [ ] Memilih preset mengganti avatar dan tetap tersimpan setelah aplikasi ditutup-buka kembali di perangkat yang sama.
- [ ] Pilihan avatar Parent terpisah per akun (logout lalu login akun lain tidak memakai avatar akun sebelumnya).
- [ ] Parent bisa mengubah nama, NIK, KK, telepon, alamat.
- [ ] Perubahan tersimpan dan tampil setelah reload.
- [ ] Simpan tanpa perubahan menampilkan “Tidak ada perubahan”.
- [ ] Parent tidak bisa mengubah role.
- [ ] Parent tidak bisa mengubah profil user lain.
- [ ] Kader bisa mengubah profil Parent.
- [ ] Error jaringan menampilkan pesan aman.

Catatan A1: mengganti email profil hanya mengubah `public.users.email`.
Email login di `auth.users` **tidak ikut berubah**. Jangan menandai ini sebagai
regresi; ini keterbatasan yang sudah disepakati.

## I. Keamanan dan log

- [ ] Password tidak muncul di log.
- [ ] Token/Authorization tidak muncul di log.
- [ ] Service role key tidak ada di APK/log.
- [ ] `keystore.properties` dan `*.jks` tidak masuk Git.
- [ ] Tidak ada kredensial di commit.

## J. Kondisi gagal

- [ ] Mode pesawat/offline: pesan jelas, tidak crash.
- [ ] Server 401/403/404: pesan jelas, bukan stack trace.
- [ ] Rotasi layar saat form terbuka tidak menghilangkan data penting.
- [ ] Proses mati di tengah simpan tidak membuat data setengah jadi.

## K. Pembersihan setelah uji

- [ ] Hapus akun Parent QA.
- [ ] Hapus profil dan auth user QA.
- [ ] Hapus anak/kehamilan/pengukuran/daftar hadir QA.
- [ ] Verifikasi baseline staging kembali.
- [ ] Kembalikan `local.properties` ke production.
- [ ] Build ulang APK production bila perlu.

## L. Hasil

Catat:

```text
Tanggal:
Build/versionCode:
Perangkat:
Penguji:
Lulus:
Gagal:
Catatan:
```
