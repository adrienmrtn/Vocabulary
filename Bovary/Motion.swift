import SwiftUI

// MARK: - Entrances

/// Fades a view in while it rises a little. Use increasing delays to stagger a list.
struct Rise: ViewModifier {
    let delay: Double
    @State private var shown = false

    func body(content: Content) -> some View {
        content
            .opacity(shown ? 1 : 0)
            .offset(y: shown ? 0 : 16)
            .onAppear {
                withAnimation(.spring(response: 0.5, dampingFraction: 0.82).delay(delay)) {
                    shown = true
                }
            }
    }
}

/// Pops a view in with a small overshoot.
struct Pop: ViewModifier {
    let delay: Double
    @State private var shown = false

    func body(content: Content) -> some View {
        content
            .scaleEffect(shown ? 1 : 0.2)
            .opacity(shown ? 1 : 0)
            .onAppear {
                withAnimation(.spring(response: 0.45, dampingFraction: 0.55).delay(delay)) {
                    shown = true
                }
            }
    }
}

extension View {
    func rise(_ delay: Double = 0) -> some View {
        modifier(Rise(delay: delay))
    }

    /// Shows or hides a block in place, so the layout does not jump when it
    /// arrives. Change `shown` inside `withAnimation` to animate it.
    func reveal(_ shown: Bool) -> some View {
        self
            .opacity(shown ? 1 : 0)
            .offset(y: shown ? 0 : 18)
            .scaleEffect(shown ? 1 : 0.96)
            .accessibilityHidden(!shown)
    }
}

/// The line that ends a page that plays itself. It pulses once it is shown.
struct TapToContinue: View {
    let shown: Bool
    let action: () -> Void
    @State private var pulse = false

    var body: some View {
        Button(action: action) {
            Text(tr("Tap to continue"))
                .font(.system(size: 16, weight: .semibold))
                .foregroundStyle(Color.muted)
                .frame(maxWidth: .infinity)
                .frame(height: 58)
        }
        .opacity(shown ? (pulse ? 1 : 0.45) : 0)
        .disabled(!shown)
        .onChange(of: shown) { _, now in
            // Start again from still: the line can be shown more than once on a page.
            guard now else {
                pulse = false
                return
            }
            withAnimation(.easeInOut(duration: 0.9).repeatForever(autoreverses: true)) {
                pulse = true
            }
        }
    }
}

/// An illustration that pops in, then floats gently for as long as it is on screen.
struct FloatingArt: View {
    let name: String
    let size: CGFloat

    @State private var shown = false
    @State private var lifted = false

    var body: some View {
        FillImage(name: name)
            .frame(width: size, height: size)
            .clipShape(RoundedRectangle(cornerRadius: size * 0.13, style: .continuous))
            .shadow(color: Color.ink.opacity(0.12), radius: 14, y: 10)
            .rotationEffect(.degrees(lifted ? 1.5 : -1.5))
            .offset(y: lifted ? -5 : 5)
            .scaleEffect(shown ? 1 : 0.7)
            .opacity(shown ? 1 : 0)
            .onAppear {
                withAnimation(.spring(response: 0.55, dampingFraction: 0.6)) {
                    shown = true
                }
                withAnimation(.easeInOut(duration: 2.2).repeatForever(autoreverses: true)) {
                    lifted = true
                }
            }
            .accessibilityHidden(true)
    }
}

// MARK: - Confetti

/// One burst of confetti that falls off the page and is gone: nothing of it
/// stays on screen. Nothing at all with Reduce Motion.
struct ConfettiOnce: View {
    var origin = CGPoint(x: 0.5, y: 0.35)

    @State private var over = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        ZStack {
            if !over, !reduceMotion {
                PathConfettiBurst(colors: [.brandBlue, .skyLight, .accentPink, .sunYellow, Color(hex: 0xE2574C)],
                                  pieceCount: 110, origin: origin)
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
        .task {
            guard (try? await Task.sleep(nanoseconds: UInt64(PathConfettiBurst.life * 1_000_000_000))) != nil else { return }
            over = true
        }
    }
}

// MARK: - Tab headers

/// The large serif title at the top of a tab, with room for a button on the right.
struct ScreenHeader<Trailing: View>: View {
    let title: String
    /// A small line above the title, already translated: today's date by default.
    var eyebrow: String? = ScreenHeader.today
    @ViewBuilder let trailing: () -> Trailing
    @Environment(\.wideEdges) private var edges

    /// Today, in the app's language: "Monday 7 December".
    static var today: String {
        Date().formatted(.dateTime.weekday(.wide).day().month(.wide).locale(Locale(identifier: Translations.language.rawValue)))
    }

    var body: some View {
        HStack(alignment: .bottom) {
            VStack(alignment: .leading, spacing: 2) {
                if let eyebrow {
                    Text(eyebrow.uppercased(with: Translations.locale))
                        .font(.figtree(12, .semibold))
                        .scriptTracking(1.2)
                        .foregroundStyle(Color.white.opacity(0.8))
                }
                Text(tr(title))
                    .font(.serif(32))
                    .foregroundStyle(Color.white)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
            }
            Spacer(minLength: 8)
            trailing()
        }
        .padding(.horizontal, ScreenHeader.side)
        .padding(.top, 14)
        .padding(.bottom, 62)
        .frame(maxWidth: .infinity)
        .background {
            SkyBackdrop()
                .padding(.leading, -edges.leading)
                .padding(.trailing, -edges.trailing)
        }
        // The sky runs to the edges of the screen, whatever margins the page has.
        .padding(.horizontal, -ScreenHeader.side)
        .padding(.bottom, -8)
        .accessibilityElement(children: .contain)
    }

    /// The side margin of the tab pages the header sits in.
    static var side: CGFloat { 20 }
}

/// The blue sky of a tab header: a paler streak, pink clouds on the lower
/// corners, and a curve where it meets the page.
struct SkyBackdrop: View {
    var body: some View {
        GeometryReader { proxy in
            let size = proxy.size
            ZStack {
                Color.skyBlue
                Capsule().fill(Color.skyLight)
                    .frame(width: 70, height: 26)
                    .position(x: size.width - 100, y: 26)
                Circle().fill(Color.cloud)
                    .frame(width: 120, height: 120)
                    .position(x: 30, y: size.height + 6)
                Circle().fill(Color.cloud)
                    .frame(width: 110, height: 110)
                    .position(x: size.width - 45, y: size.height + 8)
                Circle().fill(Color.cloud)
                    .frame(width: 90, height: 90)
                    .position(x: size.width + 5, y: size.height - 16)
            }
            .clipShape(ArcBottom(rise: 30))
            // Blue above too, for when the page is pulled down.
            .background(alignment: .top) {
                Color.skyBlue.frame(height: 600).offset(y: -598)
            }
        }
        .accessibilityHidden(true)
    }
}

extension ScreenHeader where Trailing == EmptyView {
    init(title: String, eyebrow: String? = ScreenHeader.today) {
        self.init(title: title, eyebrow: eyebrow, trailing: { EmptyView() })
    }
}

extension View {
    /// For the first screen of a tab: the title is drawn in the content, so the
    /// system bar is hidden, and the status bar area stays cream while scrolling.
    ///
    /// The scroll view keeps the same insets from its first layout on: changing
    /// them once the page is up (contentMargins that follow a measure) moved the
    /// scroll by the height of the status bar and cut the title. The room for
    /// the floating tab bar belongs inside the page instead: see tabBarFoot().
    func tabRoot() -> some View {
        self
            .background(Color.cream)
            .toolbar(.hidden, for: .navigationBar)
            .safeAreaInset(edge: .top, spacing: 0) {
                Color.clear
                    .frame(height: 0)
                    .background(Color.skyBlue)
            }
            .wideMargins(720)
    }
}


// MARK: - Room for the floating tab bar

extension View {
    /// Keeps the end of the scroll views below free of the floating tab bar, on
    /// the pushed screens. The room is set once, before the first layout, and
    /// never changes while the screen is up.
    func tabBarClearance() -> some View { modifier(TabBarClearance()) }

    /// For a scroll view that runs sideways: no room at its foot.
    func noTabBarClearance() -> some View { contentMargins(.bottom, 0, for: .scrollContent) }

    /// For the page inside the scroll view of a tab: empty room at its end, so
    /// the last row clears the floating tab bar. It is part of the page, so it
    /// can grow with the bar without moving the scroll.
    func tabBarFoot() -> some View { modifier(TabBarFoot()) }
}

@MainActor
private enum TabBarRoom {
    /// The bar, the home indicator under it, and a margin.
    static func needed(bar: CGFloat) -> CGFloat { bar + windowBottom + 16 }

    /// The home indicator's room at the bottom of the screen.
    private static var windowBottom: CGFloat {
        let windows = UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .flatMap(\.windows)
        return (windows.first { $0.isKeyWindow } ?? windows.first)?.safeAreaInsets.bottom ?? 0
    }
}

private struct TabBarFoot: ViewModifier {
    @ObservedObject private var tabBar = TabBarState.shared

    func body(content: Content) -> some View {
        content.padding(.bottom, TabBarRoom.needed(bar: tabBar.height))
    }
}

private struct TabBarClearance: ViewModifier {
    /// The room, kept from the first time the screen is drawn.
    private final class Kept {
        var room: CGFloat?
    }

    @State private var kept = Kept()

    func body(content: Content) -> some View {
        content.contentMargins(.bottom, room, for: .scrollContent)
    }

    @MainActor private var room: CGFloat {
        if let room = kept.room { return room }
        let tabBar = TabBarState.shared
        let room = tabBar.visible ? TabBarRoom.needed(bar: tabBar.height) : 0
        kept.room = room
        return room
    }
}
