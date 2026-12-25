package io.github.noussour.anis.data;

import android.os.Build;
import java.util.regex.Matcher;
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

    private static final String LETTER = "\\u0621-\\u063A\\u0641-\\u064A\\u06D2";

    /**
     * A word with a fa, a qaf, or a nun as its last letter. A nun alone keeps the first font: in
     * the other one, its signs touch each other. The same rule as in scripts/build_drawing.py and
     * in the iPhone app.
     */
    private static final Pattern USUAL_DOTS =
            Pattern.compile(
                    "[^ \\u00A0]*(?:[\\u0641\\u0642][^ \\u00A0]*|["
                            + LETTER
                            + "][^ \\u00A0"
                            + LETTER
                            + "]*\\u0646[^ \\u00A0"
                            + LETTER
                            + "]*(?=[ \\u00A0]|$))");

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

    /**
     * Finds the words that the font of the Warsh print writes with the dots of the Maghreb. The
     * font of the Qaloon print has the same letters and signs with the usual dots, so it draws
     * them. See docs/religious-content.md.
     */
    public static Matcher usualDots(CharSequence drawable) {
        return USUAL_DOTS.matcher(drawable);
    }
}
