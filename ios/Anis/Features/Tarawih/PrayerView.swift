import AnisCore
import SwiftUI

/// The prayer itself. No sound, no vibration, nothing bright (FR-051, FR-056).
struct PrayerView: View {
    let draft: PrayerDraft
    let finish: () -> Void

    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.scenePhase) private var scenePhase
    @State private var content: Content?
    @State private var move: PrayerMove?
    @State private var voice = VoiceListener()

    private struct Content {
        let verses: [Verse]
        let passage: Passage
        let text: PrayerText
        let pages: [PrayerText.Page]
        let surahs: [Int: String]
    }

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                // An iPhone has no Back button, so one quiet cross closes the prayer.
                Button(action: finish) {
                    Image(.iconClose).frame(width: Size.touch, height: Size.touch).contentShape(.rect)
                }
                .keyboardShortcut(.cancelAction)
                .hoverEffect()
                .accessibilityLabel("tarawih.finish")
                Spacer()
                if let move { place(move.page) }
            }
            .foregroundStyle(Color(.anisPrayerDim))
            .padding(.horizontal, Space.x4)
            // Nobody knows how long a rak'a will be when its verses were not chosen.
            if !draft.night.isAnywhere {
                ProgressLine(value: move?.progress ?? 0)
                    .accessibilityLabel(draft.kind == .tarawih ? "rakaa.progress" : "reading.progress")
                    .padding(.horizontal, Space.x5)
                    .padding(.bottom, Space.x4)
            }
            if let content {
                PrayerTextView(
                    text: content.text, pages: content.pages, passage: content.passage, verses: content.verses,
                    surahs: content.surahs, size: preferences.tarawihSize, advance: advance,
                    speed: preferences.speed, startRow: draft.row, startRakaat: draft.rakaat,
                    isActive: scenePhase == .active, heard: voice.place, onMove: remember, onTurn: voice.move
                )
                // A tap beside the notch counts too.
                .ignoresSafeArea(edges: [.horizontal, .bottom])
            } else {
                Spacer()
            }
        }
        .background(Color(.anisPrayerBackground))
        .preferredColorScheme(.dark)
        .statusBarHidden()
        .persistentSystemOverlays(.hidden)
        .task { await load() }
        .onChange(of: scenePhase, initial: true) {
            UIApplication.shared.isIdleTimerDisabled = scenePhase == .active
            listen()
        }
        .onDisappear {
            UIApplication.shared.isIdleTimerDisabled = false
            voice.stop()
        }
    }

    /// The page of the mushaf, and the rak'a of a prayer. An ordinary reading has none.
    private func place(_ page: PrayerText.Page) -> some View {
        HStack(spacing: Space.x4) {
            if advance == .voice {
                // Bright while the words are found, so that the person knows it before starting.
                Image(.iconVoice)
                    .foregroundStyle(Color(voice.isFollowing ? .anisSkyAccent : .anisPrayerDim))
                    .accessibilityHidden(true)
            }
            Label {
                Text(page.number, format: .number)
            } icon: {
                Image(.iconQuran)
            }
            .accessibilityElement()
            .accessibilityLabel(Text("quran.page \(page.number)"))
            // An everyday prayer has more rak'at than the ones with these verses, and nobody counts them.
            if draft.kind == .tarawih, draft.night.rakaaStarts == nil {
                Label {
                    Text("part.of \(page.rakaa) \(draft.night.rakaaEnds.count)")
                } icon: {
                    Image(.iconArch)
                }
                .accessibilityElement()
                .accessibilityLabel(Text("rakaa.of \(page.rakaa) \(draft.night.rakaaEnds.count)"))
            }
        }
        .anisText(.label)
    }

    /// An everyday prayer always follows the voice.
    private var advance: Preferences.Advance {
        draft.night.rakaaStarts?.isEmpty == false ? .voice : preferences.advance
    }

    private func load() async {
        let night = draft.night
        // Al-Fatiha is recited before the verses of each rak'a. It never takes the text away from them.
        let opening = night.rakaaStarts?.isEmpty == false ? app.index.surahs[0].end : 0
        guard
            let (verses, said) = try? await app.read({ library in
                (
                    try night.parts.flatMap { try library.quran.verses(from: $0.lowerBound, to: $0.upperBound) },
                    try library.quran.verses(from: 0, to: opening)
                )
            })
        else { return }
        let text = PrayerText(night: night)
        let surahs = verses.reduce(into: [Int: String]()) { names, verse in
            let surah = app.index.surah(ofVerse: verse.id)
            if surah.firstVerse == verse.id { names[verse.id] = surah.nameArabic }
        }
        let common = night.isAnywhere ? app.index.saidInPrayer.map { $0 - 1 } : []
        let passage = Passage(
            verses: verses.map { Letters.of($0.text) }, common: Set(common), isSearched: night.isAnywhere,
            opening: said.flatMap { Letters.of($0.text) }, parts: text.night.parts.indices.map(text.verses(in:)))
        content = Content(
            verses: verses, passage: passage, text: text, pages: text.pages(in: app.index), surahs: surahs)
        listen()
    }

    /// Without a working microphone, only the taps turn the pages.
    private func listen() {
        guard advance == .voice, let content, scenePhase == .active else {
            voice.stop()
            return
        }
        let row = min((app.draft ?? draft).row, content.text.rows.count - 1)
        let verse = content.text.rows[..<row].count { !$0.isMark }
        voice.start(content.passage, from: .at(content.passage.start(of: min(verse, content.passage.verses - 1))))
    }

    /// Closing the app loses at most the current rak'a (QR-007).
    private func remember(_ move: PrayerMove) {
        self.move = move
        var moved = app.draft ?? draft
        moved.move(toRow: move.row, rakaat: move.finished, at: .now)
        app.save(moved)
    }
}

/// How far the rak'a is, or the reading of the day. It fills from the right, like a line of the text and like the pages.
private struct ProgressLine: View {
    let value: Double

    var body: some View {
        GeometryReader { line in
            Capsule()
                .fill(Color(.anisPrayerHere))
                .overlay(alignment: .leading) {
                    Capsule().fill(Color(.anisPrayerDim)).frame(width: room(line) * value)
                }
                .clipShape(.capsule)
                .frame(width: room(line))
        }
        .frame(height: Space.x2)
        .environment(\.layoutDirection, .rightToLeft)
        .animation(.easeInOut(duration: Motion.calm.seconds), value: value)
        .accessibilityElement()
        .accessibilityValue(Text(value, format: .percent.precision(.fractionLength(0))))
    }

    /// On a phone folded like a book, the text is only on the right half.
    private func room(_ line: GeometryProxy) -> CGFloat {
        guard let fold = line.fold, fold.minX > 0, fold.maxX < line.size.width else { return line.size.width }
        return line.size.width - fold.maxX
    }
}
