-- The first batch of a new install loses its paywall version and its tracking answer.
--
-- log_events inserts the events before it creates the install's row, so the
-- triggers paywall_variant and tracking_permission (on app_events) find no
-- row to update when those events come in the install's very first batch,
-- which is almost always the case for paywall_variant (sent once, at launch).
--
-- Fix: when an install's row is created, it takes the latest of those events
-- already received. Then the rows that missed them are filled in once.

create or replace function private.on_install_created()
returns trigger language plpgsql security definer set search_path = '' as $$
declare
  v_variant text;
  v_variant_at timestamptz;
  v_tracking text;
begin
  select e.props ->> 'variant', e.ts into v_variant, v_variant_at
    from public.app_events e
   where e.install_id = new.install_id
     and e.name = 'paywall_variant'
     and coalesce(e.props ->> 'variant', '') ~ '^[a-z0-9_]{1,40}$'
   order by e.ts desc
   limit 1;

  select left(e.props ->> 'status', 32) into v_tracking
    from public.app_events e
   where e.install_id = new.install_id
     and e.name = 'tracking_permission'
   order by e.ts desc
   limit 1;

  if v_variant is not null or v_tracking is not null then
    update public.installs
       set paywall_variant = coalesce(paywall_variant, v_variant),
           paywall_variant_at = coalesce(paywall_variant_at, v_variant_at),
           tracking_status = coalesce(tracking_status, v_tracking)
     where install_id = new.install_id;
  end if;
  return null;
end $$;

drop trigger if exists install_created on public.installs;
create trigger install_created
  after insert on public.installs
  for each row execute function private.on_install_created();

-- Once: the installs that missed them.
update public.installs i
   set paywall_variant = v.variant,
       paywall_variant_at = v.ts
  from (
    select distinct on (install_id) install_id, props ->> 'variant' as variant, ts
      from public.app_events
     where name = 'paywall_variant'
       and coalesce(props ->> 'variant', '') ~ '^[a-z0-9_]{1,40}$'
     order by install_id, ts desc
  ) v
 where v.install_id = i.install_id
   and i.paywall_variant is null;

update public.installs i
   set tracking_status = t.status
  from (
    select distinct on (install_id) install_id, left(props ->> 'status', 32) as status
      from public.app_events
     where name = 'tracking_permission'
     order by install_id, ts desc
  ) t
 where t.install_id = i.install_id
   and i.tracking_status is null;
