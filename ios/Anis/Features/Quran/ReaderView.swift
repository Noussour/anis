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
    @Environment(\.verticalSizeClass) private var height
    @State private var page: Int?
    @State private var changesSize = false
    @State private var voice = VoiceListener()
    /// All the verses, to follow a recitation from one page to the next.
    @State private var passage: Passage?
    @State private var isRefused = false
    /// Pages side by side.
    @State private var columns = 1
    /// The verse that was looked for, or where the person stopped. It has a band until the page is turned.
    @State private var opened: Int?
    /// The verse that the person touched, to put the ribbon there.
    @State private var chosen: Int?
    @State private var isPrepared = false
    /// The first verse on the screen, for each page.
    @State private var tops: [Int: Int] = [:]
    /// Waits until the person really reads the new page.
    @State private var reading: Task<Void, Never>?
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
                    page: page, marked: chosen ?? (voice.place == nil ? opened : nil),
                    recited: recited.flatMap { $0.page == page && chosen == nil ? $0 : nil }, ribbon: app.readingVerse,
                    margins: margins(geometry, page, columns)
                ) { touched in
                    withAnimation { chosen = chosen == touched ? nil : touched }
                } scroll: {
                    tops[page] = $0
                }
            }
            .onChange(of: columns, initial: true) { self.columns = columns }
        }
        .safeAreaInset(edge: .bottom) {
            // The stack stays without its content. Nothing at all would take the height of the whole screen.
            VStack(spacing: 0) {
                if let chosen {
                    RibbonBar(verse: chosen, isHere: chosen == app.readingVerse) {
                        withAnimation {
                            app.readingVerse = chosen
                            self.chosen = nil
                        }
                    }
                } else if voice.isListening, voice.place == nil {
                    // Until the first words are found, the person must know that any verse works.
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
        .toolbarVisibility(width == .compact || height == .compact ? .hidden : .automatic, for: .tabBar)
        .toolbar {
            ToolbarItem {
                Button {
                    withAnimation { chosen = chosen == nil ? (hasRibbon ? app.readingVerse : first) : nil }
                } label: {
                    IconLabel("reader.ribbon", hasRibbon ? .iconBookmarkOn : .iconBookmark)
                }
            }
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
                    IconLabel("reader.size", .iconTextSize)
                }
                .popover(isPresented: $changesSize) {
                    SizeSlider(
                        title: "reader.size", value: $preferences.readingSize, range: Preferences.readingSizes
                    )
                    .foregroundStyle(Color(.anisText))
                    .frame(minWidth: 280)
                    .padding(Space.x5)
                    .presentationCompactAdaptation(.popover)
                }
            }
        }
        .onAppear {
            guard !isPrepared else { return }
            isPrepared = true
            opened = isMarked ? verse : verse == nil && app.readingVerse > 0 ? app.readingVerse : nil
        }
        .onChange(of: page, initial: true) { old, _ in
            readOn(from: old)
            lookOnAnotherPage()
        }
        .onChange(of: recited?.verse) { _, verse in
            if let verse, let page,
                let next = Ribbon.next(from: app.readingVerse, shown: verses(from: page), first: verse)
            {
                app.readingVerse = next
            }
        }
        .onChange(of: voice.isListening) { UIApplication.shared.isIdleTimerDisabled = voice.isListening }
        .onChange(of: scenePhase) { if scenePhase == .background { voice.stop() } }
        .onDisappear {
            reading?.cancel()
            voice.stop()
            UIApplication.shared.isIdleTimerDisabled = false
        }
        .alert("microphone.refused", isPresented: $isRefused) {
            Button("action.close", role: .cancel) {}
        } message: {
            Text("reader.voiceRefused")
        }
    }

    // MARK: Ribbon

    /// The verses on the screen when its first page is this one.
    private func verses(from page: Int) -> ClosedRange<Int> {
        let first = app.index.firstVerse(ofPage: page) ?? 1
        let end = app.index.verses(startingOnPage: min(page + columns - 1, app.index.pages)).upperBound - 1
        return first...max(first, end)
    }

    private var hasRibbon: Bool { page.map { verses(from: $0).contains(app.readingVerse) } ?? false }

    /// The ribbon goes with someone who reads on from it. Looking at another surah does not move it.
    private func readOn(from old: Int?) {
        reading?.cancel()
        guard let page, old != page else { return }
        let first = verses(from: page).lowerBound
        if app.readingVerse == 0 { app.readingVerse = verse ?? first }
        guard let old else { return }
        withAnimation {
            opened = nil
            chosen = nil
        }
        guard let next = Ribbon.next(from: app.readingVerse, shown: verses(from: old), first: first) else { return }
        reading = Task {
            guard (try? await Task.sleep(for: Ribbon.rest)) != nil else { return }
            withAnimation { app.readingVerse = next }
        }
    }

    // MARK: Voice

    /// Where the voice is.
    private var recited: Recited? {
        guard let passage, let place = voice.place else { return nil }
        // The page turns with the last word, before the band goes to the next verse.
        let next = min(passage.verse(at: place), passage.verses - 1)
        let band = voice.band ?? place..<place + 1
        let verse = min(passage.verse(at: band.lowerBound), passage.verses - 1)
        let start = passage.start(of: verse)
        let letters = band.lowerBound - start..<band.upperBound - start
        return Recited(verse: verse + 1, letters: letters, page: app.index.firstPage(ofVerse: next + 1))
    }

    /// The letters on the screen.
    private func letters(in passage: Passage) -> Range<Int>? {
        guard let page else { return nil }
        let verses = verses(from: page)
        return passage.start(of: verses.lowerBound - 1)..<passage.start(of: verses.upperBound)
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
            let common = app.index.saidBeforeReciting.map { $0 - 1 }
            passage = try? await app.read { quran in
                Passage(
                    verses: try quran.quran.verses(from: 0, to: count).map { Letters.words($0.text) },
                    common: Set(common), isSearched: true)
            }
        }
        if let passage, let letters = letters(in: passage) {
            voice.start(PrayerFollower(passage), from: .somewhere(letters))
        }
    }

    /// The person turned the page, and not the voice.
    private func lookOnAnotherPage() {
        guard voice.isListening, let passage, let page, let letters = letters(in: passage) else { return }
        if let recited, (page..<page + columns).contains(recited.page) { return }
        voice.look(in: letters)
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

    /// The verse that the voice is at, or the first one on the screen.
    private var title: String {
        (recited?.verse ?? page.flatMap { tops[$0] } ?? first).map { app.index.name(ofVerse: $0, in: locale) } ?? ""
    }
}

/// What the person can do with the verse they touched.
private struct RibbonBar: View {
    let verse: Int
    /// The ribbon is at this verse already.
    let isHere: Bool
    let mark: () -> Void

    @Environment(AppModel.self) private var app
    @Environment(\.locale) private var locale

    var body: some View {
        ViewThatFits(in: .horizontal) {
            HStack(spacing: Space.x4) {
                name
                Spacer(minLength: 0)
                action.fixedSize()
            }
            VStack(alignment: .leading, spacing: Space.x3) {
                name
                action
            }
        }
        .padding(.horizontal, Space.x5)
        .padding(.vertical, Space.x3)
        .readable()
        .background(Color(.anisSurface))
    }

    private var name: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(verbatim: app.index.name(ofVerse: verse, in: locale)).anisText(.heading)
            Text("reader.ribbonMoves").anisText(.caption).foregroundStyle(Color(.anisTextMuted))
        }
        .foregroundStyle(Color(.anisText))
        .accessibilityElement(children: .combine)
    }

    @ViewBuilder private var action: some View {
        if isHere {
            IconLabel("reader.ribbonHere", .iconBookmarkOn)
                .anisText(.label)
                .foregroundStyle(Color(.anisAccentText))
                .frame(minHeight: Size.touch + Space.x2)
        } else {
            Button(action: mark) { IconLabel("reader.stoppedHere", .iconBookmark) }.buttonStyle(.accent)
        }
    }
}

/// The verse that the voice is at.
private struct Recited: Equatable {
    let verse: Int
    /// The letters of the verse that are recited.
    let letters: Range<Int>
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
        // The voice turns the page, or opens another one far away.
        .onChange(of: recited) {
            guard let recited, let position, !(position..<position + columns).contains(recited) else { return }
            let isNext = abs(recited - position) <= columns
            withAnimation(isNext && !reduceMotion ? .easeInOut(duration: Motion.calm.seconds) : nil) {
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
    /// The verse where the person stopped, on this page or on another one.
    let ribbon: Int
    let margins: EdgeInsets
    let touch: (Int) -> Void
    /// Called with the first verse on the screen.
    let scroll: (Int) -> Void

    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.locale) private var locale
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var verses: [Verse] = []
    @State private var position = ScrollPosition()
    @State private var visible = CGRect.zero
    /// Where the page comes out from behind the bar at the top.
    @State private var edge: CGFloat = 0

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
                            .overlayPreferenceValue(Text.LayoutKey.self) { ribbon(on: $0) }
                    }
                }
                Text(page, format: .number)
                    .anisText(.caption)
                    .foregroundStyle(Color(.anisTextMuted))
                    .accessibilityLabel(Text("quran.page \(page)"))
                    .accessibilityIdentifier("reader.page.\(page)")
            }
            .onPreferenceChange(TopVerse.self) { if let top = $0 { scroll(top) } }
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
        .onScrollGeometryChange(for: CGFloat.self) {
            $0.visibleRect.minY + $0.contentInsets.top
        } action: {
            edge = $1
        }
        .task(id: page) { await load() }
    }

    private func title(_ surah: Surah) -> some View {
        HStack(spacing: Space.x3) {
            Line()
            Text(verbatim: surah.name(in: locale)).anisText(.heading).lineLimit(1).minimumScaleFactor(0.5)
                .layoutPriority(1)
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
            let letters = Text(quran: shown(verse), size: preferences.readingSize)
            return whole + letters.customAttribute(VerseID(id: verse.id)) + Text(verbatim: " ")
        }
    }

    private func shown(_ verse: Verse) -> String { verse.drawable.trimmingCharacters(in: [" "]) }

    // MARK: The words being recited, or the verse looked for

    private static let space = "page"

    /// Behind the letters, which are never drawn differently.
    private func band(on layouts: Text.LayoutKey.Value) -> some View {
        GeometryReader { geometry in
            let lines = lines(of: recited?.verse ?? marked, letters: recited?.letters, on: layouts, geometry)
            Path { path in
                for line in lines {
                    // Two lines of the same verse are close, but do not touch.
                    path.addRoundedRect(
                        in: line.insetBy(dx: -Space.x1, dy: 1),
                        cornerSize: CGSize(width: Radius.control / 2, height: Radius.control / 2))
                }
            }
            .fill(Color(.anisVerseHere))
            // The page may be drawn before its place on the screen is known.
            .onChange(of: Target(line: line(in: lines, geometry), height: visible.height), initial: true) { _, target in
                if let line = target.line { follow(line) }
            }
        }
        // The frames are counted from the left.
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityHidden(true)
    }

    /// The ribbon hangs in the margin, beside the line where its verse starts. A touch anywhere on a verse chooses it.
    private func ribbon(on layouts: Text.LayoutKey.Value) -> some View {
        GeometryReader { geometry in
            Color.clear
                .contentShape(.rect)
                .onTapGesture { point in
                    if let verse = verse(at: point, on: layouts, geometry) { touch(verse) }
                }
                .preference(key: TopVerse.self, value: top(of: layouts, geometry))
            if let line = lines(of: ribbon, on: layouts, geometry).first {
                Image(.iconBookmarkOn)
                    .resizable()
                    .frame(width: Space.x4, height: Space.x4)
                    .foregroundStyle(Color(.anisAccentText))
                    .position(x: geometry.size.width + margins.leading / 2, y: line.midY)
            }
        }
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityHidden(true)
    }

    private func verse(at point: CGPoint, on layouts: Text.LayoutKey.Value, _ geometry: GeometryProxy) -> Int? {
        for text in layouts {
            let origin = geometry[text.origin]
            for line in text.layout {
                let whole = line.typographicBounds.rect.offsetBy(dx: origin.x, dy: origin.y)
                guard whole.minY <= point.y, point.y < whole.maxY else { continue }
                let run = line.first {
                    let letters = $0.typographicBounds.rect.offsetBy(dx: origin.x, dy: origin.y)
                    return $0[VerseID.self] != nil && letters.minX <= point.x && point.x <= letters.maxX
                }
                return run?[VerseID.self]?.id
            }
        }
        return nil
    }

    /// The verse of the first line that is at least half on the screen.
    private func top(of layouts: Text.LayoutKey.Value, _ geometry: GeometryProxy) -> Int? {
        let start = edge - geometry.frame(in: .named(Self.space)).minY
        for text in layouts {
            let origin = geometry[text.origin]
            for line in text.layout where line.typographicBounds.rect.midY + origin.y >= start {
                if let verse = line.compactMap({ $0[VerseID.self]?.id }).min() { return verse }
            }
        }
        return nil
    }

    /// Where a verse is on each of its lines, or only the words with some letters of it.
    private func lines(
        of verse: Int?, letters: Range<Int>? = nil, on layouts: Text.LayoutKey.Value, _ geometry: GeometryProxy
    ) -> [CGRect] {
        guard let verse else { return [] }
        let words = letters.flatMap { letters in
            verses.first { $0.id == verse }.flatMap { Letters.lit(shown($0), from: 0, band: letters) }
        }
        return layouts.flatMap { text in
            let origin = geometry[text.origin]
            let runs = text.layout.flatMap { $0 }.filter { $0[VerseID.self]?.id == verse }
            let start = runs.flatMap(\.characterIndices).min()
            return text.layout.compactMap { line -> CGRect? in
                let slices = line.filter { $0[VerseID.self]?.id == verse }.flatMap { $0 }
                let places = slices.filter { slice in
                    guard let words, let start else { return letters == nil }
                    return slice.characterIndices.contains { words.contains(start.distance(to: $0)) }
                }.map(\.typographicBounds.rect)
                guard let first = places.first else { return nil }
                let letters = places.dropFirst().reduce(first) { $0.union($1) }
                let whole = line.typographicBounds.rect
                return CGRect(x: letters.minX, y: whole.minY, width: letters.width, height: whole.height)
                    .offsetBy(dx: origin.x, dy: origin.y)
            }
        }
    }

    /// The line being recited, or the first one of the verse looked for, on the whole page.
    private func line(in lines: [CGRect], _ geometry: GeometryProxy) -> CGRect? {
        let page = geometry.frame(in: .named(Self.space))
        return (recited == nil ? lines.first : lines.last)?.offsetBy(dx: page.minX, dy: page.minY)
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

/// The line that must be on the screen, and the height of the screen.
private struct Target: Equatable {
    let line: CGRect?
    let height: CGFloat
}

/// The first verse on the screen, in the first part of the page that has one.
private struct TopVerse: PreferenceKey {
    static let defaultValue: Int? = nil
    static func reduce(value: inout Int?, nextValue: () -> Int?) { value = value ?? nextValue() }
}

/// Says to which verse some letters belong, without changing them.
private struct VerseID: TextAttribute {
    let id: Int
}
