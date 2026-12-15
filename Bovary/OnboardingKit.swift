import SwiftUI

// The pieces every onboarding page is built from: the same margins, the same
// place for the button, and Bovary speaking from the top of the page.

/// The measures shared by all the pages, so nothing shifts from one to the next.
enum OnboardingLayout {
    static let side: CGFloat = 20
    static let top: CGFloat = 14
    static let bottom: CGFloat = 12
    /// The space kept under the scrolling part, above the button.
    static let gap: CGFloat = 20
    /// The illustration that stands in for Bovary on some questions.
    static let art: CGFloat = 112
}

/// Bovary herself: the app's icon. It pops in, then floats gently.
struct Mascot: View {
    var size: CGFloat = 72
    /// Which drawing of Bovary: "cheer", "zen", "explore", "peek", "gift".
    var pose: String = "cheer"

    @State private var shown = false
    @State private var lifted = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        Image("mascot_\(pose)")
            .resizable()
            .scaledToFit()
            .frame(width: size * 1.25, height: size * 1.25)
            .rotationEffect(.degrees(lifted ? 2 : -2))
            .offset(y: lifted ? -3 : 3)
            .scaleEffect(shown ? 1 : 0.6)
            .opacity(shown ? 1 : 0)
            .onAppear {
                withAnimation(.spring(response: 0.5, dampingFraction: 0.6)) {
                    shown = true
                }
                guard !reduceMotion else { return }
                withAnimation(.easeInOut(duration: 2.4).repeatForever(autoreverses: true)) {
                    lifted = true
                }
            }
            .accessibilityHidden(true)
    }
}

/// The little point that ties a bubble to whoever is speaking above it.
private struct BubbleTip: Shape {
    func path(in rect: CGRect) -> Path {
        var path = Path()
        path.move(to: CGPoint(x: rect.minX, y: rect.maxY))
        path.addLine(to: CGPoint(x: rect.midX, y: rect.minY))
        path.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY))
        path.closeSubpath()
        return path
    }
}

/// A white speech bubble with a soft shadow, pointing up at the mascot.
struct Bubble<Content: View>: View {
    var pointer: Bool = true
    @ViewBuilder let content: () -> Content

    var body: some View {
        content()
            .padding(.horizontal, 20)
            .padding(.vertical, 18)
            .frame(maxWidth: .infinity)
            .background(
                ZStack(alignment: .top) {
                    RoundedRectangle(cornerRadius: 26, style: .continuous).fill(Color.white)
                    if pointer {
                        BubbleTip()
                            .fill(Color.white)
                            .frame(width: 24, height: 12)
                            .offset(y: -11)
                    }
                }
                .compositingGroup()
                .shadow(color: Color.ink.opacity(0.09), radius: 14, y: 8)
            )
    }
}

/// Bovary and what she says: a title in serif, and a quieter line under it.
/// Both texts are given already translated.
struct Speech: View {
    let title: String
    var subtitle: String? = nil
    var mascot: CGFloat = 72
    /// An illustration drawn in Bovary's place, for the pages about books and words.
    var art: String? = nil

    var body: some View {
        VStack(spacing: 16) {
            if let art {
                FloatingArt(name: art, size: OnboardingLayout.art)
            } else {
                Mascot(size: mascot)
            }
            // Since 1.0.2 Bovary speaks without a bubble: a title in Roboto Slab
            // under her, and a quieter line.
            VStack(spacing: 8) {
                Text(title)
                    .font(.slab(26))
                    .foregroundStyle(Color.ink)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                if let subtitle {
                    Text(subtitle)
                        .font(.figtree(16))
                        .foregroundStyle(Color.muted)
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .padding(.horizontal, 6)
            .rise(0.08)
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isHeader)
    }
}

/// The heading of a question page: a large title on the leading side and a
/// quieter line under it. Since 1.0.2 a handwritten word can sit above the
/// title, and Bovary can peek in from the trailing side.
struct PageHeader: View {
    let title: String
    var subtitle: String? = nil
    var art: String? = nil
    /// A few handwritten words above the title, already translated.
    var accent: String? = nil
    /// Bovary peeks in, on the trailing side of the title.
    var peek: Bool = false

    var body: some View {
        HStack(alignment: .top, spacing: 8) {
            VStack(alignment: .leading, spacing: 8) {
                if let art {
                    FloatingArt(name: art, size: 88)
                        .padding(.bottom, 4)
                }
                if let accent {
                    Text(accent)
                        .font(.hand(30))
                        .foregroundStyle(Color.brandBlue)
                        .padding(.bottom, -4)
                }
                Text(title)
                    .font(.slab(27))
                    .foregroundStyle(Color.ink)
                    .lineSpacing(2)
                    .fixedSize(horizontal: false, vertical: true)
                if let subtitle {
                    Text(subtitle)
                        .font(.figtree(16))
                        .foregroundStyle(Color(hex: 0x4A5257))
                        .lineSpacing(3)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            if peek {
                Mascot(size: 72, pose: "peek")
                    .padding(.top, -6)
            }
        }
        .multilineTextAlignment(.leading)
        .rise(0.05)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isHeader)
    }
}

/// Bovary in a round disc, mint unless told otherwise.
struct MascotDisc: View {
    var pose: String = "cheer"
    var size: CGFloat = 230
    var fill: Color = .blueTint

    var body: some View {
        ZStack {
            Circle().fill(fill)
            Mascot(size: size * 0.9 / 1.25, pose: pose)
        }
        .frame(width: size, height: size)
        .accessibilityHidden(true)
    }
}

/// A handwritten line, in Caveat Brush.
struct HandText: View {
    let text: String
    var size: CGFloat = 30
    var color: Color = .brandBlue

    var body: some View {
        Text(text)
            .font(.hand(size))
            .foregroundStyle(color)
            .fixedSize(horizontal: false, vertical: true)
    }
}

/// A page where Bovary only talks: her name on top, Bovary in a mint disc, a
/// handwritten word, then the title and a quieter line.
struct MessagePage: View {
    var pose: String = "zen"
    /// Already translated.
    let accent: String
    let title: String
    let subtitle: String
    let cta: String
    let next: () -> Void

    var body: some View {
        OnboardingPage(cta: cta, next: next) {
            VStack(spacing: 0) {
                Text(verbatim: "Bovary")
                    .font(.slab(24))
                MascotDisc(pose: pose, size: 230)
                    .padding(.top, 40)
                HandText(text: accent, size: 50)
                    .multilineTextAlignment(.center)
                    .padding(.top, 30)
                    .rise(0.1)
                Text(title)
                    .font(.slab(24))
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 6)
                    .rise(0.15)
                Text(subtitle)
                    .font(.figtree(16))
                    .foregroundStyle(Color(hex: 0x4A5257))
                    .multilineTextAlignment(.center)
                    .lineSpacing(3)
                    .fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: 300)
                    .padding(.top, 12)
                    .rise(0.2)
            }
            .frame(maxWidth: .infinity)
        }
    }
}

/// The small capitals that name a card: "WORD OF THE DAY".
struct CardLabel: View {
    let text: String

    var body: some View {
        Text(tr(text).uppercased())
            .font(.system(size: 12, weight: .bold))
            .tracking(1.6)
            .foregroundStyle(Color.brandBlue)
    }
}

/// The main button of a page, always at the same place, with an optional
/// reassuring line under it.
struct OnboardingFooter: View {
    let cta: String
    var enabled: Bool = true
    /// Already translated.
    var footnote: String? = nil
    let action: () -> Void

    var body: some View {
        VStack(spacing: 8) {
            PrimaryButton(title: cta, enabled: enabled, haptic: false, action: action)
            if let footnote {
                Text(footnote)
                    .font(.figtree(13))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .padding(.horizontal, OnboardingLayout.side)
        .padding(.top, 8)
        .padding(.bottom, OnboardingLayout.bottom)
    }
}

/// The frame of a page: Bovary and her line on top, the content under it, the
/// button pinned at the bottom. The content scrolls only when it does not fit.
/// With `centered`, a short page sits in the middle of the space it has.
struct OnboardingPage<Content: View>: View {
    /// Already translated. With no title, the content draws its own top.
    var title: String? = nil
    var subtitle: String? = nil
    var mascot: CGFloat = 72
    /// An illustration drawn in Bovary's place above the title.
    var art: String? = nil
    /// Handwritten words above the title, and Bovary peeking in (PageHeader).
    var accent: String? = nil
    var peek: Bool = false
    var centered: Bool = false
    /// Bovary says the title, in a bubble under her. Otherwise the title is
    /// a plain heading on the leading side, as on the question pages.
    var spoken: Bool = false
    let cta: String
    var enabled: Bool = true
    var footnote: String? = nil
    let next: () -> Void
    @ViewBuilder let content: () -> Content

    var body: some View {
        VStack(spacing: 0) {
            GeometryReader { proxy in
                ScrollView {
                    VStack(spacing: 22) {
                        if let title {
                            if spoken {
                                Speech(title: title, subtitle: subtitle, mascot: mascot, art: art)
                            } else {
                                PageHeader(title: title, subtitle: subtitle, art: art, accent: accent, peek: peek)
                            }
                        }
                        content()
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.horizontal, OnboardingLayout.side)
                    .padding(.top, OnboardingLayout.top)
                    .padding(.bottom, OnboardingLayout.gap)
                    .frame(minHeight: centered ? proxy.size.height : nil)
                }
                .scrollBounceBehavior(.basedOnSize)
                .scrollIndicators(.hidden)
                .scrollDismissesKeyboard(.interactively)
            }
            OnboardingFooter(cta: cta, enabled: enabled, footnote: footnote, action: next)
        }
    }
}

/// The bar that fills as the onboarding moves on.
struct OnboardingProgress: View {
    /// From 0 to 1.
    let fraction: Double

    var body: some View {
        GeometryReader { proxy in
            ZStack(alignment: .leading) {
                Capsule().fill(Color.line)
                Capsule()
                    .fill(Color.brandBlue)
                    .frame(width: max(6, proxy.size.width * min(max(fraction, 0), 1)))
            }
        }
        .frame(height: 8)
        .accessibilityElement()
        .accessibilityLabel(tr("Progress"))
        .accessibilityValue("\(Int(fraction * 100)) %")
    }
}

/// The dots under a set of cards: the current one is a longer dash.
struct PageDots: View {
    let count: Int
    let index: Int

    var body: some View {
        HStack(spacing: 6) {
            ForEach(0..<count, id: \.self) { dot in
                Capsule()
                    .fill(dot == index ? Color.brandBlue : Color.line)
                    .frame(width: dot == index ? 22 : 7, height: 7)
            }
        }
        .animation(.spring(response: 0.35, dampingFraction: 0.8), value: index)
        .accessibilityHidden(true)
    }
}
