package io.github.noussour.anis.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import io.github.noussour.anis.domain.DateSearch;
import io.github.noussour.anis.domain.Khatma;
import io.github.noussour.anis.domain.KhatmaDraft;
import io.github.noussour.anis.domain.KhatmaFilter;
import io.github.noussour.anis.domain.KhatmaForm;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.NightForm;
import io.github.noussour.anis.domain.NightLog;
import io.github.noussour.anis.domain.Progress;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Khatmas and the nights recited. A person sees their own khatmas and those of their groups. Only
 * the owner or the leader of the group changes them; everyone logs their own nights.
 */
public final class KhatmaRepository {
    private static final String TABLE = "khatma";
    private static final String NIGHT_LOG = "night_log";

    // ?1 is the person. The question marks added after it count from 2.
    private static final String SELECT =
            "SELECT k.*, g.name AS group_name,"
                    + " (k.owner_id IS NOT NULL OR g.leader_id = ?1) AS editable,"
                    + " COALESCE((SELECT MAX(l.end_verse) FROM night_log l"
                    + "   WHERE l.khatma_id = k.id AND l.user_id = ?1), k.start_verse) AS position"
                    + " FROM khatma k LEFT JOIN khatma_group g ON g.id = k.group_id"
                    + " WHERE (k.owner_id = ?1 OR k.group_id IN"
                    + "   (SELECT r.group_id FROM group_role r WHERE r.user_id = ?1))";

    private final UserDatabase database;

    public KhatmaRepository(UserDatabase database) {
        this.database = database;
    }

    public List<Khatma> list(long userId, KhatmaFilter filter) {
        StringBuilder sql = new StringBuilder(SELECT);
        List<Object> values = new ArrayList<>(List.of(userId));
        if (!filter.text().trim().isEmpty()) {
            String pattern = Sql.contains(filter.text().trim());
            String date = DateSearch.pattern(filter.text());
            sql.append(
                    " AND (k.name LIKE ? ESCAPE '\\' OR k.start_date LIKE ? ESCAPE '\\'"
                            + " OR g.name LIKE ? ESCAPE '\\' OR EXISTS (SELECT 1 FROM group_role r"
                            + " JOIN user u ON u.id = r.user_id WHERE r.group_id = k.group_id"
                            + " AND u.display_name LIKE ? ESCAPE '\\'))");
            values.addAll(List.of(pattern, date == null ? pattern : date, pattern, pattern));
        }
        if (filter.inGroup() != null) {
            sql.append(
                    filter.inGroup() ? " AND k.group_id IS NOT NULL" : " AND k.group_id IS NULL");
        }
        if (filter.status() != null) {
            sql.append(" AND k.status = ?");
            values.add(filter.status());
        }
        if (filter.from() != null) {
            sql.append(" AND k.start_date >= ?");
            values.add(filter.from());
        }
        if (filter.to() != null) {
            sql.append(" AND k.start_date <= ?");
            values.add(filter.to());
        }
        String column =
                switch (filter.sort()) {
                    case NAME -> "k.name COLLATE NOCASE";
                    case START_DATE -> "k.start_date";
                    case PROGRESS ->
                            "(position - k.start_verse) * 1.0 / (k.target_verse - k.start_verse)";
                };
        // The names of the columns are fixed above. Only values come from the person.
        sql.append(" ORDER BY ").append(column).append(filter.descending() ? " DESC" : " ASC");
        sql.append(", k.id DESC");
        return read(sql.toString(), Sql.arguments(values.toArray()));
    }

    /** Returns null when the khatma does not exist or is not visible to this person. */
    public Khatma find(long userId, long khatmaId) {
        List<Khatma> found = read(SELECT + " AND k.id = ?", Sql.arguments(userId, khatmaId));
        return found.isEmpty() ? null : found.get(0);
    }

    /** The active khatma this person worked on last, or null. */
    public Khatma current(long userId) {
        String sql =
                SELECT
                        + " AND k.status = 'ACTIVE' AND position < k.target_verse"
                        + " ORDER BY COALESCE((SELECT MAX(l.logged_at) FROM night_log l"
                        + "   WHERE l.khatma_id = k.id AND l.user_id = ?1), k.created_at) DESC,"
                        + " k.id DESC LIMIT 1";
        List<Khatma> found = read(sql, Sql.arguments(userId));
        return found.isEmpty() ? null : found.get(0);
    }

    public long create(long userId, KhatmaDraft draft) {
        SQLiteDatabase db = database.getWritableDatabase();
        ContentValues values = values(draft);
        if (draft.groupId() == 0) {
            values.put("owner_id", userId);
        } else {
            GroupRepository.requireLeader(db, userId, draft.groupId());
            values.put("group_id", draft.groupId());
        }
        return db.insertOrThrow(TABLE, null, values);
    }

    /**
     * Changes everything but the owner. Nights already recited stay as they are, and then the kind
     * and the start do too.
     */
    public void update(long userId, long khatmaId, KhatmaDraft draft) {
        ContentValues values = values(draft);
        SQLiteDatabase db = database.getWritableDatabase();
        db.beginTransaction();
        try {
            List<NightLog> logs = everyonesLogs(userId, khatmaId);
            Khatma old = find(userId, khatmaId);
            boolean isFixed = draft.start() != old.start() || draft.kind() != old.kind();
            if (!KhatmaForm.check(draft, false, logs, old.nights()).isEmpty()
                    || isFixed && !logs.isEmpty()) {
                throw new IllegalArgumentException("nights already recited do not fit");
            }
            db.update(TABLE, values, "id = ?", Sql.arguments(khatmaId));
            updateFinished(db, khatmaId);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void setPaused(long userId, long khatmaId, boolean paused) {
        requireEditable(userId, khatmaId);
        ContentValues values = new ContentValues();
        values.put("status", (paused ? Khatma.Status.PAUSED : Khatma.Status.ACTIVE).name());
        database.getWritableDatabase()
                .update(TABLE, values, "id = ? AND status <> 'FINISHED'", Sql.arguments(khatmaId));
    }

    /** Also deletes its nights. */
    public void delete(long userId, long khatmaId) {
        requireEditable(userId, khatmaId);
        database.getWritableDatabase().delete(TABLE, "id = ?", Sql.arguments(khatmaId));
    }

    /** The nights this person recited. */
    public List<NightLog> logs(long userId, long khatmaId) {
        return logs("khatma_id = ? AND user_id = ?", Sql.arguments(khatmaId, userId));
    }

    /** The nights of everyone, for the person who may change the khatma. */
    public List<NightLog> everyonesLogs(long userId, long khatmaId) {
        requireEditable(userId, khatmaId);
        return logs("khatma_id = ?", Sql.arguments(khatmaId));
    }

    private List<NightLog> logs(String where, String[] arguments) {
        List<NightLog> logs = new ArrayList<>();
        try (Cursor c =
                database.getReadableDatabase()
                        .query(
                                NIGHT_LOG,
                                new String[] {"night", "start_verse", "end_verse", "minutes"},
                                where,
                                arguments,
                                null,
                                null,
                                "night")) {
            while (c.moveToNext()) {
                Integer minutes = c.isNull(3) ? null : c.getInt(3);
                logs.add(new NightLog(c.getInt(0), c.getInt(1), c.getInt(2), minutes));
            }
        }
        return logs;
    }

    /**
     * Everyone of the group with their own progress, in the order of the names. It is no ranking.
     */
    public List<Progress> people(long userId, long khatmaId) {
        if (find(userId, khatmaId) == null) {
            throw new SecurityException("not a khatma of this person");
        }
        String sql =
                "SELECT u.display_name, (COALESCE((SELECT MAX(l.end_verse) FROM night_log l"
                        + "   WHERE l.khatma_id = k.id AND l.user_id = u.id), k.start_verse)"
                        + "   - k.start_verse) * 100 / (k.target_verse - k.start_verse)"
                        + " FROM khatma k JOIN group_role r ON r.group_id = k.group_id"
                        + " JOIN user u ON u.id = r.user_id WHERE k.id = ?"
                        + " ORDER BY u.display_name COLLATE NOCASE";
        List<Progress> people = new ArrayList<>();
        try (Cursor c = database.getReadableDatabase().rawQuery(sql, Sql.arguments(khatmaId))) {
            while (c.moveToNext()) {
                people.add(new Progress(c.getString(0), c.getInt(1)));
            }
        }
        return people;
    }

    /**
     * Saves the last verse of a night, and the end of each rak'a the person confirmed. A second
     * call for the same night replaces the first one. The next logged night then starts at this
     * verse.
     */
    public void logNight(
            long userId,
            long khatmaId,
            int night,
            int end,
            Integer minutes,
            List<Integer> rakaaEnds) {
        SQLiteDatabase db = database.getWritableDatabase();
        db.beginTransaction();
        try {
            Khatma khatma = find(userId, khatmaId);
            if (khatma == null) {
                throw new SecurityException("not a khatma of this person");
            }
            NightForm limits = NightForm.of(khatma, logs(userId, khatmaId), night);
            if (night < 1 || night > khatma.kind().lastNight() || limits.checkEnd(end) != null) {
                throw new IllegalArgumentException(
                        "night " + night + ", verse " + end + " is outside " + limits);
            }
            db.delete(
                    NIGHT_LOG,
                    "khatma_id = ? AND user_id = ? AND night = ?",
                    Sql.arguments(khatmaId, userId, night));
            ContentValues values = new ContentValues();
            values.put("khatma_id", khatmaId);
            values.put("user_id", userId);
            values.put("night", night);
            values.put("start_verse", limits.start());
            values.put("end_verse", end);
            values.put("minutes", minutes);
            long logId = db.insertOrThrow(NIGHT_LOG, null, values);
            for (int i = 0; i < rakaaEnds.size(); i++) {
                ContentValues rakaa = new ContentValues();
                rakaa.put("night_log_id", logId);
                rakaa.put("rakaa", i + 1);
                rakaa.put("end_verse", rakaaEnds.get(i));
                rakaa.put("confirmed", 1);
                db.insertOrThrow("rakaa_log", null, rakaa);
            }
            ContentValues nextStart = new ContentValues();
            nextStart.put("start_verse", end);
            db.update(
                    NIGHT_LOG,
                    nextStart,
                    "khatma_id = ? AND user_id = ? AND night = (SELECT MIN(night) FROM night_log"
                            + " WHERE khatma_id = ? AND user_id = ? AND night > ?)",
                    Sql.arguments(khatmaId, userId, khatmaId, userId, night));
            // A rak'a that now ends before its night starts belongs to the night before.
            db.delete(
                    "rakaa_log",
                    "night_log_id IN (SELECT id FROM night_log WHERE khatma_id = ? AND user_id = ?)"
                            + " AND end_verse <= (SELECT start_verse FROM night_log"
                            + " WHERE id = rakaa_log.night_log_id)",
                    Sql.arguments(khatmaId, userId));
            updateFinished(db, khatmaId);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** End of each rak'a confirmed on one night, empty when the night was logged by hand. */
    public List<Integer> rakaaEnds(long userId, long khatmaId, int night) {
        String sql =
                "SELECT r.end_verse FROM rakaa_log r JOIN night_log l ON l.id = r.night_log_id"
                        + " WHERE l.khatma_id = ? AND l.user_id = ? AND l.night = ? ORDER BY r.rakaa";
        List<Integer> ends = new ArrayList<>();
        try (Cursor c =
                database.getReadableDatabase()
                        .rawQuery(sql, Sql.arguments(khatmaId, userId, night))) {
            while (c.moveToNext()) {
                ends.add(c.getInt(0));
            }
        }
        return ends;
    }

    /** Forgets what this person logged for one night. The next logged night then starts earlier. */
    public void deleteNight(long userId, long khatmaId, int night) {
        SQLiteDatabase db = database.getWritableDatabase();
        db.beginTransaction();
        try {
            Khatma khatma = find(userId, khatmaId);
            if (khatma == null) {
                throw new SecurityException("not a khatma of this person");
            }
            db.delete(
                    NIGHT_LOG,
                    "khatma_id = ? AND user_id = ? AND night = ?",
                    Sql.arguments(khatmaId, userId, night));
            ContentValues nextStart = new ContentValues();
            nextStart.put(
                    "start_verse", NightForm.of(khatma, logs(userId, khatmaId), night).start());
            db.update(
                    NIGHT_LOG,
                    nextStart,
                    "khatma_id = ? AND user_id = ? AND night = (SELECT MIN(night) FROM night_log"
                            + " WHERE khatma_id = ? AND user_id = ? AND night > ?)",
                    Sql.arguments(khatmaId, userId, khatmaId, userId, night));
            updateFinished(db, khatmaId);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** A khatma is finished when everyone who recites it reached the last verse. */
    static void updateFinished(SQLiteDatabase db, long khatmaId) {
        String someoneIsLeft =
                "EXISTS (SELECT 1 FROM (SELECT owner_id AS person FROM khatma WHERE id = ?1"
                        + " UNION SELECT r.user_id FROM group_role r JOIN khatma k ON k.group_id = r.group_id"
                        + " WHERE k.id = ?1) WHERE person IS NOT NULL AND NOT EXISTS"
                        + " (SELECT 1 FROM night_log l WHERE l.khatma_id = ?1 AND l.user_id = person"
                        + " AND l.end_verse >= khatma.target_verse))";
        db.execSQL(
                "UPDATE khatma SET updated_at = datetime('now'), status = CASE"
                        + " WHEN NOT "
                        + someoneIsLeft
                        + " THEN 'FINISHED' WHEN status = 'FINISHED' THEN 'ACTIVE' ELSE status END"
                        + " WHERE id = ?1",
                new Object[] {khatmaId});
    }

    private void requireEditable(long userId, long khatmaId) {
        Khatma khatma = find(userId, khatmaId);
        if (khatma == null || !khatma.editable()) {
            throw new SecurityException("only the owner or the leader may change a khatma");
        }
    }

    private static ContentValues values(KhatmaDraft draft) {
        ContentValues values = new ContentValues();
        values.put("name", draft.name().trim());
        values.put("kind", draft.kind().name());
        values.put("start_date", draft.firstEvening().toString());
        values.put("nights", draft.nights());
        values.put("rakaat", draft.rakaat());
        values.put("start_verse", draft.start());
        values.put("target_verse", draft.target());
        values.put("note", draft.note().trim());
        return values;
    }

    private List<Khatma> read(String sql, String[] arguments) {
        List<Khatma> khatmas = new ArrayList<>();
        try (Cursor c = database.getReadableDatabase().rawQuery(sql, arguments)) {
            while (c.moveToNext()) {
                khatmas.add(
                        new Khatma(
                                c.getLong(c.getColumnIndexOrThrow("id")),
                                c.getString(c.getColumnIndexOrThrow("name")),
                                KhatmaKind.valueOf(c.getString(c.getColumnIndexOrThrow("kind"))),
                                c.getLong(c.getColumnIndexOrThrow("group_id")), // NULL reads as 0.
                                c.getString(c.getColumnIndexOrThrow("group_name")),
                                c.getInt(c.getColumnIndexOrThrow("editable")) == 1,
                                LocalDate.parse(c.getString(c.getColumnIndexOrThrow("start_date"))),
                                c.getInt(c.getColumnIndexOrThrow("nights")),
                                c.getInt(c.getColumnIndexOrThrow("rakaat")),
                                c.getInt(c.getColumnIndexOrThrow("start_verse")),
                                c.getInt(c.getColumnIndexOrThrow("target_verse")),
                                Khatma.Status.valueOf(
                                        c.getString(c.getColumnIndexOrThrow("status"))),
                                c.getString(c.getColumnIndexOrThrow("note")),
                                c.getInt(c.getColumnIndexOrThrow("position"))));
            }
        }
        return khatmas;
    }
}
