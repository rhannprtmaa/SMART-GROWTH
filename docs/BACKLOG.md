# Backlog

Dokumen ini hanya untuk item yang **belum masuk sprint aktif**.
Task yang sudah dijadwalkan tetap berada di [`TASK-BREAKDOWN.md`](TASK-BREAKDOWN.md).

**Terakhir diperbarui:** 30 November 2026

## Aturan

- Jangan menyalin task yang sudah ada di task breakdown.
- Setiap item harus punya pemicu kapan dikerjakan.
- Item yang sudah selesai dipindahkan ke task breakdown atau dihapus.
- Backlog bukan pengganti PRD; keputusan produk tetap dicatat di PRD.

## 1. Keamanan

| ID | Item | Prioritas | Pemicu | Referensi |
|---|---|---|---|---|
| BL-01 | Aktifkan RLS 6 tabel resep dan tambahkan policy SELECT | Kritis | Sebelum rilis publik | Audit 2026-11-30 |
| BL-02 | Verifikasi backend register/update memakai service role | Tinggi | Sebelum migrasi `harden_users` | Audit 2026-11-30 |

Catatan BL-01: tabel yang dimaksud adalah `recipes`, `recipe_ingredients`, `recipe_steps`, `recipe_nutritions`, `fruits`, dan `recipe_spice`. Jangan aktifkan RLS tanpa policy karena aplikasi akan gagal membaca resep.

## 2. Fase 2

| ID | Item | Prioritas | Pemicu | Referensi |
|---|---|---|---|---|
| BL-03 | Dukungan device/IoT | Fase 2 | MVP stabil | PRD |
| BL-04 | Mode offline | Fase 2 | MVP stabil | PRD |

## 3. Keputusan produk tertunda

| ID | Item | Prioritas | Pemicu | Referensi |
|---|---|---|---|---|
| BL-05 | Kebijakan membuka kembali tanggal `closed` | Tinggi | Sebelum implementasi kader | PRD Q-01 |
| BL-06 | Kebijakan ubah tanggal setelah ada entri | Tinggi | Sebelum implementasi kader | PRD Q-02 |
| BL-07 | Parent melihat tanggal terakhir yang sudah ditutup | Sedang | Sebelum UI parent | PRD Q-03 |
| BL-08 | Kebijakan koreksi pengukuran | Tinggi | Sebelum fitur ukur | PRD Q-04 |
| BL-09 | Kader mengubah identitas anak yang sudah `verified` | Sedang | Sebelum validasi anak | PRD Q-05 |
| BL-10 | Format NIK dan aturan anak tanpa NIK | Sedang | Sebelum validasi anak | PRD Q-07 |
| BL-11 | Alur pembuatan akun kader | Tinggi | Sebelum rilis kader | PRD Q-08 |
| BL-12 | Tampilan anak `rejected` di daftar hadir | Sedang | Sebelum UI validasi | PRD Q-09 |
| BL-13 | Dukungan beberapa kader pengukur | Rendah | Setelah MVP | PRD Q-10 |
| BL-14 | Auto-close tanggal posyandu | Rendah | Setelah MVP | PRD Q-11 |

## 4. Teknis

| ID | Item | Prioritas | Pemicu | Referensi |
|---|---|---|---|---|
| BL-15 | Sinkronkan PRD Q-06 dengan keputusan backfill baseline | Sedang | Sebelum migrasi `posyandu_core` | Keputusan audit 2026-11-30 |

Catatan BL-15: keputusan yang diambil adalah **histori + backfill baseline**, bukan menunda backfill ke fase 2 seperti rekomendasi awal PRD Q-06.

## Tidak termasuk backlog

Item berikut sudah ada di task breakdown dan tidak perlu diduplikasi:

- `AppTopBar` dan route menu ganda → FND-03
- Logging sensitif → FND-04
- Filter `ChildService.getAllChild()` → task data layer
- Migrasi `posyandu_dates`, `attendance_items`, RLS, dan RPC → DB-01 dan seterusnya
- Backup dan restore sebelum migrasi → FND-01
