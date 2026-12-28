import Foundation
import Testing

@testable import AnisCore

/// FR-058, with the cases of shared/reference/recall.py and a real database.
struct RecallTests {
    private struct Fixture: Decodable {
        struct Case: Decodable {
            let memory: [[Int]]
            let now: Int
            let shown, expected: [Int]
        }
        let rates: [[Int]]
        let cases: [Case]
    }

    @Test func proposesLikeTheReference() throws {
        let fixture: Fixture = try Shared.fixture("recall")
        for example in fixture.cases {
            let memory = example.memory.reduce(into: [:]) { $0[$1[0]] = Recall(step: $1[1], last: $1[2]) }
            #expect(Recalls.suggest(memory, now: example.now, shown: example.shown) == example.expected)
        }
        for rate in fixture.rates {
            let recall = Recall(step: rate[0], last: 0)
            #expect(recall.rated(byHeart: true, at: 9) == Recall(step: rate[1], last: 9))
            #expect(recall.rated(byHeart: false, at: 9) == Recall(step: rate[2], last: 9))
        }
    }

    @Test func eachPersonAndTheGuestHaveTheirOwnList() throws {
        let database = try UserDatabase.inMemory()
        let recalls = RecallRepository(database)
        let sara = try AccountRepository(database).signUp(
            name: "Sara", email: "sara@example.org", password: "ramadan-2027", city: "16", school: .maliki
        ).id
        let now = Date(timeIntervalSince1970: 1_800_000_000)
        for user in [nil, sara] {
            #expect(try recalls.all(of: user).isEmpty)
            try recalls.set(112, isKnown: true, of: user)
            try recalls.set(113, isKnown: true, of: user)
            try recalls.set(113, isKnown: false, of: user)
            try recalls.rate([112, 114, 111], byHeart: [112: true, 114: false], of: user, at: now)
            #expect(
                try recalls.all(of: user) == [
                    111: Recall(step: 0, last: 1_800_000_000), 112: Recall(step: 4, last: 1_800_000_000),
                    114: Recall(step: 0, last: 1_800_000_000),
                ])
        }
        _ = try AccountRepository(database).delete(sara, password: "ramadan-2027")
        #expect(try recalls.all(of: sara).isEmpty)
        #expect(try recalls.all(of: nil).count == 3)
    }
}
