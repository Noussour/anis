import AnisCore
import SwiftUI

/// The verses of a night, then its pages and rak'at. On one line when it fits.
struct NightSummary: View {
    let night: Night
    /// 0 when nobody counted them.
    let rakaat: Int
    var onSky = false

    @Environment(AppModel.self) private var app
    @Environment(\.locale) private var locale

    var body: some View {
        ViewThatFits(in: .horizontal) {
            HStack(alignment: .firstTextBaseline, spacing: Space.x3) {
                verses
                Spacer(minLength: 0)
                facts
            }
            VStack(alignment: .leading, spacing: Space.x1) {
                verses
                facts
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var verses: some View {
        text.foregroundStyle(onSky ? Color(.anisOnSky) : Color(.anisText)).accessibilityAddTraits(.isHeader)
    }

    private var text: Text {
        let surah = app.index.surah(ofVerse: night.end)
        guard night.start >= surah.start, night.end - night.start > 1 else {
            return Text(verbatim: app.index.range(night, in: locale)).font(.anis(.heading))
        }
        let name = Text(verbatim: surah.name(in: locale)).font(.anis(.title))
        let numbers = Text("night.fromTo \(night.start + 1 - surah.start) \(night.end - surah.start)")
            .font(.anis(.heading))
        return Text("\(name) \(numbers)")
    }

    private var facts: some View {
        let pages = Text("night.pageCount \(app.index.pageCount(of: night))")
        return Group {
            if rakaat > 0 { Text("\(pages) · \(Text("night.rakaat \(rakaat)"))") } else { pages }
        }
        .anisText(.caption)
        .foregroundStyle(onSky ? Color(.anisOnSkyMuted) : Color(.anisTextMuted))
    }
}
