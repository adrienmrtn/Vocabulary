import Foundation

/// A build that runs for the team, not on the App Store: a debug build, or a
/// TestFlight build (its receipt is a sandbox one). Testers who already used
/// their free trial must still see the whole onboarding, trial pages and
/// paywall included, and be able to replay it from the settings.
enum TestBuild {
    static let isActive: Bool = {
        #if DEBUG
        return true
        #else
        return Bundle.main.appStoreReceiptURL?.lastPathComponent == "sandboxReceipt"
        #endif
    }()
}
