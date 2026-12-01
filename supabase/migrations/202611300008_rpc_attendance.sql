-- Migration : 202611300008_rpc_attendance
-- Tujuan    : RPC tanggal posyandu dan daftar hadir
-- Depends   : 202611300007_rls
-- Rollback  : supabase/rollback/202611300008_rpc_attendance.down.sql
--
-- CATATAN:
-- Semua fungsi adalah SECURITY DEFINER milik postgres, sehingga melewati RLS.
-- Karena itu setiap fungsi memeriksa auth.uid(), role, status tanggal, dan
-- kepemilikan anak secara manual.
--
-- Setelah migrasi ini, authenticated hanya boleh SELECT langsung pada
-- posyandu_dates dan attendance_items. Semua penulisan lewat RPC di bawah.
-- service_role tetap memegang grant penuh untuk import/operasional.

-- 1. Buka tanggal posyandu.
create or replace function public.open_posyandu_date(p_date date)
returns public.posyandu_dates
language plpgsql
security definer
set search_path = public, pg_temp
as $function$
declare
  v_today date := (now() at time zone 'Asia/Makassar')::date;
  v_row public.posyandu_dates;
  v_existing public.posyandu_dates;
  v_open public.posyandu_dates;
begin
  if auth.uid() is null then
    raise exception 'Sesi login tidak valid' using errcode = '42501';
  end if;

  if not public.is_kader() then
    raise exception 'Hanya kader yang dapat membuka tanggal posyandu'
      using errcode = '42501';
  end if;

  if p_date is null then
    raise exception 'Tanggal posyandu wajib diisi' using errcode = '22023';
  end if;

  if p_date < v_today then
    raise exception 'Tanggal posyandu tidak boleh di masa lalu'
      using errcode = '22023';
  end if;

  select * into v_existing
  from public.posyandu_dates
  where posyandu_date = p_date;

  if found then
    raise exception 'Tanggal % sudah ada dengan status %. Buka kembali tanggal tersebut atau pilih tanggal lain.',
      p_date, v_existing.status
      using errcode = '23505';
  end if;

  select * into v_open
  from public.posyandu_dates
  where status = 'open';

  if found then
    raise exception 'Masih ada tanggal % yang terbuka. Tutup terlebih dahulu sebelum membuka tanggal baru.',
      v_open.posyandu_date
      using errcode = '23505';
  end if;

  begin
    insert into public.posyandu_dates (posyandu_date, status, opened_by)
    values (p_date, 'open', auth.uid())
    returning * into v_row;
  exception when unique_violation then
    raise exception 'Tanggal posyandu sudah ada atau masih ada tanggal lain yang terbuka'
      using errcode = '23505';
  end;

  return v_row;
end;
$function$;

-- 2. Ubah tanggal selama belum ada entri daftar hadir.
create or replace function public.update_posyandu_date(p_id bigint, p_new_date date)
returns public.posyandu_dates
language plpgsql
security definer
set search_path = public, pg_temp
as $function$
declare
  v_row public.posyandu_dates;
  v_other public.posyandu_dates;
begin
  if auth.uid() is null then
    raise exception 'Sesi login tidak valid' using errcode = '42501';
  end if;

  if not public.is_kader() then
    raise exception 'Hanya kader yang dapat mengubah tanggal posyandu'
      using errcode = '42501';
  end if;

  if p_id is null or p_new_date is null then
    raise exception 'Tanggal posyandu wajib diisi' using errcode = '22023';
  end if;

  select * into v_row
  from public.posyandu_dates
  where id = p_id
  for update;

  if not found then
    raise exception 'Tanggal posyandu tidak ditemukan' using errcode = 'P0002';
  end if;

  if exists (
    select 1
    from public.attendance_items
    where attendance_date = v_row.posyandu_date
  ) then
    raise exception 'Tanggal tidak dapat diubah karena sudah ada entri daftar hadir'
      using errcode = '23514';
  end if;

  if v_row.posyandu_date = p_new_date then
    return v_row;
  end if;

  select * into v_other
  from public.posyandu_dates
  where posyandu_date = p_new_date
    and id <> p_id;

  if found then
    raise exception 'Tanggal % sudah punya baris tersendiri', p_new_date
      using errcode = '23505';
  end if;

  begin
    update public.posyandu_dates
    set posyandu_date = p_new_date
    where id = p_id
    returning * into v_row;
  exception when unique_violation then
    raise exception 'Tanggal % sudah punya baris tersendiri', p_new_date
      using errcode = '23505';
  end;

  return v_row;
end;
$function$;

-- 3. Tutup pendaftaran.
create or replace function public.close_posyandu_date(p_id bigint)
returns public.posyandu_dates
language plpgsql
security definer
set search_path = public, pg_temp
as $function$
declare
  v_row public.posyandu_dates;
begin
  if auth.uid() is null then
    raise exception 'Sesi login tidak valid' using errcode = '42501';
  end if;

  if not public.is_kader() then
    raise exception 'Hanya kader yang dapat menutup tanggal posyandu'
      using errcode = '42501';
  end if;

  select * into v_row
  from public.posyandu_dates
  where id = p_id
  for update;

  if not found then
    raise exception 'Tanggal posyandu tidak ditemukan' using errcode = 'P0002';
  end if;

  if v_row.status = 'closed' then
    return v_row;
  end if;

  update public.posyandu_dates
  set status = 'closed',
      closed_by = auth.uid(),
      closed_at = now()
  where id = p_id
  returning * into v_row;

  return v_row;
end;
$function$;

-- 4. Buka kembali tanggal yang sudah ditutup.
create or replace function public.reopen_posyandu_date(p_id bigint)
returns public.posyandu_dates
language plpgsql
security definer
set search_path = public, pg_temp
as $function$
declare
  v_row public.posyandu_dates;
  v_open public.posyandu_dates;
begin
  if auth.uid() is null then
    raise exception 'Sesi login tidak valid' using errcode = '42501';
  end if;

  if not public.is_kader() then
    raise exception 'Hanya kader yang dapat membuka kembali tanggal posyandu'
      using errcode = '42501';
  end if;

  select * into v_row
  from public.posyandu_dates
  where id = p_id
  for update;

  if not found then
    raise exception 'Tanggal posyandu tidak ditemukan' using errcode = 'P0002';
  end if;

  if v_row.status = 'open' then
    return v_row;
  end if;

  select * into v_open
  from public.posyandu_dates
  where status = 'open'
    and id <> p_id;

  if found then
    raise exception 'Masih ada tanggal % yang terbuka. Tutup terlebih dahulu sebelum membuka tanggal ini.',
      v_open.posyandu_date
      using errcode = '23505';
  end if;

  begin
    update public.posyandu_dates
    set status = 'open',
        opened_by = auth.uid(),
        opened_at = now(),
        closed_by = null,
        closed_at = null
    where id = p_id
    returning * into v_row;
  exception when unique_violation then
    raise exception 'Masih ada tanggal lain yang terbuka'
      using errcode = '23505';
  end;

  return v_row;
end;
$function$;

-- 5. Parent mendaftarkan satu atau lebih anaknya.
create or replace function public.register_attendance(p_date date, p_child_ids integer[])
returns setof public.attendance_items
language plpgsql
security definer
set search_path = public, pg_temp
as $function$
declare
  v_today date := (now() at time zone 'Asia/Makassar')::date;
  v_date public.posyandu_dates;
  v_requested integer;
  v_owned integer;
begin
  if auth.uid() is null then
    raise exception 'Sesi login tidak valid' using errcode = '42501';
  end if;

  if not public.is_parent() then
    raise exception 'Hanya orang tua yang dapat mendaftarkan anak'
      using errcode = '42501';
  end if;

  if p_date is null then
    raise exception 'Tanggal posyandu wajib diisi' using errcode = '22023';
  end if;

  if p_child_ids is null or cardinality(p_child_ids) = 0 then
    raise exception 'Pilih minimal satu anak' using errcode = '22023';
  end if;

  if cardinality(p_child_ids) > 50 then
    raise exception 'Maksimal 50 anak dalam satu pendaftaran' using errcode = '22023';
  end if;

  select * into v_date
  from public.posyandu_dates
  where posyandu_date = p_date;

  if not found then
    raise exception 'Tanggal posyandu tidak ditemukan' using errcode = 'P0002';
  end if;

  if v_date.status <> 'open' then
    raise exception 'Pendaftaran posyandu sudah ditutup' using errcode = '23514';
  end if;

  if p_date < v_today then
    raise exception 'Pendaftaran untuk tanggal yang sudah lewat tidak dapat dilakukan'
      using errcode = '22023';
  end if;

  select count(distinct x)
  into v_requested
  from unnest(p_child_ids) as x
  where x is not null;

  if v_requested = 0 then
    raise exception 'Pilih minimal satu anak' using errcode = '22023';
  end if;

  select count(*)
  into v_owned
  from public.children
  where users_id = auth.uid()
    and id = any(p_child_ids);

  if v_owned <> v_requested then
    raise exception 'Ada anak yang bukan milik Anda atau tidak ditemukan'
      using errcode = '42501';
  end if;

  insert into public.attendance_items as ai (attendance_date, child_id, status, source)
  select p_date, x, 'registered', 'parent'
  from (
    select distinct x
    from unnest(p_child_ids) as x
    where x is not null
  ) as requested
  on conflict on constraint attendance_items_date_child_unique
  do update set
    status = case
      when ai.status = 'canceled' then 'registered'
      else ai.status
    end
  where ai.status <> 'measured';

  return query
  select ai.*
  from public.attendance_items ai
  where ai.attendance_date = p_date
    and ai.child_id = any(p_child_ids)
  order by ai.child_id;
end;
$function$;

-- 6. Batalkan pendaftaran yang belum diukur.
create or replace function public.cancel_attendance(p_date date, p_child_id integer)
returns public.attendance_items
language plpgsql
security definer
set search_path = public, pg_temp
as $function$
declare
  v_row public.attendance_items;
  v_date public.posyandu_dates;
begin
  if auth.uid() is null then
    raise exception 'Sesi login tidak valid' using errcode = '42501';
  end if;

  if p_date is null or p_child_id is null then
    raise exception 'Tanggal dan anak wajib diisi' using errcode = '22023';
  end if;

  if not public.is_kader() then
    if not exists (
      select 1
      from public.children
      where id = p_child_id
        and users_id = auth.uid()
    ) then
      raise exception 'Anda hanya dapat membatalkan pendaftaran anak sendiri'
        using errcode = '42501';
    end if;
  end if;

  select * into v_row
  from public.attendance_items
  where attendance_date = p_date
    and child_id = p_child_id
  for update;

  if not found then
    raise exception 'Entri daftar hadir tidak ditemukan' using errcode = 'P0002';
  end if;

  if v_row.status = 'measured' then
    raise exception 'Anak sudah diukur pada tanggal ini dan tidak dapat dibatalkan'
      using errcode = '23514';
  end if;

  if v_row.status = 'canceled' then
    return v_row;
  end if;

  -- Parent hanya boleh membatalkan selama pendaftaran masih terbuka.
  -- Kader tetap boleh merapikan entri pada tanggal yang sudah ditutup.
  if not public.is_kader() then
    select * into v_date
    from public.posyandu_dates
    where posyandu_date = p_date;

    if not found or v_date.status <> 'open' then
      raise exception 'Pendaftaran sudah ditutup; pembatalan tidak dapat dilakukan'
        using errcode = '23514';
    end if;
  end if;

  update public.attendance_items
  set status = 'canceled'
  where attendance_date = p_date
    and child_id = p_child_id
  returning * into v_row;

  return v_row;
end;
$function$;

-- 7. Hak akses: hanya RPC yang boleh menulis.
revoke all on function public.open_posyandu_date(date) from public;
revoke all on function public.update_posyandu_date(bigint, date) from public;
revoke all on function public.close_posyandu_date(bigint) from public;
revoke all on function public.reopen_posyandu_date(bigint) from public;
revoke all on function public.register_attendance(date, integer[]) from public;
revoke all on function public.cancel_attendance(date, integer) from public;

grant execute on function public.open_posyandu_date(date) to authenticated, service_role;
grant execute on function public.update_posyandu_date(bigint, date) to authenticated, service_role;
grant execute on function public.close_posyandu_date(bigint) to authenticated, service_role;
grant execute on function public.reopen_posyandu_date(bigint) to authenticated, service_role;
grant execute on function public.register_attendance(date, integer[]) to authenticated, service_role;
grant execute on function public.cancel_attendance(date, integer) to authenticated, service_role;

revoke all on table public.posyandu_dates from authenticated;
revoke all on table public.attendance_items from authenticated;
grant select on table public.posyandu_dates to authenticated;
grant select on table public.attendance_items to authenticated;

revoke all on sequence public.posyandu_dates_id_seq from authenticated;
revoke all on sequence public.attendance_items_id_seq from authenticated;

-- Verifikasi setelah migrasi:
--
-- select proname, prosecdef
-- from pg_proc
-- where pronamespace = 'public'::regnamespace
--   and proname in (
--     'open_posyandu_date', 'update_posyandu_date',
--     'close_posyandu_date', 'reopen_posyandu_date',
--     'register_attendance', 'cancel_attendance'
--   )
-- order by proname;
--
-- select grantee, table_name, string_agg(privilege_type, ', ' order by privilege_type)
-- from information_schema.role_table_grants
-- where table_schema = 'public'
--   and table_name in ('posyandu_dates', 'attendance_items')
-- group by grantee, table_name;
