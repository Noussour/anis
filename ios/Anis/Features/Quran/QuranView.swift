import AnisCore
import SwiftUI

/// The surahs. One field finds a surah, a verse such as 2:255, a page or a word.
struct QuranView: View {
    private nonisolated static let limit = 100

    @Environment(AppModel.self) private var app
    @Environment(\.locale) private var locale
    @State private var text = ""
    @State private var found: [Verse] = []
    @State private var selection: Place?
    @Environment(\.horizontalSizeClass) private var width

    private enum Place: Hashable {
        /// Where the person stopped reading.
        case bookmark
        case surah(Int)
        case page(Int)
        case verse(Int)
    }

    /// Side by side in a wide window, one after the other in a narrow one.
    var body: some View {
        ListAndDetail {
            list
        } detail: {
            // Next to the list, the last place read is always open.
            if let place = selection ?? (width == .regular ? .bookmark : nil) {
                reader(place).id(place)
            } else {
                Color(.anisBackground).ignoresSafeArea()
            }
        }
    }

    @ViewBuilder private func reader(_ place: Place) -> some View {
        switch place {
        case .bookmark: ReaderView()
        case .surah(let number): ReaderView(verse: app.index.surahs[number - 1].firstVerse)
        case .page(let page): ReaderView(verse: app.index.firstVerse(ofPage: page))
        case .verse(let verse): ReaderView(verse: verse, isMarked: true)
        }
    }

    private var list: some View {
        List(selection: $selection) {
            if text.isEmpty {
                if app.readingVerse > 0 { bookmark }
                ForEach(app.index.surahs, content: row)
            } else {
                results
            }
        }
        .listStyle(.plain)
        .environment(\.defaultMinListRowHeight, Size.touch)
        .anisBackground()
        .searchable(text: $text, placement: .navigationBarDrawer(displayMode: .always), prompt: "quran.search")
        .navigationTitle("tab.quran")
        .toolbarTitleDisplayMode(.inlineLarge)
        .task(id: text) { await search() }
        .overlay {
            if !text.isEmpty, found.isEmpty, app.index.surahs(matching: text).isEmpty, app.index.verse(at: text) == nil,
                page == nil
            {
                ContentUnavailableView { IconLabel("search.nothing", .iconSearch) }
                    .accessibilityIdentifier("search.nothing")
            }
        }
    }

    private var bookmark: some View {
        NavigationLink(value: Place.bookmark) {
            HStack(spacing: Space.x4) {
                Image(.iconBookmark)
                Text("quran.continue \(app.index.name(ofVerse: app.readingVerse, in: locale))").anisText(.label)
            }
            .foregroundStyle(Color(.anisPrimary))
        }
        .navigationLinkIndicatorVisibility(.hidden)
        .plainRowStyle(isSelected: isShown(.bookmark))
    }

    private func row(_ surah: Surah) -> some View {
        NavigationLink(value: Place.surah(surah.number)) { SurahRow(surah: surah) }
            .accessibilityIdentifier("surah.\(surah.number)")
            .navigationLinkIndicatorVisibility(.hidden)
            .plainRowStyle(isSelected: isShown(.surah(surah.number)))
    }

    private func isShown(_ place: Place) -> Bool { width == .regular && place == selection }

    private var page: Int? { text.wholeNumber.flatMap { (1...app.index.pages).contains($0) ? $0 : nil } }

    @ViewBuilder private var results: some View {
        if let page, app.index.firstVerse(ofPage: page) != nil {
            NavigationLink(value: Place.page(page)) {
                Label {
                    Text("quran.page \(page)").anisText(.heading)
                } icon: {
                    Image(.iconQuran)
                }
                .foregroundStyle(Color(.anisText))
            }
            .accessibilityIdentifier("page.\(page)")
            .plainRowStyle(isSelected: isShown(.page(page)))
        }
        if let verse = app.index.verse(at: text) {
            NavigationLink(value: Place.verse(verse)) {
                Label {
                    Text(verbatim: app.index.name(ofVerse: verse, in: locale)).anisText(.heading)
                } icon: {
                    Image(.iconBookmark)
                }
                .foregroundStyle(Color(.anisText))
            }
            .accessibilityIdentifier("verse.\(verse)")
            .plainRowStyle(isSelected: isShown(.verse(verse)))
        }
        ForEach(app.index.surahs(matching: text), content: row)
        ForEach(found) { verse in
            NavigationLink(value: Place.verse(verse.id)) {
                VStack(alignment: .leading, spacing: Space.x1) {
                    Text(verbatim: verse.drawable).quranText(size: 24).foregroundStyle(Color(.anisText))
                        .frame(maxWidth: .infinity, alignment: .leading)
                    Text(verbatim: app.index.name(ofVerse: verse.id, in: locale))
                        .anisText(.caption)
                        .foregroundStyle(Color(.anisTextMuted))
                }
            }
            .accessibilityIdentifier("verse.\(verse.id)")
            .plainRowStyle(isSelected: isShown(.verse(verse.id)))
        }
    }

    private func search() async {
        let text = text
        guard !text.isEmpty else {
            found = []
            return
        }
        // Not at every letter.
        guard (try? await Task.sleep(for: .milliseconds(250))) != nil else { return }
        let verses = (try? await app.read { try $0.quran.search(text, limit: Self.limit) }) ?? []
        if !Task.isCancelled { found = verses }
    }
}

private struct SurahRow: View {
    let surah: Surah

    @Environment(\.locale) private var locale
    @ScaledMetric(relativeTo: .callout) private var number: CGFloat = 28
    @ScaledMetric(relativeTo: .footnote) private var page: CGFloat = 48

    var body: some View {
        HStack(spacing: Space.x3) {
            Text(surah.number, format: .number)
                .anisText(.label)
                .foregroundStyle(Color(.anisPrimary))
                .frame(minWidth: number, alignment: .leading)
            ViewThatFits(in: .horizontal) {
                HStack(spacing: Space.x3) {
                    name
                    Spacer(minLength: 0)
                    verses
                    start.frame(minWidth: page, alignment: .leading)
                }
                VStack(alignment: .leading, spacing: 0) {
                    name
                    verses
                    start
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
        .accessibilityElement(children: .combine)
    }

    private var name: some View {
        Text(verbatim: surah.name(in: locale)).anisText(.label).foregroundStyle(Color(.anisText))
    }

    private var verses: some View {
        Text("quran.verses \(surah.verses)").anisText(.caption).foregroundStyle(Color(.anisTextMuted))
    }

    private var start: some View {
        Text("page.short \(surah.page)")
            .anisText(.caption)
            .foregroundStyle(Color(.anisTextMuted))
            .accessibilityLabel(Text("quran.page \(surah.page)"))
    }
}
