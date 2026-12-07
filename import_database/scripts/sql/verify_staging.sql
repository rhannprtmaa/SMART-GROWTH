-- Read-only acceptance checks after the cleaned staging import.
select 'row counts' as check, json_build_object(
  'users', (select count(*) from public.users),
  'children', (select count(*) from public.children),
  'measurements', (select count(*) from public.measurements),
  'auth_users', (select count(*) from auth.users),
  'parents_with_children', (select count(distinct users_id) from public.children)
) as value;

select 'orphans' as check, json_build_object(
  'children_without_parent', (select count(*) from public.children c left join public.users u on u.id_users = c.users_id where u.id_users is null),
  'measurements_without_child', (select count(*) from public.measurements m left join public.children c on c.id = m.children_id where c.id is null),
  'profiles_without_auth', (select count(*) from public.users u left join auth.users a on a.id = u.id_users where a.id is null),
  'auth_without_profile', (select count(*) from auth.users a left join public.users u on u.id_users = a.id where u.id_users is null)
) as value;

select 'duplicates' as check, json_build_object(
  'measurement_child_date', (select count(*) from (select children_id, measure_date from public.measurements group by 1,2 having count(*) > 1) d),
  'child_nik', (select count(*) from (select nik from public.children where nik is not null and nik <> '' group by 1 having count(*) > 1) d),
  'child_name_birth', (select count(*) from (select lower(name), birth from public.children group by 1,2 having count(*) > 1) d)
) as value;

select 'nik shape' as check, json_build_object(
  'child_16', (select count(*) from public.children where nik ~ '^\d{16}$'),
  'child_empty', (select count(*) from public.children where nik is null or nik = ''),
  'child_invalid', (select count(*) from public.children where nik is not null and nik <> '' and nik !~ '^\d{16}$'),
  'parent_16', (select count(*) from public.users where nik ~ '^\d{16}$'),
  'parent_empty', (select count(*) from public.users where nik is null or nik = ''),
  'parent_invalid', (select count(*) from public.users where nik is not null and nik <> '' and nik !~ '^\d{16}$')
) as value;

select 'measurement quality' as check, json_build_object(
  'null_weight', (select count(*) from public.measurements where "weightKg" is null),
  'null_height', (select count(*) from public.measurements where "heightCm" is null),
  'weight_out_of_range', (select count(*) from public.measurements where "weightKg" < 0.5 or "weightKg" > 50),
  'height_out_of_range', (select count(*) from public.measurements where "heightCm" < 20 or "heightCm" > 150),
  'date_outside_2025', (select count(*) from public.measurements where measure_date < '2025-01-01' or measure_date >= '2026-01-01'),
  'measured_at_mismatch', (select count(*) from public.measurements where measured_at is distinct from measure_date),
  'not_migration', (select count(*) from public.measurements where source <> 'migration'),
  'before_birth', (select count(*) from public.measurements m join public.children c on c.id = m.children_id where m.measure_date < c.birth),
  'over_60_months', (select count(*) from public.measurements m join public.children c on c.id = m.children_id where m.measure_date >= c.birth + interval '61 months')
) as value;

select 'children status' as check, json_build_object(
  'verified', (select count(*) from public.children where validation_status = 'verified'),
  'other_validation', (select count(*) from public.children where validation_status is distinct from 'verified'),
  'verified_at_set', (select count(*) from public.children where verified_at is not null),
  'status_aktif', (select count(*) from public.children where status = 'Aktif')
) as value;

select 'measurements per date' as check, json_agg(row_to_json(t)) as value
from (
  select measure_date::text, count(*)::int as n
  from public.measurements
  group by measure_date
  order by measure_date
) t;

select 'family grouping' as check, json_build_object(
  'aqila_parent_children', (
    select count(*) from public.children c
    join public.users u on u.id_users = c.users_id
    where u.nik = '7309854102930013'
  ),
  'aqila_children_names', (
    select json_agg(c.name order by c.name) from public.children c
    join public.users u on u.id_users = c.users_id
    where u.nik = '7309854102930013'
  ),
  'rima_siblings', (
    select count(*) from public.children c
    join public.users u on u.id_users = c.users_id
    where lower(u.name) = 'rinaldi/irmawati'
  ),
  'ansar_children', (
    select count(*) from public.children c
    join public.users u on u.id_users = c.users_id
    where u.nik = '7309082506960001'
  ),
  'syahril_children', (
    select count(*) from public.children c
    join public.users u on u.id_users = c.users_id
    where lower(u.name) = 'muh syahril/hasni b'
  )
) as value;

select 'measurements per child' as check, json_build_object(
  'children_measured', (select count(distinct children_id) from public.measurements),
  'min_per_child', (select min(n) from (select count(*) n from public.measurements group by children_id) s),
  'max_per_child', (select max(n) from (select count(*) n from public.measurements group by children_id) s)
) as value;

select 'roles' as check, json_agg(row_to_json(t)) as value
from (select role::text, count(*)::int from public.users group by role order by role) t;
