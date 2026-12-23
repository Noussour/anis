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
    @Environment(\.accessibilityReduceMotion) private var reducesMotion
    @State private var page: Int?
    @State private var changesSize = false

    var body: some View {
        @Bindable var preferences = preferences
        GeometryReader { geometry in
            let columns = columns(geometry)
            ScrollView(.horizontal) {
                LazyHStack(spacing: 0) {
                    ForEach(1...app.index.pages, id: \.self) { page in
                        MushafPage(page: page, marked: isMarked ? verse : nil, margin: margin(geometry))
                            .containerRelativeFrame(.horizontal, count: columns, spacing: 0)
                            .containerRelativeFrame(.vertical)
                    }
                }
                .scrollTargetLayout()
            }
            .scrollTargetBehavior(.paging)
            .scrollPosition(id: $page)
            .scrollIndicators(.hidden)
            .environment(\.layoutDirection, .rightToLeft)
            .background { keys(columns) }
            .onChange(of: columns, initial: true) {
                let place = page ?? app.index.firstPage(ofVerse: max(verse ?? app.readingVerse, 1))
                page = (place - 1) / columns * columns + 1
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

    /// Keeps the words away from the fold.
    private func margin(_ geometry: GeometryProxy) -> CGFloat {
        guard let fold = geometry.fold, fold.height > fold.width else { return Space.x5 }
        return max(Space.x5, fold.width / 2)
    }

    /// The arrows of a keyboard turn the pages. The next page is on the left.
    private func keys(_ columns: Int) -> some View {
        ZStack {
            Button("zone.forward") { turn(columns) }.keyboardShortcut(.leftArrow, modifiers: [])
            Button("zone.back") { turn(-columns) }.keyboardShortcut(.rightArrow, modifiers: [])
        }
        .opacity(0)
        .accessibilityHidden(true)
    }

    private func turn(_ pages: Int) {
        guard let page, (1...app.index.pages).contains(page + pages) else { return }
        withAnimation(reducesMotion ? nil : .easeInOut(duration: Motion.calm.seconds)) { self.page = page + pages }
    }

    /// The first verse of the page on the screen.
    private var first: Int? { page.flatMap(app.index.firstVerse(ofPage:)) }

    private var title: String { first.map { app.index.surah(ofVerse: $0).name(in: locale) } ?? "" }
}

private struct MushafPage: View {
    let page: Int
    let marked: Int?
    let margin: CGFloat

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
            }
            // Long lines are hard to follow, whatever the size of the letters.
            .frame(maxWidth: max(Room.readable, preferences.readingSize * 24))
            .padding(.horizontal, margin)
            .padding(.vertical, Space.x4)
            .frame(maxWidth: .infinity)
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
