import SwiftUI

/// The statistics on their own page. The numbers now live in Profile; this
/// screen keeps the same cards, for any place that still opens it.
struct StatsView: View {
    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    ScreenHeader(title: "Statistics")
                    StatisticsSection()
                    MedalsGrid()
                }
                .foregroundStyle(Color.ink)
                .padding(.horizontal, 20)
                .padding(.bottom, 24)
            }
            .tabRoot()
            .onAppear { StreakFreeze.refresh() }
        }
    }
}

/// The statistics of Profile, card after card: the streak and its week, the
/// figures that matter, the last seven days in points, and the league.
struct StatisticsSection: View {
    @ObservedObject private var store = UserStore.shared
    @ObservedObject private var progression = Progression.shared

    private struct Figure: Identifiable {
        var id: String { label }
        let value: String
        let label: String
        let art: String
    }

    private var figures: [Figure] {
        let lessons = LessonProgress.read.count
        let words = store.state.history.count
        // A word read takes about a minute, a lesson about three.
        let minutes = words + lessons * 3
        return [
            Figure(value: Self.short(progression.totalPoints), label: "XP earned", art: "obj_trophy"),
            Figure(value: "\(words)", label: "Words learned", art: "obj_openbook"),
            Figure(value: "\(lessons)", label: "Lessons read", art: "obj_book"),
            Figure(value: "\(ReviewStore.shared.anchored)", label: "Words anchored", art: "obj_idea"),
            Figure(value: Self.duration(minutes), label: "Time learning", art: "obj_lorgnette"),
            Figure(value: "\(progression.goalDays.count)", label: "Goals reached", art: "obj_flame")
        ]
    }

    var body: some View {
        VStack(spacing: 14) {
            streakCard
            // A plain grid: a lazy one inside the scroll view could misjudge its height.
            let figures = self.figures
            Grid(horizontalSpacing: 10, verticalSpacing: 10) {
                ForEach(Array(stride(from: 0, to: figures.count, by: 2)), id: \.self) { start in
                    GridRow {
                        ForEach(start..<min(start + 2, figures.count), id: \.self) { index in
                            StatTile(value: figures[index].value, label: figures[index].label, art: figures[index].art)
                        }
                    }
                }
            }
            WeekPointsChart()
            LeagueCard()
        }
        .onAppear { StreakFreeze.refresh() }
    }

    private var streakCard: some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack(spacing: 14) {
                Image("obj_flame")
                    .resizable()
                    .scaledToFit()
                    .frame(width: 64, height: 64)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 0) {
                    Text(tr("Your streak").uppercased(with: Translations.locale))
                        .font(.figtree(12, .bold))
                        .scriptTracking(1.4)
                        .foregroundStyle(Color.coral)
                    HStack(alignment: .firstTextBaseline, spacing: 6) {
                        Text("\(store.streak)")
                            .font(.figtree(40, .bold))
                            .contentTransition(.numericText())
                        Text(tr("days"))
                            .font(.figtree(16, .semibold))
                            .foregroundStyle(Color.muted)
                    }
                }
                Spacer(minLength: 0)
                VStack(spacing: 4) {
                    Image(systemName: "snowflake")
                        .font(.system(size: 18, weight: .bold))
                        .foregroundStyle(Color.sky)
                        .frame(width: 40, height: 40)
                        .background(Circle().fill(Color.sky.opacity(0.14)))
                    Text(tr("%@ freezes", "\(StreakFreeze.available)"))
                        .font(.figtree(12, .semibold))
                        .foregroundStyle(Color.muted)
                }
                .accessibilityElement(children: .combine)
            }
            WeekRow(items: store.week)
        }
        .padding(18)
        .card(radius: 22)
    }

    /// 12 400 → "12.4k", so the tile never wraps.
    static func short(_ value: Int) -> String {
        guard value >= 10_000 else { return "\(value)" }
        let thousands = Double(value) / 1000
        return thousands.formatted(.number.precision(.fractionLength(1)).locale(Translations.locale)) + "k"
    }

    /// Minutes, or hours past two of them.
    static func duration(_ minutes: Int) -> String {
        minutes < 120 ? tr("%@ min", "\(minutes)") : tr("%@ h", "\(minutes / 60)")
    }
}

/// One figure of the statistics: a kit drawing, the number, what it counts.
struct StatTile: View {
    let value: String
    let label: String
    let art: String

    var body: some View {
        HStack(spacing: 12) {
            Image(art)
                .resizable()
                .scaledToFit()
                .frame(width: 40, height: 40)
                .padding(6)
                .background(Circle().fill(Color.blueTint))
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 0) {
                Text(value)
                    .font(.figtree(22, .bold))
                    .foregroundStyle(Color.ink)
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
                Text(tr(label))
                    .font(.figtree(12, .semibold))
                    .foregroundStyle(Color.muted)
                    .lineLimit(2, reservesSpace: true)
                    .minimumScaleFactor(0.75)
            }
            Spacer(minLength: 0)
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .card()
        .accessibilityElement(children: .combine)
    }
}

/// The last seven days in points: a bar a day, today in blue, the daily goal
/// as a dashed line.
struct WeekPointsChart: View {
    @ObservedObject private var store = UserStore.shared
    @ObservedObject private var progression = Progression.shared

    private struct Day: Identifiable {
        let id: String
        let label: String
        let points: Int
        let today: Bool
    }

    private var days: [Day] {
        let calendar = Calendar.current
        let parser = ISO8601DateFormatter()
        var read: [String: Int] = [:]
        for entry in store.state.history {
            if let date = parser.date(from: entry.seenAt) {
                read[UserStore.dayString(date), default: 0] += 1
            }
        }
        let labels = store.week.map(\.label)
        return (0..<7).compactMap { item -> Day? in
            let offset = 6 - item
            guard let date = calendar.date(byAdding: .day, value: -offset, to: Date()) else { return nil }
            let key = UserStore.dayString(date)
            let points = (progression.ledger[key] ?? 0) + (read[key] ?? 0) * Progression.perWordRead
            let label = labels.indices.contains(item) ? labels[item] : ""
            return Day(id: key, label: label, points: points, today: offset == 0)
        }
    }

    var body: some View {
        let days = self.days
        let goal = max(progression.goal, 1)
        let top = max(days.map(\.points).max() ?? 0, goal, 1)
        let total = days.reduce(0) { $0 + $1.points }
        VStack(alignment: .leading, spacing: 14) {
            HStack(alignment: .firstTextBaseline) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(tr("This week").uppercased(with: Translations.locale))
                        .font(.figtree(12, .bold))
                        .scriptTracking(1.4)
                        .foregroundStyle(Color.brandBlue)
                    Text(tr("%@ XP", "\(total)"))
                        .font(.figtree(24, .bold))
                }
                Spacer()
                Text(tr("Goal: %@ XP a day", "\(goal)"))
                    .font(.figtree(12, .semibold))
                    .foregroundStyle(Color.muted)
            }
            GeometryReader { proxy in
                let height = proxy.size.height - 20
                ZStack(alignment: .bottomLeading) {
                    // The goal, as a dashed line across the bars.
                    Path { path in
                        let y = height - height * CGFloat(goal) / CGFloat(top)
                        path.move(to: CGPoint(x: 0, y: y))
                        path.addLine(to: CGPoint(x: proxy.size.width, y: y))
                    }
                    .stroke(Color.coral.opacity(0.7), style: StrokeStyle(lineWidth: 1.5, dash: [5, 4]))
                    HStack(alignment: .bottom, spacing: 8) {
                        ForEach(days) { day in
                            VStack(spacing: 6) {
                                Spacer(minLength: 0)
                                RoundedRectangle(cornerRadius: 6, style: .continuous)
                                    .fill(day.today ? Color.brandBlue
                                          : (day.points >= goal ? Color.brandBlue.opacity(0.55) : Color.blueTint))
                                    .frame(height: max(6, height * CGFloat(day.points) / CGFloat(top)))
                                Text(day.label)
                                    .font(.figtree(11, day.today ? .bold : .medium))
                                    .foregroundStyle(day.today ? Color.ink : Color.muted)
                                    .frame(height: 14)
                            }
                            .frame(maxWidth: .infinity)
                        }
                    }
                }
            }
            .frame(height: 140)
            .accessibilityHidden(true)
        }
        .padding(18)
        .card(radius: 22)
    }
}

struct WeekRow: View {
    /// Seven days, oldest first, each with a two-letter label and whether it was active.
    let items: [(label: String, done: Bool)]

    /// The row shown in onboarding: a first day done, the week ahead.
    static let firstDay: [(label: String, done: Bool)] =
        ["Tu", "We", "Th", "Fr", "Sa", "Su", "Mo"].enumerated().map { (label: $0.element, done: $0.offset == 0) }

    /// The same week before anything is done.
    static let notStarted: [(label: String, done: Bool)] = firstDay.map { (label: $0.label, done: false) }

    var body: some View {
        HStack(spacing: 4) {
            ForEach(Array(items.enumerated()), id: \.offset) { item in
                VStack(spacing: 6) {
                    Text(tr(item.element.label))
                        .font(.system(size: 11, weight: item.element.done ? .bold : .medium))
                        .foregroundStyle(item.element.done ? Color.ink : Color.muted)
                    ZStack {
                        Circle().fill(item.element.done ? Color.brandBlue : Color.line)
                        if item.element.done {
                            Image(systemName: "checkmark")
                                .font(.system(size: 11, weight: .bold))
                                .foregroundStyle(.white)
                                .transition(.scale(scale: 0.2).combined(with: .opacity))
                        }
                    }
                    .frame(width: 28, height: 28)
                    .scaleEffect(item.element.done ? 1 : 0.92)
                    .animation(.spring(response: 0.4, dampingFraction: 0.45), value: item.element.done)
                }
                .frame(maxWidth: .infinity)
            }
        }
    }
}
