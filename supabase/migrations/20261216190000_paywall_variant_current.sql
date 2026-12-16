-- RevenueCat chooses the paywall's offering: Experiments and Targeting.
--
-- A version whose offering is 'current' shows the customer's current offering
-- in RevenueCat, which an Experiment (A/B/C test of prices, with or without
-- trial) or a Targeting rule changes from the dashboard, with no app update.
-- Its lower price is the offering named by the metadata "discount_offering"
-- of the offering shown ("none": no lower price), else the version's
-- discount_offering. Such an install is recorded as 'rc_' and the offering's
-- identifier (installs.paywall_variant, props.paywall_variant).
--
-- The version 'default' now does that: with no Experiment running, the current
-- offering is 'default', as before. Older builds don't know 'current' and fall
-- back to the current offering and 'discount': the same thing.

comment on column public.paywall_variants.offering is
  'Identifiant de l''offering RevenueCat du paywall, ou current : l''offering courant du client dans RevenueCat (Experiments, Targeting).';

update public.paywall_variants
   set offering = 'current',
       note = 'RevenueCat choisit (offering courant : Experiments, Targeting) ; réduction selon la metadata discount_offering de l''offering'
 where id = 'default';
