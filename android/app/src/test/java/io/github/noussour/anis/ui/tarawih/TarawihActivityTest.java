package io.github.noussour.anis.ui.tarawih;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Settings.Advance;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.PrayerDraft;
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
        app.drafts().save(new PrayerDraft(7, 3, 5, night, 0, 0, START, START));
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
        app.drafts().save(new PrayerDraft(8, 4, 1, first.verses(), 3, 1, START, START));
        assertEquals(first, app.drafts().read(7));
        app.drafts().clear(8);
        assertEquals(first, app.drafts().read(7));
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
                int end = -1;
                while (text.endLetter() != end) {
                    end = text.endLetter();
                    tap(activity, 0.9f);
                    taps++;
                    assertEquals("one page at a time", 1, text.getChildCount());
                    boolean last = text.endLetter() == end;
                    assertTrue("tap " + taps + " skipped", last || text.firstLetter() == end);
                }
                assertTrue(taps > 10);
                activity.getOnBackPressedDispatcher().onBackPressed();
                assertEquals(3, app.drafts().read(7).rakaat());
            });
        }
    }

    /** The upper half goes back, and so does the finger that goes to the left. */
    @Test
    public void turnsThePagesBothWays() {
        app.settings().setAdvance(Advance.TAP);
        try (ActivityScenario<TarawihActivity> screen = open()) {
            screen.onActivity(activity -> {
                PrayerTextView text = activity.findViewById(R.id.text);
                int first = text.firstLetter();
                tap(activity, 0.9f);
                int second = text.firstLetter();
                assertTrue(second > first);
                tap(activity, 0.1f);
                assertEquals(first, text.firstLetter());
                swipe(activity, 0.1f, 0.9f);
                assertEquals(second, text.firstLetter());
                swipe(activity, 0.9f, 0.1f);
                assertEquals(first, text.firstLetter());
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
                int next = text.endLetter();
                text.follow(next - 1);
                assertEquals(0, text.firstLetter());
                text.follow(next);
                assertEquals(next, text.firstLetter());
                text.follow(next - 1);
                assertEquals("never back alone", next, text.firstLetter());
                text.follow(-1);
                assertEquals("without a microphone", next, text.firstLetter());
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
        View root = activity.findViewById(R.id.root);
        float y = root.getHeight() / 2f;
        long now = SystemClock.uptimeMillis();
        send(activity, now, 0, MotionEvent.ACTION_DOWN, root.getWidth() * from, y);
        for (int i = 1; i <= 5; i++) {
            float x = root.getWidth() * (from + (to - from) * i / 5);
            send(activity, now, 10 * i, MotionEvent.ACTION_MOVE, x, y);
        }
        send(activity, now, 60, MotionEvent.ACTION_UP, root.getWidth() * to, y);
        pass(1);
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
