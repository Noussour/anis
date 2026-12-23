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
| Dependencies | Four AndroidX libraries. Ask before adding one |

Nobody needs Android Studio: everything runs in Docker. Teammates who prefer it need Rabbit 2 (2026.2.2) or later, and must run `make quran` once.

## Where things go

```text
io.github.noussour.anis
├── App.java            databases, repositories and the background thread
├── data/               SQL lives here only. One repository per entity, returns records
├── domain/             rules and form validators, no android.* import
└── ui/
    ├── Insets.java
    └── <feature>/      activity, adapter, row
```

Copy the shape of [`PlanActivity`](../android/app/src/main/java/io/github/noussour/anis/ui/plan/PlanActivity.java) and [`NightAdapter`](../android/app/src/main/java/io/github/noussour/anis/ui/plan/NightAdapter.java) for a new list screen.

## Rules

**Screens**
- One activity per screen, opened with an explicit intent. Pass an id in the extras, not an object.
- In `onCreate`: `EdgeToEdge.enable`, inflate the binding, `Insets.padForSystemBars`. Forms also need the keyboard inset.
- `exported="false"` for every activity except the start screen.
- Back: use `OnBackPressedCallback`. `onBackPressed()` is no longer called on recent versions.
- Keep what the person typed when the phone rotates: every field has an id, other state goes in `onSaveInstanceState`.
- Use `start` and `end`, never `left` and `right`.
- `switch` on `R.id` does not compile. Use `if`.

**Data**
- Every database call and every password hash runs in `App.background()`, then `runOnUiThread`. Check `isDestroyed()` before showing a dialog.
- `try (Cursor cursor = ...)`, `getColumnIndexOrThrow`, and `?` parameters, always.
- Several writes that belong together share one transaction.
- The repository checks the role and throws `SecurityException`. The screen only hides the action.
- SQL must work on SQLite 3.18, see [data.md](data.md).

**Forms**
- One validator per form in `domain/`, tested without Android. It returns every error at once.
- Show the error with `TextInputLayout.setError`, put the focus on the first wrong field, and confirm success with a `Toast` or a `Snackbar`.
- Also rely on the database constraints: they catch what the form forgot.

**Text and design**
- Every visible string is in `values/strings.xml` (Arabic, default) and `values-en/strings.xml`.
- Only `@color/anis_*`, `@dimen/*` and `TextAppearance.Anis.*`. Generated files are never edited.
- Rows and icons have a content description, or `importantForAccessibility="no"` when decorative.

## Commands

| | |
|---|---|
| Build the APK | `make android` |
| All tests | `make test-android` |
| Draw the screens | `make android-screens`, then look at `android/app/src/test/screenshots/` |
| Lint and format | `make lint`, `make format` |
| Anything else | `docker compose run --rm android ./gradlew <task>` |

Install the APK on a teammate's phone with `adb install -r android/app/build/outputs/apk/debug/app-debug.apk`, or send the file.

## Definition of done for a step

1. The acceptance criteria of the [PRD](PRD.md) have tests.
2. Each new screen has a screenshot in Arabic light and English dark, and someone looked at both.
3. `make lint` and `make test` pass.
4. The step is ticked in [implementation-plan.md](implementation-plan.md) and [course-map.md](course-map.md).

## Known traps

- Lint treats warnings as errors. Fix the cause. Add a `disable` only with a reason beside it.
- From API 36, a fixed height cuts Arabic letters.
- Robolectric has a newer SQLite than an API 26 phone.
- A plain JVM test cannot use `org.json` from Android, so the tests add the library.
- If Roborazzi breaks after a Gradle update, go back to the last version that worked before looking elsewhere.
