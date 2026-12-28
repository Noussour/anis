import Foundation

/// The letters of some verses, one after the other. A place in it is a number of letters.
public struct Passage: Sendable {
    fileprivate let letters: [Unicode.Scalar]
    /// Letters until the end of each verse.
    private let ends: [Int]
    /// Verses whose words a person also says outside them, like the words before a recitation.
    private let common: Set<Int>
    /// Whether a person who is not near the last place is looked for everywhere in it.
    public let isSearched: Bool
    /// Al-Fatiha, when it is said before each part but is not in the passage. The text never moves to it.
    fileprivate let opening: ArraySlice<Unicode.Scalar>
    /// The first verse of each part.
    private let parts: [Int]

    /// `verses` are the letters of each verse, from `Letters.of`. Hearing the `common` ones, counted from 0, does not
    /// say where the person is.
    public init(
        verses: [[Unicode.Scalar]], common: Set<Int> = [], isSearched: Bool = false, opening: [Unicode.Scalar] = [],
        parts: [Int] = [0]
    ) {
        self.isSearched = isSearched
        self.opening = opening[...]
        self.parts = parts
        letters = Array(verses.joined())
        ends = verses.reduce(into: []) { $0.append(($0.last ?? 0) + $1.count) }
        self.common = common
    }

    public var count: Int { letters.count }
    public var verses: Int { ends.count }

    public func start(of verse: Int) -> Int { verse == 0 ? 0 : ends[verse - 1] }
    public func end(of verse: Int) -> Int { ends[verse] }

    /// The verse of this letter, from 0, or the number of verses after the last letter.
    public func verse(at place: Int) -> Int { ends.count { $0 <= place } }

    /// Where each part starts, and its number of letters.
    fileprivate var spans: [Range<Int>] {
        parts.indices.map { start(ofPart: $0)..<(next(after: $0) ?? count) }
    }
    fileprivate func part(at place: Int) -> Int { max(parts.count { start(of: $0) <= place } - 1, 0) }
    fileprivate func start(ofPart part: Int) -> Int { start(of: parts[part]) }
    /// Where the part after this one starts, or nil for the last one.
    fileprivate func next(after part: Int) -> Int? { part + 1 < parts.count ? start(ofPart: part + 1) : nil }

    /// The end of what was heard, or the middle, because the end can be a few letters too far.
    fileprivate func isCommon(_ end: Int, _ count: Int) -> Bool {
        common.contains { verse in
            [end, end - count / 2].contains { start(of: verse) < $0 && $0 <= self.end(of: verse) }
        }
    }
}

/// Finds where a person is in a known passage, from the letters a speech model hears. The same rules as in
/// shared/reference/follower.py, which explains the numbers. It never corrects or judges.
public struct Follower: Sendable {
    private static let back = 120
    private static let ahead = 250
    private static let shortest = 10
    private static let longest = 64
    private static let mostErrors = 0.3
    private static let distanceCost = 0.001
    private static let far = 25
    private static let behind = 20
    private static let farLetters = 24
    private static let confirm = 2
    private static let confirmFar = 4
    private static let agree = -6...30
    private static let joined = 10
    private static let skipped = 4
    private static let sureErrors = 0.25
    private static let sureClear = 0.1
    private static let nearly = 2
    private static let wait = 3.5
    private static let searchLetters = 16
    private static let confirmSearch = 3
    private static let clear = 0.15
    private static let elsewhere = 0.15
    private static let around = 1500
    private static let openingErrors = 0.25
    private static let confirmOpening = 4
    private static let openingGap = 20.0

    public let passage: Passage
    /// Letters recited since the start of the passage.
    public private(set) var position = 0
    /// The first letter that was heard without a gap until `position`.
    private var first: Int?
    /// The verse being recited, from 0, or the number of verses when everything is finished.
    public private(set) var verse = 0
    private var last = 0
    private var agreed = 0
    private var since: Double?
    private var lastFar = 0
    private var agreedFar = 0
    private var span: Range<Int>?
    /// The part whose opening was heard.
    private var opened: Int?
    private var heardOpening: Double?
    private var agreedOpening = 0

    public init(_ passage: Passage) { self.passage = passage }

    /// The person moved the text by hand.
    public mutating func move(to position: Int) {
        self.position = position
        first = nil
        verse = passage.verse(at: position)
        last = position
        agreed = 0
        agreedFar = 0
        since = nil
        span = nil
    }

    /// The person starts anywhere, probably between these letters. Nothing is known until the place is found.
    public mutating func look(in letters: Range<Int>) {
        move(to: letters.lowerBound)
        span = letters.lowerBound..<letters.upperBound + Self.ahead
    }

    public var isLooking: Bool { span != nil }

    /// The letter to show: never in the next verse before the current one is surely finished.
    public var place: Int {
        verse == passage.verses
            ? passage.count : min(max(position, passage.start(of: verse)), passage.end(of: verse) - 1)
    }

    /// The letters to show as recited: from the first one heard in the verse to the last one, and at least one. A word
    /// that was not heard yet is outside, and nothing says that it is missing.
    public var band: Range<Int> {
        var shown = min(verse, passage.verses - 1)
        // It is finished, and nothing of the next one was heard: the band waits there.
        if shown > 0, first != nil, position <= passage.start(of: shown) + Self.nearly { shown -= 1 }
        let (start, end) = (passage.start(of: shown), passage.end(of: shown))
        let place = min(max(position, start), end - 1)
        let from = min(max(first ?? place, start), place)
        return from..<(place == end - 1 ? end : max(place, from + 1))
    }

    /// The last `count` letters before this place were heard.
    fileprivate mutating func arrive(at place: Int, count: Int) {
        let start = max(0, place - count)
        first = first.map { start > position + Self.skipped ? start : min($0, start) } ?? start
        position = place
    }

    /// Letters heard without a gap until the position.
    fileprivate var heard: Int { position - (first ?? position) }

    /// `heard` is what the model wrote for the last 7 seconds, and `now` is in seconds. Returns whether it was found.
    @discardableResult
    public mutating func hear(_ heard: [Unicode.Scalar], isPause: Bool, now: Double) -> Bool {
        let found = locate(heard)
        listenForOpening(heard, found: found, now: now)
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

    /// Heard once more, the opening says that the next part begins, even when the end of the last one was not heard.
    private mutating func listenForOpening(_ all: [Unicode.Scalar], found: Bool, now: Double) {
        let heard = all.suffix(Self.longest)
        guard !found, !passage.opening.isEmpty, heard.count >= Self.farLetters,
            let cost = Self.costs(heard, passage.opening).min(),
            Double(cost) / Double(heard.count) <= Self.openingErrors
        else {
            agreedOpening = 0
            return
        }
        agreedOpening += 1
        guard agreedOpening >= Self.confirmOpening else { return }
        let isNew = heardOpening.map { now - $0 >= Self.openingGap } ?? true
        heardOpening = now
        guard isNew else { return }
        var part = passage.part(at: position)
        if let next = passage.next(after: part) {
            // Without an earlier opening, half of the part says that it was recited.
            let first = passage.start(ofPart: part)
            if opened == part || opened == nil && 2 * (position - first) >= next - first {
                part += 1
                move(to: next)
            }
        }
        opened = part
    }

    private mutating func locate(_ all: [Unicode.Scalar]) -> Bool {
        // The window cuts the first letter.
        let heard = (all.count > Self.shortest + 1 ? all.dropFirst() : all[...]).suffix(Self.longest)
        guard heard.count >= Self.shortest else {
            agreed = 0
            agreedFar = 0
            return false
        }
        if span == nil, isNear(heard) {
            agreedFar = 0
            return true
        }
        agreed = 0
        return passage.isSearched && search(heard)
    }

    private mutating func isNear(_ heard: ArraySlice<Unicode.Scalar>) -> Bool {
        let count = Double(heard.count)
        let first = max(0, position - Self.back)
        let costs = Self.costs(heard, passage.letters[first..<min(passage.count, position + Self.ahead)])
        var best = (index: 0, score: Double.infinity)
        for (index, cost) in costs.enumerated() {
            let score = Double(cost) / count + Self.distanceCost * Double(abs(first + index - position))
            if score < best.score { best = (index, score) }
        }
        let end = first + best.index
        let isFar = end > position + Self.far || end < position - Self.behind
        guard Double(costs[best.index]) / count <= Self.mostErrors, !(isFar && passage.isCommon(end, heard.count))
        else {
            return false
        }
        agreed = agreed > 0 && Self.agree.contains(end - last) ? agreed + 1 : 1
        last = end
        // After words that were not understood, a person who simply went on is far too.
        let goesOn = position < end && end <= position + heard.count + Self.joined
        let isSure = goesOn && Self.isClear(costs, best.index, count)
        if agreed >= (isFar && !isSure ? Self.confirmFar : Self.confirm), !isFar || heard.count >= Self.farLetters {
            arrive(at: end, count: heard.count)
        }
        return true
    }

    /// Few errors, and every other place is worse.
    private static func isClear(_ costs: [Int], _ best: Int, _ count: Double) -> Bool {
        let others = costs.indices.lazy.filter { abs($0 - best) > agree.upperBound }.map { costs[$0] }
        let other = others.min().map(Double.init) ?? count
        return Double(costs[best]) / count <= sureErrors && (other - Double(costs[best])) / count >= sureClear
    }

    /// Looks in the whole passage. A place must be much better than every other one, and more so when it is far.
    private mutating func search(_ heard: ArraySlice<Unicode.Scalar>) -> Bool {
        let count = Double(heard.count)
        let near = span ?? position - Self.around..<position + Self.around
        let costs = Self.costs(heard, passage.letters[...])
        func score(_ index: Int) -> Double {
            Double(costs[index]) / count + (index >= near.lowerBound && index <= near.upperBound ? 0 : Self.elsewhere)
        }
        var end = 0
        for index in costs.indices where score(index) < score(end) { end = index }
        var other = 1.0
        for index in costs.indices where abs(index - end) > Self.agree.upperBound { other = min(other, score(index)) }
        guard Double(costs[end]) / count <= Self.mostErrors, other - score(end) >= Self.clear,
            !passage.isCommon(end, heard.count)
        else {
            agreedFar = 0
            return false
        }
        agreedFar = agreedFar > 0 && Self.agree.contains(end - lastFar) ? agreedFar + 1 : 1
        lastFar = end
        guard agreedFar >= Self.confirmSearch, heard.count >= Self.searchLetters else { return false }
        move(to: end)
        arrive(at: end, count: heard.count)
        return true
    }

    /// Fewest changes between what was heard and any part of the text that ends at each letter, from before the first
    /// one. Each column of the usual table is kept in the bits of two numbers (Myers, 1999,
    /// doi.org/10.1145/316542.316550), so that the whole Quran takes a few milliseconds.
    private static func costs(_ heard: ArraySlice<Unicode.Scalar>, _ text: ArraySlice<Unicode.Scalar>) -> [Int] {
        // The place of each letter in the block of Arabic of Unicode, where all of them are.
        var places = [UInt64](repeating: 0, count: 256)
        for (row, letter) in heard.enumerated() { places[Int(letter.value & 255)] |= 1 << UInt64(row) }
        let high: UInt64 = 1 << UInt64(heard.count - 1)
        var more = UInt64.max
        var less: UInt64 = 0
        var cost = heard.count
        var costs = [cost]
        costs.reserveCapacity(text.count + 1)
        for letter in text {
            let same = places[Int(letter.value & 255)]
            let down = same | less
            let across = (((same & more) &+ more) ^ more) | same
            let up = less | ~(across | more)
            let lower = more & across
            if up & high != 0 { cost += 1 } else if lower & high != 0 { cost -= 1 }
            costs.append(cost)
            more = (lower << 1) | ~(down | (up << 1))
            less = (up << 1) & down
        }
        return costs
    }
}

/// Follows an everyday prayer. The person is expected in the verses proposed for it, and may recite others. The same
/// rules as `PrayerFollower` in shared/reference/follower.py.
public struct PrayerFollower: Sendable {
    /// Follows the proposed verses.
    private var chosen: Follower
    /// Looks in the whole Quran while the person is not in the proposed verses. Nil when there is nowhere else to look.
    private var whole: Follower?
    /// Where each part of the proposed verses starts in the whole Quran, in letters.
    private let starts: [Int]
    /// The person recites verses that were not proposed. From then on, places are in the whole Quran.
    public private(set) var hasLeft = false

    public init(_ passage: Passage, whole: Passage? = nil, starts: [Int] = []) {
        chosen = Follower(passage)
        self.whole = whole.map(Follower.init)
        self.starts = starts
        expect()
    }

    private var current: Follower { hasLeft ? whole ?? chosen : chosen }

    /// The letter to show. Nil while the person is looked for.
    public var place: Int? { current.isLooking ? nil : current.place }
    public var position: Int { current.position }
    /// The letters to show as recited.
    public var band: Range<Int> { current.band }

    /// The person moved the text by hand.
    public mutating func move(to position: Int) {
        if hasLeft { whole?.move(to: position) } else { chosen.move(to: position) }
        expect()
    }

    /// The person starts anywhere, probably between these letters.
    public mutating func look(in letters: Range<Int>) { chosen.look(in: letters) }

    @discardableResult
    public mutating func hear(_ heard: [Unicode.Scalar], isPause: Bool, now: Double) -> Bool {
        if hasLeft { return whole?.hear(heard, isPause: isPause, now: now) == true }
        if chosen.hear(heard, isPause: isPause, now: now) {
            expect()
            return true
        }
        guard whole?.hear(heard, isPause: isPause, now: now) == true, let place = whole?.position else { return false }
        if let here = placeInChosen(place) {
            chosen.move(to: here)
            chosen.arrive(at: here, count: whole?.heard ?? 0)
            expect()
        } else {
            hasLeft = true
        }
        return true
    }

    /// The verses of the current part are a little more probable than the others.
    private mutating func expect() {
        guard whole != nil, !hasLeft else { return }
        let part = chosen.passage.part(at: chosen.position)
        whole?.look(in: starts[part]..<starts[part] + chosen.passage.spans[part].count)
    }

    private func placeInChosen(_ place: Int) -> Int? {
        zip(chosen.passage.spans, starts).first { span, start in
            0 < place - start && place - start <= span.count
        }.map { $0.0.lowerBound + place - $0.1 }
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

    /// The characters of `text` to put the band behind, counted as in `NSString`: whole words, from the first to the last
    /// one with a letter of `band`. `start` is the number of letters before `text`. The number of a verse goes with the
    /// word before it, and any other sign with the word after it.
    public static func lit(_ text: String, from start: Int, band: Range<Int>) -> Range<Int>? {
        var found: Range<Int>?
        var (before, place) = (start, 0)
        for word in text.split(separator: " ", omittingEmptySubsequences: false) {
            let (count, length) = (of(word).count, word.utf16.count)
            let isNumber = count == 0 && word.unicodeScalars.first?.properties.numericType != nil
            let letters = isNumber ? before - 1..<before : before..<before + max(count, 1)
            if length > 0, letters.lowerBound < band.upperBound, letters.upperBound > band.lowerBound {
                found = (found?.lowerBound ?? place)..<place + length
            }
            before += count
            place += length + 1
        }
        return found
    }
}

/// Says from the loudness alone whether somebody speaks, and whether the voice pauses. It never looks at words.
public struct Pause: Sendable {
    /// Seconds of sound in one piece.
    public static let pieceLength = 0.1
    private static let pieces = 70
    private static let recent = 3
    private static let softer = 12.0
    private static let room = 300
    private static let spoken = 15
    private static let louder = 6.0

    private var levels: [Double] = []

    public init() {}

    public mutating func add(decibels: Double) { levels = levels.suffix(Self.room - 1) + [decibels] }

    /// The last 0.3 seconds are much softer than the loud parts of the last 7.
    public var isPause: Bool {
        guard let loudest = levels.suffix(Self.recent).max() else { return true }
        let ordered = levels.suffix(Self.pieces).sorted()
        return loudest < ordered[(ordered.count - 1) * 4 / 5] - Self.softer
    }

    /// Something in the last 1.5 seconds was louder than the room, which is the softest tenth of the last 30 seconds.
    /// Without it, what the model writes was said by nobody: in silence it can invent whole sentences.
    public var isVoice: Bool {
        guard let loudest = levels.suffix(Self.spoken).max() else { return false }
        return loudest >= levels.sorted()[(levels.count - 1) / 10] + Self.louder
    }

    /// Loudness of samples between -1 and 1. 0 is the loudest, and complete silence is -90.
    public static func decibels(_ samples: some Collection<Float>) -> Double {
        guard !samples.isEmpty else { return -90 }
        let energy = samples.reduce(0.0) { $0 + Double($1) * Double($1) } / Double(samples.count)
        return max(10 * log10(max(energy, 1e-18)), -90)
    }
}
