import AnisCore
import SwiftUI

/// One question: where do I stand tonight? One gold answer.
struct HomeView: View {
    fileprivate enum State: Equatable {
        case loading, failed
        /// Nil when the person has no khatma in progress.
        case ready(KhatmaPlan?)
    }

    @Environment(AppModel.self) private var app
    @Environment(\.scenePhase) private var scenePhase
    @SwiftUI.State private var state = State.loading
    @SwiftUI.State private var createsKhatma = false

    var body: some View {
        TwoPanes {
            Tonight(state: state) { createsKhatma = true }.onSky()
        } second: {
            VStack(spacing: 0) {
                HomePrayers().padding(.horizontal, Space.x5)
                tools.padding(.horizontal, Space.x3).padding(.vertical, Space.x5)
            }
            .ground()
        }
        // The bar stays empty: it only keeps the clock and the battery readable on the sky.
        .toolbar { ToolbarItem(placement: .principal) { Color.clear.accessibilityHidden(true) } }
        .skyScreen()
        .navigationTitle("tab.home")
        .task(id: app.changes) { await load() }
        .onChange(of: scenePhase) {
            // The night may have changed while the app was closed.
            if scenePhase == .active { Task { await load() } }
        }
        .sheet(isPresented: $createsKhatma) { KhatmaForm(khatma: nil) }
    }

    private var tools: some View {
        ViewThatFits(in: .horizontal) {
            HStack(alignment: .top, spacing: 0) { tiles }
            LazyVGrid(columns: [GridItem(alignment: .top), GridItem(alignment: .top)], spacing: Space.x5) { tiles }
        }
        .buttonStyle(.plain)
    }

    private var tiles: some View {
        Group {
            NavigationLink {
                ReaderView()
            } label: {
                TileLabel("home.read", .iconBookmark)
            }
            NavigationLink {
                QiblaView()
            } label: {
                TileLabel("qibla.title", .iconKaaba)
            }
            if case .ready(let plan?) = state {
                NavigationLink {
                    KhatmaView(id: plan.khatma.isExample ? nil : plan.khatma.id)
                } label: {
                    TileLabel("home.month", .iconMoon)
                }
            }
            if app.account != nil {
                NavigationLink {
                    GroupsView()
                } label: {
                    TileLabel("groups.title", .iconGroup)
                }
            }
        }
    }

    private func load() async {
        do {
            state = .ready(try await app.currentPlan())
        } catch {
            state = .failed
        }
    }
}

/// The moon of this evening, what to recite, and the one button.
private struct Tonight: View {
    let state: HomeView.State
    let createKhatma: () -> Void

    @Environment(AppModel.self) private var app
    @Environment(\.pane) private var pane

    @State private var width: CGFloat = 0

    var body: some View {
        content
            .frame(maxWidth: Room.button)
            .padding(.horizontal, Space.x6)
            .padding(.top, pane.isShort ? Space.x2 : Space.x4)
            .frame(minHeight: pane.isBeside ? nil : (pane.height ?? 0) * (HomePrayers.showsDay(in: pane) ? 0.38 : 0.5))
            .frame(maxWidth: .infinity)
            .onGeometryChange(for: CGFloat.self) {
                $0.size.width
            } action: {
                width = $0
            }
    }

    @ViewBuilder private var content: some View {
        switch state {
        case .loading:
            Color.clear
        case .failed:
            Text("failure.action").anisText(.body).foregroundStyle(Color(.anisOnSky))
        case .ready(let plan):
            VStack(spacing: Space.x3) {
                TonightMoon(phase: Moon(evening: .today).phase)
                    .frame(width: pane.isShort ? 48 : 116)
                    .frame(maxWidth: .infinity)
                    .background(alignment: .bottom) {
                        // A low screen has no empty sky for them.
                        if !pane.isShort { Stars(height: 260).frame(width: width) }
                    }
                if app.waitingDraft != nil {
                    waiting
                } else if let plan, let next = plan.schedule.next, let night = next.verses, !night.isEmpty {
                    TonightCard(plan: plan, number: next.night, night: night)
                } else {
                    nothing(plan)
                }
            }
        }
    }

    private var waiting: some View {
        VStack(spacing: Space.x5) {
            Text("home.waiting").skyTitle()
            Button("home.confirm") { app.tarawih = app.waitingDraft.map(TarawihEntry.confirm) }.buttonStyle(.accent)
        }
    }

    private func nothing(_ plan: KhatmaPlan?) -> some View {
        VStack(spacing: Space.x5) {
            Text(plan == nil ? "khatmas.first" : "khatma.over").skyTitle()
            Button {
                createKhatma()
            } label: {
                IconLabel("khatmas.new", .iconPlus)
            }.buttonStyle(.accent)
        }
    }
}

private struct TonightCard: View {
    let plan: KhatmaPlan
    let number: Int
    let night: Night

    @Environment(AppModel.self) private var app
    @Environment(\.locale) private var locale

    var body: some View {
        VStack(spacing: Space.x3) {
            Text(plan.khatma.isExample ? "home.example" : "night.of \(number) \(plan.khatma.draft.nights)")
                .anisText(.label)
                .foregroundStyle(Color(.anisOnSkyMuted))
            Text(app.index.range(night, in: locale)).skyTitle()
            NightFacts(night: night, rakaat: night.rakaaEnds.count, onSky: true)
            Button {
                app.pray(plan)
            } label: {
                IconLabel("home.pray", .iconArch)
            }
            .buttonStyle(.accent)
            .padding(.top, Space.x3)
        }
    }
}

/// Pages and rak'at, as icon and number.
struct NightFacts: View {
    let night: Night
    let rakaat: Int
    var onSky = false

    @Environment(AppModel.self) private var app
    @Environment(\.locale) private var locale

    var body: some View {
        HStack(spacing: Space.x5) {
            Label {
                Text(verbatim: app.index.pages(night, in: locale))
            } icon: {
                Image(.iconQuran)
            }
            .accessibilityLabel(Text("night.pages \(app.index.pages(night, in: locale))"))
            if rakaat > 0 {
                Label {
                    Text(rakaat, format: .number)
                } icon: {
                    Image(.iconArch)
                }
                .accessibilityLabel(Text("night.rakaat \(rakaat)"))
            }
        }
        .anisText(.label)
        .foregroundStyle(onSky ? Color(.anisOnSky) : Color(.anisTextMuted))
    }
}

/// The next prayer, or the whole day when the screen has room for it.
private struct HomePrayers: View {
    @Environment(\.pane) private var pane

    static func showsDay(in pane: Pane) -> Bool { (pane.height ?? 0) >= (pane.isBeside ? Room.short : 1000) }

    var body: some View {
        if Self.showsDay(in: pane) {
            PrayerRows()
        } else {
            NextPrayerRow()
            Line()
        }
    }
}

private struct NextPrayerRow: View {
    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences

    var body: some View {
        TimelineView(.everyMinute) { context in
            let clock = app.clock(preferences)
            let next = clock.next(after: context.date)
            let icon = Image(next.prayer.icon).foregroundStyle(Color(.anisAccentText))
            let name = Text(next.prayer.name).anisText(.heading)
            let time = Text(next.start, format: clock.timeFormat).anisText(.body)
            let countdown = Countdown(seconds: next.start.timeIntervalSince(context.date))
                .anisText(.label)
                .foregroundStyle(Color(.anisTextMuted))
            ViewThatFits(in: .horizontal) {
                HStack(spacing: Space.x4) {
                    icon
                    name
                    time
                    Spacer(minLength: 0)
                    countdown
                }
                HStack(spacing: Space.x4) {
                    icon
                    VStack(alignment: .leading) {
                        name
                        time
                        countdown
                    }
                    Spacer(minLength: 0)
                }
            }
            .foregroundStyle(Color(.anisText))
            .frame(minHeight: 72)
            .accessibilityElement(children: .combine)
        }
    }
}

extension Text {
    func skyTitle() -> some View {
        anisText(.title)
            .foregroundStyle(Color(.anisOnSky))
            .multilineTextAlignment(.center)
            .accessibilityAddTraits(.isHeader)
    }
}
