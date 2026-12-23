import AnisCore
import SwiftUI

/// The nights of a khatma as moons. The phase is the date. Gold and a tick mean recited, a gold ring means tonight.
struct MoonGrid: View {
    let khatma: Khatma
    let nights: [Schedule.Entry]
    @Binding var selection: Int

    @ScaledMetric(relativeTo: .footnote) private var width: CGFloat = 50

    var body: some View {
        LazyVGrid(columns: [GridItem(.adaptive(minimum: width), spacing: Space.x1)], spacing: Space.x3) {
            ForEach(nights) { entry in
                Button {
                    selection = entry.night
                } label: {
                    MoonCell(
                        night: entry.night, state: entry.state,
                        phase: Moon(evening: khatma.day(ofNight: entry.night)).phase,
                        isSelected: entry.night == selection)
                }
                .buttonStyle(.plain)
            }
        }
    }
}

private struct MoonCell: View {
    let night: Int
    let state: Schedule.State
    let phase: Double
    let isSelected: Bool

    @ScaledMetric(relativeTo: .footnote) private var side: CGFloat = 34

    var body: some View {
        VStack(spacing: Space.x1) {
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
        .accessibilityLabel(Text("night.number \(night)"))
        .accessibilityValue(Text(state.name))
        .accessibilityAddTraits(isSelected ? [.isButton, .isSelected] : .isButton)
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

    var body: some View {
        LazyVGrid(columns: [GridItem(.adaptive(minimum: width), spacing: Space.x2, alignment: .top)], spacing: Space.x4)
        {
            ForEach(Array(ends.enumerated()), id: \.offset) { index, end in
                VStack(spacing: Space.x1) {
                    Text(index + 1, format: .number)
                        .anisText(.label)
                        .foregroundStyle(Color(.anisText))
                        .padding(.top, Space.x3)
                        .frame(width: 40, height: 50)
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
