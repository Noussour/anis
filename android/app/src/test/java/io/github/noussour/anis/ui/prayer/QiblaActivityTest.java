package io.github.noussour.anis.ui.prayer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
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
    /** From the magnetic north, in Algiers. */
    private static final int QIBLA = 103;

    private final FakeCompass compass =
            new FakeCompass(ApplicationProvider.getApplicationContext());

    @Test
    public void saysWhenTheQiblaIsAhead() {
        try (ActivityScenario<QiblaActivity> screen =
                ActivityScenario.launch(QiblaActivity.class)) {
            screen.onActivity(activity -> {
                compass.read(10);
                String away = words(activity, R.id.turn);
                compass.read(10, QIBLA);
                assertNotEquals(away, words(activity, R.id.turn));
                assertEquals(activity.getString(R.string.qibla_ahead), words(activity, R.id.turn));
                assertFalse(words(activity, R.id.angle).contains("\n"));
            });
        }
    }

    @Test
    public void saysTheErrorOfARoughCompass() {
        try (ActivityScenario<QiblaActivity> screen =
                ActivityScenario.launch(QiblaActivity.class)) {
            screen.onActivity(activity -> {
                compass.read(30, QIBLA);
                assertEquals(activity.getString(R.string.qibla_ahead), words(activity, R.id.turn));
                String rough = activity.getString(R.string.qibla_rough, 30);
                assertTrue(words(activity, R.id.angle).endsWith("\n" + rough));
                compass.read(10, QIBLA);
                assertFalse("the compass got better", words(activity, R.id.angle).contains(rough));
            });
        }
    }

    /** AC-070-2. A Pixel 8 Pro said 90 degrees, and the dial never came. */
    @Test
    public void turnsWithAPoorCompassButNeverSaysAhead() {
        try (ActivityScenario<QiblaActivity> screen =
                ActivityScenario.launch(QiblaActivity.class)) {
            screen.onActivity(activity -> {
                compass.read(10);
                String angle = words(activity, R.id.angle);
                compass.read(90, QIBLA);
                assertEquals(View.VISIBLE, activity.findViewById(R.id.found).getVisibility());
                assertTrue(activity.findViewById(R.id.dial).getAlpha() < 1);
                assertEquals(
                        activity.getString(R.string.qibla_calibrate), words(activity, R.id.turn));
                String rough = activity.getString(R.string.qibla_rough, 90);
                assertEquals(angle + "\n" + rough, words(activity, R.id.angle));
                compass.read(10);
                assertEquals(1, activity.findViewById(R.id.dial).getAlpha(), 0);
            });
        }
    }

    private static String words(QiblaActivity activity, int view) {
        return ((TextView) activity.findViewById(view)).getText().toString();
    }
}
