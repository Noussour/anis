package io.github.noussour.anis.ui.tarawih;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.Layout;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.OverScroller;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ItemPrayerMarkBinding;
import io.github.noussour.anis.domain.Band;
import io.github.noussour.anis.domain.PageParts;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.quran.QuranTextView;
import io.github.noussour.anis.ui.tarawih.PrayerPages.Line;
import java.util.List;
import java.util.Objects;

/** One page, which scrolls when it is longer than the screen. Made in code only. */
@SuppressLint("ViewConstructor")
final class PrayerPageView extends ScrollView {
    private static final int CALM_MILLIS = 320;

    private final PrayerPages pages;
    private final PrayerPages.Page page;
    private final Runnable onHand;
    private final Text text;

    /** Where the page rests, or will rest after the movement of now. */
    private int rest;

    @Nullable private ObjectAnimator movement;
    private boolean laidOut;
    private boolean touched;
    private boolean flung;
    private int touchedAt;

    /**
     * @param onHand called when a finger has moved the page
     */
    PrayerPageView(Context context, PrayerPages pages, PrayerPages.Page page, Runnable onHand) {
        super(context);
        this.pages = pages;
        this.page = page;
        this.onHand = onHand;
        text = new Text(context, pages, page);
        text.setMinimumHeight(end() + pages.room().height());
        addView(text);
        setVerticalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    PrayerPages.Page page() {
        return page;
    }

    View text() {
        return text;
    }

    /** Shows the letters of the prayer that are recited. Null shows none. */
    void highlight(@Nullable Band recited) {
        text.highlight(recited);
    }

    // Places

    /** The first line of the screen once it shows the end of the page. */
    private static int lastFirstLine(PrayerPages pages, PrayerPages.Page page) {
        return Math.max(0, page.lines().size() - pages.capacity());
    }

    /**
     * The furthest place, for taps: the lines that were not on the screen before are at the top.
     */
    private int end() {
        List<PageParts.Part> parts = page.parts();
        return parts.isEmpty() ? 0 : parts.get(parts.size() - 1).start() * pages.lineHeight();
    }

    boolean isAtEnd() {
        return rest >= end();
    }

    /** The first whole line on the screen. */
    int firstLine() {
        int line = (rest + pages.lineHeight() - 1) / pages.lineHeight();
        return Math.min(line, Math.max(page.lines().size() - 1, 0));
    }

    boolean shows(int line) {
        return line >= firstLine() && line < firstLine() + pages.capacity();
    }

    // Movement

    void show(int line, boolean animated) {
        moveTo(Math.min(line * pages.lineHeight(), end()), animated);
    }

    private void moveTo(int place, boolean animated) {
        rest = place;
        if (movement != null) {
            movement.cancel();
        }
        if (!laidOut) {
            return;
        }
        if (animated && ValueAnimator.areAnimatorsEnabled()) {
            movement = ObjectAnimator.ofInt(this, "scrollY", rest).setDuration(CALM_MILLIS);
            movement.start();
        } else {
            setScrollY(rest);
        }
    }

    /** A view that has no size yet cannot scroll. */
    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (!laidOut) {
            laidOut = true;
            setScrollY(rest);
        }
    }

    /** Goes on by almost a screen, so that no line is skipped. False at the end of the page. */
    boolean forward() {
        int next = 0;
        for (PageParts.Part part : page.parts()) {
            next = part.start() <= firstLine() + pages.capacity() ? part.start() : next;
        }
        if (next * pages.lineHeight() <= rest) {
            return false;
        }
        show(next, true);
        return true;
    }

    boolean back() {
        if (rest == 0) {
            return false;
        }
        int line = firstLine();
        for (PageParts.Part part : page.parts()) {
            if (part.start() >= firstLine() - pages.capacity()) {
                line = Math.min(line, part.start());
            }
        }
        show(line, true);
        return true;
    }

    /**
     * Keeps the line being recited in the upper third, so that the next ones are always visible.
     * The text rests between two lines, and goes back only when the line is not on the screen.
     */
    void follow(int line, boolean animated) {
        int first = Math.min(Math.max(0, line - pages.capacity() / 3), lastFirstLine(pages, page));
        boolean above = line * pages.lineHeight() < rest;
        if (!touched && (above || first * pages.lineHeight() > rest)) {
            show(first, animated);
        }
    }

    /** After a finger, the text rests between two lines. */
    @SuppressLint("ClickableViewAccessibility") // The whole screen is the button.
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            touched = true;
            flung = false;
            touchedAt = getScrollY();
            if (movement != null) {
                movement.cancel();
            }
        }
        boolean handled = super.onTouchEvent(event);
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            touched = false;
            if (!flung && getScrollY() != touchedAt) {
                land(getScrollY());
            } else if (!flung && getScrollY() != rest) {
                moveTo(rest, true); // Only a tap, during a movement.
            }
        }
        return handled;
    }

    @Override
    public void fling(int speed) {
        OverScroller path = new OverScroller(getContext());
        path.fling(0, getScrollY(), 0, speed, 0, 0, 0, end());
        flung = true;
        land(path.getFinalY());
    }

    private void land(int place) {
        int line = Math.round(place / (float) pages.lineHeight());
        show(line, true);
        onHand.run();
    }

    /** The lines, with a band behind the words that are recited. */
    private static final class Text extends FrameLayout {
        private final PrayerPages pages;
        private final PrayerPages.Page page;
        private final List<Line> lines;
        @Nullable private final Layout reminder;
        private final Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float round = getResources().getDimension(R.dimen.radius_control);
        private final int small = getResources().getDimensionPixelSize(R.dimen.space_2);

        /** Where the screen ends once it shows the end of the page. */
        private final int foot;

        @Nullable private Band highlighted;

        Text(Context context, PrayerPages pages, PrayerPages.Page page) {
            super(context);
            this.pages = pages;
            this.page = page;
            lines = page.lines();
            foot = lastFirstLine(pages, page) * pages.lineHeight() + pages.room().height();
            reminder = pages.reminder(page);
            setWillNotDraw(false);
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

        void highlight(@Nullable Band recited) {
            if (!Objects.equals(recited, highlighted)) {
                highlighted = recited;
                invalidate();
            }
        }

        private int topOf(int line) {
            return line * pages.lineHeight();
        }

        private void addSurah(String name, int line) {
            TextView title = new TextView(getContext());
            title.setTextAppearance(R.style.TextAppearance_Anis_Heading);
            title.setTextColor(getContext().getColor(R.color.anis_prayer_dim));
            title.setGravity(Gravity.CENTER);
            title.setTextAlignment(
                    TEXT_ALIGNMENT_CENTER); // The theme starts every text at the side.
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
                Layout letters = lines.get(i).letters();
                if (highlighted == null || letters == null) {
                    continue;
                }
                for (RectF place :
                        QuranTextView.places(letters, highlighted.after(page.startOf(i)))) {
                    float left = leftOf(letters);
                    // Two lines of the same verse are close, but do not touch.
                    canvas.drawRoundRect(
                            left + place.left - small,
                            topOf(i) + small / 4f,
                            left + place.right + small,
                            topOf(i + 1) - small / 4f,
                            round,
                            round,
                            band);
                }
            }
            for (int i = 0; i < lines.size(); i++) {
                Layout letters = lines.get(i).letters();
                if (letters != null) {
                    // The same distance between all lines, also when one has only smaller words.
                    int base = topOf(i) + pages.ascent();
                    draw(canvas, letters, leftOf(letters), base - letters.getLineBaseline(0));
                }
            }
            if (reminder != null) {
                // At the left, where the text goes on.
                draw(canvas, reminder, pages.room().side(), foot - reminder.getHeight());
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
}
