# Backlog

Dokumen ini hanya untuk item yang **belum masuk sprint aktif**.
Task yang sudah dijadwalkan tetap berada di [`TASK-BREAKDOWN.md`](TASK-BREAKDOWN.md).

**Terakhir diperbarui:** 3 Desember 2026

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

Catatan: keputusan Q-01 sampai Q-11 sudah dijawab di PRD dan sudah
diimplementasikan, sehingga item keputusan produk tertunda dihapus dari
backlog.

## 3. Teknis

| ID | Item | Prioritas | Pemicu | Referensi |
|---|---|---|---|---|

## Tidak termasuk backlog

Item berikut sudah ada di task breakdown dan tidak perlu diduplikasi:

- `AppTopBar` dan route menu ganda → FND-03
- Logging sensitif → FND-04
- Filter `ChildService.getAllChild()` → task data layer
- Migrasi `posyandu_dates`, `attendance_items`, RLS, dan RPC → DB-01 dan seterusnya
- Backup dan restore sebelum migrasi → FND-01
