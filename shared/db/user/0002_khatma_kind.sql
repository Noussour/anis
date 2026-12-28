-- User database, version 2: a khatma of any length, at any time of the year.
-- SQLite cannot change a CHECK, so the three tables are written again. The rows wait in copies, and the tables
-- are dropped children first: with foreign keys on, dropping a parent would delete its children.
CREATE TABLE old_khatma AS SELECT * FROM khatma;
CREATE TABLE old_night_log AS SELECT * FROM night_log;
CREATE TABLE old_rakaa_log AS SELECT * FROM rakaa_log;
CREATE TABLE old_sequence AS SELECT name, seq FROM sqlite_sequence WHERE name IN ('khatma', 'night_log');
DROP TABLE rakaa_log;
DROP TABLE night_log;
DROP TABLE khatma;
-- TARAWIH is recited in prayer, a month at most. DAILY is read on ordinary days and has no rak'at, which is 1 here.
-- In the names of the columns a "night" is one part of the plan, also for a day.
CREATE TABLE khatma (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  owner_id INTEGER REFERENCES user (id) ON DELETE CASCADE,
  group_id INTEGER REFERENCES khatma_group (id) ON DELETE CASCADE,
  name TEXT NOT NULL CHECK (length(trim(name)) BETWEEN 1 AND 60),
  kind TEXT NOT NULL CHECK (kind IN ('TARAWIH', 'DAILY')),
  riwaya TEXT NOT NULL DEFAULT 'warsh' CHECK (riwaya IN ('warsh')),
  start_date TEXT NOT NULL CHECK (date(start_date) IS NOT NULL AND date(start_date) = start_date),
  nights INTEGER NOT NULL CHECK (nights BETWEEN 1 AND CASE kind WHEN 'DAILY' THEN 366 ELSE 30 END),
  rakaat INTEGER NOT NULL
    CHECK (CASE kind WHEN 'DAILY' THEN rakaat = 1 ELSE rakaat BETWEEN 2 AND 40 AND rakaat % 2 = 0 END),
  start_verse INTEGER NOT NULL DEFAULT 0 CHECK (start_verse >= 0),
  target_verse INTEGER NOT NULL DEFAULT 6214 CHECK (target_verse <= 6214),
  status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'PAUSED', 'FINISHED')),
  note TEXT,
  created_at TEXT NOT NULL DEFAULT (datetime('now')),
  updated_at TEXT NOT NULL DEFAULT (datetime('now')),
  CHECK ((owner_id IS NULL) <> (group_id IS NULL)),
  CHECK (target_verse > start_verse)
);
CREATE INDEX khatma_owner ON khatma (owner_id);
CREATE INDEX khatma_group_id ON khatma (group_id);
-- The last night of tarawih is the 30th. A CHECK cannot read the khatma, so the repositories hold that limit.
CREATE TABLE night_log (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  khatma_id INTEGER NOT NULL REFERENCES khatma (id) ON DELETE CASCADE,
  user_id INTEGER NOT NULL REFERENCES user (id) ON DELETE CASCADE,
  night INTEGER NOT NULL CHECK (night BETWEEN 1 AND 999),
  start_verse INTEGER NOT NULL CHECK (start_verse >= 0),
  end_verse INTEGER NOT NULL,
  minutes INTEGER CHECK (minutes IS NULL OR minutes >= 0),
  logged_at TEXT NOT NULL DEFAULT (datetime('now')),
  UNIQUE (khatma_id, user_id, night),
  CHECK (end_verse >= start_verse AND end_verse <= 6214)
);
CREATE TABLE rakaa_log (
  night_log_id INTEGER NOT NULL REFERENCES night_log (id) ON DELETE CASCADE,
  rakaa INTEGER NOT NULL CHECK (rakaa >= 1),
  end_verse INTEGER NOT NULL,
  confirmed INTEGER NOT NULL DEFAULT 0 CHECK (confirmed IN (0, 1)),
  PRIMARY KEY (night_log_id, rakaa)
);
INSERT INTO khatma (id, owner_id, group_id, name, kind, riwaya, start_date, nights, rakaat, start_verse,
    target_verse, status, note, created_at, updated_at)
  SELECT id, owner_id, group_id, name, 'TARAWIH', riwaya, start_date, nights, rakaat, start_verse,
    target_verse, status, note, created_at, updated_at FROM old_khatma;
INSERT INTO night_log (id, khatma_id, user_id, night, start_verse, end_verse, minutes, logged_at)
  SELECT id, khatma_id, user_id, night, start_verse, end_verse, minutes, logged_at FROM old_night_log;
INSERT INTO rakaa_log (night_log_id, rakaa, end_verse, confirmed)
  SELECT night_log_id, rakaa, end_verse, confirmed FROM old_rakaa_log;
-- The number of a deleted khatma is never given again: a prayer waiting for a confirmation may still name it.
DELETE FROM sqlite_sequence WHERE name IN ('khatma', 'night_log');
INSERT INTO sqlite_sequence (name, seq) SELECT name, seq FROM old_sequence;
DROP TABLE old_khatma;
DROP TABLE old_night_log;
DROP TABLE old_rakaa_log;
DROP TABLE old_sequence;
