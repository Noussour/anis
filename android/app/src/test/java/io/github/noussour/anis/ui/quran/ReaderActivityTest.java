package io.github.noussour.anis.ui.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.ComponentName;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.os.Binder;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AbsListView;
import android.widget.ListView;
import android.widget.NumberPicker;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.slider.Slider;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.QuranDatabase;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.domain.Band;
import io.github.noussour.anis.domain.Passage;
import io.github.noussour.anis.domain.PrayerFollower;
import io.github.noussour.anis.domain.Ribbon;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.voice.VoiceFollower;
import io.github.noussour.anis.ui.voice.VoiceService;
import java.io.File;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;

@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 37, qualifiers = "en-w411dp-h891dp-420dpi")
public class ReaderActivityTest {
    private App app;

    @Before
    public void setUp() {
        app = ApplicationProvider.getApplicationContext();
    }

    /** FR-040 and FR-041: any verse opens, and the place that was marked is found again. */
    @Test
    public void opensAtAVerseAndComesBackToTheRibbon() throws Exception {
        MushafIndex index = app.quran().index();
        int[] verses = {1, 2, 300, index.surahs().get(17).firstVerse(), 4000};
        for (int verse : verses) {
            try (ActivityScenario<Activity> screen = open(verse)) {
                screen.onActivity(activity -> assertPlace(activity, index, verse));
            }
            // Only the first reading of all puts the ribbon without being asked.
            assertEquals(1, app.settings().readingVerse(Settings.GUEST));
        }
        for (int verse : verses) {
            try (ActivityScenario<Activity> screen = open(verse)) {
                screen.onActivity(activity -> {
                    int row =
                            activity.<ListView>findViewById(R.id.verses).getFirstVisiblePosition();
                    int touched = index.surahOf(verse).firstVerse() == verse ? row + 1 : row;
                    ListView list = activity.findViewById(R.id.verses);
                    list.performItemClick(list.getChildAt(touched - row), touched, 0);
                    assertEquals(
                            verse == 1 ? View.GONE : View.VISIBLE,
                            activity.findViewById(R.id.stopped_here).getVisibility());
                    activity.findViewById(R.id.stopped_here).performClick();
                });
            }
            assertEquals(verse, app.settings().readingVerse(Settings.GUEST));
            try (ActivityScenario<Activity> screen = open(0)) {
                screen.onActivity(activity -> assertPlace(activity, index, verse));
            }
        }
    }

    /** FR-041: the ribbon goes with someone who reads on, and not with someone who looks around. */
    @Test
    public void theRibbonFollowsReadingOnly() throws Exception {
        app.settings().setReadingVerse(Settings.GUEST, 300);
        try (ActivityScenario<Activity> screen = open(0)) {
            scrollTo(screen, 302, Ribbon.REST_MILLIS - 100);
            assertEquals(300, app.settings().readingVerse(Settings.GUEST));
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));
            assertEquals(302, app.settings().readingVerse(Settings.GUEST));
            scrollTo(screen, 1000, Ribbon.REST_MILLIS + 100);
            scrollTo(screen, 1002, Ribbon.REST_MILLIS + 100);
            assertEquals(302, app.settings().readingVerse(Settings.GUEST));
            scrollTo(screen, 302, Ribbon.REST_MILLIS + 100);
            scrollTo(screen, 303, Ribbon.REST_MILLIS + 100);
            assertEquals(303, app.settings().readingVerse(Settings.GUEST));
        }
    }

    private void scrollTo(ActivityScenario<Activity> screen, int verse, int millis)
            throws Exception {
        RowOf rows = new RowOf(app.quran().index());
        screen.onActivity(activity -> {
            ListView list = activity.findViewById(R.id.verses);
            list.setSelection(rows.verse(verse));
        });
        shadowOf(Looper.getMainLooper()).idle();
        screen.onActivity(activity -> {
            ListView list = activity.findViewById(R.id.verses);
            shadowOf(list)
                    .getOnScrollListener()
                    .onScrollStateChanged(list, AbsListView.OnScrollListener.SCROLL_STATE_IDLE);
        });
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis));
    }

    /** The list reports every movement. The title follows the text, and rests in between. */
    @Test
    public void changesTheTitleOnlyWithTheVerse() throws Exception {
        MushafIndex index = app.quran().index();
        try (ActivityScenario<Activity> screen = open(300)) {
            screen.onActivity(activity -> {
                List<String> titles = changes(activity.findViewById(R.id.surah));
                List<String> pages = changes(activity.findViewById(R.id.page));
                ListView list = activity.findViewById(R.id.verses);
                for (int i = 0; i < 5; i++) {
                    list.scrollListBy(1);
                }
                assertEquals(List.of(), titles);
                assertEquals(List.of(), pages);
            });
            screen.onActivity(activity ->
                    activity.<ListView>findViewById(R.id.verses)
                            .setSelection(new RowOf(index).verse(301)));
            shadowOf(Looper.getMainLooper()).idle();
            screen.onActivity(activity -> assertPlace(activity, index, 301));
            int next = index.surahOf(300).end() + 1;
            screen.onActivity(activity ->
                    activity.<ListView>findViewById(R.id.verses)
                            .setSelection(new RowOf(index).verse(next)));
            shadowOf(Looper.getMainLooper()).idle();
            screen.onActivity(activity -> assertPlace(activity, index, next));
        }
    }

    /** AC-040-2: the names at the top lead to any surah and any page. */
    @Test
    public void theSurahAndThePageAreChosenAtTheTop() throws Exception {
        MushafIndex index = app.quran().index();
        try (ActivityScenario<Activity> screen = open(1)) {
            screen.onActivity(activity -> {
                activity.findViewById(R.id.surah).performClick();
                AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
                assertEquals(114, dialog.getListView().getCount());
                shadowOf(dialog.getListView()).performItemClick(35);
            });
            settle();
            screen.onActivity(
                    activity -> assertPlace(activity, index, index.surahs().get(35).firstVerse()));
            screen.onActivity(activity -> {
                activity.findViewById(R.id.page).performClick();
                AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
                NumberPicker wheel = dialog.findViewById(R.id.number);
                assertEquals(index.pages(), wheel.getMaxValue());
                wheel.setValue(300);
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            });
            settle();
            int verse = app.quran().firstVerseOfPage(300);
            screen.onActivity(activity -> assertPlace(activity, index, verse));
        }
    }

    /** FR-041: another size of the text keeps the verse at the top. */
    @Test
    public void keepsThePlaceWhenTheSizeChanges() throws Exception {
        MushafIndex index = app.quran().index();
        try (ActivityScenario<Activity> screen = open(300)) {
            int[] height = new int[1];
            screen.onActivity(activity -> {
                height[0] = firstRow(activity).getHeight();
                activity.<MaterialToolbar>findViewById(R.id.toolbar)
                        .getMenu()
                        .performIdentifierAction(R.id.size, 0);
                Dialog dialog = ShadowDialog.getLatestDialog();
                dialog.<Slider>findViewById(R.id.size).setValue(Settings.READING_SIZE_MAX);
            });
            shadowOf(Looper.getMainLooper()).idle();
            screen.onActivity(activity -> {
                assertPlace(activity, index, 300);
                assertNotEquals(height[0], firstRow(activity).getHeight());
            });
            ShadowDialog.getLatestDialog().dismiss();
        }
        assertEquals(Settings.READING_SIZE_MAX, app.settings().readingSize());
        assertEquals(300, app.settings().readingVerse(Settings.GUEST));
    }

    /** FR-043: the verse being recited has a band, and the text goes on with the voice. */
    @Test
    public void followsAPersonWhoReadsAloud() throws Exception {
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO);
        FakeEar ear = new FakeEar();
        shadowOf(app)
                .setComponentNameAndServiceForBindService(
                        new ComponentName(app, VoiceService.class), ear);
        try (ActivityScenario<Activity> screen = open(300)) {
            screen.onActivity(ReaderActivityTest::touchTheMicrophone);
            settle();
            screen.onActivity(activity -> {
                assertEquals(View.VISIBLE, hint(activity).getVisibility());
                assertEquals(ear.passage.startOf(299), ear.from);
                assertTrue(ear.until > ear.passage.endOf(300));
            });

            ear.says(ear.passage.startOf(300), true); // The second verse on the screen.
            settle();
            screen.onActivity(activity -> {
                assertEquals(View.GONE, hint(activity).getVisibility());
                assertEquals(List.of(1), recited(activity));
                // FR-054: one word, and not the whole verse.
                View row = activity.<ListView>findViewById(R.id.verses).getChildAt(1);
                assertEquals(new Band(0, 1), ((QuranTextView) row).recited());
                assertFalse(row.isActivated());
            });

            for (int verse = 301; verse < 320; verse++) {
                ear.says(ear.passage.endOf(verse) - 1, true);
                settle();
                settle(); // A row that was not on the screen is measured when it comes.
                ear.says(ear.passage.endOf(verse) - 1, true);
                settle();
                screen.onActivity(activity -> assertEquals(1, recited(activity).size()));
            }

            // The person goes on in another surah, further than a list can scroll in a moment.
            int page = app.quran().index().firstPageOf(4001);
            ear.says(ear.passage.startOf(4000), true);
            settle();
            settle();
            screen.onActivity(activity -> {
                assertPage(activity, page);
                assertEquals(1, recited(activity).size());
            });

            // Far from the voice, the person starts again anywhere.
            screen.onActivity(activity -> {
                ListView list = activity.findViewById(R.id.verses);
                AbsListView.OnScrollListener listener = shadowOf(list).getOnScrollListener();
                listener.onScrollStateChanged(
                        list, AbsListView.OnScrollListener.SCROLL_STATE_TOUCH_SCROLL);
                list.setSelection(1000);
            });
            settle();
            screen.onActivity(activity -> {
                ListView list = activity.findViewById(R.id.verses);
                shadowOf(list)
                        .getOnScrollListener()
                        .onScrollStateChanged(list, AbsListView.OnScrollListener.SCROLL_STATE_IDLE);
                assertEquals(List.of(), recited(activity));
                assertTrue(ear.from > ear.passage.startOf(900));
            });

            ear.says(ear.passage.startOf(320), true); // Heard before the hand moved.
            settle();
            screen.onActivity(activity -> assertEquals(List.of(), recited(activity)));
            ear.says(-1, false);
            ear.says(ear.from, true);
            settle();
            screen.onActivity(activity -> {
                assertEquals(1, recited(activity).size());
                touchTheMicrophone(activity);
                assertEquals(View.GONE, hint(activity).getVisibility());
            });
            ear.says(ear.passage.startOf(1), true); // Too late: nobody listens any more.
            settle();
            screen.onActivity(activity -> assertEquals(List.of(), recited(activity)));
        }
    }

    /** FR-043: without a microphone, the person is told, and the text stays as it is. */
    @Test
    public void saysThatThereIsNoMicrophone() throws Exception {
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO);
        FakeEar ear = new FakeEar();
        shadowOf(app)
                .setComponentNameAndServiceForBindService(
                        new ComponentName(app, VoiceService.class), ear);
        try (ActivityScenario<Activity> screen = open(300)) {
            screen.onActivity(ReaderActivityTest::touchTheMicrophone);
            settle();
            ear.screen.accept(null);
            settle();
            screen.onActivity(activity -> {
                assertEquals(View.GONE, hint(activity).getVisibility());
                assertTrue(ShadowDialog.getLatestDialog().isShowing());
            });
            ShadowDialog.getLatestDialog().dismiss();
        }
    }

    /** Answers in place of the model, which only runs on a phone. */
    private static final class FakeEar extends Binder implements VoiceService.Ear {
        Passage passage;
        Consumer<VoiceFollower.Answer> screen;
        int from;
        int until;

        @Override
        public void listen(PrayerFollower expected, Consumer<VoiceFollower.Answer> screen) {
            passage = expected.passage();
            this.screen = screen;
        }

        @Override
        public void move(int place) {}

        @Override
        public void look(int from, int until) {
            this.from = from;
            this.until = until;
        }

        void says(int place, boolean found) {
            screen.accept(
                    new VoiceFollower.Answer(place, new Band(place, place + 1), found, false));
        }
    }

    private static void touchTheMicrophone(Activity activity) {
        activity.<MaterialToolbar>findViewById(R.id.toolbar)
                .getMenu()
                .performIdentifierAction(R.id.voice, 0);
    }

    private static View hint(Activity activity) {
        return activity.findViewById(R.id.voice_hint);
    }

    /** The rows with a band, counted from the top of the screen. */
    private static List<Integer> recited(Activity activity) {
        ListView list = activity.findViewById(R.id.verses);
        List<Integer> rows = new ArrayList<>();
        for (int i = 0; i < list.getChildCount(); i++) {
            if (list.getChildAt(i) instanceof QuranTextView row && row.recited() != null) {
                rows.add(i);
            }
        }
        return rows;
    }

    private void settle() throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        app.background().execute(done::countDown);
        done.await();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
    }

    /** AC-040-1. */
    @Test
    public void showsNoTextWhenTheDigestIsWrong() throws Exception {
        new QuranDatabase(app).mushaf(); // Makes the copy, before the app opens it.
        File copy =
                app.getDatabasePath("x")
                        .getParentFile()
                        .listFiles(
                                (dir, name) -> name.startsWith("quran-") && name.endsWith(".db"))[
                        0];
        try (SQLiteDatabase db =
                SQLiteDatabase.openDatabase(copy.getPath(), null, SQLiteDatabase.OPEN_READWRITE)) {
            db.execSQL("UPDATE verse SET text = text || ' ' WHERE id = 6214");
        }
        try (ActivityScenario<Activity> screen = open(1)) {
            screen.onActivity(activity -> {
                ListView list = activity.findViewById(R.id.verses);
                assertEquals(View.GONE, list.getVisibility());
                assertEquals(0, list.getChildCount());
                assertTrue(ShadowDialog.getLatestDialog().isShowing());
            });
            ShadowDialog.getLatestDialog().dismiss();
        }
    }

    private void assertPlace(Activity activity, MushafIndex index, int verse) {
        TextView surahName = activity.findViewById(R.id.surah);
        assertEquals(new Words(activity).place(index, verse), surahName.getText().toString());
        assertEquals(
                activity.getString(R.string.page, index.firstPageOf(verse)),
                activity.<TextView>findViewById(R.id.page).getText().toString());
        ListView list = activity.findViewById(R.id.verses);
        assertFalse(list.getChildCount() == 0);
        assertEquals(new RowOf(index).verse(verse), list.getFirstVisiblePosition());
    }

    private static void assertPage(Activity activity, int page) {
        assertEquals(
                activity.getString(R.string.page, page),
                activity.<TextView>findViewById(R.id.page).getText().toString());
    }

    private static View firstRow(Activity activity) {
        return activity.<ListView>findViewById(R.id.verses).getChildAt(0);
    }

    /** One row for each verse, and a title before each surah, which opens with it. */
    private record RowOf(MushafIndex index) {
        int verse(int verse) {
            Surah surah = index.surahOf(verse);
            return verse - 1 + surah.number() - (verse == surah.firstVerse() ? 1 : 0);
        }
    }

    /** Collects what is written from now on in this view. */
    private static List<String> changes(TextView part) {
        List<String> written = new ArrayList<>();
        part.addTextChangedListener(
                new TextWatcher() {
                    @Override
                    public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

                    @Override
                    public void onTextChanged(CharSequence s, int a, int b, int c) {}

                    @Override
                    public void afterTextChanged(Editable s) {
                        written.add(s.toString());
                    }
                });
        return written;
    }

    private ActivityScenario<Activity> open(int verse) throws Exception {
        ActivityScenario<Activity> screen =
                ActivityScenario.launch(
                        new Intent(app, ReaderActivity.class).putExtra("verse", verse));
        CountDownLatch done = new CountDownLatch(1);
        app.background().execute(done::countDown); // One thread: runs after the loading.
        done.await();
        shadowOf(Looper.getMainLooper()).idle();
        return screen;
    }
}
