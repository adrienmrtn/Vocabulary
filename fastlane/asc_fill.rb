# Fills the fields App Store Connect was missing for the first submission:
# the privacy policy URL, the support URL, the copyright and the notes for the
# reviewer. A field that already holds something is left as it is.
#
#   ASC_KEY_ID=... ASC_ISSUER_ID=... ASC_KEY_P8=... bundle exec ruby fastlane/asc_fill.rb
require "base64"
require "json"
require "jwt"
require "net/http"
require "openssl"

BUNDLE_ID = "com.vikstudios.bovary".freeze
HOST = "api.appstoreconnect.apple.com".freeze
PRIVACY_URL = "https://vikstudios.com/bovary".freeze
SUPPORT_URL = "https://vikstudios.com/bovary/support".freeze
COPYRIGHT = "2026 Vik Studios SAS".freeze
NOTES = <<~TEXT.strip.freeze
  Bovary works without an account. Signing in with Apple or Google is optional (Profile > gear > Settings) and only backs up the member's progress.

  Every day, a member without a subscription reads one free lesson and sees a few words. The subscription (Bovary Premium) removes the daily limit and opens every lesson, topic and game. The offer appears at the end of the onboarding, with a close button. When it is closed, a lower yearly price is offered, and stays available for 24 hours from the crown on the home page.

  Duels: a member plays four rounds of five questions against a friend or another reader. When nobody is free, the opponent is played by the app. There is no chat.

  To delete all data: Profile > gear > Settings > Delete my data. It erases the data on our servers and on the device, with or without an account.

  Notifications are optional: words of the day at the times the member chooses, a reminder the day before a free trial ends, and news of a duel.
TEXT

def token
  names = %w[ASC_KEY_P8_BASE64 ASC_KEY_P8]
  name = names.find { |candidate| !ENV[candidate].to_s.strip.empty? }
  abort "No private key in the repository secrets." if name.nil?
  raw = ENV[name].strip
  pem = (raw.include?("BEGIN") ? raw : Base64.decode64(raw)).gsub("\\n", "\n")
  now = Time.now.to_i
  JWT.encode({ iss: ENV.fetch("ASC_ISSUER_ID").strip, iat: now, exp: now + 900, aud: "appstoreconnect-v1" },
             OpenSSL::PKey.read(pem), "ES256", { kid: ENV.fetch("ASC_KEY_ID").strip, typ: "JWT" })
end

TOKEN = token

def call(method, path, body = nil)
  uri = URI("https://#{HOST}#{path}")
  request = Net::HTTP.const_get(method).new(uri)
  request["Authorization"] = "Bearer #{TOKEN}"
  if body
    request["Content-Type"] = "application/json"
    request.body = JSON.generate(body)
  end
  response = Net::HTTP.start(uri.host, uri.port, use_ssl: true) { |http| http.request(request) }
  ok = response.code.start_with?("2")
  unless ok
    detail = begin
      JSON.parse(response.body)["errors"].map { |e| e["detail"] || e["title"] }.join("; ")
    rescue StandardError
      response.body.to_s[0, 200]
    end
    puts "   FAILED #{method} #{path.split('?').first}: HTTP #{response.code} #{detail}"
  end
  [ok, ok && !response.body.to_s.empty? ? JSON.parse(response.body) : nil]
end

def blank?(value)
  value.nil? || value.to_s.strip.empty?
end

_, apps = call(:Get, "/v1/apps?filter[bundleId]=#{BUNDLE_ID}")
app = apps && apps["data"].first
abort "No app with bundle id #{BUNDLE_ID} for this key." if app.nil?
app_id = app["id"]

puts "== Privacy policy URL"
_, infos = call(:Get, "/v1/apps/#{app_id}/appInfos")
(infos ? infos["data"] : []).each do |info|
  state = info["attributes"]["state"] || info["attributes"]["appStoreState"]
  next unless state == "PREPARE_FOR_SUBMISSION"

  _, locs = call(:Get, "/v1/appInfos/#{info['id']}/appInfoLocalizations?limit=200")
  (locs ? locs["data"] : []).each do |loc|
    locale = loc["attributes"]["locale"]
    unless blank?(loc["attributes"]["privacyPolicyUrl"])
      puts "   #{locale}: kept"
      next
    end
    ok, = call(:Patch, "/v1/appInfoLocalizations/#{loc['id']}",
               { data: { type: "appInfoLocalizations", id: loc["id"], attributes: { privacyPolicyUrl: PRIVACY_URL } } })
    puts "   #{locale}: set" if ok
  end
end

_, versions = call(:Get, "/v1/apps/#{app_id}/appStoreVersions?limit=10")
editable = (versions ? versions["data"] : []).select do |version|
  (version["attributes"]["appVersionState"] || version["attributes"]["appStoreState"]) == "PREPARE_FOR_SUBMISSION"
end
puts "No version being prepared." if editable.empty?

editable.each do |version|
  puts "== Version #{version['attributes']['versionString']}"
  if blank?(version["attributes"]["copyright"])
    ok, = call(:Patch, "/v1/appStoreVersions/#{version['id']}",
               { data: { type: "appStoreVersions", id: version["id"], attributes: { copyright: COPYRIGHT } } })
    puts "   copyright: set" if ok
  else
    puts "   copyright: kept"
  end

  _, locs = call(:Get, "/v1/appStoreVersions/#{version['id']}/appStoreVersionLocalizations?limit=200")
  (locs ? locs["data"] : []).each do |loc|
    locale = loc["attributes"]["locale"]
    unless blank?(loc["attributes"]["supportUrl"])
      puts "   support URL #{locale}: kept"
      next
    end
    ok, = call(:Patch, "/v1/appStoreVersionLocalizations/#{loc['id']}",
               { data: { type: "appStoreVersionLocalizations", id: loc["id"], attributes: { supportUrl: SUPPORT_URL } } })
    puts "   support URL #{locale}: set" if ok
  end

  found, detail = call(:Get, "/v1/appStoreVersions/#{version['id']}/appStoreReviewDetail")
  existing = found && detail ? detail["data"] : nil
  if existing.nil?
    ok, = call(:Post, "/v1/appStoreReviewDetails",
               { data: { type: "appStoreReviewDetails",
                         attributes: { notes: NOTES, demoAccountRequired: false },
                         relationships: { appStoreVersion: { data: { type: "appStoreVersions", id: version["id"] } } } } })
    puts "   notes for the reviewer: set (no sign-in needed)" if ok
  elsif blank?(existing["attributes"]["notes"])
    ok, = call(:Patch, "/v1/appStoreReviewDetails/#{existing['id']}",
               { data: { type: "appStoreReviewDetails", id: existing["id"],
                         attributes: { notes: NOTES, demoAccountRequired: false } } })
    puts "   notes for the reviewer: set" if ok
  else
    puts "   notes for the reviewer: kept"
  end
end
