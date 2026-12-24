# Planner

The rule behind every plan. Reference: [`shared/reference/planner.py`](../shared/reference/planner.py). Java and Swift must return exactly the same numbers.

## Input and output

`plan(start, target, nights, rakaat)` returns one entry per night, with the stop of each rak'a. All positions are boundaries between verses: 0 is before the first verse, 6214 after the last.

## Rules

1. **Weight is the number of letters.** Verses differ too much in length to count verses, and pages would tie the plan to one printed edition.
2. **Cut the range into near-equal parts**, first in nights, then each night in rak'at.
3. **Move each cut to a natural stop** when one lies within 15% of a part from the ideal place. Order of preference: end of a surah, then the verse before a division sign ۞, then the closest verse end.
4. **Never cut inside a verse.** The 12 division signs that fall in the middle of a verse are ignored.
5. **Whole numbers only.** Both sides of a comparison are multiplied instead of dividing, so all languages agree.

## Which night is tonight

Reference: [`shared/reference/schedule.py`](../shared/reference/schedule.py), cases in `shared/fixtures/schedule.json`. Whole months, one evening after the other, are written as stories in [`shared/reference/ramadan.py`](../shared/reference/ramadan.py). Both apps replay them on a real database, from `shared/fixtures/ramadan.json`.

1. **A night belongs to its evening until noon the next day**, because people pray after midnight. The clock of the phone decides, in its present time zone. The start date is the evening of the first tarawih, so after midnight a new khatma proposes the evening before.
2. The **position** is the furthest verse recited. Each person has their own, also in a group.
3. The **next night** is tonight, or the night after the last one recited when that is later. Praying ahead is allowed.
4. Nights without a record before the next night are **missed**. They stay empty and nothing blames the person. They can still be filled in later.
5. After the planned nights, the nights up to the 30th are a **reserve**: one night takes everything left. After the 30th, the person changes the dates or the number of nights. A night recited in the reserve does not block other changes of the khatma.

## Missing a night

There is no special case. The app calls the same function from the real position with the nights that remain. Nights already recited never change, except when the night before one of them is corrected: it then starts later, and the rak'at that end before its new start are removed.

The app states the change of load as a percentage, `load_change_percent`, rounded half up. It says it once, without blame, and offers two choices: accept, or change the number of nights.

## Defaults

| Setting | Default | Reason |
|---|---|---|
| Nights | 29 | A lunar month has 29 or 30 days. The 30th night is a reserve |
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
