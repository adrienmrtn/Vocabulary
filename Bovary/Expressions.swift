import SwiftUI

/// An idiom of the chosen language with the true story of how it was born.
/// Written for each language from its own history, never translated: the
/// bundled `expressions_<code>.json` (English: `expressions_en.json`).
struct Idiom: Identifiable, Hashable, Decodable {
    struct Chapter: Hashable, Decodable {
        let title: String
        let text: String
    }

    struct Quiz: Hashable, Decodable {
        let question: String
        let choices: [String]
        let answer: Int
    }

    let id: String
    let expression: String
    let meaning: String
    let level: Int
    let theme: String
    let era: String
    let hook: String
    let story: [Chapter]
    let today: String
    let examples: [String]
    let quiz: Quiz?

    /// The engraving at the top of the story, chosen by the expression's world.
    var art: String {
        let known = ["sea", "war", "farm", "kitchen", "court", "stage", "church", "trade"]
        return "exp_" + (known.contains(theme) ? theme : "court")
    }
}

enum ExpressionCatalog {
    /// Off until the stories are ready to ship: the feed then shows words only.
    static let enabled = false

    private static var cache: (language: String, items: [Idiom])?

    static var all: [Idiom] {
        let language = Translations.language.rawValue
        if let cache, cache.language == language {
            return cache.items
        }
        var items: [Idiom] = []
        if let url = Bundle.main.url(forResource: "expressions_\(language)", withExtension: "json"),
           let data = try? Data(contentsOf: url) {
            items = (try? JSONDecoder().decode([Idiom].self, from: data)) ?? []
        }
        cache = (language, items)
        return items
    }

    /// Today's expressions: unread ones first, closest to the member's level,
    /// changing every day.
    static func today(count: Int, level: Int) -> [Idiom] {
        guard enabled else { return [] }
        let items = all
        guard !items.isEmpty else { return [] }
        let read = ExpressionProgress.read
        let day = Calendar.current.ordinality(of: .day, in: .era, for: Date()) ?? 0
        let ranked = items.enumerated().sorted { lhs, rhs in
            func score(_ entry: (offset: Int, element: Idiom)) -> (Int, Int, Int) {
                let unread = read.contains(entry.element.id) ? 1 : 0
                let distance = level == 0 ? 0 : abs(entry.element.level - level)
                let turn = (entry.offset + items.count - (day * 3) % items.count) % items.count
                return (unread, distance, turn)
            }
            return score(lhs) < score(rhs)
        }
        return ranked.prefix(count).map(\.element)
    }
}

/// Which stories were opened and which quizzes were answered. Kept on this device.
enum ExpressionProgress {
    private static let readKey = "expressionsRead"
    private static let quizKey = "expressionQuizzesRight"

    static var read: Set<String> {
        Set(UserDefaults.standard.stringArray(forKey: readKey) ?? [])
    }

    static var quizzesRight: Int {
        UserDefaults.standard.integer(forKey: quizKey)
    }

    static func markRead(_ id: String) {
        var ids = read
        guard !ids.contains(id) else { return }
        ids.insert(id)
        UserDefaults.standard.set(Array(ids), forKey: readKey)
        League.shared.add(30)
        Rewards.shared.check()
    }

    static func quizAnswered(right: Bool) {
        guard right else { return }
        UserDefaults.standard.set(quizzesRight + 1, forKey: quizKey)
        League.shared.add(15)
        Rewards.shared.check()
    }
}

extension Color {
    static let brick = Color(hex: 0xE8553F)
    static let ochre = Color(hex: 0xC8962E)
    static let navy = Color(hex: 0x1B2A4A)
    static let paper = Color(hex: 0xFBF3E8)
}

/// A thin ornament between sections: two rules and a small lozenge.
struct Fleuron: View {
    var color: Color = .ochre

    var body: some View {
        HStack(spacing: 10) {
            Rectangle().fill(color.opacity(0.6)).frame(height: 1)
            Image(systemName: "suit.diamond.fill")
                .font(.system(size: 8))
                .foregroundStyle(color)
            Rectangle().fill(color.opacity(0.6)).frame(height: 1)
        }
        .frame(maxWidth: 160)
        .accessibilityHidden(true)
    }
}

// MARK: - Feed page

/// An expression in the home feed: its engraving, the question it raises, and
/// the way into its story.
struct ExpressionPage: View {
    let item: Idiom
    let theme: AppTheme
    let open: () -> Void
    @State private var sway = false

    var body: some View {
        VStack(spacing: 18) {
            Text(tr("Expression").uppercased())
                .font(.system(size: 12, weight: .bold))
                .kerning(2)
                .foregroundStyle(Color.ochre)
            Image(item.art)
                .resizable()
                .scaledToFill()
                .frame(height: 150)
                .frame(maxWidth: .infinity)
                .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous)
                    .strokeBorder(theme.text.opacity(0.15), lineWidth: 1))
                .rotationEffect(.degrees(sway ? 0.6 : -0.6))
                .accessibilityHidden(true)
            Text(item.expression)
                .font(.serif(40))
                .multilineTextAlignment(.center)
                .minimumScaleFactor(0.6)
                .lineLimit(3)
            Fleuron()
            Text(item.hook)
                .font(.serif(21, weight: .medium))
                .italic()
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .opacity(0.85)
            Button {
                Haptics.tap()
                open()
            } label: {
                HStack(spacing: 9) {
                    Image(systemName: "book.pages.fill")
                        .font(.system(size: 15, weight: .semibold))
                    Text(tr("Read the story"))
                        .font(.system(size: 17, weight: .semibold))
                }
                .foregroundStyle(theme.ground)
                .padding(.horizontal, 24)
                .frame(height: 52)
                .background(Capsule().fill(theme.text))
                .contentShape(Capsule())
            }
            .buttonStyle(PressStyle())
            .padding(.top, 6)
            if ExpressionProgress.read.contains(item.id) {
                Label(tr("Already read"), systemImage: "checkmark.seal.fill")
                    .font(.system(size: 13, weight: .medium))
                    .opacity(0.6)
            }
        }
        .foregroundStyle(theme.text)
        .padding(.horizontal, 28)
        .onAppear {
            withAnimation(.easeInOut(duration: 3).repeatForever(autoreverses: true)) {
                sway = true
            }
        }
    }
}

// MARK: - The story

/// The whole story of an expression, in chapters that appear one after the
/// other, then how it is used today and a question to finish.
struct ExpressionStoryView: View {
    let item: Idiom
    @Environment(\.dismiss) private var dismiss
    @State private var chaptersShown = 1
    @State private var picked: Int?
    @State private var heroIn = false
    @State private var opened = Date()

    private var allShown: Bool { chaptersShown >= item.story.count }

    var body: some View {
        ZStack(alignment: .top) {
            Color.paper.ignoresSafeArea()
            ScrollViewReader { reader in
                ScrollView {
                    VStack(alignment: .leading, spacing: 22) {
                        hero
                        chapters
                        if allShown {
                            after
                                .id("after")
                                .transition(.opacity.combined(with: .move(edge: .bottom)))
                        } else {
                            nextButton {
                                withAnimation(.spring(response: 0.55, dampingFraction: 0.82)) {
                                    chaptersShown += 1
                                }
                                Haptics.page()
                                if chaptersShown >= item.story.count {
                                    ExpressionProgress.markRead(item.id)
                                    Analytics.track("expression_story_finished", ["id": item.id])
                                }
                                withAnimation(.easeInOut(duration: 0.5)) {
                                    reader.scrollTo("chapter\(chaptersShown - 1)", anchor: .top)
                                }
                            }
                        }
                    }
                    .padding(.horizontal, 22)
                    .padding(.bottom, 48)
                }
                .scrollIndicators(.hidden)
            }
            closeBar
        }
        .foregroundStyle(Color.navy)
        .onAppear {
            opened = Date()
            Analytics.track("expression_story_opened", ["id": item.id, "level": item.level])
            withAnimation(.spring(response: 0.7, dampingFraction: 0.8)) { heroIn = true }
            if item.story.count <= 1 { ExpressionProgress.markRead(item.id) }
        }
        .onDisappear {
            Analytics.track("expression_story_closed", [
                "id": item.id,
                "chapters": chaptersShown,
                "seconds": Int(Date().timeIntervalSince(opened))
            ])
        }
    }

    private var closeBar: some View {
        HStack {
            Spacer()
            Button {
                Haptics.tap()
                dismiss()
            } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundStyle(Color.navy)
                    .frame(width: 40, height: 40)
                    .background(Circle().fill(Color.paper.opacity(0.92)))
                    .overlay(Circle().stroke(Color.navy.opacity(0.2), lineWidth: 1))
            }
            .accessibilityLabel(tr("Close"))
        }
        .padding(.horizontal, 16)
        .padding(.top, 8)
    }

    private var hero: some View {
        VStack(alignment: .leading, spacing: 14) {
            Image(item.art)
                .resizable()
                .scaledToFill()
                .frame(height: 220)
                .frame(maxWidth: .infinity)
                .clipped()
                .overlay(alignment: .bottom) {
                    LinearGradient(colors: [.clear, Color.paper], startPoint: .center, endPoint: .bottom)
                        .frame(height: 90)
                }
                .padding(.horizontal, -22)
                .scaleEffect(heroIn ? 1 : 1.08)
                .accessibilityHidden(true)
            HStack(spacing: 8) {
                Text(item.era.uppercased())
                    .font(.system(size: 12, weight: .bold))
                    .kerning(1.5)
                    .foregroundStyle(Color.ochre)
                Circle().fill(Color.ochre).frame(width: 4, height: 4)
                Text(levelName.uppercased())
                    .font(.system(size: 12, weight: .bold))
                    .kerning(1.5)
                    .foregroundStyle(Color.navy.opacity(0.5))
            }
            Text(item.expression)
                .font(.serif(40))
                .fixedSize(horizontal: false, vertical: true)
            Text(item.meaning)
                .font(.serif(20, weight: .medium))
                .italic()
                .foregroundStyle(Color.navy.opacity(0.75))
                .fixedSize(horizontal: false, vertical: true)
            Fleuron().padding(.top, 4)
        }
        .opacity(heroIn ? 1 : 0)
        .offset(y: heroIn ? 0 : 20)
    }

    private var levelName: String {
        switch item.level {
        case 1: return tr("Everyday")
        case 2: return tr("Refined")
        default: return tr("Rare")
        }
    }

    private var chapters: some View {
        VStack(alignment: .leading, spacing: 0) {
            ForEach(Array(item.story.prefix(chaptersShown).enumerated()), id: \.offset) { index, chapter in
                HStack(alignment: .top, spacing: 14) {
                    VStack(spacing: 0) {
                        ZStack {
                            Circle().fill(Color.brick)
                            Text(roman(index + 1))
                                .font(.serif(15))
                                .foregroundStyle(Color.paper)
                        }
                        .frame(width: 34, height: 34)
                        if index < item.story.count - 1 {
                            Rectangle()
                                .fill(Color.brick.opacity(0.3))
                                .frame(width: 2)
                                .frame(maxHeight: .infinity)
                        }
                    }
                    VStack(alignment: .leading, spacing: 8) {
                        Text(chapter.title)
                            .font(.serif(22))
                            .fixedSize(horizontal: false, vertical: true)
                        Text(chapter.text)
                            .font(.serif(19, weight: .medium))
                            .lineSpacing(4)
                            .foregroundStyle(Color.navy.opacity(0.88))
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .padding(.bottom, 26)
                }
                .id("chapter\(index)")
                .transition(.asymmetric(insertion: .opacity.combined(with: .offset(y: 24)), removal: .opacity))
            }
        }
    }

    private func roman(_ number: Int) -> String {
        ["I", "II", "III", "IV", "V", "VI"][min(max(number, 1), 6) - 1]
    }

    private func nextButton(_ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 8) {
                Text(tr("Continue the story"))
                Image(systemName: "arrow.down")
            }
            .font(.system(size: 17, weight: .semibold))
            .foregroundStyle(Color.paper)
            .frame(maxWidth: .infinity)
            .frame(height: 54)
            .background(Capsule().fill(Color.navy))
        }
        .buttonStyle(PressStyle())
    }

    private var after: some View {
        VStack(alignment: .leading, spacing: 18) {
            VStack(alignment: .leading, spacing: 8) {
                Text(tr("Today").uppercased())
                    .font(.system(size: 12, weight: .bold))
                    .kerning(1.5)
                    .foregroundStyle(Color.ochre)
                Text(item.today)
                    .font(.serif(19, weight: .medium))
                    .fixedSize(horizontal: false, vertical: true)
            }
            VStack(alignment: .leading, spacing: 10) {
                ForEach(item.examples, id: \.self) { example in
                    HStack(alignment: .top, spacing: 10) {
                        Rectangle().fill(Color.brick).frame(width: 3)
                        Text(example)
                            .font(.serif(18, weight: .medium))
                            .italic()
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
            }
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color.white.opacity(0.7)))
            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(Color.ochre.opacity(0.35)))
            if let quiz = item.quiz {
                quizCard(quiz)
            }
            ShareLink(item: "\(item.expression) — \(item.meaning)\n\n\(item.story.first?.text ?? "")") {
                HStack(spacing: 8) {
                    Image(systemName: "square.and.arrow.up")
                    Text(tr("Share"))
                }
                .font(.system(size: 16, weight: .semibold))
                .foregroundStyle(Color.navy)
                .frame(maxWidth: .infinity)
                .frame(height: 50)
                .overlay(Capsule().stroke(Color.navy.opacity(0.3), lineWidth: 1.5))
            }
        }
    }

    private func quizCard(_ quiz: Idiom.Quiz) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 10) {
                Image("emma_thinking")
                    .resizable()
                    .scaledToFit()
                    .frame(width: 54, height: 54)
                    .accessibilityHidden(true)
                Text(quiz.question)
                    .font(.serif(20))
                    .fixedSize(horizontal: false, vertical: true)
            }
            ForEach(Array(quiz.choices.enumerated()), id: \.offset) { index, choice in
                Button {
                    guard picked == nil else { return }
                    let right = index == quiz.answer
                    right ? Haptics.success() : Haptics.error()
                    withAnimation(.spring(response: 0.4, dampingFraction: 0.6)) { picked = index }
                    ExpressionProgress.quizAnswered(right: right)
                    Analytics.track("expression_quiz_answered", ["id": item.id, "right": right])
                } label: {
                    HStack {
                        Text(choice)
                            .font(.system(size: 16, weight: .medium))
                            .multilineTextAlignment(.leading)
                        Spacer(minLength: 8)
                        if let picked, index == quiz.answer {
                            Image(systemName: "checkmark.circle.fill").foregroundStyle(Color(hex: 0x3C8D5A))
                        } else if picked == index {
                            Image(systemName: "xmark.circle.fill").foregroundStyle(Color.brick)
                        }
                    }
                    .foregroundStyle(Color.navy)
                    .padding(.horizontal, 14)
                    .frame(minHeight: 50)
                    .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(fill(index, quiz)))
                    .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous)
                        .strokeBorder(Color.navy.opacity(0.15)))
                }
                .buttonStyle(PressStyle())
                .scaleEffect(picked == index && index == quiz.answer ? 1.03 : 1)
            }
            if let picked {
                Text(picked == quiz.answer ? tr("Well done!") : tr("Not quite. Now you know."))
                    .font(.serif(18))
                    .foregroundStyle(picked == quiz.answer ? Color(hex: 0x3C8D5A) : Color.brick)
                    .transition(.scale.combined(with: .opacity))
            }
        }
        .padding(16)
        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(Color.white))
        .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(Color.navy.opacity(0.12)))
    }

    private func fill(_ index: Int, _ quiz: Idiom.Quiz) -> Color {
        guard let picked else { return Color.paper }
        if index == quiz.answer { return Color(hex: 0xE3F1E6) }
        if index == picked { return Color(hex: 0xFBE3DE) }
        return Color.paper
    }
}
