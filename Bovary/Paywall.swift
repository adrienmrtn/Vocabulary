import SwiftUI
import RevenueCat

/// The subscription offer: one sentence on a white page ("Try 3 days for
/// free, then … per year"), with a single yearly plan and a single button.
/// At the end of the onboarding the close button only shows after a few
/// seconds; everywhere else it is there at once. Closing shows the lower
/// price, if there is one, for as long as its 24 hours last.
struct OfferView: View {
    let onContinue: () -> Void
    /// Opens straight on the lower price, while its 24 hours last.
    var discountFirst: Bool = false
    /// Where the offer was opened from, for the analytics.
    var source: String = "unknown"
    /// For a gate: the line that says what Premium opens there, above the
    /// free days and the list. Nil keeps the regular offer.
    var pitch: String? = nil
    /// A limit of the day the member has just reached: the offer opens on it,
    /// with the time left until midnight.
    var limit: DailyLimit? = nil

    @ObservedObject private var subscriptions = Subscriptions.shared
    @State private var showMain = false
    @State private var canClose = false
    @State private var busy = false
    @State private var message: String?
    @State private var showDiscount = false
    @State private var shownAt = Date()
    @State private var purchased = false

    /// The one place where the way out comes late: inside the app it shows at once.
    private var onboarding: Bool { source == "onboarding" }

    /// Always the yearly plan of the current offering.
    private var plan: Package? {
        subscriptions.main?.annual ?? subscriptions.main?.availablePackages.first
    }

    private var trialDays: Int? {
        guard let plan, subscriptions.trialEligible else { return nil }
        return plan.trialDays
    }

    var body: some View {
        ZStack {
            Color.white.ignoresSafeArea()
            if showDiscount || (discountFirst && !showMain && DiscountWindow.remaining() > 0), let offer = subscriptions.discount {
                DiscountView(offer: offer, regular: plan, closeLate: onboarding, buy: buy, decline: declineDiscount,
                             other: { showDiscount = false; showMain = true }, restore: restore)
                    .transition(.opacity.combined(with: .scale(scale: 1.04)))
            } else if pitch != nil || limit != nil {
                pitchPage
            } else {
                page
            }
        }
        .foregroundStyle(Color.ink)
        .animation(.easeInOut(duration: 0.45), value: showDiscount)
        .animation(.easeInOut(duration: 0.45), value: showMain)
        .disabled(busy)
        .overlay {
            if busy {
                ProgressView().controlSize(.large)
            }
        }
        .alert(tr("Subscription"), isPresented: Binding(get: { message != nil }, set: { if !$0 { message = nil } })) {
            Button(tr("OK")) {}
        } message: {
            Text(tr(message ?? ""))
        }
        .wideMargins(600)
        .task { await subscriptions.refresh() }
        .onAppear {
            shownAt = Date()
            let discount = discountFirst && DiscountWindow.remaining() > 0 && subscriptions.discount != nil
            logView(discount ? "discount" : "main")
        }
        .onDisappear {
            Analytics.track("paywall_dismissed", [
                "source": source,
                "seconds": Int(Date().timeIntervalSince(shownAt)),
                "purchased": purchased
            ])
            // Closed or swiped away without subscribing: the lower price stays
            // within reach for 24 hours, from the crown on the home page.
            if !subscriptions.isPremium, subscriptions.discount != nil {
                DiscountWindow.start()
            }
        }
        .task {
            // At the end of the onboarding, the way out stays hidden for seven seconds.
            guard onboarding, (try? await Task.sleep(nanoseconds: 7_000_000_000)) != nil else { return }
            withAnimation(.easeIn(duration: 0.4)) {
                canClose = true
            }
        }
    }

    /// Paywall A: one sentence in the middle of a white page, one button.
    private var page: some View {
        VStack(spacing: 0) {
            HStack {
                OfferCloseButton(visible: canClose || !onboarding || plan == nil, action: close)
                Spacer()
            }
            Spacer(minLength: 12)
            if let plan {
                FitImage(name: "bonus_crown")
                    .frame(maxWidth: 210, maxHeight: 210)
                    .padding(.bottom, 14)
                    .rise(0.08)
                OfferHeadline(days: trialDays, price: plan.price, monthly: plan.monthlyEquivalent,
                              periodName: plan.periodName)
                    .padding(.horizontal, 8)
                    .rise(0.15)
                Spacer(minLength: 12)
                Text(tr("No commitment. Cancel anytime."))
                    .font(.figtree(14))
                    .foregroundStyle(Color.muted)
                    .padding(.bottom, 14)
                SecuredLine()
                ChunkyButton(title: trialDays == nil ? tr("Subscribe") : tr("Try for %@", plan.zeroPrice)) {
                    buy(plan)
                }
                .modifier(OfferBand())
            } else {
                Speech(title: tr("Unlock all of Bovary"), subtitle: tr("Plans are not available right now."),
                       mascot: 96)
                Spacer(minLength: 12)
                ChunkyButton(title: tr("Continue"), action: onContinue)
            }
            OfferFooter(restore: restore)
        }
        .padding(.horizontal, 20)
        .padding(.bottom, 8)
    }

    /// The offer at a gate: what is locked, centred, the free days on a
    /// pill, what Premium opens, then the price and the button.
    private var pitchPage: some View {
        VStack(spacing: 0) {
            HStack {
                OfferCloseButton(visible: canClose || !onboarding || plan == nil, action: close)
                Spacer()
            }
            if let plan {
                ScrollView {
                    VStack(spacing: 16) {
                        HStack(spacing: -12) {
                            ForEach(Array((limit ?? .course).art.enumerated()),
                                    id: \.offset) { item in
                                FitImage(name: item.element)
                                    .frame(width: 48, height: 48)
                                    .frame(width: 74, height: 74)
                                    .background(Circle().fill(Color.bMint))
                                    .overlay(Circle().strokeBorder(Color.white, lineWidth: 4))
                                    .modifier(Pop(delay: 0.05 + Double(item.offset) * 0.08))
                            }
                        }
                        .accessibilityHidden(true)
                        Text(tr(pitch ?? limit?.pitch ?? ""))
                            .font(.slab(25))
                            .multilineTextAlignment(.center)
                            .frame(maxWidth: .infinity)
                            .fixedSize(horizontal: false, vertical: true)
                            .rise(0.1)
                        if limit != nil {
                            MidnightCountdown(format: "or come back in %@")
                                .font(.figtree(15, .semibold))
                                .foregroundStyle(Color.muted)
                                .rise(0.13)
                        }
                        if let trialDays {
                            Label(tr("Free for %@ days", "\(trialDays)"), systemImage: "gift.fill")
                                .font(.figtree(16, .bold))
                                .foregroundStyle(.white)
                                .padding(.horizontal, 16)
                                .frame(height: 36)
                                .background(Capsule().fill(Color.brandBlue))
                                .rise(0.16)
                        }
                        PremiumFeatures(items: Array(PremiumFeatures.all.prefix(4)), stagger: 0.2)
                    }
                    .padding(.vertical, 6)
                }
                .scrollBounceBehavior(.basedOnSize)
                .scrollIndicators(.hidden)
                PinnedOffer(days: trialDays, price: plan.price, monthly: plan.monthlyEquivalent,
                            periodName: plan.periodName)
                    .rise(0.3)
                Spacer(minLength: 8)
                SecuredLine()
                ChunkyButton(title: trialDays == nil ? tr("Subscribe") : tr("Try for %@", plan.zeroPrice)) {
                    buy(plan)
                }
                .modifier(OfferBand())
            } else {
                Spacer(minLength: 12)
                Speech(title: tr(limit?.pitch ?? "Unlock all of Bovary"), subtitle: tr("Plans are not available right now."),
                       mascot: 96)
                Spacer(minLength: 12)
                ChunkyButton(title: tr("Continue"), action: onContinue)
            }
            OfferFooter(restore: restore)
        }
        .padding(.horizontal, 20)
        .padding(.bottom, 8)
    }

    /// Closing shows the lower price while its 24 hours last, never after.
    private func close() {
        Analytics.track("paywall_closed", [
            "source": source, "paywall": "main", "seconds": Int(Date().timeIntervalSince(shownAt))
        ])
        // Shown each time the offer is closed, for as long as its 24 hours last.
        let open = DiscountWindow.end == nil || DiscountWindow.remaining() > 0
        if subscriptions.discount != nil, open {
            DiscountWindow.start()
            showDiscount = true
            logView("discount")
        } else {
            onContinue()
        }
    }

    private func declineDiscount() {
        Analytics.track("paywall_closed", [
            "source": source, "paywall": "discount", "seconds": Int(Date().timeIntervalSince(shownAt))
        ])
        onContinue()
    }

    /// Which offer a plan belongs to: the lower price, or the regular one.
    private func paywall(of package: Package) -> String {
        let id = package.storeProduct.productIdentifier
        let inDiscount = subscriptions.discount?.availablePackages.contains { $0.storeProduct.productIdentifier == id }
        return inDiscount == true && plan?.storeProduct.productIdentifier != id ? "discount" : "main"
    }

    /// The free days the lower price comes with (A/B test of the coupon), if any.
    private var discountTrialDays: Int? {
        guard subscriptions.trialEligible else { return nil }
        return (subscriptions.discount?.annual ?? subscriptions.discount?.availablePackages.first)?.trialDays
    }

    /// What a plan costs and offers, as sent with each purchase event.
    private func details(_ package: Package?, paywall: String) -> [String: Any?] {
        var details: [String: Any?] = [
            "source": source,
            "paywall": paywall,
            "trial_eligible": subscriptions.trialEligible,
            "discount_seconds_left": Int(DiscountWindow.remaining()),
            "discount_trial_days": discountTrialDays
        ]
        if let package {
            details["product"] = package.storeProduct.productIdentifier
            details["package"] = package.identifier
            details["price"] = NSDecimalNumber(decimal: package.storeProduct.price).doubleValue
            details["currency"] = package.storeProduct.currencyCode
            details["trial_days"] = subscriptions.trialEligible ? package.trialDays : nil
        }
        return details
    }

    private func logView(_ paywall: String) {
        let package = paywall == "discount"
            ? (subscriptions.discount?.annual ?? subscriptions.discount?.availablePackages.first)
            : plan
        var props = details(package, paywall: paywall)
        props["has_plans"] = package != nil
        Analytics.track("paywall_viewed", props)
    }

    private func buy(_ package: Package) {
        let trial = subscriptions.trialEligible ? package.trialDays : nil
        let props = details(package, paywall: paywall(of: package))
        let started = Date()
        Analytics.track("purchase_started", props)
        busy = true
        Task {
            let outcome = await subscriptions.buy(package)
            busy = false
            var result = props
            result["seconds"] = Int(Date().timeIntervalSince(started))
            switch outcome {
            case .purchased:
                purchased = true
                result["trial"] = trial != nil
                Analytics.track("purchase_completed", result)
                Analytics.shared.flush()
                Haptics.success()
                onContinue()
            case .cancelled:
                Analytics.track("purchase_cancelled", result)
            case let .failed(reason):
                result["reason"] = reason
                Analytics.track("purchase_failed", result)
                Haptics.error()
                message = reason
            }
        }
    }

    private func restore() {
        busy = true
        Analytics.track("restore_started", ["source": source])
        Task {
            let found = await subscriptions.restore()
            busy = false
            Analytics.track("restore_finished", ["source": source, "found": found])
            if found {
                purchased = true
                Haptics.success()
                onContinue()
            } else {
                message = "No active subscription was found for this Apple Account."
            }
        }
    }
}

/// The 24 hours during which the lower price can still be taken. They start
/// when the offer is first closed or swiped away, and they never start again.
enum DiscountWindow {
    static let key = "discountUntil"
    static let length: TimeInterval = 24 * 3600

    static var end: Date? {
        let stamp = UserDefaults.standard.double(forKey: key)
        return stamp > 0 ? Date(timeIntervalSince1970: stamp) : nil
    }

    /// Starts the 24 hours, the first time only.
    static func start() {
        guard end == nil else { return }
        UserDefaults.standard.set(Date().timeIntervalSince1970 + length, forKey: key)
    }

    static func remaining(at now: Date = Date()) -> TimeInterval {
        guard let end else { return 0 }
        return max(0, end.timeIntervalSince(now))
    }

    /// "23:59:07".
    static func clock(_ seconds: TimeInterval) -> String {
        let total = Int(seconds)
        return String(format: "%02d:%02d:%02d", total / 3600, total / 60 % 60, total % 60)
    }
}

/// The lower yearly price, for someone who closed the main offer: Bovary
/// holds out an open gift. "Other" goes back to the regular offer.
private struct DiscountView: View {
    let offer: Offering
    let regular: Package?
    /// At the end of the onboarding only: the way out comes after four seconds.
    let closeLate: Bool
    let buy: (Package) -> Void
    let decline: () -> Void
    let other: () -> Void
    let restore: () -> Void

    @State private var canDecline = false

    private var package: Package? { offer.annual ?? offer.availablePackages.first }

    /// How much cheaper the offer is than the regular yearly plan, in percent.
    private var percent: Int {
        guard let package, let regular, regular.storeProduct.price > package.storeProduct.price else { return 0 }
        let ratio = NSDecimalNumber(decimal: package.storeProduct.price / regular.storeProduct.price).doubleValue
        return Int(((1 - ratio) * 100).rounded())
    }

    var body: some View {
        WelcomeDiscount(price: package?.price ?? "", regular: regular?.price,
                        monthly: package?.monthlyEquivalent, percent: percent,
                        periodName: package?.periodName ?? tr("year"),
                        trialDays: Subscriptions.shared.trialEligible ? package?.trialDays : nil,
                        canClose: canDecline || !closeLate,
                        onAccept: { if let package { buy(package) } },
                        onClose: decline, restore: restore) {
            Button(tr("Other"), action: other)
        }
        .overlay(alignment: .top) {
            if DiscountWindow.remaining() > 0 {
                TimelineView(.periodic(from: .now, by: 1)) { context in
                    Label(DiscountWindow.clock(DiscountWindow.remaining(at: context.date)), systemImage: "clock")
                        .font(.figtree(14, .bold))
                        .monospacedDigit()
                        .foregroundStyle(Color.deepTeal)
                        .padding(.horizontal, 12)
                        .frame(height: 32)
                        .background(Capsule().fill(Color.blueTint))
                }
                .padding(.top, 14)
            }
        }
        .onAppear { Haptics.success() }
        .task {
            guard closeLate, (try? await Task.sleep(nanoseconds: 4_000_000_000)) != nil else { return }
            withAnimation(.easeIn(duration: 0.4)) { canDecline = true }
        }
    }
}
