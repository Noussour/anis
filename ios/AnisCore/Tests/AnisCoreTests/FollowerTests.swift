import Testing

@testable import AnisCore

/// FR-054, with the made-up cases of shared/reference/follower.py.
struct FollowerTests {
    struct Fixture: Decodable {
        struct Step: Decodable {
            let said, guess: String
            let pause: Bool
            let now: Double
            let move: Int?
            let look: [Int]?
            let found: Bool
            let position, verse, place: Int
            let band: [Int]
            let looking: Bool
        }
        struct Level: Decodable {
            let decibels: Double
            let isPause, isVoice: Bool

            init(from decoder: any Decoder) throws {
                var values = try decoder.unkeyedContainer()
                decibels = try values.decode(Double.self)
                isPause = try values.decode(Bool.self)
                isVoice = try values.decode(Bool.self)
            }
        }
        struct Prayer: Decodable {
            struct Step: Decodable {
                let said, guess: String
                let pause: Bool
                let now: Double
                let move: Int?
                let found, left: Bool
                let position, place: Int
                let band: [Int]
            }
            let whole: [String]
            let common: Set<Int>
            let parts: [[Int]]
            let opening: String
            let steps: [Step]
        }
        struct Words: Decodable {
            struct Example: Decodable {
                let start: Int
                let band: [Int]
                let lit: [Int]?
            }
            let text: String
            let bands: [Example]
        }
        struct Window: Decodable {
            struct Part: Decodable {
                let text: String
                let time: Double

                init(from decoder: any Decoder) throws {
                    var values = try decoder.unkeyedContainer()
                    text = try values.decode(String.self)
                    time = try values.decode(Double.self)
                }
            }
            let start, now: Double
            let written: [Part]
            let said, guess: String
        }
        struct Spelling: Decodable {
            let input, output, words: String
        }
        struct Case: Decodable {
            let verses: [String]
            let common: Set<Int>
            let searches: Bool
            let opening: String
            let parts: [Int]
            let steps: [Step]
        }
        let cases: [Case]
        let prayers: [Prayer]
        let levels: [Level]
        let letters: Spelling
        let words: Words
        let windows: [Window]
    }

    private let fixture: Fixture

    init() throws { fixture = try Shared.fixture("follower") }

    private func heard(_ said: String, _ guess: String) -> Transcript.Heard {
        Transcript.Heard(said: Array(said.unicodeScalars), guess: Array(guess.unicodeScalars))
    }

    @Test(arguments: 0..<9) func followsLikeTheReference(_ index: Int) {
        let example = fixture.cases[index]
        var follower = Follower(
            Passage(
                verses: example.verses.map(Letters.words), common: example.common, isSearched: example.searches,
                opening: Letters.of(example.opening), parts: example.parts))
        for step in example.steps {
            if let place = step.move { follower.move(to: place) }
            if let look = step.look { follower.look(in: look[0]..<look[1]) }
            let found = follower.hear(heard(step.said, step.guess), isPause: step.pause, now: step.now)
            #expect(found == step.found, "at \(step.now)")
            #expect(follower.position == step.position, "at \(step.now)")
            #expect(follower.verse == step.verse, "at \(step.now)")
            #expect(follower.place == step.place, "at \(step.now)")
            #expect(follower.band == step.band[0]..<step.band[1], "at \(step.now)")
            #expect(follower.isLooking == step.looking, "at \(step.now)")
        }
    }

    /// The person recites the proposed verses, or others.
    @Test(arguments: 0..<4) func followsAnotherSurahLikeTheReference(_ index: Int) {
        let example = fixture.prayers[index]
        let verses = example.whole.map(Letters.words)
        let whole = Passage(verses: verses, common: example.common, isSearched: true)
        let parts = example.parts.map { $0[0]..<$0[1] }
        let firsts = parts.indices.map { part in parts[..<part].reduce(0) { $0 + $1.count } }
        var follower = PrayerFollower(
            Passage(verses: parts.flatMap { verses[$0] }, opening: Letters.of(example.opening), parts: firsts),
            whole: whole, starts: parts.map { whole.start(of: $0.lowerBound) })
        for step in example.steps {
            if let place = step.move { follower.move(to: place) }
            let found = follower.hear(heard(step.said, step.guess), isPause: step.pause, now: step.now)
            #expect(found == step.found, "at \(step.now)")
            #expect(follower.hasLeft == step.left, "at \(step.now)")
            #expect(follower.position == step.position, "at \(step.now)")
            #expect(follower.place == step.place, "at \(step.now)")
            #expect(follower.band == step.band[0]..<step.band[1], "at \(step.now)")
        }
    }

    /// V3: a place in the letters becomes a position that a person can mark by hand.
    @Test func saysWhichWordsAreFinished() {
        let passage = Passage(verses: ["ببب تت", "ثثثث ج ححح"].map { Array($0.unicodeScalars) })
        let finished = [0, 1, 2, 3, 4, 5, 6, 8, 9, 10, 11, 13].map { passage.finished(at: $0) }
        #expect(finished.map(\.verses) == [0, 0, 0, 1, 1, 1, 1, 1, 1, 1, 2, 2])
        #expect(finished.map(\.words) == [0, 0, 0, 0, 0, 0, 0, 0, 1, 2, 0, 0])
    }

    /// FR-054: only the words that were recited have the band.
    @Test func findsTheWordsOfTheBand() {
        for example in fixture.words.bands {
            let lit = Letters.lit(fixture.words.text, from: example.start, band: example.band[0]..<example.band[1])
            #expect(lit == example.lit.map { $0[0]..<$0[1] }, "\(example.band)")
        }
    }

    /// FR-054: the end of a verse that nobody said yet does not count.
    @Test func countsOnlyTheLettersThatHoldStill() {
        var transcript = Transcript()
        for window in fixture.windows {
            let letters = transcript.add(
                window.written.map { ($0.text, $0.time) }, start: window.start, now: window.now)
            #expect(letters == heard(window.said, window.guess), "at \(window.now)")
        }
    }

    @Test func hearsThePauses() {
        var pause = Pause()
        for level in fixture.levels {
            pause.add(decibels: level.decibels)
            #expect(pause.isPause == level.isPause)
            #expect(pause.isVoice == level.isVoice)
        }
        #expect(Pause.decibels([Float](repeating: 0, count: 10)) == -90)
        #expect(abs(Pause.decibels([Float](repeating: 0.1, count: 10)) + 20) < 0.001)
    }

    @Test func foldsTheLetters() {
        #expect(String(String.UnicodeScalarView(Letters.of(fixture.letters.input))) == fixture.letters.output)
        let spaced = " " + fixture.letters.input + "  \u{661} "
        #expect(String(String.UnicodeScalarView(Letters.words(spaced))) == fixture.letters.words)
    }
}
