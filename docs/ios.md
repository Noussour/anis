# iPhone guide

Read this before editing `ios/`.

## Stack

| | |
|---|---|
| Language | Swift 6 mode, strict concurrency |
| Interface | SwiftUI, `@Observable` |
| iOS | 18 and later. Do not raise it without asking |
| Database | [GRDB](https://github.com/groue/GRDB.swift) 7.12.1, the only dependency |
| Tests | Swift Testing |
| Tools | Xcode 27 |

## Where things go

```text
ios/
├── Anis.xcodeproj        opens with Xcode, no generator
├── Config/               Info.plist, signing. Local.xcconfig is yours and ignored by git
├── Anis/                 app target: main actor by default
│   ├── Design/           Tokens.swift is generated, Components.swift is ours
│   ├── Features/<name>/  one view, one model when there is real state
│   └── Resources/        strings, assets, fonts
└── AnisCore/             Swift package: Domain, Data, tests. Runs on the Mac in seconds
```

A new Swift file in `Anis/` joins the app by itself. Do not edit the project file for it.

Copy the shape of [`PlanModel`](../ios/Anis/Features/Plan/PlanModel.swift) and [`PlanView`](../ios/Anis/Features/Plan/PlanView.swift) for a new screen.

## Rules

- **Logic goes in `AnisCore`.** The app target holds views and small models. If a rule needs the Simulator to be tested, it is in the wrong place.
- **`AnisCore` imports no SwiftUI or UIKit.** Its types are `Sendable`.
- **Slow work leaves the main actor** with `@concurrent`, as `PlanModel` does.
- **Models** are `@Observable` classes with one `State` enum. Simple screens need no model.
- **Never call GRDB from a view.** Add a method to a repository in `AnisCore/Data`.
- **Strings** go in `Localizable.xcstrings` with a key such as `plan.title`, Arabic and English. Arabic is the source language.
- **Design:** only `Color(.anis…)`, `Space`, `Radius`, `TypeStyle`. `anisText` keeps Dynamic Type. Never use it for Quran text.
- **Use leading and trailing**, never left and right. Mirror directional icons.
- **Liquid Glass:** keep system bars as they are, no glass behind Quran text.
- **Tarawih mode:** `isIdleTimerDisabled` is true only while the screen is open. An app cannot turn on Focus, so ask the person before the prayer.

## Commands

| | |
|---|---|
| Fast tests | `make test-ios` |
| Run in the Simulator | `make ios`, or `ANIS_SIMULATOR="iPhone 17" make ios` |
| Run on your iPhone | `make iphone` |
| Open Xcode | `make xcode` |
| Format, lint | `make format`, `make lint` |

## Your iPhone, first time

1. Connect the phone, trust the Mac, turn on Developer Mode in Settings, Privacy & Security.
2. Copy `ios/Config/Local.example.xcconfig` to `Local.xcconfig`. Fill in your team id and your own suffix.
3. Run `make iphone`, then trust the developer in Settings, General, VPN & Device Management.

With a free Apple ID the app stops opening after **7 days**: run `make iphone` again. The limit is 3 devices and 3 apps per device ([Apple](https://developer.apple.com/support/compare-memberships/)). Reinstall the day before Ramadan and before each demonstration. Installing over the app keeps the data, deleting it does not.

## Known traps

- The Simulator has no reliable microphone and no compass. Test both on the phone.
- Fixtures are read from the Mac's disk, so `AnisCore` tests do not run on a real iPhone.
- A custom font needs its line in `Config/Info.plist`.
- `make quran` must run before the first build, or the resources are missing.
- Do not add `sherpa-onnx` before release R3, see [voice-following.md](voice-following.md).
