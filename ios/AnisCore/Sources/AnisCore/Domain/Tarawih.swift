import Foundation

/// A prayer that was started and is not confirmed yet. Closing the app loses at most the current rak'a (QR-007).
public struct PrayerDraft: Codable, Equatable, Sendable {
    /// Nil for the example plan of a guest, and for verses that the person chose.
    public let khatmaID: Int64?
    public let nightNumber: Int
    public private(set) var night: Night
    /// Verses recited in an everyday prayer, once the person left the ones proposed for it. Nil before.
    public private(set) var heard: [Int]?
    /// First visible row of the text.
    public private(set) var row = 0
    /// Rak'at probably finished.
    public private(set) var rakaat = 0
    public private(set) var started: Date
    /// Last time the text was on the screen.
    public private(set) var seen: Date

    public init(khatmaID: Int64?, nightNumber: Int, night: Night, started: Date) {
        self.khatmaID = khatmaID
        self.nightNumber = nightNumber
        self.night = night
        self.started = started
        seen = started
    }

    public mutating func move(toRow row: Int, rakaat: Int, at instant: Date) {
        self.row = row
        self.rakaat = rakaat
        seen = instant
        if let heard, heard.last != row + 1 { self.heard = heard + [row + 1] }
    }

    /// The person recites other verses than the proposed ones, at this one. The text is now the whole Quran, where the
    /// voice finds them. The proposed verses before the last place were recited.
    public mutating func leave(at verse: Int, of verses: Int) {
        heard = PrayerText(night: night).rows.prefix(row).compactMap { row in
            if case .verse(let id, _) = row { id } else { nil }
        }
        night = .chosen([], of: verses)
        rakaat = 0
        row = verse - 1
    }

    /// The surahs of which at least half was recited, after the person left the proposed ones.
    public func surahsHeard(in index: MushafIndex) -> [Surah] {
        let heard = Set(heard ?? [])
        return index.surahs.filter { surah in 2 * surah.range.count { heard.contains($0 + 1) } >= surah.range.count }
    }

    /// Verses were proposed for this prayer. It always follows the voice.
    public var isEveryday: Bool { heard != nil || night.rakaaStarts?.isEmpty == false }

    /// Inside the limits of the form, even when the clock of the phone was changed meanwhile.
    public var minutes: Int {
        let limits = NightLimits.minutes
        return min(max(Int(seen.timeIntervalSince(started) / 60), limits.lowerBound), limits.upperBound)
    }
}

/// The text of one prayer: the verses of each rak'a, then the mark where it stops, on the pages of the mushaf.
public struct PrayerText: Equatable, Sendable {
    public enum Row: Hashable, Sendable {
        case verse(id: Int, rakaa: Int)
        case mark(rakaa: Int)

        public var rakaa: Int {
            switch self {
            case .verse(_, let rakaa), .mark(let rakaa): rakaa
            }
        }

        public var isMark: Bool {
            if case .mark = self { true } else { false }
        }
    }

    public let night: Night
    public let rows: [Row]

    public init(night: Night) {
        self.night = night
        var rows: [Row] = []
        for (index, verses) in night.parts.enumerated() {
            rows += verses.map { .verse(id: $0 + 1, rakaa: index + 1) }
            rows.append(.mark(rakaa: index + 1))
        }
        self.rows = rows
    }

    public var rakaat: Int { night.rakaaEnds.count }

    /// A page of the mushaf, or the part of it that belongs to one rak'a.
    public struct Page: Equatable, Sendable {
        /// Its number in the mushaf.
        public let number: Int
        public let rakaa: Int
        /// Its verses. Empty for a rak'a without any.
        public let rows: Range<Int>
        /// The rak'a stops at the end of this page.
        public let endsRakaa: Bool
    }

    /// A verse belongs to the page where it starts, as in the reader. A new rak'a also starts a new page.
    public func pages(in mushaf: MushafIndex) -> [Page] {
        var pages: [Page] = []
        var start = 0
        for (row, content) in rows.enumerated() {
            switch content {
            case .verse(let id, let rakaa):
                let number = mushaf.firstPage(ofVerse: id)
                if case .verse(let next, _) = rows[row + 1], mushaf.firstPage(ofVerse: next) == number { continue }
                pages.append(Page(number: number, rakaa: rakaa, rows: start..<row + 1, endsRakaa: rows[row + 1].isMark))
                start = row + 1
            case .mark(let rakaa):
                if row == start, row == 0 || rows[row - 1].isMark {
                    let number = mushaf.firstPage(ofVerse: max(end(after: rakaa), 1))
                    pages.append(Page(number: number, rakaa: rakaa, rows: row..<row, endsRakaa: true))
                }
                start = row + 1
            }
        }
        return pages
    }

    /// How many verses this many rak'at have.
    public func verses(in rakaat: Int) -> Int { night.parts.prefix(rakaat).reduce(0) { $0 + $1.count } }

    /// The last verse of this many rak'at.
    public func end(after rakaat: Int) -> Int {
        rakaat == 0 ? night.start : night.rakaaEnds[rakaat - 1]
    }

    /// Where each confirmed rak'a stopped, when the last one stopped at `end`. A person may stop before or after the
    /// plan.
    public func confirmedEnds(rakaat: Int, end: Int) -> [Int] {
        rakaat == 0 ? [] : (1..<rakaat).map { min(self.end(after: $0), end) } + [end]
    }
}

/// Cuts a page that is longer than the screen. No part is much shorter than the others, so that a single line is never
/// left alone.
public enum PageParts {
    /// `staysWithNext` says, for each line, that it cannot be the last one of a part: the name of a surah, or the line
    /// before the end of a rak'a.
    public static func split(staysWithNext: [Bool], capacity: Int) -> [Range<Int>] {
        let capacity = max(capacity, 1)
        var parts: [Range<Int>] = []
        var start = 0
        while start < staysWithNext.count {
            let left = staysWithNext.count - start
            let partsLeft = (left + capacity - 1) / capacity
            let full = start + (left + partsLeft - 1) / partsLeft
            var end = full
            while end > start, end < staysWithNext.count, staysWithNext[end - 1] { end -= 1 }
            if end == start { end = full }  // Nothing can stay together on such a small screen.
            parts.append(start..<end)
            start = end
        }
        return parts
    }
}

/// How fast the text goes on without the microphone (FR-053). `speed` is from 1 to 10: 110 to 380 letters per minute.
/// 67 reciters of Warsh take 114 to 300, see docs/voice-following.md.
public struct Pace: Sendable {
    public static let speeds = 1...10
    /// After a pause of the screen, the text must not jump to catch up.
    private static let longestStep = 0.5

    private let lettersPerSecond: Double

    public init(speed: Int) { lettersPerSecond = Double(80 + 30 * speed) / 60 }

    public func letters(in seconds: Double) -> Double { min(max(seconds, 0), Self.longestStep) * lettersPerSecond }
}
