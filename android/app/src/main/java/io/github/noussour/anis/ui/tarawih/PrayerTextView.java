package io.github.noussour.anis.ui.tarawih;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.ViewPropertyAnimator;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.FrameLayout;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings.Advance;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.domain.Pace;
import io.github.noussour.anis.domain.Passage;
import io.github.noussour.anis.domain.PrayerText;
import java.util.List;

/**
 * The text of one prayer, page by page like the mushaf. A band shows the verse being recited, when
 * the pace or the voice says which one it is.
 */
public final class PrayerTextView extends FrameLayout {
    private static final int CALM_MILLIS = 320;
    private static final int STEP_MILLIS = 200;

    /** What the screen has to know. */
    interface Listener {
        /**
         * @param row the verse being recited, or the first one on the screen
         * @param finished rak'at probably finished
         */
        void onMoved(int row, PrayerText.Page page, int finished);

        /** The person turned the page. {@code place} is its first letter. */
        void onTurned(int place);
    }

    /** What is shown. {@code letters} is the size of the letters in dp. */
    record Content(
            PrayerText text,
            List<PrayerText.Page> pages,
            Passage passage,
            List<Verse> verses,
            Typeface font,
            int letters,
            Advance advance,
            int speed) {}

    private final Runnable step = this::goOn;

    private Content content;
    private Listener listener;
    @Nullable private PrayerPages pages;
    private PrayerPages.Page page;
    private PrayerPageView view;
    private int number;
    private int part;

    /** The first letter to show when the screen gets its size. */
    private int wanted;

    /** The letter being recited, or -1: with taps, nobody knows it. */
    private double place = -1;

    private boolean running;
    private boolean started;
    private long lastStep;

    public PrayerTextView(Context context, AttributeSet attributes) {
        super(context, attributes);
        setClipChildren(false);
    }

    /** Shows the page of this row. {@code started}: the person already moved the text before. */
    void show(Content shown, int row, boolean wasStarted, Listener screen) {
        content = shown;
        listener = screen;
        started = wasStarted;
        int verse = 0;
        for (int i = 0; i < Math.min(row, shown.text().rows().size()); i++) {
            verse += shown.text().rows().get(i).isMark() ? 0 : 1;
        }
        wanted = shown.passage().startOf(Math.min(verse, shown.passage().verses() - 1));
        if (shown.advance() == Advance.SCROLL) {
            place = wanted;
        }
        layOut();
    }

    /** False until the first page is on the screen. */
    boolean isReady() {
        return view != null;
    }

    /** Whether the person or the voice moved the text. */
    boolean isStarted() {
        return started;
    }

    /** The first letter on the screen. */
    int firstLetter() {
        return page.startOf(part);
    }

    /** The first letter after the screen. */
    int endLetter() {
        return page.endOf(part);
    }

    /** The window changed, so the lines and the parts change. The first letter stays. */
    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        post(this::layOut); // A view cannot get children while it is laid out.
    }

    private void layOut() {
        if (content == null || getWidth() == 0 || getHeight() == 0) {
            return;
        }
        if (pages != null
                && pages.room().width() == getWidth()
                && pages.room().height() == getHeight()) {
            return;
        }
        if (view != null) {
            wanted = firstLetter();
        }
        float density = getResources().getDisplayMetrics().density;
        PrayerPages.Room room =
                new PrayerPages.Room(
                        getWidth(),
                        getHeight(),
                        getResources().getDimensionPixelSize(R.dimen.space_4),
                        getResources().getDimensionPixelSize(R.dimen.space_2),
                        getResources().getDimensionPixelSize(R.dimen.prayer_mark),
                        density);
        // The size is for a distance, so the text size of the phone does not change it.
        float letters = content.letters() * density;
        pages =
                new PrayerPages(
                        content.text(),
                        content.pages(),
                        content.passage(),
                        content.verses(),
                        content.font(),
                        letters,
                        room);
        showLetter(wanted, 0);
    }

    // Movement

    /** Turns the page. With a steady pace, the first time starts it. */
    void forward() {
        if (!isReady()) {
            return;
        }
        boolean first = !started;
        started = true;
        if (content.advance() == Advance.SCROLL && !running) {
            // After the end of a rak'a, this starts the next one.
            if (!first && isAtStop()) {
                turn(1);
            }
            running = true;
            lastStep = SystemClock.uptimeMillis();
            postDelayed(step, STEP_MILLIS);
        } else {
            turn(1);
        }
        report();
    }

    /** Stops the pace. When the text is still, goes back by one page. */
    void back() {
        if (!isReady()) {
            return;
        }
        started = true;
        if (running) {
            pause();
        } else {
            turn(-1);
        }
        report();
    }

    void pause() {
        running = false;
        removeCallbacks(step);
    }

    private void turn(int direction) {
        int newNumber = number;
        int newPart = part + direction;
        if (newPart < 0 || newPart >= page.parts().size()) {
            newNumber += direction;
            if (newNumber < 0 || newNumber >= pages.count()) {
                return;
            }
            newPart = direction > 0 ? 0 : pages.page(newNumber).parts().size() - 1;
        }
        show(newNumber, newPart, direction);
        if (place >= 0) {
            moveTo(firstLetter());
        }
        listener.onTurned(firstLetter());
    }

    /**
     * The microphone found the person. The text turns forward alone, and never back. -1: there is
     * no microphone, so nothing is highlighted.
     */
    void follow(int letter) {
        if (!isReady() || letter == place) {
            return;
        }
        if (letter < 0) {
            place = -1;
            view.highlight(-1);
            return;
        }
        started = true;
        moveTo(letter);
        if (letter >= endLetter()) {
            showLetter(letter, 1);
        }
        report();
    }

    private void moveTo(double letter) {
        place = letter;
        view.highlight(content.passage().verseAt((int) letter));
    }

    /** The last letter before the mark is recited. */
    private boolean isAtStop() {
        return place >= 0 && page.page().endsRakaa() && (int) place >= page.end() - 1;
    }

    private void goOn() {
        long now = SystemClock.uptimeMillis();
        double letters = new Pace(content.speed()).letters((now - lastStep) / 1000.0);
        lastStep = now;
        int end = content.passage().length() - 1;
        if (!running || isAtStop() || (int) place >= end) {
            pause(); // The rak'a is over. A tap starts the next one.
            return;
        }
        // Where a rak'a stops, its last verse stays highlighted.
        moveTo(Math.min(place + letters, page.page().endsRakaa() ? page.end() - 1 : end));
        if ((int) place >= page.endOf(part)) {
            showLetter((int) place, 1);
        }
        report();
        postDelayed(step, STEP_MILLIS);
    }

    // What is on the screen

    private void showLetter(int letter, int direction) {
        int last = Math.max(content.passage().length() - 1, 0);
        int index = pages.pageAt(Math.min(letter, last));
        show(index, pages.page(index).partAt(letter), direction);
    }

    /** The next page comes from the left, like in the mushaf. */
    private void show(int newNumber, int newPart, int direction) {
        PrayerPageView old = view;
        number = newNumber;
        part = newPart;
        page = pages.page(newNumber);
        view = new PrayerPageView(getContext(), pages, page, newPart);
        view.setContentDescription(words());
        addAction(R.string.prayer_forward, this::forward);
        addAction(R.string.prayer_back, this::back);
        if (place >= 0) {
            view.highlight(content.passage().verseAt((int) place));
        }
        // A page that still moves is replaced at once.
        for (int i = getChildCount() - 1; i >= 0; i--) {
            if (getChildAt(i) != old) {
                removeViewAt(i);
            }
        }
        addView(view);
        if (old != null && direction != 0 && ValueAnimator.areAnimatorsEnabled()) {
            slide(view, -direction * getWidth(), 0);
            old.animate().cancel();
            slide(old, 0, direction * getWidth()).withEndAction(() -> removeView(old));
        } else if (old != null) {
            removeView(old);
        }
        report();
    }

    private static ViewPropertyAnimator slide(PrayerPageView page, float from, float to) {
        page.setTranslationX(from);
        return page.animate()
                .translationX(to)
                .setDuration(CALM_MILLIS)
                .setInterpolator(new AccelerateDecelerateInterpolator());
    }

    /** A screen reader has no upper and lower half. */
    private void addAction(int name, Runnable action) {
        ViewCompat.addAccessibilityAction(
                view,
                getContext().getString(name),
                (page, arguments) -> {
                    action.run();
                    return true;
                });
    }

    /** For a screen reader. */
    private String words() {
        StringBuilder words = new StringBuilder();
        int last = -1;
        for (PrayerPages.Line line : page.linesOf(part)) {
            for (PrayerPages.Place verse : line.verses()) {
                if (verse.verse() != last) {
                    last = verse.verse();
                    words.append(content.verses().get(last).drawable()).append(' ');
                }
            }
        }
        return words.toString().trim();
    }

    private void report() {
        int verse = place >= 0 ? content.passage().verseAt((int) place) : page.firstVerse(part);
        int row =
                verse < 0
                        ? page.page().start()
                        : pages.rowOf(Math.min(verse, content.passage().verses() - 1));
        // With taps, the page that shows the end counts, because the person leaves from there.
        boolean last = page.page().endsRakaa() && part == page.parts().size() - 1;
        boolean finished = place < 0 ? last : isAtStop();
        listener.onMoved(row, page.page(), page.page().rakaa() - (finished ? 0 : 1));
    }
}
