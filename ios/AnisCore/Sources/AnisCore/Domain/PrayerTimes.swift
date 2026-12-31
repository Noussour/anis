import Foundation

/// The lines of the prayer times, in the order of the day. Sunrise is a time, not a prayer.
public enum Prayer: String, CaseIterable, Sendable {
    case fajr, sunrise, dhuhr, asr, maghrib, isha
}

/// Capital of a wilaya. The code is the number of the wilaya, two digits.
public struct City: Decodable, Equatable, Hashable, Identifiable, Sendable {
    /// Algiers, until the person chooses.
    public static let defaultCode = "16"

    public let code: String
    public let arabic: String
    public let english: String
    public let latitude: Double
    public let longitude: Double
    /// Degrees from magnetic to true north, positive to the east. World Magnetic Model 2025, for February 2027.
    public let declination: Double

    public var id: String { code }

    private enum CodingKeys: String, CodingKey {
        case code, latitude, longitude, declination
        case arabic = "ar"
        case english = "en"
    }
}

/// Values of shared/spec/prayer.json.
public struct PrayerMethod: Decodable, Equatable, Sendable {
    public let utcOffsetHours: Double
    public let fajrAngle: Double
    public let ishaAngle: Double
    public let asrShadow: Double
    public let maghribOffsetMinutes: Double
    private let status: String

    public var isVerified: Bool { status == "verified" }
    /// Algeria keeps the same offset all year.
    public var secondsFromUTC: Int { Int((utcOffsetHours * 3600).rounded()) }
}

/// Prayer times of one day, in minutes after midnight. Same formulas as shared/reference/prayer.py, from
/// https://praytimes.org/calculation. shared/fixtures/prayer.json proves them.
public struct PrayerTimes: Equatable, Sendable {
    /// Refraction and half of the sun's disc, in degrees.
    private static let horizon = 0.833
    private static let day2000 = 10_957

    private let minutes: [Prayer: Int]

    public subscript(prayer: Prayer) -> Int { minutes[prayer] ?? 0 }

    public init(day: Day, latitude: Double, longitude: Double, method: PrayerMethod) {
        let sun = Sun(
            midnight: Double(day.number - Self.day2000) - 0.5, latitude: latitude, longitude: longitude,
            utcOffset: method.utcOffsetHours)
        func nearest(_ hours: Double) -> Int { Self.clock((hours * 60 + 0.5).rounded(.down)) }
        let sunset = sun.hour(near: 18, side: 1) { _ in -Self.horizon }
        minutes = [
            .fajr: nearest(sun.hour(near: 5, side: -1) { _ in -method.fajrAngle }),
            .sunrise: nearest(sun.hour(near: 6, side: -1) { _ in -Self.horizon }),
            .dhuhr: nearest(sun.hour(near: 12, side: 0) { _ in 0 }),
            .asr: nearest(
                sun.hour(near: 15, side: 1) { Self.asrAltitude(latitude - $0, shadow: method.asrShadow) }),
            // Never early: people break their fast at Maghrib.
            .maghrib: Self.clock((sunset * 60 + method.maghribOffsetMinutes).rounded(.up)),
            .isha: nearest(sun.hour(near: 19, side: 1) { _ in -method.ishaAngle }),
        ]
    }

    /// Height of the sun when a shadow reaches `shadow` times its object, plus the noon shadow.
    private static func asrAltitude(_ noonDistance: Double, shadow: Double) -> Double {
        atan(1 / (shadow + tan(abs(noonDistance).radians))).degrees
    }

    private static func clock(_ minutes: Double) -> Int {
        let whole = Int(minutes) % 1440
        return whole < 0 ? whole + 1440 : whole
    }
}

/// The sun over one place on one day. `midnight` counts days from 2000-01-01 12:00 UTC.
private struct Sun {
    let midnight, latitude, longitude, utcOffset: Double

    /// `side` is -1 before noon, 1 after noon and 0 for noon itself.
    func hour(near guess: Double, side: Double, altitude: (_ declination: Double) -> Double) -> Double {
        var hour = guess
        // The sun moves during the day, so its place is computed again at the time found.
        for _ in 0..<3 {
            let day = midnight + (hour - utcOffset) / 24
            let anomaly = (357.529 + 0.98560028 * day).radians
            let mean = 280.459 + 0.98564736 * day
            let ecliptic = (mean + 1.915 * sin(anomaly) + 0.020 * sin(2 * anomaly)).radians
            let tilt = (23.439 - 0.00000036 * day).radians
            let declination = asin(sin(tilt) * sin(ecliptic))
            let ascension = atan2(cos(tilt) * sin(ecliptic), cos(ecliptic)).degrees
            let equation = ((mean - ascension) / 15 + 12).wrapped(by: 24) - 12
            let noon = 12 + utcOffset - longitude / 15 - equation
            hour = noon + side * fromNoon(altitude(declination.degrees).radians, declination: declination)
        }
        return hour
    }

    private func fromNoon(_ altitude: Double, declination: Double) -> Double {
        let phi = latitude.radians
        return acos((sin(altitude) - sin(phi) * sin(declination)) / (cos(phi) * cos(declination))).degrees / 15
    }
}

/// Answers "what comes next" for one city, at the hour of that city whatever the phone says.
public struct PrayerClock: Sendable {
    /// The moment when a prayer starts.
    public struct Start: Equatable, Sendable {
        public let prayer: Prayer
        public let start: Date

        /// Whole minutes since the start. 0 in the first one, when it is "now".
        public func minutes(since now: Date) -> Int { Int((now.timeIntervalSince(start) / 60).rounded(.down)) }
        /// Whole minutes until the start. Never 0 before it, which would mean "now".
        public func minutes(until now: Date) -> Int { Int((start.timeIntervalSince(now) / 60).rounded(.up)) }
    }

    public let city: City
    public let method: PrayerMethod

    public init(city: City, method: PrayerMethod) {
        self.city = city
        self.method = method
    }

    public func today(at instant: Date) -> Day { Day(instant, secondsFromUTC: method.secondsFromUTC) }

    public func times(on day: Day) -> PrayerTimes {
        PrayerTimes(day: day, latitude: city.latitude, longitude: city.longitude, method: method)
    }

    public func start(of prayer: Prayer, on day: Day) -> Date {
        instant(day, minutes: times(on: day)[prayer])
    }

    /// Sunrise is skipped: it is not a prayer.
    public func next(after instant: Date) -> Start {
        var day = today(at: instant)
        while true {
            let times = times(on: day)
            for prayer in Prayer.allCases where prayer != .sunrise {
                let start = self.instant(day, minutes: times[prayer])
                if start > instant { return Start(prayer: prayer, start: start) }
            }
            day = day + 1
        }
    }

    /// The prayer that started last, maybe yesterday. Sunrise is skipped here too.
    public func last(before instant: Date) -> Start {
        var day = today(at: instant)
        while true {
            let times = times(on: day)
            for prayer in Prayer.allCases.reversed() where prayer != .sunrise {
                let start = self.instant(day, minutes: times[prayer])
                if start <= instant { return Start(prayer: prayer, start: start) }
            }
            day = day + -1
        }
    }

    /// The prayer whose time it is. Nil between sunrise and Dhuhr, when only voluntary prayers are left. The night until
    /// Fajr belongs to Isha.
    public func current(at instant: Date) -> Prayer? {
        let day = today(at: instant)
        let times = times(on: day)
        let begun = Prayer.allCases.last { self.instant(day, minutes: times[$0]) <= instant } ?? .isha
        return begun == .sunrise ? nil : begun
    }

    /// The next moments that are `lead` minutes before an Isha.
    public func reminders(after instant: Date, lead: Int, count: Int) -> [Date] {
        let today = today(at: instant)
        return (0...count).lazy
            .map { start(of: .isha, on: today + $0).addingTimeInterval(Double(-lead * 60)) }
            .filter { $0 > instant }
            .prefix(count)
            .map(\.self)
    }

    /// Part of the day already gone, from 0 at midnight to 1.
    public func dayFraction(at instant: Date) -> Double {
        instant.timeIntervalSince(today(at: instant).startInUTC.addingTimeInterval(Double(-method.secondsFromUTC)))
            / 86_400
    }

    private func instant(_ day: Day, minutes: Int) -> Date {
        day.startInUTC.addingTimeInterval(Double(minutes * 60 - method.secondsFromUTC))
    }
}

extension Double {
    var radians: Double { self * .pi / 180 }
    var degrees: Double { self * 180 / .pi }
    func wrapped(by size: Double) -> Double { self - size * (self / size).rounded(.down) }
}
