package io.github.noussour.anis.ui.khatma;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;
import androidx.annotation.DrawableRes;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityKhatmaBinding;
import io.github.noussour.anis.databinding.ItemNightAfterBinding;
import io.github.noussour.anis.databinding.ItemProgressBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.Khatma;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.Moon;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.NightLog;
import io.github.noussour.anis.domain.Progress;
import io.github.noussour.anis.domain.Schedule;
import io.github.noussour.anis.ui.Ask;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.Room;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.sky.MoonCell;
import io.github.noussour.anis.ui.tarawih.PrepareActivity;
import java.time.Duration;
import java.util.List;

/**
 * One khatma: a month of it as a sky, then the night or the day chosen in it. It fills its own
 * screen, or a part of the list of khatmas in a wide window.
 */
final class KhatmaPane {
    /** Small changes come from cutting at natural places, not from the person. */
    private static final int LOAD_CHANGE_WORTH_SAYING = 3;

    /** A longer plan is shown one month at a time, so what was chosen stays close to its moon. */
    private static final int MONTH = 30;

    /** A week in a row beside the night, and three rows of ten above it in a wide window. */
    private static final int WEEK = 7;

    private static final int TEN = 10;

    /** Enough to see what comes. The moons show the others. */
    private static final int AFTER = 2;

    private final Screen screen;
    private final App app;
    private final ActivityKhatmaBinding views;
    private final Runnable onGone;
    private final Runnable onChanged;
    private long khatmaId;
    private long userId;
    private KhatmaState state;

    /** Number of the night whose details are shown, 0 until the plan is read. */
    private int chosen;

    /** Number of the first night on the screen. */
    private int first;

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
        LargeText.stack(views.facts);
        LargeText.stack(views.night);
        LargeText.pair(views.arches);
        Context room = views.getRoot().getContext(); // Beside a list, only what the list leaves.
        if (!Room.isLow(room)) {
            boolean high = Room.isTall(room) || views.panes.isBeside();
            views.nights.setMaxColumns(high ? WEEK : TEN);
        }
        views.toolbar.setOnMenuItemClickListener(this::onAction);
        views.pray.setOnClickListener(view -> PrepareActivity.open(screen, khatmaId));
        views.earlier.setOnClickListener(view -> showMonth(first - MONTH));
        views.later.setOnClickListener(view -> showMonth(first + MONTH));
        views.log.setOnClickListener(view -> NightActivity.open(screen, khatmaId, chosen));
    }

    int chosen() {
        return chosen;
    }

    /** {@code khatmaId} is 0 for the example plan. {@code night} is 0 for the one of today. */
    void open(long khatmaId, int night) {
        this.khatmaId = khatmaId;
        chosen = night;
        refresh();
    }

    /** Reads the khatma again and keeps the chosen night. */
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

        boolean daily = khatma.kind() == KhatmaKind.DAILY;
        views.pray.setText(daily ? R.string.home_read : R.string.home_pray);
        views.pray.setIconResource(daily ? R.drawable.ic_quran : R.drawable.ic_arch);
        showStatus();
        int count = state.schedule().nights().size();
        if (chosen == 0 || chosen > count) {
            chosen = state.schedule().next() == 0 ? count : state.schedule().next();
        }
        showMonth(chosen - (chosen - 1) % MONTH);
        choose(chosen);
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
                if (Math.abs(change) < LOAD_CHANGE_WORTH_SAYING) {
                    return;
                }
                if (state.khatma().kind() == KhatmaKind.DAILY) {
                    // After months without reading, a percentage would say nothing.
                    showStatus(pagesLeft(), R.drawable.ic_quran);
                } else {
                    String signed =
                            (change > 0 ? "+" : "−") + new Words(screen).percent(Math.abs(change));
                    showStatus(screen.getString(R.string.khatma_load, signed), R.drawable.ic_quran);
                }
            }
        }
    }

    private String pagesLeft() {
        Schedule schedule = state.schedule();
        Khatma khatma = state.khatma();
        return new Words(screen)
                .pagesEach(
                        khatma.kind(),
                        state.index(),
                        schedule.position(),
                        khatma.target(),
                        schedule.nightsLeft());
    }

    private void showStatus(String text, @DrawableRes int icon) {
        views.status.setText(text);
        views.status.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
        views.status.setVisibility(View.VISIBLE);
    }

    private void showMonth(int first) {
        this.first = first;
        List<Schedule.Entry> nights = state.schedule().nights();
        int last = Math.min(first + MONTH - 1, nights.size());
        views.months.setVisibility(nights.size() > MONTH ? View.VISIBLE : View.GONE);
        views.daysShown.setText(
                screen.getString(R.string.days_shown, new Words(screen).numbers(first, last)));
        views.earlier.setEnabled(first > 1);
        views.later.setEnabled(last < nights.size());
        views.nights.removeAllViews();
        for (Schedule.Entry entry : nights.subList(first - 1, last)) {
            Moon moon = Moon.ofEvening(state.dateOf(entry.night()));
            MoonCell cell =
                    new MoonCell(
                            views.getRoot().getContext(),
                            state.khatma().kind(),
                            entry.night(),
                            entry.state(),
                            moon,
                            views.panes.isBeside());
            cell.setSelected(entry.night() == chosen);
            cell.setOnClickListener(view -> choose(entry.night()));
            views.nights.addView(cell);
        }
    }

    private void choose(int night) {
        chosen = night;
        for (int i = 0; i < views.nights.getChildCount(); i++) {
            views.nights.getChildAt(i).setSelected(first + i == night);
        }
        Words words = new Words(screen);
        Schedule.Entry entry = state.schedule().nights().get(night - 1);
        Night verses = entry.verses();
        boolean recited = entry.state() == Schedule.State.RECITED;
        boolean active = state.khatma().status() == Khatma.Status.ACTIVE;
        boolean nothing = verses == null || verses.isEmpty();
        views.day.setText(
                screen.getString(
                        R.string.two_facts,
                        words.part(state.khatma().kind(), night),
                        words.day(state.dateOf(night))));
        views.facts.setVisibility(nothing ? View.GONE : View.VISIBLE);
        if (nothing) {
            views.range.setText(
                    verses == null
                            ? screen.getString(MoonCell.name(state.khatma().kind(), entry.state()))
                            : screen.getString(R.string.night_nothing));
        } else {
            views.range.setText(words.range(state.index(), verses));
            words.showPages(views.pages, state.index(), verses);
        }
        showMinutes(night);
        boolean canLog =
                !state.isExample()
                        && !paused()
                        && entry.state() != Schedule.State.LATER
                        && entry.state() != Schedule.State.FREE;
        views.log.setVisibility(canLog ? View.VISIBLE : View.GONE);
        views.log.setText(recited ? R.string.khatma_edit : R.string.night_log);
        views.log.setIconResource(recited ? R.drawable.ic_edit : R.drawable.ic_check);
        boolean canPray = active && entry.state() == Schedule.State.NEXT && !nothing;
        views.pray.setVisibility(canPray ? View.VISIBLE : View.GONE);
        showAfter(night);
        showRakaat(nothing ? List.of() : verses.rakaaEnds());
        if (recited) {
            screen.load(
                    () -> app.khatmas().rakaaEnds(userId, khatmaId, night),
                    ends -> {
                        if (chosen == night) {
                            showRakaat(ends);
                        }
                    });
        }
    }

    /** What comes after the chosen night. A tap chooses it, like its moon. */
    private void showAfter(int night) {
        Words words = new Words(screen);
        views.nightsAfter.removeAllViews();
        for (Schedule.Entry entry : state.schedule().nights().subList(night, nightsShown(night))) {
            if (entry.verses() == null || entry.verses().isEmpty()) {
                continue;
            }
            ItemNightAfterBinding row =
                    ItemNightAfterBinding.inflate(
                            LayoutInflater.from(views.getRoot().getContext()),
                            views.nightsAfter,
                            true);
            LargeText.stack(row.getRoot());
            row.number.setText(words.number(entry.night()));
            row.range.setText(words.range(state.index(), entry.verses()));
            row.day.setText(words.shortDay(state.dateOf(entry.night())));
            row.getRoot().setOnClickListener(view -> open(entry.night()));
        }
        boolean any = views.nightsAfter.getChildCount() > 0;
        views.after.setVisibility(any ? View.VISIBLE : View.GONE);
    }

    private int nightsShown(int night) {
        return Math.min(night + AFTER, state.schedule().nights().size());
    }

    /** Also when its moon is in another month. */
    private void open(int night) {
        chosen = night;
        int monthStart = night - (night - 1) % MONTH;
        if (monthStart != first) {
            showMonth(monthStart);
        }
        choose(night);
    }

    private void showMinutes(int night) {
        views.minutes.setVisibility(View.GONE);
        for (NightLog log : state.logs()) {
            if (log.night() == night && log.minutes() != null) {
                views.minutes.setText(
                        new Words(screen).duration(Duration.ofMinutes(log.minutes())));
                views.minutes.setVisibility(View.VISIBLE);
            }
        }
    }

    private void showRakaat(List<Integer> ends) {
        if (state.khatma().kind() == KhatmaKind.DAILY) {
            ends = List.of();
        }
        new Words(screen).showRakaat(views.rakaat, ends.size());
        views.arches.setVisibility(ends.isEmpty() ? View.GONE : View.VISIBLE);
        int start =
                state.schedule().nights().get(chosen - 1).verses() == null
                        ? 0
                        : state.schedule().nights().get(chosen - 1).verses().start();
        Arches.show(views.arches, state.index(), start, ends);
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
