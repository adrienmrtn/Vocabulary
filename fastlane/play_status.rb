# Prints what Google Play holds for the app: its tracks and their releases,
# and the subscriptions with their plans and offers. It only reads: the edit
# it opens to read the tracks is deleted, never committed.
#
#   PLAY_SERVICE_ACCOUNT_JSON='{...}' bundle exec ruby fastlane/play_status.rb
require "json"
require "stringio"
require "googleauth"
require "google/apis/androidpublisher_v3"

PACKAGE = "com.vikstudios.bovary".freeze

service = Google::Apis::AndroidpublisherV3::AndroidPublisherService.new
service.authorization = Google::Auth::ServiceAccountCredentials.make_creds(
  json_key_io: StringIO.new(ENV.fetch("PLAY_SERVICE_ACCOUNT_JSON")),
  scope: "https://www.googleapis.com/auth/androidpublisher"
)

puts "== Tracks"
edit = service.insert_edit(PACKAGE)
begin
  tracks = service.list_edit_tracks(PACKAGE, edit.id).tracks || []
  tracks.each do |track|
    releases = track.releases || []
    next if releases.empty?

    puts "   #{track.track}:"
    releases.each do |release|
      codes = (release.version_codes || []).join(", ")
      puts "     #{release.name || '(no name)'}: #{release.status}, version codes #{codes}"
    end
  end
  puts "   no release on any track" if tracks.all? { |t| (t.releases || []).empty? }
  details = service.get_edit_detail(PACKAGE, edit.id)
  puts "   default language #{details.default_language}, contact e-mail #{details.contact_email ? 'set' : 'MISSING'}" \
       ", website #{details.contact_website ? 'set' : 'MISSING'}"
  listings = service.list_edit_listings(PACKAGE, edit.id).listings || []
  puts "   store listings in #{listings.size} languages: #{listings.map(&:language).sort.join(' ')}"
  bundles = service.list_edit_bundles(PACKAGE, edit.id).bundles || []
  puts "   bundles uploaded: #{bundles.map(&:version_code).sort.join(', ')}"
ensure
  service.delete_edit(PACKAGE, edit.id)
end

puts
puts "== Subscriptions"
subs = service.list_monetization_subscriptions(PACKAGE).subscriptions || []
puts "   none" if subs.empty?
subs.each do |sub|
  puts "   #{sub.product_id}: #{(sub.listings || []).size} language(s)"
  (sub.base_plans || []).each do |plan|
    period = plan.auto_renewing_base_plan_type&.billing_period_duration
    us = (plan.regional_configs || []).find { |c| c.region_code == "US" }
    price = us&.price ? "#{us.price.units}.#{format('%02d', (us.price.nanos || 0) / 10_000_000)} #{us.price.currency_code}" : "?"
    puts "     plan #{plan.base_plan_id}: #{plan.state}, #{period}, US #{price}"
    offers = service.list_monetization_subscription_base_plan_offers(PACKAGE, sub.product_id, plan.base_plan_id).subscription_offers || []
    offers.each do |offer|
      phases = (offer.phases || []).map(&:duration).join(" + ")
      puts "       offer #{offer.offer_id}: #{offer.state}, #{phases}"
    end
  end
end
