import AnisCore
import Foundation
import SherpaOnnxC

/// Writes the letters it hears. The model runs on this device, so nothing is sent.
private final class Recognizer {
    static let rate = 16_000
    private let engine: OpaquePointer

    /// Nil when the model cannot be read.
    init?(model: URL, tokens: URL) {
        let engine = model.path(percentEncoded: false).withCString { model in
            tokens.path(percentEncoded: false).withCString { tokens in
                "greedy_search".withCString { method in
                    "cpu".withCString { provider in
                        var config = SherpaOnnxOfflineRecognizerConfig()
                        config.feat_config.sample_rate = Int32(Self.rate)
                        config.feat_config.feature_dim = 80
                        config.model_config.zipformer_ctc.model = model
                        config.model_config.tokens = tokens
                        config.model_config.num_threads = 2
                        config.model_config.provider = provider
                        config.decoding_method = method
                        return SherpaOnnxCreateOfflineRecognizer(&config)
                    }
                }
            }
        }
        guard let engine else { return nil }
        self.engine = engine
    }

    deinit { SherpaOnnxDestroyOfflineRecognizer(engine) }

    /// What the model wrote, and when each part was said, in seconds from the start of the sound.
    func write(_ samples: [Float]) -> [(text: String, time: Double)] {
        guard let stream = SherpaOnnxCreateOfflineStream(engine) else { return [] }
        defer { SherpaOnnxDestroyOfflineStream(stream) }
        SherpaOnnxAcceptWaveformOffline(stream, Int32(Self.rate), samples, Int32(samples.count))
        SherpaOnnxDecodeOfflineStream(engine, stream)
        guard let result = SherpaOnnxGetOfflineStreamResult(stream) else { return [] }
        defer { SherpaOnnxDestroyOfflineRecognizerResult(result) }
        guard let parts = result.pointee.tokens_arr, let times = result.pointee.timestamps else { return [] }
        return (0..<Int(result.pointee.count)).compactMap { index in
            parts[index].map { (String(cString: $0), Double(times[index])) }
        }
    }
}

/// Follows a voice in a known passage. It keeps the last 4 seconds of sound in memory, and the letters of the last 8.
/// It belongs to one task: the work of an answer is too long for the main one.
public final class Listener {
    /// Samples per second of the sound it expects, in one channel.
    public static let rate = Recognizer.rate
    /// Samples in one piece.
    public static let piece = Int(Double(rate) * Pause.pieceLength)
    private static let window = 40 * piece

    private let recognizer: Recognizer
    private var follower: PrayerFollower
    private var pause = Pause()
    private var transcript = Transcript()
    private var sound: [Float] = []
    private var pieces = 0
    private var waiting = 0

    /// What is known after an answer.
    public struct Answer: Equatable, Sendable {
        /// The letter being recited. Nil while the person is looked for.
        public let place: Int?
        /// The letters to show as recited.
        public let band: Range<Int>
        /// False in silence and for words that are not in the passage.
        public let isFound: Bool
        /// The person recites verses that are not in the passage. `place` is now in the whole Quran.
        public let hasLeft: Bool
    }

    /// Nil when the model cannot be read.
    public init?(model: URL, tokens: URL, follower: PrayerFollower) {
        guard let recognizer = Recognizer(model: model, tokens: tokens) else { return nil }
        self.recognizer = recognizer
        self.follower = follower
    }

    /// The person moved the text by hand. What was said before does not count.
    public func move(to place: Int) {
        forget()
        follower.move(to: place)
    }

    /// The person starts anywhere, probably between these letters. What was said before does not count.
    public func look(in letters: Range<Int>) {
        forget()
        follower.look(in: letters)
    }

    private func forget() {
        sound = []
        transcript = Transcript()
    }

    /// Adds one piece of sound. There is an answer after each 0.2 seconds, except when `isLate`: a slow phone then
    /// skips an answer, and never falls behind the voice.
    public func add(_ samples: [Float], isLate: Bool = false) -> Answer? {
        sound = sound.suffix(Self.window - samples.count) + samples
        pause.add(decibels: Pause.decibels(samples))
        pieces += 1
        waiting += 1
        guard waiting >= 2, !isLate else { return nil }
        waiting = 0
        // In silence, the model can write words that nobody said.
        var heard: [Unicode.Scalar] = []
        let now = Double(pieces) * Pause.pieceLength
        if pause.isVoice {
            // The first window is not cut, so its first letters are right.
            heard = transcript.add(
                recognizer.write(sound), start: now - Double(sound.count) / Double(Self.rate),
                isWhole: sound.count < Self.window, now: now)
        }
        let isFound = follower.hear(heard, isPause: pause.isPause, now: now)
        return Answer(place: follower.place, band: follower.band, isFound: isFound, hasLeft: follower.hasLeft)
    }
}
