import SwiftUI

/// What a ranked duel is about, chosen before the search: the server's `p_subject`.
enum DuelTopic: String, CaseIterable, Identifiable {
    case mixed, words, expressions, quotes, speeches

    var id: String { rawValue }

    private static let key = "duel.topic"

    /// The member's last choice (Mixed the first time).
    static var current: DuelTopic {
        get { DuelTopic(rawValue: UserDefaults.standard.string(forKey: key) ?? "") ?? .mixed }
        set { UserDefaults.standard.set(newValue.rawValue, forKey: key) }
    }

    var title: String {
        switch self {
        case .mixed: return tr("A bit of everything")
        case .words: return tr("Words")
        case .expressions: return tr("Expressions")
        case .quotes: return tr("Quotes")
        case .speeches: return tr("Speeches")
        }
    }

    var rule: String {
        switch self {
        case .mixed: return tr("Words, expressions, quotes and speeches")
        case .words: return tr("Meanings, synonyms, odd one out, say it better")
        case .expressions: return tr("What they mean, where they come from")
        case .quotes: return tr("Who said it, the missing word")
        case .speeches: return tr("Great speeches, their lines and their dates")
        }
    }

    /// A kit object, as the Practice tiles and the feed use.
    var art: String {
        switch self {
        case .mixed: return "obj_trophy"
        case .words: return "obj_book"
        case .expressions: return "obj_bubble"
        case .quotes: return "obj_quill"
        case .speeches: return "obj_letter"
        }
    }

    var color: Color {
        switch self {
        case .mixed: return .brandBlue
        case .words: return .brandBlue
        case .expressions: return Color.coral
        case .quotes: return .accentPink
        case .speeches: return .plum
        }
    }

    var tint: Color { color.opacity(0.12) }
}

/// Before the search: Bovary asks what the duel is about. Four subjects and "a bit of
/// everything", in the app's cards; the last choice is kept.
struct DuelSubjectPickView: View {
    @Environment(LanguageManager.self) private var languageManager
    let onPlay: (DuelTopic) -> Void
    let onCancel: () -> Void

    @State private var selected: DuelTopic = DuelTopic.current

    private let columns = [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)]

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                RoundIconButton(systemImage: "xmark", accessibilityLabel: languageManager.text("common.close")) {
                    onCancel()
                }
                Spacer()
            }
            .frame(height: 44)
            .padding(.horizontal, 24)
            .padding(.top, 8)

            ScrollView {
                VStack(spacing: 18) {
                    HStack(alignment: .center, spacing: 12) {
                        Mascot(size: 58, pose: "think")
                        VStack(alignment: .leading, spacing: 4) {
                            Text(tr("Pick your subject"))
                                .font(.slab(26))
                                .foregroundStyle(Color.ink)
                                .fixedSize(horizontal: false, vertical: true)
                            Text(tr("Who masters the language best? Choose your ground."))
                                .font(.figtree(15, .medium))
                                .foregroundStyle(Color.muted)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                    }
                    .rise(0)

                    card(.mixed, wide: true)
                        .rise(0.05)

                    LazyVGrid(columns: columns, spacing: 12) {
                        ForEach(Array([DuelTopic.words, .expressions, .quotes, .speeches].enumerated()), id: \.element) { index, topic in
                            card(topic, wide: false)
                                .rise(0.08 + Double(index) * 0.04)
                        }
                    }
                }
                .padding(.horizontal, 24)
                .padding(.top, 8)
                .padding(.bottom, 24)
            }

            ChunkyButton(title: tr("Find an opponent")) {
                DuelTopic.current = selected
                onPlay(selected)
            }
            .padding(.horizontal, 24)
            .padding(.bottom, 24)
        }
        .background(DS.canvas.ignoresSafeArea())
        .wideMargins()
    }

    private func card(_ topic: DuelTopic, wide: Bool) -> some View {
        let on = selected == topic
        return Button {
            Haptics.tap()
            withAnimation(.spring(response: 0.3, dampingFraction: 0.75)) { selected = topic }
        } label: {
            Group {
                if wide {
                    HStack(spacing: 14) {
                        art(topic, size: 52)
                        labels(topic)
                        Spacer(minLength: 0)
                        check(on, color: topic.color)
                    }
                } else {
                    VStack(alignment: .leading, spacing: 8) {
                        HStack(alignment: .top) {
                            art(topic, size: 44)
                            Spacer(minLength: 0)
                            check(on, color: topic.color)
                        }
                        labels(topic)
                    }
                }
            }
            .padding(14)
            .frame(maxWidth: .infinity, minHeight: wide ? 0 : 150, alignment: .topLeading)
            .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(on ? topic.tint : Color.white))
            .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous)
                .strokeBorder(on ? topic.color : Color.line, lineWidth: on ? 2.5 : 1.5))
            .background(RoundedRectangle(cornerRadius: 20, style: .continuous)
                .fill(on ? topic.color.opacity(0.35) : Color.line).offset(y: 3))
            .contentShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
        }
        .buttonStyle(PressStyle())
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(on ? .isSelected : [])
    }

    private func art(_ topic: DuelTopic, size: CGFloat) -> some View {
        Image(topic.art)
            .resizable()
            .scaledToFit()
            .padding(size * 0.14)
            .frame(width: size, height: size)
            .background(Circle().fill(topic.tint))
            .accessibilityHidden(true)
    }

    private func labels(_ topic: DuelTopic) -> some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(topic.title)
                .font(.slab(17))
                .foregroundStyle(Color.ink)
                .lineLimit(1)
                .minimumScaleFactor(0.75)
            Text(topic.rule)
                .font(.figtree(12, .medium))
                .foregroundStyle(Color.muted)
                .multilineTextAlignment(.leading)
                .lineLimit(3)
                .fixedSize(horizontal: false, vertical: true)
        }
    }

    private func check(_ on: Bool, color: Color) -> some View {
        ZStack {
            Circle().strokeBorder(on ? color : Color.line, lineWidth: 2)
            if on {
                Circle().fill(color).padding(4)
                Image(systemName: "checkmark")
                    .font(.system(size: 10, weight: .heavy))
                    .foregroundStyle(.white)
            }
        }
        .frame(width: 24, height: 24)
        .accessibilityHidden(true)
    }
}
