fastlane documentation
----

# Installation

Make sure you have the latest version of the Xcode command line tools installed:

```sh
xcode-select --install
```

For _fastlane_ installation instructions, see [Installing _fastlane_](https://docs.fastlane.tools/#installing-fastlane)

# Available Actions

## iOS

### ios upload_screenshots

```sh
[bundle exec] fastlane ios upload_screenshots
```

Upload the screenshots in fastlane/screenshots to App Store Connect

### ios upload_texts

```sh
[bundle exec] fastlane ios upload_texts
```

Send every text of the App Store page (fastlane/metadata, written by marketing/listing_build.py); nothing is sent for review

### ios upload_names

```sh
[bundle exec] fastlane ios upload_names
```

Set the app's name and subtitle in each language from fastlane/metadata/<locale>/name.txt and subtitle.txt

----

This README.md is auto-generated and will be re-generated every time [_fastlane_](https://fastlane.tools) is run.

More information about _fastlane_ can be found on [fastlane.tools](https://fastlane.tools).

The documentation of _fastlane_ can be found on [docs.fastlane.tools](https://docs.fastlane.tools).
