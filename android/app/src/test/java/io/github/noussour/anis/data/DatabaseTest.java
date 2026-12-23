package io.github.noussour.anis.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class DatabaseTest {
    private final Context context = ApplicationProvider.getApplicationContext();

    @Test
    public void createsTheUserDatabaseFromTheSharedFiles() {
        try (UserDatabase users = new UserDatabase(context)) {
            SQLiteDatabase db = users.getWritableDatabase();
            assertEquals(1, db.getVersion());
            try (Cursor c = db.rawQuery("SELECT * FROM group_role", null)) {
                assertEquals(0, c.getCount());
            }
            // Foreign keys are on: this user does not exist.
            assertThrows(
                    SQLiteConstraintException.class,
                    () -> db.execSQL("INSERT INTO session (id, user_id) VALUES (1, 99)"));
        }
    }

    @Test
    public void opensTheVerifiedQuran() throws Exception {
        QuranDatabase quran = new QuranDatabase(context);
        assertEquals(6214, quran.mushaf().last());
        assertEquals(604, quran.verse(6214).pageLast());
        assertNull(quran.verse(6215));
    }

    /** The marks of seven words need help to be drawn. The text of the database stays as it is. */
    @Test
    public void joinsTheMarksOfSevenVersesOnly() throws Exception {
        QuranDatabase quran = new QuranDatabase(context);
        int joined = 0;
        for (Verse verse : quran.between(0, 6214)) {
            assertEquals(verse.text(), verse.drawable().replace("\u034F", ""));
            joined += verse.drawable().equals(verse.text()) ? 0 : 1;
        }
        assertEquals(7, joined);
    }

    @Test
    public void refusesAChangedText() throws Exception {
        new QuranDatabase(context).mushaf(); // Makes the copy.
        File copy =
                context.getDatabasePath("x")
                        .getParentFile()
                        .listFiles(
                                (dir, name) -> name.startsWith("quran-") && name.endsWith(".db"))[
                        0];
        try (SQLiteDatabase db =
                SQLiteDatabase.openDatabase(copy.getPath(), null, SQLiteDatabase.OPEN_READWRITE)) {
            db.execSQL("UPDATE verse SET text = text || ' ' WHERE id = 1");
        }
        assertThrows(
                QuranDatabase.TextMismatchException.class,
                () -> new QuranDatabase(context).mushaf());
    }
}
