# Voice following

The text follows the recitation, on the phone, without a network. Everything else works without it: a tap always turns the page.

## Behaviour

| State | Heard | Screen |
|---|---|---|
| Reciting | The expected passage | A band behind the verse being recited. A long page scrolls with it, and turns when its last word is recited |
| Al-Fatiha, another text | Speech that does not match | Still |
| Silent | Nothing: ruku', sujud, pause | Still. No time limit |
| Lost, or no microphone | | Still. A tap turns the page |

Rules, in [`follower.py`](../shared/reference/follower.py):

1. Search near the last position only: 120 letters back, 250 ahead. Never the whole Quran, because similar verses would jump far away.
2. Two answers in a row must agree before a move, and four before a jump of more than about 25 letters.
3. The band goes to the next verse only when the current one is surely finished: the next one has started, or the voice pauses, or 3.5 seconds passed.
4. The page turns alone only forward. The band can go back inside the page, when a person repeats a verse.
5. No correction, sound or vibration, ever.
6. The rak'a count is an estimate. The person confirms it after the prayer.

In tarawih mode, the microphone icon is gold while words are found, so the person sees that it works before starting to pray.

### In the reader

Nobody knows where the person starts, so the first words are looked for in the verses on the screen, never in the whole Quran.

1. A place needs 16 letters that fit, and no other place on the page that fits almost as well.
2. Three answers in a row must agree. Until then nothing is highlighted.
3. When the person turns the page or scrolls away, the search starts again there.
4. After 8 seconds without a known word, the search starts again on the page, and the last band stays until another place is found.

Measured on 280 starts anywhere on a page, from 14 recordings, in a studio and in a simulated room: no wrong place, and every place found. Half of them were found in 4 seconds and 9 out of 10 in 8.6. These are professional reciters, so expect longer times from other people.

## Technology

| Part | Choice | Facts |
|---|---|---|
| Runtime | [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) 2.0.4 with ONNX Runtime | Apache-2.0 and MIT |
| Model | [Abdou quran-asr-small](https://huggingface.co/Abdou/quran-asr-small) | 36 MB, MIT. Trained partly on Warsh |
| Not used | [Talqin zipformer Warsh](https://huggingface.co/TalqinApp/talqin-zipformer-warsh) | AGPL-3.0, which would decide the licence of the whole app. Not compared, because it writes sounds instead of letters |

The model hears the last 7 seconds again every half second. Its letters are compared with the letters of the passage: they are never shown and never judge a recitation. A voice detector before the model was rejected: in a noisy room it missed half of the recitation or more.

Rejected earlier: Whisper models, which can [produce text from non-speech audio](https://arxiv.org/abs/2501.11378), and Apple's transcriber, for which [Apple said Arabic was listed by mistake](https://developer.apple.com/forums/thread/797835).

## In code

- `shared/reference/follower.py` holds the rules. `shared/fixtures/follower.json` proves that Java and Swift do the same.
- `Follower`, `Passage`, `Letters` and `Pause` know nothing about sound or screens.
- `Listener` in `AnisVoice` (iPhone) and `VoiceFollower` (Android) join the model and the rules. `VoiceListener` and `VoiceService` own the microphone.
- Nothing is written to disk. Listening stops when the screen closes, or when another app comes in front.
- `make voice` downloads the model and the Android library, and checks their digests. They are never committed.

## Test without a phone

```
make voice-check SOUND=recitation.mp3 FIRST=5219 LAST=5249
```

It plays a file through the code of the iPhone app and prints the verse shown at each half second. In a debug build in the Simulator, the variable `ANIS_SOUND` gives a raw file (32-bit floats, one channel, 16000 per second) in place of the microphone.

## Results, 24 December 2026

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
