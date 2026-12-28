import SwiftUI

/// A weekly league played against simulated readers. Points come from what the
/// member really does (words read, stories finished, quizzes passed, days
/// active); the other readers' scores grow through the week along their own
/// curves. At the end of the week the top five climb a tier, the last five go
/// down one.
final class League: ObservableObject {
    static let shared = League()

    struct Tier {
        let name: String
        let symbol: String
        let color: Color
        /// The tier's drawing, shown where there is room for it.
        let art: String
    }

    struct Reader: Identifiable {
        let id: String
        let name: String
        let points: Int
        let streak: Int
        let isMe: Bool
        let hue: Int
    }

    struct Outcome: Identifiable {
        let id = UUID()
        let rank: Int
        let fromTier: Int
        let toTier: Int
    }

    static let tiers: [Tier] = [
        Tier(name: "Quill", symbol: "pencil", color: Color(hex: 0x4FA3D9), art: "iso_tier_quill"),
        Tier(name: "Inkwell", symbol: "drop.fill", color: Color(hex: 0x2BB3A3), art: "iso_tier_inkwell"),
        Tier(name: "Lamp", symbol: "lamp.desk.fill", color: Color(hex: 0xF5A623), art: "iso_tier_lamp"),
        Tier(name: "Laurel", symbol: "laurel.leading", color: Color(hex: 0xF04E37), art: "iso_tier_laurel"),
        Tier(name: "Silver Laurel", symbol: "rosette", color: Color(hex: 0x7B3F98), art: "iso_tier_silverlaurel"),
        Tier(name: "Pantheon", symbol: "crown.fill", color: Color.brandBlue, art: "iso_tier_pantheon")
    ]

    static let size = 20
    static let movers = 5

    @Published private(set) var tier: Int
    @Published var outcome: Outcome?
    @Published private(set) var tick = 0

    private let defaults = UserDefaults.standard
    private enum Key {
        static let tier = "leagueTier"
        static let week = "leagueWeek"
        static let ledger = "leagueLedger"
        static let snapshot = "leagueSnapshot"
        static let promoted = "leaguePromotedOnce"
    }

    private init() {
        tier = min(max(UserDefaults.standard.integer(forKey: Key.tier), 0), Self.tiers.count - 1)
    }

    // MARK: Weeks

    private var calendar: Calendar {
        var calendar = Calendar(identifier: .iso8601)
        calendar.timeZone = .current
        return calendar
    }

    func weekKey(_ date: Date = Date()) -> String {
        let parts = calendar.dateComponents([.yearForWeekOfYear, .weekOfYear], from: date)
        return "\(parts.yearForWeekOfYear ?? 0)-\(parts.weekOfYear ?? 0)"
    }

    var weekStart: Date {
        calendar.dateInterval(of: .weekOfYear, for: Date())?.start ?? Date()
    }

    var weekEnd: Date {
        calendar.dateInterval(of: .weekOfYear, for: Date())?.end ?? Date()
    }

    /// From 0 when the week starts to 1 when it ends.
    var progress: Double {
        let total = weekEnd.timeIntervalSince(weekStart)
        guard total > 0 else { return 0 }
        return min(max(Date().timeIntervalSince(weekStart) / total, 0), 1)
    }

    var daysLeft: Int {
        max(0, Int(ceil(weekEnd.timeIntervalSince(Date()) / 86_400)))
    }

    // MARK: Points

    /// Points added by events that leave no trace elsewhere, per week.
    private var ledger: [String: Int] {
        get { defaults.dictionary(forKey: Key.ledger) as? [String: Int] ?? [:] }
        set { defaults.set(newValue, forKey: Key.ledger) }
    }

    func add(_ points: Int) {
        var copy = ledger
        copy[weekKey(), default: 0] += points
        // Only the last few weeks are worth keeping.
        if copy.count > 8 {
            for key in copy.keys.sorted().dropLast(8) { copy.removeValue(forKey: key) }
        }
        ledger = copy
        refresh()
    }

    /// This week's points: ten per word read, twenty per active day, and what
    /// the ledger holds for stories and quizzes.
    var myPoints: Int {
        let store = UserStore.shared
        let start = weekStart
        let formatter = ISO8601DateFormatter()
        let words = store.state.history.filter { entry in
            guard let date = formatter.date(from: entry.seenAt) else { return false }
            return date >= start
        }.count
        let days = store.state.activityDays.filter { day in
            guard let date = UserStore.dayFormatterDate(day) else { return false }
            return date >= calendar.startOfDay(for: start)
        }.count
        return words * 10 + days * 20 + (ledger[weekKey()] ?? 0)
    }

    // MARK: The other readers

    private static let firstNames = [
        "Camille", "Hugo", "Léa", "Noah", "Inès", "Sacha", "Clara", "Elias", "Maya", "Louis",
        "Sofia", "Jonas", "Amira", "Théo", "Nora", "Adam", "Lina", "Gabriel", "Zoé", "Yanis",
        "Emma", "Oscar", "Alma", "Victor", "Iris", "Malik", "Rose", "Anton", "Jade", "Milan",
        "Eva", "Samuel", "Lucia", "Felix", "Hana", "Arthur", "Nina", "Leo", "Mila", "Tom",
        "Sara", "Ilyes", "Julia", "Max", "Aya", "Paul", "Elena", "Rayan", "Chloé", "Enzo"
    ]
    private static let initials = Array("ABCDEFGHJKLMNPRSTVW").map(String.init)

    /// A small deterministic random generator, so the same week always shows the
    /// same readers.
    private struct Seeded {
        var state: UInt64
        mutating func next() -> Double {
            state = state &* 6364136223846793005 &+ 1442695040888963407
            return Double((state >> 33) & 0x7FFFFFFF) / Double(0x7FFFFFFF)
        }
    }

    private func seed(_ text: String) -> UInt64 {
        text.unicodeScalars.reduce(UInt64(1469598103934665603)) { ($0 ^ UInt64($1.value)) &* 1099511628211 }
    }

    /// The nineteen other readers of this tier this week, with their final score
    /// and the shape of their week.
    private func rivals(week: String, tier: Int) -> [(name: String, total: Double, pace: Double, streak: Int, hue: Int)] {
        var random = Seeded(state: seed("\(week)#\(tier)"))
        let base = 260.0 + 230.0 * Double(tier)
        var used = Set<String>()
        return (0..<(Self.size - 1)).map { index in
            var name: String
            repeat {
                let first = Self.firstNames[Int(random.next() * Double(Self.firstNames.count)) % Self.firstNames.count]
                let initial = Self.initials[Int(random.next() * Double(Self.initials.count)) % Self.initials.count]
                name = "\(first) \(initial)."
            } while used.contains(name)
            used.insert(name)
            // A few very keen readers, many steady ones, some who fade.
            let keen = pow(random.next(), 1.6)
            let total = base * (0.25 + 2.1 * keen)
            let pace = 0.6 + random.next() * 0.9
            let streak = 1 + Int(random.next() * Double(3 + tier * 6))
            return (name, total, pace, streak, index % 6)
        }
    }

    /// The standings now, best first.
    var standings: [Reader] {
        _ = tick
        let week = weekKey()
        let t = progress
        // A slight wobble through the day, so the table moves while one watches.
        let hour = Double(Calendar.current.component(.hour, from: Date()))
        let others = rivals(week: week, tier: tier).enumerated().map { index, rival -> Reader in
            let wobble = 1 + 0.04 * sin(hour * 0.9 + Double(index))
            let points = Int((rival.total * pow(t, rival.pace) * wobble).rounded())
            return Reader(id: "r\(index)", name: rival.name, points: max(0, points),
                          streak: rival.streak, isMe: false, hue: rival.hue)
        }
        let name = UserStore.shared.state.displayName.isEmpty ? tr("You") : UserStore.shared.state.displayName
        let me = Reader(id: "me", name: name, points: myPoints, streak: UserStore.shared.streak,
                        isMe: true, hue: 0)
        return (others + [me]).sorted { $0.points != $1.points ? $0.points > $1.points : $0.isMe }
    }

    var myRank: Int {
        (standings.firstIndex { $0.isMe } ?? 0) + 1
    }

    // MARK: The end of the week

    /// Called when the app comes to the front: keeps this week's score and, on a
    /// new week, settles the one that ended.
    func refresh() {
        let now = weekKey()
        let last = defaults.string(forKey: Key.week)
        if let last, last != now {
            settle(week: last)
        }
        defaults.set(now, forKey: Key.week)
        defaults.set(myPoints, forKey: Key.snapshot)
        tick += 1
    }

    private func settle(week: String) {
        let mine = defaults.integer(forKey: Key.snapshot)
        let finals = rivals(week: week, tier: tier).map { Int($0.total.rounded()) }
        let rank = finals.filter { $0 > mine }.count + 1
        let from = tier
        var to = tier
        if rank <= Self.movers, mine > 0 {
            to = min(tier + 1, Self.tiers.count - 1)
        } else if rank > Self.size - Self.movers {
            to = max(tier - 1, 0)
        }
        tier = to
        defaults.set(to, forKey: Key.tier)
        if to > from { defaults.set(true, forKey: Key.promoted) }
        // Only worth telling when something happened.
        if mine > 0 {
            outcome = Outcome(rank: rank, fromTier: from, toTier: to)
            Analytics.track("league_settled", ["rank": rank, "from": from, "to": to, "points": mine])
        }
        Rewards.shared.check()
    }

    /// Back to the first tier and no points, when the member's data is erased.
    func reset() {
        tier = 0
        outcome = nil
        for key in [Key.tier, Key.week, Key.ledger, Key.snapshot, Key.promoted] { defaults.removeObject(forKey: key) }
        tick += 1
    }

    var promotedOnce: Bool {
        defaults.bool(forKey: Key.promoted)
    }
}

extension UserStore {
    static func dayFormatterDate(_ day: String) -> Date? {
        let formatter = DateFormatter()
        formatter.calendar = Calendar(identifier: .gregorian)
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd"
        return formatter.date(from: day)
    }
}

// MARK: - Views

/// A reader's round initial.
struct ReaderBadge: View {
    let reader: League.Reader
    var size: CGFloat = 40

    private static let hues: [Color] = [Color(hex: 0x4FA3D9), Color(hex: 0xF04E37), Color(hex: 0x2BB3A3), Color(hex: 0xF5A623), Color(hex: 0x7B3F98), Color(hex: 0x3C8D5A)]

    var body: some View {
        ZStack {
            Circle().fill(reader.isMe ? Color.brandBlue : Self.hues[reader.hue % Self.hues.count])
            Text(String(reader.name.prefix(1)).uppercased(with: Translations.locale))
                .font(.serif(size * 0.45))
                .foregroundStyle(.white)
        }
        .frame(width: size, height: size)
        .overlay(Circle().stroke(Color.white, lineWidth: 2))
    }
}

/// The league as it appears on the Stats tab: tier, rank, points, and the way in.
struct LeagueCard: View {
    @ObservedObject private var league = League.shared
    @State private var float = false

    var body: some View {
        let tier = League.tiers[league.tier]
        let standings = league.standings
        let rank = (standings.firstIndex { $0.isMe } ?? 0) + 1
        let me = standings.first { $0.isMe }
        NavigationLink {
            LeagueView()
        } label: {
            VStack(alignment: .leading, spacing: 14) {
                HStack(alignment: .center, spacing: 14) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(tr("Tier %@ of %@", "\(league.tier + 1)", "\(League.tiers.count)").uppercased(with: Translations.locale))
                            .font(.system(size: 12, weight: .bold))
                            .scriptTracking(1.4)
                            .foregroundStyle(tier.color)
                        Text(tr(tier.name))
                            .font(.serif(30))
                            .lineLimit(1)
                            .minimumScaleFactor(0.7)
                        Text(tr("%@ days left", "\(league.daysLeft)"))
                            .font(.system(size: 14))
                            .foregroundStyle(Color.muted)
                    }
                    Spacer(minLength: 8)
                    TierEmblem(tier: tier, size: 84)
                        .offset(y: float ? -4 : 4)
                        // Scoped to the emblem: an endless animation started with
                        // withAnimation would carry the scroll view's own layout with it.
                        .animation(.easeInOut(duration: 2.4).repeatForever(autoreverses: true), value: float)
                        .accessibilityHidden(true)
                }
                HStack(spacing: 0) {
                    stat("#\(rank)", tr("your rank"))
                    stat("\(me?.points ?? 0)", tr("points"))
                    stat("\(League.tiers.count - league.tier - 1)", tr("tiers to go"))
                }
                TierLadder(current: league.tier, compact: true)
            }
            .foregroundStyle(Color.ink)
            .padding(16)
            .card(radius: 22)
            .contentShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
        }
        .buttonStyle(PressStyle())
        .onAppear {
            league.refresh()
            float = true
        }
    }

    private func stat(_ value: String, _ label: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(value)
                .font(.serif(24))
                .contentTransition(.numericText())
            Text(label)
                .font(.system(size: 13))
                .foregroundStyle(Color.muted)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// The six tiers as a rising staircase of emblems; the member's tier is lit.
struct TierLadder: View {
    let current: Int
    var compact = false

    var body: some View {
        HStack(alignment: .bottom, spacing: compact ? 6 : 8) {
            ForEach(League.tiers.indices, id: \.self) { index in
                let reached = index <= current
                VStack(spacing: 4) {
                    TierEmblem(tier: League.tiers[index], size: compact ? 26 : 40)
                        .saturation(reached ? 1 : 0)
                        .opacity(reached ? 1 : 0.35)
                        .scaleEffect(index == current ? 1.2 : 1)
                    RoundedRectangle(cornerRadius: 3)
                        .fill(index == current ? Color.brandBlue : (reached ? League.tiers[index].color.opacity(0.55) : Color.line))
                        .frame(height: (compact ? 6 : 10) + CGFloat(index) * (compact ? 3 : 6))
                }
                .frame(maxWidth: .infinity)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(tr("Tier %@ of %@", "\(current + 1)", "\(League.tiers.count)"))
    }
}

/// The whole league: tiers, countdown and the table, with the zones that climb
/// and those that fall.
struct LeagueView: View {
    @ObservedObject private var league = League.shared
    @State private var shown = false
    @State private var showRules = false

    var body: some View {
        let tier = League.tiers[league.tier]
        let standings = league.standings
        ScrollView {
            VStack(spacing: 18) {
                VStack(spacing: 10) {
                    TierEmblem(tier: tier, size: 120)
                        .scaleEffect(shown ? 1 : 0.6)
                        .rotationEffect(.degrees(shown ? 0 : -8))
                    Text(tr(tier.name))
                        .font(.serif(36))
                    HStack(spacing: 8) {
                        Image(systemName: "hourglass")
                            .font(.system(size: 16, weight: .semibold))
                            .foregroundStyle(Color.brandBlue)
                        Text(tr("Ends in %@ days", "\(league.daysLeft)"))
                            .font(.system(size: 15, weight: .medium))
                            .foregroundStyle(Color.muted)
                    }
                    TierLadder(current: league.tier)
                        .padding(.top, 6)
                }
                .padding(.top, 8)

                Button {
                    Haptics.tap()
                    showRules = true
                } label: {
                    Label(tr("How to climb"), systemImage: "questionmark.circle")
                        .font(.system(size: 15, weight: .semibold))
                }
                .buttonStyle(PressStyle())

                VStack(spacing: 0) {
                    ForEach(Array(standings.enumerated()), id: \.element.id) { index, reader in
                        if index == League.movers, league.tier < League.tiers.count - 1 {
                            zoneLine(tr("Promotion zone"), color: Color(hex: 0x3C8D5A), symbol: "arrow.up")
                        }
                        if index == League.size - League.movers, league.tier > 0 {
                            zoneLine(tr("Demotion zone"), color: Color(hex: 0xF04E37), symbol: "arrow.down")
                        }
                        row(reader, rank: index + 1)
                            .opacity(shown ? 1 : 0)
                            .offset(y: shown ? 0 : 14)
                            .animation(.spring(response: 0.5, dampingFraction: 0.85).delay(Double(index) * 0.03), value: shown)
                    }
                }
                .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(Color.white))
                .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(Color.line, lineWidth: 1.5))
            }
            .foregroundStyle(Color.ink)
            .padding(.horizontal, 20)
            .padding(.bottom, 30)
        }
        .background(Color.cream.ignoresSafeArea())
        .wideMargins()
        .tabBarClearance()
        .navigationTitle(tr("League"))
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            league.refresh()
            Analytics.track("league_opened", ["tier": league.tier, "rank": league.myRank])
            withAnimation(.spring(response: 0.6, dampingFraction: 0.7)) { shown = true }
        }
        .sheet(isPresented: $showRules) {
            LeagueRules()
                .presentationDetents([.medium, .large])
        }
    }

    private func zoneLine(_ title: String, color: Color, symbol: String) -> some View {
        HStack(spacing: 8) {
            Rectangle().fill(color.opacity(0.5)).frame(height: 1)
            Label(title, systemImage: symbol)
                .font(.system(size: 12, weight: .bold))
                .foregroundStyle(color)
                .fixedSize()
            Rectangle().fill(color.opacity(0.5)).frame(height: 1)
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 6)
    }

    private func row(_ reader: League.Reader, rank: Int) -> some View {
        HStack(spacing: 12) {
            Group {
                if rank <= 3 {
                    // Gold, silver and bronze medals for the first three.
                    Image(["reward_gold", "reward_silver", "reward_bronze"][rank - 1])
                        .resizable()
                        .scaledToFit()
                        .frame(width: 26, height: 30)
                        .accessibilityLabel(Text(verbatim: "\(rank)"))
                } else {
                    Text("\(rank)")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundStyle(Color.muted)
                }
            }
            .frame(width: 28)
            ReaderBadge(reader: reader)
            VStack(alignment: .leading, spacing: 2) {
                Text(reader.name)
                    .font(.system(size: 16, weight: reader.isMe ? .bold : .medium))
                    .lineLimit(1)
                HStack(spacing: 3) {
                    Image(systemName: "flame.fill")
                        .foregroundStyle(Color.coral)
                    Text("\(reader.streak)")
                        .foregroundStyle(Color.muted)
                }
                .font(.system(size: 12, weight: .semibold))
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(tr("Streak flame, day %@", "\(reader.streak)"))
            }
            Spacer(minLength: 8)
            Text("\(reader.points)")
                .font(.serif(20))
                .contentTransition(.numericText())
            Text(tr("pts"))
                .font(.system(size: 12))
                .foregroundStyle(Color.muted)
        }
        .padding(.horizontal, 14)
        .frame(height: 60)
        .background(reader.isMe ? Color.blueTint : Color.clear)
    }
}

struct LeagueRules: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            FitImage(name: "obj_trophy")
                .frame(width: 96, height: 96)
            Text(tr("How to climb"))
                .font(.serif(28))
            rule("text.book.closed.fill", tr("Each word you read: 10 points"))
            rule("calendar", tr("Each day you open Bovary: 20 points"))
            rule("gamecontroller.fill", tr("Levels, games and the challenge of the day: the XP they earn"))
            rule("arrow.up.circle.fill", tr("On Monday, the top five go up a tier and the last five go down one."))
            rule("person.2.fill", tr("Your rivals are simulated readers, paced like real learners."))
        }
        .foregroundStyle(Color.ink)
        .padding(24)
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func rule(_ symbol: String, _ text: String) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: symbol)
                .foregroundStyle(Color.brandBlue)
                .frame(width: 24)
            Text(text)
                .font(.system(size: 16))
                .fixedSize(horizontal: false, vertical: true)
        }
    }
}

/// Shown once after a week ends: where the member finished and what changed.
struct LeagueOutcomeView: View {
    let outcome: League.Outcome
    let close: () -> Void
    @State private var shown = false

    private var promoted: Bool { outcome.toTier > outcome.fromTier }
    private var demoted: Bool { outcome.toTier < outcome.fromTier }

    var body: some View {
        VStack(spacing: 18) {
            Spacer()
            FitImage(name: promoted ? "obj_trophy" : (demoted ? "obj_openbook" : "obj_trophy"))
                .frame(width: 210, height: 210)
                .scaleEffect(shown ? 1 : 0.7)
                .opacity(shown ? 1 : 0)
            Text(promoted ? tr("You climbed!") : (demoted ? tr("A quieter week") : tr("You held your place")))
                .font(.serif(34))
                .multilineTextAlignment(.center)
            Text(tr("You finished #%@ last week.", "\(outcome.rank)"))
                .font(.system(size: 17))
                .foregroundStyle(Color.muted)
            HStack(spacing: 16) {
                TierEmblem(tier: League.tiers[outcome.fromTier], size: 64)
                    .opacity(promoted || demoted ? 0.5 : 1)
                if promoted || demoted {
                    Image(systemName: "arrow.forward")
                        .font(.system(size: 20, weight: .bold))
                        .foregroundStyle(promoted ? Color(hex: 0x3C8D5A) : Color(hex: 0xF04E37))
                    TierEmblem(tier: League.tiers[outcome.toTier], size: 84)
                        .scaleEffect(shown ? 1 : 0.3)
                }
            }
            Text(tr("This week: %@", tr(League.tiers[outcome.toTier].name)))
                .font(.serif(20))
            Spacer()
            Button {
                Haptics.tap()
                close()
            } label: {
                Text(tr("Continue"))
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundStyle(.white)
                    .frame(maxWidth: .infinity)
                    .frame(height: 56)
                    .background(Capsule().fill(Color.ink))
            }
            .buttonStyle(PressStyle())
        }
        .foregroundStyle(Color.ink)
        .padding(24)
        .background(Color.cream.ignoresSafeArea())
        .wideMargins()
        .onAppear {
            if promoted { Haptics.success() }
            withAnimation(.spring(response: 0.6, dampingFraction: 0.6).delay(0.15)) { shown = true }
        }
    }
}

/// A tier's emblem: its drawing where there is room, and in the small sizes
/// of the ladder its symbol, white, on a disc of the tier's colour.
struct TierEmblem: View {
    let tier: League.Tier
    var size: CGFloat = 60

    var body: some View {
        if size >= 56 {
            FitImage(name: tier.art)
                .frame(width: size, height: size)
        } else {
            disc
        }
    }

    private var disc: some View {
        ZStack {
            Circle()
                .fill(tier.color.gradient)
            Circle()
                .strokeBorder(Color.white.opacity(0.35), lineWidth: max(1, size * 0.04))
                .padding(size * 0.08)
            Image(systemName: tier.symbol)
                .font(.system(size: size * 0.42, weight: .semibold))
                .foregroundStyle(.white)
        }
        .frame(width: size, height: size)
        .shadow(color: tier.color.opacity(0.35), radius: size * 0.12, y: size * 0.06)
        .accessibilityHidden(true)
    }
}
