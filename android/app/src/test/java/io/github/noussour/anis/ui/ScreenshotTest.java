package io.github.noussour.anis.ui;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Intent;
import android.os.Looper;
import android.widget.ListView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.github.takahirom.roborazzi.RoborazziKt;
import com.github.takahirom.roborazzi.RoborazziOptions;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.ui.plan.PlanActivity;
import io.github.noussour.anis.ui.welcome.WelcomeActivity;
import java.util.concurrent.CountDownLatch;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Draws each screen without an emulator. `make android-screens` writes the images. */
@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 37)
public class ScreenshotTest {
    private static final String PHONE = "-w411dp-h891dp-notnight-420dpi";
    private static final String PHONE_DARK = "-w411dp-h891dp-night-420dpi";

    @Test
    @Config(qualifiers = "ar-rDZ" + PHONE)
    public void welcomeArabic() throws Exception {
        capture(WelcomeActivity.class, "welcome_ar_light");
    }

    @Test
    @Config(qualifiers = "en" + PHONE_DARK)
    public void welcomeEnglishDark() throws Exception {
        capture(WelcomeActivity.class, "welcome_en_dark");
    }

    @Test
    @Config(qualifiers = "ar-rDZ" + PHONE_DARK)
    public void planArabicDark() throws Exception {
        capture(PlanActivity.class, "plan_ar_dark");
    }

    @Test
    @Config(qualifiers = "en" + PHONE)
    public void planEnglish() throws Exception {
        capture(PlanActivity.class, "plan_en_light");
    }

    private static void capture(Class<? extends Activity> screen, String name) throws Exception {
        App app = ApplicationProvider.getApplicationContext();
        try (ActivityScenario<? extends Activity> scenario =
                ActivityScenario.launch(new Intent(app, screen))) {
            CountDownLatch loaded = new CountDownLatch(1);
            app.background()
                    .execute(loaded::countDown); // One thread: runs after the screen's own work.
            loaded.await();
            shadowOf(Looper.getMainLooper()).idle();
            scenario.onActivity(activity -> {
                ListView nights = activity.findViewById(R.id.nights);
                if (nights != null) {
                    assertEquals("29 nights, a header and a footer", 31, nights.getCount());
                }
            });
            RoborazziKt.captureScreenRoboImage(
                    "src/test/screenshots/" + name + ".png", new RoborazziOptions());
        }
    }
}
