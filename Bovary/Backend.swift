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

    // The publishable key is meant to ship in the app; row-level security does the guarding.
    private static let projectURL = URL(string: "https://ybufanypeamzxnsqsvzf.supabase.co")!
    private static let publishableKey = "sb_publishable_twI_ctVHUTvuE6u76mRbbA_yJQ73WTS"

    let client = SupabaseClient(supabaseURL: Backend.projectURL, supabaseKey: Backend.publishableKey)

    private(set) var signedIn = false
    private var pending: Task<Void, Never>?
    private var appleSignIn: AppleSignIn?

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
            await signIn()
            await firstSync()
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
        if client.auth.currentSession != nil {
            signedIn = true
            return
        }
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

    /// Sign in with the member's own account. The account then holds the
    /// progress: what it already has wins over this device, and a new account
    /// receives what is on the device.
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
        signedIn = true
        do {
            let remote: UserState = try await client.rpc("get_user_state").execute().value
            if remote.isEmpty {
                await push()
            } else {
                await MainActor.run { UserStore.shared.adopt(remote) }
            }
        } catch {
            // The next change retries.
        }
    }

    /// The member closed the sheet: nothing to report.
    static func isCancellation(_ error: Error) -> Bool {
        if let error = error as? ASAuthorizationError, error.code == .canceled { return true }
        if let error = error as? ASWebAuthenticationSessionError, error.code == .canceledLogin { return true }
        return error is CancellationError
    }

    /// Back to an anonymous account. What is on the device stays on the device.
    func signOut() async {
        try? await client.auth.signOut()
        signedIn = false
        Analytics.track("account_signed_out")
        await signIn()
    }

    /// Erase the account and everything backed up under it (the database
    /// function `delete_account`), then carry on anonymously.
    func deleteAccount() async throws {
        try await client.rpc("delete_account").execute()
        try? await client.auth.signOut()
        signedIn = false
        Analytics.track("account_deleted")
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

    /// A fresh install takes the server's copy; otherwise the device wins.
    private func firstSync() async {
        guard signedIn else { return }
        do {
            let remote: UserState = try await client.rpc("get_user_state").execute().value
            let local = await MainActor.run { UserStore.shared.snapshot() }
            if local.isEmpty && !remote.isEmpty {
                await MainActor.run { UserStore.shared.adopt(remote) }
            } else {
                await push()
            }
        } catch {
            // Try again at the next change.
        }
    }

    /// Called after every local change. Waits two seconds so a burst of changes is one request.
    func scheduleSync() {
        pending?.cancel()
        pending = Task {
            try? await Task.sleep(nanoseconds: 2_000_000_000)
            if Task.isCancelled { return }
            await push()
        }
    }

    private func push() async {
        guard signedIn else { return }
        let snapshot = await MainActor.run { UserStore.shared.snapshot() }
        do {
            try await client.rpc("sync_user_state", params: SyncParameters(state: snapshot)).execute()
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
