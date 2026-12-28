import AuthenticationServices
import CryptoKit
import Foundation
import Supabase
import UIKit

/// The link to Supabase: the word catalogue, a silent anonymous account, and
/// the backup of the member's data. Every call fails quietly, because the app
/// must keep working offline with the bundled catalogue and the local store.
final class Backend {
    static let shared = Backend()

    /// What device and server last agreed on, the server's copy as last read,
    /// and the account both belong to: they tell a removal from an addition.
    private static let sentKey = "syncSent"
    private static let seenKey = "syncSeen"
    private static let savedUserKey = "syncSavedUser"
    /// Whether the session is an Apple or Google account, not an anonymous one.
    private static let accountKey = "signedInWithAccount"

    /// The Supabase id of the member's Apple or Google account, in Supabase's
    /// own lowercase form, or nil while they are anonymous. RevenueCat knows
    /// the member under this id, on iOS and Android alike.
    var accountUserID: String? {
        guard UserDefaults.standard.bool(forKey: Self.accountKey) else { return nil }
        return client.auth.currentSession?.user.id.uuidString.lowercased()
    }

    // The publishable key is meant to ship in the app; row-level security does the guarding.
    private static let projectURL = URL(string: "https://ybufanypeamzxnsqsvzf.supabase.co")!
    private static let publishableKey = "sb_publishable_twI_ctVHUTvuE6u76mRbbA_yJQ73WTS"

    let client = SupabaseClient(supabaseURL: Backend.projectURL, supabaseKey: Backend.publishableKey)

    private(set) var signedIn = false
    private var pending: Task<Void, Never>?
    private var appleSignIn: AppleSignIn?
    private var signingIn: Task<Void, Never>?

    /// Goes up each time the account changes (sign-in, sign-out, deletion), so
    /// that a request started for the previous account is not used for the next.
    private var generation = 0
    /// The generation whose server copy has been fetched and merged into the
    /// device. Nothing is pushed for a generation before that has happened.
    private var mergedGeneration = -1
    /// When that copy was fetched. The app can stay open for days while the
    /// member uses another device: an old copy is fetched again before a push.
    private var mergedAt = Date.distantPast

    /// True once the member has signed in with Apple or Google.
    var hasAccount: Bool {
        guard let user = client.auth.currentSession?.user else { return false }
        return !user.isAnonymous
    }

    /// The address of the member's account, when the provider shared one.
    var accountEmail: String? {
        hasAccount ? client.auth.currentSession?.user.email : nil
    }

    private init() {}

    /// Where the last downloaded catalogue of a language is kept. Read at the next launch.
    static func catalogCacheURL(for language: AppLanguage) -> URL {
        let folder = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        let name = language == .english ? "catalog.json" : "catalog_\(language.rawValue).json"
        return folder.appendingPathComponent(name)
    }

    /// The member changed language: fetch that catalogue for the next launch.
    func languageChanged() {
        Task { await refreshCatalog() }
    }

    func start() {
        Task {
            await refreshCatalog()
            await sync()
        }
    }

    /// Download the published words of the chosen language and keep them for the next launch.
    private func refreshCatalog() async {
        let language = Translations.language
        do {
            let data = try await client.from("catalog_localized").select()
                .eq("language", value: language.rawValue).execute().data
            let words = try JSONDecoder().decode([Word].self, from: data)
            guard !words.isEmpty else { return }
            let url = Backend.catalogCacheURL(for: language)
            try FileManager.default.createDirectory(at: url.deletingLastPathComponent(),
                                                    withIntermediateDirectories: true)
            try data.write(to: url, options: .atomic)
        } catch {
            // Offline, or the project is unreachable: keep what we have.
        }
    }

    /// An anonymous account, so data can be backed up before the member signs in
    /// with Apple or Google. Needs "Anonymous sign-ins" enabled in the project.
    private func signIn() async {
        // One sign-in at a time: the duels may ask while the launch's is on its way.
        if let running = signingIn {
            await running.value
            return
        }
        let task = Task { await self.signInNow() }
        signingIn = task
        await task.value
        signingIn = nil
    }

    /// The duels and friends need the account: the same silent sign-in, never a second one.
    func ensureSignedIn() async {
        await signIn()
    }

    private func signInNow() async {
        if let id = client.auth.currentSession?.user.id {
            signedIn = true
            // RevenueCat's webhook links its events to this Supabase user.
            Subscriptions.shared.identify(userID: id.uuidString.lowercased())
            return
        }
        // CI opens a page per launch for its screenshots, unsigned, so no session is
        // ever kept: it must not leave an account behind each time.
        let launch = UserDefaults.standard
        guard launch.object(forKey: "screenshotTab") == nil,
              launch.object(forKey: "onboardingStep") == nil else { return }
        do {
            try await client.auth.signInAnonymously()
            signedIn = true
        } catch {
            signedIn = false
        }
        if let id = client.auth.currentSession?.user.id {
            Subscriptions.shared.identify(userID: id.uuidString.lowercased())
        }
    }

    // MARK: - Apple and Google

    enum Provider {
        case apple, google
    }

    /// Sign in with the member's own account. What the account already holds
    /// is joined with what is on this device, and the result is kept on both.
    ///
    /// Apple uses the system sheet and hands its identity token to Supabase.
    /// Google opens Supabase's web sign-in and comes back through the
    /// "bovary://login-callback" address, which must be in the project's
    /// redirect URLs.
    func signIn(with provider: Provider) async throws {
        let name = provider == .apple ? "apple" : "google"
        Analytics.track("account_sign_in_started", ["provider": name])
        do {
            try await authenticate(with: provider)
        } catch {
            let cancelled = Backend.isCancellation(error)
            Analytics.track(cancelled ? "account_sign_in_cancelled" : "account_failed",
                            ["provider": name, "error": (cancelled ? nil : String(describing: error)) as String?])
            throw error
        }
        UserDefaults.standard.set(name, forKey: "authProvider")
        if let id = client.auth.currentSession?.user.id {
            Subscriptions.shared.identify(userID: id.uuidString.lowercased())
        }
        Analytics.track("account_connected", ["provider": name])
    }

    private func authenticate(with provider: Provider) async throws {
        switch provider {
        case .apple:
            let helper = AppleSignIn()
            appleSignIn = helper
            defer { appleSignIn = nil }
            let credential = try await helper.run()
            _ = try await client.auth.signInWithIdToken(
                credentials: OpenIDConnectCredentials(provider: .apple, idToken: credential.token,
                                                      nonce: credential.nonce))
        case .google:
            _ = try await client.auth.signInWithOAuth(provider: .google,
                                                      redirectTo: URL(string: "bovary://login-callback"))
        }
        // Another account from here on: its copy has to be fetched and merged
        // before anything is pushed to it.
        pending?.cancel()
        generation += 1
        signedIn = true
        // The collections and own words on this device were backed up under the
        // anonymous account just left, which still owns their ids: with new
        // ids, this account can keep them too.
        await MainActor.run { UserStore.shared.renewIdentifiers() }
        forgetSync()
        UserDefaults.standard.set(true, forKey: Self.accountKey)
        // Purchases follow the account, from one device to the next.
        Subscriptions.shared.identify(as: accountUserID)
        await sync()
    }

    /// The member closed the sheet: nothing to report.
    static func isCancellation(_ error: Error) -> Bool {
        if let error = error as? ASAuthorizationError, error.code == .canceled { return true }
        if let error = error as? ASWebAuthenticationSessionError, error.code == .canceledLogin { return true }
        return error is CancellationError
    }

    /// Back to an anonymous account. What is on the device stays on the device,
    /// but its collections and own words get new ids: the old ones belong to
    /// the account just left, and the next account could not back them up.
    func signOut() async {
        pending?.cancel()
        generation += 1
        try? await client.auth.signOut()
        signedIn = false
        forgetSync()
        UserDefaults.standard.set(false, forKey: Self.accountKey)
        Subscriptions.shared.forget()
        await MainActor.run { UserStore.shared.renewIdentifiers() }
        Analytics.track("account_signed_out")
        await signIn()
        scheduleSync()
    }

    /// Erase the account and everything backed up under it (the database
    /// function `delete_account`), erase what is on this device too, then
    /// carry on anonymously with nothing.
    func deleteAccount() async throws {
        try await deleteMyData()
    }

    /// Erase everything the member owns, on the server and on this device,
    /// with or without an Apple or Google account. `delete_account` removes
    /// the caller's own user, anonymous ones included, and the rows of every
    /// member table go with it. Throws, and erases nothing here, when the
    /// server could not be reached.
    func deleteMyData() async throws {
        // Nothing started before this point may push or adopt afterwards.
        pending?.cancel()
        generation += 1
        // Read before the flag is cleared and the session is gone.
        let provider = UserDefaults.standard.bool(forKey: Self.accountKey)
            ? UserDefaults.standard.string(forKey: "authProvider") : nil
        if client.auth.currentSession != nil {
            try await client.rpc("delete_account").execute()
            try? await client.auth.signOut()
            signedIn = false
        }
        forgetSync()
        UserDefaults.standard.set(false, forKey: Self.accountKey)
        Subscriptions.shared.forget()
        Analytics.track("account_deleted", ["provider": provider])
        // With no session, nothing was ever backed up from this install.
        await MainActor.run { UserStore.shared.wipe() }
        await signIn()
    }

    // MARK: - Analytics

    /// Sends a batch of events and the install's description to `log_events`.
    /// Works with the publishable key alone, signed in or not.
    func logEvents(install: [String: Analytics.Value], events: [Analytics.Event]) async -> Bool {
        do {
            try await client.rpc("log_events", params: LogEventsParameters(install: install, events: events)).execute()
            return true
        } catch {
            return false
        }
    }

    /// Hands Apple's Search Ads token to the Edge Function `asa-attribution`.
    /// Returns "ok", "pending" or "invalid", or nil when the call failed.
    func sendAttribution(installID: String, token: String) async -> String? {
        do {
            let result: AttributionResult = try await client.functions.invoke(
                "asa-attribution",
                options: FunctionInvokeOptions(body: AttributionRequest(installID: installID, token: token)))
            return result.status
        } catch {
            return nil
        }
    }

    /// Fetch the server's copy, join it with the device's, keep the result
    /// here, and say whether that worked. Until it has, nothing is pushed.
    private func mergeRemote() async -> Bool {
        let current = generation
        do {
            let remote: UserState = try await client.rpc("get_user_state").execute().value
            // The account changed while the request was out: this copy is not the right one.
            guard current == generation else { return false }
            let user = client.auth.currentSession?.user.id.uuidString
            let known = user != nil && user == UserDefaults.standard.string(forKey: Self.savedUserKey)
            let sent = known ? saved(Self.sentKey) : nil, seen = known ? saved(Self.seenKey) : nil
            await MainActor.run { _ = UserStore.shared.merge(remote, sent: sent, seen: seen) }
            // The device now holds all of the server's copy, but for what it removed.
            save(remote, Self.sentKey)
            save(remote, Self.seenKey)
            UserDefaults.standard.set(user, forKey: Self.savedUserKey)
            mergedGeneration = current
            mergedAt = Date()
            return current == generation
        } catch {
            // Offline or refused: the next sync tries again, and nothing is pushed meanwhile.
            return false
        }
    }

    private func saved(_ key: String) -> UserState? {
        UserDefaults.standard.data(forKey: key).flatMap { try? JSONDecoder().decode(UserState.self, from: $0) }
    }

    private func save(_ state: UserState, _ key: String) {
        UserDefaults.standard.set(try? JSONEncoder().encode(state), forKey: key)
    }

    /// Another account from here on: what was agreed with the last one means nothing to it.
    private func forgetSync() {
        for key in [Self.sentKey, Self.seenKey, Self.savedUserKey] {
            UserDefaults.standard.removeObject(forKey: key)
        }
    }

    /// Everything a sync needs, in order: an account (retried here when the
    /// anonymous sign-in failed at launch), the merge with the server's copy
    /// if it has not happened lately for this account, then the push. The push
    /// replaces the server's copy, so it must never leave without that merge:
    /// it would erase what the member did on another device.
    private func sync() async {
        if !signedIn {
            await signIn()
        }
        guard signedIn else { return }
        if mergedGeneration != generation || abs(mergedAt.timeIntervalSinceNow) > 300 {
            guard await mergeRemote() else { return }
        }
        await push()
    }

    /// Called after every local change. Waits two seconds so a burst of changes is one request.
    func scheduleSync() {
        pending?.cancel()
        pending = Task {
            try? await Task.sleep(nanoseconds: 2_000_000_000)
            if Task.isCancelled { return }
            await sync()
        }
    }

    private func push() async {
        let current = generation
        guard signedIn, mergedGeneration == current else { return }
        let snapshot = await MainActor.run { UserStore.shared.snapshot() }
        // Signed out or erased meanwhile: this copy must not reach the next account.
        guard current == generation else { return }
        do {
            try await client.rpc("sync_user_state", params: SyncParameters(state: snapshot)).execute()
            guard current == generation else { return }
            save(snapshot, Self.sentKey)
        } catch {
            // Kept locally; the next change retries.
        }
    }
}

private struct SyncParameters: Encodable {
    let state: UserState
}

private struct LogEventsParameters: Encodable {
    let install: [String: Analytics.Value]
    let events: [Analytics.Event]

    enum CodingKeys: String, CodingKey {
        case install = "p_install"
        case events = "p_events"
    }
}

private struct AttributionRequest: Encodable {
    let installID: String
    let token: String

    enum CodingKeys: String, CodingKey {
        case token
        case installID = "install_id"
    }
}

private struct AttributionResult: Decodable {
    let status: String
}

/// Runs the system's "Sign in with Apple" sheet and returns the identity token
/// with the nonce it was issued for, which Supabase checks.
final class AppleSignIn: NSObject, ASAuthorizationControllerDelegate,
                         ASAuthorizationControllerPresentationContextProviding {
    struct Missing: Error {}

    private var continuation: CheckedContinuation<(token: String, nonce: String), Error>?
    private var nonce = ""

    func run() async throws -> (token: String, nonce: String) {
        nonce = UUID().uuidString + UUID().uuidString
        let request = ASAuthorizationAppleIDProvider().createRequest()
        request.requestedScopes = [.email, .fullName]
        request.nonce = SHA256.hash(data: Data(nonce.utf8)).map { String(format: "%02x", $0) }.joined()
        let controller = ASAuthorizationController(authorizationRequests: [request])
        controller.delegate = self
        controller.presentationContextProvider = self
        return try await withCheckedThrowingContinuation { continuation in
            self.continuation = continuation
            controller.performRequests()
        }
    }

    func authorizationController(controller: ASAuthorizationController,
                                 didCompleteWithAuthorization authorization: ASAuthorization) {
        if let credential = authorization.credential as? ASAuthorizationAppleIDCredential,
           let data = credential.identityToken,
           let token = String(data: data, encoding: .utf8) {
            continuation?.resume(returning: (token, nonce))
        } else {
            continuation?.resume(throwing: Missing())
        }
        continuation = nil
    }

    func authorizationController(controller: ASAuthorizationController, didCompleteWithError error: Error) {
        continuation?.resume(throwing: error)
        continuation = nil
    }

    func presentationAnchor(for controller: ASAuthorizationController) -> ASPresentationAnchor {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        return scenes.compactMap(\.keyWindow).first ?? ASPresentationAnchor()
    }
}
