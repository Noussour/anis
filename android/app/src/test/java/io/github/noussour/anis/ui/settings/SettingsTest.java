package io.github.noussour.anis.ui.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.provider.Settings.System;
import android.widget.TextView;
import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.google.android.material.slider.Slider;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.home.HomeActivity;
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
            screen.onActivity(activity -> {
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

    /** AC-084-1, AC-084-2: the words grow, on the other screens too, and not the Quran text. */
    @Test
    public void theWordsOfTheAppGrowAndNotTheQuran() {
        float[] sizes = new float[4];
        try (ActivityScenario<HomeActivity> home =
                ActivityScenario.launch(new Intent(app, HomeActivity.class))) {
            home.moveToState(Lifecycle.State.CREATED);
            try (ActivityScenario<SettingsActivity> screen = open()) {
                screen.onActivity(activity -> {
                    sizes[0] = size(activity, R.id.text_example);
                    sizes[1] = size(activity, R.id.example);
                    activity.<Slider>findViewById(R.id.text_size).setValue(15);
                });
                screen.onActivity(activity -> {
                    sizes[2] = size(activity, R.id.text_example);
                    sizes[3] = size(activity, R.id.example);
                });
            }
            home.moveToState(Lifecycle.State.RESUMED);
            home.onActivity(activity -> assertEquals(1.5f, scale(activity), 0.001f));
        }
        assertEquals(150, app.settings().textSize());
        assertTrue(sizes[2] > sizes[0] * 1.3f);
        assertEquals(sizes[1], sizes[3], 0.01f);
    }

    /** AC-084-1. */
    @Test
    public void aPhoneWithVeryLargeTextIsNotGoneBeyond() {
        app.settings().setTextSize(160);
        RuntimeEnvironment.setFontScale(1.5f);
        try (ActivityScenario<SettingsActivity> screen = open()) {
            screen.onActivity(activity -> assertEquals(2, scale(activity), 0.001f));
        }
    }

    private static float size(Activity activity, int view) {
        return activity.<TextView>findViewById(view).getTextSize();
    }

    private static float scale(Activity activity) {
        return activity.getResources().getConfiguration().fontScale;
    }
}
