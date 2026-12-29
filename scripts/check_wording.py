#!/usr/bin/env python3
"""Fail when the two apps say the same thing with different words, in Arabic or in English.

shared/spec/wording.json says which Android string matches which iPhone string. Every string of both apps is in it,
so a new one cannot be forgotten.
"""
import json
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "android" / "app" / "src" / "main" / "res"
CATALOG = ROOT / "ios" / "Anis" / "Resources" / "Localizable.xcstrings"
WORDING = ROOT / "shared" / "spec" / "wording.json"
LANGUAGES = {"ar": "values", "en": "values-en"}
ANDROID_ONLY = {"fr": "values-fr"}  # Every text must be there. The iPhone has nothing to compare with yet.

ESCAPE = re.compile(r"\\(u[0-9a-fA-F]{4}|.)", re.S)
PLACE = re.compile(r"%%|%(?:(\d+)\$)?(?:l*[du]|[s@])")


def comparable(text):
    """The same text for both apps: %1$s, %@ and %lld become {1}."""
    count = 0

    def place(match):
        nonlocal count
        if match[0] == "%%":
            return "%"
        count += 1
        return f"{{{match[1] or count}}}"

    return PLACE.sub(place, text)


def android_text(element):
    """A resource as Android shows it: spaces joined, escapes resolved."""
    def character(match):
        code = match[1]
        return chr(int(code[1:], 16)) if len(code) == 5 else {"n": "\n", "t": "\t"}.get(code, code)

    text = " ".join("".join(element.itertext()).split())
    return comparable(ESCAPE.sub(character, text))


def android(folder):
    """Each key with its text, or with one text for each plural form."""
    strings = {}
    for path in sorted((RES / folder).glob("strings*.xml")):
        for element in ET.parse(path).getroot():
            if element.tag == "string":
                strings[element.get("name")] = android_text(element)
            elif element.tag == "plurals":
                strings[element.get("name")] = {item.get("quantity"): android_text(item) for item in element}
            else:
                sys.exit(f"{path.name}: check_wording.py cannot read <{element.tag}>")
    return strings


def iphone(language):
    """The same for the string catalog. A key ends before its first argument: `night.of`, not `night.of %lld %lld`."""
    strings = {}
    for key, entry in json.loads(CATALOG.read_text(encoding="utf-8"))["strings"].items():
        found = entry.get("localizations", {}).get(language)
        if found is None:
            continue
        name = key.split(" ")[0]
        if name in strings:
            sys.exit(f"two iPhone strings are named {name}")
        if "stringUnit" in found:
            strings[name] = comparable(found["stringUnit"]["value"])
        elif found.get("variations", {}).keys() == {"plural"}:
            forms = found["variations"]["plural"]
            strings[name] = {form: comparable(value["stringUnit"]["value"]) for form, value in forms.items()}
        else:
            sys.exit(f"{key}: check_wording.py cannot read this kind of variation")
    return strings


def main():
    wording = json.loads(WORDING.read_text(encoding="utf-8"))
    apps = {"Android": {language: android(folder) for language, folder in {**LANGUAGES, **ANDROID_ONLY}.items()},
            "iPhone": {language: iphone(language) for language in LANGUAGES}}
    pairs = [(*pair, None) for pair in wording["same"]]
    pairs += [(entry["android"], entry["iphone"], entry["reason"]) for entry in wording["different"]]
    problems = []

    for side, (app, languages) in enumerate(apps.items()):
        paired = {pair[side] for pair in pairs}
        alone = [key for group in wording[f"only{app}"] for key in group["keys"]]
        listed = paired | set(alone)
        for key in sorted(paired & set(alone)):
            problems.append(f"{app} {key} has a match and is also in only{app}")
        for language, strings in languages.items():
            problems += [f"{app} {key} is not in wording.json" for key in sorted(strings.keys() - listed)]
            problems += [f"{app} {key} has no text in {language}" for key in sorted(listed - strings.keys())]

    for reason in [entry["reason"] for entry in wording["different"]] + [
            group["reason"] for app in apps for group in wording[f"only{app}"]]:
        if not reason.strip():
            problems.append("a difference has no reason")

    compared = 0
    for first, second, reason in pairs:
        texts = {language: (apps["Android"][language].get(first), apps["iPhone"][language].get(second))
                 for language in LANGUAGES}
        if any(text is None for both in texts.values() for text in both):
            continue  # Already reported.
        compared += 1
        unequal = {language: both for language, both in texts.items() if both[0] != both[1]}
        if reason is None:
            problems += [f"{first} and {second} differ in {language}:\n    Android  {a}\n    iPhone   {b}"
                         for language, (a, b) in unequal.items()]
        elif not unequal:
            problems.append(f"{first} and {second} are now equal: move them to `same`")

    if problems:
        sys.exit("wording, see shared/spec/wording.json:\n  " + "\n  ".join(dict.fromkeys(problems)))
    print(f"wording: {compared} strings match in both apps")


if __name__ == "__main__":
    main()
