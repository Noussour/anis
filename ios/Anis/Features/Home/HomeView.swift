import AnisCore
import SwiftUI

/// One question: what do I recite in this prayer? One gold answer (FR-081). The khatma comes second, except in the
/// night of its tarawih.
struct HomeView: View {
    fileprivate enum State: Equatable {
        case loading, failed
        case ready(Today)
    }

    fileprivate struct Today: Equatable {
        /// Nil when the person has no khatma in progress.
        let plan: KhatmaPlan?
        let memory: [Int: Recall]
    }

    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.verticalSizeClass) private var height
    @SwiftUI.State private var state = State.loading
    @SwiftUI.State private var createsKhatma = false
    @SwiftUI.State private var reads = false

    var body: some View {
        TimelineView(.everyMinute) { context in
            let prayer = app.clock(preferences).current(at: context.date)
            TwoPanes(scene: .town) {
                Sky(state: state, prayer: prayer).onSky()
            } second: {
                VStack(spacing: 0) {
                    VStack(spacing: 0) {
                        if case .ready(let today) = state, app.waitingDraft == nil { second(today, prayer) }
                        ContinueRow { reads = true }.accessibilityIdentifier("home.read")
                        Line()
                        HomePrayers()
                    }
                    .padding(.horizontal, Space.x5)
                    if isFew {
                        fewTools.padding(.horizontal, Space.x5)
                    } else {
                        Tools { tiles }
                    }
                }
                .ground()
                // The screens that open from here have their own sky.
                .environment(\.skyHour, .night)
            }
            .glanceText()
            .skyScreen()
            .environment(\.skyHour, SkyHour(prayer))
        }
        // The bar stays empty: it only keeps the clock and the battery readable on the sky.
        .toolbar { ToolbarItem(placement: .principal) { Color.clear.accessibilityHidden(true) } }
        // On its side, a phone shows no clock there either.
        .toolbarVisibility(height == .compact ? .hidden : .automatic, for: .navigationBar)
        .navigationTitle("tab.home")
        .task(id: app.changes) { await load() }
        .onChange(of: scenePhase) {
            // The day may have changed while the app was closed.
            if scenePhase == .active { Task { await load() } }
        }
        .navigationDestination(isPresented: $reads) { ReaderView() }
        .sheet(isPresented: $createsKhatma) { KhatmaForm(khatma: nil) }
    }

    /// What is not on the sky: the khatma, or the everyday prayer in a night of tarawih.
    @ViewBuilder private func second(_ today: Today, _ prayer: Prayer?) -> some View {
        if let plan = today.plan {
            if plan.comesFirst(at: prayer) {
                PrayerRow(prayer: prayer)
                Line()
            } else if !plan.khatma.isExample {
                KhatmaRow(plan: plan) { createsKhatma = true }.accessibilityIdentifier("home.khatma")
                Line()
            }
        }
    }

    /// Without a khatma and an account there are two tools. Two pictures alone would float in an empty screen (AC-081-9).
    private var isFew: Bool {
        guard case .ready(let today) = state else { return false }
        return app.account == nil && today.plan?.khatma.isExample != false
    }

    @ViewBuilder private var fewTools: some View {
        if case .ready(let today) = state {
            NavigationLink {
                KnownSurahs(memory: today.memory) { _ in }
            } label: {
                ToolRow(title: "home.known", icon: .iconHeart)
            }
            .buttonStyle(.plain)
            .accessibilityIdentifier("home.known")
            Line()
        }
        NavigationLink {
            QiblaView()
        } label: {
            ToolRow(title: "qibla.title", icon: .iconKaaba)
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("home.qibla")
    }

    private var tiles: some View {
        Group {
            if case .ready(let today) = state {
                NavigationLink {
                    KnownSurahs(memory: today.memory) { _ in }
                } label: {
                    TileLabel("home.known", .iconHeart)
                }
                .accessibilityIdentifier("home.known")
            }
            NavigationLink {
                QiblaView()
            } label: {
                TileLabel("qibla.title", .iconKaaba)
            }
            .accessibilityIdentifier("home.qibla")
            if case .ready(let today) = state, let plan = today.plan, !plan.khatma.isExample {
                NavigationLink {
                    KhatmaView(id: plan.khatma.id)
                } label: {
                    TileLabel("home.month", .iconCalendar)
                }
                .accessibilityIdentifier("home.month")
            }
            if app.account != nil {
                NavigationLink {
                    GroupsView()
                } label: {
                    TileLabel("groups.title", .iconGroup)
                }
                .accessibilityIdentifier("home.groups")
            }
        }
    }

    private func load() async {
        do {
            let user = app.account?.id
            let memory = try await app.read { try $0.recalls.all(of: user) }
            state = .ready(Today(plan: try await app.currentPlan(), memory: memory))
        } catch {
            state = .failed
        }
    }
}

/// The moon of this evening, what to recite, and the one button.
private struct Sky: View {
    let state: HomeView.State
    let prayer: Prayer?

    @Environment(AppModel.self) private var app
    @Environment(\.pane) private var pane

    var body: some View {
        content
            .frame(maxWidth: Room.button)
            .padding(.horizontal, Space.x5)
            .padding(.top, pane.isShort ? Space.x2 : pane.isTight ? 0 : Space.x4)
            .frame(minHeight: pane.isBeside ? nil : (pane.height ?? 0) * share)
    }

    /// Part of the height. A line under the sky leaves less room, and the tools must stay above the tab bar.
    private var share: CGFloat {
        if HomePrayers.showsDay(in: pane) { return 0.38 }
        if case .ready(let today) = state, today.plan?.khatma.isExample == false { return pane.isTight ? 0 : 0.4 }
        return pane.isTight ? 0.43 : 0.5
    }

    @ViewBuilder private var content: some View {
        switch state {
        case .loading:
            Color.clear
        case .failed:
            Text("failure.action").anisText(.body).foregroundStyle(Color(.anisOnSky))
        case .ready(let today):
            VStack(spacing: pane.isShort ? Space.x2 : Space.x3) {
                TonightMoon(phase: Moon(evening: .today).phase)
                    .frame(width: pane.isShort ? 80 : pane.isTight ? 96 : 116)
                    .starry(pane.isShort ? 130 : 260)
                if let draft = app.waitingDraft {
                    waiting(draft)
                } else if let plan = today.plan, plan.comesFirst(at: prayer), let next = plan.schedule.next,
                    let night = next.verses
                {
                    TarawihCard(plan: plan, number: next.night, night: night)
                } else {
                    PrayerCard(prayer: prayer)
                }
            }
        }
    }

    private func waiting(_ draft: PrayerDraft) -> some View {
        VStack(spacing: Space.x5) {
            Text(draft.kind == .daily ? "home.waiting.daily" : "home.waiting").skyTitle()
            Button("home.confirm") { app.tarawih = .confirm(draft) }
                .buttonStyle(.accent)
                .accessibilityIdentifier("home.confirm")
        }
    }
}

/// The prayer of this hour. Nothing to choose first: the person recites from any place.
private struct PrayerCard: View {
    let prayer: Prayer?

    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.locale) private var locale

    var body: some View {
        VStack(spacing: Space.x3) {
            VStack(spacing: 0) {
                Text(prayer?.name ?? "pray.voluntary").skyTitle()
                // A voluntary prayer has no start (AC-081-8).
                if prayer != nil { started }
            }
            Button {
                app.prayNow()
            } label: {
                IconLabel("verses.pray", .iconArch)
            }
            .buttonStyle(.accent)
            .accessibilityIdentifier("home.pray")
        }
    }
}

extension PrayerCard {
    /// "6:27 PM · 28 min ago"
    private var started: some View {
        TimelineView(.everyMinute) { context in
            let clock = app.clock(preferences)
            let last = clock.last(before: context.date)
            (Text(last.start, format: clock.timeFormat) + Text(verbatim: " · ")
                + last.since(context.date, in: locale))
                .anisText(.label)
                .foregroundStyle(Color(.anisOnSky))
                .multilineTextAlignment(.center)
        }
    }
}

private struct TarawihCard: View {
    let plan: KhatmaPlan
    let number: Int
    let night: Night

    @Environment(AppModel.self) private var app
    @Environment(\.locale) private var locale

    var body: some View {
        VStack(spacing: Space.x3) {
            Text(plan.khatma.isExample ? "home.example" : plan.place(number))
                .anisText(.label)
                .foregroundStyle(Color(.anisOnSkyMuted))
            Text(app.index.range(night, in: locale)).skyTitle()
            NightFacts(night: night, rakaat: night.rakaaEnds.count, onSky: true)
            Button {
                app.pray(plan)
            } label: {
                IconLabel(plan.khatma.draft.kind.start, plan.khatma.draft.kind.icon)
            }
            .buttonStyle(.accent)
            .accessibilityIdentifier("home.tonight")
            .padding(.top, Space.x2)
        }
    }
}

/// A tool as one quiet line, which opens a screen.
private struct ToolRow: View {
    let title: LocalizedStringKey
    let icon: ImageResource
    @Environment(\.pane) private var pane

    var body: some View {
        HStack(spacing: Space.x4) {
            Image(icon).foregroundStyle(Color(.anisAccentText))
            Text(title).anisText(.heading).frame(maxWidth: .infinity, alignment: .leading)
            Image(.iconChevron).foregroundStyle(Color(.anisTextMuted))
        }
        .foregroundStyle(Color(.anisText))
        .frame(minHeight: pane.rowHeight)
        .contentShape(.rect)
    }
}

private struct Tools<Tiles: View>: View {
    @ViewBuilder let tiles: Tiles
    @Environment(\.pane) private var pane
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        Group {
            if typeSize.isAccessibilitySize {
                VStack(alignment: .leading, spacing: Space.x3) { tiles }
            } else {
                ViewThatFits(in: .horizontal) {
                    HStack(alignment: .top, spacing: 0) { tiles }
                    LazyVGrid(columns: [GridItem(alignment: .top), GridItem(alignment: .top)], spacing: Space.x5) {
                        tiles
                    }
                }
            }
        }
        .buttonStyle(.plain)
        .padding(.horizontal, Space.x3)
        .padding(.vertical, pane.isShort || pane.isTight ? Space.x3 : Space.x5)
    }
}

/// What can be recited too, as one quiet line.
private struct SecondRow: View {
    let icon: ImageResource
    let title: Text
    var caption: Text?
    let action: LocalizedStringKey
    let run: () -> Void
    @Environment(\.pane) private var pane

    var body: some View {
        Button(action: run) {
            HStack(spacing: Space.x4) {
                Image(icon).foregroundStyle(Color(.anisAccentText))
                VStack(alignment: .leading, spacing: 0) {
                    title.anisText(.heading)
                    caption?.anisText(.caption).foregroundStyle(Color(.anisTextMuted))
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                Text(action).anisText(.label).foregroundStyle(Color(.anisPrimary))
            }
            .foregroundStyle(Color(.anisText))
            .multilineTextAlignment(.leading)
            .padding(.vertical, pane.isShort ? Space.x1 : Space.x2)
            .frame(minHeight: pane.rowHeight)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isButton)
    }
}

/// The ribbon of the mushaf: reading goes on where the person stopped (FR-041).
private struct ContinueRow: View {
    let read: () -> Void

    @Environment(AppModel.self) private var app
    @Environment(\.locale) private var locale

    var body: some View {
        if app.readingVerse > 0 {
            SecondRow(
                icon: .iconBookmarkOn, title: Text(verbatim: app.index.name(ofVerse: app.readingVerse, in: locale)),
                caption: Text("home.stopped \(app.index.firstPage(ofVerse: app.readingVerse))"),
                action: "home.continue",
                run: read)
        } else {
            SecondRow(icon: .iconBookmark, title: Text("tab.quran"), action: "home.read", run: read)
        }
    }
}

private struct KhatmaRow: View {
    let plan: KhatmaPlan
    let createKhatma: () -> Void

    @Environment(AppModel.self) private var app
    @Environment(\.locale) private var locale

    private var kind: KhatmaKind { plan.khatma.draft.kind }

    var body: some View {
        if let next = plan.schedule.next, let verses = next.verses, !verses.isEmpty {
            SecondRow(
                icon: kind.icon, title: Text(app.index.range(verses, in: locale)),
                caption: Text(plan.place(next.night)), action: kind.start
            ) { app.pray(plan) }
        } else {
            SecondRow(
                icon: .iconMoon, title: Text(kind == .daily ? "khatma.over.daily" : "khatma.over"),
                action: "khatmas.new", run: createKhatma)
        }
    }
}

private struct PrayerRow: View {
    let prayer: Prayer?

    @Environment(AppModel.self) private var app

    var body: some View {
        SecondRow(
            icon: prayer?.icon ?? .iconMoon, title: Text(prayer?.name ?? "pray.voluntary"), action: "home.pray"
        ) { app.prayNow() }
    }
}

extension KhatmaPlan {
    /// "Night 3 of 29", or "Day 3 of 30".
    func place(_ number: Int) -> LocalizedStringKey {
        let nights = khatma.draft.nights
        return khatma.draft.kind == .daily ? "day.of \(number) \(nights)" : "night.of \(number) \(nights)"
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
            PrayerRows(showsMinutes: true)
        } else {
            NextPrayerRow()
            Line()
        }
    }
}

private struct NextPrayerRow: View {
    @Environment(\.pane) private var pane
    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.locale) private var locale

    var body: some View {
        TimelineView(.everyMinute) { context in
            let clock = app.clock(preferences)
            let next = clock.next(after: context.date)
            let icon = Image(next.prayer.icon).foregroundStyle(Color(.anisAccentText))
            let name = Text(next.prayer.name).anisText(.heading)
            let time = Text(next.start, format: clock.timeFormat).anisText(.body)
            let countdown = next.until(context.date, in: locale)
                .anisText(.label)
                .foregroundStyle(Color(.anisAccentText))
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
            .frame(minHeight: pane.rowHeight)
            .accessibilityElement(children: .combine)
        }
    }
}

extension View {
    func skyTitle() -> some View {
        anisText(.title)
            .foregroundStyle(Color(.anisOnSky))
            .multilineTextAlignment(.center)
            .accessibilityAddTraits(.isHeader)
    }
}
