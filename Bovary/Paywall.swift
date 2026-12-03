import SwiftUI
import RevenueCat

/// The subscription offer: Bovary explains how the free trial goes, with a
/// single yearly plan and a single button. Its blocks arrive one after the
/// other. The close button only shows after a few seconds; closing shows the
/// lower price, if there is one, for as long as its 24 hours last.
struct OfferView: View {
    let onContinue: () -> Void
    /// Opens straight on the lower price, while its 24 hours last.
    var discountFirst: Bool = false
    /// Where the offer was opened from, for the analytics.
    var source: String = "unknown"

    @ObservedObject private var subscriptions = Subscriptions.shared
    @State private var phase = 0
    @State private var canClose = false
    @State private var busy = false
    @State private var message: String?
    @State private var showDiscount = false
    @State private var shownAt = Date()
    @State private var purchased = false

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
            Color.cream.ignoresSafeArea()
            if showDiscount || (discountFirst && DiscountWindow.remaining() > 0), let offer = subscriptions.discount {
                DiscountView(offer: offer, regular: plan, buy: buy, decline: declineDiscount)
                    .transition(.opacity.combined(with: .scale(scale: 1.04)))
            } else {
                page
            }
        }
        .foregroundStyle(Color.ink)
        .animation(.easeInOut(duration: 0.45), value: showDiscount)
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
            for (step, delay) in [0.25, 0.6, 0.55, 0.55, 0.6].enumerated() {
                guard (try? await Task.sleep(nanoseconds: UInt64(delay * 1_000_000_000))) != nil else { return }
                withAnimation(.spring(response: 0.55, dampingFraction: 0.82)) {
                    phase = step + 1
                }
                Haptics.tap()
            }
        }
        .task {
            // The way out stays hidden for eight seconds.
            guard (try? await Task.sleep(nanoseconds: 8_000_000_000)) != nil else { return }
            withAnimation(.easeIn(duration: 0.4)) {
                canClose = true
            }
        }
    }

    private var page: some View {
        VStack(spacing: 0) {
            HStack {
                Button {
                    Haptics.tap()
                    close()
                } label: {
                    Image(systemName: "xmark")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundStyle(Color.muted)
                        .frame(width: 44, height: 44)
                        .contentShape(Rectangle())
                }
                .accessibilityLabel(tr("Close"))
                .opacity(canClose || plan == nil ? 1 : 0)
                .disabled(!(canClose || plan == nil))
                Spacer()
            }
            .padding(.horizontal, 8)
            if let plan {
                // Bovary explains, the steps sit on one card, and the button
                // stays at the bottom: the same frame as the onboarding pages.
                ScrollView {
                    VStack(spacing: 18) {
                        if let days = trialDays {
                            trialPage(plan, days: days)
                        } else {
                            plainPage(plan)
                        }
                    }
                    .padding(.horizontal, OnboardingLayout.side)
                    .padding(.bottom, OnboardingLayout.gap)
                }
                .scrollBounceBehavior(.basedOnSize)
                .scrollIndicators(.hidden)
                VStack(spacing: 10) {
                    PrimaryButton(title: trialDays == nil ? "Subscribe" : "Start my free trial") { buy(plan) }
                    priceLines(plan)
                }
                .padding(.horizontal, OnboardingLayout.side)
                .padding(.top, 8)
                .reveal(phase >= 5)
            } else {
                Spacer()
                Speech(title: tr("Unlock all of Bovary"), subtitle: tr("Plans are not available right now."),
                       mascot: 96)
                    .padding(.horizontal, OnboardingLayout.side)
                Spacer()
                PrimaryButton(title: "Continue", action: onContinue)
                    .padding(.horizontal, OnboardingLayout.side)
            }
            footer
                .padding(.horizontal, OnboardingLayout.side)
        }
        .padding(.bottom, 8)
    }

    /// The member can still have the trial: say what happens today, when the
    /// reminder comes and when the first payment is taken.
    @ViewBuilder
    private func trialPage(_ plan: Package, days: Int) -> some View {
        Speech(title: tr("Free for %@ days.", "\(days)"),
               subtitle: tr("%@ today. Here is how your trial goes.", plan.zeroPrice), mascot: 64)
        VStack(alignment: .leading, spacing: 0) {
            TimelineRow(symbol: "lock.open.fill", when: "Today",
                        title: "You unlock every topic",
                        detail: "All ten, in your feed, your lists and your games.", last: false)
                .reveal(phase >= 2)
            TimelineRow(symbol: "bell.fill", when: days - 1 <= 1 ? "Tomorrow" : tr("In %@ days", "\(days - 1)"),
                        title: "We send you a reminder",
                        detail: "A notification the day before your trial ends.", last: false)
                .reveal(phase >= 3)
            TimelineRow(symbol: "creditcard.fill", when: tr("In %@ days", "\(days)"),
                        title: "Your subscription starts",
                        detail: tr("You're charged %@ for the year, unless you cancel before.", "\(plan.price)"), last: true)
                .reveal(phase >= 4)
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .card(radius: 24)
        .reveal(phase >= 1)
    }

    /// The trial was already used: the same page, with what the subscription opens.
    @ViewBuilder
    private func plainPage(_ plan: Package) -> some View {
        Speech(title: tr("Unlock all of Bovary"), mascot: 64)
        VStack(alignment: .leading, spacing: 0) {
            TimelineRow(symbol: "square.grid.2x2.fill", when: "Topics",
                        title: "Every topic",
                        detail: "From emotions to science and literature.", last: false)
                .reveal(phase >= 2)
            TimelineRow(symbol: "text.book.closed.fill", when: "Words",
                        title: "Your feed, by topic",
                        detail: "Filter your daily words by any of the ten topics.", last: false)
                .reveal(phase >= 3)
            TimelineRow(symbol: "gamecontroller.fill", when: "Games",
                        title: "Games on every topic",
                        detail: "Short games that make the words stick.", last: true)
                .reveal(phase >= 4)
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .card(radius: 24)
        .reveal(phase >= 1)
    }

    /// Under the button: what is billed and when, then the way out.
    private func priceLines(_ plan: Package) -> some View {
        VStack(spacing: 3) {
            if let days = trialDays {
                Text(tr("Free for %@ days, then %@ per %@", "\(days)", "\(plan.price)", plan.periodName))
                    .font(.system(size: 15, weight: .medium))
            } else {
                Text(tr("%@ per %@", "\(plan.price)", plan.periodName))
                    .font(.system(size: 15, weight: .medium))
            }
            Text(tr("No commitment. Cancel anytime."))
                .font(.system(size: 13))
                .foregroundStyle(Color.muted)
        }
        .multilineTextAlignment(.center)
        .fixedSize(horizontal: false, vertical: true)
    }

    private var footer: some View {
        HStack {
            Button(tr("Restore")) { restore() }
                .frame(minHeight: 40)
            Spacer()
            Link(tr("Terms & Conditions"), destination: Links.terms)
                .frame(minHeight: 40)
            Spacer()
            Link(tr("Privacy Policy"), destination: Links.privacy)
                .frame(minHeight: 40)
        }
        .font(.system(size: 12))
        .foregroundStyle(Color.muted)
        .frame(height: 40)
        .padding(.top, 4)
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

    /// What a plan costs and offers, as sent with each purchase event.
    private func details(_ package: Package?, paywall: String) -> [String: Any?] {
        var details: [String: Any?] = [
            "source": source,
            "paywall": paywall,
            "trial_eligible": subscriptions.trialEligible,
            "discount_seconds_left": Int(DiscountWindow.remaining())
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
                if let trial {
                    Notifications.scheduleTrialReminder(trialDays: trial)
                }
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

/// One step of the trial: a round icon on a line, with when it happens and what happens.
private struct TimelineRow: View {
    let symbol: String
    let when: String
    let title: String
    let detail: String
    let last: Bool

    var body: some View {
        HStack(alignment: .top, spacing: 14) {
            VStack(spacing: 0) {
                Image(systemName: symbol)
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundStyle(.white)
                    .frame(width: 40, height: 40)
                    .background(Circle().fill(Color.brandBlue))
                Rectangle()
                    .fill(Color.line)
                    .frame(width: 3)
                    .frame(maxHeight: .infinity)
                    .opacity(last ? 0 : 1)
            }
            VStack(alignment: .leading, spacing: 3) {
                Text(tr(when).uppercased())
                    .font(.system(size: 11, weight: .bold))
                    .tracking(1)
                    .foregroundStyle(Color.muted)
                Text(tr(title))
                    .font(.system(size: 17, weight: .semibold))
                Text(tr(detail))
                    .font(.system(size: 14))
                    .foregroundStyle(Color.muted)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(.bottom, last ? 0 : 22)
            Spacer(minLength: 0)
        }
        .fixedSize(horizontal: false, vertical: true)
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
/// holds it out on a card, with the time it has left. "No thanks" only
/// appears after a few seconds.
private struct DiscountView: View {
    let offer: Offering
    let regular: Package?
    let buy: (Package) -> Void
    let decline: () -> Void

    @State private var canDecline = false

    private var package: Package? { offer.annual ?? offer.availablePackages.first }

    /// How much cheaper the offer is than the regular yearly plan, in percent.
    private var percent: Int? {
        guard let package, let regular, regular.storeProduct.price > package.storeProduct.price else { return nil }
        let ratio = NSDecimalNumber(decimal: package.storeProduct.price / regular.storeProduct.price).doubleValue
        return Int(((1 - ratio) * 100).rounded())
    }

    /// What is actually charged, next to the regular price when the offer is cheaper.
    private func billed(_ package: Package) -> String {
        var line = tr("Charged %@ per %@", "\(package.price)", package.periodName)
        if let regular, percent != nil {
            line += tr(" instead of %@", "\(regular.price)")
        }
        return line + tr(". Renews automatically. Cancel anytime.")
    }

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(spacing: 20) {
                    Speech(title: tr("Wait, I kept something for you."),
                           subtitle: tr("A lower price, for 24 hours only."), mascot: 84)
                    if let package {
                        card(package)
                            .rise(0.25)
                    }
                }
                .padding(.horizontal, OnboardingLayout.side)
                .padding(.top, 36)
                .padding(.bottom, OnboardingLayout.gap)
            }
            .scrollBounceBehavior(.basedOnSize)
            .scrollIndicators(.hidden)
            VStack(spacing: 8) {
                if let package {
                    PrimaryButton(title: "Claim my discount") { buy(package) }
                    Text(billed(package))
                        .font(.system(size: 12))
                        .foregroundStyle(Color.muted)
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Button {
                    Haptics.tap()
                    decline()
                } label: {
                    Text(tr("No thanks"))
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundStyle(Color.muted)
                        .frame(maxWidth: .infinity)
                        .frame(height: 44)
                        .contentShape(Rectangle())
                }
                .opacity(canDecline ? 1 : 0)
                .disabled(!canDecline)
            }
            .padding(.horizontal, OnboardingLayout.side)
            .padding(.top, 8)
            .padding(.bottom, 8)
        }
        .foregroundStyle(Color.ink)
        .onAppear { Haptics.success() }
        .task {
            // The way out stays hidden for five seconds.
            guard (try? await Task.sleep(nanoseconds: 5_000_000_000)) != nil else { return }
            withAnimation(.easeIn(duration: 0.4)) {
                canDecline = true
            }
        }
    }

    private func card(_ package: Package) -> some View {
        VStack(spacing: 8) {
            CardLabel(text: "ONE-TIME OFFER")
            if let percent {
                Text(tr("-%@%%", "\(percent)"))
                    .font(.serif(76))
                    .foregroundStyle(Color.brandBlue)
                    .modifier(Pop(delay: 0.35))
                    .accessibilityLabel(tr("%@ percent off", "\(percent)"))
            }
            Text(tr("A full %@ of Bovary for only", package.periodName))
                .font(.serif(20, weight: .medium))
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
            HStack(alignment: .firstTextBaseline, spacing: 10) {
                Text(package.price)
                    .font(.serif(40))
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
                if let regular, percent != nil {
                    Text(regular.price)
                        .font(.system(size: 18))
                        .strikethrough()
                        .foregroundStyle(Color.muted)
                }
            }
            if DiscountWindow.remaining() > 0 {
                Rectangle()
                    .fill(Color.line)
                    .frame(height: 1)
                    .padding(.vertical, 8)
                HStack(spacing: 8) {
                    Image(systemName: "clock")
                        .font(.system(size: 15, weight: .semibold))
                    Text(tr("This price is yours for"))
                        .font(.system(size: 15))
                    TimelineView(.periodic(from: .now, by: 1)) { context in
                        Text(DiscountWindow.clock(DiscountWindow.remaining(at: context.date)))
                            .font(.system(size: 16, weight: .bold))
                            .monospacedDigit()
                            .foregroundStyle(Color.brandBlue)
                    }
                }
                .foregroundStyle(Color.muted)
            }
        }
        .padding(22)
        .frame(maxWidth: .infinity)
        .card(radius: 28)
    }
}
