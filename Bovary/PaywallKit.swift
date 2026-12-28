import SwiftUI

// The pieces shared by every offer since 1.0.2: a white page with one
// sentence in the middle, a teal button with a hard shadow, and a footer
// with the legal links. The lower price comes on a sheet, with Bovary
// holding an open gift.

/// The big teal button, sitting on its own darker shadow, that sinks when pressed.
struct ChunkyButton: View {
    let title: String
    var fill: Color = .brandBlue
    var shadow: Color = .blueDark
    var text: Color = .white
    var enabled: Bool = true
    let action: () -> Void

    var body: some View {
        Button {
            Haptics.tap()
            action()
        } label: {
            Text(title)
        }
        .buttonStyle(ChunkyStyle(fill: fill, shadow: shadow, text: text))
        .opacity(enabled ? 1 : 0.45)
        .disabled(!enabled)
        .accessibilityLabel(title)
    }
}

struct ChunkyStyle: ButtonStyle {
    let fill: Color
    let shadow: Color
    let text: Color

    func makeBody(configuration: Configuration) -> some View {
        let down = configuration.isPressed
        return ZStack {
            Capsule().fill(shadow).offset(y: 5)
            Capsule().fill(fill).offset(y: down ? 4 : 0)
            configuration.label
                .font(.figtree(19, .bold))
                .foregroundStyle(text)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
                .padding(.horizontal, 18)
                .offset(y: down ? 4 : 0)
        }
        .frame(maxWidth: .infinity)
        .frame(height: 58)
        .padding(.bottom, 5)
        .contentShape(Capsule())
        .animation(.easeOut(duration: 0.08), value: down)
    }
}

/// "Secured by the App Store", with its shield, above the button of an offer.
struct SecuredLine: View {
    var body: some View {
        HStack(spacing: 6) {
            Image(systemName: "checkmark.shield")
                .font(.system(size: 14, weight: .medium))
            Text(tr("Secured by the App Store"))
                .font(.figtree(14))
        }
        .foregroundStyle(Color.muted)
        .frame(maxWidth: .infinity)
        .padding(.bottom, 10)
        .accessibilityElement(children: .combine)
    }
}

/// The mist band the button of an offer sits on.
struct OfferBand: ViewModifier {
    func body(content: Content) -> some View {
        content
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
            .background(RoundedRectangle(cornerRadius: 24, style: .continuous).fill(Color.bMint))
            .padding(.horizontal, -12)
    }
}

/// The round close button, top left.
struct OfferCloseButton: View {
    var visible: Bool = true
    let action: () -> Void

    var body: some View {
        Button {
            Haptics.tap()
            action()
        } label: {
            Image(systemName: "xmark")
                .font(.system(size: 19, weight: .semibold))
                .foregroundStyle(Color.muted)
                .frame(width: 44, height: 44)
                .contentShape(Rectangle())
        }
        .accessibilityLabel(tr("Close"))
        .opacity(visible ? 1 : 0)
        .disabled(!visible)
    }
}

/// "Restore · Terms & Conditions · Privacy Policy" (or a last link of the page's own).
struct OfferFooter<Last: View>: View {
    let restore: () -> Void
    @ViewBuilder let last: () -> Last

    var body: some View {
        HStack {
            Button(tr("Restore"), action: restore)
            Spacer(minLength: 6)
            Link(tr("Terms & Conditions"), destination: Links.terms)
            Spacer(minLength: 6)
            last()
        }
        .font(.figtree(13))
        .foregroundStyle(Color.muted)
        .tint(Color.muted)
        .lineLimit(1)
        .minimumScaleFactor(0.8)
        .frame(height: 40)
        .padding(.horizontal, 6)
        .padding(.top, 10)
    }
}

extension OfferFooter where Last == Link<Text> {
    init(restore: @escaping () -> Void) {
        self.restore = restore
        self.last = { Link(tr("Privacy Policy"), destination: Links.privacy) }
    }
}

/// The one sentence of the offer: "Try 3 days for free, then 19,99 € per year
/// (1,67 €/mo)", the free days on a mint band. Without a trial: the price alone.
struct OfferHeadline: View {
    let days: Int?
    let price: String
    let monthly: String?
    var periodName: String = tr("year")
    var size: CGFloat = 31

    private var line: AttributedString {
        // The amount and its currency stay on one line.
        let price = price.replacingOccurrences(of: " ", with: "\u{00A0}")
        let monthly = monthly?.replacingOccurrences(of: " ", with: "\u{00A0}")
        var rest: String
        if let monthly {
            rest = tr(" then %@ per year (%@/mo)", price, monthly)
        } else {
            rest = tr(" then %@ per %@", price, periodName)
        }
        // No line break right after the slash of "1,67 €/mo".
        rest = rest.replacingOccurrences(of: "/", with: "/\u{2060}")
        guard let days else {
            let plain = monthly.map { tr("%@ per year (%@/mo)", price, $0) } ?? tr("%@ per %@", price, periodName)
            return AttributedString(plain.replacingOccurrences(of: "/", with: "/\u{2060}"))
        }
        var free = AttributedString(tr(" Try %@ days for free, ", "\(days)"))
        free.backgroundColor = Color.blueTint
        free.foregroundColor = Color.deepTeal
        return free + AttributedString(rest)
    }

    var body: some View {
        VStack(spacing: 14) {
            if days == nil {
                Text(tr("Unlock all of Bovary"))
                    .font(.slab(size, .heavy))
            }
            Text(line)
                .font(days == nil ? .slab(size * 0.72, .bold) : .slab(size, .heavy))
                .foregroundStyle(days == nil ? Color.muted : Color.ink)
        }
        .foregroundStyle(Color.ink)
        .lineSpacing(size * 0.32)
        .multilineTextAlignment(.center)
        .fixedSize(horizontal: false, vertical: true)
        .minimumScaleFactor(0.7)
    }
}

/// The same sentence, smaller, between a list that scrolls and the button: always
/// whole on screen, whatever the phone, the language and the text size.
struct PinnedOffer: View {
    let days: Int?
    let price: String
    let monthly: String?
    var periodName: String = tr("year")

    var body: some View {
        OfferHeadline(days: days, price: price, monthly: monthly, periodName: periodName, size: 21)
            .dynamicTypeSize(...DynamicTypeSize.xLarge)
            .frame(maxWidth: .infinity)
            .padding(.horizontal, 4)
            .padding(.top, 10)
            .padding(.bottom, 4)
    }
}

/// What Premium opens, on one white card: a drawing of the kit on a mist
/// tile, the name and a line, a check. Each row rises after the one before.
struct PremiumFeatures: View {
    typealias Feature = (art: String, title: String, detail: String)

    static let all: [Feature] = [
        ("obj_bubble", "Speeches", "The great speeches, read and explained"),
        ("obj_quill", "Quotes", "Famous quotations, and what they really mean"),
        ("obj_lorgnette", "Expressions", "Where the sayings you use come from"),
        ("obj_book", "Words", "Rare, precise words, a new one every day"),
        ("obj_trophy", "Games and duels", "Quizzes, practice and duels with friends"),
        ("obj_letter", "Widgets", "Your word of the day on your Home and Lock Screen")
    ]

    var items: [Feature] = PremiumFeatures.all
    var stagger: Double = 0.1

    var body: some View {
        VStack(spacing: 0) {
            ForEach(items.indices, id: \.self) { index in
                HStack(spacing: 14) {
                    FitImage(name: items[index].art)
                        .frame(width: 34, height: 34)
                        .frame(width: 48, height: 48)
                        .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(Color.bMint))
                    VStack(alignment: .leading, spacing: 2) {
                        Text(tr(items[index].title))
                            .font(.figtree(16, .bold))
                            .foregroundStyle(Color.ink)
                        Text(tr(items[index].detail))
                            .font(.figtree(14))
                            .foregroundStyle(Color.muted)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    Spacer(minLength: 0)
                    Image(systemName: "checkmark.circle.fill")
                        .font(.system(size: 20))
                        .foregroundStyle(Color.brandBlue)
                }
                .padding(.vertical, 9)
                .accessibilityElement(children: .combine)
                .rise(stagger + Double(index) * 0.06)
                if index < items.count - 1 {
                    Rectangle()
                        .fill(Color.line)
                        .frame(height: 1)
                        .padding(.leading, 62)
                }
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 6)
        .background(RoundedRectangle(cornerRadius: 22, style: .continuous).fill(Color.white))
        .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(Color.line, lineWidth: 1.5))
    }
}

/// The lower price, as a gift ticket on mint: Bovary in her open box above a
/// ticket that says "-25 %", then, past the perforation, "~~19,99 €~~
/// 14,99 €/year", the price per month and how long the offer lasts.
struct WelcomeDiscount<Last: View>: View {
    let price: String
    let regular: String?
    let monthly: String?
    let percent: Int
    var periodName: String = tr("year")
    /// Free days that come with the lower price: the ticket becomes a coupon
    /// ("7 days free + -25 %"). Nil keeps the plain lower price.
    var trialDays: Int? = nil
    var busy: Bool = false
    /// The way out can stay hidden for a few seconds.
    var canClose: Bool = true
    let onAccept: () -> Void
    let onClose: () -> Void
    let restore: () -> Void
    @ViewBuilder let last: () -> Last

    /// "-25 %"; the price itself when there is nothing to compare it with.
    private var headline: String {
        percent > 0 ? tr("-%@%%", "\(percent)") : tr("%@/%@", price, periodName)
    }

    private var plan: String {
        periodName == tr("year") ? tr("on the yearly plan") : tr("on your subscription")
    }

    private var priceLine: Text {
        let paid = Text(price).font(.slab(26, .heavy)) + Text("/" + periodName).font(.figtree(17, .bold))
        guard let regular else { return paid }
        return Text(regular).font(.figtree(17)).strikethrough().foregroundColor(Color.muted) + Text(" ") + paid
    }

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                OfferCloseButton(visible: canClose, action: onClose)
                Spacer()
            }
            .padding(.top, 8)

            // The price on the ticket stays in sight: Bovary gets smaller on a short
            // screen, and where the ticket still has to scroll, the price is said again
            // above the button.
            ViewThatFits(in: .vertical) {
                gift(size: 200)
                gift(size: 140)
                gift(size: 96)
                VStack(spacing: 10) {
                    ScrollView { gift(size: 96) }
                        .scrollBounceBehavior(.basedOnSize)
                        .scrollIndicators(.hidden)
                    pinnedPrice
                }
            }
            .frame(maxHeight: .infinity)

            ChunkyButton(title: trialDays.map { tr("Start my %@ free days", "\($0)") } ?? tr("Use my gift"), fill: .deepTeal, shadow: Color(hex: 0x0A3436),
                         enabled: !busy, action: onAccept)
            OfferFooter(restore: restore, last: last)
        }
        .padding(.horizontal, 20)
        .padding(.bottom, 8)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color.bMint.ignoresSafeArea())
        .wideMargins()
        .foregroundStyle(Color.ink)
        .overlay {
            if busy { ProgressView().controlSize(.large) }
        }
    }

    /// Bovary in her open box over the ticket.
    private func gift(size: CGFloat) -> some View {
        VStack(spacing: -size * 0.13) {
            Image("mascot_gift")
                .resizable()
                .scaledToFit()
                .frame(width: size, height: size)
                .modifier(Pop(delay: 0.1))
                .accessibilityHidden(true)
            ticket
                .rise(0.2)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 8)
    }

    private var pinnedPrice: some View {
        Group {
            if let trialDays {
                Text(tr("%@ days free, then %@/%@", "\(trialDays)", price, periodName))
                    .font(.figtree(17, .bold))
            } else {
                priceLine
            }
        }
        .multilineTextAlignment(.center)
        .fixedSize(horizontal: false, vertical: true)
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
        .frame(maxWidth: .infinity)
        .padding(.bottom, 12)
    }

    private var ticket: some View {
        VStack(spacing: 0) {
            VStack(spacing: 4) {
                Text(trialDays == nil ? tr("Your welcome gift") : tr("Coupon unlocked!"))
                    .font(.hand(24))
                    .foregroundStyle(Color(hex: 0x187C72))
                Text(headline)
                    .font(.slab(percent > 0 ? 72 : 40, .heavy))
                    .foregroundStyle(Color.deepTeal)
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
                if let trialDays {
                    TrialBadge(days: trialDays)
                }
                Text(plan)
                    .font(.figtree(16, .semibold))
            }
            .padding(.top, 34)
            .padding(.horizontal, 20)
            .padding(.bottom, 20)

            TicketPerforation()

            VStack(spacing: 6) {
                if let trialDays {
                    Text(tr("%@ days free, then %@/%@", "\(trialDays)", price, periodName))
                        .font(.figtree(15, .semibold))
                }
                if percent > 0 { priceLine }
                if let monthly {
                    Text(tr("That's %@ per month", monthly))
                        .font(.figtree(14))
                        .foregroundStyle(Color.muted)
                }
                Text(tr("Valid for 24 hours, one time only."))
                    .font(.figtree(14))
                    .foregroundStyle(Color.muted)
            }
            .padding(.top, 14)
            .padding(.horizontal, 20)
            .padding(.bottom, 22)
        }
        .multilineTextAlignment(.center)
        .fixedSize(horizontal: false, vertical: true)
        .frame(maxWidth: .infinity)
        .background(
            RoundedRectangle(cornerRadius: 22)
                .fill(Color.white)
                .shadow(color: Color.deepTeal.opacity(0.12), radius: 12, y: 10)
        )
    }
}

/// "+ 7 days free" on the coupon, a mint capsule under the reduction.
private struct TrialBadge: View {
    let days: Int

    var body: some View {
        Label(tr("+ %@ days free", "\(days)"), systemImage: "gift.fill")
            .font(.figtree(16, .bold))
            .foregroundStyle(.white)
            .padding(.horizontal, 14)
            .frame(height: 34)
            .background(Capsule().fill(Color.deepTeal))
            .padding(.vertical, 4)
    }
}

/// The dashed line across the ticket, with a half circle bitten out of each side.
private struct TicketPerforation: View {
    private struct Dash: Shape {
        func path(in rect: CGRect) -> Path {
            var path = Path()
            path.move(to: CGPoint(x: rect.minX, y: rect.midY))
            path.addLine(to: CGPoint(x: rect.maxX, y: rect.midY))
            return path
        }
    }

    var body: some View {
        ZStack {
            Dash()
                .stroke(Color(hex: 0xB9DDD8), style: StrokeStyle(lineWidth: 2, dash: [6, 5]))
                .frame(height: 2)
                .padding(.horizontal, 22)
            HStack {
                Circle().fill(Color.bMint).frame(width: 24, height: 24)
                Spacer()
                Circle().fill(Color.bMint).frame(width: 24, height: 24)
            }
            .padding(.horizontal, -12)
        }
        .frame(height: 24)
        .accessibilityHidden(true)
    }
}
