import SwiftUI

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

/// The end of the free trial, said in the app (it is not a notification): a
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
