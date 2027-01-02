# Religious content

This document overrides every other one. Its goal is simple: never show a wrong letter of Quran, and never state a ruling.

## The seven rules

1. **Never write Quran text by hand or from memory.** Not in code, tests, screenshots, mockups, documents or commit messages. This applies to people and to AI agents.
2. **Never change the text.** No correction, no Unicode normalisation, no removed sign, no colour applied inside a word. A normalised copy exists for search only and is never displayed.
3. **Never show the text in another font** than the two of the Complex described below, chosen word by word by one tested rule. If a font fails to load, show an explanation instead of the text.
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

**How it is checked.** `make drawing` lays out the 6,214 verses with HarfBuzz and both fonts, once without any sorting or merging, which is what the font expects, and once as a phone does, with the mark. Every glyph must have the same place. It writes the result as digests in `shared/fixtures/drawing.json`. `QuranDrawingTest` on Android and `QuranFontTests` on iPhone then lay out every verse with the engine of the phone and must get the same glyphs.

**The printed page to compare with** is the Warsh mushaf of the Complex, which has the same 604 pages ([scan](https://archive.org/details/mushaf-warsh-604)). We compared at least one word of most kinds of correction with it. Its dots of fa, qaf and last nun differ from ours on purpose, see below. Other Warsh editions use other dots and other verse numbers.

## The dots of fa, qaf and nun

The Warsh print of the Complex uses the dots of the Maghreb: fa has one dot below, qaf one dot above, and fa, qaf and nun have none at the end of a word ([explanation of the print](http://alamralateeq.blogspot.com/2016/11/blog-post_29.html)). Readers used to the dots of the Mashriq stumble on them. Both ways are old and documented: one dot above fa and two above qaf in the Mashriq, one below fa and one above qaf in the Maghreb ([al-Awfi](https://shamela.ws/book/5465/5)). A Warsh mushaf printed in Algeria has the usual dots on fa and qaf ([description](https://mtafsir.net/threads/12025/)). We found no scholar who comments on showing a Warsh text with the usual dots on a phone, so this is a question for the Warsh specialist.

**So the app shows the usual dots, and the text does not change.** The stored letters are the same in both ways of writing. Only the drawing differs:

- The font of the **Warsh print** draws the text.
- The font of the **Qaloon print**, by the same Complex, draws the words with a fa, a qaf or a nun as the last letter: 27,685 words. Qaloon and Warsh both transmit from Nafi', and the two prints share their signs. The licence forbids editing a font, so we do not add dots ourselves.

`Verse.usualDots` holds the rule, once in each app. Do not use the Qaloon font for the whole text: we compared the 22,929 different words, and in others it changes signs of Warsh. For example, in verse 2267 of the file the small ya is lost, and in verse 4214 an eased hamza becomes a full one. For the words that it does draw, we compared every shape and every group of signs by eye, and only the dots differ.

One nun keeps no dot: the letter alone that opens surah 68. In the Qaloon font its signs touch each other.

Fonts of other readings (ad-Duri, as-Susi, al-Bazzi, Qunbul, Shu'ba, Hafs) were tried too. Their stop signs and their damma are those of another print.

**These are not mistakes.** The print of the Complex has them too:

- Ya has no dots at the end of a word. The Hafs print of the Complex does the same.
- The hamza of some words stands beside the alef, and a small alef may cross the lam.

This does not replace a specialist looking at real phones.

## The text

| | |
|---|---|
| Edition | King Fahd Glorious Quran Printing Complex, Warsh from Nafi', data version 10 |
| Fonts | Warsh and Qaloon, version 10, by the same Complex |
| Fetched from | The commit pinned in [`shared/quran/manifest.json`](../shared/quran/manifest.json), a public copy of the Complex's developer files |
| Protection | SHA-256 of each file, then a digest of the 6,214 verses |
| Expected | 114 surahs, 604 pages, 434 division signs, 11 prostration signs |
| In git | No. Only the manifest is |

**Why it is not in git.** One copy of the Complex's font licence [allows free distribution](https://qul.tarteel.ai/resources/quran-script/qpc-warsh-script-ayah), another [requires written approval](https://scancode-licensedb.aboutcode.org/kfgqpc-uthmanic-script-hafs.LICENSE). Ask the Complex before publishing anything.

**Do not use the `jozz` column** of the source for juz' boundaries. In the Hafs file of the same family, two boundaries differ by one verse from [Tanzil's metadata](https://tanzil.net/res/text/metadata/quran-data.xml).

**Before any public build,** compare the text with a second copy ([QUL, Warsh](https://qul.tarteel.ai/resources/quran-script/qpc-warsh-script-ayah)), and have a Warsh specialist proofread the text as the phone draws it.

## Reading from a screen during prayer

Tarawih mode is for **voluntary prayers**. The everyday prayer (FR-058) names the prayer of the hour, so it is used in obligatory prayers too. There the app says that scholars differ and never says that a prayer is allowed. This table is for the team. It is not a text for the app.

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
- The band shows the words being recited, as a place in the text. It never says that a word is right or wrong: it goes on over a word that was heard badly, and a word outside it is not marked as missing. A band that grows word by word is a question for the scholar too.
- We found **no fatwa about an app that listens and moves the text**. This is an open question for a scholar, not something we decide.

## Other facts the app depends on

- **Finishing the Quran in Ramadan is recommended, not obligatory.** The plan can always be paused or changed.
- **The number of rak'at is disputed** and is only a setting ([IslamQA 9036](https://islamqa.info/ar/answers/9036)).
- **Prostration signs:** 11 for Malikis, 14 for the other schools, and not the same 14 ([Dorar 1194](https://dorar.net/feqhia/1194)). Anis shows the signs printed in the Warsh mushaf and gives no instruction.
- **Basmala and isti'adha** differ between schools. Their presence or absence is never flagged.

## Prayer times

The parameters are in [`shared/spec/prayer.json`](../shared/spec/prayer.json). For Algeria: Fajr 18°, Isha 17°, Asr with a shadow of one length ([AlAdhan, Algeria](https://api.aladhan.com/v1/methods)).

The other times agree within one minute with AlAdhan, checked in `shared/tests/test_prayer.py`. The cities are the capitals of the 58 wilayas in `shared/spec/cities.json`.

**Other countries** (FR-060). The cities are in `shared/spec/world.tsv`, from GeoNames. Its country is changed for one city: Al-Quds is in Palestine.

- **Method.** The one that the authority of the country publishes, with the numbers of [AlAdhan](https://api.aladhan.com/v1/methods), and the one of the Muslim World League for all the others. AlAdhan can choose a method by itself, but it takes the nearest office on the map: Uzbekistan then gets the method of Tehran. We do not follow that.
- **Makkah.** Isha is 90 minutes after Maghrib, and 120 in Ramadan ([PrayTimes](https://praytimes.org/calculation)).
- **Bright nights.** Far from the equator the sky is not dark in summer. Fajr and Isha are then a part of the night, the angle divided by 60 ([PrayTimes, angle based](https://praytimes.org/calculation)). This is also how AlAdhan computes them, and both agree within a minute, except for Asr, 2 minutes where the sun stays low.
- **Days without sunrise or sunset,** as in Murmansk in June: the times of latitude 65°, the nearest where the sun rises and sets all year.
- **Asr.** The shadow has one length, or two in the Hanafi school ([PrayTimes](https://praytimes.org/calculation)). The person chooses (AC-060-5), and the app never says which one is right. The choice is not made from the country, because one country can have both. Both agree with AlAdhan within a minute, for six cities.

Questions for the scholar, and nothing in the app says that they are settled:

- The words of the choice of Asr, "standard" and "Hanafi".
- Which rule to follow in bright nights, and in days without sunset. There are several.
- France has more than one method in use. Anis has the 12° of the Union of Islamic Organisations.

**Maghrib is not settled.** For Algiers on 8 February 2027, three sources give 18:20, 18:22 and 18:24. A [reconstruction of the ministry's table](https://github.com/MihrabHQ/Mihrab/blob/main/src/providers/algeriaMethod.ts) suggests three minutes after sunset. Until the official table is compared:

- show the later time (three minutes after sunset, rounded up), because breaking the fast early is the worse mistake;
- show "unverified, follow your local adhan" on the same screen.

The adhan of Anis (FR-062) says "around" with its hour, because of the same doubt. The Hijri date comes from the calendar of the phone, Umm al-Qura, and the screen says that it can differ from the moon by a day.

## Recordings of the adhan

Anis brings two recordings (FR-067), listed with their source in [`shared/adhan/manifest.json`](../shared/adhan/manifest.json). `make adhan` downloads, checks and prepares them, and they are never in git.

- **Only what may be shared.** The recordings of al-Minshawi, who died in 1969, and of Mustafa Ismail in Syria in 1957 are old. Algeria protects a performance for 50 years after its recording, and a record for 50 years after it is published ([ordinance 03-05, articles 122 and 123](https://www.wipo.int/wipolex/fr/text/490177)). Egypt protects a record for 50 years ([law 82 of 2002, article 167](https://commons.wikimedia.org/wiki/Commons:Copyright_rules_by_territory/Egypt)).
- **What is still to check.** The names and the year 1957 are those that the site gives. The date of the first publication is not known. Some countries, the United States among them, protect old recordings longer: check before a publication outside Algeria.
- **Being online is not a permission.** The adhans of Makkah and Madinah and those of living muezzins belong to them, even when a site offers them for download or an unknown person marked them "public domain". Anis does not bring them without a written permission. One recording was taken out because the account that published it as its own work [is blocked](https://commons.wikimedia.org/wiki/User:Andrewler).
- **The person can add their own.** They choose a file that they have, one for the prayers and one for Fajr. Anis copies it on the phone and never sends it. Nobody can check its words but them.
- **Only the whole adhan.** Each one was cut before the first phrase and after the last one. The count was made from the pauses, 12 phrases, by a program and not by ear.
- **No recording of Anis is an adhan of Fajr,** which has two more phrases. Until the person adds one, Fajr has a sound of the phone.
- **The iPhone hears the opening only,** because the system refuses more than 30 seconds. Whether a part of an adhan may be used this way is a question for the scholar.

**Nobody has approved them yet.** A person who knows the adhan must listen to each one from start to end, for its words and its pronunciation, before any public build.

## Algerian law

Executive decree 17-08 of 2017 requires an authorisation to publish the Quran "or any part of it" on any support, digital included. The answer takes 3 to 6 months, and no answer means refusal ([official text](https://commerce.gov.dz/fr/telecharger/reglementation/784/article)). Whether a free student app is concerned is a question for the ministry. **Until it answers, Anis stays a private prototype.**

## Who approves what

| Content | Reviewer | State |
|---|---|---|
| Quran text, signs and rendering, with the usual dots | Warsh specialist | To do |
| Notices before tarawih mode and before an everyday prayer, planner wording | Scholar, Maliki fiqh first | To do |
| Everyday prayer: "from any place" or two surahs proposed, the line about Al-Fatiha, the line about Dhuhr and Asr ([everyday-prayer.md](everyday-prayer.md)) | Scholar, Maliki fiqh first | To do |
| Voice following in prayer | Scholar | To do |
| Prayer times | Official table | To do |
| Method of each other country, bright nights, and Asr of the Hanafi school | Official tables, and a scholar | To do |
| The two recordings of the adhan, and the opening alone on iPhone | Scholar, or a muezzin they trust | To do |

Draft of the notice, **not approved**:

> Scholars differ on reading from a mushaf or a screen during prayer. This mode is for voluntary prayers such as tarawih. Anis is a reading aid and gives no religious ruling. Ask a scholar you trust.

Draft of the notice before an everyday prayer, **not approved**:

> Scholars differ on reading from a mushaf or a screen during prayer, and their views are not the same for obligatory and voluntary prayers. Anis is a reading aid and gives no religious ruling. Ask a scholar you trust.

The same two notices in French, **not approved** either. They translate the drafts above and add nothing:

> Les savants divergent sur la lecture dans un mushaf ou sur un écran pendant la prière. Ce mode est destiné aux prières surérogatoires comme les tarawih. Anis est une aide à la lecture et ne donne aucun avis religieux. Demandez à un savant en qui vous avez confiance.

> Les savants divergent sur la lecture dans un mushaf ou sur un écran pendant la prière, et leurs avis ne sont pas les mêmes pour les prières obligatoires et surérogatoires. Anis est une aide à la lecture et ne donne aucun avis religieux. Demandez à un savant en qui vous avez confiance.

Drafts of the two lines before an everyday prayer, **not approved**:

> Al-Fatiha is recited in every rak'a. The text stays on the surah that follows it.

> Dhuhr and Asr are recited quietly, and the phone may not hear it. Touch the lower half of the screen to go on.
