import SwiftUI
import RevenueCat

// The end of the onboarding, after the account: Bovary thanks the member by
// name and lists what she will teach, then keeps the best for last, a gift
// (the free trial), then the offer with everything it opens. Closing the
// offer, or dismissing the App Store sheet, brings "Wait, I have another
// offer for you!" and the lower price, once.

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
    static let previewDiscount = PlanQuote(price: "14,99 €", monthly: "1,25 €", amount: 14.99, trialDays: nil)

    /// How much cheaper this plan is than `other`, in percent; 0 when it is not.
    func discount(against other: PlanQuote) -> Int {
        guard other.amount > 0, amount < other.amount else { return 0 }
        let ratio = NSDecimalNumber(decimal: 1 - amount / other.amount).doubleValue
        return Int((ratio * 100).rounded())
    }
}

/// True while CI takes its screenshots: the plans are made up.
private var previewing: Bool { UserDefaults.standard.string(forKey: "screenshotScreen") != nil }

/// Runs the three pages. A member who can no longer have the free trial
/// skips the gift and gets the plain offer: nothing here promises what Apple
/// will not give.
struct TrialFlow: View {
    let onFinish: () -> Void
    var start: Stage = .thanks

    enum Stage: Int {
        case thanks, gift, paywall

        var name: String {
            switch self {
            case .thanks: return "trial_thanks"
            case .gift: return "trial_gift"
            case .paywall: return "trial_paywall"
            }
        }
    }

    @ObservedObject private var subscriptions = Subscriptions.shared
    @State private var stage: Stage = .thanks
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

    /// Whether the free trial can be offered: while the plans load it is taken to be.
    private var hasTrial: Bool { days != nil && (main?.trialDays != nil || main == nil) }

    var body: some View {
        ZStack {
            Color.cream.ignoresSafeArea()
            Group {
                switch stage {
                case .thanks:
                    TrialThanksPage(next: { go(hasTrial ? .gift : .paywall) })
                case .gift:
                    TrialGiftPage(days: days ?? 3, next: { go(.paywall) })
                case .paywall:
                    if hasTrial {
                        TrialPaywall(main: main, onFinish: onFinish)
                    } else {
                        // No trial to give: the plain offer, with what the subscription opens.
                        OfferView(onContinue: onFinish, source: "onboarding")
                    }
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

// MARK: - 1 · Thanks, and what Bovary will teach

/// "Thanks for all these answers, Léa!", then what Bovary will teach, the
/// four kinds of lesson appearing one after the other with their check.
struct TrialThanksPage: View {
    let next: () -> Void

    @State private var shown = 0
    @State private var started = false

    private let items: [(art: String, title: String)] = [
        ("obj_bubble", "Quotes"), ("iso_debate", "Speeches"), ("iso_words", "Words"), ("iso_medal_expression", "Expressions")
    ]

    private var title: String {
        let name = UserStore.shared.state.displayName.trimmingCharacters(in: .whitespaces)
        return name.isEmpty ? tr("Thanks for all these answers!") : tr("Thanks for all these answers, %@!", name)
    }

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(spacing: 18) {
                    Mascot(size: 130, pose: "cheer")
                        .padding(.top, 18)
                    Text(title)
                        .font(.slab(28))
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                        .rise(0.1)
                    Text(tr("Now I'll teach you to go deeper into your language by learning…"))
                        .font(.figtree(18))
                        .foregroundStyle(Color.muted)
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                        .rise(0.2)
                    VStack(spacing: 10) {
                        ForEach(items.indices, id: \.self) { index in
                            row(items[index], on: index < shown)
                        }
                    }
                    .padding(.top, 6)
                }
                .frame(maxWidth: .infinity)
                .padding(.horizontal, OnboardingLayout.side)
                .padding(.bottom, OnboardingLayout.gap)
            }
            .scrollBounceBehavior(.basedOnSize)
            .scrollIndicators(.hidden)
            OnboardingFooter(cta: "Continue", enabled: shown >= items.count, action: next)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .task {
            guard !started else { return }
            started = true
            try? await Task.sleep(nanoseconds: 900_000_000)
            for index in items.indices {
                guard !Task.isCancelled else { return }
                withAnimation(.spring(response: 0.45, dampingFraction: 0.75)) { shown = index + 1 }
                Haptics.tap()
                try? await Task.sleep(nanoseconds: 550_000_000)
            }
        }
    }

    private func row(_ item: (art: String, title: String), on: Bool) -> some View {
        HStack(spacing: 14) {
            FitImage(name: item.art)
                .frame(width: 44, height: 44)
            Text(tr(item.title))
                .font(.figtree(19, .semibold))
                .foregroundStyle(Color.ink)
            Spacer(minLength: 0)
            Image(systemName: "checkmark.circle.fill")
                .font(.system(size: 24))
                .foregroundStyle(Color.brandBlue)
                .scaleEffect(on ? 1 : 0.3)
                .opacity(on ? 1 : 0)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(on ? Color.bMint : Color.white))
        .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(Color.line, lineWidth: on ? 0 : 1.5))
        .opacity(on ? 1 : 0.35)
        .offset(x: on ? 0 : 18)
        .accessibilityElement(children: .combine)
    }
}

// MARK: - 2 · The gift

/// Confetti that falls once, behind the ticket.
private struct Confetti: View {
    @State private var fallen = false

    private struct Piece {
        let x: CGFloat, y: CGFloat, w: CGFloat, h: CGFloat, angle: Double, color: Color
    }

    private let pieces: [Piece] = {
        var generator = SystemRandomNumberGenerator()
        let colors: [Color] = [.brandBlue, .accentPink, .violet, Color(hex: 0xF5B700), Color(hex: 0x4D9DF2)]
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

/// "But wait, I saved the best for last: I have a gift for you." The gift
/// waits closed, light turning around it, and nudges now and then. A tap and
/// it pops open with confetti on the free trial; the button only comes then.
struct TrialGiftPage: View {
    let days: Int
    let next: () -> Void

    @State private var opened = false
    @State private var lidOff = false
    @State private var shown = false
    @State private var nudge = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private let items: [(art: String, title: String)] = [
        ("iso_literature", "Every word"), ("iso_collections", "Every topic"), ("iso_shuffle", "Every game")
    ]

    var body: some View {
        VStack(spacing: 0) {
            HStack(alignment: .center, spacing: 12) {
                Mascot(size: 64, pose: "gift")
                Text(tr("But wait, I saved the best for last: I have a gift for you."))
                    .font(.slab(22))
                    .foregroundStyle(Color.ink)
                    .fixedSize(horizontal: false, vertical: true)
                Spacer(minLength: 0)
            }
            .padding(.top, 20)
            .rise(0.05)
            .zIndex(1)

            Spacer(minLength: 8)

            gift
                .zIndex(0)

            Group {
                if opened {
                    ticket
                        .reveal(shown)
                } else {
                    Label(tr("Tap to open your gift"), systemImage: "hand.tap.fill")
                        .font(.figtree(17, .semibold))
                        .foregroundStyle(Color.brandBlue)
                        .scaleEffect(nudge ? 1.05 : 0.97)
                        .padding(.top, 18)
                        .transition(.opacity)
                }
            }
            .zIndex(1)

            Spacer(minLength: 20)

            Group {
                PrimaryButton(title: "Claim my gift", enabled: shown, haptic: false, action: next)
                Text(tr("No commitment. Cancel anytime."))
                    .font(.figtree(14))
                    .foregroundStyle(Color.muted)
                    .frame(height: 40)
            }
            .reveal(shown)
            .zIndex(1)
        }
        .padding(.horizontal, OnboardingLayout.side)
        .padding(.bottom, 4)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .overlay {
            if opened {
                Confetti()
                    .ignoresSafeArea()
            }
        }
        .onAppear {
            Analytics.track("trial_gift_shown", [:])
            if UserDefaults.standard.bool(forKey: "screenshotGiftOpen") {
                lidOff = true
                opened = true
                shown = true
                return
            }
            guard !reduceMotion else { return }
            withAnimation(.easeInOut(duration: 0.6).repeatForever(autoreverses: true)) { nudge = true }
        }
    }

    /// The box on a white disc, rays turning behind it: closed, then open.
    private var gift: some View {
        let disc: CGFloat = opened ? 180 : 220
        return ZStack {
            GiftRays(color: opened ? Color.sunYellow : Color.brandBlue)
                .frame(width: disc * 1.75, height: disc * 1.75)
                .opacity(opened ? 0.5 : 0.32)
            Circle()
                .fill(Color.white)
                .frame(width: disc, height: disc)
                .shadow(color: Color.blueDark.opacity(0.12), radius: 18, y: 10)
            if opened {
                Image("art_gift")
                    .resizable()
                    .scaledToFit()
                    .frame(width: disc * 0.86, height: disc * 0.86)
                    .clipShape(Circle())
                    .transition(.scale(scale: 0.35).combined(with: .opacity))
            } else {
                ClosedGift(lidOff: lidOff)
                    .scaleEffect(disc / 260)
                    .rotationEffect(.degrees(nudge ? 5 : -5), anchor: .bottom)
                    .transition(.scale(scale: 1.2).combined(with: .opacity))
            }
        }
        .frame(height: disc + 20)
        .contentShape(Circle())
        .onTapGesture(perform: open)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(tr(opened ? "All of Bovary free for %@ days" : "Tap to open your gift", "\(days)"))
        .accessibilityAddTraits(opened ? [] : .isButton)
    }

    private func open() {
        guard !opened else { return }
        UIImpactFeedbackGenerator(style: .heavy).impactOccurred()
        Analytics.track("trial_gift_opened", [:])
        withAnimation(.easeOut(duration: 0.22)) {
            lidOff = true
            nudge = false
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.2) {
            withAnimation(.spring(response: 0.5, dampingFraction: 0.55)) { opened = true }
            Haptics.success()
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) {
            withAnimation(.spring(response: 0.55, dampingFraction: 0.82)) { shown = true }
        }
    }

    /// The offer on a mist card: what it is, a line, then what opens.
    private var ticket: some View {
        VStack(spacing: 8) {
            Text(tr("BOVARY PREMIUM"))
                .font(.figtree(13, .semibold))
                .scriptTracking(1)
                .foregroundStyle(Color.blueDark)
            Text(tr("All of Bovary free for %@ days", "\(days)"))
                .font(.slab(28))
                .foregroundStyle(Color.brandBlue)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .minimumScaleFactor(0.7)
            Line()
                .stroke(Color(hex: 0xA9CBF7), style: StrokeStyle(lineWidth: 2, dash: [6, 5]))
                .frame(height: 2)
                .padding(.vertical, 8)
            HStack(alignment: .top) {
                ForEach(items.indices, id: \.self) { index in
                    VStack(spacing: 6) {
                        FitImage(name: items[index].art)
                            .frame(width: 46, height: 46)
                        Text(tr(items[index].title))
                            .font(.figtree(13, .semibold))
                            .foregroundStyle(Color.ink)
                            .lineLimit(1)
                            .minimumScaleFactor(0.7)
                    }
                    .frame(maxWidth: .infinity)
                }
            }
        }
        .padding(.horizontal, 18)
        .padding(.vertical, 18)
        .frame(maxWidth: .infinity)
        .background(RoundedRectangle(cornerRadius: 24, style: .continuous).fill(Color.bMint))
        .padding(.top, 14)
        .accessibilityElement(children: .combine)
    }
}

/// A closed gift drawn in the colours of the open one: a navy box, a red
/// ribbon and its bow. The lid flies off when it opens.
private struct ClosedGift: View {
    var lidOff: Bool

    private let navy = Color(hex: 0x34548C)
    private let navyDark = Color(hex: 0x27416E)
    private let ribbon = Color(hex: 0xE2574C)

    var body: some View {
        VStack(spacing: -2) {
            VStack(spacing: -8) {
                bow
                ZStack {
                    RoundedRectangle(cornerRadius: 9, style: .continuous)
                        .fill(navy)
                        .frame(width: 176, height: 42)
                    Rectangle()
                        .fill(ribbon)
                        .frame(width: 30, height: 42)
                }
            }
            .offset(x: lidOff ? 30 : 0, y: lidOff ? -90 : 0)
            .rotationEffect(.degrees(lidOff ? 28 : 0))
            .opacity(lidOff ? 0 : 1)
            .zIndex(1)
            ZStack {
                RoundedRectangle(cornerRadius: 10, style: .continuous)
                    .fill(navyDark)
                    .frame(width: 156, height: 128)
                Rectangle()
                    .fill(ribbon)
                    .frame(width: 30, height: 128)
            }
        }
        .accessibilityHidden(true)
    }

    private var bow: some View {
        HStack(spacing: -4) {
            Ellipse()
                .stroke(ribbon, lineWidth: 10)
                .frame(width: 50, height: 32)
                .rotationEffect(.degrees(-18))
            Circle()
                .fill(ribbon)
                .frame(width: 20, height: 20)
                .zIndex(1)
            Ellipse()
                .stroke(ribbon, lineWidth: 10)
                .frame(width: 50, height: 32)
                .rotationEffect(.degrees(18))
        }
    }
}

/// Light turning slowly behind the gift: rays fading out from the middle.
private struct GiftRays: View {
    var color: Color

    @State private var turning = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        RaysShape(count: 16)
            .fill(RadialGradient(colors: [color, color.opacity(0)], center: .center,
                                 startRadius: 60, endRadius: 190))
            .rotationEffect(.degrees(turning ? 360 : 0))
            .onAppear {
                guard !reduceMotion else { return }
                withAnimation(.linear(duration: 26).repeatForever(autoreverses: false)) { turning = true }
            }
            .allowsHitTesting(false)
            .accessibilityHidden(true)
    }
}

/// Thin wedges all around the centre.
private struct RaysShape: Shape {
    let count: Int

    func path(in rect: CGRect) -> Path {
        var path = Path()
        let centre = CGPoint(x: rect.midX, y: rect.midY)
        let radius = max(rect.width, rect.height) / 2
        let half = Double.pi / Double(count) / 2
        for index in 0..<count {
            let angle = Double(index) * 2 * Double.pi / Double(count)
            path.move(to: centre)
            path.addLine(to: CGPoint(x: centre.x + radius * CGFloat(cos(angle - half)),
                                     y: centre.y + radius * CGFloat(sin(angle - half))))
            path.addLine(to: CGPoint(x: centre.x + radius * CGFloat(cos(angle + half)),
                                     y: centre.y + radius * CGFloat(sin(angle + half))))
            path.closeSubpath()
        }
        return path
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
        if paywall == "discount" {
            details["discount_trial_days"] = quote?.trialDays
        }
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
    @State private var showExit = false
    @State private var exitSeen = false
    @State private var shownAt = Date()
    @State private var purchased = false
    /// No plan after a short wait: Bovary says so rather than leaving the page empty.
    @State private var gaveUp = false
    /// "Wait, I have another offer for you!", for a moment before the lower price.
    @State private var waiting = false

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

            if let main {
                ScrollView {
                    VStack(spacing: 16) {
                        // The promise, centred: the crown of the kit and one line.
                        FitImage(name: "iso_premium")
                            .frame(width: 104, height: 104)
                            .modifier(Pop(delay: 0.05))
                        Text(tr("Unlock all of Bovary"))
                            .font(.slab(30))
                            .multilineTextAlignment(.center)
                            .frame(maxWidth: .infinity)
                            .fixedSize(horizontal: false, vertical: true)
                            .padding(.top, -6)
                            .rise(0.08)
                        PremiumFeatures(stagger: 0.14)
                        OfferHeadline(days: main.trialDays, price: main.price,
                                      monthly: main.monthly, periodName: main.periodName)
                            .padding(.horizontal, 8)
                            .padding(.top, 6)
                            .rise(0.5)
                    }
                    .padding(.vertical, 6)
                }
                .scrollBounceBehavior(.basedOnSize)
                .scrollIndicators(.hidden)
            } else if gaveUp {
                Spacer(minLength: 12)
                Speech(title: tr("Unlock all of Bovary"), subtitle: tr("Plans are not available right now."),
                       mascot: 96)
                Spacer(minLength: 12)
            } else {
                Spacer(minLength: 12)
                ProgressView().controlSize(.large).tint(Color.brandBlue)
                Spacer(minLength: 12)
            }

            Spacer(minLength: 8)

            // One plan only: the button buys the yearly plan of the offer, with its free days.
            SecuredLine()
            ChunkyButton(title: main.map { $0.trialDays != nil ? tr("Try for %@", $0.zero) : tr("Subscribe") }
                                ?? tr("Continue")) {
                if let main { buy(main, paywall: "main") } else { onFinish() }
            }
            .modifier(OfferBand())

            OfferFooter(restore: restore)
        }
        .padding(.horizontal, 20)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .disabled(busy)
        .overlay {
            if busy { ProgressView().controlSize(.large) }
        }
        .overlay {
            if waiting {
                waitView
                    .transition(.opacity)
            }
        }
        .alert(tr("Subscription"), isPresented: Binding(get: { message != nil }, set: { if !$0 { message = nil } })) {
            Button(tr("OK")) {}
        } message: {
            Text(tr(message ?? ""))
        }
        .onAppear {
            shownAt = Date()
            Checkout.viewed(main, paywall: "main")
            switch UserDefaults.standard.string(forKey: "screenshotScreen") {
            case "trialexit": showExit = true
            case "trialwait": waiting = true
            default: break
            }
        }
        .task(id: main == nil) {
            // No plan yet: asks the store again a few times.
            guard main == nil else { return }
            for attempt in 0..<3 {
                guard (try? await Task.sleep(nanoseconds: 2_500_000_000)) != nil, main == nil else { return }
                if attempt == 0 { withAnimation { gaveUp = true } }
                await subscriptions.refresh()
            }
        }
        .task {
            // The way out stays hidden for seven seconds.
            guard (try? await Task.sleep(nanoseconds: 7_000_000_000)) != nil else { return }
            withAnimation(.easeInOut(duration: 0.9)) { canClose = true }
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
        // "Wait, I have another offer for you!", then the lower price.
        withAnimation(.easeOut(duration: 0.25)) { waiting = true }
        Task { @MainActor in
            try? await Task.sleep(nanoseconds: 1_700_000_000)
            Checkout.viewed(discount, paywall: "discount")
            showExit = true
            withAnimation(.easeIn(duration: 0.3)) { waiting = false }
        }
        return true
    }

    /// Bovary stops the member on the way out: another offer is coming.
    private var waitView: some View {
        ZStack {
            Color.cream.ignoresSafeArea()
            VStack(spacing: 18) {
                Mascot(size: 150, pose: "gift2")
                Text(tr("Wait, I have another offer for you!"))
                    .font(.slab(30))
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .rise(0.1)
            }
            .padding(.horizontal, OnboardingLayout.side)
        }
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

// MARK: - "Welcome discount": the lower price, with Bovary and a gift

struct ExitOfferSheet: View {
    let offer: PlanQuote
    let base: PlanQuote?
    let busy: Bool
    let onAccept: () -> Void
    let onDecline: () -> Void
    var onRestore: () -> Void = {}

    /// The way out stays hidden for four seconds.
    @State private var canClose = UserDefaults.standard.string(forKey: "screenshotScreen") == "trialexit"

    private var percent: Int { base.map { offer.discount(against: $0) } ?? 0 }

    var body: some View {
        WelcomeDiscount(price: offer.price, regular: base?.price, monthly: offer.monthly,
                        percent: percent, periodName: offer.periodName, trialDays: offer.trialDays, busy: busy,
                        canClose: canClose,
                        onAccept: onAccept, onClose: onDecline, restore: onRestore) {
            Link(tr("Privacy Policy"), destination: Links.privacy)
        }
        .interactiveDismissDisabled(!canClose)
        .onAppear { Haptics.page() }
        .task {
            guard !canClose, (try? await Task.sleep(nanoseconds: 4_000_000_000)) != nil else { return }
            withAnimation(.easeInOut(duration: 0.6)) { canClose = true }
        }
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
