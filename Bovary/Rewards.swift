import SwiftUI

/// The medals a member can earn. Each one is checked against what the app
/// already knows; a new one is announced by a banner that drops from the top.
final class Rewards: ObservableObject {
    static let shared = Rewards()

    struct Medal: Identifiable, Hashable {
        let id: String
        let title: String
        let detail: String
        let symbol: String
        let color: Color
    }

    static let medals: [Medal] = [
        Medal(id: "first_word", title: "First bloom", detail: "Read your first word", symbol: "leaf.fill", color: Color(hex: 0x2BB3A3)),
        Medal(id: "words_10", title: "First shelf", detail: "Ten words read", symbol: "book.closed.fill", color: Color(hex: 0xC27C4A)),
        Medal(id: "words_100", title: "Library", detail: "A hundred words read", symbol: "books.vertical.fill", color: Color(hex: 0x4FA3D9)),
        Medal(id: "streak_3", title: "Spark", detail: "Three days in a row", symbol: "flame.fill", color: Color(hex: 0xC27C4A)),
        Medal(id: "streak_7", title: "Steady flame", detail: "Seven days in a row", symbol: "flame.fill", color: Color(hex: 0xF04E37)),
        Medal(id: "streak_30", title: "Bright sun", detail: "Thirty days in a row", symbol: "sun.max.fill", color: Color(hex: 0xF5A623)),
        Medal(id: "streak_100", title: "Eternal flame", detail: "A hundred days in a row", symbol: "flame.fill", color: Color(hex: 0xF5A623)),
        Medal(id: "streak_365", title: "A year of words", detail: "A whole year, every day", symbol: "flame.fill", color: Color(hex: 0x3FA672)),
        Medal(id: "expression", title: "Turn of phrase", detail: "Read the story of an expression", symbol: "text.bubble.fill", color: Color.brandBlue),
        Medal(id: "favorite", title: "Love at first sight", detail: "Keep your first favorite word", symbol: "heart.fill", color: Color(hex: 0xE58BA0)),
        Medal(id: "collector", title: "Collector", detail: "Keep twenty favorite words", symbol: "bookmark.fill", color: Color(hex: 0xF5A623)),
        Medal(id: "share", title: "Ambassador", detail: "Share a word or a story", symbol: "envelope.fill", color: Color(hex: 0xC27C4A)),
        Medal(id: "early", title: "Early bird", detail: "Read a word before seven in the morning", symbol: "sunrise.fill", color: Color(hex: 0xC27C4A)),
        Medal(id: "night", title: "Night owl", detail: "Read a word after ten at night", symbol: "moon.stars.fill", color: Color(hex: 0x7B3F98)),
        Medal(id: "promotion", title: "Rising", detail: "Climb a league tier", symbol: "arrow.up.forward", color: Color.brandBlue),
        Medal(id: "goal_7", title: "On target", detail: "Reach your daily goal on seven days", symbol: "target", color: Color.brandBlue),
        Medal(id: "daily_7", title: "Challenger", detail: "Take the challenge of the day seven times", symbol: "bolt.fill", color: Color(hex: 0xFF6800)),
        Medal(id: "level_10", title: "Climber", detail: "Pass level 10", symbol: "figure.climbing", color: Color(hex: 0x2BB3A3)),
        Medal(id: "level_30", title: "Summit", detail: "Pass level 30", symbol: "mountain.2.fill", color: Color(hex: 0x22408A)),
        Medal(id: "anchored_50", title: "Memory", detail: "Anchor fifty words through review", symbol: "brain.head.profile", color: Color(hex: 0x7B3F98)),
        Medal(id: "rank_scholar", title: "Scholar", detail: "Earn 3,500 XP", symbol: "graduationcap.fill", color: Color(hex: 0xFFB000))
    ]

    @Published private(set) var earned: Set<String>
    /// The medal being announced, if any.
    @Published var announcing: Medal?
    private var queue: [Medal] = []

    private let key = "medalsEarned"
    private let primedKey = "medalsPrimed"
    private let sharedKey = "medalShared"

    /// Something was shared: a word, a lesson, a story.
    func noteShare() {
        UserDefaults.standard.set(true, forKey: sharedKey)
        check()
    }

    private init() {
        earned = Set(UserDefaults.standard.stringArray(forKey: key) ?? [])
    }

    private func qualifies(_ id: String) -> Bool {
        let store = UserStore.shared
        switch id {
        case "first_word": return !store.state.history.isEmpty
        case "words_10": return store.state.history.count >= 10
        case "streak_3": return store.streak >= 3
        case "streak_100": return store.streak >= 100
        case "streak_365": return store.streak >= 365
        case "favorite": return !store.state.favorites.isEmpty
        case "collector": return store.state.favorites.count >= 20
        case "share": return UserDefaults.standard.bool(forKey: sharedKey)
        case "early":
            let hour = Calendar.current.component(.hour, from: Date())
            return hour >= 4 && hour < 7 && !store.state.history.isEmpty
        case "streak_7": return store.streak >= 7
        case "streak_30": return store.streak >= 30
        case "words_100": return store.state.history.count >= 100
        case "expression": return !ExpressionProgress.read.isEmpty
        case "promotion": return League.shared.promotedOnce
        case "perfect": return ExpressionProgress.quizzesRight >= 10
        case "goal_7": return Progression.shared.goalDays.count >= 7
        case "level_10": return LevelStore.shared.current > 10
        case "level_30": return LevelStore.shared.current > 30
        case "daily_7": return DailyChallenge.days >= 7
        case "anchored_50": return ReviewStore.shared.anchored >= 50
        case "rank_scholar": return Progression.shared.totalPoints >= 3500
        case "night":
            let hour = Calendar.current.component(.hour, from: Date())
            return (hour >= 22 || hour < 5) && !store.state.history.isEmpty
        default: return false
        }
    }

    /// Looks for medals newly deserved. The first time this runs, medals already
    /// deserved are given quietly: a member updating the app is not showered
    /// with banners.
    func check() {
        let quiet = !UserDefaults.standard.bool(forKey: primedKey)
        var fresh: [Medal] = []
        for medal in Self.medals where !earned.contains(medal.id) && qualifies(medal.id) {
            earned.insert(medal.id)
            fresh.append(medal)
        }
        UserDefaults.standard.set(true, forKey: primedKey)
        guard !fresh.isEmpty else { return }
        UserDefaults.standard.set(Array(earned), forKey: key)
        guard !quiet else { return }
        for medal in fresh {
            Analytics.track("medal_earned", ["medal": medal.id])
        }
        queue.append(contentsOf: fresh)
        showNext()
    }

    /// Back to no medal, when the member's data is erased.
    func reset() {
        earned = []
        queue = []
        announcing = nil
        UserDefaults.standard.removeObject(forKey: key)
        UserDefaults.standard.removeObject(forKey: sharedKey)
    }

    private func showNext() {
        guard announcing == nil, !queue.isEmpty else { return }
        let medal = queue.removeFirst()
        DispatchQueue.main.async {
            withAnimation(.spring(response: 0.5, dampingFraction: 0.75)) {
                self.announcing = medal
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 3.4) {
                self.dismiss()
            }
        }
    }

    func dismiss() {
        guard announcing != nil else { return }
        withAnimation(.easeInOut(duration: 0.3)) {
            announcing = nil
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) {
            self.showNext()
        }
    }
}

/// The banner that announces a new medal.
struct MedalBanner: View {
    let medal: Rewards.Medal
    @State private var spin = false

    var body: some View {
        HStack(spacing: 14) {
            ZStack {
                ForEach(0..<12, id: \.self) { ray in
                    Capsule()
                        .fill(medal.color.opacity(0.35))
                        .frame(width: 3, height: 14)
                        .offset(y: -30)
                        .rotationEffect(.degrees(Double(ray) * 30 + (spin ? 30 : 0)))
                }
                MedalBadge(medal: medal, size: 48)
                    .scaleEffect(spin ? 1 : 0.4)
            }
            .frame(width: 64, height: 64)
            VStack(alignment: .leading, spacing: 2) {
                Text(tr("New medal").uppercased(with: Translations.locale))
                    .font(.system(size: 11, weight: .bold))
                    .scriptTracking(1.5)
                    .foregroundStyle(medal.color)
                Text(tr(medal.title))
                    .font(.serif(22))
                Text(tr(medal.detail))
                    .font(.system(size: 14))
                    .foregroundStyle(Color.muted)
            }
            Spacer(minLength: 0)
        }
        .foregroundStyle(Color.ink)
        .padding(12)
        .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Color.white))
        .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(Color.line, lineWidth: 1))
        .shadow(color: Color.ink.opacity(0.18), radius: 16, y: 8)
        .padding(.horizontal, 14)
        .onAppear {
            Haptics.success()
            withAnimation(.spring(response: 0.7, dampingFraction: 0.55)) { spin = true }
        }
        .onTapGesture { Rewards.shared.dismiss() }
        .accessibilityElement(children: .combine)
    }
}

/// Every medal, earned ones in colour, the others waiting in grey.
struct MedalsGrid: View {
    @ObservedObject private var rewards = Rewards.shared
    @State private var picked: Rewards.Medal?

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text(tr("Medals"))
                    .font(.serif(22))
                Spacer()
                Text("\(rewards.earned.count)/\(Rewards.medals.count)")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(Color.muted)
            }
            // A plain grid, not a lazy one: inside the Stats scroll view a lazy
            // grid could misjudge its height and leave the end of the page out of reach.
            Grid(horizontalSpacing: 10, verticalSpacing: 16) {
                ForEach(Array(stride(from: 0, to: Rewards.medals.count, by: 3)), id: \.self) { start in
                    GridRow(alignment: .top) {
                        ForEach(start..<min(start + 3, Rewards.medals.count), id: \.self) { index in
                            medalButton(index)
                        }
                    }
                }
            }
        }
        .padding(16)
        .card()
        .alert(tr(picked?.title ?? ""), isPresented: Binding(get: { picked != nil }, set: { if !$0 { picked = nil } })) {
            Button(tr("OK"), role: .cancel) {}
        } message: {
            Text(tr(picked?.detail ?? ""))
        }
    }

    private func medalButton(_ index: Int) -> some View {
        let medal = Rewards.medals[index]
        let has = rewards.earned.contains(medal.id)
        return Button {
            Haptics.tap()
            picked = medal
        } label: {
            VStack(spacing: 6) {
                MedalBadge(medal: medal, size: 64, locked: !has)
                Text(tr(medal.title))
                    .font(.system(size: 11, weight: .medium))
                    .foregroundStyle(has ? Color.ink : Color.muted)
                    .lineLimit(2)
                    .multilineTextAlignment(.center)
                    .minimumScaleFactor(0.8)
            }
            .frame(maxWidth: .infinity)
        }
        .buttonStyle(PressStyle())
        .rise(Double(index) * 0.03)
    }
}

/// Shown at each launch while the app gets ready: Emma on the blue of the
/// icon, with handwritten words drifting behind her, and the name. The system
/// launch screen before it is the same blue, so nothing flashes.
struct SplashView: View {
    @State private var shown = false
    @State private var drift = false

    var body: some View {
        ZStack {
            Color.bTeal.ignoresSafeArea()
            HandwrittenWords(color: Color(hex: 0x4169BD))
                .offset(y: drift ? -10 : 10)
                .ignoresSafeArea()
            VStack(spacing: 0) {
                Image("mascot_zen")
                    .resizable()
                    .scaledToFit()
                    .frame(width: 190, height: 216)
                    .scaleEffect(shown ? 1 : 0.6)
                    .opacity(shown ? 1 : 0)
                Ellipse()
                    .fill(Color.black.opacity(0.14))
                    .frame(width: shown ? 120 : 60, height: 18)
                    .padding(.top, 6)
                Text(verbatim: "Bovary")
                    .font(.slab(52, .bold))
                    .foregroundStyle(.white)
                    .padding(.top, 26)
                    .opacity(shown ? 1 : 0)
                    .offset(y: shown ? 0 : 12)
                Text(tr("Learn %@ words", Translations.language.name.uppercased(with: Translations.locale)))
                    .font(.figtree(15))
                    .scriptTracking(0.4)
                    .foregroundStyle(.white)
                    .padding(.top, 4)
                    .opacity(shown ? 1 : 0)
            }
            .padding(.top, 40)
            .padding(24)
        }
        .onAppear {
            withAnimation(.spring(response: 0.6, dampingFraction: 0.62)) { shown = true }
            withAnimation(.easeInOut(duration: 2.4)) { drift = true }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: "Bovary"))
    }
}

/// Words written by hand, scattered and tilted, behind a coloured page.
struct HandwrittenWords: View {
    var color: Color = .white.opacity(0.1)
    var size: CGFloat = 40

    private static let english = ["serene", "candid", "vivid", "ponder", "zeal", "lucid",
                                "witty", "bold", "subtle", "yearn", "quaint", "brisk",
                                "novel", "humble", "frugal", "swift", "naive", "elusive"]

    /// In the member's language: the words of its test, short enough to scatter.
    private static func words(in language: String) -> [String] {
        if let cache, cache.language == language { return cache.words }
        struct Entry: Decodable { let word: String }
        var found: [String] = []
        if language != "en", let url = Bundle.main.url(forResource: "testwords_\(language)", withExtension: "json"),
           let data = try? Data(contentsOf: url), let entries = try? JSONDecoder().decode([Entry].self, from: data) {
            found = entries.map(\.word).filter { $0.count <= 11 && !$0.contains(" ") }
        }
        let words = found.count < 6 ? english : found
        cache = (language, words)
        return words
    }

    private static var cache: (language: String, words: [String])?

    var body: some View {
        let words = Self.words(in: Translations.language.rawValue)
        GeometryReader { proxy in
            let columns = 3
            let rows = Int(proxy.size.height / 120) + 1
            ForEach(0..<(columns * rows), id: \.self) { index in
                let column = index % columns
                let row = index / columns
                let jitter = CGFloat((index * 37) % 40) - 20
                Text(verbatim: words[index % words.count])
                    .font(.hand(size + CGFloat((index * 7) % 14)))
                    .foregroundStyle(color)
                    .rotationEffect(.degrees(Double((index * 53) % 24) - 12))
                    .fixedSize()
                    .position(x: proxy.size.width * (CGFloat(column) + 0.5) / CGFloat(columns) + jitter,
                              y: CGFloat(row) * 120 + 40 + jitter)
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

/// A medal: its drawing; grey and faded, with a lock, until earned.
struct MedalBadge: View {
    let medal: Rewards.Medal
    var size: CGFloat = 52
    var locked = false

    var body: some View {
        art
            .saturation(locked ? 0 : 1)
            .opacity(locked ? 0.4 : 1)
            .frame(width: size, height: size)
            .overlay(alignment: .bottomTrailing) {
                if locked {
                    Image(systemName: "lock.fill")
                        .font(.system(size: size * 0.2, weight: .semibold))
                        .foregroundStyle(Color.muted)
                        .frame(width: size * 0.38, height: size * 0.38)
                        .background(Circle().fill(Color.white))
                        .overlay(Circle().strokeBorder(Color.line, lineWidth: 1))
                }
            }
            .accessibilityHidden(true)
    }

    /// The medal's own drawing when it has one, otherwise its symbol on a coin of its colour.
    @ViewBuilder
    private var art: some View {
        if UIImage(named: "iso_medal_\(medal.id)") != nil {
            FitImage(name: "iso_medal_\(medal.id)")
        } else {
            ZStack {
                Circle().fill(medal.color.opacity(0.16))
                Circle().strokeBorder(medal.color.opacity(0.55), lineWidth: size * 0.05)
                Image(systemName: medal.symbol)
                    .font(.system(size: size * 0.38, weight: .bold))
                    .foregroundStyle(medal.color)
            }
            .padding(size * 0.06)
        }
    }
}
