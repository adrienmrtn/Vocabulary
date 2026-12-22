import SwiftUI

/// What a member without Premium gets each day: one course (a speech, a
/// quotation, an expression or the answer to a question), two words, and
/// fifteen pages of the feed. All of it comes back at local midnight. Kept on
/// this device.
enum FreeAllowance {
    /// What can be opened from a page: each kind has its count for the day.
    enum Kind: String {
        case course, word

        var perDay: Int { self == .course ? 1 : 2 }
        fileprivate var key: String { self == .course ? "freeStoriesToday" : "freeWordsToday" }
        /// The offer shown once the day's count is spent.
        var limit: DailyLimit { self == .course ? .course : .word }
    }

    /// Pages of the home feed a free member may reach each day.
    static let pagesPerDay = 15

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
        defaults.removeObject(forKey: Kind.course.key)
        defaults.removeObject(forKey: Kind.word.key)
        defaults.removeObject(forKey: pagesKey)
    }

    // MARK: Courses and words

    /// What was opened today, of one kind.
    static func opened(_ kind: Kind) -> [String] {
        fresh()
        return UserDefaults.standard.stringArray(forKey: kind.key) ?? []
    }

    /// Opens one more, or says no: what was opened today, or read before,
    /// stays open.
    static func open(_ kind: Kind, id: String, read: Bool) -> Bool {
        let before = opened(kind)
        if read || before.contains(id) { return true }
        guard before.count < kind.perDay else { return false }
        UserDefaults.standard.set(before + [id], forKey: kind.key)
        return true
    }

    /// The same for a lesson: a word is a word, everything else a course.
    static func open(_ lesson: Lesson) -> Bool {
        open(lesson.kind == .word ? .word : .course, id: lesson.id, read: LessonProgress.read.contains(lesson.id))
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
        defaults.removeObject(forKey: Kind.course.key)
        defaults.removeObject(forKey: Kind.word.key)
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

// MARK: - What the offer says when a day's count is spent

/// A limit of the day, reached: the offer opens with its own words.
enum DailyLimit: String, Identifiable {
    case feed, course, word

    var id: String { rawValue }

    /// Keys of the strings files.
    var pitch: String {
        switch self {
        case .feed: return "You've reached today's limit. Unlock everything!"
        case .course: return "You've read today's free lesson. Unlock every speech, quote and expression!"
        case .word: return "You've read today's two free words. Unlock them all!"
        }
    }

    var art: [String] {
        switch self {
        case .feed: return ["iso_debate", "iso_unlock", "iso_words"]
        case .course: return ["iso_debate", "obj_bubble", "iso_medal_expression"]
        case .word: return ["iso_words", "obj_openbook", "obj_quill"]
        }
    }

    var source: String { "limit_\(rawValue)" }
}

extension View {
    /// Opens the offer over the page when a limit of the day is reached.
    func dailyLimitOffer(_ limit: Binding<DailyLimit?>) -> some View {
        fullScreenCover(item: limit) { reached in
            OfferView(onContinue: { limit.wrappedValue = nil }, source: reached.source, limit: reached)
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
            Text(tr(DailyLimit.feed.pitch))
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
