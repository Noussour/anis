package io.github.noussour.anis.data;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import io.github.noussour.anis.domain.Recall;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What each person knows by heart, on this phone only. A guest, {@link Settings#GUEST}, has a list
 * too.
 */
public final class RecallRepository {
    private final UserDatabase database;

    public RecallRepository(UserDatabase database) {
        this.database = database;
    }

    /** By number of surah. */
    public Map<Integer, Recall> all(long userId) {
        return all(database.getReadableDatabase(), userId);
    }

    /**
     * The person marks a surah as known by heart, or not. What the prayers said about it is
     * forgotten.
     */
    public void set(long userId, int surah, boolean known) {
        SQLiteDatabase db = database.getWritableDatabase();
        if (known) {
            save(db, userId, surah, new Recall(Recall.KNOWN, 0));
        } else {
            db.execSQL(
                    "DELETE FROM recall WHERE user_id IS ? AND surah = ?",
                    new Object[] {owner(userId), surah});
        }
    }

    /**
     * After a prayer. {@code byHeart} holds the answers of the person. A surah without one only
     * counts as recited now.
     */
    public void rate(
            long userId, List<Integer> surahs, Map<Integer, Boolean> byHeart, Instant instant) {
        long now = instant.getEpochSecond();
        SQLiteDatabase db = database.getWritableDatabase();
        db.beginTransaction();
        try {
            Map<Integer, Recall> memory = all(db, userId);
            for (int surah : surahs) {
                Recall old = memory.getOrDefault(surah, new Recall(0, 0));
                Boolean answer = byHeart.get(surah);
                save(
                        db,
                        userId,
                        surah,
                        answer == null ? new Recall(old.step(), now) : old.rated(answer, now));
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private static Map<Integer, Recall> all(SQLiteDatabase db, long userId) {
        // A query only takes texts, and an expression does not turn them into numbers.
        String sql =
                "SELECT surah, step, recited_at FROM recall"
                        + " WHERE ifnull(user_id, 0) = CAST(? AS INTEGER)";
        Map<Integer, Recall> all = new HashMap<>();
        try (Cursor c = db.rawQuery(sql, Sql.arguments(userId))) {
            while (c.moveToNext()) {
                all.put(c.getInt(0), new Recall(c.getInt(1), c.getLong(2)));
            }
        }
        return all;
    }

    private static void save(SQLiteDatabase db, long userId, int surah, Recall recall) {
        db.execSQL(
                "INSERT OR REPLACE INTO recall (user_id, surah, step, recited_at)"
                        + " VALUES (?, ?, ?, ?)",
                new Object[] {owner(userId), surah, recall.step(), recall.last()});
    }

    /** The database has no row for a guest. */
    private static Long owner(long userId) {
        return userId == Settings.GUEST ? null : userId;
    }
}
