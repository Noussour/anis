# Demo script

12 minutes on an Android phone, then questions. Each part names what the statement asks for ([course-map.md](course-map.md)). The oral date and the time allowed are not known yet (question Q1 of the [PRD](PRD.md)): if you have less time, keep parts 1, 2, 4 and 6.

## The day before

- [ ] Install the last build on the demo phone and on a second phone. Charge both
- [ ] Turn on airplane mode, turn off notifications, set the brightness to the maximum
- [ ] Try the cable or the screen sharing in the real room
- [ ] Prepare the data below on both phones, then say the whole script once with a clock
- [ ] Take a video of the script, for the case where nothing works

**Data to prepare, about 10 minutes**

| What | Value |
|---|---|
| Accounts | Sara (leader), Yacine and Amina (members). One password for the three, written on paper |
| Group | "Benali family", with the three accounts |
| Khatma 1 | "Ramadan 1447", 29 nights, started on 18 February 2026, last night logged at the end: it is finished |
| Khatma 2 | "Ramadan 1448", in the group, 29 nights, started 4 days before the demo. Nights 1 to 3 logged, night 4 left empty |
| Ribbon | On any page of the reader |

End the preparation logged out.

## The script

| Min | Who | Show | Say | Statement |
|---|---|---|---|---|
| 0 | A | Home as a guest | "Many people pray every day with the few surahs they know. Anis proposes two for this prayer. No account, no internet." | 2.7, 6 |
| 1 | A | Pray now, move the distance, Start, two touches, leave | "The letters are made for one metre. Nothing sounds or vibrates in prayer." | 6 |
| 3 | B | Khatmas as a guest, then sign up with a wrong email and a short password, then the right ones | "Each error is under its field, and the other fields keep their content." | 2.1, 2.2, 2.4 |
| 5 | B | Log in as Sara. Khatma 2: the moons, night 4 was missed | "The moon is the date. The plan was calculated again, and the app never blames." | 2.3 |
| 6 | B | Log night 4, edit the number of nights, then delete night 4 | "Add, show, edit and delete, each with a confirmation." | 2.3, 2.4 |
| 7 | C | List of khatmas: search "1447", filter by status and dates, sort by progress | "Several criteria work together." | 2.5, 2.6 |
| 8 | C | Search a word in the Quran, open the verse | "6,214 verses, on the phone." | 2.5, 6 |
| 9 | C | Log in as Yacine and open the group | "A member does not see edit and delete. The repository refuses too, not only the screen." | 2.1, 2.2 |
| 10 | A | Qibla, prayer times, turn the phone on its side | "Compass, alarm and one layout for each size." | 2.7 |
| 11 | A | Code: `ui`, `domain`, `data`, then `shared/db/user` | "Interface, logic and data are separate. The same test cases run on Android and iPhone." | 3, 4 |

If something fails: say what should happen, go to the second phone, go on.

## Questions to expect

| Question | Where the answer is |
|---|---|
| How is the password stored? | A PBKDF2 hash with its own salt, never the password. `AccountRepository` |
| What happens when the phone turns? | `onSaveInstanceState`, shown in `SummaryActivity` |
| Which service, receiver and provider? | `VoiceService`, `ReminderReceiver`, `FileProvider`: see the table of topics in [course-map.md](course-map.md) |
| Why a `ListView`? | It is the one of the course, with our own `BaseAdapter` and reused rows |
| What happens when the database changes? | `UserDatabase.onUpgrade` keeps every row |
| Why no internet? | Private by design. The manifest has no `INTERNET` permission |
| Is it allowed to read from a phone in prayer? | "Scholars differ. The app says so and gives no ruling. Ask a scholar." Never answer more than that |
| What is not finished? | Say it plainly: see the unticked lines of [implementation-plan.md](implementation-plan.md) |

Each person must be able to explain the code that they show.
