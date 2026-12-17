# Bovary

A vocabulary app for iOS, written in SwiftUI. One word at a time, a daily habit,
and a white page with teal accents, Roboto Slab titles and a hand-drawn mascot.

## Run it

Open `Bovary.xcodeproj` in Xcode 16 or later, pick an iPhone simulator (iOS 17
or later) and press Run. Xcode downloads the Supabase package on first open.
Every file in the `Bovary` folder is part of the app automatically; there is
nothing to add by hand when a file is created.

The project is signed automatically for team `K792T8TQ4X`; the bundle
identifier is `com.vikstudios.bovary`.

If the project does not open, it can be regenerated from `project.yml` with
[XcodeGen](https://github.com/yonaskolb/XcodeGen) (`brew install xcodegen`,
then `xcodegen generate`).

## What is in this first version

- **Onboarding**: 40 pages driven by one list in `OnboardingView.swift`, under
  a bar with a back chevron and the progress. No question can be skipped: an
  answer is chosen, then confirmed with the button, which sits at the same
  place on every page. Pages cross-fade with a slight rise; there is no swipe,
  and a page change, a choice and a step of an animation each fire one haptic.
  Bovary (the app's icon) speaks from the top of most pages, in a speech
  bubble: these shared pieces (`Mascot`, `Speech`, `OnboardingPage`, the
  margins) are in `OnboardingKit.swift`. The pages with an animation of their
  own are in `OnboardingPages.swift`: word cards dealt on the welcome page,
  Bovary introducing herself by the member's name, a glass slider for the
  weekly goal (10 to 50 words), the goal turned into a week, a month and a
  year that counts up, today's word shown card by card (the word, its story,
  a quotation, a sentence), an iPhone showing the widget then the Lock Screen,
  a timed loading page, the profile built from the answers, two curves (a few
  minutes a day against no routine), what a richer vocabulary brings and why
  Bovary exists (both written word by word), a gift that opens onto the free
  trial, and the trial reminder written word by word. Every list of choices
  uses the same row, `ChoicePill` in `Theme.swift`.
- **Tabs**: a floating tab bar (a white pill) with Words, Topics, Practice,
  Stats and Profile; full-screen games hide it. Topics, Practice, Stats and
  Profile use native navigation bars with large Roboto Slab titles; Topics has
  native search. Roboto, Roboto Slab and Caveat Brush (SIL Open Font License)
  are bundled in `Bovary/Fonts` and registered at launch.
- **Words**: one word per screen in a vertical paging feed. The page follows
  the finger, snaps into place and gives a soft tap on landing. Tap the
  pronunciation to hear it, and "Discover its story" for the word's detail,
  where the origin comes first. Above the feed, a crown opens the offer for
  members who do not subscribe, and three dots open the feed's options:
  sixteen filters read from the catalogue (the ten topics, the three levels,
  words quoted by authors, favorites, words not seen yet), the history and the
  themes. A filter keeps the same rule as the feed: up to twenty words a day.
- **Practice**: mini-games built from the catalogue. Five kinds of question
  (meaning, fill the gap, synonym, true or false, listening) and four modes:
  Sprint (ten questions against the clock), Rush (60 seconds), Perfection
  (until the first mistake) and Game shuffle. Missed words come back first.
- **Profile**: reminders (asks for notification permission), voice, themes for
  the word feed, settings, and the app icon picker: seven characters and eight
  backgrounds, each pair a real alternate Home Screen icon.
- **Library**: Favorites, Collections, Your own words and History, and a word
  list with practice for each of the ten topics.

## The word catalogue

The app reads `Bovary/words.json`, which is built from the drafts in
`content/drafts` by a script that checks every entry and adds pronunciation.

```bash
pip install cmudict wordfreq
```

```bash
python3 content/build_catalog.py content/pilot_words.json Bovary/words.json content/drafts/*.json
```

`content/pilot_words.json` keeps every field and the result of the checks, for
review. Topics per word are in `content/topics.json`.

### Supabase

The schema in `supabase/migrations` is applied to the "Vocabulary" project and
the catalogue is loaded there. At launch the app downloads the published catalogue
and uses it from the next launch on; the bundled file is the offline fallback.
To publish a new build of the catalogue (needs the project's secret key, which
must stay out of the repository):

```bash
SUPABASE_URL=https://ybufanypeamzxnsqsvzf.supabase.co SUPABASE_SECRET_KEY=... python3 content/push_catalog.py
```

Member data (favorites, collections, own words, history, review boxes, active
days, onboarding answers) lives on the device first and is backed up through
two database functions, `sync_user_state` and `get_user_state`, under an
anonymous account. **Anonymous sign-ins must be enabled** in the project
(Authentication, Sign In / Providers) for the backup to work; without it the
app simply stays local.

`content/fetch_etymology.py` downloads Wiktionary's etymology sections into
`content/.cache`, as the reference for checking the "origin" lines.

### Quotations from literature

`content/build_quotes.py` downloads public-domain classics from Project
Gutenberg and proposes up to five sentences per word. The ones chosen go in
`content/quotes.json` and are merged by the build above; the app shows them in
the word detail sheet. 344 of the 404 words have a quotation; the rest are
too rare or too modern to appear in these books.

When gutenberg.org is down, `fetch` takes the same files from
[GITenberg](https://github.com/GITenberg), a copy of the collection on GitHub.
Those copies are older editions of the files: a few are plain ASCII (straight
quotes, no accents) and some spell an author differently ("A. Conan Doyle"),
so tidy the source line when choosing a quotation.

```bash
python3 content/build_quotes.py fetch
```

```bash
python3 content/build_quotes.py candidates content/quote_candidates.json
```

### Other languages

Each language gets its own words, chosen for that language, not a translation
of the English list. Besides English the app teaches twenty-four languages:
French, Spanish, Italian, German, Portuguese (Brazil and Portugal, as two
languages), Dutch, Swedish, Danish, Norwegian, Finnish, Polish, Czech, Slovak,
Slovenian, Croatian, Hungarian, Romanian, Greek, Russian, Turkish, Arabic,
Hebrew and Japanese. Each has 160 to 200 words in `content/<code>/drafts`,
written in that language, and whatever quotations its classics on the mirror
allowed (`content/<code>/quotes.json`): from more than a hundred for French,
Spanish, Swedish, Greek, Dutch or Finnish to none for Arabic, Croatian, Slovak
and Turkish, which have no book there.

The same scripts build a language with `--lang <code>`:

```bash
python3 content/build_quotes.py --lang fr fetch
```

```bash
python3 content/build_quotes.py --lang fr candidates content/fr/quote_candidates.json
```

```bash
python3 content/build_catalog.py --lang fr content/fr/pilot_words.json Bovary/words_fr.json content/fr/drafts/*.json
```

```bash
python3 content/push_catalog.py --lang fr
```

A language describes itself in `content/<code>/books.json`: its parts of
speech (`parts`), its showcase word (`featured`) and the Gutenberg numbers of
its books. The drafts carry the pronunciation themselves (key `ipa`). The
build writes `Bovary/words_<code>.json` and `BovaryWidget/words_<code>.json`,
and keeps `Bovary/featured.json` and `BovaryWidget/texts.json` up to date.

In the app, the second onboarding page asks which language to enrich, and
Settings can change it later. The choice sets the catalogue, the voice and the
interface together; Arabic and Hebrew are laid out from right to left. The
code is written in English; `tr("...")` looks each text up in
`Bovary/strings_<code>.json` (English text to translation), and a text with no
translation is shown in English. A new language needs a case in `AppLanguage`
(`Language.swift`), a `strings_<code>.json` and a `words_<code>.json`. The
app tells its widget which language is learned.

The widget's colour is chosen in the onboarding (the page after the widget
preview) and under Profile, Home Screen widgets, which also explains how to
add the widget: iOS lets only the member place it. The app and the widget
share the language and the colour through the App Group
`group.com.vikstudios.bovary` (`Bovary.entitlements`,
`BovaryWidget.entitlements`, `WidgetSettings.swift`). The group must exist in
the Apple Developer account and be enabled for both identifiers; without it
the app does not sign, and a widget that cannot read it follows the device
language and stays blue.

In Supabase a word is identified by its language and its lemma together
(`words.language`), so the same spelling can be a word in several languages.
The app reads the view `catalog_localized` filtered on its language; the older
view `catalog` stays English only for builds released before. The member's
favorites and history are plain spellings, shown in whichever catalogue has
them (`supabase/migrations`).

Most etymologies and pronunciations outside English were written from
knowledge and not checked against a dictionary, and the interface texts have
not been read by native speakers. Languages with several plural forms (the
Slavic ones, Romanian, Arabic) use a single form per sentence, which reads
wrongly for some numbers.

## Not done yet

- **The language support has not been built or run.** It was written without
  Xcode at hand: build it and walk through the onboarding in another language
  before release.

- **Rating**: the onboarding no longer asks for one. Apple's own prompt is
  requested twice at most, from `MainTabView`: on arriving in the app for the
  first time, and after four active days. iOS decides whether to show it.

- **What the subscription opens**: nine of the ten topics (`Topic.isLocked`),
  everywhere they appear: the feed's filters, the Topics tab, a topic's list
  and the games on a topic. Everything else is free.

- **Sync merges**: at launch and on sign-in the app fetches the server copy,
  merges it with the device's (`UserState.merged(with:)`) and only then
  pushes. A removal that was never pushed can come back from another device:
  there are no tombstones.

- **Sign in with Apple and Google is written but not switched on.** The app
  signs in natively with Apple and through Supabase's web flow with Google
  (`Backend.signIn(with:)`), and Settings can sign out or delete the account.
  It needs the "Sign in with Apple" capability on the app identifier, both
  providers enabled in Supabase with `bovary://login-callback` among the
  redirect URLs, and the migration `delete_account` applied.
- Subscriptions are wired to RevenueCat, but no purchase has been tested yet:
  the products still await Apple's review screenshot and the Paid Apps agreement.
- Word notifications are local: `Notifications.scheduleWords` plans the next
  sixty (iOS keeps at most 64 waiting), as many a day as the member chose,
  between the two hours they chose, each with a different word. iOS cannot
  draw a new word by itself, so the plan is renewed each time the app comes to
  the front; a member who stays away long enough stops receiving them (six
  days at ten a day, two at thirty). Tapping one opens the app, not the word.
- Body text uses the system font (San Francisco), not Inter as in the mock-ups.

## Widget

`BovaryWidget/` is a second target, embedded in the app: the word of the day
as a small or medium Home Screen widget and as a Lock Screen widget. It has its
own bundle identifier (`com.vikstudios.bovary.widget`) and its own copy of the
catalogue, `BovaryWidget/words.json`, written by `content/build_catalog.py`. It
shows the first word of the app's daily feed as long as both use the same
catalogue; a catalogue refreshed from Supabase can make them differ until the
next app update.

## Subscriptions

`Subscriptions.swift` talks to RevenueCat; `Paywall.swift` is the offer screen.
What is sold is set in the RevenueCat dashboard, so prices can change without
an app update:

- the paywall sells the yearly package of the **current offering** and explains
  the trial as a timeline; its close button appears after eight seconds;
- closing it shows the offering named `discount`, when that offering has a
  package to sell. From the first time the paywall is closed or swiped away,
  that lower price stays available for 24 hours: closing the paywall shows it
  again, and the crown on the home page counts the time down and opens it.
  After that the crown opens the regular offer, and the 24 hours never start
  again;
- no notification announces the end of a trial: the day before it ends, and on
  its last day, a card at the top of the Words page says so ("Your free trial
  ends tomorrow"), with Manage opening the store's subscriptions; the cross
  hides it until the next day;
- every plan unlocks the entitlement `premium`.

RevenueCat's public iOS key is in `Subscriptions.apiKey`. The current offering
sells the yearly plan with a 3-day trial and the monthly plan; `discount` sells
the cheaper yearly plan. After adding or updating a package, regenerate
`Package.resolved` with the Swift version Xcode Cloud uses.

### Versions of the paywall, weighted from Supabase

Which offerings the paywall uses is set in the Supabase table
`paywall_variants`, without an app update (`PaywallVariant.swift`,
`PaywallVariant.kt`). Each row is one version:

| Column | What it does |
|---|---|
| `id` | the version's name, recorded on the install and the events |
| `weight` | its share of the new installs, relative to the other weights above 0 |
| `offering` | the RevenueCat offering of the paywall: the paywall sells its yearly plan only (its first plan when it has no yearly one); `current` lets RevenueCat choose (below) |
| `discount_offering` | the RevenueCat offering of the lower price after closing; empty for none |

Each install draws its version once, by weight, and keeps it: a new weight only
changes what the next installs draw, and a deleted row sends its installs to a
new draw. With no weight above 0, or before Supabase has ever answered, the
paywall shows the current offering and `discount`, as before. A version whose
offering has nothing to sell on a platform (a Google Play plan that doesn't
exist yet) shows the current offering there and is recorded as `default`.

### A/B/C tests of the price from RevenueCat (Experiments, Targeting)

A version whose `offering` is `current` hands the choice to RevenueCat: the
paywall shows the customer's *current offering*, which RevenueCat changes per
customer when an **Experiment** (Dashboard, Experiments) or a **Targeting**
rule (country, platform, app version...) is running. The version `default`
(weight 100) does this, so a test needs no app update and no Supabase change:

1. In RevenueCat, Experiments, New experiment: choose the offerings to compare,
   for example `default` (19.99 with trial) against `annual_1999` (19.99, no
   trial) and `annual_2999_trial` (29.99 with trial), up to 4 variants, and the
   share of new customers.
2. Start it. New customers get their variant's offering as their current
   offering; RevenueCat keeps it for them and shows the results (trials,
   conversions, revenue, LTV) in the experiment's page.
3. For another price, create its product in the stores, an offering with its
   packages (the yearly one is sold), then add it to an experiment.

The lower price shown after closing the paywall is the offering named in the
metadata of the offering shown: `{"discount_offering": "discount_1999"}`, or
`"none"` for no lower price (without that key: the version's
`discount_offering`). Each install is recorded with `rc_` and the offering's
identifier (`rc_annual_2999_trial`), in `installs.paywall_variant` and in the
paywall and purchase events, so `paywall_variant_breakdown` compares the
variants in Supabase too. With or without trial is the product's: the paywall
and the onboarding follow it (no trial: no trial pages, "Subscribe" button).

The offerings ready in RevenueCat (with their `discount_offering` metadata):

The paywall sells the yearly plan alone; the other plan is in the offering but
not shown since the plan list was taken out of the paywall.

| Offering | Yearly plan (sold) | Other plan (not shown) | Lower price |
|---|---|---|---|
| `default` (current) | 19.99 with 3-day trial | monthly 9.99 | `discount` |
| `annual_1999` | 19.99, no trial | monthly 9.99 | `discount` |
| `annual_2999_trial` | 29.99 with 3-day trial | monthly 9.99 | `discount` |
| `annual_3999_trial` | 39.99 with 3-day trial | monthly 9.99 | `discount_1999` |
| `annual_1999_trial_weekly` | 19.99 with 3-day trial | weekly 6.99 | `discount` |
| `discount` | 14.99 (lower price) | | |
| `discount_1999` | 19.99, no trial (lower price) | | |

On Google Play they use the base plans of the subscription `bovary_premium`:
`annual` (19.99, 3-day free trial offer), `annual-offer` (14.99), `annual-1999`,
`annual-2999` and `annual-3999` (the last two with a 3-day free trial offer),
`monthly` and `weekly`. RevenueCat already knows them under those names.

The app sends the event `paywall_variant` when its version changes; Supabase
keeps it in `installs.paywall_variant`, every paywall and purchase event carries
`props.paywall_variant`, and RevenueCat gets the attribute `paywall_variant`.
The view `paywall_variant_breakdown` gives, per version and platform, the
installs, trials, payers, rates and revenue.

## Analytics

`Analytics.swift` records how the app is used and sends it to Supabase, with
or without an account (the same idea as Sophia and Artura). Each install has a
random id, also kept in the Keychain so a reinstall is recognised. Events wait
in a queue on disk and go in batches to the database function `log_events`
every twenty seconds, when twenty-five are waiting and when the app leaves the
screen. Each batch also describes the install as it is now: device, iOS,
languages, region, time zone, learned language, voice, first name, weekly goal,
reminders, theme, icon, widget colour, widgets placed, notification permission,
account, subscription, counts of favorites, collections, own words, history,
known words and streak, plus screen size, accessibility settings, low power
mode and where the build comes from (`device.channel`: debug, testflight,
appstore).

| Event | When | Details |
| --- | --- | --- |
| `first_open`, `app_launch` | first launch of an install, every cold launch | `reinstall` |
| `session_start` | the app comes to the front after 30 minutes away | `number`, `days_since_install`, `from_notification`, `hour`, `weekday`, `streak` |
| `app_foreground`, `app_background` | back within 30 minutes; leaving | `away_seconds`; `seconds` in front |
| `screen_viewed` | a tab (words, topics, practice, stats, profile) or a secondary screen (settings, themes, app_icon, voices, reminders, widgets, `list: <title>`) | `screen` |
| `onboarding_step` | each page shown | `step`, `index`, `total`, `prev_step`, `prev_index`, `prev_seconds`, `direction` |
| `onboarding_answer` | each answer, when the page is left (questions, language, weekly goal, reminders, icon, theme, widget colour) | `question`, `answers`, `answer`, `index`, `seconds`, `multiple`, `options` |
| `onboarding_back`, `onboarding_name`, `onboarding_completed`, `onboarding_replayed` | going back a page; the name given; the last page; Replay the onboarding (debug builds only) | `step`; `length`; `seconds`, `pages`, `is_premium`, `has_account` for the whole onboarding |
| `language_changed` | | `from`, `to`, `device_language` |
| `notification_permission`, `notification_opened` | | `granted`, `per_day`, `start`, `end`; `id`, `kind`, `lemma`, `action` |
| `word_viewed` | each word landing in the feed | `lemma`, `position`, `filter`, `level`, `topic`, `favorite`, `prev_lemma`, `prev_dwell_ms` |
| `word_detail_opened`, `pronunciation_played`, `word_shared` | | `lemma`, `source` |
| `favorite_added/removed` | the heart | `lemma`, `count` |
| `saved_added/removed` | a word ticked or unticked in a collection, from the bookmark's sheet | `lemma`, `collection` |
| `collection_created`, `collection_renamed`, `collection_deleted`, `collection_word_removed` | | `name`, `before`, `count`, `words`; `lemma`, `collection` |
| `custom_word_added`, `custom_word_deleted`, `name_changed` | | `word`, `part_of_speech`, `has_definition`, `count`; `length` |
| `feed_filter_changed`, `theme_changed`, `icon_style_changed`, `app_icon_applied`, `widget_color_changed`, `voice_changed`, `widgets_changed` | | the new value (`filter`, `theme`, `character`/`background`, `icon`, `color`, `voice`, `widgets`), and `before` |
| `game_started`, `game_answer`, `game_finished`, `game_abandoned` | | `mode`, `topic`, `kind`, `lemma`, `correct`, `ms` to answer, `correct_count`, `best`, `new_best`, `seconds` |
| `paywall_viewed`, `paywall_closed`, `paywall_dismissed` | | `source` (onboarding, home_crown, feed_options, banner, topic_lock, locked_topic), `paywall` (main, or discount: the lower price with its 24-hour countdown), product, price, trial |
| `trial_banner_viewed`, `trial_banner_manage`, `trial_banner_closed` | the card announcing the end of the free trial, on the Words page | `when` (tomorrow, today) |
| `premium_crown_tapped` | the crown on the home page | `counting` (the discount countdown is running) |
| `purchase_started/completed/cancelled/failed`, `restore_started/finished` | | the same, with `trial`, `reason`, `found`; a restore from Settings has `source` settings |
| `premium_status_changed` | RevenueCat reports another status | `status`, `before`, `product`, `expires_at`, `will_renew` |
| `paywall_variant` | the version of the paywall changes (see Subscriptions) | `variant`, `assigned`, `offering`, `discount_offering` |
| `account_sign_in_started`, `account_connected`, `account_failed`, `account_sign_in_cancelled`, `account_skipped`, `account_signed_out`, `account_deleted` | `account_deleted`: Delete account or Delete my data, once the server has erased it | `provider` (apple, google; none for an anonymous member), `error` |
| `acquisition_source` | the answer to "How did you hear about Bovary?" (onboarding, after the gender) | `source` (instagram, facebook, tiktok, youtube, store, google, word_of_mouth, press, other), `answer` |
| `tracking_permission` | the answer to Apple's tracking prompt, asked right after that question (iOS) | `status` (authorized, denied, restricted, not_determined) |
| `rating_prompt_requested`, `rating_prompt_result` | Apple's rating prompt: once in the onboarding (the page on why Bovary was made, `stage` 0, no result recorded), then after three days of use and once more after a week | `screen` (onboarding or main), `stage` (0, 1 or 2), `shown` |

The install description carries `platform` (`ios`), at the top level and in
`device`. The Android app sends the same events, with the same names and
details, and `platform` `android`.

In Supabase (`supabase/migrations/20261202170000_analytics.sql`):

- `installs`: one row per install, everything above plus the onboarding
  answers, the subscription (trial, first payment, cancellation, refund,
  revenue in USD) and the Apple Search Ads campaign;
- `app_events`: every event; `install_days`: the days each install was used;
  `onboarding_answers`: the last answer of each install to each question;
- `subscription_events`: RevenueCat's webhooks, linked to the install;
- `daily_onboarding_stats`, `daily_usage_stats`, `daily_paywall_stats`,
  `daily_word_stats`, `daily_game_stats`, `daily_cohort_retention`: computed
  every hour by pg_cron for today and yesterday (retention for 95 days back);
- views to read directly: `v_installs`, `v_onboarding_funnel` (last 30 days),
  `v_onboarding_answers`, `v_retention` (D1 to D90 per cohort), `v_daily_kpis`
  (installs, use, trials, revenue), `v_paywall_conversion`.

None of it can be read with the publishable key: read it from the SQL editor.
Deleting an account erases what was collected about its installs.

Two Edge Functions complete it, both deployed with JWT verification off:

- `revenuecat-webhook`: in RevenueCat, Integrations, Webhooks, set the URL
  `https://ybufanypeamzxnsqsvzf.supabase.co/functions/v1/revenuecat-webhook`
  and the authorization header `Bearer <secret>`, the same secret as the Edge
  Function secret `REVENUECAT_WEBHOOK_SECRET`. The app sets the RevenueCat
  attributes `install_id` and `supabase_user_id`, which link each event to its
  install, and turns on RevenueCat's own Search Ads attribution;
- `asa-attribution`: the app sends its AdServices token during its first week
  until Apple answers; the campaign, ad group and keyword land in
  `installs.attribution`.

### Where the members come from

The onboarding asks "How did you hear about Bovary?" (`AcquisitionSource.swift`,
`AcquisitionSource.kt`), with the same answers on both apps (App Store on iOS,
Google Play on Android). The answer goes to `onboarding_answers` like the others,
and `supabase/migrations/20261211120000_acquisition_source.sql` copies it onto
the install (`installs.acquisition_source`, a short name the same in every
language). To read the split:

```sql
select * from acquisition_breakdown;            -- per channel and platform: share, trials, payers, revenue
select * from acquisition_daily where day > current_date - 30;
```

The same migration fills `installs.platform` from `device.platform` (it stayed
`ios` for Android installs before) and `installs.tracking_status`.

### Meta ads

`MetaAds.swift` and `MetaAds.kt` hold Meta's SDK (Facebook and Instagram ads).
It counts installs and app launches on its own, and `MetaAds.forward` passes on
a few of the events above under Meta's standard names, which the campaigns can
optimise for:

| App event | Meta event |
| --- | --- |
| `onboarding_completed` | `fb_mobile_complete_registration` |
| `account_connected` | `AccountConnected` (custom) |
| `paywall_viewed` | `fb_mobile_content_view` (content type paywall) |
| `purchase_started` | `fb_mobile_initiated_checkout`, with the price |
| `level_finished` (passed, first time) | `fb_mobile_level_achieved` |
| `acquisition_source` | `AcquisitionSource` (custom), with `source` |

The app's Meta identifiers are `META_APP_ID` and `META_CLIENT_TOKEN`: in
`project.yml` (and the Xcode project) for iOS, and in `android/gradle.properties`
for Android. Emptied, the SDK stays off. On iOS, the
tracking prompt (App Tracking Transparency) is asked once, right after "How did
you hear about Bovary?"; Meta's SKAdNetwork ids are in `BovaryInfo.plist`.
Trials, subscriptions and purchases are logged by Meta's SDK itself
("Log in-app events automatically", on in Events Manager), so the app does not
send them again (`sendsPurchases`, `SENDS_PURCHASES`: false). Switch those on
only if that automatic logging is off, and do not also turn on RevenueCat's
Meta integration, or Meta counts each trial twice. The tracking prompt is only
shown once the Meta identifiers are set.

The App Store privacy answers must cover this: usage data, identifiers (the
install id and the identifier for vendor), purchases, coarse location (region
and time zone) and the first name, linked to the member when they have an
account. With Meta's SDK, the device's advertising identifier and the events
listed under Meta ads are used for tracking (App Store: "Data used to track
you"; Play Console: the advertising id in Data safety and App content).

## App Store screenshots

Nine screenshots for each of the twenty-five languages: a headline, a phone
showing one of the app's screens, and Bovary, the ink drop, beside it.
`marketing/screenshots/build.py` writes them as HTML pages in
`marketing/screenshots/out`; `render.js` saves them at 1290 × 2796 in
`fastlane/screenshots`, one folder per App Store locale. Neither folder is
kept in the repository.

```bash
python3 marketing/screenshots/build.py
```

```bash
node marketing/screenshots/render.js
```

The phone screens (`screens/*.html`) are filled with the app's own interface
texts, words and expressions in each language; the headlines and handwritten
lines are in `texts.json`; the drawings of Bovary are in `art/`.

Rendering needs Playwright and the network, for the fonts. The phone screens
are mock-ups, not simulator captures.

The "App Store screenshots" workflow, started by hand from the Actions tab,
draws them, keeps them as an artifact and sends them to App Store Connect with
fastlane. It replaces the screenshots of the version it is given (by default
the app's `MARKETING_VERSION` in `project.yml`), makes that version if App
Store Connect does not have it yet, and submits nothing for review; untick
"upload" to only draw them. Uploading needs three repository secrets from an
App Store Connect API key with the App Manager role: `ASC_KEY_ID`,
`ASC_ISSUER_ID` and `ASC_KEY_P8_BASE64` (the `.p8` file, base64-encoded).
