-- Analytics: everything the app tells about how it is used, with or without an
-- account (the same idea as Sophia and Artura).
--
-- The app keeps an install id (a random uuid, kept in the Keychain so a
-- reinstall is recognised) and sends its events in batches to log_events,
-- together with what it knows about the install at that moment (device,
-- language, settings, subscription, counts). Nothing here is readable with the
-- publishable key: every table has row-level security and no policy, and the
-- views are security_invoker. Read them with the service role (SQL editor,
-- dashboard).
--
--   installs              one row per install: device, language, onboarding
--                         answers, settings, subscription, counters, Apple
--                         Search Ads attribution
--   app_events            the raw journal, one row per event (docs: README)
--   install_days          one row per install and UTC day it was used
--   onboarding_answers    the last answer of each install to each question
--   subscription_events   RevenueCat webhooks (Edge Function revenuecat-webhook)
--   daily_*               syntheses per UTC day, refreshed every hour by pg_cron
--   v_*                   ready-made reads: funnel, answers, retention, KPIs

create extension if not exists pg_cron with schema pg_catalog;

create schema if not exists private;
revoke all on schema private from public, anon, authenticated;

-- ---------------------------------------------------------------------------
-- Small parsers: a malformed value becomes null instead of failing the batch.

create or replace function private.to_int(v text)
returns integer language sql immutable set search_path = '' as $$
  select case when v ~ '^-?\d{1,9}$' then v::integer end
$$;

create or replace function private.to_bool(v text)
returns boolean language sql immutable set search_path = '' as $$
  select case lower(v) when 'true' then true when 'false' then false end
$$;

create or replace function private.to_ts(v text)
returns timestamptz language plpgsql immutable set search_path = '' as $$
begin
  if v is null
     or v !~ '^\d{4}-(0[1-9]|1[0-2])-(0[1-9]|[12]\d|3[01])T([01]\d|2[0-3]):[0-5]\d:[0-5]\d(\.\d{1,9})?(Z|[+-]\d{2}:?\d{2})$' then
    return null;
  end if;
  return v::timestamptz;
exception when others then
  return null;
end;
$$;

create or replace function private.short(v text, n integer)
returns text language sql immutable set search_path = '' as $$
  select left(nullif(btrim(v), ''), n)
$$;

create or replace function private.text_array(v jsonb, max_items integer default 50)
returns text[] language sql immutable set search_path = '' as $$
  select case when jsonb_typeof(v) = 'array' then
    coalesce((select array_agg(left(x, 200)) from (select jsonb_array_elements_text(v) as x limit max_items) s), '{}')
  end
$$;

-- ---------------------------------------------------------------------------
-- Tables

create table public.installs (
  install_id uuid primary key,
  -- The last Supabase account (anonymous or not) seen sending from this install.
  user_id uuid,
  idfv text,
  rc_app_user_id text,
  first_seen_at timestamptz not null default now(),
  last_seen_at timestamptz not null default now(),
  -- The Keychain still had an install id when the app was installed again.
  is_reinstall boolean not null default false,
  platform text not null default 'ios',
  first_app_version text,
  app_version text,
  build text,
  os_version text,
  device_model text,
  device_locale text,
  device_languages text[] not null default '{}',
  region text,
  timezone text,
  utc_offset_min integer,
  -- The language learned (which is also the interface language).
  first_language text,
  language text,
  voice text,
  display_name text,
  weekly_goal integer,
  onboarding_started_at timestamptz,
  onboarding_completed_at timestamptz,
  onboarding_seconds integer,
  onboarding_last_step text,
  onboarding_max_index integer,
  -- question -> chosen answers, the last answer to each question.
  onboarding_answers jsonb not null default '{}',
  notification_status text,
  reminders_per_day integer,
  reminder_start_min integer,
  reminder_end_min integer,
  theme integer,
  icon_character integer,
  icon_background integer,
  widget_color text,
  -- The widgets on the Home and Lock Screens, by family.
  widgets text[] not null default '{}',
  has_account boolean,
  auth_provider text,
  is_premium boolean not null default false,
  premium_period text,
  premium_product text,
  premium_expires_at timestamptz,
  premium_will_renew boolean,
  first_paywall_at timestamptz,
  trial_started_at timestamptz,
  paid_at timestamptz,
  cancelled_at timestamptz,
  refunded_at timestamptz,
  -- Gross USD revenue reported by RevenueCat (refunds subtracted).
  revenue_usd numeric not null default 0,
  attribution jsonb,
  attribution_at timestamptz,
  favorites_count integer,
  collections_count integer,
  custom_words_count integer,
  history_count integer,
  known_words integer,
  streak integer,
  -- Counters kept up to date by log_events.
  sessions integer not null default 0,
  events integer not null default 0,
  active_days integer not null default 0,
  words_viewed integer not null default 0,
  games_played integer not null default 0,
  -- Screen, accessibility, low power, appearance...
  device jsonb not null default '{}',
  updated_at timestamptz not null default now()
);

comment on table public.installs is
  'Une ligne par installation de l''app : appareil, langue, réponses de l''onboarding, réglages, abonnement, compteurs, attribution Apple Search Ads. Écrite par log_events, le webhook RevenueCat et la fonction asa-attribution.';

create index installs_user_idx on public.installs (user_id) where user_id is not null;
create index installs_rc_idx on public.installs (rc_app_user_id) where rc_app_user_id is not null;
create index installs_first_seen_idx on public.installs (first_seen_at);

create table public.app_events (
  event_id uuid primary key,
  install_id uuid not null,
  user_id uuid,
  session_id uuid,
  name text not null check (name ~ '^[a-z][a-z0-9_]{1,59}$'),
  -- The page or tab on screen when the event happened.
  screen text,
  props jsonb not null default '{}' check (pg_column_size(props) <= 4096),
  language text,
  app_version text,
  is_premium boolean,
  ts timestamptz not null,
  received_at timestamptz not null default now()
);

comment on table public.app_events is
  'Journal brut des événements envoyés par l''app (README, section Analytics). Une ligne par événement, conservé sans limite pour l''instant.';

create index app_events_ts_idx on public.app_events (ts);
create index app_events_install_ts_idx on public.app_events (install_id, ts);
create index app_events_name_ts_idx on public.app_events (name, ts);
create index app_events_user_idx on public.app_events (user_id) where user_id is not null;

create table public.install_days (
  install_id uuid not null,
  day date not null,
  language text,
  events integer not null default 0,
  sessions integer not null default 0,
  words_viewed integer not null default 0,
  games_finished integer not null default 0,
  primary key (install_id, day)
);

comment on table public.install_days is
  'Un jour UTC où une installation a envoyé au moins un événement. Base de la rétention.';

create index install_days_day_idx on public.install_days (day);

create table public.onboarding_answers (
  install_id uuid not null,
  question text not null,
  answers text[] not null,
  step_index integer,
  language text,
  app_version text,
  answered_at timestamptz not null,
  primary key (install_id, question)
);

comment on table public.onboarding_answers is
  'La dernière réponse de chaque installation à chaque question de l''onboarding.';

create table public.subscription_events (
  id bigint generated always as identity primary key,
  rc_event_id text not null unique,
  type text not null,
  install_id uuid,
  user_id uuid,
  app_user_id text,
  original_app_user_id text,
  aliases text[] not null default '{}',
  product_id text,
  entitlement_ids text[] not null default '{}',
  period_type text,
  store text,
  environment text,
  price numeric,
  currency text,
  price_in_purchased_currency numeric,
  takehome_percentage numeric,
  country_code text,
  offer_code text,
  cancel_reason text,
  expiration_reason text,
  is_trial_conversion boolean,
  renewal_number integer,
  presented_offering_id text,
  transaction_id text,
  original_transaction_id text,
  purchased_at timestamptz,
  expiration_at timestamptz,
  event_ts timestamptz,
  attributes jsonb not null default '{}',
  raw jsonb not null,
  received_at timestamptz not null default now()
);

comment on table public.subscription_events is
  'Événements RevenueCat reçus par la fonction revenuecat-webhook. install_id vient de l''attribut install_id posé par l''app, ou de rc_app_user_id.';

create index subscription_events_install_idx on public.subscription_events (install_id);
create index subscription_events_ts_idx on public.subscription_events (event_ts);

-- Syntheses, one row per UTC day.

create table public.daily_onboarding_stats (
  day date not null,
  language text not null,
  app_version text not null,
  kind text not null check (kind in ('step', 'answered', 'answer', 'completed', 'back')),
  key text not null,
  value text not null default '',
  installs integer not null default 0,
  updated_at timestamptz not null default now(),
  primary key (day, language, app_version, kind, key, value)
);

create table public.daily_usage_stats (
  day date not null,
  language text not null,
  app_version text not null,
  active_installs integer not null default 0,
  new_installs integer not null default 0,
  sessions integer not null default 0,
  foreground_seconds bigint not null default 0,
  words_viewed integer not null default 0,
  distinct_words integer not null default 0,
  word_details integer not null default 0,
  audio_plays integer not null default 0,
  favorites integer not null default 0,
  saves integer not null default 0,
  shares integer not null default 0,
  games_started integer not null default 0,
  games_finished integer not null default 0,
  game_answers integer not null default 0,
  game_correct integer not null default 0,
  paywall_views integer not null default 0,
  purchases integer not null default 0,
  notification_opens integer not null default 0,
  onboarding_completed integer not null default 0,
  updated_at timestamptz not null default now(),
  primary key (day, language, app_version)
);

create table public.daily_paywall_stats (
  day date not null,
  language text not null,
  app_version text not null,
  source text not null,
  paywall text not null,
  views integer not null default 0,
  viewers integer not null default 0,
  closes integer not null default 0,
  purchases_started integer not null default 0,
  purchases_completed integer not null default 0,
  buyers integer not null default 0,
  trials integer not null default 0,
  purchases_cancelled integer not null default 0,
  purchases_failed integer not null default 0,
  restores integer not null default 0,
  updated_at timestamptz not null default now(),
  primary key (day, language, app_version, source, paywall)
);

create table public.daily_word_stats (
  day date not null,
  language text not null,
  lemma text not null,
  views integer not null default 0,
  viewers integer not null default 0,
  avg_dwell_ms integer,
  detail_opens integer not null default 0,
  audio_plays integer not null default 0,
  favorites integer not null default 0,
  saves integer not null default 0,
  shares integer not null default 0,
  game_answers integer not null default 0,
  game_correct integer not null default 0,
  updated_at timestamptz not null default now(),
  primary key (day, language, lemma)
);

create table public.daily_game_stats (
  day date not null,
  language text not null,
  mode text not null,
  started integer not null default 0,
  finished integer not null default 0,
  abandoned integer not null default 0,
  players integer not null default 0,
  answers integer not null default 0,
  correct integer not null default 0,
  avg_score numeric,
  updated_at timestamptz not null default now(),
  primary key (day, language, mode)
);

create table public.daily_cohort_retention (
  cohort_day date not null,
  language text not null,
  installs integer not null default 0,
  onboarded integer not null default 0,
  saw_paywall integer not null default 0,
  trials integer not null default 0,
  paid integer not null default 0,
  d1 integer not null default 0,
  d2 integer not null default 0,
  d3 integer not null default 0,
  d7 integer not null default 0,
  d14 integer not null default 0,
  d30 integer not null default 0,
  d60 integer not null default 0,
  d90 integer not null default 0,
  -- Came back at least once in days 1 to 7, and in days 8 to 14.
  week1 integer not null default 0,
  week2 integer not null default 0,
  updated_at timestamptz not null default now(),
  primary key (cohort_day, language)
);

comment on table public.daily_cohort_retention is
  'Rétention par cohorte d''installation (jour UTC de la première ouverture) et langue apprise : installations actives à J+1, J+2, J+3, J+7, J+14, J+30, J+60, J+90. Actif : au moins un événement ce jour-là.';

do $$
declare t text;
begin
  foreach t in array array[
    'installs', 'app_events', 'install_days', 'onboarding_answers', 'subscription_events',
    'daily_onboarding_stats', 'daily_usage_stats', 'daily_paywall_stats', 'daily_word_stats',
    'daily_game_stats', 'daily_cohort_retention'
  ] loop
    execute format('alter table public.%I enable row level security', t);
    execute format('revoke all on public.%I from anon, authenticated', t);
  end loop;
end $$;

-- ---------------------------------------------------------------------------
-- Ingestion. Called by the app with the publishable key, signed in or not.

create or replace function public.log_events(p_install jsonb, p_events jsonb)
returns integer
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_uuid constant text := '^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$';
  i jsonb := coalesce(p_install, '{}'::jsonb);
  v_install uuid;
  v_user uuid := auth.uid();
  v_now timestamptz := now();
  v_language text;
  v_version text;
  v_premium boolean;
  v_installed_at timestamptz;
  v_rows jsonb;
  v_inserted integer;
  v_min_ts timestamptz;
begin
  if jsonb_typeof(i) <> 'object' or coalesce(i ->> 'install_id', '') !~ v_uuid then
    raise exception 'install_id is required' using errcode = '22023';
  end if;
  if p_events is null then
    p_events := '[]'::jsonb;
  end if;
  if jsonb_typeof(p_events) <> 'array' or jsonb_array_length(p_events) > 500 then
    raise exception 'events: an array of at most 500 rows' using errcode = '22023';
  end if;

  v_install := (i ->> 'install_id')::uuid;
  v_language := private.short(i ->> 'language', 16);
  v_version := private.short(i ->> 'app_version', 32);
  v_premium := private.to_bool(i ->> 'is_premium');
  v_installed_at := private.to_ts(i ->> 'installed_at');
  if v_installed_at < timestamptz '2026-11-01' or v_installed_at > v_now then
    v_installed_at := null;
  end if;

  -- The events, each once (a batch sent again after a lost answer is ignored).
  with parsed as (
    select
      (e ->> 'event_id')::uuid as event_id,
      e ->> 'name' as name,
      case when e ->> 'session_id' ~ v_uuid then (e ->> 'session_id')::uuid end as session_id,
      private.short(e ->> 'screen', 60) as screen,
      case when jsonb_typeof(e -> 'props') = 'object' and pg_column_size(e -> 'props') <= 4096
           then e -> 'props' else '{}'::jsonb end as props,
      coalesce(private.short(e ->> 'language', 16), v_language) as language,
      coalesce(private.short(e ->> 'app_version', 32), v_version) as app_version,
      coalesce(private.to_bool(e ->> 'is_premium'), v_premium) as is_premium,
      private.to_ts(e ->> 'ts') as ts
    from jsonb_array_elements(p_events) as t(e)
    where jsonb_typeof(e) = 'object'
      and coalesce(e ->> 'event_id', '') ~ v_uuid
      and coalesce(e ->> 'name', '') ~ '^[a-z][a-z0-9_]{1,59}$'
  ),
  ins as (
    insert into public.app_events
      (event_id, install_id, user_id, session_id, name, screen, props, language, app_version, is_premium, ts)
    select p.event_id, v_install, v_user, p.session_id, p.name, p.screen, p.props, p.language, p.app_version,
           p.is_premium, p.ts
    from parsed p
    where p.ts is not null
      and p.ts > v_now - interval '90 days'
      and p.ts < v_now + interval '1 hour'
    on conflict (event_id) do nothing
    returning name, props, language, app_version, ts
  )
  select count(*), min(ts),
         coalesce(jsonb_agg(jsonb_build_object('name', name, 'props', props, 'language', language,
                                               'app_version', app_version, 'ts', ts)), '[]'::jsonb)
  into v_inserted, v_min_ts, v_rows
  from ins;

  -- The install, as the app describes it now.
  insert into public.installs as x (
    install_id, user_id, idfv, rc_app_user_id, first_seen_at, last_seen_at, is_reinstall,
    first_app_version, app_version, build, os_version, device_model, device_locale, device_languages,
    region, timezone, utc_offset_min, first_language, language, voice, display_name, weekly_goal,
    notification_status, reminders_per_day, reminder_start_min, reminder_end_min, theme, icon_character,
    icon_background, widget_color, widgets, has_account, auth_provider, is_premium, premium_period,
    premium_product, premium_expires_at, premium_will_renew, favorites_count, collections_count,
    custom_words_count, history_count, known_words, streak, device, updated_at
  )
  values (
    v_install, v_user,
    private.short(i ->> 'idfv', 64),
    private.short(i ->> 'rc_app_user_id', 128),
    least(coalesce(v_installed_at, v_now), coalesce(v_min_ts, v_now), v_now),
    greatest(coalesce(v_min_ts, v_now), v_now - interval '1 second'),
    coalesce(private.to_bool(i ->> 'is_reinstall'), false),
    v_version, v_version,
    private.short(i ->> 'build', 32),
    private.short(i ->> 'os_version', 32),
    private.short(i ->> 'device_model', 64),
    private.short(i ->> 'device_locale', 32),
    coalesce(private.text_array(i -> 'device_languages', 20), '{}'),
    private.short(i ->> 'region', 8),
    private.short(i ->> 'timezone', 64),
    private.to_int(i ->> 'utc_offset_min'),
    v_language, v_language,
    private.short(i ->> 'voice', 32),
    private.short(i ->> 'display_name', 80),
    private.to_int(i ->> 'weekly_goal'),
    private.short(i ->> 'notification_status', 32),
    private.to_int(i ->> 'reminders_per_day'),
    private.to_int(i ->> 'reminder_start_min'),
    private.to_int(i ->> 'reminder_end_min'),
    private.to_int(i ->> 'theme'),
    private.to_int(i ->> 'icon_character'),
    private.to_int(i ->> 'icon_background'),
    private.short(i ->> 'widget_color', 32),
    coalesce(private.text_array(i -> 'widgets', 20), '{}'),
    private.to_bool(i ->> 'has_account'),
    private.short(i ->> 'auth_provider', 32),
    coalesce(v_premium, false),
    private.short(i ->> 'premium_period', 32),
    private.short(i ->> 'premium_product', 128),
    private.to_ts(i ->> 'premium_expires_at'),
    private.to_bool(i ->> 'premium_will_renew'),
    private.to_int(i ->> 'favorites_count'),
    private.to_int(i ->> 'collections_count'),
    private.to_int(i ->> 'custom_words_count'),
    private.to_int(i ->> 'history_count'),
    private.to_int(i ->> 'known_words'),
    private.to_int(i ->> 'streak'),
    case when jsonb_typeof(i -> 'device') = 'object' and pg_column_size(i -> 'device') <= 2048
         then i -> 'device' else '{}'::jsonb end,
    v_now
  )
  on conflict (install_id) do update set
    user_id = coalesce(excluded.user_id, x.user_id),
    idfv = coalesce(excluded.idfv, x.idfv),
    rc_app_user_id = coalesce(excluded.rc_app_user_id, x.rc_app_user_id),
    first_seen_at = least(x.first_seen_at, excluded.first_seen_at),
    last_seen_at = greatest(x.last_seen_at, excluded.last_seen_at),
    is_reinstall = x.is_reinstall or excluded.is_reinstall,
    first_app_version = coalesce(x.first_app_version, excluded.first_app_version),
    app_version = coalesce(excluded.app_version, x.app_version),
    build = coalesce(excluded.build, x.build),
    os_version = coalesce(excluded.os_version, x.os_version),
    device_model = coalesce(excluded.device_model, x.device_model),
    device_locale = coalesce(excluded.device_locale, x.device_locale),
    device_languages = case when cardinality(excluded.device_languages) > 0
                            then excluded.device_languages else x.device_languages end,
    region = coalesce(excluded.region, x.region),
    timezone = coalesce(excluded.timezone, x.timezone),
    utc_offset_min = coalesce(excluded.utc_offset_min, x.utc_offset_min),
    first_language = coalesce(x.first_language, excluded.first_language),
    language = coalesce(excluded.language, x.language),
    voice = coalesce(excluded.voice, x.voice),
    display_name = coalesce(excluded.display_name, x.display_name),
    weekly_goal = coalesce(excluded.weekly_goal, x.weekly_goal),
    notification_status = coalesce(excluded.notification_status, x.notification_status),
    reminders_per_day = coalesce(excluded.reminders_per_day, x.reminders_per_day),
    reminder_start_min = coalesce(excluded.reminder_start_min, x.reminder_start_min),
    reminder_end_min = coalesce(excluded.reminder_end_min, x.reminder_end_min),
    theme = coalesce(excluded.theme, x.theme),
    icon_character = coalesce(excluded.icon_character, x.icon_character),
    icon_background = coalesce(excluded.icon_background, x.icon_background),
    widget_color = coalesce(excluded.widget_color, x.widget_color),
    widgets = case when i ? 'widgets' then excluded.widgets else x.widgets end,
    has_account = coalesce(excluded.has_account, x.has_account),
    auth_provider = coalesce(excluded.auth_provider, x.auth_provider),
    is_premium = case when v_premium is null then x.is_premium else excluded.is_premium end,
    premium_period = case when v_premium is null then x.premium_period else excluded.premium_period end,
    premium_product = coalesce(excluded.premium_product, x.premium_product),
    premium_expires_at = coalesce(excluded.premium_expires_at, x.premium_expires_at),
    premium_will_renew = coalesce(excluded.premium_will_renew, x.premium_will_renew),
    favorites_count = coalesce(excluded.favorites_count, x.favorites_count),
    collections_count = coalesce(excluded.collections_count, x.collections_count),
    custom_words_count = coalesce(excluded.custom_words_count, x.custom_words_count),
    history_count = coalesce(excluded.history_count, x.history_count),
    known_words = coalesce(excluded.known_words, x.known_words),
    streak = coalesce(excluded.streak, x.streak),
    device = x.device || excluded.device,
    updated_at = v_now;

  if v_inserted = 0 then
    return 0;
  end if;

  -- The days this install was used.
  insert into public.install_days as d (install_id, day, language, events, sessions, words_viewed, games_finished)
  select v_install, (r.ts at time zone 'utc')::date, max(r.language), count(*),
         count(*) filter (where r.name = 'session_start'),
         count(*) filter (where r.name = 'word_viewed'),
         count(*) filter (where r.name = 'game_finished')
  from jsonb_to_recordset(v_rows) as r(name text, props jsonb, language text, app_version text, ts timestamptz)
  group by (r.ts at time zone 'utc')::date
  on conflict (install_id, day) do update set
    language = coalesce(excluded.language, d.language),
    events = d.events + excluded.events,
    sessions = d.sessions + excluded.sessions,
    words_viewed = d.words_viewed + excluded.words_viewed,
    games_finished = d.games_finished + excluded.games_finished;

  -- The onboarding answers, the latest to each question.
  insert into public.onboarding_answers as o (install_id, question, answers, step_index, language, app_version, answered_at)
  select distinct on (r.props ->> 'question')
    v_install,
    left(r.props ->> 'question', 120),
    coalesce(private.text_array(r.props -> 'answers', 30), array[left(coalesce(r.props ->> 'answer', ''), 200)]),
    private.to_int(r.props ->> 'index'),
    r.language, r.app_version, r.ts
  from jsonb_to_recordset(v_rows) as r(name text, props jsonb, language text, app_version text, ts timestamptz)
  where r.name = 'onboarding_answer' and coalesce(r.props ->> 'question', '') <> ''
  order by r.props ->> 'question', r.ts desc
  on conflict (install_id, question) do update set
    answers = excluded.answers,
    step_index = excluded.step_index,
    language = excluded.language,
    app_version = excluded.app_version,
    answered_at = excluded.answered_at
  where excluded.answered_at >= o.answered_at;

  -- Counters and onboarding progress on the install.
  with r as (
    select * from jsonb_to_recordset(v_rows) as r(name text, props jsonb, language text, app_version text, ts timestamptz)
  ),
  agg as (
    select
      count(*) filter (where name = 'session_start') as sessions,
      count(*) filter (where name = 'word_viewed') as words_viewed,
      count(*) filter (where name = 'game_finished') as games,
      min(ts) filter (where name = 'onboarding_step') as onboarding_started,
      min(ts) filter (where name = 'onboarding_completed') as onboarding_completed,
      max(private.to_int(props ->> 'seconds')) filter (where name = 'onboarding_completed') as onboarding_seconds,
      max(private.to_int(props ->> 'index')) filter (where name = 'onboarding_step') as max_index,
      (array_agg(props ->> 'step' order by private.to_int(props ->> 'index') desc nulls last)
         filter (where name = 'onboarding_step'))[1] as last_step,
      min(ts) filter (where name = 'paywall_viewed') as first_paywall,
      min(ts) filter (where name = 'purchase_completed' and props ->> 'trial' = 'true') as trial_started,
      min(ts) filter (where name = 'purchase_completed' and coalesce(props ->> 'trial', 'false') <> 'true') as paid
    from r
  ),
  answers as (
    select jsonb_object_agg(question, to_jsonb(answers)) as doc
    from public.onboarding_answers
    where install_id = v_install
  )
  update public.installs x set
    events = x.events + v_inserted,
    sessions = x.sessions + agg.sessions,
    words_viewed = x.words_viewed + agg.words_viewed,
    games_played = x.games_played + agg.games,
    active_days = (select count(*) from public.install_days d where d.install_id = v_install),
    onboarding_started_at = least(x.onboarding_started_at, agg.onboarding_started),
    onboarding_completed_at = least(x.onboarding_completed_at, agg.onboarding_completed),
    onboarding_seconds = coalesce(x.onboarding_seconds, agg.onboarding_seconds),
    onboarding_last_step = case when agg.max_index >= coalesce(x.onboarding_max_index, -1)
                                then coalesce(agg.last_step, x.onboarding_last_step) else x.onboarding_last_step end,
    onboarding_max_index = greatest(x.onboarding_max_index, agg.max_index),
    onboarding_answers = coalesce((select doc from answers), x.onboarding_answers),
    first_paywall_at = least(x.first_paywall_at, agg.first_paywall),
    trial_started_at = least(x.trial_started_at, agg.trial_started),
    paid_at = least(x.paid_at, agg.paid)
  from agg
  where x.install_id = v_install;

  return v_inserted;
end;
$$;

revoke all on function public.log_events(jsonb, jsonb) from public;
grant execute on function public.log_events(jsonb, jsonb) to anon, authenticated;

-- ---------------------------------------------------------------------------
-- RevenueCat: link each webhook to its install and keep the install's
-- subscription columns up to date.

create or replace function private.subscription_event_link()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if new.install_id is null then
    select x.install_id into new.install_id
    from public.installs x
    where x.rc_app_user_id is not null
      and (x.rc_app_user_id in (new.app_user_id, new.original_app_user_id)
           or x.rc_app_user_id = any(new.aliases))
    order by x.last_seen_at desc
    limit 1;
  end if;
  if new.user_id is null and new.install_id is not null then
    select x.user_id into new.user_id from public.installs x where x.install_id = new.install_id;
  end if;
  return new;
end;
$$;

create or replace function private.subscription_event_apply()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_trial boolean := upper(coalesce(new.period_type, '')) = 'TRIAL';
  v_ts timestamptz := coalesce(new.event_ts, now());
  v_revenue numeric := 0;
begin
  if new.install_id is null then
    return null;
  end if;
  if new.type in ('INITIAL_PURCHASE', 'RENEWAL', 'NON_RENEWING_PURCHASE', 'PRODUCT_CHANGE')
     and coalesce(new.price, 0) > 0 then
    v_revenue := new.price;
  elsif new.type = 'CANCELLATION' and coalesce(new.price, 0) < 0 then
    v_revenue := new.price;
  end if;

  update public.installs x set
    trial_started_at = case when new.type = 'INITIAL_PURCHASE' and v_trial
                            then least(x.trial_started_at, v_ts) else x.trial_started_at end,
    paid_at = case
                when new.type in ('INITIAL_PURCHASE', 'NON_RENEWING_PURCHASE') and not v_trial
                  then least(x.paid_at, v_ts)
                when new.type = 'RENEWAL' then least(x.paid_at, v_ts)
                else x.paid_at
              end,
    cancelled_at = case
                     when new.type = 'CANCELLATION' then v_ts
                     when new.type in ('UNCANCELLATION', 'INITIAL_PURCHASE', 'RENEWAL') then null
                     else x.cancelled_at
                   end,
    refunded_at = case when new.type = 'CANCELLATION' and coalesce(new.price, 0) < 0
                       then v_ts else x.refunded_at end,
    is_premium = case
                   when new.type = 'EXPIRATION' then false
                   when new.type in ('INITIAL_PURCHASE', 'RENEWAL', 'UNCANCELLATION', 'PRODUCT_CHANGE',
                                     'NON_RENEWING_PURCHASE')
                        and (new.expiration_at is null or new.expiration_at > now()) then true
                   else x.is_premium
                 end,
    premium_period = coalesce(lower(new.period_type), x.premium_period),
    premium_product = coalesce(new.product_id, x.premium_product),
    premium_expires_at = coalesce(new.expiration_at, x.premium_expires_at),
    revenue_usd = x.revenue_usd + v_revenue,
    updated_at = now()
  where x.install_id = new.install_id;
  return null;
end;
$$;

create trigger subscription_events_link
before insert on public.subscription_events
for each row execute function private.subscription_event_link();

create trigger subscription_events_apply
after insert on public.subscription_events
for each row execute function private.subscription_event_apply();

-- ---------------------------------------------------------------------------
-- Syntheses

create or replace function private.refresh_daily_stats(target_day date)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_from timestamptz := target_day::timestamp at time zone 'utc';
  v_to timestamptz := (target_day + 1)::timestamp at time zone 'utc';
begin
  delete from public.daily_onboarding_stats where day = target_day;
  delete from public.daily_usage_stats where day = target_day;
  delete from public.daily_paywall_stats where day = target_day;
  delete from public.daily_word_stats where day = target_day;
  delete from public.daily_game_stats where day = target_day;

  -- Onboarding: installs per page, per question and per answer.
  insert into public.daily_onboarding_stats (day, language, app_version, kind, key, value, installs)
  with ev as (
    select e.install_id, coalesce(e.language, 'unknown') as language, coalesce(e.app_version, '') as app_version,
           e.name, e.props, e.ts
    from public.app_events e
    where e.ts >= v_from and e.ts < v_to
      and e.name in ('onboarding_step', 'onboarding_answer', 'onboarding_completed', 'onboarding_back')
  ),
  last_answers as (
    select distinct on (install_id, props ->> 'question') install_id, language, app_version,
           props ->> 'question' as question, props -> 'answers' as answers, props ->> 'answer' as answer
    from ev
    where name = 'onboarding_answer' and props ->> 'question' is not null
    order by install_id, props ->> 'question', ts desc
  )
  select target_day, language, app_version, 'step',
         lpad(coalesce(props ->> 'index', '?'), 2, '0') || ' ' || coalesce(props ->> 'step', '?'), '',
         count(distinct install_id)
  from ev where name = 'onboarding_step'
  group by 2, 3, 5
  union all
  select target_day, language, app_version, 'back',
         lpad(coalesce(props ->> 'index', '?'), 2, '0') || ' ' || coalesce(props ->> 'step', '?'), '',
         count(distinct install_id)
  from ev where name = 'onboarding_back'
  group by 2, 3, 5
  union all
  select target_day, language, app_version, 'completed', 'onboarding_completed', '', count(distinct install_id)
  from ev where name = 'onboarding_completed'
  group by 2, 3
  union all
  select target_day, language, app_version, 'answered', question, '', count(distinct install_id)
  from last_answers
  group by 2, 3, 5
  union all
  select target_day, a.language, a.app_version, 'answer', a.question, o.option, count(distinct a.install_id)
  from last_answers a
  cross join lateral (
    select distinct left(x, 200) as option
    from jsonb_array_elements_text(case when jsonb_typeof(a.answers) = 'array' then a.answers
                                        else to_jsonb(array[coalesce(a.answer, '')]) end) as x
    where x <> ''
  ) o
  group by 2, 3, 5, 6;

  -- Usage.
  insert into public.daily_usage_stats
    (day, language, app_version, active_installs, new_installs, sessions, foreground_seconds, words_viewed,
     distinct_words, word_details, audio_plays, favorites, saves, shares, games_started, games_finished,
     game_answers, game_correct, paywall_views, purchases, notification_opens, onboarding_completed)
  select
    target_day, coalesce(e.language, 'unknown'), coalesce(e.app_version, ''),
    count(distinct e.install_id),
    count(distinct e.install_id) filter (where e.name = 'first_open'),
    count(*) filter (where e.name = 'session_start'),
    coalesce(sum(private.to_int(e.props ->> 'seconds')) filter (where e.name = 'app_background'), 0),
    count(*) filter (where e.name = 'word_viewed'),
    count(distinct e.props ->> 'lemma') filter (where e.name = 'word_viewed'),
    count(*) filter (where e.name = 'word_detail_opened'),
    count(*) filter (where e.name = 'pronunciation_played'),
    count(*) filter (where e.name = 'favorite_added'),
    count(*) filter (where e.name = 'saved_added'),
    count(*) filter (where e.name = 'word_shared'),
    count(*) filter (where e.name = 'game_started'),
    count(*) filter (where e.name = 'game_finished'),
    count(*) filter (where e.name = 'game_answer'),
    count(*) filter (where e.name = 'game_answer' and e.props ->> 'correct' = 'true'),
    count(*) filter (where e.name = 'paywall_viewed'),
    count(*) filter (where e.name = 'purchase_completed'),
    count(*) filter (where e.name = 'notification_opened'),
    count(distinct e.install_id) filter (where e.name = 'onboarding_completed')
  from public.app_events e
  where e.ts >= v_from and e.ts < v_to
  group by 2, 3;

  -- Paywalls: where they were opened from, which one, and what came of it.
  insert into public.daily_paywall_stats
    (day, language, app_version, source, paywall, views, viewers, closes, purchases_started,
     purchases_completed, buyers, trials, purchases_cancelled, purchases_failed, restores)
  select
    target_day, coalesce(e.language, 'unknown'), coalesce(e.app_version, ''),
    coalesce(e.props ->> 'source', 'unknown'), coalesce(e.props ->> 'paywall', 'main'),
    count(*) filter (where e.name = 'paywall_viewed'),
    count(distinct e.install_id) filter (where e.name = 'paywall_viewed'),
    count(*) filter (where e.name = 'paywall_closed'),
    count(*) filter (where e.name = 'purchase_started'),
    count(*) filter (where e.name = 'purchase_completed'),
    count(distinct e.install_id) filter (where e.name = 'purchase_completed'),
    count(*) filter (where e.name = 'purchase_completed' and e.props ->> 'trial' = 'true'),
    count(*) filter (where e.name = 'purchase_cancelled'),
    count(*) filter (where e.name = 'purchase_failed'),
    count(*) filter (where e.name = 'restore_finished' and e.props ->> 'found' = 'true')
  from public.app_events e
  where e.ts >= v_from and e.ts < v_to
    and e.name in ('paywall_viewed', 'paywall_closed', 'purchase_started', 'purchase_completed',
                   'purchase_cancelled', 'purchase_failed', 'restore_finished')
  group by 2, 3, 4, 5;

  -- Words: how each one does.
  insert into public.daily_word_stats
    (day, language, lemma, views, viewers, avg_dwell_ms, detail_opens, audio_plays, favorites, saves, shares,
     game_answers, game_correct)
  with ev as (
    select e.install_id, coalesce(e.language, 'unknown') as language, e.name, e.props
    from public.app_events e
    where e.ts >= v_from and e.ts < v_to
      and e.name in ('word_viewed', 'word_detail_opened', 'pronunciation_played', 'favorite_added',
                     'saved_added', 'word_shared', 'game_answer')
  ),
  dwell as (
    select language, left(props ->> 'prev_lemma', 80) as lemma,
           avg(private.to_int(props ->> 'prev_dwell_ms'))::integer as avg_dwell_ms
    from ev
    where name = 'word_viewed' and props ->> 'prev_lemma' is not null
      and private.to_int(props ->> 'prev_dwell_ms') between 0 and 600000
    group by 1, 2
  ),
  counts as (
    select language, left(props ->> 'lemma', 80) as lemma,
      count(*) filter (where name = 'word_viewed') as views,
      count(distinct install_id) filter (where name = 'word_viewed') as viewers,
      count(*) filter (where name = 'word_detail_opened') as detail_opens,
      count(*) filter (where name = 'pronunciation_played') as audio_plays,
      count(*) filter (where name = 'favorite_added') as favorites,
      count(*) filter (where name = 'saved_added') as saves,
      count(*) filter (where name = 'word_shared') as shares,
      count(*) filter (where name = 'game_answer') as game_answers,
      count(*) filter (where name = 'game_answer' and props ->> 'correct' = 'true') as game_correct
    from ev
    where props ->> 'lemma' is not null
    group by 1, 2
  )
  select target_day, c.language, c.lemma, c.views, c.viewers, d.avg_dwell_ms, c.detail_opens, c.audio_plays,
         c.favorites, c.saves, c.shares, c.game_answers, c.game_correct
  from counts c
  left join dwell d using (language, lemma);

  -- Games, per mode.
  insert into public.daily_game_stats
    (day, language, mode, started, finished, abandoned, players, answers, correct, avg_score)
  select
    target_day, coalesce(e.language, 'unknown'), coalesce(e.props ->> 'mode', 'unknown'),
    count(*) filter (where e.name = 'game_started'),
    count(*) filter (where e.name = 'game_finished'),
    count(*) filter (where e.name = 'game_abandoned'),
    count(distinct e.install_id) filter (where e.name = 'game_started'),
    count(*) filter (where e.name = 'game_answer'),
    count(*) filter (where e.name = 'game_answer' and e.props ->> 'correct' = 'true'),
    round(avg(private.to_int(e.props ->> 'correct_count')) filter (where e.name = 'game_finished'), 2)
  from public.app_events e
  where e.ts >= v_from and e.ts < v_to
    and e.name in ('game_started', 'game_finished', 'game_abandoned', 'game_answer')
  group by 2, 3;
end;
$$;

create or replace function private.refresh_recent_stats()
returns void
language sql
security definer
set search_path = ''
as $$
  select private.refresh_daily_stats((now() at time zone 'utc')::date - 1);
  select private.refresh_daily_stats((now() at time zone 'utc')::date);
$$;

create or replace function private.refresh_cohort_retention(p_from date, p_to date)
returns void
language plpgsql
security definer
set search_path = ''
as $$
begin
  delete from public.daily_cohort_retention where cohort_day between p_from and p_to;

  insert into public.daily_cohort_retention
    (cohort_day, language, installs, onboarded, saw_paywall, trials, paid,
     d1, d2, d3, d7, d14, d30, d60, d90, week1, week2)
  with c as (
    select x.install_id, (x.first_seen_at at time zone 'utc')::date as cohort_day,
           coalesce(x.first_language, 'unknown') as language,
           x.onboarding_completed_at is not null as onboarded,
           x.first_paywall_at is not null as saw_paywall,
           x.trial_started_at is not null as trial,
           x.paid_at is not null as paid
    from public.installs x
    where x.first_seen_at >= p_from::timestamp at time zone 'utc'
      and x.first_seen_at < (p_to + 1)::timestamp at time zone 'utc'
  ),
  per_install as (
    select c.install_id,
           bool_or(d.day - c.cohort_day = 1) as d1,
           bool_or(d.day - c.cohort_day = 2) as d2,
           bool_or(d.day - c.cohort_day = 3) as d3,
           bool_or(d.day - c.cohort_day = 7) as d7,
           bool_or(d.day - c.cohort_day = 14) as d14,
           bool_or(d.day - c.cohort_day = 30) as d30,
           bool_or(d.day - c.cohort_day = 60) as d60,
           bool_or(d.day - c.cohort_day = 90) as d90,
           bool_or(d.day - c.cohort_day between 1 and 7) as week1,
           bool_or(d.day - c.cohort_day between 8 and 14) as week2
    from c
    join public.install_days d on d.install_id = c.install_id and d.day > c.cohort_day and d.day <= c.cohort_day + 90
    group by c.install_id
  )
  select c.cohort_day, c.language, count(*),
         count(*) filter (where c.onboarded), count(*) filter (where c.saw_paywall),
         count(*) filter (where c.trial), count(*) filter (where c.paid),
         count(*) filter (where p.d1), count(*) filter (where p.d2), count(*) filter (where p.d3),
         count(*) filter (where p.d7), count(*) filter (where p.d14), count(*) filter (where p.d30),
         count(*) filter (where p.d60), count(*) filter (where p.d90),
         count(*) filter (where p.week1), count(*) filter (where p.week2)
  from c
  left join per_install p using (install_id)
  group by c.cohort_day, c.language;
end;
$$;

create or replace function private.refresh_recent_cohort_retention()
returns void
language sql
security definer
set search_path = ''
as $$
  select private.refresh_cohort_retention((now() at time zone 'utc')::date - 95, (now() at time zone 'utc')::date);
$$;

revoke all on all functions in schema private from public, anon, authenticated;

select cron.schedule('analytics-daily-stats', '7 * * * *', 'select private.refresh_recent_stats()');
select cron.schedule('analytics-cohort-retention', '17 * * * *', 'select private.refresh_recent_cohort_retention()');

-- ---------------------------------------------------------------------------
-- Ready-made reads (service role only).

-- Every install with its account and the profile it backed up.
create view public.v_installs
with (security_invoker = true) as
select
  x.*,
  u.email,
  u.is_anonymous,
  u.raw_app_meta_data ->> 'provider' as account_provider,
  p.display_name as profile_name,
  (x.last_seen_at::date - x.first_seen_at::date) as days_since_first_open
from public.installs x
left join auth.users u on u.id = x.user_id
left join public.profiles p on p.user_id = x.user_id;

-- The onboarding funnel of the last 30 days: installs that reached each page.
create view public.v_onboarding_funnel
with (security_invoker = true) as
with steps as (
  select split_part(key, ' ', 1)::integer as step_index, substr(key, position(' ' in key) + 1) as step,
         sum(installs) as installs
  from public.daily_onboarding_stats
  where kind = 'step' and day >= (now() at time zone 'utc')::date - 29 and split_part(key, ' ', 1) ~ '^\d+$'
  group by 1, 2
)
select step_index, step, installs,
       round(100.0 * installs / nullif(first_value(installs) over (order by step_index), 0), 1) as pct_of_start,
       round(100.0 * installs / nullif(lag(installs) over (order by step_index), 0), 1) as pct_of_previous
from steps
order by step_index;

-- Every answer to every question, over all installs.
create view public.v_onboarding_answers
with (security_invoker = true) as
with a as (
  select o.question, unnest(o.answers) as answer, o.install_id from public.onboarding_answers o
),
q as (
  select question, count(distinct install_id) as answered from public.onboarding_answers group by question
)
select a.question, a.answer, count(distinct a.install_id) as installs, q.answered,
       round(100.0 * count(distinct a.install_id) / nullif(q.answered, 0), 1) as pct
from a join q using (question)
group by a.question, a.answer, q.answered
order by a.question, installs desc;

-- Retention per cohort, all languages together, in percent once the day has passed.
create view public.v_retention
with (security_invoker = true) as
with c as (
  select cohort_day, sum(installs) as installs, sum(onboarded) as onboarded, sum(saw_paywall) as saw_paywall,
         sum(trials) as trials, sum(paid) as paid,
         sum(d1) as d1, sum(d2) as d2, sum(d3) as d3, sum(d7) as d7, sum(d14) as d14, sum(d30) as d30,
         sum(d60) as d60, sum(d90) as d90, sum(week1) as week1
  from public.daily_cohort_retention
  group by cohort_day
),
today as (select (now() at time zone 'utc')::date as d)
select c.cohort_day, c.installs,
       round(100.0 * c.onboarded / nullif(c.installs, 0), 1) as onboarded_pct,
       round(100.0 * c.saw_paywall / nullif(c.installs, 0), 1) as paywall_pct,
       round(100.0 * c.trials / nullif(c.installs, 0), 1) as trial_pct,
       round(100.0 * c.paid / nullif(c.installs, 0), 1) as paid_pct,
       case when c.cohort_day + 1 < t.d then round(100.0 * c.d1 / nullif(c.installs, 0), 1) end as d1_pct,
       case when c.cohort_day + 2 < t.d then round(100.0 * c.d2 / nullif(c.installs, 0), 1) end as d2_pct,
       case when c.cohort_day + 3 < t.d then round(100.0 * c.d3 / nullif(c.installs, 0), 1) end as d3_pct,
       case when c.cohort_day + 7 < t.d then round(100.0 * c.d7 / nullif(c.installs, 0), 1) end as d7_pct,
       case when c.cohort_day + 14 < t.d then round(100.0 * c.d14 / nullif(c.installs, 0), 1) end as d14_pct,
       case when c.cohort_day + 30 < t.d then round(100.0 * c.d30 / nullif(c.installs, 0), 1) end as d30_pct,
       case when c.cohort_day + 60 < t.d then round(100.0 * c.d60 / nullif(c.installs, 0), 1) end as d60_pct,
       case when c.cohort_day + 90 < t.d then round(100.0 * c.d90 / nullif(c.installs, 0), 1) end as d90_pct,
       case when c.cohort_day + 7 < t.d then round(100.0 * c.week1 / nullif(c.installs, 0), 1) end as week1_pct
from c cross join today t
order by c.cohort_day desc;

-- One line per day: installs, use, money.
create view public.v_daily_kpis
with (security_invoker = true) as
with u as (
  select day, sum(active_installs) as active_installs, sum(new_installs) as new_installs, sum(sessions) as sessions,
         sum(foreground_seconds) as foreground_seconds, sum(words_viewed) as words_viewed,
         sum(games_finished) as games_finished, sum(paywall_views) as paywall_views, sum(purchases) as purchases,
         sum(onboarding_completed) as onboarding_completed
  from public.daily_usage_stats
  group by day
),
s as (
  select (event_ts at time zone 'utc')::date as day,
         count(*) filter (where type = 'INITIAL_PURCHASE' and upper(coalesce(period_type, '')) = 'TRIAL') as trials,
         count(*) filter (where type = 'RENEWAL' and is_trial_conversion) as trial_conversions,
         count(*) filter (where type = 'INITIAL_PURCHASE' and upper(coalesce(period_type, '')) <> 'TRIAL') as direct_purchases,
         count(*) filter (where type = 'CANCELLATION') as cancellations,
         sum(case when type in ('INITIAL_PURCHASE', 'RENEWAL', 'NON_RENEWING_PURCHASE', 'PRODUCT_CHANGE')
                       and price > 0 then price
                  when type = 'CANCELLATION' and price < 0 then price else 0 end) as revenue_usd,
         sum(case when type in ('INITIAL_PURCHASE', 'RENEWAL', 'NON_RENEWING_PURCHASE', 'PRODUCT_CHANGE')
                       and price > 0 then price * coalesce(takehome_percentage, 0.7)
                  when type = 'CANCELLATION' and price < 0 then price * coalesce(takehome_percentage, 0.7)
                  else 0 end) as proceeds_usd
  from public.subscription_events
  where coalesce(environment, 'PRODUCTION') = 'PRODUCTION'
  group by 1
)
select coalesce(u.day, s.day) as day, u.active_installs, u.new_installs, u.onboarding_completed, u.sessions,
       round(u.foreground_seconds / nullif(u.active_installs, 0) / 60.0, 1) as minutes_per_active,
       u.words_viewed, u.games_finished, u.paywall_views, u.purchases as purchases_in_app,
       s.trials, s.trial_conversions, s.direct_purchases, s.cancellations,
       round(s.revenue_usd, 2) as revenue_usd, round(s.proceeds_usd, 2) as proceeds_usd
from u full join s on s.day = u.day
order by 1 desc;

-- Paywalls of the last 30 days, by where they were opened from.
create view public.v_paywall_conversion
with (security_invoker = true) as
select source, paywall, sum(views) as views, sum(viewers) as viewers, sum(purchases_started) as purchases_started,
       sum(purchases_completed) as purchases_completed, sum(trials) as trials,
       sum(purchases_cancelled) as purchases_cancelled, sum(purchases_failed) as purchases_failed,
       round(100.0 * sum(buyers) / nullif(sum(viewers), 0), 2) as conversion_pct
from public.daily_paywall_stats
where day >= (now() at time zone 'utc')::date - 29
group by source, paywall
order by views desc;

revoke all on public.v_installs, public.v_onboarding_funnel, public.v_onboarding_answers, public.v_retention,
  public.v_daily_kpis, public.v_paywall_conversion from anon, authenticated;

-- ---------------------------------------------------------------------------
-- Deleting an account also erases what was collected about its installs.
-- Subscription events stay (they are accounting records) without the account.

create or replace function public.delete_account()
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  me uuid := (select auth.uid());
begin
  if me is null then
    raise exception 'Not signed in';
  end if;
  delete from public.app_events
  where user_id = me or install_id in (select install_id from public.installs where user_id = me);
  delete from public.install_days where install_id in (select install_id from public.installs where user_id = me);
  delete from public.onboarding_answers where install_id in (select install_id from public.installs where user_id = me);
  update public.subscription_events set user_id = null where user_id = me;
  delete from public.installs where user_id = me;
  delete from auth.users where id = me;
end;
$$;

revoke execute on function public.delete_account() from public, anon;
grant execute on function public.delete_account() to authenticated;
