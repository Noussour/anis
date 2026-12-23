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

    // FR-057
    @Test func estimatesTheRakaatThatAreFinished() {
        #expect(text.finished(top: 0, mark: nil) == 0)
        #expect(text.finished(top: 0, mark: 2) == 1)
        #expect(text.finished(top: 5, mark: nil) == 2)
        #expect(text.end(after: 0) == 10)
        #expect(text.confirmedEnds(rakaat: 3, end: 14) == [12, 12, 14])
        #expect(text.confirmedEnds(rakaat: 2, end: 11) == [11, 11])
        #expect(text.confirmedEnds(rakaat: 0, end: 10) == [])
    }

    // FR-052
    @Test func movesByABlockAndKeepsTwoLines() {
        let lines = (0..<6).map { Blocks.Line(top: Double($0) * 100 - 50, bottom: Double($0) * 100 + 50) }
        #expect(Blocks.forward(lines, height: 460) == 250)
        #expect(Blocks.back(lines, height: 460) == 210)
        #expect(Blocks.forward([Blocks.Line(top: 0, bottom: 900)], height: 460) == 230)
    }

    // FR-053
    @Test func scrollsAtAFixedSpeedWithoutCatchingUp() {
        let scroll = SlowScroll(speed: 6, lineHeight: 60)
        #expect(scroll.distance(in: 0.05) == 1.5)
        #expect(scroll.distance(in: 30) == scroll.distance(in: 0.1))
        #expect(scroll.distance(in: -1) == 0)
    }

    @Test func hearsAVoiceOverAFan() {
        var activity = VoiceActivity()
        func add(_ decibels: Double, times: Int) {
            for _ in 0..<times { activity.add(decibels: decibels) }
        }
        add(-50, times: 10)
        #expect(!activity.isSpeaking)
        add(-30, times: 2)
        #expect(!activity.isSpeaking, "a cough")
        add(-30, times: 1)
        #expect(activity.isSpeaking)
        add(-50, times: 14)
        #expect(activity.isSpeaking, "a breath")
        add(-50, times: 1)
        #expect(!activity.isSpeaking)
        #expect(VoiceActivity.decibels([Float](repeating: 0, count: 10)) == -90)
        #expect(abs(VoiceActivity.decibels([Float](repeating: 0.1, count: 10)) + 20) < 0.001)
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
