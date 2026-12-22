# Bovary for Android

Kotlin and Jetpack Compose. minSdk 26, targetSdk 36, compileSdk 37.2.
The catalogues, texts, fonts and pictures are read from the iOS app's
`Bovary/` folder at build time: change them there, for both apps.

## Build

```bash
cd android
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Values that are not committed come from `android/local.properties`, Gradle
properties (`-P`) or the environment:

| Name | What |
| --- | --- |
| `GOOGLE_WEB_CLIENT_ID` | The **Web** OAuth client ID that Supabase's Google provider uses. Without it, Google sign-in opens the web flow instead of the account sheet. |
| `REVENUECAT_ANDROID_KEY` | Defaults to the public `goog_` key of the Android app in RevenueCat. |
| `ANDROID_KEYSTORE_FILE`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` | Release signing. Without them the release build is unsigned. |
| `BOVARY_VERSION_CODE` | The version code; the release workflow uses the run number. |

## Upload key (once)

The keystore never goes in the repository (`*.jks` is ignored).

```bash
keytool -genkeypair -v -keystore bovary-upload.jks -alias bovary -keyalg RSA -keysize 4096 -validity 10000
```

Keep the file and its passwords in a password manager. Then, in GitHub,
Settings → Secrets and variables → Actions, add:

- `ANDROID_KEYSTORE_BASE64`: the output of `base64 -w0 bovary-upload.jks` (on macOS: `base64 -i bovary-upload.jks`)
- `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` (`bovary`), `ANDROID_KEY_PASSWORD`
- `PLAY_SERVICE_ACCOUNT_JSON`: the JSON key of a Google Cloud service account invited in Play Console (Users and permissions) with release rights for the app
- Variable (not secret) `GOOGLE_WEB_CLIENT_ID`

Use Play App Signing: Google keeps the app signing key, this keystore is only
the upload key. Its SHA-1 (`keytool -list -v -keystore bovary-upload.jks`) and
the app signing key's SHA-1 (Play Console → Test and release → App integrity)
each need an Android OAuth client in Google Cloud for Google sign-in.

## Release

Actions → **Android release** → Run workflow. It runs the tests, builds the
signed bundle with R8, keeps it as an artifact and sends it to the **internal**
track with fastlane supply (`fastlane android internal`). Choose `draft` while
the app has never been published. Tick "metadata" to also send the store texts
from `fastlane/metadata/android`, written by `marketing/listing_build.py` (texts in `marketing/listing`).

Google Play requires the very first bundle of a new app to be uploaded by hand
in Play Console; the workflow takes over from the second one.

## Analytics

`app/src/main/java/com/vikstudios/bovary/analytics/Analytics.kt` sends the same
events as the iOS app, with the same names and details, to the same database
function `log_events` (see the table in the root README, section Analytics,
which comes with the iOS analytics, and
`supabase/migrations/20261202170000_analytics.sql`).
Events wait in a queue on disk (`analytics_queue.json`) and leave in batches
of at most 200: every twenty seconds, as soon as twenty-five wait, and when the
app goes to the background. A batch leaves the queue only once the server took
it; the server ignores an `event_id` it already has, so a batch sent again is
never counted twice. Differences with iOS:

- The install id lives in the app's preferences. Android has no Keychain:
  `is_reinstall` is true only when Android's backup brings an id back, which a
  marker in `noBackupFilesDir` reveals (the manifest has `allowBackup="false"`
  today, so it stays false). No `idfv`.
- `platform` is `android`, at the top of the install and in `device`.
  `device.channel` is `debug` or `play` (internal testing cannot be told
  apart); `device.installer` is the installing package. `device.font_scale`
  replaces `text_size`, `voiceover` means TalkBack, and `sdk` is added.
- `app_launch` and `first_open` are counted when the app first comes to the
  front, not when Android starts the process for an alarm or after a restart.
- The bookmark puts a word in a collection the member picks: `saved_added` and
  `saved_removed` carry that collection's name. `collection_renamed` exists
  only here. `restore_started/finished` are also sent from Settings
  (`source: settings`); the offer's other sources are `topic` and
  `locked_topic` (no `banner`).
- The rating prompt is Google Play's, asked once in the onboarding (the page on
  why Bovary was made, `stage` 0) and then from the tabs: `rating_prompt_result`
  carries `available` and `completed`, since Play never says whether it was shown.
- No `widgets`, `widget_color`, `icon_character` or `icon_background`, and no
  `widget_color_changed`, `widgets_changed`, `icon_style_changed` or
  `app_icon_applied`: the Android app has no widget and keeps a single app icon.
- The onboarding no longer sets the reminders: `notification_permission` from
  the onboarding carries `asked` (the system's request was shown) and
  `skipped` ("Not now"); from Reminders it carries `source: reminders`.
- "Delete my data" also forgets the queue and the install id; the app goes on
  with a new id, and `account_deleted` is its first event.
- Not on Android: Apple Search Ads attribution (`asa-attribution`, the AdServices
  token) and RevenueCat's AdServices collection. RevenueCat still receives the
  attributes `install_id` and `supabase_user_id`.

## Android conventions

The app was ported from iOS; these are the places where it deliberately
differs:

- Sign-in is Google only (Credential Manager, or the web sign-in through
  `bovary://login-callback` when Play services cannot show the account sheet).
- No Home Screen widget and no alternate app icons: switching launcher icons
  needs activity aliases, which restarts the app and removes the member's
  shortcuts on many launchers. The launcher icon is the iOS app icon (Bovary,
  the ink drop, on mint); play.py also sends it as the Play listing icon.
- The notifications page of the onboarding only asks for the permission
  (Android 13 and later) with "Not now"; the system is asked once, and
  Profile → Reminders explains how to turn notifications on afterwards. Word
  alarms are inexact (`setAndAllowWhileIdle`), so no exact-alarm permission.
- System back goes back one page in the onboarding, closes sheets, and on the
  offer does what its close button does.
- "Manage subscription" opens Google Play's page for the subscription.

## Texts

Every visible text goes through `tr()` and lives in the 24
`Bovary/strings_<code>.json` files shared with iOS. Add a key to all of them at
once with `tools/add_strings.py`.
