package io.github.noussour.anis.ui.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.Prayer;
import io.github.noussour.anis.domain.PrayerClock;
import io.github.noussour.anis.ui.prayer.QiblaActivity;
import io.github.noussour.anis.ui.prayer.Reminder;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.CountDownLatch;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;

@RunWith(AndroidJUnit4.class)
public class HomeTest {
    private App app;

    @Before
    public void setUp() {
        RuntimeEnvironment.setQualifiers("en-w411dp-h891dp");
        app = ApplicationProvider.getApplicationContext();
        app.settings().setNotificationsAsked(); // Its question would hide home.
        setTime(Instant.parse("2027-06-15T11:00:00Z")); // Far from Ramadan.
        setTime(start(Prayer.MAGHRIB).plusSeconds(28 * 60));
    }

    private void setTime(Instant now) {
        app.setClock(Clock.fixed(now, ZoneId.of("Africa/Algiers")));
    }

    private Instant start(Prayer prayer) {
        PrayerClock clock = Reminder.clock(app);
        return clock.after(app.instant(), one -> one.prayer() == prayer).instant();
    }

    /** AC-081-8, AC-064-4: the prayer of this hour with its start, then the next one. */
    @Test
    public void namesThePrayerOfThisHourAndTheNextOne() throws Exception {
        try (ActivityScenario<HomeActivity> home = open()) {
            home.onActivity(activity -> {
                assertEquals("Maghrib", text(activity, R.id.tonight_range));
                assertTrue(text(activity, R.id.started).endsWith("· 28 min ago"));
                assertEquals("Isha", text(activity, R.id.next_name));
                assertTrue(text(activity, R.id.next_left).startsWith("In "));
            });
        }
    }

    /** AC-064-4: the screen that stays open follows the minutes, and changes with the prayer. */
    @Test
    public void followsTheMinutes() throws Exception {
        try (ActivityScenario<HomeActivity> home = open()) {
            setTime(start(Prayer.ISHA).minusSeconds(60));
            app.sendBroadcast(new Intent(Intent.ACTION_TIME_TICK));
            waitForWork();
            home.onActivity(activity -> assertEquals("In 1 min", text(activity, R.id.next_left)));
            setTime(start(Prayer.ISHA));
            app.sendBroadcast(new Intent(Intent.ACTION_TIME_TICK));
            waitForWork();
            home.onActivity(activity -> {
                assertEquals("Isha", text(activity, R.id.tonight_range));
                assertTrue(text(activity, R.id.started).endsWith("· Now"));
                assertEquals("Fajr", text(activity, R.id.next_name));
            });
        }
    }

    /** AC-081-8: between sunrise and Dhuhr no prayer has started. */
    @Test
    public void aVoluntaryPrayerHasNoStart() throws Exception {
        setTime(Instant.parse("2027-06-15T09:00:00Z"));
        try (ActivityScenario<HomeActivity> home = open()) {
            home.onActivity(activity -> {
                assertEquals(View.GONE, activity.findViewById(R.id.started).getVisibility());
                assertEquals("Dhuhr", text(activity, R.id.next_name));
            });
        }
    }

    /** AC-064-4: on a tablet, the minutes stand beside the last prayer and the next one only. */
    @Test
    public void theWholeDayKeepsItsColumns() throws Exception {
        RuntimeEnvironment.setQualifiers("en-w800dp-h1280dp-port-mdpi");
        try (ActivityScenario<HomeActivity> home = open()) {
            home.onActivity(activity -> {
                ViewGroup times = activity.findViewById(R.id.times);
                assertEquals(View.VISIBLE, times.getVisibility());
                for (Prayer prayer : Prayer.values()) {
                    boolean counts = prayer == Prayer.MAGHRIB || prayer == Prayer.ISHA;
                    View left = times.getChildAt(prayer.ordinal()).findViewById(R.id.left);
                    assertEquals(counts ? View.VISIBLE : View.INVISIBLE, left.getVisibility());
                }
            });
        }
    }

    /** AC-081-9: two tools are rows, three or more are pictures. */
    @Test
    public void twoToolsAreRows() throws Exception {
        try (ActivityScenario<HomeActivity> home = open()) {
            home.onActivity(activity -> {
                assertEquals(View.GONE, activity.findViewById(R.id.tools).getVisibility());
                View qibla = activity.findViewById(R.id.qibla_row);
                assertEquals(View.VISIBLE, qibla.getVisibility());
                qibla.findViewById(R.id.row).performClick();
                assertEquals(
                        QiblaActivity.class.getName(),
                        shadowOf(activity).getNextStartedActivity().getComponent().getClassName());
            });
        }
        app.accounts()
                .signUp("Sara Benali", "sara@example.org", "tarawih-1448".toCharArray(), "16");
        try (ActivityScenario<HomeActivity> home = open()) {
            home.onActivity(activity -> {
                assertEquals(View.VISIBLE, activity.findViewById(R.id.tools).getVisibility());
                assertEquals(View.GONE, activity.findViewById(R.id.qibla_row).getVisibility());
            });
        }
    }

    private static String text(HomeActivity activity, int view) {
        return activity.<TextView>findViewById(view).getText().toString();
    }

    private ActivityScenario<HomeActivity> open() throws Exception {
        ActivityScenario<HomeActivity> home = ActivityScenario.launch(HomeActivity.class);
        waitForWork();
        return home;
    }

    private void waitForWork() throws Exception {
        for (int i = 0; i < 4; i++) {
            shadowOf(Looper.getMainLooper()).idle();
            CountDownLatch done = new CountDownLatch(1);
            app.background().execute(done::countDown);
            done.await();
        }
        shadowOf(Looper.getMainLooper()).idle();
    }
}
