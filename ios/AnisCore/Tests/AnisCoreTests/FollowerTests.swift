import Testing

@testable import AnisCore

/// FR-054, with the made-up cases of shared/reference/follower.py.
struct FollowerTests {
    struct Fixture: Decodable {
        struct Step: Decodable {
            let heard: String
            let pause: Bool
            let now: Double
            let move: Int?
            let look: [Int]?
            let found: Bool
            let position, verse, place: Int
            let looking: Bool
        }
        struct Level: Decodable {
            let decibels: Double
            let isPause: Bool

            init(from decoder: any Decoder) throws {
                var values = try decoder.unkeyedContainer()
                decibels = try values.decode(Double.self)
                isPause = try values.decode(Bool.self)
            }
        }
        struct Spelling: Decodable {
            let input, output: String
        }
        let verses: [String]
        let steps: [Step]
        let levels: [Level]
        let letters: Spelling
    }

    private let fixture: Fixture

    init() throws { fixture = try Shared.fixture("follower") }

    @Test func followsLikeTheReference() {
        var follower = Follower(Passage(verses: fixture.verses.map(Letters.of)))
        for step in fixture.steps {
            if let place = step.move { follower.move(to: place) }
            if let look = step.look { follower.look(in: look[0]..<look[1]) }
            let found = follower.hear(Array(step.heard.unicodeScalars), isPause: step.pause, now: step.now)
            #expect(found == step.found, "at \(step.now)")
            #expect(follower.position == step.position, "at \(step.now)")
            #expect(follower.verse == step.verse, "at \(step.now)")
            #expect(follower.place == step.place, "at \(step.now)")
            #expect(follower.isLooking == step.looking, "at \(step.now)")
        }
    }

    @Test func hearsThePauses() {
        var pause = Pause()
        for level in fixture.levels {
            pause.add(decibels: level.decibels)
            #expect(pause.isPause == level.isPause)
        }
        #expect(Pause.decibels([Float](repeating: 0, count: 10)) == -90)
        #expect(abs(Pause.decibels([Float](repeating: 0.1, count: 10)) + 20) < 0.001)
    }

    @Test func foldsTheLetters() {
        #expect(String(String.UnicodeScalarView(Letters.of(fixture.letters.input))) == fixture.letters.output)
    }
}
