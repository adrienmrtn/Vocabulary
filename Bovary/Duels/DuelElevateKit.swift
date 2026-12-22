import SwiftUI
import UIKit

/// Briques propres aux duels dans le design « Elevate arrondi » : les quelques teintes que les
/// maquettes ajoutent aux jetons `DS`, et les animations d'attente (recherche d'un adversaire,
/// réponse d'un ami).

// MARK: - Teintes

/// Les teintes de l'écran de duel qui n'existent pas dans `DS` (maquette AEr24). Les couleurs
/// des ligues et des trophées restent dans `DuelPalette`. Les gris posés sur le fond de page
/// ont une valeur nuit ; les teintes de verdict et celles posées sur une illustration, non.
enum DuelTheme {
    // Bovary's warm greys and verdict colours (the app's cards, lines and lips).
    /// Fond gris très clair du bloc de score.
    static let scoreBlock = Color.mist
    /// Filet à l'intérieur du bloc de score.
    static let scoreRule = Color.line
    /// Piste de l'anneau du minuteur.
    static let timerTrack = Color.lip
    /// Case d'une question à venir.
    static let stripIdle = Color.line
    /// Case d'une question réussie.
    static let stripRight = DS.success
    /// Case d'une question ratée, et minuteur dans les dernières secondes.
    static let stripWrong = DS.danger
    /// Étiquette d'une manche qui n'est pas en cours.
    static let faint = Color(hex: 0xB0A8A2)
    /// Voile posé sur l'illustration d'une ligue pour y lire du texte blanc.
    static let scrim = Color.ink
    /// Texte secondaire sur l'illustration d'une ligue.
    static let onArtSecondary = Color.white.opacity(0.86)

    /// Confettis lisibles sur le fond de l'écran : le bleu marine devient crème en mode nuit.
    static let confetti: [Color] = [
        DuelPalette.saffron, DuelPalette.coral, DS.accent, stripRight,
        Color.plum,
    ]
}

// MARK: - Recherche

/// L'attente autour d'un avatar : des ondes qui s'élargissent, un arc qui balaie le tour et
/// une pastille en orbite. Immobile quand « Réduire les animations » est actif.
struct DuelSearchRadar: View {
    var color: Color = DS.accent
    var size: CGFloat = 104
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 30.0, paused: reduceMotion)) { context in
            let time: Double = reduceMotion ? 0 : context.date.timeIntervalSinceReferenceDate
            ZStack {
                wave(phase: phase(time, index: 0))
                wave(phase: phase(time, index: 1))
                wave(phase: phase(time, index: 2))
                sweep(time)
                satellite(time)
            }
        }
        .frame(width: size, height: size)
        .accessibilityHidden(true)
    }

    /// Avancement (0 → 1) de l'onde n° `index`, décalée d'un tiers de période.
    private func phase(_ time: Double, index: Int) -> Double {
        let shifted = time / 2.1 + Double(index) / 3
        return shifted - shifted.rounded(.down)
    }

    private func wave(phase: Double) -> some View {
        Circle()
            .stroke(color.opacity(0.42 * (1 - phase)), lineWidth: 2)
            .frame(width: size, height: size)
            .scaleEffect(1 + 0.5 * CGFloat(phase))
    }

    private func sweep(_ time: Double) -> some View {
        let turn = (time * 210).truncatingRemainder(dividingBy: 360)
        return Circle()
            .trim(from: 0, to: 0.2)
            .stroke(color, style: StrokeStyle(lineWidth: 3, lineCap: .round))
            .frame(width: size + 14, height: size + 14)
            .rotationEffect(.degrees(turn))
    }

    private func satellite(_ time: Double) -> some View {
        let turn = (time * 95).truncatingRemainder(dividingBy: 360)
        return Circle()
            .fill(color)
            .frame(width: 8, height: 8)
            .offset(y: -(size / 2 + 16))
            .rotationEffect(.degrees(-turn))
    }
}

/// Trois points qui sautillent l'un après l'autre : « en attente ».
struct DuelWaitingDots: View {
    var color: Color = DS.accent
    var size: CGFloat = 6
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 30.0, paused: reduceMotion)) { context in
            let time: Double = reduceMotion ? 0 : context.date.timeIntervalSinceReferenceDate
            HStack(spacing: size * 0.7) {
                dot(lift: lift(time, index: 0))
                dot(lift: lift(time, index: 1))
                dot(lift: lift(time, index: 2))
            }
        }
        .accessibilityHidden(true)
    }

    private func lift(_ time: Double, index: Int) -> Double {
        max(0, sin(time * 5.2 - Double(index) * 0.9))
    }

    private func dot(lift: Double) -> some View {
        Circle()
            .fill(color)
            .frame(width: size, height: size)
            .offset(y: -size * 0.7 * CGFloat(lift))
            .opacity(0.45 + 0.55 * lift)
    }
}

// MARK: - Face-à-face

/// Le rond central d'un face-à-face : « VS », puis un nombre (secondes d'attente, 3, 2, 1).
struct DuelVersusBadge: View {
    /// Le nombre à afficher à la place de « VS ».
    var number: Int? = nil
    /// Le nombre est un compte à rebours de départ : il arrive en grand.
    var counting: Bool = false
    /// État éteint (défi refusé, pas d'adversaire).
    var muted: Bool = false
    var size: CGFloat = 68

    var body: some View {
        ZStack {
            Circle()
                .fill(muted ? DS.inkTertiary : Color(hex: 0xC98900))
                .frame(width: size, height: size)
                .offset(y: 5)
            Circle()
                .fill(muted ? DS.hairline : Color.sunYellow)
                .frame(width: size, height: size)
            if let number {
                Text("\(number)")
                    .font(.jakarta(size: counting ? size * 0.5 : size * 0.42, weight: .heavy))
                    .monospacedDigit()
                    .foregroundStyle(DS.ink)
                    .contentTransition(.numericText(countsDown: true))
                    .id(counting ? number : -1)
                    .transition(.scale(scale: 2.2).combined(with: .opacity))
            } else {
                Text("VS")
                    .font(.slab(size * 0.34, .heavy))
                    .foregroundStyle(muted ? DS.inkSecondary : DS.ink)
                    .transition(.scale(scale: 0.5).combined(with: .opacity))
            }
        }
    }
}

/// Un joueur dans un face-à-face : son avatar cerclé, son pseudo et ses trophées.
struct DuelVersusCard: View {
    let avatarId: String?
    let initial: String
    let handle: String
    /// Drapeau ou autre suffixe du pseudo.
    var suffix: String = ""
    var trophies: Int? = nil
    var ring: Color = DS.accent
    /// Pastille verte « en ligne » sur l'avatar.
    var online: Bool = false
    /// The card stands on the blue sky: white letters.
    var onSky: Bool = false

    var body: some View {
        VStack(spacing: 12) {
            DuelAvatar(avatarId: avatarId, initial: initial, size: 104, ring: ring, ringWidth: 4)
                .overlay(alignment: .bottomTrailing) {
                    if online {
                        DuelOnlineDot(size: 20)
                            .offset(x: -4, y: -4)
                    }
                }
            VStack(spacing: 6) {
                HStack(spacing: 6) {
                    Text(atHandle(handle))
                        .font(DS.title(.title3, .bold))
                        .foregroundStyle(onSky ? Color.white : DS.ink)
                        .lineLimit(1)
                        .minimumScaleFactor(0.7)
                    if !suffix.isEmpty {
                        Text(suffix).font(.system(size: 20))
                    }
                }
                if let trophies {
                    DuelTrophyCount(value: trophies, size: 15, color: onSky ? .white : DS.inkSecondary)
                }
            }
        }
        .frame(maxWidth: .infinity)
    }
}

// MARK: - Titres de section

/// The title of a section of the duel pages, in the app's page-title face.
struct DuelSectionTitle: View {
    let text: String

    var body: some View {
        Text(text)
            .font(.slab(20))
            .foregroundStyle(DS.ink)
            .accessibilityAddTraits(.isHeader)
    }
}
