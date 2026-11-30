# Rollback

Rollback bersifat manual karena Supabase migration forward-only.

Aturan:

- Nama file mengikuti migrasi: `YYYYMMDDHHMM_description.down.sql`.
- Rollback tidak boleh menghapus data yang masih dipakai tanpa backup.
- Uji rollback di staging atau database hasil restore.
- Catat rollback yang dijalankan di laporan rilis.

Contoh:

```text
202611300001_harden_users.down.sql
```
