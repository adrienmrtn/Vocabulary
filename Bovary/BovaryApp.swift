import SwiftUI
import UIKit
import StoreKit
import UserNotifications

@main
struct BovaryApp: App {
    /// Starts Meta's SDK at launch (MetaAds.swift).
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate

    init() {
        Fonts.register()
        LanguageStore.alignSystemBars(with: Translations.language)
        // The widget shows the words of the language learned in the app.
        WidgetSettings.setLanguage(Translations.language)
        // Knows when a notification is tapped; set before launch ends so the first tap is caught.
        UNUserNotificationCenter.current().delegate = NotificationTracker.shared
        Analytics.shared.start()
        Backend.shared.start()
        Subscriptions.shared.start()
    }

    var body: some Scene {
        WindowGroup {
            RootView()
                .onOpenURL { url in
                    // The widget opens the lesson of its word; bovary-app.com/duel/… and
                    // /friend/… open the Duels tab.
                    if !WordLink.shared.take(url), !DuelLinkInbox.shared.take(url) {
                        MetaAds.open(url)
                    }
                }
        }
    }
}

/// Shows the onboarding once, then the tabbed app. The hand-off is a soft cross-fade.
struct RootView: View {
    @AppStorage("hasOnboarded") private var hasOnboarded = false
    @ObservedObject private var language = LanguageStore.shared
    @Environment(\.scenePhase) private var scenePhase
    @State private var splash = true

    var body: some View {
        ZStack {
            if hasOnboarded {
                // A new language rebuilds the tabs, so every text is read again.
                MainTabView()
                    .id(language.language)
                    .transition(.opacity)
            } else {
                OnboardingView {
                    withAnimation(.easeInOut(duration: 0.5)) {
                        hasOnboarded = true
                    }
                }
                .wideMargins(600)
                .transition(.opacity)
            }
            if splash {
                SplashView()
                    .transition(.opacity.combined(with: .scale(scale: 1.06)))
                    .zIndex(10)
            }
        }
        .task {
            try? await Task.sleep(nanoseconds: 1_400_000_000)
            withAnimation(.easeInOut(duration: 0.45)) { splash = false }
        }
        .tint(Color.brandBlue)
        .preferredColorScheme(.light)
        // The word notifications are planned a few days ahead: each visit renews them.
        .onAppear { Notifications.scheduleWords() }
        .onChange(of: scenePhase) { _, phase in
            if phase == .active {
                Notifications.scheduleWords()
                League.shared.refresh()
                Rewards.shared.check()
            }
        }
        // Sessions: a session starts when the app comes to the front after
        // thirty minutes away, and the time spent is counted when it leaves.
        .onChange(of: scenePhase, initial: true) { _, phase in
            switch phase {
            case .active: Analytics.shared.didBecomeActive(); MetaAds.activate()
            case .background: Analytics.shared.didEnterBackground()
            default: break
            }
        }
        .environment(\.locale, Locale(identifier: language.language.rawValue))
        .environment(\.layoutDirection, language.language.isRightToLeft ? .rightToLeft : .leftToRight)
    }
}

struct MainTabView: View {
    // Kept across a rebuild of the tabs: changing the language does not send
    // the member back to the first tab.
    @SceneStorage("selectedTab") private var tab = 0
    @Environment(\.requestReview) private var requestReview
    /// 0: never asked. 1: asked on arriving in the app. 2: asked again after a few days.
    @AppStorage("reviewStage") private var reviewStage = 0
    /// When the first request was made, in seconds since 1970.
    @AppStorage("reviewFirstAsk") private var reviewFirstAsk = 0.0
    @Environment(\.scenePhase) private var scenePhase
    /// A rating request whose outcome is not recorded yet, and whether Apple's
    /// prompt took the app out of the foreground meanwhile (it does while it is up).
    @ObservedObject private var rewards = Rewards.shared
    @ObservedObject private var league = League.shared
    @ObservedObject private var tabBar = TabBarState.shared
    @ObservedObject private var links = DuelLinkInbox.shared
    @State private var shot: String?
    @State private var reviewPending = false
    @State private var reviewPromptUp = false

    /// The tabs' names in the analytics.
    static let names = [0: "words", 1: "topics", 2: "practice", 3: "duels", 4: "profile"]

    /// A screen CI opens over the tabs for its screenshots.
    @ViewBuilder
    private func screenshotScreen(_ id: String) -> some View {
        switch id {
        case "league": LeagueView()
        case "delete": DeleteAccountScreen()
        case "level": LevelPlayView(level: 1) { shot = nil }
        case "levels": LevelPathView()
        case "levelresult":
            LevelResultView(level: 4, results: [true, true, false, true, true, true, false, true], stars: 2,
                            earned: 60, words: Catalog.all.prefix(8).enumerated().map { ($0.element, $0.offset != 2) },
                            onNext: {}, onRetry: {}, onClose: { shot = nil })
        case "feedquiz":
            FeedQuizPage(quiz: FeedQuiz(slot: 4, word: Catalog.all[min(2, Catalog.all.count - 1)], kind: .recall),
                         theme: AppTheme.at(0))
                .background(Color.cream.ignoresSafeArea())
        case "feedguess":
            FeedQuizPage(quiz: FeedQuiz(slot: 2, word: Catalog.all[min(40, Catalog.all.count - 1)], kind: .guess),
                         theme: AppTheme.at(0))
                .background(Color.cream.ignoresSafeArea())
        case "expression":
            if let idiom = ExpressionCatalog.all.dropFirst().first {
                ExpressionPage(item: idiom, theme: AppTheme.at(0)) {}
                    .ignoresSafeArea()
            }
        case "wordcard":
            // A word that has no lesson of its own.
            if let word = Catalog.all.first(where: { LessonCatalog.word($0.text) == nil }) {
                WordCard(word: word, theme: AppTheme.at(0), hint: true, save: {}, open: {})
                    .ignoresSafeArea()
            }
        case "savesheet":
            Color.cream.ignoresSafeArea()
                .sheet(isPresented: .constant(true)) { SaveToCollectionSheet(lemma: Catalog.all[0].text) }
        case "bravo":
            // The confetti a while after the burst.
            Color.white.ignoresSafeArea().overlay { ConfettiOnce() }
        case "curiosity":
            if let item = CuriosityCatalog.all.first {
                CuriosityPage(item: item, theme: AppTheme.at(0), open: { false })
                    .ignoresSafeArea()
            }
        case "curiosityanswer":
            if let item = CuriosityCatalog.all.first {
                CuriosityAnswerView(item: item, openAll: true)
            }
        case "story":
            if let idiom = ExpressionCatalog.all.dropFirst().first {
                ExpressionStoryView(item: idiom)
            }
        case "storyend":
            if let idiom = ExpressionCatalog.all.dropFirst().first {
                ExpressionStoryView(item: idiom, openAll: true)
            }
        case "lesson":
            // "-screenshotLessonID effroi" shows that lesson instead of the first.
            let wanted = UserDefaults.standard.string(forKey: "screenshotLessonID")
            if let lesson = LessonCatalog.all.first(where: { $0.id == wanted }) ?? LessonCatalog.all.first {
                LessonPage(lesson: lesson) {}
                    .ignoresSafeArea()
            }
        case "lessonread":
            if let lesson = LessonCatalog.all.first {
                LessonView(lesson: lesson)
            }
        case "lessonend":
            let wanted = UserDefaults.standard.string(forKey: "screenshotLessonID")
            if let lesson = LessonCatalog.all.first(where: { $0.id == wanted }) ?? LessonCatalog.all.dropFirst().first {
                LessonView(lesson: lesson, openAll: true)
            }
        case "duelhome": DuelsHomeView(sample: DuelSamples.home)
        case "duelroad": DuelLeagueRoadView(home: DuelSamples.home)
        case "duelleague":
            DuelLeaguePreview(league: DuelSamples.leagues[3], reached: true,
                              standing: DuelLeagueStanding(trophies: DuelSamples.trophies, progress: 0.5, next: DuelSamples.leagues[4]))
        case "duelsubject": DuelSubjectPickView(onPlay: { _ in }, onCancel: {})
        case "duelmatch":
            DuelMatchmakingView(player: DuelSamples.player, league: DuelSamples.leagues[3], sample: DuelSamples.match,
                                onReady: { _ in }, onCancel: {})
        case "duelgame":
            DuelGameView(model: DuelGameModel(match: DuelSamples.match), player: DuelSamples.player, onFinished: {}, onAbandon: {})
        case "duelresult":
            DuelResultView(summary: DuelSamples.summary, player: DuelSamples.player, home: DuelSamples.home,
                           result: DuelSamples.result, resultFailed: false, onRetrySend: {}, onPlayAgain: {}, onDone: {})
        case "duelpromotion": DuelPromotionView(league: DuelSamples.leagues[4], onContinue: {})
        case "trialthanks": TrialFlow(onFinish: {}, start: .thanks)
        case "trialready": TrialFlow(onFinish: {}, start: .ready)
        case "trialreminder": TrialFlow(onFinish: {}, start: .reminder)
        case "trialgift": TrialFlow(onFinish: {}, start: .gift)
        case "trialpaywall", "trialexit", "trialwait": TrialFlow(onFinish: {}, start: .paywall)
        case "expressiondemo":
            ZStack {
                Color.cream.ignoresSafeArea()
                ExpressionDemoPage(next: {})
            }
        case "lessondemo":
            ZStack {
                Color.cream.ignoresSafeArea()
                LessonDemoPage(next: {})
            }
        case "limit":
            // "-screenshotLimit word": the offer once a limit of the day is reached.
            let wanted = UserDefaults.standard.string(forKey: "screenshotLimit") ?? ""
            OfferView(onContinue: {}, source: "screenshot", limit: DailyLimit(rawValue: wanted) ?? .feed)
        case "speechmore":
            // "-screenshotLessonID hugo-misere": what goes further than its story.
            let wanted = UserDefaults.standard.string(forKey: "screenshotLessonID") ?? ""
            if let lesson = LessonCatalog.all.first(where: { $0.id == wanted }) {
                ScrollView {
                    VStack(spacing: 20) {
                        if UserDefaults.standard.integer(forKey: "screenshotStage") == 0,
                           let picture = SpeechAnalysis.picture(lesson.cover) {
                            PictureExplorer(asset: lesson.cover, picture: picture.text, spots: picture.spots)
                        }
                        if let analysis = SpeechAnalysis.of(lesson) {
                            SpeechHistory(title: "How it came to this", symbol: "clock.arrow.circlepath", text: analysis.before ?? "")
                            SpeechDevices(devices: analysis.devices ?? [])
                        }
                    }
                    .padding(20)
                }
            }
        case "dueladvice":
            DuelReviewView(entries: DuelReviewEntry.samples, questionCount: 20,
                           player: DuelPlayerIdentity(handle: "you", avatarId: nil, trophies: 0),
                           opponent: DuelOpponent(handle: "emma", countryCode: "FR", avatarId: nil, trophies: 0, leaguePosition: 1),
                           showsAdvice: true, onClose: {})
                .environment(LanguageManager.shared)
        case "glossary":
            // "-screenshotTerm Berry" shows the card of that term.
            let wanted = UserDefaults.standard.string(forKey: "screenshotTerm") ?? ""
            if let entry = Glossary.all.first(where: { $0.terms.contains(wanted) }) ?? Glossary.all.first {
                GlossaryCard(entry: entry)
            }
        default: EmptyView()
        }
    }

    var body: some View {
        // Since 1.0.2 the tabs are switched by a floating bar of Bovary's own;
        // the system's bar stays hidden on every tab.
        TabView(selection: $tab) {
            WordsView()
                .floatingTab()
                .tag(0)
            TopicsView()
                .floatingTab()
                .tag(1)
            PracticeView()
                .floatingTab()
                .tag(2)
            DuelsHomeView(isActive: tab == 3)
                .environment(LanguageManager.shared)
                .environment(AuthService.shared)
                .floatingTab()
                .tag(3)
            ProfileView()
                .floatingTab()
                .tag(4)
        }
        .overlay(alignment: .bottom) {
            if tabBar.visible {
                FloatingTabBar(selection: $tab)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
        .animation(.easeInOut(duration: 0.25), value: tabBar.visible)
        // A duel or friend link opened from outside: the Duels tab takes it.
        .onChange(of: links.pending) { _, link in
            if link != nil { tab = 3 }
        }
        .onAppear {
            if links.pending != nil { tab = 3 }
        }
        // Duels: the green "online" dot for friends while the app is in front.
        .onChange(of: scenePhase, initial: true) { _, phase in
            if phase == .active { DuelLiveService.shared.start() }
            else if phase == .background { DuelLiveService.shared.stop() }
        }
        .overlay(alignment: .top) {
            if let medal = rewards.announcing {
                MedalBanner(medal: medal)
                    .transition(.move(edge: .top).combined(with: .opacity))
                    .padding(.top, 4)
            }
        }
        // Screenshots taken by CI open a given tab or screen: -screenshotTab 3 -screenshotScreen league
        .onAppear {
            if let value = UserDefaults.standard.string(forKey: "screenshotTab"), let index = Int(value) { tab = index }
            if let screen = UserDefaults.standard.string(forKey: "screenshotScreen") { shot = screen }
            // "-screenshotLink bovary://word?lemma=laconique": as a tap on the widget.
            if let link = UserDefaults.standard.string(forKey: "screenshotLink").flatMap(URL.init(string:)) {
                _ = WordLink.shared.take(link)
            }
        }
        .sheet(item: Binding(get: { shot.map(ScreenshotScreen.init) }, set: { shot = $0?.id })) { screen in
            NavigationStack { screenshotScreen(screen.id) }
                .environment(LanguageManager.shared)
                .environment(AuthService.shared)
        }
        .fullScreenCover(item: $league.outcome) { outcome in
            LeagueOutcomeView(outcome: outcome) { league.outcome = nil }
                .wideMargins()
        }
        .onChange(of: tab, initial: true) { old, new in
            if old != new { Haptics.select() }
            Analytics.screen(MainTabView.names[new] ?? "tab_\(new)")
        }
        .task {
            // Apple's own rating prompt, twice at most here (the onboarding asks once
            // too, on the page on why Bovary was made, and the first lesson once): once after three days of use, once more after
            // a week of use and at least a week later. iOS decides whether it is
            // shown at all.
            let days = UserStore.shared.state.activityDays.count
            let now = Date().timeIntervalSince1970
            let first = reviewStage == 0 && days >= 3
            let later = reviewStage == 1 && days >= 7 && now - reviewFirstAsk >= 7 * 86_400
            guard first || later else { return }
            try? await Task.sleep(nanoseconds: 2_500_000_000)
            guard !Task.isCancelled else { return }
            if reviewStage == 0 { reviewFirstAsk = now }
            reviewStage += 1
            reviewPending = true
            reviewPromptUp = false
            Analytics.track("rating_prompt_requested", ["screen": "main", "stage": reviewStage])
            requestReview()
            // iOS decides whether to show the prompt at all: none after a moment means none.
            guard (try? await Task.sleep(nanoseconds: 2_200_000_000)) != nil else { return }
            if reviewPending, !reviewPromptUp { logReviewResult() }
        }
        .onChange(of: scenePhase) { _, phase in
            guard reviewPending else { return }
            if phase != .active {
                reviewPromptUp = true
            } else if reviewPromptUp {
                logReviewResult()
            }
        }
    }

    /// Whether iOS showed its rating prompt: the app leaves the foreground while it is up.
    private func logReviewResult() {
        reviewPending = false
        Analytics.track("rating_prompt_result", ["shown": reviewPromptUp, "stage": reviewStage])
    }
}

/// A screen opened directly for a screenshot.
struct ScreenshotScreen: Identifiable {
    let id: String
}


// MARK: - The floating tab bar

/// Whether the floating tab bar shows. A screen that needs the whole height,
/// such as a game, hides it while it is on screen.
final class TabBarState: ObservableObject {
    static let shared = TabBarState()
    @Published private var hiders = 0
    /// The height of the bar above the home indicator, as measured on screen:
    /// it grows with the text size, and every tab keeps that much room free.
    @Published var height: CGFloat = 58

    var visible: Bool { hiders == 0 }

    /// The room a page keeps free at its bottom edge for the bar, with a margin.
    var room: CGFloat { visible ? height + 12 : 0 }

    func hide() { hiders += 1 }
    func show() { hiders = max(0, hiders - 1) }
}

/// The five tabs, the same on every tab: white labels on a dark veil that
/// lets the page show through, flush with the bottom edge of the screen.
struct FloatingTabBar: View {
    @Binding var selection: Int

    private static let items: [(title: String, symbol: String)] = [
        ("Words", "house"), ("Explore", "square.grid.2x2"), ("Practice", "graduationcap"),
        ("Duels", "flag.2.crossed"), ("Profile", "person")
    ]

    var body: some View {
        HStack(spacing: 0) {
            ForEach(Self.items.indices, id: \.self) { index in
                let on = selection == index
                Button {
                    selection = index
                } label: {
                    VStack(spacing: 3) {
                        Image(systemName: Self.items[index].symbol + (on ? ".fill" : ""))
                            .font(.system(size: 20, weight: on ? .semibold : .regular))
                            .frame(height: 24)
                        Text(tr(Self.items[index].title))
                            .font(.figtree(11, on ? .bold : .medium))
                            .lineLimit(1)
                            .minimumScaleFactor(0.7)
                    }
                    .foregroundStyle(on ? Color.ink : Color(hex: 0x6B6661))
                    .frame(maxWidth: .infinity)
                    .padding(.top, 9)
                    .padding(.bottom, 4)
                    .contentShape(Rectangle())
                }
                .buttonStyle(PressStyle())
                .accessibilityLabel(tr(Self.items[index].title))
                .accessibilityAddTraits(on ? [.isSelected, .isButton] : .isButton)
            }
        }
        .frame(maxWidth: 680)
        .padding(.horizontal, 6)
        .frame(maxWidth: .infinity)
        .background {
            GeometryReader { proxy in
                Color.clear
                    .onAppear { measure(proxy.size.height) }
                    .onChange(of: proxy.size.height) { _, new in measure(new) }
            }
        }
        .background(alignment: .top) {
            Rectangle()
                .fill(Color.white)
                .overlay(alignment: .top) {
                    Rectangle().fill(Color.line).frame(height: 1)
                }
                .ignoresSafeArea(edges: [.bottom, .horizontal])
        }
        .transition(.opacity)
    }

    private func measure(_ value: CGFloat) {
        let state = TabBarState.shared
        guard value > 20, abs(state.height - value) > 0.5 else { return }
        DispatchQueue.main.async { state.height = value }
    }
}

/// Hides the system's tab bar and keeps the room of the floating one free at
/// the bottom, so nothing scrolls out of reach under it.
private struct FloatingTab: ViewModifier {
    @ObservedObject private var tabBar = TabBarState.shared

    func body(content: Content) -> some View {
        content
            .toolbar(.hidden, for: .tabBar)
            .safeAreaInset(edge: .bottom, spacing: 0) {
                Color.clear.frame(height: tabBar.room)
            }
    }
}

/// While on screen, the floating tab bar steps aside.
private struct HidesFloatingTabBar: ViewModifier {
    func body(content: Content) -> some View {
        content
            .toolbar(.hidden, for: .tabBar)
            .onAppear { TabBarState.shared.hide() }
            .onDisappear { TabBarState.shared.show() }
    }
}

extension View {
    func floatingTab() -> some View { modifier(FloatingTab()) }
    func hidesFloatingTabBar() -> some View { modifier(HidesFloatingTabBar()) }
}
