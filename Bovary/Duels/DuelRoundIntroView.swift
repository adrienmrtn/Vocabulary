import SwiftUI

/// Bovary's duel subjects (the server's keys): their name, symbol and colour.
enum DuelSubjects {
    static func name(_ key: String, language: AppLanguage) -> String {
        switch key {
        case "meanings": return tr("Meanings")
        case "synonyms": return tr("Synonyms")
        case "origins": return tr("Word origins")
        case "speeches": return tr("Speeches")
        case "quotes": return tr("Quotes")
        case "expressions": return tr("Expressions")
        case "w_odd": return tr("Odd one out")
        case "w_better": return tr("Say it better")
        case "w_used": return tr("Well used?")
        case "w_pairs": return tr("Pairs")
        case "e_gap": return tr("Complete the expression")
        case "e_era": return tr("Expressions through time")
        case "e_origin": return tr("Where they come from")
        case "q_gap": return tr("The missing word")
        case "q_lit": return tr("Words in literature")
        case "q_tf": return tr("Who wrote it?")
        case "s_gap": return tr("Complete the speech")
        case "s_title": return tr("Which speech?")
        case "s_tf": return tr("Who said it?")
        default: return tr(key)
        }
    }

    static func icon(_ key: String) -> String {
        switch key {
        case "meanings": return "character.book.closed.fill"
        case "synonyms": return "arrow.left.arrow.right"
        case "origins": return "leaf.fill"
        case "speeches": return "mic.fill"
        case "quotes": return "quote.opening"
        case "expressions": return "bubble.left.fill"
        case "w_odd": return "circle.grid.2x2.fill"
        case "w_better": return "pencil.and.scribble"
        case "w_used": return "text.badge.checkmark"
        case "w_pairs": return "rectangle.2.swap"
        case "e_gap", "q_gap", "s_gap": return "text.insert"
        case "e_era": return "hourglass"
        case "e_origin": return "book.fill"
        case "q_lit": return "books.vertical.fill"
        case "q_tf", "s_tf": return "checkmark.seal.fill"
        case "s_title": return "mic.fill"
        default: return "questionmark"
        }
    }

    /// The object of the kit that stands for a subject.
    static func art(_ key: String) -> String {
        switch key {
        case "meanings", "w_used": return "obj_book"
        case "synonyms", "w_pairs", "w_odd": return "obj_books"
        case "origins", "e_origin", "e_era": return "obj_magnifier"
        case "w_better", "q_gap": return "obj_quill"
        case "q_lit": return "obj_openbook"
        case "q_tf", "s_tf": return "obj_lorgnette"
        case "quotes": return "obj_quill"
        case "expressions", "e_gap": return "obj_bubble"
        case "speeches", "s_gap", "s_title": return "obj_letter"
        default: return "obj_idea"
        }
    }

    static func color(_ key: String) -> Color {
        switch key {
        case "meanings": return .brandBlue
        case "synonyms": return Color.lagoon
        case "origins": return Color(hex: 0x1F9D5C)
        case "speeches": return Color.plum
        case "quotes": return .accentPink
        case "expressions": return Color.coral
        default:
            // The exercises take their theme's colour.
            if key.hasPrefix("w_") { return .brandBlue }
            if key.hasPrefix("e_") { return Color.coral }
            if key.hasPrefix("q_") { return .accentPink }
            if key.hasPrefix("s_") { return Color.plum }
            return DuelPalette.saffron
        }
    }
}

/// L'annonce d'une manche, par-dessus l'écran de jeu : trois matières au choix (et le temps qui
/// reste pour choisir), la matière que l'adversaire est en train de choisir puis celle qu'il a
/// retenue, ou le sprint final. Fond blanc, comme le reste du duel.
struct DuelRoundIntroView: View {
    @Environment(LanguageManager.self) private var languageManager
    let model: DuelGameModel
    let intro: DuelGameModel.RoundIntro
    let opponentHandle: String
    /// L'annonce couvre l'écran de jeu : elle porte son propre bouton pour quitter le duel.
    let onQuit: () -> Void

    var body: some View {
        ZStack {
            DS.canvas.opacity(0.98).ignoresSafeArea()

            VStack(spacing: 20) {
                Text(String(format: languageManager.text("duel.round.title"), intro.number).uppercased(with: Translations.locale))
                    .font(.jakarta(size: 12, weight: .heavy))
                    .scriptTracking(1.6)
                    .foregroundStyle(DS.accent)

                switch intro.kind {
                case .pick:
                    if intro.mine {
                        myPick
                    } else {
                        theirPick
                    }
                case .sprint:
                    sprint
                case .mixed:
                    EmptyView()
                }
            }
            .padding(.horizontal, 24)
            .frame(maxWidth: 520)
        }
        .overlay(alignment: .topLeading) {
            // Même place que le bouton de l'écran de jeu, qu'elle recouvre.
            RoundIconButton(
                systemImage: "xmark",
                accessibilityLabel: languageManager.text("duel.quit.title"),
                action: onQuit
            )
            .padding(.leading, 24)
            .padding(.top, 8)
        }
    }

    // MARK: - À moi de choisir

    private var myPick: some View {
        VStack(spacing: 18) {
            Text(languageManager.text("duel.round.pick.title"))
                .font(DS.title(.title, .semibold))
                .foregroundStyle(DS.ink)
                .multilineTextAlignment(.center)

            if let deadline = intro.deadline, intro.chosen == nil {
                TimelineView(.animation(minimumInterval: 1.0 / 20.0)) { timeline in
                    let window = max(deadline.timeIntervalSince(intro.opensAt), 0.1)
                    let remaining = max(deadline.timeIntervalSince(timeline.date), 0)
                    DuelProgressBar(progress: min(remaining / window, 1), tint: DS.accent, track: DS.accentTint, height: 5)
                }
            } else {
                Color.clear.frame(height: 5)
            }

            VStack(spacing: 10) {
                ForEach(Array(intro.options.enumerated()), id: \.element) { index, subject in
                    Button {
                        model.pickSubject(subject)
                    } label: {
                        subjectCard(subject, selected: intro.chosen == subject, dimmed: intro.chosen != nil && intro.chosen != subject)
                    }
                    // Le choix vibre déjà (`DuelHaptics.lock`).
                    .buttonStyle(PressableStyle(scale: 0.97, haptic: false))
                    .disabled(intro.chosen != nil)
                    .dsStagger(index, step: 0.07, base: 0.1)
                }
            }
        }
    }

    // MARK: - À l'adversaire de choisir

    private var theirPick: some View {
        VStack(spacing: 18) {
            if let chosen = intro.chosen {
                Text(String(format: languageManager.text("duel.round.pick.theirChoice"), opponentHandle))
                    .font(DS.sans(.headline, .semibold))
                    .foregroundStyle(DS.inkSecondary)
                    .multilineTextAlignment(.center)
                subjectCard(chosen, selected: true, dimmed: false)
                    .transition(.scale(scale: 0.7).combined(with: .opacity))
            } else {
                DuelPulseRings(color: DS.accent)
                    .frame(width: 64, height: 64)
                    .padding(.vertical, 26)
                Text(String(format: languageManager.text("duel.round.pick.theirs"), opponentHandle))
                    .font(DS.title(.title3, .semibold))
                    .foregroundStyle(DS.ink)
                    .multilineTextAlignment(.center)
                DuelWaitingDots(color: DS.accent)
            }
        }
    }

    // MARK: - Sprint

    private var sprint: some View {
        VStack(spacing: 14) {
            Image("bonus_boost")
                .resizable()
                .scaledToFit()
                .padding(20)
                .frame(width: 120, height: 120)
                .background(Circle().fill(Color.sunYellow.opacity(0.2)))
                .dsPopIn(delay: 0.1)
            Text(languageManager.text("duel.round.sprint.title"))
                .font(DS.title(.largeTitle, .heavy))
                .foregroundStyle(DS.ink)
                .multilineTextAlignment(.center)
            Text(languageManager.text("duel.round.sprint.body"))
                .font(DS.sans(.body, .medium))
                .foregroundStyle(DS.inkSecondary)
                .multilineTextAlignment(.center)
        }
    }

    // MARK: - Une matière

    /// Une matière en carte d'option : sa pastille de couleur, son nom, et la coche une fois
    /// retenue.
    private func subjectCard(_ subject: String, selected: Bool, dimmed: Bool) -> some View {
        let state: DSOptionState = selected ? .selected : (dimmed ? .dimmed : .idle)
        return HStack(spacing: 14) {
            Image(DuelSubjects.art(subject))
                .resizable()
                .scaledToFit()
                .padding(8)
                .frame(width: 52, height: 52)
                .background(Circle().fill(DuelSubjects.color(subject).opacity(0.14)))
                .accessibilityHidden(true)
            Text(DuelSubjects.name(subject, language: languageManager.current))
                .font(.slab(18))
                .foregroundStyle(DS.ink)
                .lineLimit(2)
                .multilineTextAlignment(.leading)
                .minimumScaleFactor(0.75)
            Spacer(minLength: 0)
            if selected {
                DSCheckBadge(size: 26, fill: DS.accent)
                    .transition(.scale.combined(with: .opacity))
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .frame(maxWidth: .infinity)
        .dsOptionCard(state)
    }
}
