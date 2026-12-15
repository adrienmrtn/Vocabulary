import SwiftUI
import RevenueCat
import UserNotifications

// The end of the onboarding, after the manifesto: a surprise to open (the
// free trial), the promise of a reminder the day before it ends, how the
// trial goes day by day, then the offer itself. Closing the offer, or
// dismissing the App Store sheet, shows the lower price once.

/// What a plan costs, already formatted. Built from a RevenueCat package, or
/// made up for the screenshots taken by CI, where no plan can load.
struct PlanQuote {
    let package: Package?
    let price: String
    let monthly: String?
    let zero: String
    let trialDays: Int?
    let amount: Decimal
    let periodName: String

    init(_ package: Package, trialEligible: Bool) {
        self.package = package
        price = package.price
        monthly = package.monthlyEquivalent
        zero = package.zeroPrice
        trialDays = trialEligible ? package.trialDays : nil
        amount = package.storeProduct.price
        periodName = package.periodName
    }

    private init(price: String, monthly: String?, amount: Decimal, trialDays: Int?) {
        package = nil
        self.price = price
        self.monthly = monthly
        zero = "0,00 €"
        self.trialDays = trialDays
        self.amount = amount
        periodName = tr("year")
    }

    static let previewMain = PlanQuote(price: "19,99 €", monthly: "1,67 €", amount: 19.99, trialDays: 3)
    static let previewDiscount = PlanQuote(price: "14,99 €", monthly: "1,25 €", amount: 14.99, trialDays: 3)

    /// How much cheaper this plan is than `other`, in percent; 0 when it is not.
    func discount(against other: PlanQuote) -> Int {
        guard other.amount > 0, amount < other.amount else { return 0 }
        let ratio = NSDecimalNumber(decimal: 1 - amount / other.amount).doubleValue
        return Int((ratio * 100).rounded())
    }
}

/// True while CI takes its screenshots: the plans are made up.
private var previewing: Bool { UserDefaults.standard.string(forKey: "screenshotScreen") != nil }

/// Runs the four pages. A member who can no longer have the free trial goes
/// straight to the plain offer: nothing here promises what Apple will not give.
struct TrialFlow: View {
    let onFinish: () -> Void
    var start: Stage = .gift

    enum Stage: Int {
        case gift, reminder, timeline, paywall

        var name: String {
            switch self {
            case .gift: return "trial_gift"
            case .reminder: return "trial_reminder"
            case .timeline: return "trial_timeline"
            case .paywall: return "trial_paywall"
            }
        }
    }

    @ObservedObject private var subscriptions = Subscriptions.shared
    @State private var stage: Stage = .gift
    @State private var forward = true

    /// The yearly plan of the current offering.
    private var main: PlanQuote? {
        if let package = subscriptions.main?.annual ?? subscriptions.main?.availablePackages.first {
            return PlanQuote(package, trialEligible: subscriptions.trialEligible)
        }
        return previewing ? .previewMain : nil
    }

    /// Days of free trial on offer. While the plans load, the trial is taken
    /// to be the usual three days; once they are known, the plan decides.
    private var days: Int? {
        if let main { return main.trialDays }
        return 3
    }

    var body: some View {
        ZStack {
            Color.cream.ignoresSafeArea()
            Group {
                if let days, main?.trialDays != nil || main == nil {
                    switch stage {
                    case .gift:
                        TrialGiftPage(days: days, next: { go(.reminder) })
                    case .reminder:
                        TrialReminderPage(next: { go(.timeline) })
                    case .timeline:
                        TrialTimelinePage(days: days, main: main, next: { go(.paywall) })
                    case .paywall:
                        TrialPaywall(main: main, onFinish: onFinish)
                    }
                } else {
                    // No trial to give: the plain offer, with what the subscription opens.
                    OfferView(onContinue: onFinish, source: "onboarding")
                }
            }
            .id(stage)
            .transition(.asymmetric(
                insertion: .opacity.combined(with: .offset(x: 48))
                    .animation(.spring(response: 0.42, dampingFraction: 0.9).delay(0.1)),
                removal: .opacity.combined(with: .offset(x: -32))
                    .animation(.easeIn(duration: 0.18))
            ))
        }
        .foregroundStyle(Color.ink)
        .task { await subscriptions.refresh() }
        .onAppear {
            stage = start
            Analytics.track("onboarding_trial_step", ["step": start.name])
        }
    }

    private func go(_ next: Stage) {
        Haptics.page()
        withAnimation(.easeInOut(duration: 0.38)) { stage = next }
        Analytics.track("onboarding_trial_step", ["step": next.name])
    }
}

// MARK: - 1 · The surprise

/// Confetti that falls once, behind the ticket.
private struct Confetti: View {
    @State private var fallen = false

    private struct Piece {
        let x: CGFloat, y: CGFloat, w: CGFloat, h: CGFloat, angle: Double, color: Color
    }

    private let pieces: [Piece] = {
        var generator = SystemRandomNumberGenerator()
        let colors: [Color] = [.brandBlue, .accentPink, .violet, Color(hex: 0xF5B700), Color(hex: 0x7FD3C8)]
        return (0..<46).map { _ in
            Piece(x: CGFloat.random(in: 0...1, using: &generator),
                  y: CGFloat.random(in: 0...0.75, using: &generator),
                  w: ([8, 10, 14] as [CGFloat]).randomElement(using: &generator) ?? 10,
                  h: ([14, 18, 8] as [CGFloat]).randomElement(using: &generator) ?? 14,
                  angle: Double.random(in: 0...90, using: &generator),
                  color: colors.randomElement(using: &generator) ?? .brandBlue)
        }
    }()

    var body: some View {
        GeometryReader { proxy in
            ForEach(pieces.indices, id: \.self) { index in
                let piece = pieces[index]
                RoundedRectangle(cornerRadius: 3)
                    .fill(piece.color.opacity(0.85))
                    .frame(width: piece.w, height: piece.h)
                    .rotationEffect(.degrees(piece.angle + (fallen ? 120 : 0)))
                    .position(x: piece.x * proxy.size.width,
                              y: fallen ? piece.y * proxy.size.height : -30)
                    .animation(.easeOut(duration: 1.4).delay(Double(index % 12) * 0.05), value: fallen)
            }
        }
        .onAppear { fallen = true }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

/// A ticket's outline: a rounded rectangle with a round notch on each side.
private struct NotchedTicket: Shape {
    func path(in rect: CGRect) -> Path {
        let radius: CGFloat = 14
        let y = rect.midY
        return Path(roundedRect: rect, cornerRadius: 26, style: .continuous)
            .subtracting(Path(ellipseIn: CGRect(x: rect.minX - radius, y: y - radius, width: radius * 2, height: radius * 2)))
            .subtracting(Path(ellipseIn: CGRect(x: rect.maxX - radius, y: y - radius, width: radius * 2, height: radius * 2)))
    }
}

/// The free trial as a violet ticket, with Bovary jumping out of it and
/// confetti all around.
struct TrialGiftPage: View {
    let days: Int
    let next: () -> Void

    @State private var shown = false

    private let items: [(symbol: String, title: String)] = [
        ("text.book.closed", "Every word"), ("square.grid.2x2", "Every topic"), ("graduationcap", "Every game")
    ]

    var body: some View {
        VStack(spacing: 0) {
            HandText(text: tr("I have a surprise for you."), size: 30)
                .multilineTextAlignment(.center)
                .frame(maxWidth: .infinity)
                .padding(.top, 20)
                .rise(0.05)

            Spacer(minLength: 20)

            ticket
                .scaleEffect(shown ? 1 : 0.6)
                .opacity(shown ? 1 : 0)
                .rotationEffect(.degrees(shown ? 0 : -8))

            Spacer(minLength: 20)

            PrimaryButton(title: "Continue", haptic: false, action: next)
            Text(tr("No commitment. Cancel anytime."))
                .font(.figtree(14))
                .foregroundStyle(Color.muted)
                .frame(height: 40)
        }
        .padding(.horizontal, OnboardingLayout.side)
        .padding(.bottom, 4)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background { Confetti().ignoresSafeArea() }
        .onAppear {
            withAnimation(.spring(response: 0.6, dampingFraction: 0.62).delay(0.25)) { shown = true }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) {
                UIImpactFeedbackGenerator(style: .heavy).impactOccurred()
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) { Haptics.success() }
            Analytics.track("trial_gift_opened", [:])
        }
    }

    private var ticket: some View {
        VStack(spacing: 0) {
            Text(tr("BOVARY PREMIUM"))
                .font(.figtree(12, .bold))
                .tracking(1)
                .opacity(0.85)
            Text(tr("%@ days free", "\(days)"))
                .font(.hand(62))
                .lineLimit(1)
                .minimumScaleFactor(0.5)
            Text(tr("Before you start, all of Bovary is on us."))
                .font(.figtree(16))
                .opacity(0.9)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, 4)
            Line()
                .stroke(Color.white.opacity(0.5), style: StrokeStyle(lineWidth: 2, dash: [8, 6]))
                .frame(height: 2)
                .padding(.vertical, 18)
            HStack {
                ForEach(items.indices, id: \.self) { index in
                    VStack(spacing: 6) {
                        Image(systemName: items[index].symbol)
                            .font(.system(size: 20, weight: .semibold))
                            .frame(width: 44, height: 44)
                            .background(Circle().fill(Color.white.opacity(0.18)))
                        Text(tr(items[index].title))
                            .font(.figtree(14, .bold))
                            .lineLimit(1)
                            .minimumScaleFactor(0.7)
                    }
                    .frame(maxWidth: .infinity)
                }
            }
        }
        .foregroundStyle(.white)
        .padding(.horizontal, 24)
        .padding(.top, 70)
        .padding(.bottom, 22)
        .background(NotchedTicket().fill(Color.violet).shadow(color: Color.violet.opacity(0.35), radius: 15, y: 14))
        .overlay(alignment: .top) {
            Mascot(size: 112, pose: "cheer")
                .offset(y: -76)
        }
        .padding(.top, 70)
        .accessibilityElement(children: .combine)
    }
}

/// A straight line across its frame, for dashed rules.
private struct Line: Shape {
    func path(in rect: CGRect) -> Path {
        var path = Path()
        path.move(to: CGPoint(x: rect.minX, y: rect.midY))
        path.addLine(to: CGPoint(x: rect.maxX, y: rect.midY))
        return path
    }
}

// MARK: - 2 · A reminder the day before the trial ends

/// The notification, as it will show the day before the trial ends: Bovary on
/// a teal tile, the app's name and "now", then the message.
struct TrialNotificationPreview: View {
    var large: Bool = false

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image("mascot_zen")
                .resizable()
                .scaledToFit()
                .padding(3)
                .frame(width: large ? 40 : 30, height: large ? 40 : 30)
                .background(RoundedRectangle(cornerRadius: large ? 10 : 7, style: .continuous).fill(Color.brandBlue))
            VStack(alignment: .leading, spacing: 2) {
                HStack {
                    Text(verbatim: "Bovary").font(.figtree(13, .bold))
                    Spacer(minLength: 8)
                    Text(tr("now")).font(.figtree(13)).foregroundStyle(Color.muted)
                }
                Text(tr("Your free trial ends tomorrow"))
                    .font(.figtree(large ? 15 : 13, .bold))
                    .fixedSize(horizontal: false, vertical: true)
                Text(tr("Your words are waiting for you."))
                    .font(.figtree(large ? 14 : 12))
                    .foregroundStyle(Color(hex: 0x4A5257))
            }
        }
        .padding(large ? 14 : 10)
        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(Color.white))
        .shadow(color: Color.black.opacity(0.12), radius: 12, y: 10)
        .accessibilityHidden(true)
    }
}

/// A pink bell that rings, with a teal "1" on it, then the promise, the
/// notification itself and Bovary, calm: no bad surprises.
struct TrialReminderPage: View {
    let next: () -> Void

    /// 0: nothing, 1: the bell, 2: the title, 3: the notification, 4: the button.
    @State private var stage = 0
    @State private var ring = false
    @State private var asking = false

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(spacing: 0) {
                    ZStack {
                        Circle().fill(Color(hex: 0xFFE6F2))
                        Image(systemName: "bell.fill")
                            .font(.system(size: 104))
                            .foregroundStyle(Color.accentPink)
                            .rotationEffect(.degrees(-12 + (ring ? 14 : -6)), anchor: .top)
                        Text(verbatim: "1")
                            .font(.slab(22, .heavy))
                            .foregroundStyle(.white)
                            .frame(width: 46, height: 46)
                            .background(Circle().fill(Color.brandBlue))
                            .overlay(Circle().strokeBorder(Color.white, lineWidth: 4))
                            .offset(x: 62, y: -62)
                            .scaleEffect(stage >= 2 ? 1 : 0.2)
                            .opacity(stage >= 2 ? 1 : 0)
                    }
                    .frame(width: 220, height: 220)
                    .scaleEffect(stage >= 1 ? 1 : 0.7)
                    .opacity(stage >= 1 ? 1 : 0)
                    .padding(.top, 22)
                    .accessibilityHidden(true)

                    Text(tr("We'll remind you 1 day before your free trial ends"))
                        .font(.slab(27))
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.top, 28)
                        .opacity(stage >= 2 ? 1 : 0)
                        .offset(y: stage >= 2 ? 0 : 12)

                    TrialNotificationPreview(large: true)
                        .padding(.top, 22)
                        .opacity(stage >= 3 ? 1 : 0)
                        .offset(y: stage >= 3 ? 0 : -18)

                    HStack(spacing: 8) {
                        Mascot(size: 40, pose: "zen")
                        HandText(text: tr("No bad surprises."), size: 30)
                    }
                    .padding(.top, 18)
                    .opacity(stage >= 3 ? 1 : 0)
                }
                .padding(.horizontal, OnboardingLayout.side)
            }
            .scrollBounceBehavior(.basedOnSize)
            .scrollIndicators(.hidden)

            // The button comes once the animation is over.
            PrimaryButton(title: "Continue", enabled: stage >= 4 && !asking, haptic: false, action: allow)
                .opacity(stage >= 4 ? 1 : 0)
                .padding(.horizontal, OnboardingLayout.side)
                .padding(.top, 8)
        }
        .padding(.top, 12)
        .padding(.bottom, OnboardingLayout.bottom)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .onAppear(perform: play)
    }

    private func play() {
        if previewing {
            stage = 4
            return
        }
        withAnimation(.spring(response: 0.55, dampingFraction: 0.7).delay(0.3)) { stage = 1 }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) {
            withAnimation(.easeInOut(duration: 0.16).repeatCount(7, autoreverses: true)) { ring = true }
            UIImpactFeedbackGenerator(style: .rigid).impactOccurred()
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.8) {
            withAnimation(.spring(response: 0.55, dampingFraction: 0.75)) { stage = 2 }
            Haptics.page()
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.6) {
            withAnimation(.spring(response: 0.55, dampingFraction: 0.75)) { stage = 3 }
            Haptics.page()
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 3.4) {
            withAnimation(.spring(response: 0.5, dampingFraction: 0.85)) { stage = 4 }
        }
    }

    /// Asks for notifications if iOS has not asked yet, so the reminder can
    /// really come. A refusal changes nothing: the home page says it too.
    private func allow() {
        asking = true
        UNUserNotificationCenter.current().getNotificationSettings { settings in
            DispatchQueue.main.async {
                if settings.authorizationStatus == .notDetermined {
                    Notifications.requestPermission { next() }
                } else {
                    next()
                }
            }
        }
    }
}

/// The notification the day before the trial ends, planned when the trial starts.
enum TrialReminder {
    static let identifier = "trial-ends-tomorrow"

    static func schedule(days: Int) {
        guard days > 1 else { return }
        let center = UNUserNotificationCenter.current()
        center.getNotificationSettings { settings in
            guard settings.authorizationStatus == .authorized
                    || settings.authorizationStatus == .provisional else { return }
            let content = UNMutableNotificationContent()
            content.title = tr("Your free trial ends tomorrow")
            content.body = tr("Your Bovary subscription starts tomorrow. You can cancel anytime in your App Store settings.")
            content.sound = .default
            let seconds = TimeInterval(days - 1) * 24 * 3600
            let trigger = UNTimeIntervalNotificationTrigger(timeInterval: seconds, repeats: false)
            center.add(UNNotificationRequest(identifier: identifier, content: content, trigger: trigger))
        }
    }
}

// MARK: - 3 · How the trial works

/// Three steps on a line: today everything unlocks, the reminder comes the day
/// before the end, then the subscription starts. They appear one by one.
struct TrialTimelinePage: View {
    let days: Int
    let main: PlanQuote?
    let next: () -> Void

    @State private var revealed = 0
    @State private var done = false

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(tr("How your free trial works"))
                .font(.slab(27))
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, 22)
                .rise(0.05)
            HandText(text: tr("%@ today", main?.zero ?? "0"), size: 34, color: .accentPink)
                .padding(.top, 6)
                .rise(0.15)

            VStack(alignment: .leading, spacing: 0) {
                row(1, icon: "lock.open.fill", fill: Color.brandBlue, tint: .white, line: Color.brandBlue,
                    title: tr("Today"),
                    text: tr("All of Bovary unlocks: every topic, every game."))
                row(2, icon: "bell.fill", fill: Color.blueTint, tint: Color.deepTeal, line: Color.line,
                    title: tr("Day %@ · your reminder", "\(max(1, days - 1))"),
                    text: tr("The day before it ends, we let you know."))
                row(3, icon: "star.fill", fill: Color.violet, tint: .white, line: nil,
                    title: tr("Day %@ · Bovary Premium", "\(days)"),
                    text: main.map { tr("%@ per year. Cancel before then, in two taps.", $0.price) }
                        ?? tr("Cancel before then, in two taps."))
            }
            .padding(.top, 26)

            Spacer(minLength: 20)

            PrimaryButton(title: "Continue", enabled: done, haptic: false, action: next)
                .opacity(done ? 1 : 0)
        }
        .padding(.horizontal, OnboardingLayout.side + 4)
        .padding(.top, 12)
        .padding(.bottom, OnboardingLayout.bottom)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .onAppear(perform: play)
    }

    private func play() {
        if previewing {
            revealed = 3
            done = true
            return
        }
        for index in 1...3 {
            // Quick: the three steps are in place within a second and a half.
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.25 + Double(index - 1) * 0.4) {
                withAnimation(.spring(response: 0.45, dampingFraction: 0.85)) { revealed = index }
                Haptics.page()
            }
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.4) {
            withAnimation(.spring(response: 0.4, dampingFraction: 0.85)) { done = true }
        }
    }

    private func row(_ step: Int, icon: String, fill: Color, tint: Color, line: Color?,
                     title: String, text: String) -> some View {
        HStack(alignment: .top, spacing: 16) {
            Image(systemName: icon)
                .font(.system(size: 19, weight: .semibold))
                .foregroundStyle(tint)
                .frame(width: 46, height: 46)
                .background(Circle().fill(fill))
                .frame(maxHeight: .infinity, alignment: .top)
                .background(alignment: .top) {
                    if let line {
                        Capsule()
                            .fill(line)
                            .frame(width: 4)
                            .padding(.top, 50)
                            .padding(.bottom, 4)
                    }
                }
            VStack(alignment: .leading, spacing: 4) {
                Text(title)
                    .font(.slab(18))
                    .fixedSize(horizontal: false, vertical: true)
                Text(text)
                    .font(.figtree(15))
                    .foregroundStyle(Color(hex: 0x4A5257))
                    .lineSpacing(3)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(.top, 2)
            .padding(.bottom, line == nil ? 0 : 26)
        }
        .fixedSize(horizontal: false, vertical: true)
        .opacity(revealed >= step ? 1 : 0)
        .offset(y: revealed >= step ? 0 : 10)
    }
}

// MARK: - Buying, with the events the dashboard reads

/// One purchase from the trial flow: the same events as the other offers.
private enum Checkout {
    static func details(_ quote: PlanQuote?, paywall: String) -> [String: Any?] {
        var details: [String: Any?] = [
            "source": "onboarding",
            "paywall": paywall,
            "trial_eligible": Subscriptions.shared.trialEligible,
            "discount_seconds_left": Int(DiscountWindow.remaining())
        ]
        if let package = quote?.package {
            details["product"] = package.storeProduct.productIdentifier
            details["package"] = package.identifier
            details["price"] = NSDecimalNumber(decimal: package.storeProduct.price).doubleValue
            details["currency"] = package.storeProduct.currencyCode
            details["trial_days"] = quote?.trialDays
        }
        return details
    }

    static func viewed(_ quote: PlanQuote?, paywall: String) {
        var props = details(quote, paywall: paywall)
        props["has_plans"] = quote?.package != nil
        Analytics.track("paywall_viewed", props)
    }

    static func buy(_ quote: PlanQuote, paywall: String) async -> Subscriptions.Outcome {
        guard let package = quote.package else { return .failed("Plans are not available right now.") }
        let props = details(quote, paywall: paywall)
        let started = Date()
        Analytics.track("purchase_started", props)
        let outcome = await Subscriptions.shared.buy(package)
        var result = props
        result["seconds"] = Int(Date().timeIntervalSince(started))
        switch outcome {
        case .purchased:
            result["trial"] = quote.trialDays != nil
            Analytics.track("purchase_completed", result)
            Analytics.shared.flush()
            Haptics.success()
            if let days = quote.trialDays { TrialReminder.schedule(days: days) }
        case .cancelled:
            Analytics.track("purchase_cancelled", result)
        case let .failed(reason):
            result["reason"] = reason
            Analytics.track("purchase_failed", result)
            Haptics.error()
        }
        return outcome
    }
}

// MARK: - 4 · The offer

struct TrialPaywall: View {
    let main: PlanQuote?
    let onFinish: () -> Void

    @ObservedObject private var subscriptions = Subscriptions.shared
    @State private var canClose = false
    @State private var busy = false
    @State private var message: String?
    @State private var showPlans = false
    @State private var showExit = false
    @State private var exitSeen = false
    @State private var shownAt = Date()
    @State private var purchased = false

    /// The lower price, shown once when leaving.
    private var discount: PlanQuote? {
        if let package = subscriptions.discount?.annual ?? subscriptions.discount?.availablePackages.first {
            return PlanQuote(package, trialEligible: subscriptions.trialEligible)
        }
        return previewing ? .previewDiscount : nil
    }

    private var days: Int { main?.trialDays ?? 3 }

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                OfferCloseButton(visible: canClose, action: close)
                Spacer()
            }

            Spacer(minLength: 12)

            OfferHeadline(days: main == nil ? nil : main?.trialDays, price: main?.price ?? "",
                          monthly: main?.monthly, periodName: main?.periodName ?? tr("year"))
                .padding(.horizontal, 8)
                .rise(0.15)
                .opacity(main == nil ? 0 : 1)

            Spacer(minLength: 12)

            Button {
                Haptics.tap()
                showPlans = true
            } label: {
                Text(tr("View other plans"))
                    .font(.figtree(15, .medium))
                    .foregroundStyle(Color.muted)
                    .frame(height: 40)
            }
            .buttonStyle(PressStyle())
            .padding(.bottom, 6)

            ChunkyButton(title: main.map { $0.trialDays != nil ? tr("Try for %@", $0.zero) : tr("Subscribe") }
                                ?? tr("Continue")) {
                if let main { buy(main, paywall: "main") } else { onFinish() }
            }

            OfferFooter(restore: restore)
        }
        .padding(.horizontal, 20)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .disabled(busy)
        .overlay {
            if busy { ProgressView().controlSize(.large) }
        }
        .alert(tr("Subscription"), isPresented: Binding(get: { message != nil }, set: { if !$0 { message = nil } })) {
            Button(tr("OK")) {}
        } message: {
            Text(tr(message ?? ""))
        }
        .onAppear {
            shownAt = Date()
            Checkout.viewed(main, paywall: "main")
            if UserDefaults.standard.string(forKey: "screenshotScreen") == "trialexit" { showExit = true }
        }
        .task {
            // The way out stays hidden for eight seconds.
            guard (try? await Task.sleep(nanoseconds: 8_000_000_000)) != nil else { return }
            withAnimation(.easeInOut(duration: 0.9)) { canClose = true }
        }
        .sheet(isPresented: $showPlans) {
            TrialPlansSheet(main: main) { quote in
                showPlans = false
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { buy(quote, paywall: "plans") }
            }
            .presentationDetents([.medium, .large])
            .presentationDragIndicator(.visible)
        }
        .sheet(isPresented: $showExit) {
            if let discount {
                ExitOfferSheet(offer: discount, base: main, busy: busy,
                               onAccept: { buy(discount, paywall: "discount") },
                               onDecline: {
                                   Analytics.track("paywall_closed", [
                                       "source": "onboarding", "paywall": "discount",
                                       "seconds": Int(Date().timeIntervalSince(shownAt))
                                   ])
                                   showExit = false
                                   DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) { onFinish() }
                               },
                               onOther: {
                                   showExit = false
                                   DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { showPlans = true }
                               },
                               onRestore: restore)
                .presentationDetents([.large])
                .presentationDragIndicator(.visible)
                .presentationCornerRadius(34)
            }
        }
        .onDisappear {
            Analytics.track("paywall_dismissed", [
                "source": "onboarding",
                "seconds": Int(Date().timeIntervalSince(shownAt)),
                "purchased": purchased
            ])
        }
    }

    private func close() {
        Analytics.track("paywall_closed", [
            "source": "onboarding", "paywall": "main", "seconds": Int(Date().timeIntervalSince(shownAt))
        ])
        if !presentExit() { onFinish() }
    }

    /// Shows the lower price, once. False when there is none to show.
    @discardableResult
    private func presentExit() -> Bool {
        guard let discount, !exitSeen, !subscriptions.isPremium else { return false }
        exitSeen = true
        // The lower price then stays on the home page for 24 hours.
        DiscountWindow.start()
        UIImpactFeedbackGenerator(style: .medium).impactOccurred()
        Checkout.viewed(discount, paywall: "discount")
        showExit = true
        return true
    }

    private func buy(_ quote: PlanQuote, paywall: String) {
        guard quote.package != nil else {
            showExit = false
            onFinish()
            return
        }
        busy = true
        Task {
            let outcome = await Checkout.buy(quote, paywall: paywall)
            busy = false
            switch outcome {
            case .purchased:
                purchased = true
                showExit = false
                onFinish()
            case .cancelled:
                // The App Store sheet was opened, then dismissed: the moment for the lower price.
                if !showExit {
                    try? await Task.sleep(nanoseconds: 450_000_000)
                    presentExit()
                }
            case let .failed(reason):
                message = reason
            }
        }
    }

    private func restore() {
        busy = true
        Analytics.track("restore_started", ["source": "onboarding"])
        Task {
            let found = await subscriptions.restore()
            busy = false
            Analytics.track("restore_finished", ["source": "onboarding", "found": found])
            if found {
                purchased = true
                Haptics.success()
                onFinish()
            } else {
                message = "No active subscription was found for this Apple Account."
            }
        }
    }
}

// MARK: - The other plans

private struct TrialPlansSheet: View {
    let main: PlanQuote?
    let choose: (PlanQuote) -> Void

    @ObservedObject private var subscriptions = Subscriptions.shared
    @State private var selected = 0

    private var plans: [PlanQuote] {
        let packages = subscriptions.main?.availablePackages ?? []
        if packages.isEmpty { return main.map { [$0] } ?? [] }
        // The yearly plan first.
        return packages
            .sorted { ($0.packageType == .annual ? 0 : 1) < ($1.packageType == .annual ? 0 : 1) }
            .map { PlanQuote($0, trialEligible: subscriptions.trialEligible) }
    }

    var body: some View {
        VStack(spacing: 14) {
            Text(tr("Choose your plan"))
                .font(.slab(26, .heavy))
                .padding(.top, 28)
            ForEach(Array(plans.enumerated()), id: \.offset) { index, plan in
                Button {
                    Haptics.select()
                    withAnimation(.snappy) { selected = index }
                } label: {
                    HStack(spacing: 12) {
                        VStack(alignment: .leading, spacing: 4) {
                            if let days = plan.trialDays {
                                Text(tr("%@ days free", "\(days)"))
                                    .font(.figtree(12, .bold))
                                    .foregroundStyle(Color.brandBlue)
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 3)
                                    .background(Capsule().fill(Color.blueTint))
                            }
                            Text(plan.package?.planName ?? tr("Yearly"))
                                .font(.figtree(17, .bold))
                        }
                        Spacer(minLength: 8)
                        Text(tr("%@ per %@", plan.price, plan.periodName))
                            .font(.figtree(15, .semibold))
                        ChoiceMark(on: selected == index)
                    }
                    .foregroundStyle(Color.ink)
                    .padding(.horizontal, 18)
                    .frame(maxWidth: .infinity, minHeight: plan.trialDays == nil ? 62 : 76)
                    .background(RoundedRectangle(cornerRadius: 18).fill(selected == index ? Color.blueTint.opacity(0.5) : Color.white))
                    .overlay(RoundedRectangle(cornerRadius: 18).strokeBorder(selected == index ? Color.brandBlue : Color.line, lineWidth: 2))
                }
                .buttonStyle(PressStyle())
            }
            Spacer(minLength: 8)
            let plan = plans.indices.contains(selected) ? plans[selected] : nil
            PrimaryButton(title: plan?.trialDays == nil ? "Subscribe" : "Start my free trial",
                          enabled: plan != nil) {
                if let plan { choose(plan) }
            }
            Text(tr("No commitment. Cancel anytime."))
                .font(.figtree(13))
                .foregroundStyle(Color.muted)
                .padding(.bottom, 8)
        }
        .padding(.horizontal, OnboardingLayout.side)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color.cream.ignoresSafeArea())
        .onAppear { Analytics.track("paywall_viewed", ["source": "onboarding", "paywall": "plans"]) }
    }
}

// MARK: - "Welcome discount": the lower price, with Bovary and a gift

struct ExitOfferSheet: View {
    let offer: PlanQuote
    let base: PlanQuote?
    let busy: Bool
    let onAccept: () -> Void
    let onDecline: () -> Void
    /// "Other": the other plans.
    var onOther: () -> Void = {}
    var onRestore: () -> Void = {}

    private var percent: Int { base.map { offer.discount(against: $0) } ?? 0 }

    var body: some View {
        WelcomeDiscount(price: offer.price, regular: base?.price, monthly: offer.monthly,
                        percent: percent, periodName: offer.periodName, busy: busy,
                        onAccept: onAccept, onClose: onDecline, restore: onRestore) {
            Button(tr("Other"), action: onOther)
        }
        .onAppear { Haptics.page() }
    }
}

// MARK: - Layout

/// Words on centred lines, wrapping like text. Each word keeps its own size,
/// so a word can change weight without the lines reflowing.
struct CenteredWordFlow: Layout {
    var spacing: CGFloat = 6
    var lineSpacing: CGFloat = 2
    /// Lines start on the leading edge instead of being centred.
    var leading = false

    private func lines(_ subviews: Subviews, width: CGFloat) -> [[(index: Int, size: CGSize)]] {
        var result: [[(index: Int, size: CGSize)]] = [[]]
        var x: CGFloat = 0
        for (index, view) in subviews.enumerated() {
            let size = view.sizeThatFits(.unspecified)
            if x > 0, x + size.width > width {
                result.append([])
                x = 0
            }
            result[result.count - 1].append((index, size))
            x += size.width + spacing
        }
        return result
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.width ?? .infinity
        let rows = lines(subviews, width: width)
        let height = rows.reduce(0) { $0 + ($1.map(\.size.height).max() ?? 0) }
            + lineSpacing * CGFloat(max(0, rows.count - 1))
        let widest = rows.map { row in
            row.reduce(0) { $0 + $1.size.width } + spacing * CGFloat(max(0, row.count - 1))
        }.max() ?? 0
        return CGSize(width: proposal.width ?? widest, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var y = bounds.minY
        for row in lines(subviews, width: bounds.width) {
            let rowWidth = row.reduce(0) { $0 + $1.size.width } + spacing * CGFloat(max(0, row.count - 1))
            let rowHeight = row.map(\.size.height).max() ?? 0
            var x = leading ? bounds.minX : bounds.minX + (bounds.width - rowWidth) / 2
            for item in row {
                subviews[item.index].place(at: CGPoint(x: x, y: y), proposal: ProposedViewSize(item.size))
                x += item.size.width + spacing
            }
            y += rowHeight + lineSpacing
        }
    }
}
