package io.github.noussour.anis.ui.tarawih;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Intent;
import android.os.Looper;
import android.widget.EditText;
import android.widget.Spinner;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.KhatmaDraft;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.NightLog;
import io.github.noussour.anis.domain.PrayerDraft;
import io.github.noussour.anis.domain.School;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/** FR-057: nothing is saved before the person confirms, and the person can correct everything. */
@RunWith(AndroidJUnit4.class)
public class SummaryActivityTest {
    private static final Instant START = Instant.parse("2027-02-08T20:00:00Z");

    private App app;
    private long user;
    private long khatma;

    @Before
    public void setUp() throws Exception {
        app = ApplicationProvider.getApplicationContext();
        user =
                app.accounts()
                        .signUp(
                                "Sara",
                                "sara@example.org",
                                "correct horse".toCharArray(),
                                "16",
                                School.MALIKI);
        LocalDate first = LocalDate.of(2027, 2, 8);
        khatma = app.khatmas().create(user, new KhatmaDraft("Test", 0, first, 29, 8, 0, 6214, ""));
        Night night = new Night(0, 40, List.of(10, 20, 30, 40));
        app.drafts()
                .save(
                        new PrayerDraft(
                                user, khatma, 1, night, 12, 2, START, START.plusSeconds(1500)));
    }

    @Test
    public void savesTheEstimate() throws Exception {
        try (ActivityScenario<SummaryActivity> screen = open()) {
            assertTrue(app.khatmas().logs(user, khatma).isEmpty());
            screen.onActivity(activity -> activity.findViewById(R.id.submit).performClick());
            waitForWork();
        }
        NightLog log = app.khatmas().logs(user, khatma).get(0);
        assertEquals(20, log.end());
        assertEquals(Integer.valueOf(25), log.minutes());
        assertNull(app.drafts().read(user));
    }

    @Test
    public void savesACorrection() throws Exception {
        try (ActivityScenario<SummaryActivity> screen = open()) {
            screen.onActivity(
                    activity -> activity.<Spinner>findViewById(R.id.rakaat).setSelection(3));
            waitForWork();
            screen.onActivity(activity -> {
                EditText verse = activity.findViewById(R.id.verse);
                assertEquals("verse 30 is 2:23", "23", verse.getText().toString());
                verse.setText("25");
                activity.findViewById(R.id.submit).performClick();
            });
            waitForWork();
        }
        assertEquals(32, app.khatmas().logs(user, khatma).get(0).end());
    }

    /** A verse that does not exist keeps the draft. */
    @Test
    public void refusesAWrongVerse() throws Exception {
        try (ActivityScenario<SummaryActivity> screen = open()) {
            screen.onActivity(activity -> {
                activity.<EditText>findViewById(R.id.verse).setText("999");
                activity.findViewById(R.id.submit).performClick();
            });
            waitForWork();
        }
        assertTrue(app.khatmas().logs(user, khatma).isEmpty());
        assertNotNull(app.drafts().read(user));
    }

    /** Otherwise the person could never start another prayer. */
    @Test
    public void forgetsThePrayerOfADeletedKhatma() throws Exception {
        app.khatmas().delete(user, khatma);
        try (ActivityScenario<SummaryActivity> screen = open()) {
            assertNull(app.drafts().read(user));
        }
    }

    private ActivityScenario<SummaryActivity> open() throws Exception {
        ActivityScenario<SummaryActivity> screen =
                ActivityScenario.launch(
                        new Intent(app, SummaryActivity.class).putExtra("userId", user));
        waitForWork();
        return screen;
    }

    private void waitForWork() throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        app.background().execute(done::countDown); // One thread: runs after the earlier work.
        done.await();
        shadowOf(Looper.getMainLooper()).idle();
    }
}
