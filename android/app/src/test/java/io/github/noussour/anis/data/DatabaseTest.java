package io.github.noussour.anis.data;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.SharedFiles;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class DatabaseTest {
    private final Context context = ApplicationProvider.getApplicationContext();

    @Test
    public void createsTheUserDatabaseFromTheSharedFiles() {
        try (UserDatabase users = new UserDatabase(context)) {
            SQLiteDatabase db = users.getWritableDatabase();
            assertEquals(3, db.getVersion());
            try (Cursor c = db.rawQuery("SELECT * FROM group_role", null)) {
                assertEquals(0, c.getCount());
            }
            // Foreign keys are on: this user does not exist.
            assertThrows(
                    SQLiteConstraintException.class,
                    () -> db.execSQL("INSERT INTO session (id, user_id) VALUES (1, 99)"));
        }
    }

    /** A person who already uses the app loses nothing, and their khatmas are tarawih. */
    @Test
    public void anUpgradeKeepsEveryRow() throws Exception {
        File file = context.getDatabasePath("user.db");
        file.getParentFile().mkdirs();
        String before;
        try (SQLiteDatabase old = SQLiteDatabase.openOrCreateDatabase(file, null)) {
            UserDatabase.run(context, old, "user/0001_init.sql");
            for (String statement : SharedFiles.text("fixtures/user-version-1.sql").split(";\n")) {
                old.execSQL(statement);
            }
            old.setVersion(1);
            before = rows(old);
        }
        try (UserDatabase users = new UserDatabase(context)) {
            SQLiteDatabase db = users.getWritableDatabase();
            assertEquals(before, rows(db));
            assertEquals("TARAWIH/", text(db, "SELECT DISTINCT kind FROM khatma"));
            assertEquals("", text(db, "PRAGMA foreign_key_check"));
            db.execSQL(
                    "INSERT INTO khatma (owner_id, name, kind, start_date, nights, rakaat)"
                            + " VALUES (1, 'New', 'DAILY', '2027-05-01', 365, 1)");
            assertEquals("4/", text(db, "SELECT MAX(id) FROM khatma"));
        }
    }

    private static String rows(SQLiteDatabase db) {
        return text(
                        db,
                        "SELECT id, owner_id, group_id, name, riwaya, start_date, nights, rakaat,"
                                + " start_verse, target_verse, status, note, created_at, updated_at"
                                + " FROM khatma ORDER BY id")
                + text(db, "SELECT * FROM night_log ORDER BY id")
                + text(db, "SELECT * FROM rakaa_log ORDER BY night_log_id, rakaa")
                + text(db, "SELECT * FROM membership")
                + text(db, "SELECT id, name, leader_id FROM khatma_group");
    }

    private static String text(SQLiteDatabase db, String query) {
        StringBuilder text = new StringBuilder();
        try (Cursor c = db.rawQuery(query, null)) {
            while (c.moveToNext()) {
                for (int i = 0; i < c.getColumnCount(); i++) {
                    text.append(c.getString(i)).append(i + 1 < c.getColumnCount() ? "|" : "/");
                }
            }
        }
        return text.toString();
    }

    @Test
    public void opensTheVerifiedQuran() throws Exception {
        QuranDatabase quran = new QuranDatabase(context);
        assertEquals(6214, quran.mushaf().last());
        assertEquals(604, quran.verse(6214).pageLast());
        assertNull(quran.verse(6215));
    }

    /** The text kept in memory is the one of the file, byte for byte, and in its order. */
    @Test
    public void keepsTheTextOfTheFile() throws Exception {
        QuranDatabase quran = new QuranDatabase(context);
        List<Verse> verses = quran.between(0, 6214);
        assertEquals(6214, verses.size());
        try (SQLiteDatabase db =
                        SQLiteDatabase.openDatabase(
                                copy().getPath(), null, SQLiteDatabase.OPEN_READONLY);
                Cursor c =
                        db.rawQuery(
                                "SELECT CAST(v.text AS BLOB), v.id, v.number, s.number, s.name_ar,"
                                        + " s.name_latin, v.page_first, v.page_last FROM verse v"
                                        + " JOIN surah s ON s.number = v.surah ORDER BY v.id",
                                null)) {
            for (Verse verse : verses) {
                c.moveToNext();
                assertArrayEquals(c.getBlob(0), verse.text().getBytes(StandardCharsets.UTF_8));
                assertEquals(c.getInt(1), verse.id());
                assertEquals(c.getInt(2), verse.number());
                assertEquals(c.getInt(3), verse.surah());
                assertEquals(c.getString(4), verse.surahNameArabic());
                assertEquals(c.getString(5), verse.surahNameLatin());
                assertEquals(c.getInt(6), verse.pageFirst());
                assertEquals(c.getInt(7), verse.pageLast());
                assertEquals(verse, quran.verse(verse.id()));
            }
        }
    }

    @Test
    public void givesTheVersesBetweenTwoBoundaries() throws Exception {
        QuranDatabase quran = new QuranDatabase(context);
        assertEquals(11, quran.between(10, 20).get(0).id());
        assertEquals(10, quran.between(10, 20).size());
        assertEquals(List.of(), quran.between(20, 20));
        assertEquals(List.of(), quran.between(6214, 6300));
        assertEquals(1, quran.between(6213, 6300).size());
        assertNull(quran.verse(0));
    }

    @Test
    public void refusesAChangedText() throws Exception {
        new QuranDatabase(context).mushaf(); // Makes the copy.
        try (SQLiteDatabase db =
                SQLiteDatabase.openDatabase(
                        copy().getPath(), null, SQLiteDatabase.OPEN_READWRITE)) {
            db.execSQL("UPDATE verse SET text = text || ' ' WHERE id = 1");
        }
        assertThrows(
                QuranDatabase.TextMismatchException.class,
                () -> new QuranDatabase(context).mushaf());
    }

    private File copy() {
        return context.getDatabasePath("x")
                .getParentFile()
                .listFiles((dir, name) -> name.startsWith("quran-") && name.endsWith(".db"))[0];
    }
}
