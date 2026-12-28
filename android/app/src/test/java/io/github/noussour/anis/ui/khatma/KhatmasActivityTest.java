package io.github.noussour.anis.ui.khatma;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.widget.ListView;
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
import java.util.List;
import java.util.concurrent.CountDownLatch;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

/** Tests of the khatmas list screen on a real database. */
@RunWith(AndroidJUnit4.class)
@Config(qualifiers = "w411dp-h891dp")
public class KhatmasActivityTest {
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

    /** AC-011-1: active khatma is shown in the hero, other khatmas below; filters hide the hero. */
    @Test
    public void activeKhatmaStandsInTheHeroAndOthersFollowBelow() throws Exception {
        int last = app.quran().mushaf().last();
        long finished =
                app.khatmas()
                        .create(
                                user,
                                new KhatmaDraft(
                                        "Ramadan 1447",
                                        KhatmaKind.TARAWIH,
                                        0,
                                        LocalDate.of(2026, 2, 18),
                                        29,
                                        8,
                                        0,
                                        last,
                                        ""));
        app.khatmas().logNight(user, finished, 1, last, 45, List.of());
        app.khatmas()
                .create(
                        user,
                        new KhatmaDraft(
                                "Ramadan 1448",
                                KhatmaKind.TARAWIH,
                                0,
                                LocalDate.of(2027, 2, 7),
                                29,
                                8,
                                0,
                                last,
                                ""));

        try (ActivityScenario<KhatmasActivity> screen =
                ActivityScenario.launch(new Intent(app, KhatmasActivity.class))) {
            waitForWork();
            screen.onActivity(activity -> {
                assertEquals(View.VISIBLE, activity.findViewById(R.id.hero).getVisibility());
                assertEquals(
                        "Ramadan 1448",
                        activity.<TextView>findViewById(R.id.hero_name).getText().toString());
                assertEquals(View.VISIBLE, activity.findViewById(R.id.hero_pray).getVisibility());
                ListView list = activity.findViewById(R.id.khatmas);
                assertEquals(1, list.getAdapter().getCount());

                // Opening filters hides the hero and restores every matching khatma to the list.
                activity.findViewById(R.id.filter).performClick();
                assertEquals(View.GONE, activity.findViewById(R.id.hero).getVisibility());
                assertEquals(2, list.getAdapter().getCount());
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
