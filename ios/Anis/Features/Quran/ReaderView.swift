import AnisCore
import SwiftUI

/// The mushaf, one page at a time. Pages always turn from right to left, like the paper one.
struct ReaderView: View {
    /// Where to open. Nil means the last place read.
    var verse: Int?
    /// Shows which verse was looked for.
    var isMarked = false

    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.locale) private var locale
    @State private var page: Int?
    @State private var changesSize = false

    var body: some View {
        @Bindable var preferences = preferences
        ScrollView(.horizontal) {
            LazyHStack(spacing: 0) {
                ForEach(1...app.index.pages, id: \.self) { page in
                    MushafPage(page: page, marked: isMarked ? verse : nil)
                        .containerRelativeFrame([.horizontal, .vertical])
                }
            }
            .scrollTargetLayout()
        }
        .scrollTargetBehavior(.paging)
        .scrollPosition(id: $page)
        .scrollIndicators(.hidden)
        .environment(\.layoutDirection, .rightToLeft)
        .background(Color(.anisBackground))
        .navigationTitle(title)
        .navigationBarTitleDisplayMode(.inline)
        .toolbarVisibility(.hidden, for: .tabBar)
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
        .onAppear {
            if page == nil { page = app.index.firstPage(ofVerse: max(verse ?? app.readingVerse, 1)) }
        }
        .onChange(of: page) {
            if let first { app.readingVerse = first }
        }
    }

    /// The first verse of the page on the screen.
    private var first: Int? { page.flatMap(app.index.firstVerse(ofPage:)) }

    private var title: String { first.map { app.index.surah(ofVerse: $0).name(in: locale) } ?? "" }
}

private struct MushafPage: View {
    let page: Int
    let marked: Int?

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
            .padding(.horizontal, Space.x5)
            .padding(.vertical, Space.x4)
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
