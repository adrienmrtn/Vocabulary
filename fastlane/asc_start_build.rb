# Starts a build of the Xcode Cloud workflow named "Default" on main, the same
# build a push to main starts, and prints App Store Connect's answer.
#
#   ASC_KEY_ID=... ASC_ISSUER_ID=... ASC_KEY_P8_BASE64=... bundle exec ruby fastlane/asc_start_build.rb
require "base64"
require "json"
require "jwt"
require "net/http"
require "openssl"

HOST = "api.appstoreconnect.apple.com".freeze
BUNDLE_ID = "com.vikstudios.bovary".freeze

raw = (ENV["ASC_KEY_P8_BASE64"].to_s.strip.empty? ? ENV["ASC_KEY_P8"] : ENV["ASC_KEY_P8_BASE64"]).to_s.strip
pem = raw.include?("BEGIN") ? raw : Base64.decode64(raw)
key = OpenSSL::PKey.read(pem.gsub("\\n", "\n"))
now = Time.now.to_i
TOKEN = JWT.encode({ iss: ENV.fetch("ASC_ISSUER_ID").strip, iat: now, exp: now + 900, aud: "appstoreconnect-v1" },
                   key, "ES256", { kid: ENV.fetch("ASC_KEY_ID").strip, typ: "JWT" })

def call(method, path, body = nil)
  uri = URI("https://#{HOST}#{path}")
  request = method == :post ? Net::HTTP::Post.new(uri) : Net::HTTP::Get.new(uri)
  request["Authorization"] = "Bearer #{TOKEN}"
  if body
    request["Content-Type"] = "application/json"
    request.body = body.to_json
  end
  response = Net::HTTP.start(uri.host, uri.port, use_ssl: true) { |http| http.request(request) }
  [response.code, (JSON.parse(response.body) rescue response.body)]
end

_, apps = call(:get, "/v1/apps?filter[bundleId]=#{BUNDLE_ID}")
app_id = apps["data"].first["id"]
_, products = call(:get, "/v1/ciProducts?filter[app]=#{app_id}")
product = products["data"].first
_, flows = call(:get, "/v1/ciProducts/#{product['id']}/workflows")
flow = flows["data"].find { |f| f["attributes"]["name"] == "Default" } || flows["data"].first
_, repos = call(:get, "/v1/ciWorkflows/#{flow['id']}/repository")
repo_id = repos["data"]["id"]
_, refs = call(:get, "/v1/scmRepositories/#{repo_id}/gitReferences?limit=200")
main = refs["data"].find { |r| r["attributes"]["name"] == "main" && r["attributes"]["kind"] == "BRANCH" }
abort "No main branch seen by Xcode Cloud: #{refs.to_json[0, 500]}" if main.nil?

code, answer = call(:post, "/v1/ciBuildRuns", {
  data: {
    type: "ciBuildRuns",
    attributes: {},
    relationships: {
      workflow: { data: { type: "ciWorkflows", id: flow["id"] } },
      sourceBranchOrTag: { data: { type: "scmGitReferences", id: main["id"] } }
    }
  }
})
puts "Start a build of \"#{flow['attributes']['name']}\" on main: HTTP #{code}"
if answer.is_a?(Hash) && answer["data"]
  puts "Build ##{answer['data']['attributes']['number']} started."
else
  puts answer.is_a?(Hash) ? answer["errors"].map { |e| "#{e['title']}: #{e['detail']}" }.join("\n") : answer.to_s[0, 800]
end
