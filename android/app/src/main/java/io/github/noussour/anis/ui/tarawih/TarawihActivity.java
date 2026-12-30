package io.github.noussour.anis.ui.tarawih;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.res.ColorStateList;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.IBinder;
import android.view.GestureDetector;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.QuranDatabase;
import io.github.noussour.anis.data.Settings.Advance;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.databinding.ActivityTarawihBinding;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.Letters;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.Passage;
import io.github.noussour.anis.domain.PrayerDraft;
import io.github.noussour.anis.domain.PrayerFollower;
import io.github.noussour.anis.domain.PrayerText;
import io.github.noussour.anis.ui.Fold;
import io.github.noussour.anis.ui.Insets;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.prayer.NextPrayer;
import io.github.noussour.anis.ui.quran.QuranFont;
import io.github.noussour.anis.ui.voice.VoiceFollower;
import io.github.noussour.anis.ui.voice.VoiceService;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The text during the prayer (FR-051 to FR-056). It keeps the screen on and shows nothing but the
 * text. It never makes a sound, vibrates or judges. Leaving it opens the summary.
 */
public class TarawihActivity extends Screen {
    private static final String USER_ID = "userId";
    private static final String STARTED = "started";

    private final ServiceConnection connection =
            new ServiceConnection() {
                @Override
                public void onServiceConnected(ComponentName name, IBinder service) {
                    ear = (VoiceService.Ear) service;
                    listen();
                }

                @Override
                public void onServiceDisconnected(ComponentName name) {
                    ear = null;
                }
            };

    private final PrayerTextView.Listener movement =
            new PrayerTextView.Listener() {
                @Override
                public void onMoved(int row, PrayerText.Page page, int finished, float progress) {
                    if (leaves) {
                        return; // The last word of a text that is being replaced.
                    }
                    showPlace(row, page);
                    showProgress(progress);
                    // Before the first touch, the estimate of the last time stays.
                    int rakaat = views.text.isStarted() ? finished : draft.rakaat();
                    if (row != draft.row() || rakaat != draft.rakaat()) {
                        draft = draft.at(row, rakaat, app.instant());
                        app.drafts().save(draft);
                    }
                }

                @Override
                public void onTurned(int place) {
                    if (ear != null) {
                        ear.move(place);
                    }
                }
            };

    private ActivityTarawihBinding views;
    private GestureDetector touches;
    private PrayerDraft draft;
    @Nullable private Text shown;
    @Nullable private VoiceService.Ear ear;
    private boolean bound;
    private boolean started;

    /** Recited words were recognised. Before that, a noise must not light up a verse. */
    private boolean heard;

    /** The voice is in another surah, and its text is not on the screen yet. */
    private boolean leaves;

    /**
     * @param night what the text is made of
     * @param quran where the voice looks for a person who is not in the passage, or null
     * @param starts where each part starts in the whole Quran, in letters
     */
    private record Text(
            Night night,
            List<Verse> verses,
            Passage passage,
            @Nullable Passage quran,
            List<Integer> starts,
            MushafIndex index,
            Typeface font) {}

    static void open(Context from, long userId) {
        from.startActivity(new Intent(from, TarawihActivity.class).putExtra(USER_ID, userId));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        draft = app.drafts().read(getIntent().getLongExtra(USER_ID, 0));
        started = savedInstanceState != null && savedInstanceState.getBoolean(STARTED);
        if (draft == null) {
            finish();
            return;
        }
        views = ActivityTarawihBinding.inflate(getLayoutInflater());
        setContentView(views.getRoot());
        Insets.pad(views.getRoot());
        // The text itself keeps its place when it gets another size.
        Fold.keepInOneHalf(views.reading, this::fold);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideBars();
        getOnBackPressedDispatcher()
                .addCallback(
                        this,
                        new OnBackPressedCallback(true) {
                            @Override
                            public void handleOnBackPressed() {
                                remember();
                                SummaryActivity.open(TarawihActivity.this, draft.userId());
                                finish();
                            }
                        });
        views.finish.setOnClickListener(view -> getOnBackPressedDispatcher().onBackPressed());
        touches = new GestureDetector(this, new Touches());
        boolean byVoice = advance() == Advance.SCROLL_WITH_VOICE;
        views.voice.setVisibility(byVoice ? View.VISIBLE : View.GONE);
        // An ordinary reading has no rak'at.
        boolean isPrayer = draft.kind() == KhatmaKind.TARAWIH;
        // Nobody knows where a reading from any place will end.
        // An everyday prayer has more rak'at than the ones with these verses, and nobody counts
        // them.
        boolean counts = isPrayer && !draft.verses().isChosen();
        views.rakaa.setVisibility(counts ? View.VISIBLE : View.GONE);
        views.progress.setContentDescription(
                getString(isPrayer ? R.string.prayer_progress : R.string.reading_progress));
        load(this::read, this::show);
    }

    /** An everyday prayer always follows the voice. */
    private Advance advance() {
        if (draft.isEveryday()) {
            return Advance.SCROLL_WITH_VOICE;
        }
        return draft.verses().isAnywhere()
                ? app.settings().placeAdvance()
                : app.settings().advance();
    }

    private Text read() throws Exception {
        Night night = draft.verses();
        List<Verse> verses = new ArrayList<>();
        List<Integer> parts = new ArrayList<>();
        for (Night.Part part : night.parts()) {
            parts.add(verses.size());
            verses.addAll(app.quran().between(part.start(), part.end()));
        }
        MushafIndex index = app.quran().index();
        Set<Integer> common = new HashSet<>();
        for (int verse : index.saidInPrayer()) {
            common.add(verse - 1);
        }
        List<String> letters = letters(verses);
        if (night.isAnywhere()) {
            Passage all = new Passage(letters, common);
            return new Text(night, verses, all, null, List.of(), index, QuranFont.get(this));
        }
        if (!draft.isEveryday()) {
            Passage plan = new Passage(letters, Set.of(), false, "", parts);
            return new Text(night, verses, plan, null, List.of(), index, QuranFont.get(this));
        }
        // Al-Fatiha is recited before the verses of each rak'a. It never takes the text away from
        // them. Any other surah can be recited instead of the proposed one.
        List<String> all = letters(app.quran().between(0, index.verses()));
        String opening = String.join("", all.subList(0, index.surahs().get(0).end()));
        Passage quran = new Passage(all, common);
        List<Integer> starts = new ArrayList<>();
        for (Night.Part part : night.parts()) {
            starts.add(quran.startOf(part.start()));
        }
        Passage proposed = new Passage(letters, Set.of(), false, opening, parts);
        return new Text(night, verses, proposed, quran, starts, index, QuranFont.get(this));
    }

    private static List<String> letters(List<Verse> verses) {
        List<String> letters = new ArrayList<>();
        for (Verse verse : verses) {
            letters.add(Letters.words(verse.text()));
        }
        return letters;
    }

    private void hideBars() {
        WindowInsetsControllerCompat bars =
                WindowCompat.getInsetsController(getWindow(), views.getRoot());
        bars.setAppearanceLightStatusBars(false);
        bars.setSystemBarsBehavior(
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        bars.hide(WindowInsetsCompat.Type.systemBars());
    }

    private void show(Text loaded) {
        shown = loaded;
        // Nobody knows where a reading from any place will end.
        views.progress.setVisibility(loaded.night().isAnywhere() ? View.GONE : View.VISIBLE);
        PrayerText text = new PrayerText(loaded.night());
        views.text.show(
                new PrayerTextView.Content(
                        text,
                        text.pages(loaded.index()::firstPageOf),
                        loaded.passage(),
                        loaded.verses(),
                        loaded.font(),
                        app.settings().tarawihSize(),
                        advance(),
                        app.settings().speed()),
                draft.row(),
                started,
                movement);
        leaves = false;
        listen();
    }

    /**
     * No number of a verse here: it would change every few seconds under the eyes of someone who
     * prays, and the text has it.
     */
    private void showPlace(int row, PrayerText.Page page) {
        Surah surah = surahAt(row);
        views.surah.setVisibility(surah == null ? View.GONE : View.VISIBLE);
        views.surah.setText(surah == null ? null : new Words(this).surah(surah));
        views.page.setText(new Words(this).number(page.number()));
        views.page.setContentDescription(getString(R.string.page, page.number()));
        int total = draft.verses().rakaaEnds().size();
        views.rakaa.setText(new Words(this).of(page.rakaa(), total));
        views.rakaa.setContentDescription(getString(R.string.prayer_rakaa, page.rakaa(), total));
    }

    /** Null until the voice finds the person, who may recite from any place. */
    @Nullable
    private Surah surahAt(int row) {
        boolean waits = shown.night().isAnywhere() && advance() == Advance.SCROLL_WITH_VOICE;
        if (waits && !views.text.isStarted()) {
            return null;
        }
        List<PrayerText.Row> rows = views.text.rows();
        for (int i = Math.min(row, rows.size() - 1); i >= 0; i--) {
            if (!rows.get(i).isMark()) {
                return shown.index().surahOf(rows.get(i).verse());
            }
        }
        return null;
    }

    private void showProgress(float progress) {
        views.progress.setProgressCompat(Math.round(progress * views.progress.getMax()), true);
    }

    /** Starts when both the text and the service are ready. */
    private void listen() {
        if (ear != null && shown != null && views.text.isReady()) {
            heard = false;
            // When it listens already, only the place changes.
            ear.listen(
                    new PrayerFollower(shown.passage(), shown.quran(), shown.starts()),
                    this::onHeard);
            ear.move(views.text.firstLetter());
        } else if (ear != null && shown != null) {
            views.text.post(this::listen);
        }
    }

    /** Null: there is no microphone, so only the taps turn the pages. */
    private void onHeard(@Nullable VoiceFollower.Answer answer) {
        // Bright while the words are found, so that the person knows it before starting.
        boolean found = answer != null && answer.found();
        int color = getColor(found ? R.color.anis_sky_accent : R.color.anis_prayer_dim);
        views.voice.setImageTintList(ColorStateList.valueOf(color));
        if (answer != null && answer.left() && !shown.night().isAnywhere()) {
            showOtherVerses(answer.place());
            return;
        }
        heard |= found;
        if (answer == null || heard) {
            if (answer == null) {
                views.text.follow(-1, null);
            } else {
                views.text.follow(answer.place(), answer.band());
            }
        }
    }

    /** The person recites another surah than the proposed one, so the text goes there. */
    private void showOtherVerses(int place) {
        if (leaves) {
            return; // The other text is being read.
        }
        leaves = true;
        Passage quran = shown.quran();
        int verse = Math.min(quran.verseAt(place), quran.verses() - 1);
        draft = draft.leftAt(verse + 1, quran.verses());
        app.drafts().save(draft);
        load(this::read, this::show);
    }

    @Override
    protected void onFold(@Nullable Rect fold) {
        if (views != null) {
            views.reading.requestLayout();
        }
    }

    // Movement

    /** The next page is on the left, so it comes with the finger that goes to the right. */
    private final class Touches extends GestureDetector.SimpleOnGestureListener {
        @Override
        public boolean onSingleTapUp(@NonNull MotionEvent event) {
            Rect cross = new Rect();
            views.finish.getGlobalVisibleRect(cross);
            if (cross.contains((int) event.getX(), (int) event.getY())) {
                return false;
            }
            if (event.getY() > views.getRoot().getHeight() / 2f) {
                views.text.forward();
            } else {
                views.text.back();
            }
            return true;
        }

        @Override
        public boolean onFling(
                @Nullable MotionEvent start, @NonNull MotionEvent end, float right, float down) {
            if (Math.abs(right) <= Math.abs(down)) {
                return false;
            }
            views.text.turn(right > 0 ? 1 : -1);
            return true;
        }
    }

    /** Except the cross, the whole screen is one button, whatever is drawn under the finger. */
    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        boolean handled = super.dispatchTouchEvent(event);
        return touches != null && touches.onTouchEvent(event) || handled;
    }

    /** A keyboard, or a page turner, which sends the same keys. The pages go to the left. */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        boolean first = event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0;
        switch (event.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_DOWN,
                    KeyEvent.KEYCODE_PAGE_DOWN,
                    KeyEvent.KEYCODE_DPAD_LEFT,
                    KeyEvent.KEYCODE_SPACE -> {
                if (first) {
                    views.text.forward();
                }
            }
            case KeyEvent.KEYCODE_DPAD_UP,
                    KeyEvent.KEYCODE_PAGE_UP,
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (first) {
                    views.text.back();
                }
            }
            case KeyEvent.KEYCODE_ESCAPE -> {
                if (first) {
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
            default -> {
                return super.dispatchKeyEvent(event);
            }
        }
        return true;
    }

    // Life cycle

    @Override
    protected void onStart() {
        super.onStart();
        if (draft != null && advance() == Advance.SCROLL_WITH_VOICE) {
            bound =
                    bindService(
                            new Intent(this, VoiceService.class),
                            connection,
                            Context.BIND_AUTO_CREATE);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        app.setPraying(true);
    }

    /** The system may close the app after this, for example during a call. */
    @Override
    protected void onPause() {
        super.onPause();
        app.setPraying(false);
        NextPrayer.refresh(app); // It waited for the end of the prayer.
        if (views != null) {
            views.text.pause();
            if (!isFinishing()) {
                remember();
            }
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (bound) {
            unbindService(connection);
            bound = false;
            ear = null;
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(STARTED, views != null && views.text.isStarted());
    }

    /** The place is saved at each move. This also saves how long the text was on the screen. */
    private void remember() {
        if (views.text.isReady()) {
            draft = draft.at(draft.row(), draft.rakaat(), app.instant());
            app.drafts().save(draft);
        }
    }

    /**
     * AC-040-1. Nothing of a wrong text is shown, so there is no prayer to continue. After any
     * other failure the prayer stays, and home offers it again (QR-007).
     */
    @Override
    protected void onFailure(Exception e) {
        if (e instanceof QuranDatabase.TextMismatchException) {
            app.drafts().clear(draft.userId());
        }
        super.onFailure(e);
    }
}
