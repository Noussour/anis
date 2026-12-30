import AnisCore
import SwiftUI
import UIKit

/// The text of one prayer, page by page like the mushaf. A long page scrolls until its end, then the next one comes. UIKit, because the exact place of each verse on its lines is
/// needed for the band behind it.
struct PrayerTextView: UIViewControllerRepresentable {
    let text: PrayerText
    let pages: [PrayerText.Page]
    let passage: Passage
    let verses: [Verse]
    /// Names to write before the first verse of a surah, by the number of that verse.
    let surahs: [Int: String]
    let size: Double
    let advance: Preferences.Advance
    let speed: Int
    let startRow: Int
    let startRakaat: Int
    let isActive: Bool
    /// The letter that the microphone follows.
    let heard: Int?
    /// The letters that the voice recited.
    let band: Range<Int>?
    let onMove: (PrayerMove) -> Void
    /// The person moved the text by hand: the letter where the recitation goes on.
    let onTurn: (Int) -> Void

    func makeUIViewController(context: Context) -> PrayerTextController { PrayerTextController(self) }

    func updateUIViewController(_ controller: PrayerTextController, context: Context) {
        if !isActive { controller.pause() }
        if advance == .voice { controller.follow(heard, band: band) }
    }
}

/// Where the prayer is.
struct PrayerMove {
    let row: Int
    let page: PrayerText.Page
    /// Rak'at probably finished.
    let finished: Int
    /// How much of the rak'a is recited, from 0 to 1.
    let progress: Double
    /// The person or the voice moved the text. Before that, it only shows where the last reading stopped.
    let hasMoved: Bool
}

final class PrayerTextController: UIViewController, UIScrollViewDelegate {
    private let content: PrayerTextView
    private let container = UIView()
    private var pages: PrayerPages?
    private var shown = 0
    private var pageView: PrayerPageView?
    private var layout: PrayerPage? { pageView?.page }
    /// The letter being recited, with the pace or the voice. By taps, nobody knows it, so nothing is highlighted.
    private var place: Double?
    /// The letters with the band.
    private var band: Range<Int>?
    /// Before the first touch or move, the estimate of the last time stays.
    private var isTouched = false
    private var clock: Task<Void, Never>?
    private var swipes: [UISwipeGestureRecognizer] = []

    init(_ content: PrayerTextView) {
        self.content = content
        super.init(nibName: nil, bundle: nil)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Not used") }

    override func loadView() {
        view = UIView()
        view.clipsToBounds = true
        view.addSubview(container)
        // Also around the text: on a folded phone, the half without text is a large button.
        view.addGestureRecognizer(UITapGestureRecognizer(target: self, action: #selector(tap)))
        // The next page is on the left, so it comes with the finger that goes to the right.
        for (direction, action) in [
            (UISwipeGestureRecognizer.Direction.right, #selector(nextPage)), (.left, #selector(previousPage)),
        ] {
            let swipe = UISwipeGestureRecognizer(target: self, action: action)
            swipe.direction = direction
            view.addGestureRecognizer(swipe)
            swipes.append(swipe)
        }
    }

    /// A line across the fold of an iPhone Duo is hard to read, so the text stays in one half: the upper one, or the
    /// right one where a line starts.
    private var room: CGRect {
        let sides = UIEdgeInsets(
            top: 0, left: view.safeAreaInsets.left, bottom: view.safeAreaInsets.bottom, right: view.safeAreaInsets.right
        )
        var room = view.bounds.inset(by: sides)
        container.clipsToBounds = false
        if #available(iOS 27.1, *), let fold = view.reservedRegions(kind: .division).first?.frame {
            container.clipsToBounds = true
            if fold.width > fold.height {
                room.size.height = fold.minY - room.minY
            } else {
                room = CGRect(x: fold.maxX, y: room.minY, width: room.maxX - fold.maxX, height: room.height)
            }
        }
        return room
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        let room = room
        container.frame = room
        guard room.size != pages?.size, room.width > 0, room.height > 0 else { return }
        // The window changed, so the lines change. The verse being recited, or the first letter, stays on the screen.
        let first = pages == nil ? nil : place.map { Int($0) } ?? firstLetter
        let made = PrayerPages(
            text: content.text, pages: content.pages, passage: content.passage, verses: content.verses,
            surahs: content.surahs, letters: content.size, size: room.size)
        pages = made
        let letter =
            first ?? content.passage.start(of: made.verse(ofRow: min(content.startRow, content.text.rows.count - 1)))
        if first == nil, content.advance == .scroll { place = Double(letter) }
        show(letter: letter, from: nil)
    }

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        becomeFirstResponder()
    }

    override var canBecomeFirstResponder: Bool { true }

    /// A keyboard, or a page turner, which sends the same keys.
    override var keyCommands: [UIKeyCommand]? {
        let forward = [UIKeyCommand.inputDownArrow, UIKeyCommand.inputPageDown, UIKeyCommand.inputLeftArrow, " "]
        let back = [UIKeyCommand.inputUpArrow, UIKeyCommand.inputPageUp, UIKeyCommand.inputRightArrow]
        return forward.map { UIKeyCommand(input: $0, modifierFlags: [], action: #selector(forwardKey)) }
            + back.map { UIKeyCommand(input: $0, modifierFlags: [], action: #selector(backKey)) }
    }

    @objc private func forwardKey() { forward() }
    @objc private func backKey() { back() }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        pause()
    }

    func pause() {
        clock?.cancel()
        clock = nil
    }

    // MARK: Movement

    @objc private func tap(_ gesture: UITapGestureRecognizer) {
        // The height of the whole screen counts, not only the text.
        let screen = view.window ?? view!
        gesture.location(in: screen).y > screen.bounds.height / 2 ? forward() : back()
    }

    @objc private func nextPage() { byHand { turn(1, atEnd: false) } }
    @objc private func previousPage() { byHand { turn(-1, atEnd: false) } }

    /// Goes on by a screen, then to the next page. With a steady pace, the first tap starts it.
    private func forward() {
        let isFirst = !isTouched
        if content.advance == .scroll, clock == nil {
            // The first tap only starts, and the ones after the end of a rak'a start the next one.
            if !isFirst, isAtStop { byHand { turn(1, atEnd: false) } }
            isTouched = true
            play()
            report()
        } else {
            byHand { if pageView?.forward() != true { turn(1, atEnd: false) } }
        }
    }

    /// Stops the pace. When the text is still, goes back by a screen.
    private func back() {
        if clock != nil {
            pause()
        } else {
            byHand { if pageView?.back() != true { turn(-1, atEnd: true) } }
        }
    }

    /// After a movement by the person, the recitation goes on from the first line of the screen.
    private func byHand(_ movement: () -> Void) {
        guard pageView != nil else { return }
        isTouched = true
        movement()
        goOnFromTheScreen()
    }

    private func goOnFromTheScreen() {
        let letter = firstLetter
        if place != nil { move(to: Double(letter)) }
        content.onTurn(letter)
        report()
    }

    /// The first letter on the screen.
    private var firstLetter: Int {
        guard let pageView else { return 0 }
        return pageView.page.start(ofLine: pageView.firstLine)
    }

    private func turn(_ step: Int, atEnd: Bool) {
        guard let pages, pages.pages.indices.contains(shown + step) else { return }
        show(page: shown + step, from: step > 0 ? .fromLeft : .fromRight)
        if atEnd, let last = layout?.parts.last?.lowerBound { pageView?.show(line: last, animated: false) }
    }

    // MARK: A finger on the text

    /// The text rests between two lines.
    func scrollViewWillEndDragging(
        _ scroll: UIScrollView, withVelocity _: CGPoint, targetContentOffset target: UnsafeMutablePointer<CGPoint>
    ) {
        if let pageView { target.pointee.y = pageView.whole(near: target.pointee.y) }
    }

    func scrollViewDidEndDragging(_ scroll: UIScrollView, willDecelerate: Bool) {
        if !willDecelerate { scrollViewDidEndDecelerating(scroll) }
    }

    /// The person can look around: the recitation moves only when its line has left the screen.
    func scrollViewDidEndDecelerating(_: UIScrollView) {
        guard let pageView else { return }
        pageView.rests()
        isTouched = true
        if let place, pageView.shows(line: pageView.page.line(at: Int(place))) { return }
        goOnFromTheScreen()
    }

    // MARK: The recitation

    /// The microphone found the person. The text turns forward alone. It turns back only when the person is looked for
    /// everywhere. Without a microphone nothing is highlighted.
    func follow(_ letter: Int?, band: Range<Int>?) {
        guard pages != nil, letter.map(Double.init) != place || letter != nil && band != self.band else { return }
        guard let letter else {
            place = nil
            self.band = nil
            pageView?.highlight(nil)
            return
        }
        isTouched = true
        recite(at: Double(letter), band: band)
    }

    /// Scrolls inside the page, and turns it after its last letter.
    private func recite(at place: Double, band: Range<Int>? = nil) {
        move(to: place, band: band)
        guard let pageView else { return }
        let page = pageView.page
        if Int(place) >= page.end {
            show(letter: Int(place), from: .fromLeft)
        } else if content.passage.isSearched, Int(place) < page.start {
            show(letter: Int(place), from: .fromRight)
        } else {
            // After the last letter of a rak'a, its mark shows.
            pageView.follow(line: isAtStop ? page.lines.count : page.line(at: Int(place)), animated: true)
        }
        report()
    }

    private func move(to place: Double, band: Range<Int>? = nil) {
        self.place = place
        self.band = band ?? self.band(at: Int(place))
        pageView?.highlight(self.band)
    }

    /// The voice says which words are recited. The pace only knows about where the person is.
    private func band(at letter: Int) -> Range<Int> {
        let passage = content.passage
        let verse = passage.verse(at: letter)
        guard content.advance == .scroll, verse < passage.verses else { return letter..<letter + 1 }
        return passage.start(of: verse)..<passage.end(of: verse)
    }

    /// The last letter before the mark is recited.
    private var isAtStop: Bool {
        guard let place, let layout, layout.page.endsRakaa else { return false }
        return Int(place) >= layout.end - 1
    }

    private func play() {
        let pace = Pace(speed: content.speed)
        clock = Task { [weak self] in
            var last = ContinuousClock.now
            while !Task.isCancelled {
                try? await Task.sleep(for: .milliseconds(200))
                let now = ContinuousClock.now
                guard let self, !Task.isCancelled else { return }
                self.goOn(by: pace.letters(in: (now - last).seconds))
                last = now
            }
        }
    }

    private func goOn(by letters: Double) {
        guard let place, let layout else { return }
        if isAtStop || Int(place) >= content.passage.count - 1 {
            pause()  // The rak'a is over. A tap starts the next one.
            return
        }
        // Where a rak'a stops, the last verse stays highlighted.
        let limit = layout.page.endsRakaa ? Double(layout.end - 1) : Double(content.passage.count - 1)
        recite(at: min(place + letters, limit))
    }

    // MARK: What is on the screen

    private func show(letter: Int, from edge: CATransitionSubtype?) {
        guard let pages else { return }
        show(page: pages.page(at: min(letter, max(content.passage.count - 1, 0))), from: edge)
        guard let pageView else { return }
        // A page opens with the name of the surah, which has no letters.
        let line = letter == pageView.page.start ? 0 : pageView.page.line(at: letter)
        // With taps, the line where the person stopped is the first one.
        if place == nil {
            pageView.show(line: line, animated: false)
        } else {
            pageView.follow(line: line, animated: false)
        }
        report()
    }

    /// Pages come from the left, like in the mushaf.
    private func show(page: Int, from edge: CATransitionSubtype?) {
        guard let pages else { return }
        let made = PrayerPageView(page: pages.page(page), pages: pages)
        made.delegate = self
        // A movement to the side is a page, never a scroll.
        for swipe in swipes { made.panGestureRecognizer.require(toFail: swipe) }
        made.accessibilityLabel = made.page.verses.map { content.verses[$0].drawable }.joined(separator: " ")
        made.accessibilityLanguage = "ar"
        made.accessibilityCustomActions = [
            UIAccessibilityCustomAction(name: String(localized: "zone.forward")) { [weak self] _ in
                self?.forward() != nil
            },
            UIAccessibilityCustomAction(name: String(localized: "zone.back")) { [weak self] _ in self?.back() != nil },
        ]
        pageView?.removeFromSuperview()
        container.addSubview(made)
        pageView = made
        shown = page
        if let place { made.highlight(band ?? band(at: Int(place))) }
        if let edge, !UIAccessibility.isReduceMotionEnabled {
            let turn = CATransition()
            turn.type = .push
            turn.subtype = edge
            turn.duration = Motion.calm.seconds
            turn.timingFunction = CAMediaTimingFunction(name: .easeInEaseOut)
            container.layer.add(turn, forKey: kCATransition)
        }
    }

    private func report() {
        guard let pages, let pageView else { return }
        // For the screen tests, which never read the text.
        pageView.accessibilityIdentifier = "prayer.\(shown).\(pageView.firstLine)"
        let page = pageView.page.page
        let letter = place.map { Int($0) } ?? firstLetter
        let row =
            page.rows.isEmpty
            ? page.rows.lowerBound
            : pages.row(ofVerse: min(content.passage.verse(at: letter), content.passage.verses - 1))
        // By taps, the screen that shows the end counts, because the person leaves from there.
        let isFinished = place == nil ? page.endsRakaa && pageView.isAtEnd : isAtStop
        let finished = isTouched ? page.rakaa - (isFinished ? 0 : 1) : content.startRakaat
        let rakaa = pages.letters(ofRakaa: page.rakaa)
        let progress = isAtStop ? 1 : Double(letter - rakaa.lowerBound) / Double(max(rakaa.count, 1))
        let move = PrayerMove(
            row: row, page: page, finished: finished, progress: progress.clamped(to: 0...1), hasMoved: isTouched)
        // Not during a layout pass of SwiftUI.
        Task { content.onMove(move) }
    }
}

/// Where a rak'a stops: a gold arch between two lines, readable from a distance.
struct StopMark: View {
    static let height = 132.0

    let rakaa: Int

    static func view(_ rakaa: Int) -> UIView {
        UIHostingConfiguration { StopMark(rakaa: rakaa) }.margins(.all, 0).makeContentView()
    }

    var body: some View {
        HStack(spacing: Space.x4) {
            line
            Text(rakaa, format: .number)
                .font(.custom(TypeStyle.display.fontName, fixedSize: 40))
                .foregroundStyle(Color(.anisOnSkyAccent))
                .padding(.top, Space.x5)
                .frame(width: 76, height: 96)
                .background(Color(.anisSkyAccent), in: Arch())
            line
        }
        .padding(.horizontal, Space.x4)
        .frame(height: StopMark.height)
        .accessibilityElement()
        .accessibilityLabel(Text("rakaa.end \(rakaa)"))
        .accessibilityIdentifier("mark.\(rakaa)")
    }

    private var line: some View { Color(.anisSkyAccent).frame(height: 3) }
}

/// The name of a surah before its first verse, as in the reader.
struct SurahTitle: View {
    let name: String
    let size: Double

    static func view(_ name: String, size: Double) -> UIView {
        UIHostingConfiguration { SurahTitle(name: name, size: size) }.margins(.all, 0).makeContentView()
    }

    var body: some View {
        HStack(spacing: Space.x3) {
            line
            Text(verbatim: name)
                .font(.custom(TypeStyle.heading.fontName, fixedSize: max(size, TypeStyle.heading.size)))
                .foregroundStyle(Color(.anisPrayerDim))
                .fixedSize()
            line
        }
        .padding(.horizontal, Space.x4)
        .accessibilityElement(children: .combine)
    }

    private var line: some View { Color(.anisPrayerDim).frame(height: 1) }
}
