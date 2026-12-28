#!/usr/bin/env python3
"""Download the pinned Warsh source, verify it, and build shared/build/{quran.db,warsh.ttf,qaloon.ttf}.

Usage: build_quran.py [--offline]
The Quran text is copied byte for byte. Any mismatch stops the build.
"""
import hashlib
import json
import sqlite3
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SHARED = ROOT / "shared"
SOURCES = SHARED / "quran" / "sources"
BUILD = SHARED / "build"
sys.path.insert(0, str(SHARED / "reference"))
from search import normalize  # noqa: E402

DIVISION, SAJDA = "\u06de", "\u06e9"
LETTERS = {chr(c) for c in range(0x0621, 0x063B)} | {chr(c) for c in range(0x0641, 0x064B)} | {"\u06d2"}


def fail(message):
    sys.exit(f"build_quran: {message}")


def fetch(manifest, offline):
    SOURCES.mkdir(parents=True, exist_ok=True)
    for entry in manifest["files"]:
        path = SOURCES / entry["name"]
        if not path.exists():
            if offline:
                fail(f"{path} is missing. Run `make quran` with a network connection.")
            print(f"downloading {entry['name']}")
            partial = path.with_suffix(path.suffix + ".part")
            command = ["curl", "--fail", "--silent", "--show-error", "--location", "--max-time", "120"]
            if subprocess.run([*command, "--output", str(partial), entry["url"]]).returncode:
                fail(f"could not download {entry['url']}")
            partial.replace(path)
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        if digest != entry["sha256"]:
            fail(f"{entry['name']} has SHA-256 {digest}, expected {entry['sha256']}. Do not use this file.")


def build(manifest):
    rows = json.loads((SOURCES / "warshData_v10.json").read_text(encoding="utf-8-sig"))
    BUILD.mkdir(exist_ok=True)
    target, temporary = BUILD / "quran.db", BUILD / "quran.db.tmp"
    temporary.unlink(missing_ok=True)
    db = sqlite3.connect(temporary)
    db.executescript((SHARED / "db" / "quran" / "schema.sql").read_text(encoding="utf-8"))

    surahs, total = {}, 0
    for index, row in enumerate(rows, start=1):
        if row["id"] != index:
            fail(f"row {index} has id {row['id']}")
        number, text = row["sura_no"], row["aya_text"]
        surah = surahs.setdefault(number, [row["sura_name_ar"].strip(), row["sura_name_en"].strip(), 0, index])
        surah[2] += 1
        if row["aya_no"] != surah[2]:
            fail(f"surah {number}: verse {row['aya_no']} found where {surah[2]} was expected")
        pages = [int(page) for page in str(row["page"]).split("-")]
        letters = sum(character in LETTERS for character in text)
        total += letters
        db.execute(
            "INSERT INTO verse VALUES (?,?,?,?,?,?,?,?,?,?,?)",
            (index, number, row["aya_no"], text, normalize(text), pages[0], pages[-1], letters, total,
             int(text.lstrip().startswith(DIVISION)), int(SAJDA in text)),
        )
    db.executemany("INSERT INTO surah VALUES (?,?,?,?,?)", [(n, *values) for n, values in surahs.items()])
    db.executemany("INSERT INTO meta VALUES (?,?)", [
        ("riwaya", manifest["riwaya"]), ("origin", manifest["origin"]), ("commit", manifest["commit"]),
        ("source_sha256", manifest["files"][0]["sha256"]), ("schema", "1"),
    ])
    db.commit()
    check(db, rows, manifest["expected"], manifest["textSha256"])
    db.execute("VACUUM")
    db.close()
    temporary.replace(target)
    for font in ("warsh", "qaloon"):
        (BUILD / f"{font}.ttf").write_bytes((SOURCES / f"{font}.10.ttf").read_bytes())

    # Numbers only, no Quran text: lets the planner tests run without the source files.
    db = sqlite3.connect(target)
    index = {
        "riwaya": manifest["riwaya"],
        "lettersUntil": [0] + [r[0] for r in db.execute("SELECT letters_until FROM verse ORDER BY id")],
        "surahEnds": [r[0] for r in db.execute("SELECT first_verse_id + verse_count - 1 FROM surah ORDER BY number")],
        "divisionEnds": [r[0] - 1 for r in db.execute("SELECT id FROM verse WHERE opens_division = 1 AND id > 1 ORDER BY id")],
    }
    db.close()
    path = SHARED / "spec" / "warsh-index.json"
    content = json.dumps(index, separators=(",", ":")) + "\n"
    if not path.exists() or path.read_text() != content:
        path.write_text(content)
    print(f"built {target.relative_to(ROOT)}: {len(rows)} verses, {len(surahs)} surahs")


def check(db, rows, expected, text_sha256):
    one = lambda sql: db.execute(sql).fetchone()[0]  # noqa: E731
    counts = {
        "surahs": one("SELECT count(*) FROM surah"),
        "verses": one("SELECT count(*) FROM verse"),
        "pages": one("SELECT max(page_last) FROM verse"),
        "sajdaSigns": one("SELECT sum(has_sajda_sign) FROM verse"),
        "divisionSigns": sum(row["aya_text"].count(DIVISION) for row in rows),
    }
    if counts != expected:
        fail(f"counts {counts} differ from {expected}")
    stored = [r[0].encode() for r in db.execute("SELECT text FROM verse ORDER BY id")]
    if stored != [row["aya_text"].encode() for row in rows]:
        fail("stored text differs from the source")
    # The apps compute the same digest on the phone and refuse to show the text when it differs.
    digest = hashlib.sha256(b"\n".join(stored)).hexdigest()
    if digest != text_sha256:
        fail(f"text digest is {digest}, expected {text_sha256}")


def is_current():
    inputs = [Path(__file__), SHARED / "quran" / "manifest.json", SHARED / "db" / "quran" / "schema.sql",
              SHARED / "reference" / "search.py"]
    outputs = [BUILD / "quran.db", BUILD / "warsh.ttf", BUILD / "qaloon.ttf", SHARED / "spec" / "warsh-index.json"]
    return all(path.exists() for path in outputs) and max(p.stat().st_mtime for p in inputs) < outputs[0].stat().st_mtime


if __name__ == "__main__":
    if is_current():
        print("quran: up to date")
        sys.exit()
    data = json.loads((SHARED / "quran" / "manifest.json").read_text())
    fetch(data, "--offline" in sys.argv)
    build(data)
