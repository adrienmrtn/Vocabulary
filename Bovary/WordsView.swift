import SwiftUI

/// The home tab: one word per screen, in a vertical feed that pages like a
/// deck of cards. The word under the finger follows it, the next one rises
/// into place, and each landing gives a soft tap. Above the feed: the way to
/// Premium on the leading side, and the feed's options on the trailing side.
struct WordsView: View {
    @State private var current: String?
    @State private var detail: Word?
    @State private var showOptions = false
    @State private var showOffer = false
    @State private var saving: Word?
    @State private var words: [Word] = []
    /// Expressions slipped into the feed, one every few words.
    @State private var idioms: [Idiom] = []
    /// The pages of the feed, laid out once per load so a question keeps its
    /// word and its choices while the member scrolls.
    @State private var items: [FeedItem] = []
    @State private var story: Idiom?
    /// The filter and the day the words on screen were chosen with.
    @State private var loaded: String?
    @Environment(\.scenePhase) private var scenePhase
    @ObservedObject private var store = UserStore.shared
    @ObservedObject private var subscriptions = Subscriptions.shared
    @AppStorage("theme") private var themeIndex = 0
    @AppStorage(FeedFilter.storageKey) private var filterID = FeedFilter.everything.id
    @AppStorage(DiscountWindow.key) private var discountUntil = 0.0
    /// 0 follows the level found by the test; 1 to 3 is the member's own choice.
    @AppStorage(WordDifficulty.key) private var difficulty = 0
    /// The word on screen and since when, for the time spent on each word.
    @State private var viewing: (lemma: String, since: Date)?

    private let gold = Color(hex: 0xF2B01E)

    var body: some View {
        let theme = AppTheme.at(themeIndex)

        ZStack(alignment: .top) {
            if words.isEmpty {
                empty(theme)
            } else {
                feed(theme)
                    // A new filter is a new feed, read from its first word.
                    .id(loaded)
            }
            VStack(spacing: 10) {
                topBar(theme)
                // The day before the free trial ends, and on its last day.
                TrialEndingBanner()
                    .padding(.horizontal, 16)
            }
        }
        .animation(.easeInOut(duration: 0.3), value: themeIndex)
        .onChange(of: current) { _, landed in
            guard let landed else { return }
            Haptics.page()
            if landed.hasPrefix(FeedItem.quizPrefix) {
                Analytics.track("feed_quiz_viewed", ["slot": String(landed.dropFirst(FeedItem.quizPrefix.count))])
                return
            }
            if landed.hasPrefix(FeedItem.idiomPrefix) {
                Analytics.track("expression_viewed", ["id": String(landed.dropFirst(FeedItem.idiomPrefix.count))])
                return
            }
            store.markSeen(landed)
            logView(landed)
            Rewards.shared.check()
        }
        .onChange(of: filterID) { old, new in
            Analytics.track("feed_filter_changed", ["filter": new, "before": old])
            load()
        }
        .onChange(of: difficulty) { old, new in
            Analytics.track("word_difficulty_changed", ["difficulty": new, "before": old,
                                                        "estimated": WordDifficulty.estimated])
            load()
        }
        .onAppear {
            load()
        }
        .onChange(of: scenePhase) { _, phase in
            // A new day brings new words, even if the app never left memory.
            if phase == .active { load() }
        }
        .onChange(of: subscriptions.isPremium) { _, _ in
            load()
        }
        .onChange(of: subscriptions.main == nil) { _, _ in
            // The plans are known now: a filter kept from a lapsed subscription goes.
            load()
        }
        .sheet(item: $saving) { word in
            SaveToCollectionSheet(lemma: word.text)
        }
        .fullScreenCover(item: $story) { idiom in
            ExpressionStoryView(item: idiom)
        }
        .sheet(item: $detail) { word in
            WordDetailView(word: word)
                .presentationDetents([.medium, .large])
        }
        .sheet(isPresented: $showOptions) {
            FeedSheet(filterID: $filterID)
        }
        .sheet(isPresented: $showOffer) {
            OfferView(onContinue: { showOffer = false }, discountFirst: true, source: "home_crown")
                .presentationDetents([.large])
        }
    }

    /// Chooses the words for the current filter, once per filter: coming back
    /// to the tab keeps the feed where it was.
    private func load() {
        var filter = FeedFilter.find(filterID)
        // A topic kept for subscribers does not outlive the subscription. Checked
        // once the plans are known, or a subscriber would lose their filter at launch.
        if filter.locked, !subscriptions.isPremium, subscriptions.main != nil {
            filterID = FeedFilter.everything.id
            filter = FeedFilter.everything
        }
        let day = Calendar.current.ordinality(of: .day, in: .era, for: Date()) ?? 0
        let key = "\(filter.id)|\(day)|\(WordDifficulty.level)"
        // An empty feed is read again: a favorite may have been added meanwhile.
        guard loaded != key || words.isEmpty else { return }
        words = filter.words()
        if case .everything = filter.kind {
            idioms = ExpressionCatalog.today(count: max(1, words.count / 4), level: WordDifficulty.level)
        } else {
            idioms = []
        }
        items = layout()
        loaded = key
        current = nil
        if let first = words.first {
            store.markSeen(first.text)
            viewing = nil
            logView(first.text)
        }
    }

    /// Records the word now on screen, with how long the previous one stayed.
    private func logView(_ lemma: String) {
        let now = Date()
        let word = words.first { $0.text == lemma }
        var details: [String: Any?] = [
            "lemma": lemma,
            "position": words.firstIndex(where: { $0.text == lemma }),
            "filter": filterID,
            "level": word?.level,
            "topic": word?.topics?.first,
            "favorite": store.isFavorite(lemma)
        ]
        if let viewing, viewing.lemma != lemma {
            details["prev_lemma"] = viewing.lemma
            details["prev_dwell_ms"] = Int(now.timeIntervalSince(viewing.since) * 1000)
        }
        viewing = (lemma, now)
        Analytics.track("word_viewed", details)
    }

    // MARK: Top bar

    private func topBar(_ theme: AppTheme) -> some View {
        HStack(spacing: 10) {
            if !subscriptions.isPremium {
                crown(theme)
                    .layoutPriority(1)
            }
            Spacer(minLength: 0)
            difficultyMenu(theme)
            Spacer(minLength: 0)
            Button {
                Haptics.tap()
                showOptions = true
            } label: {
                Image(systemName: "ellipsis")
                    .font(.system(size: 18, weight: .bold))
                    .foregroundStyle(theme.text)
                    .frame(width: 44, height: 44)
                    .background(Circle().fill(theme.text.opacity(0.1)))
                    .overlay(Circle().stroke(theme.text.opacity(0.25), lineWidth: 1.5))
                    .overlay(alignment: .topTrailing) {
                        // A dot says the feed is filtered.
                        if filterID != FeedFilter.everything.id {
                            Circle()
                                .fill(gold)
                                .frame(width: 11, height: 11)
                                .overlay(Circle().stroke(theme.ground, lineWidth: 2))
                        }
                    }
                    .contentShape(Circle())
            }
            .buttonStyle(PressStyle())
            .accessibilityLabel(tr("Feed options"))
        }
        .padding(.horizontal, 16)
        .padding(.top, 8)
    }

    /// How hard the words of the feed are. By default the level the test found;
    /// the member can pick another at any time, and the feed is dealt again.
    private func difficultyMenu(_ theme: AppTheme) -> some View {
        Menu {
            Picker(tr("Difficulty of your words"), selection: $difficulty) {
                Label(tr("Automatic"), systemImage: "wand.and.stars").tag(0)
                ForEach(1...3, id: \.self) { level in
                    Label(tr(WordDifficulty.name(level)), systemImage: "\(level).circle").tag(level)
                }
            }
        } label: {
            HStack(spacing: 6) {
                Image(systemName: "dial.medium")
                    .font(.system(size: 13, weight: .bold))
                Text(tr(WordDifficulty.name(WordDifficulty.level)))
                    .lineLimit(1)
                    .minimumScaleFactor(0.75)
                Image(systemName: "chevron.down")
                    .font(.system(size: 10, weight: .bold))
            }
            .font(.figtree(14, .semibold))
            .foregroundStyle(theme.text)
            .padding(.horizontal, 12)
            .frame(height: 44)
            .background(Capsule().fill(theme.text.opacity(0.1)))
            .overlay(Capsule().stroke(theme.text.opacity(0.25), lineWidth: 1.5))
            .contentShape(Capsule())
        }
        .accessibilityLabel(tr("Difficulty of your words"))
        .accessibilityValue(tr(WordDifficulty.name(WordDifficulty.level)))
    }

    /// The crown opens the offer. While the lower price has time left, it
    /// counts that time down, second by second.
    private func crown(_ theme: AppTheme) -> some View {
        let counting = subscriptions.discount != nil && discountUntil > Date().timeIntervalSince1970
        return Button {
            Haptics.tap()
            Analytics.track("premium_crown_tapped", ["counting": counting])
            showOffer = true
        } label: {
            HStack(spacing: 7) {
                Image(systemName: "crown.fill")
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(gold)
                if counting {
                    TimelineView(.periodic(from: .now, by: 1)) { context in
                        let left = DiscountWindow.remaining(at: context.date)
                        Text(left > 0 ? tr("Offer ends in %@", DiscountWindow.clock(left)) : tr("Premium"))
                            .monospacedDigit()
                    }
                } else {
                    Text(tr("Premium"))
                }
            }
            .font(.system(size: 14, weight: .semibold))
            .foregroundStyle(theme.text)
            .lineLimit(1)
            .padding(.horizontal, 14)
            .frame(height: 44)
            .background(Capsule().fill(theme.text.opacity(0.1)))
            .overlay(Capsule().stroke(theme.text.opacity(0.25), lineWidth: 1.5))
            .contentShape(Capsule())
        }
        .buttonStyle(PressStyle())
    }

    // MARK: Feed

    /// The words, and after every second one something to play with, in
    /// turn: a new word to guess, an expression and its story, a question on
    /// a word seen a moment ago, another expression. Never after the last word.
    private func layout() -> [FeedItem] {
        var result: [FeedItem] = []
        var pending = idioms[...]
        var excluded = Set(words.map(\.text))
        excluded.formUnion(store.state.history.map(\.lemma))
        for (index, word) in words.enumerated() {
            result.append(.word(word))
            let shown = index + 1
            guard shown % 2 == 0, shown < words.count else { continue }
            switch (shown / 2 - 1) % 4 {
            case 0:
                if let fresh = FeedQuiz.fresh(slot: index, excluding: excluded) {
                    excluded.insert(fresh.text)
                    result.append(.quiz(FeedQuiz(slot: index, word: fresh, kind: .guess)))
                }
            case 2:
                if index >= 1 {
                    result.append(.quiz(FeedQuiz(slot: index, word: words[index - 1], kind: .recall)))
                }
            default:
                if let next = pending.popFirst() {
                    result.append(.idiom(next))
                }
            }
        }
        return result
    }

    private func feed(_ theme: AppTheme) -> some View {
        GeometryReader { proxy in
            ScrollView(.vertical) {
                LazyVStack(spacing: 0) {
                    ForEach(items) { item in
                        Group {
                            switch item {
                            case let .word(word):
                                page(word, theme: theme, index: words.firstIndex(of: word) ?? 0)
                            case let .idiom(idiom):
                                ExpressionPage(item: idiom, theme: theme) {
                                    story = idiom
                                }
                            case let .quiz(quiz):
                                FeedQuizPage(quiz: quiz, theme: theme)
                            }
                        }
                            .frame(width: proxy.size.width, height: proxy.size.height)
                            .scrollTransition(.interactive, axis: .vertical) { content, phase in
                                content
                                    .opacity(phase.isIdentity ? 1 : 0.25)
                                    .scaleEffect(phase.isIdentity ? 1 : 0.9)
                                    .blur(radius: phase.isIdentity ? 0 : 3)
                            }
                            .id(item.id)
                    }
                }
                .scrollTargetLayout()
            }
            .scrollTargetBehavior(.paging)
            .scrollPosition(id: $current)
            .scrollIndicators(.hidden)
            .scrollBounceBehavior(.basedOnSize)
        }
        .background(theme.ground)
        .ignoresSafeArea()
    }

    /// The filter has no word to show: say so, and offer the way back.
    private func empty(_ theme: AppTheme) -> some View {
        VStack(spacing: 12) {
            Text(tr("Nothing here yet"))
                .font(.serif(30))
            Text(tr("No word matches this filter for now."))
                .font(.serif(19, weight: .medium))
                .opacity(0.75)
                .multilineTextAlignment(.center)
            Button {
                Haptics.tap()
                filterID = FeedFilter.everything.id
            } label: {
                Text(tr("All words"))
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundStyle(theme.ground)
                    .padding(.horizontal, 24)
                    .frame(height: 50)
                    .background(Capsule().fill(theme.text))
            }
            .buttonStyle(PressStyle())
            .padding(.top, 10)
        }
        .foregroundStyle(theme.text)
        .padding(.horizontal, 28)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(theme.ground.ignoresSafeArea())
    }

    /// What the small line above the word says: the word of the day first,
    /// then how rare the word is.
    private func eyebrow(_ word: Word, index: Int) -> String {
        if index == 0, case .everything = FeedFilter.find(filterID).kind {
            return tr("Word of the day")
        }
        switch word.level {
        case 1: return tr("Everyday words")
        case 3: return tr("Rare words")
        default: return tr("Refined words")
        }
    }

    private func page(_ word: Word, theme: AppTheme, index: Int) -> some View {
        let liked = store.isFavorite(word.text)

        return VStack(spacing: 0) {
            Spacer(minLength: 90)

            Text(eyebrow(word, index: index).uppercased())
                .font(.system(size: 12, weight: .bold))
                .tracking(2)
                .opacity(0.6)

            Text(word.text)
                .font(.serif(58))
                .minimumScaleFactor(0.5)
                .lineLimit(1)
                .padding(.top, 10)

            Button {
                Haptics.tap()
                Speaker.shared.say(word.text)
                Analytics.track("pronunciation_played", ["lemma": word.text, "source": "feed"])
            } label: {
                HStack(spacing: 8) {
                    Image(systemName: "speaker.wave.2.fill")
                        .font(.system(size: 13, weight: .semibold))
                    Text(tr(word.pronunciation.isEmpty ? "Listen" : word.pronunciation))
                        .font(.system(size: 15, weight: .medium))
                }
                .foregroundStyle(theme.text)
                .padding(.horizontal, 14)
                .frame(height: 36)
                .background(Capsule().fill(theme.text.opacity(0.08)))
                .contentShape(Capsule())
            }
            .buttonStyle(PressStyle())
            .padding(.top, 10)
            .accessibilityLabel(tr("Listen to %@", "\(word.text)"))

            Capsule()
                .fill(theme.text.opacity(0.22))
                .frame(width: 36, height: 3)
                .padding(.vertical, 24)

            Text(word.definition)
                .font(.serif(23, weight: .medium))
                .multilineTextAlignment(.center)
                .lineSpacing(2)
                .fixedSize(horizontal: false, vertical: true)

            if !word.example.isEmpty {
                Text("“\(word.example)”")
                    .font(.serif(17, weight: .medium))
                    .multilineTextAlignment(.center)
                    .lineSpacing(2)
                    .lineLimit(3)
                    .opacity(0.62)
                    .padding(.top, 14)
            }

            // The way into the word's story: the one thing to tap on the page.
            Button {
                Haptics.tap()
                detail = word
                Analytics.track("word_detail_opened", ["lemma": word.text, "source": "feed"])
            } label: {
                HStack(spacing: 9) {
                    Image(systemName: "text.book.closed.fill")
                        .font(.system(size: 15, weight: .semibold))
                    Text(tr("Discover its story"))
                        .font(.system(size: 17, weight: .semibold))
                }
                .foregroundStyle(theme.ground)
                .padding(.horizontal, 26)
                .frame(height: 54)
                .background(Capsule().fill(theme.text))
                .shadow(color: Color.black.opacity(0.12), radius: 12, y: 6)
                .contentShape(Capsule())
            }
            .buttonStyle(PressStyle())
            .padding(.top, 30)

            Spacer(minLength: 20)

            HStack(spacing: 26) {
                ShareLink(item: "\(word.text): \(word.definition)") {
                    Image(systemName: "square.and.arrow.up")
                        .font(.system(size: 21))
                        .foregroundStyle(theme.text)
                        .frame(width: 48, height: 48)
                        .contentShape(Rectangle())
                }
                .simultaneousGesture(TapGesture().onEnded {
                    Analytics.track("word_shared", ["lemma": word.text, "source": "feed"])
                })
                .accessibilityLabel(tr("Share"))
                Button {
                    Haptics.tap()
                    saving = word
                } label: {
                    Image(systemName: store.isSaved(word.text) ? "bookmark.fill" : "bookmark")
                        .font(.system(size: 21))
                        .foregroundStyle(theme.text)
                        .frame(width: 48, height: 48)
                        .contentShape(Rectangle())
                        .contentTransition(.symbolEffect(.replace))
                }
                .accessibilityLabel(tr("Add to a collection"))
                Button {
                    Haptics.tap()
                    store.toggleFavorite(word.text)
                } label: {
                    Image(systemName: liked ? "heart.fill" : "heart")
                        .font(.system(size: 21))
                        .foregroundStyle(theme.text)
                        .frame(width: 48, height: 48)
                        .contentShape(Rectangle())
                        .contentTransition(.symbolEffect(.replace))
                        .symbolEffect(.bounce, value: liked)
                }
                .accessibilityLabel(tr("Favorite"))
            }
            .opacity(0.9)

            // Where the member is in today's words.
            Text("\(index + 1) / \(words.count)")
                .font(.system(size: 12, weight: .semibold))
                .monospacedDigit()
                .opacity(0.45)
                .padding(.top, 6)
                .padding(.bottom, 96)
                .accessibilityHidden(true)
        }
        .foregroundStyle(theme.text)
        .padding(.horizontal, 28)
    }
}

// MARK: - Filters

/// One way to narrow the feed. Every filter reads what the catalogue already
/// knows about a word (its topics, its level, its quotation) or what the
/// member did with it.
struct FeedFilter: Identifiable, Hashable {
    enum Kind: Hashable {
        case everything
        case topic(String)
        case level(Int)
        case quoted
        case favorites
        case unseen
    }

    static let storageKey = "feedFilter"
    /// The onboarding answers the feed reads: the level worked out by the test
    /// and the topics chosen.
    static let levelAnswer = "Estimated level"
    static let topicsAnswer = "Which topics are you interested in?"

    let kind: Kind
    let name: String
    let symbol: String

    var id: String {
        switch kind {
        case .everything: return "all"
        case let .topic(slug): return "topic-\(slug)"
        case let .level(level): return "level-\(level)"
        case .quoted: return "quoted"
        case .favorites: return "favorites"
        case .unseen: return "unseen"
        }
    }

    /// Topics kept for subscribers stay so here.
    var locked: Bool {
        if case let .topic(slug) = kind {
            return Topic.all.first { $0.slug == slug }?.locked ?? false
        }
        return false
    }

    static let everything = FeedFilter(kind: .everything, name: "All words", symbol: "sparkles")

    private static let topicSymbols = [
        "emotions": "heart", "character": "person", "persuasion": "megaphone",
        "debate": "bubble.left.and.bubble.right", "business": "briefcase", "literature": "books.vertical",
        "science": "atom", "nature": "leaf", "travel": "airplane", "society": "building.columns"
    ]

    static let topics: [FeedFilter] = Topic.all.map {
        FeedFilter(kind: .topic($0.slug), name: $0.name, symbol: topicSymbols[$0.slug] ?? "tag")
    }

    static let levels: [FeedFilter] = [
        FeedFilter(kind: .level(1), name: "Everyday words", symbol: "1.circle"),
        FeedFilter(kind: .level(2), name: "Refined words", symbol: "2.circle"),
        FeedFilter(kind: .level(3), name: "Rare words", symbol: "3.circle")
    ]

    static let personal: [FeedFilter] = [
        FeedFilter(kind: .quoted, name: "Quoted by authors", symbol: "quote.opening"),
        FeedFilter(kind: .favorites, name: "My favorites", symbol: "heart.fill"),
        FeedFilter(kind: .unseen, name: "New to me", symbol: "eye.slash")
    ]

    static func find(_ id: String) -> FeedFilter {
        ([everything] + topics + levels + personal).first { $0.id == id } ?? everything
    }

    /// The unfiltered feed: twenty words of the member's difficulty, those
    /// never seen first, then those of the topics they chose. The order changes
    /// each day and stays the same all day.
    private static func everyday() -> [Word] {
        let store = UserStore.shared
        let level = WordDifficulty.level
        let chosen = Set((store.state.onboarding[topicsAnswer] ?? []).compactMap { name in
            Topic.all.first { $0.name == name }?.slug
        })
        let fitting = Catalog.all.filter { level == 0 || $0.level == level }
        // A language with too few words at that level borrows from the others.
        let pool = fitting.count >= 20 ? fitting : Catalog.all
        guard !pool.isEmpty else { return [] }
        let day = Calendar.current.ordinality(of: .day, in: .era, for: Date()) ?? 0
        var step = 37
        while gcd(step, pool.count) != 1 { step += 1 }
        let start = (day * 20) % pool.count
        let dealt = (0..<pool.count).map { pool[(start + $0 * step) % pool.count] }
        let seen = Set(store.state.history.map(\.lemma))
        func rank(_ word: Word) -> Int {
            let fresh = !seen.contains(word.text)
            let onTopic = word.topics?.contains { chosen.contains($0) } == true
            return (fresh ? 2 : 0) + (onTopic ? 1 : 0)
        }
        let ordered = dealt.enumerated()
            .sorted { rank($0.element) != rank($1.element) ? rank($0.element) > rank($1.element) : $0.offset < $1.offset }
            .map(\.element)
        // Today's word, the one the widget shows, opens the feed when it fits.
        var result = Array(ordered.prefix(20))
        if let today = Catalog.feed.first, level == 0 || today.level == level {
            result.removeAll { $0.text == today.text }
            result.insert(today, at: 0)
            result = Array(result.prefix(20))
        }
        return result
    }

    private static func gcd(_ a: Int, _ b: Int) -> Int { b == 0 ? a : gcd(b, a % b) }

    /// Up to twenty words for today. Like the unfiltered feed, the selection
    /// changes each day and steps through everything the filter matches.
    func words() -> [Word] {
        let store = UserStore.shared
        if case .everything = kind {
            return Self.everyday()
        }
        let seen = Set(store.state.history.map(\.lemma))
        let pool = Catalog.all.filter { word in
            switch kind {
            case .everything: return true
            case let .topic(slug): return word.topics?.contains(slug) == true
            case let .level(level): return word.level == level
            case .quoted: return !(word.quote ?? "").isEmpty
            case .favorites: return store.isFavorite(word.text)
            case .unseen: return !seen.contains(word.text)
            }
        }
        guard !pool.isEmpty else { return [] }
        let day = Calendar.current.ordinality(of: .day, in: .era, for: Date()) ?? 0
        let start = (day * 20) % pool.count
        return (0..<min(20, pool.count)).map { pool[(start + $0) % pool.count] }
    }
}

/// How hard the words are: the level the onboarding test found, unless the
/// member picked another from the home page.
enum WordDifficulty {
    static let key = "wordDifficulty"

    /// The level found by the test (1 to 3), or 0 when it was not taken.
    static var estimated: Int {
        Int(UserStore.shared.state.onboarding[FeedFilter.levelAnswer]?.first ?? "") ?? 0
    }

    /// The level the words are dealt at: 1 to 3, or 0 for every level.
    static var level: Int {
        let chosen = UserDefaults.standard.integer(forKey: key)
        return (1...3).contains(chosen) ? chosen : estimated
    }

    static func name(_ level: Int) -> String {
        switch level {
        case 1: return "Everyday words"
        case 2: return "Refined words"
        case 3: return "Rare words"
        default: return "All words"
        }
    }
}

/// What the three dots open: the filters, then the history and the themes.
struct FeedSheet: View {
    @Binding var filterID: String
    @Environment(\.dismiss) private var dismiss
    @ObservedObject private var subscriptions = Subscriptions.shared
    @State private var showOffer = false

    private let columns = [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)]

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 22) {
                    chip(FeedFilter.everything)
                        .rise(0.05)
                    section("By theme", FeedFilter.topics)
                        .rise(0.1)
                    section("By level", FeedFilter.levels)
                        .rise(0.15)
                    section("Yours", FeedFilter.personal)
                        .rise(0.2)
                    VStack(spacing: 0) {
                        NavigationLink {
                            HistoryScreen()
                        } label: {
                            link("clock.arrow.circlepath", "History")
                        }
                        Rectangle()
                            .fill(Color.line)
                            .frame(height: 1)
                            .padding(.leading, 52)
                        NavigationLink {
                            ThemesScreen()
                        } label: {
                            link("paintpalette", "Themes")
                        }
                    }
                    .card(radius: 20)
                    .rise(0.25)
                }
                .padding(.horizontal, 20)
                .padding(.top, 12)
                .padding(.bottom, 24)
            }
            .background(Color.cream)
            .navigationTitle(tr("Your feed"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button(tr("Done")) { dismiss() }
                        .fontWeight(.semibold)
                }
            }
        }
        .presentationDetents([.large])
        .sheet(isPresented: $showOffer) {
            OfferView(onContinue: { showOffer = false }, source: "feed_options")
                .presentationDetents([.large])
        }
    }

    private func section(_ title: String, _ filters: [FeedFilter]) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            CardLabel(text: title)
            LazyVGrid(columns: columns, spacing: 10) {
                ForEach(filters) { filter in
                    chip(filter)
                }
            }
        }
    }

    private func chip(_ filter: FeedFilter) -> some View {
        let on = filter.id == filterID
        let locked = filter.locked && !subscriptions.isPremium
        return Button {
            if locked {
                Haptics.tap()
                showOffer = true
            } else {
                Haptics.select()
                filterID = filter.id
                dismiss()
            }
        } label: {
            HStack(spacing: 10) {
                Image(systemName: filter.symbol)
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundStyle(on ? Color.white : Color.brandBlue)
                    .frame(width: 24)
                Text(tr(filter.name))
                    .font(.system(size: 15, weight: .semibold))
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                Spacer(minLength: 0)
                if locked {
                    Image(systemName: "lock.fill")
                        .font(.system(size: 12))
                        .foregroundStyle(Color.muted)
                }
            }
            .foregroundStyle(on ? Color.white : Color.ink)
            .padding(.horizontal, 14)
            .frame(maxWidth: .infinity)
            .frame(height: 52)
            .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(on ? Color.brandBlue : Color.white))
            .overlay(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .strokeBorder(on ? Color.clear : Color.line, lineWidth: 1.5)
            )
            .contentShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        }
        .buttonStyle(PressStyle())
        .accessibilityAddTraits(on ? .isSelected : [])
    }

    private func link(_ symbol: String, _ title: String) -> some View {
        HStack(spacing: 12) {
            Image(systemName: symbol)
                .font(.system(size: 16, weight: .semibold))
                .foregroundStyle(Color.brandBlue)
                .frame(width: 24)
            Text(tr(title))
                .font(.system(size: 16, weight: .medium))
                .foregroundStyle(Color.ink)
            Spacer()
            Image(systemName: "chevron.forward")
                .font(.system(size: 13, weight: .semibold))
                .foregroundStyle(Color.muted)
        }
        .padding(.horizontal, 16)
        .frame(height: 56)
        .contentShape(Rectangle())
    }
}

/// Everything about one word. Its story comes first, on a card of its own.
struct WordDetailView: View {
    let word: Word

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                VStack(alignment: .leading, spacing: 6) {
                    Text(word.text)
                        .font(.serif(40))
                    if !word.pronunciation.isEmpty {
                        Text(tr("/%@/", "\(word.pronunciation)"))
                            .font(.system(size: 15))
                            .foregroundStyle(Color.muted)
                    }
                }
                Text(word.definition)
                    .font(.serif(22, weight: .medium))
                    .fixedSize(horizontal: false, vertical: true)
                if !word.origin.isEmpty {
                    VStack(alignment: .leading, spacing: 8) {
                        CardLabel(text: "Its story")
                        Text(word.origin)
                            .font(.serif(19, weight: .medium))
                            .lineSpacing(3)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .padding(18)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .card(radius: 22)
                }
                detail("Example", word.example)
                if let quote = word.quote, !quote.isEmpty {
                    VStack(alignment: .leading, spacing: 6) {
                        CardLabel(text: "In literature")
                        Text(quote)
                            .font(.serif(18, weight: .medium))
                            .lineSpacing(2)
                            .fixedSize(horizontal: false, vertical: true)
                        if let source = word.quoteSource, !source.isEmpty {
                            Text(tr("— %@", "\(source)")).font(.system(size: 14)).foregroundStyle(Color.muted)
                        }
                    }
                }
                if !word.synonyms.isEmpty {
                    VStack(alignment: .leading, spacing: 8) {
                        CardLabel(text: "Synonyms")
                        HStack(spacing: 6) {
                            ForEach(word.synonyms, id: \.self) { synonym in
                                Text(synonym)
                                    .font(.system(size: 14, weight: .medium))
                                    .foregroundStyle(Color(hex: 0x0A3FB3))
                                    .lineLimit(1)
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 6)
                                    .background(Capsule().fill(Color.blueTint))
                            }
                        }
                    }
                }
            }
            .foregroundStyle(Color.ink)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 20)
            .padding(.top, 28)
            .padding(.bottom, 20)
        }
        .background(Color.cream)
    }

    private func detail(_ label: String, _ text: String) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            CardLabel(text: label)
            Text(text)
                .font(.system(size: 17))
                .lineSpacing(2)
                .fixedSize(horizontal: false, vertical: true)
        }
    }
}

/// One page of the home feed.
enum FeedItem: Identifiable {
    case word(Word)
    case idiom(Idiom)
    case quiz(FeedQuiz)

    static let idiomPrefix = "idiom:"
    static let quizPrefix = "quiz:"

    var id: String {
        switch self {
        case let .word(word): return word.text
        case let .idiom(idiom): return Self.idiomPrefix + idiom.id
        case let .quiz(quiz): return Self.quizPrefix + "\(quiz.slot)"
        }
    }
}
