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
            let name: String
            let start, target, nights, rakaat, today: Int
            let logs: [[Int]]
            let expected: Expected
            var testDescription: String { name }
        }
        struct NightNumber: Decodable {
            let firstEvening, now: String
            let night: Int
        }
        let cases: [Case]
        struct Travel: Decodable {
            let firstEvening, instant: String
            let minutesFromUtc, night: Int
        }
        let nightNumbers: [NightNumber]
        let travels: [Travel]
    }

    // AC-016-1
    @Test(arguments: try Shared.fixture("schedule", as: Fixture.self).cases)
    func matchesTheReference(_ expected: Fixture.Case) throws {
        let khatma = Khatma(
            id: 1,
            draft: KhatmaDraft(
                name: "Test", firstEvening: Day(number: 0), nights: expected.nights, rakaat: expected.rakaat,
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
    @Test func tonightFollowsTheClockOfThePlace() throws {
        for expected in try Shared.fixture("schedule", as: Fixture.self).travels {
            let now = try Date(expected.instant, strategy: .iso8601)
            let evening = try #require(Day(iso: expected.firstEvening))
            let night = Schedule.night(at: now, firstEvening: evening, secondsFromUTC: expected.minutesFromUtc * 60)
            #expect(night == expected.night, "\(expected.minutesFromUtc) minutes from UTC")
        }
    }

    @Test func aNightLastsUntilNoon() throws {
        for expected in try Shared.fixture("schedule", as: Fixture.self).nightNumbers {
            let now = try Date(expected.now + ":00Z", strategy: .iso8601)
            let evening = try #require(Day(iso: expected.firstEvening))
            #expect(Schedule.night(at: now, firstEvening: evening, secondsFromUTC: 0) == expected.night)
        }
    }

    /// FR-006: the example starts tonight, and after midnight tonight is still the same evening.
    @Test(.enabled(if: Shared.hasQuran, "Run `make quran` first"))
    func theExampleStartsOnTheEveningOfThisNight() throws {
        let library = try Library(
            quran: QuranDatabase(database: Shared.quran, manifest: Shared.manifest), user: .inMemory())
        for now in ["2027-02-07T21:30:00Z", "2027-02-08T01:15:00Z"] {
            let example = try library.examplePlan(at: Date(now, strategy: .iso8601), secondsFromUTC: 0)
            #expect(example.khatma.day(ofNight: 1) == Day(iso: "2027-02-07"), "\(now)")
            #expect(example.schedule.next?.night == 1, "\(now)")
        }
    }
}
