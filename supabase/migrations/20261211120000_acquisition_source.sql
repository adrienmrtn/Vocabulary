-- Where the installs come from, as the members tell it.
--
-- The onboarding asks "How did you hear about Bovary?" (AcquisitionSource in
-- the apps). The answer arrives like every other answer, through log_events,
-- in onboarding_answers. From there:
--
--   installs.acquisition_source      the short name of the answer: instagram,
--                                    facebook, tiktok, youtube, store, google,
--                                    word_of_mouth, press, other
--   installs.acquisition_answer      the answer as shown (in English)
--   installs.acquisition_answered_at when it was given
--   installs.tracking_status         the answer to Apple's tracking prompt
--                                    (iOS), asked right after, for Meta's ads
--
--   acquisition_breakdown            per channel and platform: installs, share,
--                                    onboardings completed, trials, payers, revenue
--   acquisition_daily                the same, per day of installation
--
-- Nothing changes in the apps' contract: a trigger reads onboarding_answers,
-- which log_events writes after the install's row.

alter table public.installs
  add column if not exists acquisition_source text,
  add column if not exists acquisition_answer text,
  add column if not exists acquisition_answered_at timestamptz,
  add column if not exists tracking_status text;

comment on column public.installs.acquisition_source is
  'Réponse à « How did you hear about Bovary? » (onboarding), en nom court : instagram, facebook, tiktok, youtube, store, google, word_of_mouth, press, other.';
comment on column public.installs.tracking_status is
  'Réponse à la demande de suivi d''Apple (App Tracking Transparency), pour les pubs Meta : authorized, denied, restricted, not_determined.';

create index if not exists installs_acquisition_idx on public.installs (acquisition_source);

-- The question, as the apps save it.
create or replace function private.acquisition_question()
returns text language sql immutable as $$ select 'How did you hear about Bovary?'::text $$;

-- An answer as shown -> its short name. The same list as AcquisitionSource.slugs in the apps.
create or replace function private.acquisition_slug(answer text)
returns text language sql immutable as $$
  select case answer
    when 'Instagram' then 'instagram'
    when 'Facebook' then 'facebook'
    when 'TikTok' then 'tiktok'
    when 'YouTube' then 'youtube'
    when 'App Store' then 'store'
    when 'Google Play' then 'store'
    when 'Google search' then 'google'
    when 'A friend or family member' then 'word_of_mouth'
    when 'An article or a blog' then 'press'
    when 'Other' then 'other'
    else 'other'
  end
$$;

-- Copies the answer onto the install as soon as log_events records it.
create or replace function private.on_acquisition_answer()
returns trigger language plpgsql security definer set search_path = '' as $$
begin
  if new.question = private.acquisition_question() and cardinality(new.answers) > 0 then
    update public.installs
       set acquisition_source = private.acquisition_slug(new.answers[1]),
           acquisition_answer = left(new.answers[1], 80),
           acquisition_answered_at = new.answered_at,
           updated_at = now()
     where install_id = new.install_id;
  end if;
  return null;
end $$;

drop trigger if exists acquisition_answer on public.onboarding_answers;
create trigger acquisition_answer
  after insert or update on public.onboarding_answers
  for each row execute function private.on_acquisition_answer();

-- The answer to Apple's tracking prompt, from the app's event tracking_permission.
create or replace function private.on_tracking_permission()
returns trigger language plpgsql security definer set search_path = '' as $$
begin
  if new.name = 'tracking_permission' then
    update public.installs
       set tracking_status = left(new.props ->> 'status', 32),
           updated_at = now()
     where install_id = new.install_id;
  end if;
  return null;
end $$;

drop trigger if exists tracking_permission on public.app_events;
create trigger tracking_permission
  after insert on public.app_events
  for each row when (new.name = 'tracking_permission')
  execute function private.on_tracking_permission();

-- installs.platform was never written by log_events (the column kept its
-- default, 'ios', for Android installs too): it now follows device.platform,
-- which both apps send.
create or replace function private.install_platform()
returns trigger language plpgsql set search_path = '' as $$
begin
  if new.device ->> 'platform' in ('ios', 'android') then
    new.platform := new.device ->> 'platform';
  end if;
  return new;
end $$;

drop trigger if exists install_platform on public.installs;
create trigger install_platform
  before insert or update on public.installs
  for each row execute function private.install_platform();

update public.installs
   set platform = device ->> 'platform'
 where device ->> 'platform' in ('ios', 'android')
   and platform is distinct from device ->> 'platform';

-- Answers already received before this migration.
update public.installs x
   set acquisition_source = private.acquisition_slug(o.answers[1]),
       acquisition_answer = left(o.answers[1], 80),
       acquisition_answered_at = o.answered_at
  from public.onboarding_answers o
 where o.install_id = x.install_id
   and o.question = private.acquisition_question()
   and cardinality(o.answers) > 0;

-- The split, per channel and platform. "not_answered": the member left before the question.
create or replace view public.acquisition_breakdown
with (security_invoker = true) as
select
  coalesce(acquisition_source, 'not_answered') as source,
  platform,
  count(*) as installs,
  round(100.0 * count(*) / nullif(sum(count(*)) over (partition by platform), 0), 1) as share_pct,
  -- The share among the members who answered (empty for not_answered).
  case when min(acquisition_source) is not null then
    round(100.0 * count(*) / nullif(sum(count(*) filter (where acquisition_source is not null)) over (partition by platform), 0), 1)
  end as share_of_answers_pct,
  count(*) filter (where onboarding_completed_at is not null) as onboarding_completed,
  count(*) filter (where trial_started_at is not null) as trials,
  count(*) filter (where paid_at is not null) as payers,
  round(100.0 * count(*) filter (where trial_started_at is not null) / nullif(count(*), 0), 1) as trial_rate_pct,
  round(100.0 * count(*) filter (where paid_at is not null) / nullif(count(*), 0), 1) as paid_rate_pct,
  sum(revenue_usd) as revenue_usd,
  count(*) filter (where tracking_status = 'authorized') as tracking_authorized
from public.installs
group by 1, 2
order by platform, installs desc;

comment on view public.acquisition_breakdown is
  'Répartition des installations par canal déclaré (« How did you hear about Bovary? ») et plateforme : part, onboardings terminés, essais, payants, revenu.';

create or replace view public.acquisition_daily
with (security_invoker = true) as
select
  (first_seen_at at time zone 'utc')::date as day,
  platform,
  coalesce(acquisition_source, 'not_answered') as source,
  count(*) as installs,
  count(*) filter (where trial_started_at is not null) as trials,
  count(*) filter (where paid_at is not null) as payers,
  sum(revenue_usd) as revenue_usd
from public.installs
group by 1, 2, 3
order by 1 desc, 2, installs desc;

comment on view public.acquisition_daily is
  'Installations par jour (UTC, première ouverture), plateforme et canal déclaré.';

-- Read with the service role only, like the other analytics tables.
revoke all on public.acquisition_breakdown from anon, authenticated;
revoke all on public.acquisition_daily from anon, authenticated;
revoke all on function private.on_acquisition_answer() from public;
revoke all on function private.on_tracking_permission() from public;
revoke all on function private.install_platform() from public;
