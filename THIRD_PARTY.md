# Third-party material

## Inside the apps

| Item | Version | Licence | Used by |
|---|---|---|---|
| Quran text and font, Warsh, King Fahd Glorious Quran Printing Complex | Data 10 | **Not confirmed.** Downloaded at build time, not in this repository. See [docs/religious-content.md](docs/religious-content.md) | Both |
| [Readex Pro](https://github.com/ThomasJockin/readexpro) | Static files in `shared/design/fonts` | SIL Open Font License 1.1, copy in `shared/design/fonts/OFL.txt` | Both |
| [GRDB](https://github.com/groue/GRDB.swift) | 7.12.1 | MIT | iPhone |
| [quran-asr-small](https://huggingface.co/Abdou/quran-asr-small), speech model | [`shared/voice/manifest.json`](shared/voice/manifest.json) | MIT. Downloaded at build time | Both |
| [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) | 2.0.4 | Apache-2.0. Downloaded at build time | Both |
| [ONNX Runtime](https://github.com/microsoft/onnxruntime) | Inside or beside sherpa-onnx | MIT | Both |
| AndroidX and Material Components | [`libs.versions.toml`](android/gradle/libs.versions.toml) | Apache-2.0 | Android |

## For development only

| Item | Licence |
|---|---|
| [Robolectric](https://github.com/robolectric/robolectric) | MIT |
| [Roborazzi](https://github.com/takahirom/roborazzi) | Apache-2.0 |
| [JUnit 4](https://github.com/junit-team/junit4) | EPL-1.0 |
| [JSON-java](https://github.com/stleary/JSON-java) | Public domain |
| [Spotless](https://github.com/diffplug/spotless), [google-java-format](https://github.com/google/google-java-format) | Apache-2.0 |
| [Android SDK image](https://github.com/MobileDevOps/android-sdk-image) | MIT |
| Agent skills: [swiftui-pro](https://github.com/twostraws/swiftui-agent-skill), [swift-testing-expert](https://github.com/avdlee/swift-testing-agent-skill), [tdd](https://github.com/mattpocock/skills) | MIT |

The logo, icons and illustrations in `shared/design` were made for Anis.

## Never included

| Item | Licence | Why |
|---|---|---|
| [Talqin zipformer Warsh](https://huggingface.co/TalqinApp/talqin-zipformer-warsh) | AGPL-3.0 | A distributed app that contains it must be AGPL-3.0 as a whole |
| [Warsh recordings](https://huggingface.co/datasets/TalqinApp/warsh-recitations) | Rights of the reciters | Used on one computer to measure the voice following |
