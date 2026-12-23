package io.github.noussour.anis.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.PasswordHasher;
import io.github.noussour.anis.domain.School;
import java.util.ArrayList;
import java.util.List;

/** Accounts of this phone and the open session. Hashes passwords: call it in the background. */
public final class AccountRepository {
    /** Another account already uses this email. */
    public static final class EmailTakenException extends Exception {
        EmailTakenException(Throwable cause) {
            super(cause);
        }
    }

    public enum Deletion {
        DELETED,
        WRONG_PASSWORD,
        /** The person leads a group that has other members. Nothing was deleted. */
        LEADS_A_GROUP
    }

    private static final String TABLE = "user";
    private static final String SESSION = "session";

    private final UserDatabase database;

    public AccountRepository(UserDatabase database) {
        this.database = database;
    }

    /** Creates the account and opens its session. */
    public long signUp(String name, String email, char[] password, String city, School school)
            throws EmailTakenException {
        ContentValues values = profile(name, email, city, school);
        putPassword(values, password);
        SQLiteDatabase db = database.getWritableDatabase();
        db.beginTransaction();
        try {
            long id = insert(db, values);
            openSession(db, id);
            db.setTransactionSuccessful();
            return id;
        } finally {
            db.endTransaction();
        }
    }

    /** Returns false for an unknown email and for a wrong password, after the same work. */
    public boolean logIn(String email, char[] password) {
        SQLiteDatabase db = database.getWritableDatabase();
        long id = 0;
        try (Cursor c =
                db.rawQuery("SELECT id FROM user WHERE email = ?", new String[] {email.trim()})) {
            if (c.moveToFirst()) {
                id = c.getLong(0);
            }
        }
        if (!passwordMatches(db, id, password)) {
            return false;
        }
        openSession(db, id);
        return true;
    }

    public void logOut() {
        database.getWritableDatabase().delete(SESSION, null, null);
    }

    /** Returns the logged in person, or null for a guest. */
    public Account current() {
        String sql =
                "SELECT u.id, u.display_name, u.email, u.city, u.school"
                        + " FROM session s JOIN user u ON u.id = s.user_id";
        try (Cursor c = database.getReadableDatabase().rawQuery(sql, null)) {
            if (!c.moveToFirst()) {
                return null;
            }
            return new Account(
                    c.getLong(c.getColumnIndexOrThrow("id")),
                    c.getString(c.getColumnIndexOrThrow("display_name")),
                    c.getString(c.getColumnIndexOrThrow("email")),
                    c.getString(c.getColumnIndexOrThrow("city")),
                    School.valueOf(c.getString(c.getColumnIndexOrThrow("school"))));
        }
    }

    public void update(Account account) throws EmailTakenException {
        ContentValues values =
                profile(account.name(), account.email(), account.city(), account.school());
        try {
            database.getWritableDatabase()
                    .update(TABLE, values, "id = ?", Sql.arguments(account.id()));
        } catch (SQLiteConstraintException e) {
            throw emailTaken(e);
        }
    }

    /** Returns false and changes nothing when the current password is wrong. */
    public boolean changePassword(long id, char[] current, char[] next) {
        SQLiteDatabase db = database.getWritableDatabase();
        if (!passwordMatches(db, id, current)) {
            return false;
        }
        ContentValues values = new ContentValues();
        putPassword(values, next);
        return db.update(TABLE, values, "id = ?", Sql.arguments(id)) == 1;
    }

    /** Deletes the account with its khatmas, logs, memberships and session. */
    public Deletion delete(long id, char[] password) {
        SQLiteDatabase db = database.getWritableDatabase();
        if (!passwordMatches(db, id, password)) {
            return Deletion.WRONG_PASSWORD;
        }
        db.beginTransaction();
        try {
            List<Long> groups = new ArrayList<>();
            try (Cursor c =
                    db.rawQuery(
                            "SELECT group_id FROM membership WHERE user_id = ?",
                            Sql.arguments(id))) {
                while (c.moveToNext()) {
                    groups.add(c.getLong(0));
                }
            }
            // Nobody else uses these groups, so they leave with their leader.
            db.delete(
                    "khatma_group",
                    "leader_id = ? AND id NOT IN (SELECT group_id FROM membership)",
                    Sql.arguments(id));
            db.delete(TABLE, "id = ?", Sql.arguments(id));
            for (long group : groups) {
                GroupRepository.updateKhatmas(db, group);
            }
            db.setTransactionSuccessful();
            return Deletion.DELETED;
        } catch (SQLiteConstraintException e) {
            return Deletion.LEADS_A_GROUP; // ON DELETE RESTRICT.
        } finally {
            db.endTransaction();
        }
    }

    private static ContentValues profile(String name, String email, String city, School school) {
        ContentValues values = new ContentValues();
        values.put("display_name", name.trim());
        values.put("email", email.trim());
        values.put("city", city);
        values.put("school", school.name());
        return values;
    }

    private static long insert(SQLiteDatabase db, ContentValues values) throws EmailTakenException {
        try {
            return db.insertOrThrow(TABLE, null, values);
        } catch (SQLiteConstraintException e) {
            throw emailTaken(e);
        }
    }

    /** Only the email can break a rule that the forms did not check. Anything else is a bug. */
    private static EmailTakenException emailTaken(SQLiteConstraintException e) {
        if (e.getMessage() == null || !e.getMessage().contains("user.email")) {
            throw e;
        }
        return new EmailTakenException(e);
    }

    private static void openSession(SQLiteDatabase db, long userId) {
        ContentValues values = new ContentValues();
        values.put("id", 1);
        values.put("user_id", userId);
        db.insertWithOnConflict(SESSION, null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    private static void putPassword(ContentValues values, char[] password) {
        byte[] salt = PasswordHasher.newSalt();
        values.put("password_salt", salt);
        values.put("password_hash", PasswordHasher.hash(password, salt, PasswordHasher.ITERATIONS));
        values.put("password_iterations", PasswordHasher.ITERATIONS);
    }

    private static boolean passwordMatches(SQLiteDatabase db, long id, char[] password) {
        String sql =
                "SELECT password_salt, password_iterations, password_hash FROM user WHERE id = ?";
        try (Cursor c = db.rawQuery(sql, Sql.arguments(id))) {
            if (!c.moveToFirst()) {
                // Takes as long as a real check, so the time does not reveal that nobody has this
                // email.
                PasswordHasher.hash(password, PasswordHasher.newSalt(), PasswordHasher.ITERATIONS);
                return false;
            }
            return PasswordHasher.matches(password, c.getBlob(0), c.getInt(1), c.getBlob(2));
        }
    }
}
