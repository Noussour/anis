import AnisCore
import SwiftUI

/// Where did you stop? The wheels only offer verses that fit this night.
struct NightLogSheet: View {
    let plan: KhatmaPlan
    let night: Int

    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @State private var verse: Int
    @State private var minutes: Int
    @State private var asksToDelete = false
    @State private var failed = false

    private let limits: NightLimits

    init(plan: KhatmaPlan, night: Int) {
        self.plan = plan
        self.night = night
        limits = NightLimits(of: night, khatma: plan.khatma, logs: plan.logs)
        let log = plan.log(ofNight: night)
        verse = limits.proposal(logged: log?.end, planned: plan.schedule.nights[night - 1].verses?.end)
        minutes = log?.minutes ?? 0
    }

    var body: some View {
        NavigationStack {
            AnisForm {
                Section {
                    VersePicker(index: app.index, range: min(limits.start + 1, limits.end)...limits.end, verse: $verse)
                }
                MinutesStepper(minutes: $minutes)
                if plan.log(ofNight: night) != nil { deletion }
            }
            .listSectionSpacing(Space.x3)  // The last row is whole in the medium sheet.
            .navigationTitle("night.where")
            .navigationBarTitleDisplayMode(.inline)
            .saveToolbar { await save() }
        }
        .presentationDetents([.medium, .large])
        .failureAlert($failed)
    }

    private var deletion: some View {
        Section {
            Button(role: .destructive) {
                asksToDelete = true
            } label: {
                IconLabel("action.delete", .iconTrash)
            }
            .foregroundStyle(Color(.anisDanger))
            .accessibilityIdentifier("night.delete")
            .confirmationDialog("night.delete", isPresented: $asksToDelete, titleVisibility: .visible) {
                Button("action.delete", role: .destructive) { Task { await delete() } }
                    .accessibilityIdentifier("night.deleteNow")
            } message: {
                Text("night.deleteBody")
            }
        }
    }

    private func delete() async {
        guard let user = app.account?.id else { return }
        let (khatma, night) = (plan.khatma.id, night)
        do {
            try await app.write { try $0.khatmas.deleteNight(night, of: khatma, by: user) }
            dismiss()
        } catch {
            failed = true
        }
    }

    private func save() async {
        guard let user = app.account?.id else { return }
        let (khatma, night, verse, minutes) = (plan.khatma.id, night, verse, minutes)
        do {
            try await app.write {
                try $0.khatmas.correctNight(
                    night, of: khatma, by: user, end: verse, minutes: minutes == 0 ? nil : minutes)
            }
            dismiss()
        } catch {
            failed = true
        }
    }
}

struct MinutesStepper: View {
    @Binding var minutes: Int
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        if typeSize.isAccessibilitySize {
            // The buttons under the word, which needs the whole width.
            VStack(alignment: .leading, spacing: Space.x3) {
                label.accessibilityHidden(true)
                stepper.labelsHidden()
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        } else {
            stepper
        }
    }

    private var stepper: some View { Stepper(value: $minutes, in: NightLimits.minutes, step: 5) { label } }

    private var label: some View {
        Label {
            if minutes == 0 { Text("night.minutes") } else { Countdown(seconds: Double(minutes * 60)) }
        } icon: {
            Image(.iconClock)
        }
        .anisText(.body)
    }
}

/// Two wheels: the surah, then the verse.
struct VersePicker: View {
    let index: MushafIndex
    /// Verses that may be chosen, by their place in the mushaf.
    let range: ClosedRange<Int>
    @Binding var verse: Int
    /// Which end of a surah is proposed when the person changes it.
    var opensAtEnd = true

    @Environment(\.locale) private var locale

    var body: some View {
        let surah = index.surah(ofVerse: verse)
        HStack(spacing: 0) {
            Picker("night.surah", selection: surahNumber) {
                ForEach(index.surahs.filter { $0.end >= range.lowerBound && $0.firstVerse <= range.upperBound }) {
                    surah in
                    Text(verbatim: surah.name(in: locale)).tag(surah.number)
                }
            }
            .frame(maxWidth: .infinity)
            Picker("night.verse", selection: $verse) {
                ForEach(max(surah.firstVerse, range.lowerBound)...min(surah.end, range.upperBound), id: \.self) {
                    verse in
                    Text(verse - surah.start, format: .number).tag(verse)
                }
            }
            .frame(width: 96)
        }
        .pickerStyle(.wheel)
        .frame(height: 170)
    }

    private var surahNumber: Binding<Int> {
        Binding {
            index.surah(ofVerse: verse).number
        } set: { number in
            let surah = index.surahs[number - 1]
            verse = (opensAtEnd ? surah.end : surah.firstVerse).clamped(to: range)
        }
    }
}

extension View {
    /// Cancel and save, as in every sheet of the system.
    func saveToolbar(canSave: Bool = true, save: @escaping () async -> Void) -> some View {
        modifier(SaveToolbar(canSave: canSave, save: save))
    }
}

private struct SaveToolbar: ViewModifier {
    let canSave: Bool
    let save: () async -> Void
    @Environment(\.dismiss) private var dismiss
    @State private var isSaving = false

    func body(content: Content) -> some View {
        content.toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button {
                    dismiss()
                } label: {
                    IconLabel("action.cancel", .iconClose)
                }
            }
            ToolbarItem(placement: .confirmationAction) {
                Button {
                    isSaving = true
                    Task {
                        await save()
                        isSaving = false
                    }
                } label: {
                    IconLabel("action.save", .iconCheck)
                }
                .disabled(!canSave || isSaving)
                .accessibilityIdentifier("form.save")
            }
        }
        .interactiveDismissDisabled(isSaving)
    }
}
