import Foundation
// Rings each day of the coming 60 days exactly once, whatever the date and the hour.
var cal = Calendar(identifier: .gregorian); cal.timeZone = TimeZone(identifier: "Europe/Paris")!
var bad = 0
for start in stride(from: 0, to: 400, by: 1) { for hour in [7, 12] { for known in [0, 1, 14] {
    let now = cal.date(byAdding: .hour, value: hour, to: cal.date(byAdding: .day, value: start, to: cal.date(from: DateComponents(year: 2026, month: 12, day: 28))!)!)!
    let today = cal.startOfDay(for: now)
    let days = (0..<known).map { cal.date(byAdding: .day, value: $0, to: today)! }
    let items = ReminderPlan.items(days: days, minutes: 9 * 60, now: now, timeZone: cal.timeZone)
    if items.count > 60 { bad += 1; print("too many", items.count) }
    var rings: [Date: Int] = [:]
    let end = cal.date(byAdding: .day, value: 60, to: today)!
    for item in items {
        var from = now
        while true {
            guard let next = cal.nextDate(after: from, matching: item.date, matchingPolicy: .strict), next < end else { break }
            rings[cal.startOfDay(for: next), default: 0] += 1; from = next
            if !item.repeats { break }
        }
    }
    for d in 0..<60 {
        let day = cal.date(byAdding: .day, value: d, to: today)!
        let want = d == 0 && hour == 12 ? 0 : 1
        if rings[day, default: 0] != want { bad += 1; if bad < 20 { print("start", now, "known", known, "day", d, "rings", rings[day, default: 0]) } }
    }
} } }
print("PLAN CHECK bad", bad)
exit(bad == 0 ? 0 : 1)
