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
                .onOpenURL { MetaAds.open($0) }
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
    @State private var shot: String?
    @State private var reviewPending = false
    @State private var reviewPromptUp = false

    /// The tabs' names in the analytics.
    static let names = [0: "words", 1: "topics", 2: "practice", 3: "stats", 4: "profile"]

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
            StatsView()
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
        }
        .sheet(item: Binding(get: { shot.map(ScreenshotScreen.init) }, set: { shot = $0?.id })) { screen in
            NavigationStack {
                switch screen.id {
                case "league": LeagueView()
                case "delete": DeleteAccountScreen()
                case "level": LevelPlayView(level: 1) { shot = nil }
                case "levels": LevelPathView()
                case "levelresult":
                    LevelResultView(level: 4, results: [true, true, false, true, true, true, false, true], hearts: 1,
                                    earned: 60, words: Array(Catalog.all.prefix(8)),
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
                            .background(Color.cream.ignoresSafeArea())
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
                case "trialgift": TrialFlow(onFinish: {}, start: .gift)
                case "trialreminder": TrialFlow(onFinish: {}, start: .reminder)
                case "trialtimeline": TrialFlow(onFinish: {}, start: .timeline)
                case "trialpaywall", "trialexit": TrialFlow(onFinish: {}, start: .paywall)
                default: EmptyView()
                }
            }
        }
        .fullScreenCover(item: $league.outcome) { outcome in
            LeagueOutcomeView(outcome: outcome) { league.outcome = nil }
        }
        .onChange(of: tab, initial: true) { old, new in
            if old != new { Haptics.select() }
            Analytics.screen(MainTabView.names[new] ?? "tab_\(new)")
        }
        .task {
            // Apple's own rating prompt, twice at most here (the onboarding asks once
            // too, on the page on why Bovary was made): once after three days of use, once more after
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

    var visible: Bool { hiders == 0 }

    /// The feed shows a page that is a picture from edge to edge (a lesson):
    /// the bar turns dark and translucent over it, flush with the bottom.
    @Published var overImage = false

    func hide() { hiders += 1 }
    func show() { hiders = max(0, hiders - 1) }
}

/// The five tabs on a white pill that floats above the page, the current one
/// on a mint ground.
struct FloatingTabBar: View {
    @Binding var selection: Int
    @AppStorage("theme") private var themeIndex = 0
    @ObservedObject private var tabBar = TabBarState.shared

    private var overImage: Bool { selection == 0 && tabBar.overImage }

    /// On the feed, the bar takes the colours of the feed's theme, so it never
    /// sits as a white slab on a coloured page. Elsewhere it stays white.
    private var theme: AppTheme? {
        selection == 0 && themeIndex != 0 ? AppTheme.at(themeIndex) : nil
    }

    private static let items: [(title: String, symbol: String)] = [
        ("Words", "house"), ("Topics", "square.grid.2x2"), ("Practice", "graduationcap"),
        ("Stats", "chart.bar"), ("Profile", "person")
    ]

    var body: some View {
        Group {
            if overImage {
                flush
            } else {
                pill
            }
        }
        .animation(.easeInOut(duration: 0.25), value: overImage)
    }

    /// Over a picture: no pill, white labels on a dark veil that lets the
    /// picture show through, down to the bottom edge of the screen.
    private var flush: some View {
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
                    .foregroundStyle(Color.white.opacity(on ? 1 : 0.78))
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
        .padding(.horizontal, 6)
        .background(alignment: .top) {
            Rectangle()
                .fill(.ultraThinMaterial)
                .environment(\.colorScheme, .dark)
                .overlay(Color.black.opacity(0.38))
                .overlay(alignment: .top) {
                    Rectangle().fill(Color.white.opacity(0.16)).frame(height: 0.5)
                }
                .ignoresSafeArea(edges: .bottom)
        }
        .transition(.opacity)
    }

    private var pill: some View {
        HStack(spacing: 2) {
            ForEach(Self.items.indices, id: \.self) { index in
                let on = selection == index
                Button {
                    selection = index
                } label: {
                    VStack(spacing: 3) {
                        Image(systemName: Self.items[index].symbol)
                            .font(.system(size: 19, weight: on ? .semibold : .regular))
                        Text(tr(Self.items[index].title))
                            .font(.figtree(11, on ? .bold : .medium))
                            .lineLimit(1)
                            .minimumScaleFactor(0.7)
                    }
                    .foregroundStyle(on ? (theme?.text ?? Color.deepTeal)
                                     : (theme.map { $0.text.opacity(0.65) } ?? Color.muted))
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 7)
                    .background(Capsule().fill(on ? (theme.map { $0.text.opacity(0.14) } ?? Color.bMint)
                                               : Color.clear))
                    .contentShape(Capsule())
                }
                .buttonStyle(PressStyle())
                .accessibilityLabel(tr(Self.items[index].title))
                .accessibilityAddTraits(on ? [.isSelected, .isButton] : .isButton)
            }
        }
        .padding(6)
        .background {
            if let theme {
                Capsule().fill(theme.ground)
                    .overlay(Capsule().fill(theme.text.opacity(0.07)))
            } else {
                Capsule().fill(Color.white)
            }
        }
        .overlay(Capsule().strokeBorder(theme.map { $0.text.opacity(0.12) } ?? Color.line, lineWidth: 1))
        .shadow(color: (theme == nil ? Color.deepTeal : Color.black).opacity(0.14), radius: 14, y: 6)
        .animation(.easeInOut(duration: 0.25), value: themeIndex)
        .padding(.horizontal, 14)
        .padding(.bottom, 2)
        .animation(.spring(response: 0.3, dampingFraction: 0.8), value: selection)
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
                Color.clear.frame(height: tabBar.visible ? 66 : 0)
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
