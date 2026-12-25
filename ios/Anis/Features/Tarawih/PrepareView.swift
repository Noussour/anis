import AnisCore
import SwiftUI

/// Everything is chosen here (FR-050): the size for the distance, and how the text moves.
struct PrepareView: View {
    /// A size of 87 is readable from one metre, see docs/design-system.md.
    private static let sizePerMetre = 87.0

    /// Nil for a prayer outside a khatma, with verses that the person chooses here (FR-058).
    let plan: KhatmaPlan?
    let start: (PrayerDraft) -> Void

    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.locale) private var locale
    @Environment(\.dismiss) private var dismiss
    @State private var firstVerse: Verse?
    @State private var isRefused = false
    @State private var explains = false

    var body: some View {
        @Bindable var preferences = preferences
        TwoPanes {
            preview
        } second: {
            VStack(spacing: Space.x6) {
                if plan == nil { ChosenVerses(rakaat: $preferences.chosenRakaat) }
                distance(size: $preferences.tarawihSize)
                HStack(alignment: .top, spacing: Space.x2) {
                    choice(.tap, "advance.tap", .iconTap)
                    choice(.scroll, "advance.scroll", .iconScroll)
                    choice(.voice, "advance.voice", .iconVoice)
                }
                if preferences.advance == .scroll { speed }
                HStack(spacing: Space.x6) {
                    TouchZones(moves: preferences.advance == .scroll)
                    VStack(alignment: .leading, spacing: Space.x5) {
                        if kind == .tarawih { IconLabel("tarawih.silence", .iconSilent) }
                        IconLabel("tarawih.finishHint", .iconClose)
                    }
                    .anisText(.label)
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                // The notice is about prayer.
                if kind == .tarawih { notice }
            }
            .padding(.horizontal, Space.x5)
            .padding(.vertical, Space.x5)
            .readable()
        } footer: {
            Button {
                begin()
            } label: {
                IconLabel("tarawih.start", kind.icon)
            }
            .buttonStyle(.accent)
            .disabled(night == nil)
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
        .task(id: night) { await load() }
        .alert("microphone.refused", isPresented: $isRefused) { Button("action.close", role: .cancel) {} }
        .alert(noticeTitle, isPresented: $explains) {
            Button("action.close", role: .cancel) {}
        } message: {
            Text(plan == nil ? "verses.notice" : "tarawih.notice")
        }
    }

    private var kind: KhatmaKind { plan?.khatma.draft.kind ?? .tarawih }

    /// What will be recited. Nil when there is nothing to start. Only the voice can find verses that were not chosen.
    private var night: Night? {
        guard let plan else {
            let rakaat = preferences.chosenRakaat
            return rakaat.isEmpty && preferences.advance != .voice ? nil : .chosen(rakaat, of: app.index.verses)
        }
        return plan.schedule.next?.verses.flatMap { $0.isEmpty ? nil : $0 }
    }

    private var title: String {
        plan == nil ? String(localized: "verses.title") : night.map { app.index.range($0, in: locale) } ?? ""
    }

    private var noticeTitle: LocalizedStringKey { plan == nil ? "verses.disputed" : "tarawih.voluntary" }

    /// The first words, at the size of the prayer.
    private var preview: some View {
        Preview(text: firstVerse?.drawable ?? "", size: preferences.tarawihSize)
    }

    private func distance(size: Binding<Double>) -> some View {
        let metres = Measurement(value: size.wrappedValue / Self.sizePerMetre, unit: UnitLength.meters)
        // The Arabic word for "two metres" would need another case after "from", so only its letter.
        let isArabic = locale.language.languageCode == .arabic
        let text = metres.formatted(
            .measurement(
                width: isArabic ? .narrow : .abbreviated, usage: .asProvided,
                numberFormatStyle: .number.precision(.fractionLength(1))))
        return VStack(spacing: Space.x2) {
            Label {
                Text("tarawih.distance \(text)")
            } icon: {
                Image(.iconDistance)
            }
            .anisText(.heading)
            .contentTransition(.numericText())
            SizeSlider(title: "tarawih.size", value: size, range: Preferences.tarawihSizes)
                .accessibilityValue(text)
        }
    }

    private var speed: some View {
        HStack(spacing: Space.x4) {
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

    private func choice(_ advance: Preferences.Advance, _ title: LocalizedStringKey, _ icon: ImageResource) -> some View
    {
        Button {
            Task { await choose(advance) }
        } label: {
            TileLabel(title, icon, isSelected: preferences.advance == advance)
        }
        .buttonStyle(.plain)
    }

    /// AC-050-1
    private var notice: some View {
        Button {
            explains = true
        } label: {
            IconLabel(noticeTitle, .iconInfo)
                .anisText(.caption)
                .foregroundStyle(Color(.anisTextMuted))
                .frame(maxWidth: .infinity, minHeight: Size.touch, alignment: .leading)
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
    }

    private func choose(_ advance: Preferences.Advance) async {
        if advance == .voice, !(await VoiceListener.ask()) {
            preferences.advance = .tap
            isRefused = true
        } else {
            preferences.advance = advance
        }
    }

    private func load() async {
        // The permission may have been taken back in the settings of the phone.
        if preferences.advance == .voice, !VoiceListener.isAllowed { preferences.advance = .tap }
        let start = night?.start ?? 0
        firstVerse = try? await app.read { try $0.quran.verses(from: start, to: start + 1).first }
    }

    private func begin() {
        guard let night else { return }
        let khatma = plan.flatMap { $0.khatma.isExample ? nil : $0.khatma.id }
        start(
            PrayerDraft(khatmaID: khatma, nightNumber: plan?.schedule.next?.night ?? 0, night: night, started: .now))
    }
}

/// A piece of the page of the prayer. Beside the choices, it takes the whole height.
private struct Preview: View {
    let text: String
    let size: Double
    @Environment(\.pane) private var pane

    private var height: CGFloat? {
        pane.isBeside || pane.isShort ? pane.height : ((pane.height ?? 0) * 0.3).clamped(to: 210...360)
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
            .clipped()
            .accessibilityElement(children: .combine)
    }
}

/// The screen as two halves: what a tap does on each of them.
private struct TouchZones: View {
    let moves: Bool

    var body: some View {
        VStack(spacing: 0) {
            half(moves ? "zone.stop" : "zone.back", moves ? .iconPause : .iconExpand, isTurned: !moves)
                .foregroundStyle(Color(.anisTextMuted))
            Line()
            half(moves ? "zone.play" : "zone.forward", moves ? .iconPlay : .iconExpand, isTurned: false)
                .foregroundStyle(Color(.anisText))
                .background(Color(.anisSurfaceTint))
        }
        .frame(width: 104, height: 168)
        .clipShape(.rect(cornerRadius: Radius.card))
        .overlay { RoundedRectangle(cornerRadius: Radius.card).strokeBorder(Color(.anisOutlineStrong), lineWidth: 2) }
        .accessibilityElement(children: .combine)
    }

    private func half(_ title: LocalizedStringKey, _ icon: ImageResource, isTurned: Bool) -> some View {
        VStack(spacing: Space.x1) {
            Image(icon).rotationEffect(.degrees(isTurned ? 180 : 0))
            Text(title).anisText(.caption).minimumScaleFactor(0.6).lineLimit(1)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}
