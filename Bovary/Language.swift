import SwiftUI
import UIKit

/// The languages the app teaches. One choice sets the word catalogue and the
/// interface together: a member who learns French words reads the app in French.
enum AppLanguage: String, CaseIterable, Identifiable {
    case english = "en"
    case french = "fr"
    case spanish = "es"
    case spanishLatAm = "es-419"
    case italian = "it"
    case german = "de"
    case portugueseBrazil = "pt-BR"
    case portuguesePortugal = "pt-PT"
    case dutch = "nl"
    case swedish = "sv"
    case danish = "da"
    case norwegian = "nb"
    case finnish = "fi"
    case estonian = "et"
    case latvian = "lv"
    case lithuanian = "lt"
    case polish = "pl"
    case czech = "cs"
    case slovak = "sk"
    case slovenian = "sl"
    case croatian = "hr"
    case bulgarian = "bg"
    case hungarian = "hu"
    case romanian = "ro"
    case greek = "el"
    case russian = "ru"
    case turkish = "tr"
    case arabic = "ar"
    case hebrew = "he"
    case japanese = "ja"
    case chinese = "zh-Hans"
    /// Taiwan's and Hong Kong's characters.
    case chineseTraditional = "zh-Hant"
    case korean = "ko"

    var id: String { rawValue }

    /// The language's own name (never translated), its flag, and the voice used
    /// until the member picks one.
    private var details: (name: String, flag: String, voice: String) {
        switch self {
        case .english: return ("English", "🇬🇧", "en-US")
        case .french: return ("Français", "🇫🇷", "fr-FR")
        case .spanish: return ("Español", "🇪🇸", "es-ES")
        case .spanishLatAm: return ("Español (Latinoamérica)", "🇲🇽", "es-MX")
        case .italian: return ("Italiano", "🇮🇹", "it-IT")
        case .german: return ("Deutsch", "🇩🇪", "de-DE")
        case .portugueseBrazil: return ("Português (Brasil)", "🇧🇷", "pt-BR")
        case .portuguesePortugal: return ("Português (Portugal)", "🇵🇹", "pt-PT")
        case .dutch: return ("Nederlands", "🇳🇱", "nl-NL")
        case .swedish: return ("Svenska", "🇸🇪", "sv-SE")
        case .danish: return ("Dansk", "🇩🇰", "da-DK")
        case .norwegian: return ("Norsk", "🇳🇴", "nb-NO")
        case .finnish: return ("Suomi", "🇫🇮", "fi-FI")
        case .estonian: return ("Eesti", "🇪🇪", "et-EE")
        case .latvian: return ("Latviešu", "🇱🇻", "lv-LV")
        case .lithuanian: return ("Lietuvių", "🇱🇹", "lt-LT")
        case .polish: return ("Polski", "🇵🇱", "pl-PL")
        case .czech: return ("Čeština", "🇨🇿", "cs-CZ")
        case .slovak: return ("Slovenčina", "🇸🇰", "sk-SK")
        case .slovenian: return ("Slovenščina", "🇸🇮", "sl-SI")
        case .croatian: return ("Hrvatski", "🇭🇷", "hr-HR")
        case .bulgarian: return ("Български", "🇧🇬", "bg-BG")
        case .hungarian: return ("Magyar", "🇭🇺", "hu-HU")
        case .romanian: return ("Română", "🇷🇴", "ro-RO")
        case .greek: return ("Ελληνικά", "🇬🇷", "el-GR")
        case .russian: return ("Русский", "🇷🇺", "ru-RU")
        case .turkish: return ("Türkçe", "🇹🇷", "tr-TR")
        case .arabic: return ("العربية", "🇸🇦", "ar-SA")
        case .hebrew: return ("עברית", "🇮🇱", "he-IL")
        case .japanese: return ("日本語", "🇯🇵", "ja-JP")
        case .chinese: return ("简体中文", "🇨🇳", "zh-CN")
        // Read in Taiwan, in Hong Kong and in Macau: no country's flag.
        case .chineseTraditional: return ("繁體中文", "🌏", "zh-TW")
        case .korean: return ("한국어", "🇰🇷", "ko-KR")
        }
    }

    var name: String { details.name }
    var flag: String { details.flag }
    /// The round flag drawn for the language, in the style of the badges.
    var flagImage: String { "flag_" + rawValue.replacingOccurrences(of: "-", with: "_") }
    var defaultVoice: String { details.voice }

    /// Chinese, Japanese and Korean: square characters, set without capitals,
    /// italics or letter spacing.
    var isCJK: Bool { isUnspaced || self == .korean }

    /// Chinese and Japanese put no space between words.
    var isUnspaced: Bool { self == .japanese || self == .chinese || self == .chineseTraditional }

    /// The language a variant borrows from where it has nothing of its own
    /// (names of the leagues, duel texts, small tables): Spain's Spanish for
    /// Latin America's.
    var base: String { self == .spanishLatAm ? "es" : rawValue }

    /// The countries whose Spanish is Latin America's (and the United States').
    static let latinAmericanRegions: Set<String> = [
        "419", "MX", "AR", "CO", "CL", "PE", "VE", "EC", "GT", "CU", "BO", "DO", "HN", "PY", "SV", "NI",
        "CR", "PA", "UY", "PR", "US"
    ]

    /// Arabic and Hebrew are laid out from right to left.
    var isRightToLeft: Bool { self == .arabic || self == .hebrew }

    /// "zh-Hant-TW", "zh-HK"…: the script when it is given, the country otherwise.
    private static func isTraditionalChinese(_ code: String) -> Bool {
        let parts = code.split(separator: "-").map(String.init)
        if parts.contains("Hant") { return true }
        if parts.contains("Hans") { return false }
        return !Set(["TW", "HK", "MO"]).isDisjoint(with: parts)
    }

    /// What the device is set to, when the app teaches that language.
    static var device: AppLanguage {
        let preferred = Locale.preferredLanguages.first ?? "en"
        if preferred.hasPrefix("pt") {
            return preferred.contains("PT") ? .portuguesePortugal : .portugueseBrazil
        }
        if preferred.hasPrefix("no") || preferred.hasPrefix("nn") {
            return .norwegian
        }
        if preferred.hasPrefix("iw") {
            return .hebrew
        }
        if preferred.hasPrefix("zh") {
            return isTraditionalChinese(preferred) ? .chineseTraditional : .chinese
        }
        if preferred.hasPrefix("es") {
            // "es-MX", "es-419"… or plain "es" on a device set to a Latin American region.
            let parts = preferred.split(separator: "-").map(String.init)
            let region = parts.count > 1 ? parts.last! : (Locale.current.region?.identifier ?? "")
            return latinAmericanRegions.contains(region) ? .spanishLatAm : .spanish
        }
        return AppLanguage(rawValue: String(preferred.prefix(2))) ?? .english
    }
}

/// The interface texts. The code is written in English; every other language
/// has a file "strings_<code>.json" that maps each English text to its
/// translation. A text with no translation is shown in English.
enum Translations {
    static let storageKey = "appLanguage"

    private(set) static var language: AppLanguage = {
        UserDefaults.standard.string(forKey: storageKey).flatMap(AppLanguage.init(rawValue:)) ?? .device
    }()

    private static var table: [String: String] = read(language)

    /// The locale of the app's language: capitals (Turkish İ, Greek
    /// without accents), numbers and dates follow it, not the device.
    static var locale: Locale { Locale(identifier: language.rawValue) }

    static func load(_ new: AppLanguage) {
        language = new
        table = read(new)
    }

    static func text(_ key: String) -> String {
        table[key] ?? key
    }

    private static func read(_ language: AppLanguage) -> [String: String] {
        guard language != .english,
              let url = Bundle.main.url(forResource: "strings_\(language.rawValue)", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let table = try? JSONDecoder().decode([String: String].self, from: data) else {
            return [:]
        }
        return table
    }
}

/// The text in the member's language.
func tr(_ key: String) -> String {
    Translations.text(key)
}

/// The same, for a text with values in it: each "%@" takes the next value.
/// Some keys are written with French marks, « %@ »: a translation brings its
/// own, and where the key itself is shown (English) they become the language's.
func tr(_ key: String, _ values: String...) -> String {
    var text = Translations.text(key)
    if text == key, key.contains("\u{AB} ") {
        let marks = Quotes.marks
        text = text
            .replacingOccurrences(of: "\u{AB} ", with: marks.open)
            .replacingOccurrences(of: " \u{BB}", with: marks.close)
    }
    return String(format: text, arguments: values)
}

/// Holds the member's choice and tells the views when it changes.
final class LanguageStore: ObservableObject {
    static let shared = LanguageStore()

    @Published private(set) var language: AppLanguage = Translations.language

    private init() {}

    /// The tab bar and the navigation bars are UIKit's: they read from right
    /// to left only when told so, whatever the content does.
    static func alignSystemBars(with language: AppLanguage) {
        UIView.appearance().semanticContentAttribute = language.isRightToLeft ? .forceRightToLeft : .forceLeftToRight
    }

    func choose(_ new: AppLanguage) {
        UserDefaults.standard.set(new.rawValue, forKey: Translations.storageKey)
        // A voice of another language would mispronounce every word.
        let voice = UserDefaults.standard.string(forKey: "voiceLanguage")
        if voice?.hasPrefix(new.rawValue) != true {
            UserDefaults.standard.set(new.defaultVoice, forKey: "voiceLanguage")
        }
        guard new != language else { return }
        Analytics.track("language_changed", ["to": new.rawValue, "from": language.rawValue,
                                             "device_language": AppLanguage.device.rawValue])
        Self.alignSystemBars(with: new)
        Translations.load(new)
        Catalog.reload()
        language = new
        WidgetSettings.setLanguage(new)
        Backend.shared.languageChanged()
        // The notifications already planned carry words of the other language.
        Notifications.scheduleWords()
        TrialReminder.plan()
    }
}
