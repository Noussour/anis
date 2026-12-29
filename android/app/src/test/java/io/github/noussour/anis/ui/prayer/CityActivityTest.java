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
        stand(48.86, 2.35);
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
