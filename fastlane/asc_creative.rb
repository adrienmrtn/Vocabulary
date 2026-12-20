# Puts the creative assets drawn by marketing/creative (build.py, render.js) on
# an App Store version in App Store Connect: the product page header (the same
# picture in every language) and the search results picture (one per
# language). Earlier header and search results pictures of that version are
# replaced. Nothing is submitted for review: they go with the version.
#
#   ASC_KEY_ID=... ASC_ISSUER_ID=... ASC_KEY_P8=... APP_VERSION=1.0.2 \
#     bundle exec ruby fastlane/asc_creative.rb
require "base64"
require "digest"
require "json"
require "jwt"
require "net/http"
require "openssl"

BUNDLE_ID = "com.vikstudios.bovary".freeze
HOST = "api.appstoreconnect.apple.com".freeze
OUT = File.expand_path("../marketing/creative/out", __dir__)

# The folder of each language under out/, and the App Store Connect locales it serves.
LOCALES = {
  "en" => %w[en-US en-GB en-AU en-CA], "fr" => %w[fr-FR fr-CA], "es" => %w[es-ES es-MX], "it" => %w[it],
  "de" => %w[de-DE], "pt-BR" => %w[pt-BR], "pt-PT" => %w[pt-PT], "nl" => %w[nl-NL], "sv" => %w[sv],
  "da" => %w[da], "nb" => %w[no], "fi" => %w[fi], "pl" => %w[pl], "cs" => %w[cs], "sk" => %w[sk],
  "sl" => %w[sl-SI], "hr" => %w[hr], "hu" => %w[hu], "ro" => %w[ro], "el" => %w[el], "ru" => %w[ru],
  "tr" => %w[tr], "ar" => %w[ar-SA], "he" => %w[he], "ja" => %w[ja]
}.freeze

HEADER = "PRODUCT_PAGE_HEADER_ASSET".freeze
SEARCH = "APP_STORE_SEARCH_RESULTS_ASSET".freeze

# The first private key among these names that reads as a key, as .p8 text or its base64.
def private_key
  %w[ASC_KEY_P8 ASC_KEY_P8_BASE64 ASC_PRIVATE_KEY ASC_KEY_CONTENT].each do |name|
    raw = ENV[name].to_s.strip
    next if raw.empty?

    pem = raw.include?("BEGIN") ? raw : Base64.decode64(raw)
    begin
      key = OpenSSL::PKey.read(pem.gsub("\\n", "\n"))
      puts "Private key read from #{name}."
      return key
    rescue OpenSSL::PKey::PKeyError, ArgumentError
      next
    end
  end
  abort "No usable private key in ASC_KEY_P8, ASC_KEY_P8_BASE64, ASC_PRIVATE_KEY or ASC_KEY_CONTENT."
end

KEY = private_key

def token
  now = Time.now.to_i
  JWT.encode({ iss: ENV.fetch("ASC_ISSUER_ID").strip, iat: now, exp: now + 900, aud: "appstoreconnect-v1" },
             KEY, "ES256", { kid: ENV.fetch("ASC_KEY_ID").strip, typ: "JWT" })
end

def api(method, path, body = nil)
  uri = URI(path.start_with?("http") ? path : "https://#{HOST}#{path}")
  request = Net::HTTP.const_get(method.capitalize).new(uri)
  request["Authorization"] = "Bearer #{token}"
  if body
    request["Content-Type"] = "application/json"
    request.body = JSON.generate(body)
  end
  response = nil
  4.times do |attempt|
    response = Net::HTTP.start(uri.host, uri.port, use_ssl: true, read_timeout: 120) { |http| http.request(request) }
    break unless response.code.start_with?("5")

    sleep(2**attempt * 3)
  end
  unless response.code.start_with?("2")
    abort "#{method.upcase} #{uri.path}: HTTP #{response.code} #{response.body.to_s[0, 800]}"
  end
  response.body.to_s.empty? ? {} : JSON.parse(response.body)
end

# Reserves the picture in the app's asset library, sends its bytes, and waits until App Store Connect has it.
def upload(library, path, name)
  bytes = File.binread(path)
  image = api(:post, "/v1/appAssetLibraryImages", {
    data: { type: "appAssetLibraryImages",
            attributes: { category: "CREATIVE_ASSETS", fileName: File.basename(path), fileSize: bytes.bytesize,
                          referenceName: name },
            relationships: { assetLibrary: { data: { type: "appAssetLibraries", id: library } } } }
  })["data"]
  image["attributes"]["uploadOperations"].each do |operation|
    uri = URI(operation["url"])
    request = Net::HTTP.const_get(operation["method"].capitalize).new(uri)
    operation["requestHeaders"].to_a.each { |header| request[header["name"]] = header["value"] }
    request.body = bytes.byteslice(operation["offset"], operation["length"])
    response = Net::HTTP.start(uri.host, uri.port, use_ssl: true, read_timeout: 300) { |http| http.request(request) }
    abort "Upload of #{name} failed: HTTP #{response.code}" unless response.code.start_with?("2")
  end
  api(:patch, "/v1/appAssetLibraryImages/#{image['id']}",
      { data: { type: "appAssetLibraryImages", id: image["id"], attributes: { uploaded: true } } })
  60.times do
    attributes = api(:get, "/v1/appAssetLibraryImages/#{image['id']}")["data"]["attributes"]
    case attributes["state"]
    when "AWAITING_UPLOAD", "UPLOAD_COMPLETE" then sleep 5
    when "FAILED" then abort "#{name} was refused: #{JSON.generate(attributes['stateDetails'])}"
    else
      puts "  #{name}: #{attributes['state']}"
      return image["id"]
    end
  end
  abort "#{name} still processing after five minutes."
end

def place(image, localization, type)
  api(:post, "/v1/appAssetLibraryPlacements", {
    data: { type: "appAssetLibraryPlacements", attributes: { placementType: type },
            relationships: { image: { data: { type: "appAssetLibraryImages", id: image } },
                             appStoreVersionLocalization: { data: { type: "appStoreVersionLocalizations",
                                                                    id: localization } } } }
  })
end

version = ENV["APP_VERSION"].to_s.strip
if version.empty?
  version = File.read(File.expand_path("../project.yml", __dir__))[/MARKETING_VERSION:\s*"?([\d.]+)/, 1]
end
abort "No version given and none in project.yml." if version.to_s.empty?

app = api(:get, "/v1/apps?filter[bundleId]=#{BUNDLE_ID}")["data"].first or abort "No app #{BUNDLE_ID}."
store_version = api(:get, "/v1/apps/#{app['id']}/appStoreVersions?filter[versionString]=#{version}" \
                          "&filter[platform]=IOS")["data"].first
abort "Version #{version} is not in App Store Connect." if store_version.nil?
puts "Creative assets for version #{version} (#{store_version['attributes']['appStoreState']})."

localizations = api(:get, "/v1/appStoreVersions/#{store_version['id']}/appStoreVersionLocalizations?limit=50")["data"]
  .to_h { |l| [l["attributes"]["locale"], l["id"]] }
library = api(:get, "/v1/apps/#{app['id']}/assetLibrary")["data"]["id"]

# The header and search results pictures this version already has go first.
localizations.each_value do |id|
  api(:get, "/v1/appStoreVersionLocalizations/#{id}/placements?limit=50")["data"].each do |placement|
    next unless [HEADER, SEARCH].include?(placement.dig("attributes", "placementType"))

    api(:delete, "/v1/appAssetLibraryPlacements/#{placement['id']}")
  end
end

# A reference name can be used once in the library, and earlier pictures stay there: each run stamps its own.
stamp = Time.now.utc.strftime("%Y-%m-%d %H%M")
header = upload(library, File.join(OUT, "en", "header_a.png"), "Header · Bovary in a sky of words · #{stamp}")
placed = []
LOCALES.each do |folder, locales|
  present = locales.select { |locale| localizations.key?(locale) }
  next if present.empty?

  file = File.join(OUT, folder, "search_a.png")
  abort "#{file} is missing: run build.py and render.js first." unless File.exist?(file)
  search = upload(library, file, "Search results · #{folder} · #{stamp}")
  present.each do |locale|
    place(header, localizations[locale], HEADER)
    place(search, localizations[locale], SEARCH)
    placed << locale
  end
end
missing = localizations.keys - placed
puts "Header and search results picture placed for #{placed.size} locales: #{placed.join(', ')}."
puts "No picture for: #{missing.join(', ')}." unless missing.empty?
