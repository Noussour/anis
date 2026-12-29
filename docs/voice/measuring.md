# Marking and measuring

`scripts/measure_voice.py` compares what the recogniser followed with what the person recited. It needs two small files for each recording, in one folder outside the repository, and neither the sound nor the text of the Quran.

```bash
make voice-measure DIR=~/anis-recordings/run-1
```

This plays each `NAME.wav` through the code of the iPhone app, writes `NAME.output.csv`, then prints the measures. The passage that the app follows is made of the marked verses.

Tests with made-up numbers: `shared/tests/test_measure_voice.py`, in `make test-shared`.

## Positions

| Written | Means |
|---|---|
| `36:0` | Before the first verse of surah 36 |
| `36:5` | Verse 5 is finished |
| `36:5:3` | The third word of verse 5 is finished |

Verse numbers are those of the Warsh text in Anis. A verse that does not exist in it is refused.

## `NAME.labels.txt`, marked by hand

This is what Audacity writes with [File, Export Other, Export Labels](https://manual.audacityteam.org/man/importing_and_exporting_labels.html): start, end and text, separated by tabs, times in seconds. Only the start is read. Numbers below are made up.

```text
31.200000	31.200000	start 36:0
36.900000	36.900000	36:1
41.300000	41.300000	36:2
44.000000	44.000000	stop
52.500000	52.500000	start 36:2
58.100000	58.100000	36:3
58.100000	58.100000	stop
```

| Label | Put it |
|---|---|
| `start 36:0` | When the person begins, begins again after a stop, or goes back. The position is the last thing finished before the words that follow |
| `36:1` | At the end of the last word of the verse |
| `stop` | When the passage stops: ruku', a silence of more than about 3 seconds, Al-Fatiha, wrong words. The last label is always `stop` |

- **Al-Fatiha is not marked.** The first `start` comes after it.
- **A repeated verse:** a new `start` with the earlier position, without `stop`.
- **A mistake then a correction:** `stop` where the wrong words begin, `start` where the right ones begin again.
- **Each verse end counts as the end of a block.** The real blocks depend on the phone and the text size, so they would tie the marks to one screen. In a verse longer than about 15 seconds, also mark one or two places where the person breathes, for example `2:19:8`.

## `NAME.output.csv`, what the voice following answered

`make voice-check` prints it for one recording, and `make voice-measure` writes it for all of them. The position is the last word that is whole behind the band. A verse is finished when at most 2 of its letters are missing, which is the rule of the app, because the last letters are often not heard. So the last verse before a stop needs no special case.

One line for each answer, which stays true until the next one. The time is when the answer was **given**, not when the word was said. Without a position, `sure` is `no`.

```csv
time,position,sure
33.0,36:1:2,yes
37.6,36:1,yes
45.1,,no
```

## Measures

| Line | Meaning | Limit |
|---|---|---|
| Wrong forward moves | A sure answer passes a block that is not finished yet, or goes beyond the marked passage. One jump counts once, whatever its length | 0 over at least 100 blocks |
| Blocks on time | From the end of a block to the first sure answer that reaches it. A block missed, or passed by a wrong move, is not on time | 90% under 3 seconds |
| Place found again | From a `start` after a `stop` to the first new, sure and right answer. An answer kept from before the stop does not count | All under 10 seconds |
| Backwards | Sure answers before the previous one, and how many followed the person going back. The text never goes back, so this has no limit | None |
| Time while reciting | Share right, wrong and not sure. Right: not ahead of the person, and at most 3 seconds late | None |

The first three limits come from [voice-following.md](../voice-following.md). Two choices are ours: an answer up to 0.5 seconds before a hand mark is accepted, because a hand is not more precise, and the first `start` also counts as a place to find.

The tool cannot see the speed over one hour, the battery or the heat. They are measured on the real iPhone. A share of right time is only as fine as the marks: inside a verse, every word of that verse is accepted.
