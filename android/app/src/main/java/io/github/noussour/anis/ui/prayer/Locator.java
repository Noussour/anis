package io.github.noussour.anis.ui.prayer;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.os.CancellationSignal;
import androidx.core.content.ContextCompat;
import androidx.core.location.LocationManagerCompat;
import io.github.noussour.anis.App;
import io.github.noussour.anis.domain.Cities;
import io.github.noussour.anis.domain.City;
import java.time.Duration;
import java.util.function.Consumer;

/**
 * The nearest city, from the approximate place of the phone (FR-065). The place itself is dropped
 * at once: it is not kept, written in a log or sent.
 */
public final class Locator {
    /** Nobody changes city faster than this. */
    private static final long FRESH = Duration.ofMinutes(30).toMillis();

    private Locator() {}

    static boolean isAllowed(Context context) {
        return ContextCompat.checkSelfPermission(
                        context, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    static boolean isOn(Context context) {
        LocationManager places = context.getSystemService(LocationManager.class);
        return places != null && LocationManagerCompat.isLocationEnabled(places);
    }

    /**
     * Gives {@code then} the place, on the main thread, or null when the phone cannot tell within
     * half a minute.
     */
    static void find(Context context, CancellationSignal stop, Consumer<Location> then) {
        LocationManager places = context.getSystemService(LocationManager.class);
        String provider = places == null ? null : provider(places);
        if (provider == null || !isAllowed(context)) {
            then.accept(null);
            return;
        }
        try {
            Location last = places.getLastKnownLocation(provider);
            if (last != null && System.currentTimeMillis() - last.getTime() < FRESH) {
                then.accept(last);
                return;
            }
            LocationManagerCompat.getCurrentLocation(
                    places, provider, stop, ContextCompat.getMainExecutor(context), then::accept);
        } catch (SecurityException e) { // Taken back a moment ago.
            then.accept(null);
        }
    }

    /** Before Android 12, the satellites need the exact place, which Anis never asks for. */
    private static String provider(LocationManager places) {
        boolean recent = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S;
        if (recent && places.isProviderEnabled(LocationManager.FUSED_PROVIDER)) {
            return LocationManager.FUSED_PROVIDER;
        }
        if (places.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            return LocationManager.NETWORK_PROVIDER;
        }
        return recent && places.isProviderEnabled(LocationManager.GPS_PROVIDER)
                ? LocationManager.GPS_PROVIDER
                : null;
    }

    /**
     * For a person who chose to use their place: the city changes with them, and {@code onChange}
     * runs. Nothing is asked, and nothing happens far from every city.
     */
    public static void follow(App app, Runnable onChange) {
        if (!app.settings().cityFollows() || !isAllowed(app) || !isOn(app)) {
            return;
        }
        find(
                app,
                new CancellationSignal(),
                place -> {
                    if (place == null || !app.settings().cityFollows()) {
                        return;
                    }
                    City city = nearest(app, place);
                    if (city != null && !city.code().equals(app.settings().city())) {
                        Reminder.useCity(app, city.code());
                        onChange.run();
                    }
                });
    }

    static City nearest(App app, Location place) {
        return Cities.nearest(app.prayers().cities(), place.getLatitude(), place.getLongitude());
    }
}
