import SwiftUI

/// What a member without Premium gets each day: one answer to a question of
/// the feed, and fifteen pages of the feed. Both come back at local midnight.
/// Kept on this device.
enum FreeAllowance {
    /// Answers to questions a free member may discover each day.
    static let storiesPerDay = 1
    /// Pages of the home feed a free member may reach each day.
    static let pagesPerDay = 15

    private static let storiesKey = "freeStoriesToday"
    private static let pagesKey = "freePagesToday"
    private static let dayKey = "freeAllowanceDay"

    /// Today, as the number of the day: the counts start again when it changes.
    private static var today: Int {
        Calendar.current.ordinality(of: .day, in: .era, for: Date()) ?? 0
    }

    private static func fresh() {
        let defaults = UserDefaults.standard
        guard defaults.integer(forKey: dayKey) != today else { return }
        defaults.set(today, forKey: dayKey)
        defaults.removeObject(forKey: storiesKey)
        defaults.removeObject(forKey: pagesKey)
    }

    // MARK: Stories

    /// The answers discovered today.
    static var storiesToday: [String] {
        fresh()
        return UserDefaults.standard.stringArray(forKey: storiesKey) ?? []
    }

    /// Whether this answer may be opened: always with Premium, and always
    /// for one already discovered.
    static func mayOpenStory(_ id: String, premium: Bool) -> Bool {
        if premium || CuriosityProgress.read.contains(id) { return true }
        let opened = storiesToday
        return opened.contains(id) || opened.count < storiesPerDay
    }

    static func openStory(_ id: String) {
        var opened = storiesToday
        guard !opened.contains(id) else { return }
        opened.append(id)
        UserDefaults.standard.set(opened, forKey: storiesKey)
    }

    // MARK: Feed pages

    /// The pages of the feed reached today.
    static var pagesToday: Set<String> {
        fresh()
        return Set(UserDefaults.standard.stringArray(forKey: pagesKey) ?? [])
    }

    static func reached(_ page: String) {
        var pages = pagesToday
        guard !pages.contains(page) else { return }
        pages.insert(page)
        UserDefaults.standard.set(Array(pages), forKey: pagesKey)
    }

    /// How many of these pages, in order, a free member may still see: those
    /// already reached today, and new ones until the day's count is spent.
    static func open(of ids: [String]) -> Int {
        let reached = pagesToday
        var count = reached.count
        for (index, id) in ids.enumerated() where !reached.contains(id) {
            if count >= pagesPerDay { return index }
            count += 1
        }
        return ids.count
    }

    /// Forget it all, with the rest of the member's data.
    static func reset() {
        let defaults = UserDefaults.standard
        defaults.removeObject(forKey: storiesKey)
        defaults.removeObject(forKey: pagesKey)
        defaults.removeObject(forKey: dayKey)
    }

    // MARK: Time left

    /// The time until local midnight, when everything comes back: "3 h 12 min".
    static func untilMidnight(from date: Date) -> String {
        let calendar = Calendar.current
        let start = calendar.startOfDay(for: date)
        let midnight = calendar.date(byAdding: .day, value: 1, to: start) ?? date
        let seconds = max(midnight.timeIntervalSince(date), 60)
        let formatter = DateComponentsFormatter()
        var localized = Calendar.current
        localized.locale = Translations.locale
        formatter.calendar = localized
        formatter.unitsStyle = .abbreviated
        formatter.allowedUnits = seconds >= 3600 ? [.hour, .minute] : [.minute]
        formatter.zeroFormattingBehavior = .dropLeading
        return formatter.string(from: seconds) ?? ""
    }
}

/// A line counting down to midnight, minute by minute.
struct MidnightCountdown: View {
    /// A key of the strings files with one %@ for the time left.
    let format: String

    var body: some View {
        TimelineView(.periodic(from: .now, by: 30)) { context in
            Text(tr(format, FreeAllowance.untilMidnight(from: context.date)))
                .monospacedDigit()
        }
    }
}

// MARK: - The second answer of the day

/// Shown when a free member asks for a second answer the same day: the next
/// story waits, with Premium, or tomorrow.
struct StoryGateSheet: View {
    let item: Curiosity
    let unlock: () -> Void
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack(spacing: 0) {
            Image(EmmaPose.cheer.rawValue)
                .resizable()
                .scaledToFit()
                .frame(height: 150)
                .padding(.top, 30)
                .accessibilityHidden(true)
            Text(tr("Your next story is ready"))
                .font(.slab(28))
                .multilineTextAlignment(.center)
                .padding(.top, 18)
            Text(item.question)
                .font(.serif(19, weight: .medium))
                .readingItalic()
                .multilineTextAlignment(.center)
                .foregroundStyle(Color.ink.opacity(0.75))
                .lineLimit(3)
                .padding(.top, 10)
            Text(tr("You have read today's free story. Unlock every story with Bovary Premium."))
                .font(.figtree(16))
                .foregroundStyle(Color.muted)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, 14)
            Spacer(minLength: 20)
            PrimaryButton(title: "Unlock all stories") {
                Analytics.track("gate_unlock_tapped", ["gate": "story", "id": item.id])
                unlock()
            }
            MidnightCountdown(format: "or come back in %@")
                .font(.figtree(15, .semibold))
                .foregroundStyle(Color.muted)
                .padding(.top, 14)
                .padding(.bottom, 12)
        }
        .foregroundStyle(Color.ink)
        .padding(.horizontal, 24)
        .frame(maxWidth: .infinity)
        .background(Color.cream.ignoresSafeArea())
        .onAppear {
            Analytics.track("story_gate_shown", ["id": item.id])
        }
    }
}

// MARK: - The end of the free feed

/// The page after the fifteenth of the day for a free member: the feed stops
/// here until Premium, or until midnight.
struct FeedGatePage: View {
    let theme: AppTheme
    var bottomRoom: CGFloat = 92
    let unlock: () -> Void

    private var plain: Bool { theme.name == "White" }

    var body: some View {
        VStack(spacing: 0) {
            Spacer(minLength: 90)
            Image(EmmaPose.think.rawValue)
                .resizable()
                .scaledToFit()
                .frame(height: 190)
                .accessibilityHidden(true)
            Text(tr("Unlock Bovary to read the next card"))
                .font(.serif(32))
                .multilineTextAlignment(.center)
                .minimumScaleFactor(0.7)
                .padding(.top, 22)
            Text(tr("You have read today's %@ free cards.", "\(FreeAllowance.pagesPerDay)"))
                .font(.figtree(17))
                .opacity(0.7)
                .multilineTextAlignment(.center)
                .padding(.top, 12)
            Button {
                Haptics.tap()
                Analytics.track("gate_unlock_tapped", ["gate": "feed"])
                unlock()
            } label: {
                HStack(spacing: 10) {
                    Image(systemName: "crown.fill")
                        .font(.system(size: 15, weight: .bold))
                    Text(tr("Unlock Bovary"))
                        .font(.figtree(18, .semibold))
                }
                .foregroundStyle(plain ? Color.white : theme.ground)
                .padding(.horizontal, 30)
                .frame(height: 56)
                .background(Capsule().fill(plain ? Color.brandBlue : theme.text))
                .contentShape(Capsule())
            }
            .buttonStyle(PressStyle())
            .padding(.top, 28)
            MidnightCountdown(format: "New cards in %@")
                .font(.figtree(15, .semibold))
                .opacity(0.6)
                .padding(.top, 16)
            Spacer(minLength: 20)
                .padding(.bottom, bottomRoom)
        }
        .foregroundStyle(theme.text)
        .padding(.horizontal, 28)
    }
}
