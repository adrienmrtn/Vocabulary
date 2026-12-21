import Foundation
import SwiftUI
import Supabase

// MARK: - Leagues and bots

/// A league of the duels, reached at a number of trophies.
struct DuelLeague: Identifiable {
    let id: Int
    /// A key of the strings files.
    let name: String
    let minTrophies: Int
    let art: String
    let color: Color

    static let all: [DuelLeague] = [
        DuelLeague(id: 0, name: "Quill League", minTrophies: 0, art: "obj_quill", color: Color(hex: 0x8A7F76)),
        DuelLeague(id: 1, name: "Inkwell League", minTrophies: 100, art: "obj_letter", color: Color(hex: 0x2BB3A3)),
        DuelLeague(id: 2, name: "Salon League", minTrophies: 250, art: "obj_rose", color: Color(hex: 0xE0607E)),
        DuelLeague(id: 3, name: "Gazette League", minTrophies: 450, art: "obj_openbook", color: Color(hex: 0xFF6800)),
        DuelLeague(id: 4, name: "Library League", minTrophies: 700, art: "obj_books", color: Color(hex: 0x3A62B8)),
        DuelLeague(id: 5, name: "Circle League", minTrophies: 1000, art: "obj_lorgnette", color: Color(hex: 0x7B4FB8)),
        DuelLeague(id: 6, name: "Academy League", minTrophies: 1400, art: "obj_trophy", color: Color(hex: 0xFFB000)),
        DuelLeague(id: 7, name: "Pantheon League", minTrophies: 1900, art: "obj_flame", color: Color(hex: 0x22408A))
    ]

    static func of(_ trophies: Int) -> DuelLeague {
        all.last { $0.minTrophies <= trophies } ?? all[0]
    }

    var next: DuelLeague? { DuelLeague.all.first { $0.id == id + 1 } }
}

/// An opponent played on the device: a great writer, openly a bot. Its
/// accuracy grows with the member's league so the duels stay close.
struct DuelBot: Identifiable, Hashable {
    let id: String
    let name: String
    let art: String
    /// Chance of a right answer, before the league adds to it.
    let skill: Double

    static let all: [DuelBot] = [
        DuelBot(id: "sand", name: "George Sand", art: "char_sand", skill: 0.55),
        DuelBot(id: "austen", name: "Jane Austen", art: "char_austen", skill: 0.6),
        DuelBot(id: "flaubert", name: "Gustave Flaubert", art: "char_flaubert", skill: 0.66),
        DuelBot(id: "woolf", name: "Virginia Woolf", art: "char_woolf", skill: 0.62),
        DuelBot(id: "dickinson", name: "Emily Dickinson", art: "char_dickinson", skill: 0.58),
        DuelBot(id: "shelley", name: "Mary Shelley", art: "char_shelley", skill: 0.64),
        DuelBot(id: "emma", name: "Emma Bovary", art: "char_emma", skill: 0.5)
    ]

    /// How the bot answers each question, decided from the duel's seed:
    /// right or wrong, and after how many seconds.
    func script(seed: UInt64, count: Int, league: Int) -> [(right: Bool, seconds: Double)] {
        var random = SeededRandom(seed: seed ^ 0xB0B0_B0B0)
        let accuracy = min(0.9, skill + Double(league) * 0.035)
        return (0..<count).map { _ in
            let right = Double(random.below(1000)) / 1000 < accuracy
            let seconds = 2.5 + Double(random.below(70)) / 10
            return (right, seconds)
        }
    }
}

// MARK: - Scoring

enum DuelScoring {
    /// Seconds to answer a question.
    static let timeLimit: Double = 15

    /// A right answer is worth 10 points, plus up to 10 for speed.
    static func points(right: Bool, seconds: Double) -> Int {
        guard right else { return 0 }
        let left = max(0, timeLimit - seconds)
        return 10 + Int((left / timeLimit * 10).rounded())
    }
}

// MARK: - The member's record on the device

/// Trophies and record of the duels, kept on the device (bot duels are played
/// here) and lined up with the server's card when there is one.
final class DuelRecord: ObservableObject {
    static let shared = DuelRecord()

    struct Stats: Codable, Equatable {
        var trophies = 0
        var bestTrophies = 0
        var games = 0
        var wins = 0
        var losses = 0
        var draws = 0
        var streak = 0
        var bestStreak = 0
        /// Days ("yyyy-MM-dd") with at least one duel, for the daily duel goal.
        var lastDay = ""
        var duelsToday = 0
    }

    private static let key = "duelRecord"
    @Published private(set) var stats: Stats

    private init() {
        if let data = UserDefaults.standard.data(forKey: Self.key),
           let saved = try? JSONDecoder().decode(Stats.self, from: data) {
            stats = saved
        } else {
            stats = Stats()
        }
    }

    var league: DuelLeague { DuelLeague.of(stats.trophies) }

    enum Outcome { case win, loss, draw }

    /// Records a duel and returns the trophies won or lost.
    /// With `countTrophies` off (a friend duel, whose trophies the server
    /// settles), only the record moves.
    @discardableResult
    func record(_ outcome: Outcome, againstBot: Bool, countTrophies: Bool = true) -> Int {
        var next = stats
        var delta: Int
        switch outcome {
        case .win: delta = againstBot ? 25 : 30
        case .draw: delta = 8
        case .loss:
            // No trophy is lost in the first two leagues, and never below the league reached.
            let floor = league.minTrophies
            delta = league.id < 2 ? 0 : max(floor - next.trophies, againstBot ? -12 : -15)
        }
        if !countTrophies { delta = 0 }
        next.trophies = max(0, next.trophies + delta)
        next.bestTrophies = max(next.bestTrophies, next.trophies)
        next.games += 1
        switch outcome {
        case .win:
            next.wins += 1
            next.streak += 1
            next.bestStreak = max(next.bestStreak, next.streak)
        case .loss:
            next.losses += 1
            next.streak = 0
        case .draw:
            next.draws += 1
        }
        let today = Self.dayKey(Date())
        if next.lastDay != today {
            next.lastDay = today
            next.duelsToday = 0
        }
        next.duelsToday += 1
        save(next)
        return delta
    }

    /// The server settled a friend duel or holds more trophies: adopt its figure.
    func adopt(trophies: Int) {
        guard trophies != stats.trophies else { return }
        var next = stats
        next.trophies = max(0, trophies)
        next.bestTrophies = max(next.bestTrophies, next.trophies)
        save(next)
    }

    var duelsToday: Int { stats.lastDay == Self.dayKey(Date()) ? stats.duelsToday : 0 }

    func reset() { save(Stats()) }

    private func save(_ next: Stats) {
        stats = next
        if let data = try? JSONEncoder().encode(next) {
            UserDefaults.standard.set(data, forKey: Self.key)
        }
    }

    static func dayKey(_ date: Date) -> String {
        let formatter = DateFormatter()
        formatter.calendar = Calendar(identifier: .gregorian)
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd"
        return formatter.string(from: date)
    }
}

// MARK: - Server models

/// A member's public duel card.
struct DuelCard: Decodable, Identifiable, Hashable {
    let userID: UUID
    let handle: String
    let displayName: String
    let avatar: Int
    let trophies: Int
    let wins: Int
    let losses: Int
    let draws: Int
    let games: Int
    let winStreak: Int
    /// Only on the member's own card.
    let friendCode: String?
    /// Only in the friends list: the head-to-head record.
    let myWins: Int?
    let theirWins: Int?

    var id: UUID { userID }

    /// The name shown: the display name when there is one, else the handle.
    var shownName: String {
        let name = displayName.trimmingCharacters(in: .whitespaces)
        return name.isEmpty ? "@\(handle)" : name
    }

    enum CodingKeys: String, CodingKey {
        case userID = "user_id", handle, displayName = "display_name", avatar, trophies, wins, losses, draws, games
        case winStreak = "win_streak", friendCode = "friend_code", myWins = "my_wins", theirWins = "their_wins"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        userID = try c.decode(UUID.self, forKey: .userID)
        handle = (try? c.decode(String.self, forKey: .handle)) ?? ""
        displayName = (try? c.decode(String.self, forKey: .displayName)) ?? ""
        avatar = (try? c.decode(Int.self, forKey: .avatar)) ?? 0
        trophies = (try? c.decode(Int.self, forKey: .trophies)) ?? 0
        wins = (try? c.decode(Int.self, forKey: .wins)) ?? 0
        losses = (try? c.decode(Int.self, forKey: .losses)) ?? 0
        draws = (try? c.decode(Int.self, forKey: .draws)) ?? 0
        games = (try? c.decode(Int.self, forKey: .games)) ?? 0
        winStreak = (try? c.decode(Int.self, forKey: .winStreak)) ?? 0
        friendCode = try? c.decodeIfPresent(String.self, forKey: .friendCode)
        myWins = try? c.decodeIfPresent(Int.self, forKey: .myWins)
        theirWins = try? c.decodeIfPresent(Int.self, forKey: .theirWins)
    }
}

/// A duel between two members.
struct FriendDuel: Decodable, Identifiable, Hashable {
    let id: UUID
    let code: String
    let language: String
    let seed: Int64
    let questionCount: Int
    let status: String
    let iAmCreator: Bool
    let creator: DuelCard?
    let opponent: DuelCard?
    let creatorScore: Int?
    let opponentScore: Int?
    let creatorPlayed: Bool
    let opponentPlayed: Bool
    let winner: UUID?
    let myTrophiesDelta: Int?

    enum CodingKeys: String, CodingKey {
        case id, code, language, seed, status, creator, opponent, winner
        case questionCount = "question_count", iAmCreator = "i_am_creator"
        case creatorScore = "creator_score", opponentScore = "opponent_score"
        case creatorPlayed = "creator_played", opponentPlayed = "opponent_played"
        case myTrophiesDelta = "my_trophies_delta"
    }

    static func == (a: FriendDuel, b: FriendDuel) -> Bool {
        a.id == b.id && a.status == b.status && a.creatorPlayed == b.creatorPlayed && a.opponentPlayed == b.opponentPlayed
    }

    func hash(into hasher: inout Hasher) { hasher.combine(id) }

    var me: DuelCard? { iAmCreator ? creator : opponent }
    var them: DuelCard? { iAmCreator ? opponent : creator }
    var myScore: Int? { iAmCreator ? creatorScore : opponentScore }
    var theirScore: Int? { iAmCreator ? opponentScore : creatorScore }
    var iPlayed: Bool { iAmCreator ? creatorPlayed : opponentPlayed }
    var theyPlayed: Bool { iAmCreator ? opponentPlayed : creatorPlayed }
    var isOpen: Bool { status == "open" || status == "accepted" }
    var isDone: Bool { status == "done" }
    /// It is the member's turn: the duel is open and they have not played.
    var myTurn: Bool { isOpen && !iPlayed }
    var link: URL { DuelLinks.duelURL(code: code) }

    func won(by user: UUID?) -> Bool { user != nil && winner == user }
}

struct FriendsPayload: Decodable {
    let friends: [DuelCard]
    let received: [DuelCard]
    let sent: [DuelCard]
}

// MARK: - Links

/// bovary-app.com/duel/<code> opens a duel, bovary-app.com/friend/<code> adds
/// a friend. Both also work as bovary://duel/<code> and bovary://friend/<code>.
enum DuelLinks {
    static let host = "bovary-app.com"

    static func duelURL(code: String) -> URL {
        URL(string: "https://\(host)/duel/\(code)")!
    }

    static func friendURL(code: String) -> URL {
        URL(string: "https://\(host)/friend/\(code)")!
    }

    enum Target: Equatable {
        case duel(String)
        case friend(String)
    }

    static func parse(_ url: URL) -> Target? {
        var parts = url.pathComponents.filter { $0 != "/" }
        // bovary://duel/CODE: the host is the first part.
        if url.scheme == "bovary", let first = url.host { parts.insert(first, at: 0) }
        guard parts.count >= 2 else { return nil }
        let code = parts[1].uppercased().filter { $0.isLetter || $0.isNumber }
        guard code.count >= 4 && code.count <= 12 else { return nil }
        switch parts[0].lowercased() {
        case "duel": return .duel(code)
        case "friend": return .friend(code)
        default: return nil
        }
    }

    /// A link or a bare code typed or scanned.
    static func parse(text: String) -> Target? {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        if let url = URL(string: trimmed), url.scheme != nil, let target = parse(url) { return target }
        if trimmed.contains("/"), let url = URL(string: "https://" + trimmed), let target = parse(url) { return target }
        let code = trimmed.uppercased().filter { $0.isLetter || $0.isNumber }
        if code.count == 6 { return .duel(code) }
        if code.count == 8 { return .friend(code) }
        return nil
    }
}

// MARK: - The server

/// The duels between friends, through Bovary's Supabase project. Every call
/// fails softly: until the project has the duel functions, the app plays
/// against bots only and says friend duels are coming.
@MainActor
final class DuelService: ObservableObject {
    static let shared = DuelService()

    enum Availability { case unknown, available, unavailable, offline }

    @Published private(set) var availability: Availability = .unknown
    @Published private(set) var me: DuelCard?
    @Published private(set) var friends: [DuelCard] = []
    @Published private(set) var received: [DuelCard] = []
    @Published private(set) var sent: [DuelCard] = []
    @Published private(set) var duels: [FriendDuel] = []
    @Published private(set) var loading = false
    /// A link opened from outside the app, waiting for the Duels tab to handle it.
    @Published var pendingLink: DuelLinks.Target?

    private var client: SupabaseClient { Backend.shared.client }

    enum Failure: LocalizedError {
        case unavailable, notSignedIn, message(String)

        var errorDescription: String? {
            switch self {
            case .unavailable: return tr("Friend duels are coming very soon.")
            case .notSignedIn: return tr("Connect to the internet to duel your friends.")
            case .message(let text): return text
            }
        }
    }

    private init() {}

    var myTurn: [FriendDuel] { duels.filter(\.myTurn) }
    var waiting: [FriendDuel] { duels.filter { $0.isOpen && $0.iPlayed } }
    var finished: [FriendDuel] { duels.filter(\.isDone) }

    // MARK: Loading

    func refresh() async {
        guard !loading else { return }
        loading = true
        defer { loading = false }
        do {
            try await ensureSession()
            struct MeParams: Encodable {
                let p_display_name: String?
                let p_language: String
                let p_avatar: Int?
                let p_trophies: Int
            }
            let name = UserStore.shared.state.displayName.trimmingCharacters(in: .whitespaces)
            let card: DuelCard = try await client.rpc("duel_me", params: MeParams(
                p_display_name: name.isEmpty ? nil : name,
                p_language: Translations.language.rawValue,
                p_avatar: nil,
                p_trophies: DuelRecord.shared.stats.trophies)).execute().value
            me = card
            DuelRecord.shared.adopt(trophies: card.trophies)
            availability = .available
            let payload: FriendsPayload = try await client.rpc("duel_friends").execute().value
            let fetched: [FriendDuel] = try await client.rpc("duel_list").execute().value
            friends = payload.friends
            received = payload.received
            sent = payload.sent
            duels = fetched
        } catch {
            availability = Self.isMissing(error) ? .unavailable : (me == nil ? .offline : availability)
        }
    }

    private func ensureSession() async throws {
        if client.auth.currentSession != nil { return }
        do {
            try await client.auth.signInAnonymously()
        } catch {
            throw Failure.notSignedIn
        }
    }

    /// The project does not have the duel functions yet (migration not applied).
    private static func isMissing(_ error: Error) -> Bool {
        let text = "\(error) \(error.localizedDescription)".lowercased()
        return text.contains("pgrst202") || text.contains("could not find the function")
            || text.contains("42883") || text.contains("does not exist")
    }

    private func wrap(_ error: Error) -> Failure {
        if let failure = error as? Failure { return failure }
        if Self.isMissing(error) {
            availability = .unavailable
            return .unavailable
        }
        let text = "\(error) \(error.localizedDescription)".lowercased()
        if text.contains("not_authenticated") { return .notSignedIn }
        if text.contains("unknown_code") { return .message(tr("This code doesn't match any duel or reader.")) }
        if text.contains("taken") { return .message(tr("Someone else already took up this duel.")) }
        if text.contains("self") { return .message(tr("That's your own code!")) }
        if text.contains("unknown_handle") { return .message(tr("No reader goes by this name.")) }
        if text.contains("handle_taken") { return .message(tr("This name is already taken.")) }
        if text.contains("invalid_handle") {
            return .message(tr("3 to 20 letters, numbers, dots or underscores."))
        }
        if text.contains("too_many") { return .message(tr("That's a lot of duels for today. Come back tomorrow!")) }
        if text.contains("not_friends") { return .message(tr("You can only challenge your friends.")) }
        return .message(tr("Something went wrong. Check your connection and try again."))
    }

    // MARK: Duels

    /// A new duel in the member's language, for a friend or for whoever opens its link.
    func create(opponent: UUID?) async throws -> FriendDuel {
        do {
            try await ensureSession()
            struct Params: Encodable {
                let p_language: String
                let p_seed: Int64
                let p_opponent: UUID?
                let p_count: Int
            }
            let seed = Int64(bitPattern: DuelQuestionBuilder.newSeed() & UInt64(Int64.max))
            let duel: FriendDuel = try await client.rpc("duel_create", params: Params(
                p_language: Translations.language.rawValue, p_seed: max(1, seed), p_opponent: opponent,
                p_count: DuelQuestionBuilder.defaultCount)).execute().value
            upsert(duel)
            return duel
        } catch {
            throw wrap(error)
        }
    }

    func join(code: String) async throws -> FriendDuel {
        do {
            try await ensureSession()
            struct Params: Encodable { let p_code: String }
            let duel: FriendDuel = try await client.rpc("duel_join", params: Params(p_code: code)).execute().value
            upsert(duel)
            return duel
        } catch {
            throw wrap(error)
        }
    }

    func submit(duel: FriendDuel, score: Int, answers: [Int]) async throws -> FriendDuel {
        do {
            struct Params: Encodable {
                let p_id: UUID
                let p_score: Int
                let p_answers: [Int]
            }
            let updated: FriendDuel = try await client.rpc("duel_submit", params: Params(
                p_id: duel.id, p_score: score, p_answers: answers)).execute().value
            upsert(updated)
            if updated.isDone {
                Task { await refresh() }
            }
            return updated
        } catch {
            throw wrap(error)
        }
    }

    func decline(_ duel: FriendDuel) async {
        struct Params: Encodable { let p_id: UUID }
        _ = try? await client.rpc("duel_decline", params: Params(p_id: duel.id)).execute()
        duels.removeAll { $0.id == duel.id }
    }

    func get(_ id: UUID) async -> FriendDuel? {
        struct Params: Encodable { let p_id: UUID }
        let duel: FriendDuel? = try? await client.rpc("duel_get", params: Params(p_id: id)).execute().value
        if let duel { upsert(duel) }
        return duel
    }

    private func upsert(_ duel: FriendDuel) {
        if let index = duels.firstIndex(where: { $0.id == duel.id }) {
            duels[index] = duel
        } else {
            duels.insert(duel, at: 0)
        }
    }

    // MARK: Friends

    func addFriend(code: String) async throws -> DuelCard {
        do {
            try await ensureSession()
            struct Params: Encodable { let p_code: String }
            let card: DuelCard = try await client.rpc("duel_add_friend_by_code", params: Params(p_code: code)).execute().value
            await refresh()
            return card
        } catch {
            throw wrap(error)
        }
    }

    func requestFriend(handle: String) async throws -> DuelCard {
        do {
            try await ensureSession()
            struct Params: Encodable { let p_handle: String }
            let clean = handle.trimmingCharacters(in: .whitespaces).trimmingCharacters(in: CharacterSet(charactersIn: "@"))
            let card: DuelCard = try await client.rpc("duel_request_friend", params: Params(p_handle: clean)).execute().value
            await refresh()
            return card
        } catch {
            throw wrap(error)
        }
    }

    func respond(to card: DuelCard, accept: Bool) async {
        struct Params: Encodable {
            let p_user: UUID
            let p_accept: Bool
        }
        _ = try? await client.rpc("duel_respond_friend", params: Params(p_user: card.userID, p_accept: accept)).execute()
        await refresh()
    }

    func remove(_ card: DuelCard) async {
        struct Params: Encodable { let p_user: UUID }
        _ = try? await client.rpc("duel_remove_friend", params: Params(p_user: card.userID)).execute()
        friends.removeAll { $0.userID == card.userID }
    }

    func setHandle(_ handle: String) async throws {
        do {
            struct Params: Encodable { let p_handle: String }
            try await client.rpc("duel_set_handle", params: Params(p_handle: handle)).execute()
            await refresh()
        } catch {
            throw wrap(error)
        }
    }
}
