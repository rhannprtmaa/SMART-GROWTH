-- Rollback : 202611300002_posyandu_dates
-- Tujuan   : Menghapus tabel posyandu_dates dan trigger updated_at
-- Warning  : Tabel ini belum menyimpan data produksi saat rollback dijalankan.

drop trigger if exists posyandu_dates_set_updated_at on public.posyandu_dates;
drop table if exists public.posyandu_dates;
drop function if exists public.set_updated_at();
