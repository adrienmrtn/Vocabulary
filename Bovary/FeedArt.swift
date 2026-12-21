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

    /// A soft ground for a page, picked from the word's topic.
    static func tint(for word: Word) -> Color {
        switch word.topics?.first {
        case "emotions", "character": return Color.cloud.opacity(0.55)
        case "nature", "travel": return Color(hex: 0xDDF3EE)
        case "business", "persuasion", "debate": return Color(hex: 0xFFF0D2)
        case "science": return Color(hex: 0xE3EEFB)
        default: return Color.blueTint
        }
    }

    /// The ground of an expression's drawing, by its theme.
    static func tint(theme: String) -> Color {
        let grounds = [Color.blueTint, Color(hex: 0xDDF3EE), Color(hex: 0xFFF0D2), Color.cloud.opacity(0.55)]
        return grounds[seed(theme) % grounds.count]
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

/// A drawing of the kit on a rounded, softly colored tile.
struct FeedArtTile: View {
    let art: String
    var tint: Color = .blueTint
    var size: CGFloat = 112

    var body: some View {
        Image(art)
            .resizable()
            .scaledToFit()
            .padding(size * 0.14)
            .frame(width: size, height: size)
            .background(RoundedRectangle(cornerRadius: size * 0.28, style: .continuous).fill(tint))
            .accessibilityHidden(true)
    }
}

/// Bovary has a word to say: her drawing and a speech bubble, on a feed page.
struct BovaryNote: View {
    let text: String
    var pose: String = "wave"
    var dark = false

    var body: some View {
        HStack(alignment: .center, spacing: 10) {
            Image("mascot_\(pose)")
                .resizable()
                .scaledToFit()
                .frame(width: 46, height: 46)
                .accessibilityHidden(true)
            Text(text)
                .font(.figtree(14, .semibold))
                .foregroundStyle(dark ? Color.white : Color.ink)
                .multilineTextAlignment(.leading)
                .lineLimit(2)
                .minimumScaleFactor(0.85)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .background(RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .fill(dark ? Color.white.opacity(0.14) : Color.white))
                .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .strokeBorder(dark ? Color.clear : Color.line, lineWidth: 1.5))
        }
        .frame(maxWidth: .infinity, alignment: .center)
        .environment(\.layoutDirection, Translations.language.isRightToLeft ? .rightToLeft : .leftToRight)
    }
}

/// What Bovary says on the feed: a greeting on the first page, then now and
/// then a nudge, the same one for the same word.
enum BovaryLines {
    static func greeting(name: String) -> String {
        let hour = Calendar.current.component(.hour, from: Date())
        let hello = hour < 18 ? tr("Good morning") : tr("Good evening")
        return name.isEmpty ? tr("%@! Here is your word of the day.", hello)
                            : tr("%@, %@! Here is your word of the day.", hello, name)
    }

    private static let nudges = [
        "Try to slip this one into a sentence today.",
        "Say it out loud: a word heard is a word kept.",
        "Tap its story: that's where it sticks.",
        "Save it if you want to see it again."
    ]

    /// A nudge on about one word page in five, else nothing.
    static func nudge(for key: String) -> String? {
        let seed = FeedArt.seed(key)
        guard seed % 5 == 0 else { return nil }
        return tr(nudges[(seed / 5) % nudges.count])
    }
}
