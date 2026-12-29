package io.github.noussour.anis.ui.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.provider.Settings.System;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.ui.Words;
import java.time.LocalTime;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;

/** The choices of the settings screen. */
@RunWith(AndroidJUnit4.class)
public class SettingsTest {
    private final App app = ApplicationProvider.getApplicationContext();

    @Before
    public void setUp() {
        RuntimeEnvironment.setQualifiers("en-rUS");
    }

    private ActivityScenario<SettingsActivity> open() {
        return ActivityScenario.launch(new Intent(app, SettingsActivity.class));
    }

    /** AC-083-1. */
    @Test
    public void theHoursFollowTheChoiceThenThePhone() {
        LocalTime evening = LocalTime.of(18, 5);
        try (ActivityScenario<SettingsActivity> screen = open()) {
            screen.onActivity(
                    activity -> {
                        Words words = new Words(activity);
                        System.putString(app.getContentResolver(), System.TIME_12_24, "12");
                        assertTrue(words.time(evening).startsWith("6:05"));
                        activity.findViewById(R.id.hours_24).performClick();
                        assertEquals("18:05", words.time(evening));
                        activity.findViewById(R.id.hours_12).performClick();
                        System.putString(app.getContentResolver(), System.TIME_12_24, "24");
                        assertTrue(words.time(evening).startsWith("6:05"));
                        activity.findViewById(R.id.hours_system).performClick();
                        assertEquals("18:05", words.time(evening));
                        TextView whole = activity.findViewById(R.id.hours_24);
                        assertEquals("24 hours · 18:30", whole.getText().toString());
                    });
        }
        assertEquals(Settings.Hours.SYSTEM, app.settings().hours());
    }
}
