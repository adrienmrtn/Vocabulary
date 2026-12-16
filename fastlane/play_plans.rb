# Creates in Google Play the base plans of the subscription bovary_premium that
# the paywall versions (Supabase table paywall_variants) can sell on Android,
# and activates them. RevenueCat already knows them as bovary_premium:<plan>.
#
#   annual-1999  19.99 a year, no trial
#   annual-2999  29.99 a year, 3 days free for new subscribers
#   annual-3999  39.99 a year, 3 days free for new subscribers
#   monthly       9.99 a month
#   weekly        6.99 a week
#
# Like the plan "annual" (19.99 USD in the United States) and the App Store,
# the price is the US one; the other countries get Google's own conversion of
# it, the one the Play Console proposes (with each country's taxes). With
# BASE_CURRENCY=EUR the amounts are taken as euros before tax instead. The countries, the renewal
# settings and the free trial copy the existing plan "annual" and its offer.
# A plan or offer that already exists is left as it is, only activated if it
# is still a draft. With DRY_RUN=1 it only prints what it would create.
#
#   PLAY_SERVICE_ACCOUNT_JSON='{...}' bundle exec ruby fastlane/play_plans.rb
require "json"
require "stringio"
require "googleauth"
require "google/apis/androidpublisher_v3"

PACKAGE = "com.vikstudios.bovary".freeze
PRODUCT = "bovary_premium".freeze
MODEL = "annual".freeze
# The version of Google's list of countries and currencies the prices follow:
# the one of the price conversion, as Google requires the newest.
regions_version = nil
DRY_RUN = ENV["DRY_RUN"] == "1"
BASE_CURRENCY = ENV.fetch("BASE_CURRENCY", "USD")

PLANS = [
  { id: "annual-1999", period: "P1Y", price: "19.99", trial: false },
  { id: "annual-2999", period: "P1Y", price: "29.99", trial: true },
  { id: "annual-3999", period: "P1Y", price: "39.99", trial: true },
  { id: "monthly", period: "P1M", price: "9.99", trial: false },
  { id: "weekly", period: "P1W", price: "6.99", trial: false }
].freeze

# Google allows a grace period no longer than the plan allows: a week's plan gets three days.
GRACE = { "P1Y" => nil, "P1M" => "P7D", "P1W" => "P3D" }.freeze

AP = Google::Apis::AndroidpublisherV3

service = AP::AndroidPublisherService.new
service.authorization = Google::Auth::ServiceAccountCredentials.make_creds(
  json_key_io: StringIO.new(ENV.fetch("PLAY_SERVICE_ACCOUNT_JSON")),
  scope: "https://www.googleapis.com/auth/androidpublisher"
)

def money(text, currency)
  units, cents = text.split(".")
  AP::Money.new(currency_code: currency, units: units, nanos: cents.ljust(9, "0").to_i)
end

def show(price)
  price ? "#{price.units}.#{format('%02d', (price.nanos || 0) / 10_000_000)} #{price.currency_code}" : "?"
end

def refused(error)
  "#{error.message} #{error.respond_to?(:body) ? error.body : ''}"
end

begin
  subscription = service.get_monetization_subscription(PACKAGE, PRODUCT)
rescue Google::Apis::Error => e
  abort "Could not read #{PRODUCT}: #{refused(e)}"
end

plans = subscription.base_plans || []
model = plans.find { |p| p.base_plan_id == MODEL } or abort "No plan #{MODEL} to copy in #{PRODUCT}."
regions = (model.regional_configs || []).map(&:region_code)
puts "#{PRODUCT}: plans #{plans.map { |p| "#{p.base_plan_id} (#{p.state})" }.join(', ')}"
puts "#{MODEL} is sold in #{regions.size} countries; renewal #{model.auto_renewing_base_plan_type.to_h.to_json}"
%w[US FR DE GB].each do |region|
  price = (model.regional_configs || []).find { |c| c.region_code == region }&.price
  puts "   #{MODEL} in #{region}: #{show(price)}"
end

model_offers = service.list_monetization_subscription_base_plan_offers(PACKAGE, PRODUCT, MODEL).subscription_offers || []
trial_model = model_offers.find do |offer|
  phases = offer.phases || []
  phases.size == 1 && (phases.first.regional_configs || []).all? { |c| c.free }
end
puts trial_model ? "free trial copied from offer #{trial_model.offer_id} (#{trial_model.phases.first.duration})" :
                   "no free trial offer on #{MODEL}"

created = []
PLANS.each do |spec|
  next if plans.any? { |p| p.base_plan_id == spec[:id] }

  converted = service.convert_monetization_region_prices(
    PACKAGE, AP::ConvertRegionPricesRequest.new(price: money(spec[:price], BASE_CURRENCY))
  )
  regions_version ||= converted.region_version&.version
  prices = converted.converted_region_prices || {}
  configs = regions.filter_map do |region|
    price = prices[region]&.price
    next puts("   #{spec[:id]}: no converted price for #{region}, left out") unless price

    AP::RegionalBasePlanConfig.new(region_code: region, price: price, new_subscriber_availability: true)
  end
  renewal = model.auto_renewing_base_plan_type
  plan = AP::BasePlan.new(
    base_plan_id: spec[:id],
    auto_renewing_base_plan_type: AP::AutoRenewingBasePlanType.new(
      billing_period_duration: spec[:period],
      grace_period_duration: GRACE[spec[:period]] || renewal.grace_period_duration,
      account_hold_duration: spec[:period] == "P1Y" ? renewal.account_hold_duration : nil,
      resubscribe_state: renewal.resubscribe_state,
      proration_mode: renewal.proration_mode,
      legacy_compatible: false
    ),
    regional_configs: configs
  )
  if model.other_regions_config && converted.converted_other_regions_price
    other = converted.converted_other_regions_price
    plan.other_regions_config = AP::OtherRegionsBasePlanConfig.new(
      eur_price: other.eur_price, usd_price: other.usd_price, new_subscriber_availability: true
    )
  end
  at = ->(region) { show(configs.find { |c| c.region_code == region }&.price) }
  puts "   new plan #{spec[:id]}: #{spec[:period]}, #{configs.size} countries, " \
       "US #{at['US']}, FR #{at['FR']}, DE #{at['DE']}, GB #{at['GB']}"
  created << plan
end

if created.any? && !DRY_RUN
  subscription.base_plans = plans + created
  begin
    service.patch_monetization_subscription(PACKAGE, PRODUCT, subscription,
                                            update_mask: "basePlans", regions_version_version: regions_version || "2025/03")
    puts "Plans created: #{created.map(&:base_plan_id).join(', ')}"
  rescue Google::Apis::Error => e
    abort "Google Play refused the plans: #{refused(e)}"
  end
end

# Activation, and the free trials. The regions version, when no plan was converted above.
regions_version ||= service.convert_monetization_region_prices(
  PACKAGE, AP::ConvertRegionPricesRequest.new(price: money("1.00", BASE_CURRENCY))
).region_version&.version
failures = []
current = DRY_RUN ? plans : (service.get_monetization_subscription(PACKAGE, PRODUCT).base_plans || [])
PLANS.each do |spec|
  plan = current.find { |p| p.base_plan_id == spec[:id] }
  next puts("   #{spec[:id]}: would be created") unless plan

  if plan.state != "ACTIVE"
    if DRY_RUN
      puts "   #{spec[:id]}: would be activated (#{plan.state})"
    else
      begin
        service.activate_base_plan(PACKAGE, PRODUCT, spec[:id], AP::ActivateBasePlanRequest.new(
          package_name: PACKAGE, product_id: PRODUCT, base_plan_id: spec[:id]
        ))
        puts "   #{spec[:id]}: activated"
      rescue Google::Apis::Error => e
        failures << "#{spec[:id]}: activation refused: #{refused(e)}"
      end
    end
  else
    puts "   #{spec[:id]}: active"
  end

  next unless spec[:trial] && trial_model

  offers = service.list_monetization_subscription_base_plan_offers(PACKAGE, PRODUCT, spec[:id]).subscription_offers || []
  offer = offers.find { |o| o.offer_id == trial_model.offer_id }
  plan_regions = (plan.regional_configs || []).map(&:region_code)
  unless offer
    phase = trial_model.phases.first
    # A list left empty must be an empty list: nil breaks the request's JSON.
    offer = AP::SubscriptionOffer.new(
      package_name: PACKAGE, product_id: PRODUCT, base_plan_id: spec[:id], offer_id: trial_model.offer_id,
      targeting: trial_model.targeting, offer_tags: trial_model.offer_tags || [],
      phases: [AP::SubscriptionOfferPhase.new(
        recurrence_count: phase.recurrence_count, duration: phase.duration,
        regional_configs: (phase.regional_configs || []).select { |c| plan_regions.include?(c.region_code) },
        **(plan.other_regions_config && phase.other_regions_config ? { other_regions_config: phase.other_regions_config } : {})
      )],
      regional_configs: (trial_model.regional_configs || []).select { |c| plan_regions.include?(c.region_code) },
      **(plan.other_regions_config && trial_model.other_regions_config ? { other_regions_config: trial_model.other_regions_config } : {})
    )
    if DRY_RUN
      puts "   #{spec[:id]}: would get the offer #{offer.offer_id} (#{phase.duration} free)"
      next
    end
    begin
      offer = service.create_monetization_subscription_base_plan_offer(
        PACKAGE, PRODUCT, spec[:id], offer, offer_id: offer.offer_id, regions_version_version: regions_version || "2025/03"
      )
      puts "   #{spec[:id]}: offer #{offer.offer_id} created (#{phase.duration} free)"
    rescue Google::Apis::Error => e
      failures << "#{spec[:id]}: free trial refused: #{refused(e)}"
      next
    end
  end
  next if offer.state == "ACTIVE" || DRY_RUN

  begin
    service.activate_subscription_offer(PACKAGE, PRODUCT, spec[:id], offer.offer_id,
                                        AP::ActivateSubscriptionOfferRequest.new(
                                          package_name: PACKAGE, product_id: PRODUCT,
                                          base_plan_id: spec[:id], offer_id: offer.offer_id
                                        ))
    puts "   #{spec[:id]}: offer #{offer.offer_id} activated"
  rescue Google::Apis::Error => e
    failures << "#{spec[:id]}: offer activation refused: #{refused(e)}"
  end
end

abort "Not everything went through:\n#{failures.join("\n")}" if failures.any?
puts DRY_RUN ? "Dry run: nothing was changed." : "Google Play holds every plan the paywall versions use."
