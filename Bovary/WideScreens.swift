import SwiftUI
import UIKit

/// The pages are drawn for a phone. On an iPad, or on an iPhone unfolded, the
/// text and the buttons stay in a column in the middle, while the colours and
/// the scrolling go on to the edges.
extension View {
    /// Keeps the content of a full page in a column of at most `width`. Placed
    /// after the page's background, which still fills the screen. Does nothing
    /// on a phone, nor inside a page that already has its margins.
    func wideMargins(_ width: CGFloat = 680) -> some View { modifier(WideMargins(width: width)) }
}

/// What separates the column from the edges of the screen, for a band of
/// colour that runs across it all.
struct WideEdges: Equatable {
    var leading: CGFloat = 0
    var trailing: CGFloat = 0
}

private struct WideEdgesKey: EnvironmentKey {
    static let defaultValue = WideEdges()
}

extension EnvironmentValues {
    var wideEdges: WideEdges {
        get { self[WideEdgesKey.self] }
        set { self[WideEdgesKey.self] = newValue }
    }
}

private struct WideMargins: ViewModifier {
    let width: CGFloat
    @State private var margin: CGFloat = 0
    @State private var edges = WideEdges()

    func body(content: Content) -> some View {
        content
            .environment(\.wideEdges, edges)
            .safeAreaPadding(.horizontal, margin)
            .background {
                GeometryReader { proxy in
                    let room = max(0, (proxy.size.width - width) / 2)
                    let reach = WideEdges(leading: room + proxy.safeAreaInsets.leading,
                                          trailing: room + proxy.safeAreaInsets.trailing)
                    Color.clear
                        .onChange(of: reach, initial: true) { _, new in
                            margin = room
                            edges = new
                        }
                }
            }
    }
}

/// What the status bar and the home indicator take of the window.
@MainActor
enum WindowRoom {
    static var insets: UIEdgeInsets {
        let windows = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.flatMap(\.windows)
        return (windows.first(where: \.isKeyWindow) ?? windows.first)?.safeAreaInsets ?? .zero
    }

    static var leading: CGFloat { Translations.language.isRightToLeft ? insets.right : insets.left }
    static var trailing: CGFloat { Translations.language.isRightToLeft ? insets.left : insets.right }
}
