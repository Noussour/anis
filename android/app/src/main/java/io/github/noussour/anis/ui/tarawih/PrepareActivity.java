package io.github.noussour.anis.ui.tarawih;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Settings.Advance;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.databinding.ActivityPrepareBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.PrayerDraft;
import io.github.noussour.anis.domain.Schedule;
import io.github.noussour.anis.ui.Ask;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.khatma.KhatmaState;
import io.github.noussour.anis.ui.quran.QuranFont;
import java.util.List;

/** Everything is chosen here, so that nothing is asked after the start (FR-050). */
public class PrepareActivity extends Screen {
    private static final String KHATMA_ID = "khatmaId";

    /** Stands for no khatma: the person chooses the verses here (FR-058). */
    private static final long CHOSEN = -1;

    private ActivityPrepareBinding views;
    private ActivityResultLauncher<String> microphone;

    /** Whether the text can be shown. Before that, nothing can start. */
    private boolean ready;

    /** {@code draft} is the prayer to start. {@code waiting} means another one is not confirmed. */
    private record State(
            MushafIndex index, PrayerDraft draft, Verse first, Typeface font, boolean waiting) {}

    /** {@code khatmaId} is 0 for the example plan of a guest. */
    public static void open(Context from, long khatmaId) {
        from.startActivity(new Intent(from, PrepareActivity.class).putExtra(KHATMA_ID, khatmaId));
    }

    /** A prayer of any time of the day, with the verses that the person wants. */
    public static void choose(Context from) {
        open(from, CHOSEN);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityPrepareBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        microphone =
                registerForActivityResult(
                        new ActivityResultContracts.RequestPermission(),
                        granted -> {
                            if (!granted) {
                                choose(Advance.TAP);
                                explainRefusal();
                            }
                        });
        setUpText();
        setUpAdvance();
        int notice = isChosen() ? R.string.verses_disputed : R.string.tarawih_voluntary;
        int explanation = isChosen() ? R.string.verses_notice : R.string.tarawih_notice;
        views.notice.setText(notice);
        views.notice.setOnClickListener(view -> Ask.tell(this, notice, explanation));
        views.silence.setOnClickListener(
                view -> startActivity(new Intent(android.provider.Settings.ACTION_SOUND_SETTINGS)));
        load(this::read, this::show);
    }

    private boolean isChosen() {
        return getIntent().getLongExtra(KHATMA_ID, 0) == CHOSEN;
    }

    private State read() throws Exception {
        long khatmaId = getIntent().getLongExtra(KHATMA_ID, 0);
        Account account = app.accounts().current();
        long userId = account == null ? 0 : account.id();
        PrayerDraft last = app.drafts().read(userId);
        if (last != null && !last.isExample()) {
            return new State(null, last, null, null, true);
        }
        Typeface font = QuranFont.get(this);
        if (isChosen()) {
            MushafIndex index = app.quran().index();
            Night night = chosenNight(index);
            return new State(index, draft(0, 0, 0, night), first(night), font, false);
        }
        KhatmaState khatma =
                khatmaId == 0 ? KhatmaState.example(app) : KhatmaState.read(app, userId, khatmaId);
        Schedule.Entry next = khatma == null ? null : khatma.schedule().nextEntry();
        if (next == null || next.verses().isEmpty()) {
            return null;
        }
        PrayerDraft draft =
                draft(khatmaId == 0 ? 0 : userId, khatmaId, next.night(), next.verses());
        return new State(khatma.index(), draft, first(next.verses()), font, false);
    }

    private PrayerDraft draft(long userId, long khatmaId, int number, Night night) {
        return new PrayerDraft(userId, khatmaId, number, night, 0, 0, app.instant(), app.instant());
    }

    private Verse first(Night night) throws Exception {
        return app.quran().verse(night.start() + 1);
    }

    private void show(State state) {
        if (state == null) {
            finish(); // Nothing is left to recite.
            return;
        }
        if (state.waiting()) {
            SummaryActivity.open(
                    this,
                    state.draft().userId()); // A night is confirmed before the next one starts.
            finish();
            return;
        }
        Words words = new Words(this);
        PrayerDraft draft = state.draft();
        if (isChosen()) {
            views.toolbar.setTitle(R.string.verses_title);
            views.chosen.setVisibility(View.VISIBLE);
            views.chosen.show(
                    state.index(),
                    app.settings().chosenRakaat(),
                    rakaat -> onChosen(rakaat, state.index()));
        } else {
            views.toolbar.setTitle(words.range(state.index(), draft.verses()));
        }
        views.firstVerse.setTypeface(state.font());
        views.firstVerse.setVerse(state.first().drawable());
        if (draft.kind() == KhatmaKind.DAILY) {
            // These are about prayer.
            views.notice.setVisibility(View.GONE);
            views.silence.setVisibility(View.GONE);
            views.start.setIconResource(R.drawable.ic_quran);
        }
        views.panes.setVisibility(View.VISIBLE);
        ready = true;
        enableStart();
        views.start.setOnClickListener(view ->
                start(
                        isChosen()
                                ? draft(0, 0, 0, chosenNight(state.index()))
                                : draft.startedAt(app.instant())));
    }

    private void start(PrayerDraft draft) {
        app.drafts().save(draft);
        TarawihActivity.open(this, draft.userId());
        finish();
    }

    private Night chosenNight(MushafIndex index) {
        return Night.chosen(app.settings().chosenRakaat(), index.verses());
    }

    private void onChosen(List<Night.Part> rakaat, MushafIndex index) {
        app.settings().setChosenRakaat(rakaat);
        enableStart();
        load(
                () -> first(Night.chosen(rakaat, index.verses())),
                verse -> views.firstVerse.setVerse(verse.drawable()));
    }

    /** Only the voice can find verses that were not chosen. */
    private void enableStart() {
        boolean known = !isChosen() || !app.settings().chosenRakaat().isEmpty();
        views.start.setEnabled(
                ready && (known || app.settings().advance() == Advance.SCROLL_WITH_VOICE));
    }

    private void setUpText() {
        showSize(app.settings().tarawihSize());
        Fields.slide(
                views.size,
                Settings.TARAWIH_SIZE_MIN,
                Settings.TARAWIH_SIZE_MAX,
                app.settings().tarawihSize(),
                size -> {
                    app.settings().setTarawihSize(size);
                    showSize(size);
                });
        LargeText.stack(views.speedRow);
        Fields.slide(
                views.speed,
                Settings.SPEED_MIN,
                Settings.SPEED_MAX,
                app.settings().speed(),
                app.settings()::setSpeed);
    }

    /** The size is for a distance, so the text size of the phone does not change it. */
    private void showSize(int size) {
        views.firstVerse.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        String metres = new Words(this).metres((double) size / Settings.TARAWIH_SIZE_PER_METRE);
        views.distance.setText(getString(R.string.tarawih_distance, metres));
        views.size.setLabelFormatter(value -> metres);
    }

    private void setUpAdvance() {
        Advance advance = app.settings().advance();
        // The permission may have been taken back in the settings of the phone.
        boolean refused = advance == Advance.SCROLL_WITH_VOICE && !mayListen();
        choose(refused ? Advance.TAP : advance);
        views.advanceTap.setOnClickListener(view -> choose(Advance.TAP));
        views.advanceScroll.setOnClickListener(view -> choose(Advance.SCROLL));
        views.advanceVoice.setOnClickListener(view -> {
            choose(Advance.SCROLL_WITH_VOICE);
            if (!mayListen()) {
                microphone.launch(Manifest.permission.RECORD_AUDIO);
            }
        });
    }

    private void choose(Advance advance) {
        app.settings().setAdvance(advance);
        views.advanceTap.setSelected(advance == Advance.TAP);
        views.advanceScroll.setSelected(advance == Advance.SCROLL);
        views.advanceVoice.setSelected(advance == Advance.SCROLL_WITH_VOICE);
        enableStart();
        boolean scrolls = advance == Advance.SCROLL;
        views.speedRow.setVisibility(scrolls ? View.VISIBLE : View.GONE);
        views.zoneUpper.setText(scrolls ? R.string.zone_stop : R.string.prayer_back);
        views.zoneUpper.setCompoundDrawablesRelativeWithIntrinsicBounds(
                0, scrolls ? R.drawable.ic_pause : R.drawable.ic_collapse, 0, 0);
        views.zoneLower.setText(scrolls ? R.string.zone_play : R.string.prayer_forward);
        views.zoneLower.setCompoundDrawablesRelativeWithIntrinsicBounds(
                0, scrolls ? R.drawable.ic_play : R.drawable.ic_expand, 0, 0);
    }

    private boolean mayListen() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void explainRefusal() {
        Ask.tell(this, R.string.microphone_refused_title, R.string.microphone_refused_body);
    }
}
