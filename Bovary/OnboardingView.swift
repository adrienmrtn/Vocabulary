import SwiftUI
import StoreKit

/// One page of the onboarding. The list below is the whole flow, in order.
enum OnboardingStep {
    case welcome
    /// Which language to learn. The catalogue and the interface follow at once.
    case language
    /// A question. `key` is the name the answer is saved under, whatever the
    /// title shown. `noneOption` adds a last row that stands for "none of the
    /// above" and clears the others.
    case choice(key: String, title: String, subtitle: String?, options: [String], multiple: Bool,
                noneOption: String?)
    /// Bovary says something, with an illustration or on her own.
    case message(image: String?, title: String, subtitle: String, cta: String)
    case name
    /// Bovary introduces herself, by the member's name.
    case hello
    /// How many words a week, from 10 to 50, on a slider.
    case weeklyGoal
    case yearly
    /// The word of the day, card by card: the word, its story, a quotation, its use.
    case daily
    case streak
    case notifications
    case icon
    case theme
    case offer
    case widgets
    /// The widget's colour, and how to put it on the Home Screen.
    case widgetColor
    /// A few minutes a day against no routine at all, as two curves.
    case growth
    /// The other languages Bovary teaches, for someone learning one.
    case languages
    /// What a richer vocabulary brings, then why Bovary exists. Both are written out word by word.
    case benefits
    /// In two pages: the conviction first, then the name and the promise.
    case manifesto(part: Int)
    case gift
    case reminder
    case splash
    case loading
    case profile
    case rating
    case account

    static func single(_ title: String, _ options: [String], subtitle: String? = nil) -> OnboardingStep {
        .choice(key: title, title: title, subtitle: subtitle, options: options, multiple: false, noneOption: nil)
    }

    static func multi(_ title: String, _ options: [String],
                      subtitle: String? = "Several answers are fine.") -> OnboardingStep {
        .choice(key: title, title: title, subtitle: subtitle, options: options, multiple: true, noneOption: nil)
    }

    /// One round of the word test. The answers are saved under `key`.
    static func test(_ key: String, round: String, _ words: [String]) -> OnboardingStep {
        .choice(key: key, title: "Tick the words you know.", subtitle: round, options: words, multiple: true,
                noneOption: "None of these")
    }

    /// The quieter line under some answers.
    static let hints: [String: String] = [
        "Beginner": "I'm going back to basics",
        "Intermediate": "I know the everyday words",
        "Advanced": "I want rare, precise words",
        "Struggle to find the right words": "The right word always comes too late",
        "Get by but want to improve": "Decent, nothing more",
        "Comfortable in most situations": "I'm after the rare words",
        "Daily": "In books, at work, everywhere",
        "Occasionally": "Now and then, in a book",
        "Never": "Or I no longer notice them"
    ]

    /// The page's name in the analytics: the question for a question, the title for a message.
    var analyticsName: String {
        switch self {
        case .welcome: return "welcome"
        case .language: return "language"
        case let .choice(key, _, _, _, _, _): return key
        case let .message(_, title, _, _): return title
        case .name: return "name"
        case .hello: return "hello"
        case .weeklyGoal: return "weekly_goal"
        case .yearly: return "yearly"
        case .daily: return "daily"
        case .streak: return "streak"
        case .notifications: return "notifications"
        case .icon: return "icon"
        case .theme: return "theme"
        case .offer: return "offer"
        case .widgets: return "widgets"
        case .widgetColor: return "widget_color"
        case .growth: return "growth"
        case .languages: return "languages"
        case .benefits: return "benefits"
        case let .manifesto(part): return "manifesto_\(part + 1)"
        case .gift: return "gift"
        case .reminder: return "trial_reminder"
        case .splash: return "splash"
        case .loading: return "loading"
        case .profile: return "profile"
        case .rating: return "rating"
        case .account: return "account"
        }
    }

    /// A page that only plays and moves on: going back does not stop on it.
    var isInterlude: Bool {
        if case .loading = self { return true }
        return false
    }

    static let flow: [OnboardingStep] = [
        .welcome,
        .language,
        .message(image: nil, title: "You've come to the right place.",
                 subtitle: "A few questions to choose your words, then we begin.", cta: "Continue"),
        .single("How old are you?", ["13 to 17", "18 to 24", "25 to 34", "35 to 44", "45 to 54", "55+"],
                subtitle: "So I pick words that speak to you."),
        .single("Which option represents you best?", ["Female", "Male", "Other", "Prefer not to say"]),
        .name,
        .hello,
        .weeklyGoal,
        .yearly,
        .daily,
        .streak,
        .multi("What would help make learning a daily habit?",
               ["Getting regular reminders", "Tracking my progress", "A home/lock screen widget",
                "Personalized quizzes and games"]),
        .widgets,
        .widgetColor,
        .notifications,
        .icon,
        .theme,
        .multi("Which topics are you interested in?", ["Society", "Human body", "Emotions", "Business", "Other"]),
        .multi("What drives your curiosity?",
               ["Breaking out of my bubble", "Knowing more than others", "I'm a lifelong learner"]),
        .single("What's your vocabulary level?", ["Beginner", "Intermediate", "Advanced"],
                subtitle: "Be frank, it stays between us."),
        .single("Do you often encounter words you don't know?", ["Daily", "Occasionally", "Never"]),
        .single("How would you describe your vocabulary?",
                ["Struggle to find the right words", "Get by but want to improve",
                 "Comfortable in most situations"]),
        .multi("Where does your vocabulary feel weakest?",
               ["At work", "In social conversations", "I always feel confident", "When reading", "When writing"]),
        .message(image: "onb_test", title: "Let's see where you stand.",
                 subtitle: "Three rounds of six words. Thirty seconds, no more.", cta: "Let's go"),
        .test("Beginner words", round: "Round 1 of 3 · everyday words",
              ["Genuine", "Metal", "Squint", "Whisper", "Jumble", "Borrow"]),
        .test("Intermediate words", round: "Round 2 of 3 · literary words",
              ["Morose", "Impeccable", "Squander", "Whet", "Pervasive", "Deportment"]),
        .test("Advanced words", round: "Round 3 of 3 · rare words",
              ["Lucubration", "Quixotic", "Numinous", "Superincumbent", "Callipygian", "Logophile"]),
        .loading,
        .profile,
        .growth,
        .languages,
        .rating,
        .account,
        .benefits,
        .manifesto(part: 0),
        .manifesto(part: 1),
        .gift,
        .reminder,
        .offer,
        .splash
    ]
}

/// Runs the flow. Pages cross-fade with a slight rise; there is no swipe.
/// Every page change fires a soft haptic. A chevron goes back one page.
struct OnboardingView: View {
    let onFinish: () -> Void

    @State private var index = 0
    @State private var answers: [Int: Set<Int>] = [:]
    @State private var name = UserStore.shared.state.displayName
    @State private var weekly = WeeklyGoal.current
    /// When the page last changed: two taps in a row must not skip a page.
    @State private var lastMove = Date.distantPast
    /// The app's icon and name, shown for a moment the first time the app opens.
    @State private var launching = true
    /// When the onboarding and the page on screen began, for the time spent on each.
    @State private var startedAt = Date()
    @State private var pageShownAt = Date()
    @FocusState private var nameFocused: Bool

    private let steps = OnboardingStep.flow

    var body: some View {
        ZStack {
            Color.cream.ignoresSafeArea()
            VStack(spacing: 0) {
                // The offer fills the whole screen, so it has no bar above it.
                if !isOffer {
                    topBar
                }
                ZStack {
                    // Built once the launch screen lifts, so the first page makes its entrance in view.
                    if !launching {
                        page(steps[index])
                            .id(index)
                            // The page that leaves is gone before the next one rises, so two
                            // titles are never read through each other.
                            .transition(.asymmetric(
                                insertion: .opacity.combined(with: .offset(x: 0, y: 14))
                                    .animation(.easeOut(duration: 0.32).delay(0.12)),
                                removal: .opacity.animation(.easeIn(duration: 0.14))
                            ))
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
            if launching {
                LaunchSplash()
                    .transition(.opacity)
                    .zIndex(1)
            }
        }
        .task {
            try? await Task.sleep(nanoseconds: 1_900_000_000)
            withAnimation(.easeInOut(duration: 0.5)) {
                launching = false
            }
            startedAt = Date()
            logPage(previous: nil)
        }
        .onChange(of: index) { old, _ in
            logPage(previous: old)
        }
        .animation(.easeInOut(duration: 0.38), value: index)
        .foregroundStyle(Color.ink)
    }

    private var isOffer: Bool {
        if case .offer = steps[index] { return true }
        return false
    }

    /// The first and the last page stand alone, with no bar.
    private var showsBar: Bool { index > 0 && index < steps.count - 1 }

    private var validName: Bool { !name.trimmingCharacters(in: .whitespaces).isEmpty }

    /// The way back and how far along the member is. The bar keeps its place
    /// on every page, so the pages under it never jump.
    private var topBar: some View {
        HStack(spacing: 8) {
            Button(action: back) {
                Image(systemName: "chevron.backward")
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundStyle(Color.ink)
                    .frame(width: 44, height: 44)
                    .contentShape(Rectangle())
            }
            .accessibilityLabel(tr("Back"))
            OnboardingProgress(fraction: Double(index) / Double(max(steps.count - 1, 1)))
            // As wide as the chevron, so the bar is centred.
            Color.clear.frame(width: 44, height: 44)
        }
        .padding(.horizontal, 6)
        .opacity(showsBar ? 1 : 0)
        .disabled(!showsBar)
        .accessibilityHidden(!showsBar)
    }

    /// False when the page changed a moment ago.
    private func settled() -> Bool {
        let now = Date()
        guard now.timeIntervalSince(lastMove) > 0.4 else { return false }
        lastMove = now
        return true
    }

    private func next() {
        guard settled() else { return }
        Haptics.page()
        save(steps[index])
        if nameFocused {
            // Let the keyboard go first, or the next page is laid out above it and then stretches.
            nameFocused = false
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) { advance() }
        } else {
            advance()
        }
    }

    private func advance() {
        // Counted from the moment the page really changes.
        lastMove = Date()
        if index + 1 < steps.count {
            index += 1
        } else {
            Analytics.track("onboarding_completed", [
                "seconds": Int(Date().timeIntervalSince(startedAt)),
                "pages": steps.count,
                "is_premium": Subscriptions.shared.isPremium,
                "has_account": Backend.shared.hasAccount
            ])
            Analytics.shared.flush()
            // Changing the icon makes iOS show an alert: it comes once the pages are over.
            AppIcon.apply(character: UserDefaults.standard.integer(forKey: "iconCharacter"),
                          background: UserDefaults.standard.integer(forKey: "iconBackground"))
            onFinish()
        }
    }

    /// Records the page now on screen, and how long the one before it stayed.
    private func logPage(previous: Int?) {
        let now = Date()
        var details: [String: Any?] = [
            "step": steps[index].analyticsName,
            "index": index,
            "total": steps.count
        ]
        if let previous {
            details["prev_step"] = steps[previous].analyticsName
            details["prev_index"] = previous
            details["prev_seconds"] = (now.timeIntervalSince(pageShownAt) * 10).rounded() / 10
            details["direction"] = previous < index ? "forward" : "back"
        }
        pageShownAt = now
        Analytics.setScreen("onboarding")
        Analytics.track("onboarding_step", details)
    }

    /// Records an answer, under the question's own name.
    private func logAnswer(_ question: String, _ chosen: [String], extra: [String: Any?] = [:]) {
        var details: [String: Any?] = [
            "question": question,
            "answers": chosen,
            "answer": chosen.joined(separator: ", "),
            "index": index,
            "seconds": (Date().timeIntervalSince(pageShownAt) * 10).rounded() / 10
        ]
        details.merge(extra) { first, _ in first }
        Analytics.track("onboarding_answer", details)
    }

    private func back() {
        guard index > 0, settled() else { return }
        Haptics.page()
        Analytics.track("onboarding_back", ["step": steps[index].analyticsName, "index": index])
        nameFocused = false
        var target = index - 1
        while target > 0, steps[target].isInterlude {
            target -= 1
        }
        index = target
    }

    /// Keep what the member answered on the page they are leaving.
    private func save(_ step: OnboardingStep) {
        switch step {
        case let .choice(key, _, _, options, multiple, noneOption):
            let chosen = (answers[index] ?? []).sorted().compactMap {
                $0 < options.count ? options[$0] : noneOption
            }
            if !chosen.isEmpty {
                UserStore.shared.setOnboarding(key, answers: chosen)
                logAnswer(key, chosen, extra: ["multiple": multiple, "options": options.count])
            }
        case .name:
            if validName {
                UserStore.shared.setName(name)
                Analytics.track("onboarding_name", ["length": name.trimmingCharacters(in: .whitespaces).count])
            }
        case .weeklyGoal:
            UserStore.shared.setOnboarding(WeeklyGoal.question, answers: ["\(weekly)"])
            logAnswer(WeeklyGoal.question, ["\(weekly)"])
        case .language:
            logAnswer("Which language do you want to enrich?", [Translations.language.rawValue],
                      extra: ["device_language": AppLanguage.device.rawValue])
        case .notifications:
            let defaults = UserDefaults.standard
            let perDay = defaults.object(forKey: "remindersPerDay") as? Int ?? 10
            let start = defaults.object(forKey: "reminderStart") as? Int ?? 9 * 60
            let end = defaults.object(forKey: "reminderEnd") as? Int ?? 22 * 60
            logAnswer("Words per day", ["\(perDay)"])
            logAnswer("Reminder hours", [String(format: "%02d:%02d-%02d:%02d", start / 60, start % 60, end / 60, end % 60)])
        case .icon:
            let defaults = UserDefaults.standard
            logAnswer("Icon", ["\(defaults.integer(forKey: "iconCharacter"))-\(defaults.integer(forKey: "iconBackground"))"])
        case .theme:
            logAnswer("Theme", ["\(UserDefaults.standard.integer(forKey: "theme"))"])
        case .widgetColor:
            let color = WidgetSettings.defaults?.integer(forKey: WidgetSettings.colorKey) ?? 0
            let name = WidgetSettings.colors.indices.contains(color) ? WidgetSettings.colors[color].name : "\(color)"
            logAnswer("Widget color", [name])
        default:
            break
        }
    }

    @ViewBuilder
    private func page(_ step: OnboardingStep) -> some View {
        switch step {
        case .welcome:
            WelcomePage(next: next)
        case .language:
            LanguagePage(next: next)
        case let .choice(_, title, subtitle, options, multiple, noneOption):
            ChoicePage(title: title, subtitle: subtitle,
                       options: options + (noneOption.map { [$0] } ?? []), multiple: multiple,
                       exclusiveLast: noneOption != nil, selection: selection(for: index), next: next)
        case let .message(image, title, subtitle, cta):
            OnboardingPage(centered: true, cta: cta, next: next) {
                VStack(spacing: 30) {
                    if let image {
                        FloatingArt(name: image, size: 210)
                    }
                    Speech(title: tr(title), subtitle: tr(subtitle), mascot: image == nil ? 132 : 84)
                }
            }
        case .name:
            OnboardingPage(title: tr("What do you want to be called?"),
                           subtitle: tr("Your first name is all I need."),
                           cta: "Continue", enabled: validName, next: next) {
                TextField(tr("Your name"), text: $name)
                    .font(.serif(22, weight: .medium))
                    .multilineTextAlignment(.center)
                    .textContentType(.givenName)
                    .textInputAutocapitalization(.words)
                    .autocorrectionDisabled()
                    .submitLabel(.done)
                    .focused($nameFocused)
                    .onSubmit {
                        if validName { next() }
                    }
                    .padding(.horizontal, 20)
                    .frame(height: 60)
                    .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Color.white))
                    .overlay(
                        RoundedRectangle(cornerRadius: 20, style: .continuous)
                            .strokeBorder(nameFocused ? Color.brandBlue : Color.line,
                                          lineWidth: nameFocused ? 2 : 1.5)
                    )
                    .animation(.easeOut(duration: 0.2), value: nameFocused)
                    .rise(0.15)
                    .task {
                        // Once the page has settled, so the keyboard does not fight the transition.
                        try? await Task.sleep(nanoseconds: 550_000_000)
                        if !Task.isCancelled { nameFocused = true }
                    }
            }
        case .hello:
            HelloPage(next: next)
        case .weeklyGoal:
            WeeklyGoalPage(weekly: $weekly, next: next)
        case .yearly:
            YearPage(next: next)
        case .daily:
            DailyPage(next: next)
        case .streak:
            StreakPage(next: next)
        case .notifications:
            RemindersPage(next: next)
        case .icon:
            OnboardingPage(title: tr("Which icon style do you like the most?"),
                           subtitle: tr("It's the one you'll see on your Home Screen."),
                           mascot: 60, cta: "Continue", next: next) {
                IconPicker()
                    .rise(0.15)
            }
        case .theme:
            OnboardingPage(title: tr("Which theme would you like to start with?"),
                           subtitle: tr("It colours your words. You can change it later."),
                           mascot: 60, cta: "Continue", next: next) {
                ThemeGrid()
                    .rise(0.15)
            }
        case .loading:
            LoadingPage(next: next)
        case .profile:
            ProfilePage(next: next)
        case .rating:
            RatingPage(next: next)
        case .account:
            AccountPage(next: next)
        case .offer:
            OfferView(onContinue: next, source: "onboarding")
        case .widgets:
            WidgetPage(next: next)
        case .widgetColor:
            OnboardingPage(title: tr("Choose your widget's color"), mascot: 60, cta: "Continue", next: next) {
                VStack(spacing: 28) {
                    WidgetColorPicker()
                    WidgetSteps()
                }
                .rise(0.15)
            }
        case .growth:
            GrowthPage(next: next)
        case .languages:
            LanguagesPage(next: next)
        case .benefits:
            BenefitsPage(next: next)
        case let .manifesto(part):
            ManifestoPage(part: part, next: next)
        case .gift:
            GiftPage(next: next)
        case .reminder:
            ReminderPage(next: next)
        case .splash:
            VStack(spacing: 22) {
                Mascot(size: 112)
                Text(tr("Welcome to Bovary"))
                    .font(.serif(32))
                    .multilineTextAlignment(.center)
                    .rise(0.15)
            }
            .padding(.horizontal, OnboardingLayout.side)
            .task {
                try? await Task.sleep(nanoseconds: 1_500_000_000)
                if !Task.isCancelled { next() }
            }
        }
    }

    private func selection(for step: Int) -> Binding<Set<Int>> {
        Binding(
            get: { answers[step] ?? [] },
            set: { answers[step] = $0 }
        )
    }
}

// MARK: - Pages

/// What the app opens on, the very first time: its icon, then its name.
private struct LaunchSplash: View {
    var body: some View {
        ZStack {
            Color.cream.ignoresSafeArea()
            VStack(spacing: 22) {
                IconTile(character: 0, background: 0)
                    .frame(width: 132, height: 132)
                    .shadow(color: Color.brandBlue.opacity(0.3), radius: 24, y: 14)
                    .modifier(Pop(delay: 0.15))
                Text(verbatim: "Bovary")
                    .font(.serif(44))
                    .foregroundStyle(Color.ink)
                    .rise(0.55)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Bovary")
    }
}

/// A question and its answers. An answer is always needed, and it is always
/// confirmed with the button.
private struct ChoicePage: View {
    let title: String
    let subtitle: String?
    let options: [String]
    let multiple: Bool
    /// The last option means "none of the above": choosing it clears the others.
    let exclusiveLast: Bool
    @Binding var selection: Set<Int>
    let next: () -> Void

    var body: some View {
        OnboardingPage(title: tr(title), subtitle: subtitle.map { tr($0) }, mascot: 64,
                       cta: "Continue", enabled: !selection.isEmpty, next: next) {
            VStack(spacing: 10) {
                ForEach(options.indices, id: \.self) { index in
                    row(index)
                        .rise(0.14 + Double(index) * 0.05)
                }
            }
        }
    }

    private func row(_ index: Int) -> some View {
        let on = selection.contains(index)
        return Button {
            Haptics.select()
            let none = exclusiveLast ? options.count - 1 : -1
            withAnimation(.spring(response: 0.3, dampingFraction: 0.8)) {
                if !multiple || index == none {
                    selection = on && multiple ? [] : [index]
                } else {
                    selection.remove(none)
                    if on {
                        selection.remove(index)
                    } else {
                        selection.insert(index)
                    }
                }
            }
        } label: {
            ChoicePill(text: tr(options[index]), hint: OnboardingStep.hints[options[index]].map { tr($0) },
                       fill: on ? Color.blueTint : Color.white,
                       stroke: on ? Color.brandBlue : Color.line, strokeWidth: on ? 2 : 1.5) {
                ChoiceMark(on: on, multiple: multiple)
            }
        }
        .buttonStyle(PressStyle())
        .accessibilityAddTraits(on ? .isSelected : [])
    }
}

/// Offers to keep progress under an account, and always lets the member go on without one.
private struct AccountPage: View {
    let next: () -> Void
    @State private var failed = false
    @State private var busy = false

    private func signIn(_ provider: Backend.Provider) {
        Haptics.tap()
        guard !busy else { return }
        busy = true
        Task { @MainActor in
            do {
                try await Backend.shared.signIn(with: provider)
                busy = false
                next()
            } catch {
                busy = false
                failed = !Backend.isCancellation(error)
            }
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            Spacer(minLength: 12)
            Speech(title: tr("Save your progress"),
                   subtitle: tr("Keep your words, streak and favorites safe, and find them on all your devices."),
                   mascot: 112)
            Spacer(minLength: 12)
            // The three choices share one width, one height and one text size,
            // and each logo sits in a slot of the same width.
            VStack(spacing: 10) {
                provider(.apple, title: "Continue with Apple", dark: true) {
                    Image(systemName: "apple.logo")
                        .font(.system(size: 20, weight: .medium))
                        // The glyph sits low in its box: lifted to look centred on the text.
                        .offset(y: -1.5)
                }
                .rise(0.2)
                provider(.google, title: "Continue with Google", dark: false) {
                    Image("google_g")
                        .resizable()
                        .scaledToFit()
                        .frame(width: 20, height: 20)
                }
                .rise(0.27)
                Button {
                    Analytics.track("account_skipped", ["screen": "onboarding"])
                    next()
                } label: {
                    Text(tr("Continue without an account"))
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundStyle(Color.muted)
                        .frame(maxWidth: .infinity)
                        .frame(height: 48)
                        .contentShape(Rectangle())
                }
                .rise(0.34)
            }
        }
        .padding(.horizontal, OnboardingLayout.side)
        .padding(.bottom, OnboardingLayout.bottom)
        .disabled(busy)
        .opacity(busy ? 0.6 : 1)
        .animation(.easeOut(duration: 0.2), value: busy)
        .alert(tr("Sign-in failed. Please try again."), isPresented: $failed) {
            Button(tr("Continue without an account")) { next() }
            Button(tr("Cancel"), role: .cancel) {}
        } message: {
            Text(tr("Your progress is still saved on this device."))
        }
    }

    private func provider<Logo: View>(_ provider: Backend.Provider, title: String, dark: Bool,
                                      @ViewBuilder logo: () -> Logo) -> some View {
        Button {
            signIn(provider)
        } label: {
            HStack(spacing: 10) {
                logo()
                    .frame(width: 24, height: 24)
                    .accessibilityHidden(true)
                Text(tr(title))
                    .font(.system(size: 17, weight: .semibold))
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            .foregroundStyle(dark ? Color.white : Color.ink)
            .frame(maxWidth: .infinity)
            .frame(height: 60)
            .background(Capsule().fill(dark ? Color.ink : Color.white))
            .overlay(Capsule().strokeBorder(dark ? Color.clear : Color.line, lineWidth: 1.5))
            .contentShape(Capsule())
        }
        .buttonStyle(PressStyle())
    }
}

/// Asks for an App Store rating. The button opens Apple's own rating prompt,
/// which iOS may decide not to show; either way the flow moves on.
private struct RatingPage: View {
    let next: () -> Void
    @Environment(\.requestReview) private var requestReview
    @Environment(\.scenePhase) private var scenePhase
    @State private var asked = false
    /// Apple's prompt takes the app out of the foreground while it is up.
    @State private var promptUp = false
    @State private var moved = false

    private let proof = SocialProof.current
    private let gold = Color(hex: 0xF2B01E)

    var body: some View {
        VStack(spacing: 0) {
            GeometryReader { proxy in
            ScrollView {
                VStack(spacing: 0) {
                    HStack(spacing: 6) {
                        ForEach(0..<5, id: \.self) { star in
                            Image(systemName: "star.fill")
                                .font(.system(size: 24))
                                .foregroundStyle(gold)
                                .modifier(Pop(delay: Double(star) * 0.09))
                        }
                    }
                    .accessibilityLabel(tr("Five stars"))
                    Image("mascot_rate")
                        .resizable()
                        .scaledToFit()
                        .frame(width: 210, height: 210)
                        .modifier(Pop(delay: 0.45))
                    Text(tr("One tap. Two seconds. It means the world."))
                        .font(.serif(28))
                        .multilineTextAlignment(.center)
                        .padding(.top, 6)
                        .rise(0.55)
                    Text(tr("We're a small team up against big apps. Your rating helps more than you know."))
                        .font(.system(size: 16))
                        .multilineTextAlignment(.center)
                        .padding(.top, 10)
                        .rise(0.65)
                    if let proof {
                        HStack(spacing: 12) {
                            Image(systemName: "laurel.leading")
                                .font(.system(size: 46))
                                .foregroundStyle(gold)
                            VStack(spacing: 2) {
                                Text(proof.rating).font(.serif(34))
                                HStack(spacing: 2) {
                                    ForEach(0..<5, id: \.self) { _ in
                                        Image(systemName: "star.fill")
                                            .font(.system(size: 11))
                                            .foregroundStyle(gold)
                                    }
                                }
                                Text(tr("average rating"))
                                    .font(.system(size: 12))
                                    .foregroundStyle(Color.muted)
                            }
                            VStack(spacing: 6) {
                                HStack(spacing: -10) {
                                    IconTile(character: 2, background: 2).frame(width: 36, height: 36)
                                    IconTile(character: 3, background: 3).frame(width: 36, height: 36)
                                    IconTile(character: 6, background: 7).frame(width: 36, height: 36)
                                }
                                Text(tr("%@ users", tr(proof.users)))
                                    .font(.system(size: 14, weight: .semibold))
                            }
                            Image(systemName: "laurel.trailing")
                                .font(.system(size: 46))
                                .foregroundStyle(gold)
                        }
                        .padding(.top, 22)
                        .rise(0.75)

                        Text(tr("What our users are saying"))
                            .font(.system(size: 16, weight: .semibold))
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(.top, 26)
                            .rise(0.85)
                        ForEach(Array(proof.reviews.enumerated()), id: \.element.id) { item in
                            VStack(alignment: .leading, spacing: 8) {
                                Text(tr(item.element.title))
                                    .font(.system(size: 16, weight: .semibold))
                                Text(tr(item.element.text))
                                    .font(.system(size: 15))
                                HStack(spacing: 6) {
                                    Text(tr(item.element.author))
                                        .font(.system(size: 14, weight: .medium))
                                    HStack(spacing: 1) {
                                        ForEach(0..<5, id: \.self) { _ in
                                            Image(systemName: "star.fill")
                                                .font(.system(size: 9))
                                                .foregroundStyle(gold)
                                        }
                                    }
                                    Spacer()
                                    Text(tr(item.element.date))
                                        .font(.system(size: 12))
                                        .foregroundStyle(Color.muted)
                                }
                            }
                            .padding(16)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .card()
                            .padding(.top, 10)
                            .rise(0.95 + Double(item.offset) * 0.1)
                        }
                    }
                }
                .padding(.top, OnboardingLayout.top)
                .padding(.bottom, OnboardingLayout.gap)
                // With no reviews to show, the short page sits in the middle.
                .frame(maxWidth: .infinity, minHeight: proof == nil ? proxy.size.height : nil)
            }
            .scrollIndicators(.hidden)
            .scrollBounceBehavior(.basedOnSize)
            }
            PrimaryButton(title: "Yes, I'll help!", enabled: !asked, haptic: false) {
                Haptics.tap()
                asked = true
                Analytics.track("rating_prompt_requested", ["screen": "onboarding"])
                requestReview()
            }
            .padding(.top, 8)
        }
        .padding(.horizontal, OnboardingLayout.side)
        .padding(.bottom, OnboardingLayout.bottom)
        // The prompt comes on this page, at the tap. The flow moves on when it
        // is answered or declined.
        .onChange(of: scenePhase) { _, phase in
            guard asked else { return }
            if phase != .active {
                promptUp = true
            } else if promptUp {
                moveOn()
            }
        }
        .task(id: asked) {
            // iOS decides whether to show the prompt at all: with none after
            // a moment, the flow goes on by itself.
            guard asked, (try? await Task.sleep(nanoseconds: 2_200_000_000)) != nil else { return }
            if !promptUp { moveOn() }
        }
    }

    private func moveOn() {
        guard !moved else { return }
        moved = true
        // Whether iOS showed its prompt: the app leaves the foreground while it is up.
        Analytics.track("rating_prompt_result", ["shown": promptUp])
        next()
    }
}

/// The streak page plays itself: the flame, the title and the week arrive one
/// after the other, then the first day unlocks and the flame catches. Only then
/// does "Tap to continue" appear; there is no button.
private struct StreakPage: View {
    let next: () -> Void
    @State private var phase = 0

    private var finished: Bool { phase >= 5 }

    var body: some View {
        VStack(spacing: 0) {
            Spacer(minLength: 12)
            VStack(spacing: 28) {
                FlameView(day: 1, lit: phase >= 4)
                    .frame(width: 200, height: 200)
                    .reveal(phase >= 1)
                Text(tr("Create a consistent daily learning routine"))
                    .font(.serif(28))
                    .multilineTextAlignment(.center)
                    .reveal(phase >= 2)
                VStack(spacing: 12) {
                    WeekRow(items: phase >= 4 ? WeekRow.firstDay : WeekRow.notStarted)
                    Text(tr("Build a streak, one day at a time")).font(.system(size: 14))
                }
                .padding(14)
                .card()
                .reveal(phase >= 3)
            }
            Spacer(minLength: 12)
            TapToContinue(shown: finished, action: next)
        }
        .padding(.horizontal, OnboardingLayout.side)
        .padding(.bottom, OnboardingLayout.bottom)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .contentShape(Rectangle())
        .onTapGesture {
            if finished { next() }
        }
        .task {
            for (step, delay) in [0.2, 0.6, 0.6, 0.9, 1.1].enumerated() {
                do {
                    try await Task.sleep(nanoseconds: UInt64(delay * 1_000_000_000))
                } catch {
                    return
                }
                withAnimation(.spring(response: 0.5, dampingFraction: 0.8)) {
                    phase = step + 1
                }
                if step + 1 == 4 {
                    Haptics.success()
                } else {
                    Haptics.tap()
                }
            }
        }
    }
}
