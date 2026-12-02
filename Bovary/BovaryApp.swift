import SwiftUI
import UIKit
import StoreKit

@main
struct BovaryApp: App {
    init() {
        Fonts.register()
        LanguageStore.alignSystemBars(with: Translations.language)
        // The widget shows the words of the language learned in the app.
        WidgetSettings.setLanguage(Translations.language)
        Backend.shared.start()
        Subscriptions.shared.start()
    }

    var body: some Scene {
        WindowGroup {
            RootView()
        }
    }
}

/// Shows the onboarding once, then the tabbed app. The hand-off is a soft cross-fade.
struct RootView: View {
    @AppStorage("hasOnboarded") private var hasOnboarded = false
    @ObservedObject private var language = LanguageStore.shared
    @Environment(\.scenePhase) private var scenePhase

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
        }
        .tint(Color.brandBlue)
        .preferredColorScheme(.light)
        // The word notifications are planned a few days ahead: each visit renews them.
        .onAppear { Notifications.scheduleWords() }
        .onChange(of: scenePhase) { _, phase in
            if phase == .active { Notifications.scheduleWords() }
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

    var body: some View {
        TabView(selection: $tab) {
            WordsView()
                .tabItem { Label(tr("Words"), systemImage: "house") }
                .tag(0)
            TopicsView()
                .tabItem { Label(tr("Topics"), systemImage: "square.grid.2x2") }
                .tag(1)
            PracticeView()
                .tabItem { Label(tr("Practice"), systemImage: "graduationcap") }
                .tag(2)
            StatsView()
                .tabItem { Label(tr("Stats"), systemImage: "chart.bar") }
                .tag(3)
            ProfileView()
                .tabItem { Label(tr("Profile"), systemImage: "person") }
                .tag(4)
        }
        .onChange(of: tab) { _, _ in
            Haptics.select()
        }
        .task {
            // Apple's own rating prompt, twice at most: once on arriving in the
            // app for the first time, once after a few days of use. iOS decides
            // whether it is shown at all.
            let days = UserStore.shared.state.activityDays.count
            let now = Date().timeIntervalSince1970
            let later = reviewStage == 1 && days >= 4 && now - reviewFirstAsk >= 3 * 86_400
            guard reviewStage == 0 || later else { return }
            try? await Task.sleep(nanoseconds: 2_500_000_000)
            guard !Task.isCancelled else { return }
            if reviewStage == 0 { reviewFirstAsk = now }
            reviewStage += 1
            requestReview()
        }
    }
}
