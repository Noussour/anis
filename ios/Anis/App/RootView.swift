import AnisCore
import SwiftUI

struct RootView: View {
    @Environment(Preferences.self) private var preferences

    var body: some View {
        Group {
            if preferences.welcomeSeen {
                SectionsView()
            } else {
                WelcomeView { preferences.welcomeSeen = true }
            }
        }
        .motion(Motion.calm, value: preferences.welcomeSeen)
    }
}

/// The five sections, in the order of a day: tonight first.
private struct SectionsView: View {
    enum Section {
        case home, khatmas, quran, prayers, profile
    }

    @State private var section = Section.home
    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.locale) private var locale

    private struct Plan: Equatable {
        let isActive: Bool
        let announced: Set<Call>
        let leads: [Call: Int]
        let sounds: [Call: String]
        let city: String
        let method: PrayerMethod
    }

    private var sounds: [Call: String] {
        Dictionary(
            uniqueKeysWithValues: Call.allCases.compactMap { call in
                preferences.adhan(for: call).map { (call, $0.file) }
            })
    }

    var body: some View {
        @Bindable var app = app
        let clock = app.clock(preferences)
        TabView(selection: $section) {
            Tab("tab.home", image: "icon-home", value: Section.home) {
                NavigationStack { HomeView() }
            }
            .accessibilityIdentifier("tab.home")
            Tab("tab.khatmas", image: "icon-moon", value: Section.khatmas) {
                KhatmasView()
            }
            .accessibilityIdentifier("tab.khatmas")
            Tab("tab.quran", image: "icon-quran", value: Section.quran) {
                QuranView()
            }
            .accessibilityIdentifier("tab.quran")
            Tab("tab.prayers", image: "icon-clock", value: Section.prayers) {
                NavigationStack { PrayersView() }
            }
            .accessibilityIdentifier("tab.prayers")
            Tab("tab.profile", image: "icon-profile", value: Section.profile) {
                NavigationStack { ProfileView() }
            }
            .accessibilityIdentifier("tab.profile")
        }
        .fullScreenCover(item: $app.tarawih) { TarawihFlow(entry: $0) }
        .onChange(of: app.tarawih != nil) { _, prays in if prays { Announcements.hush() } }
        .task(
            id: Plan(
                isActive: scenePhase == .active, announced: preferences.announced, leads: preferences.leads,
                sounds: sounds, city: clock.city.code, method: clock.method)
        ) {
            Announcements.present { app.tarawih != nil }
            if scenePhase == .active {
                await Announcements.plan(
                    clock, of: preferences.announced, leads: preferences.leads, sounds: sounds, locale: locale
                )
            }
        }
    }
}
