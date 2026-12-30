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
import io.github.noussour.anis.domain.Band;
import io.github.noussour.anis.domain.Pace;
import io.github.noussour.anis.domain.Passage;
import io.github.noussour.anis.domain.PrayerText;
import java.util.List;
import java.util.Objects;

/**
 * The text of one prayer, page by page like the mushaf. A long page scrolls until its end, then the
 * next one comes. A band shows the words that the voice recites, or the verse that the pace is at.
 */
public final class PrayerTextView extends FrameLayout {
    private static final int CALM_MILLIS = 320;
    private static final int STEP_MILLIS = 200;

    /** What the screen has to know. */
    interface Listener {
        /**
         * @param row the verse being recited, or the first one on the screen
         * @param finished rak'at probably finished
         * @param progress how much of the rak'a is recited, from 0 to 1
         */
        void onMoved(int row, PrayerText.Page page, int finished, float progress);

        /** The person moved the text. The recitation goes on from this letter. */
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
    private PrayerPageView view;
    private int number;

    /** The first letter to show when the screen gets its size. */
    private int wanted;

    /** The letter being recited, or -1: with taps, nobody knows it. */
    private double place = -1;

    /** The letters with the band, or null. */
    @Nullable private Band band;

    private boolean running;
    private boolean started;
    private long lastStep;

    public PrayerTextView(Context context, AttributeSet attributes) {
        super(context, attributes);
    }

    /** Shows the page of this row. {@code started}: the person already moved the text before. */
    void show(Content shown, int row, boolean wasStarted, Listener screen) {
        content = shown;
        listener = screen;
        started = wasStarted;
        // Another text may replace the first one.
        pause();
        removeAllViews();
        view = null;
        pages = null;
        place = -1;
        band = null;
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

    List<PrayerText.Row> rows() {
        return content.text().rows();
    }

    /** The first letter on the screen. */
    int firstLetter() {
        return view.page().startOf(view.firstLine());
    }

    /** The first letter after the last whole line of the screen. */
    int endLetter() {
        PrayerPages.Page page = view.page();
        return page.startOf(Math.min(view.firstLine() + pages.capacity(), page.lines().size()));
    }

    /**
     * The window changed, so the lines change. The verse being recited or the first letter stays.
     */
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
            wanted = place < 0 ? firstLetter() : (int) place;
        }
        float density = getResources().getDisplayMetrics().density;
        PrayerPages.Room room =
                new PrayerPages.Room(
                        getWidth(),
                        getHeight(),
                        getResources().getDimensionPixelSize(R.dimen.space_4),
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

    /** Goes on by a screen, then to the next page. With a steady pace, the first time starts it. */
    void forward() {
        if (!isReady()) {
            return;
        }
        if (content.advance() == Advance.SCROLL && !running) {
            // After the end of a rak'a, this starts the next one.
            if (started && isAtStop()) {
                turn(1);
            }
            started = true;
            running = true;
            lastStep = SystemClock.uptimeMillis();
            postDelayed(step, STEP_MILLIS);
            report();
        } else if (view.forward()) {
            goOnFromTheScreen();
        } else {
            turn(1);
        }
    }

    /** Stops the pace. When the text is still, goes back by a screen. */
    void back() {
        if (!isReady()) {
            return;
        }
        if (running) {
            pause();
        } else if (view.back()) {
            goOnFromTheScreen();
        } else if (number > 0) {
            show(number - 1, -1);
            view.show(Integer.MAX_VALUE / pages.lineHeight(), false);
            goOnFromTheScreen();
        }
    }

    /** Turns the page like a swipe: 1 for the next one, -1 for the one before. */
    void turn(int direction) {
        if (isReady() && number + direction >= 0 && number + direction < pages.count()) {
            show(number + direction, direction);
        }
        goOnFromTheScreen();
    }

    void pause() {
        running = false;
        removeCallbacks(step);
    }

    /** After a movement by the person, the recitation goes on from the first line of the screen. */
    private void goOnFromTheScreen() {
        if (!isReady()) {
            return;
        }
        started = true;
        int letter = firstLetter();
        if (place >= 0) {
            moveTo(letter, bandAt(letter));
        }
        listener.onTurned(letter);
        report();
    }

    /** The person can look around: the recitation moves only when its line has left the screen. */
    private void onHand() {
        started = true;
        if (place < 0 || !view.shows(view.page().lineAt((int) place))) {
            goOnFromTheScreen();
        }
    }

    /**
     * The microphone found the person. The text turns forward alone. It turns back only when the
     * person is looked for everywhere. -1: there is no microphone, so nothing is highlighted.
     */
    void follow(int letter, @Nullable Band recited) {
        if (!isReady() || letter == place && Objects.equals(recited, band)) {
            return;
        }
        if (letter < 0) {
            place = -1;
            band = null;
            view.highlight(null);
            return;
        }
        started = true;
        recite(letter, recited);
    }

    /** Scrolls inside the page, and turns it after its last letter. */
    private void recite(double letter, Band recited) {
        moveTo(letter, recited);
        PrayerPages.Page page = view.page();
        if ((int) letter >= page.end()) {
            showLetter((int) letter, 1);
        } else if (content.passage().isSearched() && (int) letter < page.start()) {
            showLetter((int) letter, -1);
        } else {
            // After the last letter of a rak'a, its mark shows.
            view.follow(isAtStop() ? page.lines().size() : page.lineAt((int) letter), true);
        }
        report();
    }

    private void moveTo(double letter, Band recited) {
        place = letter;
        band = recited;
        view.highlight(recited);
    }

    /** The voice says which words are recited. The pace only knows about where the person is. */
    private Band bandAt(int letter) {
        Passage passage = content.passage();
        int verse = passage.verseAt(letter);
        return content.advance() == Advance.SCROLL && verse < passage.verses()
                ? new Band(passage.startOf(verse), passage.endOf(verse))
                : new Band(letter, letter + 1);
    }

    /** The last letter before the mark is recited. */
    private boolean isAtStop() {
        PrayerPages.Page page = view.page();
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
        PrayerPages.Page page = view.page();
        double next = Math.min(place + letters, page.page().endsRakaa() ? page.end() - 1 : end);
        recite(next, bandAt((int) next));
        postDelayed(step, STEP_MILLIS);
    }

    // What is on the screen

    private void showLetter(int letter, int direction) {
        int last = Math.max(content.passage().length() - 1, 0);
        show(pages.pageAt(Math.min(letter, last)), direction);
        int line = view.page().lineAt(letter);
        if (place < 0) {
            view.show(line, false); // With taps, the person goes on from the first line.
        } else {
            view.follow(line, false);
        }
        report();
    }

    /** The next page comes from the left, like in the mushaf. */
    private void show(int newNumber, int direction) {
        PrayerPageView old = view;
        number = newNumber;
        view = new PrayerPageView(getContext(), pages, pages.page(newNumber), this::onHand);
        view.setContentDescription(words());
        addAction(R.string.prayer_forward, this::forward);
        addAction(R.string.prayer_back, this::back);
        if (place >= 0) {
            view.highlight(band == null ? bandAt((int) place) : band);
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
        for (PrayerPages.Line line : view.page().lines()) {
            for (int verse : line.verses()) {
                if (verse != last) {
                    last = verse;
                    words.append(content.verses().get(last).drawable()).append(' ');
                }
            }
        }
        return words.toString().trim();
    }

    private void report() {
        PrayerText.Page page = view.page().page();
        int letter = place < 0 ? firstLetter() : (int) place;
        int verse = Math.min(content.passage().verseAt(letter), content.passage().verses() - 1);
        int row = page.start() == page.end() ? page.start() : pages.rowOf(verse);
        // With taps, the screen that shows the end counts, because the person leaves from there.
        boolean finished = place < 0 ? page.endsRakaa() && view.isAtEnd() : isAtStop();
        float progress = isAtStop() ? 1 : pages.progress(page.rakaa(), letter);
        listener.onMoved(row, page, page.rakaa() - (finished ? 0 : 1), progress);
    }
}
