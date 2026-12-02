import SwiftUI

struct PracticeView: View {
    private let challenges: [(mode: GameMode, image: String)] = [
        (.sprint, "ch_sprint"),
        (.rush, "ch_rush"),
        (.perfection, "ch_perfection")
    ]
    private let categories = Array(Topic.all.prefix(4))

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    ScreenHeader(title: "Practice")
                    HStack(spacing: 14) {
                        VStack(alignment: .leading, spacing: 4) {
                            Text(tr("What's your level?"))
                                .font(.serif(20))
                                .fixedSize(horizontal: false, vertical: true)
                            Text(tr("See how much you currently know"))
                                .font(.system(size: 14))
                                .foregroundStyle(Color.muted)
                                .fixedSize(horizontal: false, vertical: true)
                            NavigationLink {
                                GameView(mode: .shuffle)
                            } label: {
                                Text(tr("Take free test"))
                                    .font(.system(size: 14, weight: .semibold))
                                    .foregroundStyle(Color(hex: 0x0A4FDB))
                                    // One line in every language: a long label shrinks instead of wrapping.
                                    .lineLimit(1)
                                    .minimumScaleFactor(0.7)
                                    .padding(.horizontal, 16)
                                    .frame(height: 44)
                                    .background(Capsule().fill(Color.blueTint))
                                    .contentShape(Capsule())
                            }
                            .buttonStyle(PressStyle())
                            .padding(.top, 8)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        Image("level")
                            .resizable()
                            .scaledToFill()
                            .frame(width: 92, height: 92)
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                    .padding(16)
                    .card()
                    .rise(0.04)

                    SectionTitle(text: "For you")
                        .rise(0.08)
                    NavigationLink {
                        HistoryScreen()
                    } label: {
                        ImageRow(title: "Your history", image: "history")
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
                                    FillImage(name: challenge.image)
                                        .frame(height: 76)
                                        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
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
                            Image(systemName: "shuffle")
                                .font(.system(size: 22, weight: .semibold))
                                .foregroundStyle(Color.brandBlue)
                                .frame(width: 44, height: 44)
                                .background(Circle().fill(Color.blueTint))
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
                                    ImageRow(title: topic.name, image: topic.image, locked: topic.isLocked)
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
            FillImage(name: image)
                .frame(width: 110, height: 78)
                .overlay(alignment: .topTrailing) {
                    if locked {
                        LockBadge()
                            .padding(6)
                    }
                }
        }
        .frame(height: 78)
        .card()
        .contentShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
    }
}
