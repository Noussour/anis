import AnisCore
import SwiftUI

/// The surahs. One field finds a surah, a verse such as 2:255, a page or a word.
struct QuranView: View {
    private nonisolated static let limit = 100

    @Environment(AppModel.self) private var app
    @Environment(\.locale) private var locale
    @State private var text = ""
    @State private var found: [Verse] = []

    var body: some View {
        List {
            if text.isEmpty {
                if app.readingVerse > 0 { bookmark }
                ForEach(app.index.surahs, content: row)
            } else {
                results
            }
        }
        .listStyle(.plain)
        .anisBackground()
        .searchable(text: $text, placement: .navigationBarDrawer(displayMode: .always), prompt: "quran.search")
        .navigationTitle("tab.quran")
        .task(id: text) { await search() }
        .overlay {
            if !text.isEmpty, found.isEmpty, app.index.surahs(matching: text).isEmpty, app.index.verse(at: text) == nil,
                page == nil
            {
                ContentUnavailableView { IconLabel("search.nothing", .iconSearch) }
            }
        }
    }

    private var bookmark: some View {
        NavigationLink {
            ReaderView()
        } label: {
            HStack(spacing: Space.x4) {
                Image(.iconBookmark).foregroundStyle(Color(.anisAccentText)).frame(width: 44)
                Text(verbatim: app.index.name(ofVerse: app.readingVerse, in: locale)).anisText(.heading)
            }
            .foregroundStyle(Color(.anisText))
            .frame(minHeight: 56)
        }
        .accessibilityLabel(Text("home.read"))
        .accessibilityValue(app.index.name(ofVerse: app.readingVerse, in: locale))
        .plainRowStyle()
    }

    private func row(_ surah: Surah) -> some View {
        NavigationLink {
            ReaderView(verse: surah.firstVerse)
        } label: {
            HStack(spacing: Space.x4) {
                StarBadge(number: surah.number)
                Text(verbatim: surah.name(in: locale)).anisText(.heading).foregroundStyle(Color(.anisText))
                Spacer(minLength: 0)
                Text(surah.page, format: .number)
                    .anisText(.label)
                    .foregroundStyle(Color(.anisTextMuted))
                    .accessibilityLabel(Text("quran.page \(surah.page)"))
            }
            .accessibilityElement(children: .combine)
        }
        .plainRowStyle()
    }

    private var page: Int? { text.wholeNumber.flatMap { (1...app.index.pages).contains($0) ? $0 : nil } }

    @ViewBuilder private var results: some View {
        if let page, let verse = app.index.firstVerse(ofPage: page) {
            NavigationLink {
                ReaderView(verse: verse)
            } label: {
                Label {
                    Text("quran.page \(page)").anisText(.heading)
                } icon: {
                    Image(.iconQuran)
                }
                .foregroundStyle(Color(.anisText))
            }
            .plainRowStyle()
        }
        if let verse = app.index.verse(at: text) {
            NavigationLink {
                ReaderView(verse: verse, isMarked: true)
            } label: {
                Label {
                    Text(verbatim: app.index.name(ofVerse: verse, in: locale)).anisText(.heading)
                } icon: {
                    Image(.iconBookmark)
                }
                .foregroundStyle(Color(.anisText))
            }
            .plainRowStyle()
        }
        ForEach(app.index.surahs(matching: text), content: row)
        ForEach(found) { verse in
            NavigationLink {
                ReaderView(verse: verse.id, isMarked: true)
            } label: {
                VStack(alignment: .leading, spacing: Space.x1) {
                    Text(verbatim: verse.drawable).quranText(size: 24).foregroundStyle(Color(.anisText))
                        .frame(maxWidth: .infinity, alignment: .leading)
                    Text(verbatim: app.index.name(ofVerse: verse.id, in: locale))
                        .anisText(.caption)
                        .foregroundStyle(Color(.anisTextMuted))
                }
            }
            .plainRowStyle()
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
