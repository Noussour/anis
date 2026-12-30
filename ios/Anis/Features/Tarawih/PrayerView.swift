import AnisCore
import SwiftUI

/// The prayer itself. No sound, no vibration, nothing bright (FR-051, FR-056).
struct PrayerView: View {
    let draft: PrayerDraft
    let finish: () -> Void

    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.locale) private var locale
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var content: Content?
    @State private var move: PrayerMove?
    @State private var voice = VoiceListener()

    private struct Content {
        let night: Night
        let verses: [Verse]
        let passage: Passage
        let text: PrayerText
        let pages: [PrayerText.Page]
        let surahs: [Int: String]
        /// Where the voice looks for the person when they are not in the passage. Nil when only the passage is expected.
        let whole: Passage?
        /// Where each part starts in the whole Quran, in letters.
        let starts: [Int]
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
                .accessibilityIdentifier("tarawih.finish")
                Spacer()
                if let move { place(move) }
            }
            .foregroundStyle(Color(.anisPrayerDim))
            .padding(.horizontal, Space.x4)
            // Nobody knows how long a rak'a will be when its verses were not chosen.
            if !(content?.night ?? night).isAnywhere {
                ProgressLine(value: move?.progress ?? 0)
                    .accessibilityLabel(draft.kind == .tarawih ? "rakaa.progress" : "reading.progress")
                    .accessibilityIdentifier("tarawih.progress")
                    .padding(.horizontal, Space.x5)
                    .padding(.bottom, Space.x4)
            }
            if let content {
                PrayerTextView(
                    text: content.text, pages: content.pages, passage: content.passage, verses: content.verses,
                    surahs: content.surahs, size: preferences.tarawihSize, advance: advance,
                    speed: preferences.speed, startRow: current.row, startRakaat: current.rakaat,
                    isActive: scenePhase == .active, heard: isInPassage ? voice.place : nil,
                    band: isInPassage ? voice.band : nil, onMove: remember,
                    onTurn: voice.move
                )
                .id(content.night)
                .transition(.opacity)
                // A tap beside the notch counts too.
                .ignoresSafeArea(edges: [.horizontal, .bottom])
            } else {
                Spacer()
            }
        }
        .background(Color(.anisPrayerBackground))
        // Only here: `preferredColorScheme` would keep the next screens and the clock dark after the prayer.
        .environment(\.colorScheme, .dark)
        .statusBarHidden()
        .persistentSystemOverlays(.hidden)
        .task(id: night) { await load() }
        .onChange(of: isInPassage) { if !isInPassage { showOtherVerses() } }
        .onChange(of: scenePhase, initial: true) {
            UIApplication.shared.isIdleTimerDisabled = scenePhase == .active
            listen()
        }
        .onDisappear {
            UIApplication.shared.isIdleTimerDisabled = false
            voice.stop()
        }
    }

    /// The surah and the page of the mushaf, and the rak'a of a prayer. An ordinary reading has none. No number of a verse
    /// here: it would change every few seconds under the eyes of someone who prays, and the text has it.
    private func place(_ move: PrayerMove) -> some View {
        let page = move.page
        return HStack(spacing: Space.x4) {
            if let surah = surah(at: move) {
                Text(verbatim: surah.name(in: locale)).lineLimit(1).accessibilityIdentifier("tarawih.surah")
            }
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
                .accessibilityIdentifier("tarawih.rakaa.\(page.rakaa)")
            }
        }
        .anisText(.label)
    }

    /// Nil until the voice finds the person, who may recite from any place.
    private func surah(at move: PrayerMove) -> Surah? {
        guard let content, move.hasMoved || advance != .voice || !content.night.isAnywhere else { return nil }
        let row = content.text.rows.prefix(move.row + 1).last { !$0.isMark }
        guard case .verse(let id, _) = row else { return nil }
        return app.index.surah(ofVerse: id)
    }

    /// An everyday prayer always follows the voice.
    private var advance: Preferences.Advance {
        draft.isEveryday ? .voice : night.isAnywhere ? preferences.placeAdvance : preferences.advance
    }

    /// The prayer as it is now. The person may have left the proposed verses.
    private var current: PrayerDraft { app.draft ?? draft }
    private var night: Night { current.night }

    /// Whether the voice speaks of the text on the screen.
    private var isInPassage: Bool { !voice.hasLeft || content?.night.isAnywhere == true }

    /// The person recites another surah than the proposed one, so the text goes there.
    private func showOtherVerses() {
        guard let place = voice.place, let whole = content?.whole else { return }
        var moved = current
        moved.leave(at: min(whole.verse(at: place), whole.verses - 1) + 1, of: whole.verses)
        app.save(moved)
    }

    private func load() async {
        let (night, index) = (night, app.index)
        let isFollowed = draft.isEveryday && !night.isAnywhere
        // Al-Fatiha is recited before the verses of each rak'a. It never takes the text away from them.
        let common = Set(index.saidInPrayer.map { $0 - 1 })
        guard
            let loaded = try? await app.read({ library in
                let verses = try night.parts.flatMap {
                    try library.quran.verses(from: $0.lowerBound, to: $0.upperBound)
                }
                // Any other surah can be recited instead of the proposed one.
                let all =
                    isFollowed ? try library.quran.verses(from: 0, to: index.verses).map { Letters.words($0.text) } : []
                let text = PrayerText(night: night)
                let passage = Passage(
                    verses: verses.map { Letters.words($0.text) }, common: night.isAnywhere ? common : [],
                    isSearched: night.isAnywhere, opening: Array(all.prefix(index.surahs[0].end).joined()),
                    parts: text.night.parts.indices.map(text.verses(in:)))
                return (verses, passage, all.isEmpty ? nil : Passage(verses: all, common: common, isSearched: true))
            })
        else { return }
        let (verses, passage, whole) = loaded
        let text = PrayerText(night: night)
        let surahs = verses.reduce(into: [Int: String]()) { names, verse in
            let surah = index.surah(ofVerse: verse.id)
            if surah.firstVerse == verse.id { names[verse.id] = surah.nameArabic }
        }
        withAnimation(reduceMotion || content == nil ? nil : .easeInOut(duration: Motion.calm.seconds)) {
            content = Content(
                night: night, verses: verses, passage: passage, text: text, pages: text.pages(in: index),
                surahs: surahs,
                whole: whole, starts: whole.map { whole in night.parts.map { whole.start(of: $0.lowerBound) } } ?? [])
        }
        listen()
    }

    /// Without a working microphone, only the taps turn the pages.
    private func listen() {
        guard advance == .voice, let content, scenePhase == .active else {
            voice.stop()
            return
        }
        let row = min(current.row, content.text.rows.count - 1)
        let verse = content.text.rows[..<row].count { !$0.isMark }
        voice.start(
            PrayerFollower(content.passage, whole: content.whole, starts: content.starts),
            from: .at(content.passage.start(of: min(verse, content.passage.verses - 1))))
    }

    /// Closing the app loses at most the current rak'a (QR-007).
    private func remember(_ move: PrayerMove) {
        // The last word of a text that is being replaced.
        guard content?.night == night else { return }
        self.move = move
        var moved = current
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
