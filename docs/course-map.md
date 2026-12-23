# Course statement and course topics

The Android app is graded against "Projet : développement d'une application mobile". Every line below must be visible in the demo. Tick it when it works on a phone.

## Requirements of the statement

| Statement | In Anis | Requirement | Done |
|---|---|---|---|
| 2.1 Sign up | Account form | FR-001 | [ ] |
| 2.1 Log in, log out | Login screen, menu | FR-002 | [ ] |
| 2.1 View and edit the profile | Profile | FR-003 | [ ] |
| 2.1 Change the password | Profile | FR-004 | [ ] |
| 2.1 Delete the account | Profile, with a dialog | FR-005 | [ ] |
| 2.1 Roles | Group leader and member | FR-007 | [ ] |
| 2.2 Secure login, session, personal data | PBKDF2 hash, `session` table, no internet | FR-002, QR-001 | [ ] |
| 2.2 Access by role, restricted features | Guest, member, leader | FR-006, FR-007 | [ ] |
| 2.3 Add, list, show, edit, delete | Khatma | FR-010 to FR-014 | [ ] |
| 2.4 Forms with required fields, formats, errors, confirmations | Sign up, profile, khatma | FR-001, FR-010 | [ ] |
| 2.5 Search on one or more criteria | Quran by surah or word, khatma by name, date, member | FR-030, FR-031 | [ ] |
| 2.6 Filter by type, status, date | Khatma list | FR-032 | [ ] |
| 2.6 Sort by a chosen field | Khatma list | FR-033 | [ ] |
| 2.7 Start, login, sign up, main, navigation, lists, details, forms, profile | Screens of FR-080 | FR-080 | [ ] |
| 3 Database | SQLite, `shared/db/user` | All | [x] |
| 3 Separate interface, logic and data | `ui`, `domain`, `data` packages | [android.md](android.md) | [x] |
| 3 Consistent data, handled errors | Constraints, foreign keys, error states | QR-008 | [ ] |
| 4 Working app, documented source, database scripts, demo | Repository and this folder | A9 | [ ] |
| 6 Real data, original idea | 6,214 verses, planner, tarawih mode | FR-016, FR-051 | [ ] |

## Course topics to use, and where

| Topic | Where it is natural |
|---|---|
| Native app justified: microphone, compass, offline (ch. 1) | PRD, demo introduction |
| dp and sp, densities (ch. 2, TD 1) | `size_mushaf_tarawih`: letters near 6 mm |
| Activity life cycle (ch. 3) | `onPause` saves the reading place |
| Service (ch. 3) | Tarawih session, bound to its screen |
| `BroadcastReceiver` (ch. 3) | Restores reminders after a restart |
| `ContentProvider` (ch. 3) | `FileProvider` for the exported plan |
| Explicit intent with extras, `Bundle`, `ACTION_SEND` (ch. 4) | Open a khatma, share a plan |
| Linear, Grid, Table, Frame, Relative, Constraint layouts (ch. 5, 7) | Forms, home tiles, prayer times, tarawih screen, khatma row, qibla |
| `ListView` with a custom `BaseAdapter`, `ArrayAdapter`, `Spinner` (ch. 6) | Plan (done), khatma list, filters |
| `SQLiteOpenHelper`, `ContentValues`, `Cursor`, one model class per table (ch. 8) | `data` package |
| `SharedPreferences`, files (ch. 8) | Settings, exported plan |
| `RadioGroup`, `CheckBox`, `ProgressBar`, `AlertDialog`, `Toast` (TP) | School, reminder, progress, deletion, confirmations |

The start screen, the plan list and the database helper already use the activity, explicit intent, custom adapter, `SharedPreferences` and `SQLiteOpenHelper` topics.
