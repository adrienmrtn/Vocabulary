import SwiftUI

/// The Explore tab: the member's lists, the topics, and since 1.1 every
/// lesson by kind (words, great speeches, famous quotations), narrowed by a
/// row of filters and by the search field.
struct TopicsView: View {
    @State private var query = ""
    @State private var filter: ExploreFilter = .all
    /// The lesson opened from a list.
    @State private var reading: Lesson?
    /// The lessons already read, read again each time a lesson closes.
    @State private var readIDs: Set<String> = LessonProgress.read

    private let columns = [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)]
    private let shortcuts: [(title: String, image: String)] = [
        ("Favorites", "iso_favorites"),
        ("Collections", "iso_collections"),
        ("Your own words", "iso_words"),
        ("History", "iso_history")
    ]

    private var topics: [Topic] {
        let trimmed = query.trimmingCharacters(in: .whitespaces)
        guard !trimmed.isEmpty else { return Topic.all }
        // The name as the member reads it, whatever its case and accents.
        return Topic.all.filter {
            tr($0.name).localizedStandardContains(trimmed) || $0.name.localizedStandardContains(trimmed)
        }
    }

    /// The filters with something behind them: a language whose lessons have
    /// no quotation yet shows no "Quotes".
    private var filters: [ExploreFilter] {
        ExploreFilter.allCases.filter { option in
            guard let kind = option.kind else { return true }
            return !LessonCatalog.of(kind).isEmpty
        }
    }

    /// The lessons of a kind that match the search, by title, author or meaning.
    private func lessons(_ kind: Lesson.Kind) -> [Lesson] {
        let all = LessonCatalog.of(kind)
        let trimmed = query.trimmingCharacters(in: .whitespaces)
        guard !trimmed.isEmpty else { return all }
        return all.filter {
            $0.title.localizedStandardContains(trimmed) || $0.hand.localizedStandardContains(trimmed)
                || ($0.definition ?? "").localizedStandardContains(trimmed)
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
                    .frame(height: 50)
                    .background(Capsule().fill(Color.white))
                    .overlay(Capsule().strokeBorder(Color.line.opacity(0.8), lineWidth: 1))
                    .shadow(color: Color.ink.opacity(0.05), radius: 12, y: 5)
                    .rise(0.04)
                    FilterChips(options: filters, selection: $filter,
                                title: { $0.title }, art: { $0.art })
                        .rise(0.06)
                    content
                }
                .foregroundStyle(Color.ink)
                .padding(.horizontal, 20)
                .padding(.bottom, 24)
            }
            .tabRoot()
            .fullScreenCover(item: $reading, onDismiss: { readIDs = LessonProgress.read }) { lesson in
                LessonView(lesson: lesson)
            }
            .onAppear { readIDs = LessonProgress.read }
            .onChange(of: filter) { old, new in
                Analytics.track("explore_filter_changed", ["filter": new.rawValue, "before": old.rawValue])
            }
        }
    }

    /// What the chosen filter shows.
    @ViewBuilder
    private var content: some View {
        if let kind = filter.kind {
            lessonList(kind)
        } else if filter == .topics {
            topicGrid
        } else {
            everything
        }
    }

    /// Everything: the member's lists, the topics, then a row of each kind of lesson.
    private var everything: some View {
        VStack(spacing: 16) {
            LazyVGrid(columns: columns, spacing: 10) {
                ForEach(shortcuts, id: \.title) { shortcut in
                    NavigationLink {
                        destination(for: shortcut.title)
                    } label: {
                        HStack(spacing: 10) {
                            FitImage(name: shortcut.image)
                                .frame(width: 46, height: 46)
                            Text(tr(shortcut.title))
                                .font(.system(size: 16, weight: .medium))
                                .foregroundStyle(Color.ink)
                                .multilineTextAlignment(.leading)
                                .lineLimit(2)
                                .minimumScaleFactor(0.85)
                            Spacer(minLength: 0)
                        }
                        .padding(.leading, 8)
                        .padding(.trailing, 10)
                        .frame(height: 64)
                        .card()
                        .contentShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                    }
                    .buttonStyle(PressStyle())
                }
            }
            .rise(0.08)

            SectionTitle(text: "About ourselves")
                .rise(0.12)

            topicGrid

            carousel("Great speeches", kind: .speech, more: .speeches)
                .rise(0.2)
            carousel("Famous quotes", kind: .quote, more: .quotes)
                .rise(0.24)
        }
    }

    private var topicGrid: some View {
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

    /// A row of lessons of one kind that scrolls sideways, and the way to all of them.
    @ViewBuilder
    private func carousel(_ title: String, kind: Lesson.Kind, more: ExploreFilter) -> some View {
        let items = lessons(kind)
        if !items.isEmpty {
            VStack(alignment: .leading, spacing: 10) {
                HStack(alignment: .lastTextBaseline) {
                    SectionTitle(text: title)
                    Button {
                        Haptics.select()
                        withAnimation(.easeInOut(duration: 0.2)) { filter = more }
                    } label: {
                        Text(tr("See all"))
                            .font(.figtree(15, .semibold))
                            .foregroundStyle(Color.brandBlue)
                            .fixedSize()
                    }
                    .buttonStyle(PressStyle())
                }
                ScrollView(.horizontal) {
                    LazyHStack(spacing: 10) {
                        ForEach(items) { lesson in
                            Button {
                                open(lesson, source: "explore_row")
                            } label: {
                                LessonCard(lesson: lesson, read: readIDs.contains(lesson.id))
                            }
                            .buttonStyle(PressStyle())
                        }
                    }
                    .padding(.horizontal, 20)
                }
                .scrollIndicators(.hidden)
                .padding(.horizontal, -20)
            }
        }
    }

    /// Every lesson of one kind, one under the other.
    @ViewBuilder
    private func lessonList(_ kind: Lesson.Kind) -> some View {
        let items = lessons(kind)
        if items.isEmpty {
            VStack(spacing: 12) {
                Image("mascot_think")
                    .resizable()
                    .scaledToFit()
                    .frame(height: 150)
                    .accessibilityHidden(true)
                Text(tr("Nothing here yet"))
                    .font(.serif(20, weight: .medium))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.center)
            }
            .padding(.top, 30)
            .frame(maxWidth: .infinity)
        } else {
            LazyVStack(spacing: 10) {
                ForEach(items) { lesson in
                    Button {
                        open(lesson, source: "explore_list")
                    } label: {
                        LessonRow(lesson: lesson, read: readIDs.contains(lesson.id))
                    }
                    .buttonStyle(PressStyle())
                }
            }
        }
    }

    private func open(_ lesson: Lesson, source: String) {
        Haptics.tap()
        Analytics.track("lesson_opened", ["id": lesson.id, "kind": lesson.kind.rawValue, "source": source])
        reading = lesson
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
        VStack(alignment: .leading, spacing: 4) {
            FitImage(name: topic.art)
                .frame(maxWidth: .infinity)
                .frame(height: 104)
            Text(tr(topic.name))
                .font(.serif(18))
                .foregroundStyle(Color.ink)
                .multilineTextAlignment(.leading)
                .lineLimit(2, reservesSpace: true)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.horizontal, 12)
        .padding(.top, 10)
        .padding(.bottom, 12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .overlay(alignment: .topTrailing) {
            if topic.isLocked {
                LockBadge()
                    .padding(8)
            }
        }
        .card()
        .contentShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
    }
}

/// The serif title that opens a group of cards on a tab. The key is translated here.
struct SectionTitle: View {
    let text: String

    var body: some View {
        Text(tr(text))
            .font(.serif(24))
            .foregroundStyle(Color.ink)
            .multilineTextAlignment(.leading)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.top, 12)
            .accessibilityAddTraits(.isHeader)
    }
}
