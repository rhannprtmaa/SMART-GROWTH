-- Rollback : 202611300009_rpc_measurement
-- Tujuan   : Menghapus RPC validasi/walk-in/pengukuran DB-08.
-- Catatan  : Migrasi DB-08 tidak mengubah grant tabel, sehingga rollback tidak
--            perlu memulihkan hak akses tabel. Jalur tulis langsung lama tetap
--            seperti sebelum migrasi.
--            Pencabutan EXECUTE anon pada RPC DB-07 sengaja tidak dipulihkan
--            karena grant tersebut tidak diperlukan dan hanya warisan default
--            privilege.

drop function if exists public.save_measurement(date, integer, double precision, double precision, double precision, double precision, text, text);
drop function if exists public.add_walk_in(date, integer);
drop function if exists public.reject_child(integer, text);
drop function if exists public.verify_child(integer, text, text, public.gender, date, text);
