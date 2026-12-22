import SwiftUI
import Foundation

// The daily habit: points (XP) for what the member really does, a goal for the
// day, a streak that one missed day does not break, a challenge a day and the
// words to review. Everything is computed from what the app already records.

// MARK: - Points and the daily goal

final class Progression: ObservableObject {
    static let shared = Progression()

    /// The goals a member can pick, in points a day.
    static let goals: [(points: Int, name: String, detail: String)] = [
        (30, "Relaxed", "About 3 minutes a day"),
        (50, "Regular", "About 5 minutes a day"),
        (100, "Serious", "About 10 minutes a day"),
        (150, "Intense", "15 minutes or more a day")
    ]

    /// Points for one word or lesson read.
    static let perWordRead = 10

    private enum Key {
        static let ledger = "xpLedger"
        static let goal = "xpDailyGoal"
        static let goalDays = "xpGoalDays"
    }

    /// Points earned by levels, games, challenges and reviews, by day ("yyyy-MM-dd").
    @Published private(set) var ledger: [String: Int]
    @Published private(set) var goal: Int
    /// The days the goal was reached.
    @Published private(set) var goalDays: [String]

    private init() {
        let defaults = UserDefaults.standard
        ledger = defaults.dictionary(forKey: Key.ledger) as? [String: Int] ?? [:]
        let saved = defaults.integer(forKey: Key.goal)
        goal = saved > 0 ? saved : 50
        goalDays = defaults.stringArray(forKey: Key.goalDays) ?? []
    }

    private var today: String { UserStore.dayString(Date()) }

    /// Adds points earned now, and notes the goal when it is reached.
    func add(_ points: Int, source: String) {
        guard points > 0 else { return }
        let before = todayPoints
        ledger[today, default: 0] += points
        UserDefaults.standard.set(ledger, forKey: Key.ledger)
        Analytics.track("xp_earned", ["points": points, "source": source, "today": todayPoints, "goal": goal])
        if before < goal && todayPoints >= goal {
            Analytics.track("daily_goal_reached", ["goal": goal])
        }
        noteGoal()
        UserStore.shared.markActive()
    }

    func setGoal(_ points: Int) {
        goal = points
        UserDefaults.standard.set(points, forKey: Key.goal)
        Analytics.track("daily_goal_set", ["goal": points])
        noteGoal()
    }

    /// Words and lessons read on a day, from the history.
    private func wordsRead(on date: Date) -> Int {
        let parser = ISO8601DateFormatter()
        let calendar = Calendar.current
        return UserStore.shared.state.history.reduce(0) { count, entry in
            guard let seen = parser.date(from: entry.seenAt), calendar.isDate(seen, inSameDayAs: date) else { return count }
            return count + 1
        }
    }

    var todayPoints: Int {
        (ledger[today] ?? 0) + wordsRead(on: Date()) * Self.perWordRead
    }

    var todayFraction: Double {
        min(Double(todayPoints) / Double(max(goal, 1)), 1)
    }

    var goalReachedToday: Bool { todayPoints >= goal }

    /// Every point ever earned: the ledger and every word read.
    var totalPoints: Int {
        ledger.values.reduce(0, +) + UserStore.shared.state.history.count * Self.perWordRead
    }

    /// Keeps today among the goal days once the goal is reached.
    func noteGoal() {
        guard goalReachedToday, !goalDays.contains(today) else { return }
        goalDays.append(today)
        UserDefaults.standard.set(goalDays, forKey: Key.goalDays)
        Rewards.shared.check()
    }

    /// Back to nothing, when the member's data is erased.
    func reset() {
        ledger = [:]
        goalDays = []
        UserDefaults.standard.removeObject(forKey: Key.ledger)
        UserDefaults.standard.removeObject(forKey: Key.goalDays)
    }

    // MARK: Ranks

    struct Rank {
        let name: String
        let floor: Int
        let art: String
    }

    /// What the points mean: a title that grows with what was read and
    /// played, each with its shield, from I to V.
    static let ranks: [Rank] = [
        Rank(name: "Novice", floor: 0, art: "rank_1"),
        Rank(name: "Reader", floor: 200, art: "rank_2"),
        Rank(name: "Lettered", floor: 1500, art: "rank_3"),
        Rank(name: "Scholar", floor: 3500, art: "rank_4"),
        Rank(name: "Academician", floor: 10000, art: "rank_5")
    ]

    var rank: Rank {
        let total = totalPoints
        return Self.ranks.last { $0.floor <= total } ?? Self.ranks[0]
    }

    var nextRank: Rank? {
        let total = totalPoints
        return Self.ranks.first { $0.floor > total }
    }

    /// From 0 to 1, the way from the current title to the next one.
    var rankFraction: Double {
        guard let next = nextRank else { return 1 }
        let floor = rank.floor
        return min(max(Double(totalPoints - floor) / Double(next.floor - floor), 0), 1)
    }
}

// MARK: - Streak freeze

/// A missed day does not have to break the streak: a freeze covers it. One is
/// given at the start, one more for every seven days in a row, two at most.
enum StreakFreeze {
    static let most = 2

    private enum Key {
        static let count = "freezeCount"
        static let started = "freezeStarted"
        static let days = "freezeDays"
        static let rewarded = "freezeRewardedStreak"
    }

    /// Back to the one freeze of a new member, when the member's data is erased.
    static func reset() {
        for key in [Key.count, Key.started, Key.days, Key.rewarded] { UserDefaults.standard.removeObject(forKey: key) }
    }

    static var available: Int {
        let defaults = UserDefaults.standard
        if !defaults.bool(forKey: Key.started) {
            defaults.set(true, forKey: Key.started)
            defaults.set(1, forKey: Key.count)
        }
        return defaults.integer(forKey: Key.count)
    }

    private static var frozen: Set<String> {
        Set(UserDefaults.standard.stringArray(forKey: Key.days) ?? [])
    }

    /// Whether a freeze kept this day ("yyyy-MM-dd") in the streak.
    static func isFrozen(_ day: String) -> Bool {
        frozen.contains(day)
    }

    /// Covers the days missed since the last active one, when there are enough
    /// freezes. Cheap and idempotent: the streak runs it before counting.
    static func cover() {
        let store = UserStore.shared
        let calendar = Calendar.current
        let active = Set(store.state.activityDays)
        let covered = frozen
        var missed: [String] = []
        var day = calendar.date(byAdding: .day, value: -1, to: Date()) ?? Date()
        for _ in 0..<(most + 1) {
            let key = UserStore.dayString(day)
            if active.contains(key) || covered.contains(key) { break }
            missed.append(key)
            guard let previous = calendar.date(byAdding: .day, value: -1, to: day) else { break }
            day = previous
        }
        let lastKey = UserStore.dayString(day)
        let hadStreak = active.contains(lastKey) || covered.contains(lastKey)
        let stock = available
        guard !missed.isEmpty, hadStreak, missed.count <= stock else { return }
        var days = covered
        days.formUnion(missed)
        UserDefaults.standard.set(Array(Array(days).sorted().suffix(60)), forKey: Key.days)
        UserDefaults.standard.set(stock - missed.count, forKey: Key.count)
        Analytics.track("streak_freeze_used", ["days": missed.count])
    }

    /// Called when the Practice or Stats tab comes up: covers missed days and
    /// gives a new freeze for each week of streak.
    static func refresh() {
        cover()
        let streak = UserStore.shared.streak
        var stock = available
        let rewarded = UserDefaults.standard.integer(forKey: Key.rewarded)
        if streak / 7 * 7 < rewarded {
            UserDefaults.standard.set(streak / 7 * 7, forKey: Key.rewarded)
        } else if streak >= 7, streak / 7 * 7 > rewarded {
            stock = min(most, stock + 1)
            UserDefaults.standard.set(streak / 7 * 7, forKey: Key.rewarded)
            UserDefaults.standard.set(stock, forKey: Key.count)
            Analytics.track("streak_freeze_earned", ["streak": streak])
        }
    }
}

// MARK: - The challenge of the day

enum DailyChallenge {
    static let questions = 5

    private static var key: String { "dailyChallengeDone_\(Translations.language.rawValue)" }
    private static var daysKey: String { "dailyChallengeDays_\(Translations.language.rawValue)" }

    static var doneToday: Bool {
        UserDefaults.standard.string(forKey: key) == UserStore.dayString(Date())
    }

    /// The days the challenge was taken, for the medal.
    static var days: Int {
        UserDefaults.standard.stringArray(forKey: daysKey)?.count ?? 0
    }

    /// Forgets the days it was taken, in every language, when the member's data is erased.
    static func reset() {
        for language in AppLanguage.allCases {
            UserDefaults.standard.removeObject(forKey: "dailyChallengeDone_\(language.rawValue)")
            UserDefaults.standard.removeObject(forKey: "dailyChallengeDays_\(language.rawValue)")
        }
    }

    static func markDone() {
        let today = UserStore.dayString(Date())
        UserDefaults.standard.set(today, forKey: key)
        var days = UserDefaults.standard.stringArray(forKey: daysKey) ?? []
        if !days.contains(today) { days.append(today) }
        UserDefaults.standard.set(days, forKey: daysKey)
    }

    /// Five words, the same for everyone learning this language today: rarer
    /// words first, so the challenge is worth taking.
    static var words: [Word] {
        let all = Catalog.all.sorted { $0.text < $1.text }
        guard !all.isEmpty else { return [] }
        let hard = all.filter { $0.level >= 2 }
        let pool = hard.count >= questions * 4 ? hard : all
        let day = UserStore.dayString(Date())
        // A stable hash of the word and the day: the same five all day, new ones tomorrow.
        func stir(_ text: String) -> UInt64 {
            var x = (day + "|" + text).unicodeScalars.reduce(UInt64(5381)) { ($0 &* 33) &+ UInt64($1.value) }
            // splitmix64's finish, so that one day's order says nothing of the next.
            x = (x ^ (x >> 30)) &* 0xBF58476D1CE4E5B9
            x = (x ^ (x >> 27)) &* 0x94D049BB133111EB
            return x ^ (x >> 31)
        }
        return Array(pool.sorted { stir($0.text) < stir($1.text) }.prefix(questions))
    }
}

// MARK: - Words to review

extension ReviewStore {
    /// Days to wait before a word comes back, by its box.
    private static let intervals = [0, 1, 3, 7, 14, 30]

    /// The words due for review today, the weakest first: words missed, words
    /// read in lessons and not tested yet, saved and favourite words, each
    /// coming back after a longer pause every time it is remembered.
    func due() -> [Word] {
        let store = UserStore.shared
        let boxes = allBoxes
        let dates = reviewDates
        let calendar = Calendar.current
        let parser = ISO8601DateFormatter()
        let today = calendar.startOfDay(for: Date())

        var read: [String: Date] = [:]
        for entry in store.state.history {
            if let date = parser.date(from: entry.seenAt) { read[entry.lemma] = date }
        }
        var candidates = Set(boxes.keys)
        candidates.formUnion(read.keys)
        candidates.formUnion(store.state.favorites)
        candidates.formUnion(store.state.collections.flatMap(\.words))

        var due: [(word: Word, box: Int)] = []
        for lemma in candidates {
            guard let word = Catalog.word(for: lemma) else { continue }
            let box = boxes[lemma]
            if box == 5 { continue }
            let last: Date? = dates[lemma].flatMap { UserStore.date(from: $0) } ?? read[lemma]
            let wait = box.map { Self.intervals[min(max($0, 0), 5)] } ?? 1
            if let last {
                let days = calendar.dateComponents([.day], from: calendar.startOfDay(for: last), to: today).day ?? 0
                if days < wait { continue }
            }
            due.append((word, box ?? 1))
        }
        return due.sorted { $0.box < $1.box }.map(\.word)
    }

    /// Words remembered well enough to wait a week or more.
    var anchored: Int {
        allBoxes.values.filter { $0 >= 3 }.count
    }
}

extension UserStore {
    /// "yyyy-MM-dd" back to a date.
    static func date(from day: String) -> Date? {
        let formatter = DateFormatter()
        formatter.calendar = Calendar(identifier: .gregorian)
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd"
        return formatter.date(from: day)
    }
}

// MARK: - Pieces of the Practice tab

/// A ring that fills with the day's points.
struct GoalRing: View {
    let fraction: Double
    var size: CGFloat = 92
    var line: CGFloat = 11
    var color: Color = .brandBlue

    var body: some View {
        ZStack {
            Circle().stroke(color.opacity(0.15), lineWidth: line)
            Circle()
                .trim(from: 0, to: max(fraction, 0.001))
                .stroke(color, style: StrokeStyle(lineWidth: line, lineCap: .round))
                .rotationEffect(.degrees(-90))
                .animation(.spring(response: 0.8, dampingFraction: 0.8), value: fraction)
        }
        .frame(width: size, height: size)
    }
}

/// Today at a glance: the goal ring, the streak and its freezes, the week.
struct TodayCard: View {
    @ObservedObject private var progression = Progression.shared
    @ObservedObject private var store = UserStore.shared
    @State private var pickingGoal = false

    var body: some View {
        let points = progression.todayPoints
        let done = progression.goalReachedToday
        VStack(alignment: .leading, spacing: 16) {
            HStack(spacing: 16) {
                Button {
                    Haptics.tap()
                    pickingGoal = true
                } label: {
                    ZStack {
                        GoalRing(fraction: progression.todayFraction, color: done ? .lagoon : .brandBlue)
                        if done {
                            Image(systemName: "checkmark")
                                .font(.system(size: 30, weight: .heavy))
                                .foregroundStyle(Color.lagoon)
                                .transition(.scale.combined(with: .opacity))
                        } else {
                            VStack(spacing: -2) {
                                Text("\(points)")
                                    .font(.figtree(24, .bold))
                                    .contentTransition(.numericText())
                                Text("/ \(progression.goal) XP")
                                    .font(.figtree(11, .semibold))
                                    .foregroundStyle(Color.muted)
                            }
                        }
                    }
                }
                .buttonStyle(PressStyle())
                .accessibilityLabel(tr("%@ of %@ points today", "\(points)", "\(progression.goal)"))

                VStack(alignment: .leading, spacing: 4) {
                    Text(tr("Daily goal").uppercased(with: Translations.locale))
                        .font(.figtree(12, .bold))
                        .scriptTracking(1.2)
                        .foregroundStyle(Color.brandBlue)
                    Text(tr(done ? "Goal reached, bravo!" : (points == 0 ? "Let's start the day" : "Keep going!")))
                        .font(.slab(21))
                        .fixedSize(horizontal: false, vertical: true)
                    Text(done ? tr("Everything you do now is a bonus.")
                         : tr("%@ XP to go. A lesson is worth 10.", "\(max(progression.goal - points, 0))"))
                        .font(.figtree(14))
                        .foregroundStyle(Color.muted)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 0)
            }

            HStack(spacing: 10) {
                pill(image: "bonus_flame", value: "\(store.streak)", label: tr("Day streak"), tint: Color.coral)
                pill(image: "bonus_freeze", value: "\(StreakFreeze.available)", label: tr("Freezes"), tint: Color.sky)
                pill(image: Progression.shared.rank.art, value: tr(progression.rank.name), label: tr("Rank"),
                     tint: Color.brandBlue)
            }

            WeekRow(items: store.week)
        }
        .padding(18)
        .background(RoundedRectangle(cornerRadius: 26, style: .continuous).fill(Color.white))
        .overlay(RoundedRectangle(cornerRadius: 26, style: .continuous).strokeBorder(Color.line, lineWidth: 1.5))
        .shadow(color: Color.blueDark.opacity(0.08), radius: 16, y: 8)
        .sheet(isPresented: $pickingGoal) {
            GoalPicker()
                .presentationDetents([.medium])
                .presentationDragIndicator(.visible)
        }
    }

    private func pill(image: String? = nil, symbol: String? = nil, value: String, label: String, tint: Color) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            HStack(spacing: 6) {
                if let image {
                    Image(image).resizable().scaledToFit().frame(width: 22, height: 22)
                } else if let symbol {
                    Image(systemName: symbol)
                        .font(.system(size: 15, weight: .bold))
                        .foregroundStyle(tint)
                        .frame(width: 22, height: 22)
                }
                Text(value)
                    .font(.figtree(16, .bold))
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
            }
            Text(label)
                .font(.figtree(12, .medium))
                .foregroundStyle(Color.muted)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 9)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(tint.opacity(0.08)))
        .accessibilityElement(children: .combine)
    }
}

/// The goal of the day, chosen from four.
struct GoalPicker: View {
    @ObservedObject private var progression = Progression.shared
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 12) {
                Image("mascot_think").resizable().scaledToFit().frame(width: 64, height: 64)
                VStack(alignment: .leading, spacing: 2) {
                    Text(tr("Your daily goal"))
                        .font(.slab(24))
                    Text(tr("A little every day beats a lot once in a while."))
                        .font(.figtree(14))
                        .foregroundStyle(Color.muted)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .padding(.bottom, 4)
            ForEach(Progression.goals, id: \.points) { goal in
                Button {
                    Haptics.select()
                    progression.setGoal(goal.points)
                    dismiss()
                } label: {
                    ChoicePill(text: tr(goal.name) + " · \(goal.points) XP", hint: tr(goal.detail),
                               fill: progression.goal == goal.points ? Color.blueTint : Color.mist,
                               stroke: progression.goal == goal.points ? Color.brandBlue : .clear) {
                        ChoiceMark(on: progression.goal == goal.points)
                    }
                }
                .buttonStyle(PressStyle())
            }
            Spacer(minLength: 0)
        }
        .padding(20)
        .padding(.top, 8)
        .foregroundStyle(Color.ink)
    }
}

/// A big card of the Practice tab: a drawing, a title, a line and a button.
struct PracticeFeatureCard: View {
    let kicker: String
    let title: String
    let detail: String
    let art: String
    let cta: String
    var tint: Color = .brandBlue
    var ground: Color = .blueTint
    var done: Bool = false

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            VStack(alignment: .leading, spacing: 6) {
                Text(kicker.uppercased(with: Translations.locale))
                    .font(.figtree(12, .bold))
                    .scriptTracking(1.2)
                    .foregroundStyle(tint)
                Text(title)
                    .font(.slab(22))
                    .foregroundStyle(Color.ink)
                    .multilineTextAlignment(.leading)
                    .fixedSize(horizontal: false, vertical: true)
                Text(detail)
                    .font(.figtree(14))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.leading)
                    .fixedSize(horizontal: false, vertical: true)
                HStack(spacing: 6) {
                    if done {
                        Image(systemName: "checkmark.circle.fill")
                    }
                    Text(cta)
                }
                .font(.figtree(15, .bold))
                .foregroundStyle(done ? Color.lagoon : .white)
                .padding(.horizontal, 16)
                .frame(height: 38)
                .background(Capsule().fill(done ? Color.white : tint))
                .padding(.top, 6)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            Image(art)
                .resizable()
                .scaledToFit()
                .frame(width: 96, height: 96)
                .accessibilityHidden(true)
        }
        .padding(18)
        .background(RoundedRectangle(cornerRadius: 24, style: .continuous).fill(ground))
        .contentShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
    }
}

/// A game on the Practice tab: its drawing, its name, its rule and the best score.
struct GameTile: View {
    let mode: GameMode

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            ZStack {
                RoundedRectangle(cornerRadius: 18, style: .continuous).fill(mode.ground)
                Image(mode.art)
                    .resizable()
                    .scaledToFit()
                    .padding(12)
            }
            .frame(height: 92)
            Text(tr(mode.title))
                .font(.figtree(17, .bold))
                .foregroundStyle(Color.ink)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
            Text(tr(mode.rule))
                .font(.figtree(13))
                .foregroundStyle(Color.muted)
                .multilineTextAlignment(.leading)
                .lineLimit(2, reservesSpace: true)
            let best = ReviewStore.shared.best(for: mode)
            HStack(spacing: 4) {
                Image(systemName: "trophy.fill").font(.system(size: 11, weight: .bold))
                Text(best > 0 ? tr("Best: %@", "\(best)") : tr("Not played yet"))
            }
            .font(.figtree(12, .semibold))
            .foregroundStyle(best > 0 ? Color.amber : Color.muted)
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 22, style: .continuous).fill(Color.white))
        .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(Color.line, lineWidth: 1.5))
        .contentShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
    }
}
