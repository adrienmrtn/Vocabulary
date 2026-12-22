import SwiftUI

// "How to improve": what a duel's wrong answers say to study. A question's id
// ends with the word, the lesson or the expression it was written from, so each
// mistake leads straight to the page that explains it.

// MARK: - The duels kept on the device

/// The questions of the last duels, answer by answer: the server keeps the
/// scores only. Read again from the history of the Duels page.
enum DuelReviewStore {
    private static let capacity = 12

    private static var folder: URL {
        FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("DuelReviews", isDirectory: true)
    }

    private static func file(_ id: UUID) -> URL {
        folder.appendingPathComponent(id.uuidString + ".json")
    }

    private static var files: [URL] {
        let found = (try? FileManager.default.contentsOfDirectory(
            at: folder, includingPropertiesForKeys: [.contentModificationDateKey])) ?? []
        func date(_ url: URL) -> Date {
            (try? url.resourceValues(forKeys: [.contentModificationDateKey]).contentModificationDate) ?? .distantPast
        }
        return found.sorted { date($0) > date($1) }
    }

    static func save(_ summary: DuelSummary) {
        guard !summary.review.isEmpty, let data = try? JSONEncoder().encode(summary.review) else { return }
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        try? data.write(to: file(summary.match.matchId), options: .atomic)
        for old in files.dropFirst(capacity) { try? FileManager.default.removeItem(at: old) }
    }

    static func has(_ id: UUID) -> Bool {
        FileManager.default.fileExists(atPath: file(id).path)
    }

    static func entries(of id: UUID) -> [DuelReviewEntry] { read(file(id)) }

    /// The entries of the last duels, the latest first.
    static func latest(_ count: Int) -> [DuelReviewEntry] {
        files.prefix(count).flatMap(read)
    }

    static func clear() { try? FileManager.default.removeItem(at: folder) }

    private static func read(_ url: URL) -> [DuelReviewEntry] {
        guard let data = try? Data(contentsOf: url) else { return [] }
        return (try? JSONDecoder().decode([DuelReviewEntry].self, from: data)) ?? []
    }
}

// MARK: - What to study

/// A page of the app that explains a missed question.
enum DuelStudyItem: Identifiable, Hashable {
    case word(Word)
    case lesson(Lesson)
    case expression(Idiom)

    var id: String {
        switch self {
        case .word(let word): return "w|" + word.text
        case .lesson(let lesson): return "l|" + lesson.id
        case .expression(let idiom): return "e|" + idiom.id
        }
    }

    static func == (a: DuelStudyItem, b: DuelStudyItem) -> Bool { a.id == b.id }
    func hash(into hasher: inout Hasher) { hasher.combine(id) }

    /// A word's page is free; lessons and expressions follow Explore's rule.
    var needsPremium: Bool {
        switch self {
        case .word: return false
        case .lesson(let lesson): return !LessonProgress.read.contains(lesson.id)
        case .expression(let idiom): return !ExpressionProgress.read.contains(idiom.id)
        }
    }

    var kind: String {
        switch self {
        case .word: return "Word"
        case .lesson(let lesson): return lesson.kind.label
        case .expression: return "Expression"
        }
    }

    var art: String {
        switch self {
        case .word: return Lesson.Kind.word.art
        case .lesson(let lesson): return lesson.kind.art
        case .expression: return "obj_lorgnette"
        }
    }

    var title: String {
        switch self {
        case .word(let word): return word.text
        case .lesson(let lesson): return lesson.kind == .quote ? Quotes.wrap(lesson.quotation) : lesson.title
        case .expression(let idiom): return idiom.expression
        }
    }

    var detail: String {
        switch self {
        case .word(let word): return word.meaning
        case .lesson(let lesson): return lesson.hand
        case .expression(let idiom): return idiom.meaning
        }
    }
}

/// What a set of answers says: right answers by subject, and what to study.
struct DuelAdvice {
    struct Score: Identifiable {
        /// A key of the strings files: "Words", "Speeches"…
        let label: String
        var right = 0
        var total = 0
        var id: String { label }
        var share: Double { total == 0 ? 0 : Double(right) / Double(total) }
    }

    let scores: [Score]
    let items: [DuelStudyItem]

    init(_ entries: [DuelReviewEntry]) {
        var scores: [String: Score] = [:]
        var items: [DuelStudyItem] = []
        for entry in entries {
            let label = Self.label(entry.question.subject ?? "")
            var score = scores[label] ?? Score(label: label)
            score.total += 1
            if Self.isRight(entry) {
                score.right += 1
            } else if let item = Self.item(for: entry.question), !items.contains(item) {
                items.append(item)
            }
            scores[label] = score
        }
        // The weakest subject first, and what to study in the same order.
        self.scores = scores.values.sorted { ($0.share, $0.label) < ($1.share, $1.label) }
        self.items = items
    }

    /// Answered right, whoever was the faster.
    private static func isRight(_ entry: DuelReviewEntry) -> Bool {
        if entry.question.kind == .slider { return entry.playerPoint }
        return entry.mine?.c != nil && entry.mine?.c == entry.question.correctIndex
    }

    private static func label(_ subject: String) -> String {
        if subject == "speeches" || subject.hasPrefix("s_") { return "Speeches" }
        if subject == "quotes" || subject.hasPrefix("q_") { return "Quotes" }
        if subject == "expressions" || subject.hasPrefix("e_") { return "Expressions" }
        return "Words"
    }

    /// "fr:speeches:speech_line_year:hugo-misere#q" leads to the lesson "hugo-misere".
    private static func item(for question: DuelQuestion) -> DuelStudyItem? {
        let parts = question.id.split(separator: ":", maxSplits: 3).map(String.init)
        // A duel played in another language says nothing of this one's catalogue.
        guard parts.count == 4, parts[0] == Translations.language.rawValue else { return nil }
        var key = parts[3]
        if let mark = key.firstIndex(of: "#") { key = String(key[..<mark]) }
        switch label(parts[1]) {
        case "Expressions":
            return ExpressionCatalog.all.first { $0.id == key }.map(DuelStudyItem.expression)
        case "Speeches", "Quotes":
            if let lesson = LessonCatalog.all.first(where: { $0.id == key && $0.kind != .word }) { return .lesson(lesson) }
        default:
            break
        }
        // Many quotations are those of the words' own pages.
        return Catalog.word(for: key).map(DuelStudyItem.word)
    }
}

// MARK: - The section

/// "How to improve", as a card: the right answers by subject, then the words,
/// lessons and expressions that explain the mistakes. Each opens its page.
struct DuelAdviceCard: View {
    let advice: DuelAdvice
    /// Where it is shown, for the analytics: "result", "history" or "home".
    let source: String
    /// How many pages to show before "See all".
    var limit = 4
    var note: String? = nil

    @ObservedObject private var subscriptions = Subscriptions.shared
    @State private var expanded = false
    @State private var word: Word?
    @State private var lesson: Lesson?
    @State private var idiom: Idiom?
    @State private var gated = false

    private var shown: [DuelStudyItem] { expanded ? advice.items : Array(advice.items.prefix(limit)) }

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(alignment: .center, spacing: 12) {
                Image(advice.items.isEmpty ? EmmaPose.cheer.rawValue : EmmaPose.think.rawValue)
                    .resizable()
                    .scaledToFit()
                    .frame(height: 64)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 3) {
                    Text(tr("How to improve"))
                        .font(DS.title(.title3, .heavy))
                        .foregroundStyle(DS.ink)
                        .accessibilityAddTraits(.isHeader)
                    Text(advice.items.isEmpty
                         ? tr("Not a single mistake: nothing to revise!")
                         : (note ?? tr("Study these pages, and next time those points are yours.")))
                        .font(DS.sans(.subheadline, .medium))
                        .foregroundStyle(DS.inkSecondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 0)
            }
            if !advice.scores.isEmpty {
                VStack(spacing: 8) {
                    ForEach(advice.scores) { score in bar(score) }
                }
            }
            if !advice.items.isEmpty {
                VStack(spacing: 8) {
                    ForEach(shown) { item in row(item) }
                }
                if advice.items.count > shown.count {
                    Button {
                        DuelHaptics.tap()
                        withAnimation(DS.Motion.snappy) { expanded = true }
                    } label: {
                        Text(tr("See all"))
                            .font(.jakarta(size: 14, weight: .bold))
                            .foregroundStyle(DS.accent)
                            .frame(maxWidth: .infinity, minHeight: 40)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                }
            }
        }
        .dsCard(padding: 16, shadow: false)
        .sheet(item: $word) { word in
            WordDetailView(word: word)
                .presentationDetents([.large])
        }
        .fullScreenCover(item: $lesson) { LessonView(lesson: $0) }
        .fullScreenCover(item: $idiom) { ExpressionStoryView(item: $0) }
        .fullScreenCover(isPresented: $gated) {
            OfferView(onContinue: { gated = false }, source: "duel_advice",
                      pitch: "Unlock every speech, quote and expression to cultivate yourself with Bovary Premium")
        }
        .onAppear {
            Analytics.track("duel_advice_shown", ["source": source, "items": advice.items.count])
        }
    }

    private func bar(_ score: DuelAdvice.Score) -> some View {
        HStack(spacing: 10) {
            Text(tr(score.label))
                .font(.jakarta(size: 13, weight: .bold))
                .foregroundStyle(DS.ink)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
                .frame(width: 96, alignment: .leading)
            GeometryReader { proxy in
                ZStack(alignment: .leading) {
                    Capsule().fill(DS.surfaceMuted)
                    Capsule()
                        .fill(score.share >= 0.7 ? DS.success : (score.share >= 0.4 ? DS.accent : DS.danger))
                        .frame(width: max(proxy.size.width * score.share, 8))
                }
            }
            .frame(height: 8)
            Text(verbatim: "\(score.right)/\(score.total)")
                .font(.jakarta(size: 13, weight: .heavy))
                .monospacedDigit()
                .foregroundStyle(DS.inkSecondary)
                .frame(minWidth: 36, alignment: .trailing)
        }
        .accessibilityElement(children: .combine)
    }

    private func row(_ item: DuelStudyItem) -> some View {
        let locked = item.needsPremium && !subscriptions.isPremium
        return Button {
            open(item, locked: locked)
        } label: {
            HStack(spacing: 12) {
                Image(item.art)
                    .resizable()
                    .scaledToFit()
                    .frame(width: 34, height: 34)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Text(tr(item.kind).uppercased(with: Translations.locale))
                        .font(.jakarta(size: 10, weight: .heavy))
                        .scriptTracking(0.8)
                        .foregroundStyle(DS.accent)
                    Text(item.title)
                        .font(DS.sans(.subheadline, .heavy))
                        .foregroundStyle(DS.ink)
                        .lineLimit(2)
                    if !item.detail.isEmpty {
                        Text(item.detail)
                            .font(DS.sans(.footnote))
                            .foregroundStyle(DS.inkSecondary)
                            .lineLimit(2)
                    }
                }
                .multilineTextAlignment(.leading)
                .frame(maxWidth: .infinity, alignment: .leading)
                if locked {
                    LockBadge()
                } else {
                    Image(systemName: "chevron.forward")
                        .font(.system(size: 13, weight: .bold))
                        .foregroundStyle(DS.inkTertiary)
                        .accessibilityHidden(true)
                }
            }
            .padding(12)
            .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(DS.surfaceMuted))
            .contentShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        }
        .buttonStyle(PressableStyle(scale: 0.98, haptic: false))
    }

    private func open(_ item: DuelStudyItem, locked: Bool) {
        DuelHaptics.tap()
        Analytics.track("duel_advice_opened", ["source": source, "id": item.id, "locked": locked])
        guard !locked else {
            gated = true
            return
        }
        switch item {
        case .word(let value): word = value
        case .lesson(let value): lesson = value
        case .expression(let value): idiom = value
        }
    }
}

extension DuelReviewEntry {
    /// Answers for the screenshots taken by CI: two questions a subject, one missed.
    static var samples: [DuelReviewEntry] {
        let code = Translations.language.rawValue
        var keys: [(String, String)] = Catalog.all.prefix(3).map { ("meanings", $0.text) }
        keys += LessonCatalog.all.filter { $0.kind == .speech }.prefix(2).map { ("speeches", $0.id) }
        keys += LessonCatalog.all.filter { $0.kind == .quote }.prefix(3).map { ("quotes", $0.id) }
        keys += ExpressionCatalog.all.prefix(2).map { ("expressions", $0.id) }
        return keys.enumerated().map { index, key in
            DuelReviewEntry(
                index: index,
                question: DuelQuestion(id: "\(code):\(key.0):word_meaning:\(key.1)", kind: .mcq, subject: key.0,
                                       prompt: "word_meaning", question: key.1, detail: nil, options: ["A", "B"],
                                       correctIndex: 0, imageURL: nil, imageCredit: nil, sliderMin: nil, sliderMax: nil,
                                       sliderStep: nil, correctValue: nil, unit: nil, explanation: nil, timeLimitMs: 10_000),
                mine: DuelAnswer(c: index % 3 == 1 ? 0 : 1, v: nil, t: 3_000),
                theirs: nil, playerPoint: index % 3 == 1, opponentPoint: false, isTiebreak: false)
        }
    }
}
