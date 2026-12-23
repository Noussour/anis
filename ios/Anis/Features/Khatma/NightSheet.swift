import AnisCore
import SwiftUI

/// Everything about one night: where it starts and stops, its rak'at, and what to do with it.
struct NightSheet: View {
    let plan: KhatmaPlan
    let number: Int
    let pray: () -> Void

    @Environment(AppModel.self) private var app
    @Environment(\.locale) private var locale
    @Environment(\.dismiss) private var dismiss
    @Environment(\.verticalSizeClass) private var height
    @State private var confirmedEnds: [Int] = []
    @State private var logs = false

    private var entry: Schedule.Entry { plan.schedule.nights[number - 1] }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: Space.x4) {
                    VStack(alignment: .leading, spacing: Space.x1) {
                        Text(
                            plan.khatma.day(ofNight: number).formatted(
                                .dateTime.weekday(.wide).day().month(.wide), in: locale)
                        )
                        .anisText(.caption)
                        .foregroundStyle(Color(.anisTextMuted))
                        if let night = entry.verses, !night.isEmpty {
                            NightSummary(night: night, rakaat: ends.count)
                        } else {
                            Text(entry.state.name).anisText(.heading)
                        }
                        if let minutes = plan.log(ofNight: number)?.minutes {
                            Label {
                                Countdown(seconds: Double(minutes * 60))
                            } icon: {
                                Image(.iconClock)
                            }
                            .anisText(.caption)
                            .foregroundStyle(Color(.anisTextMuted))
                        }
                    }
                    actions
                    if let night = entry.verses, !ends.isEmpty { ArchRow(start: night.start, ends: ends) }
                }
                .padding(Space.x5)
                .readable()
            }
            .scrollBounceBehavior(.basedOnSize)
            // In a low window the sheet fills the screen. Elsewhere it keeps the glass of the system.
            .background { if height == .compact { Color(.anisBackground).ignoresSafeArea() } }
            .foregroundStyle(Color(.anisText))
            .navigationTitle("night.number \(number)")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button {
                        dismiss()
                    } label: {
                        IconLabel("action.close", .iconClose)
                    }
                }
            }
        }
        .presentationDetents([.medium, .large])
        .task(id: app.changes) { await loadConfirmed() }
        .sheet(isPresented: $logs) { NightLogSheet(plan: plan, night: number) }
    }

    private var ends: [Int] { entry.state == .recited ? confirmedEnds : entry.verses?.rakaaEnds ?? [] }

    @ViewBuilder private var actions: some View {
        if plan.khatma.status == .active, entry.state == .next, entry.verses?.isEmpty == false {
            Button(action: pray) { IconLabel("home.pray", .iconArch) }.buttonStyle(.accent)
        }
        if !plan.khatma.isExample, entry.state != .later, plan.khatma.status != .paused {
            Button {
                logs = true
            } label: {
                entry.state == .recited ? IconLabel("action.edit", .iconEdit) : IconLabel("night.log", .iconCheck)
            }
            .buttonStyle(.quiet)
            .frame(maxWidth: .infinity)
        }
    }

    private func loadConfirmed() async {
        guard entry.state == .recited, let user = app.account?.id else { return }
        let (khatma, night) = (plan.khatma.id, number)
        confirmedEnds =
            (try? await app.read { try $0.khatmas.rakaaEnds(ofNight: night, khatma: khatma, by: user) }) ?? []
    }
}
