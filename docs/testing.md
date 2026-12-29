# Testing

## What is tested where

| Level | What | Command | Time |
|---|---|---|---|
| Shared | Schema rules, planner, voice measures, no recording in git | `make test-shared` | Seconds |
| iPhone domain and data | Fixtures, databases, digest | `make test-ios` | Seconds, on the Mac |
| Android domain and data | Fixtures, databases, digest, forms | `make test-android` | In Docker |
| Android screens | Screenshots drawn by Robolectric | `make android-screens` | In Docker |
| iPhone screens | Taps through the app in a Simulator | `make test-ios-screens` | Minutes, on the Mac |
| iPhone, by hand | Simulator, then real iPhone | `make ios`, `make iphone` | By hand |

`make test` runs the first three together.

## Where to put a test

Test through the public methods of the domain and data classes, and through whole screens. Do not test private methods or layout constants.

- **A rule shared by both apps:** a new case in `shared/fixtures`, produced by the reference code. Never copy a case into one app.
- **A form:** the validator in `domain/`, one case per error in the PRD.
- **A repository:** a real SQLite database, no mock. Always include the refused case, for example a member who tries to delete the group.
- **A screen:** one screenshot in Arabic dark and one in English light. Look at them before committing.

Put the criterion ID in the test: `// AC-010-2`.

## Run one test

```bash
docker compose run --rm android ./gradlew :app:testDebugUnitTest --tests '*PlannerTest'
```

```bash
swift test --package-path ios/AnisCore --filter PlannerTests
```

## Limits to remember

- **Robolectric uses its own SQLite and its own drawing.** It does not prove how an API 26 phone behaves. A teammate checks each step of the plan on a real Android phone.
- **A fold is only simulated.** `FoldTest` sends one through `androidx.window` and checks that nothing is on the hinge. Nobody has seen it on a real foldable.
- **Android screenshots differ slightly between processors.** Compare them only in the arm64 container ([Roborazzi](https://github.com/takahirom/roborazzi#faq)).
- **Fixtures are found from the test file's path.** This works on a Mac and in the Simulator, not on a real iPhone.
- **The Simulator proves nothing about microphone, compass, battery or distance.** Use the real iPhone.

To check a real phone, follow [phone-test.md](phone-test.md).

## Before each release

- [ ] `make check`, `make lint` and `make test` pass
- [ ] Airplane mode: every Must journey of the [PRD](PRD.md)
- [ ] Arabic and English, light and dark, text at 200%
- [ ] VoiceOver or TalkBack on the changed screens
- [ ] Close the app during a rak'a, then reopen it
- [ ] Update over the previous version and find the data intact
- [ ] Android: an API 26 phone and a recent one
- [ ] iPhone: 1 metre and 2 metres away, phone on a stand
