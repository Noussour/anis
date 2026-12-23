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
        let nightNumbers: [NightNumber]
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

    @Test func aNightLastsUntilNoon() throws {
        for expected in try Shared.fixture("schedule", as: Fixture.self).nightNumbers {
            let now = try Date(expected.now + ":00Z", strategy: .iso8601)
            let evening = try #require(Day(iso: expected.firstEvening))
            #expect(Schedule.night(at: now, firstEvening: evening, secondsFromUTC: 0) == expected.night)
        }
    }

    /// The row of nights on the home screen.
    @Test(arguments: [
        (today: 5, nights: 29, shown: 2...8), (1, 29, 1...7), (3, 29, 1...7), (29, 29, 23...29), (2, 4, 1...4),
    ])
    func showsTheNightsAroundTheNextOne(today: Int, nights: Int, shown: ClosedRange<Int>) throws {
        let schedule = try Schedule(
            planner: Planner(mushaf: Shared.mushaf()), khatma: khatma(nights: nights), logs: [], today: today)
        #expect(schedule.nights(aroundNext: 7).map(\.night) == Array(shown))
    }

    @Test func showsTheLastNightsWhenNothingIsLeft() throws {
        let schedule = try Schedule(
            planner: Planner(mushaf: Shared.mushaf()), khatma: khatma(nights: 29),
            logs: [NightLog(night: 4, start: 0, end: 6214, minutes: nil)], today: 5)
        #expect(schedule.next == nil)
        #expect(schedule.nights(aroundNext: 7).map(\.night) == Array(23...29))
    }

    private func khatma(nights: Int) -> Khatma {
        Khatma(
            id: 1, draft: KhatmaDraft(name: "Test", firstEvening: Day(number: 0), nights: nights, target: 6214),
            groupName: nil, isEditable: true, status: .active, position: 0)
    }
}
