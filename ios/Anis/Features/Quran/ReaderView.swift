import AnisCore
import SwiftUI

/// The mushaf, one page at a time, or two facing pages when both fit. Pages always turn from right to left, like the
/// paper one, and the odd page is on the right.
struct ReaderView: View {
    /// Where to open. Nil means the last place read.
    var verse: Int?
    /// Shows which verse was looked for.
    var isMarked = false

    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.locale) private var locale
    @Environment(\.horizontalSizeClass) private var width
    @State private var page: Int?
    @State private var changesSize = false
    @State private var voice = VoiceListener()
    /// All the verses, to follow a recitation from one page to the next.
    @State private var passage: Passage?
    @State private var isRefused = false
    /// Pages side by side.
    @State private var columns = 1
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        @Bindable var preferences = preferences
        GeometryReader { geometry in
            let columns = columns(geometry)
            Pages(
                start: page ?? app.index.firstPage(ofVerse: max(verse ?? app.readingVerse, 1)), columns: columns,
                shown: $page, recited: recited?.page
            ) { page in
                MushafPage(
                    page: page, marked: isMarked && voice.place == nil ? verse : nil,
                    recited: recited.flatMap { $0.page == page ? $0 : nil }, margins: margins(geometry, page, columns))
            }
            .onChange(of: columns, initial: true) { self.columns = columns }
        }
        .safeAreaInset(edge: .bottom) {
            // The stack stays without its content. Nothing at all would take the height of the whole screen.
            VStack(spacing: 0) {
                // Until the first words are found, the person must know that any verse of the page works.
                if voice.isListening, voice.place == nil {
                    IconLabel("reader.voiceHint", .iconVoice)
                        .anisText(.label)
                        .foregroundStyle(Color(.anisText))
                        .padding(Space.x4)
                        .frame(maxWidth: .infinity)
                        .background(Color(.anisBackground))
                }
            }
        }
        .background(Color(.anisBackground))
        .navigationTitle(title)
        .navigationBarTitleDisplayMode(.inline)
        .toolbarVisibility(width == .compact ? .hidden : .automatic, for: .tabBar)
        .toolbar {
            ToolbarItem {
                Toggle(
                    isOn: Binding {
                        voice.isListening
                    } set: { listens in
                        Task { await listen(listens) }
                    }
                ) {
                    IconLabel("reader.voice", .iconVoice)
                }
            }
            ToolbarItem {
                Button {
                    changesSize = true
                } label: {
                    IconLabel("settings.readingSize", .iconTextSize)
                }
                .popover(isPresented: $changesSize) {
                    SizeSlider(
                        title: "settings.readingSize", value: $preferences.readingSize, range: Preferences.readingSizes
                    )
                    .foregroundStyle(Color(.anisText))
                    .frame(minWidth: 280)
                    .padding(Space.x5)
                    .presentationCompactAdaptation(.popover)
                }
            }
        }
        .onChange(of: page) {
            if let first { app.readingVerse = first }
            lookOnAnotherPage()
        }
        .task(id: voice.isFollowing) { await lookAgain() }
        .onChange(of: voice.isListening) { UIApplication.shared.isIdleTimerDisabled = voice.isListening }
        .onChange(of: scenePhase) { if scenePhase == .background { voice.stop() } }
        .onDisappear {
            voice.stop()
            UIApplication.shared.isIdleTimerDisabled = false
        }
        .alert("reader.voiceRefused", isPresented: $isRefused) { Button("action.close", role: .cancel) {} }
    }

    // MARK: Voice

    /// Where the voice is.
    private var recited: Recited? {
        guard let passage, let place = voice.place else { return nil }
        let verse = min(passage.verse(at: place), passage.verses - 1)
        let start = passage.start(of: verse)
        let part = Double(place - start) / Double(max(passage.end(of: verse) - start, 1))
        return Recited(verse: verse + 1, part: part, page: app.index.firstPage(ofVerse: verse + 1))
    }

    /// The letters on the screen.
    private func letters(in passage: Passage) -> Range<Int>? {
        guard let page, let first else { return nil }
        let end = app.index.verses(startingOnPage: min(page + columns - 1, app.index.pages)).upperBound - 1
        return passage.start(of: first - 1)..<passage.start(of: max(end, first))
    }

    private func listen(_ listens: Bool) async {
        guard listens else {
            voice.stop()
            return
        }
        guard await VoiceListener.ask() else {
            isRefused = true
            return
        }
        if passage == nil {
            let count = app.index.verses
            passage = try? await app.read { quran in
                Passage(verses: try quran.quran.verses(from: 0, to: count).map { Letters.of($0.text) })
            }
        }
        if let passage, let letters = letters(in: passage) { voice.start(passage, from: .somewhere(letters)) }
    }

    /// The person turned the page, and not the voice.
    private func lookOnAnotherPage() {
        guard voice.isListening, let passage, let page, let letters = letters(in: passage) else { return }
        if let recited, (page..<page + columns).contains(recited.page) { return }
        voice.look(in: letters, leaving: true)
    }

    /// The person may go on somewhere else on the page.
    private func lookAgain() async {
        guard voice.isListening, voice.place != nil, !voice.isFollowing else { return }
        try? await Task.sleep(for: .seconds(8))
        guard !Task.isCancelled, let passage, let letters = letters(in: passage) else { return }
        voice.look(in: letters, leaving: false)
    }

    /// Two pages when each of them keeps enough words on a line. On a folded iPhone Duo, one on each side of the fold.
    private func columns(_ geometry: GeometryProxy) -> Int {
        if let fold = geometry.fold { return fold.height > fold.width ? 2 : 1 }
        let isWide = geometry.size.width >= 2 * max(400, preferences.readingSize * 14)
        return isWide && geometry.size.height >= Room.short ? 2 : 1
    }

    /// Keeps the words away from the fold, and from the bars and the camera at the sides of the window. Pages are laid
    /// out from right to left in every language, so the leading side of a page is always the right one.
    private func margins(_ geometry: GeometryProxy, _ page: Int, _ columns: Int) -> EdgeInsets {
        let isRightToLeft = locale.language.characterDirection == .rightToLeft
        let safe = geometry.safeAreaInsets
        var margins = EdgeInsets(top: Space.x4, leading: Space.x5, bottom: Space.x4, trailing: Space.x5)
        if columns == 1 || !page.isMultiple(of: 2) { margins.leading += isRightToLeft ? safe.leading : safe.trailing }
        if columns == 1 || page.isMultiple(of: 2) { margins.trailing += isRightToLeft ? safe.trailing : safe.leading }
        if columns == 2, let fold = geometry.fold {
            let half = max(Space.x5, fold.width / 2)
            if page.isMultiple(of: 2) { margins.leading = half } else { margins.trailing = half }
        }
        return margins
    }

    /// The first verse of the page on the screen.
    private var first: Int? { page.flatMap(app.index.firstVerse(ofPage:)) }

    private var title: String { first.map { app.index.surah(ofVerse: $0).name(in: locale) } ?? "" }
}

/// The verse that the voice is at.
private struct Recited: Equatable {
    let verse: Int
    /// How much of the verse is recited, from 0 to 1.
    let part: Double
    let page: Int
}

/// The pages side by side, turned with a finger or with the arrows of a keyboard.
private struct Pages<Page: View>: View {
    let columns: Int
    /// The page on the screen, the right one of two.
    @Binding var shown: Int?
    /// The page that the voice is at.
    let recited: Int?
    @ViewBuilder let content: (Int) -> Page

    @Environment(AppModel.self) private var app
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    /// Has a value from the start: a place given once the view is on the screen does not always scroll to it.
    @State private var position: Int?

    init(start: Int, columns: Int, shown: Binding<Int?>, recited: Int?, @ViewBuilder content: @escaping (Int) -> Page) {
        self.columns = columns
        self.recited = recited
        self.content = content
        _shown = shown
        _position = State(initialValue: Self.right(start, columns))
    }

    var body: some View {
        ScrollView(.horizontal) {
            LazyHStack(spacing: 0) {
                // Two facing pages are one place to scroll to, so they can never be cut in the middle.
                ForEach(Array(stride(from: 1, through: app.index.pages, by: columns)), id: \.self) { right in
                    HStack(spacing: 0) {
                        ForEach(right..<right + columns, id: \.self) { page in
                            if page <= app.index.pages { content(page) } else { Color.clear }
                        }
                    }
                    .containerRelativeFrame([.horizontal, .vertical])
                }
            }
            .scrollTargetLayout()
        }
        .scrollTargetBehavior(.paging)
        .scrollPosition(id: $position)
        .scrollIndicators(.hidden)
        // A page is as wide as the window, or the next one would show beside it, under the bars.
        .ignoresSafeArea(.container, edges: .horizontal)
        .environment(\.layoutDirection, .rightToLeft)
        .background { keys }
        .onChange(of: position, initial: true) { shown = position }
        // The voice turns the page only forward.
        .onChange(of: recited) {
            guard let recited, let position, recited >= position + columns else { return }
            withAnimation(reduceMotion ? nil : .easeInOut(duration: Motion.calm.seconds)) {
                self.position = Self.right(recited, columns)
            }
        }
        .onChange(of: columns) { position = position.map { Self.right($0, columns) } }
    }

    /// Two facing pages start with the odd one, on the right.
    private static func right(_ page: Int, _ columns: Int) -> Int { (page - 1) / columns * columns + 1 }

    /// The next page is on the left.
    private var keys: some View {
        ZStack {
            Button("zone.forward") { turn(columns) }.keyboardShortcut(.leftArrow, modifiers: [])
            Button("zone.back") { turn(-columns) }.keyboardShortcut(.rightArrow, modifiers: [])
        }
        .opacity(0)
        .accessibilityHidden(true)
    }

    /// At once: a second press during an animation would start from a page in between.
    private func turn(_ pages: Int) {
        guard let position else { return }
        let next = position + pages
        if (1...app.index.pages).contains(next) { self.position = next }
    }
}

private struct MushafPage: View {
    let page: Int
    let marked: Int?
    let recited: Recited?
    let margins: EdgeInsets

    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.locale) private var locale
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var verses: [Verse] = []
    @State private var position = ScrollPosition()
    @State private var visible = CGRect.zero

    var body: some View {
        ScrollView {
            VStack(spacing: Space.x4) {
                ForEach(parts, id: \.first?.id) { part in
                    if let first = part.first {
                        let surah = app.index.surah(ofVerse: first.id)
                        if surah.firstVerse == first.id { title(surah) }
                        text(part)
                            .quranText(size: preferences.readingSize)
                            .foregroundStyle(Color(.anisText))
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .backgroundPreferenceValue(Text.LayoutKey.self) { band(on: $0) }
                    }
                }
                Text(page, format: .number)
                    .anisText(.caption)
                    .foregroundStyle(Color(.anisTextMuted))
                    .accessibilityLabel(Text("quran.page \(page)"))
            }
            // Long lines are hard to follow, whatever the size of the letters.
            .frame(maxWidth: max(Room.readable, preferences.readingSize * 24))
            .padding(margins)
            .frame(maxWidth: .infinity)
            .coordinateSpace(.named(Self.space))
        }
        .scrollPosition($position)
        .onScrollGeometryChange(for: CGRect.self) {
            $0.visibleRect
        } action: {
            visible = $1
        }
        .task(id: page) { await load() }
    }

    private func title(_ surah: Surah) -> some View {
        HStack(spacing: Space.x3) {
            Line()
            Text(verbatim: surah.name(in: locale)).anisText(.heading).fixedSize()
            Line()
        }
        .foregroundStyle(Color(.anisAccentText))
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isHeader)
    }

    /// The verses of the page, one part for each surah.
    private var parts: [[Verse]] {
        verses.reduce(into: []) { parts, verse in
            if parts.isEmpty || app.index.surah(ofVerse: verse.id).firstVerse == verse.id {
                parts.append([verse])
            } else {
                parts[parts.count - 1].append(verse)
            }
        }
    }

    private func text(_ part: [Verse]) -> Text {
        part.reduce(Text(verbatim: "")) { whole, verse in
            // Some verses have a space at an end in the source. Between two verses there is only one.
            let letters = Text(verbatim: verse.drawable.trimmingCharacters(in: [" "]))
            return whole + letters.customAttribute(VerseID(id: verse.id)) + Text(verbatim: " ")
        }
    }

    // MARK: The verse being recited, or the one looked for

    private static let space = "page"

    /// Behind the letters, which are never drawn differently.
    private func band(on layouts: Text.LayoutKey.Value) -> some View {
        GeometryReader { geometry in
            let lines = lines(of: recited?.verse ?? marked, on: layouts, geometry)
            Path { path in
                for line in lines {
                    // Two lines of the same verse are close, but do not touch.
                    path.addRoundedRect(
                        in: line.insetBy(dx: -Space.x1, dy: 1),
                        cornerSize: CGSize(width: Radius.control / 2, height: Radius.control / 2))
                }
            }
            .fill(Color(.anisVerseHere))
            .onChange(of: line(in: lines, geometry), initial: true) { _, line in
                if let line { follow(line) }
            }
        }
        // The frames are counted from the left.
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityHidden(true)
    }

    /// Where the letters of a verse are on each of its lines.
    private func lines(of verse: Int?, on layouts: Text.LayoutKey.Value, _ geometry: GeometryProxy) -> [CGRect] {
        guard let verse else { return [] }
        return layouts.flatMap { text in
            let origin = geometry[text.origin]
            return text.layout.compactMap { line -> CGRect? in
                let runs = line.filter { $0[VerseID.self]?.id == verse }.map(\.typographicBounds.rect)
                guard let first = runs.first else { return nil }
                let letters = runs.dropFirst().reduce(first) { $0.union($1) }
                let whole = line.typographicBounds.rect
                return CGRect(x: letters.minX, y: whole.minY, width: letters.width, height: whole.height)
                    .offsetBy(dx: origin.x, dy: origin.y)
            }
        }
    }

    /// The line being recited, on the whole page. Lines are not equally long, so their widths are counted.
    private func line(in lines: [CGRect], _ geometry: GeometryProxy) -> CGRect? {
        guard let recited, let last = lines.last else { return nil }
        var left = recited.part * lines.reduce(0) { $0 + $1.width }
        let line = lines.first { line in
            left -= line.width
            return left < 0
        }
        let page = geometry.frame(in: .named(Self.space))
        return (line ?? last).offsetBy(dx: page.minX, dy: page.minY)
    }

    /// The text rests while the line is well inside the screen. Then the line goes to the upper third.
    private func follow(_ line: CGRect) {
        guard visible.height > 0, line.minY < visible.minY || line.maxY > visible.minY + visible.height * 0.75 else {
            return
        }
        withAnimation(reduceMotion ? nil : .easeInOut(duration: Motion.calm.seconds)) {
            position.scrollTo(y: max(0, line.minY - visible.height / 3))
        }
    }

    private func load() async {
        let range = app.index.verses(startingOnPage: page)
        // A verse that fills the page started on the one before.
        let (start, end) =
            range.isEmpty ? (range.lowerBound - 2, range.lowerBound - 1) : (range.lowerBound - 1, range.upperBound - 1)
        verses = (try? await app.read { try $0.quran.verses(from: start, to: end) }) ?? []
    }
}

/// Says to which verse some letters belong, without changing them.
private struct VerseID: TextAttribute {
    let id: Int
}
