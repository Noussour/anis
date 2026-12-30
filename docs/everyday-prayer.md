# Everyday prayer

"Pray now" is the main action of home, and [problem.md](problem.md) says why. It helps someone who does not know much of the Quran by heart: it knows which prayer it is and follows the voice from any place of the Quran. Someone who wants to learn can take two surahs instead, which come back until they are known. It never says what must be recited. The rulings below come from others and are for the team, not for the app: read [religious-content.md](religious-content.md) first.

## What happens in the prayer, and what the app does with it

| In the prayer | Source | In the app |
|---|---|---|
| Al-Fatiha, then some Quran, in the first two rak'at | [Dar al-Ifta 20855](https://www.dar-alifta.org/ar/fatwa/details/20855/), [guide to the Maliki prayer](https://islamqa.org/hanafi/daruliftaa-birmingham/87353/salah-according-to-the-maliki-school-of-thought-2/) | Two parts of Quran, whatever the number of rak'at |
| Al-Fatiha again in each rak'a | The same | The text stays on the surah that follows. See below |
| In the third and fourth rak'at, the schools differ on adding Quran | [Dar al-Ifta 20855](https://www.dar-alifta.org/ar/fatwa/details/20855/) | Nothing is proposed. The text stays still |
| Malikis recommend a whole surah, and the second one after the first in the mushaf. They dislike the same surah twice in an obligatory prayer | [Fiqh al-ibadat, Maliki, p. 659](https://shamela.ws/book/12978/659) | Two different whole surahs, in the order of the mushaf. The person may choose any verses instead |
| Dhuhr and Asr are recited quietly | [IslamQA 224152](https://islamqa.info/en/answers/224152) | A line before these two prayers says that the phone may not hear, and that a touch goes on |
| Fajr is usually longer, Asr and Maghrib shorter | [Fiqh al-ibadat, p. 659](https://shamela.ws/book/12978/659) | Not used. Someone who learns starts with the short surahs, in every prayer |

## Before the prayer

1. **The prayer is already named**, from the prayer times of the city. Between sunrise and Dhuhr it says "voluntary". The night until Fajr counts as Isha. A tap changes it, for example for a missed prayer.
2. **"From any place" opens first**, so someone in a hurry only presses Start and recites what they want. One verse is where the text opens: where the last prayer stopped, until the person chooses another. The voice finds any other place of the Quran too. Touches and a steady pace are the other choices.
3. **"Two surahs" is the other half of the screen.** They are already there, each with "to learn" or "to review". "Other surahs" proposes two others, and a tap on a row opens the wheels for any verses.
4. **Two surahs have no choice of movement.** They always follow the voice. In both halves, the microphone is asked for at Start. If it is refused, the person can still pray with touches.
5. "What I know by heart" is a list to tick, from the last surah to the second. Al-Fatiha is not in it.

## During the prayer

**The top names the surah and the page.** Similar verses exist in different surahs, so the name shows at a glance that the voice was found in the right one. From any place, it waits until the voice is found. The number of the verse is not there: it would move every few seconds under the eyes of someone who prays, and the band already shows the verse. That choice is our judgement. We found one app that also names the page and its surah in one place at the top, [Ilmify](https://apps.apple.com/app/id6764080227), and no study about it.

**Al-Fatiha never takes the text away.** It comes back in every rak'a, it is the part that everybody knows, and moving to it would mean two jumps in each rak'a. So the surah that follows waits on the screen while Al-Fatiha is recited, and the eye finds it at once.

The page of the second surah comes when one of these is heard:

- the end of the first surah;
- Al-Fatiha once more, if the end of the first surah was missed. The rule is in [voice-following.md](voice-following.md).

**The person may recite something else.** The two surahs are only a proposal, and nobody can touch the phone to change them during a prayer. When the voice is clearly in another surah, the text opens there, usually within 4 to 8 seconds, and then follows the voice anywhere. Words that are not clearly from one place of the Quran never move it.

After the second surah nothing moves. Nobody counts the rak'at, because the app does not hear bowing or sitting, and a wrong number would disturb.

## After the prayer

One question for each surah: "by heart" or "with the text". It can be left without an answer. The person answers, because the phone hears what was recited and not where the eyes were.

## Which surahs come next

The rules are in [`recall.py`](../shared/reference/recall.py), with the same cases in Java and Swift.

- A surah counts as **known** after it was recited by heart three times in a row, or when the person ticks it.
- One surah to learn comes with one to review. Someone who knows none gets two to learn, taken from three, so that no surah is in every prayer.
- Surahs to learn come from the end of the mushaf, 114 up to 78, where the short ones are.
- A known surah comes back after 1, 3, 7, then 21 days. When it needed the text, it goes back to learning, without a word about it.

Why: recalling something correctly several times, then again in sessions further and further apart, is called successive relearning, and keeps knowledge better than reading it again ([Rawson and Dunlosky, 2022](https://journals.sagepub.com/doi/full/10.1177/09637214221100484), [review, 2023](https://link.springer.com/article/10.1007/s10648-023-09809-2)). Prayers are already spread over the day. Three times, and the exact days, are our choice: we found no study about reviewing in prayer.

Other apps: [PrayPal](https://apps.apple.com/us/app/praypal-pray-with-khushu/id6759475774) proposes two surahs for each prayer among those that the person marked. Readers of Quran.com [asked for a surah to recite in prayer](https://github.com/quran/quran.com-frontend-next/issues/2014). [Hafiz Quran](https://hafiz-quran.com/quran-revision-app) plans the next review from what the person says of the last one. None of their pages speaks of Al-Fatiha.

## Rejected

| Idea | Why |
|---|---|
| Hide the words, to test the memory | A person in prayer must never search for a word. The text is there, and they look or not |
| Show Al-Fatiha in each rak'a | Two jumps in each rak'a, for the part that everybody knows |
| Count the rak'at with the voice | Silent rak'at are not heard |
| Name two surahs on home, under the prayer | Nothing has to be chosen before the prayer, and most people recite what they want |
| Go on at a fixed pace | Al-Fatiha, bowing and silence have no fixed length |

## Still open

- The words of this screen wait for a scholar, like the notice ([religious-content.md](religious-content.md)).
- Al-Fatiha was tried with the voice of a computer and with letters, not yet with a person praying.
- A quiet recitation, as in Dhuhr and Asr, was never tried. Expect touches.
