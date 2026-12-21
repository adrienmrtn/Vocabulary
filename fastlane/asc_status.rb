# Prints what App Store Connect holds for the app: version, build, texts,
# screenshots, subscriptions. It only reads; nothing is changed.
#
#   ASC_KEY_ID=... ASC_ISSUER_ID=... ASC_KEY_P8_BASE64=... bundle exec ruby fastlane/asc_status.rb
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

# Returns the parsed answer, or nil after printing why there is none.
def get(path, quiet: false)
  uri = URI("https://#{HOST}#{path}")
  request = Net::HTTP::Get.new(uri)
  request["Authorization"] = "Bearer #{TOKEN}"
  response = Net::HTTP.start(uri.host, uri.port, use_ssl: true) { |http| http.request(request) }
  return JSON.parse(response.body) if response.code == "200"

  unless quiet
    detail = begin
      JSON.parse(response.body)["errors"].map { |e| e["detail"] || e["title"] }.join("; ")
    rescue StandardError
      response.body.to_s[0, 200]
    end
    puts "   (#{path.split('?').first}: HTTP #{response.code} #{detail})"
  end
  nil
end

def section(title)
  puts
  puts "== #{title}"
  yield
rescue StandardError => e
  puts "   (could not read: #{e.class}: #{e.message})"
end

def present(value)
  value.nil? || value.to_s.strip.empty? ? "MISSING" : "ok"
end

apps = get("/v1/apps?filter[bundleId]=#{BUNDLE_ID}")
abort "No access to App Store Connect with this key." if apps.nil?
app = apps["data"].first
abort "No app with bundle id #{BUNDLE_ID} for this key." if app.nil?
app_id = app["id"]
a = app["attributes"]

section("App") do
  puts "   #{a['name']} (#{a['bundleId']}), sku #{a['sku']}, primary language #{a['primaryLocale']}"
  puts "   content rights declaration: #{a['contentRightsDeclaration'] || 'NOT ANSWERED'}"
end

section("App information") do
  infos = get("/v1/apps/#{app_id}/appInfos") || { "data" => [] }
  infos["data"].each do |info|
    i = info["attributes"]
    puts "   state #{i['state'] || i['appStoreState']}, age rating #{i['appStoreAgeRating'] || 'NOT SET'}"
    full = get("/v1/appInfos/#{info['id']}?include=primaryCategory,secondaryCategory")
    if full
      r = full["data"]["relationships"]
      puts "   category: #{r.dig('primaryCategory', 'data', 'id') || 'MISSING'}" \
           " / #{r.dig('secondaryCategory', 'data', 'id') || 'none'}"
    end
    age = get("/v1/appInfos/#{info['id']}/ageRatingDeclaration", quiet: true)
    if age
      answered = age["data"]["attributes"].reject { |_, v| v.nil? }
      puts "   age rating questionnaire: #{answered.empty? ? 'NOT ANSWERED' : "#{answered.size} answers"}"
    end
    locs = get("/v1/appInfos/#{info['id']}/appInfoLocalizations?limit=200") || { "data" => [] }
    puts "   #{locs['data'].size} languages. Name / subtitle / privacy policy URL:"
    locs["data"].each do |loc|
      l = loc["attributes"]
      puts "     #{l['locale'].ljust(7)} #{l['name'].to_s.ljust(22)} | #{l['subtitle'] || 'NO SUBTITLE'}" \
           " | privacy URL #{present(l['privacyPolicyUrl'])}"
    end
  end
end

section("Versions") do
  versions = get("/v1/apps/#{app_id}/appStoreVersions?limit=5") || { "data" => [] }
  puts "   none" if versions["data"].empty?
  versions["data"].each do |version|
    v = version["attributes"]
    puts "   #{v['platform']} #{v['versionString']}: #{v['appVersionState'] || v['appStoreState']}" \
         ", release #{v['releaseType']}, copyright #{present(v['copyright'])}"
    build = get("/v1/appStoreVersions/#{version['id']}/build", quiet: true)
    number = build && build["data"] ? build["data"]["attributes"]["version"] : nil
    puts "     build attached: #{number || 'NONE'}"
    review = get("/v1/appStoreVersions/#{version['id']}/appStoreReviewDetail", quiet: true)
    if review && review["data"]
      d = review["data"]["attributes"]
      puts "     review details: contact #{present(d['contactEmail'])}, phone #{present(d['contactPhone'])}" \
           ", demo account required #{d['demoAccountRequired']}, notes #{present(d['notes'])}"
    else
      puts "     review details: MISSING"
    end
    locs = get("/v1/appStoreVersions/#{version['id']}/appStoreVersionLocalizations?limit=200") || { "data" => [] }
    puts "     #{locs['data'].size} languages. Description / keywords / support URL / promo text / screenshots:"
    locs["data"].each do |loc|
      l = loc["attributes"]
      sets = get("/v1/appStoreVersionLocalizations/#{loc['id']}/appScreenshotSets?include=appScreenshots&limit=50",
                 quiet: true)
      shots = if sets
                sets["data"].map do |set|
                  count = (set.dig("relationships", "appScreenshots", "data") || []).size
                  "#{set['attributes']['screenshotDisplayType'].sub('APP_', '')}:#{count}"
                end
              else
                []
              end
      puts "       #{l['locale'].ljust(7)} description #{present(l['description'])}, keywords #{present(l['keywords'])}" \
           ", support #{present(l['supportUrl'])}, promo #{present(l['promotionalText'])}" \
           ", screenshots #{shots.empty? ? 'NONE' : shots.join(' ')}"
      puts "         keywords: #{l['keywords']}" unless l['keywords'].to_s.strip.empty?
    end
  end
end

section("Builds (latest five)") do
  builds = get("/v1/builds?filter[app]=#{app_id}&limit=5&sort=-uploadedDate&include=preReleaseVersion") || { "data" => [] }
  versions = (builds["included"] || []).to_h { |x| [x["id"], x["attributes"]["version"]] }
  puts "   none uploaded" if builds["data"].empty?
  builds["data"].each do |build|
    b = build["attributes"]
    marketing = versions[build.dig("relationships", "preReleaseVersion", "data", "id")]
    puts "   #{marketing || '?'} (#{b['version']}) uploaded #{b['uploadedDate']}: #{b['processingState']}" \
         "#{b['expired'] ? ', EXPIRED' : ''}, encryption answered: #{b['usesNonExemptEncryption'].nil? ? 'no' : 'yes'}"
  end
end

section("Build uploads (latest five, with Apple's processing errors)") do
  uploads = get("/v1/apps/#{app_id}/buildUploads?limit=5&sort=-uploadedDate") ||
            get("/v1/buildUploads?filter[app]=#{app_id}&limit=5")
  (uploads || { "data" => [] })["data"].each do |u|
    a = u["attributes"] || {}
    state = a["state"].is_a?(Hash) ? a["state"] : { "state" => a["state"] }
    puts "   #{a['cfBundleShortVersionString']} (#{a['cfBundleVersion']}) #{a['uploadedDate'] || a['createdDate']}: #{state['state']}"
    %w[errors warnings infos].each do |kind|
      (state[kind] || []).each { |e| puts "     #{kind}: #{e['code']} #{e['description'] || e['message'] || e}" }
    end
  end
end

section("Xcode Cloud (latest five runs)") do
  products = get("/v1/ciProducts?filter[app]=#{app_id}&limit=5") || { "data" => [] }
  puts "   no Xcode Cloud product" if products["data"].empty?
  products["data"].each do |product|
    flows = get("/v1/ciProducts/#{product['id']}/workflows?limit=20") || { "data" => [] }
    flows["data"].each do |flow|
      w = flow["attributes"]
      puts "   workflow \"#{w['name']}\": #{w['isEnabled'] ? 'enabled' : 'DISABLED'}" \
           "#{w['isLockedForEditing'] ? ', locked' : ''}; start: #{w['branchStartCondition']&.to_json}"
    end
    runs = get("/v1/ciProducts/#{product['id']}/buildRuns?limit=5&sort=-number") || { "data" => [] }
    runs["data"].each do |run|
      r = run["attributes"]
      commit = r.dig("sourceCommit", "commitSha").to_s[0, 7]
      puts "   ##{r['number']} #{commit} started #{r['startedDate']}: #{r['executionProgress']} #{r['completionStatus']}"
      next if r["completionStatus"].nil? || r["completionStatus"] == "SUCCEEDED"

      actions = get("/v1/ciBuildRuns/#{run['id']}/actions?limit=20") || { "data" => [] }
      actions["data"].each do |action|
        a = action["attributes"]
        puts "     #{a['name']}: #{a['completionStatus']} #{a['issueCounts']&.to_json}"
        next if a["completionStatus"] == "SUCCEEDED"

        issues = get("/v1/ciBuildActions/#{action['id']}/issues?limit=200", quiet: true) || { "data" => [] }
        issues["data"].reject { |issue| issue["attributes"]["issueType"] == "WARNING" }.each do |issue|
          i = issue["attributes"]
          puts "       #{i['issueType']}: #{i['message'].to_s[0, 600]} #{i.dig('fileSource', 'path')}"
        end
        # The lines of the logs that tell why, from the run's log bundle.
        artifacts = get("/v1/ciBuildActions/#{action['id']}/artifacts?limit=20", quiet: true) || { "data" => [] }
        artifacts["data"].each do |artifact|
          a = artifact["attributes"]
          next unless a["fileType"].to_s.include?("LOG") && a["downloadUrl"]

          zip = "/tmp/#{artifact['id']}.zip"
          system("curl", "-sSL", "-o", zip, a["downloadUrl"])
          dir = "/tmp/#{artifact['id']}"
          system("unzip", "-qo", zip, "-d", dir)
          found = `grep -rhiE "error|failed|invalid" #{dir} 2>/dev/null | grep -viE "warning:|0 errors|error_count|errors: 0" | sort -u | head -40`
          puts "       log #{a['fileName']}:"
          found.each_line { |line| puts "         #{line.strip[0, 400]}" }
        end
      end
    end
  end
end

section("TestFlight groups") do
  groups = get("/v1/apps/#{app_id}/betaGroups?limit=50") || { "data" => [] }
  puts "   none" if groups["data"].empty?
  groups["data"].each do |group|
    g = group["attributes"]
    puts "   #{g['name']} (#{g['isInternalGroup'] ? 'internal' : 'external'})"
  end
end

section("Subscriptions") do
  groups = get("/v1/apps/#{app_id}/subscriptionGroups?limit=50") || { "data" => [] }
  puts "   no subscription group" if groups["data"].empty?
  groups["data"].each do |group|
    locs = get("/v1/subscriptionGroups/#{group['id']}/subscriptionGroupLocalizations?limit=200") || { "data" => [] }
    puts "   Group \"#{group['attributes']['referenceName']}\": #{locs['data'].size} language(s) for its name" \
         "#{locs['data'].empty? ? ' (MISSING)' : ''}"
    subs = get("/v1/subscriptionGroups/#{group['id']}/subscriptions?limit=100") || { "data" => [] }
    subs["data"].sort_by { |s| s["attributes"]["groupLevel"].to_i }.each do |sub|
      s = sub["attributes"]
      shot = get("/v1/subscriptions/#{sub['id']}/appStoreReviewScreenshot", quiet: true)
      has_shot = shot && shot["data"]
      texts = get("/v1/subscriptions/#{sub['id']}/subscriptionLocalizations?limit=200", quiet: true) || { "data" => [] }
      offers = get("/v1/subscriptions/#{sub['id']}/introductoryOffers?limit=200", quiet: true) || { "data" => [] }
      prices = get("/v1/subscriptions/#{sub['id']}/prices?limit=1", quiet: true) || { "data" => [] }
      first = offers["data"].first
      offer = first ? "#{first['attributes']['offerMode']} #{first['attributes']['duration']} in #{offers['data'].size} territories" : "none"
      puts "     #{s['productId'].ljust(28)} #{s['state'].to_s.ljust(18)} #{s['subscriptionPeriod']}, level #{s['groupLevel']}"
      puts "       review screenshot #{has_shot ? 'ok' : 'MISSING'}, texts in #{texts['data'].size} language(s)" \
           ", price #{prices['data'].empty? ? 'MISSING' : 'ok'}, intro offer: #{offer}, review note #{present(s['reviewNote'])}"
    end
  end
end

puts
puts "Not readable through the API: the App Privacy answers, the agreements, and whether the"
puts "subscriptions are attached to the version for its first review."
