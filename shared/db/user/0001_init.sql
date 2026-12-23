-- User database, version 1.
-- Runner rules: one statement ends with a semicolon at the end of a line, no triggers,
-- comments only on their own line. Both apps split the file this way.
CREATE TABLE user (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  display_name TEXT NOT NULL CHECK (length(trim(display_name)) BETWEEN 1 AND 60),
  email TEXT NOT NULL COLLATE NOCASE UNIQUE CHECK (email LIKE '%_@_%._%'),
  password_hash BLOB NOT NULL,
  password_salt BLOB NOT NULL,
  password_iterations INTEGER NOT NULL CHECK (password_iterations >= 600000),
  city TEXT,
  school TEXT NOT NULL DEFAULT 'MALIKI' CHECK (school IN ('MALIKI', 'HANAFI', 'SHAFII', 'HANBALI')),
  created_at TEXT NOT NULL DEFAULT (datetime('now'))
);
-- At most one open session per phone.
CREATE TABLE session (
  id INTEGER PRIMARY KEY CHECK (id = 1),
  user_id INTEGER NOT NULL REFERENCES user (id) ON DELETE CASCADE,
  opened_at TEXT NOT NULL DEFAULT (datetime('now'))
);
-- RESTRICT: a leader cannot delete their account before handing over or deleting the group.
CREATE TABLE khatma_group (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  name TEXT NOT NULL CHECK (length(trim(name)) BETWEEN 1 AND 60),
  leader_id INTEGER NOT NULL REFERENCES user (id) ON DELETE RESTRICT,
  created_at TEXT NOT NULL DEFAULT (datetime('now'))
);
-- Members other than the leader.
CREATE TABLE membership (
  group_id INTEGER NOT NULL REFERENCES khatma_group (id) ON DELETE CASCADE,
  user_id INTEGER NOT NULL REFERENCES user (id) ON DELETE CASCADE,
  joined_at TEXT NOT NULL DEFAULT (datetime('now')),
  PRIMARY KEY (group_id, user_id)
);
CREATE VIEW group_role AS
  SELECT id AS group_id, leader_id AS user_id, 'LEADER' AS role FROM khatma_group
  UNION ALL
  SELECT m.group_id, m.user_id, 'MEMBER' FROM membership m
  JOIN khatma_group g ON g.id = m.group_id AND g.leader_id <> m.user_id;
-- Exactly one of owner_id (alone) and group_id (group) is set.
-- Verses are boundaries: 0 means nothing read, 6214 means the last Warsh verse is read.
CREATE TABLE khatma (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  owner_id INTEGER REFERENCES user (id) ON DELETE CASCADE,
  group_id INTEGER REFERENCES khatma_group (id) ON DELETE CASCADE,
  name TEXT NOT NULL CHECK (length(trim(name)) BETWEEN 1 AND 60),
  riwaya TEXT NOT NULL DEFAULT 'warsh' CHECK (riwaya IN ('warsh')),
  start_date TEXT NOT NULL CHECK (date(start_date) IS NOT NULL AND date(start_date) = start_date),
  nights INTEGER NOT NULL CHECK (nights BETWEEN 1 AND 30),
  rakaat INTEGER NOT NULL CHECK (rakaat BETWEEN 2 AND 40 AND rakaat % 2 = 0),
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
-- What one person really recited on one night. This, not the calendar, drives replanning.
CREATE TABLE night_log (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  khatma_id INTEGER NOT NULL REFERENCES khatma (id) ON DELETE CASCADE,
  user_id INTEGER NOT NULL REFERENCES user (id) ON DELETE CASCADE,
  night INTEGER NOT NULL CHECK (night BETWEEN 1 AND 30),
  start_verse INTEGER NOT NULL CHECK (start_verse >= 0),
  end_verse INTEGER NOT NULL,
  minutes INTEGER CHECK (minutes IS NULL OR minutes >= 0),
  logged_at TEXT NOT NULL DEFAULT (datetime('now')),
  UNIQUE (khatma_id, user_id, night),
  CHECK (end_verse >= start_verse AND end_verse <= 6214)
);
-- The count is an estimate until the person confirms it.
CREATE TABLE rakaa_log (
  night_log_id INTEGER NOT NULL REFERENCES night_log (id) ON DELETE CASCADE,
  rakaa INTEGER NOT NULL CHECK (rakaa >= 1),
  end_verse INTEGER NOT NULL,
  confirmed INTEGER NOT NULL DEFAULT 0 CHECK (confirmed IN (0, 1)),
  PRIMARY KEY (night_log_id, rakaa)
);
