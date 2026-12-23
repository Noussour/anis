package io.github.noussour.anis.ui.khatma;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Toast;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityKhatmaBinding;
import io.github.noussour.anis.databinding.HeaderKhatmaBinding;
import io.github.noussour.anis.databinding.ItemProgressBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.Khatma;
import io.github.noussour.anis.domain.Progress;
import io.github.noussour.anis.domain.Schedule;
import io.github.noussour.anis.ui.Ask;
import io.github.noussour.anis.ui.MemberScreen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.tarawih.PrepareActivity;
import java.util.List;

/** One khatma: the next night, then every night with what was planned or recited. */
public class KhatmaActivity extends MemberScreen {
    private static final String KHATMA_ID = "khatmaId";

    /** Small changes come from cutting at natural places, not from the person. */
    private static final int LOAD_CHANGE_WORTH_SAYING = 3;

    private ActivityKhatmaBinding views;
    private HeaderKhatmaBinding header;
    private long khatmaId;
    private long userId;
    private KhatmaState state;

    public static void open(Context from, long khatmaId) {
        from.startActivity(new Intent(from, KhatmaActivity.class).putExtra(KHATMA_ID, khatmaId));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        khatmaId = getIntent().getLongExtra(KHATMA_ID, 0);
        views = ActivityKhatmaBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        header = HeaderKhatmaBinding.inflate(getLayoutInflater(), views.nights, false);
        views.nights.addHeaderView(header.getRoot(), null, false);
        views.nights.setVisibility(View.INVISIBLE);
        views.nights.setOnItemClickListener(this::openNight);
        views.toolbar.setOnMenuItemClickListener(this::onAction);
        header.changeNights.setOnClickListener(view -> KhatmaFormActivity.edit(this, khatmaId));
        header.pray.setOnClickListener(view -> PrepareActivity.open(this, khatmaId));
        header.log.setOnClickListener(
                view -> NightActivity.open(this, khatmaId, state.schedule().next()));
    }

    @Override
    protected void onAccount(Account account) {
        userId = account.id();
        load(() -> KhatmaState.read(app, userId, khatmaId), this::show);
        load(
                () ->
                        app.khatmas().find(userId, khatmaId) == null
                                ? List.<Progress>of()
                                : app.khatmas().people(userId, khatmaId),
                this::showPeople);
    }

    /** Empty for a khatma recited alone. */
    private void showPeople(List<Progress> people) {
        header.people.setVisibility(people.isEmpty() ? View.GONE : View.VISIBLE);
        int title = 1;
        header.peopleRows.removeViews(title, header.peopleRows.getChildCount() - title);
        Words words = new Words(this);
        for (Progress person : people) {
            ItemProgressBinding row =
                    ItemProgressBinding.inflate(getLayoutInflater(), header.peopleRows, false);
            row.name.setText(person.name());
            row.progress.setProgress(person.percent());
            row.percent.setText(words.percent(person.percent()));
            header.peopleRows.addView(row.getRoot());
        }
    }

    private void show(KhatmaState newState) {
        if (newState == null) {
            finish(); // Deleted, or the person left the group.
            return;
        }
        boolean first = state == null;
        state = newState;
        Khatma khatma = state.khatma();
        views.toolbar.setTitle(khatma.name());
        views.toolbar.setSubtitle(khatma.isGroup() ? khatma.groupName() : null);
        // AC-007-1. The repository checks again.
        for (int id : new int[] {R.id.edit, R.id.delete}) {
            views.toolbar.getMenu().findItem(id).setVisible(khatma.editable());
        }
        MenuItem pause = views.toolbar.getMenu().findItem(R.id.pause);
        pause.setVisible(khatma.editable() && khatma.status() != Khatma.Status.FINISHED);
        pause.setTitle(paused() ? R.string.khatma_resume : R.string.khatma_pause);
        showHeader();
        int top = views.nights.getFirstVisiblePosition();
        views.nights.setAdapter(new NightAdapter(state));
        views.nights.setSelection(first ? 0 : top);
        views.nights.setVisibility(View.VISIBLE);
    }

    private boolean paused() {
        return state.khatma().status() == Khatma.Status.PAUSED;
    }

    private void showHeader() {
        Khatma khatma = state.khatma();
        Schedule schedule = state.schedule();
        Schedule.Entry next = schedule.nextEntry();
        Words words = new Words(this);
        boolean open = next != null && !paused();
        header.label.setVisibility(open ? View.VISIBLE : View.GONE);
        header.pray.setVisibility(open && !next.verses().isEmpty() ? View.VISIBLE : View.GONE);
        header.log.setVisibility(open ? View.VISIBLE : View.GONE);
        if (open) {
            header.label.setText(getString(R.string.night_of, next.night(), khatma.nights()));
            header.title.setText(
                    words.range(state.index(), next.verses().start(), next.verses().end()));
            header.body.setText(
                    words.pages(state.index(), next.verses().start(), next.verses().end()));
        } else if (paused()) {
            header.title.setText(R.string.khatma_paused_title);
            header.body.setText(R.string.khatma_paused_body);
        } else if (schedule.position() >= khatma.target()) {
            header.title.setText(R.string.khatma_finished_title);
            header.body.setText(words.range(state.index(), khatma.start(), khatma.target()));
        } else {
            header.title.setText(R.string.khatma_over_title);
            header.body.setText(R.string.khatma_over_body);
        }
        header.progress.setProgress(khatma.percent());
        header.progressText.setText(
                getString(
                        R.string.two_facts,
                        getString(
                                R.string.verses_done,
                                khatma.position() - khatma.start(),
                                khatma.target() - khatma.start()),
                        words.percent(khatma.percent())));

        int change = schedule.loadChange();
        boolean say = open && Math.abs(change) >= LOAD_CHANGE_WORTH_SAYING;
        header.loadChange.setVisibility(say ? View.VISIBLE : View.GONE);
        header.changeNights.setVisibility(say && khatma.editable() ? View.VISIBLE : View.GONE);
        header.loadChange.setText(
                getString(
                        change > 0 ? R.string.khatma_heavier : R.string.khatma_lighter,
                        words.percent(Math.abs(change))));
        boolean hasNote = khatma.note() != null && !khatma.note().isEmpty();
        header.note.setVisibility(hasNote ? View.VISIBLE : View.GONE);
        header.note.setText(khatma.note());
    }

    private void openNight(AdapterView<?> list, View row, int position, long night) {
        NightActivity.open(this, khatmaId, (int) night);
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
                        return KhatmaState.read(app, userId, khatmaId);
                    },
                    this::show);
        } else if (item.getItemId() == R.id.delete) {
            confirmDeletion();
        }
        return true;
    }

    private void confirmDeletion() {
        Ask.confirm(
                this,
                getString(R.string.khatma_delete_title, state.khatma().name()),
                R.string.khatma_delete_body,
                R.string.delete,
                this::delete);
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
