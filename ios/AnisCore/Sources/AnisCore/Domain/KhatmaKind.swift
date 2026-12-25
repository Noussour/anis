import Foundation

/// What a khatma is made for. In the names of the code a "night" is one part of the plan, also for a day of `daily`.
/// The rules are in docs/planner.md. The order is the one of the form.
public enum KhatmaKind: String, CaseIterable, Sendable {
    /// Read on ordinary days, for as long as the person wants. It has no rak'at.
    case daily = "DAILY"
    /// Recited in prayer. People pray after midnight, so a night lasts until noon the next day.
    case tarawih = "TARAWIH"

    /// The numbers of nights a person may choose.
    public var nightRange: ClosedRange<Int> { self == .daily ? 1...366 : 1...30 }
    /// The last night that can be recited. The ones after the plan are a reserve.
    public var lastNight: Int { self == .daily ? 999 : 30 }
    public var rakaatRange: ClosedRange<Int> { self == .daily ? 1...1 : 2...40 }
    public var defaultNights: Int { self == .daily ? 30 : 29 }
    public var defaultRakaat: Int { self == .daily ? 1 : 8 }

    /// The kind that a new khatma proposes: tarawih only when Ramadan is near, or here.
    public static func usual(on day: Day) -> KhatmaKind {
        var calendar = Calendar(identifier: .islamicUmmAlQura)
        calendar.timeZone = .gmt
        let shabanAndRamadan = 8...9
        return shabanAndRamadan.contains(calendar.component(.month, from: day.startInUTC)) ? .tarawih : .daily
    }

    /// The date that this instant belongs to.
    public func day(at instant: Date, secondsFromUTC: Int) -> Day {
        let firstHour = self == .daily ? 0 : 12
        return Day(instant.addingTimeInterval(Double(-firstHour * 3600)), secondsFromUTC: secondsFromUTC)
    }
}

extension PrayerDraft {
    /// Tarawih has two rak'at at least, and a day of reading is one part. Verses that a person chose are for a prayer.
    public var kind: KhatmaKind { night.rakaaEnds.count == 1 && night.rakaaStarts == nil ? .daily : .tarawih }

    /// Where a day of reading probably stopped: its end, or the verse before the first one on the screen. It is an
    /// estimate, so the person confirms it.
    public var readUntil: Int { rakaat > 0 ? night.end : min(night.start + row, night.end) }
}
