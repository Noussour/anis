package io.github.noussour.anis.ui.prayer;

import android.content.ContentProvider;
import android.content.ContentUris;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;
import java.util.TreeMap;

/** The sounds that the phone keeps, in a folder of this computer. */
public final class FakeMedia extends ContentProvider {
    final TreeMap<Long, ContentValues> sounds = new TreeMap<>();
    private long last;

    File file(Uri sound) {
        return new File(getContext().getCacheDir(), "sound" + ContentUris.parseId(sound));
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        sounds.put(++last, new ContentValues(values));
        return ContentUris.withAppendedId(uri, last);
    }

    @Override
    public int update(Uri uri, ContentValues values, String where, String[] with) {
        sounds.get(ContentUris.parseId(uri)).putAll(values);
        return 1;
    }

    @Override
    public int delete(Uri uri, String where, String[] with) {
        file(uri).delete();
        return sounds.remove(ContentUris.parseId(uri)) == null ? 0 : 1;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        return ParcelFileDescriptor.open(file(uri), ParcelFileDescriptor.parseMode(mode));
    }

    @Override
    public Cursor query(Uri uri, String[] columns, String where, String[] with, String order) {
        MatrixCursor cursor = new MatrixCursor(new String[] {OpenableColumns.DISPLAY_NAME});
        cursor.addRow(
                new Object[] {
                    sounds.get(ContentUris.parseId(uri)).get(OpenableColumns.DISPLAY_NAME)
                });
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        return "audio/mpeg";
    }
}
