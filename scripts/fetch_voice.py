#!/usr/bin/env python3
"""Download the pinned speech model and library to shared/build and verify them. Any mismatch stops the build."""
import hashlib
import json
import subprocess
import sys
from pathlib import Path

SHARED = Path(__file__).resolve().parent.parent / "shared"
BUILD = SHARED / "build"


def main():
    BUILD.mkdir(exist_ok=True)
    for entry in json.loads((SHARED / "voice" / "manifest.json").read_text(encoding="utf-8"))["files"]:
        path = BUILD / entry["name"]
        if not path.exists():
            print(f"downloading {entry['name']}")
            partial = path.with_suffix(path.suffix + ".part")
            # A large file can be cut, so each new try goes on from where the last one stopped.
            command = ["curl", "--fail", "--silent", "--show-error", "--location", "--continue-at", "-", "--retry", "5",
                       "--retry-all-errors", "--output", str(partial), entry["url"]]
            if subprocess.run(command).returncode:
                sys.exit(f"fetch_voice: could not download {entry['url']}")
            partial.replace(path)
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        if digest != entry["sha256"]:
            sys.exit(f"fetch_voice: {path} has SHA-256 {digest}, expected {entry['sha256']}. Delete it and try again.")
    print("voice: verified")


if __name__ == "__main__":
    main()
