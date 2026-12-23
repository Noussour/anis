#!/usr/bin/env python3
"""Compare what a recogniser followed with what a person recited. docs/voice/measuring.md explains files and measures.

Usage: python3 scripts/measure_voice.py FOLDER

The folder holds two files for each recording: `NAME.labels.txt`, marked by hand, and `NAME.output.csv`, written by the
recogniser. Nothing here reads a sound or a word of the Quran: only times and positions.
"""
import csv
import json
import math
import re
import sys
from bisect import bisect_right
from dataclasses import dataclass, field
from pathlib import Path

INDEX = Path(__file__).resolve().parent.parent / "shared" / "spec" / "warsh-index.json"
ENDS = [0] + json.loads(INDEX.read_text())["surahEnds"]

# Limits of docs/voice-following.md.
MIN_BLOCKS = 100
LATE = 3.0
ON_TIME_PERCENT = 90
FOUND_AGAIN = 10.0
# A hand marks a time to about half a second, so an answer this early is not called wrong. Our own choice.
EARLY = 0.5


class BadFile(ValueError):
    pass


def position(text):
    """`36:5` is the end of verse 5 of surah 36, `36:5:3` its third word, `36:0` the place before its first verse.

    Returns (verses finished since the start of the Quran, words finished after them), which compares in reading order.
    """
    found = re.fullmatch(r"(\d+):(\d+)(?::(\d+))?", text.strip())
    if not found:
        raise ValueError(f"'{text}' is not a position such as 36:5 or 36:5:3")
    surah, verse, word = int(found[1]), int(found[2]), found[3]
    if not 1 <= surah <= 114:
        raise ValueError(f"there is no surah {surah}")
    count = ENDS[surah] - ENDS[surah - 1]
    if verse > count:
        raise ValueError(f"surah {surah} has {count} verses in this text, not {verse}")
    if word is None:
        return ENDS[surah - 1] + verse, 0
    if verse == 0 or int(word) == 0:
        raise ValueError(f"'{text}': verses and words are counted from 1")
    return ENDS[surah - 1] + verse - 1, int(word)


def seconds(text):
    value = float(text)
    if not math.isfinite(value) or value < 0:
        raise ValueError(f"'{text}' is not a time in seconds")
    return value


@dataclass
class Stretch:
    """Recitation without a stop. `marks` are (time, position) pairs, the first one is where the person starts."""
    marks: list
    end: float = None
    after_stop: bool = True


def read_labels(path):
    """Labels exported by Audacity: start, end and text, separated by tabs. Returns the stretches."""
    stretches, last = [], 0.0
    for number, line in enumerate(path.read_text(encoding="utf-8-sig").splitlines(), 1):
        if not line.strip():
            continue
        try:
            start, _, label = line.split("\t")
            time, label = seconds(start), label.strip()
            if time < last:
                raise ValueError("the times go backwards")
            last = time
            is_open = bool(stretches) and stretches[-1].end is None
            if label == "stop":
                if not is_open:
                    raise ValueError("'stop' without a 'start' before it")
                stretches[-1].end = time
            elif label.startswith("start "):
                if is_open:
                    stretches[-1].end = time
                stretches.append(Stretch([(time, position(label[6:]))], after_stop=not is_open))
            else:
                if not is_open:
                    raise ValueError("a position after a 'stop' needs a 'start' first")
                place = position(label)
                if place <= stretches[-1].marks[-1][1]:
                    raise ValueError("the position goes back: use 'start' for a repeated verse")
                stretches[-1].marks.append((time, place))
        except ValueError as error:
            raise BadFile(f"{path.name}, line {number}: {error}") from None
    if not stretches or stretches[-1].end is None:
        raise BadFile(f"{path.name}: the last label must be 'stop'")
    return stretches


def read_output(path):
    """Returns (time, position or None when the recogniser is not sure) for each line."""
    rows = []
    with path.open(encoding="utf-8-sig", newline="") as file:
        lines = csv.reader(file)
        if next(lines, None) != ["time", "position", "sure"]:
            raise BadFile(f"{path.name}: the first line must be 'time,position,sure'")
        for line in lines:
            if not line:
                continue
            try:
                time, place, sure = line
                if sure not in ("yes", "no"):
                    raise ValueError(f"'sure' is yes or no, not '{sure}'")
                rows.append((seconds(time), position(place) if sure == "yes" else None))
                if len(rows) > 1 and rows[-1][0] < rows[-2][0]:
                    raise ValueError("the times go backwards")
            except ValueError as error:
                raise BadFile(f"{path.name}, line {lines.line_num}: {error}") from None
    return rows


@dataclass
class Result:
    blocks: int = 0
    wrong_moves: list = field(default_factory=list)  # Times.
    backward: int = 0
    backward_with_person: int = 0  # Part of `backward`: the person had gone back too.
    delays: list = field(default_factory=list)  # Seconds for each block, None when it was missed or passed too early.
    found_again: list = field(default_factory=list)  # Seconds after each start, None when never found.
    recited: float = 0.0
    right: float = 0.0
    wrong: float = 0.0  # The rest of `recited` is "not sure".

    def __add__(self, other):
        return Result(*(getattr(self, name) + getattr(other, name) for name in self.__dataclass_fields__))

    def share(self, value):
        return 100 * value / self.recited if self.recited else 0.0

    @property
    def on_time(self):
        return sum(delay is not None and delay < LATE for delay in self.delays)

    def checks(self):
        """(name, passed) for each limit. None means that there is not enough to say."""
        wrong = False if self.wrong_moves else True if self.blocks >= MIN_BLOCKS else None
        delay = self.on_time * 100 >= ON_TIME_PERCENT * self.blocks if self.blocks else None
        found = all(t is not None and t < FOUND_AGAIN for t in self.found_again) if self.found_again else None
        return [(f"no wrong forward move over at least {MIN_BLOCKS} blocks", wrong),
                (f"{ON_TIME_PERCENT}% of blocks under {LATE:g} seconds", delay),
                (f"place found again under {FOUND_AGAIN:g} seconds", found)]


class Person:
    """Where the person was at any time."""

    def __init__(self, stretches):
        self.stretches = stretches
        self.finished = {}  # Position of each block end: the first time that it was finished.
        for stretch in stretches:
            for time, place in stretch.marks[1:]:
                self.finished.setdefault(place, time)
        self.starts = [stretch.marks[0][0] for stretch in stretches]
        self.marks = [mark for stretch in stretches for mark in stretch.marks]
        self.times = [time for time, _ in self.marks]
        self.places = sorted(self.finished)
        self.passages = [(stretch.marks[0][1], stretch.marks[-1][1]) for stretch in stretches]

    def stretch(self, time):
        index = bisect_right(self.starts, time) - 1
        return self.stretches[index] if index >= 0 and time < self.stretches[index].end else None

    def lowest(self, time):
        """The last mark, or an older one when it is less than LATE seconds old: being a little late is right."""
        first = max(bisect_right(self.times, time - LATE) - 1, 0)
        return min(place for _, place in self.marks[first:max(bisect_right(self.times, time), 1)])

    def is_ahead(self, time, place, moved=(-1, 0)):
        """Whether `place` passes a block, after `moved`, that is not finished, or lies outside the marked passages."""
        passed = [end for end in self.places if moved < end <= place]
        return any(self.finished[end] > time + EARLY for end in passed) or (
            not any(first <= place <= last for first, last in self.passages))

    def is_right(self, time, place):
        return self.lowest(time) <= place and not self.is_ahead(time, place)


def measure(stretches, output):
    person, result = Person(stretches), Result()
    result.blocks = len(person.places)

    # The text on the screen: it moves only when the recogniser is sure, and only forward.
    moved, before, passed = stretches[0].marks[0][1], None, {}
    for time, place in output:
        if place is None:
            continue
        if before is not None and place < before:
            result.backward += 1
            now = person.stretch(time)
            went_back = now and any(end > now.marks[0][1] and person.finished[end] <= now.marks[0][0]
                                    for end in person.places)
            result.backward_with_person += bool(went_back and person.is_right(time, place))
        before = place
        if place > moved:
            if person.is_ahead(time, place, moved):
                result.wrong_moves.append(time)
            for end in person.places:
                if moved < end <= place:
                    passed[end] = time
            moved = place
    for end in person.places:
        delay = passed[end] - person.finished[end] if end in passed else None
        result.delays.append(None if delay is None or delay < -EARLY else max(delay, 0.0))

    for stretch in stretches:
        if stretch.after_stop:
            result.found_again.append(found_after(person, stretch, output))

    # Between two of these times, neither the person nor the recogniser changes.
    changes = {time + shift for time in person.times for shift in (0, LATE, -EARLY)} | {time for time, _ in output}
    times = [time for time, _ in output]
    for stretch in stretches:
        start, end = stretch.marks[0][0], stretch.end
        cuts = [start] + sorted(time for time in changes if start < time < end) + [end]
        for left, right in zip(cuts, cuts[1:]):
            result.recited += right - left
            middle = (left + right) / 2
            index = bisect_right(times, middle) - 1
            place = output[index][1] if index >= 0 else None
            if place is None:
                continue
            if person.is_right(middle, place):
                result.right += right - left
            else:
                result.wrong += right - left
    return result


def found_after(person, stretch, output):
    """Seconds until a new, sure and right answer. The answer kept from before the stop does not count."""
    start, origin = stretch.marks[0]
    kept = next((place for time, place in reversed(output) if time < start and place), None)
    for time, place in output:
        if start <= time < stretch.end and place and place != kept and place > origin and person.is_right(time, place):
            return time - start
    return None


def longest(values):
    if not values:
        return "nothing to measure"
    missed = values.count(None)
    known = [value for value in values if value is not None]
    text = f"longest {max(known):.1f} s" if known else "none"
    return text + (f", {missed} missed" if missed else "")


def report(name, result):
    unsure = result.recited - result.right - result.wrong
    lines = [
        name,
        f"  blocks               {result.blocks}",
        f"  wrong forward moves  {len(result.wrong_moves)}"
        + (f" (at {', '.join(f'{time:.1f}' for time in result.wrong_moves)} s)" if result.wrong_moves else ""),
        f"  backwards            {result.backward}, of which {result.backward_with_person} with the person",
        f"  blocks on time       {result.on_time} of {result.blocks}, {longest(result.delays)}",
        f"  place found again    {len(result.found_again)} starts, {longest(result.found_again)}",
        f"  time while reciting  right {result.share(result.right):.1f}%, wrong {result.share(result.wrong):.1f}%, "
        f"not sure {result.share(unsure):.1f}%",
    ]
    return "\n".join(lines)


def main(folder):
    labels = {path.name.removesuffix(".labels.txt"): path for path in sorted(folder.glob("*.labels.txt"))}
    outputs = {path.name.removesuffix(".output.csv"): path for path in sorted(folder.glob("*.output.csv"))}
    if alone := sorted(labels.keys() ^ outputs.keys()):
        raise BadFile("needs both a .labels.txt and an .output.csv file: " + ", ".join(alone))
    if not labels:
        raise BadFile(f"no .labels.txt file in {folder}")
    total = Result()
    for name, path in labels.items():
        result = measure(read_labels(path), read_output(outputs[name]))
        print(report(name, result), end="\n\n")
        total += result
    total_text = report(f"All {len(labels)} recordings", total)
    # Times of different recordings mean nothing together.
    print(re.sub(r" \(at [^)]*\)", "", total_text), end="\n\n")
    for name, passed in total.checks():
        print(f"  {'not enough data' if passed is None else 'pass' if passed else 'FAIL':<16} {name}")
    print("  by hand          faster than real time for one hour, battery and heat, on the real iPhone")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    try:
        main(Path(sys.argv[1]))
    except BadFile as error:
        sys.exit(f"error: {error}")
