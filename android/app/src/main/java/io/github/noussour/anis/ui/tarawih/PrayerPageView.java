package io.github.noussour.anis.ui.tarawih;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ItemPrayerMarkBinding;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.tarawih.PrayerPages.Line;
import io.github.noussour.anis.ui.tarawih.PrayerPages.Place;
import java.util.List;

/** One part of a page, with a band behind the verse that is recited. Made in code only. */
@SuppressLint("ViewConstructor")
final class PrayerPageView extends FrameLayout {
    private final PrayerPages pages;
    private final List<Line> lines;
    @Nullable private final Layout reminder;
    private final Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float round = getResources().getDimension(R.dimen.radius_control);
    private final int small = getResources().getDimensionPixelSize(R.dimen.space_2);
    private int highlighted = -1;

    PrayerPageView(Context context, PrayerPages pages, PrayerPages.Page page, int part) {
        super(context);
        this.pages = pages;
        lines = page.linesOf(part);
        reminder = pages.reminder(page, part);
        setWillNotDraw(false);
        setClipChildren(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        band.setColor(context.getColor(R.color.anis_prayer_here));
        pages.paint().setColor(context.getColor(R.color.anis_prayer_text));
        pages.nextPaint().setColor(context.getColor(R.color.anis_prayer_dim));
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            if (line.surah() != null) {
                addSurah(line.surah(), i);
            } else if (line.isMark()) {
                addMark(page.page().rakaa(), i);
                break; // The other lines are its room.
            }
        }
    }

    /** Shows which verse is recited. -1 shows none. */
    void highlight(int verse) {
        if (verse != highlighted) {
            highlighted = verse;
            invalidate();
        }
    }

    private int topOf(int line) {
        return pages.room().top() + line * pages.lineHeight();
    }

    private void addSurah(String name, int line) {
        TextView title = new TextView(getContext());
        title.setTextAppearance(R.style.TextAppearance_Anis_Heading);
        title.setTextColor(getContext().getColor(R.color.anis_prayer_dim));
        title.setGravity(Gravity.CENTER);
        title.setTextAlignment(TEXT_ALIGNMENT_CENTER); // The theme starts every text at the side.
        title.setText(getContext().getString(R.string.reader_surah, name));
        addView(title, at(line, pages.lineHeight()));
    }

    private void addMark(int rakaa, int line) {
        ItemPrayerMarkBinding mark =
                ItemPrayerMarkBinding.inflate(LayoutInflater.from(getContext()), this, false);
        mark.mark.setText(new Words(getContext()).number(rakaa));
        mark.mark.setContentDescription(getContext().getString(R.string.prayer_stop, rakaa));
        addView(mark.getRoot(), at(line, pages.room().mark()));
    }

    private LayoutParams at(int line, int height) {
        LayoutParams place = new LayoutParams(LayoutParams.MATCH_PARENT, height);
        place.topMargin = topOf(line);
        return place;
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        for (int i = 0; i < lines.size(); i++) {
            for (Place place : lines.get(i).verses()) {
                if (place.verse() == highlighted) {
                    float left = leftOf(lines.get(i).letters());
                    // Two lines of the same verse are close, but do not touch.
                    canvas.drawRoundRect(
                            left + place.left() - small,
                            topOf(i) + small / 4f,
                            left + place.right() + small,
                            topOf(i + 1) - small / 4f,
                            round,
                            round,
                            band);
                }
            }
        }
        for (int i = 0; i < lines.size(); i++) {
            Layout letters = lines.get(i).letters();
            if (letters != null) {
                // The same distance between all lines, also when one has only smaller words.
                int foot = topOf(i) + pages.ascent();
                draw(canvas, letters, leftOf(letters), foot - letters.getLineBaseline(0));
            }
        }
        if (reminder != null) {
            // At the left, where the text goes on.
            draw(canvas, reminder, pages.room().side(), getHeight() - reminder.getHeight());
        }
    }

    /** Lines start at the right edge. */
    private int leftOf(Layout line) {
        return getWidth() - pages.room().side() - line.getWidth();
    }

    private static void draw(Canvas canvas, Layout text, float left, float top) {
        canvas.save();
        canvas.translate(left, top);
        text.draw(canvas);
        canvas.restore();
    }
}
