-- Rollback : 202611300004_children_validation
-- Tujuan   : Menghapus kolom validasi dan armCm dari children
-- Warning  : Rollback menghapus status validasi yang sudah diisi kader.
--            Pastikan backup tersedia sebelum rollback di production.

alter table public.children
  drop constraint if exists children_validation_status_check;

alter table public.children
  drop column if exists verification_note,
  drop column if exists verified_at,
  drop column if exists verified_by,
  drop column if exists validation_status,
  drop column if exists "armCm";
