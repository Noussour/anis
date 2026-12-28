package io.github.noussour.anis.ui.khatma;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.KhatmaDraft;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.School;
import java.time.LocalDate;
import java.util.concurrent.CountDownLatch;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

/** Tests of the khatma screen on a real database. */
@RunWith(AndroidJUnit4.class)
public class KhatmaActivityTest {
    private App app;
    private long user;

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
    }

    /** AC-012-2: a week in a row on a tablet, and moons larger than on a phone. */
    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    public void moonsFillTheSkyOfATablet() throws Exception {
        long khatma =
                app.khatmas()
                        .create(
                                user,
                                new KhatmaDraft(
                                        "Ramadan",
                                        KhatmaKind.TARAWIH,
                                        0,
                                        LocalDate.of(2027, 2, 7),
                                        29,
                                        8,
                                        0,
                                        app.quran().mushaf().last(),
                                        ""));
        try (ActivityScenario<KhatmaActivity> screen =
                ActivityScenario.launch(
                        new Intent(app, KhatmaActivity.class).putExtra("khatmaId", khatma))) {
            waitForWork();
            screen.onActivity(activity -> {
                ViewGroup moons = activity.findViewById(R.id.nights);
                assertEquals(moons.getChildAt(0).getTop(), moons.getChildAt(6).getTop());
                assertTrue(moons.getChildAt(7).getTop() > moons.getChildAt(6).getTop());
                assertTrue(moons.getHeight() > activity.getWindow().getDecorView().getHeight() / 2);
            });
        }
    }

    /**
     * AC-012-1: two upcoming nights appear under the chosen one, and tapping opens across months.
     */
    @Test
    public void nextTwoNightsOpenAlsoInTheNextMonth() throws Exception {
        long khatma =
                app.khatmas()
                        .create(
                                user,
                                new KhatmaDraft(
                                        "Two months",
                                        KhatmaKind.DAILY,
                                        0,
                                        LocalDate.of(2027, 2, 7),
                                        60,
                                        1,
                                        0,
                                        app.quran().mushaf().last(),
                                        ""));
        try (ActivityScenario<KhatmaActivity> screen =
                ActivityScenario.launch(
                        new Intent(app, KhatmaActivity.class).putExtra("khatmaId", khatma))) {
            waitForWork();
            screen.onActivity(activity -> {
                LinearLayout rows = activity.findViewById(R.id.nights_after);
                assertEquals(View.VISIBLE, activity.findViewById(R.id.after).getVisibility());
                assertEquals(2, rows.getChildCount());
                // Jump to day 30, the last moon of the first month.
                ((ViewGroup) activity.findViewById(R.id.nights)).getChildAt(29).performClick();
                assertEquals(2, rows.getChildCount());
                assertEquals(
                        "31",
                        rows.getChildAt(0)
                                .<TextView>findViewById(R.id.number)
                                .getText()
                                .toString());
                assertEquals(
                        "32",
                        rows.getChildAt(1)
                                .<TextView>findViewById(R.id.number)
                                .getText()
                                .toString());

                // Tap day 31: the moon grid moves to the second month (days 31-60).
                rows.getChildAt(0).performClick();
                assertEquals(
                        "32",
                        rows.getChildAt(0)
                                .<TextView>findViewById(R.id.number)
                                .getText()
                                .toString());
                assertEquals(
                        "33",
                        rows.getChildAt(1)
                                .<TextView>findViewById(R.id.number)
                                .getText()
                                .toString());
                assertEquals(
                        true,
                        ((ViewGroup) activity.findViewById(R.id.nights))
                                .getChildAt(0)
                                .isSelected());

                // On the last day, nothing comes after it.
                ((ViewGroup) activity.findViewById(R.id.nights)).getChildAt(29).performClick();
                assertEquals(View.GONE, activity.findViewById(R.id.after).getVisibility());
            });
        }
    }

    private void waitForWork() throws Exception {
        for (int i = 0; i < 4; i++) {
            CountDownLatch done = new CountDownLatch(1);
            app.background().execute(done::countDown);
            done.await();
            shadowOf(Looper.getMainLooper()).idle();
        }
    }
}
