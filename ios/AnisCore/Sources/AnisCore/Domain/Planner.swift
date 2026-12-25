/// One planned night: the verses after `start` up to `end`, cut into one part per rak'a.
public struct Night: Codable, Equatable, Sendable {
    public let start: Int
    public let end: Int
    public let rakaaEnds: [Int]
    /// Where each rak'a starts, when the person chose its verses. Nil in a plan, where each one goes on from the one
    /// before. Empty when nothing was chosen: the voice says where the person is in the Quran.
    public let rakaaStarts: [Int]?

    public init(start: Int, end: Int, rakaaEnds: [Int]) {
        self.init(start: start, end: end, rakaaEnds: rakaaEnds, rakaaStarts: nil)
    }

    private init(start: Int, end: Int, rakaaEnds: [Int], rakaaStarts: [Int]?) {
        self.start = start
        self.end = end
        self.rakaaEnds = rakaaEnds
        self.rakaaStarts = rakaaStarts
    }

    /// A prayer outside a khatma, with the verses of each rak'a in any order. `verses` are all the ones of the Quran.
    public static func chosen(_ rakaat: [Range<Int>], of verses: Int) -> Night {
        guard let first = rakaat.first, let last = rakaat.last else {
            return Night(start: 0, end: verses, rakaaEnds: [verses], rakaaStarts: [])
        }
        return Night(
            start: first.lowerBound, end: last.upperBound, rakaaEnds: rakaat.map(\.upperBound),
            rakaaStarts: rakaat.map(\.lowerBound))
    }

    /// The verses of each rak'a.
    public var parts: [Range<Int>] {
        let starts = rakaaStarts.flatMap { $0.isEmpty ? nil : $0 } ?? [start] + rakaaEnds.dropLast()
        return zip(starts, rakaaEnds).map { $0..<$1 }
    }

    /// The whole Quran, where the voice finds the person.
    public var isAnywhere: Bool { rakaaStarts?.isEmpty == true }

    /// With more nights than verses, some nights have nothing.
    public var isEmpty: Bool { rakaaStarts == nil && start == end }
}

/// Khatma planner. The rules are in docs/planner.md and shared/fixtures/planner.json proves them.
public struct Planner: Sendable {
    public enum Failure: Error {
        case invalidRange
    }

    private static let tolerancePercent = 15

    private let mushaf: Mushaf

    public init(mushaf: Mushaf) {
        self.mushaf = mushaf
    }

    /// Replanning is the same call, made from the verse the person really reached.
    public func plan(from start: Int, to target: Int, nights: Int, rakaat: Int) throws(Failure) -> [Night] {
        var result: [Night] = []
        var from = start
        for end in try split(from: start, to: target, parts: nights) {
            result.append(Night(start: from, end: end, rakaaEnds: try split(from: from, to: end, parts: rakaat)))
            from = end
        }
        return result
    }

    /// How much heavier each remaining night is than first planned, in percent, rounded half up.
    public func loadChangePercent(from start: Int, to target: Int, nights: Int, position: Int, nightsLeft: Int) -> Int {
        let planned = mushaf.letters(from: start, to: target) * nightsLeft
        let actual = mushaf.letters(from: position, to: target) * nights
        let (quotient, remainder) = ((actual - planned) * 200 + planned).quotientAndRemainder(dividingBy: 2 * planned)
        return remainder < 0 ? quotient - 1 : quotient
    }

    /// Cuts the verses between two positions into near-equal parts and returns the end of each part.
    func split(from start: Int, to end: Int, parts: Int) throws(Failure) -> [Int] {
        guard parts >= 1, start >= 0, start <= end, end <= mushaf.last else { throw .invalidRange }
        let total = mushaf.letters(from: start, to: end)
        var stops: [Int] = []
        var previous = start
        for part in 1..<max(parts, 1) {
            previous = closestStop(
                from: start, to: end, after: previous, parts: parts, ideal: total * part, total: total)
            stops.append(previous)
        }
        return stops + [end]
    }

    /// Prefers a surah end, then a division end, inside the tolerance; otherwise the closest verse end.
    private func closestStop(from start: Int, to end: Int, after previous: Int, parts: Int, ideal: Int, total: Int)
        -> Int
    {
        var best = (position: previous, rank: -1, distance: 0)
        for position in previous...end {
            // Multiplied by the number of parts, so the arithmetic stays in whole numbers.
            let reached = mushaf.letters(from: start, to: position) * parts
            let distance = abs(reached - ideal)
            let near = distance * 100 <= total * Self.tolerancePercent
            let rank = near ? mushaf.rank(at: position).rawValue : Mushaf.Rank.verse.rawValue
            if rank > best.rank || (rank == best.rank && distance < best.distance) {
                best = (position, rank, distance)
            }
            if reached > ideal && !near { break }
        }
        return best.position
    }
}
