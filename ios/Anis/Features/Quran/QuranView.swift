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
    @Environment(\.verticalSizeClass) private var height

    /// The text is beside the list.
    private var isSplit: Bool { width == .regular && height != .compact }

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
            if let place = selection ?? (isSplit ? .bookmark : nil) {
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
        SceneList { isBeside in
            if isBeside {
                VStack(spacing: 0) {
                    SearchField(prompt: "quran.search", text: $text)
                    surahs(isBeside)
                }
            } else {
                surahs(isBeside).searchable(
                    text: $text, placement: .navigationBarDrawer(displayMode: .always), prompt: "quran.search")
            }
        } picture: {
            VStack(spacing: Space.x3) {
                Image(.artMushaf).resizable().scaledToFit().frame(height: 140).starry(150)
                if app.readingVerse > 0 {
                    Text(verbatim: app.index.name(ofVerse: app.readingVerse, in: locale)).skyTitle()
                }
                Button {
                    selection = .bookmark
                } label: {
                    IconLabel(app.readingVerse > 0 ? "home.continue" : "home.read", .iconBookmark)
                }
                .buttonStyle(.accent)
            }
        }
        .navigationTitle("tab.quran")
        .task(id: text) { await search() }
    }

    private func surahs(_ isBeside: Bool) -> some View {
        List(selection: $selection) {
            if text.isEmpty {
                if app.readingVerse > 0, !isBeside { bookmark }
                ForEach(app.index.surahs, content: row)
            } else {
                results
            }
        }
        .listStyle(.plain)
        .anisBackground()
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
                Image(.iconBookmarkOn).foregroundStyle(Color(.anisAccentText)).frame(width: 44)
                VStack(alignment: .leading, spacing: 0) {
                    Text(verbatim: app.index.name(ofVerse: app.readingVerse, in: locale)).anisText(.heading)
                    Text("home.stopped \(app.index.firstPage(ofVerse: app.readingVerse))")
                        .anisText(.caption)
                        .foregroundStyle(Color(.anisTextMuted))
                }
            }
            .foregroundStyle(Color(.anisText))
            .frame(minHeight: 56)
        }
        .accessibilityLabel(Text("home.continue"))
        .accessibilityValue(app.index.name(ofVerse: app.readingVerse, in: locale))
        .plainRowStyle(isSelected: isShown(.bookmark))
    }

    private func row(_ surah: Surah) -> some View {
        NavigationLink(value: Place.surah(surah.number)) {
            SurahRow(surah: surah).accessibilityElement(children: .combine)
        }
        .accessibilityIdentifier("surah.\(surah.number)")
        .plainRowStyle(isSelected: isShown(.surah(surah.number)))
    }

    private func isShown(_ place: Place) -> Bool { isSplit && place == selection }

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
                    Text(quran: verse.drawable, size: 24).quranText(size: 24).foregroundStyle(Color(.anisText))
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
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        if typeSize.isAccessibilitySize {
            // The name has a line of its own.
            VStack(alignment: .leading, spacing: Space.x2) {
                HStack {
                    StarBadge(number: surah.number)
                    Spacer()
                    page
                }
                name.lineLimit(1).minimumScaleFactor(0.5)
            }
        } else {
            HStack(spacing: Space.x4) {
                StarBadge(number: surah.number)
                name
                Spacer(minLength: 0)
                page
            }
        }
    }

    private var name: some View {
        Text(verbatim: surah.name(in: locale)).anisText(.heading).foregroundStyle(Color(.anisText))
    }

    private var page: some View {
        Text(surah.page, format: .number)
            .anisText(.label)
            .foregroundStyle(Color(.anisTextMuted))
            .accessibilityLabel(Text("quran.page \(surah.page)"))
    }
}
