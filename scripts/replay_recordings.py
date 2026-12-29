#!/usr/bin/env python3
"""Play marked recordings through the code of the iPhone app, and write what it answered. See docs/voice/measuring.md.

Usage: python3 scripts/replay_recordings.py FOLDER

For each `NAME.labels.txt`, the folder holds the recording `NAME.wav`. This writes `NAME.output.csv` next to it.
"""
import subprocess
import sys
from pathlib import Path

from measure_voice import BadFile, read_labels

ROOT = Path(__file__).resolve().parent.parent


def parts(stretches):
    """The verses that are recited, as (first, last) pairs from 1 to 6214. A verse said again is in one part only."""
    found = []
    for stretch in stretches:
        (first, _), (last, words) = stretch.marks[0][1], stretch.marks[-1][1]
        span = (first + 1, max(last + (words > 0), first + 1))
        for other in [other for other in found if other[0] <= span[1] + 1 and span[0] <= other[1] + 1]:
            found.remove(other)
            span = min(span[0], other[0]), max(span[1], other[1])
        found.append(span)
    return sorted(found)


def main(folder):
    labels = sorted(folder.glob("*.labels.txt"))
    if not labels:
        raise BadFile(f"no .labels.txt file in {folder}")
    program = subprocess.run(["swift", "build", "-c", "release", "--package-path", ROOT / "ios" / "AnisCore",
                              "--show-bin-path"], capture_output=True, text=True, check=True).stdout.strip()
    for path in labels:
        name = path.name.removesuffix(".labels.txt")
        sound = folder / f"{name}.wav"
        if not sound.exists():
            raise BadFile(f"{sound.name} is missing")
        verses = [str(number) for part in parts(read_labels(path)) for number in part]
        raw = subprocess.run(["ffmpeg", "-v", "error", "-i", sound, "-ac", "1", "-ar", "16000", "-f", "f32le", "-"],
                             capture_output=True, check=True).stdout
        answers = subprocess.run([Path(program) / "voice-check", ROOT / "shared", *verses], input=raw,
                                 stdout=subprocess.PIPE, check=True).stdout
        (folder / f"{name}.output.csv").write_bytes(answers)


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    try:
        main(Path(sys.argv[1]).expanduser())
    except BadFile as error:
        sys.exit(f"error: {error}")
