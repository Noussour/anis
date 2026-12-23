# Voice following

Release R3. Everything else must work without it.

## Behaviour

The text moves forward with the recitation. The person never touches the phone.

| State | Heard | Text |
|---|---|---|
| Reciting | The expected passage | Moves forward when a block is finished |
| Al-Fatiha | Al-Fatiha | Still. Next lines ready |
| Silent | Nothing: ruku', sujud, pause | Still. No time limit |
| Lost | Speech that does not match | Still, next lines visible, one tap moves on |

Rules:

1. Only "Reciting" moves the text, and only forward.
2. Search near the last position only: about 15 words back, up to the end of the next block. Never search the whole Quran, because similar verses would jump far away.
3. Two updates in a row must agree before a move.
4. The first lines of the next block are visible before the current one ends. A late move costs nothing, a wrong move costs the prayer.
5. No correction, sound or vibration, ever.
6. The rak'a count is an estimate. The person confirms it after the prayer.

The numbers in rules 2 and 3 are starting points to tune on recordings.

## Build order

1. **Tap** to move forward. Always available.
2. **Slow scrolling** gated by voice activity. It works in every riwaya and needs no Quran model.
3. **Following**, only if it passes the test below.

## Technology

| Part | Choice | Facts |
|---|---|---|
| Runtime | [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) 2.0.4 | Apache-2.0, streaming, Java and Swift |
| Model | [Talqin zipformer Warsh](https://huggingface.co/TalqinApp/talqin-zipformer-warsh) | 26 MB, **AGPL-3.0**, published 15 December 2026, accuracy measured by its author only |
| Backup model | [Abdou quran-asr-small](https://huggingface.co/Abdou/quran-asr-small) | 36 MB, MIT, not described as streaming, some Warsh in training |
| Voice activity | [Silero VAD](https://github.com/snakers4/silero-vad) | MIT |

Rejected: Whisper models, which can [produce text from non-speech audio](https://arxiv.org/abs/2501.11378), and Apple's transcriber, for which [Apple said Arabic was listed by mistake](https://developer.apple.com/forums/thread/797835).

The model is one week old at the time of writing. Treat it as promising, not proven. Its licence affects the whole app: see [decision 0004](decisions/0004-voice-behind-a-fallback.md).

## Design in code

- `AudioSource`: microphone or WAV file, same interface. The Simulator's microphone is not reliable, so tests always use files.
- `Follower`: receives sounds, returns a state and a position. It knows nothing about the screen.
- The screen alone decides to move, from the state.
- No audio is written to disk. Listening stops when the screen closes.
- iPhone: compare the `measurement` audio mode with the default one, because noise reduction can cut long vowels. Watch `thermalState` and fall back to slow scrolling when it becomes serious.

## Go or no-go test, before 17 January 2027

1. **Record** 5 to 8 people, with written consent, two full rak'at each. Include women, a low voice, 1 and 2 metres, a fan or a television, and one repeated verse. Delete the recordings after the project.
2. **Mark** by hand the time each block ends.
3. **Replay** the files through the real `Follower`.
4. **Run one hour** on the real iPhone and note battery and heat.

| Measure | Pass |
|---|---|
| Wrong forward moves | 0 over at least 100 blocks |
| Delay after the end of a block | 90% under 3 seconds |
| Position found again after sujud | Under 10 seconds |
| Processing | Faster than real time for one hour |

How to do it: [recording guide](voice/recording-guide.md), [consent form](voice/consent.typ), [legal check](voice/legal-check.md), [marking and measuring](voice/measuring.md), [what to approve before V2](voice/before-v2.md).

These limits are ours. Zero errors in 100 blocks still leaves a real rate that may reach 3%, so tapping always remains available.
