package io.github.noussour.anis.data;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import androidx.annotation.RequiresApi;
import io.github.noussour.anis.domain.OwnAdhan;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * The recordings that the person adds, copied among the notification sounds of the phone. The
 * system plays a notification, not the app, so it could not read a file that only Anis sees.
 */
public final class SoundFiles {
    private static final String FOLDER = Environment.DIRECTORY_NOTIFICATIONS + "/Anis";

    private SoundFiles() {}

    /**
     * Copies a file that the person chose.
     *
     * @throws IOException when it has no sound that the phone can play, or cannot be copied
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    public static OwnAdhan add(Context context, Uri file) throws IOException {
        if (!hasSound(context, file)) {
            throw new IOException("no sound in this file");
        }
        ContentResolver resolver = context.getContentResolver();
        String name = name(resolver, file);
        ContentValues values = new ContentValues();
        values.put(MediaStore.Audio.Media.DISPLAY_NAME, name);
        values.put(MediaStore.Audio.Media.MIME_TYPE, resolver.getType(file));
        values.put(MediaStore.Audio.Media.RELATIVE_PATH, FOLDER);
        values.put(MediaStore.Audio.Media.IS_NOTIFICATION, true);
        values.put(MediaStore.Audio.Media.IS_PENDING, true);
        Uri copy;
        try {
            copy =
                    resolver.insert(
                            MediaStore.Audio.Media.getContentUri(
                                    MediaStore.VOLUME_EXTERNAL_PRIMARY),
                            values);
        } catch (IllegalArgumentException e) { // Not a kind of file that the phone keeps as sound.
            throw new IOException(e);
        }
        if (copy == null) {
            throw new IOException("the phone refused the file");
        }
        try (InputStream in = resolver.openInputStream(file);
                OutputStream out = resolver.openOutputStream(copy)) {
            if (in == null || out == null) {
                throw new FileNotFoundException();
            }
            byte[] part = new byte[1 << 16];
            for (int read = in.read(part); read >= 0; read = in.read(part)) {
                out.write(part, 0, read);
            }
        } catch (IOException e) {
            resolver.delete(copy, null, null);
            throw e;
        }
        ContentValues ready = new ContentValues();
        ready.put(MediaStore.Audio.Media.IS_PENDING, false);
        resolver.update(copy, ready, null, null);
        int ending = name.lastIndexOf('.');
        return new OwnAdhan(ending > 0 ? name.substring(0, ending) : name, copy.toString());
    }

    /** Takes out a copy that {@link #add} made. The file that the person chose stays. */
    public static void remove(Context context, OwnAdhan own) {
        try {
            context.getContentResolver().delete(Uri.parse(own.address()), null, null);
        } catch (SecurityException e) {
            // The app was installed again meanwhile, so the copy is no longer its own.
        }
    }

    /** False when the person deleted the copy with another app. */
    public static boolean exists(Context context, OwnAdhan own) {
        try (AssetFileDescriptor file =
                context.getContentResolver()
                        .openAssetFileDescriptor(Uri.parse(own.address()), "r")) {
            return file != null;
        } catch (IOException | SecurityException e) {
            return false;
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private static boolean hasSound(Context context, Uri file) throws IOException {
        try (MediaMetadataRetriever reader = new MediaMetadataRetriever()) {
            reader.setDataSource(context, file);
            return reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) != null;
        } catch (RuntimeException e) { // What the system throws for a file that it cannot read.
            return false;
        }
    }

    private static String name(ContentResolver resolver, Uri file) {
        try (Cursor row =
                resolver.query(
                        file, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (row != null && row.moveToFirst() && !row.isNull(0)) {
                return row.getString(0);
            }
        }
        return "adhan";
    }
}
