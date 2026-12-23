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

    var body: some View {
        @Bindable var preferences = preferences
        GeometryReader { geometry in
            let columns = columns(geometry)
            Pages(
                start: page ?? app.index.firstPage(ofVerse: max(verse ?? app.readingVerse, 1)), columns: columns,
                shown: $page
            ) { page in
                MushafPage(page: page, marked: isMarked ? verse : nil, margins: margins(geometry, page, columns))
            }
        }
        .background(Color(.anisBackground))
        .navigationTitle(title)
        .navigationBarTitleDisplayMode(.inline)
        .toolbarVisibility(width == .compact ? .hidden : .automatic, for: .tabBar)
        .toolbar {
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
        }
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

/// The pages side by side, turned with a finger or with the arrows of a keyboard.
private struct Pages<Page: View>: View {
    let columns: Int
    /// The page on the screen, the right one of two.
    @Binding var shown: Int?
    @ViewBuilder let content: (Int) -> Page

    @Environment(AppModel.self) private var app
    /// Has a value from the start: a place given once the view is on the screen does not always scroll to it.
    @State private var position: Int?

    init(start: Int, columns: Int, shown: Binding<Int?>, @ViewBuilder content: @escaping (Int) -> Page) {
        self.columns = columns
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
    let margins: EdgeInsets

    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.locale) private var locale
    @State private var verses: [Verse] = []

    var body: some View {
        ScrollView {
            VStack(spacing: Space.x4) {
                ForEach(parts, id: \.first?.id) { part in
                    if let first = part.first {
                        let surah = app.index.surah(ofVerse: first.id)
                        if surah.firstVerse == first.id { title(surah) }
                        Text(text(part))
                            .quranText(size: preferences.readingSize)
                            .foregroundStyle(Color(.anisText))
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }
                }
                Text(page, format: .number)
                    .anisText(.caption)
                    .foregroundStyle(Color(.anisTextMuted))
                    .accessibilityLabel(Text("quran.page \(page)"))
                    .accessibilityIdentifier("reader.page.\(page)")
            }
            // Long lines are hard to follow, whatever the size of the letters.
            .frame(maxWidth: max(Room.readable, preferences.readingSize * 24))
            .padding(margins)
            .frame(maxWidth: .infinity)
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

    private func text(_ part: [Verse]) -> AttributedString {
        part.reduce(into: AttributedString()) { whole, verse in
            var text = AttributedString(verse.drawable)
            if verse.id == marked { text.backgroundColor = Color(.anisSurfaceTint) }
            whole += text + AttributedString(" ")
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
