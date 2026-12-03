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
    }
}

// MARK: - Word lists

/// One catalogue word in a list: tap for the detail sheet, heart to favourite.
struct WordRow: View {
    let word: Word
    var caption: String? = nil

    @ObservedObject private var store = UserStore.shared
    @State private var showDetail = false
    @State private var showCollections = false

    var body: some View {
        HStack(alignment: .top, spacing: 4) {
            Button {
                Haptics.tap()
                showDetail = true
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
                       fill: on ? Color.blueTint : Color.white,
                       stroke: on ? Color.brandBlue : Color.line,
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
            SubscriptionSection()
            AccountSection()
            Section {
                Link(tr("Support"), destination: Links.support)
                Link(tr("Terms & Conditions"), destination: Links.terms)
                Link(tr("Privacy Policy"), destination: Links.privacy)
            }
            Section {
                // A tool for testing: it is not in the App Store build.
                #if DEBUG
                Button(tr("Replay the onboarding")) {
                    Haptics.tap()
                    withAnimation(.easeInOut(duration: 0.5)) {
                        hasOnboarded = false
                    }
                }
                #endif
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
}

/// Manage the subscription in the App Store, or find it again after a
/// reinstall or on a new device.
private struct SubscriptionSection: View {
    @State private var busy = false
    @State private var result = ""
    @State private var showResult = false

    private static let manage = URL(string: "https://apps.apple.com/account/subscriptions")!

    var body: some View {
        Section {
            Link(tr("Manage subscription"), destination: SubscriptionSection.manage)
            Button {
                restore()
            } label: {
                HStack {
                    Text(tr("Restore"))
                    Spacer()
                    if busy {
                        ProgressView()
                    }
                }
            }
            .disabled(busy)
        } header: {
            Text(tr("Subscription"))
        }
        .alert(tr(result), isPresented: $showResult) {
            Button(tr("OK"), role: .cancel) {}
        }
    }

    private func restore() {
        Haptics.tap()
        busy = true
        Task { @MainActor in
            let found = await Subscriptions.shared.restore()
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
                    run(failure: "Sign-in failed. Please try again.") { try await Backend.shared.signIn(with: .apple) }
                }
                Button(tr("Continue with Google")) {
                    run(failure: "Sign-in failed. Please try again.") { try await Backend.shared.signIn(with: .google) }
                }
            }
            Button(tr("Delete my data"), role: .destructive) {
                confirmingErase = true
            }
        } header: {
            Text(tr("Account"))
        } footer: {
            if !hasAccount {
                Text(tr("Sign in to find your progress on all your devices."))
            }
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
