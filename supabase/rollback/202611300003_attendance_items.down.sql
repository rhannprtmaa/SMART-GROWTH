-- Rollback : 202611300003_attendance_items
-- Tujuan   : Menghapus tabel attendance_items dan trigger updated_at
-- Warning  : Tabel ini belum menyimpan data produksi saat rollback dijalankan.

drop trigger if exists attendance_items_set_updated_at on public.attendance_items;
drop table if exists public.attendance_items;
