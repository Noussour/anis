import Foundation

/// The lines of the prayer times, in the order of the day. Sunrise is a time, not a prayer.
public enum Prayer: String, CaseIterable, Sendable {
    case fajr, sunrise, dhuhr, asr, maghrib, isha
}

/// A city of the prayer times. In Algeria it is the capital of a wilaya, and the code is the number of the wilaya, two
/// digits. Elsewhere the code is the number of GeoNames.
public struct City: Equatable, Hashable, Identifiable, Sendable {
    /// Algiers, until the person chooses.
    public static let defaultCode = "16"

    public let code: String
    public let arabic: String
    public let english: String
    public let french: String
    /// Two letters, ISO 3166.
    public let country: String
    public let timeZone: TimeZone
    public let latitude: Double
    public let longitude: Double
    /// Degrees from magnetic to true north, positive to the east. World Magnetic Model 2025, for February 2027.
    public let declination: Double

    public var id: String { code }

    /// Seconds from UTC at noon of this day: the clocks change at night, before Fajr.
    func secondsFromUTC(on day: Day) -> Int {
        let noon = day.startInUTC.addingTimeInterval(43_200)
        let near = timeZone.secondsFromGMT(for: noon)
        return timeZone.secondsFromGMT(for: noon.addingTimeInterval(Double(-near)))
    }
}

/// How one country computes the times, from shared/spec/prayer.json.
public struct PrayerMethod: Decodable, Equatable, Sendable {
    let fajrAngle: Double
    /// Nil when Maghrib is at sunset.
    let maghribAngle: Double?
    let maghribOffsetMinutes: Double
    /// Nil when Isha is some minutes after Maghrib.
    let ishaAngle: Double?
    let ishaMinutes: Double?
    let ishaMinutesInRamadan: Double?
    let asrShadow: Double
}

/// Prayer times of one day, in minutes after the midnight that starts it. Far from the equator, Isha can be after the
/// next midnight. Same formulas as shared/reference/prayer.py, from https://praytimes.org/calculation.
/// shared/fixtures/prayer.json proves them.
public struct PrayerTimes: Equatable, Sendable {
    /// Refraction and half of the sun's disc, in degrees.
    private static let horizon = 0.833
    /// The sun rises and sets every day of the year up to this latitude.
    private static let farthest = 65.0
    private static let day2000 = 10_957

    private let minutes: [Prayer: Int]

    public subscript(prayer: Prayer) -> Int { minutes[prayer] ?? 0 }

    public init(day: Day, city: City, method: PrayerMethod) {
        var sun = Sun(
            midnight: Double(day.number - Self.day2000) - 0.5, latitude: city.latitude, longitude: city.longitude,
            utcOffset: Double(city.secondsFromUTC(on: day)) / 3600)
        func edge(_ side: Double) -> Double { sun.hour(near: side < 0 ? 6 : 18, side: side) { _ in -Self.horizon } }
        if (edge(-1) + edge(1)).isNaN {
            // The sun does not rise or set on this day, so the day of the nearest place where it does is used.
            sun.latitude = city.latitude < 0 ? -Self.farthest : Self.farthest
        }
        let (sunrise, sunset, latitude) = (edge(-1), edge(1), sun.latitude)
        let night = 24 - (sunset - sunrise)
        /// Far from the equator the sky may stay bright all night. Then the twilight is a part of the night.
        func twilight(_ side: Double, _ angle: Double) -> Double {
            let hour = sun.hour(near: side < 0 ? 5 : 19, side: side) { _ in -angle }
            let (edge, longest) = (side < 0 ? sunrise : sunset, angle / 60 * night)
            return abs(hour - edge) <= longest ? hour : edge + side * longest  // A comparison with NaN is false.
        }
        let dusk = method.maghribAngle.map { angle in sun.hour(near: 18, side: 1) { _ in -angle } } ?? sunset
        let maghrib = (dusk.isNaN ? sunset : dusk) + method.maghribOffsetMinutes / 60
        let after = day.isInRamadan ? method.ishaMinutesInRamadan : method.ishaMinutes
        let isha = after.map { maghrib + $0 / 60 } ?? twilight(1, method.ishaAngle ?? 0)
        func nearest(_ hours: Double) -> Int { Int((hours * 60 + 0.5).rounded(.down)) }
        minutes = [
            .fajr: nearest(twilight(-1, method.fajrAngle)),
            .sunrise: nearest(sunrise),
            .dhuhr: nearest(sun.hour(near: 12, side: 0) { _ in 0 }),
            .asr: nearest(
                sun.hour(near: 15, side: 1) { Self.asrAltitude(latitude - $0, shadow: method.asrShadow) }),
            // Never early: people break their fast at Maghrib.
            .maghrib: Int((maghrib * 60).rounded(.up)),
            .isha: nearest(isha),
        ]
    }

    /// Height of the sun when a shadow reaches `shadow` times its object, plus the noon shadow.
    private static func asrAltitude(_ noonDistance: Double, shadow: Double) -> Double {
        atan(1 / (shadow + tan(abs(noonDistance).radians))).degrees
    }
}

/// The sun over one place on one day. `midnight` counts days from 2000-01-01 12:00 UTC.
private struct Sun {
    let midnight: Double
    var latitude: Double
    let longitude, utcOffset: Double

    /// `side` is -1 before noon, 1 after noon and 0 for noon itself. NaN for never.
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

    public func today(at instant: Date) -> Day {
        Day(instant, secondsFromUTC: city.timeZone.secondsFromGMT(for: instant))
    }

    public func times(on day: Day) -> PrayerTimes {
        PrayerTimes(day: day, city: city, method: method)
    }

    public func start(of prayer: Prayer, on day: Day) -> Date {
        start(of: prayer, on: day, times(on: day))
    }

    func start(of prayer: Prayer, on day: Day, _ times: PrayerTimes) -> Date { instant(day, minutes: times[prayer]) }

    /// Sunrise is skipped: it is not a prayer.
    public func next(after instant: Date) -> Start {
        // From yesterday, whose Isha may be after midnight.
        var day = today(at: instant) + -1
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
    public func last(before instant: Date) -> Start { last(before: instant) { $0 != .sunrise } }

    private func last(before instant: Date, where isWanted: (Prayer) -> Bool) -> Start {
        var day = today(at: instant)
        while true {
            let times = times(on: day)
            for prayer in Prayer.allCases.reversed() where isWanted(prayer) {
                let start = self.instant(day, minutes: times[prayer])
                if start <= instant { return Start(prayer: prayer, start: start) }
            }
            day = day + -1
        }
    }

    /// The prayer whose time it is. Nil between sunrise and Dhuhr, when only voluntary prayers are left. The night until
    /// Fajr belongs to Isha.
    public func current(at instant: Date) -> Prayer? {
        let begun = last(before: instant) { _ in true }.prayer
        return begun == .sunrise ? nil : begun
    }

    /// Part of the day already gone, from 0 at midnight to 1.
    public func dayFraction(at instant: Date) -> Double {
        instant.timeIntervalSince(self.instant(today(at: instant), minutes: 0)) / 86_400
    }

    private func instant(_ day: Day, minutes: Int) -> Date {
        day.startInUTC.addingTimeInterval(Double(minutes * 60 - city.secondsFromUTC(on: day)))
    }
}

extension Double {
    var radians: Double { self * .pi / 180 }
    var degrees: Double { self * 180 / .pi }
    func wrapped(by size: Double) -> Double { self - size * (self / size).rounded(.down) }
}
