package io.github.noussour.anis.ui;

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
import io.github.noussour.anis.ui.account.LoginActivity;
import io.github.noussour.anis.ui.home.HomeActivity;
import io.github.noussour.anis.ui.welcome.WelcomeActivity;
import org.junit.Test;
import org.junit.runner.RunWith;

/** FR-082: the pages of the first start. */
@RunWith(AndroidJUnit4.class)
public class WelcomeTest {
    private final App app = ApplicationProvider.getApplicationContext();

    private static void tap(Activity activity, int button) {
        activity.findViewById(button).performClick();
        shadowOf(Looper.getMainLooper()).idle();
    }

    private static String text(Activity activity, int view) {
        return activity.<TextView>findViewById(view).getText().toString();
    }

    private void checkOpened(Activity from, Class<? extends Activity> screen) {
        Intent opened = shadowOf(from).getNextStartedActivity();
        assertEquals(screen.getName(), opened.getComponent().getClassName());
    }

    /** AC-082-1: five pages, then the app or an account. */
    @Test
    public void nextLeadsThroughThePagesToHome() {
        try (ActivityScenario<WelcomeActivity> screen =
                ActivityScenario.launch(WelcomeActivity.class)) {
            screen.onActivity(activity -> {
                for (int page = 1; page < 5; page++) {
                    assertEquals(
                            activity.getString(R.string.welcome_next), text(activity, R.id.start));
                    tap(activity, R.id.start);
                }
                assertEquals(
                        activity.getString(R.string.welcome_start), text(activity, R.id.start));
                tap(activity, R.id.login);
                checkOpened(activity, LoginActivity.class);
                assertFalse(app.settings().welcomeSeen());
                tap(activity, R.id.start);
                checkOpened(activity, HomeActivity.class);
            });
        }
        assertTrue(app.settings().welcomeSeen());
    }

    /** AC-082-2. */
    @Test
    public void oneTapSkipsEverything() {
        try (ActivityScenario<WelcomeActivity> screen =
                ActivityScenario.launch(WelcomeActivity.class)) {
            screen.onActivity(activity -> {
                tap(activity, R.id.login);
                checkOpened(activity, HomeActivity.class);
            });
        }
        assertTrue(app.settings().welcomeSeen());
    }

    /** AC-082-3: Back goes one page back, and turning the phone keeps the page. */
    @Test
    public void backAndRotationKeepThePlace() {
        try (ActivityScenario<WelcomeActivity> screen =
                ActivityScenario.launch(WelcomeActivity.class)) {
            screen.onActivity(activity -> {
                for (int page = 1; page < 5; page++) {
                    tap(activity, R.id.start);
                }
            });
            screen.recreate();
            screen.onActivity(activity -> {
                String start = activity.getString(R.string.welcome_start);
                assertEquals(start, text(activity, R.id.start));
                activity.getOnBackPressedDispatcher().onBackPressed();
                shadowOf(Looper.getMainLooper()).idle();
                String next = activity.getString(R.string.welcome_next);
                assertEquals(next, text(activity, R.id.start));
                assertFalse(activity.isFinishing());
            });
        }
    }

    /** AC-082-4: the tour from the settings returns there and never offers to log in. */
    @Test
    public void theTourReturnsToTheSettings() {
        app.settings().setWelcomeSeen();
        Intent tour = new Intent(app, WelcomeActivity.class).putExtra("tour", true);
        try (ActivityScenario<WelcomeActivity> screen = ActivityScenario.launch(tour)) {
            screen.onActivity(activity -> {
                for (int page = 1; page < 5; page++) {
                    tap(activity, R.id.start);
                }
                assertEquals(View.INVISIBLE, activity.findViewById(R.id.login).getVisibility());
                tap(activity, R.id.start);
                assertTrue(activity.isFinishing());
                assertEquals(null, shadowOf(activity).getNextStartedActivity());
            });
        }
    }
}
