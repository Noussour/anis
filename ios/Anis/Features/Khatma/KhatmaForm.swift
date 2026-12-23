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

    init(khatma: Khatma?) {
        self.khatma = khatma
        draft =
            khatma?.draft
            ?? KhatmaDraft(name: String(localized: "khatma.defaultName"), firstEvening: .tonight, target: 0)
    }

    var body: some View {
        NavigationStack {
            AnisForm {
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
                    stepper("khatma.nights", .iconMoon, $draft.nights, KhatmaDraft.nightRange, step: 1)
                    problem(.nights)
                    stepper("khatma.rakaat", .iconArch, $draft.rakaat, KhatmaDraft.rakaatRange, step: 2)
                }
                Section {
                    if logs.isEmpty { surahPicker("khatma.from", $fromSurah) }
                    surahPicker("khatma.to", $toSurah)
                    problem(.range)
                } footer: {
                    if let pages { Text("khatma.pagesEachNight \(pages)").anisText(.caption) }
                }
                Section {
                    TextField(
                        "khatma.note", text: $draft.note,
                        prompt: Text("khatma.note").foregroundStyle(Color(.anisTextMuted)), axis: .vertical)
                }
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
        if let problem = problems[field] { ProblemText(problem: problem) }
    }

    private var pages: Int? {
        guard draft.target > draft.start else { return nil }
        let count = app.index.lastPage(ofVerse: draft.target) - app.index.firstPage(ofVerse: draft.start + 1) + 1
        return (count + draft.nights - 1) / draft.nights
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
            HStack {
                IconLabel(title, icon)
                Spacer(minLength: Space.x2)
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

    var body: some View {
        Label {
            Text(problem.text)
        } icon: {
            Image(.iconWarning)
        }
        .anisText(.caption)
        .foregroundStyle(Color(.anisDanger))
    }
}
