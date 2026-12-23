import AnisCore
import SwiftUI

/// One khatma: its month as moons, then the same nights in words. A night opens over them.
struct KhatmaView: View {
    /// Nil for the example plan of a guest.
    let id: Int64?
    /// The khatma was deleted, or its group is no longer shared.
    var onGone: () -> Void = {}

    @Environment(AppModel.self) private var app
    @Environment(\.locale) private var locale
    @Environment(\.dismiss) private var dismiss
    @State private var plan: KhatmaPlan?
    @State private var people: [MemberProgress] = []
    @State private var selection: Schedule.Entry?
    @State private var prays = false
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
        .navigationBarTitleDisplayMode(.inline)
        .background { Color(.anisBackground).ignoresSafeArea() }
        .toolbar { if let plan { toolbar(plan) } }
        .task(id: app.changes) { await load() }
        .sheet(isPresented: $edits) { if let plan { KhatmaForm(khatma: plan.khatma) } }
        .failureAlert($failed)
    }

    private func content(_ plan: KhatmaPlan) -> some View {
        TwoPanes {
            VStack(alignment: .leading, spacing: Space.x4) {
                // Two percent more is less than half a page, so it is not worth saying.
                if plan.khatma.status != .active || abs(plan.schedule.loadChange) >= 3 { status(plan) }
                MoonGrid(khatma: plan.khatma, nights: plan.schedule.nights) { selection = $0 }
                if !people.isEmpty { progress }
            }
            .padding(.horizontal, Space.x5)
            .padding(.vertical, Space.x2)
            .readable()
        } second: {
            NightList(plan: plan) { selection = $0 }
                .padding(.horizontal, Space.x5)
                .padding(.bottom, Space.x5)
                .readable()
        }
        .sensoryFeedback(.selection, trigger: selection)
        .sheet(item: $selection) {
            // The prayer opens over the whole app, so the sheet has to be gone first.
            if prays {
                prays = false
                app.pray(plan)
            }
        } content: { entry in
            NightSheet(plan: plan, number: entry.night) {
                prays = true
                selection = nil
            }
        }
    }

    @ViewBuilder private func status(_ plan: KhatmaPlan) -> some View {
        Group {
            switch plan.khatma.status {
            case .finished: IconLabel("khatma.finished", .iconCheck)
            case .paused: IconLabel("khatma.paused", .iconPause)
            case .active:
                Label {
                    Text(
                        "khatma.load \((Double(plan.schedule.loadChange) / 100).formatted(.percent.sign(strategy: .always())))"
                    )
                } icon: {
                    Image(.iconQuran)
                }
            }
        }
        .anisText(.caption)
        .foregroundStyle(Color(.anisTextMuted))
    }

    private var progress: some View {
        VStack(alignment: .leading, spacing: Space.x2) {
            ForEach(people) { person in
                RowOrColumn(spacing: Space.x3) {
                    InitialBadge(name: person.name)
                    Text(verbatim: person.name).anisText(.label)
                    Spacer(minLength: 0)
                    HStack(spacing: Space.x3) {
                        Text(Double(person.percent) / 100, format: .percent).anisText(.caption)
                        ProgressRing(percent: person.percent, side: 24)
                    }
                }
                .foregroundStyle(Color(.anisText))
                .accessibilityElement(children: .combine)
            }
        }
    }

    @ToolbarContentBuilder private func toolbar(_ plan: KhatmaPlan) -> some ToolbarContent {
        ToolbarItem {
            ShareLink(item: PlanText.write(plan, index: app.index, locale: locale)) {
                IconLabel("action.share", .iconShare)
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
            return
        }
        guard let user = app.account?.id, let loaded = try? await app.plan(of: id) else {
            dismiss()
            onGone()
            return
        }
        plan = loaded
        if loaded.khatma.isGroup {
            people = (try? await app.read { try $0.khatmas.people(of: id, for: user) }) ?? []
        }
    }
}

/// The plan as plain text, to send to the family.
enum PlanText {
    static func write(_ plan: KhatmaPlan, index: MushafIndex, locale: Locale) -> String {
        let nights = plan.schedule.nights.compactMap { entry -> String? in
            guard let night = entry.verses, !night.isEmpty else { return nil }
            let day = plan.khatma.day(ofNight: entry.night).formatted(.dateTime.day().month(), in: locale)
            return "\(entry.night.formatted(.number.locale(locale))). \(day): \(index.range(night, in: locale))"
        }
        let title = plan.khatma.isExample ? String(localized: "home.example") : plan.khatma.draft.name
        return ([title, ""] + nights + ["", String(localized: "share.footer")]).joined(separator: "\n")
    }
}
