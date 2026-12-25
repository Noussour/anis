import Foundation
import Testing

@testable import AnisCore

struct TarawihTests {
    private let text = PrayerText(night: Night(start: 10, end: 15, rakaaEnds: [12, 12, 15]))

    // FR-051: an empty rak'a still has its mark.
    @Test func putsAMarkAfterEachRakaa() {
        #expect(
            text.rows == [
                .verse(id: 11, rakaa: 1), .verse(id: 12, rakaa: 1), .mark(rakaa: 1), .mark(rakaa: 2),
                .verse(id: 13, rakaa: 3), .verse(id: 14, rakaa: 3), .verse(id: 15, rakaa: 3), .mark(rakaa: 3),
            ])
    }

    // FR-058: any verses, in any order, and the same ones twice.
    @Test func keepsTheChosenVersesInTheirOrder() {
        let chosen = PrayerText(night: .chosen([20..<22, 4..<5, 20..<22], of: 6214))
        #expect(
            chosen.rows == [
                .verse(id: 21, rakaa: 1), .verse(id: 22, rakaa: 1), .mark(rakaa: 1), .verse(id: 5, rakaa: 2),
                .mark(rakaa: 2), .verse(id: 21, rakaa: 3), .verse(id: 22, rakaa: 3), .mark(rakaa: 3),
            ])
        #expect((0...3).map(chosen.verses) == [0, 2, 3, 5])
        #expect((0...3).map(text.verses) == [0, 2, 2, 5])
    }

    // FR-058
    @Test func isAnywhereWhenNothingIsChosen() {
        let anywhere = Night.chosen([], of: 6214)
        #expect(anywhere.isAnywhere && !anywhere.isEmpty)
        #expect(anywhere.parts == [0..<6214])
        #expect(!text.night.isAnywhere)
    }

    // FR-057
    @Test func knowsWhereTheRakaatStop() {
        #expect(text.end(after: 0) == 10)
        #expect(text.confirmedEnds(rakaat: 3, end: 14) == [12, 12, 14])
        #expect(text.confirmedEnds(rakaat: 2, end: 11) == [11, 11])
        #expect(text.confirmedEnds(rakaat: 0, end: 10) == [])
    }

    // FR-052
    @Test func followsThePagesOfTheMushaf() {
        // Verses 1 to 11 are on page 1, 12 to 13 on page 2, 14 and 15 on page 3.
        let pages = [Int](repeating: 1, count: 11) + [2, 2, 3, 3]
        let mushaf = MushafIndex(surahs: [], pageFirst: pages, pageLast: pages)
        #expect(
            text.pages(in: mushaf) == [
                .init(number: 1, rakaa: 1, rows: 0..<1, endsRakaa: false),
                .init(number: 2, rakaa: 1, rows: 1..<2, endsRakaa: true),
                .init(number: 2, rakaa: 2, rows: 3..<3, endsRakaa: true),
                .init(number: 2, rakaa: 3, rows: 4..<5, endsRakaa: false),
                .init(number: 3, rakaa: 3, rows: 5..<7, endsRakaa: true),
            ])
    }

    // FR-052
    @Test func cutsALongPageIntoEvenParts() {
        func split(_ lines: Int, _ capacity: Int, together: Set<Int> = []) -> [Range<Int>] {
            PageParts.split(staysWithNext: (0..<lines).map(together.contains), capacity: capacity)
        }
        #expect(split(6, 6) == [0..<6])
        #expect(split(13, 6) == [0..<5, 5..<9, 9..<13])
        #expect(split(7, 4, together: [3]) == [0..<3, 3..<7], "the name of a surah goes with its first line")
        #expect(split(2, 1, together: [0]) == [0..<1, 1..<2])
        #expect(split(0, 6) == [])
    }

    // FR-053
    @Test func goesOnAtAFixedPaceWithoutCatchingUp() {
        let pace = Pace(speed: 4)
        #expect(abs(pace.letters(in: 0.3) - 1) < 1e-9)
        #expect(pace.letters(in: 30) == pace.letters(in: 0.5))
        #expect(pace.letters(in: -1) == 0)
    }

    @Test func aDraftSurvivesARestart() throws {
        var draft = PrayerDraft(
            khatmaID: 3, nightNumber: 5, night: text.night, started: Date(timeIntervalSince1970: 0))
        draft.move(toRow: 4, rakaat: 2, at: Date(timeIntervalSince1970: 3000))
        let copy = try JSONDecoder().decode(PrayerDraft.self, from: JSONEncoder().encode(draft))
        #expect(copy == draft)
        #expect(copy.minutes == 50)
    }
}
