import AnisCore
import Foundation
import UserNotifications

/// The notifications of the prayers: at their start (FR-062), and some minutes before (FR-061). The times move every
/// day, so each one is planned alone. They are planned again each time the app opens.
enum Announcements {
    /// The system keeps no more for one app.
    private static let limit = 64
    private static let presenter = Presenter()

    /// Asks the system once. False when the person refused.
    static func isAllowed() async -> Bool {
        (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])) ?? false
    }

    /// Also shows them while the app is open, but never during a prayer, which stays silent (FR-056).
    static func present(unless isPraying: @escaping () -> Bool) {
        presenter.isPraying = isPraying
        UNUserNotificationCenter.current().delegate = presenter
    }

    /// Stops an adhan that is still heard, before a prayer.
    static func hush() { UNUserNotificationCenter.current().removeAllDeliveredNotifications() }

    /// `sounds` are the files of the calls that have an adhan. The others have the usual sound of the phone.
    static func plan(
        _ clock: PrayerClock, of calls: Set<Call>, leads: [Call: Int], sounds: [Call: String], locale: Locale
    ) async {
        let center = UNUserNotificationCenter.current()
        center.removeAllPendingNotificationRequests()
        let next = clock.announcements(after: .now, of: calls, leads: leads, count: limit)
        for (number, announcement) in next.enumerated() {
            guard !Task.isCancelled else { return }
            let name = String(localized: announcement.call.name)
            let content = UNMutableNotificationContent()
            content.title = String(
                localized: "adhan.notification \(name) \(announcement.start.formatted(clock.timeFormat))")
            // A reminder is not an adhan.
            let file = announcement.lead > 0 ? nil : sounds[announcement.call]
            content.sound = file.map { UNNotificationSound(named: .init($0)) } ?? .default
            if number == next.count - 1 {
                // Nothing comes after this one until the app opens.
                content.body = String(localized: "adhan.last")
            } else if announcement.lead > 0 {
                let lead = PrayerClock.duration(announcement.lead, in: locale)
                content.body = String(localized: "reminders.before \(lead) \(name)")
            } else {
                content.body = clock.city.name(in: locale)
            }
            let parts = Calendar.current.dateComponents(
                [.year, .month, .day, .hour, .minute], from: announcement.moment)
            let trigger = UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)
            let day = clock.today(at: announcement.start).isoText
            try? await center.add(
                UNNotificationRequest(
                    identifier: "\(day) \(announcement.call.rawValue) \(announcement.lead)", content: content,
                    trigger: trigger))
        }
    }
}

private final class Presenter: NSObject, UNUserNotificationCenterDelegate {
    var isPraying: () -> Bool = { false }

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter, willPresent notification: UNNotification
    )
        async -> UNNotificationPresentationOptions
    {
        await MainActor.run { isPraying() } ? [] : [.banner, .list, .sound]
    }
}
