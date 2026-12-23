import AnisCore
import SwiftUI

/// What to recite tonight, and the one button.
struct Tonight: View {
    let state: HomeView.State
    let onSky: Bool
    let createKhatma: () -> Void

    @Environment(AppModel.self) private var app

    var body: some View {
        VStack(alignment: .leading, spacing: Space.x3) {
            switch state {
            case .loading:
                // The place of a line and a button, so that nothing jumps.
                Color.clear.frame(height: 2 * Size.touch)
            case .failed:
                Text("failure.action").anisText(.body)
            case .ready(let plan):
                if app.waitingDraft != nil {
                    Text("home.waiting").anisText(.heading)
                    Button("home.confirm") { app.tarawih = app.waitingDraft.map(TarawihEntry.confirm) }
                        .buttonStyle(.accent)
                        .accessibilityIdentifier("home.confirm")
                } else if let plan, let next = plan.schedule.next {
                    if let night = next.verses, !night.isEmpty {
                        NightSummary(night: night, rakaat: night.rakaaEnds.count, onSky: onSky)
                        Button {
                            app.pray(plan)
                        } label: {
                            IconLabel("home.pray", .iconArch)
                        }
                        .buttonStyle(.accent)
                        .accessibilityIdentifier("home.pray")
                    } else {
                        Text(Schedule.State.free.name).anisText(.heading)
                    }
                } else {
                    Text(plan == nil ? "khatmas.first" : "khatma.over").anisText(.heading)
                    Button(action: createKhatma) { IconLabel("khatmas.new", .iconPlus) }.buttonStyle(.accent)
                        .accessibilityIdentifier("home.create")
                }
            }
        }
        .foregroundStyle(onSky ? Color(.anisOnSky) : Color(.anisText))
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// The nights around tonight. They open the whole month.
struct NightsRow: View {
    let plan: KhatmaPlan
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        NavigationLink {
            KhatmaView(id: plan.khatma.isExample ? nil : plan.khatma.id)
        } label: {
            let nights = plan.schedule.nights(aroundNext: typeSize.isAccessibilitySize ? 3 : 7)
            let hasTicks = nights.contains { $0.state == .recited }
            HStack(alignment: .top, spacing: 0) {
                ForEach(nights) { entry in
                    let isNext = entry.state == .next
                    VStack(spacing: 2) {
                        NightMoon(
                            state: entry.state, phase: Moon(evening: plan.khatma.day(ofNight: entry.night)).phase)
                        Text(entry.night, format: .number)
                            .anisText(isNext ? .label : .caption)
                            .foregroundStyle(isNext ? Color(.anisAccentText) : Color(.anisTextMuted))
                        if hasTicks {
                            Image(.iconCheck)
                                .resizable()
                                .frame(width: 14, height: 14)
                                .foregroundStyle(Color(.anisPrimary))
                                .opacity(entry.state == .recited ? 1 : 0)
                        }
                    }
                    .frame(maxWidth: .infinity)
                }
            }
            .padding(.bottom, Space.x3)
            .contentShape(.rect)
            .hoverEffect()
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text("home.month"))
        .accessibilityAddTraits(.isButton)
        .accessibilityIdentifier("home.month")
    }
}
