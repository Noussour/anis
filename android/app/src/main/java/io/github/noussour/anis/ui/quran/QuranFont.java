package io.github.noussour.anis.ui.quran;

import android.content.Context;
import android.graphics.Typeface;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.TextPaint;
import android.text.style.MetricAffectingSpan;
import android.util.TypedValue;
import androidx.annotation.NonNull;
import io.github.noussour.anis.data.Verse;
import java.util.regex.Matcher;

/**
 * The fonts made for the Quran by the source of the text, which is never shown without them. The
 * font of the Warsh print draws the text, and the font of the Qaloon print draws the words with a
 * fa, a qaf or a last nun, to give them the usual dots. See docs/religious-content.md.
 */
public final class QuranFont {
    private static Typeface warsh;
    private static Typeface qaloon;

    private QuranFont() {}

    /**
     * Loads both fonts. Throws when a file is missing or broken, so a screen shows an explanation,
     * not the text.
     */
    public static synchronized Typeface get(Context context) {
        if (warsh == null) {
            qaloon = Typeface.createFromAsset(context.getAssets(), "qaloon.ttf");
            warsh = Typeface.createFromAsset(context.getAssets(), "warsh.ttf");
        }
        return warsh;
    }

    /** The text of {@link Verse#drawable()}, ready to draw with the font of {@link #get}. */
    public static Spannable write(CharSequence drawable) {
        SpannableString text = new SpannableString(drawable);
        for (Matcher word = Verse.usualDots(drawable); word.find(); ) {
            text.setSpan(
                    new UsualDots(), word.start(), word.end(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return text;
    }

    /** Draws a word with the font of the Qaloon print. */
    static final class UsualDots extends MetricAffectingSpan {
        @Override
        public void updateMeasureState(@NonNull TextPaint paint) {
            paint.setTypeface(qaloon);
        }

        @Override
        public void updateDrawState(@NonNull TextPaint paint) {
            paint.setTypeface(qaloon);
        }
    }

    /** A size in sp, of the phone alone: the size of the words of the app does not change it. */
    public static float pixels(Context context, float size) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP,
                size,
                context.getApplicationContext().getResources().getDisplayMetrics());
    }
}
