package io.github.noussour.anis.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import io.github.noussour.anis.domain.Group;
import io.github.noussour.anis.domain.Member;
import io.github.noussour.anis.domain.Role;
import java.util.ArrayList;
import java.util.List;

/**
 * Groups and their people. Every change checks the role of {@code userId} here, because a hidden
 * button is not a permission.
 */
public final class GroupRepository {
    public enum Addition {
        ADDED,
        ALREADY_MEMBER,
        UNKNOWN_EMAIL
    }

    private static final String TABLE = "khatma_group";
    private static final String MEMBERSHIP = "membership";
    private static final String SELECT =
            "SELECT g.id, g.name, r.role, 1 + (SELECT COUNT(*) FROM membership m"
                    + " WHERE m.group_id = g.id) AS people"
                    + " FROM khatma_group g JOIN group_role r ON r.group_id = g.id"
                    + " WHERE r.user_id = ?";

    private final UserDatabase database;

    public GroupRepository(UserDatabase database) {
        this.database = database;
    }

    public List<Group> all(long userId) {
        return read(SELECT + " ORDER BY g.name COLLATE NOCASE", Sql.arguments(userId));
    }

    /** Returns null when the group does not exist or this person is not in it. */
    public Group find(long userId, long groupId) {
        List<Group> found = read(SELECT + " AND g.id = ?", Sql.arguments(userId, groupId));
        return found.isEmpty() ? null : found.get(0);
    }

    /** The leader first, then the members by name. */
    public List<Member> people(long userId, long groupId) {
        requireRole(database.getReadableDatabase(), userId, groupId);
        String sql =
                "SELECT u.id, u.display_name, r.role FROM group_role r JOIN user u ON u.id = r.user_id"
                        + " WHERE r.group_id = ? ORDER BY r.role, u.display_name COLLATE NOCASE";
        List<Member> people = new ArrayList<>();
        try (Cursor c = database.getReadableDatabase().rawQuery(sql, Sql.arguments(groupId))) {
            while (c.moveToNext()) {
                people.add(new Member(c.getLong(0), c.getString(1), Role.valueOf(c.getString(2))));
            }
        }
        return people;
    }

    public long create(long userId, String name) {
        ContentValues values = new ContentValues();
        values.put("name", name.trim());
        values.put("leader_id", userId);
        return database.getWritableDatabase().insertOrThrow(TABLE, null, values);
    }

    public void rename(long userId, long groupId, String name) {
        SQLiteDatabase db = database.getWritableDatabase();
        requireLeader(db, userId, groupId);
        ContentValues values = new ContentValues();
        values.put("name", name.trim());
        db.update(TABLE, values, "id = ?", Sql.arguments(groupId));
    }

    /** Also deletes the khatmas of the group. */
    public void delete(long userId, long groupId) {
        SQLiteDatabase db = database.getWritableDatabase();
        requireLeader(db, userId, groupId);
        db.delete(TABLE, "id = ?", Sql.arguments(groupId));
    }

    /** Adds an account of this phone. */
    public Addition add(long userId, long groupId, String email) {
        SQLiteDatabase db = database.getWritableDatabase();
        requireLeader(db, userId, groupId);
        long newcomer;
        try (Cursor c =
                db.rawQuery("SELECT id FROM user WHERE email = ?", new String[] {email.trim()})) {
            if (!c.moveToFirst()) {
                return Addition.UNKNOWN_EMAIL;
            }
            newcomer = c.getLong(0);
        }
        if (role(db, newcomer, groupId) != null) {
            return Addition.ALREADY_MEMBER;
        }
        db.beginTransaction();
        try {
            insertMember(db, groupId, newcomer);
            updateKhatmas(db, groupId);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return Addition.ADDED;
    }

    /** The leader removes a member, or a member leaves. The leader hands over before leaving. */
    public void remove(long userId, long groupId, long memberId) {
        SQLiteDatabase db = database.getWritableDatabase();
        db.beginTransaction();
        try {
            if (userId != memberId) {
                requireLeader(db, userId, groupId);
            }
            db.delete(MEMBERSHIP, "group_id = ? AND user_id = ?", Sql.arguments(groupId, memberId));
            updateKhatmas(db, groupId);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** The former leader becomes a member. */
    public void handOver(long userId, long groupId, long memberId) {
        SQLiteDatabase db = database.getWritableDatabase();
        db.beginTransaction();
        try {
            requireLeader(db, userId, groupId);
            if (role(db, memberId, groupId) != Role.MEMBER) {
                throw new IllegalArgumentException("the new leader is not a member");
            }
            ContentValues values = new ContentValues();
            values.put("leader_id", memberId);
            db.update(TABLE, values, "id = ?", Sql.arguments(groupId));
            db.delete(MEMBERSHIP, "group_id = ? AND user_id = ?", Sql.arguments(groupId, memberId));
            insertMember(db, groupId, userId);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** A khatma is finished when everyone is, so it depends on who is in the group. */
    private static void updateKhatmas(SQLiteDatabase db, long groupId) {
        try (Cursor c =
                db.rawQuery("SELECT id FROM khatma WHERE group_id = ?", Sql.arguments(groupId))) {
            while (c.moveToNext()) {
                KhatmaRepository.updateFinished(db, c.getLong(0));
            }
        }
    }

    static Role role(SQLiteDatabase db, long userId, long groupId) {
        String sql = "SELECT role FROM group_role WHERE group_id = ? AND user_id = ?";
        try (Cursor c = db.rawQuery(sql, Sql.arguments(groupId, userId))) {
            return c.moveToFirst() ? Role.valueOf(c.getString(0)) : null;
        }
    }

    static void requireLeader(SQLiteDatabase db, long userId, long groupId) {
        if (role(db, userId, groupId) != Role.LEADER) {
            throw new SecurityException("only the leader may change the group");
        }
    }

    private static void requireRole(SQLiteDatabase db, long userId, long groupId) {
        if (role(db, userId, groupId) == null) {
            throw new SecurityException("not in the group");
        }
    }

    private static void insertMember(SQLiteDatabase db, long groupId, long userId) {
        ContentValues values = new ContentValues();
        values.put("group_id", groupId);
        values.put("user_id", userId);
        db.insertOrThrow(MEMBERSHIP, null, values);
    }

    private List<Group> read(String sql, String[] arguments) {
        List<Group> groups = new ArrayList<>();
        try (Cursor c = database.getReadableDatabase().rawQuery(sql, arguments)) {
            while (c.moveToNext()) {
                groups.add(
                        new Group(
                                c.getLong(c.getColumnIndexOrThrow("id")),
                                c.getString(c.getColumnIndexOrThrow("name")),
                                Role.valueOf(c.getString(c.getColumnIndexOrThrow("role"))),
                                c.getInt(c.getColumnIndexOrThrow("people"))));
            }
        }
        return groups;
    }
}
