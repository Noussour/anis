package io.github.noussour.anis.data;

import android.os.Build;
import java.util.regex.Pattern;

/** One verse of the Warsh text, exactly as the source gives it. */
public record Verse(
        int id,
        int surah,
        String surahNameArabic,
        String surahNameLatin,
        int number,
        String text,
        int pageFirst,
        int pageLast) {

    /**
     * Between two signs that a text engine would sort or merge. The same rule as in
     * scripts/build_drawing.py and in the iPhone app.
     */
    private static final Pattern SORTED =
            Pattern.compile(
                    "(?<=[\\u06DF\\u06EA\\u06EC\\u06D6\\u0653])(?=[\\u064E-\\u0650\\u0652\\u0670])"
                            + "|(?<=[\\u064A\\u0652\\u0653\\u0670])(?=\\u0654)"
                            + "|(?<=[\\u0627\\u0670])(?=\\u0653)"
                            + "|(?<=[\\u064F\\u0650])(?=[\\u06E7\\u06E8])");

    /**
     * Android 8.0 would take U+061C from another font, and recent versions cut a word at U+200F.
     * Either would separate the signs again.
     */
    private static final String MARK =
            Build.VERSION.SDK_INT == Build.VERSION_CODES.O ? "\u200F" : "\u061C";

    /**
     * The text to give to a text engine. The font expects the signs in the order of the source, but
     * engines sort them and merge some with their letter. A sign then lands on another letter, or a
     * letter loses its dots. An invisible mark between the two keeps them as written. See
     * docs/religious-content.md.
     */
    public String drawable() {
        return SORTED.matcher(text).replaceAll(MARK);
    }
}
