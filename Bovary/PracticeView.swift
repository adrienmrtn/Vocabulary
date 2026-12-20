import SwiftUI

struct PracticeView: View {
    private let challenges: [(mode: GameMode, image: String)] = [
        (.sprint, "iso_sprint"),
        (.rush, "iso_rush"),
        (.perfection, "iso_perfection")
    ]
    private let categories = Array(Topic.all.prefix(4))
    @State private var playing: LevelLaunch?

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    ScreenHeader(title: "Practice")
                    // The one thing to do here, drawn as the page's hero: the next level.
                    LevelHero { playing = LevelLaunch(level: LevelStore.shared.current) }
                        .rise(0.04)

                    SectionTitle(text: "For you")
                        .rise(0.08)
                    NavigationLink {
                        HistoryScreen()
                    } label: {
                        ImageRow(title: "Your history", image: "iso_history")
                    }
                    .buttonStyle(PressStyle())
                    .rise(0.08)

                    SectionTitle(text: "Challenges")
                        .rise(0.12)
                    HStack(spacing: 10) {
                        ForEach(challenges, id: \.image) { challenge in
                            NavigationLink {
                                GameView(mode: challenge.mode)
                            } label: {
                                VStack(alignment: .leading, spacing: 10) {
                                    FitImage(name: challenge.image)
                                        .frame(maxWidth: .infinity)
                                        .frame(height: 76)
                                    Text(tr(challenge.mode.title))
                                        .font(.serif(17))
                                        .foregroundStyle(Color.ink)
                                        .lineLimit(1)
                                        .minimumScaleFactor(0.7)
                                }
                                .padding(12)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .card()
                                .contentShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                            }
                            .buttonStyle(PressStyle())
                        }
                    }
                    .rise(0.12)

                    NavigationLink {
                        GameView(mode: .shuffle)
                    } label: {
                        HStack(spacing: 14) {
                            VStack(alignment: .leading, spacing: 4) {
                                Text(tr("Try Game shuffle"))
                                    .font(.serif(20))
                                    .multilineTextAlignment(.leading)
                                    .fixedSize(horizontal: false, vertical: true)
                                Text(tr(GameMode.shuffle.rule))
                                    .font(.system(size: 14))
                                    .foregroundStyle(Color.muted)
                                    .multilineTextAlignment(.leading)
                                    .fixedSize(horizontal: false, vertical: true)
                            }
                            .foregroundStyle(Color.ink)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            FitImage(name: "iso_shuffle")
                                .frame(width: 84, height: 64)
                        }
                        .padding(16)
                        .card()
                        .contentShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                    }
                    .buttonStyle(PressStyle())
                    .rise(0.16)

                    SectionTitle(text: "Categories")
                        .rise(0.2)
                    VStack(spacing: 10) {
                        ForEach(categories) { topic in
                            let words = topic.words
                            // A topic with no word in this language has nothing to play.
                            if GameView.canPlay(pool: words) {
                                TopicLink(topic: topic) {
                                    GameView(mode: .shuffle, title: topic.name, pool: words, topic: topic)
                                } label: {
                                    ImageRow(title: topic.name, image: topic.art, locked: topic.isLocked)
                                }
                            }
                        }
                    }
                    .rise(0.2)
                }
                .foregroundStyle(Color.ink)
                .padding(.horizontal, 20)
                .padding(.bottom, 24)
            }
            .tabRoot()
            .fullScreenCover(item: $playing) { launch in
                LevelPlayView(level: launch.level) { playing = nil }
            }
        }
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
