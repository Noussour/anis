import AnisCore
import Foundation
import UserNotifications

/// The reminder before tarawih (FR-061). Isha moves every day, so each evening has its own notification. The next
/// month is planned again each time the app opens.
enum Reminder {
    private static let evenings = 30

    /// Asks the system once. False when the person refused.
    static func isAllowed() async -> Bool {
        (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])) ?? false
    }

    static func plan(_ clock: PrayerClock, lead: Int?) async {
        let center = UNUserNotificationCenter.current()
        center.removeAllPendingNotificationRequests()
        guard let lead else { return }
        for date in clock.reminders(after: .now, lead: lead, count: evenings) {
            let isha = date.addingTimeInterval(Double(lead * 60)).formatted(clock.timeFormat)
            let content = UNMutableNotificationContent()
            content.title = String(localized: "reminder.notification \(isha)")
            content.body = String(localized: "reminder.notificationBody")
            content.sound = .default
            let parts = Calendar.current.dateComponents([.year, .month, .day, .hour, .minute], from: date)
            let trigger = UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)
            try? await center.add(
                UNNotificationRequest(
                    identifier: "isha \(clock.today(at: date).isoText)", content: content, trigger: trigger))
        }
    }
}
