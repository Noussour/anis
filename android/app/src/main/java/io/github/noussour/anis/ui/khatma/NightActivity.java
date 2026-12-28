package io.github.noussour.anis.ui.khatma;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityNightBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.NightForm;
import io.github.noussour.anis.domain.NightLog;
import io.github.noussour.anis.ui.Ask;
import io.github.noussour.anis.ui.MemberScreen;
import io.github.noussour.anis.ui.Words;
import java.util.List;

/** Saves what was really recited in one night or day: the last verse, and how long it took. */
public class NightActivity extends MemberScreen {
    private static final String KHATMA_ID = "khatmaId";
    private static final String NIGHT = "night";

    private ActivityNightBinding views;
    private long khatmaId;
    private int night;
    private long userId;
    private boolean restored;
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
        restored = savedInstanceState != null;
        khatmaId = getIntent().getLongExtra(KHATMA_ID, 0);
        night = getIntent().getIntExtra(NIGHT, 1);
        views = ActivityNightBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        views.toolbar.inflateMenu(R.menu.night);
        views.toolbar.setOnMenuItemClickListener(item -> {
            askToDelete();
            return true;
        });
        views.minutes.setWords(new Words(this)::minutes);
        views.submit.setEnabled(false);
        views.submit.setOnClickListener(view -> submit());
    }

    @Override
    protected void onAccount(Account account) {
        userId = account.id();
        if (state != null) {
            return; // Keep what the person chose.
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
        views.toolbar.setTitle(new Words(this).part(khatma.khatma().kind(), night));
        // Proposes what was logged, then what was planned, then where the night starts.
        Night verses = khatma.schedule().nights().get(night - 1).verses();
        NightForm limits = NightForm.of(khatma.khatma(), khatma.logs(), night);
        int proposed = verses == null ? limits.start() : verses.end();
        views.verse.show(khatma.index(), limits, proposed);
        for (NightLog log : khatma.logs()) {
            if (log.night() == night) {
                views.toolbar.getMenu().findItem(R.id.delete).setVisible(true);
                if (!restored && log.minutes() != null) {
                    views.minutes.setValue(log.minutes());
                }
            }
        }
        views.submit.setEnabled(true);
    }

    private void submit() {
        int end = views.verse.verse();
        Integer minutes = views.minutes.value() == 0 ? null : views.minutes.value();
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

    private void askToDelete() {
        Ask.confirm(
                this,
                getString(R.string.night_delete_title),
                R.string.night_delete_body,
                R.string.delete,
                this::delete);
    }

    private void delete() {
        views.submit.setEnabled(false);
        load(
                () -> {
                    app.khatmas().deleteNight(userId, khatmaId, night);
                    return true;
                },
                done -> {
                    Toast.makeText(this, R.string.night_deleted, Toast.LENGTH_SHORT).show();
                    finish();
                });
    }

    @Override
    protected void onFailure(Exception e) {
        views.submit.setEnabled(state != null);
        super.onFailure(e);
    }
}
