import AnisCore
import SwiftUI

/// Everything is chosen here (FR-050): the verses, the size for the distance, and how the text moves.
struct PrepareView: View {
    /// A size of 87 is readable from one metre, see docs/design-system.md.
    private static let sizePerMetre = 87.0

    /// Nil outside a khatma: a prayer from any place, or with two surahs proposed for it (FR-058).
    let plan: KhatmaPlan?
    let start: (PrayerDraft) -> Void

    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.locale) private var locale
    @Environment(\.dismiss) private var dismiss
    @State private var firstVerse: Verse?
    /// The size when the finger left the slider. The window follows it, so that the slider does not move under the finger.
    @State private var settledSize: Double?
    @State private var isRefused = false
    @State private var explains = false
    /// Outside a khatma: two surahs to learn or to review, instead of any place.
    @State private var isProposed = false
    /// The verses of the first two rak'at.
    @State private var rakaat: [Range<Int>] = []

    var body: some View {
        @Bindable var preferences = preferences
        TwoPanes {
            preview
        } second: {
            VStack(spacing: Space.x3) {
                // Right under the text, because the text shows what it does.
                distance(size: $preferences.tarawihSize)
                if plan == nil {
                    Picker("verses.pray", selection: $isProposed) {
                        Text("pray.mode.place").tag(false)
                        Text("pray.mode.prayer").tag(true)
                    }
                    .pickerStyle(.segmented)
                    if isReading {
                        VersePicker(
                            index: app.index, range: 1...app.index.verses, verse: $preferences.startVerse,
                            opensAtEnd: false)
                    } else {
                        PrayerVerses(rakaat: $rakaat)
                    }
                }
                if !isEveryday {
                    RowOrColumn(alignment: .top, spacing: Space.x2) {
                        choice(.tap, "advance.tap", .iconTap)
                        choice(.scroll, "advance.scroll", .iconScroll)
                        choice(.voice, "advance.voice", .iconVoice)
                    }
                    if advance == .scroll { speed }
                }
                // The notice is about prayer.
                if kind == .tarawih {
                    // Further from the choices than from each other. The notice is as high as a finger, which is
                    // already the space around it.
                    VStack(spacing: 0) {
                        if isReading, advance == .voice { hint("pray.anyVerse").padding(.top, Space.x2) }
                        notice
                        if isEveryday { hint("pray.fatiha") }
                    }
                }
                RowOrColumn(spacing: Space.x6) {
                    TouchZones(moves: !isEveryday && advance == .scroll)
                    VStack(alignment: .leading, spacing: Space.x5) {
                        if kind == .tarawih { IconLabel("tarawih.silence", .iconSilent) }
                        IconLabel("tarawih.finishHint", .iconClose)
                    }
                    .anisText(.label)
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
            }
            .padding(.horizontal, Space.x5)
            .padding(.top, Space.x3)
            .padding(.bottom, Space.x5)
            .motion(Motion.calm, value: [isReading, advance == .scroll])
            .readable()
        } footer: {
            Button {
                Task { await begin() }
            } label: {
                IconLabel("tarawih.start", kind.icon)
            }
            .buttonStyle(.accent)
            .disabled(night == nil)
            .accessibilityIdentifier("tarawih.start")
            .padding(.horizontal, Space.x5)
            .padding(.vertical, Space.x3)
            .background(Color(.anisBackground))
        }
        .foregroundStyle(Color(.anisText))
        .background(Color(.anisBackground))
        .navigationTitle(title)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button {
                    dismiss()
                } label: {
                    IconLabel("action.cancel", .iconClose)
                }
            }
        }
        .task(id: firstShown) { await load() }
        .alert(plan == nil ? "pray.microphoneRefused" : "microphone.refused", isPresented: $isRefused) {
            if plan == nil { Button("tarawih.start") { open() }.accessibilityIdentifier("tarawih.start") }
            Button("action.close", role: .cancel) {}
        } message: {
            if plan != nil { Text("microphone.refusedBody") }
        }
        .alert(noticeTitle, isPresented: $explains) {
            Button("action.close", role: .cancel) {}
        } message: {
            Text(plan == nil ? "verses.notice" : "tarawih.notice")
        }
    }

    private var kind: KhatmaKind { plan?.khatma.draft.kind ?? .tarawih }

    /// An everyday prayer always follows the voice.
    private var isEveryday: Bool { plan == nil && isProposed }

    /// From the verse that the person chooses, until they stop.
    private var isReading: Bool { plan == nil && !isProposed }

    private var advance: Preferences.Advance {
        get { plan == nil ? preferences.placeAdvance : preferences.advance }
        nonmutating set {
            if plan == nil { preferences.placeAdvance = newValue } else { preferences.advance = newValue }
        }
    }

    /// What will be recited. Nil when there is nothing to start.
    private var night: Night? {
        if let plan { return plan.schedule.next?.verses.flatMap { $0.isEmpty ? nil : $0 } }
        // A reading may go on until the end of the Quran, or anywhere else with the voice.
        if isReading { return .chosen([], of: app.index.verses) }
        return rakaat.isEmpty ? nil : .chosen(rakaat, of: app.index.verses)
    }

    /// The verse of the preview.
    private var firstShown: Int { isReading ? preferences.startVerse : (night?.start ?? 0) + 1 }

    private var title: String {
        plan == nil ? String(localized: "verses.pray") : night.map { app.index.range($0, in: locale) } ?? ""
    }

    private var noticeTitle: LocalizedStringKey { plan == nil ? "verses.disputed" : "tarawih.voluntary" }

    /// The first words, at the size of the prayer.
    private var preview: some View {
        Preview(
            text: firstVerse?.drawable ?? "", size: preferences.tarawihSize,
            settledSize: settledSize ?? preferences.tarawihSize
        )
        .accessibilityIdentifier("tarawih.preview")
    }

    private func distance(size: Binding<Double>) -> some View {
        let metres = Measurement(value: size.wrappedValue / Self.sizePerMetre, unit: UnitLength.meters)
        // The Arabic word for "two metres" would need another case after "from", so only its letter.
        let isArabic = locale.language.languageCode == .arabic
        let text = metres.formatted(
            .measurement(
                width: isArabic ? .narrow : .abbreviated, usage: .asProvided,
                numberFormatStyle: .number.precision(.fractionLength(1))))
        return HStack(spacing: Space.x4) {
            Image(.iconDistance).accessibilityHidden(true)
            Slider(value: size.whole, in: Preferences.tarawihSizes) {
                Text("tarawih.size")
            } onEditingChanged: { isMoving in
                withAnimation(.easeInOut(duration: Motion.calm.seconds)) {
                    settledSize = isMoving ? settledSize ?? size.wrappedValue : size.wrappedValue
                }
            }
            .tint(Color(.anisPrimary))
            .accessibilityValue(Text("tarawih.distance \(text)"))
            .accessibilityIdentifier("tarawih.size")
            Text(verbatim: text)
                .anisText(.label)
                .monospacedDigit()
                .contentTransition(.numericText())
                .accessibilityHidden(true)
        }
    }

    private var speed: some View {
        RowOrColumn {
            IconLabel("advance.speed", .iconScroll).anisText(.label)
            Slider(
                value: Binding {
                    Double(preferences.speed)
                } set: {
                    preferences.speed = Int($0)
                },
                in: Double(Pace.speeds.lowerBound)...Double(Pace.speeds.upperBound), step: 1
            ) {
                Text("advance.speed")
            }
            .tint(Color(.anisPrimary))
        }
    }

    private func choice(_ value: Preferences.Advance, _ title: LocalizedStringKey, _ icon: ImageResource) -> some View {
        Button {
            Task { await choose(value) }
        } label: {
            TileLabel(title, icon, isSelected: advance == value)
        }
        .buttonStyle(.plain)
    }

    private func hint(_ text: LocalizedStringKey) -> some View {
        IconLabel(text, .iconInfo)
            .anisText(.caption)
            .foregroundStyle(Color(.anisTextMuted))
            .frame(maxWidth: .infinity, alignment: .leading)
    }

    /// AC-050-1
    private var notice: some View {
        Button {
            explains = true
        } label: {
            IconLabel(noticeTitle, .iconInfo)
                .anisText(.caption)
                .foregroundStyle(Color(.anisTextMuted))
                // On two lines, the text is as high as a finger and would touch the hints around it.
                .padding(.vertical, Space.x2)
                .frame(maxWidth: .infinity, minHeight: Size.touch, alignment: .leading)
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("tarawih.notice")
    }

    private func choose(_ choice: Preferences.Advance) async {
        if plan != nil, choice == .voice, !(await VoiceListener.ask()) {
            advance = .tap
            isRefused = true
        } else {
            advance = choice
        }
    }

    private func load() async {
        // The permission may have been taken back in the settings of the phone. Outside a khatma, the start asks for it.
        if plan != nil, advance == .voice, !VoiceListener.isAllowed { advance = .tap }
        let verse = firstShown
        firstVerse = try? await app.read { try $0.quran.verses(from: verse - 1, to: verse).first }
    }

    /// The microphone is asked for when it is needed. Without it, a tap still turns the pages.
    private func begin() async {
        if plan == nil, isEveryday || advance == .voice, !(await VoiceListener.ask()) {
            isRefused = true
        } else {
            open()
        }
    }

    private func open() {
        guard let night else { return }
        let khatma = plan.flatMap { $0.khatma.isExample ? nil : $0.khatma.id }
        var draft = PrayerDraft(
            khatmaID: khatma, nightNumber: plan?.schedule.next?.night ?? 0, night: night, started: .now)
        if isReading { draft.move(toRow: preferences.startVerse - 1, rakaat: 0, at: .now) }
        start(draft)
    }
}

/// A piece of the page of the prayer. Beside the choices, it takes the whole height.
private struct Preview: View {
    let text: String
    let size: Double
    let settledSize: Double
    @Environment(\.pane) private var pane

    /// The lowest mark of a first line is at 1.76 times the size, measured on every verse.
    private static let line = 1.8

    private var height: CGFloat? {
        pane.isBeside
            ? pane.height.map { max(0, $0 - 2 * Space.x3) }
            : pane.isShort
                ? pane.height : max(settledSize * Self.line, ((pane.height ?? 0) * 0.21).clamped(to: 148...300))
    }

    var body: some View {
        Color(.anisPrayerBackground)
            .frame(height: height)
            .overlay(alignment: .top) {
                GeometryReader { page in
                    let width = page.size.width - 2 * Space.x4
                    Text(AttributedString(.quran(text, size: size, width: width)))
                        .quranText(size: size)
                        .foregroundStyle(Color(.anisPrayerText))
                        .fixedSize(horizontal: false, vertical: true)
                        .frame(width: width, alignment: .leading)
                        .padding(.horizontal, Space.x4)
                        .environment(\.layoutDirection, .rightToLeft)
                }
            }
            .clipShape(.rect(cornerRadius: pane.isBeside ? Radius.card : 0))
            .padding(pane.isBeside ? Space.x3 : 0)
            .accessibilityElement(children: .combine)
    }
}

/// The screen as two halves: what a tap does on each of them.
private struct TouchZones: View {
    let moves: Bool
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        VStack(spacing: 0) {
            half(moves ? "zone.stop" : "zone.back", moves ? .iconPause : .iconExpand, isTurned: !moves)
                .foregroundStyle(Color(.anisTextMuted))
            Line()
            half(moves ? "zone.play" : "zone.forward", moves ? .iconPlay : .iconExpand, isTurned: false)
                .foregroundStyle(Color(.anisText))
                .background(Color(.anisSurfaceTint))
        }
        // Large words need the whole width.
        .frame(width: typeSize.isAccessibilitySize ? nil : 104, height: typeSize.isAccessibilitySize ? nil : 168)
        .clipShape(.rect(cornerRadius: Radius.card))
        .overlay { RoundedRectangle(cornerRadius: Radius.card).strokeBorder(Color(.anisOutlineStrong), lineWidth: 2) }
        .accessibilityElement(children: .combine)
    }

    private func half(_ title: LocalizedStringKey, _ icon: ImageResource, isTurned: Bool) -> some View {
        VStack(spacing: Space.x1) {
            Image(icon).rotationEffect(.degrees(isTurned ? 180 : 0))
            Text(title).anisText(.caption).minimumScaleFactor(0.6).lineLimit(1)
        }
        .padding(.vertical, typeSize.isAccessibilitySize ? Space.x3 : 0)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}
