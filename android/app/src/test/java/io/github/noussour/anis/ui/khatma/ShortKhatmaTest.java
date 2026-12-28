package io.github.noussour.anis.ui.khatma;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.KhatmaDraft;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.School;
import io.github.noussour.anis.ui.account.SignUpActivity;
import io.github.noussour.anis.ui.home.HomeActivity;
import io.github.noussour.anis.ui.tarawih.PrepareActivity;
import java.util.concurrent.CountDownLatch;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/** One short surah in 29 nights: some nights, the first one included, have no verse. */
@RunWith(AndroidJUnit4.class)
public class ShortKhatmaTest {
    private App app;
    private long khatma;

    @Before
    public void setUp() throws Exception {
        app = ApplicationProvider.getApplicationContext();
        long user =
                app.accounts()
                        .signUp(
                                "Sara",
                                "sara@example.org",
                                "correct horse".toCharArray(),
                                "16",
                                School.MALIKI);
        khatma =
                app.khatmas()
                        .create(
                                user,
                                new KhatmaDraft(
                                        "Short",
                                        KhatmaKind.TARAWIH,
                                        0,
                                        app.now().toLocalDate(),
                                        29,
                                        8,
                                        0,
                                        7,
                                        ""));
    }

    @Test
    public void homeSaysThatNothingIsPlanned() throws Exception {
        try (ActivityScenario<HomeActivity> screen = open(HomeActivity.class)) {
            screen.onActivity(activity -> {
                assertEquals(
                        activity.getString(R.string.night_nothing),
                        activity.<TextView>findViewById(R.id.title).getText().toString());
                // The everyday prayer needs no plan (AC-081-1).
                assertEquals(View.VISIBLE, activity.findViewById(R.id.pray).getVisibility());
            });
        }
    }

    @Test
    public void theOtherScreensOpen() throws Exception {
        try (ActivityScenario<KhatmaActivity> screen = open(KhatmaActivity.class)) {
            screen.onActivity(activity -> assertFalse(activity.isFinishing()));
        }
        try (ActivityScenario<NightActivity> screen = open(NightActivity.class)) {
            screen.onActivity(activity -> assertFalse(activity.isFinishing()));
        }
        // There is nothing to pray, so this one closes.
        try (ActivityScenario<PrepareActivity> screen = open(PrepareActivity.class)) {
            screen.onActivity(activity -> assertTrue(activity.isFinishing()));
        }
    }

    /** Turning the phone while the password is hashed must not ask for the account again. */
    @Test
    public void signUpClosesWhenTheAccountExistsAfterATurn() throws Exception {
        try (ActivityScenario<SignUpActivity> screen = open(SignUpActivity.class)) {
            screen.recreate();
            waitForWork();
            screen.onActivity(activity -> assertTrue(activity.isFinishing()));
        }
    }

    private <T extends Activity> ActivityScenario<T> open(Class<T> type) throws Exception {
        ActivityScenario<T> screen =
                ActivityScenario.launch(new Intent(app, type).putExtra("khatmaId", khatma));
        waitForWork();
        return screen;
    }

    private void waitForWork() throws Exception {
        for (int i = 0; i < 4; i++) {
            CountDownLatch done = new CountDownLatch(1);
            app.background().execute(done::countDown); // One thread: runs after the earlier work.
            done.await();
            shadowOf(Looper.getMainLooper()).idle();
        }
    }
}
