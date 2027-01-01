import Foundation

/// What can be announced, in the order of the day. Each one has its own choices (FR-061, FR-062).
public enum Call: String, CaseIterable, Sendable {
    case fajr, sunrise, dhuhr
    /// Takes the place of Dhuhr on Friday.
    case jumuah
    case asr, maghrib, isha

    /// Sunrise is the end of Fajr, not a prayer. It keeps its own choice, and has no reminder.
    public static let prayers = allCases.filter { $0 != .sunrise }

    public init(_ prayer: Prayer, on day: Day) {
        switch prayer {
        case .fajr: self = .fajr
        case .sunrise: self = .sunrise
        case .dhuhr: self = day.isFriday ? .jumuah : .dhuhr
        case .asr: self = .asr
        case .maghrib: self = .maghrib
        case .isha: self = .isha
        }
    }
}

/// One notification: at the start of a prayer, or some minutes before it.
public struct Announcement: Equatable, Sendable {
    public let call: Call
    public let start: Date
    /// Minutes before the start. 0 for the start itself.
    public let lead: Int

    public var moment: Date { start.addingTimeInterval(Double(-lead * 60)) }
}

extension PrayerClock {
    /// The next notifications, at most `count` of them, in the order of time. `leads` has the minutes before each prayer.
    public func announcements(after instant: Date, of calls: Set<Call>, leads: [Call: Int], count: Int)
        -> [Announcement]
    {
        let leads = leads.filter { $0.key != .sunrise && $0.value > 0 }
        guard !calls.isEmpty || !leads.isEmpty else { return [] }
        var found: [Announcement] = []
        // From yesterday, whose Isha may be after midnight.
        var day = today(at: instant) + -1
        while found.count < count {
            let times = times(on: day)
            for prayer in Prayer.allCases {
                let call = Call(prayer, on: day)
                let start = self.start(of: prayer, on: day, times)
                if let lead = leads[call] { found.append(Announcement(call: call, start: start, lead: lead)) }
                if calls.contains(call) { found.append(Announcement(call: call, start: start, lead: 0)) }
            }
            found.removeAll { $0.moment <= instant }
            day = day + 1
        }
        return Array(found.sorted { $0.moment < $1.moment }.prefix(count))
    }
}

extension Day {
    /// 1970-01-01 was a Thursday.
    var isFriday: Bool { ((number % 7) + 7) % 7 == 1 }
}
