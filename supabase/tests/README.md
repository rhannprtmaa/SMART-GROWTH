# SQL test suite

## Prasyarat

- Database lokal/staging sudah menerima migrasi `202611300001` sampai `202611300009`.
- Role `anon`, `authenticated`, dan `service_role` tersedia.
- Fungsi `auth.uid()` dan `auth.role()` tersedia (Supabase lokal atau staging tiruan).
- `service_role` memiliki `BYPASSRLS` (default di Supabase; di staging manual perlu `alter role service_role bypassrls`).

## Menjalankan

```bash
psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f supabase/tests/posyandu_smoke.sql
psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f supabase/tests/web_contract.sql
```

Untuk staging lokal proyek ini:

```powershell
& "$env:LOCALAPPDATA\Temp\opencode\pg17\pgsql\bin\psql.exe" `
  -h 127.0.0.1 -p 55432 -U postgres -d smart_growth_staging `
  -f supabase/tests/posyandu_smoke.sql

& "$env:LOCALAPPDATA\Temp\opencode\pg17\pgsql\bin\psql.exe" `
  -h 127.0.0.1 -p 55432 -U postgres -d smart_growth_staging `
  -f supabase/tests/web_contract.sql
```

Tes berjalan dalam satu transaksi dan diakhiri `ROLLBACK`, jadi data uji tidak
tertinggal. Jangan jalankan terhadap production.

## Cakupan

`posyandu_smoke.sql` memeriksa:

- Hanya satu tanggal `open`; tanggal yang sudah punya baris ditolak.
- Submit ulang daftar hadir tidak membuat duplikat.
- Unique constraint `(attendance_date, child_id)` dan `(children_id, measure_date)`.
- Parent hanya melihat anak/daftar hadir miliknya.
- Parent tidak bisa menulis measurement/attendance langsung atau memanggil RPC kader.
- Anak `verified` terkunci; Parent tidak bisa mengubah `validation_status`.
- Pengukuran wajib dari daftar hadir dan anak `verified`.
- Koreksi pengukuran memakai baris yang sama.
- Walk-in, walk-in ganda, entri `canceled`, dan pembatalan.
- Tanggal `closed` menolak pendaftaran, walk-in, pengukuran, dan pembatalan Parent.
- Kader tetap bisa merapikan entri pada tanggal `closed`.
- Anon tidak melihat data; `service_role` bypass RLS.

`web_contract.sql` memeriksa kompatibilitas web lama:

- Insert measurement gaya lama (hanya kolom lama) sebagai Admin.
- Trigger mengisi `measure_date`, `source`, dan `created_at`.
- Query dashboard/ekspor lama membaca pengukuran baru dan baris `migration`.
- Parent membaca pengukuran anak sendiri.

Kontrak lengkap dan checklist web ada di `docs/WEB-CONTRACT.md`.

Suite rinci per migrasi (DB-06/DB-07/DB-08) masih tersimpan sebagai catatan uji di
`docs/SCHEMA.md`. Saat ini belum ada pgTAP; suite memakai `DO` + `RAISE` agar
kegagalan langsung menghentikan `psql`.
