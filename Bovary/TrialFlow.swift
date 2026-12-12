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

// MARK: - Drawing: the gift box

/// Projects a point (x, y, z) of a unit cube onto the screen, in isometric view.
/// The corner nearest the viewer, (1, 1, 0), lands at the bottom centre of the frame.
private struct Iso {
    let rect: CGRect
    var unit: CGFloat { rect.width / 1.732 }

    func point(_ x: CGFloat, _ y: CGFloat, _ z: CGFloat) -> CGPoint {
        CGPoint(x: rect.midX + (x - y) * 0.866 * unit,
                y: rect.maxY - unit + (x + y) * 0.5 * unit - z * unit)
    }
}

/// A flat face, given by its corners in cube space.
private struct IsoFace: Shape {
    let corners: [[CGFloat]]

    func path(in rect: CGRect) -> Path {
        let iso = Iso(rect: rect)
        var path = Path()
        for (index, corner) in corners.enumerated() {
            let point = iso.point(corner[0], corner[1], corner[2])
            if index == 0 { path.move(to: point) } else { path.addLine(to: point) }
        }
        path.closeSubpath()
        return path
    }
}

/// The bow, at the centre of the lid.
private struct IsoBow: Shape {
    let height: CGFloat

    func path(in rect: CGRect) -> Path {
        let c = Iso(rect: rect).point(0.5, 0.5, height)
        var path = Path()
        path.move(to: c)
        path.addCurve(to: c, control1: CGPoint(x: c.x - 58, y: c.y - 44), control2: CGPoint(x: c.x - 64, y: c.y + 4))
        path.move(to: c)
        path.addCurve(to: c, control1: CGPoint(x: c.x + 58, y: c.y - 44), control2: CGPoint(x: c.x + 64, y: c.y + 4))
        path.move(to: c)
        path.addLine(to: CGPoint(x: c.x - 20, y: c.y + 26))
        path.addLine(to: CGPoint(x: c.x - 6, y: c.y + 20))
        path.closeSubpath()
        path.move(to: c)
        path.addLine(to: CGPoint(x: c.x + 20, y: c.y + 26))
        path.addLine(to: CGPoint(x: c.x + 6, y: c.y + 20))
        path.closeSubpath()
        path.addEllipse(in: CGRect(x: c.x - 9, y: c.y - 8, width: 18, height: 16))
        return path
    }
}

/// A present in Bovary's blue. Closed, it waits; open, the lid lifts and light pours out.
struct GiftBox: View {
    let opened: Bool

    private let h: CGFloat = 0.82
    private let t: CGFloat = 0.2
    private let m: CGFloat = 0.07

    private static let outline = Color.ink
    private static let ribbon = Color.amber
    private static let ribbonShade = Color(hex: 0xD98A0B)

    var body: some View {
        ZStack {
            IsoFace(corners: [[-0.14, -0.14, 0], [1.14, -0.14, 0], [1.14, 1.14, 0], [-0.14, 1.14, 0]])
                .fill(Color.ink.opacity(0.14))
                .blur(radius: 10)

            face([[0, 0, h], [1, 0, h], [1, 1, h], [0, 1, h]], Self.outline)
            face([[0, 1, 0], [1, 1, 0], [1, 1, h], [0, 1, h]], Color.brandBlue)
            face([[1, 1, 0], [1, 0, 0], [1, 0, h], [1, 1, h]], Color(hex: 0x0842B8))
            face([[0.4, 1, 0], [0.6, 1, 0], [0.6, 1, h], [0.4, 1, h]], Self.ribbon)
            face([[1, 0.6, 0], [1, 0.4, 0], [1, 0.4, h], [1, 0.6, h]], Self.ribbonShade)

            Ellipse()
                .fill(RadialGradient(colors: [Color(hex: 0xFFEBB8), Color.amber.opacity(0.55), Color.amber.opacity(0)],
                                     center: .center, startRadius: 2, endRadius: 78))
                .frame(width: 160, height: 120)
                .offset(y: -48)
                .opacity(opened ? 1 : 0)

            lid
                .offset(x: opened ? 8 : 0, y: opened ? -86 : 0)
                .rotationEffect(.degrees(opened ? -11 : 0))
        }
        .frame(width: 190, height: 200)
        .accessibilityHidden(true)
    }

    private var lid: some View {
        let top = h + t
        return ZStack {
            face([[-m, 1 + m, h], [1 + m, 1 + m, h], [1 + m, 1 + m, top], [-m, 1 + m, top]], Color(hex: 0x3B7BFF))
            face([[1 + m, 1 + m, h], [1 + m, -m, h], [1 + m, -m, top], [1 + m, 1 + m, top]], Color(hex: 0x0A4FD9))
            face([[-m, -m, top], [1 + m, -m, top], [1 + m, 1 + m, top], [-m, 1 + m, top]], Color(hex: 0x5B91FF))
            face([[0.4, 1 + m, h], [0.6, 1 + m, h], [0.6, 1 + m, top], [0.4, 1 + m, top]], Self.ribbon)
            face([[1 + m, 0.6, h], [1 + m, 0.4, h], [1 + m, 0.4, top], [1 + m, 0.6, top]], Self.ribbonShade)
            face([[-m, 0.4, top], [1 + m, 0.4, top], [1 + m, 0.6, top], [-m, 0.6, top]], Self.ribbon)
            face([[0.4, -m, top], [0.6, -m, top], [0.6, 1 + m, top], [0.4, 1 + m, top]], Self.ribbon)
            IsoBow(height: top)
                .fill(Color(hex: 0xFFC34D))
                .overlay(IsoBow(height: top).stroke(Self.outline, style: StrokeStyle(lineWidth: 2, lineJoin: .round)))
        }
    }

    private func face(_ corners: [[CGFloat]], _ color: Color) -> some View {
        IsoFace(corners: corners)
            .fill(color)
            .overlay(IsoFace(corners: corners).stroke(Self.outline, style: StrokeStyle(lineWidth: 2, lineJoin: .round)))
    }
}

/// Soft rays turning slowly behind the open present.
private struct Rays: View {
    @State private var turn = false

    var body: some View {
        ZStack {
            ForEach(0..<12, id: \.self) { index in
                RayShape()
                    .fill(Color.amber.opacity(0.13))
                    .rotationEffect(.degrees(Double(index) * 30))
            }
        }
        .frame(width: 720, height: 720)
        .rotationEffect(.degrees(turn ? 30 : 0))
        .mask(RadialGradient(colors: [.black, .black.opacity(0)], center: .center, startRadius: 40, endRadius: 340))
        .onAppear {
            withAnimation(.linear(duration: 14).repeatForever(autoreverses: false)) { turn = true }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

private struct RayShape: Shape {
    func path(in rect: CGRect) -> Path {
        let c = CGPoint(x: rect.midX, y: rect.midY)
        let r = rect.width / 2
        var path = Path()
        path.move(to: c)
        path.addLine(to: CGPoint(x: c.x + r * cos(-.pi / 2 - 0.13), y: c.y + r * sin(-.pi / 2 - 0.13)))
        path.addLine(to: CGPoint(x: c.x + r * cos(-.pi / 2 + 0.13), y: c.y + r * sin(-.pi / 2 + 0.13)))
        path.closeSubpath()
        return path
    }
}

// MARK: - 1 · The surprise

struct TrialGiftPage: View {
    let days: Int
    let next: () -> Void

    @State private var opened = false
    @State private var wobble = false
    @State private var twinkle = false

    var body: some View {
        ZStack {
            VStack(spacing: 0) {
                ZStack {
                    if opened {
                        VStack(spacing: 12) {
                            Text(tr("Before you start, all of Bovary is on us."))
                                .font(.figtree(31, .bold))
                                .fixedSize(horizontal: false, vertical: true)
                            Text(tr("%@ days free, everything unlocked.", "\(days)"))
                                .font(.figtree(17))
                                .foregroundStyle(Color.muted)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        .multilineTextAlignment(.center)
                        .padding(.top, 36)
                        .transition(.opacity.combined(with: .offset(y: 14)))
                    } else {
                        VStack(spacing: 16) {
                            Mascot(size: 96)
                            Bubble {
                                VStack(spacing: 6) {
                                    Text(tr("And the best for last…"))
                                        .font(.figtree(24, .bold))
                                    Text(tr("I have a surprise for you."))
                                        .font(.figtree(17))
                                        .foregroundStyle(Color.muted)
                                }
                                .multilineTextAlignment(.center)
                            }
                            .padding(.horizontal, 10)
                        }
                        .padding(.top, 8)
                        .transition(.opacity.combined(with: .offset(y: -14)))
                    }
                }
                .rise(0.05)

                Spacer(minLength: 20)

                ZStack {
                    GiftBox(opened: opened)
                        .rotationEffect(.degrees(opened ? 0 : (wobble ? 2.2 : -2.2)), anchor: .bottom)
                    sparkle(size: 22, x: -112, y: -70, delay: 0.25)
                    sparkle(size: 16, x: 104, y: -96, delay: 0.4)
                    sparkle(size: 14, x: 118, y: 6, delay: 0.55)
                    sparkle(size: 12, x: -96, y: 30, delay: 0.7)
                }
                .padding(.top, 60)
                .rise(0.2)
                .onTapGesture { if !opened { open() } }

                Spacer(minLength: 20)

                PrimaryButton(title: opened ? "Claim my gift" : "Open my surprise", haptic: false) {
                    if opened { next() } else { open() }
                }

                Text(tr("No commitment. Cancel anytime."))
                    .font(.figtree(13))
                    .foregroundStyle(Color.muted)
                    .frame(height: 36)
                    .opacity(opened ? 1 : 0)
            }
            .padding(.horizontal, OnboardingLayout.side)
            .padding(.top, 12)
            .padding(.bottom, 4)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        // Behind the page, so the rays never widen it.
        .background {
            Rays()
                .offset(y: 60)
                .opacity(opened ? 1 : 0)
        }
        .onAppear {
            withAnimation(.easeInOut(duration: 0.55).repeatForever(autoreverses: true)) { wobble = true }
            withAnimation(.easeInOut(duration: 1.3).repeatForever(autoreverses: true)) { twinkle = true }
            if UserDefaults.standard.bool(forKey: "screenshotGiftOpen") { opened = true }
        }
    }

    private func sparkle(size: CGFloat, x: CGFloat, y: CGFloat, delay: Double) -> some View {
        Image(systemName: "sparkle")
            .font(.system(size: size, weight: .bold))
            .foregroundStyle(Color.amber)
            .scaleEffect(opened ? (twinkle ? 1.15 : 0.8) : 0.1)
            .opacity(opened ? 1 : 0)
            .offset(x: x, y: y)
            .animation(.spring(response: 0.55, dampingFraction: 0.7).delay(delay), value: opened)
    }

    private func open() {
        UIImpactFeedbackGenerator(style: .heavy).impactOccurred()
        withAnimation(.spring(response: 0.55, dampingFraction: 0.7)) { opened = true }
        for step in 1...3 {
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.14 * Double(step)) {
                UIImpactFeedbackGenerator(style: .rigid).impactOccurred()
            }
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.65) { Haptics.success() }
        Analytics.track("trial_gift_opened", [:])
    }
}

// MARK: - 2 · A reminder the day before the trial ends

/// The notification, as it will show the day before the trial ends.
struct TrialNotificationPreview: View {
    var large: Bool = false

    var body: some View {
        HStack(spacing: large ? 12 : 10) {
            IconTile(character: 0, background: 0)
                .frame(width: large ? 44 : 30, height: large ? 44 : 30)
                .clipShape(RoundedRectangle(cornerRadius: large ? 10 : 7, style: .continuous))
            VStack(alignment: .leading, spacing: large ? 2 : 0) {
                Text(tr("Your free trial ends tomorrow"))
                    .font(.figtree(large ? 16 : 13, .bold))
                    .fixedSize(horizontal: false, vertical: true)
                Text(tr("Your words are waiting for you."))
                    .font(.figtree(large ? 14 : 12))
                    .foregroundStyle(Color.muted)
            }
            Spacer(minLength: 0)
            if large {
                Text(tr("now")).font(.figtree(12)).foregroundStyle(Color.muted)
            }
        }
        .padding(large ? 14 : 8)
        .background(RoundedRectangle(cornerRadius: large ? 22 : 14, style: .continuous)
            .fill(large ? Color.white : Color.blueTint.opacity(0.6)))
        .accessibilityHidden(true)
    }
}

struct TrialReminderPage: View {
    let next: () -> Void

    /// 0: nothing, 1: the bell, 2: the notification, 3: the texts, 4: the button.
    @State private var stage = 0
    @State private var ring = false
    @State private var bold = 0
    @State private var asking = false

    private static var words: [String] {
        tr("We'll remind you 1 day before your free trial ends").split(separator: " ").map(String.init)
    }

    /// Each word holds the room of its bold version from the start, so nothing
    /// moves: the bold version fades in over the regular one, word after word.
    private var boldingTitle: some View {
        CenteredWordFlow(spacing: 7, lineSpacing: 2) {
            ForEach(Array(Self.words.enumerated()), id: \.offset) { index, word in
                let on = index < bold
                ZStack {
                    Text(word).font(.figtree(28, .regular)).opacity(on ? 0 : 1)
                    Text(word).font(.figtree(28, .bold)).opacity(on ? 1 : 0)
                }
                .fixedSize()
                .scaleEffect(on ? 1 : 0.97)
            }
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            Spacer(minLength: 12)

            ZStack {
                Circle().fill(Color.blueTint).frame(width: 190, height: 190)
                Image(systemName: "bell.fill")
                    .font(.system(size: 84, weight: .semibold))
                    .foregroundStyle(Color.brandBlue)
                    .rotationEffect(.degrees(ring ? 14 : -14), anchor: .top)
                    .overlay(alignment: .topTrailing) {
                        Text(verbatim: "1")
                            .font(.figtree(18, .bold))
                            .foregroundStyle(.white)
                            .frame(width: 34, height: 34)
                            .background(Circle().fill(Color.coral))
                            .offset(x: 8, y: -4)
                            .scaleEffect(stage >= 2 ? 1 : 0.2)
                            .opacity(stage >= 2 ? 1 : 0)
                    }
            }
            .scaleEffect(stage >= 1 ? 1 : 0.7)
            .opacity(stage >= 1 ? 1 : 0)
            .accessibilityHidden(true)

            TrialNotificationPreview(large: true)
                .shadow(color: Color.ink.opacity(0.12), radius: 18, y: 8)
                .padding(.top, -26)
                .opacity(stage >= 2 ? 1 : 0)
                .offset(y: stage >= 2 ? 0 : -24)

            VStack(spacing: 12) {
                boldingTitle
                    .fixedSize(horizontal: false, vertical: true)
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel(Self.words.joined(separator: " "))
                Text(tr("No bad surprises."))
                    .font(.figtree(18))
                    .foregroundStyle(Color.muted)
            }
            .multilineTextAlignment(.center)
            .padding(.top, 32)
            .opacity(stage >= 3 ? 1 : 0)
            .offset(y: stage >= 3 ? 0 : 14)

            Spacer(minLength: 16)
            Spacer(minLength: 0)

            // The button comes once the animation is over.
            PrimaryButton(title: "Continue", enabled: stage >= 4 && !asking, haptic: false, action: allow)
                .opacity(stage >= 4 ? 1 : 0)
        }
        .padding(.horizontal, OnboardingLayout.side)
        .padding(.top, 12)
        .padding(.bottom, OnboardingLayout.bottom)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .onAppear(perform: play)
    }

    private func play() {
        if previewing {
            stage = 4
            bold = Self.words.count
            return
        }
        withAnimation(.spring(response: 0.55, dampingFraction: 0.75).delay(0.3)) { stage = 1 }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) {
            withAnimation(.easeInOut(duration: 0.16).repeatCount(7, autoreverses: true)) { ring = true }
            UIImpactFeedbackGenerator(style: .rigid).impactOccurred()
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.9) {
            withAnimation(.spring(response: 0.55, dampingFraction: 0.75)) { stage = 2 }
            Haptics.page()
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.7) {
            withAnimation(.spring(response: 0.55, dampingFraction: 0.75)) { stage = 3 }
        }
        let step = 0.16
        for index in 1...Self.words.count {
            DispatchQueue.main.asyncAfter(deadline: .now() + 3.3 + Double(index) * step) {
                withAnimation(.easeInOut(duration: 0.32)) { bold = index }
                Haptics.page()
            }
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 3.3 + Double(Self.words.count) * step + 0.6) {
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

struct TrialTimelinePage: View {
    let days: Int
    let main: PlanQuote?
    let next: () -> Void

    @State private var revealed = 0
    @State private var grow = false
    @State private var done = false

    var body: some View {
        VStack(spacing: 0) {
            VStack(spacing: 10) {
                Text(tr("How your free trial works"))
                    .font(.figtree(30, .bold))
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                HStack(spacing: 8) {
                    Image(systemName: "checkmark.circle.fill")
                        .font(.system(size: 20))
                        .foregroundStyle(Color.lagoon)
                    Text(tr("%@ today", main?.zero ?? "0"))
                        .font(.figtree(17, .bold))
                }
            }
            .padding(.top, 44)
            .rise(0.05)

            Spacer(minLength: 20)

            timeline

            Spacer(minLength: 20)
            Spacer(minLength: 0)

            PrimaryButton(title: "Continue", enabled: done, haptic: false, action: next)
                .opacity(done ? 1 : 0)
        }
        .padding(.horizontal, OnboardingLayout.side)
        .padding(.top, 12)
        .padding(.bottom, OnboardingLayout.bottom)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .onAppear(perform: play)
    }

    private func play() {
        if previewing {
            revealed = 3
            grow = true
            done = true
            return
        }
        withAnimation(.easeInOut(duration: 3.0).delay(0.7)) { grow = true }
        for index in 1...3 {
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.7 + Double(index - 1) * 1.2) {
                withAnimation(.easeOut(duration: 0.8)) { revealed = index }
                Haptics.page()
            }
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 4.3) {
            withAnimation(.spring(response: 0.5, dampingFraction: 0.85)) { done = true }
        }
    }

    private var timeline: some View {
        VStack(alignment: .leading, spacing: 22) {
            row(1, icon: "lock.open.fill", fill: Color.brandBlue, tint: .white,
                title: tr("Today"),
                text: tr("All of Bovary unlocks: every topic, every game."))
            VStack(alignment: .leading, spacing: 8) {
                row(2, icon: "bell.fill", fill: Color.blueTint, tint: Color.brandBlue,
                    title: tr("Day %@ · your reminder", "\(max(1, days - 1))"),
                    text: tr("The day before it ends, we let you know."))
                TrialNotificationPreview()
                    .padding(.leading, 48)
                    .opacity(revealed >= 2 ? 1 : 0)
            }
            row(3, icon: "crown.fill", fill: Color.cream, tint: Color.amber,
                title: tr("Day %@ · Bovary Premium", "\(days)"),
                text: main.map { tr("%@ per year. Cancel before then, in two taps.", $0.price) }
                    ?? tr("Cancel before then, in two taps."))
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(alignment: .topLeading) {
            GeometryReader { geo in
                Capsule()
                    .fill(LinearGradient(colors: [Color.brandBlue, Color.amber, Color.coral],
                                         startPoint: .top, endPoint: .bottom))
                    .frame(width: 3, height: grow ? max(0, geo.size.height - 80) : 0)
                    .offset(x: 18 + 16.5, y: 18 + 18)
            }
        }
        .background(RoundedRectangle(cornerRadius: 26, style: .continuous).fill(Color.white))
        .shadow(color: Color.ink.opacity(0.06), radius: 14, y: 6)
    }

    private func row(_ step: Int, icon: String, fill: Color, tint: Color, title: String, text: String) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: icon)
                .font(.system(size: 14, weight: .semibold))
                .foregroundStyle(tint)
                .frame(width: 36, height: 36)
                .background(Circle().fill(fill))
                .overlay(Circle().stroke(Color.brandBlue, lineWidth: 1.5))
            VStack(alignment: .leading, spacing: 1) {
                Text(title)
                    .font(.figtree(16, .bold))
                Text(text)
                    .font(.figtree(14))
                    .foregroundStyle(Color.muted)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .opacity(revealed >= step ? 1 : 0)
        .offset(y: revealed >= step ? 0 : 8)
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

    /// "Try 3 days for free," on a pale band, then the price in plain words.
    private var offerLine: AttributedString {
        var free = AttributedString(tr(" Try %@ days for free, ", "\(days)"))
        free.foregroundColor = Color.brandBlue
        free.backgroundColor = Color.blueTint
        let rest: String
        if let main, let monthly = main.monthly {
            rest = tr(" then %@ per month (billed yearly at %@)", monthly, main.price)
        } else if let main {
            rest = tr(" then %@ per year", main.price)
        } else {
            rest = ""
        }
        var tail = AttributedString(rest)
        tail.foregroundColor = Color.ink
        return free + tail
    }

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Button(action: close) {
                    Image(systemName: "xmark")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundStyle(Color.muted.opacity(0.7))
                        .frame(width: 44, height: 44)
                        .contentShape(Rectangle())
                }
                .accessibilityLabel(tr("Close"))
                .opacity(canClose ? 1 : 0)
                .disabled(!canClose)
                Spacer()
            }
            .padding(.leading, 8)

            Spacer(minLength: 8)

            FloatingArt(name: "premium", size: 200)

            VStack(spacing: 14) {
                Text(offerLine)
                    .font(.figtree(24, .medium))
                    .lineSpacing(6)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)

                Button {
                    Haptics.tap()
                    showPlans = true
                } label: {
                    Text(tr("View other plans"))
                        .font(.figtree(16, .semibold))
                        .foregroundStyle(Color.muted)
                        .frame(height: 44)
                }
                .buttonStyle(PressStyle())
            }
            .padding(.horizontal, 28)
            .padding(.top, 24)
            .rise(0.2)

            Spacer(minLength: 12)
            Spacer(minLength: 0)

            HStack(spacing: 6) {
                Image(systemName: "checkmark.shield")
                Text(tr("Secured with App Store"))
            }
            .font(.figtree(14))
            .foregroundStyle(Color.muted)
            .padding(.bottom, 8)

            // The action, on a pale blue band.
            Button {
                if let main { buy(main, paywall: "main") } else { onFinish() }
            } label: {
                VStack(spacing: 2) {
                    Text(tr("Start my free trial")).font(.figtree(18, .bold))
                    Text(tr("2 taps to start, easy to cancel"))
                        .font(.figtree(13))
                        .foregroundStyle(Color.white.opacity(0.85))
                }
                .foregroundStyle(.white)
                .frame(maxWidth: .infinity)
                .frame(height: 66)
                .background(Capsule().fill(Color.brandBlue))
                .contentShape(Capsule())
            }
            .buttonStyle(PressStyle())
            .padding(.horizontal, 16)
            .padding(.top, 14)
            .padding(.bottom, 17)
            .background(RoundedRectangle(cornerRadius: 26, style: .continuous).fill(Color.blueTint))
            .padding(.horizontal, 8)

            HStack(spacing: 0) {
                Link(tr("Terms"), destination: Links.terms).frame(maxWidth: .infinity)
                Link(tr("Privacy Policy"), destination: Links.privacy).frame(maxWidth: .infinity)
                Button(tr("Restore")) { restore() }.frame(maxWidth: .infinity)
            }
            .font(.figtree(13))
            .foregroundStyle(Color.muted)
            .tint(Color.muted)
            .frame(height: 40)
            .padding(.horizontal, 16)
        }
        .padding(.bottom, 4)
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
                               })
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
                .font(.figtree(24, .bold))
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

// MARK: - "Wait…": the lower price, on a ticket

/// A ticket: a rounded rectangle with two notches where the stub tears off.
private struct TicketShape: Shape {
    var notch: CGFloat = 0.72

    func path(in rect: CGRect) -> Path {
        let radius: CGFloat = 11
        let y = rect.minY + rect.height * notch
        return Path(roundedRect: rect, cornerRadius: 22, style: .continuous)
            .subtracting(Path(ellipseIn: CGRect(x: rect.minX - radius, y: y - radius, width: radius * 2, height: radius * 2)))
            .subtracting(Path(ellipseIn: CGRect(x: rect.maxX - radius, y: y - radius, width: radius * 2, height: radius * 2)))
    }
}

private struct DashLine: Shape {
    func path(in rect: CGRect) -> Path {
        var path = Path()
        path.move(to: CGPoint(x: rect.minX, y: rect.midY))
        path.addLine(to: CGPoint(x: rect.maxX, y: rect.midY))
        return path
    }
}

struct ExitOfferSheet: View {
    let offer: PlanQuote
    let base: PlanQuote?
    let busy: Bool
    let onAccept: () -> Void
    let onDecline: () -> Void

    @State private var filled = 0
    @State private var stamped = false

    private var percent: Int { base.map { offer.discount(against: $0) } ?? 0 }
    private var days: Int { offer.trialDays ?? 0 }

    private var title: String {
        let name = UserStore.shared.state.displayName.trimmingCharacters(in: .whitespaces)
        return name.isEmpty ? tr("Wait…") : tr("Wait, %@…", name)
    }

    var body: some View {
        VStack(spacing: 0) {
            VStack(spacing: 16) {
                Mascot(size: 84)
                Bubble {
                    VStack(spacing: 6) {
                        Text(title)
                            .font(.figtree(26, .bold))
                        Text(percent > 0
                             ? tr("Before you go: Bovary at %@%% off, just for you.", "\(percent)")
                             : tr("Before you go: a lower price, just for you."))
                            .font(.figtree(16))
                            .foregroundStyle(Color.muted)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .multilineTextAlignment(.center)
                }
                .padding(.horizontal, 10)
            }
            .padding(.top, 22)
            .rise(0.05)

            Spacer(minLength: 10)

            ticket
                .rise(0.2)

            Spacer(minLength: 10)

            VStack(spacing: 4) {
                PrimaryButton(title: days > 0 ? tr("Claim my %@ free days", "\(days)") : tr("Get my offer"),
                              enabled: !busy, action: onAccept)

                Button {
                    Haptics.tap()
                    onDecline()
                } label: {
                    Text(tr("No thanks"))
                        .font(.figtree(15, .medium))
                        .foregroundStyle(Color.muted)
                        .underline()
                        .frame(height: 44)
                }

                Text(days > 0
                     ? tr("%@ today, then %@ per year after %@ days.", offer.zero, offer.price, "\(days)")
                     : tr("%@ per year. Cancel anytime.", offer.price))
                    .font(.figtree(12))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .padding(.horizontal, 24)
        .padding(.bottom, 12)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color.cream.ignoresSafeArea())
        .foregroundStyle(Color.ink)
        .overlay {
            if busy { ProgressView().controlSize(.large) }
        }
        .onAppear {
            Haptics.page()
            for index in 0...max(0, days) where index > 0 {
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.8 + Double(index) * 0.16) {
                    withAnimation(.easeOut(duration: 0.25)) { filled = index }
                    Haptics.select()
                }
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.0 + Double(days) * 0.16) {
                withAnimation(.spring(response: 0.45, dampingFraction: 0.6)) { stamped = true }
                UIImpactFeedbackGenerator(style: .heavy).impactOccurred()
            }
        }
    }

    private var ticket: some View {
        VStack(spacing: 0) {
            VStack(alignment: .leading, spacing: 12) {
                Text(tr("BOVARY PREMIUM · SPECIAL OFFER"))
                    .font(.figtree(11, .bold))
                    .tracking(2)
                    .foregroundStyle(Color.muted)
                HStack(alignment: .firstTextBaseline, spacing: 10) {
                    Text(tr("%@ / year", offer.price))
                        .font(.figtree(30, .bold))
                        .lineLimit(1)
                        .minimumScaleFactor(0.7)
                    if let base, percent > 0 {
                        Text(base.price)
                            .font(.figtree(17, .medium))
                            .foregroundStyle(Color.muted)
                            .strikethrough()
                    }
                }
                if days > 0 {
                    HStack(spacing: 5) {
                        ForEach(0..<days, id: \.self) { index in
                            RoundedRectangle(cornerRadius: 7)
                                .fill(index < filled ? Color.brandBlue : Color.line)
                                .frame(height: 20)
                        }
                    }
                    Text(tr("%@ days free first", "\(days)"))
                        .font(.figtree(13, .semibold))
                        .foregroundStyle(Color.brandBlue)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 18)
            .padding(.top, 16)
            .padding(.bottom, 14)

            DashLine()
                .stroke(Color.line, style: StrokeStyle(lineWidth: 1.5, dash: [6, 5]))
                .frame(height: 1.5)
                .padding(.horizontal, 18)

            HStack {
                VStack(alignment: .leading, spacing: 1) {
                    Text(tr("Everything in Bovary"))
                        .font(.figtree(15, .bold))
                    Text(tr("Every topic, every game, every word."))
                        .font(.figtree(13))
                        .foregroundStyle(Color.muted)
                }
                Spacer(minLength: 8)
                if percent > 0 {
                    Text(verbatim: "−\(percent)%")
                        .font(.figtree(15, .bold))
                        .lineLimit(1)
                        .fixedSize()
                        .foregroundStyle(Color.lagoon)
                        .padding(.horizontal, 10)
                        .frame(height: 30)
                        .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.lagoon, lineWidth: 2))
                        .rotationEffect(.degrees(-6))
                        .scaleEffect(stamped ? 1 : 1.6)
                        .opacity(stamped ? 1 : 0)
                }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 12)
        }
        .background(TicketShape().fill(Color.white).shadow(color: Color.ink.opacity(0.1), radius: 16, y: 8))
        .overlay(TicketShape().stroke(Color.brandBlue, lineWidth: 1.5))
        .accessibilityElement(children: .combine)
    }
}

// MARK: - Layout

/// Words on centred lines, wrapping like text. Each word keeps its own size,
/// so a word can change weight without the lines reflowing.
struct CenteredWordFlow: Layout {
    var spacing: CGFloat = 6
    var lineSpacing: CGFloat = 2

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
            var x = bounds.minX + (bounds.width - rowWidth) / 2
            for item in row {
                subviews[item.index].place(at: CGPoint(x: x, y: y), proposal: ProposedViewSize(item.size))
                x += item.size.width + spacing
            }
            y += rowHeight + lineSpacing
        }
    }
}
