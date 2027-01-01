import AVFoundation
import AnisCore
import SwiftUI

/// The recording that announces the prayers (FR-067). A touch chooses a voice and plays it, and another one stops it.
struct AdhanVoiceView: View {
    @Environment(Preferences.self) private var preferences
    @Environment(\.locale) private var locale
    @State private var player = Player()

    var body: some View {
        AnisForm {
            Section {
                ForEach(AdhanVoice.choices) { voice in
                    row(Text(verbatim: voice.name(in: locale)), voice, isChosen: voice.id == preferences.voice) {
                        preferences.voice = voice.id
                        player.toggle(voice)
                    }
                }
                row(Text("adhan.phoneSound"), nil, isChosen: preferences.voice.isEmpty) {
                    preferences.voice = ""
                    player.stop()
                }
            } footer: {
                Text("adhan.short").anisText(.caption).foregroundStyle(Color(.anisTextMuted))
            }
            if let fajr = AdhanVoice.all.first(where: \.isForFajr) {
                Section {
                    row(Text("adhan.fajrVoice \(fajr.name(in: locale))"), fajr, isChosen: false) { player.toggle(fajr) }
                } footer: {
                    VStack(alignment: .leading) {
                        Text("adhan.credits")
                        ForEach(AdhanVoice.all) { voice in
                            // Names, sites and licences stay as their owners wrote them.
                            Text(verbatim: "\u{2066}\(voice.english), \(voice.licence), \(voice.site)\u{2069}")
                        }
                    }
                    .anisText(.caption).foregroundStyle(Color(.anisTextMuted))
                }
            }
        }
        .navigationTitle("adhan.soundTitle")
        .navigationBarTitleDisplayMode(.inline)
        .onDisappear { player.stop() }
    }

    private func row(_ name: Text, _ voice: AdhanVoice?, isChosen: Bool, _ touch: @escaping () -> Void) -> some View {
        Button(action: touch) {
            HStack(spacing: Space.x3) {
                name
                Spacer(minLength: 0)
                if isChosen { Image(.iconCheck) }
                if let voice {
                    Image(player.playing == voice ? .iconPause : .iconPlay).foregroundStyle(Color(.anisPrimary))
                }
            }
            .foregroundStyle(Color(.anisText))
            .contentShape(.rect)
        }
        .accessibilityAddTraits(isChosen ? .isSelected : [])
        .accessibilityIdentifier("voice.\(voice?.id ?? "phone")")
    }
}

extension AdhanVoice {
    func name(in locale: Locale) -> String { locale.language.languageCode == .arabic ? arabic : english }
}

/// Plays what the notification will play.
@Observable
private final class Player: NSObject, AVAudioPlayerDelegate {
    private(set) var playing: AdhanVoice?
    @ObservationIgnored private var player: AVAudioPlayer?

    func toggle(_ voice: AdhanVoice) {
        let isSame = playing == voice
        stop()
        guard !isSame, let url = Bundle.main.url(forResource: voice.file, withExtension: nil) else { return }
        // The person asked to hear it, so the silent mode does not matter here.
        try? AVAudioSession.sharedInstance().setCategory(.playback)
        player = try? AVAudioPlayer(contentsOf: url)
        player?.delegate = self
        if player?.play() == true { playing = voice }
    }

    func stop() {
        guard let player else { return }
        player.stop()
        self.player = nil
        playing = nil
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
    }

    nonisolated func audioPlayerDidFinishPlaying(_ player: AVAudioPlayer, successfully flag: Bool) {
        Task { @MainActor in stop() }
    }
}
