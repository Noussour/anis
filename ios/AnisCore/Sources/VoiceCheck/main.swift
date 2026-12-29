import AnisCore
import AnisVoice
import Foundation

// Replays a recording through the same code as the app, and prints what was finished at each answer. It is how the voice
// is tested without a phone: the microphone of the Simulator is not reliable. See docs/voice-following.md.
//
//   swift run -c release voice-check SHARED_FOLDER FIRST_VERSE LAST_VERSE [FIRST_VERSE LAST_VERSE ...] < SOUND
//
// SOUND is raw: 32-bit floats, one channel, 16000 samples per second. The verses are numbered from 1 to 6214, and each
// pair is one part of what is recited. With all of them, the person is looked for in the whole Quran, as in the reader.
// The output is the one that scripts/measure_voice.py reads: see docs/voice/measuring.md.

let arguments = CommandLine.arguments
let numbers = arguments.dropFirst(2).compactMap { Int($0) }
let parts = stride(from: 0, to: numbers.count - 1, by: 2).map { (first: numbers[$0], last: numbers[$0 + 1]) }
guard numbers.count == arguments.count - 2, !parts.isEmpty, numbers.count % 2 == 0,
    parts.allSatisfy({ 1 <= $0.first && $0.first <= $0.last })
else {
    FileHandle.standardError.write(Data("usage: voice-check SHARED_FOLDER FIRST_VERSE LAST_VERSE ... < SOUND\n".utf8))
    exit(2)
}
let build = URL(filePath: arguments[1]).appending(path: "build")
let quran = try QuranDatabase(
    database: build.appending(path: "quran.db"),
    manifest: URL(filePath: arguments[1]).appending(path: "quran/manifest.json"))
let index = try quran.index()
let isWhole = parts[0] == (1, index.verses)
let verses = parts.flatMap { Array($0.first...$0.last) }
let passage = Passage(
    verses: try parts.flatMap { try quran.verses(from: $0.first - 1, to: $0.last) }.map { Letters.words($0.text) },
    common: isWhole ? Set(index.saidBeforeReciting.map { $0 - 1 }) : [], isSearched: isWhole)
guard
    let listener = Listener(
        model: build.appending(path: "voice.onnx"), tokens: build.appending(path: "voice-tokens.txt"),
        follower: PrayerFollower(passage))
else { fatalError("The speech model cannot be read. Run `make voice`.") }
if isWhole { listener.look(in: 0..<0) }

var time = 0.0
let started = ContinuousClock.now

/// `36:5` when verse 5 is finished, `36:5:3` for its third word, and `36:0` before the first verse.
func position(_ finished: (verses: Int, words: Int)) -> String {
    let isInside = finished.words > 0 || finished.verses == 0
    let verse = verses[isInside ? finished.verses : finished.verses - 1]
    let surah = index.surah(ofVerse: verse)
    let number = index.number(ofVerse: verse)
    if finished.words > 0 { return "\(surah.number):\(number):\(finished.words)" }
    return "\(surah.number):\(finished.verses > 0 ? number : number - 1)"
}

print("time,position,sure")
while let data = try FileHandle.standardInput.read(upToCount: Listener.piece * 4), data.count == Listener.piece * 4 {
    let samples = data.withUnsafeBytes { Array($0.bindMemory(to: Float.self)) }
    time += Pause.pieceLength
    guard let answer = listener.add(samples) else { continue }
    let isSure = answer.isFound && answer.place != nil
    let place = isSure ? position(passage.finished(at: answer.band.upperBound)) : ""
    print("\(String(format: "%.1f", time)),\(place),\(isSure ? "yes" : "no")")
}
let work = started.duration(to: .now) / .seconds(1)
FileHandle.standardError.write(Data("\(Int(time)) seconds of sound in \(String(format: "%.1f", work)) seconds\n".utf8))
