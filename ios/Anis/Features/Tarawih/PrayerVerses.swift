import AnisCore
import SwiftUI

/// The prayer of this time of the day, and the verses of its first two rak'at (FR-058). They are proposed, and the person
/// may change everything.
struct PrayerVerses: View {
    @Binding var rakaat: [Range<Int>]

    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.locale) private var locale
    /// Nil for a voluntary prayer.
    @State private var prayer: Prayer?
    @State private var memory: [Int: Recall] = [:]
    /// Surahs that were already proposed for this prayer.
    @State private var shown: [Int] = []
    @State private var edited: Edited?

    /// The number of a rak'a, from 0.
    private struct Edited: Identifiable {
        let id: Int
    }

    var body: some View {
        VStack(spacing: 0) {
            prayers
            if prayer == .dhuhr || prayer == .asr { note("pray.quiet", .iconTap) }
            ForEach(Array(rakaat.enumerated()), id: \.offset) { index, verses in
                row(index, verses)
                Line()
            }
            ViewThatFits(in: .horizontal) {
                HStack(spacing: Space.x3) { buttons }
                VStack(spacing: Space.x3) { buttons }
            }
            .padding(.top, Space.x3)
        }
        .anisText(.body)
        .task {
            prayer = app.clock(preferences).current(at: .now)
            await load()
        }
        .sheet(item: $edited) { edited in
            VersesSheet(rakaa: edited.id + 1, verses: rakaat[edited.id]) { rakaat[edited.id] = $0 }
        }
    }

    /// The clock already knows the prayer. The person can say another one, for example a missed one.
    private var prayers: some View {
        Menu {
            Picker("pray.which", selection: $prayer) {
                ForEach(Prayer.allCases.filter { $0 != .sunrise }, id: \.self) { prayer in
                    Label {
                        Text(prayer.name)
                    } icon: {
                        Image(prayer.icon)
                    }.tag(Prayer?.some(prayer))
                }
                Label {
                    Text("pray.voluntary")
                } icon: {
                    Image(.iconMoon)
                }.tag(Prayer?.none)
            }
        } label: {
            HStack(spacing: Space.x3) {
                Image(prayer?.icon ?? .iconMoon).foregroundStyle(Color(.anisAccentText))
                Text(prayer?.name ?? "pray.voluntary").anisText(.title)
                Image(.iconExpand).foregroundStyle(Color(.anisTextMuted))
                Spacer(minLength: 0)
            }
            .foregroundStyle(Color(.anisText))
            .frame(minHeight: 52)
            .contentShape(.rect)
        }
        .accessibilityLabel(Text("pray.which"))
        .accessibilityValue(Text(prayer?.name ?? "pray.voluntary"))
    }

    private func row(_ index: Int, _ verses: Range<Int>) -> some View {
        Button {
            edited = Edited(id: index)
        } label: {
            HStack(spacing: Space.x4) {
                Text(index + 1, format: .number)
                    .anisText(.label)
                    .foregroundStyle(Color(.anisOnPrimary))
                    .padding(.top, Space.x1)
                    .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
                    .frame(width: 32, height: 40)
                    .background(Color(.anisPrimary), in: Arch())
                    .accessibilityLabel(Text("rakaa.number \(index + 1)"))
                VStack(alignment: .leading, spacing: 0) {
                    if let surah = app.index.surah(filling: verses) {
                        Text(verbatim: surah.name(in: locale)).anisText(.heading)
                        Text(memory[surah.number]?.isKnown == true ? "pray.review" : "pray.learn")
                            .anisText(.caption)
                            .foregroundStyle(Color(.anisTextMuted))
                    } else {
                        Text(verbatim: app.index.range(.chosen([verses], of: app.index.verses), in: locale))
                    }
                }
                Spacer(minLength: 0)
                Image(.iconEdit).foregroundStyle(Color(.anisTextMuted))
            }
            .frame(minHeight: 64)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
    }

    private func note(_ text: LocalizedStringKey, _ icon: ImageResource) -> some View {
        IconLabel(text, icon)
            .anisText(.caption)
            .foregroundStyle(Color(.anisTextMuted))
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.vertical, Space.x3)
    }

    @ViewBuilder private var buttons: some View {
        Button {
            propose()
        } label: {
            IconLabel("pray.others", .iconShuffle).frame(maxWidth: .infinity)
        }
        .buttonStyle(.quiet)
        NavigationLink {
            KnownSurahs(memory: memory) {
                memory = $0
                shown = []
                propose()
            }
        } label: {
            IconLabel("home.known", .iconHeart).frame(maxWidth: .infinity)
        }
        .buttonStyle(.quiet)
        .accessibilityLabel(Text("pray.known"))
    }

    private func load() async {
        let user = app.account?.id
        memory = (try? await app.read { try $0.recalls.all(of: user) }) ?? [:]
        // Coming back from the list, or from the other mode, keeps what the person chose.
        if rakaat.isEmpty { propose() }
    }

    private func propose() {
        let surahs = Recalls.suggest(memory, now: Int(Date.now.timeIntervalSince1970), shown: shown)
        shown = shown.filter { !surahs.contains($0) } + surahs
        rakaat = surahs.map { app.index.surahs[$0 - 1].range }
    }
}

/// The person marks what they know by heart, from the short surahs at the end of the mushaf.
struct KnownSurahs: View {
    @State var memory: [Int: Recall]
    let change: ([Int: Recall]) -> Void

    @Environment(AppModel.self) private var app
    @Environment(\.locale) private var locale
    @State private var failed = false

    var body: some View {
        SceneList { _ in
            list
        } picture: {
            Image(.artMushaf).resizable().scaledToFit().frame(height: 170).starry(180)
        }
        .navigationTitle("pray.known")
        .navigationBarTitleDisplayMode(.inline)
        .sensoryFeedback(.selection, trigger: memory)
        .failureAlert($failed)
    }

    private var list: some View {
        List {
            Text("pray.known.why")
                .anisText(.caption)
                .foregroundStyle(Color(.anisTextMuted))
                .plainRowStyle()
            ForEach(app.index.surahs.dropFirst().reversed()) { surah in
                let isKnown = memory[surah.number]?.isKnown == true
                Button {
                    Task { await set(surah.number, isKnown: !isKnown) }
                } label: {
                    HStack(spacing: Space.x4) {
                        Image(.iconCheck)
                            .opacity(isKnown ? 1 : 0)
                            .foregroundStyle(Color(.anisOnPrimary))
                            .padding(Space.x1)
                            .background { if isKnown { Circle().fill(Color(.anisPrimary)) } }
                            .overlay { Circle().strokeBorder(Color(.anisOutlineStrong), lineWidth: isKnown ? 0 : 2) }
                        Text(verbatim: surah.name(in: locale)).anisText(.body)
                        Spacer(minLength: 0)
                    }
                    .foregroundStyle(Color(.anisText))
                    .contentShape(.rect)
                }
                .accessibilityAddTraits(isKnown ? .isSelected : [])
                .plainRowStyle(isSelected: isKnown)
            }
        }
        .listStyle(.plain)
        .anisBackground()
    }

    private func set(_ surah: Int, isKnown: Bool) async {
        let user = app.account?.id
        do {
            memory = try await app.write { library in
                try library.recalls.set(surah, isKnown: isKnown, of: user)
                return try library.recalls.all(of: user)
            }
            change(memory)
        } catch {
            failed = true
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
