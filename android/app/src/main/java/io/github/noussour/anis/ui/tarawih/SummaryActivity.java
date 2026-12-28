package io.github.noussour.anis.ui.tarawih;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.databinding.ActivitySummaryBinding;
import io.github.noussour.anis.databinding.ItemArchBinding;
import io.github.noussour.anis.databinding.ItemRecallBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.NightForm;
import io.github.noussour.anis.domain.PrayerDraft;
import io.github.noussour.anis.domain.PrayerText;
import io.github.noussour.anis.ui.Ask;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.khatma.KhatmaState;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * After the prayer, or the reading of a day: the person confirms or corrects the estimate, then
 * saves it (FR-057).
 */
public class SummaryActivity extends Screen {
    private static final String USER_ID = "userId";
    private static final String RAKAAT = "rakaat";
    private static final String BY_HEART = "byHeart";
    private static final String WITH_TEXT = "withText";

    private ActivitySummaryBinding views;
    private PrayerDraft draft;
    private PrayerText text;
    private KhatmaState khatma;

    /** How many rak'at the person says they prayed. */
    private int rakaat;

    /** What the person says about each surah of an everyday prayer: by heart or not. */
    private final Map<Integer, Boolean> byHeart = new TreeMap<>();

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
        if (savedInstanceState != null) {
            savedInstanceState.getIntegerArrayList(BY_HEART).forEach(n -> byHeart.put(n, true));
            savedInstanceState.getIntegerArrayList(WITH_TEXT).forEach(n -> byHeart.put(n, false));
        }
        views = ActivitySummaryBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        views.toolbar.setTitle(
                draft.verses().isChosen() ? "" : new Words(this).part(draft.kind(), draft.night()));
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
        ArrayList<Integer> known = new ArrayList<>();
        ArrayList<Integer> read = new ArrayList<>();
        byHeart.forEach((surah, answer) -> (answer ? known : read).add(surah));
        state.putIntegerArrayList(BY_HEART, known);
        state.putIntegerArrayList(WITH_TEXT, read);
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
            // Nothing can be saved, and the person must be able to start another prayer.
            app.drafts().clear(draft.userId());
            Ask.tell(this, R.string.summary_gone_title, R.string.summary_gone_body, this::finish);
            return;
        }
        khatma = newKhatma;
        if (draft.isExample()) {
            List<Surah> surahs = surahs(draft.verses().rakaaEnds().size());
            if (surahs.isEmpty()) {
                views.notSaved.setText(notSaved());
                views.notSaved.setVisibility(View.VISIBLE);
            } else {
                ask(surahs);
            }
            views.submit.setText(R.string.summary_done);
            views.submit.setEnabled(true);
            views.submit.setOnClickListener(view -> finishExample(surahs));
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

    /** The whole surahs in the first rak'at of an everyday prayer, or the ones recited instead. */
    private List<Surah> surahs(int count) {
        List<Surah> surahs = new ArrayList<>();
        if (draft.heard() != null) {
            for (Surah surah : khatma.index().surahs()) {
                if (draft.hasHeard(surah.start(), surah.end())) {
                    surahs.add(surah);
                }
            }
        } else if (draft.verses().isChosen() && !draft.verses().isAnywhere()) {
            for (Night.Part part : draft.verses().parts().subList(0, count)) {
                Surah surah = khatma.index().surahFilling(part);
                if (surah != null) {
                    surahs.add(surah);
                }
            }
        }
        return surahs;
    }

    private String notSaved() {
        if (!draft.verses().isChosen()) {
            return getString(R.string.summary_guest);
        }
        if (draft.isEveryday() || draft.row() == 0) {
            return getString(R.string.verses_not_saved);
        }
        return getString(R.string.verses_next, new Words(this).place(khatma.index(), nextVerse()));
    }

    /** Where a reading from any place goes on the next time. */
    private int nextVerse() {
        return Math.min(draft.row() + 1, draft.verses().end());
    }

    /** The person can leave without an answer. The answers choose the next surahs. */
    private void ask(List<Surah> surahs) {
        views.questions.setVisibility(View.VISIBLE);
        for (Surah surah : surahs) {
            ItemRecallBinding row =
                    ItemRecallBinding.inflate(getLayoutInflater(), views.surahs, true);
            row.surah.setText(new Words(this).surah(surah));
            LargeText.stack(row.answer);
            Boolean answer = byHeart.get(surah.number());
            if (answer != null) {
                row.answer.check(answer ? R.id.by_heart : R.id.with_text);
            }
            row.answer.addOnButtonCheckedListener((group, id, checked) -> {
                if (checked) {
                    byHeart.put(surah.number(), id == R.id.by_heart);
                } else if (group.getCheckedButtonId() == View.NO_ID) {
                    byHeart.remove(surah.number());
                }
            });
        }
    }

    /** The surahs on the screen until the end, and the ones with an answer, were recited. */
    private void finishExample(List<Surah> surahs) {
        int last = Math.min(draft.row(), text.rows().size() - 1);
        List<Surah> seen = surahs.isEmpty() ? surahs : surahs(text.rows().get(last).rakaa());
        List<Integer> recited = new ArrayList<>();
        for (Surah surah : surahs) {
            if (seen.contains(surah) || byHeart.containsKey(surah.number())) {
                recited.add(surah.number());
            }
        }
        if (recited.isEmpty()) {
            close();
            return;
        }
        views.submit.setEnabled(false);
        load(
                () -> {
                    Account account = app.accounts().current();
                    long userId = account == null ? Settings.GUEST : account.id();
                    app.recalls().rate(userId, recited, byHeart, app.instant());
                    return true;
                },
                done -> close());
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
        views.rakaatCount.setText(
                getResources().getQuantityString(R.plurals.rakaat_count, rakaat, rakaat));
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
        if (draft.verses().isAnywhere() && !draft.isEveryday() && draft.row() > 0) {
            app.settings().setStartVerse(nextVerse());
        }
        app.drafts().clear(draft.userId());
        finish();
    }

    @Override
    protected void onFailure(Exception e) {
        views.submit.setEnabled(khatma != null);
        super.onFailure(e);
    }
}
