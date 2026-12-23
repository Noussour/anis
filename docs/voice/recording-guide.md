# Recording guide

For the person who runs a recording. Reciters only need the [consent form](consent.typ), which says in Arabic and French what they will do. Why we record: [voice-following.md](../voice-following.md).

**This is a reading for a test, not a prayer.** Nobody is asked to make a mistake on purpose. Nobody is judged.

## Before the day

1. The [legal check](legal-check.md) is answered.
2. Fill the blanks of the consent form, delete its "draft" line, print two copies for each person: `typst compile --font-path shared/design/fonts docs/voice/consent.typ`.
3. Find **8 adults, 6 at the least**. At least two women, and one person with a low voice. Half an hour each.
4. On the iPhone that will run Anis:
   - Voice Memos in Mono ([Settings, Apps, Voice Memos, Recording Mode](https://support.apple.com/guide/iphone/iph4d2a39a3b/ios)), microphone mode Standard, and the best audio quality that the settings offer.
   - iCloud **off** for Voice Memos ([where](https://support.apple.com/guide/iphone/keep-recordings-up-to-date-iph38b91c7af/ios)). Location off for it, because a recording can take the name of the place.
5. Make one trial recording of yourself, and [mark](measuring.md) it. Fix the problems before inviting anyone.

## What each person recites

Two rak'at without stopping the recording: Al-Fatiha, the first part, a silence, Al-Fatiha, the second part. Then stop. It takes about 10 to 15 minutes (our estimate: a part is as long as one rak'a of a khatma in 29 nights of 8 rak'at).

Numbers are those of the Warsh text **in Anis**. Another mushaf may count differently, so show the first and last verse in the app. None of these parts holds a prostration sign.

| Passage | First part | Second part | Why |
|---|---|---|---|
| A | Surah 2, verses 1 to 24 | Surah 2, verses 25 to 43 | Long verses |
| B | Surah 36, verses 1 to 39 | Surah 36, verses 40 to 82 | Medium verses |
| C | Surah 55, verses 1 to 77 | Surah 77, verses 1 to 50, then surah 78, verses 1 to 40 | Short verses, and one that returns many times |
| D | Surah 67, verses 1 to 31 | Surah 75, verses 1 to 39, then surah 76, verses 1 to 31 | A change of surah |

The person reads from a second phone, a mushaf or memory, at their usual speed and in their usual voice, standing.

## Who does what

| Code | Passage | Distance | Room | Also |
|---|---|---|---|---|
| P01 | B | 1 m | Quiet | Nothing. This is the easy case |
| P02 | C | 2 m | Quiet | Recites one verse twice, in each part |
| P03 | A | 1 m | Fan | Stops for 10 seconds in the middle of a verse, twice |
| P04 | D | 2 m | Quiet | Whole recording in a quiet voice, as at night |
| P05 | C | 1 m | Quiet | Another person recites another passage, 3 m away, during the second part |
| P06 | B | 2 m | Television, low | Goes back three or four words after a breath, a few times |
| P07 | A | 2 m | Fan | Recites one verse twice |
| P08 | D | 1 m | Television, low | Nothing |

- **A mistake followed by a correction:** never ask for one. When it happens, let the person correct it as they always do, keep the recording, and mark it. If none happens, this case stays untested, and we say so.
- Everyone who can be heard must have signed. The others stay out of the room.

## The room and the phone

- An ordinary room of a home, doors and windows closed. Measure the distance from the mouth to the phone.
- Phone upright on a stand, at the height of the chest, screen towards the person, nothing in front of its lower edge. Same place for the whole recording.
- Airplane mode and silent mode on. Case as in daily use.
- **The silence** between the parts lasts about one minute. The person moves as they do in ruku' and sujud, and says nothing aloud.

## Steps

1. Read the form together. Both sign two copies. Answer questions. Stop here if there is any doubt.
2. Start recording, wait 5 seconds, say the code only: "P01". Never a name.
3. The person recites. Do not speak, help or correct.
4. Wait 5 seconds, stop. Listen to ten seconds of it: is the voice there?
5. Rename the file, fill the notes, and move it the same day.

## File names

`code-passage-distance-room`, for example `P01-B-1m-quiet.m4a`. Rooms: `quiet`, `fan`, `tv`, `person`. Keep the original as it is. The test needs 16 kHz, mono, WAV. A Mac makes that copy:

```bash
afconvert -f WAVE -d LEI16@16000 -c 1 P01-B-1m-quiet.m4a P01-B-1m-quiet.wav
```

## Notes for each recording

One line in `notes.csv`, next to the recordings:

`code, date, passage, distance, phone, room and noise, how loud the voice was, what happened and when`

No name, age, address or religion. The list that links a code to a person exists only on the signed forms, on paper, in another place than the recordings.

## Where the recordings live

- In one folder **outside the repository**, on one computer with an encrypted disk (on a Mac: FileVault), not in iCloud, Drive or a chat. Move files by cable or AirDrop.
- After the copy, delete them from the phone, and from "Recently Deleted" in Voice Memos.
- `.gitignore` refuses audio files, `make check` fails if one is in git, and `make hooks` stops the commit itself.
- Delete everything, copies and [labels](measuring.md) included, on the date written on the form, and tell the people.
- Someone withdraws: delete their files the same day, remove their numbers from the results, and say that it is done.
