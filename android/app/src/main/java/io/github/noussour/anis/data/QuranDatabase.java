package io.github.noussour.anis.data;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import io.github.noussour.anis.domain.Mushaf;
import io.github.noussour.anis.domain.SearchText;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The read-only Quran database made by scripts/build_quran.py. It is copied out of the APK, and it
 * opens only when its text has the digest recorded in the manifest.
 */
public final class QuranDatabase {
    /** The stored text is not the reference text. Never show it. */
    public static final class TextMismatchException extends IOException {
        TextMismatchException(String message) {
            super(message);
        }
    }

    private final Context context;
    private SQLiteDatabase database;
    private Mushaf mushaf;
    private MushafIndex index;

    public QuranDatabase(Context context) {
        this.context = context.getApplicationContext();
    }

    /** Read once, then kept: every plan needs it. */
    public synchronized Mushaf mushaf() throws IOException {
        if (mushaf == null) {
            mushaf = readMushaf();
        }
        return mushaf;
    }

    private Mushaf readMushaf() throws IOException {
        SQLiteDatabase db = open();
        int[] ends = integers(db, "SELECT letters_until FROM verse ORDER BY id");
        int[] lettersUntil = new int[ends.length + 1];
        System.arraycopy(ends, 0, lettersUntil, 1, ends.length);
        return new Mushaf(
                lettersUntil,
                integers(db, "SELECT first_verse_id + verse_count - 1 FROM surah"),
                integers(db, "SELECT id - 1 FROM verse WHERE opens_division = 1 AND id > 1"));
    }

    /** Returns null when no verse has this id. */
    public Verse verse(int id) throws IOException {
        List<Verse> found = verses("v.id = ?", Sql.arguments(id));
        return found.isEmpty() ? null : found.get(0);
    }

    /** The verses after boundary {@code start} up to boundary {@code end}. */
    public List<Verse> between(int start, int end) throws IOException {
        return verses("v.id > ? AND v.id <= ?", Sql.arguments(start, end));
    }

    /** Read once, then kept: every list names verses. */
    public synchronized MushafIndex index() throws IOException {
        if (index == null) {
            SQLiteDatabase db = open();
            index =
                    new MushafIndex(
                            surahs(),
                            integers(db, "SELECT page_first FROM verse ORDER BY id"),
                            integers(db, "SELECT page_last FROM verse ORDER BY id"));
        }
        return index;
    }

    private List<Surah> surahs() throws IOException {
        List<Surah> surahs = new ArrayList<>();
        String sql =
                "SELECT s.number, s.name_ar, s.name_latin, s.verse_count, s.first_verse_id, v.page_first"
                        + " FROM surah s JOIN verse v ON v.id = s.first_verse_id ORDER BY s.number";
        try (Cursor c = open().rawQuery(sql, null)) {
            while (c.moveToNext()) {
                surahs.add(
                        new Surah(
                                c.getInt(0),
                                c.getString(1),
                                c.getString(2),
                                c.getInt(3),
                                c.getInt(4),
                                c.getInt(5)));
            }
        }
        return surahs;
    }

    /** The first verse that starts on this page, or the verse that fills it. */
    public int firstVerseOfPage(int page) throws IOException {
        String sql = "SELECT MIN(id) FROM verse WHERE page_last >= ?";
        try (Cursor c = open().rawQuery(sql, Sql.arguments(page))) {
            c.moveToFirst();
            return c.getInt(0);
        }
    }

    /**
     * Verses that contain the words, in the order of the mushaf. Marks and hamza are ignored.
     * Returns nothing when the query has no Arabic letter.
     */
    public List<Verse> search(String query, int limit) throws IOException {
        String words = SearchText.normalize(query);
        if (words.isEmpty()) {
            return List.of();
        }
        return verses(
                "v.search_text LIKE ? ESCAPE '\\'", Sql.arguments(Sql.contains(words)), limit);
    }

    private List<Verse> verses(String where, String[] arguments) throws IOException {
        return verses(where, arguments, Integer.MAX_VALUE);
    }

    private List<Verse> verses(String where, String[] arguments, int limit) throws IOException {
        String sql =
                "SELECT v.id, v.surah, s.name_ar, s.name_latin, v.number, v.text, v.page_first,"
                        + " v.page_last FROM verse v JOIN surah s ON s.number = v.surah WHERE "
                        + where
                        + " ORDER BY v.id LIMIT "
                        + limit;
        List<Verse> verses = new ArrayList<>();
        try (Cursor c = open().rawQuery(sql, arguments)) {
            while (c.moveToNext()) {
                verses.add(
                        new Verse(
                                c.getInt(0),
                                c.getInt(1),
                                c.getString(2),
                                c.getString(3),
                                c.getInt(4),
                                c.getString(5),
                                c.getInt(6),
                                c.getInt(7)));
            }
        }
        return verses;
    }

    private synchronized SQLiteDatabase open() throws IOException {
        if (database == null) {
            String expected = expectedDigest();
            // The digest is in the name, so a new text in an update never meets an old copy.
            File file = context.getDatabasePath("quran-" + expected.substring(0, 12) + ".db");
            if (!file.exists()) {
                copyFromApk(file);
            }
            SQLiteDatabase opened =
                    SQLiteDatabase.openDatabase(file.getPath(), null, SQLiteDatabase.OPEN_READONLY);
            String actual = textDigest(opened);
            if (!actual.equals(expected)) {
                opened.close();
                SQLiteDatabase.deleteDatabase(file);
                throw new TextMismatchException(
                        "text digest is " + actual + ", expected " + expected);
            }
            database = opened;
        }
        return database;
    }

    private void copyFromApk(File target) throws IOException {
        Files.createDirectories(target.getParentFile().toPath());
        File partial = new File(target.getPath() + ".part");
        try (InputStream in = context.getAssets().open("quran.db")) {
            Files.copy(in, partial.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        Files.move(partial.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE);
    }

    private String expectedDigest() throws IOException {
        try {
            return new JSONObject(Assets.text(context, "manifest.json")).getString("textSha256");
        } catch (JSONException e) {
            throw new IOException("manifest.json is not valid", e);
        }
    }

    private static String textDigest(SQLiteDatabase db) {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        try (Cursor c = db.rawQuery("SELECT text FROM verse ORDER BY id", null)) {
            while (c.moveToNext()) {
                if (!c.isFirst()) {
                    digest.update((byte) '\n');
                }
                digest.update(c.getString(0).getBytes(StandardCharsets.UTF_8));
            }
        }
        StringBuilder hex = new StringBuilder();
        for (byte b : digest.digest()) {
            hex.append(Character.forDigit((b >> 4) & 0xF, 16))
                    .append(Character.forDigit(b & 0xF, 16));
        }
        return hex.toString();
    }

    private static int[] integers(SQLiteDatabase db, String sql) {
        try (Cursor c = db.rawQuery(sql, null)) {
            int[] values = new int[c.getCount()];
            while (c.moveToNext()) {
                values[c.getPosition()] = c.getInt(0);
            }
            return values;
        }
    }
}
