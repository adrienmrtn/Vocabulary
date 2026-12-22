# Porting guide (temporary, deleted when Android is level with iOS)

Root: `android/app/src/main/java/com/vikstudios/bovary`. The Swift in `Bovary/` is the spec; read-only.

## Who owns what

| | Files |
|---|---|
| A | `ui/onboarding/**`, `billing/{OfferView,PaywallKit,TrialEndingBanner,TrialNotice,DiscountWindow}.kt` |
| B | `ui/feed/**`, `ui/lessons/**` |
| C | `ui/explore/**`, `ui/library/**` |
| D | `ui/practice/**` |
| E | `ui/duels/*.kt` (not the subfolders), `ui/duels/kit/**`, `data/duels/DuelService.kt`, `data/duels/DuelTopic.kt` |
| F | `ui/duels/social/**`, `ui/profile/**` (weekly league, medals, stats, settings...), `data/duels/{SocialService,DuelLiveService,DuelAccount,DuelLinks}.kt`, the receivers and scheduling of reminders |
| Shared | `ui/{Theme,Navigation,Router,Shell}.kt`, `ui/components/**`, `data/**` (rest), `backend/**`, `analytics/**`, Gradle files, manifest |

Shared files: do not change them for looks. If you need a shared fix, keep it to a few lines, in a commit of its own, and say so in your report. A helper only you use lives in your package. Add your tests in new test files.

Every placeholder (`Placeholder("...")`) has its final name, parameters and route: replace its body, keep its signature. `ui/onboarding/PagesIntro.kt` and `PagesLater.kt` are over 900 lines: A splits them while porting. `FeedItem.OfCuriosity` and `.Again` have empty branches in `WordsView.kt` (B).

## Navigation

- Push: `Nav.push(Screen.Levels)`; back: `Nav.back()`; tab: `Nav.openTab(Nav.DUELS)`.
- Sheet: `Nav.present(Sheet.GoalPicker)`; close: `Nav.dismiss(sheet)`. Full-screen ones (`Sheet.isFullScreen`) receive `onClose`, and the shell already gives them insets and system back. A sheet can present another over it, and `Nav.push` inside a sheet pushes in it.
- Screens and sheets: see the sealed interfaces in `Navigation.kt`; routes in `Router.kt`.
- Tab root: `TabColumn { ScreenHeader("Title", trailing = { }) ... }`. Pushed screen: `ScreenFrame(title, actions = { }) { }`. Settings-like page: `SimpleScreen(title) { Group("Heading") { Row_("Title") { } ; Line() } }` (F).
- `HidesTabBar()` while a page needs the whole height. `Screen.Game` and full-screen sheets hide it already.
- Friends' game: `DuelFriendPresenter.present(DuelFriendEntry.Challenge(userId, handle, avatarId) | Incoming(start))`; the game sets `DuelLiveService.isInFriendDuel = false` when over. Ranked game: `Nav.present(Sheet.DuelGame)`.
- Links `bovary-app.com/friend|add-friend|duel/<handle>` open the Duels tab and `Sheet.FriendLink`: done in the shell. So are the medal banner, the league's outcome page, and `DuelLiveService.start/stop`.

## Text

`tr("English key")`, `tr("%@ of %@", a, b)` with strings, `trCapitals(key)`, `text.capitals()`, `number.localized()`, `Quotes.wrap(text)`, `Quotes.ensure(text)`, `ipaText(p)`, `duelText("duel.key", args)`. Titles given to shared components are keys; `FitText`, the `DS*` buttons and the banners take translated text. A key missing from `strings_fr.json` goes in your report.

## Look

- `Palette.*`; `serif/slab/hand/sans(size, weight)`; `.tracked(points)`, `.readingItalic()`.
- `Modifier.card()`, `.pressable { }`, `.rise(delay)`, `.pop(delay)`, `.reveal(shown)`, `.skyBackdrop()`, `.softShadow(...)`.
- `PrimaryButton(key) { }`, `ChoicePill`, `LinkRow`, `ImageRow`, `LockBadge()`, `SectionTitle(key)`, `CardLabel(key)`, `WordRow(word)`, `ListScreen`, `NameDialog`, `ConfirmDialog`, `WithMenu`.
- `FitText(text, style, color, maxLines)` shrinks to fit. `FitImage(name, modifier)` / `FillImage(name)` take any iOS picture by its name (`Images.find(name)` is null when absent).
- `FeedArt.art(word)`, `FeedArt.tint(word)`, `FeedArtTile(art)`, `BovaryNote(text, pose)`, `BovaryLines`, `MedalBadge(medal, size, locked)`, `FlameView(day)`, `WeekRow(items)`.
- `ConfettiOnce()` over the page; `reducedMotion` before any loop or travel.
- Duels: `ui/duels/kit` (`DS`, `dsCard()`, `dsOptionCard(state)`, `DSPrimaryButton`, `DSSecondaryButton`, `RoundIconButton`, `DuelAvatar`, `DuelTrophyCount`, `DuelLeagueBackdrop`, `DuelProgressBar`, `DSCountUp`, `DuelHaptics`, `duelColor(hex)`).
- `Haptics.tap/page/select/success/heavy/error()`.

## Rules of the product

- Subscriber: `Subscriptions.isPremium`. Gate an action: `withPremium("source") { }`. Topic: `openTopic(topic, destination)`. Offer: `Nav.present(Sheet.Offer(source = "..."))`.
- The day's free answer: `if (FreeAllowance.mayOpenStory(id, Subscriptions.isPremium)) { FreeAllowance.openStory(id); ... } else Nav.present(Sheet.StoryGate(it))`. Feed pages: `FreeAllowance.reached(key)`, `FreeAllowance.open(keys)`, `FreeAllowance.untilMidnight()`.
- Event: `Analytics.track("name", mapOf("key" to value))`, screen: `Analytics.screen("name")`; names as in Swift.
- Stores: `UserStore`, `ReviewStore`, `MissedWords`, `Progression`, `StreakFreeze`, `DailyChallenge`, `Rewards`, `League`, `Lives`, `LevelStore` + `LevelQuestions`, `DrillQuestions`, `GameMode`, `LessonCatalog/Progress`, `ExpressionCatalog/Progress`, `CuriosityCatalog/Progress`, `QuoteBank`, `SpeechText`, `FeedFilter`. Their state is observable; they save themselves; most log their own events, so check before you log.
- Database functions: `Backend.rpc(function, parameters)` gives JSON text, decode with `DuelJson`; call `DuelAccount.ensureSignedIn()` first. After a sign-out or an erased account, F calls `DuelService.clearLocalState()` as DuelsHomeView.swift does. Never call the server from a test.

## Build

`flock /tmp/bovary-gradle.lock ./gradlew :app:compileDebugKotlin --console=plain -q`, and before the last commit `:app:testDebugUnitTest :app:assembleDebug`.
