import AVFoundation
import AnisCore
import SwiftUI

/// The recording that announces the prayers (FR-067). A touch chooses a voice and plays it, and another one stops it.
/// The person can add one of their own, and another for Fajr.
struct AdhanVoiceView: View {
    @Environment(Preferences.self) private var preferences
    @Environment(\.locale) private var locale
    @State private var player = Player()
    @State private var isAdding = false
    @State private var isForFajr = false
    @State private var isRefused = false

    var body: some View {
        AnisForm {
            Section {
                ForEach(AdhanVoice.all + [preferences.ownAdhan].compactMap(\.self)) { voice in
                    row(Text(verbatim: voice.name(in: locale)), voice, isChosen: voice.id == preferences.voice) {
                        preferences.voice = voice.id
                        player.toggle(voice)
                    }
                }
                row(Text("adhan.phoneSound"), nil, isChosen: preferences.voice.isEmpty) {
                    preferences.voice = ""
                    player.stop()
                }
                Button {
                    add(forFajr: false)
                } label: {
                    IconLabel("adhan.addOwn", .iconPlus)
                }
                .accessibilityIdentifier("voice.add")
            } footer: {
                Text("adhan.short").anisText(.caption).foregroundStyle(Color(.anisTextMuted))
            }
            Section {
                if let fajr = preferences.ownFajr {
                    row(Text("adhan.fajrVoice \(fajr.name(in: locale))"), fajr, isChosen: false) {
                        player.toggle(fajr)
                    }
                    Button(role: .destructive) {
                        player.stop()
                        preferences.ownFajr = nil
                        OwnSounds.remove(fajr)
                    } label: {
                        IconLabel("adhan.removeFajr", .iconTrash)
                    }
                } else {
                    Button {
                        add(forFajr: true)
                    } label: {
                        IconLabel("adhan.addFajr", .iconPlus)
                    }
                    .accessibilityIdentifier("voice.addFajr")
                }
            } footer: {
                VStack(alignment: .leading, spacing: Space.x3) {
                    if preferences.ownFajr == nil { Text("adhan.whyFajr") }
                    VStack(alignment: .leading) {
                        Text("adhan.credits")
                        ForEach(AdhanVoice.all) { voice in
                            // Names and sites stay as their owners wrote them.
                            Text(verbatim: "\u{2066}\(voice.english), \(voice.source)\u{2069}")
                        }
                    }
                }
                .anisText(.caption).foregroundStyle(Color(.anisTextMuted))
            }
        }
        .navigationTitle("adhan.soundTitle")
        .navigationBarTitleDisplayMode(.inline)
        .onDisappear { player.stop() }
        .fileImporter(isPresented: $isAdding, allowedContentTypes: [.audio]) { result in
            guard let file = try? result.get() else { return }
            let isForFajr = isForFajr
            Task { await save(file, forFajr: isForFajr) }
        }
        .alert("adhan.refused", isPresented: $isRefused) { Button("action.close", role: .cancel) {} }
    }

    private func add(forFajr: Bool) {
        player.stop()
        isForFajr = forFajr
        isAdding = true
    }

    private func save(_ file: URL, forFajr: Bool) async {
        guard let voice = try? await OwnSounds.add(file) else {
            isRefused = true
            return
        }
        let old = forFajr ? preferences.ownFajr : preferences.ownAdhan
        if forFajr {
            preferences.ownFajr = voice
        } else {
            preferences.ownAdhan = voice
            preferences.voice = voice.id
        }
        if let old { OwnSounds.remove(old) }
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
        guard !isSame, let url = OwnSounds.url(of: voice) else { return }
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
