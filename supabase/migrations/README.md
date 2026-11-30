# Migrations

Migrasi disimpan dengan format:

```text
YYYYMMDDHHMM_description.sql
```

Contoh:

```text
202611300001_harden_users.sql
202611300002_posyandu_core.sql
```

Aturan:

- Satu migrasi fokus pada satu tujuan.
- Jangan mengubah migrasi yang sudah dijalankan di staging/production.
- Setiap migrasi punya rollback di `../rollback/`.
- Sertakan query verifikasi di akhir migrasi.
- Uji di staging atau database hasil restore sebelum production.

Buat file baru dengan:

```powershell
npx supabase migration new nama_migrasi
```
