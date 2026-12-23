import AnisCore
import SwiftUI

/// The nights in words: where each one stops, its evening and its page.
struct NightList: View {
    let plan: KhatmaPlan
    let open: (Schedule.Entry) -> Void

    var body: some View {
        LazyVStack(spacing: 0) {
            ForEach(plan.schedule.nights) { entry in
                Button {
                    open(entry)
                } label: {
                    NightRow(entry: entry, day: plan.khatma.day(ofNight: entry.night))
                }
                .buttonStyle(.plain)
                Line()
            }
        }
    }
}

private struct NightRow: View {
    let entry: Schedule.Entry
    let day: Day

    @Environment(AppModel.self) private var app
    @Environment(\.locale) private var locale
    @ScaledMetric(relativeTo: .callout) private var number: CGFloat = 24
    @ScaledMetric(relativeTo: .callout) private var side: CGFloat = 18

    var body: some View {
        HStack(spacing: Space.x3) {
            Text(entry.night, format: .number).anisText(.label).frame(minWidth: number, alignment: .leading)
            ViewThatFits(in: .horizontal) {
                HStack(spacing: Space.x2) {
                    title
                    Spacer(minLength: 0)
                    detail
                }
                VStack(alignment: .leading, spacing: 0) {
                    title
                    detail
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            mark.frame(width: side, height: side)
        }
        .foregroundStyle(color)
        .padding(.vertical, Space.x2)
        .frame(minHeight: Size.touch)
        .contentShape(.rect)
        .hoverEffect()
        .accessibilityElement(children: .combine)
        .accessibilityValue(Text(entry.state.name))
    }

    private var verses: Night? { entry.verses.flatMap { $0.isEmpty ? nil : $0 } }

    private var title: some View {
        Group {
            if let verses {
                Text("night.until \(app.index.name(ofVerse: verses.end, in: locale))")
            } else {
                Text(entry.state == .next ? Schedule.State.free.name : entry.state.name)
            }
        }
        .anisText(.label)
    }

    private var detail: some View {
        // The short Arabic names lose their article, and the long ones are short enough.
        let isArabic = locale.language.languageCode == .arabic
        let date = Text(verbatim: day.formatted(.dateTime.weekday(isArabic ? .wide : .abbreviated).day(), in: locale))
        return Group {
            if let verses {
                Text("\(date) · \(Text("page.short \(app.index.lastPage(ofVerse: verses.end))"))")
            } else {
                date
            }
        }
        .anisText(.caption)
        .foregroundStyle(Color(.anisTextMuted))
    }

    /// The same signs as on the moons.
    @ViewBuilder private var mark: some View {
        switch entry.state {
        case .recited: Image(.iconCheck).resizable().foregroundStyle(Color(.anisPrimary))
        case .next: Circle().strokeBorder(Color(.anisAccent), lineWidth: 2).padding(2)
        case .missed, .later, .free: Color.clear
        }
    }

    private var color: Color {
        switch entry.state {
        case .next: Color(.anisAccentText)
        case .recited, .later: Color(.anisText)
        case .missed, .free: Color(.anisTextMuted)
        }
    }
}
