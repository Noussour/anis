import Foundation
import Testing

@testable import AnisCore

/// FR-012, FR-016.
struct ScheduleTests {
    struct Fixture: Decodable {
        struct Case: Decodable, Sendable, CustomTestStringConvertible {
            struct Expected: Decodable, Sendable {
                struct Entry: Decodable, Sendable {
                    let night: Int
                    let state: String
                    let start, end: Int?
                    let rakaat: [Int]
                }
                let position, nightsLeft, loadChange: Int
                let next: Int?
                let nights: [Entry]
            }
            let name, kind: String
            let start, target, nights, rakaat, today: Int
            let logs: [[Int]]
            let expected: Expected
            var testDescription: String { name }
        }
        struct NightNumber: Decodable {
            let kind, firstEvening, now: String
            let night: Int
        }
        let cases: [Case]
        struct Travel: Decodable {
            let kind, firstEvening, instant: String
            let minutesFromUtc, night: Int
        }
        let nightNumbers: [NightNumber]
        let travels: [Travel]
        struct UsualKind: Decodable {
            let date, kind: String
        }
        let usualKinds: [UsualKind]
    }

    // AC-016-1
    @Test(arguments: try Shared.fixture("schedule", as: Fixture.self).cases)
    func matchesTheReference(_ expected: Fixture.Case) throws {
        let khatma = Khatma(
            id: 1,
            draft: KhatmaDraft(
                name: "Test", kind: try #require(KhatmaKind(rawValue: expected.kind)), firstEvening: Day(number: 0),
                nights: expected.nights, rakaat: expected.rakaat,
                start: expected.start, target: expected.target),
            groupName: nil, isEditable: true, status: .active, position: 0)
        let logs = expected.logs.map { NightLog(night: $0[0], start: $0[1], end: $0[2], minutes: nil) }
        let schedule = try Schedule(
            planner: Planner(mushaf: Shared.mushaf()), khatma: khatma, logs: logs, today: expected.today)
        #expect(schedule.position == expected.expected.position)
        #expect(schedule.next?.night == expected.expected.next)
        #expect(schedule.nightsLeft == expected.expected.nightsLeft)
        #expect(schedule.loadChange == expected.expected.loadChange)
        let nights = try expected.expected.nights.map { entry in
            Schedule.Entry(
                night: entry.night, state: try #require(Schedule.State(rawValue: entry.state)),
                verses: entry.start.flatMap { start in
                    entry.end.map { Night(start: start, end: $0, rakaaEnds: entry.rakaat) }
                })
        }
        #expect(schedule.nights == nights)
    }

    /// A person who travels: the clock of the place decides.
    @Test func todayFollowsTheClockOfThePlace() throws {
        for expected in try Shared.fixture("schedule", as: Fixture.self).travels {
            let now = try Date(expected.instant, strategy: .iso8601)
            let evening = try #require(Day(iso: expected.firstEvening))
            let kind = try #require(KhatmaKind(rawValue: expected.kind))
            let night = Schedule.night(
                at: now, of: kind, firstEvening: evening, secondsFromUTC: expected.minutesFromUtc * 60)
            #expect(night == expected.night, "\(expected.minutesFromUtc) minutes from UTC")
        }
    }

    @Test func aNightLastsUntilNoonAndADayUntilMidnight() throws {
        for expected in try Shared.fixture("schedule", as: Fixture.self).nightNumbers {
            let now = try Date(expected.now + ":00Z", strategy: .iso8601)
            let evening = try #require(Day(iso: expected.firstEvening))
            let kind = try #require(KhatmaKind(rawValue: expected.kind))
            #expect(Schedule.night(at: now, of: kind, firstEvening: evening, secondsFromUTC: 0) == expected.night)
        }
    }

    /// FR-010: tarawih is only proposed in Sha'ban and in Ramadan.
    @Test func proposesTheKindOfTheSeason() throws {
        for expected in try Shared.fixture("schedule", as: Fixture.self).usualKinds {
            let day = try #require(Day(iso: expected.date))
            #expect(KhatmaKind.usual(on: day).rawValue == expected.kind, "\(expected.date)")
        }
    }

    /// FR-006: the example starts today. In Ramadan it is tarawih, and after midnight it is still the same evening.
    @Test(.enabled(if: Shared.hasQuran, "Run `make quran` first"))
    func theExampleStartsToday() throws {
        let library = try Library(
            quran: QuranDatabase(database: Shared.quran, manifest: Shared.manifest), user: .inMemory())
        for (now, first, kind) in [
            ("2027-02-07T21:30:00Z", "2027-02-07", KhatmaKind.tarawih),
            ("2027-02-08T01:15:00Z", "2027-02-07", .tarawih), ("2027-05-08T01:15:00Z", "2027-05-08", .daily),
        ] {
            let example = try library.examplePlan(at: Date(now, strategy: .iso8601), secondsFromUTC: 0)
            #expect(example.khatma.day(ofNight: 1) == Day(iso: first), "\(now)")
            #expect(example.khatma.draft.kind == kind, "\(now)")
            #expect(example.schedule.next?.night == 1, "\(now)")
        }
    }

    /// AC-081-2: tarawih comes first only from Isha, on its own evening, until it is logged.
    @Test(.enabled(if: Shared.hasQuran, "Run `make quran` first"))
    func tarawihComesFirstOnItsNight() throws {
        let quran = try QuranDatabase(database: Shared.quran, manifest: Shared.manifest)
        let planner = Planner(mushaf: try quran.mushaf())
        let first = try #require(Day(iso: "2027-02-07"))
        func plan(_ kind: KhatmaKind, _ now: String, logs: [NightLog] = []) throws -> KhatmaPlan {
            try KhatmaPlan(
                khatma: .example(kind, firstEvening: first, lastVerse: 6214), logs: logs, planner: planner,
                at: Date(now, strategy: .iso8601), secondsFromUTC: 3600)
        }
        let evening = "2027-02-07T20:30:00Z"
        let tarawih = try plan(.tarawih, evening)
        #expect(tarawih.comesFirst(at: .isha))
        #expect(try plan(.tarawih, "2027-02-08T01:15:00Z").comesFirst(at: .isha), "after midnight")
        #expect(!tarawih.comesFirst(at: .maghrib))
        #expect(!tarawih.comesFirst(at: nil))
        #expect(!(try plan(.tarawih, "2027-02-05T20:30:00Z").comesFirst(at: .isha)), "before Ramadan")
        #expect(!(try plan(.daily, evening).comesFirst(at: .isha)))
        let log = NightLog(night: 1, start: 0, end: 200, minutes: nil)
        #expect(!(try plan(.tarawih, evening, logs: [log]).comesFirst(at: .isha)), "already recited")
    }
}
