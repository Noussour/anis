import AnisCore
import SwiftUI

/// The nights of a khatma as moons, a week on each line. The phase is the date.
struct MoonGrid: View {
    let khatma: Khatma
    let nights: [Schedule.Entry]
    let open: (Schedule.Entry) -> Void

    @Environment(\.dynamicTypeSize) private var typeSize
    @ScaledMetric(relativeTo: .footnote) private var width: CGFloat = 24

    var body: some View {
        LazyVGrid(columns: columns, spacing: Space.x1) {
            ForEach(nights) { entry in
                Button {
                    open(entry)
                } label: {
                    MoonCell(entry: entry, phase: Moon(evening: khatma.day(ofNight: entry.night)).phase)
                }
                .buttonStyle(.plain)
            }
        }
    }

    /// The largest text sizes need wider columns than a week leaves.
    private var columns: [GridItem] {
        typeSize.isAccessibilitySize
            ? [GridItem(.adaptive(minimum: width), spacing: 0)] : Array(repeating: GridItem(spacing: 0), count: 7)
    }
}

private struct MoonCell: View {
    let entry: Schedule.Entry
    let phase: Double

    var body: some View {
        VStack(spacing: 0) {
            NightMoon(state: entry.state, phase: phase, ringsRecited: true)
                .overlay(alignment: .bottomTrailing) {
                    if entry.state == .recited { tick }
                }
            Text(entry.night, format: .number)
                .anisText(entry.state == .next ? .label : .caption)
                .foregroundStyle(color)
        }
        .frame(maxWidth: .infinity, minHeight: Size.touch)
        .padding(.vertical, 2)
        .contentShape(.rect)
        .hoverEffect()
        .accessibilityElement()
        .accessibilityLabel(Text("night.number \(entry.night)"))
        .accessibilityValue(Text(entry.state.name))
        .accessibilityAddTraits(.isButton)
        .accessibilityIdentifier("night.\(entry.night).\(entry.state.rawValue)")
    }

    private var color: Color {
        switch entry.state {
        case .next: Color(.anisAccentText)
        case .recited: Color(.anisText)
        case .missed, .later, .free: Color(.anisTextMuted)
        }
    }

    /// Blue and gold are equally bright in the dark, so the ring alone would not be enough.
    private var tick: some View {
        Image(.iconCheck)
            .resizable()
            .foregroundStyle(Color(.anisOnPrimary))
            .frame(width: 9, height: 9)
            .padding(2)
            .background(Color(.anisPrimary), in: .circle)
            .overlay(Circle().strokeBorder(Color(.anisBackground), lineWidth: Stroke.control).padding(-Stroke.control))
    }
}

extension Schedule.State {
    var name: LocalizedStringResource {
        switch self {
        case .recited: "night.state.recited"
        case .missed: "night.state.missed"
        case .next: "night.state.next"
        case .later: "night.state.later"
        case .free: "night.state.free"
        }
    }
}

/// The rak'at of one night as arches. The verse under each arch is where it stops.
struct ArchRow: View {
    let start: Int
    let ends: [Int]

    @Environment(AppModel.self) private var app
    @Environment(\.locale) private var locale
    @ScaledMetric(relativeTo: .footnote) private var width: CGFloat = 64
    @ScaledMetric(relativeTo: .footnote) private var arch: CGFloat = 32

    var body: some View {
        LazyVGrid(columns: [GridItem(.adaptive(minimum: width), spacing: Space.x2, alignment: .top)], spacing: Space.x3)
        {
            ForEach(Array(ends.enumerated()), id: \.offset) { index, end in
                VStack(spacing: Space.x1) {
                    Text(index + 1, format: .number)
                        .anisText(.caption)
                        .foregroundStyle(Color(.anisText))
                        .dynamicTypeSize(...DynamicTypeSize.accessibility1)
                        .padding(.top, Space.x2)
                        .frame(width: min(arch, 56), height: min(arch, 56) * 1.25)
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
