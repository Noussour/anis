import Testing

@testable import AnisCore

struct PlannerTests {
    struct Index: Decodable {
        let lettersUntil, surahEnds, divisionEnds: [Int]
    }

    struct Fixture: Decodable {
        struct Case: Decodable, Sendable, CustomTestStringConvertible {
            struct PlannedNight: Decodable, Sendable {
                let start, end: Int
                let rakaat: [Int]
            }
            let name: String
            let start, target, nights, rakaat: Int
            let plan: [PlannedNight]
            var testDescription: String { name }
        }
        struct LoadChange: Decodable {
            let start, target, nights, position, nightsLeft, percent: Int
        }
        let cases: [Case]
        let loadChanges: [LoadChange]
    }

    let planner: Planner

    init() throws {
        let index: Index = try Shared.json("spec/warsh-index.json")
        planner = Planner(
            mushaf: Mushaf(
                lettersUntil: index.lettersUntil, surahEnds: index.surahEnds, divisionEnds: index.divisionEnds))
    }

    @Test(arguments: try Shared.fixture("planner", as: Fixture.self).cases)
    func matchesTheReferencePlan(_ expected: Fixture.Case) throws {
        let actual = try planner.plan(
            from: expected.start, to: expected.target, nights: expected.nights, rakaat: expected.rakaat)
        #expect(actual == expected.plan.map { Night(start: $0.start, end: $0.end, rakaaEnds: $0.rakaat) })
    }

    @Test func matchesTheReferenceLoadChanges() throws {
        for change in try Shared.fixture("planner", as: Fixture.self).loadChanges {
            let percent = planner.loadChangePercent(
                from: change.start, to: change.target, nights: change.nights, position: change.position,
                nightsLeft: change.nightsLeft)
            #expect(percent == change.percent)
        }
    }

    @Test func refusesAnInvalidRange() {
        #expect(throws: Planner.Failure.invalidRange) { try planner.plan(from: 5, to: 4, nights: 1, rakaat: 8) }
        #expect(throws: Planner.Failure.invalidRange) { try planner.plan(from: 0, to: 10, nights: 0, rakaat: 8) }
    }
}
