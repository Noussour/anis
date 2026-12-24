import Foundation
import Testing

@testable import AnisCore

/// Replays the khatmas of shared/fixtures/stories.json on a real database, one day after the other. The stories are
/// written in shared/reference/stories.py.
struct StoriesTests {
    struct Story: Decodable, Sendable, CustomTestStringConvertible {
        struct Step: Decodable, Sendable {
            struct Edit: Decodable, Sendable {
                let firstEvening: String?
                let nights, rakaat: Int?
            }
            struct Then: Decodable, Sendable {
                let status, nights: String
                let position, nightsLeft, loadChange: Int
                let next: Int?
                let tonight: [Int]
            }
            let now, person: String
            let log: [Int]?
            let pause: Bool?
            let edit: Edit?
            let then: Then
        }
        let name, firstEvening, kind: String
        let start, target, nights, rakaat: Int
        let people: [String]
        let steps: [Step]
        let logs: [String: [[Int]]]
        var testDescription: String { name }
    }

    private let accounts: AccountRepository
    private let groups: GroupRepository
    private let khatmas: KhatmaRepository
    private let planner: Planner

    init() throws {
        let database = try UserDatabase.inMemory()
        accounts = AccountRepository(database)
        groups = GroupRepository(database)
        khatmas = KhatmaRepository(database)
        planner = Planner(mushaf: try Shared.mushaf())
    }

    // FR-012, FR-013, FR-015, AC-015-1, AC-016-1, FR-017
    @Test(arguments: try Shared.fixture("stories", as: [Story].self))
    func everyStoryGoesAsInTheReference(_ story: Story) throws {
        var people: [String: Int64] = [:]
        for name in story.people {
            people[name] =
                try accounts.signUp(
                    name: name, email: "\(name)@example.org", password: "ramadan-2027", city: "16", school: .maliki
                ).id
        }
        let owner = try #require(people[story.people[0]])
        var group: Int64?
        if story.people.count > 1 {
            let circle = try groups.create(named: "Family", by: owner)
            for name in story.people.dropFirst() {
                #expect(try groups.add(email: "\(name)@example.org", to: circle, by: owner) == .added)
            }
            group = circle
        }
        let id = try khatmas.create(
            KhatmaDraft(
                name: story.name, kind: try #require(KhatmaKind(rawValue: story.kind)), groupID: group,
                firstEvening: try #require(Day(iso: story.firstEvening)),
                nights: story.nights, rakaat: story.rakaat, start: story.start, target: story.target),
            by: owner)

        for (number, step) in story.steps.enumerated() {
            let moment = "\(step.now), step \(number)"
            let person = try #require(people[step.person])
            let before = try people.mapValues { try khatmas.logs(of: id, by: $0) }
            try act(step, on: id, owner: owner, person: person)
            for (name, old) in before {
                let new = try khatmas.logs(of: id, by: #require(people[name]))
                expectOtherNightsStay(old, new, after: name == step.person ? step.log : nil, moment)
            }
            try check(step, of: id, person: person, moment)
        }
        for (name, person) in people {
            #expect(try khatmas.logs(of: id, by: person).map { [$0.night, $0.start, $0.end] } == story.logs[name])
        }
    }

    private func act(_ step: Story.Step, on id: Int64, owner: Int64, person: Int64) throws {
        if let log = step.log {
            try khatmas.logNight(log[0], of: id, by: person, end: log[1])
        } else if let pause = step.pause {
            try khatmas.setPaused(id, pause, by: owner)
        } else if let edit = step.edit {
            var draft = try #require(try khatmas.find(id, for: owner)).draft
            draft.nights = edit.nights ?? draft.nights
            draft.rakaat = edit.rakaat ?? draft.rakaat
            draft.firstEvening = edit.firstEvening.flatMap(Day.init(iso:)) ?? draft.firstEvening
            try khatmas.update(id, with: draft, by: owner)
        }
    }

    private func check(_ step: Story.Step, of id: Int64, person: Int64, _ moment: String) throws {
        let khatma = try #require(try khatmas.find(id, for: person))
        let now = try Date(step.now + ":00Z", strategy: .iso8601)
        let today = Schedule.night(
            at: now, of: khatma.draft.kind, firstEvening: khatma.draft.firstEvening, secondsFromUTC: 0)
        let logs = try khatmas.logs(of: id, by: person)
        let schedule = try Schedule(planner: planner, khatma: khatma, logs: logs, today: today)

        #expect(khatma.status.rawValue == step.then.status, "\(moment)")
        #expect(khatma.position == step.then.position, "\(moment)")
        #expect(schedule.position == step.then.position, "\(moment)")
        #expect(schedule.next?.night == step.then.next, "\(moment)")
        #expect(schedule.nightsLeft == step.then.nightsLeft, "\(moment)")
        #expect(schedule.loadChange == step.then.loadChange, "\(moment)")
        #expect(summary(schedule) == step.then.nights, "\(moment)")
        #expect((schedule.next?.verses.map { [$0.start] + $0.rakaaEnds } ?? []) == step.then.tonight, "\(moment)")
        let isOpen = khatma.status == .active && khatma.position < khatma.draft.target
        #expect(try khatmas.current(for: person) == (isOpen ? khatma : nil), "\(moment)")
        expectWhatAlwaysHolds(khatma, logs, schedule, moment)
    }

    /// The rules of docs/planner.md that do not depend on the story.
    private func expectWhatAlwaysHolds(_ khatma: Khatma, _ logs: [NightLog], _ schedule: Schedule, _ moment: String) {
        var position = khatma.draft.start
        for log in logs {
            #expect(log.start == position, "\(moment): recited nights touch each other")
            #expect(log.end >= position, "\(moment)")
            position = log.end
        }
        for entry in schedule.nights where entry.state == .next || entry.state == .later {
            guard let night = entry.verses else {
                Issue.record("\(moment): night \(entry.night) has no verses")
                continue
            }
            #expect(night.start == position, "\(moment): planned nights touch each other")
            #expect(night.rakaaEnds.count == khatma.draft.rakaat, "\(moment)")
            for end in night.rakaaEnds {
                #expect(end >= position, "\(moment): rak'at are in order")
                position = end
            }
            #expect(night.end == position, "\(moment): the last rak'a ends the night")
        }
        if schedule.next != nil {
            #expect(position == khatma.draft.target, "\(moment): the plan ends at the target")
        }
    }

    /// A step changes at most the night it names, and the start of the recited night after it.
    private func expectOtherNightsStay(_ old: [NightLog], _ new: [NightLog], after log: [Int]?, _ moment: String) {
        guard let log else {
            #expect(new == old, "\(moment): the other nights stay")
            return
        }
        let following = old.first { $0.night > log[0] }?.night
        let expected = old.filter { $0.night != log[0] }.map {
            $0.night == following ? NightLog(night: $0.night, start: log[1], end: $0.end, minutes: $0.minutes) : $0
        }
        #expect(new.filter { $0.night != log[0] } == expected, "\(moment): the other nights stay")
    }

    /// For example "3R 1M 1N 25L": three nights recited, one missed, the next one, then 25.
    private func summary(_ schedule: Schedule) -> String {
        var runs: [(count: Int, letter: Character)] = []
        for letter in schedule.nights.compactMap(\.state.rawValue.first) {
            if runs.last?.letter == letter {
                runs[runs.count - 1].count += 1
            } else {
                runs.append((1, letter))
            }
        }
        return runs.map { "\($0.count)\($0.letter)" }.joined(separator: " ")
    }
}
