#!/usr/bin/env python3
"""Download the pinned recordings of shared/adhan/manifest.json, check them, and prepare them for both apps.

Each voice gets the same loudness, with one gain from start to end. Android takes the whole adhan. The iPhone refuses a
notification sound longer than 30 seconds, so it takes the opening. Nothing of this goes in git.
"""
import hashlib
import json
import re
import shutil
import subprocess
import sys
from pathlib import Path

ADHAN = Path(__file__).resolve().parent.parent / "shared" / "adhan"
BUILD = ADHAN / "build"
AGENT = "AnisBuild/1.0"  # Wikimedia refuses a download without a name.
LOUDNESS = -16  # LUFS, a usual level for speech on a phone.
PEAK = 0.84  # -1.5 dB, so that no phone distorts it.
LIMIT = 29.9  # Seconds that the iPhone accepts, with a margin.


def run(*command):
    done = subprocess.run(command, capture_output=True, text=True)
    if done.returncode:
        sys.exit(f"build_adhan: {command[0]} failed\n{done.stderr[-2000:]}")
    return done.stderr


def original(voice):
    path = BUILD / "originals" / f"{voice['id']}{Path(voice['url']).suffix}"
    path.parent.mkdir(parents=True, exist_ok=True)
    if not path.exists():
        print(f"downloading the adhan of {voice['en']}")
        partial = path.with_suffix(".part")
        run("curl", "--fail", "--silent", "--show-error", "--location", "--retry", "5", "--retry-all-errors",
            "--user-agent", AGENT, "--output", str(partial), voice["url"])
        partial.replace(path)
    digest = hashlib.sha256(path.read_bytes()).hexdigest()
    if digest != voice["sha256"]:
        sys.exit(f"build_adhan: {path} has SHA-256 {digest}, expected {voice['sha256']}. Delete it and try again.")
    return path


def prepare(source, start, length, output, codec):
    """One gain for the whole recording, so that the quiet phrases stay quieter. Rumble under the voice goes."""
    cut = ["ffmpeg", "-hide_banner", "-nostdin", "-y", "-ss", str(start), "-t", str(length), "-i", str(source), "-vn"]
    # Mixed by hand: the usual way to one channel is 3 dB louder in some formats.
    clean = "aformat=sample_fmts=fltp:channel_layouts=stereo,pan=mono|c0=0.5*c0+0.5*c1,highpass=f=70"
    measured = run(*cut, "-af", f"{clean},ebur128", "-f", "null", "-").rpartition("Summary:")[2]
    gain = LOUDNESS - float(re.search(r"I:\s+(-?[\d.]+) LUFS", measured)[1])
    limit = f"alimiter=limit={PEAK}:level=false:attack=5:release=80"
    fades = f"afade=t=in:d=0.05,afade=t=out:st={length - 1.2:.2f}:d=1.2"
    partial = output.with_name(f"part-{output.name}")
    run(*cut, "-af", f"{clean},volume={gain:.2f}dB,{limit},{fades}", "-ar", "44100", "-map_metadata", "-1",
        "-fflags", "+bitexact", "-flags:a", "+bitexact", *codec, str(partial))
    partial.replace(output)


def main():
    text = (ADHAN / "manifest.json").read_bytes()
    BUILD.mkdir(exist_ok=True)
    # The same manifest and the same script give the same files, so they are made once.
    stamp, wanted = BUILD / "stamp", hashlib.sha256(text + Path(__file__).read_bytes()).hexdigest()
    voices = json.loads(text)["voices"]
    outputs = [BUILD / folder / f"adhan_{voice['id']}.{kind}" for voice in voices
               for folder, kind in (("android/raw", "m4a"), ("iphone", "caf"))]
    if stamp.exists() and stamp.read_text() == wanted and all(path.exists() for path in outputs):
        print("adhan: ready")
        return
    if not shutil.which("ffmpeg"):
        sys.exit("build_adhan: ffmpeg is missing. Install it: brew install ffmpeg, or apt-get install ffmpeg")
    for folder in ("android", "iphone"):  # A voice that left the manifest must leave the apps too.
        shutil.rmtree(BUILD / folder, ignore_errors=True)
    (BUILD / "android" / "raw").mkdir(parents=True)
    (BUILD / "iphone").mkdir()
    for voice, whole, opening in zip(voices, outputs[::2], outputs[1::2]):
        source, start = original(voice), voice["start"]
        prepare(source, start, voice["end"] - start, whole, ["-c:a", "aac", "-b:a", "80k"])
        prepare(source, start, min(voice["short"] - start, LIMIT), opening, ["-c:a", "adpcm_ima_qt"])
    stamp.write_text(wanted)
    print(f"adhan: {len(voices)} voices ready")


if __name__ == "__main__":
    main()
