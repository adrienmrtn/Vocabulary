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

// MARK: - Tab headers

/// The large serif title at the top of a tab, with room for a button on the right.
struct ScreenHeader<Trailing: View>: View {
    let title: String
    @ViewBuilder let trailing: () -> Trailing

    var body: some View {
        HStack(alignment: .center) {
            Text(tr(title))
                .font(.serif(34))
                .foregroundStyle(Color.ink)
            Spacer(minLength: 8)
            trailing()
        }
        .padding(.top, 8)
    }
}

extension ScreenHeader where Trailing == EmptyView {
    init(title: String) {
        self.init(title: title, trailing: { EmptyView() })
    }
}

extension View {
    /// For the first screen of a tab: the title is drawn in the content, so the
    /// system bar is hidden, and the status bar area stays cream while scrolling.
    func tabRoot() -> some View {
        self
            .background(Color.cream)
            .toolbar(.hidden, for: .navigationBar)
            .safeAreaInset(edge: .top, spacing: 0) {
                Color.clear
                    .frame(height: 0)
                    .background(Color.cream)
            }
    }
}
