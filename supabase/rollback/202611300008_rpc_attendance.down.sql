-- Rollback : 202611300008_rpc_attendance
-- Tujuan   : Menghapus RPC tanggal/daftar hadir dan memulihkan grant tulis
--            langsung ke keadaan DB-06.
-- Warning  : Setelah rollback, aturan bisnis tanggal dan pendaftaran hanya
--            dijaga RLS. Jangan jalankan di production tanpa alasan darurat.

drop function if exists public.cancel_attendance(date, integer);
drop function if exists public.register_attendance(date, integer[]);
drop function if exists public.reopen_posyandu_date(bigint);
drop function if exists public.close_posyandu_date(bigint);
drop function if exists public.update_posyandu_date(bigint, date);
drop function if exists public.open_posyandu_date(date);

grant select, insert, update, delete on table public.posyandu_dates to authenticated;
grant select, insert, update, delete on table public.attendance_items to authenticated;

grant usage, select on sequence public.posyandu_dates_id_seq to authenticated;
grant usage, select on sequence public.attendance_items_id_seq to authenticated;
