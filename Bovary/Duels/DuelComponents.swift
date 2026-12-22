import SwiftUI
import UIKit

// MARK: - Palette

/// Les couleurs des illustrations (direction affiche du site) : celles des ligues, des trophées
/// et des médailles. Le reste de l'interface des duels passe par les jetons `DS`.
enum DuelPalette {
    // Sophia's names, Bovary's colours: the duels wear the app's accents.
    static let saffron = Color.sunYellow
    static let coral = Color.coral
    static let navy = Color.brandBlue
    static let cream = Color.mist
    static let night = Color.ink

    static let confetti: [Color] = [saffron, coral, navy, Color.lagoon, Color.skyLight]
}

extension Color {
    /// « #1A3A6B » ; une valeur illisible donne le bleu marine de l'app.
    init(duelHex hex: String) {
        let cleaned = hex.trimmingCharacters(in: CharacterSet(charactersIn: "# "))
        var value: UInt64 = 0
        if cleaned.count != 6 || !Scanner(string: cleaned).scanHexInt64(&value) {
            value = 0x1A3A6B
        }
        self.init(
            red: Double((value >> 16) & 0xFF) / 255,
            green: Double((value >> 8) & 0xFF) / 255,
            blue: Double(value & 0xFF) / 255
        )
    }
}

// MARK: - Haptiques

/// Les vibrations des duels, réunies ici pour qu'un même moment sonne partout pareil.
enum DuelHaptics {
    private static func impact(_ style: UIImpactFeedbackGenerator.FeedbackStyle, _ intensity: CGFloat = 1) {
        UIImpactFeedbackGenerator(style: style).impactOccurred(intensity: intensity)
    }

    private static func after(_ delay: Double, _ work: @escaping () -> Void) {
        Task {
            try? await Task.sleep(for: .seconds(delay))
            work()
        }
    }

    /// Un bouton secondaire, une ligne de liste.
    static func tap() { impact(.light, 0.7) }

    /// Le défilement des adversaires pendant la recherche, un cran du curseur.
    static func tick() { impact(.soft, 0.45) }

    /// Le joueur verrouille sa réponse.
    static func lock() {
        impact(.rigid, 0.9)
    }

    /// L'adversaire vient de répondre.
    static func opponentAnswered() { impact(.soft, 0.8) }

    /// Bonne réponse : le verdict du vocabulaire commun (`Haptics`).
    static func correct() {
        Haptics.success()
    }

    /// Mauvaise réponse, recherche ou défi qui échoue.
    static func wrong() {
        Haptics.error()
    }

    /// L'instant du dernier avertissement de chrono.
    private static var lastClockWarning = Date.distantPast

    /// Les dernières secondes du chrono. Le déroulé appelle ce cran à 3, 2 puis 1 seconde :
    /// seul le premier vibre (un avertissement par question, pas une rafale).
    static func clock() {
        let now = Date()
        guard now.timeIntervalSince(lastClockWarning) > 2.5 else { return }
        lastClockWarning = now
        Haptics.warning()
    }

    /// 3, 2, 1 ; puis le départ, plus appuyé.
    static func countdown(final: Bool) {
        if final {
            impact(.heavy, 1)
            after(0.07) { impact(.rigid, 1) }
        } else {
            impact(.medium, 0.85)
        }
    }

    static func opponentFound() {
        impact(.heavy, 1)
        after(0.09) { impact(.rigid, 0.9) }
        after(0.2) { impact(.soft, 0.7) }
    }

    static func suddenDeath() {
        UINotificationFeedbackGenerator().notificationOccurred(.warning)
        after(0.18) { impact(.heavy, 1) }
    }

    /// Victoire : la récompense du vocabulaire commun.
    static func victory() {
        Haptics.celebrate()
    }

    static func defeat() {
        impact(.heavy, 0.8)
        after(0.2) { impact(.soft, 0.6) }
    }

    /// Le compteur de trophées qui défile : de plus en plus net à l'approche du total.
    static func trophyTick(progress: Double) {
        impact(.light, 0.35 + 0.5 * min(max(progress, 0), 1))
    }

    static func trophyLanded() {
        impact(.rigid, 1)
    }

    /// Montée de ligue : une salve, puis le coup de la nouvelle ligue qui se pose.
    static func promotion() {
        UINotificationFeedbackGenerator().notificationOccurred(.success)
        for step in 1...4 {
            after(0.09 * Double(step)) { impact(.rigid, 0.55 + 0.1 * Double(step)) }
        }
        after(0.6) { impact(.heavy, 1) }
    }
}

// MARK: - Trophées

/// Le pictogramme du trophée, pour les compteurs.
struct DuelTrophyIcon: View {
    var size: CGFloat = 16

    var body: some View {
        Image("obj_trophy")
            .resizable()
            .scaledToFit()
            .frame(width: size * 1.25, height: size * 1.25)
            .accessibilityHidden(true)
    }
}

/// « 🏆 1 240 » : le pictogramme et un nombre de trophées, groupé dans la langue de l'app.
struct DuelTrophyCount: View {
    @Environment(LanguageManager.self) private var languageManager
    let value: Int
    var size: CGFloat = 15
    var color: Color = DS.ink

    var body: some View {
        HStack(spacing: size * 0.3) {
            DuelTrophyIcon(size: size * 0.92)
            Text(value.formatted(language: languageManager.current))
                .font(.jakarta(size: size, weight: .heavy))
                .monospacedDigit()
                .foregroundStyle(color)
                .contentTransition(.numericText())
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(String(format: languageManager.text("duel.trophies.count"), value)))
    }
}

// MARK: - Avatars

/// L'avatar d'un joueur, cerclé d'un liseré (la couleur du camp). Sans ombre : le style
/// « Elevate arrondi » sépare par des bordures.
struct DuelAvatar: View {
    let avatarId: String?
    let initial: String
    var size: CGFloat = 56
    var ring: Color = .white
    var ringWidth: CGFloat = 3

    var body: some View {
        AvatarCircle(avatarId: avatarId, initial: initial, size: size)
            .overlay(Circle().strokeBorder(ring, lineWidth: ringWidth))
    }
}

// MARK: - Ligues

/// A league: one object of Bovary's kit and one soft ground, always the same for a league.
enum DuelLeagueLook {
    private static let objects = ["obj_book", "obj_quill", "obj_letter", "obj_rose", "obj_idea", "obj_openbook",
                                  "obj_lorgnette", "obj_bubble", "obj_magnifier", "obj_books", "obj_flame"]
    private static let grounds: [Color] = [
        .blueTint, Color.cloud.opacity(0.55), Color.sunYellow.opacity(0.2),
        Color.lagoon.opacity(0.16), Color.plum.opacity(0.13), Color.coral.opacity(0.16),
    ]

    static func object(for position: Int) -> String {
        position >= 30 ? "obj_trophy" : objects[(max(position, 1) - 1) % objects.count]
    }

    static func ground(for position: Int) -> Color {
        grounds[(max(position, 1) - 1) % grounds.count]
    }
}

/// The league's object on its round ground, for the cards.
struct DuelLeagueBadge: View {
    let position: Int
    var size: CGFloat = 84
    /// A league still ahead: greyed, with its lock.
    var locked: Bool = false

    var body: some View {
        ZStack {
            Circle().fill(locked ? Color.mist : DuelLeagueLook.ground(for: position))
            Image(DuelLeagueLook.object(for: position))
                .resizable()
                .scaledToFit()
                .frame(width: size * 0.64, height: size * 0.64)
                .saturation(locked ? 0 : 1)
                .opacity(locked ? 0.4 : 1)
        }
        .frame(width: size, height: size)
        .overlay(alignment: .bottomTrailing) {
            if locked {
                Image(systemName: "lock.fill")
                    .font(.system(size: size * 0.16, weight: .bold))
                    .foregroundStyle(DS.inkSecondary)
                    .frame(width: size * 0.36, height: size * 0.36)
                    .background(Circle().fill(Color.white))
                    .overlay(Circle().strokeBorder(Color.line, lineWidth: 1.5))
            }
        }
        .accessibilityHidden(true)
    }
}

/// A league in full screen: Bovary's blue sky, its pink clouds, and the league's object above
/// the words. It never takes touches.
struct DuelLeagueBackdrop: View {
    let league: DuelLeague?

    var body: some View {
        GeometryReader { proxy in
            let size = proxy.size
            ZStack {
                Color.skyBlue
                Capsule().fill(Color.skyLight).frame(width: 90, height: 32)
                    .position(x: size.width * 0.8, y: size.height * 0.15)
                Capsule().fill(Color.skyLight).frame(width: 60, height: 22)
                    .position(x: size.width * 0.16, y: size.height * 0.25)
                Circle().fill(Color.cloud).frame(width: 190, height: 190)
                    .position(x: size.width * 0.04, y: size.height * 0.53)
                Circle().fill(Color.cloud).frame(width: 150, height: 150)
                    .position(x: size.width * 0.98, y: size.height * 0.55)
                Ellipse().fill(Color.blueDark)
                    .frame(width: size.width * 1.7, height: size.height)
                    .position(x: size.width / 2, y: size.height * 1.02)
                Circle().fill(Color.white)
                    .frame(width: 210, height: 210)
                    .position(x: size.width / 2, y: size.height * 0.34)
                Image(DuelLeagueLook.object(for: league?.position ?? 1))
                    .resizable()
                    .scaledToFit()
                    .frame(width: 136, height: 136)
                    .position(x: size.width / 2, y: size.height * 0.34)
            }
        }
        .clipped()
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

/// The ground of the screens where two readers face each other: the opponent in the blue sky,
/// the player on the white page.
struct DuelFacingGround: View {
    var body: some View {
        GeometryReader { proxy in
            let size = proxy.size
            VStack(spacing: 0) {
                ZStack {
                    Color.skyBlue
                    Capsule().fill(Color.skyLight).frame(width: 76, height: 28)
                        .position(x: size.width - 70, y: size.height * 0.15)
                    Capsule().fill(Color.skyLight).frame(width: 52, height: 20)
                        .position(x: 46, y: size.height * 0.23)
                    Circle().fill(Color.cloud).frame(width: 130, height: 130)
                        .position(x: 12, y: size.height * 0.52)
                    Circle().fill(Color.cloud).frame(width: 120, height: 120)
                        .position(x: size.width - 14, y: size.height * 0.52)
                }
                .frame(height: size.height * 0.52)
                .clipShape(ArcBottom(rise: 34))
                Color.white
            }
        }
        .background(Color.white)
        .ignoresSafeArea()
        .accessibilityHidden(true)
    }
}

/// Jauge vers la ligue suivante (safran, la couleur des trophées).
struct DuelProgressBar: View {
    let progress: Double
    var tint: Color = DuelPalette.saffron
    var track: Color = Color.line
    var height: CGFloat = 10

    var body: some View {
        GeometryReader { proxy in
            ZStack(alignment: .leading) {
                Capsule().fill(track)
                Capsule()
                    .fill(tint)
                    .frame(width: max(height, proxy.size.width * min(max(progress, 0), 1)))
            }
        }
        .frame(height: height)
        .accessibilityHidden(true)
    }
}

/// Le nom d'une ligue dans la langue de l'app : « Ligue Vermeer », « Vermeer League ».
enum DuelFormat {
    static func leagueName(_ league: DuelLeague?, language: AppLanguage) -> String {
        guard let league else { return "" }
        let name = DuelLeagueNames.name(slug: league.slug, fallback: league.name, language: language)
        return String(format: LanguageManager.shared.text("duel.league.name"), name)
    }

    /// La valeur d'un curseur avec son unité : « 1492 », « 71 % », « 206 bones ».
    static func sliderValue(_ value: Double, unit: String?) -> String {
        let number = value == value.rounded() ? String(Int(value)) : String(format: "%.1f", value)
        switch unit {
        case nil, "", "year": return number
        case "%": return "\(number) %"
        // Un compteur japonais (日, 冊, か国…) se colle au nombre : « 13植民地 ».
        case let other? where other.unicodeScalars.first.map({ (0x3040...0x30FF).contains($0.value) || (0x4E00...0x9FFF).contains($0.value) }) == true:
            return "\(number)\(other)"
        case let other?: return "\(number) \(other)"
        }
    }
}

// MARK: - Images de question

/// Les drapeaux hébergés sont des fichiers 640 × 800 où le drapeau est posé sur une marge beige
/// (« papier », cuite dans l'image par scripts/duels_images.py) : affichés tels quels, ils
/// gardent ce fond beige derrière eux, en clair comme en sombre. On ne peut pas réécrire les
/// fichiers ; l'app rogne donc la marge et ne garde que le drapeau, posé à même la page.
/// Une image sans cette marge (portrait, tableau, monument) ressort inchangée.
enum DuelImageTrimmer {
    private static let cache = NSCache<NSString, UIImage>()
    /// Les adresses des images laissées telles quelles (rien à rogner).
    private static let untouched = NSCache<NSString, NSNumber>()

    /// L'image sans sa marge, et si elle a été rognée (un drapeau, à montrer avec un filet).
    static func trimmed(_ image: UIImage, key: String) -> (image: UIImage, flat: Bool) {
        let cacheKey = key as NSString
        if let cached = cache.object(forKey: cacheKey) { return (cached, true) }
        if untouched.object(forKey: cacheKey) != nil { return (image, false) }
        guard let result = trim(image) else {
            untouched.setObject(NSNumber(value: true), forKey: cacheKey)
            return (image, false)
        }
        cache.setObject(result, forKey: cacheKey)
        return (result, true)
    }

    /// La couleur de la marge (232, 228, 218), ou la même assombrie par l'ombre portée du drapeau.
    private static func isPaper(_ red: UInt8, _ green: UInt8, _ blue: UInt8) -> Bool {
        let level = Double(red) / 232
        guard level >= 0.55, level <= 1.06 else { return false }
        return abs(Double(green) / 228 - level) < 0.035 && abs(Double(blue) / 218 - level) < 0.045
    }

    private static func trim(_ image: UIImage) -> UIImage? {
        guard let source = image.cgImage, source.width >= 64, source.height >= 64 else { return nil }
        // Une copie réduite suffit à trouver les bords, à deux points près.
        let width = 320
        let height = max(Int((Double(source.height) / Double(source.width) * Double(width)).rounded()), 1)
        var buffer = [UInt8](repeating: 0, count: width * height * 4)
        let drawn: Bool = buffer.withUnsafeMutableBytes { bytes -> Bool in
            guard let context = CGContext(
                data: bytes.baseAddress,
                width: width,
                height: height,
                bitsPerComponent: 8,
                bytesPerRow: width * 4,
                space: CGColorSpaceCreateDeviceRGB(),
                bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue
            ) else { return false }
            context.interpolationQuality = .medium
            context.draw(source, in: CGRect(x: 0, y: 0, width: width, height: height))
            return true
        }
        guard drawn else { return nil }
        let pixels = buffer

        // Le pourtour doit être de la marge : sinon l'image occupe tout son cadre, rien à rogner.
        var ring = 0
        var ringPaper = 0
        var rows = [Int](repeating: 0, count: height)
        var columns = [Int](repeating: 0, count: width)
        for y in 0..<height {
            for x in 0..<width {
                let index = (y * width + x) * 4
                let paper = isPaper(pixels[index], pixels[index + 1], pixels[index + 2])
                if y < 2 || y >= height - 2 || x < 2 || x >= width - 2 {
                    ring += 1
                    if paper { ringPaper += 1 }
                }
                if !paper {
                    rows[y] += 1
                    columns[x] += 1
                }
            }
        }
        guard ring > 0, Double(ringPaper) / Double(ring) >= 0.97 else { return nil }

        // Le drapeau : les lignes et les colonnes nettement hors marge (l'ombre n'en fait pas partie).
        let rowFloor = Double(rows.max() ?? 0) * 0.4
        let columnFloor = Double(columns.max() ?? 0) * 0.4
        guard rowFloor > 0, columnFloor > 0,
              let top = rows.firstIndex(where: { Double($0) >= rowFloor }),
              let bottom = rows.lastIndex(where: { Double($0) >= rowFloor }),
              let left = columns.firstIndex(where: { Double($0) >= columnFloor }),
              let right = columns.lastIndex(where: { Double($0) >= columnFloor }),
              bottom > top, right > left else { return nil }

        // Retour aux points du fichier, trois de moins de chaque côté : le filet noir du bord part avec.
        let scaleX = Double(source.width) / Double(width)
        let scaleY = Double(source.height) / Double(height)
        let inset = 3.0
        let rect = CGRect(
            x: Double(left) * scaleX + inset,
            y: Double(top) * scaleY + inset,
            width: Double(right + 1 - left) * scaleX - inset * 2,
            height: Double(bottom + 1 - top) * scaleY - inset * 2
        ).integral
        guard Double(rect.width) >= Double(source.width) * 0.3, Double(rect.height) >= Double(source.height) * 0.12,
              let cropped = source.cropping(to: rect) else { return nil }
        return UIImage(cgImage: cropped, scale: image.scale, orientation: image.imageOrientation)
    }
}

// MARK: - Boutons

/// The main button of the duels: the app's own (`ChunkyStyle`), a pill on its darker lip. It
/// does not vibrate by itself: each call picks its haptic (`DuelHaptics`).
struct DuelPlayButtonStyle: ButtonStyle {
    var fill: Color = DS.accent
    var edge: Color = .blueDark
    var foreground: Color = .white

    func makeBody(configuration: Configuration) -> some View {
        ChunkyStyle(fill: fill, shadow: edge, text: foreground).makeBody(configuration: configuration)
    }
}
