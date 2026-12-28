import AnisCore
import SwiftUI

/// One khatma: a month of it as a sky, then the night or the day chosen in it.
struct KhatmaView: View {
    /// Nil for the example plan of a guest.
    let id: Int64?
    /// The khatma was deleted, or its group is no longer shared.
    var onGone: () -> Void = {}

    @Environment(AppModel.self) private var app
    @Environment(\.locale) private var locale
    @Environment(\.dismiss) private var dismiss
    @State private var plan: KhatmaPlan?
    /// Written once: a plan of a year has many lines.
    @State private var planText = ""
    @State private var people: [MemberProgress] = []
    @State private var selection: Int?
    @State private var edits = false
    @State private var asksToDelete = false
    @State private var failed = false

    var body: some View {
        Group {
            if let plan { content(plan) } else { Color.clear }
        }
        .navigationTitle(
            plan.map { $0.khatma.isExample ? String(localized: "home.example") : $0.khatma.draft.name } ?? ""
        )
        .skyScreen()
        .toolbar { if let plan { toolbar(plan) } }
        .task(id: app.changes) { await load() }
        .sheet(isPresented: $edits) { if let plan { KhatmaForm(khatma: plan.khatma) } }
        .failureAlert($failed)
    }

    private func night(of plan: KhatmaPlan) -> Int {
        selection ?? plan.schedule.next?.night ?? plan.schedule.nights.count
    }

    private func content(_ plan: KhatmaPlan) -> some View {
        let night = night(of: plan)
        return TwoPanes(scene: .sky) {
            VStack(spacing: Space.x4) {
                // Two percent more is less than half a page, so it is not worth saying.
                if plan.khatma.status != .active || abs(plan.schedule.loadChange) >= 3 { status(plan) }
                MoonGrid(
                    khatma: plan.khatma, nights: plan.schedule.nights,
                    selection: Binding {
                        night
                    } set: {
                        selection = $0
                    })
            }
            .readable()
            .padding(.horizontal, Space.x4)
            .padding(.top, Space.x3)
            .onSky()
        } second: {
            VStack(alignment: .leading, spacing: Space.x6) {
                NightDetails(plan: plan, number: night)
                NightsAfter(plan: plan, number: night) { selection = $0 }
                if !people.isEmpty { progress }
            }
            .padding(Space.x5)
            .ground()
        } footer: {
            if plan.khatma.status == .active, plan.schedule.next?.night == night {
                Button {
                    app.pray(plan)
                } label: {
                    IconLabel(plan.khatma.draft.kind.start, plan.khatma.draft.kind.icon)
                }
                .buttonStyle(.accent)
                .accessibilityIdentifier("khatma.pray")
                .padding(.horizontal, Space.x5)
                .padding(.vertical, Space.x3)
                .ground()
            }
        }
        .sensoryFeedback(.selection, trigger: selection)
    }

    @ViewBuilder private func status(_ plan: KhatmaPlan) -> some View {
        Group {
            switch plan.khatma.status {
            case .finished: IconLabel("khatma.finished", .iconCheck)
            case .paused: IconLabel("khatma.paused", .iconPause)
            case .active:
                Label {
                    Text(load(plan))
                } icon: {
                    Image(.iconQuran)
                }
            }
        }
        .anisText(.label)
        .foregroundStyle(Color(.anisOnSky))
    }

    private func load(_ plan: KhatmaPlan) -> LocalizedStringKey {
        let (draft, schedule) = (plan.khatma.draft, plan.schedule)
        if draft.kind == .daily {
            // After months without reading, a percentage would say nothing.
            let pages = app.index.pagesEach(from: schedule.position, to: draft.target, parts: schedule.nightsLeft)
            return draft.kind.pagesEach(pages)
        }
        let change = (Double(schedule.loadChange) / 100).formatted(.percent.sign(strategy: .always()))
        return "khatma.load \(change)"
    }

    private var progress: some View {
        VStack(alignment: .leading, spacing: Space.x3) {
            ForEach(people) { person in
                RowOrColumn(spacing: Space.x3) {
                    InitialBadge(name: person.name)
                    Text(verbatim: person.name).anisText(.body)
                    Spacer(minLength: 0)
                    HStack(spacing: Space.x3) {
                        Text(Double(person.percent) / 100, format: .percent).anisText(.label)
                        ProgressRing(percent: person.percent, side: 32)
                    }
                }
                .foregroundStyle(Color(.anisText))
                .accessibilityElement(children: .combine)
            }
        }
    }

    @ToolbarContentBuilder private func toolbar(_ plan: KhatmaPlan) -> some ToolbarContent {
        ToolbarItem {
            ShareLink(item: planText) {
                IconLabel("khatma.share", .iconShare)
            }
        }
        if plan.khatma.isEditable {
            ToolbarItem {
                Menu {
                    Button {
                        edits = true
                    } label: {
                        IconLabel("action.edit", .iconEdit)
                    }
                    if plan.khatma.status != .finished {
                        let isPaused = plan.khatma.status == .paused
                        Button {
                            change { try $0.khatmas.setPaused(plan.khatma.id, !isPaused, by: $1) }
                        } label: {
                            isPaused ? IconLabel("khatma.resume", .iconPlay) : IconLabel("khatma.pause", .iconPause)
                        }
                    }
                    Button(role: .destructive) {
                        asksToDelete = true
                    } label: {
                        IconLabel("action.delete", .iconTrash)
                    }
                } label: {
                    IconLabel("action.more", .iconMore)
                }
                .confirmationDialog(
                    "khatma.delete \(plan.khatma.draft.name)", isPresented: $asksToDelete, titleVisibility: .visible
                ) {
                    Button("action.delete", role: .destructive) {
                        dismiss()
                        change { try $0.khatmas.delete(plan.khatma.id, by: $1) }
                    }
                }
            }
        }
    }

    private func writePlan() {
        planText = plan.map { PlanText.write($0, index: app.index, locale: locale) } ?? ""
    }

    private func change(_ work: @escaping @Sendable (Library, Int64) throws -> Void) {
        guard let user = app.account?.id else { return }
        Task {
            do {
                try await app.write { try work($0, user) }
            } catch {
                failed = true
            }
        }
    }

    private func load() async {
        guard let id else {
            plan = try? await app.currentPlan()
            writePlan()
            return
        }
        guard let user = app.account?.id, let loaded = try? await app.plan(of: id) else {
            dismiss()
            onGone()
            return
        }
        plan = loaded
        writePlan()
        if loaded.khatma.isGroup {
            people = (try? await app.read { try $0.khatmas.people(of: id, for: user) }) ?? []
        }
    }
}

/// Everything about one night or day: where it starts and stops, its rak'at, and what to do with it.
private struct NightDetails: View {
    let plan: KhatmaPlan
    let number: Int

    @Environment(AppModel.self) private var app
    @Environment(\.locale) private var locale
    @State private var confirmedEnds: [Int] = []
    @State private var logs = false

    private var entry: Schedule.Entry { plan.schedule.nights[number - 1] }

    var body: some View {
        VStack(alignment: .leading, spacing: Space.x4) {
            VStack(alignment: .leading, spacing: Space.x1) {
                RowOrColumn(spacing: Space.x2) {
                    Text(plan.khatma.draft.kind.part(number))
                    Text(
                        plan.khatma.day(ofNight: number).formatted(
                            .dateTime.weekday(.wide).day().month(.wide), in: locale))
                }
                .anisText(.label)
                .foregroundStyle(Color(.anisTextMuted))
                Text(title).anisText(.title).foregroundStyle(Color(.anisText))
            }
            ViewThatFits(in: .horizontal) {
                HStack {
                    facts
                    Spacer()
                    actions
                }
                VStack(alignment: .leading, spacing: Space.x4) {
                    facts
                    actions
                }
            }
            if let night = entry.verses, !ends.isEmpty { ArchRow(start: night.start, ends: ends) }
        }
        .task(id: [number, app.changes]) { await loadConfirmed() }
        .sheet(isPresented: $logs) { NightLogSheet(plan: plan, night: number) }
    }

    @ViewBuilder private var facts: some View {
        if let night = entry.verses, !night.isEmpty {
            HStack(spacing: Space.x5) {
                NightFacts(night: night, rakaat: ends.count)
                if let minutes = plan.log(ofNight: number)?.minutes {
                    Label {
                        Countdown(seconds: Double(minutes * 60))
                    } icon: {
                        Image(.iconClock)
                    }
                    .anisText(.label)
                    .foregroundStyle(Color(.anisTextMuted))
                }
            }
        }
    }

    private var ends: [Int] {
        if plan.khatma.draft.kind == .daily { return [] }
        return entry.state == .recited ? confirmedEnds : entry.verses?.rakaaEnds ?? []
    }

    private var title: String {
        if let night = entry.verses, !night.isEmpty { return app.index.range(night, in: locale) }
        return String(localized: plan.khatma.draft.kind.name(of: entry.state))
    }

    @ViewBuilder private var actions: some View {
        if !plan.khatma.isExample, entry.state != .later, plan.khatma.status != .paused {
            Button {
                logs = true
            } label: {
                entry.state == .recited ? IconLabel("action.edit", .iconEdit) : IconLabel("night.log", .iconCheck)
            }
            .buttonStyle(.quiet)
            .accessibilityIdentifier("night.log")
        }
    }

    private func loadConfirmed() async {
        confirmedEnds = []
        guard entry.state == .recited, let user = app.account?.id else { return }
        let (khatma, night) = (plan.khatma.id, number)
        confirmedEnds =
            (try? await app.read { try $0.khatmas.rakaaEnds(ofNight: night, khatma: khatma, by: user) }) ?? []
    }
}

/// The two nights or days after the chosen one. The moons show the others. A tap chooses it, like its moon.
private struct NightsAfter: View {
    let plan: KhatmaPlan
    let number: Int
    let choose: (Int) -> Void

    @Environment(AppModel.self) private var app
    @Environment(\.locale) private var locale
    @ScaledMetric(relativeTo: .body) private var width: CGFloat = 28

    private var nights: [(night: Int, verses: Night)] {
        plan.schedule.nights.dropFirst(number).prefix(2).compactMap { entry in
            entry.verses.flatMap { $0.isEmpty ? nil : (entry.night, $0) }
        }
    }

    var body: some View {
        if !nights.isEmpty {
            VStack(alignment: .leading, spacing: 0) {
                Divider().overlay(Color(.anisOutline)).padding(.bottom, Space.x3)
                Text("night.after")
                    .anisText(.label)
                    .foregroundStyle(Color(.anisTextMuted))
                    .accessibilityAddTraits(.isHeader)
                ForEach(nights, id: \.night) { night, verses in
                    Button {
                        choose(night)
                    } label: {
                        row(night, verses)
                    }
                    .buttonStyle(.plain)
                    .accessibilityIdentifier("night.after.\(night)")
                }
            }
        }
    }

    private func row(_ night: Int, _ verses: Night) -> some View {
        let day = plan.khatma.day(ofNight: night).formatted(.dateTime.weekday(.abbreviated).day(), in: locale)
        return ViewThatFits(in: .horizontal) {
            HStack(spacing: Space.x2) {
                Text(night, format: .number).anisText(.label).frame(minWidth: width, alignment: .leading)
                Text(app.index.range(verses, in: locale)).anisText(.body)
                Spacer(minLength: Space.x2)
                Text(day).anisText(.caption).foregroundStyle(Color(.anisTextMuted))
            }
            VStack(alignment: .leading, spacing: Space.x1) {
                HStack(spacing: Space.x2) {
                    Text(night, format: .number).anisText(.label)
                    Text(day).anisText(.caption).foregroundStyle(Color(.anisTextMuted))
                }
                Text(app.index.range(verses, in: locale)).anisText(.body)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.vertical, Space.x2)
        }
        .foregroundStyle(Color(.anisText))
        .frame(minHeight: Size.touch)
        .contentShape(.rect)
    }
}

/// The plan as plain text, to send to the family.
enum PlanText {
    static func write(_ plan: KhatmaPlan, index: MushafIndex, locale: Locale) -> String {
        let nights = plan.schedule.nights.compactMap { entry -> String? in
            guard let night = entry.verses, !night.isEmpty else { return nil }
            let day = plan.khatma.day(ofNight: entry.night).formatted(.dateTime.day().month(), in: locale)
            let verses = index.range(night, in: locale)
            return plan.khatma.draft.kind == .daily
                ? String(localized: "share.day \(entry.night) \(day) \(verses)")
                : String(localized: "share.night \(entry.night) \(day) \(verses)")
        }
        let title = plan.khatma.isExample ? String(localized: "home.example") : plan.khatma.draft.name
        return ([title, ""] + nights + ["", String(localized: "share.footer")]).joined(separator: "\n")
    }
}
