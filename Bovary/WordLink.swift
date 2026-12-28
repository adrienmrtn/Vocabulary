import SwiftUI
import UIKit

/// The word asked for from outside: a tap on the widget (`bovary://word?lemma=…`)
/// or on a word notification. Its lesson opens above whatever is on screen,
/// which is found again on closing; a word without a lesson opens its page.
/// It is a gift: it does not count among the day's free words.
final class WordLink {
    static let shared = WordLink()
    private init() {}

    private var opening: Task<Void, Never>?
    /// What was opened from outside and is still on screen, and its word.
    private weak var shown: UIViewController?
    private var shownWord: String?

    /// The word a link asks for, and the language it was shown in.
    static func target(of url: URL) -> (lemma: String, language: String?)? {
        guard url.scheme == "bovary", url.host == "word",
              let items = URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems,
              let lemma = items.first(where: { $0.name == "lemma" })?.value, !lemma.isEmpty else { return nil }
        return (lemma, items.first { $0.name == "language" }?.value)
    }

    /// Takes the link if it is a word's; false otherwise.
    func take(_ url: URL) -> Bool {
        guard let target = Self.target(of: url) else { return false }
        Analytics.track("widget_opened", ["lemma": target.lemma])
        open(target.lemma, language: target.language)
        return true
    }

    func open(_ lemma: String, language: String?) {
        // Shown before the member changed language: the word is not of this one.
        if let language, language != Translations.language.rawValue { return }
        guard UserDefaults.standard.bool(forKey: "hasOnboarded") else { return }
        opening?.cancel()
        opening = Task { @MainActor in
            // UIKit refuses to present before the window is there, or over a
            // screen that is still sliding.
            for _ in 0..<40 {
                if Task.isCancelled || present(lemma) { return }
                try? await Task.sleep(nanoseconds: 200_000_000)
            }
        }
    }

    /// False when it must be tried again in a moment.
    @MainActor
    private func present(_ lemma: String) -> Bool {
        guard let top = Self.topController, !top.isBeingPresented, !top.isBeingDismissed,
              UIApplication.shared.applicationState == .active else { return false }
        if let shown, shown.presentingViewController != nil {
            // Already reading it: it stays where it was. Another one gives way.
            if shownWord == lemma { return true }
            shown.presentingViewController?.dismiss(animated: false)
            return false
        }
        guard let page = Self.page(for: lemma) else { return true }
        let host = UIHostingController(rootView: page)
        host.modalPresentationStyle = .fullScreen
        host.overrideUserInterfaceStyle = .light
        host.view.tintColor = UIColor(Color.brandBlue)
        top.present(host, animated: true)
        shown = host
        shownWord = lemma
        UserStore.shared.markSeen(lemma)
        return true
    }

    @MainActor
    private static func page(for lemma: String) -> AnyView? {
        let language = Translations.language
        let content: AnyView
        if let lesson = LessonCatalog.word(lemma) {
            content = AnyView(LessonView(lesson: lesson))
        } else if let word = Catalog.word(for: lemma) {
            content = AnyView(WordDetailView(word: word))
        } else {
            return nil
        }
        return AnyView(content
            .tint(Color.brandBlue)
            .environment(\.locale, Locale(identifier: language.rawValue))
            .environment(\.layoutDirection, language.isRightToLeft ? .rightToLeft : .leftToRight))
    }

    @MainActor
    private static var topController: UIViewController? {
        let windows = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.flatMap(\.windows)
        var top = (windows.first(where: \.isKeyWindow) ?? windows.first)?.rootViewController
        while let next = top?.presentedViewController { top = next }
        return top
    }
}
