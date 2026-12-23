"""Reference search normalisation. Used on both the stored text and the query.

Search never touches the displayed text. Alef and hamza are dropped because the mushaf spelling
often omits an alef that people type.
"""
import unicodedata

_MAP = str.maketrans({"\u0649": "\u064a", "\u06d2": "\u064a", "\u0626": "\u064a", "\u0624": "\u0648", "\u0629": "\u0647"})
_DROP = set("\u0621\u0622\u0623\u0625\u0627\u0671\u0640")


def normalize(text):
    kept = []
    for character in text.translate(_MAP):
        if character in _DROP:
            continue
        if "\u0621" <= character <= "\u064a":
            kept.append(character)
        elif unicodedata.category(character) == "Zs":
            kept.append(" ")
    return " ".join("".join(kept).split())
