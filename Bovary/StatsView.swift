import SwiftUI

struct StatsView: View {
    @ObservedObject private var store = UserStore.shared

    private var counters: [(value: String, label: String, art: String)] {
        let saved = Set(store.state.collections.flatMap(\.words)).count
        return [
            ("\(store.state.history.count)", "Read", "iso_literature"),
            ("\(store.state.favorites.count)", "Favorited", "iso_favorites"),
            ("\(saved)", "Saved", "iso_collections")
        ]
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    ScreenHeader(title: "Word stats")

                    // The streak first: the habit is what the page is about.
                    VStack(alignment: .leading, spacing: 16) {
                        HStack(spacing: 16) {
                            Image("obj_flame")
                                .resizable()
                                .scaledToFit()
                                .frame(width: 78, height: 78)
                                .accessibilityHidden(true)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(tr("Your streak").uppercased())
                                    .font(.system(size: 12, weight: .bold))
                                    .tracking(1.4)
                                    .foregroundStyle(Color.coral)
                                Text("\(store.streak)")
                                    .font(.serif(44))
                                    .contentTransition(.numericText())
                            }
                            Spacer(minLength: 0)
                            VStack(spacing: 2) {
                                Image(systemName: "snowflake")
                                    .font(.system(size: 18, weight: .bold))
                                    .foregroundStyle(Color.sky)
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
                    .rise(0.02)

                    HStack(spacing: 10) {
                        ForEach(counters, id: \.label) { counter in
                            VStack(alignment: .leading, spacing: 10) {
                                FitImage(name: counter.art)
                                    .frame(width: 46, height: 46)
                                VStack(alignment: .leading, spacing: 0) {
                                    Text(counter.value)
                                        .font(.serif(28))
                                        .lineLimit(1)
                                        .minimumScaleFactor(0.6)
                                    // Two lines for the long languages; every card keeps the same height.
                                    Text(tr(counter.label))
                                        .font(.system(size: 13, weight: .medium))
                                        .foregroundStyle(Color.muted)
                                        .multilineTextAlignment(.leading)
                                        .lineLimit(2, reservesSpace: true)
                                        .minimumScaleFactor(0.75)
                                }
                            }
                            .padding(14)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .card()
                        }
                    }
                    .rise(0.06)

                    SectionTitle(text: "League")
                        .rise(0.1)
                    LeagueCard()
                        .rise(0.1)

                    MedalsGrid()
                        .rise(0.14)

                    NavigationLink {
                        GameView(mode: .shuffle)
                    } label: {
                        HStack(spacing: 14) {
                            FitImage(name: "iso_perfection")
                                .frame(width: 60, height: 60)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(tr("Take a test"))
                                    .font(.serif(20))
                                    .multilineTextAlignment(.leading)
                                    .fixedSize(horizontal: false, vertical: true)
                                Text(tr(GameMode.shuffle.rule))
                                    .font(.system(size: 14))
                                    .foregroundStyle(Color.muted)
                                    .multilineTextAlignment(.leading)
                                    .fixedSize(horizontal: false, vertical: true)
                            }
                            .frame(maxWidth: .infinity, alignment: .leading)
                            Image(systemName: "chevron.forward")
                                .font(.system(size: 14, weight: .semibold))
                                .foregroundStyle(Color.muted)
                        }
                        .foregroundStyle(Color.ink)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 12)
                        .frame(minHeight: 80)
                        .card()
                        .contentShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                    }
                    .buttonStyle(PressStyle())
                    .rise(0.18)
                }
                .foregroundStyle(Color.ink)
                .padding(.horizontal, 20)
                // The floating tab bar covers the bottom of the page: the end of
                // the page stays reachable above it.
                .padding(.bottom, 110)
            }
            .tabRoot()
            .onAppear { StreakFreeze.refresh() }
        }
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
