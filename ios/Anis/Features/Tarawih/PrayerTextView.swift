import AnisCore
import SwiftUI
import UIKit

/// The text of one prayer, page by page like the mushaf. UIKit, because the exact place of each verse on its lines is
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
    let onMove: (_ row: Int, _ page: PrayerText.Page, _ finished: Int) -> Void
    /// The person turned the page: the letter where it starts.
    let onTurn: (Int) -> Void

    func makeUIViewController(context: Context) -> PrayerTextController { PrayerTextController(self) }

    func updateUIViewController(_ controller: PrayerTextController, context: Context) {
        if !isActive { controller.pause() }
        if advance == .voice { controller.follow(heard) }
    }
}

final class PrayerTextController: UIViewController {
    private let content: PrayerTextView
    private let container = UIView()
    private var pages: PrayerPages?
    private var shown: (page: Int, part: Int) = (0, 0)
    private var layout: PrayerPage?
    private var pageView: PrayerPageView?
    /// The letter being recited, with the pace or the voice. By taps, nobody knows it, so nothing is highlighted.
    private var place: Double?
    /// Before the first touch or move, the estimate of the last time stays.
    private var isTouched = false
    private var clock: Task<Void, Never>?

    init(_ content: PrayerTextView) {
        self.content = content
        super.init(nibName: nil, bundle: nil)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Not used") }

    override func loadView() {
        view = UIView()
        view.addSubview(container)
        // Also around the text: on a folded phone, the half without text is a large button.
        view.addGestureRecognizer(UITapGestureRecognizer(target: self, action: #selector(tap)))
        // The next page is on the left, so it comes with the finger that goes to the right.
        for (direction, action) in [
            (UISwipeGestureRecognizer.Direction.right, #selector(forwardKey)), (.left, #selector(backKey)),
        ] {
            let swipe = UISwipeGestureRecognizer(target: self, action: action)
            swipe.direction = direction
            view.addGestureRecognizer(swipe)
        }
    }

    /// A line across the fold of an iPhone Duo is hard to read, so the text stays in one half: the upper one, or the
    /// right one where a line starts.
    private var room: CGRect {
        let sides = UIEdgeInsets(
            top: 0, left: view.safeAreaInsets.left, bottom: view.safeAreaInsets.bottom, right: view.safeAreaInsets.right
        )
        var room = view.bounds.inset(by: sides)
        if #available(iOS 27.1, *), let fold = view.reservedRegions(kind: .division).first?.frame {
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
        // The window changed, so the lines and the parts change. The first letter of the screen stays on it.
        let first = pages == nil ? nil : layout?.start(of: shown.part)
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

    /// Turns the page. With a steady pace, the first tap starts it.
    private func forward() {
        let isFirst = !isTouched
        isTouched = true
        if content.advance == .scroll, clock == nil {
            // The first tap only starts, and the ones after the end of a rak'a start the next one.
            if !isFirst, isAtStop { turn(1) }
            play()
        } else {
            turn(1)
        }
        report()
    }

    /// Stops the pace. When the text is still, goes back by one page.
    private func back() {
        isTouched = true
        if clock != nil {
            pause()
        } else {
            turn(-1)
        }
        report()
    }

    private func turn(_ step: Int) {
        guard let pages, let layout else { return }
        var (page, part) = shown
        part += step
        if !layout.parts.indices.contains(part) {
            page += step
            guard pages.pages.indices.contains(page) else { return }
            part = step > 0 ? 0 : pages.page(page).parts.count - 1
        }
        show(page: page, part: part, from: step > 0 ? .fromLeft : .fromRight)
        guard let start = self.layout?.start(of: part) else { return }
        if place != nil { move(to: Double(start)) }
        content.onTurn(start)
    }

    /// The microphone found the person. The text turns forward alone, and never back. Without a microphone nothing is
    /// highlighted.
    func follow(_ letter: Int?) {
        guard pages != nil, letter.map(Double.init) != place else { return }
        guard let letter else {
            place = nil
            pageView?.highlight(nil)
            return
        }
        isTouched = true
        move(to: Double(letter))
        if letter >= end { show(letter: letter, from: .fromLeft) }
        report()
    }

    /// Letters of the prayer before the end of the screen.
    private var end: Int {
        guard let layout else { return 0 }
        return layout.lines.isEmpty ? layout.start : layout.lines[layout.parts[shown.part].upperBound - 1].end
    }

    private func move(to place: Double) {
        self.place = place
        pageView?.highlight(content.passage.verse(at: Int(place)))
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
        move(to: min(place + letters, limit))
        if Int(self.place ?? 0) >= end { show(letter: Int(self.place ?? 0), from: .fromLeft) }
        report()
    }

    // MARK: What is on the screen

    private func show(letter: Int, from edge: CATransitionSubtype?) {
        guard let pages else { return }
        let page = pages.page(at: min(letter, max(content.passage.count - 1, 0)))
        show(page: page, part: pages.page(page).part(at: letter), from: edge)
    }

    /// Pages come from the left, like in the mushaf.
    private func show(page: Int, part: Int, from edge: CATransitionSubtype?) {
        guard let pages else { return }
        let layout = pages.page(page)
        let made = PrayerPageView(page: layout, part: part, pages: pages)
        made.accessibilityLabel = layout.verses(in: part).map { content.verses[$0].drawable }.joined(separator: " ")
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
        self.layout = layout
        shown = (page, part)
        if let place { made.highlight(content.passage.verse(at: Int(place))) }
        if let edge, !UIAccessibility.isReduceMotionEnabled {
            let turn = CATransition()
            turn.type = .push
            turn.subtype = edge
            turn.duration = Motion.calm.seconds
            turn.timingFunction = CAMediaTimingFunction(name: .easeInEaseOut)
            container.layer.add(turn, forKey: kCATransition)
        }
        report()
    }

    private func report() {
        guard let pages, let layout else { return }
        let verse = place.map { content.passage.verse(at: Int($0)) } ?? layout.verses(in: shown.part).first
        let row = verse.map(pages.row) ?? layout.page.rows.lowerBound
        let isLast = layout.page.endsRakaa && shown.part == layout.parts.count - 1
        // By taps, the page that shows the end counts, because the person leaves from there.
        let isFinished = place == nil ? isLast : isAtStop
        let finished = isTouched ? layout.page.rakaa - (isFinished ? 0 : 1) : content.startRakaat
        // Not during a layout pass of SwiftUI.
        Task { content.onMove(row, layout.page, finished) }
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
