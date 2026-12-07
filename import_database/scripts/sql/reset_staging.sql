-- Reset all imported data so the cleaned roster can be imported from scratch.
-- Reference tables (fruits, recipes) are left untouched.
begin;

truncate table
  public.attendance_items,
  public.posyandu_dates,
  public.measurements,
  public.child_deceased,
  public.child_moved,
  public.children,
  public.users
restart identity cascade;

-- The importer creates one auth user per parent account. Remove them so the
-- next run exercises first-time account creation again.
delete from auth.users;

commit;
