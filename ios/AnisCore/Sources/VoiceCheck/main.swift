import AnisCore
import AnisVoice
import Foundation

// Replays a recording through the same code as the app, and prints which verse was shown at each time. It is how the
// voice is tested without a phone: the microphone of the Simulator is not reliable. See docs/voice-following.md.
//
//   swift run -c release voice-check SHARED_FOLDER FIRST_VERSE LAST_VERSE < SOUND
//
// SOUND is raw: 32-bit floats, one channel, 16000 samples per second. The verses are numbered from 1 to 6214. With all
// of them, the person is looked for in the whole Quran, as in the reader.

let arguments = CommandLine.arguments
guard arguments.count == 4, let first = Int(arguments[2]), let last = Int(arguments[3]), first <= last else {
    FileHandle.standardError.write(Data("usage: voice-check SHARED_FOLDER FIRST_VERSE LAST_VERSE < SOUND\n".utf8))
    exit(2)
}
let build = URL(filePath: arguments[1]).appending(path: "build")
let quran = try QuranDatabase(
    database: build.appending(path: "quran.db"),
    manifest: URL(filePath: arguments[1]).appending(path: "quran/manifest.json"))
let index = try quran.index()
let isWhole = first == 1 && last == index.verses
let passage = Passage(
    verses: try quran.verses(from: first - 1, to: last).map { Letters.words($0.text) },
    common: isWhole ? Set(index.saidBeforeReciting.map { $0 - 1 }) : [], isSearched: isWhole)
guard
    let listener = Listener(
        model: build.appending(path: "voice.onnx"), tokens: build.appending(path: "voice-tokens.txt"),
        follower: PrayerFollower(passage))
else { fatalError("The speech model cannot be read. Run `make voice`.") }
if isWhole { listener.look(in: 0..<0) }

var time = 0.0
let started = ContinuousClock.now
print("seconds,verse,found")
while let data = try FileHandle.standardInput.read(upToCount: Listener.piece * 4), data.count == Listener.piece * 4 {
    let samples = data.withUnsafeBytes { Array($0.bindMemory(to: Float.self)) }
    time += Pause.pieceLength
    if let answer = listener.add(samples), answer.place != nil {
        print("\(String(format: "%.1f", time)),\(first + passage.verse(at: answer.band.lowerBound)),\(answer.isFound)")
    }
}
let work = started.duration(to: .now) / .seconds(1)
FileHandle.standardError.write(Data("\(Int(time)) seconds of sound in \(String(format: "%.1f", work)) seconds\n".utf8))
