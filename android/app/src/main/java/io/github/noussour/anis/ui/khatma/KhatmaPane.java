package io.github.noussour.anis.ui.khatma;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Rect;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.DrawableRes;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityKhatmaBinding;
import io.github.noussour.anis.databinding.ItemNightBinding;
import io.github.noussour.anis.databinding.ItemProgressBinding;
import io.github.noussour.anis.databinding.ViewNightBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.Khatma;
import io.github.noussour.anis.domain.Moon;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.NightLog;
import io.github.noussour.anis.domain.Progress;
import io.github.noussour.anis.domain.Schedule;
import io.github.noussour.anis.ui.Ask;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.sky.MoonCell;
import io.github.noussour.anis.ui.tarawih.PrepareActivity;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

/**
 * One khatma: its month as moons, then the same nights in words. A night opens under its row. It
 * fills its own screen, or a part of the list of khatmas in a wide window.
 */
final class KhatmaPane {
    /** Small changes come from cutting at natural places, not from the person. */
    private static final int LOAD_CHANGE_WORTH_SAYING = 3;

    private final Screen screen;
    private final App app;
    private final ActivityKhatmaBinding views;
    private final Runnable onGone;
    private final Runnable onChanged;
    private long khatmaId;
    private long userId;
    private KhatmaState state;

    /** What the chosen night holds. It moves under the row of that night. */
    private final ViewNightBinding detail;

    /** Number of the night that is open, 0 when none is. */
    private int chosen;

    private record Loaded(long userId, KhatmaState state, List<Progress> people) {}

    /**
     * {@code onGone} runs when there is no khatma to show any more, {@code onChanged} when this
     * part changed it.
     */
    KhatmaPane(Screen screen, ActivityKhatmaBinding views, Runnable onGone, Runnable onChanged) {
        this.screen = screen;
        this.app = App.of(screen);
        this.views = views;
        this.onGone = onGone;
        this.onChanged = onChanged;
        detail = ViewNightBinding.inflate(LayoutInflater.from(views.getRoot().getContext()));
        LargeText.stack(detail.facts);
        views.toolbar.setOnMenuItemClickListener(this::onAction);
        views.pray.setOnClickListener(view -> PrepareActivity.open(screen, khatmaId));
        detail.log.setOnClickListener(view -> NightActivity.open(screen, khatmaId, chosen));
    }

    int chosen() {
        return chosen;
    }

    /** {@code khatmaId} is 0 for the example plan. {@code night} is 0 when none is open. */
    void open(long khatmaId, int night) {
        this.khatmaId = khatmaId;
        chosen = night;
        refresh();
    }

    /** Reads the khatma again and keeps the open night. */
    void refresh() {
        long asked = khatmaId;
        screen.load(
                this::read,
                loaded -> {
                    if (asked == khatmaId) { // Otherwise another one was opened meanwhile.
                        show(loaded);
                    }
                });
    }

    private Loaded read() throws Exception {
        if (khatmaId == 0) {
            return new Loaded(0, KhatmaState.example(app), List.of());
        }
        Account account = app.accounts().current();
        KhatmaState khatma = account == null ? null : KhatmaState.read(app, account.id(), khatmaId);
        return khatma == null
                ? null
                : new Loaded(account.id(), khatma, app.khatmas().people(account.id(), khatmaId));
    }

    private void show(Loaded loaded) {
        if (loaded == null) {
            onGone.run(); // Deleted, or the person left the group.
            return;
        }
        userId = loaded.userId();
        state = loaded.state();
        Khatma khatma = state.khatma();
        views.toolbar.setTitle(
                state.isExample() ? screen.getString(R.string.home_example) : khatma.name());
        views.toolbar.setSubtitle(khatma.isGroup() ? khatma.groupName() : null);
        // AC-007-1. The repository checks again.
        for (int id : new int[] {R.id.edit, R.id.delete}) {
            views.toolbar.getMenu().findItem(id).setVisible(khatma.editable());
        }
        MenuItem pause = views.toolbar.getMenu().findItem(R.id.pause);
        pause.setVisible(khatma.editable() && khatma.status() != Khatma.Status.FINISHED);
        pause.setTitle(paused() ? R.string.khatma_resume : R.string.khatma_pause);

        showStatus();
        showMonth();
        showPeople(loaded.people());
        boolean hasNote = khatma.note() != null && !khatma.note().isEmpty();
        views.note.setVisibility(hasNote ? View.VISIBLE : View.GONE);
        views.note.setText(khatma.note());
        views.panes.setVisibility(View.VISIBLE);
    }

    private boolean paused() {
        return state.khatma().status() == Khatma.Status.PAUSED;
    }

    private void showStatus() {
        int change = state.schedule().loadChange();
        switch (state.khatma().status()) {
            case PAUSED ->
                    showStatus(screen.getString(R.string.status_paused), R.drawable.ic_pause);
            case FINISHED ->
                    showStatus(screen.getString(R.string.status_finished), R.drawable.ic_check);
            case ACTIVE -> {
                views.status.setVisibility(View.GONE);
                if (Math.abs(change) >= LOAD_CHANGE_WORTH_SAYING) {
                    String signed =
                            (change > 0 ? "+" : "−") + new Words(screen).percent(Math.abs(change));
                    showStatus(screen.getString(R.string.khatma_load, signed), R.drawable.ic_quran);
                }
            }
        }
    }

    private void showStatus(String text, @DrawableRes int icon) {
        views.status.setText(text);
        views.status.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
        views.status.setVisibility(View.VISIBLE);
    }

    /** Every night twice: as a moon, then as a row. Both open it. */
    private void showMonth() {
        Schedule schedule = state.schedule();
        views.nights.removeAllViews();
        views.list.removeAllViews();
        for (Schedule.Entry entry : schedule.nights()) {
            int night = entry.night();
            Moon moon = Moon.ofEvening(state.dateOf(night));
            MoonCell cell =
                    new MoonCell(views.getRoot().getContext(), night, entry.state(), moon, false);
            cell.setOnClickListener(view -> {
                choose(night);
                reveal(night);
            });
            views.nights.addView(cell);
            views.list.addView(row(entry));
        }
        choose(chosen > schedule.nights().size() ? 0 : chosen);
    }

    private View row(Schedule.Entry entry) {
        Context context = views.getRoot().getContext();
        Words words = new Words(context);
        ItemNightBinding row =
                ItemNightBinding.inflate(LayoutInflater.from(context), views.list, false);
        LargeText.stack(row.words);
        LocalDate date = state.dateOf(entry.night());
        Night verses = entry.verses();
        boolean nothing = verses == null || verses.isEmpty();
        row.number.setText(words.number(entry.night()));
        if (nothing) {
            row.until.setText(
                    verses == null ? MoonCell.name(entry.state()) : R.string.night_nothing);
            row.until.setTextColor(context.getColor(R.color.anis_text_muted));
            row.when.setText(words.shortDay(date));
        } else {
            row.until.setText(
                    context.getString(
                            R.string.night_until, words.place(state.index(), verses.end())));
            int page = state.index().lastPageOf(verses.end());
            row.when.setText(
                    context.getString(
                            R.string.two_facts,
                            words.shortDay(date),
                            context.getString(R.string.page_short, page)));
        }
        boolean recited = entry.state() == Schedule.State.RECITED;
        boolean next = entry.state() == Schedule.State.NEXT;
        row.state.setVisibility(recited || next ? View.VISIBLE : View.INVISIBLE);
        row.state.setImageResource(next ? R.drawable.ic_arch : R.drawable.ic_check);
        if (next) {
            int gold = context.getColor(R.color.anis_accent_text);
            row.number.setTextColor(gold);
            row.until.setTextColor(gold);
            row.state.setImageTintList(ColorStateList.valueOf(gold));
        }
        row.row.setContentDescription(
                context.getString(
                        R.string.two_facts,
                        context.getString(
                                R.string.two_facts,
                                context.getString(R.string.night, entry.night()),
                                context.getString(MoonCell.name(entry.state()))),
                        nothing ? words.day(date) : row.until.getText()));
        row.row.setOnClickListener(view -> choose(chosen == entry.night() ? 0 : entry.night()));
        return row.getRoot();
    }

    /** Shows the row of a night that was opened with its moon. */
    private void reveal(int night) {
        View row = views.list.getChildAt(night - 1);
        row.post(() ->
                row.requestRectangleOnScreen(new Rect(0, 0, row.getWidth(), row.getHeight())));
    }

    /** Opens one night and closes the other. 0 closes both. */
    private void choose(int night) {
        chosen = night;
        for (int i = 0; i < views.nights.getChildCount(); i++) {
            views.nights.getChildAt(i).setSelected(i + 1 == night);
        }
        Schedule.Entry next = state.schedule().nextEntry();
        boolean canPray =
                state.khatma().status() == Khatma.Status.ACTIVE
                        && next != null
                        && !next.verses().isEmpty()
                        && (night == 0 || night == next.night());
        views.pray.setVisibility(canPray ? View.VISIBLE : View.GONE);
        ViewGroup before = (ViewGroup) detail.getRoot().getParent();
        if (before != null) {
            before.removeView(detail.getRoot());
        }
        if (night != 0) {
            showDetail(state.schedule().nights().get(night - 1));
            // Between the row and the line under it.
            ((ViewGroup) views.list.getChildAt(night - 1)).addView(detail.getRoot(), 1);
        }
    }

    private void showDetail(Schedule.Entry entry) {
        Words words = new Words(screen);
        int night = entry.night();
        Night verses = entry.verses();
        boolean recited = entry.state() == Schedule.State.RECITED;
        boolean nothing = verses == null || verses.isEmpty();
        detail.day.setText(words.day(state.dateOf(night)));
        detail.range.setVisibility(nothing ? View.GONE : View.VISIBLE);
        detail.facts.setVisibility(nothing ? View.GONE : View.VISIBLE);
        if (!nothing) {
            detail.range.setText(words.range(state.index(), verses));
            words.showPages(detail.pages, state.index(), verses);
        }
        showMinutes(night);
        boolean canLog =
                !state.isExample()
                        && !paused()
                        && entry.state() != Schedule.State.LATER
                        && entry.state() != Schedule.State.FREE;
        detail.log.setVisibility(canLog ? View.VISIBLE : View.GONE);
        detail.log.setText(recited ? R.string.khatma_edit : R.string.night_log);
        detail.log.setIconResource(recited ? R.drawable.ic_edit : R.drawable.ic_check);
        int start = verses == null ? 0 : verses.start();
        showRakaat(start, nothing ? List.of() : verses.rakaaEnds());
        if (recited) {
            screen.load(
                    () -> app.khatmas().rakaaEnds(userId, khatmaId, night),
                    ends -> {
                        if (chosen == night) {
                            showRakaat(start, ends);
                        }
                    });
        }
    }

    private void showMinutes(int night) {
        detail.minutes.setVisibility(View.GONE);
        for (NightLog log : state.logs()) {
            if (log.night() == night && log.minutes() != null) {
                detail.minutes.setText(
                        new Words(screen).duration(Duration.ofMinutes(log.minutes())));
                detail.minutes.setVisibility(View.VISIBLE);
            }
        }
    }

    private void showRakaat(int start, List<Integer> ends) {
        new Words(screen).showRakaat(detail.rakaat, ends.size());
        detail.arches.setVisibility(ends.isEmpty() ? View.GONE : View.VISIBLE);
        Arches.show(detail.arches, state.index(), start, ends);
    }

    /** Empty for a khatma recited alone. */
    private void showPeople(List<Progress> people) {
        views.people.removeAllViews();
        views.people.setVisibility(people.isEmpty() ? View.GONE : View.VISIBLE);
        Words words = new Words(screen);
        for (Progress person : people) {
            ItemProgressBinding row =
                    ItemProgressBinding.inflate(
                            LayoutInflater.from(views.getRoot().getContext()), views.people, false);
            row.initial.setText(Words.initial(person.name()));
            row.name.setText(person.name());
            row.progress.setProgress(person.percent());
            row.percent.setText(words.percent(person.percent()));
            views.people.addView(row.getRoot());
        }
    }

    private boolean onAction(MenuItem item) {
        if (state == null) {
            return true; // Still loading.
        }
        if (item.getItemId() == R.id.edit) {
            KhatmaFormActivity.edit(screen, khatmaId);
        } else if (item.getItemId() == R.id.share) {
            screen.load(
                    () -> PlanFile.write(screen, state),
                    file -> screen.startActivity(PlanFile.share(screen, file)));
        } else if (item.getItemId() == R.id.pause) {
            boolean pause = !paused();
            screen.load(
                    () -> {
                        app.khatmas().setPaused(userId, khatmaId, pause);
                        return read();
                    },
                    loaded -> {
                        show(loaded);
                        onChanged.run();
                    });
        } else if (item.getItemId() == R.id.delete) {
            Ask.confirm(
                    screen,
                    screen.getString(R.string.khatma_delete_title, state.khatma().name()),
                    R.string.khatma_delete_body,
                    R.string.delete,
                    this::delete);
        }
        return true;
    }

    private void delete() {
        screen.load(
                () -> {
                    app.khatmas().delete(userId, khatmaId);
                    return true;
                },
                done -> {
                    Toast.makeText(screen, R.string.khatma_deleted, Toast.LENGTH_SHORT).show();
                    onGone.run();
                });
    }
}
