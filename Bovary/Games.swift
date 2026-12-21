import SwiftUI
import Foundation
import Combine

// MARK: - Rules

/// A mode is a set of rules laid over the same questions.
enum GameMode: String, Identifiable {
    case sprint, rush, perfection, shuffle
    /// The challenge of the day: five rare words, once a day.
    case daily
    /// The words due for review, by spaced repetition.
    case review

    var id: String { rawValue }

    var title: String {
        switch self {
        case .sprint: return "Sprint"
        case .rush: return "Rush"
        case .perfection: return "Perfection"
        case .shuffle: return "Game shuffle"
        case .daily: return "Challenge of the day"
        case .review: return "Review"
        }
    }

    /// The drawing of the mode, from the kit.
    var art: String {
        switch self {
        case .sprint: return "obj_quill"
        case .rush: return "obj_flame"
        case .perfection: return "obj_trophy"
        case .shuffle: return "obj_books"
        case .daily: return "obj_letter"
        case .review: return "obj_magnifier"
        }
    }

    /// The soft ground behind the drawing.
    var ground: Color {
        switch self {
        case .sprint: return Color.blueTint
        case .rush: return Color.coral.opacity(0.1)
        case .perfection: return Color.amber.opacity(0.14)
        case .shuffle: return Color.lagoon.opacity(0.12)
        case .daily: return Color.blueTint
        case .review: return Color.plum.opacity(0.1)
        }
    }

    var rule: String {
        switch self {
        case .sprint: return "Ten questions, as fast as you can"
        case .rush: return "As many right answers as you can in 60 seconds"
        case .perfection: return "Keep going until your first mistake"
        case .shuffle: return "Ten questions, a mix of all games"
        case .daily: return "Five rare words, one try a day"
        case .review: return "The words you're about to forget"
        }
    }

    var kinds: [QuestionKind] {
        switch self {
        case .sprint: return [.meaning, .gap, .synonym]
        case .rush: return [.trueFalse, .meaning]
        case .perfection: return [.meaning, .gap, .synonym]
        case .shuffle: return [.meaning, .gap, .synonym, .trueFalse, .listen]
        case .daily: return [.meaning, .gap, .synonym, .trueFalse]
        case .review: return [.meaning, .gap, .synonym, .listen]
        }
    }

    /// The number of questions, for modes that end after a fixed count.
    var questionLimit: Int? {
        switch self {
        case .sprint, .shuffle, .review: return 10
        case .daily: return DailyChallenge.questions
        case .rush, .perfection: return nil
        }
    }

    /// The length in seconds, for modes played against the clock.
    var timeLimit: Double? {
        self == .rush ? 60 : nil
    }

    /// The points a finished game earns: a little for taking part, more for each right answer.
    func points(correct: Int, asked: Int) -> Int {
        guard asked > 0 else { return 0 }
        switch self {
        case .daily: return 20 + correct * 6
        case .review: return 5 + correct * 3
        default: return 5 + min(correct * 2, 40)
        }
    }
}

enum QuestionKind {
    case meaning, gap, synonym, trueFalse, listen
}

struct Question: Identifiable {
    let id = UUID()
    let kind: QuestionKind
    let word: Word
    let caption: String
    let prompt: String
    let options: [String]
    let answer: String
}

// MARK: - Questions

/// Builds every question from the catalogue entry alone: no extra content needed.
enum QuestionFactory {
    static func make(_ kind: QuestionKind, for word: Word) -> Question {
        switch kind {
        case .gap:
            if let question = gap(word) { return question }
        case .synonym:
            if let question = synonym(word) { return question }
        case .trueFalse:
            return trueFalse(word)
        case .listen:
            return Question(kind: .listen, word: word, caption: "Which word did you hear?",
                            prompt: "", options: wordOptions(word), answer: word.text)
        case .meaning:
            break
        }
        return Question(kind: .meaning, word: word, caption: "Which word means this?",
                        prompt: word.meaning, options: wordOptions(word), answer: word.text)
    }

    /// Wrong answers: same part of speech and a close level, never a synonym of the right one.
    private static func distractors(_ word: Word, count: Int) -> [Word] {
        let others = Catalog.all.filter { $0 != word && !word.synonyms.contains($0.text) }
        let close = others.filter { $0.partOfSpeech == word.partOfSpeech && abs($0.level - word.level) <= 1 }
        let pool = close.count >= count ? close : others
        return Array(pool.shuffled().prefix(count))
    }

    private static func wordOptions(_ word: Word) -> [String] {
        LevelQuestions.wordOptions(word, choices: 4)
    }

    private static func gap(_ word: Word) -> Question? {
        guard let blanked = LevelQuestions.blanked(word.example, word: word, mark: "_____") else { return nil }
        return Question(kind: .gap, word: word, caption: "Fill the gap", prompt: blanked,
                        options: wordOptions(word), answer: word.text)
    }

    private static func synonym(_ word: Word) -> Question? {
        guard let target = word.synonyms.first else { return nil }
        var wrong: [String] = []
        for other in Catalog.all.shuffled() where other != word {
            guard let candidate = other.synonyms.first else { continue }
            if candidate != word.text && !word.synonyms.contains(candidate) && !wrong.contains(candidate) {
                wrong.append(candidate)
            }
            if wrong.count == 3 { break }
        }
        guard wrong.count == 3 else { return nil }
        return Question(kind: .synonym, word: word, caption: "Closest in meaning to",
                        prompt: word.text, options: (wrong + [target]).shuffled(), answer: target)
    }

    private static func trueFalse(_ word: Word) -> Question {
        let other = distractors(word, count: 1).first
        let shown = (Bool.random() ? nil : other) ?? word
        return Question(kind: .trueFalse, word: word, caption: "True or false?",
                        prompt: tr("“%@” means: %@", word.text, shown.meaning),
                        options: ["True", "False"], answer: shown == word ? "True" : "False")
    }
}

// MARK: - Review

/// Spaced review, the simple way: each word sits in a box from 0 to 5. A right
/// answer moves it up, a wrong one sends it back to 0, and low boxes come back first.
final class ReviewStore {
    static let shared = ReviewStore()

    private static let key = "reviewBoxes"
    private static let datesKey = "reviewDates"
    private var boxes: [String: Int]
    /// The day each word was last asked, "yyyy-MM-dd".
    private(set) var reviewDates: [String: String]

    private init() {
        boxes = UserDefaults.standard.dictionary(forKey: ReviewStore.key) as? [String: Int] ?? [:]
        reviewDates = UserDefaults.standard.dictionary(forKey: ReviewStore.datesKey) as? [String: String] ?? [:]
    }

    func record(_ lemma: String, correct: Bool) {
        boxes[lemma] = correct ? min((boxes[lemma] ?? 0) + 1, 5) : 0
        reviewDates[lemma] = UserStore.dayString(Date())
        UserDefaults.standard.set(boxes, forKey: ReviewStore.key)
        UserDefaults.standard.set(reviewDates, forKey: ReviewStore.datesKey)
        UserStore.shared.reviewChanged()
    }

    var allBoxes: [String: Int] { boxes }

    /// Take the boxes restored from the server on a fresh install.
    func replace(with restored: [String: Int]) {
        boxes = restored
        UserDefaults.standard.set(boxes, forKey: ReviewStore.key)
        if restored.isEmpty {
            reviewDates = [:]
            UserDefaults.standard.removeObject(forKey: ReviewStore.datesKey)
        }
    }

    /// Words to ask next: missed ones first, then today's words, then the rest.
    func pick(count: Int, from pool: [Word]? = nil) -> [Word] {
        let source = pool ?? Catalog.all
        let missed = source.filter { boxes[$0.text] == 0 }.shuffled()
        let today = pool == nil ? Catalog.feed.shuffled() : []
        let rest = source.shuffled().sorted { (boxes[$0.text] ?? 1) < (boxes[$1.text] ?? 1) }
        var picked: [Word] = []
        for word in missed + today + rest where !picked.contains(word) {
            picked.append(word)
            if picked.count == count { break }
        }
        return picked
    }

    func best(for mode: GameMode) -> Int {
        UserDefaults.standard.integer(forKey: "best_\(mode.rawValue)")
    }

    func saveBest(_ score: Int, for mode: GameMode) {
        if score > best(for: mode) {
            UserDefaults.standard.set(score, forKey: "best_\(mode.rawValue)")
        }
    }
}

// MARK: - Screen

struct GameView: View {
    let mode: GameMode
    var title: String? = nil
    /// Restrict the game to these words, for a topic. Nil means the whole catalogue.
    var pool: [Word]? = nil
    /// The topic the words come from. A topic kept for subscribers does not start.
    var topic: Topic? = nil

    @ObservedObject private var subscriptions = Subscriptions.shared
    @Environment(\.dismiss) private var dismiss
    @State private var question: Question?
    @State private var queue: [Word] = []
    @State private var asked = 0
    @State private var correct = 0
    @State private var picked: String?
    @State private var elapsed: Double = 0
    @State private var finished = false
    @State private var best = 0
    @State private var earned = 0
    /// Whether this game beat the best score of its mode.
    @State private var newBest = false
    /// The words answered wrong, shown at the end.
    @State private var missed: [Word] = []
    /// When the question on screen appeared, for the time taken to answer.
    @State private var askedAt = Date()

    private let ticker = Timer.publish(every: 0.1, on: .main, in: .common).autoconnect()

    /// Whether a game on these words can ask at least one question. The wrong
    /// answers come from the whole catalogue, so one word is enough to play,
    /// as long as the catalogue can fill the four options of a question.
    static func canPlay(pool: [Word]?) -> Bool {
        guard Catalog.all.count >= 4 else { return false }
        return pool?.isEmpty != true
    }

    private var locked: Bool {
        topic?.isLocked == true
    }

    /// The words of this round, kept so the review is not worked out again at each frame.
    @State private var cached: [Word]?

    /// The words this game draws from.
    private var source: [Word]? {
        if let cached { return cached }
        return freshSource()
    }

    private func freshSource() -> [Word]? {
        switch mode {
        case .daily: return DailyChallenge.words
        case .review: return pool ?? ReviewStore.shared.due()
        default: return pool
        }
    }

    /// The mode's number of questions, never more than there are words to ask:
    /// a small topic asks each of its words once.
    private var questionLimit: Int? {
        guard let limit = mode.questionLimit else { return nil }
        return min(limit, (source ?? Catalog.all).count)
    }

    var body: some View {
        ZStack {
            Color.cream.ignoresSafeArea()
            if locked {
                LockedTopicNotice()
            } else if !GameView.canPlay(pool: source) {
                emptyState
            } else if finished {
                results
                    .transition(.opacity.combined(with: .scale(scale: 0.98)))
            } else if let question {
                VStack(spacing: 0) {
                    topBar
                        .padding(.horizontal, 16)
                        .padding(.top, 6)
                    ScrollView {
                        VStack(spacing: 16) {
                            EmmaSays(pose: pose(for: question), text: bubble(for: question), height: 96)
                                .padding(.top, 10)
                            card(question)
                        }
                        .padding(.horizontal, 20)
                        .padding(.bottom, 30)
                    }
                    .scrollIndicators(.hidden)
                    .scrollBounceBehavior(.basedOnSize)
                }
            }
        }
        .foregroundStyle(Color.ink)
        .animation(.easeInOut(duration: 0.3), value: finished)
        .toolbar(.hidden, for: .navigationBar)
        .hidesFloatingTabBar()
        .onAppear {
            if question == nil && !finished {
                start()
            }
        }
        // The member subscribed from the locked screen: the game begins.
        .onChange(of: subscriptions.isPremium) { _, _ in
            if question == nil && !finished {
                start()
            }
        }
        .onDisappear {
            guard !finished, question != nil else { return }
            Analytics.track("game_abandoned", [
                "mode": mode.rawValue, "topic": title, "asked": asked, "correct_count": correct,
                "seconds": Int(elapsed)
            ])
        }
        .onReceive(ticker) { _ in
            guard !locked, !finished, question != nil else { return }
            elapsed += 0.1
            if let limit = mode.timeLimit, elapsed >= limit {
                finish()
            }
        }
    }

    // MARK: Pieces

    private var closeButton: some View {
        Button {
            Haptics.tap()
            dismiss()
        } label: {
            Image(systemName: "xmark")
                .font(.system(size: 17, weight: .bold))
                .foregroundStyle(Color.muted)
                .frame(width: 40, height: 40)
                .contentShape(Rectangle())
        }
        .accessibilityLabel(tr("Close"))
    }

    private var emptyState: some View {
        VStack(spacing: 14) {
            HStack { closeButton; Spacer() }
                .padding(.horizontal, 16)
            Spacer()
            Image("mascot_zen").resizable().scaledToFit().frame(height: 170)
            Text(tr(mode == .review ? "Nothing to review" : "Nothing here yet"))
                .font(.slab(26))
                .multilineTextAlignment(.center)
            if mode == .review {
                Text(tr("Read a few words and play a game: the ones you might forget will wait for you here."))
                    .font(.figtree(16))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer()
            Spacer()
        }
        .padding(.horizontal, 28)
    }

    private var topBar: some View {
        HStack(spacing: 12) {
            closeButton
            GeometryReader { proxy in
                ZStack(alignment: .leading) {
                    Capsule().fill(Color.line)
                    Capsule()
                        .fill(mode.timeLimit != nil && progress < 0.25 ? Color.coral : Color.brandBlue)
                        .frame(width: max(proxy.size.width * progress, 10))
                        .animation(.easeInOut(duration: 0.3), value: progress)
                }
            }
            .frame(height: 12)
            Text(statusText)
                .font(.figtree(15, .bold))
                .monospacedDigit()
                .foregroundStyle(Color.brandBlue)
                .padding(.horizontal, 10)
                .frame(height: 30)
                .background(Capsule().fill(Color.blueTint))
        }
        .frame(height: 44)
    }

    private var statusText: String {
        if let limit = mode.timeLimit {
            return "\(Int(max(limit - elapsed, 0).rounded(.up))) s"
        }
        if let limit = questionLimit {
            return "\(min(asked + (picked == nil ? 1 : 0), limit))/\(limit)"
        }
        return "🔥 \(correct)"
    }

    private var progress: Double {
        if let limit = mode.timeLimit {
            return min(max(1 - elapsed / limit, 0), 1)
        }
        if let limit = questionLimit, limit > 0 {
            return min(Double(asked) / Double(limit), 1)
        }
        return min(Double(correct % 10) / 10, 1)
    }

    private func pose(for question: Question) -> EmmaPose {
        guard let picked else { return .think }
        return picked == question.answer ? .cheer : .kind
    }

    private func bubble(for question: Question) -> String {
        guard let picked else { return tr(question.caption) }
        if picked == question.answer {
            return [tr("Exactly!"), tr("Well done!"), tr("Spot on!")][asked % 3]
        }
        return tr("It was “%@”.", question.answer)
    }

    private func card(_ question: Question) -> some View {
        VStack(spacing: 14) {
            VStack(spacing: 10) {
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
                } else {
                    Text(tr(question.prompt))
                        .font(question.kind == .synonym ? .slab(40) : .slab(23, .medium))
                        .multilineTextAlignment(.center)
                        .lineSpacing(3)
                        .minimumScaleFactor(0.6)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .padding(.horizontal, 20)
            .padding(.vertical, 26)
            .frame(maxWidth: .infinity, minHeight: 160)
            .background(RoundedRectangle(cornerRadius: 26, style: .continuous).fill(Color.blueTint))

            VStack(spacing: 10) {
                ForEach(question.options, id: \.self) { option in
                    Button {
                        choose(option)
                    } label: {
                        HStack(spacing: 12) {
                            Text(tr(option))
                                .font(.figtree(17, .semibold))
                                .multilineTextAlignment(.leading)
                                .fixedSize(horizontal: false, vertical: true)
                                .frame(maxWidth: .infinity, alignment: .leading)
                            if picked != nil && option == question.answer {
                                Image(systemName: "checkmark.circle.fill")
                                    .font(.system(size: 20, weight: .bold))
                                    .foregroundStyle(Color.lagoon)
                                    .transition(.scale.combined(with: .opacity))
                            } else if picked == option {
                                Image(systemName: "xmark.circle.fill")
                                    .font(.system(size: 20, weight: .bold))
                                    .foregroundStyle(Color.coral)
                                    .transition(.scale.combined(with: .opacity))
                            }
                        }
                        .foregroundStyle(Color.ink)
                        .padding(.horizontal, 18)
                        .padding(.vertical, 15)
                        .frame(minHeight: 58)
                        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(fill(for: option, in: question)))
                        .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous)
                            .strokeBorder(stroke(for: option, in: question), lineWidth: picked == nil ? 1.5 : 2))
                        .contentShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                    }
                    .buttonStyle(PressStyle())
                    .disabled(picked != nil)
                    .modifier(Shake(amount: picked == option && option != question.answer ? 1 : 0))
                }
            }
            .animation(.spring(response: 0.3, dampingFraction: 0.6), value: picked)
        }
        .id(question.id)
        .transition(.asymmetric(insertion: .move(edge: .trailing).combined(with: .opacity),
                                removal: .move(edge: .leading).combined(with: .opacity)))
    }

    private func fill(for option: String, in question: Question) -> Color {
        guard picked != nil else { return .white }
        if option == question.answer { return Color.lagoon.opacity(0.12) }
        return picked == option ? Color.coral.opacity(0.1) : .white
    }

    private func stroke(for option: String, in question: Question) -> Color {
        guard picked != nil else { return Color.line }
        if option == question.answer { return .lagoon }
        return picked == option ? .coral : Color.line
    }


    private var results: some View {
        VStack(spacing: 0) {
            HStack { Spacer(); closeButton }
                .padding(.horizontal, 12)
            ScrollView {
                VStack(spacing: 16) {
                    ZStack {
                        Circle().fill(Color.blueTint).frame(width: 190, height: 190)
                        Image(correct > 0 ? "mascot_cheer" : "mascot_zen")
                            .resizable()
                            .scaledToFit()
                            .frame(height: 180)
                    }
                    .modifier(Pop(delay: 0.05))

                    VStack(spacing: 6) {
                        Text(tr(mode.title).uppercased())
                            .font(.figtree(13, .bold))
                            .tracking(1.6)
                            .foregroundStyle(Color.brandBlue)
                        Text("\(correct)")
                            .font(.slab(72))
                            .contentTransition(.numericText())
                        Text(tr(resultLine))
                            .font(.figtree(17, .medium))
                            .foregroundStyle(Color.muted)
                            .multilineTextAlignment(.center)
                            .fixedSize(horizontal: false, vertical: true)
                        if newBest {
                            TagPill(text: tr("New record!"))
                                .padding(.top, 4)
                        }
                    }
                    .rise(0.1)

                    HStack(spacing: 10) {
                        stat("+\(earned)", "XP", "bolt.fill", .brandBlue)
                        if mode != .daily && mode != .review {
                            stat("\(best)", tr("Best"), "trophy.fill", .amber)
                        }
                        stat("\(UserStore.shared.streak)", tr("Day streak"), "flame.fill", .coral)
                    }
                    .rise(0.18)

                    if !missed.isEmpty {
                        VStack(alignment: .leading, spacing: 10) {
                            Text(tr("To review").uppercased())
                                .font(.figtree(12, .bold))
                                .tracking(1.4)
                                .foregroundStyle(Color.muted)
                            ForEach(missed, id: \.self) { word in
                                VStack(alignment: .leading, spacing: 1) {
                                    Text(word.text).font(.figtree(17, .bold))
                                    Text(word.meaning)
                                        .font(.figtree(14))
                                        .foregroundStyle(Color.muted)
                                        .lineLimit(2)
                                }
                                .frame(maxWidth: .infinity, alignment: .leading)
                            }
                            Text(tr("They'll come back in your reviews."))
                                .font(.figtree(13, .medium))
                                .foregroundStyle(Color.brandBlue)
                        }
                        .padding(16)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .card(radius: 20)
                        .rise(0.24)
                    }
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 20)
            }
            .scrollIndicators(.hidden)

            VStack(spacing: 4) {
                if mode == .daily {
                    PrimaryButton(title: "Done") { dismiss() }
                    Text(tr("A new challenge tomorrow."))
                        .font(.figtree(14, .medium))
                        .foregroundStyle(Color.muted)
                        .frame(height: 40)
                } else {
                    PrimaryButton(title: "Play again") { start() }
                    Button {
                        Haptics.tap()
                        dismiss()
                    } label: {
                        Text(tr("Done"))
                            .font(.figtree(16, .semibold))
                            .foregroundStyle(Color.muted)
                            .frame(maxWidth: .infinity)
                            .frame(height: 46)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(PressStyle())
                }
            }
            .padding(.horizontal, 20)
            .padding(.bottom, 8)
        }
    }

    private func stat(_ value: String, _ label: String, _ symbol: String, _ color: Color) -> some View {
        VStack(spacing: 6) {
            IconDisc(symbol: symbol, color: color, size: 30)
            Text(value)
                .font(.figtree(22, .bold))
                .lineLimit(1)
                .minimumScaleFactor(0.6)
            Text(label)
                .font(.figtree(12, .medium))
                .foregroundStyle(Color.muted)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
        }
        .padding(.vertical, 14)
        .frame(maxWidth: .infinity)
        .card(radius: 20)
    }

    private var resultLine: String {
        switch mode {
        case .sprint: return tr("right out of %@, in %@ seconds", "\(asked)", String(format: "%.1f", elapsed))
        case .rush: return "right answers in 60 seconds"
        case .perfection: return "in a row before your first mistake"
        case .shuffle, .daily, .review: return tr("right out of %@", "\(asked)")
        }
    }

    // MARK: Flow

    private func start() {
        // Nothing starts on a locked topic, or without a question to ask.
        guard !locked else { return }
        cached = mode == .daily || mode == .review ? freshSource() : pool
        guard GameView.canPlay(pool: source) else { return }
        asked = 0
        correct = 0
        elapsed = 0
        picked = nil
        earned = 0
        newBest = false
        missed = []
        finished = false
        best = ReviewStore.shared.best(for: mode)
        queue = firstQueue()
        Analytics.track("game_started", [
            "mode": mode.rawValue, "topic": title, "pool": source?.count, "best": best
        ])
        next()
    }

    /// The words in the order they are asked: the challenge and the review keep their own order.
    private func firstQueue() -> [Word] {
        switch mode {
        case .daily, .review: return source ?? []
        default: return ReviewStore.shared.pick(count: 40, from: source)
        }
    }

    private func next() {
        if let limit = questionLimit, asked >= limit {
            finish()
            return
        }
        if queue.isEmpty {
            queue = mode == .daily || mode == .review ? [] : ReviewStore.shared.pick(count: 40, from: source)
        }
        guard !queue.isEmpty else {
            finish()
            return
        }
        let word = queue.removeFirst()
        let made = QuestionFactory.make(mode.kinds.randomElement() ?? .meaning, for: word)
        picked = nil
        askedAt = Date()
        withAnimation(.spring(response: 0.45, dampingFraction: 0.85)) {
            question = made
        }
        if made.kind == .listen {
            Speaker.shared.say(word.text)
        }
    }

    private func choose(_ option: String) {
        guard picked == nil, !finished, let current = question else { return }
        picked = option
        asked += 1
        let right = option == current.answer
        ReviewStore.shared.record(current.word.text, correct: right)
        Analytics.track("game_answer", [
            "mode": mode.rawValue, "kind": String(describing: current.kind), "lemma": current.word.text,
            "correct": right, "ms": Int(Date().timeIntervalSince(askedAt) * 1000), "number": asked,
            "level": current.word.level
        ])
        if right {
            correct += 1
            Haptics.success()
        } else {
            if !missed.contains(current.word) { missed.append(current.word) }
            Haptics.error()
        }
        let pause = mode == .rush ? 0.45 : (right ? 0.8 : 1.4)
        DispatchQueue.main.asyncAfter(deadline: .now() + pause) {
            guard !finished else { return }
            if !right && mode == .perfection {
                finish()
            } else {
                next()
            }
        }
    }

    private func finish() {
        guard !finished else { return }
        Analytics.track("game_finished", [
            "mode": mode.rawValue, "topic": title, "asked": asked, "correct_count": correct,
            "seconds": Int(elapsed), "best": best, "new_best": correct > best
        ])
        newBest = correct > best && best > 0 && mode != .daily && mode != .review
        ReviewStore.shared.saveBest(correct, for: mode)
        // The challenge pays once a day; a second go is only for fun.
        let pays = mode != .daily || !DailyChallenge.doneToday
        earned = pays ? mode.points(correct: correct, asked: asked) : 0
        if mode == .daily { DailyChallenge.markDone() }
        if earned > 0 {
            Progression.shared.add(earned, source: mode.rawValue)
            League.shared.add(earned)
        } else {
            UserStore.shared.markActive()
        }
        Rewards.shared.check()
        best = max(best, correct)
        finished = true
        Haptics.success()
    }
}
