import AnisCore
import SwiftUI

struct KhatmaForm: View {
    /// Nil to create one.
    let khatma: Khatma?

    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @Environment(\.locale) private var locale
    @State private var draft: KhatmaDraft
    @State private var fromSurah = 1
    @State private var toSurah = 114
    @State private var groups: [KhatmaGroup] = []
    @State private var logs: [NightLog] = []
    @State private var failed = false
    @ScaledMetric(relativeTo: .footnote) private var lengthWidth: CGFloat = 92

    init(khatma: Khatma?) {
        self.khatma = khatma
        draft =
            khatma?.draft
            ?? KhatmaDraft(
                name: KhatmaKind.usualToday.defaultName, kind: .usualToday, firstEvening: KhatmaKind.usualToday.today,
                target: 0)
    }

    var body: some View {
        NavigationStack {
            SceneList { _ in
                AnisForm {
                    // What was recited belongs to its kind.
                    if logs.isEmpty { kinds }
                    Section {
                        TextField("khatma.name", text: $draft.name)
                        problem(.name)
                        if khatma == nil, !groups.isEmpty { groupPicker }
                    }
                    Section {
                        DatePicker(selection: firstEvening, displayedComponents: .date) {
                            IconLabel("khatma.firstEvening", .iconCalendar)
                        }
                        .environment(\.timeZone, .gmt)
                        if draft.kind == .daily {
                            lengths
                            stepper("khatma.days", .iconSun, $draft.nights, draft.kind.nightRange, step: 1)
                            problem(.nights)
                        } else {
                            stepper("khatma.nights", .iconMoon, $draft.nights, draft.kind.nightRange, step: 1)
                            problem(.nights)
                            stepper("khatma.rakaat", .iconArch, $draft.rakaat, draft.kind.rakaatRange, step: 2)
                        }
                    }
                    Section {
                        if logs.isEmpty { surahPicker("khatma.from", $fromSurah) }
                        surahPicker("khatma.to", $toSurah)
                        problem(.range)
                    } footer: {
                        if let pages { Text(draft.kind.pagesEach(pages)).anisText(.caption) }
                    }
                    Section {
                        TextField(
                            "khatma.note", text: $draft.note,
                            prompt: Text("khatma.note").foregroundStyle(Color(.anisTextMuted)), axis: .vertical)
                    }
                }
            } picture: {
                Image(.artEmptyKhatma).resizable().scaledToFit().frame(height: 200).starry(210)
            }
            .navigationTitle(khatma == nil ? "khatmas.new" : "action.edit")
            .navigationBarTitleDisplayMode(.inline)
            .saveToolbar(canSave: problems.isEmpty) { await save() }
            .onChange(of: fromSurah) { draft.start = app.index.surahs[fromSurah - 1].start }
            .onChange(of: toSurah) { draft.target = app.index.surahs[toSurah - 1].end }
        }
        .task { await load() }
        .failureAlert($failed)
    }

    private var problems: [KhatmaDraft.Field: Problem] {
        draft.problems(logs: logs, savedNights: khatma?.draft.nights)
    }

    @ViewBuilder private func problem(_ field: KhatmaDraft.Field) -> some View {
        if let problem = problems[field] { ProblemText(problem: problem, kind: draft.kind) }
    }

    private var pages: Int? {
        guard draft.target > draft.start else { return nil }
        return app.index.pagesEach(from: draft.start, to: draft.target, parts: draft.nights)
    }

    /// The first choice, because it decides the others.
    private var kinds: some View {
        Section {
            RowOrColumn(alignment: .top, spacing: Space.x2) {
                ForEach(KhatmaKind.allCases, id: \.self) { kind in
                    Button {
                        choose(kind)
                    } label: {
                        TileLabel(kind.name, kind.icon, isSelected: draft.kind == kind)
                    }
                    .buttonStyle(.plain)
                    .accessibilityIdentifier("form.kind.\(kind.rawValue)")
                }
            }
            .listRowBackground(Color.clear)
        }
        .sensoryFeedback(.selection, trigger: draft.kind)
    }

    /// What the person already wrote stays. Only values that were proposed change.
    private func choose(_ kind: KhatmaKind) {
        guard kind != draft.kind else { return }
        if draft.name == draft.kind.defaultName { draft.name = kind.defaultName }
        if draft.firstEvening == draft.kind.today { draft.firstEvening = kind.today }
        draft.change(to: kind)
    }

    /// The usual lengths of a daily khatma. The stepper below gives any other one.
    private var lengths: some View {
        LazyVGrid(columns: [GridItem(.adaptive(minimum: lengthWidth), spacing: Space.x2)], spacing: Space.x2) {
            ForEach(Self.usualLengths, id: \.days) { length in
                let isSelected = draft.nights == length.days
                Button {
                    draft.nights = length.days
                } label: {
                    Text(verbatim: name(of: length.parts))
                        .anisText(.caption)
                        .lineLimit(1)
                        .foregroundStyle(isSelected ? Color(.anisOnPrimary) : Color(.anisText))
                        .frame(maxWidth: .infinity, minHeight: Size.touch)
                        .background(isSelected ? Color(.anisPrimary) : Color(.anisSurfaceTint), in: .capsule)
                        .contentShape(.capsule)
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(isSelected ? .isSelected : [])
            }
        }
    }

    private struct Length {
        let days: Int
        let parts: DateComponents
    }

    private static let usualLengths = [
        Length(days: 7, parts: DateComponents(weekOfMonth: 1)), Length(days: 30, parts: DateComponents(month: 1)),
        Length(days: 90, parts: DateComponents(month: 3)), Length(days: 180, parts: DateComponents(month: 6)),
        Length(days: 365, parts: DateComponents(year: 1)),
    ]

    /// The phone knows the plurals of each language.
    private func name(of length: DateComponents) -> String {
        var calendar = Calendar(identifier: .gregorian)
        calendar.locale = locale
        let formatter = DateComponentsFormatter()
        formatter.calendar = calendar
        formatter.unitsStyle = .full
        formatter.allowedUnits = [.weekOfMonth, .month, .year]
        return formatter.string(from: length) ?? ""
    }

    /// A day has no time zone, so the picker works in UTC.
    private var firstEvening: Binding<Date> {
        Binding {
            draft.firstEvening.startInUTC
        } set: {
            draft.firstEvening = Day($0, secondsFromUTC: 0)
        }
    }

    private var groupPicker: some View {
        Picker(selection: $draft.groupID) {
            Text("khatma.alone").tag(Int64?.none)
            ForEach(groups) { Text(verbatim: $0.name).tag(Int64?.some($0.id)) }
        } label: {
            IconLabel("khatma.group", .iconGroup)
        }
    }

    private func stepper(
        _ title: LocalizedStringKey, _ icon: ImageResource, _ value: Binding<Int>, _ range: ClosedRange<Int>, step: Int
    ) -> some View {
        Stepper(value: value, in: range, step: step) {
            RowOrColumn(spacing: Space.x2) {
                IconLabel(title, icon)
                Spacer(minLength: 0)
                Text(value.wrappedValue, format: .number).anisText(.heading)
            }
        }
    }

    private func surahPicker(_ title: LocalizedStringKey, _ selection: Binding<Int>) -> some View {
        Picker(title, selection: selection) {
            ForEach(app.index.surahs) { surah in
                Text(verbatim: "\(surah.number.formatted(.number.locale(locale))). \(surah.name(in: locale))")
                    .tag(surah.number)
            }
        }
        .pickerStyle(.navigationLink)
    }

    private func load() async {
        if khatma == nil {
            draft.target = app.index.verses
        } else {
            fromSurah = app.index.surah(ofVerse: draft.start + 1).number
            toSurah = app.index.surah(ofVerse: draft.target).number
        }
        guard let user = app.account?.id else { return }
        let id = khatma?.id
        if let id {
            logs = (try? await app.read { try $0.khatmas.everyonesLogs(of: id, for: user) }) ?? []
        } else {
            groups = ((try? await app.read { try $0.groups.all(for: user) }) ?? []).filter(\.leads)
        }
    }

    private func save() async {
        guard let user = app.account?.id else { return }
        let (draft, id) = (draft, khatma?.id)
        do {
            try await app.write { library in
                if let id {
                    try library.khatmas.update(id, with: draft, by: user)
                } else {
                    _ = try library.khatmas.create(draft, by: user)
                }
            }
            dismiss()
        } catch {
            failed = true
        }
    }
}

/// Why a value is refused, under its field.
struct ProblemText: View {
    let problem: Problem
    var kind = KhatmaKind.tarawih

    var body: some View {
        Label {
            Text(problem == .nightsAlreadyRecited && kind == .daily ? "problem.daysAlreadyRead" : problem.text)
        } icon: {
            Image(.iconWarning)
        }
        .anisText(.caption)
        .foregroundStyle(Color(.anisDanger))
    }
}
