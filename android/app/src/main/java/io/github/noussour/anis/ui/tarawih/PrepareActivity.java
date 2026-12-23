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
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Settings.Advance;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.databinding.ActivityPrepareBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.PrayerDraft;
import io.github.noussour.anis.domain.Schedule;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.khatma.KhatmaState;
import io.github.noussour.anis.ui.quran.QuranFont;

/** Everything is chosen here, so that nothing is asked after the prayer starts (FR-050). */
public class PrepareActivity extends Screen {
    private static final String KHATMA_ID = "khatmaId";

    private ActivityPrepareBinding views;
    private ActivityResultLauncher<String> microphone;

    /** {@code draft} is the prayer to start. {@code waiting} means another one is not confirmed. */
    private record State(
            KhatmaState khatma, PrayerDraft draft, Verse first, Typeface font, boolean waiting) {}

    /** {@code khatmaId} is 0 for the example plan of a guest. */
    public static void open(Context from, long khatmaId) {
        from.startActivity(new Intent(from, PrepareActivity.class).putExtra(KHATMA_ID, khatmaId));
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
                                views.advance.check(R.id.advance_scroll);
                                explainRefusal();
                            }
                        });
        setUpText();
        setUpAdvance();
        views.soundSettings.setOnClickListener(
                view -> startActivity(new Intent(android.provider.Settings.ACTION_SOUND_SETTINGS)));
        load(this::read, this::show);
    }

    private State read() throws Exception {
        long khatmaId = getIntent().getLongExtra(KHATMA_ID, 0);
        Account account = app.accounts().current();
        long userId = account == null ? 0 : account.id();
        PrayerDraft last = app.drafts().read(userId);
        boolean waiting = last != null && !last.isExample();
        KhatmaState khatma =
                khatmaId == 0 ? KhatmaState.example(app) : KhatmaState.read(app, userId, khatmaId);
        Schedule.Entry next = khatma == null ? null : khatma.schedule().nextEntry();
        if (next == null || next.verses().isEmpty()) {
            return null;
        }
        PrayerDraft draft =
                new PrayerDraft(
                        khatmaId == 0 ? 0 : userId,
                        khatmaId,
                        next.night(),
                        next.verses(),
                        0,
                        0,
                        app.instant(),
                        app.instant());
        Verse first = app.quran().verse(next.verses().start() + 1);
        return new State(khatma, draft, first, QuranFont.get(this), waiting);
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
        views.night.setText(
                getString(R.string.night_of, draft.night(), state.khatma().khatma().nights()));
        views.range.setText(
                words.range(state.khatma().index(), draft.verses().start(), draft.verses().end()));
        views.facts.setText(
                getString(
                        R.string.two_facts,
                        words.pages(
                                state.khatma().index(),
                                draft.verses().start(),
                                draft.verses().end()),
                        getString(R.string.rakaat_count, draft.verses().rakaaEnds().size())));
        views.example.setVisibility(draft.isExample() ? View.VISIBLE : View.GONE);
        views.firstVerse.setTypeface(state.font());
        views.firstVerse.setText(state.first().drawable());
        views.content.setVisibility(View.VISIBLE);
        views.start.setEnabled(true);
        views.start.setOnClickListener(view -> {
            app.drafts().save(draft.startedAt(app.instant()));
            TarawihActivity.open(this, draft.userId());
            finish();
        });
    }

    private void setUpText() {
        int size = app.settings().tarawihSize();
        views.firstVerse.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        Fields.slide(
                views.size,
                Settings.TARAWIH_SIZE_MIN,
                Settings.TARAWIH_SIZE_MAX,
                size,
                chosen -> {
                    app.settings().setTarawihSize(chosen);
                    views.firstVerse.setTextSize(TypedValue.COMPLEX_UNIT_SP, chosen);
                });
        Fields.slide(
                views.speed,
                Settings.SPEED_MIN,
                Settings.SPEED_MAX,
                app.settings().speed(),
                app.settings()::setSpeed);
    }

    private void setUpAdvance() {
        Advance advance = app.settings().advance();
        if (advance == Advance.SCROLL_WITH_VOICE && !mayListen()) {
            advance = Advance.SCROLL; // The permission was taken back in the phone settings.
        }
        views.advance.setOnCheckedChangeListener((group, id) -> choose(id));
        views.advance.check(
                switch (advance) {
                    case TAP -> R.id.advance_tap;
                    case SCROLL -> R.id.advance_scroll;
                    case SCROLL_WITH_VOICE -> R.id.advance_scroll_with_voice;
                });
    }

    private void choose(int id) {
        Advance advance = Advance.TAP;
        int help = R.string.advance_tap_help;
        if (id == R.id.advance_scroll) {
            advance = Advance.SCROLL;
            help = R.string.advance_scroll_help;
        } else if (id == R.id.advance_scroll_with_voice) {
            advance = Advance.SCROLL_WITH_VOICE;
            help = R.string.advance_voice_help;
            if (!mayListen()) {
                microphone.launch(Manifest.permission.RECORD_AUDIO);
            }
        }
        app.settings().setAdvance(advance);
        views.advanceHelp.setText(help);
        views.speedRow.setVisibility(advance == Advance.TAP ? View.GONE : View.VISIBLE);
    }

    private boolean mayListen() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void explainRefusal() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.microphone_refused_title)
                .setMessage(R.string.microphone_refused_body)
                .setPositiveButton(R.string.close, null)
                .show();
    }
}
