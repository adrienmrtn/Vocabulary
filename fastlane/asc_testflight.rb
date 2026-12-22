# Makes a build available to the internal TestFlight testers: prints its
# TestFlight state and adds it to every internal group that does not already
# receive all builds.
#
#   BUILD_NUMBER=72 ASC_KEY_ID=... ASC_ISSUER_ID=... ASC_KEY_P8_BASE64=... bundle exec ruby fastlane/asc_testflight.rb
require "base64"
require "json"
require "jwt"
require "net/http"
require "openssl"

BUNDLE_ID = "com.vikstudios.bovary".freeze
HOST = "api.appstoreconnect.apple.com".freeze

def token
  # The private key, under whichever of these names it was stored, as the
  # .p8 text itself or its base64.
  names = %w[ASC_KEY_P8_BASE64 ASC_KEY_P8 ASC_PRIVATE_KEY ASC_KEY_CONTENT ASC_KEY ASC_API_KEY ASC_P8 ASC_AUTH_KEY]
  name = names.find { |candidate| !ENV[candidate].to_s.strip.empty? }
  abort "No private key: none of #{names.join(', ')} is set in the repository secrets." if name.nil?
  puts "Private key read from #{name}."
  raw = ENV[name].strip
  pem = raw.include?("BEGIN") ? raw : Base64.decode64(raw)
  pem = pem.gsub("\\n", "\n")
  key = OpenSSL::PKey.read(pem)
  now = Time.now.to_i
  JWT.encode({ iss: ENV.fetch("ASC_ISSUER_ID").strip, iat: now, exp: now + 900, aud: "appstoreconnect-v1" },
             key, "ES256", { kid: ENV.fetch("ASC_KEY_ID").strip, typ: "JWT" })
end

TOKEN = token

def call(method, path, body = nil)
  uri = URI("https://#{HOST}#{path}")
  request = Net::HTTP.const_get(method).new(uri)
  request["Authorization"] = "Bearer #{TOKEN}"
  request["Content-Type"] = "application/json"
  request.body = JSON.generate(body) if body
  response = Net::HTTP.start(uri.host, uri.port, use_ssl: true) { |http| http.request(request) }
  parsed = response.body.to_s.empty? ? {} : (JSON.parse(response.body) rescue { "raw" => response.body })
  unless response.code.start_with?("2")
    puts "   #{method.upcase} #{path.split('?').first}: HTTP #{response.code} " \
         "#{(parsed['errors'] || []).map { |e| e['detail'] || e['title'] }.join('; ')}"
    return nil
  end
  parsed
end

number = ENV.fetch("BUILD_NUMBER").strip
app = call(:Get, "/v1/apps?filter[bundleId]=#{BUNDLE_ID}")["data"].first
builds = call(:Get, "/v1/builds?filter[app]=#{app['id']}&filter[version]=#{number}&include=buildBetaDetail,betaGroups,preReleaseVersion&limit=20&sort=-uploadedDate")
trains = (builds["included"] || []).select { |x| x["type"] == "preReleaseVersions" }.to_h { |x| [x["id"], x["attributes"]["version"]] }
# The same number can exist under an older version: each is named, and the newest is taken.
builds["data"].each do |b|
  puts "Found #{trains[b.dig('relationships', 'preReleaseVersion', 'data', 'id')]} (#{number}), " \
       "uploaded #{b['attributes']['uploadedDate']}: #{b['attributes']['processingState']}, needs iOS #{b['attributes']['minOsVersion']}"
end
version = File.read(File.expand_path("../project.yml", __dir__))[/MARKETING_VERSION: "([^"]+)"/, 1]
uploads = call(:Get, "/v1/apps/#{app['id']}/buildUploads?filter[cfBundleVersion]=#{number}&limit=20")
((uploads || {})["data"] || []).each do |u|
  puts "Upload #{u['attributes']['cfBundleShortVersionString']} (#{number}): #{JSON.generate(u['attributes'])}"
end
# Only the version being built counts.
build = builds["data"].find { |b| trains[b.dig("relationships", "preReleaseVersion", "data", "id")] == version }
abort "Build #{version} (#{number}) is not in App Store Connect (yet)." if build.nil?
a = build["attributes"]
puts "Build #{number}: #{a['processingState']}, expired: #{a['expired']}, encryption answered: #{!a['usesNonExemptEncryption'].nil?}"
if a["usesNonExemptEncryption"].nil?
  call(:Patch, "/v1/builds/#{build['id']}", { data: { type: "builds", id: build["id"], attributes: { usesNonExemptEncryption: false } } })
  puts "   export compliance answered: no non-exempt encryption"
end
detail = build.dig("relationships", "buildBetaDetail", "data", "id")
(builds["included"] || []).select { |x| x["type"] == "buildBetaDetails" && x["id"] == detail }.each do |d|
  puts "   internal: #{d['attributes']['internalBuildState']}, external: #{d['attributes']['externalBuildState']}"
end
already = (build.dig("relationships", "betaGroups", "data") || []).map { |g| g["id"] }
groups = call(:Get, "/v1/apps/#{app['id']}/betaGroups?limit=50")["data"]
groups.each do |g|
  ga = g["attributes"]
  label = "#{ga['name']} (#{ga['isInternalGroup'] ? 'internal' : 'external'}, all builds: #{ga['hasAccessToAllBuilds'].inspect})"
  if !ga["isInternalGroup"]
    puts "   #{label}: external, left alone"
  elsif already.include?(g["id"])
    puts "   #{label}: already has the build"
  else
    ok = call(:Post, "/v1/betaGroups/#{g['id']}/relationships/builds", { data: [{ type: "builds", id: build["id"] }] })
    puts "   #{label}: #{ok ? 'build added' : 'could not add the build'}"
  end
  testers = call(:Get, "/v1/betaGroups/#{g['id']}/betaTesters?limit=50")
  puts "     testers: #{(testers || { 'data' => [] })['data'].size}"
end
