package io.github.noussour.anis.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.R;
import io.github.noussour.anis.ui.home.HomeActivity;
import io.github.noussour.anis.ui.khatma.KhatmaActivity;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;

/** The nights on the home screen and in a khatma, and what can be done with each of them. */
@RunWith(AndroidJUnit4.class)
public class NightsTest extends ScreenDrawing {
    /** FR-012. */
    @Test
    public void homeShowsTheNightsAroundTonight() throws Exception {
        demoKhatma();
        try (ActivityScenario<Activity> screen = open(new Intent(app, HomeActivity.class))) {
            screen.onActivity(activity -> {
                List<String> nights = new ArrayList<>();
                ViewGroup month = activity.findViewById(R.id.month);
                for (int i = 0; i < month.getChildCount(); i++) {
                    nights.add(((TextView) month.getChildAt(i)).getText().toString());
                }
                assertEquals(List.of("2", "3", "4", "5", "6", "7", "8"), nights);
                assertTrue(month.isClickable());
            });
        }
    }

    /** FR-060. */
    @Test
    public void homeShowsTheFivePrayersAndMarksTheNextOne() throws Exception {
        demoKhatma();
        try (ActivityScenario<Activity> screen = open(new Intent(app, HomeActivity.class))) {
            screen.onActivity(activity -> {
                List<String> marked = new ArrayList<>();
                ViewGroup prayers = activity.findViewById(R.id.next_prayer);
                assertEquals(5, prayers.getChildCount());
                for (int i = 0; i < prayers.getChildCount(); i++) {
                    View prayer = prayers.getChildAt(i);
                    if (prayer.findViewById(R.id.mark).getVisibility() == View.VISIBLE) {
                        marked.add(prayer.<TextView>findViewById(R.id.name).getText().toString());
                    }
                }
                assertEquals(List.of(activity.getString(R.string.prayer_isha)), marked);
            });
        }
    }

    /** FR-012, FR-015: a night opens under its row, and only one at a time. */
    @Test
    public void aNightOpensUnderItsRow() throws Exception {
        long khatma = demoKhatma();
        Intent intent = new Intent(app, KhatmaActivity.class).putExtra("khatmaId", khatma);
        try (ActivityScenario<Activity> screen = open(intent)) {
            screen.onActivity(activity -> {
                assertNull(activity.findViewById(R.id.log));
                assertEquals(View.VISIBLE, activity.findViewById(R.id.pray).getVisibility());
                moon(activity, 2).performClick();
            });
            waitForWork();
            screen.onActivity(activity -> {
                TextView log = row(activity, 2).findViewById(R.id.log);
                assertEquals(activity.getString(R.string.khatma_edit), log.getText().toString());
                assertTrue(moon(activity, 2).isSelected());
                // Another night is prayed now, so the button would be about the wrong one.
                assertEquals(View.GONE, activity.findViewById(R.id.pray).getVisibility());
                row(activity, 5).findViewById(R.id.row).performClick();
                assertNull(row(activity, 2).findViewById(R.id.log));
                TextView add = row(activity, 5).findViewById(R.id.log);
                assertEquals(activity.getString(R.string.night_log), add.getText().toString());
                assertEquals(View.VISIBLE, activity.findViewById(R.id.pray).getVisibility());
            });
            screen.recreate();
            waitForWork();
            screen.onActivity(activity -> {
                assertTrue(moon(activity, 5).isSelected()); // It stays open after a turn.
                row(activity, 5).findViewById(R.id.row).performClick();
                assertNull(activity.findViewById(R.id.log));
                assertFalse(moon(activity, 5).isSelected());
            });
        }
    }

    /** Fingers need 48 dp, also on the narrowest phones. */
    @Test
    public void everyMoonIsLargeEnoughToTouch() throws Exception {
        long khatma = demoKhatma();
        Intent intent = new Intent(app, KhatmaActivity.class).putExtra("khatmaId", khatma);
        for (String width : new String[] {"w320dp", "w360dp", "w411dp"}) {
            RuntimeEnvironment.setQualifiers("en-" + width + "-h640dp-mdpi");
            try (ActivityScenario<Activity> screen = open(intent)) {
                screen.onActivity(activity -> {
                    View moon = moon(activity, 1);
                    assertTrue(width + ": " + moon.getWidth(), moon.getWidth() >= 48);
                    assertTrue(width + ": " + moon.getHeight(), moon.getHeight() >= 48);
                });
            }
        }
    }

    private static View moon(Activity activity, int night) {
        return activity.<ViewGroup>findViewById(R.id.nights).getChildAt(night - 1);
    }

    private static View row(Activity activity, int night) {
        return activity.<ViewGroup>findViewById(R.id.list).getChildAt(night - 1);
    }

    private ActivityScenario<Activity> open(Intent intent) throws Exception {
        ActivityScenario<Activity> screen = ActivityScenario.launch(intent);
        waitForWork();
        return screen;
    }
}
