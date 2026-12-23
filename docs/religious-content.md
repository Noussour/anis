# Religious content

This document overrides every other one. Its goal is simple: never show a wrong letter of Quran, and never state a ruling.

## The seven rules

1. **Never write Quran text by hand or from memory.** Not in code, tests, screenshots, mockups, documents or commit messages. This applies to people and to AI agents.
2. **Never change the text.** No correction, no Unicode normalisation, no removed sign, no colour applied inside a word. A normalised copy exists for search only and is never displayed.
3. **Never show the text in another font.** The text and the font come from the same Complex and are made for each other. If the font fails to load, show an explanation instead of the text.
4. **Never show unverified text.** The digest is checked at build time and on the phone.
5. **Never use Hafs verse numbers with Warsh.** They differ in 50 surahs.
6. **Never quote a hadith or a ruling** without its source, its grading, and the approval of a reviewer.
7. **Never judge.** No "valid", "invalid", "mistake", "correct number of rak'at", or promise of reward.

## How the phone draws the text

A correct text can still be drawn wrong. We found two such mistakes and fixed them on both phones:

- **Detached signs.** The phone may put two signs in another order, which separates one from its letter. An invisible joiner (U+034F) keeps the order of the source. It is added while drawing only: the stored text does not change.
- **Cut words.** At tarawih sizes, a word wider than the screen was split between two lines. It is now drawn smaller, on one line. `QuranTextViewTest` checks one verse in five on Android. The iPhone has no such test.

This does not replace a specialist looking at real phones.

## The text

| | |
|---|---|
| Edition | King Fahd Glorious Quran Printing Complex, Warsh from Nafi', data version 10 |
| Fetched from | The commit pinned in [`shared/quran/manifest.json`](../shared/quran/manifest.json), a public copy of the Complex's developer files |
| Protection | SHA-256 of each file, then a digest of the 6,214 verses |
| Expected | 114 surahs, 604 pages, 434 division signs, 11 prostration signs |
| In git | No. Only the manifest is |

**Why it is not in git.** One copy of the Complex's font licence [allows free distribution](https://qul.tarteel.ai/resources/quran-script/qpc-warsh-script-ayah), another [requires written approval](https://scancode-licensedb.aboutcode.org/kfgqpc-uthmanic-script-hafs.LICENSE). Ask the Complex before publishing anything.

**Do not use the `jozz` column** of the source for juz' boundaries. In the Hafs file of the same family, two boundaries differ by one verse from [Tanzil's metadata](https://tanzil.net/res/text/metadata/quran-data.xml).

**Before any public build,** compare the text with a second copy ([QUL, Warsh](https://qul.tarteel.ai/resources/quran-script/qpc-warsh-script-ayah)), and have a Warsh specialist proofread the text as the phone draws it.

## Reading from a screen during prayer

Anis is for **voluntary prayers only**, such as tarawih. This table is for the team. It is not a text for the app.

| School | Voluntary prayer | Obligatory prayer |
|---|---|---|
| Maliki | Allowed when begun from the mushaf, disliked when opened partway | Disliked |
| Abu Hanifa | Invalidates the prayer | Invalidates the prayer |
| Abu Yusuf and Muhammad (Hanafi) | Valid but disliked | Valid but disliked |
| Shafi'i | Valid | Valid |
| Hanbali | Allowed | Reported both ways |

Sources: [Dar al-Ifta 759](https://www.dar-alifta.org/ar/fatwa/details/11997/), [IslamQA 65924](https://islamqa.info/ar/answers/65924), [Darul Iftaa on the Hanafi position](https://islamqa.org/hanafi/daruliftaa/7659/reciting-from-a-copy-of-the-quran-mushaf-intarawih-and-other-prayers/), [Jordan's Iftaa Department 524](https://aliftaa.jo/en-fatwas/524/rss.aspx). The fatwas we opened treat a phone like a mushaf, for example [IslamQA 108242](https://islamqa.info/ar/answers/108242).

Consequences for the app:

- Everything is ready before the opening takbir. Nothing invites the person to open the app during prayer.
- During prayer: no sound, vibration, colour or message about a mistake. Being prompted from outside the prayer invalidates it for Hanafis ([Dar al-Ifta 8481](https://www.dar-alifta.org/ar/fatwa/details/21604/)).
- We found **no fatwa about an app that listens and scrolls**. This is an open question for a scholar, not something we decide.

## Other facts the app depends on

- **Finishing the Quran in Ramadan is recommended, not obligatory.** The plan can always be paused or changed.
- **The number of rak'at is disputed** and is only a setting ([IslamQA 9036](https://islamqa.info/ar/answers/9036)).
- **Prostration signs:** 11 for Malikis, 14 for the other schools, and not the same 14 ([Dorar 1194](https://dorar.net/feqhia/1194)). Anis shows the signs printed in the Warsh mushaf and gives no instruction.
- **Basmala and isti'adha** differ between schools. Their presence or absence is never flagged.

## Prayer times

The parameters are in [`shared/spec/prayer.json`](../shared/spec/prayer.json): Fajr 18°, Isha 17°, Asr with a shadow of one length ([AlAdhan, Algeria](https://api.aladhan.com/v1/methods)).

The other times agree within one minute with AlAdhan, checked in `shared/tests/test_prayer.py`. The cities are the capitals of the 58 wilayas in `shared/spec/cities.json`.

**Maghrib is not settled.** For Algiers on 8 February 2027, three sources give 18:20, 18:22 and 18:24. A [reconstruction of the ministry's table](https://github.com/MihrabHQ/Mihrab/blob/main/src/providers/algeriaMethod.ts) suggests three minutes after sunset. Until the official table is compared:

- show the later time (three minutes after sunset, rounded up), because breaking the fast early is the worse mistake;
- show "unverified, follow your local adhan" on the same screen.

## Algerian law

Executive decree 17-08 of 2017 requires an authorisation to publish the Quran "or any part of it" on any support, digital included. The answer takes 3 to 6 months, and no answer means refusal ([official text](https://commerce.gov.dz/fr/telecharger/reglementation/784/article)). Whether a free student app is concerned is a question for the ministry. **Until it answers, Anis stays a private prototype.**

## Who approves what

| Content | Reviewer | State |
|---|---|---|
| Quran text, signs and rendering | Warsh specialist | To do |
| Notice before tarawih mode, planner wording | Scholar, Maliki fiqh first | To do |
| Voice following in prayer | Scholar | To do |
| Prayer times | Official table | To do |

Draft of the notice, **not approved**:

> Scholars differ on reading from a mushaf or a screen during prayer. This mode is for voluntary prayers such as tarawih. Anis is a reading aid and gives no religious ruling. Ask a scholar you trust.
