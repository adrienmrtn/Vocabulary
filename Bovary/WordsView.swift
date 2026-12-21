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
    /// Questions about words slipped into the feed, and the one whose answer is open.
    @State private var curiosities: [Curiosity] = []
    @State private var answer: Curiosity?
    /// How far the endless part of the feed went in the questions.
    @State private var curiosityCursor = 0
    /// A second answer asked for today without Premium: the gate before it.
    @State private var storyGate: Curiosity?
    /// The lessons of the day (a word or a great speech, told with pictures),
    /// and the one being read.
    @State private var lessons: [Lesson] = []
    @State private var lesson: Lesson?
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
    /// Which of today's words is on screen, for the counter at the top.
    @State private var position = 0
    /// How many times the member has moved through the feed: until a few,
    /// the pages say that more words wait below.
    @AppStorage("feedSwipes") private var swipes = 0
    /// The page of the lesson just read to its end: the feed moves on from it.
    @State private var completed: String?
    /// The page whose lesson is open, so the feed knows where to move on from.
    @State private var openedItem: String?
    /// The pages added below today's words, so the feed never ends: how many
    /// were added (each has a number of its own), and where the words and the
    /// stories that follow were taken up to.
    @State private var serial = 0
    @State private var wordCursor = 0
    @State private var storyCursor = 0
    /// How far the endless part of the feed went in the expressions.
    @State private var idiomCursor = 0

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
                if onLesson {
                    lessonTopBar
                } else {
                    topBar(theme)
                }
                // The day before the free trial ends, and on its last day.
                TrialEndingBanner()
                    .padding(.horizontal, 16)
            }
        }
        .animation(.easeInOut(duration: 0.3), value: themeIndex)
        .animation(.easeInOut(duration: 0.25), value: onLesson)
        .onChange(of: current) { _, raw in
            guard let raw else { return }
            if raw == FeedItem.gateID {
                Analytics.track("feed_gate_shown", ["pages": FreeAllowance.pagesToday.count])
                return
            }
            FreeAllowance.reached(raw)
            Haptics.page()
            if swipes < 3 { swipes += 1 }
            // The pictures of the pages that follow are fetched while this one is read.
            if let index = items.firstIndex(where: { $0.id == raw }) {
                LessonPictures.warm(Array(covers(from: index + 1).prefix(5)))
                // Near the bottom, more pages come: the feed has no end.
                if index >= items.count - 4 { extend() }
            }
            // A page added below today's words stands for its word or its lesson.
            let landed = items.first(where: { $0.id == raw })?.base.id ?? raw
            if landed.hasPrefix(FeedItem.lessonPrefix) {
                let id = String(landed.dropFirst(FeedItem.lessonPrefix.count))
                Analytics.track("lesson_viewed", ["id": id])
                // A word shown as its lesson is still a word of the day.
                if let index = words.firstIndex(where: { $0.text == id }) {
                    position = index
                    store.markSeen(id)
                    logView(id)
                    Rewards.shared.check()
                }
                return
            }
            if landed.hasPrefix(FeedItem.idiomPrefix) {
                Analytics.track("expression_viewed", ["id": String(landed.dropFirst(FeedItem.idiomPrefix.count))])
                return
            }
            if landed.hasPrefix(FeedItem.curiosityPrefix) {
                Analytics.track("curiosity_shown", ["id": String(landed.dropFirst(FeedItem.curiosityPrefix.count))])
                return
            }
            if let index = words.firstIndex(where: { $0.text == landed }) {
                position = index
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
        .fullScreenCover(item: $story, onDismiss: storyClosed) { idiom in
            ExpressionStoryView(item: idiom)
        }
        .fullScreenCover(item: $answer, onDismiss: answerClosed) { item in
            CuriosityAnswerView(item: item)
        }
        .sheet(item: $storyGate) { item in
            StoryGateSheet(item: item) {
                storyGate = nil
                // The offer opens once the sheet is down, as from the crown.
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) { showOffer = true }
            }
            .presentationDetents([.medium, .large])
            .presentationDragIndicator(.visible)
        }
        .fullScreenCover(item: $lesson, onDismiss: moveOn) { lesson in
            LessonView(lesson: lesson) {
                completed = openedItem ?? FeedItem.lessonPrefix + lesson.id
            }
        }
        .sheet(item: $detail) { word in
            WordDetailView(word: word)
                .presentationDetents([.large])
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
        // Expressions of the language come in among the lessons, in the
        // unfiltered feed only.
        if case .everything = filter.kind {
            lessons = LessonCatalog.today()
            idioms = ExpressionCatalog.today(count: 8, level: WordDifficulty.level)
            curiosities = CuriosityCatalog.today(count: 8, level: WordDifficulty.level)
        } else {
            lessons = []
            idioms = []
            curiosities = []
        }
        idiomCursor = 0
        curiosityCursor = 0
        serial = 0
        wordCursor = 0
        storyCursor = lessons.isEmpty ? 0 : min(3, lessons.count)
        items = layout()
        // The first page counts among the day's pages without being scrolled to.
        if let first = items.first { FreeAllowance.reached(first.id) }
        // The first pictures are fetched before the feed is looked at.
        LessonPictures.warm(Array(covers(from: 0).prefix(6)))
        loaded = key
        current = nil
        if let first = words.first {
            store.markSeen(first.text)
            viewing = nil
            logView(first.text)
        }
    }

    /// Back from the story of an expression: read to its end, the feed
    /// slides on to the next page, as after a lesson.
    private func storyClosed() {
        guard let opened = openedItem, opened.hasPrefix(FeedItem.idiomPrefix) else { return }
        var id = String(opened.dropFirst(FeedItem.idiomPrefix.count))
        if let mark = id.firstIndex(of: "#") { id = String(id[..<mark]) }
        guard ExpressionProgress.read.contains(id) else { return }
        completed = opened
        moveOn()
    }

    /// A member without Premium, once the plans are known (so a subscriber
    /// never sees a gate while the app starts).
    private var gated: Bool {
        !subscriptions.isPremium && subscriptions.main != nil
    }

    /// The pages of the feed the member may reach: all of them with Premium,
    /// the day's fifteen without.
    private var shownItems: [FeedItem] {
        guard gated else { return items }
        return Array(items.prefix(FreeAllowance.open(of: items.map(\.id))))
    }

    /// Back from the answer to a question: read to its end, the feed slides
    /// on to the next page.
    private func answerClosed() {
        guard let opened = openedItem, opened.hasPrefix(FeedItem.curiosityPrefix) else { return }
        var id = String(opened.dropFirst(FeedItem.curiosityPrefix.count))
        if let mark = id.firstIndex(of: "#") { id = String(id[..<mark]) }
        guard CuriosityProgress.read.contains(id) else { return }
        completed = opened
        moveOn()
    }

    /// Opens the answer to a question: the lesson that tells it when the
    /// language has one, the answer's own chapters otherwise.
    @discardableResult
    private func reveal(_ item: Curiosity, page: String) -> Bool {
        // Without Premium, one new answer a day.
        guard FreeAllowance.mayOpenStory(item.id, premium: !gated) else {
            storyGate = item
            return false
        }
        FreeAllowance.openStory(item.id)
        openedItem = page
        if let told = item.story {
            CuriosityProgress.markRead(item.id)
            lesson = told
        } else {
            answer = item
        }
        return true
    }

    /// Back from a lesson read to its end: the feed slides on to the next page
    /// by itself, so the member lands on something new.
    private func moveOn() {
        guard let done = completed else { return }
        completed = nil
        guard let index = items.firstIndex(where: { $0.id == done }), index + 1 < items.count else { return }
        // Past the day's last free page, the feed moves on to its gate.
        let open = shownItems
        let next = index + 1 < open.count ? open[index + 1].id : FeedItem.gateID
        Analytics.track("feed_moved_on", ["from": done, "to": next])
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) {
            withAnimation(.spring(response: 0.6, dampingFraction: 0.86)) {
                current = next
            }
        }
    }

    /// Adds a dozen pages under the last: the words that follow today's, each
    /// as its lesson when it has one, and a great speech or a quotation every
    /// third. The unfiltered feed only: a filter has an end of its own.
    private func extend() {
        guard case .everything = FeedFilter.find(filterID).kind else { return }
        let pool = FeedFilter.endless(excluding: Set(words.map(\.text)))
        guard !pool.isEmpty else { return }
        let stories = LessonCatalog.today()
        var added: [FeedItem] = []
        for step in 0..<10 {
            let word = pool[(wordCursor + step) % pool.count]
            serial += 1
            if let told = LessonCatalog.word(word.text) {
                added.append(.again(.lesson(told), serial))
            } else {
                added.append(.again(.word(word), serial))
            }
            if step % 3 == 2, !stories.isEmpty {
                serial += 1
                added.append(.again(.lesson(stories[storyCursor % stories.count]), serial))
                storyCursor += 1
            }
            // A question about a word, twice in ten pages, away from the stories.
            if step == 0 || step == 6 {
                let questions = CuriosityCatalog.today(count: CuriosityCatalog.all.count,
                                                       level: WordDifficulty.level)
                if !questions.isEmpty {
                    serial += 1
                    added.append(.again(.curiosity(questions[(curiosities.count + curiosityCursor) % questions.count]), serial))
                    curiosityCursor += 1
                }
            }
            // An expression of the language every five pages or so, unread ones first.
            if step == 4 || step == 9 {
                let expressions = ExpressionCatalog.today(count: ExpressionCatalog.all.count,
                                                          level: WordDifficulty.level)
                if !expressions.isEmpty {
                    serial += 1
                    added.append(.again(.idiom(expressions[(idioms.count + idiomCursor) % expressions.count]), serial))
                    idiomCursor += 1
                }
            }
        }
        wordCursor += 10
        items.append(contentsOf: added)
        Analytics.track("feed_extended", ["pages": items.count])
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

    /// The page on screen is a lesson: a picture from edge to edge.
    private var onLesson: Bool {
        guard !words.isEmpty, let shown = current ?? items.first?.id else { return false }
        return shown.hasPrefix(FeedItem.lessonPrefix)
    }

    /// Over a lesson's picture: Bovary's mark, then the filter and the crown in white.
    private var lessonTopBar: some View {
        HStack(spacing: 10) {
            Spacer(minLength: 0)
            Button {
                Haptics.tap()
                showOptions = true
            } label: {
                Image(systemName: "slider.horizontal.3")
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundStyle(.white)
                    .frame(width: 44, height: 44)
                    .background(Circle().fill(Color.black.opacity(0.45)))
                    .contentShape(Circle())
            }
            .buttonStyle(PressStyle())
            .accessibilityLabel(tr("Feed options"))
            if !subscriptions.isPremium {
                Button {
                    Haptics.tap()
                    Analytics.track("premium_crown_tapped", ["counting": false])
                    showOffer = true
                } label: {
                    Image(systemName: "crown")
                        .font(.system(size: 18, weight: .semibold))
                        .foregroundStyle(.white)
                        .frame(width: 44, height: 44)
                        .background(Circle().fill(Color.black.opacity(0.45)))
                        .contentShape(Circle())
                }
                .buttonStyle(PressStyle())
                .accessibilityLabel(tr("Premium"))
            }
        }
        .padding(.horizontal, 16)
        .padding(.top, 8)
    }

    private func topBar(_ theme: AppTheme) -> some View {
        HStack(spacing: 10) {
            Button {
                Haptics.tap()
                showOptions = true
            } label: {
                Image(systemName: "slider.horizontal.3")
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundStyle(theme.text)
                    .frame(width: 44, height: 44)
                    .background(Circle().fill(theme.text.opacity(0.07)))
                    .overlay(alignment: .topTrailing) {
                        // A dot says the feed is filtered.
                        if filterID != FeedFilter.everything.id {
                            Circle()
                                .fill(Color.accentPink)
                                .frame(width: 11, height: 11)
                                .overlay(Circle().stroke(theme.ground, lineWidth: 2))
                        }
                    }
                    .contentShape(Circle())
            }
            .buttonStyle(PressStyle())
            .accessibilityLabel(tr("Feed options"))
            Spacer(minLength: 0)
            progress(theme)
            Spacer(minLength: 0)
            if !subscriptions.isPremium {
                crown(theme)
            } else {
                Color.clear.frame(width: 44, height: 44)
            }
        }
        .padding(.horizontal, 16)
        .padding(.top, 8)
    }

    /// Where the member is in today's words: "3/20" and a bar. Opens the feed's options.
    private func progress(_ theme: AppTheme) -> some View {
        let total = max(words.count, 1)
        let shown = min(position + 1, total)
        return Button {
            Haptics.tap()
            showOptions = true
        } label: {
            HStack(spacing: 10) {
                Image(systemName: "bookmark")
                    .font(.system(size: 13, weight: .semibold))
                Text(verbatim: "\(shown)/\(words.count)")
                    .font(.figtree(14, .bold))
                    .monospacedDigit()
                    .lineLimit(1)
                    // Never cut or wrapped: the bar beside it gives way instead.
                    .fixedSize()
                    .layoutPriority(1)
                GeometryReader { proxy in
                    ZStack(alignment: .leading) {
                        Capsule().fill(theme.text.opacity(0.12))
                        Capsule()
                            .fill(themeIndex == 0 ? Color.bTeal : theme.text)
                            .frame(width: proxy.size.width * CGFloat(shown) / CGFloat(total))
                    }
                }
                .frame(minWidth: 36, maxWidth: 70)
                .frame(height: 5)
            }
            .foregroundStyle(theme.text)
            .padding(.horizontal, 14)
            .frame(height: 36)
            .background(Capsule().fill(theme.text.opacity(0.07)))
            .contentShape(Capsule())
            .animation(.easeOut(duration: 0.25), value: shown)
        }
        .buttonStyle(PressStyle())
        .accessibilityLabel(tr("Feed options"))
        .accessibilityValue("\(shown) / \(words.count)")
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
            Group {
                if counting {
                    HStack(spacing: 6) {
                        Image(systemName: "crown.fill")
                            .font(.system(size: 13, weight: .bold))
                        TimelineView(.periodic(from: .now, by: 1)) { context in
                            let left = DiscountWindow.remaining(at: context.date)
                            Text(left > 0 ? DiscountWindow.clock(left) : tr("Premium"))
                                .monospacedDigit()
                        }
                    }
                    .font(.figtree(13, .bold))
                    .foregroundStyle(.white)
                    .padding(.horizontal, 12)
                    .frame(height: 44)
                    .background(Capsule().fill(Color.violet))
                } else {
                    Image(systemName: "crown")
                        .font(.system(size: 18, weight: .semibold))
                        .foregroundStyle(themeIndex == 0 ? Color.violet : theme.text)
                        .frame(width: 44, height: 44)
                        .background(Circle().fill(theme.text.opacity(0.07)))
                }
            }
            .lineLimit(1)
            .contentShape(Capsule())
        }
        .buttonStyle(PressStyle())
        .accessibilityLabel(tr("Premium"))
    }

    // MARK: Feed

    /// The words, each as its illustrated lesson when it has one. A great
    /// speech comes after the third word, the ninth, the fifteenth, and an
    /// expression after every fourth. Never after the last word.
    private func layout() -> [FeedItem] {
        var result: [FeedItem] = []
        var pending = idioms[...]
        var stories = lessons[...]
        var questions = curiosities[...]
        for (index, word) in words.enumerated() {
            if let told = LessonCatalog.word(word.text) {
                result.append(.lesson(told))
            } else {
                result.append(.word(word))
            }
            let shown = index + 1
            guard shown < words.count else { continue }
            if shown % 6 == 3, let next = stories.popFirst() {
                result.append(.lesson(next))
            }
            if shown % 5 == 0, let next = pending.popFirst() {
                result.append(.idiom(next))
            }
            // A question about a word after the first, the seventh, the thirteenth:
            // never next to a speech or an expression.
            if shown % 6 == 1, let next = questions.popFirst() {
                result.append(.curiosity(next))
            }
        }
        return result
    }

    /// The pictures of the lessons from a place of the feed on.
    private func covers(from index: Int) -> [String] {
        guard index < items.count else { return [] }
        return items[index...].compactMap { item in
            if case let .lesson(entry) = item.base { return entry.cover }
            return nil
        }
    }

    private func feed(_ theme: AppTheme) -> some View {
        GeometryReader { proxy in
            // The room the floating tab bar and the home indicator take at the
            // bottom: the pages keep it free, so nothing hides under the bar.
            let room = max(proxy.safeAreaInsets.bottom, TabBarState.shared.room + 34) + 6
            ScrollView(.vertical) {
                LazyVStack(spacing: 0) {
                    ForEach(shownItems) { item in
                        // A lesson is a picture: it slides whole, as a video would.
                        let flat = item.isLesson
                        Group {
                            switch item.base {
                            case let .lesson(entry):
                                LessonPage(lesson: entry,
                                           lemma: Catalog.word(for: entry.id) != nil && entry.kind == .word ? entry.id : nil,
                                           hint: swipes < 3,
                                           bottomRoom: room) {
                                    openedItem = item.id
                                    lesson = entry
                                }
                            case let .word(word):
                                page(word, theme: theme, room: room, first: item.id == shownItems.first?.id)
                            case let .idiom(idiom):
                                ExpressionPage(item: idiom, theme: theme, bottomRoom: room) {
                                    openedItem = item.id
                                    story = idiom
                                }
                            case let .curiosity(question):
                                curiosityPage(question, page: item.id, theme: theme, room: room)
                            case .again:
                                EmptyView()
                            }
                        }
                            .frame(width: proxy.size.width, height: proxy.size.height)
                            .scrollTransition(.interactive, axis: .vertical) { content, phase in
                                content
                                    .opacity(phase.isIdentity || flat ? 1 : 0.25)
                                    .scaleEffect(phase.isIdentity || flat ? 1 : 0.9)
                                    .blur(radius: phase.isIdentity || flat ? 0 : 3)
                            }
                            .id(item.id)
                    }
                    // Without Premium, the feed ends after the day's fifteenth page.
                    if shownItems.count < items.count {
                        FeedGatePage(theme: theme, bottomRoom: room) { showOffer = true }
                            .frame(width: proxy.size.width, height: proxy.size.height)
                            .id(FeedItem.gateID)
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

    /// A question about a word, on its own page.
    private func curiosityPage(_ question: Curiosity, page: String, theme: AppTheme, room: CGFloat) -> some View {
        CuriosityPage(item: question, theme: theme, bottomRoom: room,
                      open: { reveal(question, page: page) },
                      save: { word in saving = word })
    }

    /// The filter has no word to show: say so, and offer the way back.
    private func empty(_ theme: AppTheme) -> some View {
        VStack(spacing: 12) {
            Image("mascot_think")
                .resizable()
                .scaledToFit()
                .frame(height: 170)
                .accessibilityHidden(true)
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

    private func page(_ word: Word, theme: AppTheme, room: CGFloat, first: Bool = false) -> some View {
        let liked = store.isFavorite(word.text)
        let plain = themeIndex == 0

        let today = Catalog.isWordOfTheDay(word.text)
        // Bovary greets on the first page, then nudges now and then.
        let note: String? = first ? BovaryLines.greeting(name: store.state.displayName)
                                  : BovaryLines.nudge(for: word.text)

        return VStack(spacing: 0) {
            Spacer(minLength: note == nil ? 100 : 76)

            if let note {
                BovaryNote(text: note, pose: first ? "wave" : "peek", dark: !plain)
                    .padding(.bottom, 16)
            }

            // A drawing above the word, from what it is about, and the badge of the day's word.
            FeedArtTile(art: today ? "obj_idea" : FeedArt.art(for: word),
                        tint: plain ? (today ? Color.sunYellow.opacity(0.25) : FeedArt.tint(for: word))
                                    : theme.text.opacity(0.1),
                        size: 104)
                .padding(.bottom, 14)
            if today {
                Text(tr("Word of the day").uppercased(with: Translations.locale))
                    .font(.figtree(12, .bold))
                    .scriptTracking(0.8)
                    .foregroundStyle(Color.ink)
                    .padding(.horizontal, 12)
                    .frame(height: 26)
                    .background(Capsule().fill(Color.sunYellow))
                    .padding(.bottom, 10)
            }

            Text(word.text)
                .font(.slab(38))
                .minimumScaleFactor(0.5)
                .lineLimit(1)
                .multilineTextAlignment(.center)

            Button {
                Haptics.tap()
                Speaker.shared.say(word.text)
                Analytics.track("pronunciation_played", ["lemma": word.text, "source": "feed"])
            } label: {
                HStack(spacing: 8) {
                    Text(word.pronunciation.isEmpty ? tr("Listen") : ipaText(word.pronunciation))
                        .font(.figtree(16))
                    Image(systemName: "speaker.wave.2")
                        .font(.system(size: 14, weight: .semibold))
                }
                .foregroundStyle(plain ? Color.deepTeal : theme.text)
                .padding(.horizontal, 14)
                .frame(height: 34)
                .background(Capsule().fill(plain ? Color.bMint : theme.text.opacity(0.14)))
                .contentShape(Capsule())
            }
            .buttonStyle(PressStyle())
            .padding(.top, 12)
            .accessibilityLabel(tr("Listen to %@", "\(word.text)"))

            Text(word.definition)
                .font(.figtree(19))
                .foregroundStyle(plain ? Color(hex: 0x4A5257) : theme.text.opacity(0.85))
                .multilineTextAlignment(.center)
                .lineSpacing(3)
                .lineLimit(4)
                .minimumScaleFactor(0.8)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, 18)

            // The word at work, in a sentence: how it is used.
            if !word.example.isEmpty {
                Text(verbatim: Quotes.wrap(word.example))
                    .font(.figtree(16).readingItalic())
                    .foregroundStyle(plain ? Color.muted : theme.text.opacity(0.7))
                    .multilineTextAlignment(.center)
                    .lineSpacing(2)
                    .lineLimit(3)
                    .minimumScaleFactor(0.85)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 10)
                    .frame(maxWidth: .infinity)
                    .background(RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .fill(plain ? Color.blueTint.opacity(0.6) : theme.text.opacity(0.08)))
                    .padding(.top, 16)
            }

            Spacer(minLength: 20)

            // Four plain icons: the word's story, share, favorite, save.
            HStack {
                action("info.circle", label: tr("Discover its story")) {
                    detail = word
                    Analytics.track("word_detail_opened", ["lemma": word.text, "source": "feed"])
                }
                Spacer()
                ShareLink(item: "\(word.text): \(word.definition)\n\n\(tr("Learn a new word every day with Bovary")) \(Links.share.absoluteString)") {
                    icon("square.and.arrow.up")
                }
                .simultaneousGesture(TapGesture().onEnded {
                    Analytics.track("word_shared", ["lemma": word.text, "source": "feed"])
                    Rewards.shared.noteShare()
                })
                .accessibilityLabel(tr("Share"))
                Spacer()
                Button {
                    Haptics.tap()
                    store.toggleFavorite(word.text)
                } label: {
                    icon(liked ? "heart.fill" : "heart")
                        .foregroundStyle(liked ? Color.accentPink : theme.text)
                        .contentTransition(.symbolEffect(.replace))
                        .symbolEffect(.bounce, value: liked)
                }
                .accessibilityLabel(tr("Favorite"))
                Spacer()
                action(store.isSaved(word.text) ? "bookmark.fill" : "bookmark", label: tr("Add to a collection")) {
                    saving = word
                }
            }
            .padding(.horizontal, 12)
            ScrollHint(text: swipes < 3 ? tr("Swipe up for more words") : nil)
                .padding(.top, 8)
                // The tab bar sits below.
                .padding(.bottom, room)
        }
        .foregroundStyle(theme.text)
        .padding(.horizontal, 28)
    }

    private func icon(_ symbol: String) -> some View {
        Image(systemName: symbol)
            .font(.system(size: 24))
            .frame(width: 48, height: 48)
            .contentShape(Rectangle())
    }

    private func action(_ symbol: String, label: String, _ run: @escaping () -> Void) -> some View {
        Button {
            Haptics.tap()
            run()
        } label: {
            icon(symbol)
                .contentTransition(.symbolEffect(.replace))
        }
        .accessibilityLabel(label)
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

    /// The words the feed can show: those told as an illustrated lesson. The
    /// feed is made of lessons only; a language without any keeps every word.
    static var taught: [Word] {
        let told = Catalog.all.filter { LessonCatalog.word($0.text) != nil }
        return told.isEmpty ? Catalog.all : told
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
        let taught = Self.taught
        let fitting = taught.filter { level == 0 || $0.level == level }
        // A language with too few words at that level borrows from the others.
        let pool = fitting.count >= 20 ? fitting : taught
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
        // The word of the day, the one the widget shows, always opens the feed,
        // whatever its level: it is the same for everyone today.
        var result = Array(ordered.prefix(20))
        let today = Catalog.wordOfTheDay()
        result.removeAll { $0.text == today.text }
        result.insert(today, at: 0)
        return Array(result.prefix(20))
    }

    private static func gcd(_ a: Int, _ b: Int) -> Int { b == 0 ? a : gcd(b, a % b) }

    /// What follows today's words, so the feed never ends: the other words
    /// told as lessons (those never seen first), then every other word of the
    /// catalogue, each language its own. Dealt in a new order each day, the
    /// same all day; the feed goes round it again once it is through.
    static func endless(excluding dealt: Set<String>) -> [Word] {
        let all = Catalog.all
        guard !all.isEmpty else { return [] }
        let day = Calendar.current.ordinality(of: .day, in: .era, for: Date()) ?? 0
        func shuffled(_ pool: [Word]) -> [Word] {
            guard pool.count > 1 else { return pool }
            var step = 31
            while gcd(step, pool.count) != 1 { step += 1 }
            let start = (day * 7) % pool.count
            return (0..<pool.count).map { pool[(start + $0 * step) % pool.count] }
        }
        let seen = Set(UserStore.shared.state.history.map(\.lemma))
        let told = shuffled(all.filter { !dealt.contains($0.text) && LessonCatalog.word($0.text) != nil })
        let plain = shuffled(all.filter { !dealt.contains($0.text) && LessonCatalog.word($0.text) == nil })
        let result = told.filter { !seen.contains($0.text) } + told.filter { seen.contains($0.text) } + plain
        return result.isEmpty ? shuffled(all) : result
    }

    /// Up to twenty words for today. Like the unfiltered feed, the selection
    /// changes each day and steps through everything the filter matches.
    func words() -> [Word] {
        let store = UserStore.shared
        if case .everything = kind {
            return Self.everyday()
        }
        let seen = Set(store.state.history.map(\.lemma))
        let pool = Self.taught.filter { word in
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
    /// 0 follows the level found by the test; 1 to 3 is the member's own choice.
    @AppStorage(WordDifficulty.key) private var difficulty = 0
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
                    // How hard the words are: the level the test found, or the member's choice.
                    VStack(alignment: .leading, spacing: 10) {
                        CardLabel(text: "Difficulty of your words")
                        LazyVGrid(columns: columns, spacing: 10) {
                            ForEach(0...3, id: \.self) { level in
                                difficultyChip(level)
                            }
                        }
                    }
                    .rise(0.22)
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

    private func difficultyChip(_ level: Int) -> some View {
        let on = difficulty == level
        return Button {
            Haptics.select()
            difficulty = level
        } label: {
            HStack(spacing: 10) {
                Image(systemName: level == 0 ? "wand.and.stars" : "\(level).circle")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundStyle(on ? Color.white : Color.brandBlue)
                    .frame(width: 24)
                Text(level == 0 ? tr("Automatic") : tr(WordDifficulty.name(level)))
                    .font(.figtree(15, .bold))
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                Spacer(minLength: 0)
            }
            .foregroundStyle(on ? Color.white : Color.ink)
            .padding(.horizontal, 14)
            .frame(maxWidth: .infinity)
            .frame(height: 52)
            .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(on ? Color.brandBlue : Color.white))
            .overlay(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .strokeBorder(on ? Color.clear : Color.line, lineWidth: 2)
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

/// Everything about one word, as the "i" of the feed opens it: the word in
/// the middle, then an example, the synonyms and the word's story.
struct WordDetailView: View {
    let word: Word
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                Button {
                    Haptics.tap()
                    dismiss()
                } label: {
                    Image(systemName: "xmark")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundStyle(Color.ink)
                        .frame(width: 44, height: 44)
                        .background(Circle().fill(Color.mist))
                }
                .buttonStyle(PressStyle())
                .accessibilityLabel(tr("Close"))

                VStack(spacing: 10) {
                    Text(word.text)
                        .font(.slab(44))
                        .minimumScaleFactor(0.5)
                        .lineLimit(1)
                    if !word.pronunciation.isEmpty {
                        Button {
                            Haptics.tap()
                            Speaker.shared.say(word.text)
                        } label: {
                            HStack(spacing: 8) {
                                Text(verbatim: ipaText(word.pronunciation)).font(.figtree(16))
                                Image(systemName: "speaker.wave.2").font(.system(size: 14, weight: .semibold))
                            }
                            .foregroundStyle(Color.deepTeal)
                            .padding(.horizontal, 14)
                            .frame(height: 34)
                            .background(Capsule().fill(Color.bMint))
                        }
                        .buttonStyle(PressStyle())
                        .accessibilityLabel(tr("Listen to %@", "\(word.text)"))
                    }
                    Text(word.definition)
                        .font(.figtree(20))
                        .multilineTextAlignment(.center)
                        .lineSpacing(3)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.top, 4)
                }
                .frame(maxWidth: .infinity)
                .padding(.top, -4)

                if !word.example.isEmpty {
                    label("Example")
                    HStack(alignment: .firstTextBaseline, spacing: 10) {
                        Text(verbatim: "1.")
                            .font(.figtree(18, .bold))
                            .foregroundStyle(Color.bTeal)
                        Text(highlighted(word.example))
                            .font(.figtree(18))
                            .lineSpacing(3)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
                if let quote = word.quote, !quote.isEmpty {
                    label("In literature")
                    VStack(alignment: .leading, spacing: 6) {
                        Text(verbatim: "“\(quote)”")
                            .font(.hand(23))
                            .foregroundStyle(Color.deepTeal)
                            .lineSpacing(1)
                            .fixedSize(horizontal: false, vertical: true)
                        if let source = word.quoteSource, !source.isEmpty {
                            Text(tr("— %@", "\(source)")).font(.figtree(14)).foregroundStyle(Color.muted)
                        }
                    }
                }
                if !word.synonyms.isEmpty {
                    label("Synonyms")
                    HStack(spacing: 8) {
                        ForEach(word.synonyms, id: \.self) { synonym in
                            Text(synonym)
                                .font(.figtree(16, .medium))
                                .foregroundStyle(Color.deepTeal)
                                .lineLimit(1)
                                .padding(.horizontal, 14)
                                .padding(.vertical, 7)
                                .background(Capsule().fill(Color.bMint))
                        }
                    }
                }
                if !word.origin.isEmpty {
                    label("Its story")
                    Text(word.origin)
                        .font(.figtree(18))
                        .foregroundStyle(Color(hex: 0x4A5257))
                        .lineSpacing(3)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .foregroundStyle(Color.ink)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 24)
            .padding(.top, 20)
            .padding(.bottom, 28)
        }
        .background(Color.white)
        .trackScreen("word_detail")
    }

    private func label(_ text: String) -> some View {
        Text(tr(text).uppercased(with: Translations.locale))
            .font(.figtree(13, .bold))
            .scriptTracking(0.8)
            .foregroundStyle(Color.muted)
            .padding(.top, 26)
            .padding(.bottom, 8)
    }

    /// The example with the word in bold, wherever it appears.
    private func highlighted(_ sentence: String) -> AttributedString {
        var text = AttributedString(sentence)
        if let range = text.range(of: word.text, options: .caseInsensitive) {
            text[range].font = .figtree(18, .bold)
        }
        return text
    }
}

/// One page of the home feed.
enum FeedItem: Identifiable {
    case word(Word)
    case idiom(Idiom)
    case lesson(Lesson)
    case curiosity(Curiosity)
    /// A page added below today's words, numbered so that a word met again
    /// further down is a page of its own.
    indirect case again(FeedItem, Int)

    static let idiomPrefix = "idiom:"
    static let lessonPrefix = "lesson:"
    static let curiosityPrefix = "curiosity:"
    /// The page that ends the feed of a free member for the day.
    static let gateID = "gate:feed"

    var isLesson: Bool {
        if case .lesson = base { return true }
        return false
    }

    /// The word, lesson or expression the page shows.
    var base: FeedItem {
        if case let .again(inner, _) = self { return inner.base }
        return self
    }

    var id: String {
        switch self {
        case let .word(word): return word.text
        case let .idiom(idiom): return Self.idiomPrefix + idiom.id
        case let .lesson(lesson): return Self.lessonPrefix + lesson.id
        case let .curiosity(item): return Self.curiosityPrefix + item.id
        case let .again(inner, number): return "\(inner.id)#\(number)"
        }
    }
}
