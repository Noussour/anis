package io.github.noussour.anis.ui.tarawih;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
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
import android.widget.ListView;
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

    /** FR-052: taps show every verse, in order, up to the last mark. */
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
                ListView text = activity.findViewById(R.id.text);
                int last = text.getAdapter().getCount() - 1;
                int taps = 0;
                assertEquals(0, app.drafts().read(7).rakaat());
                while (lastFullyVisible(text) < last && taps < 200) {
                    int seen = lastFullyVisible(text);
                    tap(activity, 0.9f);
                    taps++;
                    assertTrue(
                            "tap " + taps + " skipped a row",
                            text.getFirstVisiblePosition() <= seen + 1);
                }
                assertTrue("the end was not reached", taps < 200);
                activity.getOnBackPressedDispatcher().onBackPressed();
                assertEquals(3, app.drafts().read(7).rakaat());
            });
        }
    }

    @Test
    public void theUpperHalfGoesBack() {
        app.settings().setAdvance(Advance.TAP);
        try (ActivityScenario<TarawihActivity> screen = open()) {
            screen.onActivity(activity -> {
                ListView text = activity.findViewById(R.id.text);
                tap(activity, 0.9f);
                tap(activity, 0.9f);
                int before = place(text);
                tap(activity, 0.1f);
                assertTrue(place(text) < before);
            });
        }
    }

    /** FR-053: still before the first tap, then moving, then still at the end of the rak'a. */
    @Test
    public void slowScrollingStopsAtTheMark() {
        app.settings().setAdvance(Advance.SCROLL);
        app.settings().setSpeed(10);
        try (ActivityScenario<TarawihActivity> screen = open()) {
            screen.onActivity(activity -> {
                ListView text = activity.findViewById(R.id.text);
                int start = place(text);
                pass(5);
                assertEquals(start, place(text));
                tap(activity, 0.9f);
                pass(20);
                int later = place(text);
                assertTrue(later > start);
                tap(activity, 0.1f);
                pass(5);
                assertEquals("the upper half stops it", later, place(text), 5);
                tap(activity, 0.9f);
                pass(420);
                int mark = 20 - text.getFirstVisiblePosition();
                assertNotNull("the mark is on the screen", text.getChildAt(mark));
                int end = place(text);
                pass(10);
                assertEquals("the text waits for the next rak'a", end, place(text));
                tap(activity, 0.9f);
                assertEquals(
                        activity.getString(R.string.prayer_rakaa, 2, 3),
                        activity.findViewById(R.id.rakaa).getContentDescription());
            });
        }
    }

    /**
     * FR-053: when no voice is heard, for example with the microphone turned off, a tap moves on.
     */
    @Test
    public void aTapMovesOnWhileTheTextWaits() {
        app.settings().setAdvance(Advance.SCROLL);
        app.settings().setSpeed(1);
        try (ActivityScenario<TarawihActivity> screen = open()) {
            screen.onActivity(activity -> {
                ListView text = activity.findViewById(R.id.text);
                tap(activity, 0.9f);
                int before = place(text);
                tap(activity, 0.9f);
                int block = text.getHeight() / 3;
                assertTrue(place(text) - before > block);
            });
        }
    }

    /** Turning the phone keeps the same part of the verse on the screen. */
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
        ListView text = activity.findViewById(R.id.text);
        for (int i = 0; i < 14; i++) {
            tap(activity, 0.9f);
        }
        int row = text.getFirstVisiblePosition();
        float part = part(text);
        assertTrue("inside a long verse", part > 0.2f);
        RuntimeEnvironment.setQualifiers("+land");
        controller.configurationChange();
        pass(1);
        assertSame("the same screen", activity, controller.get());
        assertEquals(row, text.getFirstVisiblePosition());
        assertEquals(part, part(text), 0.1f);
    }

    private static float part(ListView text) {
        View first = text.getChildAt(0);
        return -first.getTop() / (float) first.getHeight();
    }

    /** QR-007: opening the text writes nothing before the place is on the screen. */
    @Test
    public void openingKeepsTheSavedPlace() {
        PrayerDraft draft = app.drafts().read(7);
        app.drafts().save(draft.at(25, 1, START));
        try (ActivityScenario<TarawihActivity> screen = open()) {
            screen.onActivity(activity -> {
                assertEquals(25, app.drafts().read(7).row());
                assertEquals(
                        25, activity.<ListView>findViewById(R.id.text).getFirstVisiblePosition());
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
                ListView text = activity.findViewById(R.id.text);
                for (int i = 0; i < 120 && text.getFirstVisiblePosition() < 21; i++) {
                    tap(activity, 0.9f);
                }
                row[0] = text.getFirstVisiblePosition();
            });
            screen.recreate();
            waitForText();
            screen.onActivity(activity -> {
                ListView text = activity.findViewById(R.id.text);
                assertEquals(row[0], text.getFirstVisiblePosition());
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
        long now = SystemClock.uptimeMillis();
        for (int action : new int[] {MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
            MotionEvent event =
                    MotionEvent.obtain(
                            now,
                            now + 20,
                            action,
                            root.getWidth() / 2f,
                            root.getHeight() * height,
                            0);
            activity.dispatchTouchEvent(event);
            event.recycle();
        }
        pass(1);
    }

    private static void pass(int seconds) {
        shadowOf(Looper.getMainLooper()).idleFor(seconds, TimeUnit.SECONDS);
    }

    /** Grows when the text moves forward. */
    private static int place(ListView text) {
        return text.getFirstVisiblePosition() * 10_000 - text.getChildAt(0).getTop();
    }

    private static int lastFullyVisible(ListView text) {
        int last = text.getLastVisiblePosition();
        View child = text.getChildAt(text.getChildCount() - 1);
        return child.getBottom() <= text.getHeight() ? last : last - 1;
    }
}
