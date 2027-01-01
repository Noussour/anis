import AVFAudio
import Testing

@testable import AnisCore

struct AdhanVoiceTests {
    private let own = AdhanVoice(name: "Makkah", file: "own.caf")
    private let dawn = AdhanVoice(name: "Dawn", file: "dawn.caf")

    // AC-067-1, AC-067-2: no voice of the app has the words of Fajr.
    @Test func everyPrayerHasTheAdhanMadeForIt() {
        for call in Call.allCases {
            let voice = AdhanVoice.of(call, choice: "ismail", own: nil, fajr: nil)
            #expect(voice?.id == (call == .sunrise || call == .fajr ? nil : "ismail"))
        }
    }

    // AC-067-4
    @Test func theSoundOfThePhoneIsForEveryPrayer() {
        for call in Call.allCases { #expect(AdhanVoice.of(call, choice: "", own: own, fajr: nil) == nil) }
    }

    // AC-067-7
    @Test func thePersonAddsOneForThePrayersAndOneForFajr() {
        #expect(AdhanVoice.of(.asr, choice: AdhanVoice.own, own: own, fajr: dawn) == own)
        #expect(AdhanVoice.of(.asr, choice: "ismail", own: own, fajr: dawn)?.id == "ismail")
        #expect(AdhanVoice.of(.fajr, choice: "ismail", own: own, fajr: dawn) == dawn)
        #expect(AdhanVoice.of(.sunrise, choice: AdhanVoice.own, own: own, fajr: dawn) == nil)
    }

    @Test func aVoiceThatLeftTheAppIsReplaced() {
        #expect(AdhanVoice.of(.asr, choice: "nobody", own: nil, fajr: nil) == AdhanVoice.all.first)
        #expect(AdhanVoice.of(.asr, choice: AdhanVoice.own, own: nil, fajr: nil) == AdhanVoice.all.first)
    }

    // AC-067-3
    @Test func everyRecordingHasItsSource() {
        for voice in AdhanVoice.all { #expect(voice.source.contains(", ")) }
    }

    // AC-067-5, AC-067-7: the system refuses more than 30 seconds.
    @Test(arguments: [(seconds: 40.0, kept: 29.5), (seconds: 12, kept: 12)])
    func aFileOfThePersonBecomesASoundThatTheSystemAccepts(seconds: Double, kept: Double) throws {
        let folder = FileManager.default.temporaryDirectory
        let file = folder.appending(path: "\(UUID()).m4a")
        let copy = folder.appending(path: "\(UUID()).caf")
        defer { for url in [file, copy] { try? FileManager.default.removeItem(at: url) } }
        try tone(seconds, to: file)
        try NotificationSound.make(from: file, to: copy)
        let sound = try AVAudioFile(forReading: copy)
        #expect(abs(Double(sound.length) / sound.fileFormat.sampleRate - kept) < 0.1)
        #expect(sound.fileFormat.settings[AVFormatIDKey] as? UInt32 == kAudioFormatLinearPCM)
        let samples = try #require(AVAudioPCMBuffer(pcmFormat: sound.processingFormat, frameCapacity: 441_000))
        try sound.read(into: samples, frameCount: 441_000)
        let loudest = try #require(samples.floatChannelData)[0]
        #expect((0..<Int(samples.frameLength)).contains { loudest[$0] > 0.3 })
    }

    // AC-067-7
    @Test func aFileWithoutSoundIsRefused() throws {
        let file = FileManager.default.temporaryDirectory.appending(path: "\(UUID()).mp3")
        defer { try? FileManager.default.removeItem(at: file) }
        try Data("no sound".utf8).write(to: file)
        #expect(throws: NotificationSound.Unreadable.self) {
            try NotificationSound.make(from: file, to: file.appendingPathExtension("caf"))
        }
    }

    private func tone(_ seconds: Double, to file: URL) throws {
        let format = try #require(AVAudioFormat(standardFormatWithSampleRate: 44_100, channels: 2))
        let frames = AVAudioFrameCount(seconds * 44_100)
        let sound = try #require(AVAudioPCMBuffer(pcmFormat: format, frameCapacity: frames))
        sound.frameLength = frames
        let channels = try #require(sound.floatChannelData)
        for frame in 0..<Int(frames) {
            for channel in 0..<2 {
                channels[channel][frame] = 0.5 * sin(Float(frame % 44_100) * 2 * .pi * 440 / 44_100)
            }
        }
        let settings: [String: Any] = [
            AVFormatIDKey: kAudioFormatMPEG4AAC, AVSampleRateKey: 44_100, AVNumberOfChannelsKey: 2,
        ]
        try AVAudioFile(forWriting: file, settings: settings).write(from: sound)
    }
}
