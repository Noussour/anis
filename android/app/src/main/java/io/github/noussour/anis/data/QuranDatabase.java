package io.github.noussour.anis.data;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import io.github.noussour.anis.domain.Mushaf;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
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

    public QuranDatabase(Context context) {
        this.context = context.getApplicationContext();
    }

    public Mushaf mushaf() throws IOException {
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
        String sql =
                "SELECT v.id, s.name_ar, s.name_latin, v.number, v.text, v.page_last"
                        + " FROM verse v JOIN surah s ON s.number = v.surah WHERE v.id = ?";
        try (Cursor c = open().rawQuery(sql, new String[] {String.valueOf(id)})) {
            if (!c.moveToFirst()) {
                return null;
            }
            return new Verse(
                    c.getInt(0),
                    c.getString(1),
                    c.getString(2),
                    c.getInt(3),
                    c.getString(4),
                    c.getInt(5));
        }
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
