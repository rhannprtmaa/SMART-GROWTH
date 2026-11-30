-- Rollback : 202611300001_harden_users
-- Tujuan   : Mengembalikan kondisi policy users sebelum hardening
-- Warning  : Rollback ini mengembalikan policy yang tidak aman.
--            Gunakan hanya untuk keadaan darurat di staging.

drop policy if exists "users_insert_self" on public.users;

drop policy if exists "update_users" on public.users;
drop function if exists public.current_user_role();

create policy "update_users"
  on public.users
  for update
  to authenticated
  using (public.is_admin() or id_users = auth.uid())
  with check (public.is_admin() or id_users = auth.uid());

drop policy if exists "rls_users" on public.users;
create policy "rls_users"
  on public.users
  for all
  to authenticated
  using (true)
  with check (true);

create or replace function public.is_admin()
returns boolean
language plpgsql
security definer
as $function$
begin
  return exists (
    select 1
    from public.users
    where id_users = auth.uid()
      and role = 'Admin'
  );
end;
$function$;
