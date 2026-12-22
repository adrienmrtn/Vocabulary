import SwiftUI
import UIKit

/// How every lesson of the app moves (words, speeches, expressions, answers,
/// and the two lessons of the onboarding). A tap brings the next passage under
/// the ones already read, and the page glides just enough to show it: what was
/// being read stays in sight, and the page never goes back up. When the end of
/// a long passage is still under the fold, the tap reads on instead of
/// skipping it.
@MainActor
final class ReadingScroll: ObservableObject {
    /// Part of what is on the page still waits below the button.
    @Published private(set) var moreBelow = false

    /// The height the button covers at the bottom of the scroll view.
    var covered: CGFloat = 0 { didSet { measure() } }
    var still = false

    private weak var view: UIScrollView?
    private var watch: NSKeyValueObservation?
    /// Where each passage stands in the page.
    private var frames: [Int: CGRect] = [:]
    /// The passage to bring into view once it is laid out, and until when.
    private var awaited: (index: Int, until: Date)?
    private var link: CADisplayLink?
    private var glide: (from: CGFloat, to: CGFloat, start: CFTimeInterval, length: CFTimeInterval)?

    private static let margin: CGFloat = 24

    fileprivate func attach(_ scroll: UIScrollView) {
        guard view !== scroll else { return }
        view = scroll
        watch = scroll.observe(\.contentOffset) { [weak self] _, _ in
            MainActor.assumeIsolated { self?.measure() }
        }
        // The page may not have its size yet.
        Task { @MainActor in
            try? await Task.sleep(nanoseconds: 300_000_000)
            self.measure()
        }
    }

    fileprivate func place(_ index: Int, _ frame: CGRect) {
        frames[index] = frame
        if let awaited, awaited.index == index, Date() < awaited.until {
            // The page takes its new height first.
            DispatchQueue.main.async { self.bring(index) }
        }
        measure()
    }

    /// The height of the page the member can really read.
    private var seen: CGFloat {
        guard let view else { return 0 }
        return view.bounds.height - view.adjustedContentInset.bottom - covered
    }

    private var end: CGFloat { frames.values.map(\.maxY).max() ?? 0 }

    private func measure() {
        guard let view, seen > 0 else { return }
        let more = end - (view.contentOffset.y + seen) > Self.margin + 4
        guard more != moreBelow else { return }
        DispatchQueue.main.async { if self.moreBelow != more { self.moreBelow = more } }
    }

    /// Call it when a passage is added, or grows: the page follows once it is laid out.
    func follow(_ index: Int) {
        awaited = (index, Date().addingTimeInterval(0.5))
    }

    /// Reads on in the passage under way. False when its end is already in sight.
    func readOn() -> Bool {
        guard let view, seen > 0 else { return false }
        let y = glide?.to ?? view.contentOffset.y
        let rest = end + Self.margin - (y + seen)
        guard rest > Self.margin + 4 else { return false }
        move(to: y + min(rest, seen * 0.72))
        return true
    }

    /// Shows a passage whole, with as little movement as possible. One taller
    /// than the page starts near the top.
    private func bring(_ index: Int) {
        guard let view, let frame = frames[index], seen > 0 else { return }
        let whole = frame.maxY + Self.margin - seen
        let top = frame.minY - seen * 0.12
        move(to: max(glide?.to ?? view.contentOffset.y, min(whole, top)))
    }

    /// Straight to a passage: for the screenshots taken by CI.
    func jump(to index: Int) {
        guard let view, let frame = frames[index] else { return }
        let last = view.contentSize.height - view.bounds.height + view.adjustedContentInset.bottom
        view.contentOffset.y = max(0, min(frame.minY, last))
    }

    private func move(to y: CGFloat) {
        guard let view else { return }
        let from = view.contentOffset.y
        guard abs(y - from) > 1 else { return }
        if still {
            view.contentOffset.y = y
            return
        }
        // A page still coasting from the member's finger stops first.
        view.setContentOffset(view.contentOffset, animated: false)
        glide = (from, y, CACurrentMediaTime(), min(0.85, 0.45 + Double(abs(y - from)) / 1600))
        if link == nil {
            let new = CADisplayLink(target: Step { [weak self] in self?.step() }, selector: #selector(Step.fire))
            new.add(to: .main, forMode: .common)
            link = new
        }
    }

    private func step() {
        guard let view, let glide, !view.isTracking else { return stop() }
        let t = min(max((CACurrentMediaTime() - glide.start) / glide.length, 0), 1)
        // Starts and lands softly.
        let eased = t * t * t * (t * (t * 6 - 15) + 10)
        view.contentOffset.y = glide.from + (glide.to - glide.from) * CGFloat(eased)
        if t >= 1 { stop() }
    }

    private func stop() {
        link?.invalidate()
        link = nil
        glide = nil
    }

    private final class Step: NSObject {
        let run: @MainActor () -> Void
        init(_ run: @escaping @MainActor () -> Void) { self.run = run }
        @objc func fire() { MainActor.assumeIsolated { run() } }
    }
}

/// Finds the scroll view the page is in.
private struct ScrollFinder: UIViewRepresentable {
    let scroll: ReadingScroll

    final class Finder: UIView {
        var scroll: ReadingScroll?
        override func didMoveToWindow() {
            super.didMoveToWindow()
            guard window != nil else { return }
            var parent = superview
            while let one = parent, !(one is UIScrollView) { parent = one.superview }
            if let found = parent as? UIScrollView { scroll?.attach(found) }
        }
    }

    func makeUIView(context: Context) -> Finder {
        let view = Finder()
        view.scroll = scroll
        view.isUserInteractionEnabled = false
        view.accessibilityElementsHidden = true
        return view
    }

    func updateUIView(_ view: Finder, context: Context) {}
}

extension ReadingScroll {
    /// CI films a lesson being read: "-screenshotTaps 6" taps the button by itself.
    static func tapForScreenshots(_ tap: @escaping @MainActor () -> Void) {
        let taps = UserDefaults.standard.integer(forKey: "screenshotTaps")
        guard taps > 0 else { return }
        Task { @MainActor in
            for _ in 0..<taps {
                try? await Task.sleep(nanoseconds: 1_800_000_000)
                tap()
            }
        }
    }
}

/// A passage fades in where it stands: nothing around it moves.
private struct PassageEntrance: ViewModifier {
    let still: Bool
    @State private var shown = false

    func body(content: Content) -> some View {
        content
            .opacity(shown || still ? 1 : 0)
            .offset(y: shown || still ? 0 : 14)
            .onAppear {
                withAnimation(.easeOut(duration: 0.5).delay(0.08)) { shown = true }
            }
    }
}

extension View {
    /// One passage of a lesson, from top to bottom.
    func readingPassage(_ index: Int, in scroll: ReadingScroll, still: Bool = false) -> some View {
        frame(maxWidth: .infinity, alignment: .leading)
            .modifier(PassageEntrance(still: still || index == 0))
            .onGeometryChange(for: CGRect.self) { $0.frame(in: .named("reading")) } action: { scroll.place(index, $0) }
    }

    /// The whole of what scrolls, its margins included.
    func readingContent(_ scroll: ReadingScroll) -> some View {
        coordinateSpace(.named("reading"))
            .background(ScrollFinder(scroll: scroll))
    }
}

/// The button at the foot of a lesson, always at the same place, on a fade of
/// the page's ground.
struct ReadingFooter: View {
    let title: String
    var enabled = true
    var ground: Color = .white
    @ObservedObject var scroll: ReadingScroll
    let action: () -> Void

    var body: some View {
        PrimaryButton(title: title, enabled: enabled, haptic: false, action: action)
            .padding(.horizontal, 24)
            .padding(.top, 28)
            .padding(.bottom, 10)
            .background(
                LinearGradient(stops: [
                    .init(color: ground.opacity(0), location: 0),
                    .init(color: ground, location: 0.38)
                ], startPoint: .top, endPoint: .bottom)
                .ignoresSafeArea(edges: .bottom)
            )
            .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { scroll.covered = max(0, $0 - 16) }
    }
}
