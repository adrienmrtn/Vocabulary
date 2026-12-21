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
    /// The exercises of Practice: one kind of question, ten times.
    case define, rightWord, oddOne, fillGap, sayBetter, wellUsed, trueOrFalse, wellSaid, pair
    /// Famous quotations: who said it, the missing word, true or false.
    case quotes
    /// Three minutes against the clock; the third slip ends it.
    case warmup
    /// The words missed lately, in games, levels and duels.
    case missed

    /// The exercises, in the order of their grid.
    static let exercises: [GameMode] = [.define, .rightWord, .oddOne, .fillGap, .sayBetter,
                                        .wellUsed, .trueOrFalse, .wellSaid, .quotes, .pair]

    /// The exercises the language has the material for: the quotations need
    /// enough of them, with enough different authors, and the expressions a few.
    static var playableExercises: [GameMode] {
        exercises.filter { mode in
            switch mode {
            case .quotes: return QuoteBank.playable
            case .wellSaid: return ExpressionCatalog.all.count >= 4
            default: return Catalog.all.count >= 4
            }
        }
    }

    /// The slips a warm-up forgives before it ends.
    static let warmupSlips = 3

    var id: String { rawValue }

    var title: String {
        switch self {
        case .sprint: return "Sprint"
        case .rush: return "Rush"
        case .perfection: return "Perfection"
        case .shuffle: return "Game shuffle"
        case .daily: return "Challenge of the day"
        case .review: return "Review"
        case .define: return "Define"
        case .rightWord: return "The right word"
        case .oddOne: return "Odd one out"
        case .fillGap: return "Fill the gap"
        case .sayBetter: return "Say it better"
        case .wellUsed: return "Well used?"
        case .trueOrFalse: return "True or false?"
        case .wellSaid: return "Well said?"
        case .pair: return "Pairs"
        case .quotes: return "Quotations"
        case .warmup: return "Warm-up"
        case .missed: return "Your missed words"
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
        case .review, .missed: return "obj_magnifier"
        case .warmup: return "obj_flame"
        case .define, .rightWord, .oddOne, .fillGap, .sayBetter: return "obj_openbook"
        case .wellUsed, .trueOrFalse, .pair: return "obj_idea"
        case .wellSaid: return "obj_bubble"
        case .quotes: return "obj_quill"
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
        case .review, .missed: return Color.plum.opacity(0.1)
        case .warmup: return Color.coral.opacity(0.1)
        default: return Color.blueTint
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
        case .define: return "Pick the right meaning"
        case .rightWord: return "Find the word behind the meaning"
        case .oddOne: return "Three words agree, one doesn't"
        case .fillGap: return "Complete the sentence"
        case .sayBetter: return "Swap a plain word for a finer one"
        case .wellUsed: return "Is the word in its right place?"
        case .trueOrFalse: return "Quick verdicts on meanings"
        case .wellSaid: return "What expressions really mean"
        case .pair: return "Match each word to its meaning"
        case .quotes: return "Who said it, and how does it go?"
        case .warmup: return "Three minutes. The third slip ends it."
        case .missed: return "The words that tripped you up, in games and duels"
        }
    }

    /// The questions a mode asks: on words, and on quotations where there are some.
    var kinds: [LevelKind] {
        let quotes = QuoteBank.playable
        switch self {
        case .sprint: return [.riddle, .gap, .synonym, .guess] + (quotes ? [.quoteAuthor] : [])
        case .rush: return [.trueFalse, .riddle] + (quotes ? [.quoteTrue] : [])
        case .perfection: return [.riddle, .gap, .synonym, .guess] + (quotes ? [.quoteGap, .quoteAuthor] : [])
        case .shuffle: return [.riddle, .gap, .synonym, .trueFalse, .guess, .match]
            + (quotes ? [.quoteGap, .quoteAuthor, .quoteTrue] : [])
        case .daily: return [.guess, .gap, .synonym, .trueFalse, .riddle]
        case .review, .missed, .warmup: return [.riddle, .gap, .synonym, .guess, .trueFalse]
        case .define: return [.guess]
        case .rightWord: return [.riddle]
        case .oddOne: return [.oddOne]
        case .fillGap: return [.gap, .gap] + (quotes ? [.quoteGap] : [])
        case .sayBetter: return [.sayBetter]
        case .wellUsed: return [.wellUsed]
        case .trueOrFalse: return [.trueFalse, .trueFalse] + (quotes ? [.quoteTrue] : [])
        case .wellSaid: return [.idiom]
        case .pair: return [.match]
        case .quotes: return quotes ? [.quoteAuthor, .quoteGap, .quoteTrue] : [.riddle]
        }
    }

    /// The number of questions, for modes that end after a fixed count.
    var questionLimit: Int? {
        switch self {
        case .sprint, .shuffle, .review, .missed: return 10
        case .define, .rightWord, .oddOne, .fillGap, .sayBetter, .wellUsed, .trueOrFalse, .wellSaid, .quotes: return 10
        case .pair: return 5
        case .daily: return DailyChallenge.questions
        case .rush, .perfection, .warmup: return nil
        }
    }

    /// The length in seconds, for modes played against the clock.
    var timeLimit: Double? {
        switch self {
        case .rush: return 60
        case .warmup: return 180
        default: return nil
        }
    }

    /// Modes that go straight on to the next question, the clock running.
    var isFast: Bool {
        self == .rush || self == .warmup
    }

    /// Modes that ask their own list of words, in order, once each.
    var keepsOrder: Bool {
        self == .daily || self == .review || self == .missed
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
        MissedWords.shared.note(lemma, correct: correct)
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
    @State private var question: LevelQuestion?
    @State private var queue: [Word] = []
    @State private var quotes: [QuoteItem] = []
    @State private var idioms: [Idiom] = []
    @State private var asked = 0
    @State private var correct = 0
    @State private var picked: String?
    /// Whether the question on screen was answered right.
    @State private var lastRight = true
    /// The answer in full, shown after every question.
    @State private var revealed = false
    @State private var elapsed: Double = 0
    @State private var finished = false
    @State private var best = 0
    @State private var earned = 0
    /// A life won back by a good review.
    @State private var lifeWon = false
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
        case .missed: return pool ?? MissedWords.shared.words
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
                            EmmaSays(pose: pose, text: bubble(for: question), height: 96)
                                .padding(.top, 10)
                            if revealed {
                                QuizRevealCard(question: question, right: lastRight)
                                    .transition(.asymmetric(insertion: .move(edge: .bottom).combined(with: .opacity),
                                                            removal: .opacity))
                            } else {
                                QuizQuestionView(question: question, picked: picked,
                                                 onChoose: choose, onMatched: matched)
                                    .id(question.id)
                                    .transition(.asymmetric(insertion: .move(edge: .trailing).combined(with: .opacity),
                                                            removal: .move(edge: .leading).combined(with: .opacity)))
                            }
                        }
                        .padding(.horizontal, 20)
                        .padding(.bottom, 30)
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
        }
        .foregroundStyle(Color.ink)
        .animation(.easeInOut(duration: 0.3), value: finished)
        .animation(.spring(response: 0.45, dampingFraction: 0.85), value: revealed)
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
            // The clock stops while the answer is read.
            guard !locked, !finished, question != nil, !revealed, picked == nil else { return }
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
            Text(tr(mode == .review ? "Nothing to review" : (mode == .missed ? "No missed words" : "Nothing here yet")))
                .font(.slab(26))
                .multilineTextAlignment(.center)
            if mode == .missed {
                Text(tr("Every word you miss in a game, a level or a duel waits for you here, until you get it right."))
                    .font(.figtree(16))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
            } else if mode == .review {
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
        VStack(spacing: 6) {
            HStack(spacing: 12) {
                closeButton
                GeometryReader { proxy in
                    ZStack(alignment: .leading) {
                        Capsule().fill(Color.line)
                        Capsule()
                            .fill(mode.timeLimit != nil && progress < 0.25 ? Color.coral : Color.brandBlue)
                            .frame(width: max(proxy.size.width * progress, 12))
                            .animation(.easeInOut(duration: 0.3), value: progress)
                    }
                }
                .frame(height: 14)
                Text(statusText)
                    .font(.figtree(15, .bold))
                    .monospacedDigit()
                    .foregroundStyle(Color.brandBlue)
                    .padding(.horizontal, 10)
                    .frame(height: 30)
                    .background(Capsule().fill(Color.blueTint))
            }
            HStack(spacing: 6) {
                Image(mode.art).resizable().scaledToFit().frame(width: 18, height: 18)
                Text(tr(title ?? mode.title).uppercased(with: Translations.locale))
                    .font(.figtree(12, .bold))
                    .scriptTracking(1.4)
                    .lineLimit(1)
            }
            .foregroundStyle(Color.brandBlue)
        }
    }

    private var statusText: String {
        if mode == .warmup, let limit = mode.timeLimit {
            let left = Int(max(limit - elapsed, 0).rounded(.up))
            let slips = max(GameMode.warmupSlips - (asked - correct), 0)
            return String(format: "%d:%02d", left / 60, left % 60) + " · " + String(repeating: "♥", count: slips)
        }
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

    private var pose: EmmaPose {
        guard picked != nil else { return .think }
        return lastRight ? .cheer : .kind
    }

    private func bubble(for question: LevelQuestion) -> String {
        guard picked != nil else { return question.bubble }
        if lastRight {
            return [tr("Exactly!"), tr("Well done!"), tr("Spot on!")][asked % 3]
        }
        if question.kind == .match {
            return tr("Almost. Here they are, side by side.")
        }
        return tr("The answer was “%@”.", question.answer)
    }

    private var continueButton: some View {
        Button {
            Haptics.tap()
            if !lastRight && mode == .perfection {
                finish()
            } else {
                next()
            }
        } label: {
            Text(tr("Continue"))
                .font(.figtree(18, .semibold))
                .foregroundStyle(.white)
                .frame(maxWidth: .infinity)
                .frame(height: 58)
                .background(Capsule().fill(lastRight ? Color.lagoon : Color.brandBlue))
                .shadow(color: (lastRight ? Color.lagoon : Color.brandBlue).opacity(0.3), radius: 12, y: 6)
                .contentShape(Capsule())
        }
        .buttonStyle(PressStyle())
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
                        Text(tr(title ?? mode.title).uppercased(with: Translations.locale))
                            .font(.figtree(13, .bold))
                            .scriptTracking(1.6)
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
                        if lifeWon {
                            HStack(spacing: 6) {
                                Image("bonus_heart").resizable().scaledToFit().frame(width: 18, height: 18)
                                Text(tr("+1 life for this review"))
                            }
                            .font(.figtree(15, .bold))
                            .padding(.horizontal, 14)
                            .frame(height: 34)
                            .background(Capsule().fill(Color.coral.opacity(0.1)))
                            .padding(.top, 4)
                        }
                    }
                    .rise(0.1)

                    HStack(spacing: 10) {
                        stat("+\(earned)", "XP", "bolt.fill", .brandBlue)
                        if !mode.keepsOrder {
                            stat("\(best)", tr("Best"), "trophy.fill", .amber)
                        }
                        stat("\(UserStore.shared.streak)", tr("Day streak"), "flame.fill", .coral)
                    }
                    .rise(0.18)

                    if !missed.isEmpty {
                        VStack(alignment: .leading, spacing: 10) {
                            Text(tr("To review").uppercased(with: Translations.locale))
                                .font(.figtree(12, .bold))
                                .scriptTracking(1.4)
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
        case .sprint: return tr("right out of %@, in %@ seconds", "\(asked)", elapsed.formatted(.number.precision(.fractionLength(1)).locale(Translations.locale)))
        case .rush: return "right answers in 60 seconds"
        case .perfection: return "in a row before your first mistake"
        case .warmup: return tr("right answers, %@ slips", "\(asked - correct)")
        default: return tr("right out of %@", "\(asked)")
        }
    }

    // MARK: Flow

    private func start() {
        // Nothing starts on a locked topic, or without a question to ask.
        guard !locked else { return }
        cached = mode.keepsOrder ? freshSource() : pool
        guard GameView.canPlay(pool: source) else { return }
        asked = 0
        correct = 0
        elapsed = 0
        picked = nil
        revealed = false
        earned = 0
        newBest = false
        lifeWon = false
        missed = []
        finished = false
        best = ReviewStore.shared.best(for: mode)
        queue = firstQueue()
        // A topic's game stays on its words; the others also ask about quotations.
        quotes = pool == nil ? QuoteBank.all.shuffled() : []
        idioms = pool == nil ? ExpressionCatalog.all.shuffled() : []
        Analytics.track("game_started", [
            "mode": mode.rawValue, "topic": title, "pool": source?.count, "best": best
        ])
        next()
    }

    /// The words in the order they are asked: the challenge and the review keep their own order.
    private func firstQueue() -> [Word] {
        switch mode {
        case .daily, .review, .missed: return source ?? []
        default: return ReviewStore.shared.pick(count: 40, from: source)
        }
    }

    private func next() {
        if let limit = questionLimit, asked >= limit {
            finish()
            return
        }
        if queue.isEmpty {
            queue = mode.keepsOrder ? [] : ReviewStore.shared.pick(count: 40, from: source)
        }
        guard !queue.isEmpty else {
            finish()
            return
        }
        var kind = mode.kinds.randomElement() ?? .riddle
        var made: LevelQuestion?
        if kind.isQuote {
            if let quote = quotes.popLast() {
                made = LevelQuestions.quote(kind, for: quote, choices: 4)
            }
            if made == nil { kind = .riddle }
        } else if kind == .idiom {
            if let idiom = idioms.popLast() {
                made = DrillQuestions.idiom(idiom)
            }
            if made == nil { kind = .riddle }
        }
        if made == nil {
            let word = queue.removeFirst()
            made = LevelQuestions.make(kind, for: word, choices: 4)
        }
        guard let ready = made else { return }
        picked = nil
        revealed = false
        askedAt = Date()
        withAnimation(.spring(response: 0.45, dampingFraction: 0.85)) {
            question = ready
        }
        if ready.kind == .listen, let word = ready.word {
            Speaker.shared.say(word.text)
        }
    }

    private func choose(_ option: String) {
        guard picked == nil, !finished, let current = question else { return }
        picked = option
        record(option == current.answer, current)
    }

    private func matched(_ clean: Bool) {
        guard picked == nil, !finished, let current = question else { return }
        picked = clean ? current.answer : "-"
        record(clean, current)
    }

    private func record(_ right: Bool, _ current: LevelQuestion) {
        asked += 1
        lastRight = right
        let words = current.pairs.isEmpty ? (current.word.map { [$0] } ?? []) : current.pairs
        for word in words {
            ReviewStore.shared.record(word.text, correct: right)
        }
        Analytics.track("game_answer", [
            "mode": mode.rawValue, "kind": current.kind.rawValue, "lemma": current.subject,
            "correct": right, "ms": Int(Date().timeIntervalSince(askedAt) * 1000), "number": asked,
            "level": current.word?.level
        ])
        if right {
            correct += 1
            Haptics.success()
        } else {
            for word in words where !missed.contains(word) { missed.append(word) }
            Haptics.error()
        }
        // A moment to see the answer, then the answer in full; in Rush, only the
        // answer marked, so the minute goes on.
        if mode == .warmup, asked - correct >= GameMode.warmupSlips {
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.1) { finish() }
        } else if mode.isFast {
            DispatchQueue.main.asyncAfter(deadline: .now() + (right ? 0.45 : 1.1)) {
                guard !finished else { return }
                next()
            }
        } else {
            DispatchQueue.main.asyncAfter(deadline: .now() + (right ? 0.5 : 0.8)) {
                guard !finished, picked != nil else { return }
                revealed = true
            }
        }
    }

    private func finish() {
        guard !finished else { return }
        Analytics.track("game_finished", [
            "mode": mode.rawValue, "topic": title, "asked": asked, "correct_count": correct,
            "seconds": Int(elapsed), "best": best, "new_best": correct > best
        ])
        newBest = correct > best && best > 0 && !mode.keepsOrder
        ReviewStore.shared.saveBest(correct, for: mode)
        // The challenge pays once a day; a second go is only for fun.
        let pays = mode != .daily || !DailyChallenge.doneToday
        earned = pays ? mode.points(correct: correct, asked: asked) : 0
        if mode == .daily { DailyChallenge.markDone() }
        // A review well done gives a life back.
        if mode == .review, asked >= 3, Double(correct) / Double(asked) >= 0.6,
           Lives.shared.count < Lives.capacity, !Lives.shared.unlimited {
            Lives.shared.gain(1, source: "review")
            lifeWon = true
        }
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
