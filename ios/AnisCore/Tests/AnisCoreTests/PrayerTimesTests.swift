import Foundation
import Testing

@testable import AnisCore

/// FR-060, FR-061, FR-064.
struct PrayerTimesTests {
    struct Case: Decodable, Sendable {
        let city, date: String
        let minutes: [String: Int]
    }

    @Test(arguments: try Shared.fixture("prayer", as: [Case].self))
    func matchesTheReference(_ expected: Case) throws {
        let clock = PrayerClock(city: PrayerSpec.city(expected.city), method: PrayerSpec.method)
        let times = clock.times(on: try #require(Day(iso: expected.date)))
        for prayer in Prayer.allCases {
            #expect(times[prayer] == expected.minutes[prayer.rawValue], "\(prayer)")
        }
    }

    private let algiers = PrayerClock(city: PrayerSpec.city("16"), method: PrayerSpec.method)

    @Test func findsTheNextPrayerAcrossMidnightAndSkipsSunrise() throws {
        // On 2027-02-08 in Algiers: Fajr 6:16, sunrise 7:44, Dhuhr 13:02, Isha 19:43, one hour ahead of UTC.
        #expect(algiers.next(after: try utc("2027-02-08T05:30:00Z")).prayer == .dhuhr)
        let next = algiers.next(after: try utc("2027-02-08T21:00:00Z"))
        #expect(next.prayer == .fajr)
        #expect(algiers.today(at: next.start).isoText == "2027-02-09")
        #expect(algiers.today(at: try utc("2027-02-08T23:30:00Z")).isoText == "2027-02-09")
    }

    @Test(arguments: [
        ("2027-02-08T03:00:00Z", Prayer.isha), ("2027-02-08T05:15:00Z", .isha), ("2027-02-08T05:16:00Z", .fajr),
        ("2027-02-08T06:43:00Z", .fajr), ("2027-02-08T06:44:00Z", nil), ("2027-02-08T12:01:00Z", nil),
        ("2027-02-08T12:02:00Z", .dhuhr), ("2027-02-08T18:42:00Z", .maghrib), ("2027-02-08T23:30:00Z", .isha),
    ])
    func knowsWhichPrayerItIs(_ time: String, _ prayer: Prayer?) throws {
        #expect(algiers.current(at: try utc(time)) == prayer)
    }

    /// AC-081-7, with the same hours.
    @Test(arguments: [
        ("2027-02-08T03:00:00Z", SkyHour.night), ("2027-02-08T05:15:00Z", .night), ("2027-02-08T05:16:00Z", .dawn),
        ("2027-02-08T06:43:00Z", .dawn), ("2027-02-08T06:44:00Z", .day), ("2027-02-08T12:02:00Z", .day),
        ("2027-02-08T15:30:00Z", .day), ("2027-02-08T18:42:00Z", .dusk), ("2027-02-08T18:43:00Z", .night),
    ])
    func theSkyFollowsThePrayer(_ time: String, _ sky: SkyHour) throws {
        #expect(SkyHour(algiers.current(at: try utc(time))) == sky)
    }

    /// AC-064-1. The last prayer stays Fajr after sunrise, and Isha after midnight.
    @Test(arguments: [
        ("2027-02-08T03:00:00Z", Prayer.isha, "2027-02-07"), ("2027-02-08T05:16:00Z", .fajr, "2027-02-08"),
        ("2027-02-08T08:00:00Z", .fajr, "2027-02-08"), ("2027-02-08T18:42:00Z", .maghrib, "2027-02-08"),
        ("2027-02-08T23:30:00Z", .isha, "2027-02-08"),
    ])
    func findsTheLastPrayerAcrossMidnightAndSkipsSunrise(_ time: String, _ prayer: Prayer, _ day: String) throws {
        let last = algiers.last(before: try utc(time))
        #expect(last.prayer == prayer)
        #expect(algiers.today(at: last.start).isoText == day)
    }

    /// AC-064-1
    @Test func countsWholeMinutesOnBothSidesOfAStart() throws {
        let isha = algiers.last(before: try utc("2027-02-08T18:43:59Z"))
        #expect(isha.prayer == .isha)
        #expect(isha.minutes(since: isha.start) == 0)
        #expect(isha.minutes(since: isha.start + 59) == 0)
        #expect(isha.minutes(since: isha.start + 60) == 1)
        #expect(isha.minutes(until: isha.start - 1) == 1)
        #expect(isha.minutes(until: isha.start - 60) == 1)
        #expect(isha.minutes(until: isha.start - 61) == 2)
    }

    @Test func remindsEveryEvening() throws {
        let reminders = algiers.reminders(after: try utc("2027-02-08T18:30:00Z"), lead: 15, count: 3)
        #expect(reminders.map { algiers.today(at: $0).isoText } == ["2027-02-09", "2027-02-10", "2027-02-11"])
        let isha = algiers.start(of: .isha, on: try #require(Day(iso: "2027-02-09")))
        #expect(reminders.first == isha.addingTimeInterval(-900))
    }

    private func utc(_ text: String) throws -> Date { try Date(text, strategy: .iso8601) }
}
