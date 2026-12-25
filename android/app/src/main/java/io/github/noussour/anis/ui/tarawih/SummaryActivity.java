package io.github.noussour.anis.ui.tarawih;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivitySummaryBinding;
import io.github.noussour.anis.databinding.ItemArchBinding;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.NightForm;
import io.github.noussour.anis.domain.PrayerDraft;
import io.github.noussour.anis.domain.PrayerText;
import io.github.noussour.anis.ui.Ask;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.khatma.KhatmaState;
import java.util.List;

/**
 * After the prayer, or the reading of a day: the person confirms or corrects the estimate, then
 * saves it (FR-057).
 */
public class SummaryActivity extends Screen {
    private static final String USER_ID = "userId";
    private static final String RAKAAT = "rakaat";

    private ActivitySummaryBinding views;
    private PrayerDraft draft;
    private PrayerText text;
    private KhatmaState khatma;

    /** How many rak'at the person says they prayed. */
    private int rakaat;

    public static void open(Context from, long userId) {
        from.startActivity(new Intent(from, SummaryActivity.class).putExtra(USER_ID, userId));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        draft = app.drafts().read(getIntent().getLongExtra(USER_ID, 0));
        if (draft == null) {
            finish();
            return;
        }
        text = new PrayerText(draft.verses());
        rakaat = savedInstanceState == null ? draft.rakaat() : savedInstanceState.getInt(RAKAAT);
        views = ActivitySummaryBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        views.toolbar.setTitle(
                draft.verses().isChosen()
                        ? getString(R.string.verses_title)
                        : new Words(this).part(draft.kind(), draft.night()));
        views.toolbar.getMenu().findItem(R.id.discard).setVisible(!draft.isExample());
        views.toolbar.setOnMenuItemClickListener(item -> {
            askToDiscard();
            return true;
        });
        views.minutes.setWords(new Words(this)::minutes);
        views.minutes.setValue(draft.minutes());
        if (draft.kind() == KhatmaKind.TARAWIH && !draft.verses().isChosen()) {
            showArches();
        } else {
            views.rakaatCount.setVisibility(View.GONE);
            views.arches.setVisibility(View.GONE);
            views.form.removeView(views.lastVerse);
            views.lastVerse.setVisibility(View.GONE);
            views.recited.addView(views.lastVerse);
        }
        views.back.setOnClickListener(view -> {
            TarawihActivity.open(this, draft.userId());
            finish();
        });
        views.submit.setEnabled(false);
        load(this::read, this::show);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt(RAKAAT, rakaat);
    }

    /** Returns null when the khatma was deleted after the prayer. */
    private KhatmaState read() throws Exception {
        if (draft.isExample()) {
            return KhatmaState.example(app);
        }
        return KhatmaState.read(app, draft.userId(), draft.khatmaId());
    }

    private void show(KhatmaState newKhatma) {
        if (newKhatma == null) {
            close(); // Nothing can be saved in a khatma that was deleted.
            return;
        }
        khatma = newKhatma;
        if (draft.isExample()) {
            views.notSaved.setText(
                    draft.verses().isChosen() ? R.string.verses_not_saved : R.string.summary_guest);
            views.notSaved.setVisibility(View.VISIBLE);
            views.submit.setText(R.string.summary_done);
            views.submit.setEnabled(true);
            views.submit.setOnClickListener(view -> close());
            return;
        }
        boolean daily = draft.kind() == KhatmaKind.DAILY;
        NightForm limits = NightForm.of(khatma.khatma(), khatma.logs(), draft.night());
        views.verse.show(khatma.index(), limits, daily ? draft.readUntil() : text.endAfter(rakaat));
        views.lastVerse.setVisibility(View.VISIBLE);
        views.form.setVisibility(View.VISIBLE);
        views.submit.setEnabled(daily || rakaat > 0);
        views.submit.setOnClickListener(view -> submit());
    }

    /** One arch for each rak'a. A tap says how many were prayed. */
    private void showArches() {
        Words words = new Words(this);
        for (int number = 1; number <= text.rakaat(); number++) {
            int tapped = number;
            TextView arch =
                    ItemArchBinding.inflate(getLayoutInflater(), views.arches, false).getRoot();
            arch.setText(words.number(number));
            arch.setContentDescription(getString(R.string.rakaa, number));
            // A second tap on the last arch takes it away.
            arch.setOnClickListener(view -> choose(tapped == rakaat ? tapped - 1 : tapped));
            views.arches.addView(arch);
        }
        colourArches();
    }

    private void colourArches() {
        views.rakaatCount.setText(getString(R.string.rakaat_count, rakaat));
        for (int i = 0; i < views.arches.getChildCount(); i++) {
            views.arches.getChildAt(i).setSelected(i < rakaat);
        }
    }

    /** Proposes the verse where this many rak'at stop in the plan. */
    private void choose(int newRakaat) {
        rakaat = newRakaat;
        colourArches();
        if (khatma != null && !draft.isExample()) {
            views.verse.select(text.endAfter(rakaat));
            views.submit.setEnabled(rakaat > 0);
        }
    }

    private void submit() {
        int end = views.verse.verse();
        Integer minutes = views.minutes.value() == 0 ? null : views.minutes.value();
        boolean daily = draft.kind() == KhatmaKind.DAILY;
        List<Integer> ends = daily ? List.of() : text.confirmed(rakaat, end);
        views.submit.setEnabled(false);
        load(
                () -> {
                    app.khatmas()
                            .logNight(
                                    draft.userId(),
                                    draft.khatmaId(),
                                    draft.night(),
                                    end,
                                    minutes,
                                    ends);
                    return true;
                },
                done -> {
                    Toast.makeText(this, R.string.night_saved, Toast.LENGTH_SHORT).show();
                    close();
                });
    }

    private void askToDiscard() {
        Ask.confirm(
                this,
                getString(R.string.summary_discard_title),
                R.string.summary_discard_body,
                R.string.summary_discard,
                this::close);
    }

    private void close() {
        app.drafts().clear(draft.userId());
        finish();
    }

    @Override
    protected void onFailure(Exception e) {
        views.submit.setEnabled(khatma != null);
        super.onFailure(e);
    }
}
