import SwiftUI
import UIKit
import AVFoundation
import CoreText

extension Color {
    init(hex: UInt32) {
        self.init(
            .sRGB,
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255,
            opacity: 1
        )
    }

    // The palette shared with Artura: white pages, a warm ink, one blue for
    // what can be done, a mist of that blue for soft fills, yellow and pink
    // as accents. The older names are kept so every screen takes the colours.
    static let cream = Color.white
    static let ink = Color(hex: 0x2D2C2B)
    /// The colour of what can be done: the blue of the app icon.
    static let brandBlue = Color(hex: 0x3259AE)
    /// The under-lip of a blue button, and blue text on a mist ground.
    static let blueDark = Color(hex: 0x22408A)
    /// The soft fill that goes with the blue.
    static let blueTint = Color(hex: 0xEAEFFA)
    static let line = Color(hex: 0xEFE8E3)
    /// The under-lip of a card button.
    static let lip = Color(hex: 0xE4DAD4)
    static let muted = Color(hex: 0x5C5753)
    static let bTeal = Color(hex: 0x3259AE)
    static let deepTeal = Color(hex: 0x3259AE)
    static let bMint = Color(hex: 0xDCE4F6)
    static let accentPink = Color(hex: 0xFF5BAC)
    static let violet = Color(hex: 0x22408A)
    /// The warm ground of cards, round buttons and capsules.
    static let mist = Color(hex: 0xF9F4F2)
    /// The sky of the headers and its clouds.
    static let skyBlue = Color(hex: 0x3A62B8)
    static let skyLight = Color(hex: 0x6F8FD6)
    static let cloud = Color(hex: 0xFFD3E4)
    static let sunYellow = Color(hex: 0xFFB000)
}

/// The fonts bundled in `Fonts/`, registered at launch so no Info.plist entry
/// is needed. Figtree everywhere, as in Artura; letters it lacks (Cyrillic,
/// Greek, Hebrew, Arabic, Japanese) come from the system font.
enum Fonts {
    static let bold = "Figtree-Bold"
    static let semibold = "Figtree-SemiBold"
    static let medium = "Figtree-Medium"
    static let regular = "Figtree-Regular"

    static let files = ["Figtree_400Regular", "Figtree_500Medium", "Figtree_600SemiBold", "Figtree_700Bold"]

    static func register() {
        for file in files {
            guard let url = Bundle.main.url(forResource: file, withExtension: "ttf") else { continue }
            CTFontManagerRegisterFontsForURL(url as CFURL, .process, nil)
        }
    }

    /// The UIKit font for navigation bars.
    static func uiFont(_ size: CGFloat) -> UIFont {
        if useSystem { return UIFont.systemFont(ofSize: size, weight: .semibold) }
        return UIFont(name: semibold, size: size) ?? UIFont.systemFont(ofSize: size, weight: .semibold)
    }

    /// Figtree only draws Latin letters. For a language written in another
    /// script, the system font is used whole, so weights and sizes stay
    /// even instead of each letter falling back on its own.
    static var useSystem: Bool {
        switch Translations.language {
        case .greek, .russian, .bulgarian, .hebrew, .arabic, .japanese, .chinese, .chineseTraditional, .korean: return true
        default: return false
        }
    }

    /// Arabic letters join: spacing them out breaks the words. Chinese,
    /// Japanese and Korean characters are set square, without extra spacing.
    static var allowsTracking: Bool { Translations.language != .arabic && !Translations.language.isCJK }

    /// Hebrew, Arabic and Japanese have no italics: a slanted copy of the
    /// letters reads badly, so the emphasis stays upright.
    static var allowsItalic: Bool {
        switch Translations.language {
        case .hebrew, .arabic, .japanese, .chinese, .chineseTraditional, .korean: return false
        default: return true
        }
    }
}

extension Font {
    /// Upright where the script has no italics.
    func readingItalic() -> Font { Fonts.allowsItalic ? italic() : self }
}

extension Text {
    /// Letter spacing, except in a script whose letters join.
    func scriptTracking(_ value: CGFloat) -> Text { Fonts.allowsTracking ? tracking(value) : self }
    /// Italics, except in a script that has none.
    func readingItalic() -> Text { Fonts.allowsItalic ? italic() : self }
}

extension View {
    /// Letter spacing, except in a script whose letters join.
    @ViewBuilder func scriptTracking(_ value: CGFloat) -> some View {
        if Fonts.allowsTracking { tracking(value) } else { self }
    }

    /// Italics, except in a script that has none.
    @ViewBuilder func readingItalic() -> some View {
        if Fonts.allowsItalic { italic() } else { self }
    }
}

/// A pronunciation between slashes, kept left to right inside Arabic or
/// Hebrew text so the slashes stay around it. Taiwan's own signs (zhuyin) take no slashes.
func ipaText(_ pronunciation: String) -> String {
    if Translations.language == .chineseTraditional { return pronunciation }
    return "\u{2066}/\(pronunciation)/\u{2069}"
}

/// Quotation marks as each language writes them.
enum Quotes {
    static var marks: (open: String, close: String) {
        switch Translations.language {
        case .french: return ("\u{AB}\u{00A0}", "\u{00A0}\u{BB}")
        case .english, .portugueseBrazil, .turkish: return ("\u{201C}", "\u{201D}")
        case .german, .czech, .slovak, .slovenian, .croatian, .lithuanian, .bulgarian: return ("\u{201E}", "\u{201C}")
        case .danish: return ("\u{BB}", "\u{AB}")
        case .polish, .romanian, .hungarian, .dutch, .estonian, .latvian: return ("\u{201E}", "\u{201D}")
        case .swedish, .finnish: return ("\u{201D}", "\u{201D}")
        case .spanish, .italian, .portuguesePortugal, .norwegian, .russian, .greek, .arabic:
            return ("\u{AB}", "\u{BB}")
        case .hebrew: return ("\"", "\"")
        case .japanese, .chineseTraditional: return ("\u{300C}", "\u{300D}")
        case .chinese, .korean, .spanishLatAm: return ("\u{201C}", "\u{201D}")
        }
    }

    /// The text between the marks of the member's language. The word joiners
    /// keep a mark on the line of its word: iOS takes the German closing mark
    /// for an opening one, and let it start a line of its own.
    static func wrap(_ text: String) -> String {
        let m = Self.marks
        return m.open + "\u{2060}" + text + "\u{2060}" + m.close
    }
}

extension Font {
    /// The interface font: explanations, labels, buttons.
    static func figtree(_ size: CGFloat, _ weight: Font.Weight = .regular) -> Font {
        if Fonts.useSystem { return .system(size: size, weight: weight) }
        let name: String
        switch weight {
        case .bold, .heavy, .black: name = Fonts.bold
        case .semibold: name = Fonts.semibold
        case .medium: name = Fonts.medium
        default: name = Fonts.regular
        }
        return .custom(name, size: size)
    }

    /// Titles and words: Figtree semibold. The name stays from the serif
    /// days, so every screen follows. A lighter weight is text to read.
    static func serif(_ size: CGFloat, weight: Font.Weight = .bold) -> Font {
        if Fonts.useSystem {
            switch weight {
            case .heavy, .black: return .system(size: size, weight: .bold)
            case .bold, .semibold: return .system(size: size, weight: .semibold)
            default: return .system(size: size, weight: .regular)
            }
        }
        switch weight {
        case .heavy, .black: return .custom(Fonts.bold, size: size)
        case .bold, .semibold: return .custom(Fonts.semibold, size: size)
        default: return .custom(Fonts.regular, size: size)
        }
    }

    /// The titles of the pages, a little tighter than the slab they replace.
    static func slab(_ size: CGFloat, _ weight: Font.Weight = .bold) -> Font {
        if Fonts.useSystem {
            switch weight {
            case .heavy, .black: return .system(size: size, weight: .bold)
            case .medium, .regular: return .system(size: size, weight: .medium)
            default: return .system(size: size, weight: .semibold)
            }
        }
        switch weight {
        case .heavy, .black: return .custom(Fonts.bold, size: size)
        case .medium, .regular: return .custom(Fonts.medium, size: size)
        default: return .custom(Fonts.semibold, size: size)
        }
    }

    /// The notes that were handwritten: now quiet Figtree, a little smaller
    /// so they take the room the brush took.
    static func hand(_ size: CGFloat) -> Font {
        if Fonts.useSystem { return .system(size: size * 0.78, weight: size >= 34 ? .semibold : .medium) }
        return .custom(size >= 34 ? Fonts.semibold : Fonts.medium, size: size * 0.78)
    }
}

/// One place for every haptic, so each page change and choice feels the same.
enum Haptics {
    static func tap() {
        UIImpactFeedbackGenerator(style: .light).impactOccurred()
    }

    static func page() {
        UIImpactFeedbackGenerator(style: .soft).impactOccurred()
    }

    static func select() {
        UISelectionFeedbackGenerator().selectionChanged()
    }

    static func success() {
        UINotificationFeedbackGenerator().notificationOccurred(.success)
    }

    static func error() {
        UINotificationFeedbackGenerator().notificationOccurred(.error)
    }
}

/// Speaks a word with the voice chosen in onboarding or Profile.
final class Speaker: NSObject, AVSpeechSynthesizerDelegate {
    static let shared = Speaker()
    private let synthesizer = AVSpeechSynthesizer()

    override init() {
        super.init()
        synthesizer.delegate = self
    }

    /// Makes the voice heard with the ring/silent switch on silent, and lowers
    /// any music while it speaks. A failure only means the word may stay silent.
    private func prepareSession() {
        let session = AVAudioSession.sharedInstance()
        if session.category != .playback || session.mode != .spokenAudio
            || !session.categoryOptions.contains(.duckOthers) {
            try? session.setCategory(.playback, mode: .spokenAudio, options: .duckOthers)
        }
        try? session.setActive(true)
    }

    /// The word is said: give the music its volume back.
    func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didFinish utterance: AVSpeechUtterance) {
        guard !synthesizer.isSpeaking else { return }
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
    }

    func say(_ text: String, language: String? = nil) {
        prepareSession()
        // A voice saved for another language would mispronounce the word.
        let current = Translations.language
        let saved = UserDefaults.standard.string(forKey: "voiceLanguage")
        let chosen = language ?? (saved?.hasPrefix(current.rawValue) == true ? saved : nil) ?? current.defaultVoice
        let utterance = AVSpeechUtterance(string: text)
        utterance.voice = AVSpeechSynthesisVoice(language: chosen)
        synthesizer.stopSpeaking(at: .immediate)
        synthesizer.speak(utterance)
    }
}

// MARK: - Shared pieces

struct PrimaryButton: View {
    let title: String
    var enabled: Bool = true
    /// Off where the action fires a haptic of its own, as a page change does.
    var haptic: Bool = true
    let action: () -> Void

    var body: some View {
        Button {
            if haptic { Haptics.tap() }
            action()
        } label: {
            Text(tr(title))
                .font(.figtree(17, .semibold))
                .foregroundStyle(.white)
                .frame(maxWidth: .infinity)
                .frame(height: 56)
                .background(PillGround())
                .padding(.bottom, 3)
                .contentShape(Capsule())
        }
        .buttonStyle(PressStyle())
        .opacity(enabled ? 1 : 0.45)
        .animation(.easeOut(duration: 0.2), value: enabled)
        .disabled(!enabled)
    }
}

/// The ground of a main button: a pill with a darker lip under it.
struct PillGround: View {
    var fill: Color = .brandBlue
    var lip: Color = .blueDark

    var body: some View {
        ZStack {
            Capsule().fill(lip).offset(y: 3)
            Capsule().fill(fill)
        }
    }
}

/// The row of every list of choices: the text on the leading side, a mark on
/// the trailing side. A short text gives a 56-point pill; a longer one wraps,
/// stays aligned on the leading edge, and the row grows with it.
struct ChoicePill<Trailing: View>: View {
    let text: String
    /// A quieter line under the text, already translated.
    var hint: String? = nil
    /// An emoji drawn before the text, such as a flag.
    var emoji: String? = nil
    /// A picture drawn before the text, in place of the emoji when it exists.
    var image: String? = nil
    var fill: Color = .mist
    var stroke: Color = .clear
    var strokeWidth: CGFloat = 2
    @ViewBuilder let trailing: () -> Trailing

    // Since 1.0.2 a rounded card rather than a capsule, as on the new pages.
    private let shape = RoundedRectangle(cornerRadius: 16, style: .continuous)

    var body: some View {
        HStack(spacing: 12) {
            if let image, UIImage(named: image) != nil {
                Image(image)
                    .resizable()
                    .scaledToFit()
                    .frame(width: 30, height: 30)
            } else if let emoji {
                Text(emoji).font(.system(size: 24))
            }
            // A button centres the lines of its label unless told otherwise.
            VStack(alignment: .leading, spacing: 2) {
                Text(text)
                    .font(.figtree(17, hint == nil ? .medium : .semibold))
                    .multilineTextAlignment(.leading)
                    .lineLimit(3)
                    .minimumScaleFactor(0.85)
                    .fixedSize(horizontal: false, vertical: true)
                if let hint {
                    Text(hint)
                        .font(.figtree(14))
                        .foregroundStyle(Color.muted)
                        .multilineTextAlignment(.leading)
                        .lineLimit(2)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            trailing()
        }
        .foregroundStyle(Color.ink)
        .padding(.leading, 16)
        .padding(.trailing, 16)
        .padding(.vertical, 9)
        .frame(minHeight: 56)
        .background(shape.fill(fill))
        // Drawn inside the edge: a stroke centred on it is cut off by a scroll view.
        .overlay(shape.strokeBorder(stroke, lineWidth: strokeWidth))
        .contentShape(shape)
    }
}

/// The radio button or tick at the end of a choice. Its size never changes,
/// so choosing a row does not move its text.
struct ChoiceMark: View {
    let on: Bool
    var multiple: Bool = false

    var body: some View {
        // A disc (a rounded square for several answers), filled blue with a
        // white tick once chosen.
        let shape = RoundedRectangle(cornerRadius: multiple ? 8 : 13, style: .continuous)
        return shape
            .fill(on ? Color.brandBlue : Color.white)
            .overlay(shape.strokeBorder(on ? Color.brandBlue : Color.lip, lineWidth: 2))
            .overlay {
                if on {
                    Image(systemName: "checkmark")
                        .font(.system(size: 12, weight: .heavy))
                        .foregroundStyle(.white)
                }
            }
        .frame(width: 26, height: 26)
        .animation(.spring(response: 0.25, dampingFraction: 0.75), value: on)
    }
}

/// A button that gives a little under the finger.
struct PressStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.975 : 1)
            .opacity(configuration.isPressed ? 0.9 : 1)
            .animation(.spring(response: 0.25, dampingFraction: 0.7), value: configuration.isPressed)
    }
}

/// The white card every screen is built from: since 1.0.2 a flat card with a
/// light grey edge, on the white pages.
struct CardStyle: ViewModifier {
    var radius: CGFloat = 18

    func body(content: Content) -> some View {
        content
            .background(Color.mist)
            .clipShape(RoundedRectangle(cornerRadius: radius, style: .continuous))
    }
}

/// A symbol on a soft disc of its colour: the icon of a row or a counter.
struct IconDisc: View {
    let symbol: String
    var color: Color = .brandBlue
    var size: CGFloat = 40

    var body: some View {
        Image(systemName: symbol)
            .font(.system(size: size * 0.42, weight: .semibold))
            .foregroundStyle(color)
            .frame(width: size, height: size)
            .background(Circle().fill(color.opacity(0.12)))
            .accessibilityHidden(true)
    }
}

/// The app's accents, shared by counters, tiers and medals.
extension Color {
    static let coral = Color(hex: 0xFF6800)
    static let lagoon = Color(hex: 0x2BB3A3)
    static let sky = Color(hex: 0x4FA3D9)
    static let amber = Color(hex: 0xFFB000)
    static let plum = Color(hex: 0x7B3F98)
}

extension View {
    func card(radius: CGFloat = 18) -> some View {
        modifier(CardStyle(radius: radius))
    }
}

/// An illustration that fills its frame, cropped, whatever the image's own size.
struct FillImage: View {
    let name: String

    var body: some View {
        Color.clear
            .overlay(Image(name).resizable().scaledToFill())
            .clipped()
    }
}

/// A drawing shown whole inside its frame, never cropped: the isometric
/// drawings, which sit on white.
struct FitImage: View {
    let name: String

    var body: some View {
        Image(name)
            .resizable()
            .scaledToFit()
            .clipShape(SoftSquare())
            .accessibilityHidden(true)
    }
}

/// A rounded rectangle whose corners follow its size: the frame of the
/// grainy illustrations, whatever size they are drawn at.
struct SoftSquare: Shape {
    var fraction: CGFloat = 0.22

    func path(in rect: CGRect) -> Path {
        let radius = min(rect.width, rect.height) * fraction
        return RoundedRectangle(cornerRadius: radius, style: .continuous).path(in: rect)
    }
}

struct SectionLabel: View {
    let text: String

    var body: some View {
        Text(tr(text).uppercased(with: Translations.locale))
            .font(.system(size: 12, weight: .semibold))
            .kerning(1)
            .foregroundStyle(Color.muted)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.top, 6)
    }
}
