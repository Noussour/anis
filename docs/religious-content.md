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

A correct text can still be drawn wrong. We found three such mistakes and fixed them:

- **Displaced and missing signs.** The font expects the signs of a letter in the order of the source. Every text engine sorts them first, as Unicode asks, and merges a letter with its hamza or its madda. This changed 1,062 different words, in 2,057 verses. Some signs moved only a little, but others landed on the wrong letter: in a lam-alef, the madda and the vowel changed places. A ya with a hamza lost its two dots. An invisible mark between the two signs keeps them as written. It is added while drawing only: the stored text does not change. `Verse.drawable` holds the rule, once in each app.
- **Cut words.** At tarawih sizes, a word wider than the screen was split between two lines. It is now drawn smaller, on one line. `QuranTextViewTest` checks one verse in five on Android. The iPhone has no such test.
- **Lines wider than the screen, on Android 15 and later.** The system started to break lines by the drawn width of the letters, and the long tails of this font confuse it. At the largest tarawih size, two words could share a line made for one, and the second was off the screen. `QuranTextView` turns this off ([source](https://developer.android.com/reference/android/widget/TextView#setUseBoundsForWidth(boolean))). It also draws the tails into the margin, where a text view would cut them. `QuranTextViewTest` checks both. Look at it on a real phone.

**The mark is U+061C.** Do not replace it without running the tests on both phones. We tried two others with a first, shorter rule: with U+034F, 169 verses stay wrong on Android, and with U+200F, 1,104 become wrong, because Android 12 and later cut a word there ([source](https://android.googlesource.com/platform/frameworks/minikin/+/refs/tags/android-15.0.0_r1/libs/minikin/LayoutUtils.cpp)). Android 8.0 is the only exception. It would take U+061C from another font ([source](https://android.googlesource.com/platform/frameworks/minikin/+/refs/tags/android-8.0.0_r1/libs/minikin/FontCollection.cpp)), so it gets U+200F, which it does not cut. This comes from reading its code: no test runs that version.

**How it is checked.** `make drawing` lays out the 6,214 verses with HarfBuzz, once without any sorting or merging, which is what the font expects, and once as a phone does, with the mark. Every glyph must have the same place. It writes the result as digests in `shared/fixtures/drawing.json`. `QuranDrawingTest` on Android and `QuranFontTests` on iPhone then lay out every verse with the engine of the phone and must get the same glyphs.

**The printed page to compare with** is the Warsh mushaf of the Complex, which has the same 604 pages ([scan](https://archive.org/details/mushaf-warsh-604)). We compared at least one word of most kinds of correction with it. Other Warsh editions use other dots and other verse numbers.

**These are not mistakes.** The print of the Complex has them too:

- Fa has one dot below, and qaf one dot above.
- Ya, nun, fa and qaf have no dots at the end of a word ([explanation of the print](http://alamralateeq.blogspot.com/2016/11/blog-post_29.html)).
- The hamza of some words stands beside the alef, and a small alef may cross the lam.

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

Tarawih mode is for **voluntary prayers**. A person can also pray with chosen verses at any time of the day (FR-058), and the app cannot know whether that prayer is obligatory. So it says that scholars differ and never says that a prayer is allowed. This table is for the team. It is not a text for the app.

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
- The band shows the verse that is being recited. It never says that a word is right or wrong.
- We found **no fatwa about an app that listens and moves the text**. This is an open question for a scholar, not something we decide.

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
| Notices before tarawih mode and before chosen verses, planner wording | Scholar, Maliki fiqh first | To do |
| Voice following in prayer | Scholar | To do |
| Prayer times | Official table | To do |

Draft of the notice, **not approved**:

> Scholars differ on reading from a mushaf or a screen during prayer. This mode is for voluntary prayers such as tarawih. Anis is a reading aid and gives no religious ruling. Ask a scholar you trust.

Draft of the notice before a prayer with chosen verses, **not approved**:

> Scholars differ on reading from a mushaf or a screen during prayer, and their views are not the same for obligatory and voluntary prayers. Anis is a reading aid and gives no religious ruling. Ask a scholar you trust.
