package io.github.noussour.anis.ui.tarawih;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.animation.ValueAnimator;
import android.content.Intent;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Settings.Advance;
import io.github.noussour.anis.domain.Band;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.PrayerDraft;
import io.github.noussour.anis.ui.voice.VoiceFollower;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.util.ReflectionHelpers.ClassParameter;

/** The movement of the text in the real screen, with real verses. */
@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class TarawihActivityTest {
    private static final Instant START = Instant.parse("2027-02-11T20:00:00Z");

    private App app;

    @Before
    public void setUp() {
        ShadowChoreographer.setPaused(true); // Frames follow the clock of the test.
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16));
        app = ApplicationProvider.getApplicationContext();
        // The screen of the test is tiny.
        app.settings().setTarawihSize(Settings.TARAWIH_SIZE_MIN);
        // Two long rak'at of the second surah, then a short one.
        Night night = new Night(100, 142, List.of(120, 140, 142));
        app.drafts().save(new PrayerDraft(7, 3, 5, night, 0, 0, START, START, null));
    }

    @Test
    public void keepsADraftAsItWas() {
        PrayerDraft draft = app.drafts().read(7);
        app.drafts().save(draft);
        assertEquals(draft, app.drafts().read(7));
        app.drafts().clear(7);
        assertNull(app.drafts().read(7));
    }

    /** Two people share a phone: one prayer never replaces the other. */
    @Test
    public void keepsOneDraftPerPerson() {
        PrayerDraft first = app.drafts().read(7);
        app.drafts().save(new PrayerDraft(8, 4, 1, first.verses(), 3, 1, START, START, null));
        assertEquals(first, app.drafts().read(7));
        app.drafts().clear(8);
        assertEquals(first, app.drafts().read(7));
    }

    /** FR-058: verses in any order, and nothing chosen. */
    @Test
    public void keepsChosenVerses() {
        for (List<Night.Part> rakaat :
                List.of(
                        List.<Night.Part>of(),
                        List.of(new Night.Part(20, 22), new Night.Part(4, 5)))) {
            Night night = Night.chosen(rakaat, 6214);
            app.drafts().save(new PrayerDraft(0, 0, 0, night, 0, 0, START, START, null));
            assertEquals(night, app.drafts().read(0).verses());
        }
    }

    /** FR-058: an everyday prayer follows the voice, whatever the last reading did. */
    @Test
    public void anEverydayPrayerFollowsTheVoice() {
        app.settings().setAdvance(Advance.TAP);
        List<Night.Part> surahs = List.of(new Night.Part(6204, 6208), new Night.Part(6208, 6214));
        app.drafts()
                .save(
                        new PrayerDraft(
                                0, 0, 0, Night.chosen(surahs, 6214), 0, 0, START, START, null));
        Intent intent = new Intent(app, TarawihActivity.class).putExtra("userId", 0L);
        try (ActivityScenario<TarawihActivity> screen = ActivityScenario.launch(intent)) {
            waitForText();
            screen.onActivity(activity -> {
                assertEquals(View.VISIBLE, activity.findViewById(R.id.voice).getVisibility());
                assertEquals(View.GONE, activity.findViewById(R.id.rakaa).getVisibility());
                assertEquals(View.VISIBLE, activity.findViewById(R.id.progress).getVisibility());
            });
        }
    }

    /**
     * FR-058: a prayer from any place follows the voice everywhere, forward and back, whatever the
     * khatma does. FR-051: the surah is named once the voice is found.
     */
    @Test
    public void opensWhereTheVoiceIs() {
        app.settings().setAdvance(Advance.TAP);
        app.drafts()
                .save(
                        new PrayerDraft(
                                0,
                                0,
                                0,
                                Night.chosen(List.of(), 6214),
                                100,
                                0,
                                START,
                                START,
                                null));
        Intent intent = new Intent(app, TarawihActivity.class).putExtra("userId", 0L);
        try (ActivityScenario<TarawihActivity> screen = ActivityScenario.launch(intent)) {
            waitForText();
            screen.onActivity(activity -> {
                assertEquals(View.GONE, activity.findViewById(R.id.surah).getVisibility());
                hear(activity, 200_000);
                assertEquals(View.VISIBLE, activity.findViewById(R.id.surah).getVisibility());
            });
            waitForText();
            int far = app.drafts().read(0).row();
            assertTrue("row " + far, far > 3000);
            screen.onActivity(activity -> hear(activity, 100_000));
            waitForText();
            assertTrue(app.drafts().read(0).row() < far - 500);
        }
    }

    /** FR-054: another surah than the proposed one opens where the voice is. */
    @Test
    public void followsAnotherSurah() {
        List<Night.Part> surahs = List.of(new Night.Part(6204, 6208), new Night.Part(6208, 6214));
        PrayerDraft draft =
                new PrayerDraft(0, 0, 0, Night.chosen(surahs, 6214), 0, 0, START, START, null);
        app.drafts().save(draft);
        Intent intent = new Intent(app, TarawihActivity.class).putExtra("userId", 0L);
        try (ActivityScenario<TarawihActivity> screen = ActivityScenario.launch(intent)) {
            waitForText();
            screen.onActivity(activity -> hear(activity, answer(200_000, true, true)));
            waitForText();
            PrayerDraft moved = app.drafts().read(0);
            assertTrue(moved.verses().isAnywhere());
            assertTrue(moved.isEveryday());
            assertTrue("row " + moved.row(), moved.row() > 3000);
            screen.onActivity(activity -> {
                assertEquals(View.GONE, activity.findViewById(R.id.progress).getVisibility());
                assertEquals(View.VISIBLE, activity.findViewById(R.id.voice).getVisibility());
                hear(activity, answer(100_000, true, true));
            });
            waitForText();
            assertTrue(app.drafts().read(0).row() < moved.row() - 500);
        }
    }

    private static VoiceFollower.Answer answer(int place, boolean found, boolean left) {
        return new VoiceFollower.Answer(place, new Band(place, place + 1), found, left);
    }

    private static void hear(TarawihActivity activity, int place) {
        hear(activity, answer(place, true, false));
    }

    private static void hear(TarawihActivity activity, VoiceFollower.Answer answer) {
        ReflectionHelpers.callInstanceMethod(
                activity, "onHeard", ClassParameter.from(VoiceFollower.Answer.class, answer));
    }

    /** QR-007: the storage may fail for a moment, and the prayer is still there. */
    @Test
    public void aFailureKeepsThePrayer() {
        PrayerDraft draft = app.drafts().read(7);
        try (ActivityScenario<TarawihActivity> screen = open()) {
            screen.onActivity(activity -> activity.onFailure(new IOException("disk")));
        }
        assertEquals(draft.night(), app.drafts().read(7).night());
    }

    /** FR-051 and FR-056. */
    @Test
    public void keepsTheScreenOnAndStaysSilent() {
        app.settings().setAdvance(Advance.TAP);
        try (ActivityScenario<TarawihActivity> screen = open()) {
            screen.onActivity(activity -> {
                int flags = activity.getWindow().getAttributes().flags;
                assertTrue((flags & WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0);
                assertTrue(app.isPraying());
            });
        }
        assertFalse(app.isPraying());
    }

    /** FR-052: taps show every letter, in order, up to the last mark. */
    @Test
    public void tapsReachTheEndWithoutSkipping() {
        tapToTheEnd();
    }

    @Test
    public void tapsAlsoWorkWithoutAnimations() {
        ReflectionHelpers.callStaticMethod(
                ValueAnimator.class, "setDurationScale", ClassParameter.from(float.class, 0f));
        tapToTheEnd();
    }

    private void tapToTheEnd() {
        app.settings().setAdvance(Advance.TAP);
        try (ActivityScenario<TarawihActivity> screen = open()) {
            screen.onActivity(activity -> {
                PrayerTextView text = activity.findViewById(R.id.text);
                assertEquals(0, app.drafts().read(7).rakaat());
                int taps = 0;
                int first = -1;
                int end = -1;
                while (text.firstLetter() != first || text.endLetter() != end) {
                    first = text.firstLetter();
                    end = text.endLetter();
                    tap(activity, 0.9f);
                    taps++;
                    assertEquals("one page at a time", 1, text.getChildCount());
                    assertTrue("tap " + taps + " skipped", text.firstLetter() <= end);
                    assertTrue("tap " + taps + " went back", text.firstLetter() >= first);
                }
                assertTrue(taps > 10);
                activity.getOnBackPressedDispatcher().onBackPressed();
                assertEquals(3, app.drafts().read(7).rakaat());
            });
        }
    }

    /** A tap moves by a screen, and a swipe by a whole page of the mushaf. */
    @Test
    public void movesBothWays() {
        app.settings().setAdvance(Advance.TAP);
        try (ActivityScenario<TarawihActivity> screen = open()) {
            screen.onActivity(activity -> {
                PrayerTextView text = activity.findViewById(R.id.text);
                String page = pageOf(activity);
                int first = text.firstLetter();
                tap(activity, 0.9f);
                int second = text.firstLetter();
                assertTrue(second > first);
                assertEquals("still the same page", page, pageOf(activity));
                tap(activity, 0.1f);
                assertEquals(first, text.firstLetter());
                swipe(activity, 0.1f, 0.9f);
                assertTrue(text.firstLetter() > second);
                assertNotEquals("the next page", page, pageOf(activity));
                swipe(activity, 0.9f, 0.1f);
                assertEquals(first, text.firstLetter());
                assertEquals(page, pageOf(activity));
            });
        }
    }

    /** A finger scrolls inside the page, and the text rests between two lines. */
    @Test
    public void aFingerScrollsThePage() {
        app.settings().setAdvance(Advance.TAP);
        try (ActivityScenario<TarawihActivity> screen = open()) {
            screen.onActivity(activity -> {
                PrayerTextView text = activity.findViewById(R.id.text);
                String page = pageOf(activity);
                drag(activity, 0.5f, 0.8f, 0.5f, 0.3f);
                assertTrue(text.firstLetter() > 0);
                assertEquals(page, pageOf(activity));
                PrayerPageView shown = (PrayerPageView) text.getChildAt(0);
                assertEquals(shown.page().startOf(shown.firstLine()), text.firstLetter());
                assertTrue(shown.getScrollY() > 0);
            });
        }
    }

    /** FR-053: still before the first tap, then moving, then still at the end of the rak'a. */
    @Test
    public void theSteadyPaceStopsAtTheMark() {
        app.settings().setAdvance(Advance.SCROLL);
        app.settings().setSpeed(10);
        try (ActivityScenario<TarawihActivity> screen = open()) {
            screen.onActivity(activity -> {
                PrayerTextView text = activity.findViewById(R.id.text);
                pass(5);
                assertEquals(0, text.firstLetter());
                assertEquals(0, app.drafts().read(7).row());
                tap(activity, 0.9f);
                assertEquals("the first tap only starts", 0, text.firstLetter());
                pass(60);
                int row = app.drafts().read(7).row();
                assertTrue(row > 0);
                tap(activity, 0.1f);
                pass(60);
                assertEquals("the upper half stops it", row, app.drafts().read(7).row());
                tap(activity, 0.9f);
                pass(600);
                assertEquals("the last verse before the mark", 19, app.drafts().read(7).row());
                assertEquals(1, app.drafts().read(7).rakaat());
                tap(activity, 0.9f);
                assertEquals("the next rak'a", 21, app.drafts().read(7).row());
                assertEquals(
                        activity.getString(R.string.prayer_rakaa, 2, 3),
                        activity.findViewById(R.id.rakaa).getContentDescription());
            });
        }
    }

    /** FR-054: the text turns with the voice, and a voice that is not found moves nothing. */
    @Test
    public void followsTheVoice() {
        app.settings().setAdvance(Advance.TAP);
        try (ActivityScenario<TarawihActivity> screen = open()) {
            screen.onActivity(activity -> {
                PrayerTextView text = activity.findViewById(R.id.text);
                PrayerPages.Page page = ((PrayerPageView) text.getChildAt(0)).page();
                int before = 0;
                boolean scrolled = false;
                for (int letter = 0; letter < page.end(); letter += 3) {
                    text.follow(letter, new Band(letter, letter + 1));
                    pass(1);
                    PrayerPageView shown = (PrayerPageView) text.getChildAt(0);
                    assertEquals("the same page until its end", page.page(), shown.page().page());
                    assertTrue(shown.shows(shown.page().lineAt(letter)));
                    assertTrue("never back", shown.getScrollY() >= before);
                    scrolled |= shown.getScrollY() > before;
                    before = shown.getScrollY();
                }
                assertTrue(scrolled);
                text.follow(page.end(), new Band(page.end(), page.end() + 1));
                pass(1);
                assertEquals("the next page", page.end(), text.firstLetter());
                text.follow(page.end() - 1, new Band(page.end() - 1, page.end() - 1 + 1));
                assertEquals("never back alone", page.end(), text.firstLetter());
                text.follow(-1, null);
                assertEquals("without a microphone", page.end(), text.firstLetter());
            });
        }
    }

    /** FR-054: before the first recited words, a noise does not light up a verse. */
    @Test
    public void aNoiseShowsNothing() {
        app.settings().setAdvance(Advance.SCROLL_WITH_VOICE);
        try (ActivityScenario<TarawihActivity> screen = open()) {
            screen.onActivity(activity -> {
                PrayerTextView text = activity.findViewById(R.id.text);
                hear(activity, answer(0, false, false));
                assertFalse(text.isStarted());
                hear(activity, 5);
                assertTrue(text.isStarted());
            });
        }
    }

    /** The bar fills with the rak'a, is full at its mark, and starts again. */
    @Test
    public void showsHowFarTheRakaaIs() {
        app.settings().setAdvance(Advance.TAP);
        try (ActivityScenario<TarawihActivity> screen = open()) {
            screen.onActivity(activity -> {
                PrayerTextView text = activity.findViewById(R.id.text);
                LinearProgressIndicator bar = activity.findViewById(R.id.progress);
                int before = 0;
                for (int letter = 1; app.drafts().read(7).rakaat() == 0; letter++) {
                    text.follow(letter, new Band(letter, letter + 1));
                    assertTrue(bar.getProgress() >= before);
                    before = bar.getProgress();
                }
                assertEquals(bar.getMax(), before);
                swipe(activity, 0.1f, 0.9f);
                assertTrue(bar.getProgress() < bar.getMax() / 10);
            });
        }
    }

    /** Turning the phone keeps the first letter on the screen. */
    @Test
    public void turningThePhoneKeepsThePlace() {
        app.settings().setAdvance(Advance.TAP);
        ActivityController<TarawihActivity> controller =
                Robolectric.buildActivity(
                                TarawihActivity.class,
                                new Intent(app, TarawihActivity.class).putExtra("userId", 7L))
                        .setup();
        waitForText();
        TarawihActivity activity = controller.get();
        PrayerTextView text = activity.findViewById(R.id.text);
        for (int i = 0; i < 5; i++) {
            tap(activity, 0.9f);
        }
        int letter = text.firstLetter();
        RuntimeEnvironment.setQualifiers("+land");
        controller.configurationChange();
        pass(1);
        assertSame("the same screen", activity, controller.get());
        assertTrue(text.firstLetter() <= letter && letter < text.endLetter());
    }

    /** QR-007: opening the text changes nothing. */
    @Test
    public void openingKeepsTheSavedPlace() {
        app.settings().setAdvance(Advance.SCROLL);
        PrayerDraft draft = app.drafts().read(7);
        app.drafts().save(draft.at(25, 1, START));
        try (ActivityScenario<TarawihActivity> screen = open()) {
            screen.onActivity(activity -> {
                assertEquals(25, app.drafts().read(7).row());
                assertEquals(1, app.drafts().read(7).rakaat());
            });
        }
    }

    /** QR-007: the place is kept when the system closes the app. */
    @Test
    public void remembersThePlace() {
        app.settings().setAdvance(Advance.TAP);
        try (ActivityScenario<TarawihActivity> screen = open()) {
            int[] row = new int[1];
            screen.onActivity(activity -> {
                for (int i = 0; i < 120 && app.drafts().read(7).rakaat() < 1; i++) {
                    tap(activity, 0.9f);
                }
                tap(activity, 0.9f);
                row[0] = app.drafts().read(7).row();
                assertEquals(21, row[0]);
            });
            screen.recreate();
            waitForText();
            screen.onActivity(activity -> {
                assertEquals(row[0], app.drafts().read(7).row());
                assertEquals(1, app.drafts().read(7).rakaat());
            });
        }
    }

    private ActivityScenario<TarawihActivity> open() {
        ActivityScenario<TarawihActivity> screen =
                ActivityScenario.launch(
                        new Intent(app, TarawihActivity.class).putExtra("userId", 7L));
        waitForText();
        return screen;
    }

    private void waitForText() {
        CountDownLatch done = new CountDownLatch(1);
        app.background().execute(done::countDown); // One thread: runs after the loading.
        try {
            done.await();
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
        pass(1);
    }

    private static void tap(TarawihActivity activity, float height) {
        View root = activity.findViewById(R.id.root);
        float x = root.getWidth() / 2f;
        float y = root.getHeight() * height;
        long now = SystemClock.uptimeMillis();
        send(activity, now, 0, MotionEvent.ACTION_DOWN, x, y);
        send(activity, now, 20, MotionEvent.ACTION_UP, x, y);
        pass(1);
    }

    private static void swipe(TarawihActivity activity, float from, float to) {
        drag(activity, from, 0.5f, to, 0.5f);
    }

    /** Places are parts of the screen. */
    private static void drag(
            TarawihActivity activity, float fromX, float fromY, float toX, float toY) {
        View root = activity.findViewById(R.id.root);
        long now = SystemClock.uptimeMillis();
        for (int i = 0; i <= 6; i++) {
            float part = Math.min(i, 5) / 5f;
            float x = root.getWidth() * (fromX + (toX - fromX) * part);
            float y = root.getHeight() * (fromY + (toY - fromY) * part);
            int action =
                    i == 0
                            ? MotionEvent.ACTION_DOWN
                            : i == 6 ? MotionEvent.ACTION_UP : MotionEvent.ACTION_MOVE;
            send(activity, now, 10 * i, action, x, y);
        }
        pass(1);
    }

    private static String pageOf(TarawihActivity activity) {
        return activity.<TextView>findViewById(R.id.page).getText().toString();
    }

    private static void send(
            TarawihActivity activity, long start, int after, int action, float x, float y) {
        MotionEvent event = MotionEvent.obtain(start, start + after, action, x, y, 0);
        activity.dispatchTouchEvent(event);
        event.recycle();
    }

    private static void pass(int seconds) {
        shadowOf(Looper.getMainLooper()).idleFor(seconds, TimeUnit.SECONDS);
    }
}
