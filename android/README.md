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
from `fastlane/metadata/android`, written by `tools/play_metadata.py`.

Google Play requires the very first bundle of a new app to be uploaded by hand
in Play Console; the workflow takes over from the second one.

## Texts

Every visible text goes through `tr()` and lives in the 24
`Bovary/strings_<code>.json` files shared with iOS. Add a key to all of them at
once with `tools/add_strings.py`.
