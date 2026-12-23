import AnisCore
import SwiftUI

/// The prayer itself. No sound, no vibration, nothing bright (FR-051, FR-056).
struct PrayerView: View {
    let draft: PrayerDraft
    let finish: () -> Void

    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.scenePhase) private var scenePhase
    @State private var verses: [Verse]?
    @State private var rakaa = 1
    @State private var voice = VoiceListener()

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                // An iPhone has no Back button, so one quiet cross closes the prayer.
                Button(action: finish) {
                    Image(.iconClose).frame(width: Size.touch, height: Size.touch).contentShape(.rect)
                }
                .keyboardShortcut(.cancelAction)
                .hoverEffect()
                .accessibilityLabel("tarawih.finish")
                .accessibilityIdentifier("tarawih.finish")
                Spacer()
                Label {
                    Text("part.of \(rakaa) \(draft.night.rakaaEnds.count)")
                } icon: {
                    Image(.iconArch)
                }
                .anisText(.label)
                .accessibilityElement()
                .accessibilityLabel(Text("rakaa.of \(rakaa) \(draft.night.rakaaEnds.count)"))
                .accessibilityIdentifier("tarawih.rakaa.\(rakaa)")
            }
            .foregroundStyle(Color(.anisPrayerDim))
            .padding(.horizontal, Space.x4)
            if let verses {
                PrayerTextView(
                    text: PrayerText(night: draft.night), verses: verses, size: preferences.tarawihSize,
                    advance: preferences.advance, speed: preferences.speed, startRow: draft.row,
                    startRakaat: draft.rakaat, isActive: scenePhase == .active,
                    // Without a working microphone, the scrolling is constant.
                    mayScroll: { voice.hearsVoice ?? true }, onMove: remember
                )
                // A tap beside the notch counts too.
                .ignoresSafeArea(edges: [.horizontal, .bottom])
            } else {
                Spacer()
            }
        }
        .background(Color(.anisPrayerBackground))
        // Only here: `preferredColorScheme` would keep the next screens and the clock dark after the prayer.
        .environment(\.colorScheme, .dark)
        .statusBarHidden()
        .persistentSystemOverlays(.hidden)
        .task {
            verses = try? await app.read { [night = draft.night] in
                try $0.quran.verses(from: night.start, to: night.end)
            }
        }
        .onChange(of: scenePhase, initial: true) {
            let isActive = scenePhase == .active
            UIApplication.shared.isIdleTimerDisabled = isActive
            if preferences.advance == .voice { isActive ? voice.start() : voice.stop() }
        }
        .onDisappear {
            UIApplication.shared.isIdleTimerDisabled = false
            voice.stop()
        }
    }

    /// Closing the app loses at most the current rak'a (QR-007).
    private func remember(row: Int, rakaa: Int, finished: Int) {
        self.rakaa = rakaa
        var moved = app.draft ?? draft
        moved.move(toRow: row, rakaat: finished, at: .now)
        app.save(moved)
    }
}
