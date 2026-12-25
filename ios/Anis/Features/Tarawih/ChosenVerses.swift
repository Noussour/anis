import AnisCore
import SwiftUI

/// The verses of each rak'a, for a prayer outside a khatma (FR-058). Any verses, in any order.
struct ChosenVerses: View {
    @Binding var rakaat: [Range<Int>]

    @Environment(AppModel.self) private var app
    @Environment(\.locale) private var locale
    @State private var edited: Edited?

    /// The number of a rak'a, from 0. One after the last is a new one.
    private struct Edited: Identifiable {
        let id: Int
    }

    var body: some View {
        VStack(spacing: 0) {
            ForEach(Array(rakaat.enumerated()), id: \.offset) { index, verses in
                row(index, verses)
                Line()
            }
            Button {
                edited = Edited(id: rakaat.count)
            } label: {
                IconLabel(rakaat.isEmpty ? "verses.choose" : "verses.addRakaa", .iconPlus)
                    .frame(maxWidth: .infinity, minHeight: 60, alignment: .leading)
                    .contentShape(.rect)
            }
            if rakaat.isEmpty {
                IconLabel("verses.none", .iconVoice)
                    .anisText(.label)
                    .foregroundStyle(Color(.anisTextMuted))
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
        .buttonStyle(.plain)
        .anisText(.body)
        .sheet(item: $edited) { edited in
            // Short surahs are the last ones, and the first choice of a new rak'a is there.
            let verses = rakaat.indices.contains(edited.id) ? rakaat[edited.id] : nil
            VersesSheet(rakaa: edited.id + 1, verses: verses ?? app.index.surahs[app.index.surahs.count - 1].range) {
                if verses == nil { rakaat.append($0) } else { rakaat[edited.id] = $0 }
            }
        }
    }

    private func row(_ index: Int, _ verses: Range<Int>) -> some View {
        HStack(spacing: Space.x4) {
            Button {
                edited = Edited(id: index)
            } label: {
                HStack(spacing: Space.x4) {
                    Text(index + 1, format: .number)
                        .anisText(.label)
                        .foregroundStyle(Color(.anisOnPrimary))
                        .padding(.top, Space.x1)
                        .frame(width: 32, height: 40)
                        .background(Color(.anisPrimary), in: Arch())
                        .accessibilityLabel(Text("rakaa.number \(index + 1)"))
                    Text(verbatim: app.index.range(.chosen([verses], of: app.index.verses), in: locale))
                    Spacer(minLength: 0)
                }
                .frame(minHeight: 60)
                .contentShape(.rect)
            }
            Button {
                rakaat.remove(at: index)
            } label: {
                Image(.iconClose)
                    .foregroundStyle(Color(.anisTextMuted))
                    .frame(width: Size.touch, height: Size.touch)
                    .contentShape(.rect)
            }
            .accessibilityLabel(Text("verses.remove \(index + 1)"))
        }
    }
}

/// From one verse to another one.
private struct VersesSheet: View {
    let rakaa: Int
    let save: (Range<Int>) -> Void

    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @State private var first: Int
    @State private var last: Int

    init(rakaa: Int, verses: Range<Int>, save: @escaping (Range<Int>) -> Void) {
        self.rakaa = rakaa
        self.save = save
        first = verses.lowerBound + 1
        last = verses.upperBound
    }

    var body: some View {
        NavigationStack {
            AnisForm {
                Section("verses.from") {
                    VersePicker(index: app.index, range: 1...app.index.verses, verse: $first, opensAtEnd: false)
                }
                Section("verses.to") {
                    VersePicker(index: app.index, range: first...app.index.verses, verse: $last)
                }
            }
            .navigationTitle("rakaa.number \(rakaa)")
            .navigationBarTitleDisplayMode(.inline)
            .saveToolbar {
                save(first - 1..<last)
                dismiss()
            }
        }
        .onChange(of: first) { old, new in
            // Another surah, or a start after the end: until the end of the surah.
            let surah = app.index.surah(ofVerse: new)
            if surah != app.index.surah(ofVerse: old) || last < new { last = surah.end }
        }
        .presentationDetents([.large])
    }
}

extension Surah {
    fileprivate var range: Range<Int> { start..<end }
}
