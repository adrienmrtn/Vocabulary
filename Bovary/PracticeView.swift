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
                    // The one thing to do here, drawn as the page's hero.
                    HStack(spacing: 14) {
                        VStack(alignment: .leading, spacing: 6) {
                            Text(tr("Quick quiz"))
                                .font(.serif(28))
                                .fixedSize(horizontal: false, vertical: true)
                            Text(tr("Ten questions, a mix of all games"))
                                .font(.system(size: 15))
                                .opacity(0.85)
                                .fixedSize(horizontal: false, vertical: true)
                            NavigationLink {
                                GameView(mode: .shuffle)
                            } label: {
                                HStack(spacing: 8) {
                                    Text(tr("Start"))
                                    Image(systemName: "arrow.forward")
                                        .font(.system(size: 13, weight: .bold))
                                }
                                .font(.system(size: 16, weight: .semibold))
                                .foregroundStyle(Color.brandBlue)
                                // One line in every language: a long label shrinks instead of wrapping.
                                .lineLimit(1)
                                .minimumScaleFactor(0.7)
                                .padding(.horizontal, 20)
                                .frame(height: 46)
                                .background(Capsule().fill(Color.white))
                                .contentShape(Capsule())
                            }
                            .buttonStyle(PressStyle())
                            .padding(.top, 10)
                        }
                        .foregroundStyle(.white)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        Image("level")
                            .resizable()
                            .scaledToFill()
                            .frame(width: 104, height: 104)
                            .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
                            .rotationEffect(.degrees(4))
                            .shadow(color: Color.black.opacity(0.2), radius: 10, y: 6)
                    }
                    .padding(20)
                    .background(
                        RoundedRectangle(cornerRadius: 24, style: .continuous)
                            .fill(LinearGradient(colors: [Color.brandBlue, Color(hex: 0x3D7BFF)],
                                                 startPoint: .topLeading, endPoint: .bottomTrailing))
                    )
                    .shadow(color: Color.brandBlue.opacity(0.3), radius: 18, y: 10)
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
                            IconDisc(symbol: "shuffle", color: .brandBlue, size: 46)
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
        .contentShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
    }
}
