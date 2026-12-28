package io.github.noussour.anis.ui.prayer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.R;
import org.junit.Test;
import org.junit.runner.RunWith;

/** FR-070: the real screen with a compass that says how wrong it may be. */
@RunWith(AndroidJUnit4.class)
public class QiblaActivityTest {
    private final FakeCompass compass =
            new FakeCompass(ApplicationProvider.getApplicationContext());

    @Test
    public void showsTheDialAloneWithAnExactCompass() {
        try (ActivityScenario<QiblaActivity> screen =
                ActivityScenario.launch(QiblaActivity.class)) {
            screen.onActivity(activity -> {
                compass.read(10);
                assertDial(activity, true);
                assertFalse(words(activity, R.id.angle).contains("\n"));
            });
        }
    }

    /** A Pixel 8 Pro says 30 degrees all the time, and the dial never came. */
    @Test
    public void showsTheDialAndTheErrorOfARoughCompass() {
        try (ActivityScenario<QiblaActivity> screen =
                ActivityScenario.launch(QiblaActivity.class)) {
            screen.onActivity(activity -> {
                compass.read(30);
                assertDial(activity, true);
                String rough = activity.getString(R.string.qibla_rough, 30);
                assertTrue(words(activity, R.id.angle).endsWith("\n" + rough));
                compass.read(10);
                assertFalse("the compass got better", words(activity, R.id.angle).contains(rough));
            });
        }
    }

    /** AC-070-2: the angle stays, next to the way to recalibrate. */
    @Test
    public void showsTheAngleWithoutTheDialWithAPoorCompass() {
        try (ActivityScenario<QiblaActivity> screen =
                ActivityScenario.launch(QiblaActivity.class)) {
            screen.onActivity(activity -> {
                compass.read(10);
                String angle = words(activity, R.id.angle);
                compass.read(180);
                assertDial(activity, false);
                assertEquals(angle, words(activity, R.id.angle_alone));
            });
        }
    }

    private static void assertDial(QiblaActivity activity, boolean shown) {
        int dial = shown ? View.VISIBLE : View.GONE;
        int calibration = shown ? View.GONE : View.VISIBLE;
        assertEquals(dial, activity.findViewById(R.id.found).getVisibility());
        assertEquals(calibration, activity.findViewById(R.id.calibration).getVisibility());
    }

    private static String words(QiblaActivity activity, int view) {
        return ((TextView) activity.findViewById(view)).getText().toString();
    }
}
