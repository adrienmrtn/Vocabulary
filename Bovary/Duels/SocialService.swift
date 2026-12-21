import Foundation
import Observation
import Supabase

// Friends, as in Sophia: a handle (@…) per member, requests sent by handle, link or QR code,
// accepted or declined, and the leaderboard of friends. On Bovary's project the handle lives in
// `friend_handles` (members are anonymous accounts, without a profile row).

enum FriendsLeaderboardPeriod: String, CaseIterable, Sendable {
    case week
    case all

    var rpcValue: String { rawValue }
}

/// A row of `friends_leaderboard`: this week's Bovary points (or every word read).
struct FriendLeaderboardEntry: Identifiable, Decodable, Sendable, Equatable {
    let userId: UUID
    let handle: String
    let xp: Int
    let isMe: Bool

    var id: UUID { userId }

    enum CodingKeys: String, CodingKey {
        case userId = "user_id"
        case handle
        case xp
        case isMe = "is_me"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        userId = try c.decode(UUID.self, forKey: .userId)
        handle = try c.decode(String.self, forKey: .handle)
        xp = (try? c.decode(Int.self, forKey: .xp)) ?? 0
        isMe = (try? c.decode(Bool.self, forKey: .isMe)) ?? false
    }
}

struct FriendRequest: Identifiable, Decodable, Sendable, Equatable, Hashable {
    let requestId: UUID
    let userId: UUID
    let handle: String

    var id: UUID { requestId }

    enum CodingKeys: String, CodingKey {
        case requestId = "request_id"
        case userId = "user_id"
        case handle
    }
}

enum SendRequestOutcome: Sendable {
    case sent
    case accepted
}

enum SocialError: Error, Sendable, Equatable {
    case notSignedIn
    case invalidHandle
    case handleTaken
    case handleNotAllowed
    case userNotFound
    case cannotAddSelf
    case notFriends
    case alreadyFriends
    case requestAlreadySent
    case requestNotFound
    case underlying(String)

    static func from(_ error: Error) -> SocialError {
        let message = String(describing: error).lowercased() + " " + error.localizedDescription.lowercased()
        if message.contains("invalid_handle") { return .invalidHandle }
        if message.contains("handle_taken") { return .handleTaken }
        if message.contains("handle_not_allowed") { return .handleNotAllowed }
        if message.contains("user_not_found") { return .userNotFound }
        if message.contains("cannot_add_self") { return .cannotAddSelf }
        if message.contains("already_friends") { return .alreadyFriends }
        if message.contains("request_already_sent") { return .requestAlreadySent }
        if message.contains("request_not_found") { return .requestNotFound }
        if message.contains("not_friends") { return .notFriends }
        if message.contains("not_authenticated") { return .notSignedIn }
        return .underlying(error.localizedDescription)
    }
}

@Observable
@MainActor
final class SocialService {
    static let shared = SocialService()

    private(set) var myHandle: String?
    private(set) var leaderboard: [FriendLeaderboardEntry] = []
    private(set) var pendingRequests: [FriendRequest] = []
    private(set) var period: FriendsLeaderboardPeriod = .week
    private(set) var isLoadingHandle = false
    private(set) var isLoadingLeaderboard = false

    private let client = Backend.shared.client

    private static let handleCacheKey = "bovary_my_handle"

    private init() {
        myHandle = UserDefaults.standard.string(forKey: Self.handleCacheKey)
    }

    private func rememberHandle(_ handle: String?) {
        if let handle, !handle.isEmpty {
            UserDefaults.standard.set(handle, forKey: Self.handleCacheKey)
        } else {
            UserDefaults.standard.removeObject(forKey: Self.handleCacheKey)
        }
    }

    // MARK: - Handle

    /// The member's handle; the server gives one on the first call.
    func refreshMyHandle() async {
        guard AuthService.shared.isSignedIn else { return }
        isLoadingHandle = true
        defer { isLoadingHandle = false }
        do {
            let handle: String = try await client.rpc("friend_my_handle").execute().value
            myHandle = handle
            rememberHandle(handle)
        } catch {
            #if DEBUG
            print("[Social] refreshMyHandle failed: \(error)")
            #endif
        }
    }

    @discardableResult
    func updateHandle(_ raw: String) async throws -> String {
        guard AuthService.shared.isSignedIn else { throw SocialError.notSignedIn }
        struct Params: Encodable { let new_handle: String }
        do {
            let updated: String = try await client
                .rpc("update_my_handle", params: Params(new_handle: raw))
                .execute()
                .value
            myHandle = updated
            rememberHandle(updated)
            return updated
        } catch {
            throw SocialError.from(error)
        }
    }

    // MARK: - What friends see of the member

    /// Sends this week's points, the words read, the streak and the avatar, so friends can see
    /// them on the member's profile and in the leaderboard.
    func reportStats() async {
        guard AuthService.shared.isSignedIn else { return }
        struct Params: Encodable {
            let p_week_key: String
            let p_week_points: Int
            let p_words_read: Int
            let p_streak: Int
            let p_avatar_id: String
        }
        let league = League.shared
        let store = UserStore.shared
        let params = Params(
            p_week_key: league.weekKey(),
            p_week_points: league.myPoints,
            p_words_read: store.state.history.count,
            p_streak: store.streak,
            p_avatar_id: Avatars.mine
        )
        do {
            try await client.rpc("friend_report_stats", params: params).execute()
        } catch {
            #if DEBUG
            print("[Social] reportStats failed: \(error)")
            #endif
        }
    }

    // MARK: - Requests

    @discardableResult
    func sendFriendRequest(handle raw: String) async throws -> SendRequestOutcome {
        guard AuthService.shared.isSignedIn else { throw SocialError.notSignedIn }
        struct Params: Encodable { let target_handle: String }
        do {
            let result: String = try await client
                .rpc("send_friend_request", params: Params(target_handle: raw))
                .execute()
                .value
            let outcome: SendRequestOutcome = (result == "accepted") ? .accepted : .sent
            if outcome == .accepted {
                await refreshLeaderboard()
            }
            await refreshPendingRequests()
            return outcome
        } catch {
            throw SocialError.from(error)
        }
    }

    func respondToRequest(requestId: UUID, accept: Bool) async throws {
        guard AuthService.shared.isSignedIn else { throw SocialError.notSignedIn }
        struct Params: Encodable {
            let request_id: UUID
            let accept: Bool
        }
        do {
            let _: String = try await client
                .rpc("respond_friend_request", params: Params(request_id: requestId, accept: accept))
                .execute()
                .value
            await refreshPendingRequests()
            if accept {
                await refreshLeaderboard()
            }
        } catch {
            throw SocialError.from(error)
        }
    }

    func refreshPendingRequests() async {
        guard AuthService.shared.isSignedIn else {
            pendingRequests = []
            return
        }
        do {
            let rows: [FriendRequest] = try await client
                .rpc("pending_friend_requests")
                .execute()
                .value
            pendingRequests = rows
        } catch {
            #if DEBUG
            print("[Social] refreshPendingRequests failed: \(error)")
            #endif
        }
    }

    func removeFriend(userId: UUID) async throws {
        guard AuthService.shared.isSignedIn else { throw SocialError.notSignedIn }
        struct Params: Encodable { let friend: UUID }
        do {
            try await client
                .rpc("remove_friend", params: Params(friend: userId))
                .execute()
            await refreshLeaderboard()
        } catch {
            throw SocialError.from(error)
        }
    }

    // MARK: - Leaderboard

    func setPeriod(_ newPeriod: FriendsLeaderboardPeriod) async {
        guard period != newPeriod else { return }
        period = newPeriod
        await refreshLeaderboard()
    }

    func refreshLeaderboard() async {
        guard AuthService.shared.isSignedIn else {
            leaderboard = []
            return
        }
        isLoadingLeaderboard = true
        defer { isLoadingLeaderboard = false }
        struct Params: Encodable {
            let period: String
            let p_week_key: String
        }
        do {
            let rows: [FriendLeaderboardEntry] = try await client
                .rpc("friends_leaderboard", params: Params(period: period.rpcValue, p_week_key: League.shared.weekKey()))
                .execute()
                .value
            leaderboard = rows
        } catch {
            #if DEBUG
            print("[Social] refreshLeaderboard failed: \(error)")
            #endif
        }
    }

    func refreshAll() async {
        await refreshMyHandle()
        await reportStats()
        await refreshLeaderboard()
        await refreshPendingRequests()
    }
}
