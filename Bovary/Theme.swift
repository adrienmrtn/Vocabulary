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

    static let cream = Color(hex: 0xFFF8F4)
    static let ink = Color(hex: 0x1B1A2E)
    static let brandBlue = Color(hex: 0x0A5CFF)
    static let blueTint = Color(hex: 0xE3ECFF)
    static let line = Color(hex: 0xEADFD8)
    static let muted = Color(hex: 0x5F5868)
}

/// Alegreya, bundled in `Fonts/`. Registered at launch so no Info.plist entry is needed.
enum Fonts {
    static let bold = "Alegreya-Bold"
    static let medium = "Alegreya-Medium"

    /// Figtree, the sans serif of the pages and buttons. Letters it lacks
    /// (Greek, Cyrillic, Hebrew, Arabic, Japanese) come from the system font.
    static let sans = ["Figtree_400Regular", "Figtree_500Medium", "Figtree_600SemiBold", "Figtree_700Bold"]

    static func register() {
        for file in [bold, medium] + sans {
            guard let url = Bundle.main.url(forResource: file, withExtension: "ttf") else { continue }
            CTFontManagerRegisterFontsForURL(url as CFURL, .process, nil)
        }
    }

    /// The UIKit font for navigation bars, with a system serif fallback.
    static func uiFont(_ size: CGFloat) -> UIFont {
        if let font = UIFont(name: bold, size: size) {
            return font
        }
        let base = UIFont.systemFont(ofSize: size, weight: .bold)
        let descriptor = base.fontDescriptor.withDesign(.serif) ?? base.fontDescriptor
        return UIFont(descriptor: descriptor, size: size)
    }
}

extension Font {
    /// Figtree, for the interface: titles of pages, explanations, buttons.
    static func figtree(_ size: CGFloat, _ weight: Font.Weight = .regular) -> Font {
        let name: String
        switch weight {
        case .bold, .heavy, .black: name = "Figtree-Bold"
        case .semibold: name = "Figtree-SemiBold"
        case .medium: name = "Figtree-Medium"
        default: name = "Figtree-Regular"
        }
        return .custom(name, size: size)
    }

    /// Alegreya Bold for titles and words, Alegreya Medium for anything lighter.
    static func serif(_ size: CGFloat, weight: Font.Weight = .bold) -> Font {
        .custom(weight == .bold ? Fonts.bold : Fonts.medium, size: size)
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
                .font(.figtree(18, .bold))
                .foregroundStyle(.white)
                .frame(maxWidth: .infinity)
                .frame(height: 60)
                .background(Capsule().fill(Color.brandBlue))
                .contentShape(Capsule())
        }
        .buttonStyle(PressStyle())
        .opacity(enabled ? 1 : 0.45)
        .animation(.easeOut(duration: 0.2), value: enabled)
        .disabled(!enabled)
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
    var fill: Color = .white
    var stroke: Color = .line
    var strokeWidth: CGFloat = 1.5
    @ViewBuilder let trailing: () -> Trailing

    // The corners of a 56-point capsule, kept when the row grows taller.
    private let shape = RoundedRectangle(cornerRadius: 28)

    var body: some View {
        HStack(spacing: 12) {
            if let emoji {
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
        .padding(.leading, 22)
        .padding(.trailing, 16)
        .padding(.vertical, 10)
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
        Image(systemName: on ? (multiple ? "checkmark.circle.fill" : "largecircle.fill.circle") : "circle")
            .font(.system(size: 22))
            .foregroundStyle(on ? Color.brandBlue : Color(hex: 0x8A8390))
            .frame(width: 26, height: 26)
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

/// The white card every screen is built from: a hairline edge and a soft,
/// low shadow, so cards sit on the cream rather than being drawn on it.
struct CardStyle: ViewModifier {
    var radius: CGFloat = 18

    func body(content: Content) -> some View {
        content
            .background(Color.white)
            .clipShape(RoundedRectangle(cornerRadius: radius, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: radius, style: .continuous)
                    .strokeBorder(Color.line.opacity(0.8), lineWidth: 1)
            )
            .shadow(color: Color.ink.opacity(0.05), radius: 14, x: 0, y: 6)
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
    static let coral = Color(hex: 0xF04E37)
    static let lagoon = Color(hex: 0x2BB3A3)
    static let sky = Color(hex: 0x4FA3D9)
    static let amber = Color(hex: 0xF5A623)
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

/// The invitation to subscribe. Tapping it opens the offer; it disappears
/// for members who already subscribe.
struct PremiumBanner: View {
    let title: String
    let subtitle: String

    @ObservedObject private var subscriptions = Subscriptions.shared
    @State private var showOffer = false

    var body: some View {
        if !subscriptions.isPremium {
            Button {
                Haptics.tap()
                showOffer = true
            } label: {
                banner
            }
            .buttonStyle(.plain)
            .sheet(isPresented: $showOffer) {
                OfferView(onContinue: { showOffer = false }, source: "banner")
                    .presentationDetents([.large])
            }
        }
    }

    private var banner: some View {
        HStack(spacing: 14) {
            VStack(alignment: .leading, spacing: 6) {
                Text(tr(title)).font(.serif(22))
                Text(tr(subtitle)).font(.system(size: 14))
            }
            .foregroundStyle(.white)
            .frame(maxWidth: .infinity, alignment: .leading)
            Image("premium")
                .resizable()
                .scaledToFill()
                .frame(width: 72, height: 72)
                .clipShape(Circle())
        }
        .padding(16)
        .background(Color.brandBlue)
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
    }
}

struct SectionLabel: View {
    let text: String

    var body: some View {
        Text(tr(text).uppercased())
            .font(.system(size: 12, weight: .semibold))
            .kerning(1)
            .foregroundStyle(Color.muted)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.top, 6)
    }
}
