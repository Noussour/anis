import AnisCore
import SwiftUI

struct SettingsView: View {
    @Environment(Preferences.self) private var preferences
    @Environment(AppModel.self) private var app
    @Environment(\.openURL) private var openURL
    @State private var sample: Verse?

    var body: some View {
        @Bindable var preferences = preferences
        AnisForm {
            Section {
                Picker(selection: $preferences.theme) {
                    Text("theme.dark").tag(Preferences.Theme.dark)
                    Text("theme.light").tag(Preferences.Theme.light)
                    Text("theme.system").tag(Preferences.Theme.system)
                } label: {
                    IconLabel("settings.theme", .iconMoon)
                }
                // The system owns the language of an app.
                Button {
                    if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
                } label: {
                    LabeledContent {
                        Text("settings.languageName")
                    } label: {
                        IconLabel("settings.language", .iconTextSize)
                    }
                }
            }
            .rowStyle()
            Section {
                if let sample {
                    Text(quran: sample.drawable, size: preferences.readingSize)
                        .quranText(size: preferences.readingSize)
                        .lineLimit(2)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
                SizeSlider(
                    title: "settings.readingSize", value: $preferences.readingSize, range: Preferences.readingSizes)
            }
            .rowStyle()
            Section {
                NavigationLink {
                    AboutView()
                } label: {
                    IconLabel("settings.about", .iconInfo)
                }
            }
            .rowStyle()
        }
        .navigationTitle("settings.title")
        .navigationBarTitleDisplayMode(.inline)
        .task { sample = try? await app.read { try $0.quran.verses(from: 7, to: 9).last } }
    }
}

extension Binding<Double> {
    /// Whole numbers, without the marks that a slider with a step draws: more than a hundred would look like a line.
    var whole: Binding {
        Binding {
            wrappedValue
        } set: {
            wrappedValue = $0.rounded()
        }
    }
}

/// A small A, a large A, and the slider between them.
struct SizeSlider: View {
    let title: LocalizedStringKey
    @Binding var value: Double
    let range: ClosedRange<Double>

    var body: some View {
        Slider(value: $value.whole, in: range) {
            Text(title)
        } minimumValueLabel: {
            Image(.iconTextSize).resizable().frame(width: 16, height: 16)
        } maximumValueLabel: {
            Image(.iconTextSize).resizable().frame(width: 26, height: 26)
        }
        .tint(Color(.anisPrimary))
    }
}

private struct AboutView: View {
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.x6) {
                // On the night of the app icon: the pages of the mark are too light for the ground.
                Image(.artMark).resizable().scaledToFit().frame(height: 72).frame(width: 96, height: 96)
                    .background(Color(.anisSky), in: .rect(cornerRadius: Radius.card))
                    .frame(maxWidth: .infinity)
                row("about.offline", .iconLock)
                row("about.text", .iconQuran)
                row("about.cities", .iconPlace)
                row("about.rulings", .iconInfo)
                row("about.prayers", .iconClock)
            }
            .padding(Space.x6)
        }
        .background(Color(.anisBackground))
        .navigationTitle("settings.about")
        .navigationBarTitleDisplayMode(.inline)
    }

    private func row(_ text: LocalizedStringKey, _ icon: ImageResource) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: Space.x4) {
            Image(icon).foregroundStyle(Color(.anisAccentText)).alignmentGuide(.firstTextBaseline) { $0[.bottom] - 5 }
            Text(text).anisText(.body).foregroundStyle(Color(.anisText))
        }
    }
}
