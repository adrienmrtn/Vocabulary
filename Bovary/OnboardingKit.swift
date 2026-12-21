import SwiftUI

// The pieces every onboarding page is built from: the same margins, the same
// place for the button, and Bovary speaking from the top of the page.

/// The measures shared by all the pages, so nothing shifts from one to the next.
enum OnboardingLayout {
    static let side: CGFloat = 24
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
                .shadow(color: Color.blueDark.opacity(0.10), radius: 18, y: 8)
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
        VStack(spacing: 2) {
            if let art {
                FloatingArt(name: art, size: OnboardingLayout.art)
            } else {
                Mascot(size: mascot)
            }
            // Bovary speaks in a white bubble under her, as in Artura.
            Bubble {
                VStack(spacing: 6) {
                    Text(title)
                        .font(.slab(23))
                        .foregroundStyle(Color.ink)
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                    if let subtitle {
                        Text(subtitle)
                            .font(.figtree(15))
                            .foregroundStyle(Color.muted)
                            .multilineTextAlignment(.center)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
            }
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
                    TagPill(text: accent)
                }
                Text(title)
                    .font(.slab(30))
                    .foregroundStyle(Color.ink)
                    .lineSpacing(1)
                    .fixedSize(horizontal: false, vertical: true)
                if let subtitle {
                    Text(subtitle)
                        .font(.figtree(16))
                        .foregroundStyle(Color.muted)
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

/// A few words in a yellow pill: what used to be handwritten.
struct TagPill: View {
    /// Already translated.
    let text: String
    var fill: Color = .sunYellow
    var ink: Color = .ink

    var body: some View {
        Text(text)
            .font(.figtree(13, .semibold))
            .foregroundStyle(ink)
            .padding(.horizontal, 10)
            .padding(.vertical, 4)
            .background(Capsule().fill(fill))
            .fixedSize(horizontal: false, vertical: true)
    }
}

/// The accent of a page. It was handwritten; it is now a yellow pill, so the
/// size and colour it is given no longer count.
struct HandText: View {
    let text: String
    var size: CGFloat = 30
    var color: Color = .brandBlue

    var body: some View {
        TagPill(text: text)
    }
}

/// A page where Bovary only talks: Bovary, and under her a bubble with a
/// yellow pill, the title and a quieter line.
struct MessagePage: View {
    var pose: String = "zen"
    /// Already translated.
    let accent: String
    let title: String
    let subtitle: String
    let cta: String
    let next: () -> Void

    var body: some View {
        OnboardingPage(centered: true, cta: cta, next: next) {
            VStack(spacing: 0) {
                Mascot(size: 150, pose: pose)
                Bubble {
                    VStack(spacing: 8) {
                        TagPill(text: accent)
                        Text(title)
                            .font(.slab(24))
                            .multilineTextAlignment(.center)
                            .fixedSize(horizontal: false, vertical: true)
                        Text(subtitle)
                            .font(.figtree(16))
                            .foregroundStyle(Color.muted)
                            .multilineTextAlignment(.center)
                            .lineSpacing(3)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .padding(.vertical, 6)
                }
                .rise(0.1)
            }
            .frame(maxWidth: .infinity)
            .padding(.bottom, 40)
        }
    }
}

/// A page that tells one thing with a picture: the grainy illustration in a
/// rounded frame, a yellow pill, the title and a quieter line.
struct StoryPage: View {
    let art: String
    /// Already translated.
    var tag: String? = nil
    let title: String
    var subtitle: String? = nil
    var cta: String = "Continue"
    let next: () -> Void

    var body: some View {
        OnboardingPage(cta: cta, next: next) {
            VStack(spacing: 12) {
                FillImage(name: art)
                    .frame(maxWidth: .infinity)
                    .frame(height: 320)
                    .clipShape(RoundedRectangle(cornerRadius: 28, style: .continuous))
                    .accessibilityHidden(true)
                    .padding(.bottom, 8)
                if let tag {
                    TagPill(text: tag)
                }
                Text(title)
                    .font(.slab(30))
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .rise(0.08)
                if let subtitle {
                    Text(subtitle)
                        .font(.figtree(17))
                        .foregroundStyle(Color.muted)
                        .multilineTextAlignment(.center)
                        .lineSpacing(3)
                        .fixedSize(horizontal: false, vertical: true)
                        .rise(0.12)
                }
            }
            .frame(maxWidth: .infinity)
        }
    }
}

/// The curve under a picture that runs edge to edge at the top of a page.
struct ArcBottom: Shape {
    /// How far the curve rises in the middle.
    var rise: CGFloat = 44

    func path(in rect: CGRect) -> Path {
        var path = Path()
        path.move(to: CGPoint(x: rect.minX, y: rect.minY))
        path.addLine(to: CGPoint(x: rect.maxX, y: rect.minY))
        path.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY - 10))
        path.addQuadCurve(to: CGPoint(x: rect.minX, y: rect.maxY),
                          control: CGPoint(x: rect.midX, y: rect.maxY - rise * 1.6))
        path.closeSubpath()
        return path
    }
}

/// The small capitals that name a card: "WORD OF THE DAY".
struct CardLabel: View {
    let text: String

    var body: some View {
        Text(tr(text).uppercased(with: Translations.locale))
            .font(.system(size: 12, weight: .bold))
            .scriptTracking(1.6)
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
    /// A quieter way out under the button ("Don't enable"), a translation key.
    var secondary: String? = nil
    var secondaryAction: (() -> Void)? = nil
    let action: () -> Void

    var body: some View {
        VStack(spacing: 8) {
            PrimaryButton(title: cta, enabled: enabled, haptic: false, action: action)
            if let secondary, let secondaryAction {
                Button {
                    Haptics.tap()
                    secondaryAction()
                } label: {
                    Text(tr(secondary))
                        .font(.figtree(16, .semibold))
                        .foregroundStyle(Color.muted)
                        .frame(maxWidth: .infinity)
                        .frame(height: 40)
                        .contentShape(Rectangle())
                }
                .buttonStyle(PressStyle())
            }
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
    /// The top of the content runs up behind the progress bar (a sky, a picture).
    var bleed: Bool = false
    let cta: String
    var enabled: Bool = true
    var footnote: String? = nil
    /// A quieter way out under the button, a translation key, and what it does.
    var secondary: String? = nil
    var secondaryAction: (() -> Void)? = nil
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
                .scrollClipDisabled(bleed)
            }
            OnboardingFooter(cta: cta, enabled: enabled, footnote: footnote, secondary: secondary,
                             secondaryAction: secondaryAction, action: next)
                .background(Color.white)
        }
    }
}

/// The bar that fills as the onboarding moves on.
struct OnboardingProgress: View {
    /// From 0 to 1.
    let fraction: Double
    /// On a black page: a white bar on a faint track.
    var dark: Bool = false

    var body: some View {
        GeometryReader { proxy in
            ZStack(alignment: .leading) {
                Capsule().fill(dark ? Color.white.opacity(0.2) : Color.line)
                Capsule()
                    .fill(dark ? Color.white : Color.brandBlue)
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
