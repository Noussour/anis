# iPhone guide

Read this before editing `ios/`.

## Stack

| | |
|---|---|
| Language | Swift 6 mode, strict concurrency |
| Interface | SwiftUI, `@Observable` |
| iOS | 18 and later. Do not raise it without asking |
| Database | [GRDB](https://github.com/groue/GRDB.swift) 7.12.1, the only dependency |
| Tests | Swift Testing, and XCTest for the screens: Swift Testing cannot tap |
| Tools | Xcode 27 |

## Where things go

```text
ios/
├── Anis.xcodeproj        opens with Xcode, no generator
├── Config/               Info.plist, signing. Local.xcconfig is yours and ignored by git
├── Anis/                 app target: main actor by default
│   ├── App/              start, AppModel shared by every screen, Preferences
│   ├── Design/           Tokens.swift is generated. Components, NightSky, Words and Adaptive are ours
│   ├── Features/<name>/  one file per screen
│   ├── Services/         compass, microphone, notifications
│   └── Resources/        strings, assets, fonts
├── AnisUITests/          uses the app like a person, in a Simulator
└── AnisCore/             Swift package: Domain, Data, tests. Runs on the Mac in seconds
```

A new Swift file in `Anis/` or `AnisUITests/` joins its target by itself. Do not edit the project file for it.

Copy the shape of [`GroupsView`](../ios/Anis/Features/Group/GroupsView.swift) for a new screen: `@State` for what it shows, `.task(id: app.changes)` to load it again after a change.

## Rules

- **Logic goes in `AnisCore`.** The app target holds views and small models. If a rule needs the Simulator to be tested, it is in the wrong place.
- **`AnisCore` imports no SwiftUI or UIKit.** Its types are `Sendable`.
- **Slow work leaves the main actor** with `@concurrent`, or `app.read` and `app.write` for the database.
- **One shared model,** `AppModel`: the data, the account, the prayer waiting for a confirmation. A screen adds a model only when it has real state of its own.
- **Never call GRDB from a view.** Add a method to a repository in `AnisCore/Data`.
- **Strings** go in `Localizable.xcstrings` with a key such as `plan.title`, Arabic and English. Arabic is the source language.
- **Design:** only `Color(.anis…)`, `Space`, `Radius`, `TypeStyle`. `anisText` keeps Dynamic Type. Quran text uses `quranText`, and in tarawih mode `NSMutableAttributedString.quran`, which never cuts a word.
- **Use leading and trailing**, never left and right. Mirror directional icons.
- **Every size:** iPhone, iPad and iPhone Duo run the same app. Ask `Room` or the `GeometryReader`, never the kind of device or its orientation. A screen with two parts uses `TwoPanes`, which also respects the fold. See "Every screen size" in [design-system.md](design-system.md).
- **Liquid Glass:** keep system bars as they are, no glass behind Quran text.
- **Tarawih mode** is a `UITableView`, because each tap needs the exact place of every line. **Screen on:** `isIdleTimerDisabled` is true only while the screen is open. An app cannot turn on Focus, so ask the person before the prayer.

## Commands

| | |
|---|---|
| Fast tests | `make test-ios` |
| Screen tests | `make test-ios-screens` |
| One screen test | `scripts/ios.sh test JourneyTests/testANightInArabic` |
| Run in the Simulator | `make ios`, or `ANIS_SIMULATOR="iPad mini (A17 Pro)" make ios` for another device |
| Run on your iPhone | `make iphone` |
| Open Xcode | `make xcode` |
| Format, lint | `make format`, `make lint` |

## Screen tests

`AnisUITests` opens the real app in a Simulator and taps through it: the first opening, an account, a khatma, a whole night, a deleted night, a prayer that was interrupted, one without the microphone, the Quran and the five sections. It also uses the largest text size and runs the accessibility audit of the system. Run it before a pull request that changes a screen. It is not in CI, because it takes minutes and Mac runners are often not available.

- **Only the journey goes here.** A rule is still tested in `AnisCore`, in seconds.
- **Each test starts with an app that nobody has used.** `Phone` gives it the name of an empty storage in `ANIS_TEST_STORAGE`. Only a debug build reads it, see `Storage`. Nothing is ever deleted, and the real data is not opened.
- **Find a control by its `accessibilityIdentifier`,** never by its words, which change with the language. VoiceOver does not read an identifier. Name it `screen.action`, for example `home.pray`.
- **Never read or compare Quran text.** Verses have identifiers with their position, `verse.12`, and the page of a prayer has its number and its first line, `prayer.2.0`.
- **Wait for a condition,** with `see` or `wait`, never for a time.
- **An audit finding is ignored only with a reason,** written beside it in `AccessibilityTests`.
- The tests run in a simulator of their own, "Anis tests", which is created the first time. `ANIS_SIMULATOR` chooses another one.
- The test runner must be signed, and the default ad hoc signature is enough. With `CODE_SIGNING_ALLOWED=NO` the system kills it at the start.

## Your iPhone, first time

1. Connect the phone, trust the Mac, turn on Developer Mode in Settings, Privacy & Security.
2. Copy `ios/Config/Local.example.xcconfig` to `Local.xcconfig`. Fill in your team id and your own suffix.
3. Run `make iphone`, then trust the developer in Settings, General, VPN & Device Management.

With a free Apple ID the app stops opening after **7 days**: run `make iphone` again. The limit is 3 devices and 3 apps per device ([Apple](https://developer.apple.com/support/compare-memberships/)). Reinstall the day before Ramadan and before each demonstration. Installing over the app keeps the data, deleting it does not.

## Known traps

- The Simulator has no reliable microphone and no compass. Test both on the phone.
- Fixtures are read from the Mac's disk, so `AnisCore` tests do not run on a real iPhone.
- The fold is known from iOS 27.1 only, and only while the iPhone Duo is half open.
- `safeAreaInset` with nothing in it takes the height of the whole screen, and the page scrolls out of sight. Put a condition inside a stack, never alone.
- A `ScrollView` ignores a position that is set after it appeared. The mushaf gives it in `init`.
- A custom font needs its line in `Config/Info.plist`.
- iOS keeps an old copy of the launch screen and of its named colours and images. `LaunchScreen.storyboard` is generated with its colour written inside, so it is always dark. After a change of the logo, restart the phone and install again to see it.
- `make quran voice adhan` must run before the first build, or the resources are missing.
- A notification sound is at most 30 seconds, in the app itself and not in a package. A longer one is replaced by the usual sound, without a word. One that the person adds goes to `Library/Sounds`, already cut by `NotificationSound`.
- Test the voice with files, not with the microphone of the Simulator. See [voice-following.md](voice-following.md).
- sherpa-onnx comes as ready-made files in `AnisCore/Package.swift`. Its own package makes every build copy its whole history, which takes many minutes.
- CoreText counts upwards and UIKit downwards. Turn the whole context, not only `textMatrix`: otherwise some lines of the Quran font are drawn over the next one.
