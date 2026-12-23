package io.github.noussour.anis.ui.quran;

import android.content.Context;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.TextPaint;
import android.text.style.RelativeSizeSpan;
import android.util.AttributeSet;
import androidx.appcompat.widget.AppCompatTextView;

/**
 * Quran text that never cuts a word between two lines. At a size made for a distance, a few words
 * are wider than the phone: only those are drawn smaller, to fill one line.
 */
public final class QuranTextView extends AppCompatTextView {
    private CharSequence verse = "";

    /** What the view holds: the verse, or the verse with its widest words made smaller. */
    private CharSequence shown = "";

    private int fittedRoom;
    private float fittedSize;
    private boolean fitting;

    public QuranTextView(Context context, AttributeSet attributes) {
        super(context, attributes);
    }

    /** Set the font before. */
    public void setVerse(CharSequence verse) {
        this.verse = verse;
        shown = verse;
        fittedRoom = 0;
        setText(verse);
    }

    @Override
    protected void onMeasure(int width, int height) {
        int room = MeasureSpec.getSize(width) - getTotalPaddingLeft() - getTotalPaddingRight();
        if (room > 0 && (room != fittedRoom || getTextSize() != fittedSize)) {
            fittedRoom = room;
            fittedSize = getTextSize();
            CharSequence fitted = fit(room);
            if (fitted != shown) { // Setting the same text again would lay it out twice.
                shown = fitted;
                fitting = true;
                setText(fitted);
                fitting = false;
            }
        }
        super.onMeasure(width, height);
    }

    /** The view is already being measured when it changes its own text. */
    @Override
    public void requestLayout() {
        if (!fitting) {
            super.requestLayout();
        }
    }

    private CharSequence fit(int room) {
        SpannableString text = null;
        for (int start = 0; start < verse.length(); ) {
            int end = start;
            while (end < verse.length() && !Character.isWhitespace(verse.charAt(end))) {
                end++;
            }
            float width = getPaint().measureText(verse, start, end);
            if (width > room) {
                if (text == null) {
                    text = new SpannableString(verse);
                }
                text.setSpan(
                        new RelativeSizeSpan(scale(start, end, room, width)),
                        start,
                        end,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            start = end + 1;
        }
        return text == null ? verse : text;
    }

    /** Each size rounds the width of its letters its own way, so the result is measured again. */
    private float scale(int start, int end, int room, float width) {
        TextPaint paint = new TextPaint(getPaint());
        float scale = (room - 1) / width;
        paint.setTextSize(getTextSize() * scale);
        while (paint.measureText(verse, start, end) > room - 1) {
            scale *= 0.99f;
            paint.setTextSize(getTextSize() * scale);
        }
        return scale;
    }
}
