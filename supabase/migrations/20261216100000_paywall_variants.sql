-- Which subscriptions the paywall sells, set from here without an app update.
--
-- Each row of paywall_variants is one version of the paywall:
--
--   offering            the RevenueCat offering of the paywall: its yearly plan
--                       is the main offer, its other plans are under "other plans"
--   discount_offering   the RevenueCat offering of the lower price shown once
--                       the paywall is closed (empty: no lower price)
--   weight              the share of new installs that get this version, relative
--                       to the other weights (100 and 0: everyone gets the first)
--
-- Each install draws its version once, among the rows whose weight is above 0,
-- and keeps it. Changing a weight only changes what the next installs draw.
-- Deleting a row sends the installs that had it to a new draw. When no weight is
-- above 0, or when Supabase can't be reached, the apps use RevenueCat's current
-- offering and the offering "discount", as before.
--
-- A version whose offering has nothing to sell on a platform (a Google Play plan
-- not created yet) shows the current offering there, and is recorded as
-- "default" for that install.
--
-- The version an install uses arrives with the event paywall_variant
-- (log_events) and is kept in installs.paywall_variant; every paywall and
-- purchase event also carries it in props.paywall_variant. The view
-- paywall_variant_breakdown counts, per version and platform, the installs,
-- trials, payers and revenue.

create table if not exists public.paywall_variants (
  id text primary key check (id ~ '^[a-z0-9_]{1,40}$'),
  weight integer not null default 0 check (weight >= 0),
  offering text not null check (length(offering) between 1 and 200),
  discount_offering text check (discount_offering is null or length(discount_offering) between 1 and 200),
  note text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

comment on table public.paywall_variants is
  'Versions du paywall, tirées au sort une fois par installation selon leur poids. offering = offre RevenueCat du paywall (abonnement annuel en principal + autres offres), discount_offering = offre RevenueCat de la réduction à la fermeture (vide = pas de réduction). Un poids à 0 ne sert plus aux nouvelles installations ; supprimer une ligne fait retirer au sort ceux qui l''avaient.';
comment on column public.paywall_variants.weight is
  'Poids relatif parmi les lignes au poids > 0 (ex. 70 et 30 = 70 % / 30 % des nouvelles installations).';
comment on column public.paywall_variants.offering is
  'Identifiant de l''offre RevenueCat du paywall : default, annual_1999, annual_2999_trial, annual_3999_trial, annual_1999_trial_weekly…';
comment on column public.paywall_variants.discount_offering is
  'Identifiant de l''offre RevenueCat de la réduction après fermeture : discount (14,99), discount_1999 (19,99 sans essai), ou vide pour aucune.';

alter table public.paywall_variants enable row level security;

drop policy if exists "Paywall variants are public" on public.paywall_variants;
create policy "Paywall variants are public" on public.paywall_variants
  for select to anon, authenticated using (true);

revoke all on public.paywall_variants from anon, authenticated;
grant select on public.paywall_variants to anon, authenticated;

create or replace function private.touch_paywall_variant()
returns trigger language plpgsql set search_path = '' as $$
begin
  new.updated_at := now();
  return new;
end $$;

drop trigger if exists touch_paywall_variant on public.paywall_variants;
create trigger touch_paywall_variant
  before update on public.paywall_variants
  for each row execute function private.touch_paywall_variant();

-- Today's paywall keeps everyone; the other versions wait at 0.
insert into public.paywall_variants (id, weight, offering, discount_offering, note) values
  ('default', 100, 'default', 'discount',
   'Annuel 19,99 avec essai + mensuel 9,99 ; réduction annuel 14,99'),
  ('annual_1999_no_trial', 0, 'annual_1999', 'discount',
   'Annuel 19,99 sans essai + mensuel 9,99 ; réduction annuel 14,99'),
  ('annual_2999_trial', 0, 'annual_2999_trial', 'discount',
   'Annuel 29,99 avec essai + mensuel 9,99 ; réduction annuel 14,99'),
  ('annual_2999_trial_d1999', 0, 'annual_2999_trial', 'discount_1999',
   'Annuel 29,99 avec essai + mensuel 9,99 ; réduction annuel 19,99'),
  ('annual_3999_trial', 0, 'annual_3999_trial', 'discount_1999',
   'Annuel 39,99 avec essai + mensuel 9,99 ; réduction annuel 19,99'),
  ('weekly', 0, 'annual_1999_trial_weekly', 'discount',
   'Annuel 19,99 avec essai + hebdo 6,99 ; réduction annuel 14,99'),
  ('default_no_discount', 0, 'default', null,
   'Annuel 19,99 avec essai + mensuel 9,99 ; pas de réduction')
on conflict (id) do nothing;

-- The version each install uses.
alter table public.installs
  add column if not exists paywall_variant text,
  add column if not exists paywall_variant_at timestamptz;

comment on column public.installs.paywall_variant is
  'Version du paywall montrée à cette installation (paywall_variants.id), ou default quand l''offre tirée n''a rien à vendre sur la plateforme.';

create index if not exists installs_paywall_variant_idx on public.installs (paywall_variant);

create or replace function private.on_paywall_variant()
returns trigger language plpgsql security definer set search_path = '' as $$
begin
  if new.name = 'paywall_variant' and coalesce(new.props ->> 'variant', '') ~ '^[a-z0-9_]{1,40}$' then
    update public.installs
       set paywall_variant = new.props ->> 'variant',
           paywall_variant_at = new.ts,
           updated_at = now()
     where install_id = new.install_id
       and (paywall_variant_at is null or paywall_variant_at <= new.ts);
  end if;
  return null;
end $$;

drop trigger if exists paywall_variant on public.app_events;
create trigger paywall_variant
  after insert on public.app_events
  for each row when (new.name = 'paywall_variant')
  execute function private.on_paywall_variant();

create or replace view public.paywall_variant_breakdown
with (security_invoker = true) as
select
  coalesce(i.paywall_variant, 'none') as variant,
  i.platform,
  max(v.weight) as weight,
  max(v.offering) as offering,
  max(v.discount_offering) as discount_offering,
  count(*) as installs,
  count(*) filter (where i.onboarding_completed_at is not null) as onboarding_completed,
  count(*) filter (where i.trial_started_at is not null) as trials,
  count(*) filter (where i.paid_at is not null) as payers,
  round(100.0 * count(*) filter (where i.trial_started_at is not null) / nullif(count(*), 0), 2) as trial_rate_pct,
  round(100.0 * count(*) filter (where i.paid_at is not null) / nullif(count(*), 0), 2) as paid_rate_pct,
  coalesce(sum(i.revenue_usd), 0) as revenue_usd,
  round(coalesce(sum(i.revenue_usd), 0) / nullif(count(*), 0), 3) as revenue_per_install_usd
from public.installs i
left join public.paywall_variants v on v.id = i.paywall_variant
group by 1, 2
order by i.platform, installs desc;

comment on view public.paywall_variant_breakdown is
  'Par version du paywall et plateforme : installations, essais, payeurs, taux et revenu (USD). none = installations qui n''ont pas encore reçu de version (anciennes versions de l''app).';

revoke all on public.paywall_variant_breakdown from anon, authenticated;
revoke all on function private.on_paywall_variant() from public;
revoke all on function private.touch_paywall_variant() from public;
