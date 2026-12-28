package io.github.noussour.anis.ui.quran;

import android.view.MenuItem;
import android.view.View;
import android.widget.AbsListView;
import android.widget.ListView;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.databinding.ActivityReaderBinding;
import io.github.noussour.anis.domain.Ribbon;
import io.github.noussour.anis.ui.Words;

/**
 * Where the person stopped reading, like the ribbon of a mushaf (FR-041). A touch on a verse puts
 * it there, and it goes with someone who reads on from it. Looking at another surah does not move
 * it.
 */
final class ReaderRibbon {
    private final App app;
    private final ActivityReaderBinding views;
    private final ListView list;
    private final ReaderAdapter adapter;
    private final MushafIndex index;
    private final long userId;
    private final Runnable onMoved;
    private final Runnable rest = this::rest;
    private boolean waits;

    /** The verses that were on the screen the last time that the list rested, 0 before. */
    private int from;

    private int to;

    /** The verse that the person touched, or 0. */
    private int chosen;

    private int shownIcon;

    /** {@code onMoved} is called each time that the ribbon has another place. */
    ReaderRibbon(
            ActivityReaderBinding views,
            ReaderAdapter adapter,
            MushafIndex index,
            long userId,
            Runnable onMoved) {
        this.app = App.of(views.getRoot().getContext());
        this.views = views;
        this.list = views.verses;
        this.adapter = adapter;
        this.index = index;
        this.userId = userId;
        this.onMoved = onMoved;
        list.setOnItemClickListener(
                (parent, view, position, id) -> touch(adapter.verseAt(position)));
        views.stoppedHere.setOnClickListener(view -> {
            put(chosen);
            choose(0);
        });
        adapter.setRibbon(verse());
        choose(0);
    }

    int verse() {
        return app.settings().readingVerse(userId);
    }

    /** The button at the top starts at the ribbon, or at the first verse of the screen. */
    void toggle() {
        choose(chosen > 0 ? 0 : isOnScreen(verse()) ? verse() : first());
    }

    private void touch(int verse) {
        choose(verse == chosen ? 0 : verse);
    }

    private void choose(int verse) {
        chosen = verse;
        adapter.setChosen(verse);
        views.ribbonBar.setVisibility(verse > 0 ? View.VISIBLE : View.GONE);
        if (verse > 0) {
            boolean isHere = verse == verse();
            views.ribbonVerse.setText(new Words(list.getContext()).place(index, verse));
            views.stoppedHere.setVisibility(isHere ? View.GONE : View.VISIBLE);
            views.ribbonHere.setVisibility(isHere ? View.VISIBLE : View.GONE);
        }
        showState();
    }

    private void put(int verse) {
        app.settings().setReadingVerse(userId, verse);
        adapter.setRibbon(verse);
        showState();
        onMoved.run();
    }

    /** Called for every movement of the list. */
    void showState() {
        adapter.showStates(list);
        MenuItem item = views.toolbar.getMenu().findItem(R.id.ribbon);
        int icon = isOnScreen(verse()) ? R.drawable.ic_bookmark_on : R.drawable.ic_bookmark;
        if (shownIcon != icon) {
            shownIcon = icon;
            item.setIcon(icon);
        }
    }

    /** Another place was opened, for example a surah of the list. */
    void open() {
        from = first();
        to = last();
        if (verse() == 0) {
            put(from); // The first reading of all.
        }
    }

    void onScroll(int state) {
        if (state == AbsListView.OnScrollListener.SCROLL_STATE_IDLE && !waits) {
            waits = true;
            list.postDelayed(rest, Ribbon.REST_MILLIS);
        }
    }

    private void rest() {
        waits = false;
        follow(first());
    }

    /** The voice is at this verse. */
    void onRecited(int verse) {
        follow(verse);
    }

    private void follow(int verse) {
        int next = Ribbon.next(verse(), from, to, verse);
        from = first();
        to = last();
        if (next != verse()) {
            put(next);
        }
    }

    /** The person left. */
    void stop() {
        list.removeCallbacks(rest);
        waits = false;
    }

    private int first() {
        return adapter.verseAt(list.getFirstVisiblePosition());
    }

    private int last() {
        return adapter.verseAt(Math.max(list.getLastVisiblePosition(), 0));
    }

    private boolean isOnScreen(int verse) {
        int row = verse == 0 ? -1 : adapter.rowOf(verse);
        return row >= list.getFirstVisiblePosition() && row <= list.getLastVisiblePosition();
    }
}
