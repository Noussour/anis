# Course statement and course topics

The Android app is graded against "Projet : développement d'une application mobile". Every line below must be visible in the demo. "Built" means written and tested in Docker. "On a phone" is ticked by the teammate who saw it work on a real one.

## Requirements of the statement

| Statement | In Anis | Requirement | Built | On a phone |
|---|---|---|---|---|
| 2.1 Sign up | Account form | FR-001 | [x] | [ ] |
| 2.1 Log in, log out | Login screen, menu | FR-002 | [x] | [ ] |
| 2.1 View and edit the profile | Profile | FR-003 | [x] | [ ] |
| 2.1 Change the password | Profile | FR-004 | [x] | [ ] |
| 2.1 Delete the account | Profile, with a dialog | FR-005 | [x] | [ ] |
| 2.1 Roles | Group leader and member | FR-007 | [x] | [ ] |
| 2.2 Secure login, session, personal data | PBKDF2 hash, `session` table, no internet | FR-002, QR-001 | [x] | [ ] |
| 2.2 Access by role, restricted features | Guest, member, leader | FR-006, FR-007 | [x] | [ ] |
| 2.3 Add, list, show, edit, delete | Khatma | FR-010 to FR-014 | [x] | [ ] |
| 2.4 Forms with required fields, formats, errors, confirmations | Sign up, profile, khatma | FR-001, FR-010 | [x] | [ ] |
| 2.5 Search on one or more criteria | Quran by surah or word, khatma by name, date, member | FR-030, FR-031 | [x] | [ ] |
| 2.6 Filter by type, status, date | Khatma list | FR-032 | [x] | [ ] |
| 2.6 Sort by a chosen field | Khatma list | FR-033 | [x] | [ ] |
| 2.7 Start, login, sign up, main, navigation, lists, details, forms, profile | Screens of FR-080 | FR-080 | [x] | [ ] |
| 3 Database | SQLite, `shared/db/user` | All | [x] | [ ] |
| 3 Separate interface, logic and data | `ui`, `domain`, `data` packages | [android.md](android.md) | [x] | [ ] |
| 3 Consistent data, handled errors | Constraints, foreign keys, error states | QR-008 | [x] | [ ] |
| 4 Working app, documented source, database scripts, demo | Repository and this folder | A9 | [ ] | [ ] |
| 6 Real data, original idea | 6,214 verses, planner, tarawih mode | FR-016, FR-051 | [x] | [ ] |

## Course topics to use, and where

| Topic | Where to show it |
|---|---|
| Native app justified: microphone, compass, offline (ch. 1) | PRD, demo introduction |
| dp and sp, densities (ch. 2, TD 1) | `size_mushaf_tarawih`: letters near 6 mm. The text size slider |
| Activity life cycle (ch. 3) | `ReaderActivity.onPause` saves the place, `TarawihActivity` saves the rak'a |
| Location, asked at the moment of its use | `Locator`, `CityActivity`: the nearest city |
| Service (ch. 3) | `VoiceService`, bound to the reader or the tarawih screen, with its own thread |
| `BroadcastReceiver` (ch. 3) | `ReminderReceiver` in the manifest (restart, alarms of the reminder, the adhan and the next prayer). A dynamic one, `EveryMinute`, in `PrayersActivity` and `HomeActivity` |
| `ContentProvider` (ch. 3) | `FileProvider` for the exported plan |
| Explicit intent with extras, `Bundle`, `ACTION_SEND` (ch. 4) | Open a khatma, `onSaveInstanceState` in the forms, `PlanFile` |
| Stack of activities, intent flags | `Sections`: one instance of each section, brought to the front |
| One app for phones and tablets: `layout-w600dp`, `values-h480dp`, size in dp | `screen_sections.xml`, `Room`, `TwoPanes`, `Fold` |
| Linear, Grid, Table, Frame, Relative, Constraint layouts (ch. 5, 7) | Forms, filters of the khatmas, prayer times, tarawih screen, khatma row, qibla |
| `ListView` with a custom `BaseAdapter`, `ArrayAdapter`, `Spinner` (ch. 6) | `KhatmaAdapter`, `QuranAdapter`, `ReaderAdapter`, cities and filters. `KnownSurahsActivity`: a list with several choices. `AdhanSoundActivity`: rows with a sign that plays, and a footer. `SoundFiles`: a `ContentResolver` that adds to the sounds of the phone |
| `SQLiteOpenHelper`, `ContentValues`, `Cursor`, one model class per table (ch. 8) | `data` package. `UserDatabase.onUpgrade` keeps every row, tried from version 1 to 3 |
| `SharedPreferences`, files (ch. 8) | `Settings`, `PrayerDraftStore`, exported plan |
| `RadioGroup`, `NumberPicker`, switch, progress ring, `AlertDialog`, `Toast` (TP) | Theme, last verse, reminder, khatma row, deletion, confirmations. `PopupMenu` for the prayer of the hour, `BottomSheetDialog` for the choices of one prayer |
| Own views: `onDraw`, `onMeasure`, `attrs.xml` | `ui/sky`: moon, day arc, qibla dial. `QuranTextView`: no word cut in two. `TwoPanes`, `Column`. `FittingPage`: a page that never scrolls |
