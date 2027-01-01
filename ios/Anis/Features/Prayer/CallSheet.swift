import AnisCore
import SwiftUI

/// How a prayer is announced, and how long before it the phone reminds of it (FR-066). With several calls, one choice
/// is for all of them. The phone itself decides if a sound is heard or felt, with its silent mode.
struct CallSheet: View {
    static let leads = [5, 10, 15, 20, 30, 45, 60]

    let calls: [Call]

    @Environment(Preferences.self) private var preferences
    @Environment(\.locale) private var locale
    @Environment(\.dynamicTypeSize) private var typeSize
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    @State private var isBlocked = false

    var body: some View {
        NavigationStack {
            AnisForm {
                Section {
                    // The system never enlarges the words of a segmented control, so large ones are two rows with a tick.
                    if typeSize.isAccessibilitySize {
                        sound.pickerStyle(.inline).labelsHidden()
                    } else {
                        sound.pickerStyle(.segmented).accessibilityIdentifier("call.sound")
                    }
                }
                if !prayers.isEmpty, isAnnounced.wrappedValue != false {
                    Section {
                        NavigationLink {
                            AdhanVoiceView()
                        } label: {
                            LabeledContent {
                                if let name = voiceName { Text(verbatim: name) } else { Text("adhan.phoneSound") }
                            } label: {
                                IconLabel("adhan.soundTitle", .iconSound)
                            }
                        }
                        .accessibilityIdentifier("call.voice")
                    }
                }
                if !prayers.isEmpty {
                    Section {
                        Picker(selection: lead) {
                            if lead.wrappedValue == nil { Text("adhan.mixed").tag(Int?.none) }
                            Text("reminders.none").tag(Int?.some(0))
                            ForEach(Self.leads, id: \.self) { lead in
                                Text(verbatim: PrayerClock.duration(lead, in: locale)).tag(Int?.some(lead))
                            }
                        } label: {
                            IconLabel("reminders.ahead", .iconBell)
                        }
                        .accessibilityIdentifier("call.lead")
                    }
                }
            }
            .navigationTitle(calls.count == 1 ? Text(calls[0].name) : Text("adhan.all"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button {
                        dismiss()
                    } label: {
                        IconLabel("action.close", .iconClose)
                    }
                    .accessibilityIdentifier("call.close")
                }
            }
        }
        .presentationDetents([.medium, .large])
        .alert("reminder.blocked", isPresented: $isBlocked) {
            Button("reminder.openSettings") {
                if let url = URL(string: UIApplication.openNotificationSettingsURLString) { openURL(url) }
            }
            Button("action.close", role: .cancel) {}
        } message: {
            Text("reminder.blockedBody")
        }
    }

    private var sound: some View {
        Picker("prayers.notifications", selection: isAnnounced) {
            Text("adhan.sound").tag(Bool?.some(true))
            Text("adhan.off").tag(Bool?.some(false))
        }
    }

    /// Nil for the sound of the phone. Several prayers show the voice of all but Fajr.
    private var voiceName: String? {
        let call = calls.count == 1 ? calls[0] : .asr
        return AdhanVoice.of(call, choice: preferences.voice)?.name(in: locale)
    }

    private var prayers: [Call] { calls.filter { $0 != .sunrise } }

    /// Nil when the prayers have different choices.
    private var isAnnounced: Binding<Bool?> {
        Binding {
            let on = calls.filter(preferences.announced.contains)
            return on.isEmpty ? false : on.count == calls.count ? true : nil
        } set: { isOn in
            guard let isOn else { return }
            save(asks: isOn) {
                if isOn { preferences.announced.formUnion(calls) } else { preferences.announced.subtract(calls) }
            }
        }
    }

    private var lead: Binding<Int?> {
        Binding {
            let leads = Set(prayers.map { preferences.leads[$0] ?? 0 })
            return leads.count == 1 ? leads.first : nil
        } set: { lead in
            guard let lead else { return }
            save(asks: lead > 0) {
                for prayer in prayers { preferences.leads[prayer] = lead == 0 ? nil : lead }
            }
        }
    }

    /// The system asks when something is turned on, never before. After a refusal nothing changes.
    private func save(asks: Bool, _ change: @escaping () -> Void) {
        guard asks else { return change() }
        Task {
            if await Announcements.isAllowed() { change() } else { isBlocked = true }
        }
    }
}
