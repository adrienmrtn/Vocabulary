import SwiftUI

/// The Explore tab, in four: words (the member's lists, the topics and every
/// word lesson), great speeches by era, famous quotations by author, and the
/// expressions of the language by the world they were born in. One search
/// field narrows whichever is open.
struct TopicsView: View {
    @State private var query = ""
    @AppStorage("exploreSection") private var sectionRaw = ExploreFilter.words.rawValue
    /// The lesson opened from a list.
    @State private var reading: Lesson?
    /// The expression opened from a list.
    @State private var idiom: Idiom?
    /// What was already read, read again each time something closes.
    @State private var readIDs: Set<String> = LessonProgress.read
    @State private var idiomsRead: Set<String> = ExpressionProgress.read
    /// The narrowing inside a section: an era, an author or a theme.
    @State private var facet: String?
    /// Speeches, quotes and expressions open with Premium: without it, a tap
    /// brings the offer instead (and, closed, the welcome gift).
    @ObservedObject private var subscriptions = Subscriptions.shared
    @State private var gated = false
    /// The day's two free words are read: the offer it opens.
    @State private var limit: DailyLimit?

    private let columns = [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)]
    private let shortcuts: [(title: String, image: String)] = [
        ("Favorites", "bonus_heart"),
        ("Collections", "obj_books"),
        ("Your own words", "obj_book"),
        ("History", "obj_openbook")
    ]

    private var section: ExploreFilter {
        ExploreFilter(rawValue: sectionRaw) ?? .words
    }

    private var trimmed: String { query.trimmingCharacters(in: .whitespaces) }

    private var topics: [Topic] {
        guard !trimmed.isEmpty else { return Topic.all }
        // The name as the member reads it, whatever its case and accents.
        return Topic.all.filter {
            tr($0.name).localizedStandardContains(trimmed) || $0.name.localizedStandardContains(trimmed)
        }
    }

    /// The lessons of a kind that match the search, by title, author or meaning.
    private func lessons(_ kind: Lesson.Kind) -> [Lesson] {
        let all = LessonCatalog.of(kind)
        guard !trimmed.isEmpty else { return all }
        return all.filter {
            $0.title.localizedStandardContains(trimmed) || $0.hand.localizedStandardContains(trimmed)
                || ($0.definition ?? "").localizedStandardContains(trimmed)
        }
    }

    /// The expressions that match the search, by the words or their meaning.
    private var idioms: [Idiom] {
        let all = ExpressionCatalog.all
        guard !trimmed.isEmpty else { return all }
        return all.filter {
            $0.expression.localizedStandardContains(trimmed) || $0.meaning.localizedStandardContains(trimmed)
        }
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    ScreenHeader(title: "Explore")
                    SectionSwitch(selection: Binding(
                        get: { section },
                        set: { new in
                            Analytics.track("explore_filter_changed", ["filter": new.rawValue, "before": sectionRaw])
                            sectionRaw = new.rawValue
                            facet = nil
                        }))
                        .rise(0.03)
                    searchField
                        .rise(0.05)
                    content
                        .id(section)
                        .transition(.opacity)
                }
                .foregroundStyle(Color.ink)
                .padding(.horizontal, 20)
                .tabBarFoot()
            }
            .tabRoot()
            .fullScreenCover(item: $reading, onDismiss: { readIDs = LessonProgress.read }) { lesson in
                LessonView(lesson: lesson)
            }
            .fullScreenCover(item: $idiom, onDismiss: { idiomsRead = ExpressionProgress.read }) { item in
                ExpressionStoryView(item: item)
            }
            .dailyLimitOffer($limit)
            .fullScreenCover(isPresented: $gated) {
                OfferView(onContinue: { gated = false }, source: "explore_gate",
                          pitch: "Unlock every speech, quote and expression to cultivate yourself with Bovary Premium")
            }
            .onAppear {
                readIDs = LessonProgress.read
                idiomsRead = ExpressionProgress.read
            }
        }
    }

    /// What is still to read: a story read leaves the list for "Already read".
    /// A search looks through everything, read or not.
    private func unread(_ items: [Lesson]) -> [Lesson] {
        trimmed.isEmpty ? items.filter { !readIDs.contains($0.id) } : items
    }

    private func unreadIdioms(_ items: [Idiom]) -> [Idiom] {
        trimmed.isEmpty ? items.filter { !idiomsRead.contains($0.id) } : items
    }

    /// The title of a list with, at its end, the way to what was already read.
    private func listHeader(_ title: String, archive: ReadArchive?) -> some View {
        HStack(alignment: .center) {
            SectionTitle(text: title)
            if let archive, trimmed.isEmpty {
                AlreadyReadLink(archive: archive)
                    .padding(.top, 12)
            }
        }
    }

    /// The way to what was already read, alone on its line.
    @ViewBuilder
    private func archiveLink(_ archive: ReadArchive?) -> some View {
        if let archive, trimmed.isEmpty {
            HStack {
                Spacer()
                AlreadyReadLink(archive: archive)
            }
        }
    }

    private func lessonArchive(_ kind: Lesson.Kind) -> ReadArchive? {
        LessonCatalog.of(kind).contains { readIDs.contains($0.id) } ? .lessons(kind) : nil
    }

    private var idiomArchive: ReadArchive? {
        ExpressionCatalog.all.contains { idiomsRead.contains($0.id) } ? .expressions : nil
    }

    private var searchField: some View {
        HStack(spacing: 10) {
            Image(systemName: "magnifyingglass")
                .foregroundStyle(Color.muted)
            TextField(tr("Search"), text: $query)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
            if !query.isEmpty {
                Button {
                    query = ""
                } label: {
                    Image(systemName: "xmark.circle.fill")
                        .foregroundStyle(Color.muted)
                }
                .accessibilityLabel(tr("Close"))
            }
        }
        .padding(.horizontal, 16)
        .frame(height: 50)
        .background(Capsule().fill(Color.white))
        .overlay(Capsule().strokeBorder(Color.line.opacity(0.8), lineWidth: 1))
        .shadow(color: Color.ink.opacity(0.05), radius: 12, y: 5)
    }

    /// What the open section shows.
    @ViewBuilder
    private var content: some View {
        switch section {
        case .words: wordsSection
        case .speeches: speechesSection
        case .quotes: quotesSection
        case .expressions: expressionsSection
        }
    }

    // MARK: Words

    private var wordsSection: some View {
        VStack(spacing: 16) {
            if trimmed.isEmpty {
                LazyVGrid(columns: columns, spacing: 10) {
                    ForEach(shortcuts, id: \.title) { shortcut in
                        NavigationLink {
                            destination(for: shortcut.title)
                        } label: {
                            HStack(spacing: 10) {
                                FitImage(name: shortcut.image)
                                    .frame(width: 46, height: 46)
                                Text(tr(shortcut.title))
                                    .font(.figtree(16, .medium))
                                    .foregroundStyle(Color.ink)
                                    .multilineTextAlignment(.leading)
                                    .lineLimit(2)
                                    .minimumScaleFactor(0.7)
                                Spacer(minLength: 0)
                            }
                            .padding(.leading, 8)
                            .padding(.trailing, 10)
                            .frame(height: 64)
                            .card()
                            .contentShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                        }
                        .buttonStyle(PressStyle())
                    }
                }
                .rise(0.08)
            }
            if !topics.isEmpty {
                SectionTitle(text: "Topics")
                LazyVGrid(columns: columns, spacing: 10) {
                    ForEach(topics) { topic in
                        TopicLink(topic: topic) {
                            TopicScreen(topic: topic)
                        } label: {
                            TopicTile(topic: topic)
                        }
                    }
                }
                .rise(0.12)
            }
            let words = lessons(.word)
            if !words.isEmpty {
                listHeader("Word stories", archive: lessonArchive(.word))
                lessonList(unread(words))
            }
        }
    }

    // MARK: Speeches, by era

    private var speechesSection: some View {
        let items = unread(lessons(.speech))
        let eras = ExploreEra.allCases.filter { era in items.contains { ExploreEra.of($0) == era } }
        let shown = facet.flatMap(ExploreEra.init(rawValue:)).map { era in items.filter { ExploreEra.of($0) == era } } ?? items
        return VStack(spacing: 14) {
            SectionIntro(art: "obj_letter", title: "Speeches that changed history",
                         line: "Who spoke, what was at stake, and the words that carried the crowd.")
            archiveLink(lessonArchive(.speech))
            if eras.count > 1 {
                FacetChips(options: eras.map { (id: $0.rawValue, label: tr($0.title)) }, selection: $facet)
            }
            if facet == nil && trimmed.isEmpty {
                // Era by era, oldest first.
                ForEach(eras, id: \.self) { era in
                    let group = items.filter { ExploreEra.of($0) == era }
                    VStack(alignment: .leading, spacing: 10) {
                        GroupTitle(text: tr(era.title))
                        lessonList(group)
                    }
                }
                if eras.isEmpty { allRead }
            } else {
                lessonList(shown)
            }
        }
    }

    // MARK: Quotes, by author

    private var quotesSection: some View {
        let items = unread(lessons(.quote))
        // The authors, those with the most quotations first.
        var tally: [String: Int] = [:]
        for lesson in items { tally[ExploreAuthor.of(lesson), default: 0] += 1 }
        let authors = tally.keys.sorted { (tally[$0] ?? 0, $1) > (tally[$1] ?? 0, $0) }
        let shown = facet.map { name in items.filter { ExploreAuthor.of($0) == name } } ?? items
        return VStack(spacing: 14) {
            SectionIntro(art: "obj_quill", title: "Words that stayed",
                         line: "The famous lines of your language: who wrote them, when, and why they work.")
            archiveLink(lessonArchive(.quote))
            if authors.count > 1 {
                FacetChips(options: authors.map { (id: $0, label: $0) }, selection: $facet)
            }
            lessonList(shown)
        }
    }

    // MARK: Expressions, by theme

    private var expressionsSection: some View {
        let items = unreadIdioms(idioms)
        let themes = IdiomTheme.order.filter { theme in items.contains { $0.theme == theme } }
        let shown = facet.map { theme in items.filter { $0.theme == theme } } ?? items
        return VStack(spacing: 14) {
            SectionIntro(art: "obj_bubble", title: "The expressions of your language",
                         line: "Where they were born, what they meant then, and how to use them today.")
            archiveLink(idiomArchive)
            if themes.count > 1 {
                FacetChips(options: themes.map { (id: $0, label: tr(IdiomTheme.title($0))) }, selection: $facet)
            }
            if items.isEmpty {
                if idiomArchive != nil && trimmed.isEmpty { allRead } else { nothing }
            } else {
                LazyVStack(spacing: 10) {
                    ForEach(shown) { item in
                        Button {
                            Haptics.tap()
                            if gate(item.id, kind: "expression", read: idiomsRead) { return }
                            Analytics.track("expression_opened", ["id": item.id, "source": "explore"])
                            idiom = item
                        } label: {
                            IdiomRow(item: item, read: idiomsRead.contains(item.id))
                        }
                        .buttonStyle(PressStyle())
                    }
                }
            }
        }
    }

    // MARK: Lists

    @ViewBuilder
    private func lessonList(_ items: [Lesson]) -> some View {
        if items.isEmpty {
            if trimmed.isEmpty && !readIDs.isEmpty { allRead } else { nothing }
        } else {
            LazyVStack(spacing: 10) {
                ForEach(items) { lesson in
                    Button {
                        open(lesson, source: "explore_list")
                    } label: {
                        LessonRow(lesson: lesson, read: readIDs.contains(lesson.id))
                    }
                    .buttonStyle(PressStyle())
                }
            }
        }
    }

    /// Everything of a list was read: a word of praise, and where the stories went.
    private var allRead: some View {
        VStack(spacing: 10) {
            Mascot(size: 110, pose: "cheer")
                .accessibilityHidden(true)
            Text(tr("You've read them all!"))
                .font(.serif(20, weight: .medium))
                .foregroundStyle(Color.ink)
                .multilineTextAlignment(.center)
            Text(tr("Find them again in Already read."))
                .font(.figtree(15))
                .foregroundStyle(Color.muted)
                .multilineTextAlignment(.center)
        }
        .padding(.top, 20)
        .frame(maxWidth: .infinity)
    }

    private var nothing: some View {
        VStack(spacing: 12) {
            Image("mascot_think")
                .resizable()
                .scaledToFit()
                .frame(height: 150)
                .accessibilityHidden(true)
            Text(tr("Nothing here yet"))
                .font(.serif(20, weight: .medium))
                .foregroundStyle(Color.muted)
                .multilineTextAlignment(.center)
        }
        .padding(.top, 30)
        .frame(maxWidth: .infinity)
    }

    private func open(_ lesson: Lesson, source: String) {
        Haptics.tap()
        if lesson.kind != .word, gate(lesson.id, kind: lesson.kind.rawValue, read: readIDs) { return }
        // Two words a day without Premium, here as in the feed.
        if lesson.kind == .word, subscriptions.gated, !FreeAllowance.open(lesson) {
            Analytics.track("gate_shown", ["gate": "limit", "kind": "word", "id": lesson.id])
            limit = .word
            return
        }
        Analytics.track("lesson_opened", ["id": lesson.id, "kind": lesson.kind.rawValue, "source": source])
        reading = lesson
    }

    /// True when the story stays locked: no Premium, and not read before.
    /// The offer opens in its place.
    private func gate(_ id: String, kind: String, read: Set<String>) -> Bool {
        guard !subscriptions.isPremium, !read.contains(id) else { return false }
        Analytics.track("gate_shown", ["gate": "explore", "kind": kind, "id": id])
        gated = true
        return true
    }
}

// MARK: - The pieces of Explore

/// The four sections of Explore, side by side: a drawing of the kit and the
/// name. The open one is filled in blue.
struct SectionSwitch: View {
    @Binding var selection: ExploreFilter

    var body: some View {
        HStack(spacing: 6) {
            ForEach(ExploreFilter.allCases, id: \.self) { option in
                let on = option == selection
                Button {
                    guard !on else { return }
                    Haptics.select()
                    withAnimation(.spring(response: 0.35, dampingFraction: 0.85)) { selection = option }
                } label: {
                    VStack(spacing: 4) {
                        Image(option.art)
                            .resizable()
                            .scaledToFit()
                            .frame(width: 34, height: 34)
                            .scaleEffect(on ? 1.08 : 1)
                            .accessibilityHidden(true)
                        Text(tr(option.title))
                            .font(.figtree(13, .bold))
                            .lineLimit(1)
                            .minimumScaleFactor(0.7)
                    }
                    .foregroundStyle(on ? Color.white : Color.ink)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
                    .background(RoundedRectangle(cornerRadius: 18, style: .continuous)
                        .fill(on ? Color.brandBlue : Color.white))
                    .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous)
                        .strokeBorder(on ? Color.clear : Color.line.opacity(0.8), lineWidth: 1))
                    .shadow(color: Color.blueDark.opacity(on ? 0.22 : 0.05), radius: on ? 10 : 6, y: 4)
                    .contentShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                }
                .buttonStyle(PressStyle())
                .accessibilityAddTraits(on ? .isSelected : [])
            }
        }
    }
}

/// What a section is about: a drawing, a title and a line, on soft blue.
struct SectionIntro: View {
    let art: String
    /// Keys of the strings files.
    let title: String
    let line: String

    var body: some View {
        HStack(spacing: 14) {
            Image(art)
                .resizable()
                .scaledToFit()
                .frame(width: 56, height: 56)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 4) {
                Text(tr(title))
                    .font(.slab(19))
                    .foregroundStyle(Color.ink)
                    .fixedSize(horizontal: false, vertical: true)
                Text(tr(line))
                    .font(.figtree(14))
                    .foregroundStyle(Color.muted)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
        }
        .padding(14)
        .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Color.blueTint))
    }
}

/// A row of chips that narrows a section: "All" and each era, author or theme.
/// The labels come already translated; a tap on the open one opens all again.
struct FacetChips: View {
    let options: [(id: String, label: String)]
    @Binding var selection: String?

    var body: some View {
        ScrollView(.horizontal) {
            HStack(spacing: 8) {
                chip(nil, tr("All"))
                ForEach(options, id: \.id) { option in
                    chip(option.id, option.label)
                }
            }
            .padding(.horizontal, 20)
            .padding(.vertical, 2)
        }
        .scrollIndicators(.hidden)
        .noTabBarClearance()
        .padding(.horizontal, -20)
    }

    private func chip(_ id: String?, _ label: String) -> some View {
        let on = selection == id
        return Button {
            Haptics.select()
            withAnimation(.easeInOut(duration: 0.2)) { selection = on ? nil : id }
        } label: {
            Text(label)
                .font(.figtree(14, .semibold))
                .lineLimit(1)
                .foregroundStyle(on ? Color.white : Color.ink)
                .padding(.horizontal, 14)
                .frame(height: 36)
                .background(Capsule().fill(on ? Color.blueDark : Color.white))
                .overlay(Capsule().strokeBorder(on ? Color.clear : Color.line, lineWidth: 1))
                .contentShape(Capsule())
        }
        .buttonStyle(PressStyle())
    }
}

/// The title of a group in a list.
struct GroupTitle: View {
    /// Already translated.
    let text: String

    var body: some View {
        HStack(alignment: .firstTextBaseline) {
            Text(text)
                .font(.slab(20))
                .foregroundStyle(Color.ink)
            Spacer()
        }
        .padding(.top, 6)
        .accessibilityAddTraits(.isHeader)
    }
}

/// An expression in a list: the world it was born in, the words, what they
/// mean, and the green tick once its story was read.
struct IdiomRow: View {
    let item: Idiom
    var read = false

    var body: some View {
        HStack(spacing: 14) {
            Image(IdiomTheme.art(item.theme))
                .resizable()
                .scaledToFit()
                .padding(10)
                .frame(width: 64, height: 64)
                .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color.blueTint))
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 3) {
                Text(item.era)
                    .font(.figtree(12, .semibold))
                    .foregroundStyle(Color.brandBlue)
                    .lineLimit(1)
                Text(item.expression)
                    .font(.serif(18))
                    .foregroundStyle(Color.ink)
                    .multilineTextAlignment(.leading)
                    .lineLimit(2)
                    .fixedSize(horizontal: false, vertical: true)
                Text(item.meaning)
                    .font(.figtree(14))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.leading)
                    .lineLimit(2)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            HStack(spacing: 8) {
                if read { ReadTick() }
                Image(systemName: "chevron.forward")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(Color.muted)
                    .accessibilityHidden(true)
            }
        }
        .padding(10)
        .padding(.trailing, 6)
        .card()
        .contentShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
    }
}

/// The worlds the expressions were born in, in the order they are offered.
enum IdiomTheme {
    static let order = ["court", "war", "sea", "farm", "kitchen", "trade", "stage", "church"]

    /// A key of the strings files.
    static func title(_ theme: String) -> String {
        switch theme {
        case "court": return "Court and kings"
        case "war": return "War"
        case "sea": return "The sea"
        case "farm": return "The countryside"
        case "kitchen": return "The kitchen"
        case "trade": return "Trade and money"
        case "stage": return "The stage"
        case "church": return "The church"
        default: return "Other"
        }
    }

    /// A drawing of the kit for the theme.
    static func art(_ theme: String) -> String {
        switch theme {
        case "court": return "obj_lorgnette"
        case "war": return "obj_trophy"
        case "sea": return "obj_letter"
        case "farm": return "obj_rose"
        case "kitchen": return "obj_flame"
        case "trade": return "obj_idea"
        case "stage": return "obj_bubble"
        case "church": return "obj_book"
        default: return "obj_quill"
        }
    }
}

/// The great eras the speeches are grouped by, from the year in their byline.
enum ExploreEra: String, CaseIterable, Hashable {
    case antiquity, medieval, classical, nineteenth, modern, undated

    /// A key of the strings files.
    var title: String {
        switch self {
        case .antiquity: return "Antiquity"
        case .medieval: return "Middle Ages and Renaissance"
        case .classical: return "17th and 18th centuries"
        case .nineteenth: return "19th century"
        case .modern: return "20th century and after"
        case .undated: return "Other"
        }
    }

    /// The era of a lesson: the first year in its byline ("Danton, 1792"),
    /// read in any script's digits. A year under 500 is antiquity, whether
    /// the byline says "BC" in its language or not.
    static func of(_ lesson: Lesson) -> ExploreEra {
        let text = lesson.hand
        var digits = ""
        var year: Int?
        for character in text + " " {
            if let value = character.wholeNumberValue, (0...9).contains(value) {
                digits.append(String(value))
            } else {
                if digits.count >= 2 && digits.count <= 4, let number = Int(digits) {
                    year = number
                    break
                }
                digits = ""
            }
        }
        guard let year else { return .undated }
        // "前684年": before our era, in Chinese and Japanese.
        if text.contains("前\(year)") { return .antiquity }
        switch year {
        case ..<500: return .antiquity
        case ..<1600: return .medieval
        case ..<1800: return .classical
        case ..<1900: return .nineteenth
        default: return .modern
        }
    }
}

/// Who a quotation is by: its byline without the year ("Voltaire, 1759").
enum ExploreAuthor {
    static func of(_ lesson: Lesson) -> String {
        let hand = lesson.hand
        let separators: [Character] = [",", "，", "、", "،", "("]
        if let cut = hand.firstIndex(where: { separators.contains($0) }) {
            let name = hand[..<cut].trimmingCharacters(in: .whitespaces)
            if !name.isEmpty { return name }
        }
        return hand.trimmingCharacters(in: .whitespaces)
    }
}

extension TopicsView {
    @ViewBuilder
    func destination(for title: String) -> some View {
        switch title {
        case "Favorites": FavoritesScreen()
        case "Collections": CollectionsScreen()
        case "Your own words": OwnWordsScreen()
        default: HistoryScreen()
        }
    }
}

/// The one way into a topic. A topic kept for subscribers opens the offer
/// instead of its destination, and opens normally once the member subscribes.
struct TopicLink<Destination: View, Label: View>: View {
    let topic: Topic
    @ViewBuilder let destination: () -> Destination
    @ViewBuilder let label: () -> Label

    @ObservedObject private var subscriptions = Subscriptions.shared
    @State private var showOffer = false

    var body: some View {
        Group {
            if topic.isLocked {
                Button {
                    Haptics.tap()
                    showOffer = true
                } label: {
                    label()
                }
                .buttonStyle(PressStyle())
            } else {
                NavigationLink {
                    destination()
                } label: {
                    label()
                }
                .buttonStyle(PressStyle())
            }
        }
        .sheet(isPresented: $showOffer) {
            OfferView(onContinue: { showOffer = false }, source: "topic_lock")
                .presentationDetents([.large])
        }
    }
}

/// The small lock drawn on a topic kept for subscribers.
struct LockBadge: View {
    var body: some View {
        Image(systemName: "lock.fill")
            .font(.system(size: 12, weight: .bold))
            .foregroundStyle(.white)
            .frame(width: 28, height: 28)
            .background(Circle().fill(Color.ink.opacity(0.78)))
            .accessibilityLabel(tr("Premium"))
    }
}

/// What a topic kept for subscribers shows to everyone else, wherever it was
/// opened from: a lock, and the way to the offer.
struct LockedTopicNotice: View {
    @State private var showOffer = false

    var body: some View {
        VStack(spacing: 20) {
            Image(systemName: "lock.fill")
                .font(.system(size: 30, weight: .semibold))
                .foregroundStyle(Color.brandBlue)
                .frame(width: 84, height: 84)
                .background(Circle().fill(Color.blueTint))
                .accessibilityHidden(true)
            Text(tr("All ten, in your feed, your lists and your games."))
                .font(.serif(20, weight: .medium))
                .foregroundStyle(Color.muted)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
            PrimaryButton(title: "Unlock all of Bovary") {
                showOffer = true
            }
        }
        .padding(.horizontal, 32)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color.cream.ignoresSafeArea())
        .wideMargins()
        .sheet(isPresented: $showOffer) {
            OfferView(onContinue: { showOffer = false }, source: "locked_topic")
                .presentationDetents([.large])
        }
    }
}

/// A theme, on Explore and on Practice: its scene from edge to edge, its name,
/// and how many words it holds when that matters.
struct TopicTile: View {
    let topic: Topic
    var count: Int? = nil

    @ObservedObject private var subscriptions = Subscriptions.shared

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Color.blueTint
                .aspectRatio(1.18, contentMode: .fit)
                .overlay(alignment: .top) {
                    Image(topic.art)
                        .resizable()
                        .scaledToFill()
                }
                .clipped()
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(tr(topic.name))
                    .font(.slab(18))
                    .foregroundStyle(Color.ink)
                    .lineLimit(1)
                    .minimumScaleFactor(0.65)
                if let count {
                    Text(tr("%@ words", "\(count)"))
                        .font(.figtree(13, .medium))
                        .foregroundStyle(Color.muted)
                }
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 11)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.white)
        .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(Color.line, lineWidth: 1.5))
        .overlay(alignment: .topTrailing) {
            if topic.isLocked {
                LockBadge().padding(8)
            }
        }
        .contentShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
    }
}

/// The serif title that opens a group of cards on a tab. The key is translated here.
struct SectionTitle: View {
    let text: String

    var body: some View {
        Text(tr(text))
            .font(.serif(24))
            .foregroundStyle(Color.ink)
            .multilineTextAlignment(.leading)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.top, 12)
            .accessibilityAddTraits(.isHeader)
    }
}

// MARK: - Already read

/// What a list of Explore keeps aside once read.
enum ReadArchive: Hashable {
    case lessons(Lesson.Kind)
    case expressions

    /// A key of the strings files.
    var title: String {
        switch self {
        case .lessons(.word): return "Word stories"
        case .lessons(.speech): return "Speeches"
        case .lessons(.quote): return "Quotes"
        case .lessons: return "Already read"
        case .expressions: return "Expressions"
        }
    }
}

/// "Already read", at the end of a title: opens the stories read.
struct AlreadyReadLink: View {
    let archive: ReadArchive

    var body: some View {
        NavigationLink {
            ReadArchiveScreen(archive: archive)
        } label: {
            HStack(spacing: 5) {
                Image(systemName: "checkmark.circle.fill")
                    .font(.system(size: 13, weight: .bold))
                Text(tr("Already read"))
                    .font(.figtree(14, .bold))
                    .lineLimit(1)
                Image(systemName: "chevron.forward")
                    .font(.system(size: 11, weight: .bold))
            }
            .foregroundStyle(Color.brandBlue)
            .padding(.horizontal, 12)
            .frame(height: 32)
            .background(Capsule().fill(Color.blueTint))
            .contentShape(Capsule())
        }
        .buttonStyle(PressStyle())
    }
}

/// The stories of one list already read, to read again.
struct ReadArchiveScreen: View {
    let archive: ReadArchive

    @State private var readIDs: Set<String> = LessonProgress.read
    @State private var idiomsRead: Set<String> = ExpressionProgress.read
    @State private var reading: Lesson?
    @State private var idiom: Idiom?

    private var lessons: [Lesson] {
        guard case let .lessons(kind) = archive else { return [] }
        return LessonCatalog.of(kind).filter { readIDs.contains($0.id) }
    }

    private var idioms: [Idiom] {
        guard case .expressions = archive else { return [] }
        return ExpressionCatalog.all.filter { idiomsRead.contains($0.id) }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text(tr(archive.title))
                    .font(.serif(24))
                    .foregroundStyle(Color.ink)
                    .frame(maxWidth: .infinity, alignment: .leading)
                LazyVStack(spacing: 10) {
                    ForEach(lessons) { lesson in
                        Button {
                            Haptics.tap()
                            Analytics.track("lesson_opened", ["id": lesson.id, "kind": lesson.kind.rawValue,
                                                              "source": "explore_read"])
                            reading = lesson
                        } label: {
                            LessonRow(lesson: lesson, read: true)
                        }
                        .buttonStyle(PressStyle())
                    }
                    ForEach(idioms) { item in
                        Button {
                            Haptics.tap()
                            Analytics.track("expression_opened", ["id": item.id, "source": "explore_read"])
                            idiom = item
                        } label: {
                            IdiomRow(item: item, read: true)
                        }
                        .buttonStyle(PressStyle())
                    }
                }
            }
            .foregroundStyle(Color.ink)
            .padding(.horizontal, 20)
            .padding(.top, 8)
            .padding(.bottom, 24)
        }
        .background(Color.cream)
        .wideMargins()
        .tabBarClearance()
        .navigationTitle(tr("Already read"))
        .navigationBarTitleDisplayMode(.inline)
        .fullScreenCover(item: $reading, onDismiss: { readIDs = LessonProgress.read }) { lesson in
            LessonView(lesson: lesson)
        }
        .fullScreenCover(item: $idiom, onDismiss: { idiomsRead = ExpressionProgress.read }) { item in
            ExpressionStoryView(item: item)
        }
    }
}
