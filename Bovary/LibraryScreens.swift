import SwiftUI

// MARK: - Themes

struct AppTheme {
    let name: String
    let ground: Color
    let text: Color

    static let all: [AppTheme] = [
        AppTheme(name: "Cream", ground: Color(hex: 0xFFF8F4), text: Color(hex: 0x1B1A2E)),
        AppTheme(name: "Night", ground: Color(hex: 0x1B1A2E), text: Color(hex: 0xFFF8F4)),
        AppTheme(name: "Blue", ground: Color(hex: 0x0A5CFF), text: .white),
        AppTheme(name: "Coral", ground: Color(hex: 0xF54B40), text: .white),
        AppTheme(name: "Teal", ground: Color(hex: 0x145E61), text: Color(hex: 0xE4F06A)),
        AppTheme(name: "Purple", ground: Color(hex: 0x762C89), text: Color(hex: 0xFFD84A))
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
    private let word = Catalog.featured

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
            Text(tr("Word of the day").uppercased())
                .font(.system(size: 11, weight: .bold))
                .tracking(1.6)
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

    @ObservedObject private var store = UserStore.shared
    @State private var showDetail = false

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Button {
                Haptics.tap()
                showDetail = true
                Analytics.track("word_detail_opened", ["lemma": word.text, "source": Analytics.shared.screen])
            } label: {
                VStack(alignment: .leading, spacing: 4) {
                    Text(word.text).font(.serif(22))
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
                store.toggleFavorite(word.text)
            } label: {
                Image(systemName: store.isFavorite(word.text) ? "heart.fill" : "heart")
                    .font(.system(size: 20))
                    .foregroundStyle(store.isFavorite(word.text) ? Color.brandBlue : Color.ink)
                    .frame(width: 44, height: 44)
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

    var body: some View {
        let entries = store.state.history.filter { Catalog.word(for: $0.lemma) != nil }
        ListScreen(title: "History", isEmpty: entries.isEmpty,
                   emptyMessage: "The words you see will be listed here.") {
            ForEach(entries, id: \.lemma) { entry in
                if let word = Catalog.word(for: entry.lemma) {
                    WordRow(word: word, caption: when(entry.seenAt))
                }
            }
        }
    }

    private func when(_ stamp: String) -> String? {
        guard let date = HistoryScreen.parser.date(from: stamp) else { return nil }
        return HistoryScreen.relative.localizedString(for: date, relativeTo: Date())
    }
}

struct TopicScreen: View {
    let topic: Topic

    var body: some View {
        let words = topic.words
        ListScreen(title: topic.name, isEmpty: words.isEmpty,
                   emptyMessage: "No words in this topic yet.") {
            NavigationLink {
                GameView(mode: .shuffle, title: topic.name, pool: words)
            } label: {
                Text(tr("Practice these %@ words", "\(words.count)"))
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
            ForEach(words) { word in
                WordRow(word: word)
            }
        }
    }
}

// MARK: - Collections

struct CollectionsScreen: View {
    @ObservedObject private var store = UserStore.shared
    @State private var asking = false
    @State private var newName = ""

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
                        Image(systemName: "chevron.right")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundStyle(Color.muted)
                    }
                    .foregroundStyle(Color.ink)
                    .padding(16)
                    .card()
                    .contentShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                }
                .buttonStyle(PressStyle())
            }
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
                Button(role: .destructive) {
                    store.deleteCollection(collectionID)
                    dismiss()
                } label: {
                    Image(systemName: "trash")
                }
                .accessibilityLabel(tr("Delete collection"))
            }
        }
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
                        Text(entry.partOfSpeech.isEmpty ? entry.definition : "(\(entry.partOfSpeech)) \(entry.definition)")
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
    @ObservedObject private var language = LanguageStore.shared
    @State private var name = ""

    private var version: String {
        Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? ""
    }

    var body: some View {
        Form {
            Section(tr("You")) {
                TextField(tr("Your name"), text: $name)
                    .onSubmit { store.setName(name) }
            }
            Section(tr("App")) {
                Picker(tr("Language"), selection: Binding(get: { language.language },
                                                          set: { language.choose($0) })) {
                    ForEach(AppLanguage.allCases) { option in
                        Text(option.name).tag(option)
                    }
                }
                NavigationLink(tr("Reminders")) { RemindersScreen() }
                NavigationLink(tr("Voices")) { VoiceScreen() }
                NavigationLink(tr("Themes")) { ThemesScreen() }
                NavigationLink(tr("App icon")) { IconScreen() }
            }
            AccountSection()
            Section {
                Link(tr("Terms & Conditions"), destination: Links.terms)
                Link(tr("Privacy Policy"), destination: Links.privacy)
            }
            Section {
                Button(tr("Replay the onboarding")) {
                    Haptics.tap()
                    Analytics.track("onboarding_replayed")
                    withAnimation(.easeInOut(duration: 0.5)) {
                        hasOnboarded = false
                    }
                }
            } footer: {
                Text(tr("Bovary %@", "\(version)"))
            }
        }
        .scrollContentBackground(.hidden)
        .background(Color.cream)
        .tint(Color.brandBlue)
        .navigationTitle(tr("Settings"))
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            name = store.state.displayName
            Haptics.page()
        }
        .trackScreen("settings")
        .onDisappear { store.setName(name) }
    }
}

/// Sign in with Apple or Google, or sign out and delete the account.
private struct AccountSection: View {
    @State private var hasAccount = Backend.shared.hasAccount
    @State private var email = Backend.shared.accountEmail
    @State private var busy = false
    @State private var failed = false
    @State private var confirmingDelete = false

    var body: some View {
        Section {
            if hasAccount {
                Text(email.map { tr("Signed in as %@", $0) } ?? tr("Your progress is backed up."))
                    .foregroundStyle(Color.muted)
                Button(tr("Sign out")) {
                    run { await Backend.shared.signOut() }
                }
                Button(tr("Delete account"), role: .destructive) {
                    confirmingDelete = true
                }
            } else {
                Button(tr("Continue with Apple")) {
                    run { try await Backend.shared.signIn(with: .apple) }
                }
                Button(tr("Continue with Google")) {
                    run { try await Backend.shared.signIn(with: .google) }
                }
            }
        } header: {
            Text(tr("Account"))
        } footer: {
            if !hasAccount {
                Text(tr("Sign in to find your progress on all your devices."))
            }
        }
        .disabled(busy)
        .alert(tr("Sign-in failed. Please try again."), isPresented: $failed) {
            Button(tr("OK"), role: .cancel) {}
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

    private func run(_ action: @escaping () async throws -> Void) {
        Haptics.tap()
        busy = true
        Task { @MainActor in
            do {
                try await action()
            } catch {
                failed = !Backend.isCancellation(error)
            }
            hasAccount = Backend.shared.hasAccount
            email = Backend.shared.accountEmail
            busy = false
        }
    }
}
