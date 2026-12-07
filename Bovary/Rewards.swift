import SwiftUI

/// The medals a member can earn. Each one is checked against what the app
/// already knows; a new one is announced by a banner that drops from the top.
final class Rewards: ObservableObject {
    static let shared = Rewards()

    struct Medal: Identifiable, Hashable {
        let id: String
        let title: String
        let detail: String
        let art: String
    }

    static let medals: [Medal] = [
        Medal(id: "first_word", title: "First bloom", detail: "Read your first word", art: "medal_first_word"),
        Medal(id: "streak_7", title: "Steady flame", detail: "Seven days in a row", art: "medal_streak_7"),
        Medal(id: "streak_30", title: "Bright sun", detail: "Thirty days in a row", art: "medal_streak_30"),
        Medal(id: "words_100", title: "Library", detail: "A hundred words read", art: "medal_words_100"),
        Medal(id: "expression", title: "Storyteller", detail: "Your first expression story", art: "medal_expression"),
        Medal(id: "promotion", title: "Rising", detail: "Climb a league tier", art: "medal_promotion"),
        Medal(id: "perfect", title: "Sharp mind", detail: "Ten quiz answers right", art: "medal_perfect"),
        Medal(id: "night", title: "Night owl", detail: "Read a word after ten at night", art: "medal_night")
    ]

    @Published private(set) var earned: Set<String>
    /// The medal being announced, if any.
    @Published var announcing: Medal?
    private var queue: [Medal] = []

    private let key = "medalsEarned"
    private let primedKey = "medalsPrimed"

    private init() {
        earned = Set(UserDefaults.standard.stringArray(forKey: key) ?? [])
    }

    private func qualifies(_ id: String) -> Bool {
        let store = UserStore.shared
        switch id {
        case "first_word": return !store.state.history.isEmpty
        case "streak_7": return store.streak >= 7
        case "streak_30": return store.streak >= 30
        case "words_100": return store.state.history.count >= 100
        case "expression": return !ExpressionProgress.read.isEmpty
        case "promotion": return League.shared.promotedOnce
        case "perfect": return ExpressionProgress.quizzesRight >= 10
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
                        .fill(Color.ochre.opacity(0.35))
                        .frame(width: 3, height: 14)
                        .offset(y: -30)
                        .rotationEffect(.degrees(Double(ray) * 30 + (spin ? 30 : 0)))
                }
                Image(medal.art)
                    .resizable()
                    .scaledToFit()
                    .frame(width: 50, height: 50)
                    .scaleEffect(spin ? 1 : 0.4)
            }
            .frame(width: 64, height: 64)
            VStack(alignment: .leading, spacing: 2) {
                Text(tr("New medal").uppercased())
                    .font(.system(size: 11, weight: .bold))
                    .kerning(1.5)
                    .foregroundStyle(Color.ochre)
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
        .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Color.paper))
        .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(Color.ochre, lineWidth: 1.5))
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
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: 4), spacing: 14) {
                ForEach(Array(Rewards.medals.enumerated()), id: \.element.id) { index, medal in
                    let has = rewards.earned.contains(medal.id)
                    Button {
                        Haptics.tap()
                        picked = medal
                    } label: {
                        VStack(spacing: 6) {
                            Image(medal.art)
                                .resizable()
                                .scaledToFit()
                                .frame(width: 56, height: 56)
                                .saturation(has ? 1 : 0)
                                .opacity(has ? 1 : 0.3)
                                .overlay {
                                    if !has {
                                        Image(systemName: "lock.fill")
                                            .font(.system(size: 14))
                                            .foregroundStyle(Color.muted)
                                    }
                                }
                            Text(tr(medal.title))
                                .font(.system(size: 11, weight: .medium))
                                .foregroundStyle(has ? Color.ink : Color.muted)
                                .lineLimit(2)
                                .multilineTextAlignment(.center)
                                .minimumScaleFactor(0.8)
                        }
                    }
                    .buttonStyle(PressStyle())
                    .rise(Double(index) * 0.03)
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
}

/// Shown at each launch while the app gets ready: Emma reading, the name, a fleuron.
struct SplashView: View {
    @State private var shown = false

    var body: some View {
        ZStack {
            Color.paper.ignoresSafeArea()
            VStack(spacing: 16) {
                Image("emma_reading")
                    .resizable()
                    .scaledToFit()
                    .frame(maxWidth: 300)
                    .scaleEffect(shown ? 1 : 0.92)
                    .opacity(shown ? 1 : 0)
                Text("Bovary")
                    .font(.serif(48))
                    .foregroundStyle(Color.navy)
                    .opacity(shown ? 1 : 0)
                    .offset(y: shown ? 0 : 10)
                Fleuron()
                    .opacity(shown ? 1 : 0)
                    .scaleEffect(x: shown ? 1 : 0.2)
            }
            .padding(24)
        }
        .onAppear {
            withAnimation(.spring(response: 0.8, dampingFraction: 0.8)) { shown = true }
        }
        .accessibilityHidden(true)
    }
}
