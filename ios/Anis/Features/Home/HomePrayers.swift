import AnisCore
import SwiftUI

/// The five prayers on one line, or the whole day when the screen has room for it.
struct HomePrayers: View {
    @Environment(\.pane) private var pane

    var body: some View {
        if (pane.height ?? 0) >= (pane.isBeside ? Room.short : 1000) {
            PrayerRows()
        } else {
            ViewThatFits(in: .horizontal) {
                PrayerStrip()
                PrayerRows()
            }
        }
    }
}

private struct PrayerStrip: View {
    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences

    var body: some View {
        let clock = app.clock(preferences)
        TimelineView(.everyMinute) { context in
            let next = clock.next(after: context.date)
            let today = clock.today(at: context.date)
            VStack(spacing: 0) {
                HStack(spacing: Space.x2) {
                    ForEach(Prayer.allCases.filter { $0 != .sunrise }, id: \.self) { prayer in
                        let isNext = prayer == next.prayer
                        // After Isha, the next one is the Fajr of tomorrow.
                        let start = isNext ? next.start : clock.start(of: prayer, on: today)
                        if prayer != .fajr { Spacer(minLength: 0) }
                        VStack(spacing: 0) {
                            Text(prayer.name)
                                .anisText(.caption)
                                .foregroundStyle(isNext ? Color(.anisAccentText) : Color(.anisTextMuted))
                            Text(start, format: clock.shortTimeFormat)
                                .anisText(.label)
                                .foregroundStyle(isNext ? Color(.anisAccentText) : Color(.anisText))
                        }
                        .padding(.vertical, Space.x3)
                        // The colour alone would not say which one is next.
                        .overlay(alignment: .bottom) {
                            if isNext { Color(.anisAccent).frame(height: Stroke.focus) }
                        }
                        .accessibilityElement()
                        .accessibilityLabel(Text(prayer.name))
                        .accessibilityValue(Text(start, format: clock.timeFormat))
                        .accessibilityAddTraits(isNext ? .isSelected : [])
                    }
                }
                Line()
            }
        }
    }
}
