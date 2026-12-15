import SwiftUI

// The pieces shared by every offer since 1.0.2: a white page with one
// sentence in the middle, a teal button with a hard shadow, and a footer
// with the legal links. The lower price comes on a sheet, with Bovary
// holding an open gift.

/// The big teal button, sitting on its own darker shadow, that sinks when pressed.
struct ChunkyButton: View {
    let title: String
    var fill: Color = .brandBlue
    var shadow: Color = .deepTeal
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

/// A line with a mint check disc, for the list of what Premium opens.
struct OfferCheck: View {
    let text: String

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: "checkmark")
                .font(.system(size: 13, weight: .heavy))
                .foregroundStyle(Color.deepTeal)
                .frame(width: 28, height: 28)
                .background(Circle().fill(Color.blueTint))
            Text(text)
                .font(.figtree(17))
                .foregroundStyle(Color.ink)
                .fixedSize(horizontal: false, vertical: true)
        }
    }
}

/// The lower price: Bovary with an open gift, the discount, what it opens,
/// then "Only ~~19,99 €~~ 14,99 €/year" and the button.
struct WelcomeDiscount<Last: View>: View {
    let price: String
    let regular: String?
    let monthly: String?
    let percent: Int
    var periodName: String = tr("year")
    var busy: Bool = false
    /// The way out can stay hidden for a few seconds.
    var canClose: Bool = true
    let onAccept: () -> Void
    let onClose: () -> Void
    let restore: () -> Void
    @ViewBuilder let last: () -> Last

    private var title: String {
        percent > 0 ? tr("Welcome discount: -%@%%!", "\(percent)") : tr("Welcome discount!")
    }

    private var priceLine: Text {
        let only = Text(tr("Only") + " ")
        let paid = Text(tr("%@/%@", price, periodName)).bold()
        if let regular, percent > 0 {
            return only + Text(regular).strikethrough().foregroundColor(Color.muted) + Text(" ") + paid
        }
        return only + paid
    }

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                OfferCloseButton(visible: canClose, action: onClose)
                Spacer()
            }
            .padding(.top, 8)

            ScrollView {
                VStack(spacing: 0) {
                    Image("mascot_gift2")
                        .resizable()
                        .scaledToFit()
                        .frame(width: 190, height: 183)
                        .modifier(Pop(delay: 0.1))
                        .accessibilityHidden(true)
                    Text(title)
                        .font(.slab(29, .heavy))
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.top, 14)
                    VStack(alignment: .leading, spacing: 12) {
                        OfferCheck(text: tr("Unlimited access to everything"))
                        OfferCheck(text: tr("Reminders to help you learn"))
                        if let monthly {
                            OfferCheck(text: tr("Only %@/month, billed annually", monthly))
                        }
                    }
                    .padding(.top, 20)
                    .rise(0.2)
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 8)
            }
            .scrollBounceBehavior(.basedOnSize)
            .scrollIndicators(.hidden)
            .frame(maxHeight: .infinity)

            priceLine
                .font(.figtree(17))
                .foregroundColor(Color.ink)
                .multilineTextAlignment(.center)
                .padding(.bottom, 12)
            ChunkyButton(title: tr("Continue"), enabled: !busy, action: onAccept)
            OfferFooter(restore: restore, last: last)
        }
        .padding(.horizontal, 20)
        .padding(.bottom, 8)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color.white.ignoresSafeArea())
        .foregroundStyle(Color.ink)
        .overlay {
            if busy { ProgressView().controlSize(.large) }
        }
    }
}
