# Test on a real phone

One page for each phone. The Simulator and Docker cannot show these things. Write what you saw, not what should happen.

## Install

- **Android:** `make android-light`, then send `android/app/build/outputs/apk/light/app-light.apk` to the phone and open it. If the phone refuses it because it is a 32-bit phone, use `make android` and `android/app/build/outputs/apk/debug/app-debug.apk`. Do it on an old phone (Android 8, API 26) and on a recent one.
- **iPhone:** connect it with a cable, then `make iphone`.

Phone, system version, date and tester: .......................................

## 20 minutes

Turn on airplane mode first, and leave it on.

| | Do | You must see | ID | OK |
|---|---|---|---|---|
| 1 | Open the app for the first time | Arabic, no account asked, the prayer of this hour | FR-081 | |
| 2 | Tap "Pray now" | Text, distance and surahs in one view, the notice before Start | AC-050-3 | |
| 3 | Put the phone on a stand. Read at 1 metre, then at 2 | Every letter and dot is clear. Write the size you chose | FR-050 | |
| 4 | Start, then go on with touches | The screen stays on. No sound, no vibration | FR-056 | |
| 5 | Close the app in a rak'a, by swiping it away, then open it | The prayer goes on at the same place | QR-007 | |
| 6 | Create an account, then a khatma of 29 nights | A message, then the moons of the month | FR-001, FR-010 | |
| 7 | Log night 1 at another verse than the proposed one | The next nights change | FR-016 | |
| 8 | Open night 1 again and delete it | A question first, then the plan of before | AC-015-2 | |
| 9 | Create a group, add a second account, log in with it | The member cannot edit or delete | AC-007-1 | |
| 10 | Search a surah, then a word | Results with the text of the mushaf | FR-030 | |
| 11 | Open the qibla away from metal, then beside a laptop | The needle agrees with a mosque or a known map, then a warning | FR-070 | |
| 12 | Compare the prayer times with the local adhan | Write the difference of each prayer, in minutes | FR-060 | |
| 13 | Turn the phone on its side, on four screens | Nothing is cut and nothing is hidden | QR-004 | |
| 14 | Change to English, to the light theme, then to the largest text of the system | Same | QR-004 | |
| 15 | Turn on TalkBack or VoiceOver, go from home to Start | Every button has a name, in a logical order | QR-005 | |
| 16 | Android: turn on the reminder of two prayers, restart the phone, wait for both | Each comes at its minute, before its prayer | FR-061 | |
| 17 | Android: turn the location on, tap "Use my location" | One question of the system, then your city | FR-065 | |
| 18 | Android: in the prayer times, touch one prayer and choose sound, touch the next one and choose vibrate. Lock the phone and wait for both | Each comes at its minute, in the way you chose | FR-062, FR-066 | |
| 19 | Android: do 18 again after a restart, and after a night without touching the phone | Same. If it is late, follow the line about the battery and try again | FR-062 | |
| 20 | Android: allow the next prayer on home, then look at the notification at a prayer time and halfway to the next one | The timer turns red with a plus, then green with a minus for the next prayer | FR-063 | |
| 21 | Install the app, look at the first page, then touch "Start" | Nothing is cut and nothing scrolls. Home opens, and the page does not come back | FR-082 | |
| 22 | Android: in the reader, tap the name of the surah and choose another one, then tap the page and type a number | The text opens there | FR-040 | |
| 23 | Open the prayer times a few minutes before a prayer, and leave them open until it starts | "In 1 min", then "Now" on the other side. The next prayer is gold. When the screen opens, the sun travels along the arc towards it, and stops where the wide end of the line is | FR-064 | |
| 24 | iPhone: in the prayer times, touch the next prayer, choose "Sound" and a reminder of 5 minutes. Lock the phone and wait for both. Do it again in silent mode, and again during a prayer with Anis | Each comes at its minute. In silent mode the phone only vibrates. Nothing comes during the prayer | FR-061, FR-062, FR-056 | |
| 25 | In the adhan sound, listen to each voice from start to end, with the volume at the middle | Clear, not too low or distorted, all equally loud. The words are complete | FR-067 | |
| 26 | Add an adhan from a file of the phone, and another for Fajr. Choose "Sound" for a prayer and for Fajr, lock the phone and wait for both. Do it again with a voice of Anis | The one you chose, and the one of Fajr. Whole on Android, the first phrases on iPhone | FR-067 | |
| 27 | Android: do 26 again, and open "Pray now" and start while the adhan is heard | It stops at once | FR-067, FR-056 | |
| 28 | In the cities, search your city or another country, and choose it. Compare with the table of a mosque there | The right hour and minutes, a few minutes apart at most. Write the difference | FR-060, AC-065-5 | |
| 29 | Under the prayer times, set the Asr time to Hanafi, then back | Only Asr moves, later, then returns | AC-060-5 | |

## Voice, 10 minutes

Nothing is recorded: the app forgets the sound at once.

| | Do | You must see | ID | OK |
|---|---|---|---|---|
| 17 | In the reader, turn on the microphone and recite from any page | The right page opens. Write the seconds | FR-043 | |
| 18 | "Pray now" with the phone at 1 metre, in a normal voice | The band follows, also when you recite fast. One word lights up only that word. It goes word by word. Say an earlier verse again, or the last words after a breath: the band is back within 3 seconds. It never jumps to a wrong verse | FR-054 | |
| 19 | The same at 2 metres, then with a fan or a television on | Same, or it stays still. A tap still works | FR-055 | |
| 20 | Refuse the microphone | The prayer starts with touches | AC-050-2 | |

## One evening

Pray one full evening of tarawih with a khatma.

- Battery before: ...... % after: ...... % minutes: ...... (our limit is 25% for 90 minutes)
- Was the phone hot? Did the screen turn off? Did a call or a message come over the text?
- Was the estimate at the end right: rak'at and last verse?
- What did you look for and not find?

## After

1. One GitHub issue for each problem: phone, steps, what you saw, a photo. **Never a photo of a person praying without asking.**
2. Tick the column "On a phone" of [course-map.md](course-map.md) for what worked on Android.
3. Tick A9 or I6 in [implementation-plan.md](implementation-plan.md) only when both lists above are done.
