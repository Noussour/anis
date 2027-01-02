import Foundation
import Testing

@testable import AnisCore

/// FR-060, FR-061, FR-062, FR-064.
struct PrayerTimesTests {
    struct Case: Decodable, Sendable {
        let city, date: String
        let hanafi: Bool?
        let minutes: [String: Int]
    }

    @Test(arguments: try Shared.fixture("prayer", as: [Case].self))
    func matchesTheReference(_ expected: Case) throws {
        let clock = PrayerSpec.clock(expected.city, hanafi: expected.hanafi ?? false)  // AC-060-5
        let times = clock.times(on: try #require(Day(iso: expected.date)))
        for prayer in Prayer.allCases {
            #expect(times[prayer] == expected.minutes[prayer.rawValue], "\(prayer)")
        }
    }

    struct Moment: Decodable, Sendable {
        struct Start: Decodable, Sendable { let prayer, day, start: String }
        let city, now: String
        let last, next: Start
    }

    /// AC-060-4: Isha after midnight still belongs to the day before.
    @Test(arguments: try Shared.fixture("prayer-clock", as: [Moment].self))
    func knowsTheLastAndTheNextPrayerAroundMidnight(_ expected: Moment) throws {
        let clock = PrayerSpec.clock(expected.city)
        let now = try utc(expected.now)
        for (found, wanted) in [(clock.last(before: now), expected.last), (clock.next(after: now), expected.next)] {
            #expect(found.prayer.rawValue == wanted.prayer)
            #expect(found.start == (try utc(wanted.start)))
        }
    }

    /// AC-060-4: it is announced, and it is its time until Fajr.
    @Test func anIshaAfterMidnightIsNotForgotten() throws {
        let reykjavik = PrayerSpec.clock("3413829")
        let (isha, before) = (try utc("2027-06-22T00:52:00Z"), try utc("2027-06-22T00:30:00Z"))
        let first = reykjavik.announcements(after: before, of: [.isha], leads: [.isha: 15], count: 2)
        #expect(first.map(\.moment) == [isha - 900, isha])
        #expect(reykjavik.current(at: before) == .maghrib)
        #expect(reykjavik.current(at: isha) == .isha)
    }

    /// AC-065-5
    @Test func findsTheCitiesOfTheWorld() {
        let search = CitySearch(PrayerSpec.cities, home: "DZ") { $0.country == "TN" ? "تونس" : $0.country }
        func first(_ query: String) -> String? { search.search(query).first?.code }
        #expect(first("") == "01")
        #expect(search.search("").count == PrayerSpec.cities.count)
        #expect(first("bejaia") == "06")
        #expect(first("ادرار") == "01")
        #expect(first("31") == "31")
        #expect(first("paris") == "2988507")
        #expect(first("القاهرة") == "360630")
        #expect(first("le caire") == "360630")
        // The city, then the others of the country.
        #expect(first("تونس") == "2464470")
        #expect(search.search("تونس").count >= 20)
        #expect(search.search("zzz").isEmpty)
    }

    /// AC-065-6
    @Test func alQudsIsInPalestineAndLaayouneInWesternSahara() {
        #expect(PrayerSpec.city("281184").country == "PS")
        #expect(PrayerSpec.city("2462881").country == "EH")
    }

    /// AC-060-3
    @Test func everyCityHasATimeZoneOfTheSystem() {
        #expect(PrayerSpec.cities.allSatisfy { $0.timeZone.identifier.contains("/") })
    }

    private let algiers = PrayerSpec.clock("16")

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

    /// AC-061-1, AC-062-1: each prayer has its own choices, and nothing comes for the others.
    @Test func announcesWhatWasChosenInTheOrderOfTime() throws {
        // Isha is at 19:43 and Fajr at 6:16, one hour ahead of UTC.
        let next = algiers.announcements(
            after: try utc("2027-02-08T18:30:00Z"), of: [.fajr], leads: [.isha: 15], count: 4)
        #expect(next.map(\.call) == [.fajr, .isha, .fajr, .isha])
        #expect(next.map(\.lead) == [0, 15, 0, 15])
        #expect(
            next.map { algiers.today(at: $0.moment).isoText } == [
                "2027-02-09", "2027-02-09", "2027-02-10", "2027-02-10",
            ])
        #expect(next[1].moment == algiers.start(of: .isha, on: try #require(Day(iso: "2027-02-09"))) - 900)
    }

    @Test func announcesNothingUntilThePersonChooses() throws {
        let now = try utc("2027-02-08T18:30:00Z")
        #expect(algiers.announcements(after: now, of: [], leads: [:], count: 64).isEmpty)
        // Sunrise has no reminder (AC-066-2).
        #expect(algiers.announcements(after: now, of: [], leads: [.sunrise: 10, .asr: 0], count: 64).isEmpty)
    }

    /// AC-062-3: 2027-02-12 is a Friday.
    @Test func jumuahTakesThePlaceOfDhuhr() throws {
        let now = try utc("2027-02-10T20:00:00Z")
        let dhuhr = algiers.announcements(after: now, of: [.dhuhr], leads: [:], count: 2)
        #expect(dhuhr.map { algiers.today(at: $0.start).isoText } == ["2027-02-11", "2027-02-13"])
        let jumuah = algiers.announcements(after: now, of: [.jumuah], leads: [.jumuah: 30], count: 3)
        #expect(jumuah.map { algiers.today(at: $0.start).isoText } == ["2027-02-12", "2027-02-12", "2027-02-19"])
    }

    /// Everything turned on: the system keeps 64, which is more than five days.
    @Test func plansAsManyAsTheSystemKeeps() throws {
        let now = try utc("2027-02-08T18:30:00Z")
        let all = algiers.announcements(
            after: now, of: Set(Call.allCases), leads: Dictionary(uniqueKeysWithValues: Call.prayers.map { ($0, 10) }),
            count: 64)
        #expect(all.count == 64)
        #expect(all.map(\.moment) == all.map(\.moment).sorted())
        #expect(try #require(all.last).moment.timeIntervalSince(now) > 5 * 86_400)
    }

    private func utc(_ text: String) throws -> Date { try Date(text, strategy: .iso8601) }
}
