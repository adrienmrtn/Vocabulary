import SwiftUI

struct TopicsView: View {
    @State private var query = ""

    private let columns = [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)]
    private let shortcuts: [(title: String, symbol: String)] = [
        ("Favorites", "heart.fill"),
        ("Collections", "bookmark"),
        ("Your own words", "pencil.line"),
        ("History", "clock")
    ]

    private var topics: [Topic] {
        let trimmed = query.trimmingCharacters(in: .whitespaces)
        guard !trimmed.isEmpty else { return Topic.all }
        // The name as the member reads it, whatever its case and accents.
        return Topic.all.filter {
            tr($0.name).localizedStandardContains(trimmed) || $0.name.localizedStandardContains(trimmed)
        }
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    ScreenHeader(title: "Explore topics")
                    HStack(spacing: 10) {
                        Image(systemName: "magnifyingglass")
                            .foregroundStyle(Color.muted)
                        TextField(tr("Search"), text: $query)
                            .textInputAutocapitalization(.never)
                            .autocorrectionDisabled()
                    }
                    .padding(.horizontal, 16)
                    .frame(height: 48)
                    .background(Capsule().fill(Color.white))
                    .overlay(Capsule().strokeBorder(Color.line, lineWidth: 1.5))
                    .rise(0.04)
                    LazyVGrid(columns: columns, spacing: 10) {
                        ForEach(shortcuts, id: \.title) { shortcut in
                            NavigationLink {
                                destination(for: shortcut.title)
                            } label: {
                                HStack(spacing: 12) {
                                    Image(systemName: shortcut.symbol)
                                        .font(.system(size: 20))
                                        .foregroundStyle(Color.brandBlue)
                                        .frame(width: 26)
                                    Text(tr(shortcut.title))
                                        .font(.system(size: 16, weight: .medium))
                                        .foregroundStyle(Color.ink)
                                        .multilineTextAlignment(.leading)
                                        .lineLimit(2)
                                        .minimumScaleFactor(0.85)
                                    Spacer(minLength: 0)
                                }
                                .padding(.horizontal, 14)
                                .frame(height: 64)
                                .card()
                                .contentShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                            }
                            .buttonStyle(PressStyle())
                        }
                    }
                    .rise(0.08)

                    SectionTitle(text: "About ourselves")
                        .rise(0.12)

                    LazyVGrid(columns: columns, spacing: 10) {
                        ForEach(topics) { topic in
                            TopicLink(topic: topic) {
                                TopicScreen(topic: topic)
                            } label: {
                                TopicTile(topic: topic)
                            }
                        }
                    }
                    .rise(0.16)
                }
                .foregroundStyle(Color.ink)
                .padding(.horizontal, 20)
                .padding(.bottom, 24)
            }
            .tabRoot()
        }
    }
}

extension TopicsView {
    @ViewBuilder
    func destination(for title: String) -> some View {
        switch title {
        case "Favorites": FavoritesScreen()
        case "Collections": CollectionsScreen()
        case "Your own words": OwnWordsScreen()
        default: HistoryScreen()
        }
    }
}

/// The one way into a topic. A topic kept for subscribers opens the offer
/// instead of its destination, and opens normally once the member subscribes.
struct TopicLink<Destination: View, Label: View>: View {
    let topic: Topic
    @ViewBuilder let destination: () -> Destination
    @ViewBuilder let label: () -> Label

    @ObservedObject private var subscriptions = Subscriptions.shared
    @State private var showOffer = false

    var body: some View {
        Group {
            if topic.isLocked {
                Button {
                    Haptics.tap()
                    showOffer = true
                } label: {
                    label()
                }
                .buttonStyle(PressStyle())
            } else {
                NavigationLink {
                    destination()
                } label: {
                    label()
                }
                .buttonStyle(PressStyle())
            }
        }
        .sheet(isPresented: $showOffer) {
            OfferView(onContinue: { showOffer = false }, source: "topic_lock")
                .presentationDetents([.large])
        }
    }
}

/// The small lock drawn on a topic kept for subscribers.
struct LockBadge: View {
    var body: some View {
        Image(systemName: "lock.fill")
            .font(.system(size: 12, weight: .bold))
            .foregroundStyle(.white)
            .frame(width: 28, height: 28)
            .background(Circle().fill(Color.ink.opacity(0.78)))
            .accessibilityLabel(tr("Premium"))
    }
}

/// What a topic kept for subscribers shows to everyone else, wherever it was
/// opened from: a lock, and the way to the offer.
struct LockedTopicNotice: View {
    @State private var showOffer = false

    var body: some View {
        VStack(spacing: 20) {
            Image(systemName: "lock.fill")
                .font(.system(size: 30, weight: .semibold))
                .foregroundStyle(Color.brandBlue)
                .frame(width: 84, height: 84)
                .background(Circle().fill(Color.blueTint))
                .accessibilityHidden(true)
            Text(tr("All ten, in your feed, your lists and your games."))
                .font(.serif(20, weight: .medium))
                .foregroundStyle(Color.muted)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
            PrimaryButton(title: "Unlock all of Bovary") {
                showOffer = true
            }
        }
        .padding(.horizontal, 32)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color.cream.ignoresSafeArea())
        .sheet(isPresented: $showOffer) {
            OfferView(onContinue: { showOffer = false }, source: "locked_topic")
                .presentationDetents([.large])
        }
    }
}

struct TopicTile: View {
    let topic: Topic

    @ObservedObject private var subscriptions = Subscriptions.shared

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            FillImage(name: topic.image)
                .frame(height: 124)
                .overlay(alignment: .topTrailing) {
                    if topic.isLocked {
                        LockBadge()
                            .padding(8)
                    }
                }
            Text(tr(topic.name))
                .font(.serif(18))
                .foregroundStyle(Color.ink)
                .multilineTextAlignment(.leading)
                .lineLimit(2, reservesSpace: true)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(12)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .card()
        .contentShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
    }
}

/// The serif title that opens a group of cards on a tab. The key is translated here.
struct SectionTitle: View {
    let text: String

    var body: some View {
        Text(tr(text))
            .font(.serif(22))
            .foregroundStyle(Color.ink)
            .multilineTextAlignment(.leading)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.top, 8)
            .accessibilityAddTraits(.isHeader)
    }
}
