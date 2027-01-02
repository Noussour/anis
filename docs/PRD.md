# Anis: product requirements

| | |
|---|---|
| Status | Ready to implement, waiting for the team's review. Items marked "Open" need an answer first |
| Last updated | 2026-12-23 |
| Team | HADJ ARAB Adel, BECHAR Walid, BENALIA Mohamed |
| Order of work | Shared base (done), then Android, then iPhone. See [implementation-plan.md](implementation-plan.md) |

## 1. Summary

Anis (أنيس, "companion") helps a person pray with more of the Quran than they know by heart. Every day, it names the prayer of the hour, puts two surahs in front of the person in large Warsh text, follows the voice, and brings the surahs back until they are known. For someone who wants to finish the Quran, during Ramadan in tarawih or a little every day of the year, it also plans each part and recalculates the plan from what was really recited. It works fully offline. An account is optional and stays on the phone.

## 2. Problem and evidence

**Every day.** Most people pray with the few surahs they know, repeat them, get tired of them and forget others. Some already write the words on paper, or stick them on a wall, to read them in prayer. The study, with its sources and its limits, is in [problem.md](problem.md).

**To finish the Quran.** People who pray at home and have not memorised it hold a mushaf, turn pages, and lose count of where the night should stop. Missing one night makes a fixed plan wrong for the rest of the month.

- **The arithmetic is real work.** The Madinah Warsh mushaf has 604 pages. In 29 nights that is 20.8 pages a night, or 2.6 pages per rak'a with 8 rak'at. If the first 10 nights go as planned and the 11th is missed, the load rises to 22.0 pages.
- **Existing apps cover parts of it.** Several already have a prayer mode or follow the voice: [Utlu](https://getutlu.app/features), [Quran Prompter](https://play.google.com/store/apps/details?id=app.alketab.prompter), [Tilawa](https://tilawa.ai/en/app/prayer-companion/), [Mushaf Al-Tilawa](https://play.google.com/store/apps/details?id=app.mushaf). In our review of December 2026 we found none that combines Warsh voice following, a prayer mode at home, rak'a tracking, and a plan recalculated from the real recitation.
- **Never call Anis "the first" app of its kind.** That would be false.

## 3. Users and situations

| Situation | What the person needs |
|---|---|
| Prays five times a day with the same few surahs | Another surah in front of the eyes at once, and a way to learn it |
| Has no khatma, and it is not Ramadan | An app that is just as useful, and never asks for a plan |
| Prays tarawih alone at home, reads from the text | Large text, the exact stop for each rak'a, hands free |
| Misses two nights | A new plan that still finishes, with the extra load stated |
| Family finishes one khatma together | One shared plan, one person in charge, everyone's progress |
| Wants to read outside prayer, any day of the year | A clean reader that remembers the place |
| Opens the app for the first time in airplane mode | Everything useful works, no login wall |

## 4. Goals and success measures

Anis has no analytics, so every measure is a test or an observation.

| ID | Measure | How we check |
|---|---|---|
| SC-001 | Android and iPhone give identical plans, search results, qibla angles and password hashes | Both test suites pass on `shared/fixtures` |
| SC-002 | The displayed Quran text equals the reference text, byte for byte | Digest check at build time and on the phone |
| SC-003 | Every requirement of the course statement can be shown in the demo | [course-map.md](course-map.md), each line ticked |
| SC-004 | Every Must journey works in airplane mode | Manual run before each release |
| SC-005 | 3 people each complete 8 rak'at from the screen without losing their line | Moderated test at home before Ramadan |
| SC-006 | Voice following turns the page too early 0 times over at least 100 pages | Recorded test set, see [voice-following.md](voice-following.md) |

## 5. Scope by release

| Release | Content | Date |
|---|---|---|
| R1 Android | Every Must for Android: accounts, khatma, groups, search, filter, sort, reader, prayer times, qibla | Course deadline, Open |
| R2 iPhone | Reader, khatma plan, tarawih mode without voice following, prayer times, qibla, accounts, groups | Before Ramadan, expected 8 February 2027, first tarawih on the evening of 7 February |
| R3 Voice | Voice following in tarawih mode, only if it passes SC-006 on real phones | Built on 24 December 2026. Go or no-go on 17 January 2027 |

R2 works without R3: a tap or a steady pace turns the pages.

## 6. Non-goals

- No correction, sound, vibration or message during prayer.
- No use for leading people in a mosque. An everyday prayer may be an obligatory one, and Anis never says that reading from a screen in it is allowed ([religious-content.md](religious-content.md)).
- No tafsir, translation, hadith, adhkar, or fatwa.
- No internet, server, cloud account, ads, analytics or stored audio.
- No other riwaya in R1 to R3. The database keeps a `riwaya` field so Hafs can be added later.
- No streaks, badges or rankings between people.

## 7. Main journeys

1. **Pray every day (Must).** Open, tap "Pray now", tap Start. No account, no plan, no question.
2. **Plan (Must).** Create a khatma for every day or for tarawih, with a start date and a length. See each day's or night's stop.
3. **Pray (Must on iPhone, Should on Android).** Open tonight, check the settings, put the phone down, pray, then confirm what was recited.
4. **Recover (Must).** Miss a night, open the app, accept the new plan.
5. **Share (Must on Android).** Create a group, add members, see everyone's progress.

## 8. Functional requirements

Rules for this list: an ID is never reused. "Must" is needed for the release, "Should" is wanted, "Later" is not planned yet. Put the criterion ID in the test name or its comment, for example `// AC-012-1`.

### Accounts

**FR-001 (Must, Android; Should, iPhone) Sign up.** When a visitor submits a name, an email, a password and its confirmation, the app shall create an account on the phone and open a session.
- AC-001-1: Given an email already used, in any letter case, when the form is submitted, then the app shows an error under the email field and creates nothing.
- AC-001-2: Given a password under 8 characters or two different passwords, then the error is under that field and the other fields keep their content.
- AC-001-3: After success, the app shows a confirmation and the home screen.

**FR-002 (Must, Android; Should, iPhone) Log in and out.** When the email and password match, the app shall open a session that survives a restart, until the person logs out.
- AC-002-1: A wrong email and a wrong password give the same message.
- AC-002-2: After logging out, the Back button does not return to a restricted screen.

**FR-003 (Must, Android; Should, iPhone) Profile.** The app shall show the profile and let its owner edit the name, email and city. The iPhone app still shows the school of law, which Android no longer asks for.
- AC-003-1: An invalid email is refused with an error on the field, and the stored value does not change.

**FR-004 (Must, Android; Should, iPhone) Change password.** When the current password is correct, the app shall replace the hash and the salt.
- AC-004-1: With a wrong current password, nothing changes and the field shows an error.

**FR-005 (Must, Android; Should, iPhone) Delete account.** When the owner confirms with the password, the app shall delete the account and all its data.
- AC-005-1: Given a leader of a group with other members, then the app asks them to choose a new leader or delete the group first.
- AC-005-2: After deletion, no row of that person remains in `khatma`, `night_log`, `rakaa_log`, `membership` or `session`.

**FR-006 (Must, both) Guest mode.** While nobody is logged in, the app shall give access to the reader, an example plan, prayer times, qibla and tarawih mode.
- AC-006-1: Opening saved khatmas, history, groups or the profile as a guest shows the login screen, and returns to the requested screen after login.

**FR-007 (Must, Android; Should, iPhone) Roles.** The app shall allow only a group's leader to edit or delete the group and its khatma, and to add or remove members. A member can read the plan and log their own nights.
- AC-007-1: A member does not see the edit and delete actions.
- AC-007-2: The repository method itself refuses a member, even when called from another screen.

### Khatma, the main entity

**FR-010 (Must, both) Create.** When the form is valid, the app shall save a khatma with a name, a type (alone or group), a kind (every day or tarawih), a start date, a length and an optional note. Tarawih has 1 to 30 nights and an even number of 2 to 40 rak'at. A daily khatma has 1 to 366 days and no rak'at.
- AC-010-1: Default values are 30 days, or 29 nights and 8 rak'at. The 30th night stays free as a reserve.
- AC-010-2: Each invalid field shows its own error. A confirmation follows a successful save.
- AC-010-3: The form proposes tarawih in Sha'ban and Ramadan, and every day in the other months.
- AC-010-4: A daily khatma never speaks of nights, prayer, rak'at or Ramadan, and never shows the notice of FR-050.

**FR-011 (Must, both) List.** The app shall list the person's khatmas with name, type, status, dates and progress. An empty list explains what a khatma is and offers to create one.
- AC-011-1: When an active khatma is in progress and no filter is active, it stands at the top in a night sky with its progress, tonight's verses and a button to pray or read; the other khatmas follow below. The sky scrolls away with a list that is longer than the screen.

**FR-012 (Must, both) Details.** The app shall show each night's start, stop and pages, each rak'a's stop, and what was really recited.
- AC-012-1: Under a night, the next two nights are listed with their verses and their day. A tap opens one, also when its moon is in the next month.
- AC-012-2: In a wide window the moons stand seven in a row beside the night, or ten in a row above it, and grow with the room.

**FR-013 (Must, both) Edit.** When the number of nights, the rak'at or the dates change, the app shall recalculate only the nights not yet recited. The kind can change until something is logged.

**FR-014 (Must, both) Delete.** When the person confirms in a dialog that names the khatma, the app shall delete it with its logs.

**FR-015 (Must, both) Log a night.** When a night ends, the app shall save the last verse recited. It proposes the planned verse and lets the person correct it.
- AC-015-1: Logging the same night twice updates the first entry.
- AC-015-2: A logged night or day can be deleted after a confirmation. The next logged one then starts earlier, and the plan is calculated again.
- AC-015-3: When the khatma was deleted before the prayer is saved, or the person left its group, the app says that the prayer cannot be saved.

**FR-016 (Must, both) Recalculate.** When the real position differs from the plan, the app shall compute the remaining nights from the real position and state the change in load.
- AC-016-1: Test data: the "missed" cases and `loadChanges` in `shared/fixtures/planner.json`.
- AC-016-2: The message is neutral. It never blames the person.

**FR-017 (Must, both) Finish.** When the last verse is logged, the app shall set the status to finished. A group khatma is finished when everyone in the group has reached the last verse.

### Groups

**FR-020 (Must, Android; Should, iPhone) Create and manage.** The app shall let a logged-in person create a group, add accounts that exist on this phone, remove members, and hand over the leadership.
- AC-020-1: After a handover the former leader is a member.
- AC-020-2: In the groups list, each group shows the person's role, the number of members and up to three member initial badges (two initials and "+N" when more than three).

**FR-021 (Should, Android) Share.** When the person taps Share, the app shall export the plan to a text file and open the system share sheet.

### Search, filter, sort

**FR-030 (Must, both) Search the Quran.** When the person types a surah name or a word, the app shall list the matching surahs and verses, with diacritics ignored.
- AC-030-1: The query is normalised as in `shared/fixtures/search.json`. The displayed verse is always the original text.
- AC-030-2: No match shows a message with a way to clear the search.

**FR-031 (Must, Android; Should, iPhone) Search khatmas** by name, date and member.

**FR-032 (Must, Android; Should, iPhone) Filter khatmas** by type, by status and by a range of dates. Filters combine.

**FR-033 (Must, Android; Should, iPhone) Sort khatmas** by name, start date or progress, in both directions.

### Reader

**FR-040 (Must, both) Read.** The app shall show the Warsh text with the Complex's own font, and open any surah, page or verse.
- AC-040-1: If the text's digest does not match, the app shows an explanation and no Quran text.
- AC-040-2: On Android, the name of the surah and the page are the title of the reader. A tap on one opens the list of surahs, a tap on the other the choice of a page.

**FR-041 (Must, both) Keep the place.** The app shall keep one ribbon, like the one of a paper mushaf, at the verse where the person stopped reading, show it in the margin of the page, and offer on home to continue from it.
- AC-041-1: The person can touch any verse and put the ribbon there.
- AC-041-0: The top of the reader names the surah and the verse where the voice is, or else the first verse on the screen, and follows them.
- AC-041-2: The ribbon goes alone with someone who reads on from it: to the next verses, once they stayed on the screen for 5 seconds, or to the verse that the voice is at. It never goes back alone.
- AC-041-3: Opening a surah, a page or a search result does not move the ribbon. Only the first reading of all puts it without being asked.
- AC-041-4: "Continue" opens the page of the ribbon, scrolled to its verse, with a band behind it until the page is turned.

**FR-042 (Must, both) Text size.** The app shall let the person change the mushaf text size separately from the interface text size.

**FR-043 (Should, both) Follow a person who reads aloud.** Where the person turns on the microphone in the reader, the app shall find the verse being recited anywhere in the Quran, open its page, put a band behind the words recited, and scroll and turn the pages with the voice. All of it runs on the phone, and the app never corrects.
- AC-043-1: The person can start at any verse of the Quran, and go on in another surah without a touch. No verse has a band until the place is found.
- AC-043-2: When the person moves to another page, the band goes away, and the verses of that page are the first ones looked for.
- AC-043-3: Listening stops when the person leaves the reader or opens another app.

### Tarawih mode

**FR-050 (Must, iPhone; Should, Android) Prepare.** Before the prayer starts, the app shall show tonight's portion, the text size, the way the text advances, and a reminder to silence the phone. Nothing is asked after the start.
- AC-050-1: For tarawih, a notice states that the mode is for voluntary prayers and that the schools of law differ on reading from a mushaf in prayer. Its wording comes from [religious-content.md](religious-content.md).
- AC-050-2: An everyday prayer (FR-058) has no choice of movement, and the microphone is asked for at the start. If it is refused, the prayer can start with touches.
- AC-050-3: On an ordinary phone, at the ordinary text size and one metre, the text, its size, the choice of the verses (from any place, or two surahs) and the notice are seen without scrolling.
- AC-050-4: The first line of the preview is whole at every size, once the finger has left the slider.

**FR-051 (Must, iPhone; Should, Android) Show.** While tarawih mode is open, the app shall keep the screen on, use a dark background, and show only the text, the name of the surah, the page number, the rak'a number, a bar with the progress of the rak'a, and the stop mark. A daily reading has no rak'a, so the bar shows the progress of the whole reading.
- AC-051-0: In a prayer from any place with the voice, the name of the surah appears once the voice is found, never before. It changes only with the surah. The number of the verse is in the text, and not at the top, where it would change every few seconds.
- AC-051-1: The bar is empty at the first word of the rak'a, never goes back while the recitation goes on, and is full at the mark.

**FR-052 (Must, iPhone; Should, Android) Pages.** The app shall show the pages of the mushaf one at a time. A new rak'a starts a new page. A page that does not fit at the chosen size scrolls until its end, and only then the next page comes. A tap on the lower half goes on by a screen, a tap on the upper half goes back by one, and a swipe to the side turns a whole page. The first words of the next page are visible at the end of a page, except where a rak'a ends.
- AC-052-1: Every word of the portion is shown once, whole and in order, at every text size.
- AC-052-2: A movement by the app rests between two lines, and a tap never skips a line.

**FR-053 (Should, both) Steady pace.** Where the person chose it before the prayer, the app shall highlight the verses one after the other at a fixed pace, scroll and turn the pages, and stop at the end of each rak'a until a tap.

**FR-054 (Should, both) Follow the voice.** Where the person chose it before the prayer, the app shall put a band behind the words recited in the verse, keep their line in the upper third of the screen, and turn the page when its last word is recited. The page turns alone only forward, except in a reading from any place, or after another surah than the proposed one (FR-058). All of it runs on the phone.

**FR-055 (Should, both) Lost.** If the words are not found, the app shall leave the text still and accept a tap. Without a microphone nothing is highlighted.

**FR-056 (Must, both) Silence.** While tarawih mode is open, the app shall produce no sound, vibration, notification or correction.

**FR-057 (Must, iPhone; Should, Android) Confirm.** When tarawih mode closes, the app shall show its estimate of the rak'at and the last verse, and save them only after the person confirms or corrects them.

**FR-058 (Should, both) Everyday prayer.** At any time of the day and without a khatma, the app shall name the prayer of this hour and follow the voice from any place of the Quran. The person can choose two surahs instead, proposed for the first two rak'at. The reasons are in [everyday-prayer.md](everyday-prayer.md).
- AC-058-1: The two surahs are different, in the order of the mushaf, and not the same from one prayer to the next. The person can ask for others, or choose any verses.
- AC-058-2: Al-Fatiha never moves the text to itself. When it is heard once more, the verses of the next rak'a are shown.
- AC-058-3: Nothing is saved in a khatma. A khatma prayer that waits for a confirmation is confirmed first.
- AC-058-4: Before the start, a notice says that scholars differ, and gives no ruling. Its wording comes from [religious-content.md](religious-content.md).
- AC-058-5: After the prayer, the person can say for each surah whether it was recited by heart. The answer, and the list of known surahs, decide what is proposed next.
- AC-058-6: "From any place" is what opens first. It follows the voice until the person chooses touches or a steady pace, and this choice does not change the one of a khatma. The next prayer starts where the last one stopped.
- AC-058-7: If the person recites another surah than the proposed one, the text goes to it without a touch, and follows the voice anywhere until the end. The question of AC-058-5 is then for the surahs that were recited.

### Prayer times and qibla

**FR-060 (Must, both) Prayer times.** The app shall compute today's times on the phone for a chosen city, in Algeria or in any other country.
- AC-060-1: While `shared/spec/prayer.json` says `unverified`, the screen says so and asks the person to follow the local adhan. On an ordinary phone, at the ordinary text size, this is seen without scrolling.
- AC-060-2: A country whose authority publishes a method has it. All the others have the method of the Muslim World League.
- AC-060-3: The times are at the hour of the city, with its summer time, whatever the phone says.
- AC-060-4: Every day has its six times in every city, also where the night is never dark or the sun does not set. An Isha after midnight belongs to the day before.
- AC-060-5: The person can choose the Asr of the Hanafi school. Only Asr changes, with its adhan and its reminder. Until they choose, it is the one of the other schools, in every country.

**FR-061 (Should, both) Reminders.** The app shall remind the person of each prayer they chose, some minutes before it, also after the phone restarts.
- AC-061-1: Each prayer has its own choice, from none to one hour before. One choice can set all of them. Sunrise is not in the list.
- AC-061-2: Nothing comes after the start of the prayer, nor during tarawih mode (FR-056).
- AC-061-3: The reminder that an older version had before Isha stays.

**FR-062 (Should, both) Adhan.** The app shall announce each prayer when it starts, in the way the person chose for it: a sound (FR-067), a vibration, or nothing.
- AC-062-1: Everything is muted until the person chooses. One tap can choose for all the prayers. Sunrise is not a prayer and keeps its own choice.
- AC-062-2: The alarm is exact, for the first prayer that is not muted, and prepares the one after it.
- AC-062-3: On Friday, Jumu'ah takes the place of Dhuhr and has its own choice.
- AC-062-4: On Android, the sound can also be one of the phone, or a recording that the person added to it.
- AC-062-5: Nothing sounds during tarawih mode (FR-056), nor more than half an hour late.
- AC-062-6: It comes back after the phone restarts.
- AC-062-7: The permission is asked when something is turned on. After a refusal, nothing changes and the app says where to allow it.
- AC-062-8: On iPhone the choice is a sound or nothing, and the silent mode of the phone decides if it is heard or felt. The system keeps 64 notifications for one app, more than five days when everything is on. They are planned again each time Anis opens, and the last one asks the person to open it.

**FR-067 (Should, both) Voices of the adhan.** The app shall bring recordings of the adhan, and the person shall choose the one that announces the prayers.
- AC-067-1: A touch on a voice chooses it and plays it. Another touch stops it. Everything works without a network.
- AC-067-2: The adhan of Fajr has two more phrases, and no recording of the app has them. Fajr has the one that the person added for it (AC-067-7), or a sound of the phone. Sunrise is not a prayer and never has an adhan.
- AC-067-3: Every recording that the app brings is free to share, for the reason written in [religious-content.md](religious-content.md). The app shows its muezzin, its year and its site.
- AC-067-4: The usual sound of the phone stays a choice.
- AC-067-5: Android plays the whole adhan, and the iPhone its first phrases, because the system refuses more than 30 seconds. Opening tarawih mode stops it (FR-056).
- AC-067-6: The recordings that the app brings have the same loudness.
- AC-067-7: The person can add an audio file of the phone for the prayers, and another for Fajr. It is copied, never sent, and another file replaces it. A file without sound is refused with a reason. On Android it needs version 10, and older phones have the list of sounds of the system (AC-062-4).

**FR-063 (Could, Android) Next prayer among the notifications.** Unless the person turned it off, a silent notification shall show the city, the Hijri date, the nearest prayer and its timer.
- AC-063-1: It stays there and counts without any work of the app.
- AC-063-2: It changes when a prayer starts, in the middle of the time between two prayers, and at midnight.
- AC-063-3: During tarawih mode it does not appear or change.
- AC-063-4: Where the phone needs a permission, home asks for it once and says why before.

**FR-064 (Should, both) Time between two prayers.** The prayer times and home shall name the last prayer and the next one, with the minutes since the one and until the other.
- AC-064-1: Both are in whole minutes, without a sign and without red. In the first minute of a prayer, the words are "Now".
- AC-064-2: In the list of the day, "Now" stands beside the prayer whose time it is. Nothing has it between sunrise and Dhuhr, nor after midnight, when it is still the Isha of the day before.
- AC-064-3: The next prayer stands out in the list of the day and on the arc.
- AC-064-4: Home has both too: the start of the prayer of this hour under its name, and the next prayer in the list or in its own row. A screen that stays open follows the minutes.
- AC-064-5: The arc shows which way the day goes, in both directions of writing: the part that is over is bright and grows wider until now, and the sun travels to its place once when the screen opens, unless the phone asks for less motion. The sun and the next prayer do not look the same.

**FR-065 (Should, Android) Nearest city.** When the person asks for it, the app shall choose the city nearest to the phone. The list works without any permission.
- AC-065-1: The approximate place is enough. It is never kept, written in a log or sent.
- AC-065-2: The city then follows the person each time the app opens, until they choose one in the list.
- AC-065-3: More than 400 km from every city, or without an answer, nothing changes and the screen says so.
- AC-065-4: The search forgives accents, capitals and hamzas.
- AC-065-5 (both): The list has the capitals of the wilayas and about 7,000 cities of the other countries. The cities of the person's country come first. The search finds a city in Arabic, English or French, and by its country.
- AC-065-6 (both): Al-Quds is shown in Palestine, and Laayoune in Western Sahara.

**FR-070 (Must, both) Qibla.** The app shall show the direction of the Kaaba relative to true north, with the compass accuracy.
- AC-070-1: Test data: `shared/fixtures/qibla.json`.
- AC-070-2: With poor accuracy or no compass, the app shows the angle in degrees and says how to recalibrate.

**FR-066 (Should, both) Choices of one prayer.** From the list of the day, one touch on a prayer shall open its sound (FR-062) and its reminder (FR-061) in one sheet.
- AC-066-1: Each choice is saved at once, and the list shows it.
- AC-066-2: Sunrise has a sound but no reminder.
- AC-066-3: After a refusal of the permission, the sheet shows what is saved.

### Navigation

**FR-080 (Must, both) Screens.** The app shall offer a start screen, home, login, sign up, lists, details, forms and profile, with Back returning to the previous screen.
- AC-080-1: On Android, each of the five sections has a picture and its word. Home is where the reading starts: on the right in Arabic, on the left in English and French. In a wide window the sections stand on that side.

**FR-081 (Must, both) Home.** When the app opens, home shall name the prayer of this hour and offer "Pray now" as its only prominent action. The reasons are in [problem.md](problem.md).
- AC-081-1: This needs no account, no khatma and no plan. Home never asks to create one.
- AC-081-2: In a khatma of tarawih, from Isha until the night is logged, that night comes first and the everyday prayer is the line below.
- AC-081-3: A khatma in progress is one line under the prayer, with its next verses. Without one, the line is not there. The example plan of a guest is in the list of khatmas only, except after Isha in Sha'ban and Ramadan, when it is a tarawih.
- AC-081-4: A prayer of a khatma that waits for a confirmation comes before everything, because nothing else can start.
- AC-081-5: "Pray now" opens on "From any place" (AC-058-6). Home names no surah, because nothing has to be chosen before the prayer.
- AC-081-6: One line names the verse of the ribbon and its page, and continues the reading there (FR-041). Before the first reading, it opens the first page.
- AC-081-7: The sky follows the prayer of this hour: dawn from Fajr, day from sunrise, dusk from Maghrib, night from Isha. It is a picture: the name of the prayer and the times say the rest.
- AC-081-8: The time when this prayer started stands under its name. A voluntary prayer has none.
- AC-081-9: What is known by heart and the qibla are two rows. With a khatma or an account there are more tools, and all of them are pictures with their names.

**FR-082 (Should, both) First start.** At the first start, one page shall say what the app is for: the surah in front of the person who prays, in large text that follows the voice.
- AC-082-1: One button leads to home, another one to an account.
- AC-082-2: The page asks for no permission and no choice, and it never comes back.
- AC-082-3, AC-082-4: Withdrawn with the five pages of the first version.
- AC-082-5: The page fits in the window without scrolling, at every text size. The picture becomes smaller first, then the words.

**FR-083 (Should, Android) Hours.** The person shall choose how the hours are written: 24 hours, 12 hours, or as the phone does.
- AC-083-1: Every hour of the app follows at once, in the notifications too. Without a choice, it is the one of the phone.

**FR-084 (Should, Android) Size of the app text.** The person shall choose the size of the words of the app, from 80% to 160% of the size of the phone.
- AC-084-1: Every screen follows, up to twice the normal size, which is what the screens are drawn and tested with. A phone that asks for more keeps what it asks for.
- AC-084-2: The Quran text does not change with it. It has its own size (FR-042).

**FR-085 (Should, Android) French.** The app shall speak French, when the phone does or when the person chooses it.
- AC-085-1: Every text is translated, with the names of the cities, and months can be searched in French.
- AC-085-2: A phone in a language that Anis does not speak still gets Arabic.

## 9. Quality requirements

| ID | Requirement |
|---|---|
| QR-001 | The Android manifest has no `INTERNET` permission. The iPhone app makes no network call |
| QR-002 | Text contrast is at least 4.5:1, and 7:1 on the tarawih screen. The design build checks it |
| QR-003 | Touch targets are at least 48 dp or pt |
| QR-004 | Every screen works in Arabic right-to-left, in English and French, in light and dark, and at 200% text size |
| QR-005 | A screen reader names every control and reads rows as one item |
| QR-006 | Database and password work never runs on the main thread |
| QR-007 | Closing the app at any moment loses at most the current rak'a |
| QR-008 | An update never deletes user data |
| QR-009 | A 90-minute tarawih session uses at most 25% of the battery of the test phone. Our own target, to measure |

## 10. Content rules

A wrong letter of Quran is worse than any bug. [religious-content.md](religious-content.md) overrides every other document.

## 11. Assumptions and dependencies

- Accounts live on one phone. A group gathers accounts of that phone, such as a family tablet. Sharing with another phone goes through an exported file. This follows from "no server".
- Interface languages are Arabic (default) and English, and French on Android.
- The number of rak'at is a setting. Anis never recommends one.
- The Quran text and font come from the King Fahd Complex. Permission to redistribute them inside a public app is not confirmed.

## 12. Risks

| Risk | Answer |
|---|---|
| The Complex does not confirm the licence | Text and font stay out of git, the app stays private |
| Voice following fails at 1 to 2 metres | A tap always works and is the default |
| The best known Warsh model is AGPL-3.0 | Another one, under MIT, is used. See [decision 0004](decisions/0004-voice-behind-a-fallback.md) |
| Prayer times are wrong by some minutes | Marked unverified until compared with the official table |
| The Android team cannot test in time | Screens are drawn and tested in Docker, a teammate checks on a phone each week |

## 13. Open questions

| # | Question | Who answers | Needed before |
|---|---|---|---|
| Q1 | Course deadline, and whether open-source libraries and an AGPL model are accepted | Teacher | R1 feature freeze |
| Q2 | May we ship the Complex's text and font? | King Fahd Complex | Any public build |
| Q3 | Is a text that follows the voice in silence acceptable in voluntary prayer? Is our notice correct? | A qualified scholar | R3, and any public build |
| Q4 | Does publishing need an authorisation under Algerian decree 17-08? | Ministry of Religious Affairs | Any public build |
| Q5 | Official prayer time table for 2027, mainly Maghrib | Ministry of Religious Affairs | Removing "unverified" |
| Q6 | iOS version of the real iPhone. The app supports iOS 18 and later, and we tested 27.2 | Adel | First install |

## 14. Glossary

One meaning, one spelling, in code and in the interface.

| Term | Arabic | Meaning here |
|---|---|---|
| Khatma | ختمة | One complete reading of the Quran, and the plan for it. Main entity |
| Night, day | ليلة، يوم | One part of the plan, numbered from 1. A night of tarawih, or a day of a daily khatma. In code always `night` |
| Rak'a, rak'at | ركعة، ركعات | Unit of prayer. In code: `rakaa`, plural `rakaat` |
| Riwaya | رواية | Transmission of the reading. Anis uses Warsh |
| Juz', hizb, thumn | جزء، حزب، ثمن | 30 parts, 60 halves, 480 eighths of a hizb |
| Division sign | ۞ | Printed mark that opens a part of a hizb |
| Position | | A verse boundary: 0 is before the first verse, 6214 after the last |
| Leader, member | قائد، عضو | Roles inside one group |
| Mushaf text | نص المصحف | The Quran text as printed. Never generated, never edited |
