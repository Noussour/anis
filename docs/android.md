# Android guide

Read this before editing `android/`. The app is graded, so it uses what the course teaches: Java, XML views, activities, `ListView`, `SQLiteOpenHelper`.

## Stack

| | |
|---|---|
| Language | Java 17 source, JDK 21 toolchain. No Kotlin file |
| Interface | XML, ViewBinding, Material 3. No Compose |
| Android | `minSdk` 26, `targetSdk` 37 |
| Build | Android Gradle Plugin 9.5, Gradle 9.9, versions in [`libs.versions.toml`](../android/gradle/libs.versions.toml) |
| Database | `SQLiteOpenHelper`. No Room |
| Dependencies | Five AndroidX libraries. Ask before adding one |

Nobody needs Android Studio: everything runs in Docker. Teammates who prefer it need Rabbit 2 (2026.2.2) or later, and must run `make quran voice adhan` once.

## Where things go

```text
io.github.noussour.anis
├── App.java            databases, repositories and the background thread
├── data/               SQL lives here only. One repository per entity, returns records
├── domain/             rules and form validators, no android.* import
└── ui/
    ├── Screen.java         base activity: toolbar, sections bar, background work, errors
    ├── MemberScreen.java   base of the screens that need an account
    ├── Words, Language     numbers, dates and names in the right language
    ├── Fields, Ask         form helpers, dialogs
    ├── LargeText, Insets   text at 200%, system bars and keyboard
    ├── Room                how much room the window has: the only place that decides a layout
    ├── Fold                where a half open phone is folded. `Screen.onFold` tells it to a screen
    ├── TwoPanes, Column, ReadableList   two parts side by side, widest line of a form or a list
    ├── StepperView, TileView, EvenGrid   small views shared by several screens
    ├── sky/                the night scene, moons, day arc and qibla dial, drawn in code
    ├── voice/              the microphone and the model, for the reader and tarawih mode
    └── <feature>/          account, group, home, khatma, prayer, quran, settings, tarawih, welcome
```

Copy the shape of [`KhatmasActivity`](../android/app/src/main/java/io/github/noussour/anis/ui/khatma/KhatmasActivity.java) and [`KhatmaAdapter`](../android/app/src/main/java/io/github/noussour/anis/ui/khatma/KhatmaAdapter.java) for a new list screen.

## Rules

**Screens**
- One activity per screen, opened with an explicit intent. Pass an id in the extras, not an object.
- Extend `Screen`, inflate the binding, then call `show(root, toolbar)` or `showSection(root, id)`. They handle the system bars, the keyboard and Back.
- A screen that needs an account extends `MemberScreen` and starts its work in `onAccount`. It opens the login screen for a guest, or overrides `onGuest` when it has something to show.
- `exported="false"` for every activity except the start screen.
- Back: use `OnBackPressedCallback`. `onBackPressed()` is no longer called on recent versions.
- The five main sections stay open under each other, so each keeps its scroll, search and filters. Open one with `openSection`, never with an intent of your own, or it would exist twice. It can come back after a long time: read again in `onResume` what another screen can change.
- Motion between screens comes from `Animation.Anis.Screen` in the theme and from `Sections`. The system plays it, and removes it when the person turned animations off. No animation code in a screen.
- Keep what the person typed when the phone rotates: every field has an id, other state goes in `onSaveInstanceState`.
- Every screen works in every window. Ask `Room`, never the kind of device. See "Every screen size" in [design-system.md](design-system.md). `screen_sections.xml` has two versions: a bar at the bottom, and a rail in `layout-w600dp`.
- What fills a screen on a phone and a part of it on a tablet is a pane, without an activity of its own: `KhatmaPane`, `ReaderPane`.
- Use `start` and `end`, never `left` and `right`.
- `switch` on `R.id` does not compile. Use `if`.

**Data**
- Every database call and every password hash goes through `Screen.load(work, show)`: the work runs in the background, and `show` is skipped when the screen is closed.
- `try (Cursor cursor = ...)`, `getColumnIndexOrThrow`, and `?` parameters, always.
- Several writes that belong together share one transaction.
- The repository checks the role and throws `SecurityException`. The screen only hides the action.
- SQL must work on SQLite 3.18, see [data.md](data.md).

**Forms**
- One validator per form in `domain/`, tested without Android. It returns every error at once.
- Show the error with `TextInputLayout.setError`, put the focus on the first wrong field, and confirm success with a `Toast` or a `Snackbar`.
- Also rely on the database constraints: they catch what the form forgot.

**Text and design**
- Every visible string is in `values/strings.xml` (Arabic, default), `values-en/strings.xml` and `values-fr/strings.xml`.
- Only `@color/anis_*`, `@dimen/*` and `TextAppearance.Anis.*`. Generated files are never edited.
- Rows and icons have a content description, or `importantForAccessibility="no"` when decorative.

## Commands

| | |
|---|---|
| Build the APK | `make android` |
| Build a small APK to send to a phone | `make android-light` |
| All tests | `make test-android` |
| Draw the screens, on a phone and in larger windows | `make android-screens`, then look at `android/app/src/test/screenshots/` |
| Lint and format | `make lint`, `make format` |
| Anything else | `docker compose run --rm android ./gradlew <task>` |

Install the APK on a teammate's phone with `adb install -r android/app/build/outputs/apk/debug/app-debug.apk`, or send the file.

The light APK is the release build: about 50 MB instead of 120, for 64-bit phones only. R8 shortens its code, so try the voice, an account and a prayer in it. It is signed with the debug key of this computer, so it replaces the debug app without losing data, and it must never go to a store.

## Definition of done for a step

1. The acceptance criteria of the [PRD](PRD.md) have tests.
2. Each new screen has a screenshot in Arabic dark and English light, and someone looked at both. It is also in `LargeTextTest`, which draws it with text at 200% and fails when a word is cut.
3. `make lint` and `make test` pass.
4. The step is ticked in [implementation-plan.md](implementation-plan.md) and [course-map.md](course-map.md).

## Known traps

- `VoiceService` needs a real phone: the speech library has no version for the computer that runs the tests. `VoiceFollower` takes the recognizer as an interface, so the rest can be tested.
- Regular expressions are not the same on a phone and in the tests. Android refuses `Pattern.UNICODE_CHARACTER_CLASS` and stops the app, and its `\d` and `\s` always accept every language. Write `\p{Nd}` and `\p{Z}` when it matters.
- `VoiceService` calls the library through Java objects that C++ reads by name. `proguard-rules.pro` keeps them.
- A `Spinner` row needs `textAlignment="viewStart"` and `layoutDirection="locale"`, or Arabic starts on the wrong side.
- `textDirection="locale"` and `layoutDirection="locale"` follow the language of the phone, not the one of the app. Use `@integer/text_direction` and `@integer/layout_direction`. `Language` chooses Arabic when the phone speaks neither Arabic nor English.
- With a keyboard, `setSelection` does nothing in a list without a row to select. `ReadableList` answers that it is in touch mode when it holds a text.
- Two layouts in the same window can use the same id, and Android then mixes their saved states and stops the app. `Room.putBeside` keeps the detail out of the state of the list.
- Robolectric has no system bars and no camera. `WindowScreenshotTest` adds them, or a covered button would not be seen.
- A dialog closes when the phone is turned, with what was typed in it. The forms keep their text.
- A `ListView` forgets its place when it is laid out without rows, which happens when a screen is created again and its rows come from the background. Save `list.onSaveInstanceState()` and give it back with the rows, as `KhatmasActivity` does.
- Robolectric has no stack of activities. `SectionsTest` checks the intents. The order of the screens needs a phone.
- With more nights than verses, a night can be empty: check `Night.isEmpty()`.
- The reminders, the adhan and the next prayer use exact alarms (`Alarms.setExact`), with `USE_EXACT_ALARM` from Android 13. Google Play accepts that permission only for alarm and calendar apps, so a publication there needs a declaration, or `SCHEDULE_EXACT_ALARM` alone.
- The sound of a notification channel never changes after its creation. `Adhan` makes a new channel for each sound and deletes those that no prayer uses.
- The recordings are found by name, as `android.resource://`, because the number of a resource changes with each version. `res/raw/keep.xml` keeps them in the release build.
- The system plays a notification, not the app, so it cannot read a file that only Anis sees. `SoundFiles` copies the adhan that the person adds among the notification sounds of the phone. They stay there when Anis is removed.
- Some makers stop the alarms of apps that they consider unused. The adhan screen then leads to the battery settings.
- Lint treats warnings as errors. Fix the cause. Add a `disable` only with a reason beside it.
- A `ListView` reports its first row before it draws anything. `TarawihActivity` waits for a child, or it would save the start of the text as the place.
- `RelativeSizeSpan` does not give an exact width, because each size rounds its letters. `QuranTextView` measures again.
- From API 36, a fixed height cuts Arabic letters.
- Robolectric has a newer SQLite than an API 26 phone.
- A plain JVM test cannot use `org.json` from Android, so the tests add the library.
- If Roborazzi breaks after a Gradle update, go back to the last version that worked before looking elsewhere.
