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

    fileprivate func isStart(_ place: Int) -> Bool { isWord[place] }

    /// What is finished when the letters before `place` were heard: verses since the start, then words of the next one.
    /// The last letters of a verse are often not heard, so it is finished without them, as in `Follower`.
    public func finished(at place: Int) -> (verses: Int, words: Int) {
        let verses = verse(at: place + Follower.nearly)
        guard verses < self.verses, start(of: verses) < place else { return (verses, 0) }
        let isEnd = place == count || isWord[place]
        return (verses, isWord[start(of: verses)..<place].count { $0 } - (isEnd ? 0 : 1))
    }

    /// The end of what was heard, or the middle, because the end can be a few letters too far.
    fileprivate func isCommon(_ end: Int, _ count: Int) -> Bool {
        common.contains { verse in
            [end, end - count / 2].contains { start(of: verse) < $0 && $0 <= self.end(of: verse) }
        }
    }
}

/// How well the letters fit each place around the last one, when a person can stop anywhere and go on from another place,
/// for example to say a verse again. The same rules as in shared/reference/follower.py, which explains the numbers:
/// hundredths of a letter.
private struct Paths: Sendable {
    private static let most = 1000
    private static let fits = 100
    private static let other = 200
    private static let gap = 150
    private static let held = 20
    private static let inside = 100
    private static let away = 300
    private static let near = 400

    /// The first place, and how well the path to each place fits.
    let first: Int
    private(set) var fits: [Int]
    /// Where the path to each place began.
    private(set) var begins: [Int]
    /// Where each path was when the guess began, or -1 when it began in the guess. Empty for the letters that count.
    private(set) var reached: [Int] = []
    private var letter: Unicode.Scalar?

    init(_ places: ClosedRange<Int>) {
        first = places.lowerBound
        fits = [Int](repeating: 0, count: places.count)
        begins = Array(places)
    }

    /// The same paths, to go on with letters that do not count yet.
    var guess: Paths {
        var copy = self
        copy.reached = Array(first..<first + fits.count)
        return copy
    }

    /// The same paths between two other places.
    func between(_ places: ClosedRange<Int>) -> Paths {
        var moved = Paths(places)
        moved.letter = letter
        for place in places where fits.indices.contains(place - first) {
            moved.fits[place - places.lowerBound] = fits[place - first]
            moved.begins[place - places.lowerBound] = begins[place - first]
        }
        return moved
    }

    mutating func hear(_ heard: Unicode.Scalar, in passage: Passage, near position: Int) {
        let isGuess = !reached.isEmpty
        var nextFits = [0]
        var nextBegins = [first]
        var nextReached = isGuess ? [-1] : []
        nextFits.reserveCapacity(fits.count)
        nextBegins.reserveCapacity(fits.count)
        nextReached.reserveCapacity(reached.count)
        let isHeld = heard == letter
        letter = heard
        for index in 0..<fits.count - 1 {
            let place = first + index
            var (fit, begin, at) = (fits[index], begins[index], isGuess ? reached[index] : -1)
            let start =
                (passage.isStart(place) ? 0 : -Self.inside) - (abs(place - position) >= Self.near ? Self.away : 0)
            if start > fit { (fit, begin, at) = (start, place, -1) }
            let isRight = passage.letters[place] == heard
            fit += isRight ? Self.fits : -Self.other
            let more = fits[index + 1] - (isHeld && isRight ? Self.held : Self.gap)
            if more > fit { (fit, begin, at) = (more, begins[index + 1], isGuess ? reached[index + 1] : -1) }
            let less = nextFits[index] - Self.gap
            if less > fit { (fit, begin, at) = (less, nextBegins[index], isGuess ? nextReached[index] : -1) }
            if fit <= 0 { (fit, begin, at) = (0, place + 1, -1) }
            nextFits.append(min(fit, Self.most))
            nextBegins.append(begin)
            if isGuess { nextReached.append(at) }
        }
        (fits, begins, reached) = (nextFits, nextBegins, nextReached)
    }

    /// The voice paused: a new start is as probable as going on.
    mutating func rest() { fits = fits.map { $0 / 2 } }

    /// The person was found at this place, after letters that began at `begin`.
    mutating func find(_ place: Int, from begin: Int, fit: Int) {
        fits[place - first] = fit
        begins[place - first] = begin
    }
}

/// Finds where a person is in a known passage, from the letters a speech model hears. The same rules as in
/// shared/reference/follower.py, which explains the numbers. It never corrects or judges.
public struct Follower: Sendable {
    private static let ahead = 250
    private static let longest = 64
    private static let mostErrors = 0.3
    private static let farLetters = 24
    private static let agree = -6...30
    private static let distance = 300
    private static let alive = 300
    private static let known = 400
    private static let sure = 800
    private static let clearPath = 200
    private static let sameEnds = 3
    private static let stepBack = 2
    private static let stepAhead = 30
    private static let few = 3
    private static let enough = 3
    private static let missedLetters = 6
    private static let long = 20
    private static let quietAnswers = 3
    private static let frame = 1500
    private static let shift = 500
    private static let kept = 8.0
    private static let skipped = 4
    fileprivate static let nearly = 2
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
    private var since: Double?
    private var lastFar = 0
    /// When the answers of a search began to agree.
    private var farFrom: Double?
    private var span: Range<Int>?
    /// The part whose opening was heard.
    private var opened: Int?
    private var heardOpening: Double?
    private var openingFrom: Double?
    /// The letters of the last 8 seconds that count, with the time of the answer.
    private var recent: [(letter: Unicode.Scalar, time: Double)] = []
    private var paths: Paths
    /// The place in the middle of the paths.
    private var middle = 0
    /// Where a path begins that is not near the last place, and how many answers say it.
    private var elsewhere: Int?
    private var times = 0
    /// Letters since the person was last followed.
    private var missed = 0
    /// Answers without a voice until now.
    private var quiet = 0

    public init(_ passage: Passage) {
        self.passage = passage
        paths = Paths(Self.frame(around: 0..<0, in: passage))
    }

    private static func frame(around letters: Range<Int>, in passage: Passage) -> ClosedRange<Int> {
        max(0, letters.lowerBound - frame)...min(passage.count, letters.upperBound + frame)
    }

    /// The person moved the text by hand.
    public mutating func move(to position: Int) {
        self.position = position
        first = nil
        verse = passage.verse(at: position)
        farFrom = nil
        since = nil
        span = nil
        recent = []
        elsewhere = nil
        times = 0
        missed = 0
        quiet = 0
        middle = position
        paths = Paths(Self.frame(around: position..<position, in: passage))
    }

    /// The person starts anywhere, probably between these letters. Nothing is known until the place is found.
    public mutating func look(in letters: Range<Int>) {
        move(to: letters.lowerBound)
        span = letters.lowerBound..<letters.upperBound + Self.ahead
        paths = Paths(Self.frame(around: letters, in: passage))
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
    private mutating func arrive(at place: Int, from start: Int) {
        if let first, start <= position + Self.skipped, place >= first {
            self.first = min(start, first)
        } else {
            first = start
        }
        position = place
    }

    /// The last `count` letters were heard before this place.
    fileprivate mutating func go(to place: Int, after count: Int) {
        move(to: place)
        let begin = max(0, place - count)
        arrive(at: place, from: begin)
        paths.find(place, from: begin, fit: Self.sure)
    }

    /// Letters heard without a gap until the position.
    fileprivate var heard: Int { position - (first ?? position) }

    /// `heard` holds the letters since the last answer, and nothing in silence. `now` is in seconds. Returns whether the
    /// person was found.
    @discardableResult
    public mutating func hear(_ heard: Transcript.Heard, isPause: Bool, now: Double) -> Bool {
        recent = recent.filter { now - $0.time < Self.kept } + heard.said.map { ($0, now) }
        let text = heard.isNothing ? [] : (recent.map(\.letter) + heard.guess).suffix(Self.longest)[...]
        quiet = isPause || heard.isNothing ? quiet + 1 : 0
        if quiet == Self.quietAnswers { paths.rest() }
        var found = isNear(heard)
        if found { farFrom = nil } else { found = passage.isSearched && search(text, now) }
        listenForOpening(text, found: found, now: now)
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
    private mutating func listenForOpening(_ heard: ArraySlice<Unicode.Scalar>, found: Bool, now: Double) {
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

    private mutating func isNear(_ heard: Transcript.Heard) -> Bool {
        if abs(position - middle) > Self.shift {
            middle = position
            paths = paths.between(Self.frame(around: position..<position, in: passage))
        }
        for letter in heard.said { paths.hear(letter, in: passage, near: position) }
        if heard.isNothing { return false }
        missed += heard.said.count
        var all = paths.guess
        for letter in heard.guess { all.hear(letter, in: passage, near: position) }
        let places = all.fits.indices.filter { all.fits[$0] >= Self.alive }
        let scores = all.fits.indices.map { all.fits[$0] - min(Self.distance, abs(all.first + $0 - position)) }
        guard var best = places.first else {
            elsewhere = nil
            return false
        }
        for index in places where scores[index] > scores[best] { best = index }
        let (end, begin, reached) = (all.first + best, all.begins[best], all.reached[best])
        if goesOn(to: end, from: begin, fit: all.fits[best]) {
            elsewhere = nil
            missed = 0
            if reached > max(begin, position - Self.stepBack - 1) { arrive(at: reached, from: begin) }
            return true
        }
        let other = places.lazy.filter { all.begins[$0] != begin && abs($0 - best) > Self.sameEnds }
            .map { scores[$0] }.max()
        // Two surahs can share some words, so other words before them ask for more.
        let isLost = missed + heard.guess.count - (end - begin) > Self.missedLetters
        guard all.fits[best] >= Self.sure, !isLost || end - begin >= Self.long,
            scores[best] - (other ?? 0) >= Self.clearPath,
            !passage.isCommon(end, end - begin)
        else {
            elsewhere = nil
            return false
        }
        times = elsewhere == begin ? times + 1 : 1
        elsewhere = begin
        guard reached >= begin + Self.few || times >= Self.enough else { return false }
        (span, first, elsewhere, since) = (nil, nil, nil, nil)
        missed = 0
        arrive(at: max(reached, begin + 1), from: begin)
        verse = passage.verse(at: position - 1)
        return true
    }

    /// Whether this path goes on from the last place, or starts there when nothing was heard yet.
    private func goesOn(to end: Int, from begin: Int, fit: Int) -> Bool {
        span == nil && position - Self.stepBack <= end && end <= position + Self.stepAhead
            && begin <= position + Self.skipped
            && (first != nil || begin >= position - Self.stepBack && fit >= Self.known)
    }

    /// Looks in the whole passage. A place must be much better than every other one, and more so when it is far.
    private mutating func search(_ heard: ArraySlice<Unicode.Scalar>, _ now: Double) -> Bool {
        guard heard.count >= Self.searchLetters else {
            farFrom = nil
            return false
        }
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
        guard now - from >= Self.searchSeconds else { return false }
        go(to: end, after: heard.count)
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
    public mutating func hear(_ heard: Transcript.Heard, isPause: Bool, now: Double) -> Bool {
        if hasLeft { return whole?.hear(heard, isPause: isPause, now: now) == true }
        if chosen.hear(heard, isPause: isPause, now: now) {
            expect()
            return true
        }
        guard whole?.hear(heard, isPause: isPause, now: now) == true, let place = whole?.position else { return false }
        if let here = placeInChosen(place) {
            chosen.go(to: here, after: whole?.heard ?? 0)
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

/// Follows each letter from one window of sound to the next, and says which ones were really said. The model writes a
/// verse that it knows before its end is said, with the last letters pressed together at the end of the sound. When more
/// is heard, those letters move, and the ones that were said stay. The same rules as in shared/reference/follower.py.
/// Times are in hundredths of a second.
public struct Transcript: Sendable {
    /// How long a letter must hold still to count, and how much it may move meanwhile.
    private static let settled = 40
    private static let still = 10
    /// How much a letter can move between two windows and be the same one.
    private static let same = 45
    private static let cut = 4

    /// The letters of one window. Nothing in silence.
    public struct Heard: Equatable, Sendable {
        /// The letters that count from now on.
        public let said: [Unicode.Scalar]
        /// The ones after them, that perhaps nobody said yet.
        public let guess: [Unicode.Scalar]

        public init(said: [Unicode.Scalar] = [], guess: [Unicode.Scalar] = []) {
            self.said = said
            self.guess = guess
        }

        fileprivate var isNothing: Bool { said.isEmpty && guess.isEmpty }
    }

    private struct Letter: Sendable {
        let letter: Unicode.Scalar
        let time: Int
        /// Where it began to hold still, and since when.
        var place: Int
        var since: Int
        var counts = false
    }

    private var written: [Letter] = []
    /// The time of the last letter that counts.
    private var end = -cut - 1

    public init() {}

    /// `written` holds what the model wrote, with its time in the window. The window starts at `start`.
    public mutating func add(_ written: [(text: String, time: Double)], start: Double, now: Double) -> Heard {
        let answer = Self.hundredths(now)
        var letters = written.flatMap { text, seconds in
            let time = Self.hundredths(start) + Self.hundredths(seconds)
            return Letters.of(text).map { Letter(letter: $0, time: time, place: time, since: answer) }
        }
        let last = Self.join(self.written, &letters)
        if let last { end = max(end, letters[last].time) }
        var (said, guess) = ([Unicode.Scalar](), [Unicode.Scalar]())
        for index in letters.indices where index > last ?? -1 {
            let letter = letters[index]
            if last == nil, letter.time <= end + Self.cut { continue }
            guess.append(letter.letter)
            if answer - letter.since >= Self.settled {
                letters[index].counts = true
                end = letter.time
                // The ones before it were said too.
                said += guess
                guess = []
            }
        }
        self.written = letters
        return Heard(said: said, guess: guess)
    }

    private static func hundredths(_ seconds: Double) -> Int { Int((100 * seconds).rounded()) }

    /// Finds the letters that are the same in two windows: in the same order, and as near as possible. Returns the last
    /// new one that counts already.
    private static func join(_ old: [Letter], _ letters: inout [Letter]) -> Int? {
        var best = [[Int]](repeating: [Int](repeating: 0, count: letters.count + 1), count: old.count + 1)
        for i in old.indices.reversed() {
            for j in letters.indices.reversed() {
                let apart = abs(old[i].time - letters[j].time)
                let isSame = old[i].letter == letters[j].letter && apart <= same
                best[i][j] = max(best[i + 1][j], best[i][j + 1], isSame ? best[i + 1][j + 1] + 100 - apart : 0)
            }
        }
        var last: Int?
        var (i, j) = (0, 0)
        while i < old.count, j < letters.count {
            if best[i][j] == best[i + 1][j] {
                i += 1
            } else if best[i][j] == best[i][j + 1] {
                j += 1
            } else {
                if abs(letters[j].time - old[i].place) <= still {
                    letters[j].place = old[i].place
                    letters[j].since = old[i].since
                }
                letters[j].counts = old[i].counts
                if letters[j].counts { last = j }
                i += 1
                j += 1
            }
        }
        return last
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
