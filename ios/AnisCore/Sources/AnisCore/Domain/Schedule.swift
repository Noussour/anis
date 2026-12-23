import Foundation

/// Every night of a khatma for one person: recited, missed, next or later. The rules are in docs/planner.md and
/// shared/fixtures/schedule.json proves them.
public struct Schedule: Equatable, Sendable {
    public static let lastNight = 30
    private static let noon = 12

    public enum State: String, Sendable {
        case recited = "RECITED"
        case missed = "MISSED"
        case next = "NEXT"
        case later = "LATER"
        case free = "FREE"
    }

    /// One night. `verses` is nil when the night is missed or free.
    public struct Entry: Equatable, Identifiable, Sendable {
        public let night: Int
        public let state: State
        public let verses: Night?

        public var id: Int { night }
    }

    public let position: Int
    /// The night to recite now, or nil when nothing is left to plan.
    public let next: Entry?
    public let nightsLeft: Int
    /// How much heavier each remaining night is than first planned, in percent.
    public let loadChange: Int
    public let nights: [Entry]

    /// A night belongs to its evening until noon the next day: people pray after midnight.
    public static func night(at instant: Date, firstEvening: Day, secondsFromUTC: Int) -> Int {
        Day(instant.addingTimeInterval(Double(-noon * 3600)), secondsFromUTC: secondsFromUTC) - firstEvening + 1
    }

    public init(planner: Planner, khatma: Khatma, logs: [NightLog], today: Int) throws(Planner.Failure) {
        let draft = khatma.draft
        let recited = Dictionary(logs.map { ($0.night, $0) }) { first, _ in first }
        let lastRecited = recited.keys.max() ?? 0
        let position = max(draft.start, logs.map(\.end).max() ?? 0)
        let isFinished = position >= draft.target
        let firstOpen = max(lastRecited + 1, min(today, Self.lastNight + 1))
        let hasNext = !isFinished && firstOpen <= Self.lastNight

        var planned: [Int: Night] = [:]
        var left = 0
        var loadChange = 0
        if hasNext {
            // After the planned nights, a reserve night takes everything left.
            left = max(draft.nights - firstOpen + 1, 1)
            let plan = try planner.plan(from: position, to: draft.target, nights: left, rakaat: draft.rakaat)
            for (offset, verses) in plan.enumerated() { planned[firstOpen + offset] = verses }
            if firstOpen > 1 {
                loadChange = planner.loadChangePercent(
                    from: draft.start, to: draft.target, nights: draft.nights, position: position, nightsLeft: left)
            }
        }

        let count = max(draft.nights, lastRecited, hasNext ? firstOpen : 0)
        nights = (1...max(count, 1)).map { night in
            if let log = recited[night] {
                Entry(night: night, state: .recited, verses: Night(start: log.start, end: log.end, rakaaEnds: []))
            } else if let verses = planned[night] {
                Entry(night: night, state: night == firstOpen ? .next : .later, verses: verses)
            } else {
                Entry(night: night, state: isFinished && night > lastRecited ? .free : .missed, verses: nil)
            }
        }
        next = hasNext ? nights[firstOpen - 1] : nil
        self.position = position
        nightsLeft = left
        self.loadChange = loadChange
    }

    /// At most `count` nights in a row with the next one in the middle, or close to it near the first and last nights.
    /// The last nights when nothing is left to plan.
    public func nights(aroundNext count: Int) -> ArraySlice<Entry> {
        let middle = (next?.night ?? nights.count) - 1
        let first = max(0, min(middle - count / 2, nights.count - count))
        return nights[first..<min(first + count, nights.count)]
    }
}
