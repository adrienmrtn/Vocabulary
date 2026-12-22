import SwiftUI
import UserNotifications

/// When the free trial ends, as the home page says it: the day before, then on
/// its last day. Nothing earlier, nothing once it is over.
enum TrialNotice: Equatable {
    case tomorrow
    case today

    static func at(_ end: Date?, now: Date = Date(), calendar: Calendar = .current) -> TrialNotice? {
        guard let end, end > now else { return nil }
        let days = calendar.dateComponents([.day], from: calendar.startOfDay(for: now),
                                           to: calendar.startOfDay(for: end)).day ?? 0
        switch days {
        case 0: return .today
        case 1: return .tomorrow
        default: return nil
        }
    }
}

/// The end of the free trial, said in the app as well as by the notification
/// of `TrialReminder` (which needs a permission): a
/// card under the top bar of the home page, the day before the trial ends and
/// on its last day, with the way to the App Store's subscription settings.
/// Closed, it stays away until the next day.
struct TrialEndingBanner: View {
    @ObservedObject private var subscriptions = Subscriptions.shared
    /// The day (counted from the era) the member last closed the card.
    @AppStorage("trialBannerClosedDay") private var closedDay = 0
    @Environment(\.openURL) private var openURL

    private static let manageURL = URL(string: "https://apps.apple.com/account/subscriptions")!

    var body: some View {
        // Read again each minute, so "tomorrow" turns into "today" while the app is open.
        TimelineView(.periodic(from: .now, by: 60)) { context in
            if let notice = TrialNotice.at(subscriptions.trialEndsAt, now: context.date),
               closedDay != Self.day(context.date) {
                card(notice)
                    .transition(.move(edge: .top).combined(with: .opacity))
                    .onAppear {
                        Analytics.track("trial_banner_viewed", ["when": notice == .today ? "today" : "tomorrow"])
                    }
            }
        }
        .animation(.spring(response: 0.45, dampingFraction: 0.85), value: closedDay)
    }

    private func card(_ notice: TrialNotice) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: "hourglass")
                .font(.system(size: 16, weight: .semibold))
                .foregroundStyle(.white)
                .frame(width: 40, height: 40)
                .background(Circle().fill(Color.brandBlue))
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 4) {
                Text(tr(notice == .today ? "Your free trial ends today" : "Your free trial ends tomorrow"))
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundStyle(Color.ink)
                Text(tr(notice == .today
                        ? "Your Bovary subscription starts today. You can cancel anytime in your App Store settings."
                        : "Your Bovary subscription starts tomorrow. You can cancel anytime in your App Store settings."))
                    .font(.system(size: 13))
                    .foregroundStyle(Color.muted)
                    .fixedSize(horizontal: false, vertical: true)
                Button {
                    Haptics.tap()
                    Analytics.track("trial_banner_manage", [:])
                    openURL(Self.manageURL)
                } label: {
                    Text(tr("Manage"))
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(Color.brandBlue)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 6)
                        .background(Capsule().fill(Color.blueTint))
                }
                .buttonStyle(.plain)
                .padding(.top, 4)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            Button {
                Haptics.tap()
                Analytics.track("trial_banner_closed", [:])
                closedDay = Self.day(Date())
            } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 12, weight: .bold))
                    .foregroundStyle(Color.muted)
                    .frame(width: 32, height: 32)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(tr("Close"))
        }
        .padding(14)
        .background(RoundedRectangle(cornerRadius: 22, style: .continuous).fill(Color.white))
        .shadow(color: Color.ink.opacity(0.12), radius: 14, y: 6)
    }

    private static func day(_ date: Date) -> Int {
        Calendar.current.ordinality(of: .day, in: .era, for: date) ?? 0
    }
}

/// The notification promised at the end of the onboarding: the day before the
/// free trial ends. It is planned once the trial has started, planned again
/// when its end or the language changes, and removed when the member cancels.
enum TrialReminder {
    static let identifier = "trial-end"

    /// When to say it: a little more than a day before the end, so there is
    /// still time to cancel, and never at night. Nil once it is too late.
    static func moment(before end: Date, now: Date = Date(), calendar: Calendar = .current) -> Date? {
        var fire = end.addingTimeInterval(-25 * 3600)
        let hour = calendar.component(.hour, from: fire)
        if hour < 9 {
            // The evening before, rather than in the middle of the night.
            let day = calendar.date(byAdding: .day, value: -1, to: fire) ?? fire
            fire = calendar.date(bySettingHour: 20, minute: 0, second: 0, of: day) ?? fire
        } else if hour >= 21 {
            fire = calendar.date(bySettingHour: 20, minute: 30, second: 0, of: fire) ?? fire
        }
        return fire > now.addingTimeInterval(60) ? fire : nil
    }

    static func plan(_ end: Date? = Subscriptions.shared.trialEndsAt) {
        let center = UNUserNotificationCenter.current()
        guard let end, let fire = moment(before: end) else {
            center.removePendingNotificationRequests(withIdentifiers: [identifier])
            return
        }
        let content = UNMutableNotificationContent()
        if TrialNotice.at(end, now: fire) == .tomorrow {
            content.title = tr("Your free trial ends tomorrow")
            content.body = tr("Your Bovary subscription starts tomorrow. You can cancel anytime in your App Store settings.")
        } else {
            content.title = tr("Your free trial is ending soon")
            content.body = tr("No commitment. Cancel anytime.")
        }
        content.sound = .default
        let parts = Calendar.current.dateComponents([.year, .month, .day, .hour, .minute], from: fire)
        // Without the permission iOS keeps nothing: the card of the home page says it.
        center.add(UNNotificationRequest(identifier: identifier, content: content,
                                         trigger: UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)))
    }

    static func refused() async -> Bool {
        await UNUserNotificationCenter.current().notificationSettings().authorizationStatus == .denied
    }

    /// Asks iOS once. This permission is for the end of the trial only: the
    /// daily words stay off until the member turns them on.
    static func requestPermission(then completion: @escaping () -> Void) {
        let center = UNUserNotificationCenter.current()
        center.getNotificationSettings { settings in
            guard settings.authorizationStatus == .notDetermined else {
                DispatchQueue.main.async(execute: completion)
                return
            }
            UserDefaults.standard.set(false, forKey: Notifications.wordsKey)
            center.requestAuthorization(options: [.alert, .sound, .badge]) { granted, _ in
                Analytics.track("trial_reminder_permission", ["granted": granted])
                DispatchQueue.main.async {
                    plan()
                    completion()
                }
            }
        }
    }
}
