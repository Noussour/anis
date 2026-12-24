import Foundation

/// The letters of some verses, one after the other. A place in it is a number of letters.
public struct Passage: Sendable {
    fileprivate let letters: [Unicode.Scalar]
    /// Letters until the end of each verse.
    private let ends: [Int]

    /// `verses` are the letters of each verse, from `Letters.of`.
    public init(verses: [[Unicode.Scalar]]) {
        letters = Array(verses.joined())
        ends = verses.reduce(into: []) { $0.append(($0.last ?? 0) + $1.count) }
    }

    public var count: Int { letters.count }
    public var verses: Int { ends.count }

    public func start(of verse: Int) -> Int { verse == 0 ? 0 : ends[verse - 1] }
    public func end(of verse: Int) -> Int { ends[verse] }

    /// The verse of this letter, from 0, or the number of verses after the last letter.
    public func verse(at place: Int) -> Int { ends.count { $0 <= place } }
}

/// Finds where a person is in a known passage, from the letters a speech model hears. The same rules as in
/// shared/reference/follower.py, which explains the numbers. It never corrects or judges.
public struct Follower: Sendable {
    private static let back = 120
    private static let ahead = 250
    private static let shortest = 10
    private static let mostErrors = 0.3
    private static let distanceCost = 0.001
    private static let far = 25
    private static let behind = 20
    private static let farLetters = 24
    private static let confirm = 2
    private static let confirmFar = 4
    private static let agree = -6...30
    private static let nearly = 2
    private static let wait = 3.5
    private static let lookLetters = 16
    private static let confirmLook = 3
    private static let clear = 0.1

    public let passage: Passage
    /// Letters recited since the start of the passage.
    public private(set) var position = 0
    /// The verse being recited, from 0, or the number of verses when everything is finished.
    public private(set) var verse = 0
    private var last = 0
    private var agreed = 0
    private var since: Double?
    private var span: Range<Int>?

    public init(_ passage: Passage) { self.passage = passage }

    /// The person moved the text by hand.
    public mutating func move(to position: Int) {
        self.position = position
        verse = passage.verse(at: position)
        last = position
        agreed = 0
        since = nil
        span = nil
    }

    /// The person starts anywhere between these letters. Nothing is known until the place is found.
    public mutating func look(in letters: Range<Int>) {
        move(to: letters.lowerBound)
        span = letters.lowerBound..<min(letters.upperBound + Self.ahead, passage.count)
    }

    public var isLooking: Bool { span != nil }

    /// The letter to show: never in the next verse before the current one is surely finished.
    public var place: Int {
        verse == passage.verses
            ? passage.count : min(max(position, passage.start(of: verse)), passage.end(of: verse) - 1)
    }

    /// `heard` is what the model wrote for the last 7 seconds, and `now` is in seconds. Returns whether it was found.
    @discardableResult
    public mutating func hear(_ heard: [Unicode.Scalar], isPause: Bool, now: Double) -> Bool {
        let found = locate(heard)
        let reached = passage.verse(at: position + Self.nearly)
        var sure = passage.verse(at: position - Self.nearly - 1)
        if reached > max(sure, verse) {
            let start = since ?? now
            since = start
            if isPause || now - start >= Self.wait {
                sure = reached
                since = nil
            }
        } else {
            since = nil
        }
        if sure > verse || position < passage.start(of: verse) - Self.nearly - 2 { verse = sure }
        return found
    }

    private mutating func locate(_ all: [Unicode.Scalar]) -> Bool {
        // The window cuts the first letter.
        let heard = all.count > Self.shortest + 1 ? all.dropFirst() : all[...]
        guard heard.count >= Self.shortest else {
            agreed = 0
            return false
        }
        let searched = span ?? max(0, position - Self.back)..<min(passage.count, position + Self.ahead)
        let first = searched.lowerBound
        let near = Array(passage.letters[searched])
        // Fewest changes between what was heard and any part of the passage that ends at each letter.
        var costs = [Int](repeating: 0, count: near.count + 1)
        for (row, letter) in heard.enumerated() {
            var diagonal = costs[0]
            costs[0] = row + 1
            for column in near.indices {
                let above = costs[column + 1]
                costs[column + 1] = min(diagonal + (letter == near[column] ? 0 : 1), above + 1, costs[column] + 1)
                diagonal = above
            }
        }
        if span != nil { return look(first, costs, heard.count) }
        let count = Double(heard.count)
        let scores = costs.enumerated().map { index, cost in
            Double(cost) / count + Self.distanceCost * Double(abs(first + index - position))
        }
        guard let best = scores.indices.min(by: { scores[$0] < scores[$1] }),
            Double(costs[best]) / count <= Self.mostErrors
        else {
            agreed = 0
            return false
        }
        let end = first + best
        agree(on: end)
        let isFar = end > position + Self.far || end < position - Self.behind
        if agreed >= (isFar ? Self.confirmFar : Self.confirm), !isFar || heard.count >= Self.farLetters {
            position = end
        }
        return true
    }

    private mutating func look(_ first: Int, _ costs: [Int], _ count: Int) -> Bool {
        guard let least = costs.min(), let best = costs.firstIndex(of: least) else { return false }
        let other = costs.indices.lazy.filter { abs($0 - best) > Self.agree.upperBound }.map { costs[$0] }.min()
        // A verse that is twice on the page says nothing alone.
        guard Double(least) / Double(count) <= Self.mostErrors,
            Double((other ?? count) - least) / Double(count) >= Self.clear
        else {
            agreed = 0
            return false
        }
        agree(on: first + best)
        guard agreed >= Self.confirmLook, count >= Self.lookLetters else { return false }
        position = last
        span = nil
        return true
    }

    private mutating func agree(on end: Int) {
        agreed = agreed > 0 && Self.agree.contains(end - last) ? agreed + 1 : 1
        last = end
    }
}

/// The letters of a verse as the speech model writes them: no marks, no numbers, one form for each letter. Only for
/// comparing. The text on the screen is never made from them.
public enum Letters {
    private static let kept = Set("ءابتثجحخدذرزسشصضطظعغفقكلمنهوي".unicodeScalars)
    private static let folded: [Unicode.Scalar: Unicode.Scalar] = [
        "أ": "ا", "إ": "ا", "آ": "ا", "ٱ": "ا", "ٲ": "ا", "ٳ": "ا", "ى": "ي", "ئ": "ي", "ے": "ي", "ی": "ي", "ؤ": "و",
        "ة": "ه", "ک": "ك",
    ]

    public static func of(_ text: some StringProtocol) -> [Unicode.Scalar] {
        text.unicodeScalars.map { folded[$0] ?? $0 }.filter(kept.contains)
    }
}

/// Says whether the voice pauses: the last 0.3 seconds are much softer than the loud parts of the last 7. It never
/// looks at words.
public struct Pause: Sendable {
    /// Seconds of sound in one piece.
    public static let pieceLength = 0.1
    private static let pieces = 70
    private static let recent = 3
    private static let softer = 12.0

    private var levels: [Double] = []

    public init() {}

    public mutating func add(decibels: Double) { levels = levels.suffix(Self.pieces - 1) + [decibels] }

    public var isPause: Bool {
        guard let loudest = levels.suffix(Self.recent).max() else { return true }
        return loudest < levels.sorted()[(levels.count - 1) * 4 / 5] - Self.softer
    }

    /// Loudness of samples between -1 and 1. 0 is the loudest, and complete silence is -90.
    public static func decibels(_ samples: some Collection<Float>) -> Double {
        guard !samples.isEmpty else { return -90 }
        let energy = samples.reduce(0.0) { $0 + Double($1) * Double($1) } / Double(samples.count)
        return max(10 * log10(max(energy, 1e-18)), -90)
    }
}
