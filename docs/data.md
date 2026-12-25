# Data

## User database

Source: [`shared/db/user`](../shared/db/user), one numbered file per version. The files run unchanged on both phones.

```mermaid
erDiagram
  user ||--o| session : "is logged in"
  user ||--o{ khatma : "owns alone"
  user ||--o{ khatma_group : leads
  user |o--o{ recall : "knows by heart"
  khatma_group ||--o{ membership : has
  user ||--o{ membership : joins
  khatma_group ||--o{ khatma : "owns together"
  khatma ||--o{ night_log : "recited on"
  night_log ||--o{ rakaa_log : "made of"
```

| Rule | Enforced by |
|---|---|
| A khatma has one owner: a person or a group, never both | `CHECK` |
| A leader cannot delete their account while leading a group | `ON DELETE RESTRICT` |
| Deleting an account removes its khatmas, logs, memberships and session | `ON DELETE CASCADE` |
| At most one open session per phone | `CHECK (id = 1)` |
| Roles are read, never stored twice | View `group_role` |
| A khatma is `TARAWIH` or `DAILY`, with the limits of its kind ([planner.md](planner.md)) | `CHECK` |
| A surah is once in the list of a person, or of the guest | Unique index `recall_once`. A primary key would accept a guest, who is `NULL`, several times |

Handing over a group takes two writes in one transaction: change `leader_id`, then insert the former leader into `membership`.

**Verses are boundaries.** `start_verse`, `target_verse` and the logged verses count the verses already read: 0 means nothing, 6214 means everything. This avoids "is the end included?" mistakes.

**Dates** are text: `YYYY-MM-DD` for a day, UTC `datetime('now')` for an instant.

## Changing the schema

1. Add `shared/db/user/000N_what_changes.sql`. Never edit a file that a phone may already have run.
2. Raise the version in `UserDatabase.java`. The iPhone reads the files in name order.
3. Add a test that starts from the previous version, upgrades, and checks the data and `PRAGMA foreign_key_check`.
4. Run `make test`.

SQLite cannot change a `CHECK`, so version 2 writes three tables again. The rows wait in copies, and the tables are dropped **children first**: with foreign keys on, dropping `khatma` would delete its nights. Android upgrades with foreign keys on, the iPhone checks them at the end. `shared/fixtures/user-version-1.sql` has the rows of an older phone, and all three test suites upgrade them.

Version 3 only adds the table `recall`: how well a person knows a surah ([everyday-prayer.md](everyday-prayer.md)).

File rules, because Android splits the file itself: a statement ends with `;` at the end of a line, comments are on their own line, no triggers.

## SQL that works everywhere

Android uses the phone's own SQLite. API 26, our minimum, has version 3.18 ([versions by API level](https://developer.android.com/reference/android/database/sqlite/package-summary)). So these are forbidden in shared SQL and in Java:

| Forbidden | Needs SQLite |
|---|---|
| `INSERT ... ON CONFLICT DO UPDATE` | 3.24 |
| Window functions | 3.25 |
| `RETURNING` | 3.35 |
| `STRICT` tables | 3.37 |

Robolectric brings a recent SQLite, so the tests on a computer do not catch this. The first run on an API 26 phone does.

Foreign keys are off by default in SQLite and are turned on for each connection: `onConfigure` in Java, GRDB's default in Swift. Always pass values as parameters.

## Quran database

Built by [`scripts/build_quran.py`](../scripts/build_quran.py) with the schema in [`shared/db/quran/schema.sql`](../shared/db/quran/schema.sql). Read-only on the phone. Where the text comes from and how it is protected: [religious-content.md](religious-content.md).

| Fact | Value |
|---|---|
| Verses, Warsh numbering | 6,214 |
| Surahs, pages | 114, 604 |
| Division signs ۞ | 434, of which 422 open a verse |
| Prostration signs | 11 |

## Fixtures

| File | Rule | Used by |
|---|---|---|
| `planner.json` | Plans, missed nights, change of load | Python, Java, Swift |
| `schedule.json` | Recited, missed, next and later nights. Which night an instant belongs to, and which kind a date proposes | Python, Java, Swift |
| `stories.json` | Whole khatmas of both kinds, step by step: nights missed, corrected or cut short, pauses, changes, groups | Python, Java, Swift |
| `user-version-1.sql` | Rows of a phone before the upgrade to version 2. Written by hand | Python, Java, Swift |
| `prayer.json` | Prayer times of six cities on five days | Python, Java, Swift |
| `moon.json` | Phase of the moon on an evening | Python, Java, Swift |
| `search.json` | Normalising a query and the text to search | Python, Java, Swift |
| `qibla.json` | Bearing from four cities | Python, Java, Swift |
| `recall.json` | The surahs proposed for a prayer, from what a person knows | Java, Swift |
| `password.json` | PBKDF2 output | Java, Swift |

`make fixtures` rewrites the JSON files from the reference code. A changed expected value must have a reason, told to the team.
