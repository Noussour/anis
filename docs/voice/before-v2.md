# Before V2: runtime and models

Read on 23 December 2026, on the pages of their authors. Nothing was downloaded or tried. The choice itself is in [voice-following.md](../voice-following.md).

| | sherpa-onnx | Talqin zipformer Warsh | Abdou quran-asr-small | Silero VAD |
|---|---|---|---|---|
| Version | [2.0.4](https://github.com/k2-fsa/sherpa-onnx/releases/tag/v2.0.4), 9 December 2026 | [v1.1](https://huggingface.co/TalqinApp/talqin-zipformer-warsh/blob/main/manifest.json), [changed 19 December](https://huggingface.co/api/models/TalqinApp/talqin-zipformer-warsh) | [Changed 7 December](https://huggingface.co/api/models/Abdou/quran-asr-small) | [6.3](https://github.com/snakers4/silero-vad/releases/tag/v6.3), 23 November 2026 |
| Licence | [Apache-2.0](https://github.com/k2-fsa/sherpa-onnx/blob/master/LICENSE) | [AGPL-3.0](https://huggingface.co/TalqinApp/talqin-zipformer-warsh#license) | [MIT](https://huggingface.co/Abdou/quran-asr-small) | [MIT](https://github.com/snakers4/silero-vad/blob/master/LICENSE) |
| Size | iOS library: 24.6 MB zipped ([file](https://github.com/k2-fsa/sherpa-onnx/releases/download/xcframework/sherpa-onnx-v2.0.4-ios-static.xcframework.zip)), without ONNX Runtime | [26.1 MB](https://huggingface.co/TalqinApp/talqin-zipformer-warsh/tree/main) | [36.1 MB](https://huggingface.co/Abdou/quran-asr-small/tree/main) (8 bits) | [1.3 to 2.2 MB](https://github.com/snakers4/silero-vad/tree/master/src/silero_vad/data) |
| iPhone | [arm64, with Swift](https://github.com/k2-fsa/sherpa-onnx#supported-platforms). Its [Swift package](https://github.com/k2-fsa/sherpa-onnx/blob/v2.0.4/Package.swift) asks for iOS 15 | [Named by its author](https://huggingface.co/TalqinApp/talqin-zipformer-warsh), but their iPhone app is [not published](https://github.com/TalqinApp/talqin-app#where-it-works) | [Yes, through sherpa-onnx](https://huggingface.co/Abdou/quran-asr-small#usage) | Through sherpa-onnx, which [lists it](https://github.com/k2-fsa/sherpa-onnx) |
| Without a network | [Yes](https://github.com/k2-fsa/sherpa-onnx) | [Yes, "with no server"](https://huggingface.co/TalqinApp/talqin-zipformer-warsh) | [Yes, "runs offline on a phone"](https://huggingface.co/Abdou/quran-asr-small) | Runs locally, ["no telemetry"](https://github.com/snakers4/silero-vad#key-features) |
| Trained on | Not a model | [Recitation: 1,511 hours, 59 reciters](https://huggingface.co/TalqinApp/talqin-zipformer-warsh#training), Warsh. No ordinary Arabic is mentioned | [Recitation: 1,532 hours](https://huggingface.co/Abdou/quran-asr-small#model-and-training), of which 96 of Warsh by 3 reciters. No ordinary Arabic is mentioned | [Speech in more than 6,000 languages](https://github.com/snakers4/silero-vad#key-features). Recitation is not mentioned |
| Answers during the recitation | [Yes](https://github.com/k2-fsa/sherpa-onnx) | [Yes, slices of 0.32 s](https://huggingface.co/TalqinApp/talqin-zipformer-warsh) | Not said. Its live example answers [at each pause](https://huggingface.co/Abdou/quran-asr-small) | Yes |

## What this changes for V2

1. **Talqin writes [60 sounds, not words](https://huggingface.co/TalqinApp/talqin-zipformer-warsh).** Something must turn the Warsh text into the same sounds before the `Follower` can compare. This work is in no step of the plan. Talqin's own tracker is [AGPL-3.0](https://github.com/TalqinApp/talqin-api). Its authors made the sounds of their data with [Quranic Phonemizer](https://github.com/Hetchy/Quranic-Phonemizer), which [they describe as MIT, with Warsh](https://huggingface.co/datasets/TalqinApp/warsh-recitations). We have not checked that both give the same 60 sounds.
2. **Abdou writes letters**, which is simpler to compare. But its search uses the [Hafs text](https://huggingface.co/Abdou/quran-asr-small), so we could use the model only, never its search or its verse numbers.
3. **Its answer comes at a pause**, so a delay under 3 seconds is unlikely in a long verse. This is our reading, not a measure.
4. **Rooms were simulated.** Talqin's author warns that [real rooms, women and children may gain less](https://huggingface.co/TalqinApp/talqin-zipformer-warsh#limits) than the published figures show. Our recordings answer that.
5. **Pin the versions.** Talqin changed four days after its first publication. Keep the SHA-256 of its `manifest.json` with each result.

## To approve before V2 starts

- [ ] Download the Talqin model (AGPL-3.0) to one computer, outside the repository, only to measure it. Putting it in an app stays a separate decision ([0004](../decisions/0004-voice-behind-a-fallback.md)).
- [ ] Download the Abdou model (MIT) in the same way, as the backup.
- [ ] Install sherpa-onnx for the test on the Mac, and choose where: the Python package outside the project, which is quick, or the Swift package in a test tool, which is the real `Follower` that voice-following.md asks for. The Swift package also brings [ONNX Runtime](https://github.com/microsoft/onnxruntime) (MIT) from another repository.
- [ ] Choose how to get the sounds of the Warsh text: Quranic Phonemizer, or Talqin's AGPL code.
- [ ] The recordings exist, are marked, and the [legal check](legal-check.md) is answered.
