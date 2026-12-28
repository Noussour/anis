# Planner

The rule behind every plan. Reference: [`shared/reference/planner.py`](../shared/reference/planner.py). Java and Swift must return exactly the same numbers.

## Input and output

`plan(start, target, nights, rakaat)` returns one entry per night, with the stop of each rak'a. A day of a daily khatma is a night of one rak'a. All positions are boundaries between verses: 0 is before the first verse, 6214 after the last.

## Rules

1. **Weight is the number of letters.** Verses differ too much in length to count verses, and pages would tie the plan to one printed edition.
2. **Cut the range into near-equal parts**, first in nights, then each night in rak'at.
3. **Move each cut to a natural stop** when one lies within 15% of a part from the ideal place. Order of preference: end of a surah, then the verse before a division sign ۞, then the closest verse end.
4. **Never cut inside a verse.** The 12 division signs that fall in the middle of a verse are ignored.
5. **Whole numbers only.** Both sides of a comparison are multiplied instead of dividing, so all languages agree.

## Two kinds of khatma

A khatma is made for tarawih or for every day. The kind decides the limits and the words of the app, never the way the Quran is cut. In code and in the database, a "night" is one part of the plan, also for a day.

| | `TARAWIH` | `DAILY` |
|---|---|---|
| Length | 1 to 30 nights | 1 to 366 days |
| Rak'at | Even, 2 to 40 | None. Stored as 1 and never shown |
| A part belongs to | Its evening until noon the next day | Its date, from midnight |
| Last part that can be logged | The 30th | The 999th |
| Change of load | A percentage | Pages each day, because a percentage says nothing after months |

A new khatma proposes tarawih in Sha'ban and Ramadan, and every day in the other months. The calendar of the phone decides, with Umm al-Qura dates. They can differ from the local moon by a day, which only changes this first proposal. The example plan of a guest follows the same rule. The kind cannot change once something is logged.

## Which night is tonight

Reference: [`shared/reference/schedule.py`](../shared/reference/schedule.py), cases in `shared/fixtures/schedule.json`. Whole khatmas, from a week to a year, are written as stories in [`shared/reference/stories.py`](../shared/reference/stories.py). Both apps replay them on a real database, from `shared/fixtures/stories.json`.

1. **A night of tarawih belongs to its evening until noon the next day**, because people pray after midnight. **A day of reading starts at midnight.** The clock of the phone decides, in its present time zone. The start date of tarawih is the evening of the first prayer, so after midnight a new khatma proposes the evening before.
2. The **position** is the furthest verse recited. Each person has their own, also in a group.
3. The **next night** is tonight, or the night after the last one recited when that is later. Praying ahead is allowed.
4. Nights without a record before the next night are **missed**. They stay empty and nothing blames the person. They can still be filled in later.
5. After the planned nights, the next ones are a **reserve**, up to the 30th night or the 999th day: one takes everything left. After that, the person changes the dates or the length. A night recited in the reserve does not block other changes of the khatma.

## Missing a night

There is no special case. The app calls the same function from the real position with the nights that remain. Nights already recited never change, except when the night before one of them is corrected: it then starts later, and the rak'at that end before its new start are removed.

The app states the change of load as a percentage, `load_change_percent`, rounded half up. It says it once, without blame, and offers two choices: accept, or change the number of nights.

## Defaults

| Setting | Default | Reason |
|---|---|---|
| Nights of tarawih | 29 | A lunar month has 29 or 30 days. The 30th night is a reserve |
| Days, every day | 30 | One juz' a day. The form also proposes a week, 3 months, 6 months and a year |
| Rak'at | 8 | A setting, not advice. See [religious-content.md](religious-content.md) |
| Range | Whole Quran | The person may start later or stop earlier |

Al-Fatiha is recited in every rak'a and is not counted in the plan.

## Edge cases to keep

| Case | Expected |
|---|---|
| Fewer verses than parts | Some parts are empty: start equals end. The screen says "nothing planned" |
| Position after the target | The khatma is finished. The planner is not called |
| Last night | Always ends at the target, even if it is heavier |

## Changing a rule

Change the Python reference, run `make fixtures`, read the difference, then change Java and Swift until `make test` passes.
