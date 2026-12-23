/// Where a recitation may stop, and how many letters come before each stop.
/// A position is a verse boundary: 0 is before the first verse, `last` is after the last one.
public struct Mushaf: Sendable {
    enum Rank: Int, Sendable {
        case verse, division, surah
    }

    private let lettersUntil: [Int]
    private let ranks: [Rank]

    public init(lettersUntil: [Int], surahEnds: [Int], divisionEnds: [Int]) {
        var ranks = [Rank](repeating: .verse, count: lettersUntil.count)
        for position in divisionEnds { ranks[position] = .division }
        for position in surahEnds { ranks[position] = .surah }
        self.lettersUntil = lettersUntil
        self.ranks = ranks
    }

    public var last: Int { lettersUntil.count - 1 }

    func letters(from start: Int, to end: Int) -> Int {
        lettersUntil[end] - lettersUntil[start]
    }

    func rank(at position: Int) -> Rank {
        ranks[position]
    }
}
