package io.github.noussour.anis.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Looper;
import android.view.View;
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
import org.robolectric.RuntimeEnvironment;

/** FR-082: the first start. */
@RunWith(AndroidJUnit4.class)
public class WelcomeTest {
    private final App app = ApplicationProvider.getApplicationContext();

    private static void tap(Activity activity, int button) {
        activity.findViewById(button).performClick();
        shadowOf(Looper.getMainLooper()).idle();
    }

    private void checkOpened(Activity from, Class<? extends Activity> screen) {
        Intent opened = shadowOf(from).getNextStartedActivity();
        assertEquals(screen.getName(), opened.getComponent().getClassName());
    }

    /** AC-082-1, AC-082-2: one page, then the app or an account. */
    @Test
    public void leadsToHomeOrToAnAccount() {
        try (ActivityScenario<WelcomeActivity> screen =
                ActivityScenario.launch(WelcomeActivity.class)) {
            screen.onActivity(activity -> {
                tap(activity, R.id.login);
                checkOpened(activity, LoginActivity.class);
                assertFalse(app.settings().welcomeSeen());
                tap(activity, R.id.start);
                checkOpened(activity, HomeActivity.class);
            });
        }
        assertTrue(app.settings().welcomeSeen());
    }

    /** AC-082-5: on a small phone with the largest text too, everything is on the screen. */
    @Test
    public void nothingScrolls() {
        for (String window :
                new String[] {"ar-w411dp-h891dp", "fr-w320dp-h533dp", "fr-w640dp-h360dp"}) {
            for (float size : new float[] {1, 2}) {
                RuntimeEnvironment.setQualifiers(window);
                RuntimeEnvironment.setFontScale(size);
                try (ActivityScenario<WelcomeActivity> screen =
                        ActivityScenario.launch(WelcomeActivity.class)) {
                    screen.onActivity(activity -> checkThatItFits(activity, window + " " + size));
                }
            }
        }
    }

    private static void checkThatItFits(Activity activity, String window) {
        View pane = activity.findViewById(R.id.first_pane);
        assertFalse(window, pane.canScrollVertically(1) || pane.canScrollVertically(-1));
        Rect whole = new Rect();
        for (int id : new int[] {R.id.title, R.id.body}) {
            View words = activity.findViewById(id);
            assertTrue(window, words.getGlobalVisibleRect(whole));
            assertEquals(window, words.getHeight(), whole.height());
        }
        Rect shown = new Rect();
        View last = activity.findViewById(R.id.login);
        assertTrue(window, last.getGlobalVisibleRect(shown));
        assertEquals(window, last.getHeight(), shown.height());
    }
}
