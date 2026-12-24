import AVFAudio
import AnisCore
import AnisVoice
import Observation

/// Follows the voice while the text is open (FR-054). The sound stays in memory for 7 seconds. Nothing is written or
/// sent.
@Observable
final class VoiceListener {
    /// The letter being recited. Nil when the microphone is refused, missing or taken by a call.
    private(set) var place: Int?
    /// Whether the last words were found in the text.
    private(set) var isFollowing = false

    @ObservationIgnored private var work: Task<Void, Never>?
    @ObservationIgnored private var events: AsyncStream<Event>.Continuation?

    fileprivate enum Event: Sendable {
        case sound([Float], ContinuousClock.Instant)
        case move(Int)
    }

    static var isAllowed: Bool { AVAudioApplication.shared.recordPermission == .granted }

    static func ask() async -> Bool { await AVAudioApplication.requestRecordPermission() }

    func start(_ passage: Passage, at place: Int) {
        guard Self.isAllowed || Microphone.isFile, work == nil,
            let model = Bundle.main.url(forResource: "voice", withExtension: "onnx"),
            let tokens = Bundle.main.url(forResource: "voice-tokens", withExtension: "txt")
        else { return }
        let (stream, events) = AsyncStream.makeStream(of: Event.self)
        self.events = events
        // Away from the main actor: an answer takes longer than a frame of the screen.
        work = Task.detached(priority: .userInitiated) { [weak self] in
            guard let listener = Listener(model: model, tokens: tokens, passage: passage, at: place) else { return }
            Microphone.start(into: events)
            for await event in stream {
                switch event {
                case .move(let place): listener.move(to: place)
                case .sound(let samples, let time):
                    let isLate = ContinuousClock.now - time > .milliseconds(300)
                    if let answer = listener.add(samples, isLate: isLate) { await self?.show(answer) }
                }
            }
            await self?.end()
        }
    }

    func stop() {
        events?.finish()
        events = nil
        work?.cancel()
    }

    /// The person turned the page.
    func move(to place: Int) { events?.yield(.move(place)) }

    private func show(_ answer: Listener.Answer) {
        // An answer that was on its way when the listening stopped.
        guard events != nil else { return }
        place = answer.place
        isFollowing = answer.isFound
    }

    private func end() {
        place = nil
        isFollowing = false
        events = nil
        work = nil
    }
}

private nonisolated enum Microphone {
    #if DEBUG && targetEnvironment(simulator)
        /// A recording to follow instead of the microphone, which the Simulator does not have. Raw 32-bit floats.
        private static let file = ProcessInfo.processInfo.environment["ANIS_SOUND"]
        static let isFile = file != nil
    #else
        static let isFile = false
    #endif

    /// Gives the pieces of sound. The stream ends when the microphone cannot start or when a call takes it.
    static func start(into events: AsyncStream<VoiceListener.Event>.Continuation) {
        #if DEBUG && targetEnvironment(simulator)
            if let file {
                play(file, into: events)
                return
            }
        #endif
        let engine = AVAudioEngine()
        let session = AVAudioSession.sharedInstance()
        do {
            // Measurement mode has no automatic volume or noise reduction, which cuts long vowels.
            try session.setCategory(.playAndRecord, mode: .measurement, options: .mixWithOthers)
            try session.setActive(true)
            let format = engine.inputNode.outputFormat(forBus: 0)
            guard let pieces = Pieces(from: format) else {
                events.finish()
                return
            }
            let frames = AVAudioFrameCount(format.sampleRate * Pause.pieceLength)
            // This runs on the audio thread, so it must not belong to the main actor.
            engine.inputNode.installTap(onBus: 0, bufferSize: frames, format: format) { @Sendable buffer, _ in
                for piece in pieces.add(buffer) { events.yield(.sound(piece, .now)) }
            }
            try engine.start()
        } catch {
            events.finish()
            return
        }
        let interruption = NotificationCenter.default.addObserver(
            forName: AVAudioSession.interruptionNotification, object: nil, queue: nil
        ) { _ in events.finish() }
        let microphone = Running(engine: engine, observer: interruption)
        events.onTermination = { _ in microphone.stop() }
    }

    #if DEBUG && targetEnvironment(simulator)
        private static func play(_ file: String, into events: AsyncStream<VoiceListener.Event>.Continuation) {
            let player = Task.detached {
                guard let data = FileManager.default.contents(atPath: file) else { return }
                let samples = data.withUnsafeBytes { Array($0.bindMemory(to: Float.self)) }
                let started = ContinuousClock.now
                for (index, start) in stride(from: 0, to: samples.count, by: Listener.piece).enumerated() {
                    try? await Task.sleep(until: started + .milliseconds(100 * (index + 1)))
                    if Task.isCancelled { return }
                    events.yield(
                        .sound(Array(samples[start..<min(start + Listener.piece, samples.count)]), .now))
                }
            }
            events.onTermination = { _ in player.cancel() }
        }
    #endif

    /// Turns what the microphone gives into the pieces that the model expects. Only the audio thread uses it.
    private final class Pieces: @unchecked Sendable {
        private let converter: AVAudioConverter
        private let format: AVAudioFormat
        private let ratio: Double
        private var samples: [Float] = []

        init?(from input: AVAudioFormat) {
            guard input.sampleRate > 0, input.channelCount > 0,
                let format = AVAudioFormat(standardFormatWithSampleRate: Double(Listener.rate), channels: 1),
                let converter = AVAudioConverter(from: input, to: format)
            else { return nil }
            self.converter = converter
            self.format = format
            ratio = format.sampleRate / input.sampleRate
        }

        func add(_ buffer: AVAudioPCMBuffer) -> [[Float]] {
            let room = AVAudioFrameCount(Double(buffer.frameLength) * ratio) + 32
            guard let converted = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: room) else { return [] }
            var isGiven = false
            converter.convert(to: converted, error: nil) { _, status in
                status.pointee = isGiven ? .noDataNow : .haveData
                isGiven = true
                return buffer
            }
            if let channel = converted.floatChannelData?[0] {
                samples += UnsafeBufferPointer(start: channel, count: Int(converted.frameLength))
            }
            var pieces: [[Float]] = []
            while samples.count >= Listener.piece {
                pieces.append(Array(samples.prefix(Listener.piece)))
                samples.removeFirst(Listener.piece)
            }
            return pieces
        }
    }

    /// The engine lives as long as someone listens. It is only touched again to stop it.
    private struct Running: @unchecked Sendable {
        let engine: AVAudioEngine
        let observer: any NSObjectProtocol

        func stop() {
            NotificationCenter.default.removeObserver(observer)
            engine.inputNode.removeTap(onBus: 0)
            engine.stop()
            try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        }
    }
}
