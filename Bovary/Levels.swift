import SwiftUI
import Foundation

// MARK: - Progress

/// The endless path of levels. A level is eight questions played with three
/// hearts; finishing it with a heart left opens the next one. The path never
/// ends: the words grow rarer, the questions harder and the choices wider as
/// the number climbs, and the words missed on the way come back first.
final class LevelStore: ObservableObject {
    static let shared = LevelStore()

    static let questions = 8
    static let hearts = 3

    private enum Key {
        static let current = "levelCurrent"
        static let stars = "levelStars"
    }

    /// The level waiting to be played: one after the last one finished.
    @Published private(set) var current: Int
    /// The best stars won on each finished level, keyed by its number.
    @Published private(set) var starsByLevel: [String: Int]

    private init() {
        let defaults = UserDefaults.standard
        current = max(1, defaults.integer(forKey: Key.current))
        starsByLevel = defaults.dictionary(forKey: Key.stars) as? [String: Int] ?? [:]
    }

    func stars(for level: Int) -> Int {
        starsByLevel[String(level)] ?? 0
    }

    var totalStars: Int {
        starsByLevel.values.reduce(0, +)
    }

    /// Keeps the best stars of a finished level and opens the next one.
    func complete(_ level: Int, stars won: Int) {
        if won > stars(for: level) {
            starsByLevel[String(level)] = won
        }
        if level >= current {
            current = level + 1
        }
        save()
    }

    /// Back to the first level, when the member's data is erased.
    func reset() {
        current = 1
        starsByLevel = [:]
        save()
    }

    private func save() {
        UserDefaults.standard.set(current, forKey: Key.current)
        UserDefaults.standard.set(starsByLevel, forKey: Key.stars)
    }

    // MARK: What a level asks

    /// The stretch of the path a level belongs to.
    struct Stage: Equatable {
        let name: String
        let symbol: String
        let color: Color
        let first: Int
    }

    static func stage(for level: Int) -> Stage {
        switch level {
        case ..<6: return Stage(name: "First steps", symbol: "leaf.fill", color: .lagoon, first: 1)
        case 6..<13: return Stage(name: "Everyday words", symbol: "book.fill", color: .sky, first: 6)
        case 13..<21: return Stage(name: "Refined words", symbol: "sparkles", color: .brandBlue, first: 13)
        case 21..<31: return Stage(name: "Rare words", symbol: "diamond.fill", color: .plum, first: 21)
        default: return Stage(name: "Mastery", symbol: "crown.fill", color: .amber, first: 31)
        }
    }

    /// How many answers each question offers: two at first, then three, then four.
    static func choices(for level: Int) -> Int {
        level <= 4 ? 2 : (level <= 14 ? 3 : 4)
    }

    /// The catalogue levels (1 to 3) a level draws its words from, moved up or
    /// down by the level the member said they had in the onboarding.
    static func wordLevels(for level: Int) -> [Int] {
        let base: [Int]
        switch level {
        case ..<6: base = [1]
        case 6..<13: base = [1, 2]
        case 13..<21: base = [2]
        case 21..<31: base = [2, 3]
        default: base = [3, 2]
        }
        let said = Int(UserStore.shared.state.onboarding[FeedFilter.levelAnswer]?.first ?? "") ?? 2
        let shift = min(max(said - 2, -1), 1)
        return Array(Set(base.map { min(max($0 + shift, 1), 3) })).sorted()
    }

    /// The eight words of a level: those missed before first, then fresh ones.
    static func words(for level: Int) -> [Word] {
        let wanted = Set(wordLevels(for: level))
        var pool = Catalog.all.filter { wanted.contains($0.level) }
        if pool.count < questions * 2 {
            pool = Catalog.all
        }
        return ReviewStore.shared.pick(count: questions, from: pool)
    }

    /// The kind of each question: the first one always makes the member guess,
    /// the history of a word shows up once a level, and the ear is tested
    /// from the sixth level on.
    static func kinds(for level: Int) -> [LevelKind] {
        if level <= 3 {
            return [.guess, .riddle, .guess, .gap, .riddle, .trueFalse, .guess, .riddle]
        }
        var pool: [LevelKind] = [.riddle, .gap, .synonym, .trueFalse, .guess, .riddle]
        if level >= 6 { pool.append(.listen) }
        var picked = [LevelKind.guess, .origin] + (0..<(questions - 2)).map { _ in pool.randomElement() ?? .riddle }
        let first = picked.removeFirst()
        return [first] + picked.shuffled()
    }
}

// MARK: - Questions

enum LevelKind: String {
    case guess, riddle, gap, origin, synonym, trueFalse, listen
}

struct LevelQuestion: Identifiable {
    let id = UUID()
    let kind: LevelKind
    let word: Word
    /// What Emma says, already translated.
    let bubble: String
    /// The text on the card: a word, a definition, a sentence or a story.
    let prompt: String
    let options: [String]
    let answer: String

    /// A single word on the card is drawn large.
    var promptIsWord: Bool {
        kind == .guess || kind == .synonym
    }
}

/// Builds a question from the catalogue entry alone.
enum LevelQuestions {
    static func make(_ kind: LevelKind, for word: Word, choices: Int) -> LevelQuestion {
        switch kind {
        case .guess:
            let wrong = distractors(word, count: choices - 1).map(\.meaning)
            return LevelQuestion(kind: .guess, word: word, bubble: tr("What do you think this word means?"),
                                 prompt: word.text, options: (wrong + [word.meaning]).shuffled(),
                                 answer: word.meaning)
        case .gap:
            if let sentence = blanked(word.example, word: word) {
                return LevelQuestion(kind: .gap, word: word, bubble: tr("Which word fills the gap?"),
                                     prompt: sentence, options: wordOptions(word, choices: choices),
                                     answer: word.text)
            }
        case .origin:
            if !word.origin.isEmpty {
                let story = blanked(word.origin, word: word, mark: "…") ?? word.origin
                if !story.localizedCaseInsensitiveContains(word.text) {
                    return LevelQuestion(kind: .origin, word: word,
                                         bubble: tr("A bit of history: which word was born from this?"),
                                         prompt: story, options: wordOptions(word, choices: choices),
                                         answer: word.text)
                }
            }
        case .synonym:
            if let target = word.synonyms.first {
                var wrong: [String] = []
                // Words of the same kind first, so the part of speech gives nothing away;
                // never a word that is itself close in meaning.
                let others = Catalog.all.shuffled().filter {
                    $0.text != word.text && !$0.synonyms.contains(word.text) && !word.synonyms.contains($0.text)
                }
                let sameKind = others.filter { $0.partOfSpeech == word.partOfSpeech }
                for other in sameKind + others.filter({ $0.partOfSpeech != word.partOfSpeech }) {
                    guard let candidate = other.synonyms.first else { continue }
                    if candidate != word.text && !word.synonyms.contains(candidate) && !wrong.contains(candidate) {
                        wrong.append(candidate)
                    }
                    if wrong.count == choices - 1 { break }
                }
                if wrong.count == choices - 1 {
                    return LevelQuestion(kind: .synonym, word: word, bubble: tr("Which one is closest in meaning?"),
                                         prompt: word.text, options: (wrong + [target]).shuffled(), answer: target)
                }
            }
        case .trueFalse:
            let other = distractors(word, count: 1).first
            let shown = (Bool.random() ? nil : other) ?? word
            return LevelQuestion(kind: .trueFalse, word: word, bubble: tr("True or false?"),
                                 prompt: tr("“%@” means: %@", word.text, shown.meaning),
                                 options: [tr("True"), tr("False")],
                                 answer: shown == word ? tr("True") : tr("False"))
        case .listen:
            return LevelQuestion(kind: .listen, word: word, bubble: tr("Listen. Which word did you hear?"),
                                 prompt: "", options: wordOptions(word, choices: choices), answer: word.text)
        case .riddle:
            break
        }
        return LevelQuestion(kind: .riddle, word: word, bubble: tr("Which word hides behind this?"),
                             prompt: word.meaning, options: wordOptions(word, choices: choices), answer: word.text)
    }

    /// Wrong answers: the same part of speech and a close level, never a synonym.
    static func distractors(_ word: Word, count: Int) -> [Word] {
        guard count > 0 else { return [] }
        let others = Catalog.all.filter {
            $0.text != word.text && !word.synonyms.contains($0.text) && !$0.synonyms.contains(word.text)
                && $0.meaning != word.meaning
        }
        let close = others.filter { $0.partOfSpeech == word.partOfSpeech && abs($0.level - word.level) <= 1 }
        let pool = close.count >= count ? close : others
        // Never the same text twice among the choices.
        var texts = Set<String>()
        var meanings = Set<String>()
        var picked: [Word] = []
        for candidate in pool.shuffled() where !texts.contains(candidate.text) && !meanings.contains(candidate.meaning) {
            texts.insert(candidate.text)
            meanings.insert(candidate.meaning)
            picked.append(candidate)
            if picked.count == count { break }
        }
        return picked
    }

    static func wordOptions(_ word: Word, choices: Int) -> [String] {
        (distractors(word, count: choices - 1).map(\.text) + [word.text]).shuffled()
    }

    /// The text with the word, or a form of it, taken out.
    static func blanked(_ text: String, word: Word, mark: String = "_______") -> String? {
        guard !text.isEmpty else { return nil }
        var stem = word.text
        if stem.count > 4 && (stem.hasSuffix("e") || stem.hasSuffix("y")) {
            stem = String(stem.dropLast())
        }
        // Japanese has no spaces: a word followed by "\\w*" would swallow the sentence.
        let ideographic = word.text.unicodeScalars.contains {
            (0x3040...0x30FF).contains($0.value) || (0x4E00...0x9FFF).contains($0.value)
        }
        let pattern = ideographic
            ? NSRegularExpression.escapedPattern(for: word.text)
            : "\\b" + NSRegularExpression.escapedPattern(for: stem) + "\\w*"
        guard let regex = try? NSRegularExpression(pattern: pattern, options: [.caseInsensitive]) else { return nil }
        let range = NSRange(text.startIndex..., in: text)
        guard regex.firstMatch(in: text, range: range) != nil else { return nil }
        return regex.stringByReplacingMatches(in: text, range: range, withTemplate: mark)
    }
}

// MARK: - Emma

/// Emma's three moods during a level.
enum EmmaPose: String {
    case think = "mascot_think"
    case cheer = "mascot_cheer"
    case kind = "mascot_zen"
}

/// Emma standing, with what she says in a bubble beside her. A new pose makes
/// her hop; a new line slides in.
struct EmmaSays: View {
    let pose: EmmaPose
    let text: String
    var height: CGFloat = 128

    @State private var hop = false

    var body: some View {
        HStack(alignment: .center, spacing: 6) {
            Image(pose.rawValue)
                .resizable()
                .scaledToFit()
                .frame(height: height)
                .offset(y: hop ? -10 : 0)
                .id(pose)
                .transition(.scale(scale: 0.9).combined(with: .opacity))
                .accessibilityHidden(true)
            Text(text)
                .font(.system(size: 17, weight: .semibold))
                .foregroundStyle(Color.ink)
                .multilineTextAlignment(.leading)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.horizontal, 16)
                .padding(.vertical, 14)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(
                    ZStack(alignment: .leading) {
                        RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Color.white)
                        Image(systemName: "triangle.fill")
                            .font(.system(size: 14))
                            .foregroundStyle(.white)
                            .rotationEffect(.degrees(-90))
                            .offset(x: -9)
                    }
                    .shadow(color: Color.ink.opacity(0.08), radius: 12, y: 6)
                )
                .id(text)
                .transition(.asymmetric(insertion: .move(edge: .trailing).combined(with: .opacity),
                                        removal: .opacity))
        }
        .animation(.spring(response: 0.4, dampingFraction: 0.7), value: text)
        .animation(.spring(response: 0.4, dampingFraction: 0.7), value: pose)
        .onChange(of: pose) { _, _ in
            withAnimation(.spring(response: 0.22, dampingFraction: 0.5)) { hop = true }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.22) {
                withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { hop = false }
            }
        }
    }
}

// MARK: - Playing a level

/// A level opened from a screen: the number to play.
struct LevelLaunch: Identifiable {
    let level: Int
    var id: Int { level }
}

struct LevelPlayView: View {
    @State var level: Int
    let onClose: () -> Void

    @ObservedObject private var progress = LevelStore.shared
    @State private var questions: [LevelQuestion] = []
    @State private var index = 0
    @State private var hearts = LevelStore.hearts
    @State private var results: [Bool] = []
    @State private var picked: String?
    @State private var revealed = false
    @State private var finished = false
    @State private var lostHeart = false
    @State private var startedAt = Date()
    @State private var askedAt = Date()
    @State private var earned = 0
    /// A level finished before, played again: it opens nothing and earns no points.
    @State private var replay = false

    private var question: LevelQuestion? {
        questions.indices.contains(index) ? questions[index] : nil
    }

    private var lastRight: Bool {
        results.last ?? true
    }

    private var stage: LevelStore.Stage {
        LevelStore.stage(for: level)
    }

    var body: some View {
        ZStack {
            Color.cream.ignoresSafeArea()
            if finished {
                LevelResultView(level: level, results: results, hearts: hearts, earned: earned, replay: replay,
                                words: questions.prefix(results.count).map(\.word),
                                onNext: { start(replay ? LevelStore.shared.current : level + 1) },
                                onRetry: { start(level) },
                                onClose: onClose)
                    .transition(.opacity.combined(with: .scale(scale: 0.98)))
            } else if questions.isEmpty {
                VStack(spacing: 16) {
                    Text(tr("Nothing here yet"))
                        .font(.serif(24))
                    Button {
                        Haptics.tap()
                        onClose()
                    } label: {
                        Text(tr("Close"))
                            .font(.system(size: 17, weight: .semibold))
                            .foregroundStyle(.white)
                            .padding(.horizontal, 28)
                            .frame(height: 50)
                            .background(Capsule().fill(Color.brandBlue))
                    }
                    .buttonStyle(PressStyle())
                }
            } else if let question {
                VStack(spacing: 0) {
                    header
                        .padding(.horizontal, 20)
                        .padding(.top, 8)
                    page(question)
                        .id(question.id)
                        .transition(.asymmetric(insertion: .move(edge: .trailing).combined(with: .opacity),
                                                removal: .move(edge: .leading).combined(with: .opacity)))
                }
            }
        }
        .foregroundStyle(Color.ink)
        .animation(.spring(response: 0.45, dampingFraction: 0.85), value: revealed)
        .animation(.spring(response: 0.45, dampingFraction: 0.85), value: index)
        .animation(.easeInOut(duration: 0.35), value: finished)
        .onAppear {
            if questions.isEmpty { start(level) }
            // Screenshots taken by CI: -screenshotAnswer right (or wrong) answers the first question.
            if let answer = UserDefaults.standard.string(forKey: "screenshotAnswer") {
                DispatchQueue.main.asyncAfter(deadline: .now() + 1) {
                    guard let question else { return }
                    let option = answer == "right" ? question.answer
                        : (question.options.first { $0 != question.answer } ?? question.answer)
                    choose(option)
                }
            }
        }
        .onDisappear {
            guard !finished, !questions.isEmpty else { return }
            Analytics.track("level_abandoned", ["level": level, "asked": results.count,
                                                "correct_count": results.filter { $0 }.count, "hearts": hearts])
        }
    }

    /// One question: Emma, the card and the choices, then the word once answered.
    private func page(_ question: LevelQuestion) -> some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(spacing: 16) {
                    EmmaSays(pose: pose, text: bubble(for: question))
                        .padding(.top, 12)
                    if revealed {
                        RevealCard(word: question.word, right: lastRight)
                            .transition(.asymmetric(insertion: .move(edge: .bottom).combined(with: .opacity),
                                                    removal: .opacity))
                    } else {
                        promptCard(question)
                            .transition(.opacity)
                        options(question)
                    }
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 24)
            }
            .scrollIndicators(.hidden)
            .scrollBounceBehavior(.basedOnSize)
            if revealed {
                continueButton
                    .padding(.horizontal, 20)
                    .padding(.bottom, 12)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
    }

    // MARK: Pieces

    private var pose: EmmaPose {
        guard revealed || picked != nil else { return .think }
        return lastRight ? .cheer : .kind
    }

    private func bubble(for question: LevelQuestion) -> String {
        guard picked != nil else { return question.bubble }
        if lastRight {
            return [tr("Exactly!"), tr("Well done!"), tr("Spot on!")][index % 3]
        }
        return [tr("Almost. Now you know it."), tr("Not this one. It will come back.")][index % 2]
    }

    private var header: some View {
        VStack(spacing: 10) {
            HStack(spacing: 14) {
                Button {
                    Haptics.tap()
                    onClose()
                } label: {
                    Image(systemName: "xmark")
                        .font(.system(size: 17, weight: .bold))
                        .foregroundStyle(Color.muted)
                        .frame(width: 40, height: 40)
                        .contentShape(Rectangle())
                }
                .accessibilityLabel(tr("Close"))
                // One segment per question, coloured by its answer.
                HStack(spacing: 4) {
                    ForEach(0..<LevelStore.questions, id: \.self) { slot in
                        Capsule()
                            .fill(segmentColor(slot))
                            .frame(height: 8)
                            .overlay {
                                if slot == results.count && !revealed {
                                    Capsule().strokeBorder(Color.brandBlue.opacity(0.5), lineWidth: 1.5)
                                }
                            }
                    }
                }
                .animation(.spring(response: 0.4, dampingFraction: 0.7), value: results.count)
                HStack(spacing: 3) {
                    ForEach(0..<LevelStore.hearts, id: \.self) { slot in
                        Image(systemName: slot < hearts ? "heart.fill" : "heart")
                            .font(.system(size: 15, weight: .bold))
                            .foregroundStyle(slot < hearts ? Color.coral : Color.line)
                            .scaleEffect(lostHeart && slot == hearts ? 1.5 : 1)
                    }
                }
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(tr("%@ hearts left", "\(hearts)"))
            }
            HStack(spacing: 6) {
                Image(systemName: stage.symbol)
                    .font(.system(size: 11, weight: .bold))
                Text(tr("Level %@", "\(level)").uppercased() + " · " + tr(stage.name).uppercased())
                    .font(.system(size: 12, weight: .bold))
                    .tracking(1.4)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
            }
            .foregroundStyle(stage.color)
        }
    }

    private func segmentColor(_ slot: Int) -> Color {
        guard slot < results.count else { return Color.line }
        return results[slot] ? Color.lagoon : Color.coral
    }

    private func promptCard(_ question: LevelQuestion) -> some View {
        VStack(spacing: 14) {
            if question.kind == .listen {
                Button {
                    Haptics.tap()
                    Speaker.shared.say(question.word.text)
                } label: {
                    Image(systemName: "speaker.wave.2.fill")
                        .font(.system(size: 32))
                        .foregroundStyle(.white)
                        .frame(width: 92, height: 92)
                        .background(Circle().fill(Color.brandBlue))
                        .shadow(color: Color.brandBlue.opacity(0.35), radius: 14, y: 8)
                        .contentShape(Circle())
                }
                .buttonStyle(PressStyle())
                .accessibilityLabel(tr("Play the word again"))
                Text(tr("Tap to listen again"))
                    .font(.system(size: 14, weight: .medium))
                    .foregroundStyle(Color.muted)
            } else if question.promptIsWord {
                Text(question.prompt)
                    .font(.serif(46))
                    .multilineTextAlignment(.center)
                    .lineLimit(2)
                    .minimumScaleFactor(0.5)
                Text(question.word.partOfSpeech)
                    .font(.serif(17, weight: .medium))
                    .foregroundStyle(Color.muted)
            } else {
                Text(question.prompt)
                    .font(.serif(question.kind == .riddle ? 25 : 23, weight: question.kind == .riddle ? .bold : .medium))
                    .multilineTextAlignment(.center)
                    .lineSpacing(3)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .padding(.horizontal, 22)
        .padding(.vertical, 28)
        .frame(maxWidth: .infinity, minHeight: 190)
        .card(radius: 26)
    }

    private func options(_ question: LevelQuestion) -> some View {
        VStack(spacing: 10) {
            ForEach(question.options, id: \.self) { option in
                Button {
                    choose(option)
                } label: {
                    HStack(spacing: 12) {
                        Text(option)
                            .font(.system(size: question.kind == .guess ? 16 : 18,
                                          weight: question.kind == .guess ? .medium : .semibold))
                            .multilineTextAlignment(.leading)
                            .fixedSize(horizontal: false, vertical: true)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        if let mark = mark(option, question) {
                            Image(systemName: mark.symbol)
                                .font(.system(size: 20, weight: .bold))
                                .foregroundStyle(mark.color)
                                .transition(.scale.combined(with: .opacity))
                        }
                    }
                    .foregroundStyle(Color.ink)
                    .padding(.horizontal, 20)
                    .padding(.vertical, 16)
                    .frame(minHeight: 60)
                    .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(fill(option, question)))
                    .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous)
                        .strokeBorder(stroke(option, question), lineWidth: picked == nil ? 1 : 2))
                    .shadow(color: Color.ink.opacity(picked == nil ? 0.05 : 0), radius: 8, y: 4)
                    .contentShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
                }
                .buttonStyle(PressStyle())
                .disabled(picked != nil)
                .modifier(Shake(amount: picked == option && option != question.answer ? 1 : 0))
            }
        }
        .animation(.spring(response: 0.3, dampingFraction: 0.6), value: picked)
    }

    private func mark(_ option: String, _ question: LevelQuestion) -> (symbol: String, color: Color)? {
        guard picked != nil else { return nil }
        if option == question.answer { return ("checkmark.circle.fill", .lagoon) }
        if option == picked { return ("xmark.circle.fill", .coral) }
        return nil
    }

    private func fill(_ option: String, _ question: LevelQuestion) -> Color {
        guard picked != nil else { return .white }
        if option == question.answer { return Color.lagoon.opacity(0.12) }
        return option == picked ? Color.coral.opacity(0.1) : .white
    }

    private func stroke(_ option: String, _ question: LevelQuestion) -> Color {
        guard picked != nil else { return Color.line }
        if option == question.answer { return .lagoon }
        return option == picked ? .coral : Color.line
    }

    private var continueButton: some View {
        Button {
            Haptics.tap()
            next()
        } label: {
            Text(tr("Continue"))
                .font(.system(size: 18, weight: .semibold))
                .foregroundStyle(.white)
                .frame(maxWidth: .infinity)
                .frame(height: 58)
                .background(Capsule().fill(lastRight ? Color.lagoon : Color.brandBlue))
                .shadow(color: (lastRight ? Color.lagoon : Color.brandBlue).opacity(0.3), radius: 12, y: 6)
                .contentShape(Capsule())
        }
        .buttonStyle(PressStyle())
    }

    // MARK: Flow

    private func start(_ number: Int) {
        level = number
        replay = number < LevelStore.shared.current
        let words = LevelStore.words(for: number)
        let kinds = LevelStore.kinds(for: number)
        let choices = LevelStore.choices(for: number)
        questions = words.enumerated().map { item in
            LevelQuestions.make(kinds[item.offset % kinds.count], for: item.element, choices: choices)
        }
        index = 0
        hearts = LevelStore.hearts
        results = []
        picked = nil
        revealed = false
        earned = 0
        finished = false
        startedAt = Date()
        askedAt = Date()
        Analytics.track("level_started", ["level": number, "stage": stage.name, "best_level": progress.current])
        speakIfNeeded()
    }

    private func speakIfNeeded() {
        guard let question, question.kind == .listen else { return }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) {
            Speaker.shared.say(question.word.text)
        }
    }

    private func choose(_ option: String) {
        guard picked == nil, let question else { return }
        let right = option == question.answer
        picked = option
        results.append(right)
        ReviewStore.shared.record(question.word.text, correct: right)
        Analytics.track("level_answer", [
            "level": level, "kind": question.kind.rawValue, "lemma": question.word.text, "correct": right,
            "ms": Int(Date().timeIntervalSince(askedAt) * 1000), "number": results.count,
            "word_level": question.word.level
        ])
        if right {
            Haptics.success()
        } else {
            Haptics.error()
            withAnimation(.spring(response: 0.25, dampingFraction: 0.4)) {
                hearts -= 1
                lostHeart = true
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) {
                withAnimation(.spring()) { lostHeart = false }
            }
        }
        // A moment to see the answer, then the word's card.
        DispatchQueue.main.asyncAfter(deadline: .now() + (right ? 0.6 : 0.9)) {
            guard picked != nil else { return }
            revealed = true
        }
    }

    private func next() {
        if hearts <= 0 || index + 1 >= questions.count {
            finish()
            return
        }
        picked = nil
        revealed = false
        index += 1
        askedAt = Date()
        speakIfNeeded()
    }

    private func finish() {
        let right = results.filter { $0 }.count
        let passed = hearts > 0
        let stars = passed ? max(1, hearts) : 0
        earned = replay ? 0 : right * 5 + (passed ? 20 + stars * 10 : 0)
        if passed {
            LevelStore.shared.complete(level, stars: stars)
        }
        if earned > 0 {
            League.shared.add(earned)
            Progression.shared.add(earned, source: "level")
        }
        UserStore.shared.markActive()
        Rewards.shared.check()
        Analytics.track("level_finished", [
            "level": level, "passed": passed, "stars": stars, "correct_count": right, "asked": results.count,
            "seconds": Int(Date().timeIntervalSince(startedAt)), "points": earned, "replay": replay
        ])
        passed ? Haptics.success() : Haptics.error()
        finished = true
    }
}

/// A wrong answer shakes its row.
struct Shake: GeometryEffect {
    var amount: CGFloat
    var animatableData: CGFloat {
        get { amount }
        set { amount = newValue }
    }

    func effectValue(size: CGSize) -> ProjectionTransform {
        ProjectionTransform(CGAffineTransform(translationX: 8 * sin(amount * .pi * 4), y: 0))
    }
}

// MARK: - The word, once answered

/// Everything about the word, shown after each answer: what it means, where it
/// comes from, a sentence and its neighbours.
struct RevealCard: View {
    let word: Word
    let right: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack(alignment: .firstTextBaseline, spacing: 8) {
                Text(word.text)
                    .font(.serif(36))
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
                Text(word.partOfSpeech)
                    .font(.serif(17, weight: .medium))
                    .foregroundStyle(Color.muted)
                Spacer(minLength: 4)
                Button {
                    Haptics.tap()
                    Speaker.shared.say(word.text)
                } label: {
                    IconDisc(symbol: "speaker.wave.2.fill", color: .brandBlue, size: 38)
                }
                .buttonStyle(PressStyle())
                .accessibilityLabel(tr("Listen to %@", word.text))
            }
            Text(word.meaning)
                .font(.serif(21, weight: .medium))
                .lineSpacing(2)
                .fixedSize(horizontal: false, vertical: true)

            if !word.origin.isEmpty {
                section("Origin", symbol: "hourglass", color: .amber) {
                    Text(word.origin)
                        .font(.system(size: 16))
                        .foregroundStyle(Color.ink.opacity(0.85))
                        .lineSpacing(3)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            if !word.example.isEmpty {
                section("In a sentence", symbol: "text.quote", color: .sky) {
                    Text("“\(word.example)”")
                        .font(.serif(18, weight: .medium))
                        .foregroundStyle(Color.ink.opacity(0.85))
                        .lineSpacing(2)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            if !word.synonyms.isEmpty {
                section("Synonyms", symbol: "arrow.triangle.branch", color: .plum) {
                    FlowChips(items: Array(word.synonyms.prefix(4)))
                }
            }
        }
        .padding(22)
        .frame(maxWidth: .infinity, alignment: .leading)
        .card(radius: 26)
        .overlay(alignment: .top) {
            Capsule()
                .fill(right ? Color.lagoon : Color.coral)
                .frame(width: 44, height: 5)
                .offset(y: -2.5)
        }
    }

    private func section<Content: View>(_ title: String, symbol: String, color: Color,
                                        @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Divider().overlay(Color.line)
            HStack(spacing: 6) {
                Image(systemName: symbol)
                    .font(.system(size: 11, weight: .bold))
                Text(tr(title).uppercased())
                    .font(.system(size: 12, weight: .bold))
                    .tracking(1.4)
            }
            .foregroundStyle(color)
            .padding(.top, 4)
            content()
        }
    }
}

/// Short words in soft capsules, on as many lines as they need.
struct FlowChips: View {
    let items: [String]

    var body: some View {
        ViewThatFits(in: .horizontal) {
            HStack(spacing: 8) { chips(items) }
            VStack(alignment: .leading, spacing: 8) {
                ForEach(stride(from: 0, to: items.count, by: 2).map { $0 }, id: \.self) { start in
                    HStack(spacing: 8) { chips(Array(items[start..<min(start + 2, items.count)])) }
                }
            }
        }
    }

    private func chips(_ list: [String]) -> some View {
        ForEach(list, id: \.self) { item in
            Text(item)
                .font(.system(size: 15, weight: .medium))
                .padding(.horizontal, 12)
                .frame(height: 32)
                .background(Capsule().fill(Color.plum.opacity(0.08)))
                .lineLimit(1)
        }
    }
}

// MARK: - The end of a level

struct LevelResultView: View {
    let level: Int
    let results: [Bool]
    let hearts: Int
    let earned: Int
    var replay: Bool = false
    let words: [Word]
    let onNext: () -> Void
    let onRetry: () -> Void
    let onClose: () -> Void

    @State private var shownStars = 0
    @ObservedObject private var store = UserStore.shared

    private var passed: Bool { hearts > 0 }
    private var stars: Int { passed ? max(1, hearts) : 0 }

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Spacer()
                Button {
                    Haptics.tap()
                    onClose()
                } label: {
                    Image(systemName: "xmark")
                        .font(.system(size: 17, weight: .bold))
                        .foregroundStyle(Color.muted)
                        .frame(width: 44, height: 44)
                        .contentShape(Rectangle())
                }
                .accessibilityLabel(tr("Close"))
            }
            .padding(.horizontal, 12)

            ScrollView {
                VStack(spacing: 18) {
                    ZStack {
                        Circle()
                            .fill((passed ? Color.amber : Color.sky).opacity(0.14))
                            .frame(width: 210, height: 210)
                        Image(passed ? EmmaPose.cheer.rawValue : EmmaPose.kind.rawValue)
                            .resizable()
                            .scaledToFit()
                            .frame(height: 200)
                    }
                    .modifier(Pop(delay: 0.05))

                    VStack(spacing: 8) {
                        Text(tr("Level %@", "\(level)").uppercased())
                            .font(.system(size: 13, weight: .bold))
                            .tracking(1.8)
                            .foregroundStyle(LevelStore.stage(for: level).color)
                        Text(tr(passed ? "Level complete!" : "Out of hearts"))
                            .font(.serif(36))
                            .multilineTextAlignment(.center)
                        Text(tr(!passed ? "The words you missed come back first. You'll get them this time."
                                : (replay ? "Nicely done. Your best stars are kept."
                                   : "The next level is open. The words get a little rarer.")))
                            .font(.system(size: 16))
                            .foregroundStyle(Color.muted)
                            .multilineTextAlignment(.center)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .rise(0.1)

                    if passed {
                        HStack(spacing: 14) {
                            ForEach(0..<3, id: \.self) { slot in
                                Image(systemName: "star.fill")
                                    .font(.system(size: slot == 1 ? 46 : 36, weight: .bold))
                                    .foregroundStyle(slot < shownStars ? Color.amber : Color.line)
                                    .scaleEffect(slot < shownStars ? 1 : 0.8)
                                    .offset(y: slot == 1 ? -8 : 0)
                            }
                        }
                        .accessibilityElement(children: .ignore)
                        .accessibilityLabel(tr("%@ stars out of 3", "\(stars)"))
                    }

                    HStack(spacing: 10) {
                        stat("\(results.filter { $0 }.count)/\(results.count)", tr("Right"), "checkmark", .lagoon)
                        if !replay {
                            stat("+\(earned)", tr("points"), "bolt.fill", .brandBlue)
                        }
                        stat("\(store.streak)", tr("Day streak"), "flame.fill", .coral)
                    }
                    .rise(0.2)

                    if !words.isEmpty {
                        VStack(alignment: .leading, spacing: 10) {
                            Text(tr("Words of this level").uppercased())
                                .font(.system(size: 12, weight: .bold))
                                .tracking(1.4)
                                .foregroundStyle(Color.muted)
                            ForEach(Array(words.enumerated()), id: \.offset) { item in
                                HStack(spacing: 10) {
                                    Image(systemName: results.indices.contains(item.offset) && results[item.offset]
                                          ? "checkmark.circle.fill" : "arrow.counterclockwise.circle.fill")
                                        .foregroundStyle(results.indices.contains(item.offset) && results[item.offset]
                                                         ? Color.lagoon : Color.coral)
                                    VStack(alignment: .leading, spacing: 1) {
                                        Text(item.element.text)
                                            .font(.serif(18))
                                        Text(item.element.meaning)
                                            .font(.system(size: 13))
                                            .foregroundStyle(Color.muted)
                                            .lineLimit(1)
                                    }
                                    Spacer(minLength: 0)
                                }
                            }
                        }
                        .padding(18)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .card()
                        .rise(0.28)
                    }
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 20)
            }
            .scrollIndicators(.hidden)

            VStack(spacing: 4) {
                PrimaryButton(title: passed ? tr("Level %@", "\(replay ? LevelStore.shared.current : level + 1)")
                              : tr("Try again")) {
                    passed ? onNext() : onRetry()
                }
                Button {
                    Haptics.tap()
                    onClose()
                } label: {
                    Text(tr("Later"))
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundStyle(Color.muted)
                        .frame(maxWidth: .infinity)
                        .frame(height: 46)
                        .contentShape(Rectangle())
                }
                .buttonStyle(PressStyle())
            }
            .padding(.horizontal, 20)
            .padding(.bottom, 8)
        }
        .task {
            guard passed else { return }
            for slot in 1...stars {
                try? await Task.sleep(nanoseconds: 350_000_000)
                withAnimation(.spring(response: 0.35, dampingFraction: 0.45)) { shownStars = slot }
                Haptics.select()
            }
        }
    }

    private func stat(_ value: String, _ label: String, _ symbol: String, _ color: Color) -> some View {
        VStack(spacing: 6) {
            IconDisc(symbol: symbol, color: color, size: 30)
            Text(value)
                .font(.serif(22))
                .lineLimit(1)
                .minimumScaleFactor(0.6)
            Text(label)
                .font(.system(size: 12, weight: .medium))
                .foregroundStyle(Color.muted)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
        }
        .padding(.vertical, 14)
        .frame(maxWidth: .infinity)
        .card()
    }
}

// MARK: - The path

/// Every level so far and the next few, as a winding path: finished ones carry
/// their stars, the current one invites, the ones ahead wait.
struct LevelPathView: View {
    @ObservedObject private var progress = LevelStore.shared
    @State private var playing: LevelLaunch?

    private var shown: [Int] {
        Array(1...(progress.current + 6))
    }

    var body: some View {
        ScrollViewReader { reader in
            ScrollView {
                VStack(spacing: 0) {
                    ForEach(shown, id: \.self) { level in
                        let stage = LevelStore.stage(for: level)
                        if stage.first == level {
                            stageBanner(stage)
                                .padding(.top, level == 1 ? 8 : 28)
                                .padding(.bottom, 14)
                        }
                        node(level)
                            .offset(x: CGFloat(sin(Double(level) * 0.9)) * 80)
                            .padding(.vertical, 10)
                            .id(level)
                    }
                    Text(tr("And many more levels after these."))
                        .font(.system(size: 14, weight: .medium))
                        .foregroundStyle(Color.muted)
                        .padding(.top, 20)
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 40)
            }
            .onAppear {
                reader.scrollTo(progress.current, anchor: .center)
            }
        }
        .background(Color.cream.ignoresSafeArea())
        .navigationTitle(tr("Levels"))
        .navigationBarTitleDisplayMode(.inline)
        .hidesFloatingTabBar()
        .fullScreenCover(item: $playing) { launch in
            LevelPlayView(level: launch.level) { playing = nil }
        }
        .trackScreen("level_path")
    }

    private func stageBanner(_ stage: LevelStore.Stage) -> some View {
        HStack(spacing: 10) {
            IconDisc(symbol: stage.symbol, color: stage.color, size: 36)
            VStack(alignment: .leading, spacing: 1) {
                Text(tr("From level %@", "\(stage.first)").uppercased())
                    .font(.system(size: 11, weight: .bold))
                    .tracking(1.2)
                    .foregroundStyle(stage.color)
                Text(tr(stage.name))
                    .font(.serif(22))
            }
            Spacer(minLength: 0)
        }
        .padding(14)
        .card()
    }

    @ViewBuilder
    private func node(_ level: Int) -> some View {
        let done = level < progress.current
        let current = level == progress.current
        let color = LevelStore.stage(for: level).color
        Button {
            guard done || current else { return }
            Haptics.tap()
            playing = LevelLaunch(level: level)
        } label: {
            VStack(spacing: 6) {
                ZStack {
                    Circle()
                        .fill(done || current ? color.gradient : Color.line.gradient)
                        .frame(width: current ? 84 : 68, height: current ? 84 : 68)
                        .shadow(color: (done || current ? color : .clear).opacity(0.35), radius: 10, y: 6)
                    if current {
                        Circle()
                            .strokeBorder(color.opacity(0.35), lineWidth: 6)
                            .frame(width: 104, height: 104)
                        Image(systemName: "play.fill")
                            .font(.system(size: 28, weight: .bold))
                            .foregroundStyle(.white)
                    } else if done {
                        Text("\(level)")
                            .font(.serif(28))
                            .foregroundStyle(.white)
                    } else {
                        Image(systemName: "lock.fill")
                            .font(.system(size: 20, weight: .bold))
                            .foregroundStyle(Color.muted.opacity(0.6))
                    }
                }
                if done {
                    HStack(spacing: 2) {
                        ForEach(0..<3, id: \.self) { slot in
                            Image(systemName: "star.fill")
                                .font(.system(size: 11, weight: .bold))
                                .foregroundStyle(slot < progress.stars(for: level) ? Color.amber : Color.line)
                        }
                    }
                } else if current {
                    Text(tr("Level %@", "\(level)"))
                        .font(.system(size: 14, weight: .bold))
                        .foregroundStyle(color)
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(PressStyle())
        .disabled(!(done || current))
        .accessibilityLabel(tr("Level %@", "\(level)"))
    }
}

// MARK: - On the Practice tab

/// The way into the levels: where the member is, and the next step.
struct LevelHero: View {
    @ObservedObject private var progress = LevelStore.shared
    let onPlay: () -> Void

    var body: some View {
        let level = progress.current
        let stage = LevelStore.stage(for: level)
        VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .top, spacing: 0) {
                VStack(alignment: .leading, spacing: 6) {
                    HStack(spacing: 8) {
                        Text(tr("Level %@", "\(level)").uppercased())
                            .font(.system(size: 13, weight: .heavy))
                            .tracking(1.6)
                        if progress.totalStars > 0 {
                            HStack(spacing: 3) {
                                Image(systemName: "star.fill")
                                Text("\(progress.totalStars)")
                            }
                            .font(.system(size: 12, weight: .bold))
                            .padding(.horizontal, 8)
                            .frame(height: 22)
                            .background(Capsule().fill(Color.white.opacity(0.2)))
                        }
                    }
                    .opacity(0.9)
                    Text(tr(stage.name))
                        .font(.slab(28))
                        .lineLimit(2)
                        .minimumScaleFactor(0.7)
                    Text(tr("Eight questions, three hearts. Endless levels."))
                        .font(.system(size: 15))
                        .opacity(0.85)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                Image(EmmaPose.think.rawValue)
                    .resizable()
                    .scaledToFit()
                    .frame(width: 112, height: 120)
                    .padding(.top, -4)
                    .padding(.bottom, -14)
                    .accessibilityHidden(true)
            }

            // The levels around the current one.
            HStack(spacing: 0) {
                ForEach(max(1, level - 2)...(max(1, level - 2) + 4), id: \.self) { number in
                    if number != max(1, level - 2) {
                        Rectangle()
                            .fill(Color.white.opacity(number <= level ? 0.7 : 0.25))
                            .frame(height: 3)
                    }
                    ZStack {
                        Circle()
                            .fill(number < level ? Color.white : (number == level ? Color.white : Color.white.opacity(0.18)))
                            .frame(width: number == level ? 40 : 30, height: number == level ? 40 : 30)
                        if number < level {
                            Image(systemName: "checkmark")
                                .font(.system(size: 13, weight: .heavy))
                                .foregroundStyle(stage.color == .brandBlue ? Color.lagoon : stage.color)
                        } else {
                            Text("\(number)")
                                .font(.system(size: number == level ? 16 : 13, weight: .heavy))
                                .foregroundStyle(number == level ? Color.brandBlue : Color.white.opacity(0.8))
                        }
                    }
                }
            }
            .padding(.top, 18)
            .accessibilityHidden(true)

            Button {
                Haptics.tap()
                onPlay()
            } label: {
                HStack(spacing: 8) {
                    Image(systemName: "play.fill")
                        .font(.system(size: 14, weight: .bold))
                    Text(tr("Play level %@", "\(level)"))
                }
                .font(.system(size: 17, weight: .semibold))
                .foregroundStyle(Color.brandBlue)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
                .frame(maxWidth: .infinity)
                .frame(height: 52)
                .background(Capsule().fill(Color.white))
                .contentShape(Capsule())
            }
            .buttonStyle(PressStyle())
            .padding(.top, 18)

            NavigationLink {
                LevelPathView()
            } label: {
                HStack(spacing: 6) {
                    Text(tr("See all levels"))
                    Image(systemName: "chevron.forward")
                        .font(.system(size: 12, weight: .bold))
                }
                .font(.system(size: 15, weight: .semibold))
                .frame(maxWidth: .infinity)
                .frame(height: 40)
                .contentShape(Rectangle())
            }
            .buttonStyle(PressStyle())
            .padding(.top, 6)
        }
        .foregroundStyle(.white)
        .padding(20)
        .background(
            RoundedRectangle(cornerRadius: 26, style: .continuous)
                .fill(LinearGradient(colors: [Color.brandBlue, Color.blueDark],
                                     startPoint: .topLeading, endPoint: .bottomTrailing))
        )
        .shadow(color: Color.brandBlue.opacity(0.3), radius: 18, y: 10)
    }
}

// MARK: - A question in the feed

/// A word shown a few pages earlier, asked back: recalling it is what makes it stay.
struct FeedQuiz: Hashable {
    enum Kind: String {
        /// A word seen a moment ago: its meaning is given, the word is chosen.
        case recall
        /// A word not met yet: the word is given, its meaning is guessed.
        case guess
    }

    let slot: Int
    let kind: Kind
    let word: Word
    let options: [String]

    var answer: String { kind == .recall ? word.text : word.meaning }

    /// The same question always has the same choices in the same order,
    /// so nothing here is random.
    init(slot: Int, word: Word, kind: Kind) {
        self.slot = slot
        self.kind = kind
        self.word = word
        let roll = Self.dice("\(kind.rawValue)\(slot)\(word.text)")
        let others = Catalog.all.filter {
            $0.text != word.text && !word.synonyms.contains($0.text) && !$0.synonyms.contains(word.text)
                && $0.meaning != word.meaning
        }
        let close = others.filter { $0.partOfSpeech == word.partOfSpeech }
        let source = close.count >= 2 ? close : others
        var pool = Array(Set(kind == .recall ? source.map(\.text) : source.map(\.meaning))).sorted()
        let right = kind == .recall ? word.text : word.meaning
        var picked: [String] = []
        while picked.count < 2, !pool.isEmpty {
            picked.append(pool.remove(at: roll(pool.count)))
        }
        // The right answer goes to a place of its own.
        picked.insert(right, at: roll(picked.count + 1))
        options = picked
    }

    /// A word to guess: one the member has not met, from today's turn of the
    /// catalogue, closest to their level first.
    static func fresh(slot: Int, excluding: Set<String>) -> Word? {
        let day = Calendar.current.ordinality(of: .day, in: .era, for: Date()) ?? 0
        let roll = dice("fresh\(day)\(slot)")
        let level = WordDifficulty.level
        let unseen = Catalog.all.filter { !excluding.contains($0.text) && !$0.meaning.isEmpty }
        let fitting = unseen.filter { level == 0 || $0.level == level }
        let pool = fitting.count >= 10 ? fitting : unseen
        guard !pool.isEmpty else { return nil }
        return pool[roll(pool.count)]
    }

    /// A small seeded generator: the same text always gives the same rolls.
    private static func dice(_ text: String) -> (Int) -> Int {
        var seed: UInt64 = 5381
        for byte in text.utf8 {
            seed = (seed &* 33) &+ UInt64(byte)
        }
        return { bound in
            seed = seed &* 6364136223846793005 &+ 1442695040888963407
            return Int((seed >> 33) % UInt64(max(bound, 1)))
        }
    }
}

/// The feed's question page, dressed like a word page. Either a word seen a
/// moment ago to find from its meaning, or a new word whose meaning is to be
/// guessed. Then the answer in full. Nothing else.
struct FeedQuizPage: View {
    let quiz: FeedQuiz
    let theme: AppTheme

    @State private var picked: String?

    private var right: Bool { picked == quiz.answer }
    private var guessing: Bool { quiz.kind == .guess }

    var body: some View {
        VStack(spacing: 0) {
            Spacer(minLength: 90)
            Text(tr(guessing ? "New word" : "Quick question").uppercased())
                .font(.system(size: 12, weight: .bold))
                .tracking(2)
                .opacity(0.6)
            Text(tr(guessing ? "Guess what it means:" : "You saw it a moment ago. Which word means:"))
                .font(.system(size: 16, weight: .semibold))
                .opacity(0.7)
                .multilineTextAlignment(.center)
                .padding(.top, 14)
            if guessing {
                Button {
                    Haptics.tap()
                    Speaker.shared.say(quiz.word.text)
                } label: {
                    HStack(spacing: 10) {
                        Text(quiz.word.text)
                            .font(.serif(50))
                            .minimumScaleFactor(0.5)
                            .lineLimit(1)
                        Image(systemName: "speaker.wave.2.fill")
                            .font(.system(size: 16, weight: .semibold))
                            .opacity(0.55)
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(PressStyle())
                .accessibilityLabel(tr("Listen to %@", quiz.word.text))
                .padding(.top, 8)
            } else {
                Text("“\(quiz.word.meaning)”")
                    .font(.serif(28))
                    .multilineTextAlignment(.center)
                    .lineSpacing(2)
                    .minimumScaleFactor(0.7)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 10)
            }

            VStack(spacing: guessing ? 9 : 10) {
                ForEach(quiz.options, id: \.self) { option in
                    Button {
                        choose(option)
                    } label: {
                        HStack(spacing: 10) {
                            Text(option)
                                .font(guessing ? Font.system(size: 16, weight: .medium) : Font.serif(21))
                                .multilineTextAlignment(.leading)
                                .lineLimit(guessing ? 3 : 1)
                                .minimumScaleFactor(0.8)
                                .fixedSize(horizontal: false, vertical: guessing)
                            Spacer(minLength: 0)
                            if picked != nil && option == quiz.answer {
                                Image(systemName: "checkmark.circle.fill")
                            } else if picked == option {
                                Image(systemName: "xmark.circle.fill")
                            }
                        }
                        .foregroundStyle(textColor(option))
                        .padding(.horizontal, guessing ? 18 : 22)
                        .padding(.vertical, guessing ? 12 : 0)
                        .frame(maxWidth: .infinity, minHeight: guessing ? 54 : 56, alignment: .leading)
                        .background(RoundedRectangle(cornerRadius: guessing ? 18 : 28, style: .continuous)
                            .fill(fill(option)))
                        .overlay(RoundedRectangle(cornerRadius: guessing ? 18 : 28, style: .continuous)
                            .strokeBorder(theme.text.opacity(picked == nil ? 0.25 : 0), lineWidth: 1.5))
                        .contentShape(RoundedRectangle(cornerRadius: guessing ? 18 : 28, style: .continuous))
                    }
                    .buttonStyle(PressStyle())
                    .disabled(picked != nil)
                }
            }
            .padding(.top, guessing ? 24 : 30)

            // The answer, once chosen.
            ZStack {
                if picked != nil {
                    if guessing {
                        VStack(spacing: 6) {
                            Text(tr(right ? "Exactly!" : "Almost. Now you know it."))
                                .font(.system(size: 15, weight: .semibold))
                                .opacity(0.7)
                            Text(quiz.word.example)
                                .font(.serif(18, weight: .medium))
                                .italic()
                                .multilineTextAlignment(.center)
                                .lineLimit(3)
                                .minimumScaleFactor(0.8)
                        }
                        .transition(.move(edge: .bottom).combined(with: .opacity))
                    } else {
                        VStack(spacing: 6) {
                            Text(tr(right ? "Exactly!" : "Almost. Now you know it."))
                                .font(.system(size: 15, weight: .semibold))
                                .opacity(0.7)
                            Button {
                                Haptics.tap()
                                Speaker.shared.say(quiz.word.text)
                            } label: {
                                HStack(spacing: 8) {
                                    Text(quiz.word.text)
                                        .font(.serif(30))
                                    Image(systemName: "speaker.wave.2.fill")
                                        .font(.system(size: 14, weight: .semibold))
                                        .opacity(0.6)
                                }
                                .contentShape(Rectangle())
                            }
                            .buttonStyle(PressStyle())
                            .accessibilityLabel(tr("Listen to %@", quiz.word.text))
                        }
                        .transition(.move(edge: .bottom).combined(with: .opacity))
                    }
                }
            }
            .frame(height: guessing ? 100 : 90)
            .padding(.top, 16)

            Spacer(minLength: 20)
            Image(systemName: "chevron.compact.down")
                .font(.system(size: 26, weight: .semibold))
                .opacity(0.35)
                .padding(.bottom, 96)
                .accessibilityHidden(true)
        }
        .foregroundStyle(theme.text)
        .padding(.horizontal, 28)
        .animation(.spring(response: 0.35, dampingFraction: 0.7), value: picked)
    }

    private func choose(_ option: String) {
        guard picked == nil else { return }
        withAnimation(.spring(response: 0.35, dampingFraction: 0.65)) { picked = option }
        let correct = option == quiz.answer
        correct ? Haptics.success() : Haptics.error()
        ReviewStore.shared.record(quiz.word.text, correct: correct)
        if correct { League.shared.add(5) }
        // A guessed word is a word met: it joins the history.
        if guessing { UserStore.shared.markSeen(quiz.word.text) }
        Analytics.track("feed_quiz_answered", ["lemma": quiz.word.text, "correct": correct,
                                               "slot": quiz.slot, "kind": quiz.kind.rawValue])
    }

    private func fill(_ option: String) -> Color {
        guard picked != nil else { return theme.text.opacity(0.06) }
        if option == quiz.answer { return .lagoon }
        return option == picked ? .coral : theme.text.opacity(0.06)
    }

    private func textColor(_ option: String) -> Color {
        guard picked != nil else { return theme.text }
        if option == quiz.answer || option == picked { return .white }
        return theme.text.opacity(0.5)
    }
}
