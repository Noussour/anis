-- Read-only Quran database. Built by scripts/build_quran.py, never edited by hand.
-- Rows belong to one riwaya. Warsh and Hafs number verses differently, so ids must never cross.
CREATE TABLE meta (
  key TEXT PRIMARY KEY,
  value TEXT NOT NULL
);
CREATE TABLE surah (
  number INTEGER PRIMARY KEY CHECK (number BETWEEN 1 AND 114),
  name_ar TEXT NOT NULL,
  name_latin TEXT NOT NULL,
  verse_count INTEGER NOT NULL,
  first_verse_id INTEGER NOT NULL
);
CREATE TABLE verse (
  id INTEGER PRIMARY KEY,
  surah INTEGER NOT NULL REFERENCES surah (number),
  number INTEGER NOT NULL,
  text TEXT NOT NULL,
  search_text TEXT NOT NULL,
  page_first INTEGER NOT NULL,
  page_last INTEGER NOT NULL,
  letters INTEGER NOT NULL,
  letters_until INTEGER NOT NULL,
  opens_division INTEGER NOT NULL CHECK (opens_division IN (0, 1)),
  has_sajda_sign INTEGER NOT NULL CHECK (has_sajda_sign IN (0, 1)),
  UNIQUE (surah, number)
);
CREATE INDEX verse_page ON verse (page_first);
