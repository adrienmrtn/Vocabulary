import SwiftUI
import RevenueCat

// The end of the onboarding, after the account: Bovary thanks the member by
// name and lists what she will teach, says that everything is ready, then
// keeps the best for last, a gift (the free trial), promises a notification
// before it ends, then the offer with everything it opens. Closing the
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

/// Runs the pages. A member who can no longer have the free trial
/// skips the gift and the promise of a notification and gets the plain offer: nothing here promises what Apple
/// will not give.
struct TrialFlow: View {
    let onFinish: () -> Void
    var start: Stage = .thanks

    enum Stage: Int {
        case thanks, ready, gift, reminder, paywall

        var name: String {
            switch self {
            case .thanks: return "trial_thanks"
            case .ready: return "trial_ready"
            case .gift: return "trial_gift"
            case .reminder: return "trial_reminder"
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
                    TrialThanksPage(next: { go(.ready) })
                case .ready:
                    TrialReadyPage(next: { go(hasTrial ? .gift : .paywall) })
                case .gift:
                    TrialGiftPage(days: days ?? 3, next: { go(hasTrial ? .reminder : .paywall) })
                case .reminder:
                    TrialReminderPage(next: { go(.paywall) })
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
        ("obj_quill", "Quotes"), ("obj_bubble", "Speeches"), ("obj_book", "Words"), ("obj_lorgnette", "Expressions")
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

// MARK: - 2 · Everything is ready

/// "Everything is ready, Léa! Soon you'll impress your friends and family with
/// everything you know." Around Bovary, what they will say then.
struct TrialReadyPage: View {
    let next: () -> Void

    @State private var shown = 0
    @State private var started = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    /// A short phone, where the picture is drawn smaller.
    private var small: Bool { UIScreen.main.bounds.height < 700 }

    private var title: String {
        let name = UserStore.shared.state.displayName.trimmingCharacters(in: .whitespaces)
        return name.isEmpty ? tr("Everything is ready!") : tr("Everything is ready, %@!", name)
    }

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(spacing: small ? 14 : 22) {
                    VStack(spacing: 10) {
                        bubble("Where did you learn that word?", index: 0, side: .leading)
                        bubble("You know so many things!", index: 1, side: .trailing)
                        bubble("Tell us another story!", index: 2, side: .leading)
                    }
                    .padding(.top, small ? 14 : 34)
                    Mascot(size: small ? 150 : 200, pose: "cheer")
                        .background {
                            Circle()
                                .fill(Color.blueTint)
                                .frame(width: small ? 176 : 236, height: small ? 176 : 236)
                        }
                        .padding(.vertical, 10)
                        .rise(0.05)
                    Text(title)
                        .font(.slab(30))
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                        .rise(0.15)
                    Text(tr("Soon you'll impress your friends and family with everything you know."))
                        .font(.figtree(18))
                        .foregroundStyle(Color.muted)
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                        .rise(0.25)
                }
                .frame(maxWidth: .infinity)
                .padding(.horizontal, OnboardingLayout.side)
                .padding(.bottom, OnboardingLayout.gap)
            }
            .scrollBounceBehavior(.basedOnSize)
            .scrollIndicators(.hidden)
            OnboardingFooter(cta: "Continue", enabled: true, action: next)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .task {
            guard !started else { return }
            started = true
            Haptics.success()
            try? await Task.sleep(nanoseconds: 500_000_000)
            for index in 0..<3 {
                guard !Task.isCancelled else { return }
                withAnimation(reduceMotion ? .easeInOut(duration: 0.2) : .spring(response: 0.45, dampingFraction: 0.65)) {
                    shown = index + 1
                }
                Haptics.tap()
                try? await Task.sleep(nanoseconds: 600_000_000)
            }
        }
    }

    /// What someone says to the member, on their side of the page.
    private func bubble(_ text: String, index: Int, side: HorizontalAlignment) -> some View {
        let on = index < shown
        return Text(tr(text))
            .font(.figtree(17, .semibold))
            .foregroundStyle(side == .leading ? Color.ink : Color.white)
            .fixedSize(horizontal: false, vertical: true)
            .padding(.horizontal, 18)
            .padding(.vertical, 12)
            .background(
                UnevenRoundedRectangle(topLeadingRadius: 20, bottomLeadingRadius: side == .leading ? 5 : 20,
                                       bottomTrailingRadius: side == .leading ? 20 : 5, topTrailingRadius: 20,
                                       style: .continuous)
                    .fill(side == .leading ? Color.white : Color.brandBlue)
                    .shadow(color: Color.blueDark.opacity(0.1), radius: 10, y: 4)
            )
            .scaleEffect(on ? 1 : 0.6, anchor: side == .leading ? .bottomLeading : .bottomTrailing)
            .opacity(on ? 1 : 0)
            .frame(maxWidth: .infinity, alignment: side == .leading ? .leading : .trailing)
    }
}

// MARK: - 4 · A notification before the trial ends

/// "We'll send you a notification 1 day before your free trial ends. No bad
/// surprises." The notification drops from the bell as the member will get
/// it. The button asks iOS for the permission, for this one notification only:
/// the daily words stay off until they are turned on in the profile.
struct TrialReminderPage: View {
    let next: () -> Void

    @State private var dropped = false
    @State private var ringing = false
    @State private var asking = false
    /// Notifications were refused before: the app itself will say it.
    @State private var refused = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(spacing: 26) {
                    bell
                        .padding(.top, 40)
                    TrialNotificationCard()
                        .offset(y: dropped ? 0 : -46)
                        .scaleEffect(dropped ? 1 : 0.86)
                        .opacity(dropped ? 1 : 0)
                    VStack(spacing: 12) {
                        Text(tr(refused ? "We'll remind you in the app 1 day before your free trial ends."
                                        : "We'll send you a notification 1 day before your free trial ends."))
                            .font(.slab(28))
                            .multilineTextAlignment(.center)
                            .fixedSize(horizontal: false, vertical: true)
                        Text(tr("No bad surprises."))
                            .font(.figtree(18))
                            .foregroundStyle(Color.muted)
                            .multilineTextAlignment(.center)
                    }
                    .rise(0.2)
                }
                .frame(maxWidth: .infinity)
                .padding(.horizontal, OnboardingLayout.side)
                .padding(.bottom, OnboardingLayout.gap)
            }
            .scrollBounceBehavior(.basedOnSize)
            .scrollIndicators(.hidden)
            OnboardingFooter(cta: "Continue", enabled: !asking) {
                asking = true
                TrialReminder.requestPermission {
                    asking = false
                    next()
                }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .task {
            refused = await TrialReminder.refused()
            guard (try? await Task.sleep(nanoseconds: 450_000_000)) != nil else { return }
            Haptics.tap()
            if !reduceMotion {
                withAnimation(.easeInOut(duration: 0.11).repeatCount(7, autoreverses: true)) { ringing = true }
            }
            withAnimation(reduceMotion ? .easeInOut(duration: 0.2) : .spring(response: 0.55, dampingFraction: 0.7)) {
                dropped = true
            }
            guard (try? await Task.sleep(nanoseconds: 800_000_000)) != nil else { return }
            withAnimation(.easeOut(duration: 0.15)) { ringing = false }
        }
    }

    private var bell: some View {
        ZStack {
            Circle()
                .fill(Color.blueTint)
                .frame(width: 148, height: 148)
            Image(systemName: "bell.fill")
                .font(.system(size: 66, weight: .semibold))
                .foregroundStyle(Color.brandBlue)
                .rotationEffect(.degrees(ringing ? 11 : 0), anchor: .top)
            Text(verbatim: "1")
                .font(.figtree(22, .bold))
                .foregroundStyle(.white)
                .frame(width: 42, height: 42)
                .background(Circle().fill(Color.coral))
                .overlay(Circle().stroke(Color.white, lineWidth: 4))
                .offset(x: 36, y: -34)
                .scaleEffect(dropped ? 1 : 0.4)
        }
        .accessibilityHidden(true)
    }
}

/// The notification as iOS will show it.
private struct TrialNotificationCard: View {
    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            FitImage(name: "icon_default")
                .frame(width: 44, height: 44)
            VStack(alignment: .leading, spacing: 2) {
                HStack(alignment: .firstTextBaseline, spacing: 8) {
                    Text(tr("Your free trial ends tomorrow"))
                        .font(.figtree(16, .bold))
                        .foregroundStyle(Color.ink)
                        .fixedSize(horizontal: false, vertical: true)
                    Spacer(minLength: 0)
                    Text(tr("now"))
                        .font(.figtree(13))
                        .foregroundStyle(Color.muted)
                }
                Text(tr("Your words are waiting for you."))
                    .font(.figtree(15))
                    .foregroundStyle(Color.ink.opacity(0.75))
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .padding(14)
        .background(RoundedRectangle(cornerRadius: 24, style: .continuous).fill(Color.white)
            .shadow(color: Color.blueDark.opacity(0.14), radius: 18, y: 8))
        .overlay(RoundedRectangle(cornerRadius: 24, style: .continuous).stroke(Color.line, lineWidth: 1))
        .accessibilityElement(children: .combine)
    }
}

// MARK: - 3 · The gift

/// "And the best for last… I have a gift for you." The box
/// waits closed in the middle of rays that fill the page, rocking a little.
/// A tap on it (or on the button) lifts the lid: light pours out, the rays
/// turn gold, confetti bursts once and is gone, and the free trial shows.
struct TrialGiftPage: View {
    let days: Int
    let next: () -> Void

    @State private var opened = UserDefaults.standard.bool(forKey: "screenshotGiftOpen")
    @State private var rocking = false
    @State private var twinkling = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    /// A short phone, where the box is drawn smaller.
    private var small: Bool { UIScreen.main.bounds.height < 700 }

    private let items: [(art: String, title: String)] = [
        ("obj_book", "Every word"), ("obj_books", "Every topic"), ("obj_trophy", "Every game")
    ]

    var body: some View {
        VStack(spacing: 0) {
            heading
                .frame(minHeight: small ? 150 : 190, alignment: .top)
                .padding(.top, small ? 6 : 20)
            Spacer(minLength: 8)
            box
            Spacer(minLength: 8)
            if opened {
                contents
                    .transition(.opacity.combined(with: .offset(y: 18)))
                Spacer(minLength: 12)
            }
            PrimaryButton(title: opened ? "Claim my gift" : "Open my surprise", haptic: false) {
                if opened { next() } else { open() }
            }
            Text(tr("No commitment. Cancel anytime."))
                .font(.figtree(14))
                .foregroundStyle(Color.muted)
                .frame(height: 40)
                .opacity(opened ? 1 : 0)
        }
        .padding(.horizontal, OnboardingLayout.side)
        .padding(.bottom, 4)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background {
            GiftRays(color: opened ? Color.sunYellow : Color.brandBlue)
                .opacity(opened ? 0.24 : 0.12)
                .ignoresSafeArea()
        }
        .overlay {
            if opened {
                ConfettiOnce(origin: CGPoint(x: 0.5, y: 0.42))
                    .ignoresSafeArea()
            }
        }
        .onAppear {
            Analytics.track("trial_gift_shown", [:])
            guard !reduceMotion else { return }
            withAnimation(.easeInOut(duration: 0.55).repeatForever(autoreverses: true)) { rocking = true }
            withAnimation(.easeInOut(duration: 1.3).repeatForever(autoreverses: true)) { twinkling = true }
        }
    }

    /// Bovary announces the gift; once it is open, what it holds.
    @ViewBuilder
    private var heading: some View {
        if opened {
            VStack(spacing: 10) {
                Text(tr("BOVARY PREMIUM"))
                    .font(.figtree(13, .bold))
                    .scriptTracking(1)
                    .foregroundStyle(Color.brandBlue)
                Text(tr("All of Bovary free for %@ days", "\(days)"))
                    .font(.slab(34))
                    .foregroundStyle(Color.ink)
                    .multilineTextAlignment(.center)
                    .minimumScaleFactor(0.7)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .frame(maxWidth: .infinity)
            .padding(.top, 24)
            .transition(.opacity.combined(with: .offset(y: 14)))
        } else {
            VStack(spacing: 12) {
                Mascot(size: 104, pose: "gift")
                VStack(spacing: 6) {
                    Text(tr("And the best for last…"))
                        .font(.slab(30))
                        .foregroundStyle(Color.ink)
                        .fixedSize(horizontal: false, vertical: true)
                    Text(tr("I have a gift for you."))
                        .font(.figtree(19))
                        .foregroundStyle(Color.muted)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .multilineTextAlignment(.center)
            }
            .frame(maxWidth: .infinity)
            .rise(0.05)
            .transition(.opacity.combined(with: .offset(y: -14)))
        }
    }

    private var box: some View {
        ZStack {
            GiftBox(opened: opened)
                .scaleEffect(small ? 0.78 : 1)
                .frame(height: small ? 150 : 200)
                .rotationEffect(.degrees(opened || reduceMotion ? 0 : (rocking ? 2.4 : -2.4)), anchor: .bottom)
            star(22, x: -122, y: -66)
            star(16, x: 112, y: -92)
            star(14, x: 126, y: 12)
            star(12, x: -106, y: 40)
        }
        .padding(.top, opened ? (small ? 44 : 64) : 24)
        .contentShape(Rectangle())
        .onTapGesture(perform: open)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(tr(opened ? "All of Bovary free for %@ days" : "Tap to open your gift", "\(days)"))
        .accessibilityAddTraits(opened ? [] : .isButton)
    }

    private func star(_ size: CGFloat, x: CGFloat, y: CGFloat) -> some View {
        Image(systemName: "sparkle")
            .font(.system(size: size, weight: .bold))
            .foregroundStyle(opened ? Color.sunYellow : Color.brandBlue.opacity(0.45))
            .scaleEffect(twinkling ? 1.15 : 0.75)
            .offset(x: x, y: y)
            .accessibilityHidden(true)
    }

    /// What the trial opens, in three pictures.
    private var contents: some View {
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
        .padding(.horizontal, 14)
        .padding(.vertical, 16)
        .background(RoundedRectangle(cornerRadius: 24, style: .continuous).fill(Color.white)
            .shadow(color: Color.blueDark.opacity(0.1), radius: 14, y: 6))
        .accessibilityElement(children: .combine)
    }

    private func open() {
        guard !opened else { return }
        UIImpactFeedbackGenerator(style: .heavy).impactOccurred()
        Haptics.success()
        Analytics.track("trial_gift_opened", [:])
        withAnimation(reduceMotion ? .easeInOut(duration: 0.2) : .spring(response: 0.6, dampingFraction: 0.68)) {
            opened = true
        }
    }
}

/// A flat face of the box, its corners given in the space of a unit cube and
/// drawn in isometric view: (1, 1, 0), the nearest corner, is at the bottom.
private struct BoxFace: Shape {
    let corners: [(x: CGFloat, y: CGFloat, z: CGFloat)]

    static func point(_ x: CGFloat, _ y: CGFloat, _ z: CGFloat, in rect: CGRect) -> CGPoint {
        let unit = rect.width / 1.732
        return CGPoint(x: rect.midX + (x - y) * 0.866 * unit,
                       y: rect.maxY - unit + (x + y) * 0.5 * unit - z * unit)
    }

    func path(in rect: CGRect) -> Path {
        var path = Path()
        path.addLines(corners.map { Self.point($0.x, $0.y, $0.z, in: rect) })
        path.closeSubpath()
        return path
    }
}

/// The bow on top of the lid: two loops, two tails and the knot.
private struct BoxBow: Shape {
    let height: CGFloat

    func path(in rect: CGRect) -> Path {
        let knot = BoxFace.point(0.5, 0.5, height, in: rect)
        var path = Path()
        for side in [CGFloat(-1), 1] {
            path.move(to: knot)
            path.addCurve(to: knot,
                          control1: CGPoint(x: knot.x + side * 62, y: knot.y - 58),
                          control2: CGPoint(x: knot.x + side * 74, y: knot.y + 6))
            path.closeSubpath()
            path.move(to: knot)
            path.addLine(to: CGPoint(x: knot.x + side * 26, y: knot.y + 26))
            path.addLine(to: CGPoint(x: knot.x + side * 9, y: knot.y + 23))
            path.closeSubpath()
        }
        path.addEllipse(in: CGRect(x: knot.x - 10, y: knot.y - 9, width: 20, height: 17))
        return path
    }
}

/// The gift in isometric view, navy with a red ribbon. Closed, it waits; opened, the lid lifts
/// and light comes out.
private struct GiftBox: View {
    let opened: Bool

    private let body0: CGFloat = 0.82
    private let lidHeight: CGFloat = 0.2
    private let rim: CGFloat = 0.07

    private let line = Color(hex: 0x14264D)
    private let ribbon = Color(hex: 0xE2574C)
    private let ribbonShade = Color(hex: 0xB93F37)

    var body: some View {
        let h = body0
        ZStack {
            BoxFace(corners: [(-0.14, -0.14, 0), (1.14, -0.14, 0), (1.14, 1.14, 0), (-0.14, 1.14, 0)])
                .fill(Color.blueDark.opacity(0.2))
                .blur(radius: 10)
            // The inside, then the two sides the eye sees.
            face([(0, 0, h), (1, 0, h), (1, 1, h), (0, 1, h)], line)
            face([(0, 1, 0), (1, 1, 0), (1, 1, h), (0, 1, h)], Color.brandBlue)
            face([(1, 1, 0), (1, 0, 0), (1, 0, h), (1, 1, h)], Color.blueDark)
            face([(0.4, 1, 0), (0.6, 1, 0), (0.6, 1, h), (0.4, 1, h)], ribbon)
            face([(1, 0.6, 0), (1, 0.4, 0), (1, 0.4, h), (1, 0.6, h)], ribbonShade)
            Ellipse()
                .fill(RadialGradient(colors: [Color(hex: 0xFFF1C9), Color.sunYellow.opacity(0.55), Color.sunYellow.opacity(0)],
                                     center: .center, startRadius: 2, endRadius: 84))
                .frame(width: 172, height: 130)
                // Screened: light on the navy walls instead of a muddy yellow veil.
                .blendMode(.screen)
                .offset(y: -44)
                .opacity(opened ? 1 : 0)
            lid
                .offset(x: opened ? 10 : 0, y: opened ? -84 : 0)
                .rotationEffect(.degrees(opened ? -11 : 0))
        }
        .frame(width: 190, height: 200)
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityHidden(true)
    }

    private var lid: some View {
        let h = body0, top = body0 + lidHeight, a = -rim, b = 1 + rim
        return ZStack {
            face([(a, b, h), (b, b, h), (b, b, top), (a, b, top)], Color(hex: 0x3F69C2))
            face([(b, b, h), (b, a, h), (b, a, top), (b, b, top)], Color(hex: 0x2A4C99))
            face([(a, a, top), (b, a, top), (b, b, top), (a, b, top)], Color(hex: 0x5580D6))
            face([(0.4, b, h), (0.6, b, h), (0.6, b, top), (0.4, b, top)], ribbon)
            face([(b, 0.6, h), (b, 0.4, h), (b, 0.4, top), (b, 0.6, top)], ribbonShade)
            face([(a, 0.4, top), (b, 0.4, top), (b, 0.6, top), (a, 0.6, top)], ribbon)
            face([(0.4, a, top), (0.6, a, top), (0.6, b, top), (0.4, b, top)], ribbon)
            BoxBow(height: top)
                .fill(Color(hex: 0xF27A6E))
                .overlay(BoxBow(height: top).stroke(line, style: StrokeStyle(lineWidth: 2, lineJoin: .round)))
        }
    }

    private func face(_ corners: [(x: CGFloat, y: CGFloat, z: CGFloat)], _ color: Color) -> some View {
        BoxFace(corners: corners)
            .fill(color)
            .overlay(BoxFace(corners: corners).stroke(line, style: StrokeStyle(lineWidth: 2, lineJoin: .round)))
    }
}

/// Wide rays over the whole page, turning very slowly behind the gift.
private struct GiftRays: View {
    var color: Color

    @State private var turning = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        RaysShape(count: 14)
            .fill(color)
            .rotationEffect(.degrees(turning ? 360 : 0))
            .mask(RadialGradient(colors: [.black, .black.opacity(0.85), .clear], center: .center,
                                 startRadius: 40, endRadius: 480))
            .onAppear {
                guard !reduceMotion else { return }
                withAnimation(.linear(duration: 70).repeatForever(autoreverses: false)) { turning = true }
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
        // Past the corners, so that the rays reach the edges at any angle.
        let radius = hypot(rect.width, rect.height)
        let half = Double.pi / Double(count) * 0.42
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
                        FitImage(name: "bonus_crown")
                            .frame(width: 80, height: 80)
                            .modifier(Pop(delay: 0.05))
                        Text(tr("Unlock all of Bovary"))
                            .font(.slab(30))
                            .multilineTextAlignment(.center)
                            .frame(maxWidth: .infinity)
                            .fixedSize(horizontal: false, vertical: true)
                            .padding(.top, -6)
                            .rise(0.08)
                        PremiumFeatures(stagger: 0.14)
                    }
                    .padding(.vertical, 6)
                }
                .scrollBounceBehavior(.basedOnSize)
                .scrollIndicators(.hidden)
                // The price never scrolls away: the features do, above it.
                PinnedOffer(days: main.trialDays, price: main.price,
                            monthly: main.monthly, periodName: main.periodName)
                    .rise(0.3)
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
