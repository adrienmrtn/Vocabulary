-- Lets a signed-in member erase their own account. Their rows in the member
-- tables go with it (they reference auth.users with "on delete cascade").
-- The App Store requires this of any app that offers account creation.

create function public.delete_account()
returns void
language sql
security definer
set search_path = ''
as $$
  delete from auth.users where id = (select auth.uid());
$$;

revoke execute on function public.delete_account() from public, anon;
grant execute on function public.delete_account() to authenticated;
