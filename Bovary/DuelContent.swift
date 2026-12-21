import Foundation

/// A small random generator that gives the same numbers from the same seed
/// on every phone (SplitMix64), so both players of a duel get the same
/// questions without the server storing them.
struct SeededRandom: RandomNumberGenerator {
    private var state: UInt64

    init(seed: UInt64) { state = seed == 0 ? 0x9E37_79B9_7F4A_7C15 : seed }

    mutating func next() -> UInt64 {
        state &+= 0x9E37_79B9_7F4A_7C15
        var z = state
        z = (z ^ (z >> 30)) &* 0xBF58_476D_1CE4_E5B9
        z = (z ^ (z >> 27)) &* 0x94D0_49BB_1331_11EB
        return z ^ (z >> 31)
    }

    mutating func below(_ bound: Int) -> Int {
        guard bound > 1 else { return 0 }
        return Int(next() % UInt64(bound))
    }

    /// A shuffle that does not depend on the system's own algorithm.
    mutating func shuffled<T>(_ items: [T]) -> [T] {
        var result = items
        guard result.count > 1 else { return result }
        for index in stride(from: result.count - 1, to: 0, by: -1) {
            result.swapAt(index, below(index + 1))
        }
        return result
    }
}

/// One question of a duel: four (or two) answers, one right.
struct DuelQuestion: Identifiable, Hashable {
    enum Category: String, CaseIterable {
        case word, speech, quote, expression

        /// A key of the strings files.
        var label: String {
            switch self {
            case .word: return "Words"
            case .speech: return "Speeches"
            case .quote: return "Quotes"
            case .expression: return "Expressions"
            }
        }

        /// The kit drawing of the category.
        var art: String {
            switch self {
            case .word: return "obj_book"
            case .speech: return "obj_bubble"
            case .quote: return "obj_quill"
            case .expression: return "obj_letter"
            }
        }
    }

    let id: String
    let category: Category
    /// Already translated.
    let prompt: String
    /// The word, quotation or expression asked about, shown large.
    let subject: String
    let choices: [String]
    let answer: Int
    /// A line shown after the answer: the meaning, the story, who said it.
    let explanation: String
}

/// Builds a duel's questions from the content bundled for the language being
/// learned. Everything is sorted by id before drawing, so the same seed gives
/// the same questions on any phone with the same content.
enum DuelQuestionBuilder {
    static let defaultCount = 10

    static func make(seed: UInt64, count: Int = defaultCount) -> [DuelQuestion] {
        var random = SeededRandom(seed: seed)
        let pools = Pools()
        // The categories in turn, starting at a random one, skipping those
        // with too little content in this language.
        var order = DuelQuestion.Category.allCases.filter { pools.available($0) }
        if order.isEmpty { return [] }
        order = random.shuffled(order)
        var questions: [DuelQuestion] = []
        var used = Set<String>()
        var attempts = 0
        while questions.count < count && attempts < count * 8 {
            let category = order[(questions.count + attempts) % order.count]
            attempts += 1
            guard let question = pools.question(category, random: &random), !used.contains(question.id) else { continue }
            used.insert(question.id)
            questions.append(question)
        }
        return questions
    }

    /// A random seed for a new duel, positive so it fits the server's bigint.
    static func newSeed() -> UInt64 {
        UInt64.random(in: 1...UInt64(Int64.max))
    }

    // MARK: - The content

    private struct Pools {
        let words: [Word]
        let speeches: [Lesson]
        let quotes: [Lesson]
        let idioms: [Idiom]

        init() {
            // The bundled list, not a downloaded copy, so both phones draw from the same words.
            words = DuelQuestionBuilder.bundledWords()
                .filter { !$0.meaning.isEmpty }
                .sorted { $0.text < $1.text }
            let lessons = LessonCatalog.all.sorted { $0.id < $1.id }
            speeches = lessons.filter { $0.kind == .speech && DuelQuestionBuilder.year(of: $0) != nil }
            quotes = lessons.filter { $0.kind == .quote && DuelQuestionBuilder.quotation(of: $0) != nil
                && !DuelQuestionBuilder.author(of: $0).isEmpty }
            idioms = ExpressionCatalog.all.sorted { $0.id < $1.id }
        }

        func available(_ category: DuelQuestion.Category) -> Bool {
            switch category {
            case .word: return words.count >= 8
            case .speech: return speeches.count >= 4
            case .quote: return Set(quotes.map { DuelQuestionBuilder.author(of: $0) }).count >= 4
            case .expression: return idioms.count >= 4
            }
        }

        func question(_ category: DuelQuestion.Category, random: inout SeededRandom) -> DuelQuestion? {
            switch category {
            case .word: return wordQuestion(&random)
            case .speech: return speechQuestion(&random)
            case .quote: return quoteQuestion(&random)
            case .expression: return expressionQuestion(&random)
            }
        }

        /// "What does « sibyllin » mean?", or the other way round.
        private func wordQuestion(_ random: inout SeededRandom) -> DuelQuestion? {
            let word = words[random.below(words.count)]
            var others: [Word] = []
            var guardCount = 0
            while others.count < 3 && guardCount < 40 {
                guardCount += 1
                let other = words[random.below(words.count)]
                if other.text != word.text && other.meaning != word.meaning && !others.contains(other) {
                    others.append(other)
                }
            }
            guard others.count == 3 else { return nil }
            let reversed = random.below(3) == 0
            let options = random.shuffled([word] + others)
            guard let answer = options.firstIndex(of: word) else { return nil }
            if reversed {
                return DuelQuestion(
                    id: "w2-\(word.text)", category: .word,
                    prompt: tr("Which word means this?"),
                    subject: DuelQuestionBuilder.clean(word.meaning),
                    choices: options.map(\.text), answer: answer,
                    explanation: DuelQuestionBuilder.clean(word.example))
            }
            return DuelQuestion(
                id: "w-\(word.text)", category: .word,
                prompt: tr("What does this word mean?"),
                subject: word.text,
                choices: options.map { DuelQuestionBuilder.clean($0.meaning) }, answer: answer,
                explanation: DuelQuestionBuilder.clean(word.example))
        }

        /// "In which year was this speech given?"
        private func speechQuestion(_ random: inout SeededRandom) -> DuelQuestion? {
            let lesson = speeches[random.below(speeches.count)]
            guard let year = DuelQuestionBuilder.year(of: lesson) else { return nil }
            // Three wrong years around the right one, never the same.
            var years: Set<Int> = [year]
            let spreads = [3, 7, 12, 20, 35, 50]
            var tries = 0
            while years.count < 4 && tries < 30 {
                tries += 1
                let spread = spreads[random.below(spreads.count)]
                let candidate = year + (random.below(2) == 0 ? spread : -spread) + random.below(3) - 1
                if candidate != year && candidate > 0 && candidate <= 2025 { years.insert(candidate) }
            }
            guard years.count == 4 else { return nil }
            let options = random.shuffled(Array(years).sorted())
            guard let answer = options.firstIndex(of: year) else { return nil }
            let speaker = DuelQuestionBuilder.author(of: lesson)
            return DuelQuestion(
                id: "s-\(lesson.id)", category: .speech,
                prompt: tr("In which year was this speech given?"),
                subject: speaker.isEmpty ? lesson.title : "\(lesson.title) · \(speaker)",
                choices: options.map { "\($0)" }, answer: answer,
                explanation: DuelQuestionBuilder.clean(lesson.hook))
        }

        /// "Who said it?"
        private func quoteQuestion(_ random: inout SeededRandom) -> DuelQuestion? {
            let lesson = quotes[random.below(quotes.count)]
            guard let text = DuelQuestionBuilder.quotation(of: lesson) else { return nil }
            let author = DuelQuestionBuilder.author(of: lesson)
            let authors = Array(Set(quotes.map { DuelQuestionBuilder.author(of: $0) })).sorted()
            var others: [String] = []
            var tries = 0
            while others.count < 3 && tries < 40 {
                tries += 1
                let other = authors[random.below(authors.count)]
                if other != author && !others.contains(other) { others.append(other) }
            }
            guard others.count == 3 else { return nil }
            let options = random.shuffled([author] + others)
            guard let answer = options.firstIndex(of: author) else { return nil }
            return DuelQuestion(
                id: "q-\(lesson.id)", category: .quote,
                prompt: tr("Who said it?"),
                subject: "« \(text) »",
                choices: options, answer: answer,
                explanation: DuelQuestionBuilder.clean(lesson.hook))
        }

        /// "What does this expression mean?"
        private func expressionQuestion(_ random: inout SeededRandom) -> DuelQuestion? {
            let idiom = idioms[random.below(idioms.count)]
            var others: [Idiom] = []
            var tries = 0
            while others.count < 3 && tries < 40 {
                tries += 1
                let other = idioms[random.below(idioms.count)]
                if other.id != idiom.id && !others.contains(other) { others.append(other) }
            }
            guard others.count == 3 else { return nil }
            let options = random.shuffled([idiom] + others)
            guard let answer = options.firstIndex(of: idiom) else { return nil }
            return DuelQuestion(
                id: "e-\(idiom.id)", category: .expression,
                prompt: tr("What does this expression mean?"),
                subject: idiom.expression,
                choices: options.map { DuelQuestionBuilder.clean($0.meaning) }, answer: answer,
                explanation: DuelQuestionBuilder.clean(idiom.today))
        }
    }

    private static var wordCache: (language: String, words: [Word])?

    /// The words bundled with the app for the language being learned.
    static func bundledWords() -> [Word] {
        let language = Translations.language
        if let wordCache, wordCache.language == language.rawValue { return wordCache.words }
        let name = language == .english ? "words" : "words_\(language.rawValue)"
        var words: [Word] = []
        if let url = Bundle.main.url(forResource: name, withExtension: "json"),
           let data = try? Data(contentsOf: url) {
            words = (try? JSONDecoder().decode([Word].self, from: data)) ?? []
        }
        if words.isEmpty { words = Catalog.all }
        wordCache = (language.rawValue, words)
        return words
    }

    // MARK: - Reading the lessons

    /// The year of a speech: the first four-digit number of its handwritten
    /// line ("Martin Luther King, 1963"), else of its title card's kicker.
    static func year(of lesson: Lesson) -> Int? {
        let places = [lesson.hand] + lesson.steps.compactMap(\.kicker)
        for place in places {
            if let year = firstYear(in: place) { return year }
        }
        return nil
    }

    private static func firstYear(in text: String) -> Int? {
        guard let range = text.range(of: "(?<![0-9])(1[0-9]{3}|20[0-2][0-9])(?![0-9])", options: .regularExpression) else {
            return nil
        }
        return Int(text[range])
    }

    /// Who said it: the handwritten line up to its first comma or dot.
    static func author(of lesson: Lesson) -> String {
        let hand = lesson.hand
        let cut = hand.split(whereSeparator: { $0 == "," || $0 == "·" }).first.map(String.init) ?? hand
        return cut.trimmingCharacters(in: .whitespaces)
    }

    /// The quotation of a quote lesson, without its marks, kept short enough to read in time.
    static func quotation(of lesson: Lesson) -> String? {
        guard let step = lesson.steps.first(where: { $0.type == "quote" }) else { return nil }
        let raw = step.quote ?? step.text ?? ""
        var text = clean(raw)
        for mark in ["«", "»", "“", "”", "„", "\"", "「", "」"] {
            text = text.replacingOccurrences(of: mark, with: "")
        }
        text = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !text.isEmpty, text.count <= 220 else { return nil }
        return text
    }

    /// Without the markdown the lessons use (**bold**, *italic*, ==highlight==).
    static func clean(_ text: String) -> String {
        var result = text
        for mark in ["**", "==", "*", "_"] {
            result = result.replacingOccurrences(of: mark, with: "")
        }
        return result.trimmingCharacters(in: .whitespacesAndNewlines)
    }
}
