# Fills the contact details of the Google Play listing where they are empty:
# the e-mail and the website. A field that already holds something is kept.
#
#   PLAY_SERVICE_ACCOUNT_JSON='{...}' bundle exec ruby fastlane/play_fill.rb
require "stringio"
require "googleauth"
require "google/apis/androidpublisher_v3"

PACKAGE = "com.vikstudios.bovary".freeze
EMAIL = "maximilien@vikstudios.com".freeze
WEBSITE = "https://vikstudios.com/bovary".freeze

service = Google::Apis::AndroidpublisherV3::AndroidPublisherService.new
service.authorization = Google::Auth::ServiceAccountCredentials.make_creds(
  json_key_io: StringIO.new(ENV.fetch("PLAY_SERVICE_ACCOUNT_JSON")),
  scope: "https://www.googleapis.com/auth/androidpublisher"
)

edit = service.insert_edit(PACKAGE)
committed = false
begin
  details = service.get_edit_detail(PACKAGE, edit.id)
  changes = {}
  changes[:contact_email] = EMAIL if details.contact_email.to_s.strip.empty?
  changes[:contact_website] = WEBSITE if details.contact_website.to_s.strip.empty?
  if changes.empty?
    puts "Contact details already set: kept."
  else
    patch = Google::Apis::AndroidpublisherV3::AppDetails.new(**changes)
    service.patch_edit_detail(PACKAGE, edit.id, patch)
    service.commit_edit(PACKAGE, edit.id)
    committed = true
    puts "Contact details set: #{changes.keys.join(', ')}."
  end
rescue Google::Apis::Error => e
  # Google's own explanation, which the exception's message leaves out.
  abort "Google Play refused: #{e.message} #{e.respond_to?(:body) ? e.body : ''}"
ensure
  service.delete_edit(PACKAGE, edit.id) unless committed
end
