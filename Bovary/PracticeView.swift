import SwiftUI

/// The Practice tab, kept short: the path of levels, the day's goal, the
/// challenge of the day, the words waiting for the member and the themes. The
/// kinds of questions (true or false, fill the gap…) come up in the path and
/// in the duels; they have no tiles of their own here.
struct PracticeView: View {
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

                    // One card at most: the words due, else the ones missed.
                    if due > 0 {
                        reviewCard
                            .rise(0.1)
                    } else {
                        missedCard
                            .rise(0.1)
                    }

                    SectionTitle(text: "By theme")
                        .rise(0.14)
                    LazyVGrid(columns: [GridItem(.flexible(), spacing: 12), GridItem(.flexible())], spacing: 12) {
                        ForEach(themes) { topic in
                            let words = topic.words
                            TopicLink(topic: topic) {
                                GameView(mode: .shuffle, title: topic.name, pool: words, topic: topic)
                            } label: {
                                themeCard(topic, count: words.count)
                            }
                        }
                    }
                    .rise(0.14)
                }
                .foregroundStyle(Color.ink)
                .padding(.horizontal, 20)
                .tabBarFoot()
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

    /// The themes there are enough words to play with.
    private var themes: [Topic] {
        Topic.all.filter { GameView.canPlay(pool: $0.words) }
    }

    private var reviewCard: some View {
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

    private func themeCard(_ topic: Topic, count: Int) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            Color.blueTint
                .aspectRatio(1.18, contentMode: .fit)
                .overlay {
                    Image(topic.art)
                        .resizable()
                        .scaledToFill()
                }
                .clipped()
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(tr(topic.name))
                    .font(.slab(18))
                    .foregroundStyle(Color.ink)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                Text(tr("%@ words", "\(count)"))
                    .font(.figtree(13, .medium))
                    .foregroundStyle(Color.muted)
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 11)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.white)
        .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(Color.line, lineWidth: 1.5))
        .overlay(alignment: .topTrailing) {
            if topic.isLocked {
                LockBadge().padding(8)
            }
        }
        .contentShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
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
