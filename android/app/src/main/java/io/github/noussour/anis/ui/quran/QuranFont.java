package io.github.noussour.anis.ui.quran;

import android.content.Context;
import android.graphics.Typeface;

/** The font made for the Warsh text by the same source. The text is never shown without it. */
public final class QuranFont {
    private static Typeface font;

    private QuranFont() {}

    /**
     * Throws when the file is missing or broken, so a screen shows an explanation, not the text.
     */
    public static synchronized Typeface get(Context context) {
        if (font == null) {
            font = Typeface.createFromAsset(context.getAssets(), "warsh.ttf");
        }
        return font;
    }
}
