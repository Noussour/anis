import Foundation
import Testing

@testable import AnisCore

struct MoonTests {
    struct Case: Decodable, Sendable {
        let date: String
        let phase: Double
    }

    @Test func matchesTheReference() throws {
        for expected in try Shared.fixture("moon", as: [Case].self) {
            let moon = Moon(evening: try #require(Day(iso: expected.date)))
            #expect(abs(moon.phase - expected.phase) < 0.01, "\(expected.date)")
        }
    }

    // Published for Algiers: full on 21 February at 00:23, new on 8 March 2027 at 10:29.
    @Test func matchesThePublishedPhases() throws {
        let full = Moon(evening: try #require(Day(iso: "2027-02-20")))
        #expect(full.lit > 0.99 && full.isGrowing)
        let new = Moon(evening: try #require(Day(iso: "2027-03-07")))
        #expect(new.lit < 0.01 && !new.isGrowing)
    }
}
