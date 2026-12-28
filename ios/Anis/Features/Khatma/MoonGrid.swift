import AnisCore
import SwiftUI

/// The nights or days of a khatma as moons. The phase is the date. Gold and a tick mean recited, a gold ring means now.
/// A longer plan is shown one month at a time, so what was chosen stays close to its moon.
struct MoonGrid: View {
    let khatma: Khatma
    let nights: [Schedule.Entry]
    @Binding var selection: Int

    private static let month = 30
    /// Nil until an arrow is used: then the month of what is selected.
    @State private var month: Int?
    @Environment(\.locale) private var locale
    /// Seven fit on a phone of the usual size, so what is under them is seen without scrolling.
    @ScaledMetric(relativeTo: .footnote) private var width: CGFloat = 48
    /// The largest number still fits under its moon.
    private static let widest: CGFloat = 80

    @Environment(\.pane) private var pane
    @State private var room: CGFloat = 0

    /// A week in a row beside the night, and three rows of ten above it in a wide window. The moons grow with their
    /// column, so a month fills the sky of an iPad too.
    private var columns: Int {
        let fitting = max(1, Int((room + Space.x1) / (min(width, Self.widest) + Space.x1)))
        if pane.isShort { return fitting }
        return min(fitting, pane.isBeside || (pane.height ?? 0) >= 1000 ? 7 : 10)
    }

    private var shown: Int { month ?? (selection - 1) / Self.month }

    var body: some View {
        VStack(spacing: Space.x3) {
            if nights.count > Self.month { months }
            moons
        }
        .onChange(of: nights.count) { month = nil }
        .onChange(of: selection) { month = nil }
    }

    private var months: some View {
        let first = shown * Self.month + 1
        let last = min(first + Self.month - 1, nights.count)
        return HStack {
            arrow("days.before", to: shown - 1).rotationEffect(.degrees(180)).disabled(first == 1)
            Text("days.shown \((first...last).text(in: locale))")
                .anisText(.label)
                .foregroundStyle(Color(.anisOnSky))
                .frame(maxWidth: .infinity)
            arrow("days.after", to: shown + 1).disabled(last == nights.count)
        }
    }

    private func arrow(_ title: LocalizedStringKey, to month: Int) -> some View {
        Button {
            self.month = month
        } label: {
            Image(.iconChevron).frame(width: Size.touch, height: Size.touch).contentShape(.rect)
        }
        .foregroundStyle(Color(.anisOnSky))
        .accessibilityLabel(Text(title))
    }

    private var moons: some View {
        LazyVGrid(
            columns: Array(repeating: GridItem(.flexible(), spacing: Space.x1), count: columns), spacing: 0
        ) {
            ForEach(nights.dropFirst(shown * Self.month).prefix(Self.month)) { entry in
                Button {
                    selection = entry.night
                } label: {
                    MoonCell(
                        kind: khatma.draft.kind, night: entry.night, state: entry.state,
                        phase: Moon(evening: khatma.day(ofNight: entry.night)).phase,
                        isSelected: entry.night == selection,
                        room: room / CGFloat(columns) - Space.x1)
                }
                .buttonStyle(.plain)
            }
        }
        .onGeometryChange(for: CGFloat.self) {
            $0.size.width
        } action: {
            room = $0
        }
    }
}

private struct MoonCell: View {
    let kind: KhatmaKind
    let night: Int
    let state: Schedule.State
    let phase: Double
    let isSelected: Bool
    /// The width of its column.
    let room: CGFloat

    @ScaledMetric(relativeTo: .footnote) private var smallest: CGFloat = 34
    @ScaledMetric(relativeTo: .footnote) private var largest: CGFloat = 80

    private var side: CGFloat { max(min(smallest, room - 10), min(room - 18, largest)) }

    var body: some View {
        VStack(spacing: 2) {
            moon
                .frame(width: side, height: side)
                .padding(5)
                .overlay {
                    if state == .next { Circle().strokeBorder(Color(.anisSkyAccent), lineWidth: 2.5) }
                }
                .overlay(alignment: .bottomTrailing) {
                    if state == .recited { tick }
                }
            Text(night, format: .number)
                .anisText(.caption)
                .foregroundStyle(state == .missed || state == .free ? Color(.anisOnSkyMuted) : Color(.anisOnSky))
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, Space.x1)
        .background(isSelected ? Color(.anisSkyShape) : .clear, in: .rect(cornerRadius: Radius.control))
        .contentShape(.rect)
        .accessibilityElement()
        .accessibilityLabel(Text(kind.part(night)))
        .accessibilityValue(Text(kind.name(of: state)))
        .accessibilityAddTraits(isSelected ? [.isButton, .isSelected] : .isButton)
        .accessibilityIdentifier("moon.\(night).\(state.rawValue)")
    }

    @ViewBuilder private var moon: some View {
        switch state {
        case .recited: MoonView(phase: phase, light: Color(.anisSkyAccent))
        case .next, .later: MoonView(phase: phase)
        case .missed, .free:
            Circle().strokeBorder(Color(.anisOnSkyMuted), style: StrokeStyle(lineWidth: 1.5, dash: [3, 4]))
        }
    }

    private var tick: some View {
        Image(.iconCheck)
            .resizable()
            .foregroundStyle(Color(.anisOnSkyAccent))
            .frame(width: 11, height: 11)
            .padding(2.5)
            .background(Color(.anisSkyAccent), in: .circle)
            .overlay(Circle().strokeBorder(Color(.anisSky), lineWidth: 1.5).padding(-1.5))
    }
}

/// The rak'at of one night as arches. The verse under each arch is where it stops.
struct ArchRow: View {
    let start: Int
    let ends: [Int]

    @Environment(AppModel.self) private var app
    @Environment(\.locale) private var locale
    @ScaledMetric(relativeTo: .footnote) private var width: CGFloat = 64
    @ScaledMetric(relativeTo: .footnote) private var arch: CGFloat = 40

    var body: some View {
        LazyVGrid(columns: [GridItem(.adaptive(minimum: width), spacing: Space.x2, alignment: .top)], spacing: Space.x4)
        {
            ForEach(Array(ends.enumerated()), id: \.offset) { index, end in
                VStack(spacing: Space.x1) {
                    Text(index + 1, format: .number)
                        .anisText(.label)
                        .foregroundStyle(Color(.anisText))
                        .dynamicTypeSize(...DynamicTypeSize.accessibility1)
                        .padding(.top, Space.x3)
                        .frame(width: min(arch, 60), height: min(arch, 60) * 1.25)
                        .background(Color(.anisSurfaceTint), in: Arch())
                    Text(stop(index, end))
                        .anisText(.caption)
                        .foregroundStyle(Color(.anisTextMuted))
                        .multilineTextAlignment(.center)
                }
                .accessibilityElement()
                .accessibilityLabel(Text("rakaa.stop \(index + 1) \(app.index.name(ofVerse: max(end, 1), in: locale))"))
            }
        }
    }

    /// The surah is written only when it changes.
    private func stop(_ index: Int, _ end: Int) -> String {
        guard end > 0 else { return "" }
        let before = index == 0 ? start + 1 : max(ends[index - 1], 1)
        let sameSurah = index > 0 && app.index.surah(ofVerse: before) == app.index.surah(ofVerse: end)
        return sameSurah
            ? app.index.number(ofVerse: end).formatted(.number.locale(locale))
            : app.index.name(ofVerse: end, in: locale)
    }
}
