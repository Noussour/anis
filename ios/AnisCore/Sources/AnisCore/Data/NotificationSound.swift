import AVFAudio

/// Makes a notification sound from an audio file that the person chose.
public enum NotificationSound {
    public struct Unreadable: Error {}

    /// The system replaces a sound longer than 30 seconds by its usual one, without a word.
    static let limit = 29.5
    private static let fade = 1.5

    /// Writes the opening of `file` to `copy`, a `.caf` file, in a format that the system accepts.
    public static func make(from file: URL, to copy: URL) throws {
        guard let source = try? AVAudioFile(forReading: file), source.length > 0 else { throw Unreadable() }
        let format = source.processingFormat
        let whole = AVAudioFrameCount(min(Double(source.length), limit * format.sampleRate))
        guard let opening = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: whole) else { throw Unreadable() }
        try source.read(into: opening, frameCount: whole)
        guard opening.frameLength > 0 else { throw Unreadable() }
        if source.length > AVAudioFramePosition(whole) { fadeOut(opening) }
        let settings: [String: Any] = [
            AVFormatIDKey: kAudioFormatLinearPCM, AVSampleRateKey: format.sampleRate,
            AVNumberOfChannelsKey: format.channelCount, AVLinearPCMBitDepthKey: 16,
        ]
        try AVAudioFile(
            forWriting: copy, settings: settings, commonFormat: format.commonFormat, interleaved: format.isInterleaved
        ).write(from: opening)
    }

    /// A phrase can be cut, so it goes softly.
    private static func fadeOut(_ sound: AVAudioPCMBuffer) {
        guard let channels = sound.floatChannelData else { return }
        let length = Int(sound.frameLength)
        let last = min(length, Int(fade * sound.format.sampleRate))
        for channel in 0..<Int(sound.format.channelCount) {
            for frame in 0..<last { channels[channel][length - 1 - frame] *= Float(frame) / Float(last) }
        }
    }
}
