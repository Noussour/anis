import AnisCore
import SwiftUI

/// The places a person opens from home, each with its value now.
struct HomeLinks: View {
    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.locale) private var locale
    @State private var groups = 0

    var body: some View {
        VStack(spacing: 0) {
            NavigationLink {
                ReaderView()
            } label: {
                if app.readingVerse > 0 {
                    LinkRow(
                        "home.continue", .iconBookmark, value: app.index.name(ofVerse: app.readingVerse, in: locale))
                } else {
                    LinkRow("home.read", .iconBookmark)
                }
            }
            .accessibilityIdentifier("home.read")
            Line()
            NavigationLink {
                QiblaView()
            } label: {
                LinkRow("qibla.title", .iconKaaba, value: "\(bearing.formatted(.number.locale(locale)))°")
            }
            if app.account != nil {
                Line()
                NavigationLink {
                    GroupsView()
                } label: {
                    LinkRow(
                        "groups.title", .iconGroup, value: groups > 0 ? groups.formatted(.number.locale(locale)) : nil)
                }
            }
        }
        .buttonStyle(.plain)
        .task(id: app.changes) { await load() }
    }

    private var bearing: Int {
        let city = app.clock(preferences).city
        return Int(Qibla.trueBearing(latitude: city.latitude, longitude: city.longitude).rounded())
    }

    private func load() async {
        guard let user = app.account?.id else { return }
        groups = (try? await app.read { try $0.groups.all(for: user).count }) ?? 0
    }
}
