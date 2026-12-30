package io.github.noussour.anis.ui.tarawih;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.slider.Slider;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Settings.Advance;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.databinding.ActivityPrepareBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.NightForm;
import io.github.noussour.anis.domain.Prayer;
import io.github.noussour.anis.domain.PrayerDraft;
import io.github.noussour.anis.domain.Recall;
import io.github.noussour.anis.domain.Schedule;
import io.github.noussour.anis.ui.Ask;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.khatma.KhatmaState;
import io.github.noussour.anis.ui.prayer.Reminder;
import io.github.noussour.anis.ui.quran.QuranFont;
import java.util.List;
import java.util.Map;

/** Everything is chosen here, so that nothing is asked after the start (FR-050). */
public class PrepareActivity extends Screen {
    private static final String KHATMA_ID = "khatmaId";

    /** Stands for no khatma: a prayer from any place, or with two surahs proposed (FR-058). */
    private static final long NOW = -1;

    private static final String READS = "reads";

    /** The lowest mark of a first line is at 1.76 times the size, measured on every verse. */
    private static final float LINE = 1.8f;

    private ActivityPrepareBinding views;
    private ActivityResultLauncher<String> microphone;

    /** Whether the text can be shown. Before that, nothing can start. */
    private boolean ready;

    /** Outside a khatma: from the verse that the person chooses, and not two surahs. */
    private boolean reads;

    /** How many verses the Quran has. */
    private int verses;

    /** {@code draft} is the prayer to start. {@code waiting} means another one is not confirmed. */
    private record State(
            MushafIndex index, PrayerDraft draft, Verse first, Typeface font, boolean waiting) {}

    /** What is needed outside a khatma. */
    private record Everyday(
            MushafIndex index, Prayer prayer, Map<Integer, Recall> memory, Typeface font) {}

    /** {@code khatmaId} is 0 for the example plan of a guest. */
    public static void open(Context from, long khatmaId) {
        from.startActivity(new Intent(from, PrepareActivity.class).putExtra(KHATMA_ID, khatmaId));
    }

    /** A prayer of any time of the day, outside a khatma. */
    public static void prayNow(Context from) {
        open(from, NOW);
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
                            if (isNow()) {
                                startNow(granted);
                            } else if (!granted) {
                                choose(Advance.TAP);
                                explainRefusal();
                            }
                        });
        reads = isNow() && (savedInstanceState == null || savedInstanceState.getBoolean(READS));
        setUpText();
        setUpAdvance();
        int notice = isNow() ? R.string.verses_disputed : R.string.tarawih_voluntary;
        int explanation = isNow() ? R.string.verses_notice : R.string.tarawih_notice;
        views.notice.setText(notice);
        views.notice.setOnClickListener(view -> Ask.tell(this, notice, explanation));
        views.silence.setOnClickListener(
                view -> startActivity(new Intent(android.provider.Settings.ACTION_SOUND_SETTINGS)));
        if (isNow()) {
            load(this::readEveryday, this::show);
        } else {
            load(this::read, this::show);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(READS, reads);
    }

    /** The person comes back from the list of what they know. */
    @Override
    protected void onRestart() {
        super.onRestart();
        if (isNow() && ready) {
            load(() -> app.recalls().all(userId()), views.verses::remember);
        }
    }

    private boolean isNow() {
        return getIntent().getLongExtra(KHATMA_ID, 0) == NOW;
    }

    /** An everyday prayer always follows the voice. */
    private boolean isEveryday() {
        return isNow() && !reads;
    }

    private Advance advance() {
        return reads ? app.settings().placeAdvance() : app.settings().advance();
    }

    private long userId() {
        Account account = app.accounts().current();
        return account == null ? Settings.GUEST : account.id();
    }

    private State read() throws Exception {
        long khatmaId = getIntent().getLongExtra(KHATMA_ID, 0);
        long userId = userId();
        PrayerDraft last = app.drafts().read(userId);
        if (last != null && !last.isExample()) {
            return new State(null, last, null, null, true);
        }
        Typeface font = QuranFont.get(this);
        KhatmaState khatma =
                khatmaId == 0 ? KhatmaState.example(app) : KhatmaState.read(app, userId, khatmaId);
        Schedule.Entry next = khatma == null ? null : khatma.schedule().nextEntry();
        if (next == null || next.verses().isEmpty()) {
            return null;
        }
        PrayerDraft draft =
                draft(khatmaId == 0 ? 0 : userId, khatmaId, next.night(), next.verses());
        Verse first = app.quran().verse(next.verses().start() + 1);
        return new State(khatma.index(), draft, first, font, false);
    }

    private PrayerDraft draft(long userId, long khatmaId, int number, Night night) {
        return new PrayerDraft(userId, khatmaId, number, night, app.instant());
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
        views.toolbar.setTitle(words.range(state.index(), draft.verses()));
        views.firstVerse.setTypeface(state.font());
        views.firstVerse.setVerse(state.first().drawable());
        if (draft.kind() == KhatmaKind.DAILY) {
            // These are about prayer.
            views.notice.setVisibility(View.GONE);
            views.silence.setVisibility(View.GONE);
            views.start.setIconResource(R.drawable.ic_quran);
        }
        makeReady();
        views.start.setOnClickListener(view -> start(draft.startedAt(app.instant())));
    }

    private void makeReady() {
        views.panes.setVisibility(View.VISIBLE);
        views.start.setEnabled(true);
        ready = true;
    }

    private void start(PrayerDraft draft) {
        app.drafts().save(draft);
        TarawihActivity.open(this, draft.userId());
        finish();
    }

    // Outside a khatma

    private Everyday readEveryday() throws Exception {
        long userId = userId();
        PrayerDraft last = app.drafts().read(userId);
        if (last != null && !last.isExample()) {
            return null;
        }
        return new Everyday(
                app.quran().index(),
                Reminder.clock(app).current(app.instant()),
                app.recalls().all(userId),
                QuranFont.get(this));
    }

    private void show(Everyday now) {
        if (now == null) {
            load(
                    this::userId,
                    userId -> { // A night is confirmed before anything else starts.
                        SummaryActivity.open(this, userId);
                        finish();
                    });
            return;
        }
        views.toolbar.setTitle(R.string.verses_pray);
        views.firstVerse.setTypeface(now.font());
        views.verses.show(now.index(), now.prayer(), now.memory(), this::showFirstVerse);
        MushafIndex index = now.index();
        verses = index.verses();
        views.startVerse.chooseStart(() -> {
            app.settings().setStartVerse(views.startVerse.verse());
            showFirstVerse();
        });
        views.startVerse.show(index, new NightForm(0, index.verses()), app.settings().startVerse());
        views.mode.check(reads ? R.id.mode_place : R.id.mode_prayer);
        views.mode.addOnButtonCheckedListener((group, id, checked) -> {
            if (checked) {
                reads = id == R.id.mode_place;
                showMode();
            }
        });
        views.mode.setVisibility(View.VISIBLE);
        showMode();
        makeReady();
        views.start.setOnClickListener(view -> {
            boolean byVoice = isEveryday() || advance() == Advance.SCROLL_WITH_VOICE;
            if (!byVoice || mayListen()) {
                startNow(true);
            } else {
                microphone.launch(Manifest.permission.RECORD_AUDIO);
            }
        });
    }

    /** The microphone is asked for when it is needed. Without it, a tap still turns the pages. */
    private void startNow(boolean listens) {
        List<Night.Part> rakaat = views.verses.rakaat();
        if (rakaat.isEmpty()) {
            return; // The screen was created again, and is not ready.
        }
        PrayerDraft draft;
        if (reads) {
            // It may go on until the end of the Quran, or anywhere else with the voice.
            Night all = Night.chosen(List.of(), verses);
            draft = draft(0, 0, 0, all).at(app.settings().startVerse() - 1, 0, app.instant());
        } else {
            draft = draft(0, 0, 0, Night.chosen(rakaat, 0));
        }
        if (listens) {
            start(draft);
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setMessage(R.string.pray_microphone_refused)
                .setNegativeButton(R.string.close, null)
                .setPositiveButton(R.string.tarawih_start, (dialog, button) -> start(draft))
                .show();
    }

    private void showMode() {
        views.verses.setVisibility(reads ? View.GONE : View.VISIBLE);
        views.fatiha.setVisibility(reads ? View.GONE : View.VISIBLE);
        views.startVerse.setVisibility(reads ? View.VISIBLE : View.GONE);
        views.advance.setVisibility(reads ? View.VISIBLE : View.GONE);
        choose(advance());
        showFirstVerse();
    }

    private void showFirstVerse() {
        List<Night.Part> rakaat = views.verses.rakaat();
        int verse = reads ? app.settings().startVerse() : rakaat.get(0).start() + 1;
        load(() -> app.quran().verse(verse), first -> views.firstVerse.setVerse(first.drawable()));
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
                    if (!views.size.isPressed()) { // Moved by a screen reader or a keyboard.
                        fitPreview();
                    }
                });
        fitPreview();
        // The window waits for the finger to leave, so that the slider does not move under it.
        views.size.addOnSliderTouchListener(
                new Slider.OnSliderTouchListener() {
                    @Override
                    public void onStartTrackingTouch(@NonNull Slider slider) {}

                    @Override
                    public void onStopTrackingTouch(@NonNull Slider slider) {
                        fitPreview();
                    }
                });
        LargeText.stack(views.speedRow);
        LargeText.stack(views.mode);
        Fields.slide(
                views.speed,
                Settings.SPEED_MIN,
                Settings.SPEED_MAX,
                app.settings().speed(),
                app.settings()::setSpeed);
    }

    /** Beside the choices, the text has the whole height. */
    private void fitPreview() {
        if (views.panes.isBeside()) {
            return;
        }
        float line =
                app.settings().tarawihSize() * LINE * getResources().getDisplayMetrics().density;
        ViewGroup.LayoutParams size = views.preview.getLayoutParams();
        size.height =
                Math.max(Math.round(line), getResources().getDimensionPixelSize(R.dimen.preview));
        views.preview.setLayoutParams(size);
    }

    /** The size is for a distance, so the text size of the phone does not change it. */
    private void showSize(int size) {
        views.firstVerse.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        String metres = new Words(this).metres((double) size / Settings.TARAWIH_SIZE_PER_METRE);
        views.distance.setText(metres);
        views.distance.setContentDescription(getString(R.string.tarawih_distance, metres));
        views.size.setLabelFormatter(value -> metres);
    }

    private void setUpAdvance() {
        Advance advance = advance();
        // The permission may have been taken back in the settings of the phone. Outside a khatma,
        // the start asks for it.
        boolean refused = !isNow() && advance == Advance.SCROLL_WITH_VOICE && !mayListen();
        choose(refused ? Advance.TAP : advance);
        views.advanceTap.setOnClickListener(view -> choose(Advance.TAP));
        views.advanceScroll.setOnClickListener(view -> choose(Advance.SCROLL));
        views.advanceVoice.setOnClickListener(view -> {
            choose(Advance.SCROLL_WITH_VOICE);
            if (!isNow() && !mayListen()) {
                microphone.launch(Manifest.permission.RECORD_AUDIO);
            }
        });
    }

    private void choose(Advance advance) {
        if (reads) {
            app.settings().setPlaceAdvance(advance);
        } else if (!isNow()) {
            app.settings().setAdvance(advance);
        }
        views.advanceTap.setSelected(advance == Advance.TAP);
        views.advanceScroll.setSelected(advance == Advance.SCROLL);
        views.advanceVoice.setSelected(advance == Advance.SCROLL_WITH_VOICE);
        boolean scrolls = advance == Advance.SCROLL && !isEveryday();
        boolean listens = advance == Advance.SCROLL_WITH_VOICE && reads;
        views.anyVerse.setVisibility(listens ? View.VISIBLE : View.GONE);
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
