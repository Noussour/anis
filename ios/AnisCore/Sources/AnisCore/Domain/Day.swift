import Foundation

/// A date of the civil calendar, without an hour or a time zone. The database stores it as `2027-02-08`.
public struct Day: Hashable, Comparable, Sendable {
    /// Days since 1970-01-01.
    public let number: Int

    public init(number: Int) {
        self.number = number
    }

    /// The civil date of an instant, for someone whose clock is this far from UTC.
    public init(_ instant: Date, secondsFromUTC: Int) {
        number = Int(((instant.timeIntervalSince1970 + Double(secondsFromUTC)) / 86_400).rounded(.down))
    }

    public init?(iso text: String) {
        let parts = text.split(separator: "-", omittingEmptySubsequences: false)
        guard parts.map(\.count) == [4, 2, 2], let date = try? Date(text, strategy: Self.iso) else { return nil }
        self.init(date, secondsFromUTC: 0)
    }

    public var isoText: String { startInUTC.formatted(Self.iso) }

    /// Midnight UTC of this date. Format it with the UTC time zone.
    public var startInUTC: Date { Date(timeIntervalSince1970: Double(number) * 86_400) }

    /// In the Umm al-Qura calendar.
    var hijriMonth: Int {
        var calendar = Calendar(identifier: .islamicUmmAlQura)
        calendar.timeZone = .gmt
        return calendar.component(.month, from: startInUTC)
    }

    var isInRamadan: Bool { hijriMonth == 9 }

    public static func < (one: Day, two: Day) -> Bool { one.number < two.number }
    public static func + (day: Day, days: Int) -> Day { Day(number: day.number + days) }
    public static func - (one: Day, two: Day) -> Int { one.number - two.number }

    private static let iso = Date.ISO8601FormatStyle(timeZone: .gmt).year().month().day()
}
