package io.github.noussour.anis.ui.khatma;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;
import androidx.annotation.DrawableRes;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityKhatmaBinding;
import io.github.noussour.anis.databinding.ItemProgressBinding;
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
import java.util.List;

/** One khatma: its month as a sky, then the night chosen in it. A guest sees the example plan. */
public class KhatmaActivity extends Screen {
    private static final String KHATMA_ID = "khatmaId";
    private static final String CHOSEN = "chosen";

    /** Small changes come from cutting at natural places, not from the person. */
    private static final int LOAD_CHANGE_WORTH_SAYING = 3;

    private ActivityKhatmaBinding views;
    private long khatmaId;
    private long userId;
    private KhatmaState state;

    /** Number of the night whose details are shown, 0 until the plan is read. */
    private int chosen;

    private record Loaded(long userId, KhatmaState state, List<Progress> people) {}

    /** {@code khatmaId} is 0 for the example plan. */
    public static void open(Context from, long khatmaId) {
        from.startActivity(new Intent(from, KhatmaActivity.class).putExtra(KHATMA_ID, khatmaId));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        khatmaId = getIntent().getLongExtra(KHATMA_ID, 0);
        chosen = savedInstanceState == null ? 0 : savedInstanceState.getInt(CHOSEN);
        views = ActivityKhatmaBinding.inflate(getLayoutInflater());
        LargeText.stack(views.facts);
        showSky(views.getRoot(), views.toolbar, views.bottom);
        views.toolbar.setOnMenuItemClickListener(this::onAction);
        views.pray.setOnClickListener(view -> PrepareActivity.open(this, khatmaId));
        views.log.setOnClickListener(view -> NightActivity.open(this, khatmaId, chosen));
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt(CHOSEN, chosen);
    }

    @Override
    protected void onResume() {
        super.onResume();
        load(this::read, this::show);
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
            finish(); // Deleted, or the person left the group.
            return;
        }
        userId = loaded.userId();
        state = loaded.state();
        Khatma khatma = state.khatma();
        views.toolbar.setTitle(
                state.isExample() ? getString(R.string.home_example) : khatma.name());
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
        views.content.setVisibility(View.VISIBLE);
    }

    private boolean paused() {
        return state.khatma().status() == Khatma.Status.PAUSED;
    }

    private void showStatus() {
        int change = state.schedule().loadChange();
        switch (state.khatma().status()) {
            case PAUSED -> showStatus(getString(R.string.status_paused), R.drawable.ic_pause);
            case FINISHED -> showStatus(getString(R.string.status_finished), R.drawable.ic_check);
            case ACTIVE -> {
                views.status.setVisibility(View.GONE);
                if (Math.abs(change) >= LOAD_CHANGE_WORTH_SAYING) {
                    String signed =
                            (change > 0 ? "+" : "−") + new Words(this).percent(Math.abs(change));
                    showStatus(getString(R.string.khatma_load, signed), R.drawable.ic_quran);
                }
            }
        }
    }

    private void showStatus(String text, @DrawableRes int icon) {
        views.status.setText(text);
        views.status.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
        views.status.setVisibility(View.VISIBLE);
    }

    private void showMonth() {
        Schedule schedule = state.schedule();
        views.nights.removeAllViews();
        for (Schedule.Entry entry : schedule.nights()) {
            Moon moon = Moon.ofEvening(state.dateOf(entry.night()));
            MoonCell cell = new MoonCell(this, entry.night(), entry.state(), moon);
            cell.setOnClickListener(view -> choose(entry.night()));
            views.nights.addView(cell);
        }
        int count = schedule.nights().size();
        int first = schedule.next() == 0 ? count : schedule.next();
        choose(chosen == 0 || chosen > count ? first : chosen);
    }

    private void choose(int night) {
        chosen = night;
        for (int i = 0; i < views.nights.getChildCount(); i++) {
            views.nights.getChildAt(i).setSelected(i + 1 == night);
        }
        Words words = new Words(this);
        Schedule.Entry entry = state.schedule().nights().get(night - 1);
        Night verses = entry.verses();
        boolean recited = entry.state() == Schedule.State.RECITED;
        boolean active = state.khatma().status() == Khatma.Status.ACTIVE;
        boolean nothing = verses == null || verses.isEmpty();
        views.day.setText(
                getString(
                        R.string.two_facts,
                        getString(R.string.night, night),
                        words.day(state.dateOf(night))));
        views.facts.setVisibility(nothing ? View.GONE : View.VISIBLE);
        if (nothing) {
            views.range.setText(
                    verses == null
                            ? getString(MoonCell.name(entry.state()))
                            : getString(R.string.night_nothing));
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
        showRakaat(nothing ? List.of() : verses.rakaaEnds());
        if (recited) {
            load(
                    () -> app.khatmas().rakaaEnds(userId, khatmaId, night),
                    ends -> {
                        if (chosen == night) {
                            showRakaat(ends);
                        }
                    });
        }
    }

    private void showMinutes(int night) {
        views.minutes.setVisibility(View.GONE);
        for (NightLog log : state.logs()) {
            if (log.night() == night && log.minutes() != null) {
                views.minutes.setText(new Words(this).duration(Duration.ofMinutes(log.minutes())));
                views.minutes.setVisibility(View.VISIBLE);
            }
        }
    }

    private void showRakaat(List<Integer> ends) {
        new Words(this).showRakaat(views.rakaat, ends.size());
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
        Words words = new Words(this);
        for (Progress person : people) {
            ItemProgressBinding row =
                    ItemProgressBinding.inflate(getLayoutInflater(), views.people, false);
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
            KhatmaFormActivity.edit(this, khatmaId);
        } else if (item.getItemId() == R.id.share) {
            load(
                    () -> PlanFile.write(this, state),
                    file -> startActivity(PlanFile.share(this, file)));
        } else if (item.getItemId() == R.id.pause) {
            boolean pause = !paused();
            load(
                    () -> {
                        app.khatmas().setPaused(userId, khatmaId, pause);
                        return read();
                    },
                    this::show);
        } else if (item.getItemId() == R.id.delete) {
            Ask.confirm(
                    this,
                    getString(R.string.khatma_delete_title, state.khatma().name()),
                    R.string.khatma_delete_body,
                    R.string.delete,
                    this::delete);
        }
        return true;
    }

    private void delete() {
        load(
                () -> {
                    app.khatmas().delete(userId, khatmaId);
                    return true;
                },
                done -> {
                    Toast.makeText(this, R.string.khatma_deleted, Toast.LENGTH_SHORT).show();
                    finish();
                });
    }
}
