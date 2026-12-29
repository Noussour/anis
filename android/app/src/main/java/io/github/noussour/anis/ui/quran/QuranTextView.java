package io.github.noussour.anis.ui.quran;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Build;
import android.text.Layout;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.RelativeSizeSpan;
import android.util.AttributeSet;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatTextView;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.Band;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Quran text that never cuts a word between two lines. At a size made for a distance, a few words
 * are wider than the phone: only those are drawn smaller, to fill one line.
 */
public final class QuranTextView extends AppCompatTextView {
    /**
     * How far the last letter of a line can be drawn beyond the end of it, as a part of the size.
     * Measured on this font: 0.18.
     */
    public static final float TAIL = 0.2f;

    private final int left;
    private final int right;

    private final Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float round = getResources().getDimension(R.dimen.radius_control);
    private final int gap = getResources().getDimensionPixelSize(R.dimen.space_1);

    @Nullable private Band recited;

    private Spanned verse = new SpannableString("");

    /** What the view holds: the verse, or the verse with its widest words made smaller. */
    private CharSequence shown = "";

    private int fittedRoom;
    private float fittedSize;
    private boolean fitting;

    public QuranTextView(Context context, AttributeSet attributes) {
        super(context, attributes);
        left = getPaddingLeft();
        right = getPaddingRight();
        band.setColor(context.getColor(R.color.anis_verse_here));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            // Android 15 breaks lines by the drawn width of the letters. With the long tails of
            // this font, it can put two words on a line that has room for one.
            setUseBoundsForWidth(false);
        }
    }

    /** Set the font before. */
    public void setVerse(CharSequence drawable) {
        verse = QuranFont.write(drawable);
        shown = verse;
        fittedRoom = 0;
        setText(verse);
    }

    @Override
    protected void onMeasure(int width, int height) {
        // The margin of the screen has room for the tails, except at the largest sizes.
        int margin = getResources().getDimensionPixelSize(R.dimen.space_5);
        int side = Math.max(0, (int) Math.ceil(getTextSize() * TAIL) - margin);
        if (getPaddingLeft() != left + side) {
            fitting = true;
            setPadding(left + side, getPaddingTop(), right, getPaddingBottom());
            fitting = false;
        }
        int room = MeasureSpec.getSize(width) - getTotalPaddingLeft() - getTotalPaddingRight();
        if (room > 0 && (room != fittedRoom || getTextSize() != fittedSize)) {
            fittedRoom = room;
            fittedSize = getTextSize();
            CharSequence fitted = fit(verse, getPaint(), room);
            if (fitted != shown) { // Setting the same text again would lay it out twice.
                shown = fitted;
                fitting = true;
                setText(fitted);
                fitting = false;
            }
        }
        super.onMeasure(width, height);
    }

    /** A text view cuts what is drawn beside its lines. Here that would be a part of a letter. */
    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        if (getLayout() == null) {
            super.onDraw(canvas); // Makes the lines first.
            return;
        }
        getPaint().setColor(getCurrentTextColor());
        canvas.save();
        canvas.translate(getTotalPaddingLeft(), getTotalPaddingTop());
        if (recited != null) {
            for (RectF place : places(getLayout(), recited)) {
                // Two lines are close, but do not touch.
                place.inset(-gap, gap / 4f);
                canvas.drawRoundRect(place, round, round, band);
            }
        }
        getLayout().draw(canvas);
        canvas.restore();
    }

    /** Shows the letters of this verse that are recited. Null shows none. */
    void setRecited(@Nullable Band letters) {
        if (!Objects.equals(letters, recited)) {
            recited = letters;
            invalidate();
        }
    }

    @Nullable
    Band recited() {
        return recited;
    }

    /** Where the words with these letters are, on each of their lines. */
    public static List<RectF> places(Layout layout, Band letters) {
        List<RectF> places = new ArrayList<>();
        Band words = letters.in(layout.getText(), 0);
        for (int i = 0; words != null && i < layout.getLineCount(); i++) {
            int from = Math.max(words.from(), layout.getLineStart(i));
            int until = Math.min(words.until(), layout.getLineVisibleEnd(i));
            if (from < until) {
                Path shape = new Path();
                layout.getSelectionPath(from, until, shape);
                RectF place = new RectF();
                shape.computeBounds(place, true);
                places.add(place);
            }
        }
        return places;
    }

    /** The view is already being measured when it changes its own text. */
    @Override
    public void requestLayout() {
        if (!fitting) {
            super.requestLayout();
        }
    }

    /** The verse, with each word that is wider than {@code room} drawn smaller. */
    public static CharSequence fit(Spanned verse, TextPaint paint, int room) {
        SpannableString text = null;
        TextPaint usualDots = new TextPaint(paint);
        new QuranFont.UsualDots().updateMeasureState(usualDots);
        for (int start = 0; start < verse.length(); ) {
            int end = start;
            while (end < verse.length() && !Character.isWhitespace(verse.charAt(end))) {
                end++;
            }
            boolean isUsual = verse.getSpans(start, end, QuranFont.UsualDots.class).length > 0;
            TextPaint font = isUsual ? usualDots : paint;
            float width = font.measureText(verse, start, end);
            if (width > room) {
                if (text == null) {
                    text = new SpannableString(verse);
                }
                text.setSpan(
                        new RelativeSizeSpan(scale(verse, font, start, end, room, width)),
                        start,
                        end,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            start = end + 1;
        }
        return text == null ? verse : text;
    }

    /** Each size rounds the width of its letters its own way, so the result is measured again. */
    private static float scale(
            CharSequence verse, TextPaint normal, int start, int end, int room, float width) {
        TextPaint paint = new TextPaint(normal);
        float scale = (room - 1) / width;
        paint.setTextSize(normal.getTextSize() * scale);
        while (paint.measureText(verse, start, end) > room - 1) {
            scale *= 0.99f;
            paint.setTextSize(normal.getTextSize() * scale);
        }
        return scale;
    }
}
