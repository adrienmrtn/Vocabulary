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

    /// The world the expression was born in, as a symbol and a colour.
    var symbol: String {
        switch theme {
        case "sea": return "sailboat.fill"
        case "war": return "shield.lefthalf.filled"
        case "farm": return "leaf.fill"
        case "kitchen": return "fork.knife"
        case "stage": return "theatermasks.fill"
        case "church": return "bell.fill"
        case "trade": return "banknote.fill"
        default: return "crown.fill"
        }
    }

    var color: Color {
        switch theme {
        case "sea": return .sky
        case "war": return .coral
        case "farm": return .lagoon
        case "kitchen": return .amber
        case "stage": return .plum
        case "church": return .amber
        case "trade": return .lagoon
        default: return .brandBlue
        }
    }
}

enum ExpressionCatalog {
    /// When off, the feed shows words and questions only.
    static let enabled = true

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

extension ExpressionCatalog {
    /// Three meanings to choose from for an expression: its own and two of
    /// other expressions, always the same ones in the same order for it.
    static func choices(for item: Idiom) -> (options: [String], answer: Int) {
        var seed: UInt64 = 5381
        for byte in item.id.utf8 {
            seed = (seed &* 33) &+ UInt64(byte)
        }
        func roll(_ bound: Int) -> Int {
            seed = seed &* 6364136223846793005 &+ 1442695040888963407
            return Int((seed >> 33) % UInt64(max(bound, 1)))
        }
        var pool = all.filter { $0.id != item.id && $0.meaning != item.meaning }.map(\.meaning)
        var options: [String] = []
        while options.count < 2, !pool.isEmpty {
            options.append(pool.remove(at: roll(pool.count)))
        }
        let answer = roll(options.count + 1)
        options.insert(item.meaning, at: answer)
        return (options, answer)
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

    /// Forget it all, with the rest of the member's data.
    static func reset() {
        UserDefaults.standard.removeObject(forKey: readKey)
        UserDefaults.standard.removeObject(forKey: quizKey)
    }

    static func quizAnswered(right: Bool) {
        guard right else { return }
        UserDefaults.standard.set(quizzesRight + 1, forKey: quizKey)
        League.shared.add(15)
        Rewards.shared.check()
    }
}

// MARK: - Feed page

/// An expression in the home feed: the question it raises, a guess at what
/// it means, then the way into its story.
struct ExpressionPage: View {
    let item: Idiom
    let theme: AppTheme
    /// The room kept free at the bottom for the tab bar.
    var bottomRoom: CGFloat = 92
    let open: () -> Void

    @State private var picked: Int?
    @State private var bob = false

    var body: some View {
        let choices = ExpressionCatalog.choices(for: item)
        VStack(spacing: 0) {
            Spacer(minLength: 60)
            FeedArtTile(art: IdiomTheme.art(item.theme),
                        tint: theme.name == "White" ? FeedArt.tint(theme: item.theme) : theme.text.opacity(0.12),
                        size: 92)
                .padding(.bottom, 12)
            HStack(spacing: 8) {
                Text(tr("Expression").uppercased(with: Translations.locale))
                    .font(.system(size: 12, weight: .bold))
                    .scriptTracking(2)
                Text(verbatim: "·")
                Text(item.era.uppercased(with: Translations.locale))
                    .font(.system(size: 12, weight: .bold))
                    .scriptTracking(1)
                    .lineLimit(1)
            }
            .opacity(0.6)
            // An expression is said, so it stands between the language's quotation marks.
            Text(verbatim: Quotes.ensure(item.expression))
                .font(.serif(31))
                .multilineTextAlignment(.center)
                .minimumScaleFactor(0.6)
                .lineLimit(3)
                .padding(.top, 14)
            Text(item.hook)
                .font(.serif(19, weight: .medium))
                .readingItalic()
                .multilineTextAlignment(.center)
                .lineLimit(3)
                .minimumScaleFactor(0.8)
                .opacity(0.75)
                .padding(.top, 10)

            Text(tr("What do you think it means?"))
                .font(.system(size: 15, weight: .semibold))
                .opacity(0.7)
                .padding(.top, 24)
            VStack(spacing: 9) {
                ForEach(Array(choices.options.enumerated()), id: \.offset) { index, option in
                    Button {
                        guard picked == nil else { return }
                        let right = index == choices.answer
                        right ? Haptics.success() : Haptics.error()
                        withAnimation(.spring(response: 0.35, dampingFraction: 0.65)) { picked = index }
                        if right { League.shared.add(5) }
                        Analytics.track("expression_guessed", ["id": item.id, "right": right])
                    } label: {
                        HStack(spacing: 10) {
                            Text(option)
                                .font(.system(size: 16, weight: .medium))
                                .multilineTextAlignment(.leading)
                                .lineLimit(3)
                                .fixedSize(horizontal: false, vertical: true)
                            Spacer(minLength: 0)
                            if picked != nil && index == choices.answer {
                                Image(systemName: "checkmark.circle.fill")
                            } else if picked == index {
                                Image(systemName: "xmark.circle.fill")
                            }
                        }
                        .foregroundStyle(textColor(index, answer: choices.answer))
                        .padding(.horizontal, 18)
                        .padding(.vertical, 12)
                        .frame(maxWidth: .infinity, minHeight: 54, alignment: .leading)
                        .background(RoundedRectangle(cornerRadius: 18, style: .continuous)
                            .fill(fill(index, answer: choices.answer)))
                        .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous)
                            .strokeBorder(theme.text.opacity(picked == nil ? 0.22 : 0), lineWidth: 1.5))
                        .contentShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                    }
                    .buttonStyle(PressStyle())
                    .disabled(picked != nil)
                }
            }
            .padding(.top, 12)

            Button {
                Haptics.tap()
                open()
            } label: {
                HStack(spacing: 9) {
                    Image(systemName: ExpressionProgress.read.contains(item.id) ? "checkmark" : "book.fill")
                        .font(.system(size: 15, weight: .semibold))
                    Text(tr(ExpressionProgress.read.contains(item.id) ? "Already read" : "Read the story"))
                        .font(.system(size: 17, weight: .semibold))
                }
                .foregroundStyle(theme.ground)
                .padding(.horizontal, 26)
                .frame(height: 52)
                .background(Capsule().fill(theme.text))
                .contentShape(Capsule())
            }
            .buttonStyle(PressStyle())
            .scaleEffect(picked != nil && bob ? 1.05 : 1)
            .padding(.top, 20)

            Spacer(minLength: 16)
            Image(systemName: "chevron.compact.down")
                .font(.system(size: 26, weight: .semibold))
                .opacity(0.45)
                .padding(.bottom, bottomRoom)
                .accessibilityHidden(true)
        }
        .foregroundStyle(theme.text)
        .padding(.horizontal, 26)
        .onChange(of: picked) { _, value in
            guard value != nil else { return }
            // Once the guess is made, the story button calls softly.
            withAnimation(.easeInOut(duration: 0.8).repeatForever(autoreverses: true).delay(0.5)) {
                bob = true
            }
        }
    }

    private func fill(_ index: Int, answer: Int) -> Color {
        guard let picked else { return theme.text.opacity(0.06) }
        if index == answer { return .lagoon }
        return index == picked ? .coral : theme.text.opacity(0.06)
    }

    private func textColor(_ index: Int, answer: Int) -> Color {
        guard let picked else { return theme.text }
        if index == answer || index == picked { return .white }
        return theme.text.opacity(0.5)
    }
}

// MARK: - The story

/// The story of an expression, told one chapter at a time: each tap brings
/// the next, the bar on top fills, and a question closes it.
struct ExpressionStoryView: View {
    let item: Idiom
    /// Every chapter at once: for the screenshots taken by CI.
    var openAll = false
    @Environment(\.dismiss) private var dismiss
    @State private var chaptersShown = 1
    @State private var picked: Int?
    @State private var heroIn = false
    @State private var opened = Date()

    private var allShown: Bool { chaptersShown >= item.story.count }
    /// The chapters, then the question: what the bar on top counts.
    private var steps: Int { item.story.count + (item.quiz == nil ? 0 : 1) }
    private var done: Int { chaptersShown + (picked == nil ? 0 : 1) }

    var body: some View {
        VStack(spacing: 0) {
            header
            ScrollViewReader { reader in
                ScrollView {
                    VStack(alignment: .leading, spacing: 18) {
                        hero
                        chapters
                        if allShown {
                            after
                                .id("after")
                                .transition(.opacity.combined(with: .move(edge: .bottom)))
                        } else {
                            PrimaryButton(title: "Continue the story", haptic: false) {
                                Haptics.page()
                                withAnimation(.spring(response: 0.55, dampingFraction: 0.82)) {
                                    chaptersShown += 1
                                }
                                if chaptersShown >= item.story.count {
                                    ExpressionProgress.markRead(item.id)
                                    Analytics.track("expression_story_finished", ["id": item.id])
                                }
                                let target = chaptersShown - 1
                                DispatchQueue.main.asyncAfter(deadline: .now() + 0.15) {
                                    withAnimation(.easeInOut(duration: 0.5)) {
                                        reader.scrollTo("chapter\(target)", anchor: .top)
                                    }
                                }
                            }
                            .padding(.top, 4)
                        }
                    }
                    .padding(.horizontal, 20)
                    .padding(.top, 8)
                    .padding(.bottom, 48)
                }
                .scrollIndicators(.hidden)
            }
        }
        .background(Color.cream.ignoresSafeArea())
        .foregroundStyle(Color.ink)
        .glossaryNotes()
        .onAppear {
            opened = Date()
            Analytics.track("expression_story_opened", ["id": item.id, "level": item.level])
            withAnimation(.spring(response: 0.7, dampingFraction: 0.8)) { heroIn = true }
            if item.story.count <= 1 { ExpressionProgress.markRead(item.id) }
            if openAll { chaptersShown = item.story.count }
        }
        .onDisappear {
            Analytics.track("expression_story_closed", [
                "id": item.id,
                "chapters": chaptersShown,
                "seconds": Int(Date().timeIntervalSince(opened))
            ])
        }
    }

    /// The way out, and how far into the story the member is.
    private var header: some View {
        HStack(spacing: 14) {
            Button {
                Haptics.tap()
                dismiss()
            } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundStyle(Color.ink)
                    .frame(width: 40, height: 40)
                    .background(Circle().fill(Color.white))
                    .overlay(Circle().stroke(Color.line, lineWidth: 1))
            }
            .buttonStyle(PressStyle())
            .accessibilityLabel(tr("Close"))
            HStack(spacing: 5) {
                ForEach(0..<max(steps, 1), id: \.self) { index in
                    Capsule()
                        .fill(index < done ? Color.brandBlue : Color.line)
                        .frame(height: 6)
                }
            }
            .animation(.spring(response: 0.4, dampingFraction: 0.8), value: done)
            .accessibilityHidden(true)
        }
        .padding(.horizontal, 20)
        .padding(.top, 8)
        .padding(.bottom, 10)
    }

    private var hero: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 10) {
                Image(IdiomTheme.art(item.theme))
                    .resizable()
                    .scaledToFit()
                    .padding(7)
                    .frame(width: 50, height: 50)
                    .background(Circle().fill(Color.blueTint))
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Text(item.era.uppercased(with: Translations.locale))
                        .font(.system(size: 12, weight: .bold))
                        .scriptTracking(1.2)
                        .foregroundStyle(Color.brandBlue)
                    Text(levelName)
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(Color.muted)
                }
            }
            TagPill(text: tr("Expression"), fill: Color.blueTint)
            Text(verbatim: Quotes.ensure(item.expression))
                .font(.slab(32))
                .fixedSize(horizontal: false, vertical: true)
            Text(item.hook)
                .font(.serif(20, weight: .medium))
                .readingItalic()
                .foregroundStyle(Color.ink.opacity(0.75))
                .fixedSize(horizontal: false, vertical: true)
        }
        .opacity(heroIn ? 1 : 0)
        .offset(y: heroIn ? 0 : 20)
        .padding(.bottom, 6)
    }

    private var levelName: String {
        switch item.level {
        case 1: return tr("Everyday")
        case 2: return tr("Refined")
        default: return tr("Rare")
        }
    }

    private var chapters: some View {
        VStack(alignment: .leading, spacing: 12) {
            ForEach(Array(item.story.prefix(chaptersShown).enumerated()), id: \.offset) { index, chapter in
                VStack(alignment: .leading, spacing: 10) {
                    HStack(spacing: 10) {
                        Text(verbatim: "\(index + 1)")
                            .font(.system(size: 14, weight: .bold))
                            .foregroundStyle(.white)
                            .frame(width: 28, height: 28)
                            .background(Circle().fill(Color.brandBlue))
                        Text(chapter.title)
                            .font(.serif(22))
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    Text(Glossary.link(chapter.text))
                        .font(.serif(19, weight: .medium))
                        .lineSpacing(4)
                        .foregroundStyle(Color.ink.opacity(0.88))
                        .fixedSize(horizontal: false, vertical: true)
                }
                .padding(18)
                .frame(maxWidth: .infinity, alignment: .leading)
                .card()
                .id("chapter\(index)")
                .transition(.asymmetric(insertion: .opacity.combined(with: .offset(y: 24)), removal: .opacity))
            }
        }
    }

    private var after: some View {
        VStack(alignment: .leading, spacing: 18) {
            VStack(alignment: .leading, spacing: 10) {
                Label(tr("What it means"), systemImage: "text.book.closed.fill")
                    .font(.system(size: 13, weight: .bold))
                    .foregroundStyle(Color.brandBlue)
                Text(item.meaning)
                    .font(.slab(21))
                    .fixedSize(horizontal: false, vertical: true)
                Text(item.today)
                    .font(.serif(18, weight: .medium))
                    .foregroundStyle(Color.ink.opacity(0.8))
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(18)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Color.blueTint))
            if !item.examples.isEmpty {
                VStack(alignment: .leading, spacing: 10) {
                    Label(tr("In a sentence"), systemImage: "quote.bubble.fill")
                        .font(.system(size: 13, weight: .bold))
                        .foregroundStyle(Color.brandBlue)
                    ForEach(item.examples, id: \.self) { example in
                        HStack(alignment: .top, spacing: 10) {
                            Capsule().fill(Color.brandBlue).frame(width: 3)
                            Text(example)
                                .font(.serif(18, weight: .medium))
                                .readingItalic()
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        .padding(.top, 2)
                    }
                }
                .padding(18)
                .frame(maxWidth: .infinity, alignment: .leading)
                .card()
            }
            if let quiz = item.quiz {
                quizCard(quiz)
            }
            ShareLink(item: "\(Quotes.wrap(item.expression))\n\(item.meaning)\n\n\(item.story.first?.text ?? "")\n\n\(tr("Learn a new word every day with Bovary")) \(Links.share.absoluteString)") {
                HStack(spacing: 8) {
                    Image(systemName: "square.and.arrow.up")
                    Text(tr("Share"))
                }
                .font(.system(size: 16, weight: .semibold))
                .foregroundStyle(Color.ink)
                .frame(maxWidth: .infinity)
                .frame(height: 52)
                .background(Capsule().fill(Color.white))
                .overlay(Capsule().stroke(Color.line, lineWidth: 1.5))
            }
            .buttonStyle(PressStyle())
            PrimaryButton(title: "Done") { dismiss() }
        }
    }

    private func quizCard(_ quiz: Idiom.Quiz) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            EmmaSays(pose: picked == nil ? .think : (picked == quiz.answer ? .cheer : .kind),
                     text: picked == nil ? quiz.question
                        : (picked == quiz.answer ? tr("Well done!") : tr("Not quite. Now you know.")),
                     height: 96)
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
                            .font(.system(size: 17, weight: .semibold))
                            .multilineTextAlignment(.leading)
                        Spacer(minLength: 8)
                        if picked != nil, index == quiz.answer {
                            Image(systemName: "checkmark.circle.fill")
                        } else if picked == index {
                            Image(systemName: "xmark.circle.fill")
                        }
                    }
                    .foregroundStyle(picked != nil && (index == quiz.answer || index == picked) ? Color.white : Color.ink)
                    .padding(.horizontal, 18)
                    .padding(.vertical, 12)
                    .frame(maxWidth: .infinity, minHeight: 56, alignment: .leading)
                    .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(fill(index, quiz)))
                    .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous)
                        .strokeBorder(Color.line, lineWidth: picked == nil ? 1.5 : 0))
                    .contentShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                }
                .buttonStyle(PressStyle())
                .disabled(picked != nil)
                .scaleEffect(picked == index && index == quiz.answer ? 1.03 : 1)
            }
        }
        .padding(.top, 6)
    }

    private func fill(_ index: Int, _ quiz: Idiom.Quiz) -> Color {
        guard let picked else { return Color.white }
        if index == quiz.answer { return .lagoon }
        if index == picked { return .coral }
        return Color.white
    }
}
