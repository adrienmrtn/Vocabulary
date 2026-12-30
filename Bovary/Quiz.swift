import SwiftUI
import Foundation

// The pieces shared by the levels and the games: the quotations the quizzes
// ask about, the member's lives, the board where words meet their meaning,
// and the cards that show the answer after every question.

// MARK: - Quotations

/// A quotation of the catalogue, as the quizzes ask it: the words, who said
/// them and when, and the story the lesson tells around them.
struct QuoteItem: Identifiable, Hashable {
    let id: String
    /// The words as said, without their marks.
    let text: String
    /// Their translation, when they were said in another language.
    let translation: String?
    let author: String
    /// The year or the date, when the lesson gives one.
    let when: String
    /// The lesson's hook and first paragraph: the story behind the words.
    let story: String
    /// Where it was said and the work it comes from: "Paris · Le Cid, acte II".
    var origin: String = ""
}

/// The quotation lessons of the language being learned, turned into what a
/// question needs. Read once per language.
enum QuoteBank {
    private static var cache: (language: String, quotes: [QuoteItem])?

    static var all: [QuoteItem] {
        let language = Translations.language.rawValue
        if let cache, cache.language == language { return cache.quotes }
        let quotes = LessonCatalog.all.filter { $0.kind == .quote }.compactMap(item)
        cache = (language, quotes)
        return quotes
    }

    static func lesson(for quote: QuoteItem) -> Lesson? {
        LessonCatalog.all.first { $0.id == quote.id }
    }

    /// Whether there are enough quotations, with enough different authors, to ask about them.
    static var playable: Bool {
        Set(all.map(\.author)).count >= 4
    }

    private static func plain(_ text: String) -> String {
        String(LessonText.styled(text, size: 16).characters)
            .trimmingCharacters(in: CharacterSet(charactersIn: "«»“”„「」\"'‹› \u{00A0}\n"))
    }

    private static func item(_ lesson: Lesson) -> QuoteItem? {
        let step = lesson.steps.first { $0.type == "quote" }
        let text = plain(step?.quote ?? lesson.title)
        guard !text.isEmpty, text.count <= 260 else { return nil }
        var translation: String?
        if let raw = step?.text {
            let candidate = plain(raw)
            if !candidate.isEmpty && candidate != text { translation = candidate }
        }
        // "Jules César, 47 av. J.-C.", "孔子，約西元前五世紀" → the author, then the date.
        var author = lesson.hand
        var when = ""
        if let comma = [", ", "，", "、"].lazy.compactMap({ lesson.hand.range(of: $0, options: .backwards) }).first {
            let tail = String(lesson.hand[comma.upperBound...])
            if tail.rangeOfCharacter(from: .decimalDigits) != nil || tail.contains(where: { "年代紀纪".contains($0) }) {
                author = String(lesson.hand[..<comma.lowerBound])
                when = tail
            }
        }
        author = author.trimmingCharacters(in: .whitespaces)
        guard !author.isEmpty else { return nil }
        let first = lesson.steps.first { $0.type == "text" }?.text.map(plain) ?? ""
        let hook = plain(lesson.hook)
        let story = [hook, first].filter { !$0.isEmpty }.joined(separator: "\n\n")
        return QuoteItem(id: lesson.id, text: text, translation: translation,
                         author: author, when: when, story: story,
                         origin: [lesson.context?.place, lesson.context?.work]
                             .compactMap { $0 }.filter { !$0.isEmpty }.joined(separator: " · "))
    }

    /// Whether a text is written without spaces between words (Japanese, Chinese).
    static func isIdeographic(_ text: String) -> Bool {
        text.unicodeScalars.contains { (0x3040...0x30FF).contains($0.value) || (0x4E00...0x9FFF).contains($0.value) }
    }

    /// The longest word of a quotation, taken out: the word to find.
    static func gap(in quote: QuoteItem) -> (text: String, word: String)? {
        guard !isIdeographic(quote.text) else { return nil }
        let words = quote.text
            .components(separatedBy: CharacterSet.alphanumerics.inverted)
            .filter { $0.count >= 5 }
        guard let word = words.max(by: { $0.count < $1.count }),
              let range = quote.text.range(of: word) else { return nil }
        var text = quote.text
        text.replaceSubrange(range, with: "_____")
        return (text, word)
    }

    /// Words of other quotations close in length to the one taken out.
    static func gapDecoys(for word: String, count: Int) -> [String] {
        let pool = all.flatMap { $0.text.components(separatedBy: CharacterSet.alphanumerics.inverted) }
            .filter { $0.count >= 5 && $0.lowercased() != word.lowercased() }
        let close = Array(Set(pool.filter { abs($0.count - word.count) <= 3 })).shuffled()
        let source = close.count >= count ? close : Array(Set(pool)).shuffled()
        var picked: [String] = []
        for candidate in source where !picked.contains(where: { $0.lowercased() == candidate.lowercased() }) {
            picked.append(candidate)
            if picked.count == count { break }
        }
        if picked.count < count {
            for word in Catalog.all.shuffled() where !picked.contains(word.text) {
                picked.append(word.text)
                if picked.count == count { break }
            }
        }
        return picked
    }

    /// Other authors of the catalogue, never the right one.
    static func otherAuthors(than author: String, count: Int) -> [String] {
        Array(Set(all.map(\.author)).subtracting([author])).shuffled().prefix(count).map { $0 }
    }
}

// MARK: - Lives

/// The member's lives on the path: five, one lost for each wrong answer, one
/// back every half hour. Reading a lesson or finishing a review gives one
/// back at once. Subscribers never run out.
final class Lives: ObservableObject {
    static let shared = Lives()

    static let capacity = 5
    static let refill: TimeInterval = 30 * 60

    private enum Key {
        static let count = "livesCount"
        static let since = "livesSince"
    }

    @Published private(set) var count: Int
    /// Since when the next life is being earned back, while some are missing.
    @Published private(set) var since: Date?

    private init() {
        let defaults = UserDefaults.standard
        if defaults.object(forKey: Key.count) == nil {
            count = Self.capacity
        } else {
            count = min(max(defaults.integer(forKey: Key.count), 0), Self.capacity)
        }
        since = defaults.object(forKey: Key.since) as? Date
        refresh()
    }

    var unlimited: Bool { Subscriptions.shared.isPremium }

    var isEmpty: Bool { !unlimited && count <= 0 }

    /// Lives earned back by waiting.
    func refresh() {
        guard count < Self.capacity else {
            if since != nil { since = nil; save() }
            return
        }
        guard let since else {
            self.since = Date()
            save()
            return
        }
        let gained = Int(Date().timeIntervalSince(since) / Self.refill)
        guard gained > 0 else { return }
        count = min(Self.capacity, count + gained)
        self.since = count < Self.capacity ? since.addingTimeInterval(Double(gained) * Self.refill) : nil
        save()
    }

    /// Seconds until the next life, while some are missing.
    var nextIn: TimeInterval? {
        guard count < Self.capacity, let since else { return nil }
        return max(0, Self.refill - Date().timeIntervalSince(since))
    }

    func lose() {
        guard !unlimited else { return }
        refresh()
        if count == Self.capacity { since = Date() }
        count = max(0, count - 1)
        save()
        Analytics.track("life_lost", ["left": count])
    }

    func gain(_ lives: Int = 1, source: String) {
        refresh()
        count = min(Self.capacity, count + lives)
        if count == Self.capacity { since = nil }
        save()
        Analytics.track("life_gained", ["source": source, "count": count])
    }

    func reset() {
        count = Self.capacity
        since = nil
        save()
    }

    private func save() {
        UserDefaults.standard.set(count, forKey: Key.count)
        if let since {
            UserDefaults.standard.set(since, forKey: Key.since)
        } else {
            UserDefaults.standard.removeObject(forKey: Key.since)
        }
    }
}

/// The hearts left, in a soft pill: a number, or the infinity of a subscriber.
struct LivesPill: View {
    @ObservedObject private var lives = Lives.shared
    var bump = false
    var light = false

    var body: some View {
        HStack(spacing: 5) {
            Image("bonus_heart")
                .resizable()
                .scaledToFit()
                .frame(width: 18, height: 18)
                .scaleEffect(bump ? 1.45 : 1)
            Text(lives.unlimited ? "∞" : "\(lives.count)")
                .font(.figtree(16, .bold))
                .monospacedDigit()
                .foregroundStyle(light ? Color.white : Color.ink)
                .contentTransition(.numericText())
        }
        .padding(.horizontal, 11)
        .frame(height: 32)
        .background(Capsule().fill(light ? Color.white.opacity(0.18) : Color.coral.opacity(0.1)))
        .animation(.spring(response: 0.3, dampingFraction: 0.5), value: lives.count)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(lives.unlimited ? tr("Unlimited lives") : tr("%@ lives left", "\(lives.count)"))
    }
}

/// Out of lives: wait for the next one, or earn one now by reading a lesson.
struct OutOfLivesView: View {
    /// A life came back: the level can go on.
    let onRefilled: () -> Void
    let onClose: () -> Void

    @ObservedObject private var lives = Lives.shared
    @State private var reading: Lesson?

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Spacer()
                Button {
                    Haptics.tap()
                    onClose()
                } label: {
                    Image(systemName: "xmark")
                        .font(.system(size: 17, weight: .bold))
                        .foregroundStyle(Color.muted)
                        .frame(width: 44, height: 44)
                        .contentShape(Rectangle())
                }
                .accessibilityLabel(tr("Close"))
            }
            .padding(.horizontal, 12)
            Spacer(minLength: 10)
            ZStack {
                Circle().fill(Color.coral.opacity(0.1)).frame(width: 220, height: 220)
                Image("mascot_zen").resizable().scaledToFit().frame(height: 200)
                HStack(spacing: 4) {
                    ForEach(0..<Lives.capacity, id: \.self) { _ in
                        Image(systemName: "heart")
                            .font(.system(size: 18, weight: .bold))
                            .foregroundStyle(Color.coral.opacity(0.5))
                    }
                }
                .padding(.horizontal, 12)
                .frame(height: 36)
                .background(Capsule().fill(Color.white))
                .shadow(color: Color.ink.opacity(0.08), radius: 8, y: 4)
                .offset(y: 112)
            }
            .modifier(Pop(delay: 0.05))
            VStack(spacing: 10) {
                Text(tr("You're out of lives"))
                    .font(.slab(30))
                    .multilineTextAlignment(.center)
                Text(tr("Take a breath. A life comes back every 30 minutes, or earn one now."))
                    .font(.figtree(16))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                TimelineView(.periodic(from: .now, by: 1)) { _ in
                    if let left = lives.nextIn {
                        HStack(spacing: 6) {
                            Image(systemName: "clock.fill")
                            Text(tr("Next life in %@", Self.clock(left)))
                                .monospacedDigit()
                        }
                        .font(.figtree(15, .bold))
                        .foregroundStyle(Color.coral)
                        .padding(.horizontal, 14)
                        .frame(height: 34)
                        .background(Capsule().fill(Color.coral.opacity(0.1)))
                        .onAppear { checkRefill() }
                        .onChange(of: Int(left)) { _, _ in checkRefill() }
                    }
                }
                .padding(.top, 6)
            }
            .padding(.top, 40)
            .padding(.horizontal, 28)
            .rise(0.1)
            Spacer(minLength: 10)
            VStack(spacing: 6) {
                PrimaryButton(title: "Read a lesson: +1 life") {
                    reading = Self.lessonToRead()
                }
                Button {
                    Haptics.tap()
                    onClose()
                } label: {
                    Text(tr("Later"))
                        .font(.figtree(16, .semibold))
                        .foregroundStyle(Color.muted)
                        .frame(maxWidth: .infinity)
                        .frame(height: 46)
                        .contentShape(Rectangle())
                }
                .buttonStyle(PressStyle())
            }
            .padding(.horizontal, 20)
            .padding(.bottom, 8)
        }
        .background(Color.cream.ignoresSafeArea())
        .wideMargins()
        .foregroundStyle(Color.ink)
        .sheet(item: $reading) { lesson in
            LessonView(lesson: lesson, onComplete: {
                Lives.shared.gain(1, source: "lesson")
            })
        }
        .onChange(of: lives.count) { _, count in
            if count > 0 { onRefilled() }
        }
        .trackScreen("out_of_lives")
    }

    private func checkRefill() {
        lives.refresh()
    }

    /// A lesson not read yet, a word or a quotation, else any.
    static func lessonToRead() -> Lesson? {
        let read = LessonProgress.read
        let lessons = LessonCatalog.all.filter { $0.kind != .speech }
        return lessons.filter { !read.contains($0.id) }.randomElement() ?? lessons.randomElement()
    }

    static func clock(_ seconds: TimeInterval) -> String {
        let total = Int(seconds.rounded(.up))
        return String(format: "%d:%02d", total / 60, total % 60)
    }
}

// MARK: - Words and meanings, side by side

/// The matching board: the words on the left, their meanings on the right,
/// shuffled. A tap on a word then on its meaning ties them; a wrong pair shakes.
/// Done once every word has found its meaning.
struct MatchBoard: View {
    let words: [Word]
    /// Called once, at the end, with whether no pair was ever wrong.
    let onDone: (Bool) -> Void

    @State private var meanings: [Word] = []
    @State private var selected: Word?
    @State private var matched: Set<String> = []
    @State private var wrong: Word?
    @State private var mistakes = 0

    var body: some View {
        HStack(alignment: .top, spacing: 10) {
            VStack(spacing: 10) {
                ForEach(words) { word in
                    tile(word.text, serif: true,
                         state: matched.contains(word.text) ? .done : (selected == word ? .chosen : .idle)) {
                        guard !matched.contains(word.text) else { return }
                        Haptics.select()
                        selected = word
                    }
                }
            }
            VStack(spacing: 10) {
                ForEach(meanings) { word in
                    tile(word.meaning, serif: false,
                         state: matched.contains(word.text) ? .done : (wrong == word ? .wrong : .idle)) {
                        pick(word)
                    }
                    .modifier(Shake(amount: wrong == word ? 1 : 0))
                }
            }
        }
        .animation(.spring(response: 0.3, dampingFraction: 0.65), value: matched)
        .animation(.spring(response: 0.3, dampingFraction: 0.65), value: selected)
        .onAppear {
            if meanings.isEmpty { meanings = words.shuffled() }
        }
    }

    private enum TileState { case idle, chosen, done, wrong }

    private func tile(_ text: String, serif: Bool, state: TileState, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(text)
                .font(serif ? .slab(18) : .figtree(13, .medium))
                .multilineTextAlignment(.center)
                .lineLimit(serif ? 2 : 4)
                .minimumScaleFactor(0.7)
                .foregroundStyle(state == .chosen ? Color.white : (state == .done ? Color.lagoon : Color.ink))
                .padding(.horizontal, 10)
                .padding(.vertical, 8)
                .frame(maxWidth: .infinity, minHeight: 78)
                .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(fill(state)))
                .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous)
                    .strokeBorder(stroke(state), lineWidth: 2))
                .opacity(state == .done ? 0.7 : 1)
                .contentShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
        }
        .buttonStyle(PressStyle())
        .disabled(state == .done)
    }

    private func fill(_ state: TileState) -> Color {
        switch state {
        case .idle: return .white
        case .chosen: return .brandBlue
        case .done: return Color.lagoon.opacity(0.1)
        case .wrong: return Color.coral.opacity(0.1)
        }
    }

    private func stroke(_ state: TileState) -> Color {
        switch state {
        case .idle: return Color.line
        case .chosen: return Color.brandBlue
        case .done: return Color.lagoon
        case .wrong: return Color.coral
        }
    }

    private func pick(_ meaning: Word) {
        guard !matched.contains(meaning.text) else { return }
        guard let selected else {
            Haptics.select()
            return
        }
        if meaning.text == selected.text || meaning.meaning == selected.meaning {
            Haptics.success()
            matched.insert(selected.text)
            self.selected = nil
            if matched.count == words.count {
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) { onDone(mistakes == 0) }
            }
        } else {
            Haptics.error()
            mistakes += 1
            withAnimation(.spring(response: 0.25, dampingFraction: 0.4)) { wrong = meaning }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) {
                withAnimation { wrong = nil }
            }
        }
    }
}

// MARK: - The answer, after every question

/// The quotation in full once answered: the words, who said them and when,
/// and the story behind them, with the way to the whole lesson.
struct QuoteRevealCard: View {
    let quote: QuoteItem
    let right: Bool

    @State private var reading: Lesson?

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(spacing: 8) {
                Image("obj_quill").resizable().scaledToFit().frame(width: 28, height: 28)
                Text(tr("Quote").uppercased(with: Translations.locale))
                    .font(.figtree(12, .bold))
                    .scriptTracking(1.4)
                    .foregroundStyle(Color.brandBlue)
            }
            Text(Quotes.wrap(quote.text))
                .font(.serif(22, weight: .medium))
                .lineSpacing(3)
                .fixedSize(horizontal: false, vertical: true)
            if let translation = quote.translation {
                Text(translation)
                    .font(.figtree(15).readingItalic())
                    .foregroundStyle(Color.muted)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Text(quote.when.isEmpty ? "— \(quote.author)" : "— \(quote.author), \(quote.when)")
                .font(.figtree(16, .bold))
                .foregroundStyle(Color.ink)
            if !quote.origin.isEmpty {
                Text(quote.origin)
                    .font(.figtree(14))
                    .foregroundStyle(Color.muted)
                    .fixedSize(horizontal: false, vertical: true)
            }
            if !quote.story.isEmpty {
                VStack(alignment: .leading, spacing: 8) {
                    Divider().overlay(Color.line)
                    HStack(spacing: 6) {
                        Image(systemName: "book.fill").font(.system(size: 11, weight: .bold))
                        Text(tr("The story").uppercased(with: Translations.locale))
                            .font(.figtree(12, .bold))
                            .scriptTracking(1.4)
                    }
                    .foregroundStyle(Color.amber)
                    .padding(.top, 4)
                    Text(quote.story)
                        .font(.figtree(16))
                        .foregroundStyle(Color.ink.opacity(0.85))
                        .lineSpacing(3)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            if QuoteBank.lesson(for: quote) != nil {
                Button {
                    Haptics.tap()
                    reading = QuoteBank.lesson(for: quote)
                } label: {
                    HStack(spacing: 6) {
                        Text(tr("Read the whole lesson"))
                        Image(systemName: "chevron.forward").font(.system(size: 12, weight: .bold))
                    }
                    .font(.figtree(15, .semibold))
                    .foregroundStyle(Color.brandBlue)
                }
                .buttonStyle(PressStyle())
            }
        }
        .padding(22)
        .frame(maxWidth: .infinity, alignment: .leading)
        .card(radius: 26)
        .overlay(alignment: .top) {
            Capsule()
                .fill(right ? Color.lagoon : Color.coral)
                .frame(width: 44, height: 5)
                .offset(y: -2.5)
        }
        .sheet(item: $reading) { lesson in
            LessonView(lesson: lesson)
        }
    }
}

/// The words of a matching board once paired: each with its meaning and its neighbours.
struct MatchRevealCard: View {
    let words: [Word]
    let right: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            ForEach(Array(words.enumerated()), id: \.element.id) { item, word in
                if item > 0 { Divider().overlay(Color.line) }
                VStack(alignment: .leading, spacing: 4) {
                    HStack(alignment: .firstTextBaseline, spacing: 8) {
                        Text(word.text).font(.serif(22))
                        Text(word.partOfSpeech)
                            .font(.serif(15, weight: .medium))
                            .foregroundStyle(Color.muted)
                        Spacer(minLength: 0)
                        Button {
                            Haptics.tap()
                            Speaker.shared.say(word.text)
                        } label: {
                            IconDisc(symbol: "speaker.wave.2.fill", color: .brandBlue, size: 30)
                        }
                        .buttonStyle(PressStyle())
                        .accessibilityLabel(tr("Listen to %@", word.text))
                    }
                    Text(word.meaning)
                        .font(.figtree(15))
                        .fixedSize(horizontal: false, vertical: true)
                    if !word.synonyms.isEmpty {
                        Text(tr("Synonyms") + ": " + word.synonyms.prefix(3).joined(separator: ", "))
                            .font(.figtree(13, .medium))
                            .foregroundStyle(Color.plum)
                    }
                }
            }
        }
        .padding(22)
        .frame(maxWidth: .infinity, alignment: .leading)
        .card(radius: 26)
        .overlay(alignment: .top) {
            Capsule()
                .fill(right ? Color.lagoon : Color.coral)
                .frame(width: 44, height: 5)
                .offset(y: -2.5)
        }
    }
}

/// The answer card fitting the question: a word, a quotation, or a whole board.
struct QuizRevealCard: View {
    let question: LevelQuestion
    let right: Bool

    var body: some View {
        if let quote = question.quote {
            QuoteRevealCard(quote: quote, right: right)
        } else if let idiom = question.idiom {
            IdiomRevealCard(idiom: idiom, right: right)
        } else if question.kind == .match, !question.pairs.isEmpty {
            MatchRevealCard(words: question.pairs, right: right)
        } else if let word = question.word {
            RevealCard(word: word, right: right)
        }
    }
}

// MARK: - A question on screen

/// The question's card and its answers, shared by the levels and the games:
/// a word, a definition, a sentence with a gap, a quotation, or the board.
struct QuizQuestionView: View {
    let question: LevelQuestion
    let picked: String?
    let onChoose: (String) -> Void
    /// For the matching board: whether every pair was found without a mistake.
    let onMatched: (Bool) -> Void

    var body: some View {
        VStack(spacing: 14) {
            if question.kind == .match {
                MatchBoard(words: question.pairs, onDone: onMatched)
            } else {
                promptCard
                if question.kind == .trueFalse || question.kind == .quoteTrue || question.kind == .wellUsed {
                    HStack(spacing: 10) {
                        ForEach(question.options, id: \.self) { option in
                            trueFalseButton(option)
                        }
                    }
                } else {
                    VStack(spacing: 10) {
                        ForEach(question.options, id: \.self) { option in
                            optionButton(option)
                        }
                    }
                }
            }
        }
        .animation(.spring(response: 0.3, dampingFraction: 0.6), value: picked)
    }

    private var isQuote: Bool { question.quote != nil }

    private var promptCard: some View {
        VStack(spacing: 12) {
            if isQuote {
                Image("obj_quill").resizable().scaledToFit().frame(height: 40).accessibilityHidden(true)
                Text(question.prompt)
                    .font(.serif(21, weight: .medium))
                    .multilineTextAlignment(.center)
                    .lineSpacing(3)
                    .fixedSize(horizontal: false, vertical: true)
                if question.kind != .quoteAuthor && question.kind != .quoteTrue, let author = question.quote?.author {
                    Text("— \(author)")
                        .font(.figtree(14, .semibold))
                        .foregroundStyle(Color.muted)
                }
            } else if question.kind == .listen, let word = question.word {
                Button {
                    Haptics.tap()
                    Speaker.shared.say(word.text)
                } label: {
                    Image(systemName: "speaker.wave.2.fill")
                        .font(.system(size: 32))
                        .foregroundStyle(.white)
                        .frame(width: 92, height: 92)
                        .background(Circle().fill(Color.brandBlue))
                        .contentShape(Circle())
                }
                .buttonStyle(PressStyle())
                .accessibilityLabel(tr("Play the word again"))
            } else if question.promptIsWord {
                Text(question.prompt)
                    .font(.slab(42))
                    .multilineTextAlignment(.center)
                    .lineLimit(2)
                    .minimumScaleFactor(0.5)
                if let word = question.word, !word.partOfSpeech.isEmpty {
                    Text(word.partOfSpeech)
                        .font(.serif(16, weight: .medium))
                        .foregroundStyle(Color.muted)
                }
            } else {
                Text(question.prompt)
                    .font(.serif(question.kind == .riddle ? 23 : 21, weight: question.kind == .riddle ? .bold : .medium))
                    .multilineTextAlignment(.center)
                    .lineSpacing(3)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .foregroundStyle(Color.ink)
        .padding(.horizontal, 22)
        .padding(.vertical, 26)
        .frame(maxWidth: .infinity, minHeight: 170)
        .background(RoundedRectangle(cornerRadius: 26, style: .continuous).fill(Color.blueTint))
        .overlay(alignment: .topLeading) {
            Text(tr(question.kindLabel).uppercased(with: Translations.locale))
                .font(.figtree(11, .bold))
                .scriptTracking(1.2)
                .foregroundStyle(Color.brandBlue)
                .padding(.horizontal, 10)
                .frame(height: 24)
                .background(Capsule().fill(Color.white))
                .padding(12)
        }
    }

    private func optionButton(_ option: String) -> some View {
        Button {
            onChoose(option)
        } label: {
            HStack(spacing: 12) {
                Text(option)
                    .font(.figtree(question.kind == .guess ? 16 : 17, question.kind == .guess ? .medium : .semibold))
                    .multilineTextAlignment(.leading)
                    .fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: .infinity, alignment: .leading)
                if let mark = mark(option) {
                    Image(systemName: mark.symbol)
                        .font(.system(size: 20, weight: .bold))
                        .foregroundStyle(mark.color)
                        .transition(.scale.combined(with: .opacity))
                }
            }
            .foregroundStyle(Color.ink)
            .padding(.horizontal, 18)
            .padding(.vertical, 15)
            .frame(minHeight: 58)
            .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(fill(option)))
            .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous)
                .strokeBorder(stroke(option), lineWidth: picked == nil ? 1.5 : 2))
            .background(RoundedRectangle(cornerRadius: 18, style: .continuous)
                .fill(stroke(option).opacity(picked == nil ? 1 : 0.6))
                .offset(y: 3))
            .contentShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
        }
        .buttonStyle(PressStyle())
        .disabled(picked != nil)
        .modifier(Shake(amount: picked == option && option != question.answer ? 1 : 0))
    }

    private func trueFalseButton(_ option: String) -> some View {
        let isTrue = option == question.options.first
        return Button {
            onChoose(option)
        } label: {
            VStack(spacing: 8) {
                Image(systemName: isTrue ? "checkmark" : "xmark")
                    .font(.system(size: 26, weight: .heavy))
                Text(option)
                    .font(.figtree(17, .bold))
            }
            .foregroundStyle(picked == nil ? (isTrue ? Color.lagoon : Color.coral) : Color.ink)
            .frame(maxWidth: .infinity)
            .frame(height: 110)
            .background(RoundedRectangle(cornerRadius: 22, style: .continuous).fill(fill(option)))
            .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous)
                .strokeBorder(picked == nil ? Color.line : stroke(option), lineWidth: 2))
            .overlay(alignment: .topTrailing) {
                if let mark = mark(option) {
                    Image(systemName: mark.symbol)
                        .font(.system(size: 20, weight: .bold))
                        .foregroundStyle(mark.color)
                        .padding(10)
                }
            }
            .contentShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
        }
        .buttonStyle(PressStyle())
        .disabled(picked != nil)
        .modifier(Shake(amount: picked == option && option != question.answer ? 1 : 0))
    }

    private func mark(_ option: String) -> (symbol: String, color: Color)? {
        guard picked != nil else { return nil }
        if option == question.answer { return ("checkmark.circle.fill", .lagoon) }
        if option == picked { return ("xmark.circle.fill", .coral) }
        return nil
    }

    private func fill(_ option: String) -> Color {
        guard picked != nil else { return .white }
        if option == question.answer { return Color.lagoon.opacity(0.12) }
        return option == picked ? Color.coral.opacity(0.1) : .white
    }

    private func stroke(_ option: String) -> Color {
        guard picked != nil else { return Color.line }
        if option == question.answer { return .lagoon }
        return option == picked ? .coral : Color.line
    }
}
