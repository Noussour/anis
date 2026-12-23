import AnisCore
import SwiftUI

/// One question: where do I stand tonight? One gold answer.
struct HomeView: View {
    enum State: Equatable {
        case loading, failed
        /// Nil when the person has no khatma in progress.
        case ready(KhatmaPlan?)

        var plan: KhatmaPlan? {
            if case .ready(let plan) = self { plan } else { nil }
        }
    }

    @Environment(AppModel.self) private var app
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.horizontalSizeClass) private var width
    @SwiftUI.State private var state = State.loading
    @SwiftUI.State private var createsKhatma = false
    /// Under the clock, and under the empty bar.
    @SwiftUI.State private var clockBottom: CGFloat = 0
    @SwiftUI.State private var barBottom: CGFloat = 0

    var body: some View {
        NavigationStack {
            TwoPanes {
                HomeSky(state: state, barHeight: hasEmptyBar ? max(0, barBottom - max(clockBottom, Space.x4)) : 0) {
                    createsKhatma = true
                }
            } second: {
                HomeGround(state: state) { createsKhatma = true }
            }
            .onGeometryChange(for: CGFloat.self) {
                $0.safeAreaInsets.top
            } action: {
                barBottom = $0
            }
            // The bar stays empty: it only keeps the clock and the battery readable on the sky.
            .toolbar { ToolbarItem(placement: .principal) { Color.clear.accessibilityHidden(true) } }
            .skyScreen()
            .navigationTitle("tab.home")
        }
        .onGeometryChange(for: CGFloat.self) {
            $0.safeAreaInsets.top
        } action: {
            clockBottom = $0
        }
        .task(id: app.changes) { await load() }
        .onChange(of: scenePhase) {
            // The night may have changed while the app was closed.
            if scenePhase == .active { Task { await load() } }
        }
        .sheet(isPresented: $createsKhatma) { KhatmaForm(khatma: nil) }
    }

    /// In a wide window the bar holds the sections.
    private var hasEmptyBar: Bool { width == .compact }

    private func load() async {
        do {
            state = .ready(try await app.currentPlan())
        } catch {
            state = .failed
        }
    }
}

/// Which night it is, its moon and the town. Beside the rest of the screen, there is also room for what to recite.
private struct HomeSky: View {
    let state: HomeView.State
    /// The bar is empty, so the title takes its place.
    let barHeight: CGFloat
    let createKhatma: () -> Void

    @Environment(\.locale) private var locale
    @Environment(\.pane) private var pane

    var body: some View {
        VStack(alignment: .leading, spacing: Space.x4) {
            HStack(spacing: Space.x4) {
                VStack(alignment: .leading, spacing: 0) {
                    title
                        .anisText(.title)
                        .foregroundStyle(Color(.anisOnSky))
                        .accessibilityAddTraits(.isHeader)
                        .accessibilityIdentifier(name)
                    if state.plan != nil {
                        Text(verbatim: date).anisText(.caption).foregroundStyle(Color(.anisOnSkyMuted))
                    }
                }
                Spacer(minLength: 0)
                TonightMoon(phase: Moon(evening: day).phase).frame(width: 52)
            }
            if pane.isBeside { Tonight(state: state, onSky: true, createKhatma: createKhatma) }
        }
        .padding(.horizontal, Space.x5)
        .padding(.top, Space.x1)
        .frame(maxWidth: Room.readable)
        .onSky()
        .padding(.top, pane.isBeside ? 0 : -barHeight)
    }

    private var title: Text {
        guard let plan = state.plan else { return Text(verbatim: date) }
        if plan.khatma.isExample { return Text("home.example") }
        guard let next = plan.schedule.next else { return Text(verbatim: plan.khatma.draft.name) }
        return Text("night.of \(next.night) \(plan.khatma.draft.nights)")
    }

    /// For the screen tests, which do not read words.
    private var name: String {
        guard let plan = state.plan else { return "home.none" }
        if plan.khatma.isExample { return "home.example" }
        return plan.schedule.next.map { "home.night.\($0.night)" } ?? "home.over"
    }

    /// The evening of the night to recite: after midnight it is still the one before.
    private var day: Day {
        guard let plan = state.plan, let next = plan.schedule.next else { return .today }
        return plan.khatma.day(ofNight: next.night)
    }

    private var date: String { day.formatted(.dateTime.weekday(.wide).day().month(.wide), in: locale) }
}

/// Everything under the sky.
private struct HomeGround: View {
    let state: HomeView.State
    let createKhatma: () -> Void

    @Environment(\.pane) private var pane

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            if !pane.isBeside {
                Tonight(state: state, onSky: false, createKhatma: createKhatma).padding(.bottom, Space.x4)
            }
            if let plan = state.plan {
                NightsRow(plan: plan)
                Line()
            }
            HomePrayers()
            HomeLinks()
        }
        .padding(.horizontal, Space.x5)
        .padding(.top, pane.isBeside ? Space.x4 : Space.x1)
        .padding(.bottom, Space.x4)
        .ground()
    }
}
