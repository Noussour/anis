import AnisCore
import CoreText
import UIKit

/// The lines of one page of the mushaf, at the size of the prayer. A page that is longer than the screen has parts, and
/// each of them is turned like a page.
struct PrayerPage {
    struct Line {
        enum Content {
            case surah(String)
            case text(CTLine, width: CGFloat)
            /// Room for the mark that ends the rak'a.
            case mark
        }

        let content: Content
        /// Letters of the prayer before the end of this line.
        let end: Int
        /// The verses on this line, from 0, and where each one is, from the left edge of the text.
        var verses: [(verse: Int, place: ClosedRange<CGFloat>)] = []
    }

    let page: PrayerText.Page
    let lines: [Line]
    let parts: [Range<Int>]
    /// Letters of the prayer before this page.
    let start: Int

    func start(of part: Int) -> Int {
        let first = parts[part].lowerBound
        return first == 0 ? start : lines[first - 1].end
    }

    /// Letters of the prayer before the end of this page.
    var end: Int { lines.last?.end ?? start }

    /// The part that shows this letter.
    func part(at place: Int) -> Int { parts.indices.last { start(of: $0) <= place } ?? 0 }

    func hasMark(_ part: Int) -> Bool {
        if case .mark = lines[parts[part].upperBound - 1].content { true } else { false }
    }

    /// Verses in the part, from 0.
    func verses(in part: Int) -> [Int] { Set(lines[parts[part]].flatMap { $0.verses.map(\.verse) }).sorted() }
}

/// Makes the pages for one size of the letters and of the screen.
struct PrayerPages {
    static let side = Space.x4
    static let top = Space.x2

    let text: PrayerText
    let pages: [PrayerText.Page]
    let passage: Passage
    let size: CGSize
    let lineHeight: CGFloat
    /// From the top of a line to the foot of its letters.
    let ascent: CGFloat
    let footerDescent: CGFloat

    private let verses: [Verse]
    private let surahs: [Int: String]
    private let letters: Double
    private let font: UIFont
    private let width: CGFloat
    private let marks: Int
    private let capacity: Int
    /// Letters of the prayer before each page.
    private let starts: [Int]
    /// Verses of the passage before each row: the marks have no letters.
    private let versesBefore: [Int]

    /// `surahs` are the names to write before their first verse, by the number of that verse.
    init(
        text: PrayerText, pages: [PrayerText.Page], passage: Passage, verses: [Verse], surahs: [Int: String],
        letters: Double, size: CGSize
    ) {
        self.text = text
        self.pages = pages
        self.passage = passage
        self.verses = verses
        self.surahs = surahs
        self.letters = letters
        self.size = size
        font = .quran(size: letters)
        lineHeight = font.lineHeight.rounded(.up)
        ascent = font.ascender
        let next = Self.next(letters)
        footerDescent = -next.descender
        // The last letter of a line can be drawn beyond its end, by a fifth of the size.
        width = size.width - 2 * Self.side - max(0, letters * 0.2 - Self.side)
        capacity = max(1, Int((size.height - Self.top - next.lineHeight) / lineHeight))
        let versesBefore = text.rows.reduce(into: [0]) { $0.append($0[$0.count - 1] + ($1.isMark ? 0 : 1)) }
        self.versesBefore = versesBefore
        starts = pages.map { passage.start(of: versesBefore[$0.rows.lowerBound]) }
        // An ordinary reading has one part, so nothing stops inside it.
        marks = text.rakaat > 1 ? Int((StopMark.height / lineHeight).rounded(.up)) : 0
    }

    /// The first words of the next page are smaller, because they are only a reminder.
    private static func next(_ letters: Double) -> UIFont { .quran(size: (letters / 2).clamped(to: 24...64)) }

    /// The verse of a row, from 0. For a mark, the one after it.
    func verse(ofRow row: Int) -> Int { min(versesBefore[row], max(passage.verses - 1, 0)) }

    func row(ofVerse verse: Int) -> Int {
        text.rows.indices.first { !text.rows[$0].isMark && versesBefore[$0] == verse } ?? 0
    }

    /// The page that shows this letter.
    func page(at place: Int) -> Int { starts.lastIndex { $0 <= place } ?? 0 }

    func page(_ index: Int) -> PrayerPage {
        let page = pages[index]
        let first = versesBefore[page.rows.lowerBound]
        let start = starts[index]
        var lines: [PrayerPage.Line] = []
        var paragraph: [Int] = []
        for verse in first..<first + page.rows.count {
            if let surah = surahs[verses[verse].id] {
                lines += self.lines(of: paragraph)
                paragraph = []
                lines.append(.init(content: .surah(surah), end: passage.start(of: verse)))
            }
            paragraph.append(verse)
        }
        lines += self.lines(of: paragraph)
        var together = lines.map { if case .surah = $0.content { true } else { false } }
        if page.endsRakaa, marks > 0 {
            if !together.isEmpty { together[together.count - 1] = true }
            let end = lines.last?.end ?? start
            lines += (0..<marks).map { _ in .init(content: .mark, end: end) }
            together += (0..<marks).map { $0 < marks - 1 }
        }
        return PrayerPage(
            page: page, lines: lines, parts: PageParts.split(staysWithNext: together, capacity: capacity), start: start)
    }

    /// The first words of the page after this one, as in old manuscripts. Never a part of a word.
    func reminder(after page: PrayerPage, part: Int) -> CTLine? {
        let end = page.lines[page.parts[part].upperBound - 1].end
        guard !page.page.endsRakaa || end < page.end else { return nil }
        let verse = passage.verse(at: end)
        guard verse < verses.count, surahs[verses[verse].id] == nil || end > passage.start(of: verse) else {
            return nil
        }
        // Words of the verse that are not on this page yet.
        var seen = passage.start(of: verse)
        let words = verses[verse].drawable.split(separator: " ").drop { word in
            let count = Letters.of(word).count
            // A sign without letters says nothing.
            guard seen < end || count == 0 else { return false }
            seen += count
            return true
        }
        let font = Self.next(letters)
        for count in [3, 2, 1] {
            let line = CTLineCreateWithAttributedString(
                styled(words.prefix(count).joined(separator: " "), font, .anisPrayerDim))
            if CTLineGetTypographicBounds(line, nil, nil, nil) < size.width * 0.42 { return line }
        }
        return nil
    }

    private func styled(_ text: String, _ font: UIFont, _ color: ColorResource) -> NSAttributedString {
        NSAttributedString(string: text, attributes: Self.attributes(font, color))
    }

    private static func attributes(_ font: UIFont, _ color: ColorResource) -> [NSAttributedString.Key: Any] {
        let style = NSMutableParagraphStyle()
        style.baseWritingDirection = .rightToLeft
        return [.font: font, .paragraphStyle: style, .foregroundColor: UIColor(resource: color)]
    }

    private func lines(of paragraph: [Int]) -> [PrayerPage.Line] {
        guard let first = paragraph.first else { return [] }
        let whole = NSMutableAttributedString()
        var ranges: [(verse: Int, range: NSRange)] = []
        for verse in paragraph {
            if verse != first { whole.append(NSAttributedString(string: " ", attributes: [.font: font])) }
            // A word that is wider than the line is drawn smaller.
            let text = NSAttributedString.quran(
                verses[verse].drawable.trimmingCharacters(in: [" "]), size: letters, width: width)
            ranges.append((verse, NSRange(location: whole.length, length: text.length)))
            whole.append(text)
        }
        var attributes = Self.attributes(font, .anisPrayerText)
        attributes[.font] = nil
        whole.addAttributes(attributes, range: NSRange(location: 0, length: whole.length))

        let typesetter = CTTypesetterCreateWithAttributedString(whole)
        let string = whole.string as NSString
        var lines: [PrayerPage.Line] = []
        var start = 0
        var end = passage.start(of: first)
        while start < whole.length {
            var length = CTTypesetterSuggestLineBreak(typesetter, start, width)
            let next = start + length
            while length > 1, string.character(at: start + length - 1) == 0x20 { length -= 1 }
            let line = CTTypesetterCreateLine(typesetter, CFRange(location: start, length: length))
            end += Letters.of(string.substring(with: NSRange(location: start, length: length))).count
            var made = PrayerPage.Line(
                content: .text(line, width: CTLineGetTypographicBounds(line, nil, nil, nil)), end: end)
            for (verse, range) in ranges {
                if let place = Self.place(of: range, in: line) { made.verses.append((verse, place)) }
            }
            lines.append(made)
            start = next
        }
        return lines
    }

    /// Where the letters of `range` are on the line.
    private static func place(of range: NSRange, in line: CTLine) -> ClosedRange<CGFloat>? {
        var left = CGFloat.infinity
        var right = -CGFloat.infinity
        for run in CTLineGetGlyphRuns(line) as? [CTRun] ?? [] {
            let all = CFRange(location: 0, length: 0)
            let count = CTRunGetGlyphCount(run)
            var indices = [CFIndex](repeating: 0, count: count)
            var places = [CGPoint](repeating: .zero, count: count)
            var widths = [CGSize](repeating: .zero, count: count)
            CTRunGetStringIndices(run, all, &indices)
            CTRunGetPositions(run, all, &places)
            CTRunGetAdvances(run, all, &widths)
            for glyph in 0..<count where NSLocationInRange(indices[glyph], range) && widths[glyph].width > 0 {
                left = min(left, places[glyph].x)
                right = max(right, places[glyph].x + widths[glyph].width)
            }
        }
        return left < right ? left...right : nil
    }
}

/// One part of a page. The band behind the verse is a layer of its own, so the letters are never drawn again for it.
final class PrayerPageView: UIView {
    private let page: PrayerPage
    private let part: Int
    private let pages: PrayerPages
    private let band = CAShapeLayer()

    init(page: PrayerPage, part: Int, pages: PrayerPages) {
        self.page = page
        self.part = part
        self.pages = pages
        super.init(frame: CGRect(origin: .zero, size: pages.size))
        isOpaque = false
        band.fillColor = UIColor(resource: .anisPrayerHere).cgColor
        band.opacity = 0
        layer.addSublayer(band)
        let letters = LettersView(frame: bounds) { [unowned self] in draw($0) }
        addSubview(letters)
        if page.hasMark(part) { addMark() }
        for (index, line) in page.lines[page.parts[part]].enumerated() {
            if case .surah(let name) = line.content { addSurah(name, at: index) }
        }
        isAccessibilityElement = true
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Not used") }

    /// Shows which verse is recited. Nil hides the band.
    func highlight(_ verse: Int?) {
        let path = UIBezierPath()
        for (index, line) in page.lines[page.parts[part]].enumerated() {
            for (number, place) in line.verses where number == verse {
                let left = right(of: line) + place.lowerBound
                let rect = CGRect(
                    x: left, y: top(index), width: place.upperBound - place.lowerBound, height: pages.lineHeight)
                // Two lines of the same verse are close, but do not touch.
                path.append(UIBezierPath(roundedRect: rect.insetBy(dx: -Space.x2, dy: 2), cornerRadius: Radius.control))
            }
        }
        CATransaction.begin()
        CATransaction.setAnimationDuration(UIAccessibility.isReduceMotionEnabled ? 0 : Motion.quick.seconds)
        if !path.isEmpty { band.path = path.cgPath }
        band.opacity = path.isEmpty ? 0 : 1
        CATransaction.commit()
    }

    private func top(_ line: Int) -> CGFloat { PrayerPages.top + CGFloat(line) * pages.lineHeight }

    /// Lines start at the right edge. This is where the left end of the line is.
    private func right(of line: PrayerPage.Line) -> CGFloat {
        guard case .text(_, let width) = line.content else { return 0 }
        return bounds.width - PrayerPages.side - width
    }

    private func draw(_ context: CGContext) {
        for (index, line) in page.lines[page.parts[part]].enumerated() {
            guard case .text(let letters, _) = line.content else { continue }
            // The same distance between all lines, also when one has a smaller word or a sign of another font.
            Self.draw(letters, in: context, at: CGPoint(x: right(of: line), y: top(index) + pages.ascent))
        }
        if let reminder = pages.reminder(after: page, part: part) {
            // At the left, where the text goes on.
            Self.draw(
                reminder, in: context,
                at: CGPoint(x: PrayerPages.side + Space.x2, y: bounds.height - pages.footerDescent))
        }
    }

    /// CoreText counts upwards. The whole space is turned for it: with only the text matrix turned, it draws some lines of
    /// this font at a wrong height, over the next one.
    private static func draw(_ line: CTLine, in context: CGContext, at foot: CGPoint) {
        context.saveGState()
        context.translateBy(x: foot.x, y: foot.y)
        context.scaleBy(x: 1, y: -1)
        context.textMatrix = .identity
        context.textPosition = .zero
        CTLineDraw(line, context)
        context.restoreGState()
    }

    private func addMark() {
        let first = page.parts[part].firstIndex { if case .mark = page.lines[$0].content { true } else { false } } ?? 0
        let mark = StopMark.view(page.page.rakaa)
        mark.frame = CGRect(
            x: 0, y: top(first - page.parts[part].lowerBound), width: bounds.width, height: StopMark.height)
        addSubview(mark)
    }

    private func addSurah(_ name: String, at line: Int) {
        let title = SurahTitle.view(name, size: pages.lineHeight * 0.22)
        title.frame = CGRect(x: 0, y: top(line), width: bounds.width, height: pages.lineHeight)
        addSubview(title)
    }
}

/// Draws once. A label would break the lines again.
private final class LettersView: UIView {
    private let content: (CGContext) -> Void

    init(frame: CGRect, content: @escaping (CGContext) -> Void) {
        self.content = content
        super.init(frame: frame)
        isOpaque = false
        isUserInteractionEnabled = false
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Not used") }

    override func draw(_ rect: CGRect) {
        if let context = UIGraphicsGetCurrentContext() { content(context) }
    }
}
