-- User database, version 3: how well a person knows a surah, to propose the ones of the next prayer.
-- user_id is NULL for a guest. The unique index also covers the guest, which a PRIMARY KEY would not.
CREATE TABLE recall (
  user_id INTEGER REFERENCES user (id) ON DELETE CASCADE,
  surah INTEGER NOT NULL CHECK (surah BETWEEN 2 AND 114),
  step INTEGER NOT NULL CHECK (step BETWEEN 0 AND 6),
  recited_at INTEGER NOT NULL DEFAULT 0 CHECK (recited_at >= 0)
);
CREATE UNIQUE INDEX recall_once ON recall (ifnull(user_id, 0), surah);
