import AdServices
import Foundation
import Security
import SwiftUI
import UIKit
import UserNotifications
import WidgetKit

/// Everything the app learns about how it is used, sent to Supabase.
///
/// Each event is put in a queue kept on disk, then sent in batches to the
/// database function `log_events`: every twenty seconds, as soon as the queue
/// grows, and when the app leaves the screen. Each batch also carries what the
/// app knows about the install at that moment (device, language, settings,
/// subscription, counts), which becomes the install's row in `installs`.
/// It works with or without an account: the publishable key is enough.
///
/// The install id is a random uuid, also kept in the Keychain, so an install
/// that comes back after the app was deleted is recognised as a reinstall.
/// Every call is quiet: a lost connection only delays the events.
///
/// The events and their details are listed in the README (section Analytics).
final class Analytics {
    static let shared = Analytics()

    /// One detail of an event, or of the install.
    enum Value: Codable {
        case string(String)
        case int(Int)
        case double(Double)
        case bool(Bool)
        case strings([String])
        case object([String: Value])
        case null

        init(from decoder: Decoder) throws {
            let container = try decoder.singleValueContainer()
            if container.decodeNil() {
                self = .null
            } else if let value = try? container.decode(Bool.self) {
                self = .bool(value)
            } else if let value = try? container.decode(Int.self) {
                self = .int(value)
            } else if let value = try? container.decode(Double.self) {
                self = .double(value)
            } else if let value = try? container.decode(String.self) {
                self = .string(value)
            } else if let value = try? container.decode([String].self) {
                self = .strings(value)
            } else if let value = try? container.decode([String: Value].self) {
                self = .object(value)
            } else {
                self = .null
            }
        }

        func encode(to encoder: Encoder) throws {
            var container = encoder.singleValueContainer()
            switch self {
            case let .string(value): try container.encode(value)
            case let .int(value): try container.encode(value)
            case let .double(value): try container.encode(value)
            case let .bool(value): try container.encode(value)
            case let .strings(value): try container.encode(value)
            case let .object(value): try container.encode(value)
            case .null: try container.encodeNil()
            }
        }

        /// Any plain value: text, number, yes or no, a list of texts, a date.
        static func from(_ any: Any?) -> Value {
            guard let any else { return .null }
            let mirror = Mirror(reflecting: any)
            if mirror.displayStyle == .optional {
                guard let wrapped = mirror.children.first?.value else { return .null }
                return from(wrapped)
            }
            switch any {
            case let value as Value: return value
            case let value as Bool: return .bool(value)
            case let value as Int: return .int(value)
            case let value as Double: return value.isFinite ? .double(value) : .null
            case let value as Decimal: return .double(NSDecimalNumber(decimal: value).doubleValue)
            case let value as String: return .string(String(value.prefix(500)))
            case let value as [String]: return .strings(Array(value.prefix(50)))
            case let value as Date: return .string(Analytics.timestamp(value))
            default: return .string(String(describing: any))
            }
        }
    }

    struct Event: Codable {
        let id: String
        let name: String
        let ts: String
        let sessionID: String
        let screen: String?
        let language: String
        let appVersion: String
        let isPremium: Bool
        let props: [String: Value]

        enum CodingKeys: String, CodingKey {
            case name, ts, screen, language, props
            case id = "event_id"
            case sessionID = "session_id"
            case appVersion = "app_version"
            case isPremium = "is_premium"
        }
    }

    /// What RevenueCat says about the member's subscription.
    struct Subscription {
        var isPremium = false
        var period: String?
        var product: String?
        var expiresAt: Date?
        var willRenew: Bool?
        var appUserID: String?
    }

    let installID: String
    /// The Keychain remembered an install id although the app's own storage was empty.
    let isReinstall: Bool
    /// When this install first opened (kept on the device).
    let installedAt: Date
    private let isFirstLaunch: Bool

    /// The page or tab on screen, sent with every event.
    private(set) var screen = "launch"
    private(set) var sessionID = UUID().uuidString.lowercased()
    private var foregroundSince: Date?
    private var backgroundedAt: Date?
    private var openedFromNotification = false
    var subscription = Subscription()

    private var queue: [Event] = []
    private var sending = false
    private var dirty = false
    private var timer: Timer?
    private var notificationStatus: String?
    private var widgets: [String]?

    private static let keychainService = "com.vikstudios.bovary.analytics"
    private static let installKey = "analyticsInstallID"
    private static let installedAtKey = "analyticsInstalledAt"
    private static let sessionsKey = "analyticsSessions"
    private static let attributionKey = "analyticsAttribution"
    private static let maxQueue = 3000
    #if targetEnvironment(simulator)
    private static let isSimulator = true
    #else
    private static let isSimulator = false
    #endif
    private static let batchSize = 200

    private static let formatter: ISO8601DateFormatter = {
        let formatter = ISO8601DateFormatter()
        formatter.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        return formatter
    }()

    static func timestamp(_ date: Date) -> String {
        formatter.string(from: date)
    }

    private static var queueURL: URL {
        FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("analytics_queue.json")
    }

    private init() {
        let defaults = UserDefaults.standard
        if let saved = defaults.string(forKey: Analytics.installKey) {
            installID = saved
            isReinstall = defaults.bool(forKey: "analyticsReinstall")
            isFirstLaunch = false
        } else if let kept = Analytics.keychainRead() {
            installID = kept
            isReinstall = true
            isFirstLaunch = true
        } else {
            installID = UUID().uuidString.lowercased()
            isReinstall = false
            isFirstLaunch = true
        }
        if isFirstLaunch {
            defaults.set(installID, forKey: Analytics.installKey)
            defaults.set(isReinstall, forKey: "analyticsReinstall")
            defaults.set(Date().timeIntervalSince1970, forKey: Analytics.installedAtKey)
            Analytics.keychainWrite(installID)
        }
        let stamp = defaults.double(forKey: Analytics.installedAtKey)
        installedAt = stamp > 0 ? Date(timeIntervalSince1970: stamp) : Date()

        if let data = try? Data(contentsOf: Analytics.queueURL),
           let saved = try? JSONDecoder().decode([Event].self, from: data) {
            queue = saved
        }
    }

    // MARK: - Starting and sessions

    /// At launch: the first open of an install, and the regular sending.
    func start() {
        if isFirstLaunch {
            Analytics.track("first_open", ["reinstall": isReinstall])
        }
        Analytics.track("app_launch", ["cold": true])
        timer = Timer.scheduledTimer(withTimeInterval: 20, repeats: true) { [weak self] _ in
            self?.tick()
        }
        refreshContext()
    }

    /// The app came to the front. Away for less than thirty minutes, it is the same session.
    func didBecomeActive() {
        let now = Date()
        if let away = backgroundedAt, now.timeIntervalSince(away) < 30 * 60 {
            backgroundedAt = nil
            foregroundSince = now
            Analytics.track("app_foreground", ["away_seconds": Int(now.timeIntervalSince(away))])
            refreshContext()
            return
        }
        guard foregroundSince == nil else { return }
        sessionID = UUID().uuidString.lowercased()
        foregroundSince = now
        backgroundedAt = nil
        let number = UserDefaults.standard.integer(forKey: Analytics.sessionsKey) + 1
        UserDefaults.standard.set(number, forKey: Analytics.sessionsKey)
        let days = Calendar.current.dateComponents([.day], from: installedAt, to: now).day ?? 0
        Analytics.track("session_start", [
            "number": number,
            "days_since_install": days,
            "from_notification": openedFromNotification,
            "hour": Calendar.current.component(.hour, from: now),
            "weekday": Calendar.current.component(.weekday, from: now),
            "streak": UserStore.shared.streak
        ])
        openedFromNotification = false
        refreshContext()
        requestAttribution()
    }

    /// The app left the screen: how long it was used, then send what is waiting.
    func didEnterBackground() {
        guard let since = foregroundSince else { return }
        let seconds = Int(Date().timeIntervalSince(since))
        foregroundSince = nil
        backgroundedAt = Date()
        Analytics.track("app_background", ["seconds": seconds])
        save()
        var task = UIBackgroundTaskIdentifier.invalid
        task = UIApplication.shared.beginBackgroundTask(withName: "analytics") {
            UIApplication.shared.endBackgroundTask(task)
            task = .invalid
        }
        flush {
            if task != .invalid {
                UIApplication.shared.endBackgroundTask(task)
                task = .invalid
            }
        }
    }

    /// A notification was tapped: the session it opens says so.
    func notificationOpened() {
        openedFromNotification = true
    }

    // MARK: - Events

    /// Records an event. Details are plain values: text, numbers, yes or no, lists of texts.
    static func track(_ name: String, _ props: [String: Any?] = [:]) {
        guard Thread.isMainThread else {
            DispatchQueue.main.async { shared.record(name, props) }
            return
        }
        shared.record(name, props)
    }

    /// Records the page on screen, for the events that follow.
    static func screen(_ name: String, _ props: [String: Any?] = [:]) {
        guard Thread.isMainThread else {
            DispatchQueue.main.async { screen(name, props) }
            return
        }
        guard shared.screen != name else { return }
        shared.screen = name
        track("screen_viewed", props.merging(["screen": name]) { first, _ in first })
    }

    /// Sets the page on screen without recording a view (the onboarding records its own pages).
    static func setScreen(_ name: String) {
        guard Thread.isMainThread else {
            DispatchQueue.main.async { setScreen(name) }
            return
        }
        shared.screen = name
    }

    private func record(_ name: String, _ props: [String: Any?]) {
        // The few events that matter to the ads also go to Meta (see MetaAds.forward).
        MetaAds.forward(name, props)
        // The simulator (the screenshots of the iOS check, a developer) sends nothing: only real devices count.
        if Analytics.isSimulator { return }
        var details: [String: Value] = [:]
        // The paywall and purchase events say which version of the paywall they come from.
        if PaywallVariant.concerns(name) {
            details["paywall_variant"] = .string(PaywallVariant.current)
        }
        for (key, value) in props {
            let converted = Value.from(value)
            if case .null = converted { continue }
            details[key] = converted
        }
        let event = Event(id: UUID().uuidString.lowercased(), name: name, ts: Analytics.timestamp(Date()),
                          sessionID: sessionID, screen: screen, language: Translations.language.rawValue,
                          appVersion: Analytics.appVersion, isPremium: subscription.isPremium, props: details)
        queue.append(event)
        if queue.count > Analytics.maxQueue {
            queue.removeFirst(queue.count - Analytics.maxQueue)
        }
        dirty = true
        if queue.count >= 25 {
            flush()
        }
    }

    private func tick() {
        flush()
        if dirty { save() }
    }

    /// Sends what is waiting, a batch at a time.
    func flush(_ completion: (() -> Void)? = nil) {
        // The queue is only touched on the main thread; a purchase's task may call from elsewhere.
        guard Thread.isMainThread else {
            DispatchQueue.main.async { self.flush(completion) }
            return
        }
        guard !sending, !queue.isEmpty else {
            completion?()
            return
        }
        sending = true
        let batch = Array(queue.prefix(Analytics.batchSize))
        let context = installContext()
        Task {
            let sent = await Backend.shared.logEvents(install: context, events: batch)
            await MainActor.run {
                self.sending = false
                guard sent else {
                    completion?()
                    return
                }
                let ids = Set(batch.map(\.id))
                self.queue.removeAll { ids.contains($0.id) }
                self.save()
                if self.queue.isEmpty {
                    completion?()
                } else {
                    self.flush(completion)
                }
            }
        }
    }

    private func save() {
        dirty = false
        let url = Analytics.queueURL
        guard let data = try? JSONEncoder().encode(queue) else { return }
        try? FileManager.default.createDirectory(at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
        try? data.write(to: url, options: .atomic)
    }

    // MARK: - The install

    static var appVersion: String {
        Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? ""
    }

    static var build: String {
        Bundle.main.object(forInfoDictionaryKey: "CFBundleVersion") as? String ?? ""
    }

    /// Where this copy of the app comes from.
    static var channel: String {
        #if DEBUG
        return "debug"
        #else
        return Bundle.main.appStoreReceiptURL?.lastPathComponent == "sandboxReceipt" ? "testflight" : "appstore"
        #endif
    }

    /// "iPhone16,2", the model's own code.
    static var deviceModel: String {
        var info = utsname()
        uname(&info)
        let mirror = Mirror(reflecting: info.machine)
        return mirror.children.reduce(into: "") { result, element in
            guard let value = element.value as? Int8, value != 0 else { return }
            result.append(Character(UnicodeScalar(UInt8(value))))
        }
    }

    /// The notification permission and the widgets on the screens, which iOS only tells asynchronously.
    private func refreshContext() {
        UNUserNotificationCenter.current().getNotificationSettings { settings in
            let status: String
            switch settings.authorizationStatus {
            case .notDetermined: status = "not_determined"
            case .denied: status = "denied"
            case .authorized: status = "authorized"
            case .provisional: status = "provisional"
            case .ephemeral: status = "ephemeral"
            @unknown default: status = "unknown"
            }
            DispatchQueue.main.async { self.notificationStatus = status }
        }
        WidgetCenter.shared.getCurrentConfigurations { result in
            guard case let .success(infos) = result else { return }
            let families = infos.map { String(describing: $0.family) }.sorted()
            DispatchQueue.main.async {
                if let previous = self.widgets, previous != families {
                    Analytics.track("widgets_changed", ["widgets": families, "before": previous])
                }
                self.widgets = families
            }
        }
    }

    /// Everything known about the install right now, in the shape `log_events` reads.
    private func installContext() -> [String: Value] {
        let defaults = UserDefaults.standard
        let state = UserStore.shared.state
        let screen = UIScreen.main
        let colorIndex = WidgetSettings.defaults?.integer(forKey: WidgetSettings.colorKey) ?? 0
        let color = WidgetSettings.colors.indices.contains(colorIndex) ? WidgetSettings.colors[colorIndex].name : nil

        var context: [String: Any?] = [
            "install_id": installID,
            // The Android app sends the same description with "android".
            "platform": "ios",
            "installed_at": installedAt,
            "is_reinstall": isReinstall,
            "idfv": UIDevice.current.identifierForVendor?.uuidString,
            "rc_app_user_id": subscription.appUserID,
            "app_version": Analytics.appVersion,
            "build": Analytics.build,
            "os_version": UIDevice.current.systemVersion,
            "device_model": Analytics.deviceModel,
            "device_locale": Locale.current.identifier,
            "device_languages": Array(Locale.preferredLanguages.prefix(10)),
            "region": Locale.current.region?.identifier,
            "timezone": TimeZone.current.identifier,
            "utc_offset_min": TimeZone.current.secondsFromGMT() / 60,
            "language": Translations.language.rawValue,
            "voice": defaults.string(forKey: "voiceLanguage"),
            "display_name": state.displayName.isEmpty ? nil : state.displayName,
            "weekly_goal": state.onboarding[WeeklyGoal.question] == nil ? nil : WeeklyGoal.current,
            "notification_status": notificationStatus,
            "reminders_per_day": defaults.object(forKey: "remindersPerDay") as? Int ?? 10,
            "reminder_start_min": defaults.object(forKey: "reminderStart") as? Int ?? 9 * 60,
            "reminder_end_min": defaults.object(forKey: "reminderEnd") as? Int ?? 22 * 60,
            "theme": defaults.integer(forKey: "theme"),
            "icon_character": defaults.integer(forKey: "iconCharacter"),
            "icon_background": defaults.integer(forKey: "iconBackground"),
            "widget_color": color,
            "widgets": widgets,
            "has_account": Backend.shared.hasAccount,
            "auth_provider": Backend.shared.hasAccount ? defaults.string(forKey: "authProvider") : nil,
            "is_premium": subscription.isPremium,
            "premium_period": subscription.period,
            "premium_product": subscription.product,
            "premium_expires_at": subscription.expiresAt,
            "premium_will_renew": subscription.willRenew,
            "favorites_count": state.favorites.count,
            "collections_count": state.collections.count,
            "custom_words_count": state.customWords.count,
            "history_count": state.history.count,
            "known_words": ReviewStore.shared.allBoxes.values.filter { $0 >= 5 }.count,
            "streak": UserStore.shared.streak,
            // Where the member says they heard of Bovary, and whether Meta may follow the install.
            "acquisition_source": AcquisitionSource.current,
            "tracking_status": MetaAds.trackingStatus
        ]
        context["device"] = Value.object([
            "platform": .string("ios"),
            "channel": .string(Analytics.channel),
            "onboarded": .bool(defaults.bool(forKey: "hasOnboarded")),
            "screen": .string("\(Int(screen.bounds.width))x\(Int(screen.bounds.height))"),
            "scale": .double(Double(screen.scale)),
            "text_size": .string(UIApplication.shared.preferredContentSizeCategory.rawValue),
            "voiceover": .bool(UIAccessibility.isVoiceOverRunning),
            "reduce_motion": .bool(UIAccessibility.isReduceMotionEnabled),
            "bold_text": .bool(UIAccessibility.isBoldTextEnabled),
            "low_power": .bool(ProcessInfo.processInfo.isLowPowerModeEnabled),
            "dark_mode": .bool(screen.traitCollection.userInterfaceStyle == .dark),
            "currency": Locale.current.currency.map { Value.string($0.identifier) } ?? Value.null,
            "calendar": .string(String(describing: Calendar.current.identifier)),
            "first_weekday": .int(Calendar.current.firstWeekday),
            "sessions": .int(defaults.integer(forKey: Analytics.sessionsKey))
        ])

        var result: [String: Value] = [:]
        for (key, value) in context {
            let converted = Value.from(value)
            if case .null = converted { continue }
            result[key] = converted
        }
        return result
    }

    // MARK: - Apple Search Ads

    /// Asks Apple which Search Ads campaign brought the install, through the
    /// Edge Function `asa-attribution`. Tried at each session until Apple answers,
    /// for a week at most.
    private func requestAttribution() {
        let defaults = UserDefaults.standard
        guard !defaults.bool(forKey: Analytics.attributionKey),
              Date().timeIntervalSince(installedAt) < 7 * 86_400 else { return }
        let install = installID
        Task.detached(priority: .utility) {
            guard let token = try? AAAttribution.attributionToken() else { return }
            let status = await Backend.shared.sendAttribution(installID: install, token: token)
            if status == "ok" || status == "invalid" {
                UserDefaults.standard.set(true, forKey: Analytics.attributionKey)
            }
        }
    }

    // MARK: - Keychain

    private static func keychainQuery() -> [String: Any] {
        [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: keychainService,
            kSecAttrAccount as String: "install_id"
        ]
    }

    private static func keychainRead() -> String? {
        var query = keychainQuery()
        query[kSecReturnData as String] = true
        query[kSecMatchLimit as String] = kSecMatchLimitOne
        var item: CFTypeRef?
        guard SecItemCopyMatching(query as CFDictionary, &item) == errSecSuccess,
              let data = item as? Data,
              let value = String(data: data, encoding: .utf8),
              UUID(uuidString: value) != nil else { return nil }
        return value.lowercased()
    }

    private static func keychainWrite(_ value: String) {
        SecItemDelete(keychainQuery() as CFDictionary)
        var query = keychainQuery()
        query[kSecValueData as String] = Data(value.utf8)
        query[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlock
        SecItemAdd(query as CFDictionary, nil)
    }
}

/// Learns when a notification is tapped. Notifications that arrive while the
/// app is open stay hidden, as before.
final class NotificationTracker: NSObject, UNUserNotificationCenterDelegate {
    static let shared = NotificationTracker()

    func userNotificationCenter(_ center: UNUserNotificationCenter,
                                didReceive response: UNNotificationResponse,
                                withCompletionHandler completionHandler: @escaping () -> Void) {
        let request = response.notification.request
        let identifier = request.identifier
        let kind = identifier.split(separator: "-").first.map(String.init) ?? identifier
        DispatchQueue.main.async {
            Analytics.shared.notificationOpened()
            Analytics.track("notification_opened", [
                "id": identifier,
                "kind": kind,
                "lemma": request.content.userInfo["lemma"] as? String,
                "action": response.actionIdentifier == UNNotificationDefaultActionIdentifier ? "open" : "dismiss"
            ])
            // The lesson of the word that was shown.
            if response.actionIdentifier == UNNotificationDefaultActionIdentifier,
               let lemma = request.content.userInfo["lemma"] as? String {
                WordLink.shared.open(lemma, language: request.content.userInfo["language"] as? String)
            }
        }
        completionHandler()
    }
}

extension View {
    /// Records that this page was shown.
    func trackScreen(_ name: String, _ props: [String: Any?] = [:]) -> some View {
        onAppear { Analytics.screen(name, props) }
    }
}
