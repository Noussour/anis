import Foundation

/// One surah with its Warsh numbering.
public struct Surah: Equatable, Hashable, Identifiable, Sendable {
    public let number: Int
    public let nameArabic: String
    public let nameLatin: String
    public let verses: Int
    public let firstVerse: Int
    public let page: Int

    public var id: Int { number }
    /// Boundary before the first verse.
    public var start: Int { firstVerse - 1 }
    /// Boundary after the last verse.
    public var end: Int { start + verses }

    /// Its verses, from one boundary to the other.
    public var range: Range<Int> { start..<end }

    /// Boundary after verse `number`, or nil when the surah has no such verse.
    public func end(ofVerse number: Int) -> Int? {
        (1...verses).contains(number) ? start + number : nil
    }
}

/// Surahs and pages in memory, so that a screen can name any verse without a query.
public struct MushafIndex: Sendable {
    /// The word "surah" as the search text writes it, often typed before the name.
    private static let surahWord = SearchText.normalize("سورة") + " "

    public let surahs: [Surah]
    private let pageFirst: [Int]
    private let pageLast: [Int]

    init(surahs: [Surah], pageFirst: [Int], pageLast: [Int]) {
        self.surahs = surahs
        self.pageFirst = pageFirst
        self.pageLast = pageLast
    }

    public var verses: Int { pageLast.count }
    public var pages: Int { pageLast.last ?? 0 }

    /// The surah that holds this verse, from 1 to `verses`.
    public func surah(ofVerse verse: Int) -> Surah {
        var low = 0
        var high = surahs.count - 1
        while low < high {
            let middle = (low + high + 1) / 2
            if surahs[middle].firstVerse <= verse { low = middle } else { high = middle - 1 }
        }
        return surahs[low]
    }

    /// The surah that these verses fill, except Al-Fatiha, which belongs to every rak'a.
    public func surah(filling verses: Range<Int>) -> Surah? {
        surahs.dropFirst().first { $0.range == verses }
    }

    /// Number of this verse in its surah.
    public func number(ofVerse verse: Int) -> Int { verse - surah(ofVerse: verse).start }

    public func firstPage(ofVerse verse: Int) -> Int { pageFirst[verse - 1] }
    public func lastPage(ofVerse verse: Int) -> Int { pageLast[verse - 1] }

    /// The verses that hold the words said before a recitation, An-Nahl 98 and An-Naml 30. Hearing these words does not
    /// mean that the person recites these verses.
    public var saidBeforeReciting: [Int] { [surahs[15].start + 98, surahs[26].start + 30] }

    /// Verses that are recited in prayer without being the ones that the person chose: Al-Fatiha, and the two above.
    public var saidInPrayer: [Int] { Array(1...surahs[0].end) + saidBeforeReciting }

    /// The verses that start on this page. Empty when one long verse fills it.
    public func verses(startingOnPage page: Int) -> Range<Int> {
        let first = pageFirst.firstIndex { $0 >= page } ?? pageFirst.count
        let next = pageFirst[first...].firstIndex { $0 > page } ?? pageFirst.count
        return first + 1..<next + 1
    }

    /// The first verse that starts on this page, or the verse that fills it.
    public func firstVerse(ofPage page: Int) -> Int? {
        page < 1 ? nil : pageLast.firstIndex { $0 >= page }.map { $0 + 1 }
    }

    /// Surahs whose Arabic or Latin name contains the text, or whose number it is.
    public func surahs(matching text: String) -> [Surah] {
        var arabic = SearchText.normalize(text)
        if arabic.hasPrefix(Self.surahWord) { arabic.removeFirst(Self.surahWord.count) }
        let latin = Self.latin(text)
        let number = text.wholeNumber
        return surahs.filter { surah in
            !arabic.isEmpty && SearchText.normalize(surah.nameArabic).contains(arabic)
                || !latin.isEmpty && Self.latin(surah.nameLatin).contains(latin) || surah.number == number
        }
    }

    /// The verse written as "2:255", or as the name of a surah and a number.
    public func verse(at text: String) -> Int? {
        guard let parts = text.trimmed.wholeMatch(of: /(.*[^\s:])[\s:]+(\d+)/), let number = String(parts.2).wholeNumber
        else { return nil }
        return surahs(matching: String(parts.1)).lazy.compactMap { $0.end(ofVerse: number) }.first
    }

    /// Letters a to z only, so that "al baqarah" finds a name written with marks and a dash.
    private static func latin(_ text: String) -> String {
        text.decomposedStringWithCanonicalMapping.lowercased().filter { ("a"..."z").contains($0) }
    }
}
