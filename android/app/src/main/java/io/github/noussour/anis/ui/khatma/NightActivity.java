package io.github.noussour.anis.ui.khatma;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.databinding.ActivityNightBinding;
import io.github.noussour.anis.databinding.ItemRakaaBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.KhatmaForm;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.NightForm;
import io.github.noussour.anis.domain.NightLog;
import io.github.noussour.anis.domain.Problem;
import io.github.noussour.anis.domain.Schedule;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.MemberScreen;
import io.github.noussour.anis.ui.Words;
import java.util.ArrayList;
import java.util.List;

/** One night: where each rak'a stops, and the form that saves what was really recited. */
public class NightActivity extends MemberScreen {
    private static final String KHATMA_ID = "khatmaId";
    private static final String NIGHT = "night";
    private static final String SURAH = "surah";

    private ActivityNightBinding views;
    private long khatmaId;
    private int night;
    private long userId;
    private Bundle restored;
    private NightState state;

    private record NightState(KhatmaState khatma, List<Integer> confirmedRakaat) {}

    static void open(Context from, long khatmaId, int night) {
        from.startActivity(
                new Intent(from, NightActivity.class)
                        .putExtra(KHATMA_ID, khatmaId)
                        .putExtra(NIGHT, night));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Null until the lists were filled once: before that, the fields hold nothing to keep.
        restored =
                savedInstanceState != null && savedInstanceState.containsKey(SURAH)
                        ? savedInstanceState
                        : null;
        khatmaId = getIntent().getLongExtra(KHATMA_ID, 0);
        night = getIntent().getIntExtra(NIGHT, 1);
        views = ActivityNightBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        views.toolbar.setTitle(getString(R.string.night, night));
        views.submit.setEnabled(false);
        views.submit.setOnClickListener(view -> submit());
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (this.state != null) {
            state.putInt(SURAH, views.surah.getSelectedItemPosition());
        }
    }

    @Override
    protected void onAccount(Account account) {
        userId = account.id();
        if (state != null) {
            return; // Keep what the person is typing.
        }
        load(
                () -> {
                    KhatmaState khatma = KhatmaState.read(app, userId, khatmaId);
                    return khatma == null
                            ? null
                            : new NightState(
                                    khatma, app.khatmas().rakaaEnds(userId, khatmaId, night));
                },
                this::show);
    }

    private void show(NightState newState) {
        if (newState == null) {
            finish();
            return;
        }
        state = newState;
        KhatmaState khatma = state.khatma();
        Words words = new Words(this);
        views.date.setText(words.day(khatma.dateOf(night)));
        Schedule.Entry entry = khatma.schedule().nights().get(night - 1);
        Night verses = entry.verses();
        if (verses != null && !verses.isEmpty()) {
            boolean recited = entry.state() == Schedule.State.RECITED;
            views.verses.setVisibility(View.VISIBLE);
            views.kind.setText(recited ? R.string.night_recited : R.string.night_planned);
            views.range.setText(words.range(khatma.index(), verses.start(), verses.end()));
            views.pages.setText(words.pages(khatma.index(), verses.start(), verses.end()));
            showRakaat(recited ? state.confirmedRakaat() : verses.rakaaEnds());
        }

        List<String> surahs = new ArrayList<>();
        for (Surah surah : khatma.index().surahs()) {
            surahs.add(words.number(surah.number()) + "  " + words.surah(surah));
        }
        // Proposes what was logged, then what was planned, then where the night starts.
        NightForm limits = NightForm.of(khatma.khatma(), khatma.logs(), night);
        int proposed = Math.max(verses == null ? limits.start() : verses.end(), 1);
        Surah surah = khatma.index().surahOf(proposed);
        Fields.fill(
                views.surah,
                surahs,
                restored == null ? surah.number() - 1 : restored.getInt(SURAH));
        if (restored == null) {
            views.verse.setText(words.number(khatma.index().numberOf(proposed)));
            for (NightLog log : khatma.logs()) {
                if (log.night() == night && log.minutes() != null) {
                    views.minutes.setText(words.number(log.minutes()));
                }
            }
        }
        views.submit.setEnabled(true);
    }

    private void showRakaat(List<Integer> ends) {
        Words words = new Words(this);
        views.rakaatTitle.setVisibility(ends.isEmpty() ? View.GONE : View.VISIBLE);
        views.rakaat.removeAllViews();
        for (int i = 0; i < ends.size(); i++) {
            ItemRakaaBinding row =
                    ItemRakaaBinding.inflate(getLayoutInflater(), views.rakaat, false);
            row.rakaa.setText(getString(R.string.rakaa, i + 1));
            row.stop.setText(words.placeTo(state.khatma().index(), Math.max(ends.get(i), 1)));
            views.rakaat.addView(row.getRoot());
        }
    }

    private void submit() {
        KhatmaState khatma = state.khatma();
        Surah surah = khatma.index().surahs().get(views.surah.getSelectedItemPosition());
        int end = surah.endOf(KhatmaForm.number(Fields.text(views.verse)));
        Problem badEnd = NightForm.of(khatma.khatma(), khatma.logs(), night).checkEnd(end);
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
        // Rak'at confirmed after a prayer stay when only the minutes change.
        List<Integer> rakaat = state.confirmedRakaat();
        boolean sameEnd = !rakaat.isEmpty() && rakaat.get(rakaat.size() - 1) == end;
        views.submit.setEnabled(false);
        load(
                () -> {
                    app.khatmas()
                            .logNight(
                                    userId,
                                    khatmaId,
                                    night,
                                    end,
                                    minutes,
                                    sameEnd ? rakaat : List.of());
                    return true;
                },
                done -> {
                    Toast.makeText(this, R.string.night_saved, Toast.LENGTH_SHORT).show();
                    finish();
                });
    }

    @Override
    protected void onFailure(Exception e) {
        views.submit.setEnabled(state != null);
        super.onFailure(e);
    }
}
