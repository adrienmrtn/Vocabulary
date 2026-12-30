import Observation
import SwiftUI
import UIKit

// What the duel screens ported from Sophia lean on, drawn in Bovary's colours and type:
// the design tokens (`DS`), the small motion kit, the avatar circle, the language and account
// holders, and the duel and friend links. Same names as in Sophia, so the ported screens
// read the same; none of them exists elsewhere in Bovary.

// MARK: - Haptics the duels use

extension Haptics {
    static func warning() { UINotificationFeedbackGenerator().notificationOccurred(.warning) }

    static func soft() { UIImpactFeedbackGenerator(style: .soft).impactOccurred(intensity: 0.8) }

    /// A short notch, repeated while a counter runs.
    static func tick(_ intensity: CGFloat = 0.45) {
        UIImpactFeedbackGenerator(style: .light).impactOccurred(intensity: intensity)
    }

    /// A reward: success, then two firm taps.
    static func celebrate() {
        UINotificationFeedbackGenerator().notificationOccurred(.success)
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.12) {
            UIImpactFeedbackGenerator(style: .heavy).impactOccurred(intensity: 1)
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.24) {
            UIImpactFeedbackGenerator(style: .rigid).impactOccurred(intensity: 0.7)
        }
    }
}

// MARK: - Design tokens

/// Bovary's palette and Figtree under the names the duel screens use. The app is light only.
enum DS {
    static let uiCanvas = UIColor.white
    static let canvas = Color.white
    static let surface = Color.white
    static let surfaceMuted = Color.mist

    static let ink = Color.ink
    static let inkSecondary = Color.muted
    static let inkTertiary = Color(hex: 0x8F8984)

    static let accent = Color.brandBlue
    static let accentSoft = Color.brandBlue
    static let accentTint = Color.blueTint

    static let hairline = Color.lip

    static let success = Color(hex: 0x1F9D5C)
    static let successTint = Color(hex: 0xE3F4EA)
    static let danger = Color(hex: 0xD64545)
    static let dangerTint = Color(hex: 0xFBE6E4)

    static let warm = Color.sunYellow

    static func baseSize(for style: Font.TextStyle) -> CGFloat {
        switch style {
        case .largeTitle: return 34
        case .title: return 28
        case .title2: return 22
        case .title3: return 20
        case .headline, .body: return 17
        case .callout: return 16
        case .subheadline: return 15
        case .footnote: return 13
        case .caption: return 12
        case .caption2: return 11
        default: return 17
        }
    }

    /// Duel titles use the app's page-title face, like the other tabs.
    static func title(_ style: Font.TextStyle, _ weight: Font.Weight = .semibold) -> Font {
        .slab(baseSize(for: style), weight)
    }

    static func sans(_ style: Font.TextStyle, _ weight: Font.Weight = .regular) -> Font {
        .figtree(baseSize(for: style), weight)
    }

    enum Radius {
        static let card: CGFloat = 20
        static let control: CGFloat = 16
        static let small: CGFloat = 12
    }

    enum Space {
        static let xs: CGFloat = 6
        static let s: CGFloat = 12
        static let m: CGFloat = 16
        static let l: CGFloat = 20
        static let xl: CGFloat = 28
    }

    enum Motion {
        static let press = Animation.spring(response: 0.26, dampingFraction: 0.72)
        static let snappy = Animation.spring(response: 0.34, dampingFraction: 0.74)
        static let reveal = Animation.spring(response: 0.55, dampingFraction: 0.84)
        static let pop = Animation.spring(response: 0.42, dampingFraction: 0.58)
    }
}

enum DSAdaptive {
    /// Bovary is light only: the light value.
    static func color(
        light: (CGFloat, CGFloat, CGFloat),
        dark: (CGFloat, CGFloat, CGFloat),
        alpha: CGFloat = 1
    ) -> UIColor {
        UIColor(red: light.0, green: light.1, blue: light.2, alpha: alpha)
    }
}

extension Font {
    /// Sophia's typeface calls, drawn in Figtree (the system font for scripts Figtree lacks).
    static func jakarta(size: CGFloat, weight: Font.Weight = .regular, design: Font.Design = .default) -> Font {
        .figtree(size, weight)
    }

    static func jakarta(_ style: Font.TextStyle, design: Font.Design = .default, weight: Font.Weight = .regular) -> Font {
        .figtree(DS.baseSize(for: style), weight)
    }
}

extension View {
    /// A white card with a crisp border and a small lip, as Bovary's cards.
    func dsCard(
        cornerRadius: CGFloat = DS.Radius.card,
        fill: Color = DS.surface,
        padding: CGFloat? = DS.Space.l,
        shadow: Bool = true
    ) -> some View {
        modifier(DSCardModifier(cornerRadius: cornerRadius, fill: fill, padding: padding, shadow: shadow))
    }

    /// The duel screens follow the app: light.
    func bovaryColorScheme() -> some View {
        preferredColorScheme(.light)
            .environment(\.layoutDirection, Translations.language.isRightToLeft ? .rightToLeft : .leftToRight)
            .environment(\.locale, Translations.locale)
    }

    func bovarySheetChrome() -> some View {
        bovaryColorScheme()
    }
}

private struct DSCardModifier: ViewModifier {
    let cornerRadius: CGFloat
    let fill: Color
    let padding: CGFloat?
    let shadow: Bool

    func body(content: Content) -> some View {
        content
            .padding(padding ?? 0)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .fill(fill)
            )
            .overlay(
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .strokeBorder(DS.hairline, lineWidth: 1.5)
            )
            .background(
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .fill(DS.hairline)
                    .offset(y: shadow ? 2 : 0)
            )
    }
}

struct DSPrimaryButtonStyle: ButtonStyle {
    var fill: Color = DS.accent
    var foreground: Color = .white

    func makeBody(configuration: Configuration) -> some View {
        ChunkyStyle(fill: fill, shadow: fill == DS.accent ? .blueDark : fill.opacity(0.75), text: foreground)
            .makeBody(configuration: configuration)
            .sensoryFeedback(.impact(weight: .medium, intensity: 0.8), trigger: configuration.isPressed) { _, pressed in pressed }
    }
}

/// The second button: the same pill, white with a line and a pale lip.
struct DSSecondaryButtonStyle: ButtonStyle {
    var foreground: Color = DS.ink

    func makeBody(configuration: Configuration) -> some View {
        let down = configuration.isPressed
        return configuration.label
            .font(DS.sans(.headline, .bold))
            .foregroundStyle(foreground)
            .lineLimit(1)
            .minimumScaleFactor(0.7)
            .padding(.horizontal, 18)
            .frame(maxWidth: .infinity)
            .frame(height: 52)
            .background(Capsule().fill(DS.surface))
            .overlay(Capsule().strokeBorder(DS.hairline, lineWidth: 1.5))
            .offset(y: down ? 3 : 0)
            .background(Capsule().fill(DS.hairline).offset(y: 3))
            .padding(.bottom, 3)
            .contentShape(Capsule())
            .animation(.easeOut(duration: 0.08), value: down)
            .sensoryFeedback(.impact(flexibility: .soft, intensity: 0.7), trigger: configuration.isPressed) { _, pressed in pressed }
    }
}

// MARK: - Motion kit

/// Settled animations, without overshoot, where `dsCalmMotion` is set.
enum DSCalmMotion {
    static let press = Animation.easeOut(duration: 0.16)
    static let state = Animation.easeOut(duration: 0.22)
    static let reveal = Animation.spring(response: 0.5, dampingFraction: 1)
    static let settle = Animation.spring(response: 0.4, dampingFraction: 1)
}

private struct DSCalmMotionKey: EnvironmentKey {
    static let defaultValue: Bool = false
}

extension EnvironmentValues {
    var dsCalmMotion: Bool {
        get { self[DSCalmMotionKey.self] }
        set { self[DSCalmMotionKey.self] = newValue }
    }
}

struct PressableStyle: ButtonStyle {
    var scale: CGFloat = 0.97
    var haptic: Bool = true
    @Environment(\.dsCalmMotion) private var calmMotion

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? scale : 1)
            .opacity(configuration.isPressed ? 0.94 : 1)
            .animation(calmMotion ? DSCalmMotion.press : DS.Motion.press, value: configuration.isPressed)
            .sensoryFeedback(.impact(flexibility: .soft, intensity: 0.7), trigger: configuration.isPressed) { _, pressed in
                haptic && pressed
            }
    }
}

extension ButtonStyle where Self == PressableStyle {
    static var pressable: PressableStyle { PressableStyle() }
}

enum DSOptionState {
    case idle
    case selected
    case correct
    case wrong
    case dimmed
}

private struct DSOptionCardModifier: ViewModifier {
    let state: DSOptionState
    let cornerRadius: CGFloat

    private var fill: Color {
        switch state {
        case .idle, .dimmed: return DS.surface
        case .selected: return DS.accentTint
        case .correct: return DS.successTint
        case .wrong: return DS.dangerTint
        }
    }

    private var border: Color {
        switch state {
        case .idle: return DS.hairline
        case .dimmed: return DS.hairline.opacity(0.7)
        case .selected: return DS.accent
        case .correct: return DS.success
        case .wrong: return DS.danger
        }
    }

    func body(content: Content) -> some View {
        content
            .background(
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous).fill(fill)
            )
            .overlay(
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .strokeBorder(border, lineWidth: 1.5)
            )
            .background(
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .fill(border)
                    .offset(y: 2)
            )
            .opacity(state == .dimmed ? 0.6 : 1)
            .scaleEffect(state == .dimmed ? 0.99 : 1)
            .animation(DS.Motion.snappy, value: state)
    }
}

extension View {
    func dsOptionCard(_ state: DSOptionState = .idle, cornerRadius: CGFloat = DS.Radius.card) -> some View {
        modifier(DSOptionCardModifier(state: state, cornerRadius: cornerRadius))
    }
}

private struct DSStaggerModifier: ViewModifier {
    let index: Int
    let step: Double
    let base: Double
    let offset: CGFloat
    @State private var shown = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.dsCalmMotion) private var calmMotion

    func body(content: Content) -> some View {
        content
            .opacity(shown ? 1 : 0)
            .offset(y: shown || reduceMotion ? 0 : offset)
            .scaleEffect(shown || reduceMotion ? 1 : 0.97)
            .onAppear {
                guard !shown else { return }
                let animation: Animation = calmMotion ? DSCalmMotion.reveal : DS.Motion.reveal
                withAnimation(animation.delay(base + Double(index) * step)) {
                    shown = true
                }
            }
    }
}

private struct DSPopInModifier: ViewModifier {
    let delay: Double
    @State private var shown = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.dsCalmMotion) private var calmMotion

    func body(content: Content) -> some View {
        content
            .scaleEffect(shown || reduceMotion ? 1 : (calmMotion ? 0.86 : 0.4))
            .opacity(shown ? 1 : 0)
            .onAppear {
                guard !shown else { return }
                let animation: Animation = calmMotion ? DSCalmMotion.settle : DS.Motion.pop
                withAnimation(animation.delay(delay)) { shown = true }
            }
    }
}

private struct DSShakeEffect: GeometryEffect {
    var travel: CGFloat = 7
    var shakes: CGFloat = 3
    var animatableData: CGFloat

    func effectValue(size: CGSize) -> ProjectionTransform {
        ProjectionTransform(CGAffineTransform(translationX: travel * sin(animatableData * .pi * shakes * 2), y: 0))
    }
}

extension View {
    func dsStagger(_ index: Int, step: Double = 0.06, base: Double = 0.05, offset: CGFloat = 14) -> some View {
        modifier(DSStaggerModifier(index: index, step: step, base: base, offset: offset))
    }

    func dsPopIn(delay: Double = 0) -> some View {
        modifier(DSPopInModifier(delay: delay))
    }

    func dsShake(trigger: Int) -> some View {
        modifier(DSShakeEffect(animatableData: CGFloat(trigger)))
            .animation(.linear(duration: 0.38), value: trigger)
    }
}

/// A check mark drawn in a filled circle.
struct DSCheckBadge: View {
    var size: CGFloat = 26
    var fill: Color = DS.success
    var delay: Double = 0
    @State private var drawn = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        ZStack {
            Circle().fill(fill)
            DSCheckShape()
                .trim(from: 0, to: drawn ? 1 : 0)
                .stroke(.white, style: StrokeStyle(lineWidth: max(2, size * 0.11), lineCap: .round, lineJoin: .round))
                .padding(size * 0.27)
        }
        .frame(width: size, height: size)
        .scaleEffect(drawn || reduceMotion ? 1 : 0.5)
        .onAppear {
            guard !drawn else { return }
            if reduceMotion {
                drawn = true
            } else {
                withAnimation(DS.Motion.pop.delay(delay)) { drawn = true }
            }
        }
        .accessibilityHidden(true)
    }
}

private struct DSCheckShape: Shape {
    func path(in rect: CGRect) -> Path {
        var path = Path()
        path.move(to: CGPoint(x: rect.minX, y: rect.midY + rect.height * 0.05))
        path.addLine(to: CGPoint(x: rect.minX + rect.width * 0.36, y: rect.maxY - rect.height * 0.08))
        path.addLine(to: CGPoint(x: rect.maxX, y: rect.minY + rect.height * 0.12))
        return path
    }
}

/// A number that counts up to its value.
struct DSCountUp: View {
    let value: Int
    var duration: Double = 0.9
    var font: Font = DS.title(.largeTitle, .heavy)
    var color: Color = DS.ink
    var prefix: String = ""
    var suffix: String = ""
    var haptics: Bool = true
    @State private var shown = 0

    var body: some View {
        Text("\(prefix)\(shown)\(suffix)")
            .font(font)
            .foregroundStyle(color)
            .monospacedDigit()
            .contentTransition(.numericText(value: Double(shown)))
            .task(id: value) { await run() }
    }

    private func run() async {
        let start = shown
        let delta = value - start
        guard delta != 0 else { return }
        let steps = min(abs(delta), 24)
        for step in 1...steps {
            try? await Task.sleep(nanoseconds: UInt64(duration * 1_000_000_000) / UInt64(steps))
            if Task.isCancelled { return }
            withAnimation(DS.Motion.snappy) {
                shown = start + Int((Double(delta) * Double(step) / Double(steps)).rounded())
            }
            if haptics, step % 3 == 0 { Haptics.tick(0.3 + 0.4 * CGFloat(step) / CGFloat(steps)) }
        }
        if haptics { Haptics.soft() }
    }
}

/// A small heading in capitals.
struct DSEyebrow: View {
    let text: String
    var color: Color = DS.accent

    var body: some View {
        Text(text.uppercased(with: Translations.locale))
            .font(DS.sans(.caption2, .heavy))
            .scriptTracking(0.9)
            .foregroundStyle(color)
    }
}

// MARK: - Buttons and rows

struct RoundIconButton: View {
    let systemImage: String
    var size: CGFloat = 44
    var accessibilityLabel: String? = nil
    let action: () -> Void

    var body: some View {
        Button {
            action()
        } label: {
            Image(systemName: systemImage)
                .font(.system(size: 16, weight: .semibold))
                .foregroundStyle(DS.ink)
                .frame(width: size, height: size)
                .background(Circle().fill(Color.mist))
                .overlay(Circle().strokeBorder(DS.hairline, lineWidth: 1.5))
                .contentShape(Circle())
        }
        .buttonStyle(PressableStyle(scale: 0.92))
        .accessibilityLabel(Text(accessibilityLabel ?? ""))
    }
}

struct ProfileRoundButton: View {
    let systemImage: String
    var accessibilityLabel: String? = nil
    let action: () -> Void

    var body: some View {
        if let accessibilityLabel {
            button.accessibilityLabel(Text(accessibilityLabel))
        } else {
            button
        }
    }

    private var button: some View {
        Button(action: action) {
            Image(systemName: systemImage)
                .font(.system(size: 15, weight: .semibold))
                .foregroundStyle(DS.ink)
                .frame(width: 44, height: 44)
                .background(Circle().fill(Color.mist))
                .overlay(Circle().strokeBorder(DS.hairline, lineWidth: 1.5))
                .contentShape(Circle())
        }
        .buttonStyle(.pressable)
    }
}

/// A rule between two rows of one card.
struct ProfileRowDivider: View {
    var leading: CGFloat = 0

    var body: some View {
        Rectangle()
            .fill(DS.hairline)
            .frame(height: 1)
            .padding(.leading, leading)
    }
}

/// A heading for a section of the page.
struct ProfileSectionHeader: View {
    let title: String
    var detail: String? = nil

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 6) {
            Text(title)
                .font(DS.title(.title3, .bold))
                .foregroundStyle(DS.ink)
                .fixedSize(horizontal: false, vertical: true)
            if let detail {
                Text(detail)
                    .font(DS.title(.title3, .bold))
                    .foregroundStyle(DS.inkSecondary)
                    .monospacedDigit()
                    .lineLimit(1)
            }
            Spacer(minLength: 8)
        }
        .accessibilityAddTraits(.isHeader)
    }
}

// MARK: - Avatars

/// The avatars: Bovary's characters on Bovary's grounds, "c<character>-b<background>",
/// as the member picks for the app icon (Profile, App icon).
enum Avatars {
    static func parts(_ id: String?) -> (character: Int, background: Int)? {
        guard let id, id.hasPrefix("c") else { return nil }
        let pieces = id.dropFirst().split(separator: "-")
        guard pieces.count == 2, pieces[1].hasPrefix("b"),
              let character = Int(pieces[0]), let background = Int(pieces[1].dropFirst()),
              IconOptions.characters.indices.contains(character),
              IconOptions.backgrounds.indices.contains(background) else { return nil }
        return (character, background)
    }

    static func isValid(_ id: String?) -> Bool {
        parts(id) != nil
    }

    /// Every avatar there is, for the shuffle while an opponent is searched.
    static var all: [String] {
        IconOptions.characters.indices.flatMap { character in
            IconOptions.backgrounds.indices.map { background in "c\(character)-b\(background)" }
        }
    }

    /// The member's own avatar: the icon they chose for the app.
    static var mine: String {
        let character = UserDefaults.standard.integer(forKey: "iconCharacter")
        let background = UserDefaults.standard.integer(forKey: "iconBackground")
        let id = "c\(character)-b\(background)"
        return isValid(id) ? id : "c0-b0"
    }
}

/// The round avatar: the character on its ground, else the initial on the blue.
struct AvatarCircle: View {
    let avatarId: String?
    let initial: String
    var size: CGFloat = 64

    var body: some View {
        ZStack {
            if let parts = Avatars.parts(avatarId) {
                IconOptions.backgrounds[parts.background].color
                Image(IconOptions.characters[parts.character].image)
                    .resizable()
                    .scaledToFit()
                    .padding(size * 0.06)
            } else {
                Circle().fill(DS.accent)
                Text(initial)
                    .font(.figtree(size * 0.38, .bold))
                    .foregroundStyle(.white)
            }
        }
        .frame(width: size, height: size)
        .clipShape(Circle())
        .accessibilityHidden(true)
    }
}

// MARK: - Images

/// An image from the web, or from the app's catalogue when the address is "asset:<name>".
struct RemoteImage: View {
    let url: String?
    @State private var image: UIImage?

    var body: some View {
        ZStack {
            if let image {
                Image(uiImage: image)
                    .resizable()
                    .scaledToFill()
            }
        }
        .task(id: url) {
            guard let url else {
                image = nil
                return
            }
            if let cached = RemoteImageLoader.cached(url) {
                image = cached
                return
            }
            image = await RemoteImageLoader.image(url)
        }
        .accessibilityHidden(true)
    }
}

enum RemoteImageLoader {
    private static let cache = NSCache<NSString, UIImage>()

    static func cached(_ raw: String) -> UIImage? {
        if let name = assetName(raw) { return UIImage(named: name) }
        return cache.object(forKey: raw as NSString)
    }

    /// "asset:lesson_hugo" → "lesson_hugo".
    static func assetName(_ raw: String) -> String? {
        guard raw.hasPrefix("asset:") else { return nil }
        let name = String(raw.dropFirst("asset:".count))
        return name.isEmpty ? nil : name
    }

    static func image(_ raw: String) async -> UIImage? {
        if let name = assetName(raw) { return UIImage(named: name) }
        guard let url = URL(string: raw), url.scheme == "https" else { return nil }
        let key = raw as NSString
        if let cached = cache.object(forKey: key) { return cached }
        var request = URLRequest(url: url)
        request.timeoutInterval = 30
        guard let result = try? await URLSession.shared.data(for: request),
              (result.1 as? HTTPURLResponse)?.statusCode == 200,
              let image = UIImage(data: result.0) else { return nil }
        cache.setObject(image, forKey: key)
        return image
    }
}

extension Int {
    /// The number written the way the language writes it.
    func formatted(language: AppLanguage) -> String {
        let formatter = NumberFormatter()
        formatter.numberStyle = .decimal
        formatter.locale = language.foundationLocale
        return formatter.string(from: NSNumber(value: self)) ?? "\(self)"
    }
}

// MARK: - Confetti

/// Paper that shoots up, slows down in the air and flutters to the bottom of
/// the screen. Each piece fades as it nears the bottom, so the burst ends
/// piece by piece and never all at once in mid-air.
struct PathConfettiBurst: View {
    var colors: [Color]
    var pieceCount: Int = 90
    /// Kept for its callers: the longest a piece may stay.
    var duration: Double = 4.2
    var origin: CGPoint = CGPoint(x: 0.5, y: 0.35)

    /// The time the slowest piece needs to be gone.
    static let life: Double = 5

    private struct Piece {
        let vx: Double
        let vy: Double
        let fall: Double
        let spin: Double
        let turn: Double
        let size: CGSize
        let color: Int
        let phase: Double
        let sway: Double
    }

    @State private var pieces: [Piece] = []
    @State private var start: Date?

    /// How quickly the air stops a piece.
    private static let drag: Double = 2.4

    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 60.0, paused: false)) { timeline in
            Canvas { context, size in
                guard let start, !colors.isEmpty else { return }
                let time = timeline.date.timeIntervalSince(start)
                guard time > 0, time < Self.life else { return }
                let from = CGPoint(x: size.width * origin.x, y: size.height * origin.y)
                let slowed = (1 - exp(-Self.drag * time)) / Self.drag
                for piece in pieces {
                    let x = from.x + piece.vx * slowed + sin(time * 2.4 + piece.phase) * piece.sway * min(1, time)
                    let y = from.y + piece.fall * time + (piece.vy - piece.fall) * slowed
                    // Gone softly over the last fifth of the screen.
                    let fade = min(1, max(0, (size.height * 0.98 - y) / (size.height * 0.2)))
                    guard fade > 0 else { continue }
                    var paper = context
                    paper.opacity = fade * min(1, (Self.life - time) / 0.8)
                    paper.translateBy(x: x, y: y)
                    paper.rotate(by: .radians(piece.phase + piece.spin * time))
                    // Seen from the side as it turns.
                    paper.scaleBy(x: 1, y: max(0.15, abs(cos(piece.turn * time + piece.phase))))
                    let rect = CGRect(x: -piece.size.width / 2, y: -piece.size.height / 2,
                                      width: piece.size.width, height: piece.size.height)
                    paper.fill(Path(roundedRect: rect, cornerRadius: 1.5),
                               with: .color(colors[piece.color % colors.count]))
                }
            }
        }
        .ignoresSafeArea()
        .allowsHitTesting(false)
        .accessibilityHidden(true)
        .onAppear {
            // Once: coming back to the page does not throw it again.
            guard start == nil else { return }
            pieces = (0..<pieceCount).map { _ in
                let angle = Double.random(in: (-Double.pi * 0.92)...(-Double.pi * 0.08))
                let speed = Double.random(in: 350...1150)
                return Piece(vx: cos(angle) * speed, vy: sin(angle) * speed,
                             fall: Double.random(in: 210...360),
                             spin: Double.random(in: -2.5...2.5), turn: Double.random(in: 3...8),
                             size: CGSize(width: Double.random(in: 7...12), height: Double.random(in: 5...9)),
                             color: Int.random(in: 0..<max(colors.count, 1)),
                             phase: Double.random(in: 0...(Double.pi * 2)), sway: Double.random(in: 4...16))
            }
            start = Date()
        }
    }
}

// MARK: - Language

extension AppLanguage {
    /// The language the app is read in.
    static func currentPersisted() -> AppLanguage { Translations.language }

    var foundationLocale: Locale { Locale(identifier: rawValue) }
}

/// The duel screens' texts: Sophia's duel and friend strings, translated into Bovary's 25
/// languages and kept in `duel_strings.json` (key → language → text). A key missing there
/// is read through Bovary's own `tr`.
@Observable
final class LanguageManager {
    static let shared = LanguageManager()

    var current: AppLanguage { Translations.language }

    var locale: Locale { Translations.locale }

    var layoutDirection: LayoutDirection {
        current.isRightToLeft ? .rightToLeft : .leftToRight
    }

    @ObservationIgnored private let table: [String: [String: String]]

    private init() {
        if let url = Bundle.main.url(forResource: "duel_strings", withExtension: "json"),
           let data = try? Data(contentsOf: url),
           let decoded = try? JSONDecoder().decode([String: [String: String]].self, from: data) {
            table = decoded
        } else {
            table = [:]
        }
    }

    func text(_ key: String) -> String {
        if let entry = table[key] {
            if let text = entry[current.rawValue] ?? entry[current.base] ?? entry["en"] { return text }
        }
        return tr(key)
    }
}

// MARK: - Account

/// The member's Supabase account as the duels see it: the silent anonymous one Bovary signs in
/// with at launch (or the Apple or Google account it became).
@Observable
final class AuthService {
    static let shared = AuthService()

    struct User {
        let id: UUID
    }

    /// Bumped when the session is checked again, so the pages that read it refresh.
    private var revision = 0

    private init() {}

    var isSignedIn: Bool {
        _ = revision
        return Backend.shared.client.auth.currentSession != nil
    }

    /// The anonymous sign-in of the launch is still on its way.
    var isBootstrapping: Bool {
        _ = revision
        return Backend.shared.client.auth.currentSession == nil && waiting
    }

    var currentUser: User? {
        guard let id = Backend.shared.client.auth.currentSession?.user.id else { return nil }
        return User(id: id)
    }

    @ObservationIgnored private var waiting = true

    /// Leaves the launch's sign-in a second, then signs in (anonymously) itself: at launch the
    /// catalogue downloads first and can hold the sign-in back. Returns after eight seconds at
    /// the latest, session or not, so the page never spins on: it then shows the sign-in prompt,
    /// and refreshes by itself if the session still comes.
    func ensureSignedIn() async {
        if !(await sessionArrives(within: 1)) {
            Task {
                await Backend.shared.ensureSignedIn()
                await MainActor.run { self.revision += 1 }
            }
            _ = await sessionArrives(within: 7)
        }
        await MainActor.run {
            waiting = false
            revision += 1
        }
    }

    /// True as soon as there is a session; false once the time is up or the task is cancelled.
    private func sessionArrives(within seconds: Double) async -> Bool {
        let end = Date().addingTimeInterval(seconds)
        while Backend.shared.client.auth.currentSession == nil {
            guard Date() < end, !Task.isCancelled else { return false }
            try? await Task.sleep(nanoseconds: 250_000_000)
        }
        return true
    }

    static func topViewController() -> UIViewController? {
        let scene = UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .first { $0.activationState == .foregroundActive }
        let keyWindow = scene?.windows.first { $0.isKeyWindow } ?? scene?.windows.first
        var top = keyWindow?.rootViewController
        while let presented = top?.presentedViewController {
            top = presented
        }
        return top
    }
}

// MARK: - Links

/// bovary-app.com/friend/<handle> (and /duel/<handle>, the link of a challenge): what the
/// QR code of a member holds. Opened from the camera or another app, it leads to the friend
/// request; scanned in the app, the same.
enum DuelLinks {
    static let webHost = "bovary-app.com"
    static let scheme = "bovary"

    static func friendURL(for handle: String) -> URL? {
        guard let cleaned = validFriendHandle(handle) else { return nil }
        return URL(string: "https://\(webHost)/friend/\(cleaned)")
    }

    /// The handle a friend or duel link carries, or nil.
    static func friendHandle(from url: URL) -> String? {
        let kinds: Set<String> = ["friend", "add-friend", "duel"]
        if url.scheme == scheme, let host = url.host?.lowercased(), kinds.contains(host) {
            return validFriendHandle(url.path.trimmingCharacters(in: CharacterSet(charactersIn: "/")))
        }
        if url.scheme == "https" || url.scheme == "http",
           let host = url.host?.lowercased(), host == webHost || host == "www.\(webHost)" {
            let parts = url.pathComponents.filter { $0 != "/" }
            guard parts.count >= 2, kinds.contains(parts[0].lowercased()) else { return nil }
            return validFriendHandle(parts[1])
        }
        return nil
    }

    /// A handle as the server shapes it: a letter, then 2 to 19 letters or digits.
    static func validFriendHandle(_ raw: String) -> String? {
        let cleaned = raw
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: "@", with: "")
            .lowercased()
        guard cleaned.range(of: "^[a-z][a-z0-9]{2,19}$", options: .regularExpression) != nil else { return nil }
        return cleaned
    }
}

/// A friend link opened from outside the app, waiting for the Duels tab to show it.
final class DuelLinkInbox: ObservableObject {
    static let shared = DuelLinkInbox()

    struct Target: Identifiable, Equatable {
        let handle: String
        var id: String { handle }
    }

    @Published var pending: Target?

    private init() {}

    /// Takes the link if it is a friend or duel link; false otherwise.
    func take(_ url: URL) -> Bool {
        guard let handle = DuelLinks.friendHandle(from: url) else { return false }
        pending = Target(handle: handle)
        return true
    }
}

// MARK: - League names

/// The writers who name the leagues, as each language writes them. A league's slug is the key;
/// a language not listed keeps the name the server sends.
enum DuelLeagueNames {
    static func name(slug: String, fallback: String, language: AppLanguage) -> String {
        if let index = slugs.firstIndex(of: slug), let names = table[language.rawValue], index < names.count {
            return names[index]
        }
        if let names = latin[slug], let name = names[language.rawValue] ?? names[language.base] {
            return name
        }
        return fallback
    }

    private static let slugs = [
        "aesop", "homer", "sappho", "virgil", "ovid", "murasaki", "dante", "petrarch", "chaucer", "rabelais",
        "montaigne", "cervantes", "shakespeare", "moliere", "la_fontaine", "goethe", "austen", "pushkin",
        "balzac", "hugo", "andersen", "dickens", "baudelaire", "dostoevsky", "tolstoy", "flaubert", "woolf",
        "borges", "camus", "bovary",
    ]

    /// The scripts other than Latin, and the languages that respell every name.
    private static let table: [String: [String]] = [
        "bg": ["Езоп", "Омир", "Сафо", "Вергилий", "Овидий", "Мурасаки", "Данте", "Петрарка", "Чосър", "Рабле", "Монтен", "Сервантес", "Шекспир", "Молиер", "Лафонтен", "Гьоте", "Остин", "Пушкин", "Балзак", "Юго", "Андерсен", "Дикенс", "Бодлер", "Достоевски", "Толстой", "Флобер", "Улф", "Борхес", "Камю", "Bovary"],
        "lv": ["Ezops", "Homērs", "Sapfo", "Vergilijs", "Ovidijs", "Murasaki", "Dante", "Petrarka", "Čosers", "Rablē", "Monteņs", "Servantess", "Šekspīrs", "Moljērs", "Lafontēns", "Gēte", "Ostina", "Puškins", "Balzaks", "Igo", "Andersens", "Dikenss", "Bodlērs", "Dostojevskis", "Tolstojs", "Flobērs", "Vulfa", "Borhess", "Kamī", "Bovary"],
        "lt": ["Ezopo", "Homero", "Sapfo", "Vergilijaus", "Ovidijaus", "Murasaki", "Dantės", "Petrarkos", "Čoserio", "Rablė", "Montenio", "Servanteso", "Šekspyro", "Moljero", "Lafonteno", "Gėtės", "Ostin", "Puškino", "Balzako", "Hugo", "Anderseno", "Dikenso", "Bodlero", "Dostojevskio", "Tolstojaus", "Flobero", "Vulf", "Borcheso", "Kamiu", "Bovary"],
        "ru": ["Эзоп", "Гомер", "Сапфо", "Вергилий", "Овидий", "Мурасаки", "Данте", "Петрарка", "Чосер", "Рабле",
               "Монтень", "Сервантес", "Шекспир", "Мольер", "Лафонтен", "Гёте", "Остин", "Пушкин", "Бальзак",
               "Гюго", "Андерсен", "Диккенс", "Бодлер", "Достоевский", "Толстой", "Флобер", "Вулф", "Борхес",
               "Камю", "Bovary"],
        "el": ["Αίσωπος", "Όμηρος", "Σαπφώ", "Βιργίλιος", "Οβίδιος", "Μουρασάκι", "Δάντης", "Πετράρχης",
               "Τσόσερ", "Ραμπελαί", "Μονταίνιος", "Θερβάντες", "Σαίξπηρ", "Μολιέρος", "Λα Φονταίν", "Γκαίτε",
               "Όστεν", "Πούσκιν", "Μπαλζάκ", "Ουγκώ", "Άντερσεν", "Ντίκενς", "Μπωντλαίρ", "Ντοστογιέφσκι",
               "Τολστόι", "Φλωμπέρ", "Γουλφ", "Μπόρχες", "Καμύ", "Bovary"],
        "he": ["איזופוס", "הומרוס", "סאפפו", "ורגיליוס", "אובידיוס", "מורסאקי", "דנטה", "פטרארקה", "צ'וסר",
               "רבלה", "מונטן", "סרוונטס", "שייקספיר", "מולייר", "לה פונטן", "גתה", "אוסטן", "פושקין", "בלזק",
               "הוגו", "אנדרסן", "דיקנס", "בודלר", "דוסטויבסקי", "טולסטוי", "פלובר", "וולף", "בורחס", "קאמי",
               "Bovary"],
        "ar": ["إيسوب", "هوميروس", "سافو", "فرجيل", "أوفيد", "موراساكي", "دانتي", "بترارك", "تشوسر", "رابليه",
               "مونتين", "ثيربانتس", "شكسبير", "موليير", "لافونتين", "غوته", "أوستن", "بوشكين", "بلزاك", "هوغو",
               "أندرسن", "ديكنز", "بودلير", "دوستويفسكي", "تولستوي", "فلوبير", "وولف", "بورخيس", "كامو", "Bovary"],
        "ja": ["イソップ", "ホメロス", "サッポー", "ウェルギリウス", "オウィディウス", "紫式部", "ダンテ", "ペトラルカ",
               "チョーサー", "ラブレー", "モンテーニュ", "セルバンテス", "シェイクスピア", "モリエール", "ラ・フォンテーヌ",
               "ゲーテ", "オースティン", "プーシキン", "バルザック", "ユゴー", "アンデルセン", "ディケンズ", "ボードレール",
               "ドストエフスキー", "トルストイ", "フローベール", "ウルフ", "ボルヘス", "カミュ", "Bovary"],
        "zh-Hans": ["伊索", "荷马", "萨福", "维吉尔", "奥维德", "紫式部", "但丁", "彼特拉克", "乔叟", "拉伯雷",
                    "蒙田", "塞万提斯", "莎士比亚", "莫里哀", "拉封丹", "歌德", "奥斯汀", "普希金", "巴尔扎克", "雨果",
                    "安徒生", "狄更斯", "波德莱尔", "陀思妥耶夫斯基", "托尔斯泰", "福楼拜", "伍尔夫", "博尔赫斯", "加缪",
                    "Bovary"],
        "zh-Hant": ["伊索", "荷馬", "莎芙", "維吉爾", "奧維德", "紫式部", "但丁", "佩脫拉克", "喬叟", "拉伯雷",
                    "蒙田", "塞萬提斯", "莎士比亞", "莫里哀", "拉封丹", "歌德", "奧斯汀", "普希金", "巴爾札克", "雨果",
                    "安徒生", "狄更斯", "波特萊爾", "杜斯妥也夫斯基", "托爾斯泰", "福樓拜", "吳爾芙", "波赫士", "卡繆",
                    "Bovary"],
        "ko": ["이솝", "호메로스", "사포", "베르길리우스", "오비디우스", "무라사키 시키부", "단테", "페트라르카", "초서",
               "라블레", "몽테뉴", "세르반테스", "셰익스피어", "몰리에르", "라퐁텐", "괴테", "오스틴", "푸시킨", "발자크",
               "위고", "안데르센", "디킨스", "보들레르", "도스토옙스키", "톨스토이", "플로베르", "울프", "보르헤스", "카뮈",
               "Bovary"],
    ]

    /// The Latin-script languages: only the names that change from one language to another.
    private static let latin: [String: [String: String]] = [
        "aesop": ["et": "Aisopos", "fr": "Ésope", "es": "Esopo", "de": "Äsop", "pt-BR": "Esopo", "pt-PT": "Esopo", "it": "Esopo",
                  "tr": "Ezop", "pl": "Ezop", "ro": "Esop", "nl": "Aesopus", "sv": "Aisopos", "hu": "Aiszóposz",
                  "cs": "Ezop", "da": "Æsop", "nb": "Æsop", "hr": "Ezop", "sl": "Ezop", "sk": "Ezop", "fi": "Aisopos"],
        "homer": ["et": "Homeros", "fr": "Homère", "es": "Homero", "pt-BR": "Homero", "pt-PT": "Homero", "it": "Omero",
                  "tr": "Homeros", "nl": "Homerus", "sv": "Homeros", "hu": "Homérosz", "cs": "Homér", "sk": "Homér",
                  "fi": "Homeros"],
        "sappho": ["es": "Safo", "pt-BR": "Safo", "pt-PT": "Safo", "it": "Saffo", "pl": "Safona", "sv": "Sapfo",
                   "hu": "Szapphó", "cs": "Sapfó", "da": "Sapfo", "nb": "Sapfo", "hr": "Sapfo", "sl": "Sapfo",
                   "sk": "Sapfo", "fi": "Sapfo"],
        "virgil": ["et": "Vergilius", "fr": "Virgile", "es": "Virgilio", "de": "Vergil", "pt-BR": "Virgílio", "pt-PT": "Virgílio",
                   "it": "Virgilio", "tr": "Vergilius", "pl": "Wergiliusz", "ro": "Vergiliu", "nl": "Vergilius",
                   "sv": "Vergilius", "hu": "Vergilius", "cs": "Vergilius", "da": "Vergil", "nb": "Vergil",
                   "hr": "Vergilije", "sl": "Vergil", "sk": "Vergílius", "fi": "Vergilius"],
        "ovid": ["et": "Ovidius", "fr": "Ovide", "es": "Ovidio", "pt-BR": "Ovídio", "pt-PT": "Ovídio", "it": "Ovidio",
                 "tr": "Ovidius", "pl": "Owidiusz", "ro": "Ovidiu", "nl": "Ovidius", "sv": "Ovidius", "hu": "Ovidius",
                 "cs": "Ovidius", "hr": "Ovidije", "sk": "Ovídius", "fi": "Ovidius"],
        "petrarch": ["et": "Petrarca", "fr": "Pétrarque", "es": "Petrarca", "de": "Petrarca", "pt-BR": "Petrarca", "pt-PT": "Petrarca",
                     "it": "Petrarca", "tr": "Petrarca", "pl": "Petrarka", "ro": "Petrarca", "nl": "Petrarca",
                     "sv": "Petrarca", "hu": "Petrarca", "cs": "Petrarca", "da": "Petrarca", "nb": "Petrarca",
                     "hr": "Petrarca", "sl": "Petrarca", "sk": "Petrarca", "fi": "Petrarca"],
        "pushkin": ["et": "Puškin", "fr": "Pouchkine", "de": "Puschkin", "pt-BR": "Púchkin", "it": "Puškin", "tr": "Puşkin",
                    "pl": "Puszkin", "ro": "Pușkin", "nl": "Poesjkin", "sv": "Pusjkin", "hu": "Puskin", "cs": "Puškin",
                    "da": "Pusjkin", "nb": "Pusjkin", "hr": "Puškin", "sl": "Puškin", "sk": "Puškin", "fi": "Puškin"],
        "dostoevsky": ["et": "Dostojevski", "fr": "Dostoïevski", "es": "Dostoyevski", "de": "Dostojewski", "pt-BR": "Dostoiévski",
                       "pt-PT": "Dostoiévski", "it": "Dostoevskij", "tr": "Dostoyevski", "pl": "Dostojewski",
                       "ro": "Dostoievski", "nl": "Dostojevski", "sv": "Dostojevskij", "hu": "Dosztojevszkij",
                       "cs": "Dostojevskij", "da": "Dostojevskij", "nb": "Dostojevskij", "hr": "Dostojevski",
                       "sl": "Dostojevski", "sk": "Dostojevskij", "fi": "Dostojevski"],
        "tolstoy": ["et": "Tolstoi", "fr": "Tolstoï", "es": "Tolstói", "de": "Tolstoi", "pt-BR": "Tolstói", "pt-PT": "Tolstói",
                    "it": "Tolstoj", "pl": "Tołstoj", "ro": "Tolstoi", "nl": "Tolstoj", "sv": "Tolstoj",
                    "hu": "Tolsztoj", "cs": "Tolstoj", "da": "Tolstoj", "nb": "Tolstoj", "hr": "Tolstoj",
                    "sl": "Tolstoj", "sk": "Tolstoj", "fi": "Tolstoi"],
    ]
}

/// "@anna", kept from left to right inside a text in Arabic or Hebrew.
func atHandle(_ handle: String) -> String { "\u{2066}@\(handle)\u{2069}" }
