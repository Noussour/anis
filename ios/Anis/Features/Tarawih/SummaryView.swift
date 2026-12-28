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
    @ScaledMetric(relativeTo: .title3) private var arch: CGFloat = 52
    /// What the person says about each surah: by heart or not.
    @State private var byHeart: [Int: Bool] = [:]
    @Environment(\.locale) private var locale

    private let text: PrayerText

    init(draft: PrayerDraft, goBack: @escaping () -> Void, close: @escaping () -> Void) {
        self.draft = draft
        self.goBack = goBack
        self.close = close
        let text = PrayerText(night: draft.night)
        self.text = text
        rakaat = draft.rakaat
        let end = draft.kind == .daily ? draft.readUntil : text.end(after: draft.rakaat)
        verse = max(end, draft.night.start + 1)
        minutes = draft.minutes
    }

    var body: some View {
        TwoPanes {
            Group {
                if draft.kind == .tarawih, !isChosen { arches } else { lastVerse }
            }
            .padding(Space.x5)
            .readable()
        } second: {
            VStack(spacing: Space.x6) {
                if draft.kind == .tarawih, !isChosen { lastVerse }
                if draft.khatmaID != nil, plan != nil { MinutesStepper(minutes: $minutes) }
            }
            .padding(Space.x5)
            .readable()
        } footer: {
            VStack(spacing: Space.x2) {
                if draft.khatmaID == nil {
                    Button("action.done") { Task { await finish() } }
                        .buttonStyle(.accent)
                        .accessibilityIdentifier("summary.done")
                } else {
                    Button {
                        Task { await save() }
                    } label: {
                        IconLabel("action.save", .iconCheck)
                    }
                    .buttonStyle(.accent)
                    .disabled(draft.kind == .tarawih && rakaat == 0 || plan == nil)
                    .accessibilityIdentifier("summary.save")
                }
                Button {
                    goBack()
                } label: {
                    IconLabel("summary.back", .iconQuran)
                }.buttonStyle(.quiet).accessibilityIdentifier("summary.back")
            }
            .padding(.horizontal, Space.x5)
            .padding(.vertical, Space.x3)
            .background(Color(.anisBackground))
        }
        .foregroundStyle(Color(.anisText))
        .background(Color(.anisBackground))
        .navigationTitle(isChosen ? "" : draft.kind.part(draft.nightNumber))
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

    /// Verses that the person chose belong to no khatma, so there is nothing to confirm.
    private var isChosen: Bool { draft.night.rakaaStarts != nil }

    @ViewBuilder private var lastVerse: some View {
        if draft.khatmaID == nil, !surahs.isEmpty {
            questions
        } else if draft.khatmaID == nil {
            Text(notSaved)
                .anisText(.body)
                .foregroundStyle(Color(.anisTextMuted))
                .multilineTextAlignment(.center)
                .frame(maxWidth: .infinity)
        } else if let plan {
            let limits = NightLimits(of: draft.nightNumber, khatma: plan.khatma, logs: plan.logs)
            VStack(spacing: Space.x1) {
                IconLabel("summary.lastVerse", .iconBookmark)
                    .anisText(.heading)
                    .frame(maxWidth: .infinity, alignment: .leading)
                VersePicker(index: app.index, range: min(limits.start + 1, limits.end)...limits.end, verse: $verse)
            }
        }
    }

    /// The whole surahs of an everyday prayer, or the ones recited instead.
    private var surahs: [Surah] {
        if draft.heard != nil { return draft.surahsHeard(in: app.index) }
        guard isChosen, !draft.night.isAnywhere else { return [] }
        return draft.night.parts.compactMap(app.index.surah(filling:))
    }

    private var notSaved: LocalizedStringKey {
        guard isChosen else { return "tarawih.exampleNotSaved" }
        guard draft.night.isAnywhere, !draft.isEveryday, draft.row > 0 else { return "verses.notSaved" }
        return "verses.next \(app.index.name(ofVerse: min(draft.row + 1, app.index.verses), in: locale))"
    }

    /// The person can leave without an answer. The answers choose the surahs of the next prayers.
    private var questions: some View {
        VStack(spacing: Space.x5) {
            Text("recall.question").anisText(.title)
            ForEach(surahs) { surah in
                VStack(spacing: Space.x3) {
                    Text(verbatim: surah.name(in: locale)).anisText(.heading)
                    RowOrColumn(spacing: Space.x3) {
                        answer(surah, true, "recall.byHeart")
                        answer(surah, false, "recall.withText")
                    }
                }
                .accessibilityElement(children: .contain)
            }
            Text("recall.why").anisText(.caption).foregroundStyle(Color(.anisTextMuted))
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity)
        .sensoryFeedback(.selection, trigger: byHeart)
    }

    private func answer(_ surah: Surah, _ value: Bool, _ title: LocalizedStringKey) -> some View {
        let isSelected = byHeart[surah.number] == value
        return Button {
            byHeart[surah.number] = isSelected ? nil : value
        } label: {
            Text(title)
                .anisText(.label)
                .foregroundStyle(isSelected ? Color(.anisOnPrimary) : Color(.anisText))
                .frame(maxWidth: .infinity, minHeight: Size.touch + Space.x2)
                .background(isSelected ? Color(.anisPrimary) : Color(.anisSurfaceTint), in: .capsule)
                .contentShape(.capsule)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }

    /// One arch for each rak'a. A tap says how many were prayed.
    private var arches: some View {
        VStack(spacing: Space.x4) {
            Text("night.rakaat \(rakaat)").anisText(.title).contentTransition(.numericText())
            LazyVGrid(
                columns: [GridItem(.adaptive(minimum: min(arch, 76) + Space.x1), spacing: Space.x2)], spacing: Space.x3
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
                            .padding(.top, Space.x3)
                            .frame(width: min(arch, 76), height: min(arch, 76) + 12)
                            .background(isDone ? Color(.anisAccent) : Color(.anisSurfaceTint), in: Arch())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(Text("rakaa.number \(number)"))
                    .accessibilityAddTraits(isDone ? .isSelected : [])
                    .accessibilityIdentifier("summary.rakaa.\(number)")
                }
            }
        }
        .motion(Motion.quick, value: rakaat)
        .sensoryFeedback(.selection, trigger: rakaat)
    }

    /// The surahs on the screen until the end, and the ones with an answer, were recited.
    private func finish() async {
        let reached = text.rows[min(draft.row, text.rows.count - 1)].rakaa
        let seen =
            draft.heard == nil
            ? draft.night.parts.prefix(reached).compactMap(app.index.surah(filling:)).map(\.number)
            : surahs.map(\.number)
        let recited = surahs.map(\.number).filter { seen.contains($0) || byHeart[$0] != nil }
        guard !recited.isEmpty else { return close() }
        let (user, answers) = (app.account?.id, byHeart)
        do {
            try await app.write { try $0.recalls.rate(recited, byHeart: answers, of: user, at: .now) }
            close()
        } catch {
            failed = true
        }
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
        let ends = draft.kind == .daily ? [] : text.confirmedEnds(rakaat: rakaat, end: verse)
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
