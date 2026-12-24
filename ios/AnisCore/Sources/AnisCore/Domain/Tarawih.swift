import Foundation

/// A prayer that was started and is not confirmed yet. Closing the app loses at most the current rak'a (QR-007).
public struct PrayerDraft: Codable, Equatable, Sendable {
    /// Nil for the example plan of a guest.
    public let khatmaID: Int64?
    public let nightNumber: Int
    public let night: Night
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
    }

    /// Inside the limits of the form, even when the clock of the phone was changed meanwhile.
    public var minutes: Int {
        let limits = NightLimits.minutes
        return min(max(Int(seen.timeIntervalSince(started) / 60), limits.lowerBound), limits.upperBound)
    }
}

/// The rows of the tarawih screen: the verses of each rak'a, then the mark where it stops. The next rak'a follows its
/// mark, so its first lines are visible before the current one ends.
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
        var start = night.start
        for (index, end) in night.rakaaEnds.enumerated() {
            rows += (start..<end).map { .verse(id: $0 + 1, rakaa: index + 1) }
            rows.append(.mark(rakaa: index + 1))
            start = end
        }
        self.rows = rows
    }

    public var rakaat: Int { night.rakaaEnds.count }

    /// How many rak'at were probably finished. `top` is the first visible row and `mark` the first visible mark. It is
    /// an estimate, so the person confirms it.
    public func finished(top: Int, mark: Int?) -> Int {
        mark.map { rows[$0].rakaa } ?? rows[top].rakaa - 1
    }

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

/// How far the text moves for one tap (FR-052). Distances are in points from the top edge.
public enum Blocks {
    /// Lines that stay visible, so that the eye finds its place again.
    private static let kept = 2

    public struct Line: Equatable, Sendable {
        public let top, bottom: Double

        public init(top: Double, bottom: Double) {
            self.top = top
            self.bottom = bottom
        }
    }

    /// The second last full line comes to the top. The text always moves, even with huge letters.
    public static func forward(_ lines: [Line], height: Double) -> Double {
        let full = full(lines, height: height)
        let distance = full.count > kept ? full[full.count - kept].top : 0
        return distance > 0 ? distance : height / 2
    }

    /// The second full line goes to the bottom.
    public static func back(_ lines: [Line], height: Double) -> Double {
        let full = full(lines, height: height)
        let distance = full.count > kept ? height - full[kept - 1].bottom : 0
        return distance > 0 ? distance : height / 2
    }

    private static func full(_ lines: [Line], height: Double) -> [Line] {
        lines.filter { $0.top >= 0 && $0.bottom <= height }
    }
}

/// Distance of the slow scrolling (FR-053). `speed` is from 1 to 10: 10 to 46 lines per minute.
public struct SlowScroll: Sendable {
    public static let speeds = 1...10
    /// After a pause of the screen, the text must not jump to catch up.
    private static let longestFrame = 0.1

    private let pointsPerSecond: Double

    public init(speed: Int, lineHeight: Double) {
        pointsPerSecond = Double(6 + 4 * speed) * lineHeight / 60
    }

    public func distance(in seconds: Double) -> Double {
        min(max(seconds, 0), Self.longestFrame) * pointsPerSecond
    }
}

/// Says whether someone is speaking, from the loudness of short pieces of sound. It learns the noise of the room, such
/// as a fan, and never looks at words. The numbers are starting points, to adjust on real phones.
public struct VoiceActivity: Sendable {
    /// Seconds of sound in one piece.
    public static let pieceLength = 0.1
    /// A voice is at least this much louder than the room, in decibels.
    private static let margin = 8.0
    /// A cough or a door is shorter than this.
    private static let piecesToStart = 3
    /// A breath between two verses is shorter than this.
    private static let piecesToStop = 15
    /// The room is learned quickly when it gets quieter and slowly when it gets louder.
    private static let risePerPiece = 0.02

    private var room: Double?
    private var loud = 0
    private var quiet = 0
    public private(set) var isSpeaking = false

    public init() {}

    public mutating func add(decibels: Double) {
        room = room.map { decibels < $0 ? decibels : $0 + Self.risePerPiece } ?? decibels
        if decibels > (room ?? decibels) + Self.margin {
            loud += 1
            quiet = 0
        } else {
            quiet += 1
            loud = 0
        }
        if loud >= Self.piecesToStart {
            isSpeaking = true
        } else if quiet >= Self.piecesToStop {
            isSpeaking = false
        }
    }

    /// Loudness of samples between -1 and 1. 0 is the loudest, and complete silence is -90.
    public static func decibels(_ samples: some Collection<Float>) -> Double {
        guard !samples.isEmpty else { return -90 }
        let energy = samples.reduce(0.0) { $0 + Double($1) * Double($1) } / Double(samples.count)
        return max(10 * log10(max(energy, 1e-18)), -90)
    }
}
