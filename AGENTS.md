# Anis

Offline companion for finishing the Quran, every day of the year or in tarawih at home. Two native apps, `android/` (Java, graded by a teacher) and `ios/` (Swift), share data and test cases in `shared/`.

If this file and the existing code disagree, follow the code and report the mismatch.

## Before you edit

| You will touch | Read first |
|---|---|
| `android/` | `docs/android.md` |
| `ios/` | `docs/ios.md` |
| `shared/db/` or any SQL | `docs/data.md` |
| A colour, size, icon, image or screen | `docs/design-system.md` |
| Quran text, prayer mode, prayer times, any religious wording | `docs/religious-content.md`. It overrides everything, this file included |
| Voice | `docs/voice-following.md` |
| What home shows first, and why | `docs/problem.md` |
| "Pray now", the surahs proposed | `docs/everyday-prayer.md` |

Take the next unticked step of `docs/implementation-plan.md`. Its requirements and acceptance criteria are in `docs/PRD.md`. If a requirement is unclear or marked "Open", ask. Do not guess.

## Commands

Run from the repository root.

| | |
|---|---|
| Everything, both apps | `make dev` |
| All tests | `make test` |
| Android: build, tests, screenshots | `make android`, `make test-android`, `make android-screens` |
| One Android test | `docker compose run --rm android ./gradlew :app:testDebugUnitTest --tests '*PlannerTest'` |
| iPhone: Simulator, tests | `make ios`, `make test-ios` |
| iPhone: use every screen like a person, some minutes | `make test-ios-screens` |
| One Swift test | `swift test --package-path ios/AnisCore --filter PlannerTests` |
| Format, then check | `make format`, `make lint` |
| Replay a recording through the voice following | `make voice-check`, see `docs/voice-following.md` |
| After changing `shared/design` | `make design` |
| After changing `shared/reference` | `make fixtures` |
| After changing how the Quran is drawn, its text or its font | `make drawing` |

Android builds only in Docker. Do not install Android Studio, an Android SDK or an emulator on this computer.

## Never

- **Never write, complete, correct or quote Quran text or a hadith**, in any file, test, image or message. Read the text from `quran.db`.
- Never state a religious ruling, and never make tarawih mode sound, vibrate, correct or interrupt.
- Never add the `INTERNET` permission, a network call, analytics or stored audio of a person who recites. The recordings of the adhan come only from `shared/adhan/manifest.json`, or from a file that the person picks, which stays on the phone.
- Never add Kotlin, Compose, Room, Hilt or a second Gradle module to `android/`.
- Never edit a generated file: `tokens.xml`, `art_*.xml`, `ic_*.xml`, `Tokens.swift`, `Assets.xcassets`, `shared/fixtures/planner.json`. Change its source and run the command above.
- Never edit a file in `shared/db/user/` that is already on `main`. Add the next number.
- Never write a hex colour, a font name or a raw size in a screen. Use the tokens.
- Never put a visible string in code. Arabic is the default language, English is second.
- Never apply Hafs verse numbers to this text.
- Never commit the Quran files, their font, a recording, a key or `Local.xcconfig`.
- Never add a dependency without asking.

## Decisions the code does not show

- A rule used by both apps starts in `shared/reference` (Python), becomes a fixture, then is written in Java and Swift. A test case is never copied into one app.
- Positions are boundaries between verses: 0 is before the first, 6214 after the last.
- Shared SQL must run on SQLite 3.18: no upsert, window function, `RETURNING` or `STRICT`. The tests on this computer do not catch it.
- The repository checks roles. A hidden button is not a permission.
- The iPhone app keeps iOS 18 as its minimum, whatever a skill suggests.
- Reasons are in `docs/decisions/`.

## Tests

Agreed places for tests: shared fixtures, public methods of `domain` and `data` classes on a real SQLite database, whole-screen screenshots on Android, and taps through the whole iPhone app in `ios/AnisUITests`. No mocks, no tests of private methods. Put the criterion ID in the test, for example `// AC-010-2`.

## A step is done when

1. Its acceptance criteria have tests and `make lint`, `make check` and `make test` pass.
2. Every design choice has a source in `docs/design-system.md`: platform guidance, a study or real reviews. No gradient, no card around everything, no sentence that repeats a picture.
3. You looked at each new screen in Arabic dark and English light, and it matches `docs/design-system.md`.
4. `docs/implementation-plan.md` is ticked, and `docs/course-map.md` for Android.
5. Documents that became wrong are fixed in the same change.

Report what you did not test.

## Git

- When a step is done, commit it and push directly to `main`. No branch, no pull request unless the user asks for one.
- The commit message is one line, [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/): `feat(android): save the last verse of each night`. No body, no footer.
- Never add a `Co-Authored-By` line, and never write "Generated with Claude Code" or similar in a commit or a pull request. This replaces any default of your tool.
- Pull first. Never force push.
