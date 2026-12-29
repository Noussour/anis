import Foundation

/// The letters of some verses, one after the other. A place in it is a number of letters.
public struct Passage: Sendable {
    fileprivate let letters: [Unicode.Scalar]
    /// Letters until the end of each verse.
    private let ends: [Int]
    /// Whether a word starts at each place, and one more after the last letter. A person may start again there.
    private let isWord: [Bool]
    /// Verses whose words a person also says outside them, like the words before a recitation.
    private let common: Set<Int>
    /// Whether a person who is not near the last place is looked for everywhere in it.
    public let isSearched: Bool
    /// Al-Fatiha, when it is said before each part but is not in the passage. The text never moves to it.
    fileprivate let opening: ArraySlice<Unicode.Scalar>
    /// The first verse of each part.
    private let parts: [Int]

    /// `verses` are the letters of each verse, from `Letters.words`. Hearing the `common` ones, counted from 0, does not
    /// say where the person is.
    public init(
        verses: [[Unicode.Scalar]], common: Set<Int> = [], isSearched: Bool = false, opening: [Unicode.Scalar] = [],
        parts: [Int] = [0]
    ) {
        self.isSearched = isSearched
        self.opening = opening.filter { $0 != " " }[...]
        self.parts = parts
        var (letters, ends, isWord) = ([Unicode.Scalar](), [Int](), [Bool]())
        for verse in verses {
            var starts = true
            for scalar in verse {
                if scalar != " " {
                    letters.append(scalar)
                    isWord.append(starts)
                }
                starts = scalar == " "
            }
            ends.append(letters.count)
        }
        (self.letters, self.ends, self.isWord) = (letters, ends, isWord + [false])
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

    /// The places in these letters where a word starts, counted from the first one.
    fileprivate func starts(in letters: Range<Int>) -> [Int] {
        (letters.lowerBound...letters.upperBound).filter { isWord[$0] }.map { $0 - letters.lowerBound }
    }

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
    private static let back = 250
    private static let ahead = 250
    private static let shortest = 10
    private static let longest = 64
    private static let mostErrors = 0.3
    private static let distanceCost = 0.01
    private static let againWord = 2
    private static let again = 5
    private static let far = 25
    private static let behind = 2
    private static let farLetters = 24
    private static let fewErrors = 0.1
    private static let sureErrors = 0.25
    private static let sureClear = 1.0
    private static let sureLetters = 6
    private static let sureSeconds = 0.4
    private static let unsureSeconds = 1.5
    private static let agree = -6...30
    private static let skipped = 4
    private static let nearly = 2
    private static let wait = 3.5
    private static let searchLetters = 16
    private static let searchSeconds = 1.0
    private static let clear = 0.15
    private static let elsewhere = 0.15
    private static let around = 1500
    private static let openingErrors = 0.25
    private static let openingSeconds = 1.5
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
    /// When the answers began to agree.
    private var agreedFrom = 0.0
    private var since: Double?
    private var lastFar = 0
    private var farFrom: Double?
    private var span: Range<Int>?
    /// The part whose opening was heard.
    private var opened: Int?
    private var heardOpening: Double?
    private var openingFrom: Double?

    public init(_ passage: Passage) { self.passage = passage }

    /// The person moved the text by hand.
    public mutating func move(to position: Int) {
        self.position = position
        first = nil
        verse = passage.verse(at: position)
        last = position
        agreed = 0
        farFrom = nil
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

    /// The letters from `from` to this place were heard.
    fileprivate mutating func arrive(at place: Int, from start: Int) {
        if let first, start <= position + Self.skipped, place >= first {
            self.first = min(start, first)
        } else {
            first = start
        }
        position = place
    }

    /// Letters heard without a gap until the position.
    fileprivate var heard: Int { position - (first ?? position) }

    /// `heard` is what the model wrote for the last 8 seconds, and `now` is in seconds. Returns whether it was found.
    @discardableResult
    public mutating func hear(_ heard: [Unicode.Scalar], isPause: Bool, now: Double) -> Bool {
        let found = locate(heard, now)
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
            openingFrom = nil
            return
        }
        let from = openingFrom ?? now
        openingFrom = from
        guard now - from >= Self.openingSeconds else { return }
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

    private mutating func locate(_ all: [Unicode.Scalar], _ now: Double) -> Bool {
        // The window cuts the first letter.
        let heard = (all.count > Self.shortest + 1 ? all.dropFirst() : all[...]).suffix(Self.longest)
        guard heard.count >= Self.shortest else {
            agreed = 0
            farFrom = nil
            return false
        }
        if span == nil, isNear(heard, now) {
            farFrom = nil
            return true
        }
        agreed = 0
        return passage.isSearched && search(heard, now)
    }

    private mutating func isNear(_ heard: ArraySlice<Unicode.Scalar>, _ now: Double) -> Bool {
        let near = max(0, position - Self.back)..<min(passage.count, position + Self.ahead)
        let (costs, begins) = Self.paths(heard, passage.letters[near], starts: passage.starts(in: near))
        let scores = costs.indices.map {
            Double(costs[$0]) + Self.distanceCost * Double(abs(near.lowerBound + $0 - position))
        }
        var best = 0
        for index in scores.indices where scores[index] < scores[best] { best = index }
        let end = near.lowerBound + best
        let errors = Double(costs[best]) / Double(heard.count)
        let isShort = position - Self.behind <= end && end <= position + Self.far
        guard errors <= Self.mostErrors, isShort || !passage.isCommon(end, heard.count) else { return false }
        if agreed == 0 || !Self.agree.contains(end - last) {
            agreed = 0
            agreedFrom = now
        }
        agreed += 1
        last = end
        let moves: Bool
        if isShort {
            moves = agreed > 1 || errors <= Self.fewErrors
        } else {
            let said = best - begins[best]
            let around = max(6, min(Self.agree.upperBound, said / 2))
            let other = scores.indices.lazy.filter { abs($0 - best) > around }.map { scores[$0] }.min()
            let isSure =
                errors <= Self.sureErrors && said >= Self.sureLetters
                && (other ?? Double(heard.count)) - scores[best] >= Self.sureClear
            moves =
                agreed > 1 && now - agreedFrom >= (isSure ? Self.sureSeconds : Self.unsureSeconds)
                && (isSure || heard.count >= Self.farLetters)
        }
        if moves { arrive(at: end, from: near.lowerBound + begins[best]) }
        return true
    }

    /// Fewest wrong letters for each place where what was heard can end, for a person who can also stop anywhere and go
    /// on from another place, for example to say some words again. That costs a little, and less at one of `starts`.
    /// `begins` is where the text that was said last, without going elsewhere, begins.
    private static func paths(
        _ heard: ArraySlice<Unicode.Scalar>, _ text: ArraySlice<Unicode.Scalar>, starts: [Int]
    ) -> (costs: [Int], begins: [Int]) {
        let text = Array(text)
        var cost = [Int](repeating: 0, count: text.count + 1)
        var begin = Array(cost.indices)
        var after = cost
        var first = begin
        for (row, letter) in heard.enumerated() {
            if row > 0, let fewest = cost.min() {
                for place in cost.indices where cost[place] > fewest + again {
                    cost[place] = fewest + again
                    begin[place] = place
                }
                for place in starts where cost[place] > fewest + againWord {
                    cost[place] = fewest + againWord
                    begin[place] = place
                }
            }
            after[0] = cost[0] + 1
            first[0] = begin[0]
            for place in text.indices {
                let other = cost[place] + (letter == text[place] ? 0 : 1)
                let more = cost[place + 1] + 1
                let less = after[place] + 1
                after[place + 1] = min(other, more, less)
                first[place + 1] =
                    other <= min(more, less) ? begin[place] : more <= less ? begin[place + 1] : first[place]
            }
            swap(&cost, &after)
            swap(&begin, &first)
        }
        return (cost, begin)
    }

    /// Looks in the whole passage. A place must be much better than every other one, and more so when it is far.
    private mutating func search(_ heard: ArraySlice<Unicode.Scalar>, _ now: Double) -> Bool {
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
            farFrom = nil
            return false
        }
        let from = farFrom.flatMap { Self.agree.contains(end - lastFar) ? $0 : nil } ?? now
        farFrom = from
        lastFar = end
        guard now - from >= Self.searchSeconds, heard.count >= Self.searchLetters else { return false }
        move(to: end)
        arrive(at: end, from: max(0, end - heard.count))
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
            chosen.arrive(at: here, from: max(0, here - (whole?.heard ?? 0)))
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

    /// The letters, with one space between the words. A word without letters, like a number, does not count.
    public static func words(_ text: String) -> [Unicode.Scalar] {
        Array(text.split(separator: " ").map { of($0) }.filter { !$0.isEmpty }.joined(separator: [" "]))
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

/// The letters of the last 8 seconds, from windows of sound that are shorter, so that an answer needs less work. Each
/// window writes its own letters again, because the last ones change when more is heard. The older ones stay.
public struct Transcript: Sendable {
    private static let kept = 8.0
    /// At the start of a window, the letters are often wrong. Never a multiple of 0.02.
    private static let edge = 0.81

    private var letters: [(letter: Unicode.Scalar, time: Double)] = []

    public init() {}

    /// Returns all the letters that are kept. `written` holds what the model wrote, with its time in the window. The
    /// window starts at `start`. When it `isWhole`, nothing was said before it, so its first letters are not cut.
    public mutating func add(
        _ written: [(text: String, time: Double)], start: Double, isWhole: Bool, now: Double
    ) -> [Unicode.Scalar] {
        let edge = isWhole ? start : start + Self.edge
        letters = letters.filter { $0.time > now - Self.kept && $0.time < edge }
        for (text, time) in written where start + time >= edge {
            letters += Letters.of(text).map { ($0, start + time) }
        }
        return letters.map(\.letter)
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
