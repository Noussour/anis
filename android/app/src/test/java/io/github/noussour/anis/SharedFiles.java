package io.github.noussour.anis;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.json.JSONArray;
import org.json.JSONException;

/** Files of the repository's shared folder, read in place. */
public final class SharedFiles {
    private static final Path ROOT = Path.of(System.getProperty("anis.shared"));

    private SharedFiles() {}

    public static String text(String path) throws IOException {
        return new String(Files.readAllBytes(ROOT.resolve(path)), StandardCharsets.UTF_8);
    }

    public static int[] integers(JSONArray array) throws JSONException {
        int[] values = new int[array.length()];
        for (int i = 0; i < values.length; i++) {
            values[i] = array.getInt(i);
        }
        return values;
    }
}
