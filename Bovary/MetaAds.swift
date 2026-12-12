import AppTrackingTransparency
import FacebookCore
import Foundation
import RevenueCat
import UIKit

/// Meta (Facebook and Instagram ads): the SDK that tells Meta which ads bring
/// installs, trials and subscriptions, so the campaigns can be measured and optimised.
///
/// The app's Meta identifiers are build settings (META_APP_ID and
/// META_CLIENT_TOKEN in project.yml), read through BovaryInfo.plist. Left empty,
/// the SDK is never started and every call here does nothing.
///
/// The events Meta receives are chosen in one place, `forward`, from the events
/// the app already records for Supabase: nothing else in the app talks to Meta.
enum MetaAds {
    /// Whether the app knows its Meta identifiers.
    static var isConfigured: Bool {
        let id = Bundle.main.object(forInfoDictionaryKey: "FacebookAppID") as? String ?? ""
        let token = Bundle.main.object(forInfoDictionaryKey: "FacebookClientToken") as? String ?? ""
        return !id.isEmpty && !token.isEmpty && !id.hasPrefix("$(")
    }

    /// Also sends the trials and the subscriptions bought in the app. Off: RevenueCat's
    /// Meta integration sends them from its servers, so the SDK's automatic logging is off
    /// too (FacebookAutoLogAppEventsEnabled = NO, and "Log in-app events automatically" = No
    /// at Meta), or Meta would count each purchase twice.
    static let sendsPurchases = false

    /// At launch, from the application delegate.
    static func start(_ application: UIApplication, options: [UIApplication.LaunchOptionsKey: Any]?) {
        guard isConfigured else { return }
        ApplicationDelegate.shared.application(application, didFinishLaunchingWithOptions: options)
        shareIdentifiersWithRevenueCat()
    }

    /// Each time the app comes to the front. With automatic logging off, this is what tells
    /// Meta about the install and each launch (with or without the tracking permission).
    static func activate() {
        guard isConfigured else { return }
        AppEvents.shared.activateApp()
    }

    /// RevenueCat's Meta integration sends the trials, conversions and renewals
    /// from its servers; it matches them to the install by Meta's anonymous ID
    /// and, with permission, the advertising identifier.
    static func shareIdentifiersWithRevenueCat() {
        guard isConfigured, Purchases.isConfigured else { return }
        Purchases.shared.attribution.setFBAnonymousID(AppEvents.shared.anonymousID)
        Purchases.shared.attribution.collectDeviceIdentifiers()
    }

    /// A link opened the app (a Meta ad's deep link, among others).
    static func open(_ url: URL) {
        guard isConfigured else { return }
        ApplicationDelegate.shared.application(UIApplication.shared, open: url, options: [:])
    }

    /// Asks once whether Meta may link this app to the member's activity in
    /// other apps (App Tracking Transparency). Without it, Meta still counts
    /// installs and events, anonymously, through SKAdNetwork.
    static func requestTracking() {
        // Without Meta there is nothing to ask for: Apple refuses a prompt for tracking that does not happen.
        guard isConfigured, ATTrackingManager.trackingAuthorizationStatus == .notDetermined else { return }
        // A short pause: iOS does not show the prompt while a page is changing.
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) {
            ATTrackingManager.requestTrackingAuthorization { status in
                let answer: String
                switch status {
                case .authorized: answer = "authorized"
                case .denied: answer = "denied"
                case .restricted: answer = "restricted"
                default: answer = "not_determined"
                }
                Analytics.track("tracking_permission", ["status": answer])
                // The advertising identifier exists only now that the member allowed it.
                if status == .authorized { shareIdentifiersWithRevenueCat() }
            }
        }
    }

    /// The tracking permission, for the install's row in Supabase.
    static var trackingStatus: String {
        switch ATTrackingManager.trackingAuthorizationStatus {
        case .authorized: return "authorized"
        case .denied: return "denied"
        case .restricted: return "restricted"
        default: return "not_determined"
        }
    }

    /// Called by Analytics for every event: the few that matter to the ads go on to Meta,
    /// under Meta's standard names so its campaigns can optimise for them.
    static func forward(_ name: String, _ props: [String: Any?]) {
        guard isConfigured else { return }
        let value = props["price"].flatMap { $0 as? Double }
        let currency = props["currency"].flatMap { $0 as? String }
        var parameters: [AppEvents.ParameterName: Any] = [:]
        if let currency { parameters[.currency] = currency }
        if let product = props["product"].flatMap({ $0 as? String }) { parameters[.contentID] = product }

        switch name {
        case "onboarding_completed":
            AppEvents.shared.logEvent(.completedRegistration, parameters: [.registrationMethod: "onboarding"])
        case "account_connected":
            let provider = props["provider"].flatMap { $0 as? String } ?? "unknown"
            AppEvents.shared.logEvent(AppEvents.Name("AccountConnected"), parameters: [.registrationMethod: provider])
        case "paywall_viewed":
            parameters[.contentType] = "paywall"
            AppEvents.shared.logEvent(.viewedContent, parameters: parameters)
        case "purchase_started":
            if let value {
                AppEvents.shared.logEvent(.initiatedCheckout, valueToSum: value, parameters: parameters)
            } else {
                AppEvents.shared.logEvent(.initiatedCheckout, parameters: parameters)
            }
        case "purchase_completed":
            guard sendsPurchases else { return }
            let trial = props["trial_days"].flatMap { $0 as? Int } ?? 0
            let event: AppEvents.Name = trial > 0 ? .startTrial : .subscribe
            if let value {
                AppEvents.shared.logEvent(event, valueToSum: value, parameters: parameters)
            } else {
                AppEvents.shared.logEvent(event, parameters: parameters)
            }
        case "level_finished":
            guard props["passed"].flatMap({ $0 as? Bool }) == true,
                  props["replay"].flatMap({ $0 as? Bool }) != true,
                  let level = props["level"].flatMap({ $0 as? Int }) else { return }
            AppEvents.shared.logEvent(.achievedLevel, parameters: [.level: "\(level)"])
        case "acquisition_source":
            let source = props["source"].flatMap { $0 as? String } ?? "unknown"
            AppEvents.shared.logEvent(AppEvents.Name("AcquisitionSource"),
                                      parameters: [AppEvents.ParameterName("source"): source])
        default:
            break
        }
    }
}

/// Starts Meta's SDK at launch and hands it the links that open the app.
final class AppDelegate: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        MetaAds.start(application, options: launchOptions)
        return true
    }
}
