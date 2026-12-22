import SwiftUI

/// The pictures and colors of the home feed's pages: every page that is not
/// a small quiz gets a drawing, picked from what it is about, the same one
/// every time for the same page.
enum FeedArt {
    /// The kit drawings that suit any word.
    private static let generic = ["obj_openbook", "obj_quill", "obj_books", "obj_lorgnette",
                                  "obj_magnifier", "obj_rose", "obj_letter", "obj_idea"]

    /// The topics that have a drawing of their own in the kit.
    private static let topics: Set<String> = ["character", "society", "literature", "debate", "emotions",
                                              "business", "persuasion", "science", "nature", "travel", "history"]

    /// A stable number for a text, the same on every launch (`hashValue` is not).
    static func seed(_ text: String) -> Int {
        var value = 0
        for scalar in text.unicodeScalars { value = (value &* 31 &+ Int(scalar.value)) & 0x7FFF_FFFF }
        return value
    }

    /// The drawing of a word: that of its first topic, else one of the kit's objects.
    static func art(for word: Word) -> String {
        if let topic = word.topics?.first(where: { topics.contains($0) }) { return "iso_\(topic)" }
        return generic[seed(word.text) % generic.count]
    }
}

extension Quotes {
    /// The text between the language's marks, unless it already carries marks of its own.
    static func ensure(_ text: String) -> String {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard let first = trimmed.first else { return text }
        let marks: Set<Character> = ["\"", "\u{AB}", "\u{BB}", "\u{201C}", "\u{201D}", "\u{201E}", "\u{300C}", "\u{2018}"]
        return marks.contains(first) ? trimmed : wrap(trimmed)
    }
}
