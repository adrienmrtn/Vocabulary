import WidgetKit
import SwiftUI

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

/// The word of the day, on the Home Screen and on the Lock Screen.
///
/// The widget carries its own copy of the catalogue (`words.json`, written by
/// `content/build_catalog.py`) and picks the day's word with the same rule as
/// the app's word of the day (`Catalog.wordOfTheDay` in the app), so it needs
/// nothing from the app and both show the same word.
///
/// The language learned and the widget's colour are chosen in the app, which
/// shares them through the App Group's defaults. Until the member has opened
/// the app (or if the App Group is missing), the widget follows the device's
/// language and stays blue.

struct DayWord: Decodable {
    let lemma: String
    let partOfSpeech: String
    let definition: String
    /// Whether the word has an illustrated lesson (`content/mark_widget_lessons.py`).
    var lesson: Bool?

    enum CodingKeys: String, CodingKey {
        case lemma, lesson
        case partOfSpeech = "part_of_speech"
        case definition
    }

    /// The meaning with its part of speech, as the app shows it.
    var meaning: String { "(\(partOfSpeech)) \(definition)" }
}

enum WidgetCatalog {
    /// The widget's name and description per language (`texts.json`, written by
    /// `content/build_catalog.py` from the app's interface texts).
    private static let texts: [String: [String: String]] = {
        guard let url = Bundle.main.url(forResource: "texts", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let texts = try? JSONDecoder().decode([String: [String: String]].self, from: data) else {
            return [:]
        }
        return texts
    }()

    /// Shared with the app. Keep in step with `WidgetSettings` in the app.
    private static var shared: UserDefaults? { UserDefaults(suiteName: "group.com.vikstudios.bovary") }

    /// The device's language when the app teaches it, English otherwise.
    static var deviceLanguage: String {
        let preferred = Locale.preferredLanguages.first ?? "en"
        var code = String(preferred.prefix(2))
        if code == "pt" {
            code = preferred.contains("PT") ? "pt-PT" : "pt-BR"
        } else if code == "no" || code == "nn" {
            code = "nb"
        } else if code == "iw" {
            code = "he"
        } else if code == "zh" {
            // The script when it is given, the country otherwise: "zh-Hant-TW", "zh-HK"…
            let parts = preferred.split(separator: "-").map(String.init)
            let traditional = parts.contains("Hant")
                || (!parts.contains("Hans") && !Set(["TW", "HK", "MO"]).isDisjoint(with: parts))
            code = traditional ? "zh-Hant" : "zh-Hans"
        } else if code == "es" {
            // Latin America's Spanish: "es-MX", "es-419"… or plain "es" in a Latin American region.
            let latin: Set<String> = ["419", "MX", "AR", "CO", "CL", "PE", "VE", "EC", "GT", "CU", "BO", "DO",
                                      "HN", "PY", "SV", "NI", "CR", "PA", "UY", "PR", "US"]
            let parts = preferred.split(separator: "-").map(String.init)
            let region = parts.count > 1 ? parts.last! : (Locale.current.region?.identifier ?? "")
            if latin.contains(region) { code = "es-419" }
        }
        return texts[code] == nil ? "en" : code
    }

    /// The language chosen in the app, read again at every refresh.
    static var language: String {
        if let chosen = shared?.string(forKey: "widgetLanguage"), texts[chosen] != nil {
            return chosen
        }
        return deviceLanguage
    }

    /// The colour chosen in the app: an index into `WidgetPalette.colors`.
    static var color: Int {
        min(max(shared?.integer(forKey: "widgetColor") ?? 0, 0), WidgetPalette.colors.count - 1)
    }

    static func heading(for language: String) -> String {
        let name = texts[language]?["name"] ?? "Word of the day"
        // Scripts without capitals (Arabic, Hebrew, Chinese, Japanese, Korean) are left as they are.
        return ["ar", "he", "ja", "zh-Hans", "zh-Hant", "ko"].contains(language) ? name : name.uppercased(with: Locale(identifier: language))
    }

    // The widget gallery is shown in the device's language.
    static var displayName: String { texts[deviceLanguage]?["name"] ?? "Word of the day" }
    static var summary: String { texts[deviceLanguage]?["summary"] ?? "A new word every day, with its meaning." }

    static func words(for language: String) -> [DayWord] {
        guard let url = Bundle.main.url(forResource: language == "en" ? "words" : "words_\(language)",
                                        withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let words = try? JSONDecoder().decode([DayWord].self, from: data) else { return [] }
        // The word of the day always has a lesson, which a tap opens.
        let told = words.filter { $0.lesson == true }
        return told.isEmpty ? words : told
    }

    /// Twenty words further each day, or the next step that goes through the
    /// whole list before a word comes back. As `Catalog.dayStep` in the app.
    private static func step(through count: Int) -> Int {
        func divisor(_ a: Int, _ b: Int) -> Int { b == 0 ? a : divisor(b, a % b) }
        var step = 20
        while divisor(step, count) != 1 { step += 1 }
        return step
    }

    static let fallback = DayWord(lemma: "ephemeral", partOfSpeech: "adj.", definition: "Lasting for a very short time")

    /// The word of the day: it changes at local midnight. Keep in step with
    /// `Catalog.wordOfTheDay` in the app, which reads the same bundled list.
    static func word(on date: Date, among words: [DayWord]) -> DayWord {
        guard !words.isEmpty else { return fallback }
        let day = DayNumber.of(date)
        return words[(day * step(through: words.count)) % words.count]
    }

    /// The entries for some days, with the settings as they are now.
    static func entries(on dates: [Date]) -> [WordEntry] {
        let code = language
        let catalogue = words(for: code)
        let title = heading(for: code)
        let chosen = color
        return dates.map {
            WordEntry(date: $0, word: word(on: $0, among: catalogue), heading: title, color: chosen, language: code)
        }
    }
}

/// Background and text colours. Keep in step with `WidgetSettings.colors` in the app.
enum WidgetPalette {
    private static func rgb(_ hex: UInt32) -> Color {
        Color(red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255,
              blue: Double(hex & 0xFF) / 255)
    }

    private static let ink = rgb(0x1B1A2E)

    static let colors: [(background: Color, text: Color)] = [
        (rgb(0x3259AE), .white), (rgb(0xFFF8F4), ink), (rgb(0xF54B40), .white), (rgb(0xFAB128), ink),
        (rgb(0xE4F06A), ink), (rgb(0x762C89), .white), (rgb(0x1F8A8C), .white), (rgb(0xF9A8D4), ink)
    ]
}

struct WordEntry: TimelineEntry {
    let date: Date
    let word: DayWord
    let heading: String
    let color: Int
    var language: String = "en"

    /// Arabic and Hebrew read from right to left.
    var isRightToLeft: Bool { language == "ar" || language == "he" }

    /// What a tap opens: the lesson of the word shown (`WordLink` in the app).
    var link: URL? {
        var parts = URLComponents()
        parts.scheme = "bovary"
        parts.host = "word"
        parts.queryItems = [URLQueryItem(name: "lemma", value: word.lemma), URLQueryItem(name: "language", value: language)]
        return parts.url
    }
}

struct WordProvider: TimelineProvider {
    func placeholder(in context: Context) -> WordEntry {
        // The placeholder is drawn redacted; it still takes the chosen language's word and heading.
        WidgetCatalog.entries(on: [Date()])[0]
    }

    func getSnapshot(in context: Context, completion: @escaping (WordEntry) -> Void) {
        completion(WidgetCatalog.entries(on: [Date()])[0])
    }

    /// One entry per day for the coming week, each starting at midnight.
    func getTimeline(in context: Context, completion: @escaping (Timeline<WordEntry>) -> Void) {
        let calendar = Calendar.current
        let today = calendar.startOfDay(for: Date())
        let days = (0..<7).compactMap { calendar.date(byAdding: .day, value: $0, to: today) }
        completion(Timeline(entries: WidgetCatalog.entries(on: days), policy: .atEnd))
    }
}

struct WordWidgetView: View {
    @Environment(\.widgetFamily) private var family
    let entry: WordEntry

    private var style: (background: Color, text: Color) { WidgetPalette.colors[entry.color] }

    var body: some View {
        content
            .widgetURL(entry.link)
            .environment(\.layoutDirection, entry.isRightToLeft ? .rightToLeft : .leftToRight)
            .environment(\.locale, Locale(identifier: entry.language))
            .containerBackground(for: .widget) {
                if family == .systemSmall || family == .systemMedium {
                    style.background
                } else {
                    Color.clear
                }
            }
    }

    @ViewBuilder
    private var content: some View {
        switch family {
        case .accessoryInline:
            Text("\(entry.word.lemma): \(entry.word.definition)")
        case .accessoryRectangular:
            VStack(alignment: .leading, spacing: 1) {
                Text(entry.word.lemma)
                    .font(.system(.headline, design: .serif))
                    .widgetAccentable()
                Text(entry.word.meaning)
                    .font(.caption)
                    .lineLimit(2)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        default:
            VStack(alignment: .leading, spacing: 6) {
                Text(entry.heading)
                    .font(.system(size: 10, weight: .bold))
                    .tracking(entry.language == "ar" ? 0 : 1)
                    .opacity(0.8)
                Text(entry.word.lemma)
                    .font(.system(size: family == .systemMedium ? 30 : 24, weight: .bold, design: .serif))
                    .minimumScaleFactor(0.6)
                    .lineLimit(1)
                Text(entry.word.meaning)
                    .font(.system(size: family == .systemMedium ? 15 : 13))
                    .lineLimit(family == .systemMedium ? 3 : 4)
                Spacer(minLength: 0)
            }
            .foregroundStyle(style.text)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        }
    }
}

struct WordOfTheDayWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "WordOfTheDay", provider: WordProvider()) { entry in
            WordWidgetView(entry: entry)
        }
        .configurationDisplayName(WidgetCatalog.displayName)
        .description(WidgetCatalog.summary)
        .supportedFamilies([.systemSmall, .systemMedium, .accessoryRectangular, .accessoryInline])
    }
}

@main
struct BovaryWidgets: WidgetBundle {
    var body: some Widget {
        WordOfTheDayWidget()
    }
}
