# Voice following

The text follows the recitation, on the phone, without a network. Everything else works without it: a tap always turns the page.

## Behaviour

| State | Heard | Screen |
|---|---|---|
| Just opened | Nothing recited yet: noises, other speech | Still, without a band |
| Reciting | The expected passage | A band behind the words recited in the verse, from the first one heard. A long page scrolls with it, and turns when its last word is recited |
| Al-Fatiha, another text | Speech that does not match | Still |
| Silent | Nothing: ruku', sujud, pause | Still, whatever the model writes. No time limit |
| Lost, or no microphone | | Still. A tap turns the page |

Rules, in [`follower.py`](../shared/reference/follower.py):

1. Search near the last position: 250 letters back, 250 ahead. In the prayer of a khatma, nowhere else, because the passage is known. In an everyday prayer, the rest of the Quran is searched too: see below. The person may stop anywhere and go on from another place, for example to say a verse again. That counts as 2 wrong letters at the start of a word and 5 elsewhere, so the words said again are found from their own letters, and the ones said before them do not hide them.
2. A move of up to 25 letters forward needs one answer with at most 10% of the letters wrong, or two answers that agree. Any longer move, and any move back, must be the same for 0.4 seconds, with at most 25% of the letters wrong and every other place worse; when it is less clear, for 1.5 seconds. Time counts and not the number of answers, so a slow phone follows the same rules.
3. The band covers whole words, never a verse that was only touched by one word. It starts at the first word heard: when more than 4 letters are missing before it, at the word after them. It always covers one word, so that the place is never lost. A word outside the band is not a mistake, and nothing says so.
4. The band goes to the next verse only when the current one is surely finished: the next one has started, or the voice pauses, or 3.5 seconds passed. The page can turn then, but the band waits on the finished verse until a word of the next one is heard.
5. The page turns alone only forward. The band can go back inside the page, when a person repeats a verse.
6. No correction, sound or vibration, ever.
7. Without a voice for 1.5 seconds, the letters are ignored: in silence the model can invent sentences of 40 letters that are in the Quran. A voice is 6 decibels louder than the room, which is the softest tenth of the last 30 seconds.
8. The rak'a count is an estimate. The person confirms it after the prayer.

In tarawih mode, the microphone icon is gold while words are found, so the person sees that it works before starting to pray.

### Anywhere in the Quran

Nobody knows where a person starts in the reader. When the heard letters are not near the last place, they are compared with all the 325,000 letters of the Quran.

1. A place needs 16 letters that fit, with at most 30% of them wrong, and every other place must be clearly worse: by 15% of the letters.
2. The answers must agree for one second. Until then nothing moves. A verse that is in the Quran several times is therefore not placed before the words that follow it.
3. The verses on the screen, or near the last place, get an advantage of 15%. The nearest of two similar verses wins.
4. The words said before a recitation look like the end of An-Nahl 98 and An-Naml 30. Hearing them never moves the text. The end of what was heard can be a few letters too far, so its middle counts too. The other words of the prayer that were tried look like no verse.
5. When the person turns the page, what was heard before is forgotten, and the search starts on the new page.

Comparing with the whole Quran is a known problem, approximate string matching. The method is the one of [Myers, 1999](https://doi.org/10.1145/316542.316550), which keeps a column of the table in the bits of one number. No index and no other library is needed.

Measured on 14 recordings, in a studio and in a simulated room:

| The person | Cases | Found | Wrong | Half within | 90% within |
|---|---|---|---|---|---|
| starts on the page shown | 280 | 280 | 0 | 4.5 s | 9 s |
| starts on another page, anywhere | 280 | 261 in 16 s | 0 | 5.5 s | 10 s |
| goes on in another surah without a pause | 84 | 73 in 18 s | 1, three verses from the right one | 7 s | 11 s |
| recites on, over 12,900 answers | 28 recordings | | 0 jumps to another surah | | |

A reading from any place (FR-058) searches in the same way, and Al-Fatiha is one more part that never moves the text. It was tried with text only, not with sound: whole prayers of two rak'at, with the words before the recitation, Al-Fatiha, then verses from a random place of the Quran, and 5% of the letters wrong. In 130 prayers, all the 260 rak'at were found, half of them within 6 seconds and 90% within 9, and nothing moved at a wrong place.

The recordings are of surahs 36 and 67 by professional reciters, so expect longer times from other people, and in surahs with many similar verses.

### Al-Fatiha in an everyday prayer

The passage of an everyday prayer is its two surahs (FR-058). Al-Fatiha is not in it, and is only a sign that a rak'a begins:

1. It is listened for only when the heard letters are not found in the surahs. It needs 24 letters with at most 25% of them wrong, for 1.5 seconds.
2. The first time, nothing moves. Heard again 20 seconds or more after the last time, it shows the next surah, if the end of the first one was missed.
3. If the first Al-Fatiha was not heard, half of the first surah must have been recited before this counts.

Tried with letters, not with sound: 320 whole prayers with 8% of the letters wrong. All of them ended on the right surah, whether everything was heard, or the end of the first surah was missed, or the first Al-Fatiha was missed, or the first surah was cut at two thirds. The second surah was never shown too early. One prayer was also played in the Simulator with the voice of a computer: Al-Fatiha, 113, silence, Al-Fatiha, 114. No person praying was recorded yet.

### Another surah than the proposed one

A person may change their mind after Start. The screen must then show what they recite (FR-058):

1. The two proposed surahs are followed as before. While the heard letters are not found there, they are also compared with the whole Quran, with the rules of "Anywhere in the Quran". The proposed surah of the moment has the advantage of 15%, and Al-Fatiha never counts.
2. A place inside the proposed surahs moves the text there, for example when the person recites the second one first.
3. Any other place opens the whole Quran at that verse. From then on the voice is followed everywhere until the end of the prayer, also into the next rak'a.
4. After the prayer, the question about each surah is for the ones that were recited, at least by half, and not for the ones that were only proposed.

Tried with letters, not with sound, in 260 whole prayers with Al-Fatiha, silences and other speech:

| Wrong letters | Surahs found, when one of the two is not a proposed one | Half within | 90% within | Proposed surahs left for nothing |
|---|---|---|---|---|
| 5% | 78 of 78 | 4 to 5.5 s | 10 s | 0 of 26 |
| 12% | 78 of 78 | 4.5 to 6 s | 10.5 s | 0 of 26 |
| 20% | 78 of 78 | 4 to 6.5 s | 11.5 s | 0 of 26 |
| 28% | 78 of 78 | 6.5 to 8 s | 21 s | 0 of 26 |

The text never opened at a verse that was not recited, except the second proposed surah, which the second Al-Fatiha shows until another one is heard. One prayer was also played in the Simulator with the voice of a computer: 111 was proposed, 113 was recited after Al-Fatiha, and the text opened at its third verse. No person praying was recorded yet.

## Technology

| Part | Choice | Facts |
|---|---|---|
| Runtime | [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) 2.0.4 with ONNX Runtime | Apache-2.0 and MIT |
| Model | [Abdou quran-asr-small](https://huggingface.co/Abdou/quran-asr-small) | 36 MB, MIT. Trained partly on Warsh |
| Not used | [Talqin zipformer Warsh](https://huggingface.co/TalqinApp/talqin-zipformer-warsh) | AGPL-3.0, which would decide the licence of the whole app. Not compared, because it writes sounds instead of letters |

The model hears the last 4 seconds again every 0.2 seconds. The letters of the last 8 seconds are kept, and each answer writes the ones of its own 4 seconds again, except the first 0.8 seconds, where the cut makes them wrong too often. Its letters are compared with the letters of the passage: they are never shown and never judge a recitation. A voice detector before the model was rejected: in a noisy room it missed half of the recitation or more. Rule 7 only looks at the loudness.

Rejected earlier: Whisper models, which can [produce text from non-speech audio](https://arxiv.org/abs/2501.11378), and Apple's transcriber, for which [Apple said Arabic was listed by mistake](https://developer.apple.com/forums/thread/797835).

## In code

- `shared/reference/follower.py` holds the rules. `shared/fixtures/follower.json` proves that Java and Swift do the same.
- `Follower`, `Passage`, `Letters` and `Pause` know nothing about sound or screens.
- `PrayerFollower` joins two of them for an everyday prayer: the proposed verses, and the whole Quran.
- `Listener` in `AnisVoice` (iPhone) and `VoiceFollower` (Android) join the model and the rules. `VoiceListener` and `VoiceService` own the microphone.
- Nothing is written to disk. Listening stops when the screen closes, or when another app comes in front.
- `make voice` downloads the model and the Android library, and checks their digests. They are never committed.

## Test without a phone

```
make voice-check SOUND=recitation.mp3 FIRST=5219 LAST=5249
```

It plays a file through the code of the iPhone app and prints the verse shown at each answer. With `FIRST=1 LAST=6214`, the person is looked for in the whole Quran. In a debug build in the Simulator, the variable `ANIS_SOUND` gives a raw file (32-bit floats, one channel, 16000 per second) in place of the microphone.

## Results, 24 December 2026

Measured with the rules of that day: 7 seconds of sound, every half second.

Seven reciters of Warsh, surahs 36 and 67, from [recordings published for research](https://huggingface.co/datasets/TalqinApp/warsh-recitations). One of them was probably in the training of the model. The true times come from an automatic alignment and are right to about one second. The two noisy rooms are simulated.

| | Studio | Room: 12 dB of noise, 0.5 s of echo | Hard room: 5 dB, 0.8 s |
|---|---|---|---|
| Verses | 791 | 217 | 217 |
| Time with the right verse shown | 96.5% | 92.1% | 75% |
| Band late, half of the verses | 0.5 s | 1.1 s | |
| Band late, 90% of the verses | 1.9 s | 2.7 s | 5.5 s |
| Under 3 seconds late | 99.7% | 93.1% | 69% |
| Moved more than 0.5 s early | 22, mostly in the last long sound of a verse | 12, 4 of them over 3 s | |

- Reciting another surah for a whole recording: no move in 14 recordings.
- Silence, another recitation, silence, as in ruku', sujud and Al-Fatiha: no wrong move in 56 cases, and the place found again in 0.7 to 5.2 seconds.
- The iPhone code gives the same results as the reference on surah 67, in the studio and in the room.
- One answer takes about 50 ms on a Mac.

## On a real phone, 28 December 2026

One person read surahs 100 to 102 and Al-Fatiha in the reader of a Pixel 8 Pro, 99 seconds, 6 letters a second. Only the letters written by the model were kept, not the sound. "Behind" is more than 15 letters after the words heard.

| | Four answers for every long move | Two when the person goes on |
|---|---|---|
| Behind | 2.0 s, in two places | 0.5 s |

The model takes 0.17 s for an answer on this phone, at most 0.28 s, so every half second has one. In a simulation with letters, 12% and 22% of them wrong and up to 14 a second, both rules showed a wrong place in 0% of the answers. Reciting another text moved the passage in 1 of 600 cases with both.

Said later on the same phone: the first verse, one word of the second one, the first verse again, then silence. The text went to the second verse too early, did not come back, and moved on alone. The same sequence with the voice of a computer and the noise of a room moved the text in the silence in 2 of 15 recordings, and in none with rule 7. With letters, in the 114 surahs, the band was on the first verse in 97% of the cases after it was said again, and in 1% before. The person's own recitation was never taken for silence. With noise 5 decibels under the voice, 2 to 3% of the answers were ignored, and with noise as loud as the voice all of them: the text then stays still.

Not solved: with the voice of a computer that speaks fast, the model itself writes too few right letters, and the place is lost.

### Word by word

The person then said Al-Fatiha to its last verse, and the second one again: the band did not come back. A long move needed 24 letters, and the second verse has 12. The band also moved several words at once, and late. Simulated with letters, 10 and 20% of them wrong, 4 to 9 a second, with verses said again:

| | 7 s of sound, every 0.5 s | 4 s, every 0.2 s, and the rules above |
|---|---|---|
| Delay of a word, half / 90% | 0.7 / 2.0 s | 0.4 to 0.5 / 1.2 to 1.5 s |
| The band moves by one word | 83 to 88% | 95% |
| Al-Fatiha, then its second verse again: shown | 0% | 98% with 5 to 10% of the letters wrong, half within 2.2 s. 57% with 20% wrong |
| Other surahs, an earlier verse again | 8% | 81%, half within 2 s |
| Moved by another text | 3 of 200 | 1 of 250 |

After a breath, a person often says the last 2 to 5 words again. The band went back to them in 47 of 91 cases when only the start of a verse was cheap, and in 68 of 91 with the start of any word.

24 noises and voices that do not recite moved nothing in surahs 113 and 114, nor in the whole Quran. Then 17 of them were followed in 32 other surahs from three places: 4 of 1,632 cases moved the text, and 1 with the rules before. That one, a mumbled voice, moved it in both. The other three are one whisper, for which the model invents 34 letters in a row that fit Al-Fatiha. No rule that compares letters can refuse them. The model works more often, on less sound. Its time on the phone, and the battery, are still to be measured with this version.

## What other apps do

Read on 28 December 2026: descriptions, and public code for the ones that have it. Ideas were taken, no code and no model.

| App | How it follows | For us |
|---|---|---|
| [Tarteel](https://support.tarteel.ai/en/articles/12414387-what-s-tarteel-premium) | [Needs a connection](https://play.google.com/store/apps/details?id=com.mmmoussa.iqra). Follows word by word, and says when a word is wrong | No connection here, and nothing is ever said to be wrong |
| [Tilawa](https://github.com/yazinsai/tilawa), MIT | On the phone. A model that keeps its state and answers every 0.32 s. A jump to the start of any word near the last place [costs 2 wrong letters](https://github.com/yazinsai/tilawa/blob/main/packages/core/src/local.ts). States: looking, found, several places, lost. [Hafs only](https://github.com/yazinsai/tilawa/blob/main/docs/model-card.md) | The restart at any word comes from here. Its model was not trained on Warsh |
| [Quran Tarteel](https://github.com/yayaiu6/Real-Time-Quran-recitation-tracker-System) | On the phone, after a download with a key. Finds the verse on the open page without a tap, and colours words green, yellow and red | The open page is already a hint here. No colours that judge |
| [Recite](https://github.com/nabil6391/recite), MIT | On the phone. Two matching answers place the reader, then the probabilities of each letter are followed, not only the best letter. A mode for prayers expects Al-Fatiha in each rak'a | Tried on 29 December, see below: no clear gain |

### Probabilities of the letters, tried and not kept

For each 0.04 seconds the model gives a probability to each letter. sherpa-onnx keeps only the best letter. Two other ways were tried on a Mac, with ONNX Runtime directly: letters that count as half wrong when they were the second choice, and all the probabilities without choosing letters. The sounds were six recitations by the voice of a computer that the model hears badly, near and in a simulated room. "Moved wrongly" counts 185 cases of noises and of verses that are not in the passage.

| | Wrong letters allowed | Words shown, near | In a room | Moved wrongly |
|---|---|---|---|---|
| Best letter, as in the app | 30% | 134 of 232 | 108 of 232 | 1 |
| Best letter | 35% | 153 | 139 | 3 |
| Best letter | 40% | 171 | 147 | 6 |
| Second choices | 25% | 156 | 138 | 3 |
| All the probabilities | 25% | 157 | 134 | 2 |
| All the probabilities | 30% | 195 | 146 | 7 |

For the same number of wrong moves, the three ways show about as many words. The gain does not pay for a native library in both apps. The limit stays at 30%, because a wrong move is worse than a band that waits. A person may give another result than the voice of a computer.

## Still to prove, on real phones

| Measure | Pass |
|---|---|
| Page turned too early | 0 over at least 100 pages |
| Delay after the end of a page | 90% under 3 seconds |
| Position found again after sujud | Under 10 seconds |
| Battery and heat | One hour on a real iPhone and a real Android phone |

1. **Record** 5 to 8 people, with written consent, two full rak'at each. Include women, children, a low voice, 1 and 2 metres, a fan or a television, and one repeated verse. Delete the recordings after the project.
2. **Mark** by hand the time each verse ends.
3. **Replay** them with `make voice-check`.

These limits are ours. The reciters above are professionals close to a microphone, so expect less from a person two metres away. Zero errors in 100 still leaves a real rate that may reach 3%, so tapping always remains available.
