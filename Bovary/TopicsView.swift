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
        return Topic.all.filter { $0.name.localizedCaseInsensitiveContains(trimmed) }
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
                            NavigationLink {
                                TopicScreen(topic: topic)
                            } label: {
                                TopicTile(topic: topic)
                            }
                            .buttonStyle(PressStyle())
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

struct TopicTile: View {
    let topic: Topic

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            FillImage(name: topic.image)
                .frame(height: 124)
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

/// Stand-in for screens that are not designed yet. Keeps navigation real.
struct PlaceholderScreen: View {
    let title: String

    var body: some View {
        ZStack {
            Color.cream.ignoresSafeArea()
            Text(tr("Coming soon"))
                .font(.serif(22, weight: .medium))
                .foregroundStyle(Color.muted)
        }
        .navigationTitle(tr(title))
        .navigationBarTitleDisplayMode(.inline)
        .onAppear { Haptics.page() }
        .trackScreen("placeholder: \(title)")
    }
}
