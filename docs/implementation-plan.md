# Implementation plan

Work from top to bottom. Push each finished step directly to `main`. Tick a step only when its tests pass and its screens were looked at.

## Done: shared base

- [x] User schema with roles, account deletion rule and 7 schema tests
- [x] Warsh database built from a pinned source and checked by digest
- [x] Planner, search, qibla and password rules, with shared cases passing in Python, Java and Swift
- [x] Tokens, icons, illustrations and fonts generated for both apps
- [x] Both apps start and show a real plan computed on the device

## Android (R1)

Read [android.md](android.md) first. Course topics for each step are in [course-map.md](course-map.md).

- [x] **A1 Accounts.** FR-001, FR-002, FR-006, FR-080. `AccountRepository`, `SessionRepository`, `SignUpActivity`, `LoginActivity`, form validation in `domain/`, `HomeActivity` with a grid of tiles
- [x] **A2 Profile.** FR-003, FR-004, FR-005. View, edit, change password, delete with a dialog
- [x] **A3 Khatma.** FR-010 to FR-017. `KhatmaRepository`, form, list, details with the plan, night log, recalculation
- [x] **A4 Find.** FR-031 to FR-033. Search field, type and status filters, date range, sort
- [x] **A5 Groups.** FR-007, FR-020, FR-021. Role checks in the repository, handover, export through a `FileProvider`
- [x] **A6 Reader.** FR-030, FR-040 to FR-042. Virtualised list, one verse per row, Complex's font, saved place
- [x] **A7 Prayer times and qibla.** FR-060, FR-061, FR-070. Table layout, compass sensor, reminder restored by a `BroadcastReceiver`
- [x] **A8 Tarawih screen.** FR-050 to FR-053, FR-056, FR-057, without voice following
- [x] **A10 Every size.** Phones on their side, tablets, foldables, keyboard. Drawn in Docker, not yet seen on a real tablet
- [x] **A11 Pray with any verses.** FR-058. Drawn in Docker, not yet seen on a phone
- [x] **A12 Everyday prayer.** FR-058 again: the prayer of the hour, two surahs, Al-Fatiha, what is known by heart ([everyday-prayer.md](everyday-prayer.md)). Drawn in Docker, not yet seen on a phone
- [x] **A13 Home starts with the prayer.** FR-081: the prayer of the hour first, the khatma second, tarawih first in its night ([problem.md](problem.md)). Drawn in Docker, not yet seen on a phone
- [x] **A14 One ribbon.** FR-041: the place where reading stopped, and home continues from it. Drawn in Docker, not yet seen on a phone
- [x] **A15 One scene on its side.** The night fills the window, with a panel for lists, forms and details, on phones, tablets and foldables. Drawn in Docker, not yet seen on a phone
- [x] **A16 The sky follows the prayer.** AC-081-7: dawn, day, dusk and night on home. Drawn in Docker, not yet seen on a phone
- [x] **A17 Before a prayer, one view.** AC-050-3 and AC-050-4: the distance under the text, then the surahs, then the notice. Drawn in Docker, not yet seen on a phone
- [x] **A18 Khatma next nights.** AC-012-1: "Log it" beside the night, and the next two nights listed under it with their verses and day. Drawn in Docker, not yet seen on a phone
- [x] **A19 Khatmas hero header.** AC-011-1: active khatma in the night sky at the top of the list with its gold action, remaining khatmas below. Drawn in Docker, not yet seen on a phone
- [x] **A20 Groups illustration and member badges.** AC-020-2: group illustration above the list, role with member count, and overlapping member initial badges. Drawn in Docker, not yet seen on a phone
- [x] **A21 Fill a wide window.** AC-012-2: larger moons, panels as high as their rows, short screens in the middle. Drawn in Docker, not yet seen on a tablet
- [x] **A22 Delete a logged night.** AC-015-2, AC-015-3: with a confirmation, and a message when a prayer cannot be saved any more. Drawn in Docker, not yet seen on a phone
- [x] **A23 Large text.** QR-004: every main screen drawn with text at 200%, in both languages. `LargeTextTest` fails when a word is cut
- [x] **A24 No school of law.** FR-003: removed from the forms and the code of Android
- [x] **A25 Sections with their words.** AC-080-1: a word under each picture, and the order of the language. The pictures without words of the first version are gone. Drawn on a computer, not yet seen on a phone
- [x] **A26 Timer.** FR-063: green before a prayer, red after its start, in the notification. Drawn on a computer, not yet seen on a phone
- [x] **A27 Nearest city.** FR-065: one tap, and a list with a search. Tested with invented places, not yet on a phone
- [x] **A28 Adhan.** FR-062: sound, vibration or nothing for each prayer. The alarms are tested, not yet heard on a phone
- [x] **A29 Next prayer among the notifications.** FR-063. Drawn on a computer, not yet seen on a phone
- [x] **A30 First start.** FR-082: one page. The five pages of the first version are gone. Drawn on a computer, not yet seen on a phone
- [x] **A31 Hours.** FR-083: 24 hours, 12 hours, or as the phone does. Drawn on a computer, not yet seen on a phone
- [x] **A32 Size of the app text.** FR-084: a slider with an example, above the one of the Quran. Drawn on a computer, not yet seen on a phone
- [x] **A33 French.** FR-085. Drawn on a computer with text at 200%, not yet read by another person
- [x] **A34 First start without scrolling.** AC-082-5. Measured on three sizes of window, not yet seen on a phone
- [x] **A35 Timer from the nearest prayer.** AC-063-2, AC-064-3. The next prayer stands out. Drawn on a computer, not yet seen on a phone
- [x] **A36 Reminders of each prayer.** FR-061, and the next prayer shown from the start (AC-063-4). The alarms are tested, not yet heard on a phone
- [x] **A37 Surah and page of the reader.** AC-040-2. Drawn on a computer, not yet seen on a phone
- [x] **A38 Prayer times that are calm.** FR-064, FR-066: both ends in minutes, "Now", and one sheet for each prayer. Drawn on a computer, not yet seen on a phone
- [x] **A39 Home without a timer.** AC-064-4, AC-081-8, AC-081-9: the start of this prayer, the next one in minutes, and tools with their names. Drawn on a computer, not yet seen on a phone
- [x] **A40 One page at the first start.** AC-082-1, AC-082-2, AC-082-5. Drawn on a computer, not yet seen on a phone
- [x] **A41 The way of the sun.** AC-064-5: a line that grows wider until now, and a sun that travels to its place and does not look like a prayer. After a try on a Pixel 8 Pro in Arabic
- [x] **A42 Voices of the adhan.** FR-067: two old recordings, whole, and those that the person adds, one of them for Fajr. Tested on a computer, not yet heard on a phone nor approved, see [religious-content.md](religious-content.md)
- [x] **A43 Cities of the world.** FR-060, FR-065: 7,000 cities, their summer time and the method of their country. Tested on a computer, not yet on a phone. No method is compared with an official table
- [x] **A44 Asr of the Hanafi school.** AC-060-5: one choice under the prayer times, for the adhan and the reminder too. Tested on a computer, not yet on a phone
- [ ] **A9 Delivery.** A teammate runs the app on an API 26 phone and a recent one: compass, microphone, reminder after a restart, one full evening of tarawih mode. Then tick the last column of [course-map.md](course-map.md), and prepare the data of [demo.md](demo.md) on the demo phone. The lists to follow are in [phone-test.md](phone-test.md)

## iPhone (R2)

Read [ios.md](ios.md) first. Every rule runs the same cases as Android. All the steps below were looked at in the Simulator, in both languages, themes and orientations, and with large text.

- [x] **I1 Khatma.** FR-010 to FR-017, FR-031 to FR-033
- [x] **I2 Reader.** FR-030, FR-040 to FR-042
- [x] **I3 Tarawih mode.** FR-050 to FR-053, FR-056, FR-057
- [x] **I4 Prayer times and qibla.** FR-060, FR-061, FR-070
- [x] **I5 Accounts and groups.** FR-001 to FR-007, FR-020, FR-021
- [x] **I7 Every size.** iPad and iPhone Duo, closed, half open and open. Looked at in the Simulator
- [x] **I8 Pray with any verses.** FR-058
- [x] **I9 Everyday prayer.** FR-058 again. Tried in the Simulator with the voice of a computer
- [x] **I10 Home starts with the prayer.** FR-081. Tried in the Simulator
- [x] **I11 One ribbon.** FR-041. Tried in the Simulator
- [x] **I12 One scene on its side.** The night fills the window, with a panel for lists, forms and details. Tried in the Simulator on a large iPhone, not on an iPad
- [x] **I13 The sky follows the prayer.** AC-081-7: dawn, day, dusk and night on home. Tried in the Simulator
- [x] **I14 Before a prayer, one view.** AC-050-3 and AC-050-4: the distance under the text, then the surahs, then the notice. Tried in the Simulator
- [x] **I15 Khatma next nights.** AC-012-1: "Log it" beside the night, and the next two nights listed under it with their verses and day. Tried in the Simulator
- [x] **I16 Khatmas hero header.** AC-011-1: active khatma in the night sky at the top of the list with its gold action, remaining khatmas below. Tried in the Simulator
- [x] **I17 Groups illustration and member badges.** AC-020-2: group illustration above the list, role with member count, and overlapping member initial badges. Tried in the Simulator
- [x] **I18 Fill a wide window.** AC-012-2: larger moons, panels as high as their rows, short screens in the middle. Tried in the Simulator on a 13-inch iPad, both ways
- [x] **I19 Delete a logged night.** AC-015-2, AC-015-3: with a confirmation, and a message when a prayer cannot be saved any more. Tried in the Simulator
- [x] **I20 Large text and a test that taps.** QR-004: no word cut at the largest text size, and the whole app used like a person by `make test-ios-screens`. Tried in the Simulator, in both languages
- [x] **I21 The same screens as Android.** FR-064, AC-081-8, AC-081-9, FR-082: both prayers in minutes, "Now", tools with their names, and the first start in one page with its picture. Tried in the Simulator
- [x] **I22 Choices of each prayer.** FR-061, FR-062, FR-066: one sheet for the sound and the reminder of a prayer, and the same one for all of them. The reminder before Isha of an older version stays. Tried in the Simulator, not yet heard on a phone
- [x] **I23 The way of the sun.** AC-064-5, as on Android. Tried in the Simulator
- [x] **I24 Voices of the adhan.** FR-067: the same ones, 30 seconds at most. Tried in the Simulator, not yet heard on a phone nor approved
- [x] **I25 Cities of the world.** FR-060, AC-065-5, as on Android, without the nearest city. Tried in the Simulator
- [x] **I26 Asr of the Hanafi school.** AC-060-5, as on Android. Tried in the Simulator
- [ ] **I6 Real iPhone.** Compass, microphone, reminder, reading at 1 and 2 metres, one full evening of tarawih mode

## Voice (R3)

Read [voice-following.md](voice-following.md) first.

- [x] **V1** Measure on published recordings, from files
- [x] **V2** FR-054 and FR-055 in both apps
- [x] **V6** FR-043 in both apps. Tried with recordings in the iPhone Simulator, not yet with a voice on a phone
- [x] **V7** The voice is found anywhere in the Quran, in both readers. Measured on recordings, not yet with a voice on a phone
- [x] **V8** Al-Fatiha shows the next surah in an everyday prayer. Tried with letters and the voice of a computer
- [ ] **V3** Record our own test set at 1 and 2 metres, with consent, and measure again. Ready: [guide](voice/recording-guide.md), form, measuring tool. Waiting for the [legal check](voice/legal-check.md) and the people
- [ ] **V4** One hour on a real iPhone and a real Android phone
- [ ] **V5** Go or no-go on 17 January 2027
