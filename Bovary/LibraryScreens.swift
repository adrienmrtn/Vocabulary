import SwiftUI

// MARK: - Themes

struct AppTheme {
    let name: String
    let ground: Color
    let text: Color

    static let all: [AppTheme] = [
        // The 1.0.2 palette. The first, white, is the default of the feed.
        AppTheme(name: "White", ground: .white, text: Color(hex: 0x2D2C2B)),
        AppTheme(name: "Night", ground: Color(hex: 0x22408A), text: Color(hex: 0xEAF2FF)),
        AppTheme(name: "Teal", ground: Color(hex: 0x209D90), text: .white),
        AppTheme(name: "Pink", ground: Color(hex: 0xFF5BAC), text: .white),
        AppTheme(name: "Purple", ground: Color(hex: 0x7761F4), text: .white),
        AppTheme(name: "Mustard", ground: Color(hex: 0xFAB128), text: Color(hex: 0x2D2C2B))
    ]

    static func at(_ index: Int) -> AppTheme {
        all[min(max(index, 0), all.count - 1)]
    }
}

/// The word-feed themes. On top, today's word dressed in the chosen theme: it
/// changes colour as a swatch is tapped. Used in onboarding, on the home page
/// and in Profile.
struct ThemeGrid: View {
    @AppStorage("theme") private var theme = 0

    private let columns = Array(repeating: GridItem(.flexible(), spacing: 10), count: 3)
    /// Today's word, the one the widget and the feed show.
    private let word = Catalog.wordOfTheDay()

    var body: some View {
        VStack(spacing: 18) {
            preview(AppTheme.at(theme))
            LazyVGrid(columns: columns, spacing: 14) {
                ForEach(AppTheme.all.indices, id: \.self) { index in
                    swatch(index)
                        .rise(0.06 + Double(index) * 0.04)
                }
            }
        }
    }

    private func preview(_ chosen: AppTheme) -> some View {
        VStack(spacing: 8) {
            Text(tr("Word of the day").uppercased(with: Translations.locale))
                .font(.system(size: 11, weight: .bold))
                .scriptTracking(1.6)
                .opacity(0.7)
            Text(word.text)
                .font(.serif(42))
                .lineLimit(1)
                .minimumScaleFactor(0.6)
            Text(word.definition)
                .font(.serif(17, weight: .medium))
                .multilineTextAlignment(.center)
                .lineLimit(2)
                .opacity(0.9)
        }
        .foregroundStyle(chosen.text)
        .padding(.horizontal, 20)
        .frame(maxWidth: .infinity)
        .frame(height: 180)
        .background(RoundedRectangle(cornerRadius: 28, style: .continuous).fill(chosen.ground))
        .overlay(RoundedRectangle(cornerRadius: 28, style: .continuous).strokeBorder(Color.line, lineWidth: 1.5))
        .shadow(color: Color.ink.opacity(0.12), radius: 16, y: 10)
        .accessibilityHidden(true)
    }

    private func swatch(_ index: Int) -> some View {
        let item = AppTheme.all[index]
        let on = index == theme
        return Button {
            Haptics.select()
            withAnimation(.spring(response: 0.38, dampingFraction: 0.7)) {
                Analytics.track("theme_changed", ["theme": index, "before": theme])
                theme = index
            }
            Backend.shared.scheduleSync()
        } label: {
            VStack(spacing: 8) {
                RoundedRectangle(cornerRadius: 18, style: .continuous)
                    .fill(item.ground)
                    .frame(height: 84)
                    .overlay(Text(verbatim: "Aa").font(.serif(26)).foregroundStyle(item.text))
                    .overlay(
                        RoundedRectangle(cornerRadius: 18, style: .continuous)
                            .strokeBorder(Color.line, lineWidth: 1.5)
                    )
                    // The ring sits outside the swatch, so it shows on every colour.
                    .padding(4)
                    .overlay(
                        RoundedRectangle(cornerRadius: 22, style: .continuous)
                            .strokeBorder(Color.brandBlue, lineWidth: on ? 2.5 : 0)
                    )
                    .overlay(alignment: .topTrailing) {
                        if on {
                            Image(systemName: "checkmark.circle.fill")
                                .font(.system(size: 21))
                                .foregroundStyle(Color.white, Color.brandBlue)
                                .offset(x: 6, y: -6)
                                .transition(.scale(scale: 0.3).combined(with: .opacity))
                        }
                    }
                    .scaleEffect(on ? 1 : 0.93)
                Text(tr(item.name))
                    .font(.system(size: 13, weight: on ? .bold : .medium))
                    .foregroundStyle(on ? Color.ink : Color.muted)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(PressStyle())
        .accessibilityLabel(tr("%@ theme", "\(item.name)"))
        .accessibilityAddTraits(on ? .isSelected : [])
    }
}

struct ThemesScreen: View {
    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                Text(tr("The theme colours the Words tab."))
                    .font(.system(size: 15))
                    .foregroundStyle(Color.muted)
                    .frame(maxWidth: .infinity, alignment: .leading)
                ThemeGrid()
            }
            .padding(20)
        }
        .background(Color.cream)
        .navigationTitle(tr("Themes"))
        .navigationBarTitleDisplayMode(.inline)
        .onAppear { Haptics.page() }
        .trackScreen("themes")
    }
}

// MARK: - Word lists

/// One catalogue word in a list: tap for the detail sheet, heart to favourite.
struct WordRow: View {
    let word: Word
    var caption: String? = nil
    /// In a topic: a green tick on the words already met.
    var showsRead = false

    @ObservedObject private var store = UserStore.shared
    @State private var showDetail = false
    @State private var showCollections = false

    var body: some View {
        HStack(alignment: .top, spacing: 4) {
            Button {
                Haptics.tap()
                showDetail = true
                Analytics.track("word_detail_opened", ["lemma": word.text, "source": Analytics.shared.screen])
            } label: {
                VStack(alignment: .leading, spacing: 4) {
                    HStack(spacing: 8) {
                        Text(word.text).font(.serif(22))
                        if showsRead, store.state.history.contains(where: { $0.lemma == word.text })
                            || LessonProgress.read.contains(word.text) {
                            ReadTick()
                        }
                    }
                    Text(word.definition)
                        .font(.system(size: 15))
                        .multilineTextAlignment(.leading)
                    if let caption {
                        Text(tr(caption))
                            .font(.system(size: 13))
                            .foregroundStyle(Color.muted)
                    }
                }
                .foregroundStyle(Color.ink)
                .frame(maxWidth: .infinity, alignment: .leading)
                .contentShape(Rectangle())
            }
            .buttonStyle(PressStyle())
            Button {
                Haptics.tap()
                showCollections = true
            } label: {
                Image(systemName: store.isSaved(word.text) ? "bookmark.fill" : "bookmark")
                    .font(.system(size: 19))
                    .foregroundStyle(store.isSaved(word.text) ? Color.brandBlue : Color.ink)
                    .frame(width: 40, height: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(PressStyle())
            .accessibilityLabel(tr("Add to a collection"))
            .sheet(isPresented: $showCollections) {
                SaveToCollectionSheet(lemma: word.text)
            }
            Button {
                Haptics.tap()
                store.toggleFavorite(word.text)
            } label: {
                Image(systemName: store.isFavorite(word.text) ? "heart.fill" : "heart")
                    .font(.system(size: 20))
                    .foregroundStyle(store.isFavorite(word.text) ? Color.brandBlue : Color.ink)
                    .frame(width: 40, height: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(PressStyle())
            .accessibilityLabel(tr(store.isFavorite(word.text) ? "Remove from favorites" : "Add to favorites"))
        }
        .padding(.leading, 16)
        .padding(.trailing, 6)
        .padding(.vertical, 12)
        .card()
        .sheet(isPresented: $showDetail) {
            WordDetailView(word: word)
                .presentationDetents([.medium, .large])
        }
    }
}

/// The frame shared by the list screens: cream ground, inline title, an empty message.
struct ListScreen<Content: View>: View {
    let title: String
    let isEmpty: Bool
    let emptyMessage: String
    @ViewBuilder let content: () -> Content

    var body: some View {
        ScrollView {
            if isEmpty {
                Text(tr(emptyMessage))
                    .font(.serif(20, weight: .medium))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.horizontal, 32)
                    .padding(.top, 120)
                    .frame(maxWidth: .infinity)
            } else {
                LazyVStack(spacing: 10) {
                    content()
                }
                .padding(.horizontal, 20)
                .padding(.vertical, 16)
            }
        }
        .background(Color.cream)
        .navigationTitle(tr(title))
        .navigationBarTitleDisplayMode(.inline)
        .onAppear { Haptics.page() }
        .trackScreen("list: \(title)", ["empty": isEmpty])
    }
}

struct FavoritesScreen: View {
    @ObservedObject private var store = UserStore.shared

    var body: some View {
        let words = store.state.favorites.compactMap { Catalog.word(for: $0) }
        ListScreen(title: "Favorites", isEmpty: words.isEmpty,
                   emptyMessage: "Tap the heart on a word to keep it here.") {
            ForEach(words) { word in
                WordRow(word: word)
            }
        }
    }
}

struct HistoryScreen: View {
    @ObservedObject private var store = UserStore.shared

    private static let parser = ISO8601DateFormatter()
    private static let relative: RelativeDateTimeFormatter = {
        let formatter = RelativeDateTimeFormatter()
        formatter.unitsStyle = .full
        return formatter
    }()

    /// The list of the words seen, or "Test me": each word alone, its meaning
    /// shown on a tap.
    private enum Mode: String, CaseIterable, Hashable {
        case list, test

        var title: String { self == .list ? "All words" : "Test me" }
        var art: String { self == .list ? "obj_books" : "obj_lorgnette" }
    }

    @State private var mode: Mode

    /// From Profile's "Test me", the screen opens on the cards.
    init(startInTest: Bool = false) {
        _mode = State(initialValue: startInTest ? .test : .list)
    }

    var body: some View {
        let entries = store.state.history.filter { Catalog.word(for: $0.lemma) != nil }
        VStack(spacing: 0) {
            if !entries.isEmpty {
                FilterChips(options: Mode.allCases, selection: $mode,
                            title: { $0.title }, art: { $0.art })
                    .padding(.horizontal, 20)
                    .padding(.top, 10)
                    .padding(.bottom, 4)
            }
            if mode == .test, !entries.isEmpty {
                HistoryFlashcards(words: entries.compactMap { Catalog.word(for: $0.lemma) })
                    .trackScreen("history_test")
            } else {
                ListScreen(title: "History", isEmpty: entries.isEmpty,
                           emptyMessage: "The words you see will be listed here.") {
                    ForEach(entries, id: \.lemma) { entry in
                        if let word = Catalog.word(for: entry.lemma) {
                            WordRow(word: word, caption: when(entry.seenAt))
                        }
                    }
                }
            }
        }
        .background(Color.cream)
        .navigationTitle(tr("History"))
        .navigationBarTitleDisplayMode(.inline)
        .onChange(of: mode) { _, new in
            Analytics.track("history_mode_changed", ["mode": new.rawValue])
        }
    }

    private func when(_ stamp: String) -> String? {
        guard let date = HistoryScreen.parser.date(from: stamp) else { return nil }
        return HistoryScreen.relative.localizedString(for: date, relativeTo: Date())
    }
}

struct TopicScreen: View {
    let topic: Topic

    @ObservedObject private var subscriptions = Subscriptions.shared

    var body: some View {
        if topic.isLocked {
            // However the screen was reached, a topic kept for subscribers stays closed.
            LockedTopicNotice()
                .navigationTitle(tr(topic.name))
                .navigationBarTitleDisplayMode(.inline)
        } else {
            list
        }
    }

    private var list: some View {
        let words = topic.words
        return ListScreen(title: topic.name, isEmpty: words.isEmpty,
                          emptyMessage: "No words in this topic yet.") {
            // No button when there is nothing to ask.
            if GameView.canPlay(pool: words) {
                NavigationLink {
                    GameView(mode: .shuffle, title: topic.name, pool: words, topic: topic)
                } label: {
                    // "these 1 words" reads wrong: a single word gets the plain verb.
                    Text(words.count == 1 ? tr("Practice this word") : tr("Practice these %@ words", "\(words.count)"))
                        .font(.system(size: 18, weight: .semibold))
                        .foregroundStyle(.white)
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                        .padding(.horizontal, 16)
                        .frame(maxWidth: .infinity)
                        .frame(height: 60)
                        .background(Capsule().fill(Color.brandBlue))
                        .contentShape(Capsule())
                }
                .buttonStyle(PressStyle())
            }
            ForEach(words) { word in
                WordRow(word: word, showsRead: true)
            }
        }
    }
}

// MARK: - Collections

struct CollectionsScreen: View {
    @ObservedObject private var store = UserStore.shared
    @State private var asking = false
    @State private var newName = ""
    /// The collection the context menu was opened on.
    @State private var target = ""
    @State private var renaming = false
    @State private var deleting = false
    @State private var editedName = ""

    var body: some View {
        ListScreen(title: "Collections", isEmpty: store.state.collections.isEmpty,
                   emptyMessage: "Group words your own way. Tap + to make your first collection.") {
            ForEach(store.state.collections) { collection in
                NavigationLink {
                    CollectionScreen(collectionID: collection.id)
                } label: {
                    HStack {
                        VStack(alignment: .leading, spacing: 4) {
                            Text(tr(collection.name))
                                .font(.serif(22))
                                .multilineTextAlignment(.leading)
                            Text(collection.words.count == 1 ? tr("1 word") : tr("%@ words", "\(collection.words.count)"))
                                .font(.system(size: 14))
                                .foregroundStyle(Color.muted)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        Image(systemName: "chevron.forward")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundStyle(Color.muted)
                    }
                    .foregroundStyle(Color.ink)
                    .padding(16)
                    .card()
                    .contentShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                }
                .buttonStyle(PressStyle())
                .contextMenu {
                    Button {
                        target = collection.id
                        editedName = tr(collection.name)
                        renaming = true
                    } label: {
                        Label(tr("Rename"), systemImage: "pencil")
                    }
                    Button(role: .destructive) {
                        target = collection.id
                        deleting = true
                    } label: {
                        Label(tr("Delete"), systemImage: "trash")
                    }
                }
            }
        }
        .alert(tr("Rename"), isPresented: $renaming) {
            TextField(tr("New name"), text: $editedName)
            Button(tr("Save")) {
                store.renameCollection(target, to: editedName)
                Haptics.success()
            }
            Button(tr("Cancel"), role: .cancel) {}
        }
        .alert(tr("Delete this collection?"), isPresented: $deleting) {
            Button(tr("Delete"), role: .destructive) {
                store.deleteCollection(target)
                Haptics.success()
            }
            Button(tr("Cancel"), role: .cancel) {}
        }
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    newName = ""
                    asking = true
                } label: {
                    Image(systemName: "plus")
                }
                .accessibilityLabel(tr("New collection"))
            }
        }
        .alert(tr("New collection"), isPresented: $asking) {
            TextField(tr("Name"), text: $newName)
            Button(tr("Create")) {
                store.addCollection(named: newName)
                Haptics.success()
            }
            Button(tr("Cancel"), role: .cancel) {}
        }
    }
}

struct CollectionScreen: View {
    let collectionID: String

    @ObservedObject private var store = UserStore.shared
    @Environment(\.dismiss) private var dismiss
    @State private var renaming = false
    @State private var deleting = false
    @State private var editedName = ""

    var body: some View {
        let collection = store.state.collections.first { $0.id == collectionID }
        let words = (collection?.words ?? []).compactMap { Catalog.word(for: $0) }
        ListScreen(title: collection?.name ?? "Collection", isEmpty: words.isEmpty,
                   emptyMessage: "Tap the bookmark on a word to save it, or add words from any list.") {
            ForEach(words) { word in
                WordRow(word: word)
                    .contextMenu {
                        Button(tr("Remove from collection"), role: .destructive) {
                            store.remove(word.text, fromCollection: collectionID)
                        }
                    }
            }
        }
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Menu {
                    Button {
                        editedName = tr(collection?.name ?? "")
                        renaming = true
                    } label: {
                        Label(tr("Rename"), systemImage: "pencil")
                    }
                    Button(role: .destructive) {
                        deleting = true
                    } label: {
                        Label(tr("Delete collection"), systemImage: "trash")
                    }
                } label: {
                    Image(systemName: "ellipsis.circle")
                }
                .accessibilityLabel(tr("Collection"))
            }
        }
        .alert(tr("Rename"), isPresented: $renaming) {
            TextField(tr("New name"), text: $editedName)
            Button(tr("Save")) {
                store.renameCollection(collectionID, to: editedName)
                Haptics.success()
            }
            Button(tr("Cancel"), role: .cancel) {}
        }
        .alert(tr("Delete this collection?"), isPresented: $deleting) {
            Button(tr("Delete"), role: .destructive) {
                store.deleteCollection(collectionID)
                Haptics.success()
                dismiss()
            }
            Button(tr("Cancel"), role: .cancel) {}
        }
    }
}

/// The sheet behind every bookmark: the member's collections, ticked when the
/// word is in them. A tap puts the word in or takes it out; the last row makes
/// a new collection and puts the word in it.
struct SaveToCollectionSheet: View {
    let lemma: String

    @ObservedObject private var store = UserStore.shared
    @Environment(\.dismiss) private var dismiss
    @State private var asking = false
    @State private var newName = ""

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 10) {
                    ForEach(store.state.collections) { collection in
                        row(collection)
                    }
                    Button {
                        Haptics.tap()
                        newName = ""
                        asking = true
                    } label: {
                        ChoicePill(text: tr("New collection"), fill: Color.blueTint, stroke: Color.blueTint) {
                            Image(systemName: "plus")
                                .font(.system(size: 18, weight: .semibold))
                                .foregroundStyle(Color.brandBlue)
                                .frame(width: 26, height: 26)
                        }
                    }
                    .buttonStyle(PressStyle())
                }
                .padding(20)
            }
            .background(Color.cream)
            .navigationTitle(tr("Add to a collection"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(tr("Done")) { dismiss() }
                }
            }
            .alert(tr("New collection"), isPresented: $asking) {
                TextField(tr("Name"), text: $newName)
                Button(tr("Create")) {
                    if let id = store.addCollection(named: newName) {
                        store.toggleSaved(lemma, in: id)
                        Haptics.success()
                    }
                }
                Button(tr("Cancel"), role: .cancel) {}
            }
        }
        .tint(Color.brandBlue)
        .presentationDetents([.medium, .large])
    }

    private func row(_ collection: WordCollection) -> some View {
        let on = store.isSaved(lemma, in: collection.id)
        let count = collection.words.count
        return Button {
            Haptics.select()
            store.toggleSaved(lemma, in: collection.id)
        } label: {
            ChoicePill(text: tr(collection.name),
                       hint: count == 1 ? tr("1 word") : tr("%@ words", "\(count)"),
                       fill: on ? Color.blueTint : Color.mist,
                       stroke: on ? Color.brandBlue : Color.clear,
                       strokeWidth: on ? 2 : 1.5) {
                ChoiceMark(on: on, multiple: true)
            }
        }
        .buttonStyle(PressStyle())
        .accessibilityAddTraits(on ? .isSelected : [])
    }
}

// MARK: - Own words

struct OwnWordsScreen: View {
    @ObservedObject private var store = UserStore.shared
    @State private var adding = false

    var body: some View {
        ListScreen(title: "Your own words", isEmpty: store.state.customWords.isEmpty,
                   emptyMessage: "Met a word somewhere? Tap + to add it with your own definition.") {
            ForEach(store.state.customWords) { entry in
                VStack(alignment: .leading, spacing: 4) {
                    Text(entry.word).font(.serif(22))
                    if !entry.definition.isEmpty {
                        Text(entry.partOfSpeech.isEmpty ? entry.definition : "(\(tr(entry.partOfSpeech))) \(entry.definition)")
                            .font(.system(size: 15))
                    }
                }
                .foregroundStyle(Color.ink)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(16)
                .card()
                .contextMenu {
                    Button(tr("Delete"), role: .destructive) {
                        store.deleteCustomWord(entry.id)
                    }
                }
            }
        }
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    adding = true
                } label: {
                    Image(systemName: "plus")
                }
                .accessibilityLabel(tr("Add a word"))
            }
        }
        .sheet(isPresented: $adding) {
            AddWordSheet()
                .presentationDetents([.medium])
        }
    }
}

struct AddWordSheet: View {
    @Environment(\.dismiss) private var dismiss
    @State private var word = ""
    @State private var definition = ""
    @State private var partOfSpeech = "n."

    private let parts = ["n.", "v.", "adj.", "adv."]

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField(tr("Word"), text: $word)
                        .textInputAutocapitalization(.never)
                    TextField(tr("Definition"), text: $definition, axis: .vertical)
                    Picker(tr("Part of speech"), selection: $partOfSpeech) {
                        ForEach(parts, id: \.self) { part in
                            Text(tr(part)).tag(part)
                        }
                    }
                    .pickerStyle(.segmented)
                }
            }
            .navigationTitle(tr("Add a word"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(tr("Cancel")) { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(tr("Save")) {
                        UserStore.shared.addCustomWord(word, partOfSpeech: partOfSpeech, definition: definition)
                        Haptics.success()
                        dismiss()
                    }
                    .disabled(word.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
        }
    }
}

// MARK: - Settings

struct SettingsScreen: View {
    @ObservedObject private var store = UserStore.shared
    @AppStorage("hasOnboarded") private var hasOnboarded = true
    @AppStorage("iconCharacter") private var iconCharacter = 0
    @AppStorage("iconBackground") private var iconBackground = 0
    @ObservedObject private var language = LanguageStore.shared
    @State private var name = ""
    @FocusState private var editingName: Bool

    private var version: String {
        Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? ""
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 24) {
                nameCard
                    .rise(0.02)
                SettingsGroup(title: "App") {
                    languageRow
                    SettingsDivider()
                    NavigationLink { RemindersScreen() } label: {
                        SettingsRow(symbol: "bell.fill", title: "Reminders") { SettingsChevron() }
                    }
                    .buttonStyle(PressStyle())
                    SettingsDivider()
                    NavigationLink { VoiceScreen() } label: {
                        SettingsRow(symbol: "waveform", title: "Voices") { SettingsChevron() }
                    }
                    .buttonStyle(PressStyle())
                    SettingsDivider()
                    NavigationLink { ThemesScreen() } label: {
                        SettingsRow(symbol: "paintpalette.fill", title: "Themes") { SettingsChevron() }
                    }
                    .buttonStyle(PressStyle())
                    SettingsDivider()
                    NavigationLink { IconScreen() } label: {
                        SettingsRow(symbol: "app.badge.fill", title: "App icon") { SettingsChevron() }
                    }
                    .buttonStyle(PressStyle())
                }
                .rise(0.06)
                SubscriptionSection()
                    .rise(0.1)
                AccountSection()
                    .rise(0.14)
                SettingsGroup(title: "Help") {
                    linkRow("questionmark.circle.fill", "Support", Links.support)
                    SettingsDivider()
                    linkRow("lightbulb.fill", "Suggest a feature", Links.suggest)
                    SettingsDivider()
                    NavigationLink { RateScreen() } label: {
                        SettingsRow(symbol: "star.fill", title: "Rate Bovary") { SettingsChevron() }
                    }
                    .buttonStyle(PressStyle())
                    SettingsDivider()
                    linkRow("doc.text.fill", "Terms & Conditions", Links.terms)
                    SettingsDivider()
                    linkRow("hand.raised.fill", "Privacy Policy", Links.privacy)
                }
                .rise(0.18)
                SettingsGroup(title: "Community") {
                    linkRow("megaphone.fill", "Become an ambassador", Links.ambassador)
                }
                .rise(0.2)
                // The studio's other apps, each with what it teaches.
                SettingsGroup(title: "Our other apps") {
                    linkRow("globe.europe.africa.fill", "Sophia – General knowledge", Links.sophia)
                    SettingsDivider()
                    linkRow("paintpalette.fill", "Artura – Learn art", Links.artura)
                }
                .rise(0.22)
                // A tool for testing: only in debug and TestFlight builds, never on the App Store.
                if TestBuild.isActive {
                SettingsGroup(title: nil) {
                    Button {
                        Haptics.tap()
                        Analytics.track("onboarding_replayed")
                        withAnimation(.easeInOut(duration: 0.5)) {
                            hasOnboarded = false
                        }
                    } label: {
                        SettingsRow(symbol: "arrow.counterclockwise", title: "Replay the onboarding") { EmptyView() }
                    }
                    .buttonStyle(PressStyle())
                }
                }
                Text(tr("Bovary %@", "\(version)"))
                    .font(.system(size: 13))
                    .foregroundStyle(Color.muted)
                    .frame(maxWidth: .infinity)
                    .padding(.top, 4)
            }
            .padding(.horizontal, 20)
            .padding(.top, 12)
            .padding(.bottom, 32)
        }
        .scrollDismissesKeyboard(.interactively)
        .background(Color.cream)
        .tint(Color.brandBlue)
        .navigationTitle(tr("Settings"))
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            name = store.state.displayName
            Haptics.page()
        }
        .trackScreen("settings")
        // The name can change under the field: erasing the data empties it.
        .onChange(of: store.state.displayName) { _, new in
            name = new
        }
        .onDisappear {
            if name != store.state.displayName {
                store.setName(name)
            }
        }
    }

    /// The member's icon and the name the app calls them by.
    private var nameCard: some View {
        HStack(spacing: 14) {
            IconTile(character: min(max(iconCharacter, 0), IconOptions.characters.count - 1),
                     background: min(max(iconBackground, 0), IconOptions.backgrounds.count - 1))
                .frame(width: 56, height: 56)
            VStack(alignment: .leading, spacing: 2) {
                Text(tr("Your name"))
                    .font(.system(size: 12, weight: .medium))
                    .foregroundStyle(Color.muted)
                TextField(tr("Your name"), text: $name)
                    .font(.serif(24))
                    .foregroundStyle(Color.ink)
                    .textContentType(.givenName)
                    .submitLabel(.done)
                    .focused($editingName)
                    .onSubmit { store.setName(name) }
            }
            Image(systemName: "pencil")
                .font(.system(size: 15, weight: .semibold))
                .foregroundStyle(Color.brandBlue)
                .frame(width: 36, height: 36)
                .background(Circle().fill(Color.blueTint))
                .opacity(editingName ? 0 : 1)
                .accessibilityHidden(true)
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .card(radius: 22)
        .contentShape(Rectangle())
        .onTapGesture { editingName = true }
    }

    /// The language, chosen from a menu: the whole app follows at once.
    private var languageRow: some View {
        Menu {
            ForEach(AppLanguage.allCases) { option in
                Button {
                    Haptics.select()
                    language.choose(option)
                } label: {
                    if option == language.language {
                        Label(option.name, systemImage: "checkmark")
                    } else {
                        Text(option.name)
                    }
                }
            }
        } label: {
            SettingsRow(symbol: "globe", title: "Language") {
                HStack(spacing: 6) {
                    Text(verbatim: "\(language.language.flag) \(language.language.name)")
                        .font(.system(size: 15))
                        .foregroundStyle(Color.muted)
                        .lineLimit(1)
                    Image(systemName: "chevron.up.chevron.down")
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(Color.muted)
                }
            }
        }
        .buttonStyle(PressStyle())
    }

    private func linkRow(_ symbol: String, _ title: String, _ url: URL) -> some View {
        Link(destination: url) {
            SettingsRow(symbol: symbol, title: title) {
                Image(systemName: "arrow.up.forward")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(Color.muted)
            }
        }
        .buttonStyle(PressStyle())
        .simultaneousGesture(TapGesture().onEnded {
            Analytics.track("settings_link_opened", ["link": title])
        })
    }
}

// MARK: - Settings pieces

/// A titled card of rows, as every part of Settings is drawn.
private struct SettingsGroup<Content: View>: View {
    /// A key of the strings files, or nil for no title.
    let title: String?
    var footer: String? = nil
    @ViewBuilder let content: () -> Content

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            if let title {
                CardLabel(text: title)
                    .padding(.leading, 6)
            }
            VStack(spacing: 0) {
                content()
            }
            .card(radius: 20)
            if let footer {
                Text(tr(footer))
                    .font(.system(size: 13))
                    .foregroundStyle(Color.muted)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.horizontal, 6)
            }
        }
    }
}

/// One line of a group: a coloured symbol, its name, and what sits at its end.
private struct SettingsRow<Trailing: View>: View {
    let symbol: String
    /// A key of the strings files.
    let title: String
    var destructive: Bool = false
    @ViewBuilder let trailing: () -> Trailing

    static var red: Color { Color(hex: 0xD93A2B) }

    var body: some View {
        let tint = destructive ? Self.red : Color.brandBlue
        HStack(spacing: 14) {
            Image(systemName: symbol)
                .font(.system(size: 15, weight: .semibold))
                .foregroundStyle(tint)
                .frame(width: 34, height: 34)
                .background(RoundedRectangle(cornerRadius: 10, style: .continuous).fill(tint.opacity(0.12)))
            Text(tr(title))
                .font(.system(size: 16, weight: .medium))
                .foregroundStyle(destructive ? Self.red : Color.ink)
                .multilineTextAlignment(.leading)
                .fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 8)
            trailing()
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 8)
        .frame(minHeight: 58)
        .contentShape(Rectangle())
    }
}

private struct SettingsDivider: View {
    var body: some View {
        Rectangle()
            .fill(Color.line)
            .frame(height: 1)
            .padding(.leading, 62)
    }
}

private struct SettingsChevron: View {
    var body: some View {
        Image(systemName: "chevron.forward")
            .font(.system(size: 13, weight: .semibold))
            .foregroundStyle(Color.muted)
    }
}

/// Find the subscription again after a reinstall or on a new device. The
/// App Store lets the member manage or cancel it from their Apple account.
private struct SubscriptionSection: View {
    @State private var busy = false
    @State private var result = ""
    @State private var showResult = false

    var body: some View {
        SettingsGroup(title: "Subscription") {
            Button {
                restore()
            } label: {
                SettingsRow(symbol: "arrow.clockwise", title: "Restore") {
                    if busy {
                        ProgressView()
                    }
                }
            }
            .buttonStyle(PressStyle())
            .disabled(busy)
        }
        .alert(tr(result), isPresented: $showResult) {
            Button(tr("OK"), role: .cancel) {}
        }
    }

    private func restore() {
        Haptics.tap()
        busy = true
        Analytics.track("restore_started", ["source": "settings"])
        Task { @MainActor in
            let found = await Subscriptions.shared.restore()
            Analytics.track("restore_finished", ["source": "settings", "found": found])
            result = found ? "Your subscription is restored."
                           : "No active subscription was found for this Apple Account."
            busy = false
            showResult = true
            if found {
                Haptics.success()
            } else {
                Haptics.error()
            }
        }
    }
}

/// Sign in with Apple or Google, or sign out and delete the account. Erasing
/// one's data is offered to everyone, signed in or not.
private struct AccountSection: View {
    @State private var hasAccount = Backend.shared.hasAccount
    @State private var email = Backend.shared.accountEmail
    @State private var busy = false
    @State private var failed = false
    @State private var failure = "Something went wrong. Please try again."
    @State private var confirmingDelete = false
    @State private var confirmingErase = false

    var body: some View {
        SettingsGroup(title: "Account",
                      footer: hasAccount ? nil : "Sign in to find your progress on all your devices.") {
            if hasAccount {
                HStack(spacing: 14) {
                    Image(systemName: "checkmark.seal.fill")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundStyle(Color.brandBlue)
                        .frame(width: 34, height: 34)
                        .background(RoundedRectangle(cornerRadius: 10, style: .continuous).fill(Color.blueTint))
                    Text(email.map { tr("Signed in as %@", $0) } ?? tr("Your progress is backed up."))
                        .font(.system(size: 15))
                        .foregroundStyle(Color.muted)
                        .lineLimit(2)
                        .minimumScaleFactor(0.8)
                    Spacer(minLength: 0)
                }
                .padding(.horizontal, 14)
                .frame(minHeight: 58)
                SettingsDivider()
                Button {
                    run { await Backend.shared.signOut() }
                } label: {
                    SettingsRow(symbol: "rectangle.portrait.and.arrow.right", title: "Sign out") { EmptyView() }
                }
                .buttonStyle(PressStyle())
                SettingsDivider()
                Button {
                    Haptics.tap()
                    confirmingDelete = true
                } label: {
                    SettingsRow(symbol: "person.crop.circle.badge.xmark", title: "Delete account",
                                destructive: true) { EmptyView() }
                }
                .buttonStyle(PressStyle())
            } else {
                Button {
                    run(failure: "Sign-in failed. Please try again.") { try await Backend.shared.signIn(with: .apple) }
                } label: {
                    SettingsRow(symbol: "apple.logo", title: "Continue with Apple") { SettingsChevron() }
                }
                .buttonStyle(PressStyle())
                SettingsDivider()
                Button {
                    run(failure: "Sign-in failed. Please try again.") { try await Backend.shared.signIn(with: .google) }
                } label: {
                    SettingsRow(symbol: "g.circle.fill", title: "Continue with Google") { SettingsChevron() }
                }
                .buttonStyle(PressStyle())
            }
            SettingsDivider()
            Button {
                Haptics.tap()
                confirmingErase = true
            } label: {
                SettingsRow(symbol: "trash.fill", title: "Delete my data", destructive: true) {
                    if busy {
                        ProgressView()
                    }
                }
            }
            .buttonStyle(PressStyle())
        }
        .disabled(busy)
        .alert(tr(failure), isPresented: $failed) {
            Button(tr("OK"), role: .cancel) {}
        }
        .alert(tr("Delete my data"), isPresented: $confirmingErase) {
            Button(tr("Delete"), role: .destructive) {
                run { try await Backend.shared.deleteMyData() }
            }
            Button(tr("Cancel"), role: .cancel) {}
        } message: {
            Text(tr("This erases your words, history and progress, on this device and on our servers. It cannot be undone."))
        }
        .alert(tr("Delete account"), isPresented: $confirmingDelete) {
            Button(tr("Delete"), role: .destructive) {
                run { try await Backend.shared.deleteAccount() }
            }
            Button(tr("Cancel"), role: .cancel) {}
        } message: {
            Text(tr("This erases your backed-up progress and cannot be undone."))
        }
    }

    /// `failure` is the key of the message shown if the action throws.
    private func run(failure message: String = "Something went wrong. Please try again.",
                     _ action: @escaping () async throws -> Void) {
        Haptics.tap()
        busy = true
        Task { @MainActor in
            do {
                try await action()
            } catch {
                failure = message
                failed = !Backend.isCancellation(error)
            }
            hasAccount = Backend.shared.hasAccount
            email = Backend.shared.accountEmail
            busy = false
        }
    }
}
