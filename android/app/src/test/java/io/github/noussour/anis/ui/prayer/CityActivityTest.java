package io.github.noussour.anis.ui.prayer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.location.Location;
import android.location.LocationManager;
import android.os.Looper;
import android.widget.ListView;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import java.time.Instant;
import java.time.LocalTime;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.shadows.ShadowLocationManager;

/** FR-065: the city of the prayer times. */
@RunWith(AndroidJUnit4.class)
public class CityActivityTest {
    private App app;
    private ShadowLocationManager places;

    @Before
    public void setUp() {
        app = ApplicationProvider.getApplicationContext();
        places = shadowOf(app.getSystemService(LocationManager.class));
        places.setLocationEnabled(true);
        places.setProviderEnabled(LocationManager.FUSED_PROVIDER, true);
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION);
    }

    private void stand(double latitude, double longitude) {
        Location place = new Location(LocationManager.FUSED_PROVIDER);
        place.setLatitude(latitude);
        place.setLongitude(longitude);
        place.setTime(System.currentTimeMillis());
        places.simulateLocation(place);
    }

    /** The names are prepared in the background. */
    private static void waitForTheList(ActivityScenario<CityActivity> screen) {
        int[] rows = new int[1];
        for (int i = 0; i < 200 && rows[0] < 58; i++) {
            try {
                Thread.sleep(25);
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
            shadowOf(Looper.getMainLooper()).idle();
            screen.onActivity(
                    activity -> rows[0] = activity.<ListView>findViewById(R.id.cities).getCount());
        }
        assertTrue("the list is ready", rows[0] >= 58);
    }

    /** AC-060-3, AC-065-5: another country, with its own hours and its own method. */
    @Test
    public void aCityOfAnotherCountryChangesTheClock() {
        try (ActivityScenario<CityActivity> screen = ActivityScenario.launch(CityActivity.class)) {
            waitForTheList(screen);
            screen.onActivity(activity -> {
                activity.<TextView>findViewById(R.id.search).setText("tokyo");
                ListView list = activity.findViewById(R.id.cities);
                list.performItemClick(null, 1, 0);
            });
        }
        assertEquals("JP", app.prayers().city(app.settings().city()).country());
        Instant noon = Instant.parse("2027-02-15T03:00:00Z");
        assertEquals(LocalTime.NOON, Reminder.clock(app).hour(noon));
    }

    private static void locate(ActivityScenario<CityActivity> screen) {
        screen.onActivity(activity -> activity.findViewById(R.id.locate).performClick());
        shadowOf(Looper.getMainLooper()).idle();
    }

    /** AC-065-1, AC-065-2: one tap, then the city follows the person. */
    @Test
    public void oneTapFindsTheNearestCityAndFollows() {
        stand(35.85, -0.32);
        try (ActivityScenario<CityActivity> screen = ActivityScenario.launch(CityActivity.class)) {
            locate(screen);
        }
        assertEquals("31", app.settings().city());
        assertTrue(app.settings().cityFollows());

        stand(36.36, 6.61);
        Locator.follow(app, () -> {});
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals("25", app.settings().city());
    }

    /** AC-065-3: far from every city, nothing changes and the screen says so. */
    @Test
    public void farFromEveryCityNothingChanges() {
        stand(0, -30); // The Atlantic
        try (ActivityScenario<CityActivity> screen = ActivityScenario.launch(CityActivity.class)) {
            locate(screen);
            screen.onActivity(activity ->
                    assertEquals(
                            activity.getString(R.string.city_far),
                            activity.<TextView>findViewById(R.id.state).getText().toString()));
        }
        assertEquals("16", app.settings().city());
        assertFalse(app.settings().cityFollows());
    }

    /** AC-065-4: the list needs no permission, and a choice stops the following. */
    @Test
    public void aCityOfTheListStopsTheFollowing() {
        shadowOf(app).denyPermissions(Manifest.permission.ACCESS_COARSE_LOCATION);
        app.settings().setCityFollows(true);
        try (ActivityScenario<CityActivity> screen = ActivityScenario.launch(CityActivity.class)) {
            waitForTheList(screen);
            screen.onActivity(activity -> {
                activity.<TextView>findViewById(R.id.search).setText("bejaia");
                ListView list = activity.findViewById(R.id.cities);
                assertEquals(2, list.getCount()); // The button, then the city.
                list.performItemClick(null, 1, 0);
                assertTrue(activity.isFinishing());
            });
        }
        assertEquals("06", app.settings().city());
        assertFalse(app.settings().cityFollows());
    }
}
