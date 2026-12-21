import SwiftUI

/// The Practice tab: the day's goal and streak, the challenge of the day, the
/// path of levels, the words to review, the games and the themes. Everything
/// on it adds to the daily goal.
struct PracticeView: View {
    /// Against the clock. The warm-up took the place of Perfection, its near twin.
    private let games: [GameMode] = [.warmup, .sprint, .rush, .shuffle]
    @ObservedObject private var progression = Progression.shared
    @ObservedObject private var levels = LevelStore.shared
    @State private var playing: LevelLaunch?
    @State private var due = 0
    @State private var challengeDone = DailyChallenge.doneToday
    @ObservedObject private var missedWords = MissedWords.shared

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    ScreenHeader(title: "Practice")

                    // The path of levels comes first: it is the heart of the tab.
                    SectionTitle(text: "Your path")
                        .padding(.top, -12)
                        .rise(0.02)
                    LevelHero { playing = LevelLaunch(level: levels.current) }
                        .rise(0.02)

                    TodayCard()
                        .rise(0.05)

                    NavigationLink {
                        GameView(mode: .daily)
                    } label: {
                        PracticeFeatureCard(
                            kicker: tr("1 minute · +%@ XP", "50"),
                            title: tr("Challenge of the day"),
                            detail: tr(challengeDone ? "Done for today. A new one tomorrow, same time."
                                       : "Five rare words, one try a day. Will you get all five?"),
                            art: "obj_letter",
                            cta: tr(challengeDone ? "Done" : "Take the challenge"),
                            tint: .coral, ground: Color.coral.opacity(0.09), done: challengeDone)
                    }
                    .buttonStyle(PressStyle())
                    .rise(0.06)

                    reviewCard
                        .rise(0.14)

                    SectionTitle(text: "Exercises")
                        .rise(0.16)
                    exercises
                        .rise(0.16)

                    missedCard
                        .rise(0.17)

                    SectionTitle(text: "Against the clock")
                        .rise(0.18)
                    Grid(horizontalSpacing: 10, verticalSpacing: 10) {
                        GridRow {
                            gameLink(games[0])
                            gameLink(games[1])
                        }
                        GridRow {
                            gameLink(games[2])
                            gameLink(games[3])
                        }
                    }
                    .rise(0.18)

                    SectionTitle(text: "By theme")
                        .rise(0.22)
                    ScrollView(.horizontal) {
                        HStack(spacing: 10) {
                            ForEach(Topic.all) { topic in
                                let words = topic.words
                                if GameView.canPlay(pool: words) {
                                    TopicLink(topic: topic) {
                                        GameView(mode: .shuffle, title: topic.name, pool: words, topic: topic)
                                    } label: {
                                        themeCard(topic, count: words.count)
                                    }
                                }
                            }
                        }
                        .padding(.horizontal, 20)
                    }
                    .scrollIndicators(.hidden)
                    .noTabBarClearance()
                    .padding(.horizontal, -20)
                    .rise(0.22)

                    RankCard()
                        .rise(0.26)

                    NavigationLink {
                        HistoryScreen()
                    } label: {
                        ImageRow(title: "Your history", image: "iso_history")
                    }
                    .buttonStyle(PressStyle())
                    .rise(0.28)
                }
                .foregroundStyle(Color.ink)
                .padding(.horizontal, 20)
                // The floating tab bar covers the bottom of the page.
                .padding(.bottom, 120)
            }
            .tabRoot()
            .onAppear(perform: refresh)
            .fullScreenCover(item: $playing, onDismiss: refresh) { launch in
                LevelPlayView(level: launch.level) { playing = nil }
            }
        }
    }

    private func refresh() {
        StreakFreeze.refresh()
        progression.noteGoal()
        due = ReviewStore.shared.due().count
        challengeDone = DailyChallenge.doneToday
    }

    @ViewBuilder
    private var reviewCard: some View {
        if due > 0 {
            NavigationLink {
                GameView(mode: .review)
            } label: {
                PracticeFeatureCard(
                    kicker: tr("Spaced review"),
                    title: tr("%@ words to review", "\(due)"),
                    detail: tr("Recall them now, just before they slip away: that's what makes them stay."),
                    art: "obj_magnifier",
                    cta: tr("Review now"),
                    tint: .plum, ground: Color.plum.opacity(0.08))
            }
            .buttonStyle(PressStyle())
        } else {
            NavigationLink {
                HistoryScreen()
            } label: {
                PracticeFeatureCard(
                    kicker: tr("Spaced review"),
                    title: tr("All caught up"),
                    detail: tr("%@ words well anchored. Each word you read comes back here the next day.",
                               "\(ReviewStore.shared.anchored)"),
                    art: "obj_magnifier",
                    cta: tr("See your words"),
                    tint: .plum, ground: Color.plum.opacity(0.08), done: true)
            }
            .buttonStyle(PressStyle())
        }
    }

    /// The exercises, two by two: one kind of question, ten times. Only those
    /// the language has the material for.
    private var exercises: some View {
        let modes = GameMode.playableExercises
        let rows = stride(from: 0, to: modes.count, by: 2).map {
            Array(modes[$0..<min($0 + 2, modes.count)])
        }
        return Grid(horizontalSpacing: 10, verticalSpacing: 10) {
            ForEach(rows, id: \.first) { row in
                GridRow {
                    ForEach(row) { mode in
                        exerciseLink(mode)
                    }
                    if row.count < 2 {
                        Color.clear.gridCellUnsizedAxes([.horizontal, .vertical])
                    }
                }
            }
        }
    }

    private func exerciseLink(_ mode: GameMode) -> some View {
        NavigationLink {
            GameView(mode: mode)
        } label: {
            ExerciseTile(mode: mode)
        }
        .buttonStyle(PressStyle())
    }

    /// The words missed lately, in games, levels and duels.
    @ViewBuilder
    private var missedCard: some View {
        let count = missedWords.count
        if count > 0 {
            NavigationLink {
                GameView(mode: .missed)
            } label: {
                PracticeFeatureCard(
                    kicker: tr("Games, levels and duels"),
                    title: tr("Your missed words: %@", "\(count)"),
                    detail: tr("Each one leaves the list the day you get it right."),
                    art: "obj_lorgnette",
                    cta: tr("Try them again"),
                    tint: .coral, ground: Color.coral.opacity(0.08))
            }
            .buttonStyle(PressStyle())
        }
    }

    private func gameLink(_ mode: GameMode) -> some View {
        NavigationLink {
            GameView(mode: mode)
        } label: {
            GameTile(mode: mode)
        }
        .buttonStyle(PressStyle())
    }

    private func themeCard(_ topic: Topic, count: Int) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            FitImage(name: topic.art)
                .frame(width: 112, height: 84)
                .frame(maxWidth: .infinity)
            Text(tr(topic.name))
                .font(.figtree(16, .bold))
                .foregroundStyle(Color.ink)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
            Text(tr("%@ words", "\(count)"))
                .font(.figtree(12, .medium))
                .foregroundStyle(Color.muted)
        }
        .padding(12)
        .frame(width: 140)
        .background(RoundedRectangle(cornerRadius: 22, style: .continuous).fill(Color.mist))
        .overlay(alignment: .topTrailing) {
            if topic.isLocked {
                LockBadge().padding(6)
            }
        }
        .contentShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
    }
}

/// The title the member's points have earned, and the way to the next one.
struct RankCard: View {
    @ObservedObject private var progression = Progression.shared

    var body: some View {
        let rank = progression.rank
        HStack(spacing: 14) {
            Image(rank.art)
                .resizable()
                .scaledToFit()
                .frame(width: 64, height: 64)
                .padding(8)
                .background(Circle().fill(Color.blueTint))
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 6) {
                Text(tr("Your rank").uppercased(with: Translations.locale))
                    .font(.figtree(12, .bold))
                    .scriptTracking(1.2)
                    .foregroundStyle(Color.brandBlue)
                Text(tr(rank.name))
                    .font(.slab(22))
                GeometryReader { proxy in
                    ZStack(alignment: .leading) {
                        Capsule().fill(Color.line)
                        Capsule().fill(Color.brandBlue)
                            .frame(width: max(proxy.size.width * progression.rankFraction, 8))
                    }
                }
                .frame(height: 8)
                if let next = progression.nextRank {
                    Text(tr("%@ XP to become %@", "\(next.floor - progression.totalPoints)", tr(next.name)))
                        .font(.figtree(13, .medium))
                        .foregroundStyle(Color.muted)
                } else {
                    Text(tr("The highest rank. Chapeau."))
                        .font(.figtree(13, .medium))
                        .foregroundStyle(Color.muted)
                }
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 24, style: .continuous).fill(Color.white))
        .overlay(RoundedRectangle(cornerRadius: 24, style: .continuous).strokeBorder(Color.line, lineWidth: 1.5))
        .accessibilityElement(children: .combine)
    }
}

struct ImageRow: View {
    let title: String
    let image: String
    /// Draws the small lock of a topic kept for subscribers.
    var locked: Bool = false

    var body: some View {
        HStack(spacing: 0) {
            Text(tr(title))
                .font(.serif(20))
                .foregroundStyle(Color.ink)
                .multilineTextAlignment(.leading)
                .lineLimit(2)
                .minimumScaleFactor(0.8)
                .padding(.leading, 16)
                .padding(.trailing, 10)
            Spacer(minLength: 0)
            FitImage(name: image)
                .frame(width: 96, height: 70)
                .padding(.trailing, 10)
        }
        .frame(maxWidth: .infinity)
        .frame(height: 78)
        .overlay(alignment: .topTrailing) {
            if locked {
                LockBadge()
                    .padding(6)
            }
        }
        .card()
        .contentShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
    }
}
