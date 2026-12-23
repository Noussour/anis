package io.github.noussour.anis.ui;

import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Intent;
import android.os.Looper;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.github.takahirom.roborazzi.RoborazziKt;
import com.github.takahirom.roborazzi.RoborazziOptions;
import io.github.noussour.anis.App;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.domain.School;
import io.github.noussour.anis.ui.account.ChangePasswordActivity;
import io.github.noussour.anis.ui.account.EditProfileActivity;
import io.github.noussour.anis.ui.account.LoginActivity;
import io.github.noussour.anis.ui.account.ProfileActivity;
import io.github.noussour.anis.ui.account.SignUpActivity;
import io.github.noussour.anis.ui.home.HomeActivity;
import io.github.noussour.anis.ui.plan.PlanActivity;
import io.github.noussour.anis.ui.welcome.WelcomeActivity;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.CountDownLatch;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/**
 * Draws each screen without an emulator, in Arabic dark and in English light. `make
 * android-screens` writes the images; the other test runs only check that every screen opens.
 */
@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 37)
public class ScreenshotTest {
    private static final String PHONE = "-w411dp-h891dp-420dpi";
    private static final char[] PASSWORD = "ramadan-2027".toCharArray();

    private App app;

    @Before
    public void setUp() {
        app = ApplicationProvider.getApplicationContext();
        // The evening of the fifth night of the demo khatma.
        app.setClock(
                Clock.fixed(Instant.parse("2027-02-11T17:55:00Z"), ZoneId.of("Africa/Algiers")));
    }

    @Test
    public void welcome() throws Exception {
        draw("welcome", new Intent(app, WelcomeActivity.class));
    }

    @Test
    public void homeForAGuest() throws Exception {
        draw("home_guest", new Intent(app, HomeActivity.class));
    }

    @Test
    public void plan() throws Exception {
        draw("plan", new Intent(app, PlanActivity.class));
    }

    @Test
    public void login() throws Exception {
        draw("login", new Intent(app, LoginActivity.class));
    }

    @Test
    public void signUp() throws Exception {
        draw("sign_up", new Intent(app, SignUpActivity.class));
    }

    @Test
    public void profile() throws Exception {
        demoAccount();
        draw("profile", new Intent(app, ProfileActivity.class));
    }

    @Test
    public void editProfile() throws Exception {
        demoAccount();
        draw("profile_edit", new Intent(app, EditProfileActivity.class));
    }

    @Test
    public void changePassword() throws Exception {
        demoAccount();
        draw("password", new Intent(app, ChangePasswordActivity.class));
    }

    private long demoAccount() throws Exception {
        return app.accounts()
                .signUp("Sara Benali", "sara@example.org", PASSWORD, "16", School.MALIKI);
    }

    private void draw(String name, Intent screen) throws Exception {
        draw(name + "_ar_dark", screen, "ar-rDZ" + PHONE, Settings.Theme.DARK);
        draw(name + "_en_light", screen, "en" + PHONE, Settings.Theme.LIGHT);
    }

    private void draw(String name, Intent screen, String qualifiers, Settings.Theme theme)
            throws Exception {
        RuntimeEnvironment.setQualifiers(qualifiers);
        app.settings().setTheme(theme);
        app.applyTheme();
        try (ActivityScenario<Activity> ignored = ActivityScenario.launch(screen)) {
            waitForWork();
            RoborazziKt.captureScreenRoboImage(
                    "src/test/screenshots/" + name + ".png", new RoborazziOptions());
        }
    }

    /** A screen may start new work when the first one ends, so this waits several times. */
    private void waitForWork() throws Exception {
        for (int i = 0; i < 4; i++) {
            CountDownLatch done = new CountDownLatch(1);
            app.background().execute(done::countDown); // One thread: runs after the earlier work.
            done.await();
            shadowOf(Looper.getMainLooper()).idle();
        }
    }
}
