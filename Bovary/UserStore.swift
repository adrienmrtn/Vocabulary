import SwiftUI
import Foundation
import UIKit

struct WordCollection: Identifiable, Codable, Hashable {
    var id: String
    var name: String
    var words: [String]
}

struct CustomWord: Identifiable, Codable, Hashable {
    var id: String
    var word: String
    var partOfSpeech: String
    var definition: String

    enum CodingKeys: String, CodingKey {
        case id, word, definition
        case partOfSpeech = "part_of_speech"
    }
}

struct HistoryEntry: Codable, Hashable {
    var lemma: String
    var seenAt: String

    enum CodingKeys: String, CodingKey {
        case lemma
        case seenAt = "seen_at"
    }
}

/// Everything the member owns, in the shape the database functions
/// `sync_user_state` and `get_user_state` exchange.
struct UserState: Codable {
    var displayName = ""
    var onboarding: [String: [String]] = [:]
    var theme = 0
    var iconCharacter = 0
    var iconBackground = 0
    var favorites: [String] = []
    var collections: [WordCollection] = []
    var customWords: [CustomWord] = []
    var history: [HistoryEntry] = []
    var review: [String: Int] = [:]
    var activityDays: [String] = []

    enum CodingKeys: String, CodingKey {
        case onboarding, theme, favorites, collections, history, review
        case displayName = "display_name"
        case iconCharacter = "icon_character"
        case iconBackground = "icon_background"
        case customWords = "custom_words"
        case activityDays = "activity_days"
    }

    var isEmpty: Bool {
        favorites.isEmpty && collections.isEmpty && customWords.isEmpty && history.isEmpty
            && review.isEmpty && onboarding.isEmpty && activityDays.isEmpty
    }

    /// This state (the device's) joined with the server's copy.
    ///
    /// Without `sent` (first meeting with this account) both are added up and
    /// nothing is lost. With it, a word missing on one side can be told from a
    /// word added on the other, so removals are kept too:
    /// - `sent` is what device and server last agreed on. What it holds and the
    ///   device does not was removed here.
    /// - `seen` is the server's copy as last read. What it held and the server no
    ///   longer does was removed on another device. (`sent` alone would not tell:
    ///   the server leaves out the words it does not know.)
    func merged(with remote: UserState, sent: UserState? = nil, seen: UserState? = nil) -> UserState {
        var result = self

        // Name and answers: the device's when it has them.
        if displayName.isEmpty {
            result.displayName = remote.displayName
        }
        for (question, answers) in remote.onboarding {
            if !answers.isEmpty && (onboarding[question] ?? []).isEmpty {
                result.onboarding[question] = answers
            }
        }

        // Settings: the device's. On a first meeting, the server's if the device still has the default.
        if sent == nil {
            if theme == 0 {
                result.theme = remote.theme
            }
            if iconCharacter == 0 && iconBackground == 0 {
                result.iconCharacter = remote.iconCharacter
                result.iconBackground = remote.iconBackground
            }
        }

        // Favorites: the device's order, then what only the server has.
        result.favorites = UserState.join(favorites, remote.favorites, sent: sent?.favorites, seen: seen?.favorites)

        // Collections: joined by id; one the device does not know joins the
        // device's collection of the same name, so that signing out and back
        // in (which renews the ids) does not double them.
        let kept = Set(UserState.join(collections.map(\.id), remote.collections.map(\.id),
                                      sent: sent?.collections.map(\.id), seen: seen?.collections.map(\.id)))
        result.collections = collections.filter { kept.contains($0.id) }
        let own = result.collections
        for theirs in remote.collections where kept.contains(theirs.id) {
            let before = sent?.collections.first(where: { $0.id == theirs.id })
            if let index = own.firstIndex(where: { $0.id == theirs.id }) {
                result.collections[index].words = UserState.join(
                    result.collections[index].words, theirs.words, sent: before?.words,
                    seen: seen?.collections.first(where: { $0.id == theirs.id })?.words)
                if let before, before.name == own[index].name {
                    result.collections[index].name = theirs.name
                }
            } else if let index = own.firstIndex(where: { $0.name == theirs.name }) {
                result.collections[index].words = UserState.join(result.collections[index].words, theirs.words)
            } else {
                result.collections.append(theirs)
            }
        }

        // Own words: joined by id; the same word written the same way is kept once.
        let keptWords = Set(UserState.join(customWords.map(\.id), remote.customWords.map(\.id),
                                           sent: sent?.customWords.map(\.id), seen: seen?.customWords.map(\.id)))
        result.customWords = customWords.filter { keptWords.contains($0.id) }
        for theirs in remote.customWords where keptWords.contains(theirs.id) {
            if let index = result.customWords.firstIndex(where: { $0.id == theirs.id }) {
                // Edited on another device and not here.
                if result.customWords[index] == sent?.customWords.first(where: { $0.id == theirs.id }) {
                    result.customWords[index] = theirs
                }
            } else if !result.customWords.contains(where: { mine in
                mine.word == theirs.word && mine.partOfSpeech == theirs.partOfSpeech
                    && mine.definition == theirs.definition
            }) {
                result.customWords.append(theirs)
            }
        }

        // History: each word once, at its latest date (ISO 8601 dates sort as text), newest first.
        var latest: [String: String] = [:]
        for entry in history + remote.history {
            if let seen = latest[entry.lemma], seen >= entry.seenAt {
                continue
            }
            latest[entry.lemma] = entry.seenAt
        }
        // Taken off the history here since the last push.
        for lemma in Set((sent?.history ?? []).map(\.lemma)).subtracting(history.map(\.lemma)) {
            latest[lemma] = nil
        }
        var entries: [HistoryEntry] = []
        for (lemma, seenAt) in latest {
            entries.append(HistoryEntry(lemma: lemma, seenAt: seenAt))
        }
        entries.sort { first, second in
            if first.seenAt != second.seenAt {
                return first.seenAt > second.seenAt
            }
            return first.lemma < second.lemma
        }
        result.history = Array(entries.prefix(500))

        // Review: the box of whichever side moved since the last push (a wrong
        // answer lowers it), the higher one when both or neither can be told.
        for (lemma, box) in remote.review {
            let before = sent?.review[lemma]
            guard let mine = review[lemma] else {
                if before == nil { result.review[lemma] = box }
                continue
            }
            if let before, before == box { continue }
            result.review[lemma] = mine == before ? box : max(mine, box)
        }

        // Active days: all of them, in order.
        result.activityDays = Set(activityDays).union(remote.activityDays).sorted()

        return result
    }

    /// The device's list, then what only the server has, without what either side removed.
    private static func join(_ mine: [String], _ theirs: [String],
                             sent: [String]? = nil, seen: [String]? = nil) -> [String] {
        let sent = Set(sent ?? []), seen = Set(seen ?? []), online = Set(theirs)
        var known = Set(mine)
        let kept = mine.filter { online.contains($0) || !(sent.contains($0) && seen.contains($0)) }
        return kept + theirs.filter { !sent.contains($0) && known.insert($0).inserted }
    }
}

/// The member's data. It lives on the device first, so the app works offline
/// and without an account; every change is then sent to Supabase when signed in.
final class UserStore: ObservableObject {
    static let shared = UserStore()

    private static let storageKey = "userState"
    static let savedCollectionName = "Saved"

    @Published private(set) var state: UserState

    private init() {
        if let data = UserDefaults.standard.data(forKey: UserStore.storageKey),
           let saved = try? JSONDecoder().decode(UserState.self, from: data) {
            state = saved
        } else {
            state = UserState()
        }
    }

    private func commit() {
        if let data = try? JSONEncoder().encode(state) {
            UserDefaults.standard.set(data, forKey: UserStore.storageKey)
        }
        Backend.shared.scheduleSync()
    }

    // MARK: Favorites

    func isFavorite(_ lemma: String) -> Bool {
        state.favorites.contains(lemma)
    }

    func toggleFavorite(_ lemma: String) {
        if let index = state.favorites.firstIndex(of: lemma) {
            state.favorites.remove(at: index)
            Analytics.track("favorite_removed", ["lemma": lemma, "count": state.favorites.count])
        } else {
            state.favorites.insert(lemma, at: 0)
            Analytics.track("favorite_added", ["lemma": lemma, "count": state.favorites.count])
        }
        commit()
        Rewards.shared.check()
    }

    // MARK: Collections

    func isSaved(_ lemma: String) -> Bool {
        state.collections.contains { $0.words.contains(lemma) }
    }

    /// The bookmark button: adds to the "Saved" collection, or removes from every collection.
    func toggleSaved(_ lemma: String) {
        Analytics.track(isSaved(lemma) ? "saved_removed" : "saved_added", ["lemma": lemma])
        if isSaved(lemma) {
            for index in state.collections.indices {
                state.collections[index].words.removeAll { $0 == lemma }
            }
        } else {
            if !state.collections.contains(where: { $0.name == UserStore.savedCollectionName }) {
                state.collections.insert(
                    WordCollection(id: UUID().uuidString.lowercased(), name: UserStore.savedCollectionName, words: []),
                    at: 0
                )
            }
            if let index = state.collections.firstIndex(where: { $0.name == UserStore.savedCollectionName }) {
                state.collections[index].words.insert(lemma, at: 0)
            }
        }
        commit()
    }

    func isSaved(_ lemma: String, in collectionID: String) -> Bool {
        state.collections.contains { $0.id == collectionID && $0.words.contains(lemma) }
    }

    /// Puts the word in one collection, or takes it out of it.
    func toggleSaved(_ lemma: String, in collectionID: String) {
        guard let index = state.collections.firstIndex(where: { $0.id == collectionID }) else { return }
        if let position = state.collections[index].words.firstIndex(of: lemma) {
            state.collections[index].words.remove(at: position)
            Analytics.track("saved_removed", ["lemma": lemma, "collection": state.collections[index].name])
        } else {
            state.collections[index].words.insert(lemma, at: 0)
            Analytics.track("saved_added", ["lemma": lemma, "collection": state.collections[index].name])
        }
        commit()
    }

    /// Returns the id of the new collection, or nil when the name is empty.
    @discardableResult
    func addCollection(named name: String) -> String? {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return nil }
        let id = UUID().uuidString.lowercased()
        state.collections.append(WordCollection(id: id, name: trimmed, words: []))
        Analytics.track("collection_created", ["name": trimmed, "count": state.collections.count])
        commit()
        return id
    }

    func renameCollection(_ id: String, to name: String) {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty,
              let index = state.collections.firstIndex(where: { $0.id == id }) else { return }
        if state.collections[index].name != trimmed {
            Analytics.track("collection_renamed", ["name": trimmed, "before": state.collections[index].name])
        }
        state.collections[index].name = trimmed
        commit()
    }

    func deleteCollection(_ id: String) {
        if let collection = state.collections.first(where: { $0.id == id }) {
            Analytics.track("collection_deleted", ["name": collection.name, "words": collection.words.count])
        }
        state.collections.removeAll { $0.id == id }
        commit()
    }

    func remove(_ lemma: String, fromCollection id: String) {
        guard let index = state.collections.firstIndex(where: { $0.id == id }) else { return }
        state.collections[index].words.removeAll { $0 == lemma }
        Analytics.track("collection_word_removed", ["lemma": lemma, "collection": state.collections[index].name])
        commit()
    }

    // MARK: Own words

    func addCustomWord(_ word: String, partOfSpeech: String, definition: String) {
        let trimmed = word.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        state.customWords.insert(
            CustomWord(id: UUID().uuidString.lowercased(), word: trimmed, partOfSpeech: partOfSpeech,
                       definition: definition.trimmingCharacters(in: .whitespacesAndNewlines)),
            at: 0
        )
        Analytics.track("custom_word_added", [
            "word": trimmed, "part_of_speech": partOfSpeech,
            "has_definition": !definition.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
            "count": state.customWords.count
        ])
        commit()
    }

    func deleteCustomWord(_ id: String) {
        if let word = state.customWords.first(where: { $0.id == id }) {
            Analytics.track("custom_word_deleted", ["word": word.word])
        }
        state.customWords.removeAll { $0.id == id }
        commit()
    }

    // MARK: History and streak

    private static let dayFormatter: DateFormatter = {
        let formatter = DateFormatter()
        formatter.calendar = Calendar(identifier: .gregorian)
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd"
        return formatter
    }()

    static func dayString(_ date: Date) -> String {
        dayFormatter.string(from: date)
    }

    /// Records that a word was shown, and that the member was active today.
    func markSeen(_ lemma: String) {
        let now = ISO8601DateFormatter().string(from: Date())
        state.history.removeAll { $0.lemma == lemma }
        state.history.insert(HistoryEntry(lemma: lemma, seenAt: now), at: 0)
        if state.history.count > 500 {
            state.history = Array(state.history.prefix(500))
        }
        addToday()
        commit()
    }

    func markActive() {
        addToday()
        commit()
    }

    private func addToday() {
        let today = UserStore.dayString(Date())
        if !state.activityDays.contains(today) {
            state.activityDays.append(today)
        }
    }

    /// Active that day, or kept in the streak by a freeze.
    func wasActive(on date: Date) -> Bool {
        let day = UserStore.dayString(date)
        return state.activityDays.contains(day) || StreakFreeze.isFrozen(day)
    }

    /// Consecutive active days, counting back from today (or from yesterday if
    /// today has not started yet).
    var streak: Int {
        StreakFreeze.cover()
        let calendar = Calendar.current
        var day = Date()
        if !wasActive(on: day) {
            guard let yesterday = calendar.date(byAdding: .day, value: -1, to: day), wasActive(on: yesterday) else {
                return 0
            }
            day = yesterday
        }
        var count = 0
        while wasActive(on: day) {
            count += 1
            guard let previous = calendar.date(byAdding: .day, value: -1, to: day) else { break }
            day = previous
        }
        return count
    }

    /// The last seven days, oldest first, for the streak row.
    var week: [(label: String, done: Bool)] {
        let calendar = Calendar.current
        // The labels are in the app's language, not the device's.
        var named = Calendar(identifier: .gregorian)
        named.locale = Locale(identifier: Translations.language.rawValue)
        let symbols = named.veryShortStandaloneWeekdaySymbols
        return (0..<7).reversed().compactMap { offset -> (label: String, done: Bool)? in
            guard let date = calendar.date(byAdding: .day, value: -offset, to: Date()) else { return nil }
            let weekday = named.component(.weekday, from: date)
            guard symbols.indices.contains(weekday - 1) else { return nil }
            return (symbols[weekday - 1], wasActive(on: date))
        }
    }

    // MARK: Profile

    func setName(_ name: String) {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed != state.displayName, !state.displayName.isEmpty {
            Analytics.track("name_changed", ["length": trimmed.count])
        }
        state.displayName = trimmed
        commit()
    }

    func setOnboarding(_ question: String, answers: [String]) {
        state.onboarding[question] = answers
        commit()
    }

    func reviewChanged() {
        addToday()
        commit()
    }

    // MARK: Sync

    /// The full state to send: what this store holds plus the settings kept elsewhere.
    func snapshot() -> UserState {
        var copy = state
        copy.theme = UserDefaults.standard.integer(forKey: "theme")
        copy.iconCharacter = UserDefaults.standard.integer(forKey: "iconCharacter")
        copy.iconBackground = UserDefaults.standard.integer(forKey: "iconBackground")
        copy.review = ReviewStore.shared.allBoxes
        return copy
    }

    /// Replace the local state with the one stored on the server (fresh install, same account).
    func adopt(_ remote: UserState) {
        state = remote
        UserDefaults.standard.set(remote.theme, forKey: "theme")
        UserDefaults.standard.set(remote.iconCharacter, forKey: "iconCharacter")
        UserDefaults.standard.set(remote.iconBackground, forKey: "iconBackground")
        ReviewStore.shared.replace(with: remote.review)
        if let data = try? JSONEncoder().encode(state) {
            UserDefaults.standard.set(data, forKey: UserStore.storageKey)
        }
    }

    /// Join the server's copy with what is on the device, keep the result, and
    /// return it. Nothing is sent from here: `Backend` pushes afterwards.
    @discardableResult
    func merge(_ remote: UserState, sent: UserState? = nil, seen: UserState? = nil) -> UserState {
        let merged = snapshot().merged(with: remote, sent: sent, seen: seen)
        adopt(merged)
        return merged
    }

    /// Give every collection and own word a new id, keeping their contents.
    /// Their ids belong to the account that backed them up: after a sign-out
    /// the next account needs its own.
    func renewIdentifiers() {
        var copy = state
        for index in copy.collections.indices {
            copy.collections[index].id = UUID().uuidString.lowercased()
        }
        for index in copy.customWords.indices {
            copy.customWords[index].id = UUID().uuidString.lowercased()
        }
        state = copy
        save()
    }

    /// Erase everything the member owns on this device: favorites, collections,
    /// own words, history, review, active days, onboarding answers and name.
    /// Nothing is sent from here; `Backend.deleteMyData()` erases the server's
    /// copy and then calls this. The settings kept outside this store (theme,
    /// icon, reminders, voice, language) are left as they are.
    func wipe() {
        state = UserState()
        ReviewStore.shared.replace(with: [:])
        LevelStore.shared.reset()
        Progression.shared.reset()
        Lives.shared.reset()
        ExpressionProgress.reset()
        MissedWords.shared.reset()
        CuriosityProgress.reset()
        FreeAllowance.reset()
        StreakFreeze.reset()
        DailyChallenge.reset()
        League.shared.reset()
        Rewards.shared.reset()
        save()
    }

    /// Write the state to the device without asking for a sync.
    private func save() {
        if let data = try? JSONEncoder().encode(state) {
            UserDefaults.standard.set(data, forKey: UserStore.storageKey)
        }
    }
}

/// Switches the real Home Screen icon. Each character and background pair is an
/// alternate icon set in the asset catalogue, named "Icon-<character>-<background>".
enum AppIcon {
    static func name(character: Int, background: Int) -> String? {
        character == 0 && background == 0 ? nil : "Icon-\(character)-\(background)"
    }

    static func apply(character: Int, background: Int) {
        guard UIApplication.shared.supportsAlternateIcons else { return }
        let wanted = name(character: character, background: background)
        guard UIApplication.shared.alternateIconName != wanted else { return }
        UIApplication.shared.setAlternateIconName(wanted) { error in
            Analytics.track("app_icon_applied", [
                "icon": wanted ?? "default", "character": character, "background": background, "ok": error == nil
            ])
        }
        Backend.shared.scheduleSync()
    }
}
