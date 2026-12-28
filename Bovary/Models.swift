import SwiftUI
import Foundation

/// The number of a day, the same on every phone and on Android: the days since
/// 1 January of the year 1, at the phone's own clock. Counted here, because the
/// system's answer changes with its version and with the calendar chosen in the
/// settings (Japanese, Buddhist…).
enum DayNumber {
    static func of(_ date: Date) -> Int {
        let local = date.timeIntervalSince1970 + Double(TimeZone.current.secondsFromGMT(for: date))
        return Int((local / 86_400).rounded(.down)) + 719_163
    }
}

/// One entry of the catalogue, as stored in the bundled `words.json`.
struct Word: Identifiable, Hashable, Decodable {
    let text: String
    let level: Int
    let partOfSpeech: String
    let pronunciation: String
    let meaning: String
    let example: String
    let synonyms: [String]
    let origin: String
    /// A sentence from a public-domain book that uses the word, when one was found.
    let quote: String?
    let quoteSource: String?
    /// Topic slugs, best fit first.
    let topics: [String]?

    var id: String { text }

    /// The meaning with its part of speech, as shown under the word.
    var definition: String { "(\(partOfSpeech)) \(meaning)" }

    enum CodingKeys: String, CodingKey {
        case text = "lemma"
        case level
        case partOfSpeech = "part_of_speech"
        case pronunciation = "ipa"
        case meaning = "definition"
        case example
        case synonyms
        case origin
        case quote
        case quoteSource = "quote_source"
        case topics
    }

    /// The words shown today in the feed and used by the quizzes.
    static var samples: [Word] { Catalog.feed }
}

/// The word catalogue of the chosen language. The copy last downloaded from
/// Supabase is used when there is one; otherwise the file bundled with the app
/// (built by `content/build_catalog.py`): `words.json` for English,
/// `words_<code>.json` for the others.
enum Catalog {
    private static var words: [Word] = load()
    private static var byLemma: [String: Word] = index(words)
    private static var todaysFeed: (key: String, words: [Word])?

    static var all: [Word] { words }

    /// Called when the member changes language.
    static func reload() {
        words = load()
        byLemma = index(words)
        todaysFeed = nil
    }

    static func word(for lemma: String) -> Word? {
        byLemma[lemma]
    }

    /// Twenty words for today. The selection changes each day, stays the same all
    /// day, and steps through the catalogue so that levels are mixed.
    static var feed: [Word] {
        let day = DayNumber.of(Date())
        let key = "\(Translations.language.rawValue)-\(day)"
        if let todaysFeed, todaysFeed.key == key {
            return todaysFeed.words
        }
        let count = all.count
        var step = 37
        while greatestCommonDivisor(step, count) != 1 {
            step += 1
        }
        let start = (day * dayStep(through: count)) % count
        let chosen = (0..<min(20, count)).map { all[(start + $0 * step) % count] }
        todaysFeed = (key, chosen)
        return chosen
    }

    /// The word of the day: one word for everyone, the same all day, which
    /// changes at local midnight. It is the word the widget shows: the widget
    /// picks `words[(day * dayStep) % count]` from its copy of the bundled file
    /// (`WidgetCatalog.word(on:among:)`), so the pick is made here in the same
    /// list, the bundled one, and not in a downloaded catalogue whose length
    /// may differ. Keep both rules in step.
    static func wordOfTheDay(on date: Date = Date()) -> Word {
        let lemmas = dayLemmas()
        let day = DayNumber.of(date)
        if !lemmas.isEmpty, let found = Self.word(for: lemmas[(day * dayStep(through: lemmas.count)) % lemmas.count]) {
            return found
        }
        let catalogue = all
        return catalogue.isEmpty ? fallback : catalogue[(day * dayStep(through: catalogue.count)) % catalogue.count]
    }

    /// Twenty words further each day, or the next step that goes through the
    /// whole list before a word comes back.
    static func dayStep(through count: Int) -> Int {
        var step = 20
        while greatestCommonDivisor(step, count) != 1 { step += 1 }
        return step
    }

    /// The bundled words that have an illustrated lesson, the only ones that
    /// become the word of the day; all of them in a language without lessons.
    private static func dayLemmas() -> [String] {
        let all = bundledLemmas()
        let told = all.filter { LessonCatalog.word($0) != nil }
        return told.isEmpty ? all : told
    }

    /// Whether this is today's word of the day.
    static func isWordOfTheDay(_ lemma: String) -> Bool {
        wordOfTheDay().text == lemma
    }

    /// The lemmas of the bundled file, in its order, read once per language.
    private static var bundledOrder: (language: String, lemmas: [String])?

    private struct Lemma: Decodable {
        let lemma: String
    }

    private static func bundledLemmas() -> [String] {
        let language = Translations.language
        if let bundledOrder, bundledOrder.language == language.rawValue {
            return bundledOrder.lemmas
        }
        let file = language == .english ? "words" : "words_\(language.rawValue)"
        var lemmas: [String] = []
        if let url = Bundle.main.url(forResource: file, withExtension: "json"),
           let data = try? Data(contentsOf: url),
           let decoded = try? JSONDecoder().decode([Lemma].self, from: data) {
            lemmas = decoded.map(\.lemma)
        }
        bundledOrder = (language.rawValue, lemmas)
        return lemmas
    }

    private static func greatestCommonDivisor(_ a: Int, _ b: Int) -> Int {
        b == 0 ? a : greatestCommonDivisor(b, a % b)
    }

    /// The words dealt on the first page of the onboarding: rare, striking
    /// ones, the kind that makes someone want to know more. Chosen by hand
    /// where a list exists; elsewhere, taken among the hardest of the language.
    static var showcase: [Word] {
        let picked = (showcaseLemmas[Translations.language.rawValue] ?? []).compactMap { word(for: $0) }
        if picked.count >= 5 {
            return picked
        }
        let rare = all.filter { $0.level == 3 }
        let pool = rare.count >= 5 ? rare : all
        let step = max(1, pool.count / 8)
        return stride(from: 0, to: pool.count, by: step).prefix(8).map { pool[$0] }
    }

    private static let showcaseLemmas: [String: [String]] = [
        "en": ["petrichor", "sesquipedalian", "schadenfreude", "mellifluous", "halcyon", "quixotic",
               "ineffable", "pulchritude"],
        "fr": ["sibyllin", "thuriféraire", "pusillanime", "atrabilaire", "dithyrambique", "ineffable",
               "zizanie", "palinodie"]
    ]

    /// The word used in the onboarding preview card.
    static var featured: Word {
        let lemma = featuredLemmas[Translations.language.rawValue]
        return all.first { $0.text == lemma } ?? all[0]
    }

    /// One showcase word per language, written by `content/build_catalog.py`.
    private static let featuredLemmas: [String: String] = {
        guard let url = Bundle.main.url(forResource: "featured", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let lemmas = try? JSONDecoder().decode([String: String].self, from: data) else {
            return [:]
        }
        return lemmas
    }()

    private static func index(_ words: [Word]) -> [String: Word] {
        Dictionary(words.map { ($0.text, $0) }, uniquingKeysWith: { first, _ in first })
    }

    private static func load() -> [Word] {
        let language = Translations.language
        let file = language == .english ? "words" : "words_\(language.rawValue)"
        var bundled: [Word] = []
        if let url = Bundle.main.url(forResource: file, withExtension: "json"),
           let data = try? Data(contentsOf: url),
           let words = try? JSONDecoder().decode([Word].self, from: data) {
            bundled = words
        }
        if let data = try? Data(contentsOf: Backend.catalogCacheURL(for: language)),
           let words = try? JSONDecoder().decode([Word].self, from: data),
           !words.isEmpty {
            // The download comes in no particular order, and the feed and the
            // widget pick the day's words by position: follow the bundled
            // file's order, which is the one the widget has. Words the bundle
            // does not know go last, in alphabetical order.
            var rank: [String: Int] = [:]
            for (position, word) in bundled.enumerated() where rank[word.text] == nil {
                rank[word.text] = position
            }
            // Words the app ships that the download does not have yet stay: an
            // update can bring words before they are published online.
            let downloaded = Set(words.map(\.text))
            let merged = words + bundled.filter { !downloaded.contains($0.text) }
            return merged.sorted { first, second in
                switch (rank[first.text], rank[second.text]) {
                case let (a?, b?): return a < b
                case (_?, nil): return true
                case (nil, _?): return false
                case (nil, nil): return first.text < second.text
                }
            }
        }
        return bundled.isEmpty ? [fallback] : bundled
    }

    /// Shown only if the bundled file is missing or unreadable.
    private static let fallback = Word(
        text: "ephemeral", level: 2, partOfSpeech: "adj.", pronunciation: "ɪˈfɛmɚəl",
        meaning: "Lasting for a very short time",
        example: "The beauty of cherry blossoms is ephemeral, gone within a week.",
        synonyms: ["fleeting", "transient", "brief"],
        origin: "From Greek ephēmeros, meaning “lasting only a day.”",
        quote: nil, quoteSource: nil, topics: ["nature"]
    )
}

struct Topic: Identifiable, Hashable {
    let slug: String
    let name: String
    let locked: Bool

    var id: String { slug }

    /// The topic's isometric drawing.
    var art: String { "iso_\(slug)" }

    /// Kept for subscribers, and the member is not one. The one rule every
    /// screen follows: the feed's filters, the Topics tab and the games.
    var isLocked: Bool {
        locked && !Subscriptions.shared.isPremium
    }

    /// The catalogue words tagged with this topic.
    var words: [Word] {
        Catalog.all.filter { $0.topics?.contains(slug) == true }
    }

    /// Keep in step with TOPICS in `content/push_catalog.py`.
    static let all: [Topic] = [
        Topic(slug: "emotions", name: "Emotions", locked: false),
        Topic(slug: "character", name: "Character", locked: true),
        Topic(slug: "persuasion", name: "Persuasion", locked: true),
        Topic(slug: "debate", name: "Debate", locked: true),
        Topic(slug: "business", name: "Business", locked: true),
        Topic(slug: "literature", name: "Literature", locked: true),
        Topic(slug: "science", name: "Science", locked: true),
        Topic(slug: "nature", name: "Nature", locked: true),
        Topic(slug: "travel", name: "Travel", locked: true),
        Topic(slug: "society", name: "Society", locked: true)
    ]
}

/// The app's public pages, on the publisher's site.
enum Links {
    static let terms = URL(string: "https://vikstudios.com/bovary/terms")!
    static let privacy = URL(string: "https://vikstudios.com/bovary")!
    static let support = URL(string: "https://vikstudios.com/bovary/support")!
    /// A new idea for the app, written to the team.
    static let suggest = URL(string: "mailto:support@vikstudios.com?subject=Bovary%20-%20Feature%20suggestion")!
    /// The ambassadors' programme of the studio.
    static let ambassador = URL(string: "https://join.vikstudios.com")!
    /// The link shared with a word: it leads to the App Store.
    static let share = URL(string: "https://taap.it/bovary")!
    /// The studio's other apps.
    static let sophia = URL(string: "https://taap.it/sophia.culture")!
    static let artura = URL(string: "https://taap.it/artura")!
}

/// The characters and backgrounds a member can combine into an app icon.
enum IconOptions {
    /// The first character on the first background is the icon the app ships with
    /// ("AppIcon"); every other pair is the alternate set "Icon-<character>-<background>".
    static let characters: [(name: String, image: String)] = [
        ("Bovary", "char_bovary"),
        ("Gustave Flaubert", "char_flaubert"),
        ("George Sand", "char_sand"),
        ("Jane Austen", "char_austen"),
        ("Virginia Woolf", "char_woolf"),
        ("Mary Shelley", "char_shelley"),
        ("Emily Dickinson", "char_dickinson")
    ]

    static let backgrounds: [(name: String, color: Color)] = [
        ("Mint", Color(hex: 0xEAF2FF)),
        ("Cream", Color(hex: 0xFFF8F4)),
        ("Coral", Color(hex: 0xF54B40)),
        ("Mustard", Color(hex: 0xFAB128)),
        ("Lime", Color(hex: 0xE4F06A)),
        ("Purple", Color(hex: 0x762C89)),
        ("Teal", Color(hex: 0x0061EF)),
        ("Pink", Color(hex: 0xF9A8D4))
    ]
}

struct VoiceOption: Identifiable {
    let id: String
    let name: String

    /// The voices of the language being learned.
    static var all: [VoiceOption] {
        switch Translations.language {
        case .english:
            return [
                VoiceOption(id: "en-US", name: "American"),
                VoiceOption(id: "en-GB", name: "British"),
                VoiceOption(id: "en-AU", name: "Australian")
            ]
        case .french:
            return [
                VoiceOption(id: "fr-FR", name: "France"),
                VoiceOption(id: "fr-CA", name: "Canada")
            ]
        case .spanishLatAm:
            return [
                VoiceOption(id: "es-MX", name: "Mexico"),
                VoiceOption(id: "es-US", name: "United States")
            ]
        case .spanish:
            return [
                VoiceOption(id: "es-ES", name: "Spain"),
                VoiceOption(id: "es-MX", name: "Mexico")
            ]
        default:
            // One voice: it is named after the language itself.
            let language = Translations.language
            return [VoiceOption(id: language.defaultVoice, name: language.name)]
        }
    }
}
