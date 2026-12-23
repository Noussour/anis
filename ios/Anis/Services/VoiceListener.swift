import AVFAudio
import AnisCore
import Observation

/// Answers one question while the tarawih screen is open: is a voice heard? Each piece of sound is measured and
/// forgotten. Nothing is written or sent.
@Observable
final class VoiceListener {
    /// Nil when the microphone is refused, missing or taken by a call.
    private(set) var hearsVoice: Bool?

    @ObservationIgnored private var work: Task<Void, Never>?

    static var isAllowed: Bool { AVAudioApplication.shared.recordPermission == .granted }

    static func ask() async -> Bool { await AVAudioApplication.requestRecordPermission() }

    func start() {
        guard Self.isAllowed, work == nil else { return }
        work = Task {
            var activity = VoiceActivity()
            for await decibels in Microphone.loudness() {
                activity.add(decibels: decibels)
                hearsVoice = activity.isSpeaking
            }
            hearsVoice = nil
            work = nil
        }
    }

    func stop() { work?.cancel() }
}

private nonisolated enum Microphone {
    /// Loudness of each piece of sound. It ends when the microphone cannot start, when a call takes it, or when nobody
    /// listens any more.
    static func loudness() -> AsyncStream<Double> {
        AsyncStream { continuation in
            let engine = AVAudioEngine()
            let session = AVAudioSession.sharedInstance()
            do {
                // Measurement mode has no automatic volume, which would make a quiet room loud.
                try session.setCategory(.playAndRecord, mode: .measurement, options: .mixWithOthers)
                try session.setActive(true)
                let format = engine.inputNode.outputFormat(forBus: 0)
                guard format.sampleRate > 0, format.channelCount > 0 else {
                    continuation.finish()
                    return
                }
                let frames = AVAudioFrameCount(format.sampleRate * VoiceActivity.pieceLength)
                // This runs on the audio thread, so it must not belong to the main actor.
                engine.inputNode.installTap(onBus: 0, bufferSize: frames, format: format) { @Sendable buffer, _ in
                    guard let samples = buffer.floatChannelData?[0] else { return }
                    let piece = UnsafeBufferPointer(start: samples, count: Int(buffer.frameLength))
                    continuation.yield(VoiceActivity.decibels(piece))
                }
                try engine.start()
            } catch {
                continuation.finish()
                return
            }
            let interruption = NotificationCenter.default.addObserver(
                forName: AVAudioSession.interruptionNotification, object: nil, queue: nil
            ) { _ in continuation.finish() }
            let microphone = Running(engine: engine, observer: interruption)
            continuation.onTermination = { _ in microphone.stop() }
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
