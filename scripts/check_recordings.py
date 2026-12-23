#!/usr/bin/env python3
"""Fail when git holds, or is about to commit, a sound or a video. A voice is private: docs/privacy-security.md.

Reads the index, so it sees a file as soon as `git add` took it, even with `--force`. It looks at the extension and at
the first bytes, because a recording may have been renamed. It does not open archives.
"""
import subprocess
import sys

EXTENSIONS = (".3gp", ".aac", ".aif", ".aifc", ".aiff", ".amr", ".au", ".caf", ".flac", ".m4a", ".m4b", ".mka", ".mkv",
              ".mov", ".mp3", ".mp4", ".oga", ".ogg", ".opus", ".pcm", ".qta", ".wav", ".wave", ".weba", ".webm",
              ".wma")


def is_recording(name, head):
    return (name.lower().endswith(EXTENSIONS)
            or head.startswith((b"ID3", b"fLaC", b"OggS", b"caff", b"#!AMR", b"\x1aE\xdf\xa3"))
            or head[:4] in (b"RIFF", b"RF64") and head[8:12] == b"WAVE"
            or head[:4] == b"FORM" and head[8:12] in (b"AIFF", b"AIFC")
            or head[4:8] == b"ftyp")


def git(*arguments, data=None):
    return subprocess.run(["git", *arguments], input=data, stdout=subprocess.PIPE, check=True).stdout


def recordings():
    files = []
    for entry in git("ls-files", "--stage", "--full-name", "-z", ":/").split(b"\0")[:-1]:
        details, name = entry.split(b"\t", 1)
        mode, blob, _ = details.split()
        if mode in (b"100644", b"100755"):
            files.append((blob, name.decode(errors="replace")))
    contents, at, found = git("cat-file", "--batch", data=b"\n".join(blob for blob, _ in files) + b"\n"), 0, []
    for _, name in files:
        end = contents.index(b"\n", at)
        size = int(contents[at:end].split()[2])
        if is_recording(name, contents[end + 1:end + 13]):
            found.append(name)
        at = end + 1 + size + 1
    return found


if __name__ == "__main__":
    if names := recordings():
        print("A recording must never be in git. Take it out with `git rm --cached`:", *names, sep="\n  ", file=sys.stderr)
        sys.exit(1)
