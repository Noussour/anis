import AnisCore
import CoreText
import UIKit

/// The lines of one page of the mushaf, at the size of the prayer. A page that is longer than the screen scrolls, and a
/// tap goes on by one of its parts.
struct PrayerPage {
    struct Line {
        enum Content {
            case surah(String)
            /// `words` are the characters of the line, and `first` is the place of its first one in the paragraph.
            case text(CTLine, width: CGFloat, words: String, first: Int)
            /// Room for the mark that ends the rak'a.
            case mark
        }

        let content: Content
        /// Letters of the prayer before the end of this line.
        let end: Int
        /// The verses on this line, from 0.
        var verses: [Int] = []
    }

    let page: PrayerText.Page
    let lines: [Line]
    let parts: [Range<Int>]
    /// Letters of the prayer before this page.
    let start: Int

    /// Letters of the prayer before this line.
    func start(ofLine line: Int) -> Int { line == 0 ? start : lines[line - 1].end }

    /// Letters of the prayer before the end of this page.
    var end: Int { lines.last?.end ?? start }

    /// The line with this letter.
    func line(at place: Int) -> Int { lines.firstIndex { $0.end > place } ?? max(lines.count - 1, 0) }

    /// Where the mark of the rak'a is.
    var mark: Int? {
        lines.firstIndex { if case .mark = $0.content { true } else { false } }
    }

    /// Verses of the page, from 0.
    var verses: [Int] { Set(lines.flatMap { $0.verses }).sorted() }
}

/// Makes the pages for one size of the letters and of the screen.
struct PrayerPages {
    static let side = Space.x4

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
    /// Lines on the screen, above the first words of the next page.
    let capacity: Int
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
        let next = UIFont.quran(size: Self.nextSize(letters))
        footerDescent = -next.descender
        // The last letter of a line can be drawn beyond its end, by a fifth of the size.
        width = size.width - 2 * Self.side - max(0, letters * 0.2 - Self.side)
        capacity = max(1, Int((size.height - next.lineHeight) / lineHeight))
        let versesBefore = text.rows.reduce(into: [0]) { $0.append($0[$0.count - 1] + ($1.isMark ? 0 : 1)) }
        self.versesBefore = versesBefore
        starts = pages.map { passage.start(of: versesBefore[$0.rows.lowerBound]) }
        // An ordinary reading has one part, so nothing stops inside it.
        marks = text.rakaat > 1 ? Int((StopMark.height / lineHeight).rounded(.up)) : 0
    }

    /// The first words of the next page are smaller, because they are only a reminder.
    private static func nextSize(_ letters: Double) -> Double { (letters / 2).clamped(to: 24...64) }

    /// The letters of this rak'a.
    func letters(ofRakaa rakaa: Int) -> Range<Int> {
        passage.start(of: text.verses(in: rakaa - 1))..<passage.start(of: text.verses(in: rakaa))
    }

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
    func reminder(after page: PrayerPage) -> CTLine? {
        guard !page.page.endsRakaa else { return nil }
        let end = page.end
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
        for count in [3, 2, 1] {
            let line = CTLineCreateWithAttributedString(
                reminder(words.prefix(count).joined(separator: " ")))
            if CTLineGetTypographicBounds(line, nil, nil, nil) < size.width * 0.42 { return line }
        }
        return nil
    }

    private func reminder(_ words: String) -> NSAttributedString {
        let text = NSMutableAttributedString.quran(words, size: Self.nextSize(letters))
        text.addAttributes(Self.attributes(.anisPrayerDim), range: NSRange(location: 0, length: text.length))
        return text
    }

    private static func attributes(_ color: ColorResource) -> [NSAttributedString.Key: Any] {
        let style = NSMutableParagraphStyle()
        style.baseWritingDirection = .rightToLeft
        return [.paragraphStyle: style, .foregroundColor: UIColor(resource: color)]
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
        whole.addAttributes(Self.attributes(.anisPrayerText), range: NSRange(location: 0, length: whole.length))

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
            let characters = NSRange(location: start, length: length)
            let words = string.substring(with: characters)
            end += Letters.of(words).count
            let width = CTLineGetTypographicBounds(line, nil, nil, nil)
            lines.append(
                PrayerPage.Line(
                    content: .text(line, width: width, words: words, first: start), end: end,
                    verses: ranges.filter { NSIntersectionRange($0.range, characters).length > 0 }.map(\.verse)))
            start = next
        }
        return lines
    }

    /// Where the letters of `range` are on the line.
    fileprivate static func place(of range: NSRange, in line: CTLine) -> ClosedRange<CGFloat>? {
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

/// One page, which scrolls when it is longer than the screen. Only the lines near the screen exist: at the largest size, a
/// page is more than a hundred screens of points high. The band behind the words is a layer of its own, so the letters are
/// never drawn again for it.
final class PrayerPageView: UIScrollView {
    let page: PrayerPage
    private let pages: PrayerPages
    private let band = CAShapeLayer()
    private var lines: [Int: UIView] = [:]
    /// Where the page rests, or will rest after the movement of now.
    private var rest: CGFloat = 0

    init(page: PrayerPage, pages: PrayerPages) {
        self.page = page
        self.pages = pages
        super.init(frame: CGRect(origin: .zero, size: pages.size))
        clipsToBounds = false
        showsVerticalScrollIndicator = false
        contentInsetAdjustmentBehavior = .never
        scrollsToTop = false
        contentSize = CGSize(width: pages.size.width, height: end + pages.size.height)
        band.fillColor = UIColor(resource: .anisPrayerHere).cgColor
        band.opacity = 0
        layer.addSublayer(band)
        if let mark = page.mark {
            let view = StopMark.view(page.page.rakaa)
            view.frame = CGRect(x: 0, y: offset(ofLine: mark), width: bounds.width, height: StopMark.height)
            addSubview(view)
        }
        if let reminder = pages.reminder(after: page) {
            let height = pages.lineHeight
            // At the left, where the text goes on.
            let foot = CGPoint(x: PrayerPages.side + Space.x2, y: height - pages.footerDescent)
            let place = CGRect(
                x: 0, y: offset(ofLine: lastFirstLine) + bounds.height - height, width: bounds.width, height: height)
            addSubview(LettersView(frame: place) { Self.draw(reminder, in: $0, at: foot) })
        }
        isAccessibilityElement = true
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Not used") }

    // MARK: Places

    /// The first line of the screen once it shows the end of the page.
    private var lastFirstLine: Int { max(0, page.lines.count - pages.capacity) }

    /// The furthest place, for taps: the lines that were not on the screen before are at the top.
    private var end: CGFloat { offset(ofLine: page.parts.last?.lowerBound ?? 0) }

    var isAtEnd: Bool { rest >= end - 1 }

    /// The first whole line on the screen.
    var firstLine: Int {
        min(max(Int((rest / pages.lineHeight - 0.05).rounded(.up)), 0), max(page.lines.count - 1, 0))
    }

    func shows(line: Int) -> Bool { line >= firstLine && line < firstLine + pages.capacity }

    /// Where a line starts. No sign of the font is higher than its line.
    private func offset(ofLine line: Int) -> CGFloat { CGFloat(line) * pages.lineHeight }

    // MARK: Movement

    func show(line: Int, animated: Bool) {
        rest = min(offset(ofLine: line), end)
        setContentOffset(CGPoint(x: 0, y: rest), animated: animated && !UIAccessibility.isReduceMotionEnabled)
    }

    /// Goes on by almost a screen, so that no line is skipped. False at the end of the page.
    func forward() -> Bool {
        guard let next = page.parts.map(\.lowerBound).last(where: { $0 <= firstLine + pages.capacity }),
            offset(ofLine: next) > rest + 1
        else { return false }
        show(line: next, animated: true)
        return true
    }

    func back() -> Bool {
        guard rest > 1 else { return false }
        let line = page.parts.map(\.lowerBound).first { $0 >= firstLine - pages.capacity } ?? 0
        show(line: min(line, firstLine), animated: true)
        return true
    }

    /// Keeps the line being recited in the upper third, so that the next ones are always visible. The text rests between
    /// two lines, and goes back only when the line is not on the screen.
    func follow(line: Int, animated: Bool) {
        guard !isTracking, !isDecelerating else { return }
        let first = min(max(0, line - pages.capacity / 3), lastFirstLine)
        guard offset(ofLine: line) < rest - 1 || offset(ofLine: first) > rest + 1
        else { return }
        show(line: first, animated: animated)
    }

    /// The nearest place where the first line is whole.
    func whole(near y: CGFloat) -> CGFloat { min((y / pages.lineHeight).rounded() * pages.lineHeight, end) }

    /// A finger moved the page.
    func rests() { rest = contentOffset.y }

    // MARK: Drawing

    /// Shows which letters of the prayer are recited. Nil hides the band.
    func highlight(_ recited: Range<Int>?) {
        let path = UIBezierPath()
        for (index, line) in page.lines.enumerated() {
            guard let recited, case .text(let letters, _, let words, let first) = line.content,
                let lit = Letters.lit(words, from: page.start(ofLine: index), band: recited),
                let place = PrayerPages.place(
                    of: NSRange(location: first + lit.lowerBound, length: lit.count), in: letters)
            else { continue }
            let rect = CGRect(
                x: right(of: line) + place.lowerBound, y: offset(ofLine: index),
                width: place.upperBound - place.lowerBound, height: pages.lineHeight)
            // Two lines of the same verse are close, but do not touch.
            path.append(UIBezierPath(roundedRect: rect.insetBy(dx: -Space.x2, dy: 2), cornerRadius: Radius.control))
        }
        CATransaction.begin()
        CATransaction.setAnimationDuration(UIAccessibility.isReduceMotionEnabled ? 0 : Motion.quick.seconds)
        if !path.isEmpty { band.path = path.cgPath }
        band.opacity = path.isEmpty ? 0 : 1
        CATransaction.commit()
    }

    /// Called for every movement.
    override func layoutSubviews() {
        super.layoutSubviews()
        let height = pages.lineHeight
        let first = max(0, Int(contentOffset.y / height) - 2)
        let last = min(page.lines.count, first + pages.capacity + 6)
        for (index, line) in lines where index < first || index >= last {
            line.removeFromSuperview()
            lines[index] = nil
        }
        for index in first..<max(first, last) where lines[index] == nil {
            guard let line = view(ofLine: index) else { continue }
            lines[index] = line
            addSubview(line)
        }
    }

    private func view(ofLine index: Int) -> UIView? {
        let line = page.lines[index]
        let place = CGRect(x: 0, y: offset(ofLine: index), width: bounds.width, height: pages.lineHeight)
        switch line.content {
        case .surah(let name):
            let title = SurahTitle.view(name, size: pages.lineHeight * 0.22)
            title.frame = place
            return title
        case .text(let letters, _, _, _):
            // Signs can be higher or lower than their line.
            let spare = (pages.lineHeight / 3).rounded(.up)
            // The same distance between all lines, also when one has a smaller word or a sign of another font.
            let foot = CGPoint(x: right(of: line), y: spare + pages.ascent)
            return LettersView(frame: place.insetBy(dx: 0, dy: -spare)) { Self.draw(letters, in: $0, at: foot) }
        case .mark:
            return nil
        }
    }

    /// Lines start at the right edge. This is where the left end of the line is.
    private func right(of line: PrayerPage.Line) -> CGFloat {
        guard case .text(_, let width, _, _) = line.content else { return 0 }
        return bounds.width - PrayerPages.side - width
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
