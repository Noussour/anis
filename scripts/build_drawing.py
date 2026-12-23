#!/usr/bin/env python3
"""Write shared/fixtures/drawing.json: how every verse must be drawn with the font of the Complex.

The font expects the signs in the order of the source, each on its own. Text engines sort them first, as Unicode asks,
and merge a letter with its hamza or its madda. Some signs then land on another letter, and a ya loses its dots. Here
HarfBuzz runs with both turned off: this is the reference. The apps cannot turn them off, so they add an invisible mark
(see `drawable` below) and must get the same glyphs.

Needs HarfBuzz (`brew install harfbuzz`) and `make quran`. The result holds numbers only, no Quran text.
"""
import ctypes
import ctypes.util
import hashlib
import json
import re
import sqlite3
from pathlib import Path

SHARED = Path(__file__).resolve().parent.parent / "shared"
FONT, QURAN = SHARED / "build" / "warsh.ttf", SHARED / "build" / "quran.db"
MARK = "\u061c"
# The same rule as Verse.java and QuranDatabase.swift.
SORTED = re.compile(
    "(?<=[\u06df\u06ea\u06ec\u06d6\u0653])(?=[\u064e-\u0650\u0652\u0670])"
    "|(?<=[\u064a\u0652\u0653\u0670])(?=\u0654)|(?<=[\u0627\u0670])(?=\u0653)|(?<=[\u064f\u0650])(?=[\u06e7\u06e8])"
)
INVISIBLE = 1  # The glyph of a space and of an invisible character.
RIGHT_TO_LEFT = 5

library = ctypes.util.find_library("harfbuzz") or "/opt/homebrew/lib/libharfbuzz.dylib"
hb = ctypes.CDLL(library)
pointer = ctypes.c_void_p
for name in ("blob_create_from_file", "face_create", "font_create", "buffer_create", "unicode_funcs_get_default",
             "unicode_funcs_create", "buffer_get_glyph_infos", "buffer_get_glyph_positions"):
    getattr(hb, f"hb_{name}").restype = pointer


class Row(ctypes.Structure):
    """hb_glyph_info_t and hb_glyph_position_t both hold five 32-bit numbers."""
    _fields_ = [("values", ctypes.c_int32 * 5)]


@ctypes.CFUNCTYPE(ctypes.c_int, pointer, ctypes.c_uint32, pointer)
def never_sorted(_functions, _character, _data):
    return 0


@ctypes.CFUNCTYPE(ctypes.c_int, pointer, ctypes.c_uint32, ctypes.c_uint32, pointer, pointer)
def never_merged(_functions, _first, _second, _merged, _data):
    return 0


@ctypes.CFUNCTYPE(ctypes.c_int, pointer, ctypes.c_uint32, pointer, pointer, pointer)
def never_split(_functions, _merged, _first, _second, _data):
    return 0


def shaper():
    font = hb.hb_font_create(pointer(hb.hb_face_create(pointer(hb.hb_blob_create_from_file(str(FONT).encode())), 0)))
    as_written = hb.hb_unicode_funcs_create(pointer(hb.hb_unicode_funcs_get_default()))
    hb.hb_unicode_funcs_set_combining_class_func(pointer(as_written), never_sorted, None, None)
    hb.hb_unicode_funcs_set_compose_func(pointer(as_written), never_merged, None, None)
    hb.hb_unicode_funcs_set_decompose_func(pointer(as_written), never_split, None, None)

    def shape(text, as_a_phone):
        """Every visible glyph with its position."""
        buffer = pointer(hb.hb_buffer_create())
        if not as_a_phone:
            hb.hb_buffer_set_unicode_funcs(buffer, pointer(as_written))
        hb.hb_buffer_add_utf32(buffer, text.encode("utf-32-le"), len(text), 0, len(text))
        hb.hb_buffer_guess_segment_properties(buffer)
        hb.hb_buffer_set_direction(buffer, RIGHT_TO_LEFT)
        hb.hb_shape(pointer(font), buffer, None, 0)
        count = ctypes.c_uint()
        rows = [
            ctypes.cast(read(buffer, ctypes.byref(count)), ctypes.POINTER(Row))
            for read in (hb.hb_buffer_get_glyph_infos, hb.hb_buffer_get_glyph_positions)
        ]
        glyphs, x = [], 0
        for i in range(count.value):
            glyph, (advance, _, right, up, _) = rows[0][i].values[0], rows[1][i].values
            if glyph != INVISIBLE:
                glyphs.append((glyph, x + right, up))
            x += advance
        hb.hb_buffer_destroy(buffer)
        return sorted(glyphs)

    return shape


def main():
    verses = [row[0] for row in sqlite3.connect(QURAN).execute("SELECT text FROM verse ORDER BY id")]
    shape = shaper()
    drawable, glyphs, wrong_before = [], [], 0
    for number, text in enumerate(verses, start=1):
        wanted = shape(text, as_a_phone=False)
        drawable.append(SORTED.sub(MARK, text))
        if shape(drawable[-1], as_a_phone=True) != wanted:
            raise SystemExit(f"build_drawing: verse {number} would not be drawn as the font expects")
        wrong_before += shape(text, as_a_phone=True) != wanted
        glyphs.append(" ".join(str(glyph) for glyph in sorted(glyph for glyph, _, _ in wanted)))
    digest = lambda lines: hashlib.sha256("\n".join(lines).encode()).hexdigest()  # noqa: E731
    result = {
        "marks": sum(map(len, drawable)) - sum(map(len, verses)),
        "textSha256": digest(drawable),
        "glyphsSha256": digest(glyphs),
    }
    (SHARED / "fixtures" / "drawing.json").write_text(json.dumps(result, indent=2) + "\n")
    print(f"drawing: {len(verses)} verses drawn as the font expects. Without the marks, {wrong_before} would be wrong")


if __name__ == "__main__":
    main()
