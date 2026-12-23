package io.github.noussour.anis.ui.tarawih;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Toast;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.databinding.ActivitySummaryBinding;
import io.github.noussour.anis.domain.KhatmaForm;
import io.github.noussour.anis.domain.NightForm;
import io.github.noussour.anis.domain.PrayerDraft;
import io.github.noussour.anis.domain.PrayerText;
import io.github.noussour.anis.domain.Problem;
import io.github.noussour.anis.ui.Ask;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.khatma.KhatmaState;
import java.util.ArrayList;
import java.util.List;

/** After the prayer: the person confirms or corrects the estimate, then saves it (FR-057). */
public class SummaryActivity extends Screen {
    private static final String USER_ID = "userId";
    private static final String RAKAAT = "rakaat";
    private static final String SURAH = "surah";

    private ActivitySummaryBinding views;
    private Bundle restored;
    private PrayerDraft draft;
    private PrayerText text;
    private KhatmaState khatma;

    public static void open(Context from, long userId) {
        from.startActivity(new Intent(from, SummaryActivity.class).putExtra(USER_ID, userId));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Null until the lists were filled once: before that, the fields hold nothing to keep.
        restored =
                savedInstanceState != null && savedInstanceState.containsKey(SURAH)
                        ? savedInstanceState
                        : null;
        draft = app.drafts().read(getIntent().getLongExtra(USER_ID, 0));
        if (draft == null) {
            finish();
            return;
        }
        text = new PrayerText(draft.verses());
        views = ActivitySummaryBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        views.back.setOnClickListener(view -> {
            TarawihActivity.open(this, draft.userId());
            finish();
        });
        views.discard.setOnClickListener(view -> askToDiscard());
        views.submit.setEnabled(false);
        load(this::read, this::show);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (khatma != null) {
            state.putInt(RAKAAT, views.rakaat.getSelectedItemPosition());
            state.putInt(SURAH, views.surah.getSelectedItemPosition());
        }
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
        Words words = new Words(this);
        views.night.setText(getString(R.string.night_of, draft.night(), khatma.khatma().nights()));
        views.submit.setEnabled(true);
        if (draft.isExample()) {
            views.form.setVisibility(View.GONE);
            views.discard.setVisibility(View.GONE);
            views.body.setText(R.string.summary_guest);
            views.submit.setText(R.string.summary_done);
            views.submit.setOnClickListener(view -> close());
            return;
        }
        views.submit.setOnClickListener(view -> submit());
        List<String> numbers = new ArrayList<>();
        for (int rakaat = 0; rakaat <= text.rakaat(); rakaat++) {
            numbers.add(words.number(rakaat));
        }
        List<String> surahs = new ArrayList<>();
        for (Surah surah : khatma.index().surahs()) {
            surahs.add(words.number(surah.number()) + "  " + words.surah(surah));
        }
        int rakaat = restored == null ? draft.rakaat() : restored.getInt(RAKAAT);
        Fields.fill(views.rakaat, numbers, rakaat);
        Fields.fill(views.surah, surahs, restored == null ? 0 : restored.getInt(SURAH));
        if (restored == null) {
            propose(rakaat);
            views.minutes.setText(words.number(draft.minutes()));
        }
        views.rakaat.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
                    private int shown = rakaat;

                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent, View view, int position, long id) {
                        if (position != shown) { // The first call only repeats the selection.
                            shown = position;
                            propose(position);
                        }
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parent) {}
                });
    }

    /** Proposes the verse where this many rak'at stop in the plan. */
    private void propose(int rakaat) {
        int verse = Math.max(text.endAfter(rakaat), 1);
        views.surah.setSelection(khatma.index().surahOf(verse).number() - 1);
        views.verse.setText(new Words(this).number(khatma.index().numberOf(verse)));
    }

    private void submit() {
        int rakaat = views.rakaat.getSelectedItemPosition();
        Surah surah = khatma.index().surahs().get(views.surah.getSelectedItemPosition());
        int end = surah.endOf(KhatmaForm.number(Fields.text(views.verse)));
        if (rakaat == 0) {
            askToDiscard();
            return;
        }
        Problem badEnd = NightForm.of(khatma.khatma(), khatma.logs(), draft.night()).checkEnd(end);
        Problem badMinutes = NightForm.checkMinutes(Fields.text(views.minutes));
        Words words = new Words(this);
        views.verseLayout.setError(badEnd == null ? null : words.problem(badEnd));
        views.minutesLayout.setError(badMinutes == null ? null : words.problem(badMinutes));
        if (badEnd != null || badMinutes != null) {
            (badEnd != null ? views.verseLayout : views.minutesLayout).requestFocus();
            return;
        }
        String minutesText = Fields.text(views.minutes).trim();
        Integer minutes = minutesText.isEmpty() ? null : KhatmaForm.number(minutesText);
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
                                    text.confirmed(rakaat, end));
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
