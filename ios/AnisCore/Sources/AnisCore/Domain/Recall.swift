import Foundation

/// How well a person knows one surah.
public struct Recall: Equatable, Sendable {
    /// Times in a row by heart, up to 6. From `known`, the surah counts as known.
    public let step: Int
    /// Seconds since 1970, or 0 when it was never recited here.
    public let last: Int

    public init(step: Int, last: Int) {
        self.step = step
        self.last = last
    }

    public var isKnown: Bool { step >= Recalls.known }

    /// After one more recitation.
    public func rated(byHeart: Bool, at now: Int) -> Recall {
        Recall(step: byHeart ? min(step + 1, Recalls.gaps.count - 1) : max(min(step, Recalls.known) - 1, 0), last: now)
    }
}

/// Which two surahs to propose for a prayer, so that they change and come back before they are forgotten. The same
/// rules as in shared/reference/recall.py. The reasons are in docs/everyday-prayer.md.
public enum Recalls {
    public static let known = 3
    static let gaps = [0, 0, 0, 1, 3, 7, 21]
    private static let ladder = (78...114).reversed()
    private static let day = 86_400

    /// Two surahs in the order of the mushaf. One is being learned, the other is known and waits for the longest time.
    /// `shown` were already proposed for this prayer, and count as just recited.
    public static func suggest(_ memory: [Int: Recall], now: Int, shown: [Int] = []) -> [Int] {
        var last = memory.mapValues(\.last)
        for (index, surah) in shown.enumerated() { last[surah] = now + index }
        func earliest(_ surahs: some Sequence<Int>, _ moment: (Int) -> Int) -> [Int] {
            surahs.sorted { (moment($0), -$0) < (moment($1), -$1) }
        }
        let review = earliest(memory.filter(\.value.isKnown).keys) {
            last[$0, default: 0] + gaps[memory[$0]!.step] * day
        }
        // Two are learned at a time, or three when nothing is known, so that no surah is in every prayer.
        let unknown = ladder.filter { memory[$0]?.isKnown != true }.prefix(review.isEmpty ? 3 : 2)
        let learning = earliest(unknown) { last[$0, default: 0] }
        return Array((learning.prefix(review.isEmpty ? 2 : 1) + review).prefix(2)).sorted()
    }
}
