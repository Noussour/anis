import AnisCore
import SwiftUI
import UIKit

/// The text of one night. UIKit, because every movement needs the exact place of each line, which a lazy SwiftUI stack
/// only estimates.
struct PrayerTextView: UIViewControllerRepresentable {
    let text: PrayerText
    let verses: [Verse]
    let size: Double
    let advance: Preferences.Advance
    let speed: Int
    let startRow: Int
    let startRakaat: Int
    let isActive: Bool
    let mayScroll: () -> Bool
    let onMove: (_ row: Int, _ rakaa: Int, _ finished: Int) -> Void

    func makeUIViewController(context: Context) -> PrayerTextController { PrayerTextController(self) }

    func updateUIViewController(_ controller: PrayerTextController, context: Context) {
        if !isActive { controller.pause() }
    }
}

final class PrayerTextController: UIViewController {
    private let content: PrayerTextView
    private let table = UITableView()
    private let font: UIFont
    private let lineHeight: Double
    /// Heights of the rows for one width.
    private var heights: [Int: CGFloat] = [:]
    /// Verses ready to draw at this width. Every word was measured for the height, so a verse that comes on the screen
    /// while the text scrolls is not measured again.
    private var styledVerses: [Int: NSAttributedString] = [:]
    /// Of the text, after the last layout.
    private var laidOut = CGSize.zero
    /// Before the first touch, the estimate of the last time stays.
    private var isTouched = false
    private var isPlaced = false
    /// The first row and the mark on the screen, when they were last reported.
    private var reported: (row: Int, mark: Int?) = (-1, nil)
    private var frames: CADisplayLink?
    /// A scroll view rounds its offset, so the exact one is kept here.
    private var exactOffset = 0.0

    private var rows: [PrayerText.Row] { content.text.rows }
    private var lineWidth: CGFloat { table.bounds.width - 2 * VerseCell.side }

    init(_ content: PrayerTextView) {
        self.content = content
        font = .quran(size: content.size)
        lineHeight = font.lineHeight.rounded(.up)
        super.init(nibName: nil, bundle: nil)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Not used") }

    override func loadView() {
        table.backgroundColor = .clear
        table.separatorStyle = .none
        table.allowsSelection = false
        table.showsVerticalScrollIndicator = false
        table.scrollsToTop = false
        table.sectionHeaderTopPadding = 0
        // Otherwise UIKit guesses the height of the rows above the screen, and an interrupted prayer jumps to another
        // verse when an accessibility tool asks for all of them.
        table.estimatedRowHeight = 0
        table.contentInsetAdjustmentBehavior = .never
        table.register(VerseCell.self, forCellReuseIdentifier: "verse")
        table.register(MarkCell.self, forCellReuseIdentifier: "mark")
        table.dataSource = self
        table.delegate = self
        table.accessibilityCustomActions = [
            UIAccessibilityCustomAction(name: String(localized: "zone.forward")) { [weak self] _ in
                self?.forward() != nil
            },
            UIAccessibilityCustomAction(name: String(localized: "zone.back")) { [weak self] _ in self?.back() != nil },
        ]
        view = UIView()
        view.addSubview(table)
        // Also around the text: on a folded phone, the half without text is a large button.
        view.addGestureRecognizer(UITapGestureRecognizer(target: self, action: #selector(tap)))
    }

    /// A line across the fold of an iPhone Duo is hard to read, so the text stays in one half: the upper one, or the
    /// right one where a line starts.
    private var room: CGRect {
        let sides = UIEdgeInsets(top: 0, left: view.safeAreaInsets.left, bottom: 0, right: view.safeAreaInsets.right)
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
        guard room.size != laidOut, room.width > 0, room.height > 0 else {
            table.frame = room
            return
        }
        // The window changed: the lines change, so the place inside the verse is kept as a part of its height.
        let place = isPlaced ? self.place : (row: min(content.startRow, rows.count - 1), part: 0)
        table.frame = room
        laidOut = room.size
        heights = [:]
        styledVerses = [:]
        // Room below the last mark, so that it can also come to the middle.
        table.contentInset.bottom = table.bounds.height / 2
        table.reloadData()
        table.layoutIfNeeded()
        let rect = table.rectForRow(at: IndexPath(row: place.row, section: 0))
        table.contentOffset.y = clamped(rect.minY + place.part * rect.height)
        isPlaced = true
        report()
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
        frames?.invalidate()
        frames = nil
    }

    // MARK: Movement

    @objc private func tap(_ gesture: UITapGestureRecognizer) {
        // The height of the whole screen counts, not only the text.
        let screen = table.window ?? table
        gesture.location(in: screen).y > screen.bounds.height / 2 ? forward() : back()
    }

    /// By taps, moves on. With slow scrolling, starts it, and moves on when it already runs.
    private func forward() {
        let isFirst = !isTouched
        isTouched = true
        let mark = visibleMark
        let isLast = mark == rows.count - 1
        if content.advance == .tap {
            if let mark, !isLast {
                scroll(by: rect(mark).maxY)
            } else if !isLast {
                scroll(by: Blocks.forward(lines, height: table.bounds.height))
            }
        } else if frames == nil {
            // The first tap only starts: a short rak'a may already show its mark.
            if !isFirst, !isLast, let mark, isAtStop(mark) {
                table.contentOffset.y = clamped(table.contentOffset.y + rect(mark).maxY)
            }
            play()
        } else if let mark {
            scroll(by: rect(mark).minY - table.bounds.height / 2)  // Straight to the end of the rak'a.
        } else {
            // The person does not want to wait, or the microphone does not hear them.
            scroll(by: Blocks.forward(lines, height: table.bounds.height))
        }
        report()
    }

    /// Stops the scrolling. When the text is still, goes back by one block.
    private func back() {
        isTouched = true
        if frames != nil {
            pause()
        } else {
            scroll(by: -Blocks.back(lines, height: table.bounds.height))
        }
    }

    /// Not called `move`: UIKit has `move(_:)` for any value, and Swift chose it for a `CGFloat`, which crashed.
    private func scroll(by distance: CGFloat) {
        let target = clamped(table.contentOffset.y + distance)
        table.setContentOffset(CGPoint(x: 0, y: target), animated: !UIAccessibility.isReduceMotionEnabled)
    }

    private func clamped(_ offset: Double) -> Double {
        offset.clamped(to: 0...max(0, table.contentSize.height + table.contentInset.bottom - table.bounds.height))
    }

    private func play() {
        exactOffset = table.contentOffset.y
        let link = CADisplayLink(target: FrameTarget(self), selector: #selector(FrameTarget.step))
        link.add(to: .main, forMode: .common)
        frames = link
    }

    fileprivate func step(_ link: CADisplayLink) {
        if let mark = visibleMark, isAtStop(mark) {
            pause()  // The rak'a is over. A tap starts the next one.
            return
        }
        // A finger or an animation moves the text now.
        guard !table.isDragging, !table.isDecelerating, abs(table.contentOffset.y - exactOffset) < 1.5 else {
            exactOffset = table.contentOffset.y
            return
        }
        guard content.mayScroll() else { return }
        exactOffset += SlowScroll(speed: content.speed, lineHeight: lineHeight).distance(
            in: link.targetTimestamp - link.timestamp)
        table.contentOffset.y = clamped(exactOffset)
    }

    // MARK: What is on the screen

    /// Place of a row, from the top edge of the screen.
    private func rect(_ row: Int) -> CGRect {
        table.rectForRow(at: IndexPath(row: row, section: 0)).offsetBy(dx: 0, dy: -table.contentOffset.y)
    }

    private var visibleRows: [Int] { table.indexPathsForVisibleRows?.map(\.row) ?? [] }

    /// The first whole mark on the screen.
    private var visibleMark: Int? {
        visibleRows.first { rows[$0].isMark && rect($0).minY >= 0 && rect($0).maxY <= table.bounds.height }
    }

    /// With slow scrolling, a rak'a is over when its mark reaches the middle of the screen.
    private func isAtStop(_ mark: Int) -> Bool { rect(mark).minY <= table.bounds.height / 2 }

    /// The first row to read. A mark cut by the top edge belongs to the past.
    private var topRow: Int {
        visibleRows.first { rect($0).maxY > 0.5 && !(rows[$0].isMark && rect($0).minY < 0) } ?? rows.count - 1
    }

    private var place: (row: Int, part: Double) {
        let row = visibleRows.first ?? 0
        return (row, -rect(row).minY / max(rect(row).height, 1))
    }

    private var lines: [Blocks.Line] {
        visibleRows.filter { !rows[$0].isMark }.flatMap { row in
            let top = rect(row).minY + VerseCell.margin
            let count = Int(((rect(row).height - 2 * VerseCell.margin) / lineHeight).rounded())
            return (0..<count).map { line in
                Blocks.Line(top: top + Double(line) * lineHeight, bottom: top + Double(line + 1) * lineHeight)
            }
        }
    }

    private func report() {
        guard isPlaced else { return }
        let (top, mark) = (topRow, visibleMark)
        reported = (top, mark)
        let finished = isTouched ? content.text.finished(top: top, mark: mark) : content.startRakaat
        // Not during a layout pass of SwiftUI.
        Task { content.onMove(top, rows[top].rakaa, finished) }
    }
}

/// A display link keeps its target alive, so it gets one that does not own the screen.
private final class FrameTarget {
    private weak var controller: PrayerTextController?

    init(_ controller: PrayerTextController) { self.controller = controller }

    @objc func step(_ link: CADisplayLink) {
        guard let controller else {
            link.invalidate()
            return
        }
        controller.step(link)
    }
}

extension PrayerTextController: UITableViewDataSource, UITableViewDelegate {
    func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int { rows.count }

    func tableView(_ tableView: UITableView, cellForRowAt indexPath: IndexPath) -> UITableViewCell {
        switch rows[indexPath.row] {
        case .verse(let id, _):
            let cell = tableView.dequeueReusableCell(withIdentifier: "verse", for: indexPath)
            (cell as? VerseCell)?.label.attributedText = styled(id)
            (cell as? VerseCell)?.label.accessibilityIdentifier = "verse.\(id)"
            return cell
        case .mark(let rakaa):
            let cell = tableView.dequeueReusableCell(withIdentifier: "mark", for: indexPath)
            (cell as? MarkCell)?.show(rakaa)
            return cell
        }
    }

    /// Exact heights, so that no movement ever has to be corrected.
    func tableView(_ tableView: UITableView, heightForRowAt indexPath: IndexPath) -> CGFloat {
        if let height = heights[indexPath.row] { return height }
        var height = MarkCell.height
        if case .verse(let id, _) = rows[indexPath.row] {
            let page = CGSize(width: lineWidth, height: .greatestFiniteMagnitude)
            let bounds = styled(id).boundingRect(with: page, options: .usesLineFragmentOrigin, context: nil)
            height = (bounds.height / lineHeight).rounded(.up) * lineHeight + 2 * VerseCell.margin
        }
        heights[indexPath.row] = height
        return height
    }

    func scrollViewWillBeginDragging(_ scrollView: UIScrollView) { isTouched = true }
    func scrollViewDidEndDragging(_ scrollView: UIScrollView, willDecelerate: Bool) { if !willDecelerate { report() } }
    func scrollViewDidEndDecelerating(_ scrollView: UIScrollView) { report() }
    func scrollViewDidEndScrollingAnimation(_ scrollView: UIScrollView) { report() }

    /// Slow scrolling has no end to wait for, so each new verse and mark is noticed on the way.
    func scrollViewDidScroll(_ scrollView: UIScrollView) {
        if isPlaced, reported != (topRow, visibleMark) { report() }
    }

    private func styled(_ id: Int) -> NSAttributedString {
        if let ready = styledVerses[id] { return ready }
        let style = NSMutableParagraphStyle()
        style.baseWritingDirection = .rightToLeft
        style.alignment = .right
        style.minimumLineHeight = lineHeight
        style.maximumLineHeight = lineHeight
        let index = id - content.text.night.start - 1
        let text = NSMutableAttributedString.quran(
            content.verses.indices.contains(index) ? content.verses[index].drawable : "",
            size: content.size, width: lineWidth)
        text.addAttributes(
            [.paragraphStyle: style, .foregroundColor: UIColor(resource: .anisPrayerText)],
            range: NSRange(location: 0, length: text.length))
        styledVerses[id] = text
        return text
    }
}

private final class VerseCell: UITableViewCell {
    static let side = 16.0
    static let margin = 4.0

    let label = UILabel()

    override init(style: CellStyle, reuseIdentifier: String?) {
        super.init(style: style, reuseIdentifier: reuseIdentifier)
        backgroundColor = .clear
        label.numberOfLines = 0
        label.translatesAutoresizingMaskIntoConstraints = false
        contentView.addSubview(label)
        NSLayoutConstraint.activate([
            label.leadingAnchor.constraint(equalTo: contentView.leadingAnchor, constant: Self.side),
            label.trailingAnchor.constraint(equalTo: contentView.trailingAnchor, constant: -Self.side),
            label.topAnchor.constraint(equalTo: contentView.topAnchor, constant: Self.margin),
        ])
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Not used") }
}

/// Where a rak'a stops: a gold arch between two lines, readable from a distance.
private final class MarkCell: UITableViewCell {
    static let height = 132.0

    override init(style: CellStyle, reuseIdentifier: String?) {
        super.init(style: style, reuseIdentifier: reuseIdentifier)
        backgroundColor = .clear
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Not used") }

    func show(_ rakaa: Int) {
        contentConfiguration = UIHostingConfiguration { StopMark(rakaa: rakaa) }.margins(.all, 0)
    }
}

private struct StopMark: View {
    let rakaa: Int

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
        .frame(height: MarkCell.height)
        .accessibilityElement()
        .accessibilityLabel(Text("rakaa.end \(rakaa)"))
        .accessibilityIdentifier("mark.\(rakaa)")
    }

    private var line: some View { Color(.anisSkyAccent).frame(height: 3) }
}
