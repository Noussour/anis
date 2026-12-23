import AnisCore
import SwiftUI

/// The app proposes, the person confirms (FR-057). Nothing is saved before.
struct SummaryView: View {
    let draft: PrayerDraft
    let goBack: () -> Void
    let close: () -> Void

    @Environment(AppModel.self) private var app
    @State private var plan: KhatmaPlan?
    @State private var rakaat: Int
    @State private var verse: Int
    @State private var minutes: Int
    @State private var asksToDiscard = false
    @State private var isGone = false
    @State private var failed = false
    @ScaledMetric(relativeTo: .title3) private var arch: CGFloat = 44

    private let text: PrayerText

    init(draft: PrayerDraft, goBack: @escaping () -> Void, close: @escaping () -> Void) {
        self.draft = draft
        self.goBack = goBack
        self.close = close
        let text = PrayerText(night: draft.night)
        self.text = text
        rakaat = draft.rakaat
        verse = max(text.end(after: draft.rakaat), draft.night.start + 1)
        minutes = draft.minutes
    }

    var body: some View {
        TwoPanes {
            arches.padding(Space.x5).readable()
        } second: {
            VStack(spacing: Space.x6) {
                if draft.khatmaID == nil {
                    Text("tarawih.exampleNotSaved")
                        .anisText(.body)
                        .foregroundStyle(Color(.anisTextMuted))
                        .multilineTextAlignment(.center)
                } else if let plan {
                    let limits = NightLimits(of: draft.nightNumber, khatma: plan.khatma, logs: plan.logs)
                    VStack(spacing: Space.x1) {
                        IconLabel("summary.lastVerse", .iconBookmark)
                            .anisText(.heading)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        VersePicker(
                            index: app.index, range: min(limits.start + 1, limits.end)...limits.end, verse: $verse)
                    }
                    MinutesStepper(minutes: $minutes)
                }
            }
            .padding(Space.x5)
            .readable()
        } footer: {
            VStack(spacing: Space.x2) {
                if draft.khatmaID == nil {
                    Button("action.done", action: close).buttonStyle(.accent)
                } else {
                    Button {
                        Task { await save() }
                    } label: {
                        IconLabel("night.save", .iconCheck)
                    }
                    .buttonStyle(.accent)
                    .disabled(rakaat == 0 || plan == nil)
                }
                Button {
                    goBack()
                } label: {
                    IconLabel("summary.back", .iconQuran)
                }.buttonStyle(.quiet)
            }
            .padding(.horizontal, Space.x5)
            .padding(.vertical, Space.x3)
            .background(Color(.anisBackground))
        }
        .foregroundStyle(Color(.anisText))
        .background(Color(.anisBackground))
        .navigationTitle("night.number \(draft.nightNumber)")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if draft.khatmaID != nil {
                ToolbarItem(placement: .cancellationAction) {
                    Button {
                        asksToDiscard = true
                    } label: {
                        IconLabel("summary.discard", .iconTrash)
                    }
                    .confirmationDialog(
                        "summary.discardTitle", isPresented: $asksToDiscard, titleVisibility: .visible
                    ) {
                        Button("summary.discard", role: .destructive, action: close)
                    } message: {
                        Text("summary.discardBody")
                    }
                }
            }
        }
        .task { await load() }
        .failureAlert($failed)
        // Nothing can be saved in a khatma that was deleted.
        .alert("summary.gone", isPresented: $isGone) {
            Button("action.close", role: .cancel, action: close)
        } message: {
            Text("summary.goneBody")
        }
    }

    /// One arch for each rak'a. A tap says how many were prayed.
    private var arches: some View {
        VStack(spacing: Space.x3) {
            Text("night.rakaat \(rakaat)").anisText(.heading).contentTransition(.numericText())
            LazyVGrid(
                columns: [GridItem(.adaptive(minimum: min(arch, 72) + Space.x1), spacing: Space.x2)], spacing: Space.x3
            ) {
                ForEach(1...text.rakaat, id: \.self) { number in
                    let isDone = number <= rakaat
                    Button {
                        // A second tap on the last arch takes it away.
                        rakaat = number == rakaat ? number - 1 : number
                        verse = max(text.end(after: rakaat), draft.night.start + 1)
                    } label: {
                        Text(number, format: .number)
                            .anisText(.heading)
                            .dynamicTypeSize(...DynamicTypeSize.accessibility1)
                            .foregroundStyle(isDone ? Color(.anisOnAccent) : Color(.anisTextMuted))
                            .padding(.top, Space.x2)
                            .frame(width: min(arch, 72), height: min(arch, 72) + 10)
                            .background(isDone ? Color(.anisAccent) : Color(.anisSurfaceTint), in: Arch())
                            .frame(minWidth: Size.touch)
                            .contentShape(.rect)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(Text("rakaa.number \(number)"))
                    .accessibilityAddTraits(isDone ? .isSelected : [])
                }
            }
        }
        .motion(Motion.quick, value: rakaat)
        .sensoryFeedback(.selection, trigger: rakaat)
    }

    private func load() async {
        guard let khatma = draft.khatmaID else { return }
        do {
            guard let found = try await app.plan(of: khatma) else {
                isGone = true
                return
            }
            let limits = NightLimits(of: draft.nightNumber, khatma: found.khatma, logs: found.logs)
            verse = verse.clamped(to: min(limits.start + 1, limits.end)...limits.end)
            plan = found
        } catch {
            failed = true
        }
    }

    private func save() async {
        guard let khatma = draft.khatmaID, let user = app.account?.id else { return }
        let (night, verse, minutes) = (draft.nightNumber, verse, minutes)
        let ends = text.confirmedEnds(rakaat: rakaat, end: verse)
        do {
            try await app.write {
                try $0.khatmas.logNight(
                    night, of: khatma, by: user, end: verse, minutes: minutes == 0 ? nil : minutes, rakaaEnds: ends)
            }
            close()
        } catch {
            failed = true
        }
    }
}
