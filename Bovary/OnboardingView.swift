import SwiftUI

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
    case message(title: String, subtitle: String, cta: String)
    case name
    /// Bovary speaks, line by line, typed as she talks (TalkPage). `key` names
    /// the page in the analytics; the lines and the button are translation keys.
    case talk(key: String, lines: [String], cta: String, pose: String)
    /// The wall of words: the secrets of the language, every day.
    case secrets
    /// All the richness of the language, in the pocket.
    case pocket
    /// Why Bovary exists, in five quotations on black.
    case why
    /// The great speeches, then the famous quotations explained.
    case speeches
    case quotations
    /// How many books a year, on a slider.
    case books
    /// The word test played with cards, its result, then a lesson to try on a word not known.
    case wordTest
    case testResult
    /// Where the score puts the member among Bovary's readers.
    case ranking
    case lessonIntro
    case lessonDemo
    /// A quick lesson on an expression of the language, after the one on a word.
    case expressionDemo
    /// Made by language lovers, for language lovers, with the rating prompt.
    case madeBy
    /// Bovary introduces herself, by the member's name.
    case hello
    /// What the member will learn: words, then great speeches.
    case learnWords
    case learnSpeeches
    /// "We'll help you", after the question on where words are missing.
    case help
    /// Reading books without the dictionary, after "We'll help you".
    case dictionary
    /// Duels: challenge friends to see who masters the language best.
    case friends
    /// How many words a week, from 10 to 50, on a slider.
    case weeklyGoal
    case yearly
    /// The word of the day, card by card: the word, its story, a quotation, its use.
    case daily
    case streak
    case notifications
    case icon
    case theme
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
    /// The end: thanks and what Bovary teaches, the gift of the free trial,
    /// then the offer, and the lower price on the way out (TrialFlow).
    case trial
    case splash
    case loading
    case profile
    case account

    static func single(_ title: String, _ options: [String], subtitle: String? = nil) -> OnboardingStep {
        .choice(key: title, title: title, subtitle: subtitle, options: options, multiple: false, noneOption: nil)
    }

    /// A question shown under a new title, its answers still saved under the old one.
    static func ask(_ key: String, _ title: String, _ options: [String], subtitle: String? = nil,
                    multiple: Bool = false) -> OnboardingStep {
        .choice(key: key, title: title, subtitle: subtitle, options: options, multiple: multiple, noneOption: nil)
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

    /// The drawing of Bovary and the handwritten word on each page where she only talks.
    static let messageLook: [String: (pose: String, accent: String)] = [
        "You've come to the right place.": ("zen", "Welcome!"),
        "Let's fill your shelves.": ("explore", "Next up"),
        "Let's see where you stand.": ("cheer", "Quick test")
    ]

    /// The page's name in the analytics: the question for a question, the title for a message.
    var analyticsName: String {
        switch self {
        case .welcome: return "welcome"
        case .language: return "language"
        case let .choice(key, _, _, _, _, _): return key
        case let .message(title, _, _): return title
        case .name: return "name"
        case let .talk(key, _, _, _): return "talk_\(key)"
        case .secrets: return "secrets"
        case .pocket: return "pocket"
        case .why: return "why_bovary"
        case .speeches: return "speeches"
        case .quotations: return "quotations"
        case .books: return "books"
        case .wordTest: return "word_test"
        case .testResult: return "test_result"
        case .ranking: return "test_ranking"
        case .lessonIntro: return "lesson_intro"
        case .lessonDemo: return "lesson_demo"
        case .expressionDemo: return "expression_demo"
        case .madeBy: return "made_by"
        case .hello: return "hello"
        case .learnWords: return "learn_words"
        case .learnSpeeches: return "learn_speeches"
        case .help: return "help"
        case .dictionary: return "dictionary"
        case .friends: return "friends"
        case .weeklyGoal: return "weekly_goal"
        case .yearly: return "yearly"
        case .daily: return "daily"
        case .streak: return "streak"
        case .notifications: return "notifications"
        case .icon: return "icon"
        case .theme: return "theme"
        case .widgets: return "widgets"
        case .widgetColor: return "widget_color"
        case .growth: return "growth"
        case .languages: return "languages"
        case .benefits: return "benefits"
        case let .manifesto(part): return "manifesto_\(part + 1)"
        case .trial: return "trial"
        case .splash: return "splash"
        case .loading: return "loading"
        case .profile: return "profile"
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
        .talk(key: "hello",
              lines: ["Hi, I'm Bovary!",
                      "I'm the heroine of one of the great novels of French literature.",
                      "And every day, I'll help you discover words, speeches and the history of your language."],
              cta: "Hi Bovary!", pose: "wave"),
        .secrets,
        .pocket,
        .why,
        .speeches,
        .quotations,
        .talk(key: "questions",
              lines: ["I'm going to ask you a few questions, so you get the best possible experience on Bovary."],
              cta: "Let's go", pose: "think"),
        .single("How old are you?", ["13 to 17", "18 to 24", "25 to 34", "35 to 44", "45 to 54", "55+"],
                subtitle: "So I pick words that speak to you."),
        .ask("Which option represents you best?", "Which of these describes you best?",
             ["Female", "Male", "Other", "Prefer not to say"]),
        // Where the member heard of Bovary: the split of the installs by channel (see AcquisitionSource).
        .single(AcquisitionSource.question, AcquisitionSource.options, subtitle: AcquisitionSource.subtitle),
        .name,
        .ask("What's your vocabulary level?", "How would you rate your vocabulary?",
             ["Beginner", "Intermediate", "Advanced"], subtitle: "Be honest, it stays between us."),
        .ask("Do you often encounter words you don't know?", "How often do you meet words you don't know?",
             ["Daily", "Occasionally", "Never"]),
        .ask("How would you describe your vocabulary?", "Which sounds most like you?",
             ["Struggle to find the right words", "Get by but want to improve", "Comfortable in most situations"]),
        .ask("Where does your vocabulary feel weakest?", "When do you most miss the right word?",
             ["At work", "In social conversations", "I always feel confident", "When reading", "When writing"],
             subtitle: "Several answers are fine.", multiple: true),
        .help,
        .dictionary,
        // The names of real topics: the feed starts with the ones chosen here.
        .ask("Which topics are you interested in?", "What would you like to explore?",
             ["Emotions", "Literature", "Nature", "Science", "Travel", "Business", "Society"],
             subtitle: "Pick as many as you like.", multiple: true),
        .multi("What drives your curiosity?",
               ["Breaking out of my bubble", "Knowing more than others", "I'm a lifelong learner"]),
        .books,
        .talk(key: "test",
              lines: ["Now, let's see where you stand in vocabulary.",
                      "Fifteen words. Just tell me, honestly, which ones you know."],
              cta: "Start the test", pose: "peek"),
        .wordTest,
        .testResult,
        .ranking,
        .lessonIntro,
        .lessonDemo,
        .talk(key: "expressions",
              lines: ["I also teach you the meaning of the expressions of your language.",
                      "Ones you've surely heard, without always knowing where they come from."],
              cta: "Show me", pose: "explore"),
        .expressionDemo,
        .friends,
        .talk(key: "program",
              lines: ["That's how you'll learn from now on.", "Before we finish, let's build your program."],
              cta: "Build my program", pose: "cheer"),
        .weeklyGoal,
        .yearly,
        .streak,
        .ask("What would help you keep it up?", "What would help you stick with it?",
             ["Getting regular reminders", "Tracking my progress", "A home/lock screen widget",
              "Personalized quizzes and games"], subtitle: "Several answers are fine.", multiple: true),
        .widgets,
        .widgetColor,
        .notifications,
        .madeBy,
        .loading,
        .profile,
        .growth,
        .languages,
        .account,
        .trial,
        .splash
    ]
}

/// Runs the flow. Pages cross-fade with a slight rise; there is no swipe.
/// Every page change fires a soft haptic. A chevron goes back one page.
struct OnboardingView: View {
    let onFinish: () -> Void

    /// CI screenshots open a given page: -onboardingStep 12.
    @State private var index = min(max(UserDefaults.standard.integer(forKey: "onboardingStep"), 0),
                                    OnboardingStep.flow.count - 1)
    @State private var answers: [Int: Set<Int>] = [:]
    @State private var name = UserStore.shared.state.displayName
    @State private var weekly = WeeklyGoal.current
    /// When the page last changed: two taps in a row must not skip a page.
    @State private var lastMove = Date.distantPast
    /// Which way the last move went: pages glide in from that side.
    @State private var forward = true
    /// True while the launch splash (SplashView, drawn by RootView) is on screen:
    /// the first page waits for it to lift, so it makes its entrance in view.
    @State private var launching = true
    /// When the onboarding and the page on screen began, for the time spent on each.
    @State private var startedAt = Date()
    @State private var pageShownAt = Date()
    @FocusState private var nameFocused: Bool
    /// The log-in sheet, opened from the first page by someone who already has an account.
    @State private var loggingIn = false

    private let steps = OnboardingStep.flow

    var body: some View {
        ZStack {
            (isDark ? Color.black : Color.cream)
                .ignoresSafeArea()
                .animation(.easeInOut(duration: 0.35), value: isDark)
            VStack(spacing: 0) {
                // The offer fills the whole screen, so it has no bar above it.
                if !isOffer {
                    // Above the page: a sky or a picture may run up behind it.
                    topBar
                        .zIndex(1)
                }
                ZStack {
                    // Built once the launch screen lifts, so the first page makes its entrance in view.
                    if !launching {
                        page(steps[index])
                            .id(index)
                            // The page that leaves is gone before the next one rises, so two
                            // titles are never read through each other.
                            .transition(.asymmetric(
                                insertion: .opacity.combined(with: .offset(x: forward ? 48 : -48))
                                    .animation(.spring(response: 0.42, dampingFraction: 0.9).delay(0.1)),
                                removal: .opacity.combined(with: .offset(x: forward ? -32 : 32))
                                    .animation(.easeIn(duration: 0.18))
                            ))
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
        .task {
            // The app's splash covers the first moments: the first page rises
            // as it fades, so there is one splash, not two.
            try? await Task.sleep(nanoseconds: 1_350_000_000)
            withAnimation(.easeInOut(duration: 0.4)) {
                launching = false
            }
            startedAt = Date()
            logPage(previous: nil)
            // The pictures of the wall of words and of the first lessons of the
            // feed are fetched now, so none is waited for later.
            for lesson in LearnWordsPage.picks + LessonCatalog.today().prefix(4) {
                LessonPictures.prepare(lesson)
                Task { _ = await LessonPictures.load(lesson.cover) }
            }
        }
        .onChange(of: index) { old, _ in
            logPage(previous: old)
        }
        .animation(.easeInOut(duration: 0.38), value: index)
        .foregroundStyle(Color.ink)
        .sheet(isPresented: $loggingIn) {
            LoginSheet { returning in
                loggingIn = false
                // An account that went through the onboarding before goes
                // straight to the app; a new one carries on from the start.
                if returning {
                    Analytics.track("onboarding_skipped_login", ["index": index])
                    Analytics.shared.flush()
                    onFinish()
                } else {
                    next()
                }
            }
            .presentationDetents([.medium])
            .presentationDragIndicator(.visible)
        }
    }

    /// The quotations of the manifesto are read on black, the bar in white above them.
    private var isDark: Bool {
        if case .why = steps[index] { return true }
        return false
    }

    private var isOffer: Bool {
        if case .trial = steps[index] { return true }
        return false
    }

    /// The first and the last page stand alone, with no bar.
    private var showsBar: Bool { index > 0 && index < steps.count - 1 }

    private var validName: Bool { !name.trimmingCharacters(in: .whitespaces).isEmpty }

    /// The way back and how far along the member is. The bar keeps its place
    /// on every page, so the pages under it never jump.
    private var topBar: some View {
        HStack(spacing: 10) {
            // The way back, one page at a time.
            Button(action: back) {
                Image(systemName: "chevron.backward")
                    .font(.system(size: 19, weight: .bold))
                    .foregroundStyle(isDark ? Color.white : Color.ink)
                    .frame(width: 44, height: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(PressStyle())
            .padding(.leading, -12)
            .accessibilityLabel(tr("Back"))
            OnboardingProgress(fraction: Double(index) / Double(max(steps.count - 1, 1)), dark: isDark)
        }
        .frame(height: 44)
        .padding(.horizontal, OnboardingLayout.side)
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

    /// No page is skipped any more: the trial pages decide for themselves
    /// what can be promised (TrialFlow).
    /// Pages with nothing to show in this language: the expression demo, and
    /// Bovary's line announcing it, when no expression is bundled.
    private func skipped(_ step: OnboardingStep) -> Bool {
        switch step {
        case .expressionDemo: return DemoExpression.current == nil
        case let .talk(key, _, _, _) where key == "expressions": return DemoExpression.current == nil
        default: return false
        }
    }

    private func advance() {
        // Counted from the moment the page really changes.
        lastMove = Date()
        forward = true
        var target = index + 1
        while target < steps.count - 1, skipped(steps[target]) {
            target += 1
        }
        if target < steps.count {
            index = target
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
        forward = false
        var target = index - 1
        while target > 0, steps[target].isInterlude || skipped(steps[target]) {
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
                if key == AcquisitionSource.question, let answer = chosen.first {
                    AcquisitionSource.record(answer)
                    // Asked here, once the member has told where they come from: Meta can then
                    // credit the ad that brought them.
                    MetaAds.requestTracking()
                }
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
            WelcomePage(next: next, login: { loggingIn = true })
        case .language:
            LanguagePage(next: next)
        case let .choice(_, title, subtitle, options, multiple, noneOption):
            ChoicePage(title: title, subtitle: subtitle, art: nil,
                       options: options + (noneOption.map { [$0] } ?? []), multiple: multiple,
                       exclusiveLast: noneOption != nil, selection: selection(for: index), next: next)
        case let .message(title, subtitle, cta):
            let look = OnboardingStep.messageLook[title] ?? (pose: "zen", accent: "Welcome!")
            MessagePage(pose: look.pose, accent: tr(look.accent), title: tr(title), subtitle: tr(subtitle),
                        cta: cta, next: next)
        case .name:
            OnboardingPage(title: tr("What do you want to be called?"),
                           subtitle: tr("Your first name is all I need."),
                           cta: "Continue", enabled: validName, next: next) {
                VStack(alignment: .leading, spacing: 8) {
                Text(tr("Your name"))
                    .font(.figtree(14, .bold))
                    .foregroundStyle(Color.deepTeal)
                TextField(tr("Your name"), text: $name)
                    .font(.figtree(20, .medium))
                    .multilineTextAlignment(.leading)
                    .textContentType(.givenName)
                    .textInputAutocapitalization(.words)
                    .autocorrectionDisabled()
                    .submitLabel(.done)
                    .focused($nameFocused)
                    .onSubmit {
                        if validName { next() }
                    }
                    .padding(.horizontal, 18)
                    .frame(height: 58)
                    .background(RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .fill(nameFocused ? Color.blueTint : Color.mist))
                    .overlay(
                        RoundedRectangle(cornerRadius: 16, style: .continuous)
                            .strokeBorder(nameFocused ? Color.brandBlue : Color.clear, lineWidth: 2)
                    )
                    .animation(.easeOut(duration: 0.2), value: nameFocused)
                MascotDisc(pose: "peek", size: 170)
                    .frame(maxWidth: .infinity)
                    .padding(.top, 40)
                }
                .padding(.top, 6)
                .rise(0.15)
                    .task {
                        // Once the page has settled, so the keyboard does not fight the transition.
                        try? await Task.sleep(nanoseconds: 550_000_000)
                        if !Task.isCancelled { nameFocused = true }
                    }
            }
        case let .talk(_, lines, cta, pose):
            TalkPage(lines: lines.map { tr($0) }, cta: cta, pose: pose, next: next)
        case .secrets:
            SecretsPage(next: next)
        case .pocket:
            ScenePage(scene: "scene_armchair", tag: tr("Made for language lovers"),
                      title: tr("Bovary is all the richness of your language, in your pocket"),
                      subtitle: tr("We created it for those who love their language."), next: next)
        case .why:
            WhyBovaryPage(next: next)
        case .speeches:
            SpeechesPage(next: next)
        case .quotations:
            QuotationsPage(next: next)
        case .books:
            BooksPage(next: next)
        case .wordTest:
            WordTestPage(next: next)
        case .testResult:
            WordTestResultPage(next: next)
        case .ranking:
            WordTestRankingPage(next: next)
        case .lessonIntro:
            LessonIntroPage(next: next)
        case .lessonDemo:
            LessonDemoPage(next: next)
        case .expressionDemo:
            ExpressionDemoPage(next: next)
        case .madeBy:
            MadeByPage(next: next)
        case .hello:
            HelloPage(next: next)
        case .learnWords:
            LearnWordsPage(next: next)
        case .learnSpeeches:
            LearnSpeechesPage(next: next)
        case .help:
            StoryPage(art: "art_lectern", tag: tr("We'll help you"),
                      title: tr("Bovary will help you never search for your words again, and impress the people you talk to."),
                      next: next)
        case .dictionary:
            DictionaryPage(next: next)
        case .friends:
            FriendsDuelPage(next: next)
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
                OnboardingThemeCards()
            }
        case .loading:
            LoadingPage(next: next)
        case .profile:
            ProfilePage(next: next)
        case .account:
            AccountPage(next: next)
        case .widgets:
            WidgetPage(next: next)
        case .widgetColor:
            OnboardingPage(title: tr("Choose your widget's color"), cta: "Continue", next: next) {
                OnboardingWidgetColor()
                    .padding(.top, 12)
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
        case .trial:
            TrialFlow(onFinish: next)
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

/// A question and its answers. An answer is always needed, and it is always
/// confirmed with the button. Since 1.0.2 some questions take a layout of
/// their own: a grid of chips for where the member heard of Bovary, picture
/// tiles for the topics, and word cards for the test.
private struct ChoicePage: View {
    let title: String
    let subtitle: String?
    /// An illustration in Bovary's place, or nil for Bovary.
    let art: String?
    let options: [String]
    let multiple: Bool
    /// The last option means "none of the above": choosing it clears the others.
    let exclusiveLast: Bool
    @Binding var selection: Set<Int>
    let next: () -> Void

    /// Bovary peeks in on these questions.
    private static let peeking: Set<String> = [
        "How old are you?", "How would you rate your vocabulary?"
    ]

    /// The question on gender: two portraits side by side, the other answers under them.
    static let genderTitle = "Which of these describes you best?"

    /// The picture of each topic offered.
    private static let topicImages: [String: String] = [
        "Emotions": "iso_emotions", "Literature": "iso_literature", "Nature": "iso_nature",
        "Science": "iso_science", "Travel": "iso_travel", "Business": "iso_business",
        "Society": "iso_society"
    ]

    private var isTest: Bool { exclusiveLast }
    private var isSource: Bool { title == AcquisitionSource.question }
    private var isGender: Bool { title == Self.genderTitle && options.count == 4 }
    private var isTopics: Bool { options.allSatisfy { Self.topicImages[$0] != nil } }

    private let columns = [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)]

    var body: some View {
        if isTest {
            testPage
        } else {
            OnboardingPage(title: tr(title), subtitle: subtitle.map { tr($0) }, mascot: 64, art: art,
                           accent: isTopics ? tr("Let's fill your shelves") : nil,
                           peek: Self.peeking.contains(title),
                           cta: "Continue", enabled: !selection.isEmpty, next: next) {
                if isSource {
                    sourceGrid
                } else if isGender {
                    genderLayout
                } else if isTopics {
                    topicGrid
                } else {
                    VStack(spacing: 10) {
                        ForEach(options.indices, id: \.self) { index in
                            row(index)
                                .rise(0.14 + Double(index) * 0.05)
                        }
                    }
                }
            }
        }
    }

    private func toggle(_ index: Int) {
        Haptics.select()
        let on = selection.contains(index)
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
    }

    private func row(_ index: Int) -> some View {
        let on = selection.contains(index)
        return Button {
            toggle(index)
        } label: {
            ChoicePill(text: tr(options[index]), hint: OnboardingStep.hints[options[index]].map { tr($0) },
                       // Emojis belong to the source chips only, never to a question's rows.
                       emoji: nil,
                       fill: on ? Color.blueTint : Color.mist,
                       stroke: on ? Color.brandBlue : Color.clear) {
                ChoiceMark(on: on, multiple: multiple)
            }
        }
        .buttonStyle(PressStyle())
        .accessibilityAddTraits(on ? .isSelected : [])
    }

    /// Where the member heard of Bovary: three by three, each answer a coloured
    /// icon tile centred over its name.
    private var sourceGrid: some View {
        LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: 3), spacing: 10) {
            ForEach(options.indices, id: \.self) { index in
                sourceTile(index)
                    .rise(0.12 + Double(index) * 0.03)
            }
        }
        .padding(.top, 4)
    }

    private func sourceTile(_ index: Int) -> some View {
        let on = selection.contains(index)
        let look = SourceLook.of(options[index])
        return Button {
            toggle(index)
        } label: {
            VStack(spacing: 8) {
                ZStack {
                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                        .fill(look.fill)
                    if let letter = look.letter {
                        Text(verbatim: letter)
                            .font(.system(size: 26, weight: .heavy, design: .rounded))
                            .foregroundStyle(look.ink)
                    } else {
                        Image(systemName: look.symbol)
                            .font(.system(size: 22, weight: .bold))
                            .foregroundStyle(look.ink)
                    }
                }
                .frame(width: 50, height: 50)
                .shadow(color: Color.black.opacity(0.08), radius: 4, y: 2)
                Text(tr(options[index]))
                    .font(.figtree(13, .semibold))
                    .foregroundStyle(on ? Color.deepTeal : Color.ink)
                    .multilineTextAlignment(.center)
                    .lineLimit(2)
                    .minimumScaleFactor(0.8)
                    .frame(height: 34, alignment: .top)
            }
            .padding(.top, 14)
            .padding(.bottom, 6)
            .padding(.horizontal, 6)
            .frame(maxWidth: .infinity)
            .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(on ? Color.blueTint : Color.mist))
            .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous)
                .strokeBorder(on ? Color.brandBlue : Color.clear, lineWidth: 2))
            .overlay(alignment: .topTrailing) {
                if on {
                    Image(systemName: "checkmark")
                        .font(.system(size: 10, weight: .heavy))
                        .foregroundStyle(.white)
                        .frame(width: 20, height: 20)
                        .background(Circle().fill(Color.brandBlue))
                        .padding(6)
                        .transition(.scale.combined(with: .opacity))
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(PressStyle())
        .accessibilityAddTraits(on ? .isSelected : [])
    }

    /// Two portraits side by side for the first two answers, the others as rows under them.
    private var genderLayout: some View {
        VStack(spacing: 12) {
            HStack(spacing: 12) {
                genderCard(0, art: "char_sand")
                genderCard(1, art: "char_flaubert")
            }
            .rise(0.14)
            ForEach(2..<options.count, id: \.self) { index in
                genderRow(index)
                    .rise(0.22 + Double(index) * 0.05)
            }
        }
    }

    private func genderRow(_ index: Int) -> some View {
        let on = selection.contains(index)
        return Button {
            toggle(index)
        } label: {
            HStack {
                Text(tr(options[index]))
                    .font(.figtree(17, .semibold))
                Spacer(minLength: 0)
                ChoiceMark(on: on, multiple: false)
            }
            .foregroundStyle(Color.ink)
            .padding(.horizontal, 18)
            .frame(height: 58)
            .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(on ? Color.blueTint : Color.mist))
            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous)
                .strokeBorder(on ? Color.brandBlue : Color.clear, lineWidth: 2))
            .contentShape(Rectangle())
        }
        .buttonStyle(PressStyle())
        .accessibilityAddTraits(on ? .isSelected : [])
    }

    private func genderCard(_ index: Int, art: String) -> some View {
        let on = selection.contains(index)
        return Button {
            toggle(index)
        } label: {
            VStack(spacing: 0) {
                Image(art)
                    .resizable()
                    .scaledToFit()
                    .padding(.horizontal, 14)
                    .padding(.top, 16)
                    .frame(height: 150)
                    .accessibilityHidden(true)
                HStack(spacing: 8) {
                    Text(tr(options[index]))
                        .font(.figtree(17, .bold))
                    ChoiceMark(on: on, multiple: false)
                }
                .foregroundStyle(Color.ink)
                .frame(maxWidth: .infinity)
                .frame(height: 52)
                .background(on ? Color.brandBlue.opacity(0.12) : Color.white.opacity(0.6))
            }
            .frame(maxWidth: .infinity)
            .background(on ? Color.blueTint : Color.mist)
            .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous)
                .strokeBorder(on ? Color.brandBlue : Color.clear, lineWidth: 2.5))
            .scaleEffect(on ? 1.02 : 1)
            .contentShape(Rectangle())
        }
        .buttonStyle(PressStyle())
        .accessibilityAddTraits(on ? .isSelected : [])
    }

    /// The topics: a picture and a name, two by two, with a tick in the corner once chosen.
    private var topicGrid: some View {
        LazyVGrid(columns: columns, spacing: 12) {
            ForEach(options.indices, id: \.self) { index in
                topicTile(index)
                    .rise(0.14 + Double(index) * 0.04)
            }
        }
        .padding(.top, 2)
    }

    private func topicTile(_ index: Int) -> some View {
        let on = selection.contains(index)
        return Button {
            toggle(index)
        } label: {
            HStack(spacing: 10) {
                // The drawings sit on white: on the tint of a chosen tile they take its colour.
                FitImage(name: Self.topicImages[options[index]] ?? "iso_emotions")
                    .colorMultiply(on ? Color.blueTint : .white)
                    .frame(width: 54, height: 54)
                Text(tr(options[index]))
                    .font(.figtree(15, .bold))
                    .lineLimit(2)
                    .minimumScaleFactor(0.8)
                Spacer(minLength: 0)
            }
            .foregroundStyle(Color.ink)
            .padding(.leading, 8)
            .padding(.trailing, 6)
            .frame(height: 72)
            .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(on ? Color.blueTint : Color.mist))
            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous)
                .strokeBorder(on ? Color.brandBlue : Color.clear, lineWidth: 2))
            .overlay(alignment: .topTrailing) {
                if on {
                    Image(systemName: "checkmark")
                        .font(.system(size: 11, weight: .heavy))
                        .foregroundStyle(.white)
                        .frame(width: 22, height: 22)
                        .background(Circle().fill(Color.brandBlue))
                        .overlay(Circle().strokeBorder(Color.white, lineWidth: 2))
                        .offset(x: 7, y: -7)
                        .transition(.scale.combined(with: .opacity))
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(PressStyle())
        .accessibilityAddTraits(on ? .isSelected : [])
    }

    /// One round of the word test: the words as cards that sink in teal when known.
    private var testPage: some View {
        let none = options.count - 1
        let round = subtitle.map { tr($0) } ?? ""
        return OnboardingPage(cta: "Continue", enabled: !selection.isEmpty, next: next) {
            VStack(alignment: .leading, spacing: 0) {
                Text(round.uppercased(with: Translations.locale))
                    .font(.figtree(14, .bold))
                    .scriptTracking(0.4)
                    .foregroundStyle(Color.brandBlue)
                    .fixedSize(horizontal: false, vertical: true)
                Text(tr(title))
                    .font(.slab(27))
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 10)
                HandText(text: tr("no dictionary!"), size: 24, color: .accentPink)
                    .padding(.top, 2)
                LazyVGrid(columns: [GridItem(.flexible(), spacing: 14), GridItem(.flexible(), spacing: 14)],
                          spacing: 14) {
                    ForEach(0..<none, id: \.self) { index in
                        wordCard(index)
                            .rise(0.12 + Double(index) * 0.04)
                    }
                }
                .padding(.top, 22)
                noneButton(none)
                    .padding(.top, 20)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    private func noneButton(_ index: Int) -> some View {
        let on = selection.contains(index)
        return Button {
            toggle(index)
        } label: {
            Text(tr(options[index]))
                .font(.figtree(16, .medium))
                .foregroundStyle(on ? Color.deepTeal : Color.muted)
                .frame(maxWidth: .infinity)
                .frame(height: 52)
                .background(Capsule().fill(on ? Color.blueTint : Color.mist))
                .overlay(Capsule().strokeBorder(on ? Color.brandBlue : Color.clear, lineWidth: 2))
                .contentShape(Capsule())
        }
        .buttonStyle(PressStyle())
        .accessibilityAddTraits(on ? .isSelected : [])
    }

    private func wordCard(_ index: Int) -> some View {
        let on = selection.contains(index)
        return Button {
            toggle(index)
        } label: {
            Text(tr(options[index]))
                .font(.slab(19))
                .lineLimit(1)
                .minimumScaleFactor(0.6)
                .padding(.horizontal, 8)
                .foregroundStyle(on ? Color.white : Color.ink)
                .frame(maxWidth: .infinity)
                .frame(height: 82)
                .background(
                    ZStack {
                        RoundedRectangle(cornerRadius: 18, style: .continuous)
                            .fill(on ? Color.deepTeal : Color.line)
                            .offset(y: 5)
                        RoundedRectangle(cornerRadius: 18, style: .continuous)
                            .fill(on ? Color.brandBlue : Color.white)
                        if !on {
                            RoundedRectangle(cornerRadius: 18, style: .continuous)
                                .strokeBorder(Color.line, lineWidth: 2)
                        }
                    }
                )
                .padding(.bottom, 5)
                .contentShape(Rectangle())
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
            VStack(spacing: 0) {
                Mascot(size: 150, pose: "cheer")
                Bubble {
                    VStack(spacing: 6) {
                        Text(tr("Save your progress"))
                            .font(.slab(25))
                            .multilineTextAlignment(.center)
                            .fixedSize(horizontal: false, vertical: true)
                        Text(tr("Your words, streak and favorites, safe on all your devices."))
                            .font(.figtree(16))
                            .foregroundStyle(Color.muted)
                            .multilineTextAlignment(.center)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .padding(.vertical, 6)
                }
                .rise(0.1)
            }
            Spacer(minLength: 12)
            // The three choices share one width, one height and one text size,
            // and each logo sits in a slot of the same width.
            VStack(spacing: 12) {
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
                        .font(.figtree(15, .semibold))
                        .foregroundStyle(Color.muted)
                        .frame(maxWidth: .infinity)
                        .frame(height: 44)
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
                    .font(.figtree(17, .semibold))
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            .foregroundStyle(dark ? Color.white : Color.ink)
            .frame(maxWidth: .infinity)
            .frame(height: 56)
            .background(PillGround(fill: dark ? Color.ink : Color.mist, lip: dark ? Color.black : Color.lip))
            .padding(.bottom, 3)
            .contentShape(Capsule())
        }
        .buttonStyle(PressStyle())
    }
}

/// Log in from the first page: Apple or Google. Once signed in, the account's
/// copy is merged on this device; `done` says whether it had been onboarded.
private struct LoginSheet: View {
    let done: (Bool) -> Void
    @State private var busy = false
    @State private var failed = false

    private func signIn(_ provider: Backend.Provider) {
        Haptics.tap()
        guard !busy else { return }
        busy = true
        Task { @MainActor in
            do {
                try await Backend.shared.signIn(with: provider)
                busy = false
                done(!UserStore.shared.state.onboarding.isEmpty)
            } catch {
                busy = false
                failed = !Backend.isCancellation(error)
            }
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            Text(tr("Welcome back"))
                .font(.slab(27))
                .padding(.top, 34)
            Text(tr("Sign in to find your progress on all your devices."))
                .font(.figtree(16))
                .foregroundStyle(Color(hex: 0x4A5257))
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, 8)
            Spacer(minLength: 20)
            VStack(spacing: 10) {
                button(.apple, title: "Continue with Apple", dark: true) {
                    Image(systemName: "apple.logo")
                        .font(.system(size: 20, weight: .medium))
                        .offset(y: -1.5)
                }
                button(.google, title: "Continue with Google", dark: false) {
                    Image("google_g")
                        .resizable()
                        .scaledToFit()
                        .frame(width: 20, height: 20)
                }
            }
        }
        .padding(.horizontal, 24)
        .padding(.bottom, 24)
        .foregroundStyle(Color.ink)
        .disabled(busy)
        .opacity(busy ? 0.6 : 1)
        .overlay { if busy { ProgressView() } }
        .alert(tr("Sign-in failed. Please try again."), isPresented: $failed) {
            Button(tr("OK"), role: .cancel) {}
        }
    }

    private func button<Logo: View>(_ provider: Backend.Provider, title: String, dark: Bool,
                                    @ViewBuilder logo: () -> Logo) -> some View {
        Button {
            signIn(provider)
        } label: {
            HStack(spacing: 10) {
                logo()
                    .frame(width: 24, height: 24)
                    .accessibilityHidden(true)
                Text(tr(title))
                    .font(.figtree(18, .bold))
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            .foregroundStyle(dark ? Color.white : Color.ink)
            .frame(maxWidth: .infinity)
            .frame(height: 56)
            .background(Capsule().fill(dark ? Color.black : Color.white))
            .overlay(Capsule().strokeBorder(dark ? Color.clear : Color.line, lineWidth: 2))
            .contentShape(Capsule())
        }
        .buttonStyle(PressStyle())
    }
}

/// The streak page plays itself: a pink flame in a pink disc, the title, then
/// the week, whose first day catches fire. Only then does the button appear.
private struct StreakPage: View {
    let next: () -> Void
    @State private var phase = 0

    private var finished: Bool { phase >= 5 }
    private let days = WeekRow.firstDay.map(\.label)
    private let name = UserStore.shared.state.displayName.trimmingCharacters(in: .whitespaces)

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(spacing: 0) {
                    FillImage(name: "iso_flame")
                        .frame(maxWidth: .infinity)
                        .frame(height: 260)
                        .clipShape(RoundedRectangle(cornerRadius: 28, style: .continuous))
                        .accessibilityHidden(true)
                        .padding(.top, OnboardingLayout.top)
                        .reveal(phase >= 1)
                    Text(name.isEmpty ? tr("Your learning starts today") : tr("%@, your learning starts today", name))
                        .font(.slab(30))
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.top, 22)
                        .reveal(phase >= 2)
                    VStack(spacing: 12) {
                        HStack(spacing: 0) {
                            ForEach(days.indices, id: \.self) { index in
                                let lit = index == 0 && phase >= 4
                                VStack(spacing: 6) {
                                    Image(systemName: "flame.fill")
                                        .font(.system(size: 17))
                                        .foregroundStyle(lit ? Color.white : Color.lip)
                                        .frame(width: 38, height: 38)
                                        .background(Circle().fill(lit ? Color.brandBlue : Color.white))
                                        .scaleEffect(lit ? 1.08 : 1)
                                        .animation(.spring(response: 0.4, dampingFraction: 0.45), value: lit)
                                    Text(tr(days[index]))
                                        .font(.figtree(13, .bold))
                                        .foregroundStyle(index == 0 ? Color.ink : Color.muted)
                                }
                                .frame(maxWidth: .infinity)
                            }
                        }
                        Text(tr("One lesson a day, and the flame keeps burning."))
                            .font(.figtree(15, .semibold))
                            .foregroundStyle(Color.blueDark)
                            .multilineTextAlignment(.center)
                    }
                    .padding(.horizontal, 10)
                    .padding(.vertical, 16)
                    .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Color.mist))
                    .padding(.top, 22)
                    .reveal(phase >= 3)
                }
                .padding(.horizontal, OnboardingLayout.side)
            }
            .scrollBounceBehavior(.basedOnSize)
            .scrollIndicators(.hidden)
            OnboardingFooter(cta: "Continue", action: next)
                .opacity(finished ? 1 : 0)
                .disabled(!finished)
                .animation(.easeOut(duration: 0.3), value: finished)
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

/// The coloured tile of each answer to "How did you hear about Bovary?",
/// in the colours of the service named, never its logo.
struct SourceLook {
    let fill: AnyShapeStyle
    let ink: Color
    let symbol: String
    var letter: String? = nil

    static func of(_ option: String) -> SourceLook {
        switch option {
        case "Instagram":
            return SourceLook(fill: AnyShapeStyle(LinearGradient(colors: [Color(hex: 0xFEDA75), Color(hex: 0xD62976),
                                                                            Color(hex: 0x4F5BD5)],
                                                                   startPoint: .bottomLeading, endPoint: .topTrailing)),
                              ink: .white, symbol: "camera")
        case "Facebook":
            return SourceLook(fill: AnyShapeStyle(Color(hex: 0x1877F2)), ink: .white, symbol: "f.circle", letter: "f")
        case "TikTok":
            return SourceLook(fill: AnyShapeStyle(Color(hex: 0x111111)), ink: .white, symbol: "music.note")
        case "YouTube":
            return SourceLook(fill: AnyShapeStyle(Color(hex: 0xFF0033)), ink: .white, symbol: "play.fill")
        case "App Store", "Google Play":
            return SourceLook(fill: AnyShapeStyle(LinearGradient(colors: [Color(hex: 0x1AC8FB), Color(hex: 0x1F6FEF)],
                                                                   startPoint: .top, endPoint: .bottom)),
                              ink: .white, symbol: "square.stack.3d.up.fill")
        case "Google search":
            return SourceLook(fill: AnyShapeStyle(Color.white), ink: Color(hex: 0x4285F4), symbol: "magnifyingglass",
                              letter: "G")
        case "A friend or family member":
            return SourceLook(fill: AnyShapeStyle(Color(hex: 0x2FB36B)), ink: .white, symbol: "person.2.fill")
        case "An article or a blog":
            return SourceLook(fill: AnyShapeStyle(Color(hex: 0xF29A2E)), ink: .white, symbol: "newspaper.fill")
        default:
            return SourceLook(fill: AnyShapeStyle(Color.brandBlue), ink: .white, symbol: "sparkles")
        }
    }
}
