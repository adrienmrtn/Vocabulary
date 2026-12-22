import Foundation
import RevenueCat

/// The link to RevenueCat: which plans are on sale, whether the member is
/// subscribed, and the purchase itself.
///
/// What is sold is decided outside the app. Each install gets a version of the
/// paywall from Supabase (PaywallVariant, table `paywall_variants`, drawn by
/// weight): a RevenueCat offering for the paywall and one for the lower price.
/// Without a version, the paywall shows every package of the current offering,
/// and the discount screen the offering named `discountOffering`. No app update
/// is needed to change prices or their shares.
final class Subscriptions: ObservableObject {
    static let shared = Subscriptions()

    /// RevenueCat's public key for the iOS app (it starts with "appl_"). It is
    /// meant to ship in the app. If it were empty, nothing would be sold: the
    /// paywall would show no price and its button would simply move on.
    static let apiKey = "appl_aTrXHKGLzrCoRZPFpbIZNcPQpga"

    /// Identifier of the entitlement that every plan unlocks.
    static let entitlement = "premium"

    /// Identifier of the offering shown once when the main paywall is closed.
    static let discountOffering = "discount"

    enum Outcome {
        case purchased
        case cancelled
        case failed(String)
    }

    @Published private(set) var isPremium = false
    /// RevenueCat has said whether the member subscribes (kept from the last
    /// launch when offline): before that, nothing is locked.
    @Published private(set) var statusKnown = false
    @Published private(set) var main: Offering?
    @Published private(set) var discount: Offering?
    /// Whether the member can still get the free trial. Apple grants it once.
    @Published private(set) var trialEligible = true
    /// When the member's free trial ends and the paid subscription starts, while
    /// it is running and set to renew: the home page says so the day before.
    @Published private(set) var trialEndsAt: Date? {
        didSet { TrialReminder.plan(trialEndsAt) }
    }

    /// A member without Premium, once that is known: the free day has its limits.
    var gated: Bool { !isPremium && (statusKnown || main != nil) }

    var isConfigured: Bool { !Self.apiKey.isEmpty }

    /// Length of the free trial the member can still have on the yearly plan,
    /// or nil: no plan loaded, no trial on it, or a trial already used.
    var trialDays: Int? {
        guard trialEligible else { return nil }
        return (main?.annual ?? main?.availablePackages.first)?.trialDays
    }

    private init() {}

    func start() {
        guard isConfigured else { return }
        Purchases.logLevel = .warn
        Purchases.configure(withAPIKey: Self.apiKey)
        // The webhook in Supabase finds the install, and the account, by these attributes.
        setAttributes()
        // RevenueCat resolves the Apple Search Ads campaign of each subscriber.
        Purchases.shared.attribution.enableAdServicesAttributionTokenCollection()
        Analytics.shared.subscription.appUserID = Purchases.shared.appUserID
        // A member signed in with Apple or Google is known to RevenueCat by that account.
        identify(as: Backend.shared.accountUserID)
        Task { await refresh() }
        Task {
            for await info in Purchases.shared.customerInfoStream {
                await apply(info)
            }
        }
    }

    /// Loads the plans and the member's status. Fails quietly: the paywall
    /// copes with no plans.
    func refresh() async {
        guard isConfigured else { return }
        guard let offerings = try? await Purchases.shared.offerings() else { return }
        let plans = await choosePlans(in: offerings)
        var eligible = true
        if let product = (plans.main?.annual ?? plans.main?.availablePackages.first)?.storeProduct {
            let status = await Purchases.shared.checkTrialOrIntroDiscountEligibility(product: product)
            eligible = status != .ineligible
        }
        // The member's status first: screens that wait for the plans to decide
        // what is locked must already know who subscribes.
        if let info = try? await Purchases.shared.customerInfo() {
            await apply(info)
        }
        await show(main: plans.main, discount: plans.discount, trialEligible: eligible)
    }

    /// The offerings of this install's version of the paywall (PaywallVariant,
    /// set from Supabase). A version with nothing to sell here falls back to the
    /// current offering and the offering "discount", as before the versions.
    ///
    /// A version whose offering is `current` lets RevenueCat choose: the
    /// customer's current offering, which an Experiment or a Targeting rule of
    /// the dashboard can change. It is recorded as `rc_` and the offering's
    /// identifier.
    @MainActor
    private func choosePlans(in offerings: Offerings) async -> (main: Offering?, discount: Offering?) {
        let row = await PaywallVariant.resolve()
        if let row, row.offering == PaywallVariant.currentOffering, let main = offerings.current,
           !main.availablePackages.isEmpty {
            let id = PaywallVariant.revenueCatID(main.identifier)
            PaywallVariant.showing(id, assigned: row)
            setAttribute(variant: id)
            return (main, discount(for: main, in: offerings, otherwise: row.discountOffering))
        }
        if let row, let main = offerings.offering(identifier: row.offering), !main.availablePackages.isEmpty {
            PaywallVariant.showing(row.id, assigned: row)
            setAttribute(variant: row.id)
            return (main, discount(for: main, in: offerings, otherwise: row.discountOffering))
        }
        PaywallVariant.showing(PaywallVariant.defaultID, assigned: row)
        setAttribute(variant: PaywallVariant.defaultID)
        return (offerings.current, offerings.current.flatMap { discount(for: $0, in: offerings, otherwise: Self.discountOffering) }
            ?? offerings.offering(identifier: Self.discountOffering))
    }

    /// The lower price that goes with an offering: the one its metadata names
    /// in RevenueCat (`"discount_offering": "discount_1999"`, or `"none"` for
    /// no lower price), else `fallback`.
    private func discount(for main: Offering, in offerings: Offerings, otherwise fallback: String?) -> Offering? {
        let named = (main.metadata[PaywallVariant.discountKey] as? String) ?? fallback
        guard let named, !named.isEmpty, named != PaywallVariant.noDiscount else { return nil }
        return offerings.offering(identifier: named)
    }

    /// RevenueCat keeps the version on the customer, for its own charts.
    private func setAttribute(variant: String) {
        Purchases.shared.attribution.setAttributes(["paywall_variant": variant])
    }

    /// Ties the purchases to the member's account. RevenueCat merges what an
    /// anonymous install bought into the account it signs in to.
    func identify(as userID: String?) {
        guard isConfigured, Purchases.isConfigured, let userID, !userID.isEmpty,
              Purchases.shared.appUserID != userID else { return }
        Task {
            if let result = try? await Purchases.shared.logIn(userID) {
                // The attributes belong to each RevenueCat user: the new one gets them too.
                setAttributes()
                await apply(result.customerInfo)
            }
        }
    }

    /// Back to an anonymous buyer, when the member signs out or erases their data.
    func forget() {
        guard isConfigured, Purchases.isConfigured, !Purchases.shared.isAnonymous else { return }
        Task {
            if let info = try? await Purchases.shared.logOut() {
                setAttributes()
                await apply(info)
            }
        }
    }

    /// The Supabase user (anonymous or not) the member is signed in as, for the webhook.
    private var supabaseUserID: String?

    /// Tells RevenueCat which Supabase account the member uses, for the webhook.
    /// Kept until RevenueCat is configured when it comes before.
    func identify(userID: String) {
        supabaseUserID = userID
        guard isConfigured, Purchases.isConfigured else { return }
        setAttributes()
    }

    /// The attributes by which the webhook links RevenueCat's events to the install and the account.
    private func setAttributes() {
        var attributes = ["install_id": Analytics.shared.installID]
        if let supabaseUserID {
            attributes["supabase_user_id"] = supabaseUserID
        }
        Purchases.shared.attribution.setAttributes(attributes)
    }

    func buy(_ package: Package) async -> Outcome {
        guard isConfigured else { return .failed("Purchases are not set up yet.") }
        do {
            let result = try await Purchases.shared.purchase(package: package)
            if result.userCancelled {
                return .cancelled
            }
            await apply(result.customerInfo)
            return .purchased
        } catch {
            return .failed(error.localizedDescription)
        }
    }

    /// Returns whether a subscription was found.
    func restore() async -> Bool {
        guard isConfigured, let info = try? await Purchases.shared.restorePurchases() else { return false }
        await apply(info)
        return info.entitlements[Self.entitlement]?.isActive == true
    }

    @MainActor
    private func show(main: Offering?, discount: Offering?, trialEligible: Bool) {
        self.main = main
        // An offering with nothing to sell is no offer at all.
        self.discount = discount?.availablePackages.isEmpty == false ? discount : nil
        // On a test build the trial pages always show, even to a tester who used the trial.
        self.trialEligible = trialEligible || TestBuild.isActive
    }

    @MainActor
    private func apply(_ info: CustomerInfo) {
        defer { if !statusKnown { statusKnown = true } }
        let entitlement = info.entitlements[Self.entitlement]
        let active = entitlement?.isActive == true
        let period: String?
        switch entitlement?.periodType {
        case .trial: period = "trial"
        case .intro: period = "intro"
        case .normal: period = "normal"
        default: period = nil
        }
        Analytics.shared.subscription = Analytics.Subscription(
            isPremium: active, period: active ? period : nil, product: entitlement?.productIdentifier,
            expiresAt: entitlement?.expirationDate, willRenew: entitlement?.willRenew,
            appUserID: Purchases.shared.appUserID)
        // Recorded when the status really changes, not at each launch.
        let status = active ? "premium_\(period ?? "unknown")" : "free"
        let known = UserDefaults.standard.string(forKey: "analyticsPremiumStatus")
        if known != status, known != nil || active {
            Analytics.track("premium_status_changed", [
                "status": status, "before": known, "product": entitlement?.productIdentifier,
                "expires_at": entitlement?.expirationDate, "will_renew": entitlement?.willRenew
            ])
        }
        UserDefaults.standard.set(status, forKey: "analyticsPremiumStatus")
        isPremium = active
        trialEndsAt = active && entitlement?.periodType == .trial && entitlement?.willRenew != false
            ? entitlement?.expirationDate : nil
    }
}

extension Package {
    /// "year", "month" or "week", for sentences such as "per year".
    var periodName: String {
        switch packageType {
        case .annual: return tr("year")
        case .sixMonth: return tr("6 months")
        case .threeMonth: return tr("3 months")
        case .twoMonth: return tr("2 months")
        case .monthly: return tr("month")
        case .weekly: return tr("week")
        default: return tr("period")
        }
    }

    var planName: String {
        switch packageType {
        case .annual: return tr("Yearly")
        case .monthly: return tr("Monthly")
        case .weekly: return tr("Weekly")
        default: return storeProduct.localizedTitle
        }
    }

    /// The price as the App Store formats it for the member's country.
    var price: String { storeProduct.localizedPriceString }

    /// The plan's price spread over its months, formatted like the price itself.
    /// Nil for plans shorter than a month.
    var monthlyEquivalent: String? {
        let months: Int
        switch packageType {
        case .annual: months = 12
        case .sixMonth: months = 6
        case .threeMonth: months = 3
        case .twoMonth: months = 2
        default: return nil
        }
        let share = NSDecimalNumber(decimal: storeProduct.price / Decimal(months))
        return storeProduct.priceFormatter?.string(from: share)
    }

    /// Zero in the plan's currency, for "nothing due today".
    var zeroPrice: String {
        storeProduct.priceFormatter?.string(from: 0) ?? "0.00"
    }

    /// Length of the free trial in days, when the plan has one.
    var trialDays: Int? {
        guard let intro = storeProduct.introductoryDiscount,
              intro.paymentMode == .freeTrial else { return nil }
        switch intro.subscriptionPeriod.unit {
        case .day: return intro.subscriptionPeriod.value
        case .week: return intro.subscriptionPeriod.value * 7
        default: return nil
        }
    }
}
