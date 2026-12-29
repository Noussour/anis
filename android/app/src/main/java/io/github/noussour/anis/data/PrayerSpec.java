package io.github.noussour.anis.data;

import android.content.Context;
import io.github.noussour.anis.domain.City;
import io.github.noussour.anis.domain.PrayerTimes;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The cities and the prayer time parameters of shared/spec. Read once, then kept. */
public final class PrayerSpec {
    /** Algiers, until the person chooses. */
    public static final String DEFAULT_CITY = "16";

    private final Context context;
    private List<City> cities;
    private PrayerTimes.Method method;

    public PrayerSpec(Context context) {
        this.context = context.getApplicationContext();
    }

    /** Reads the files. Called in the background, so that the first screen finds them ready. */
    public void prepare() {
        cities();
        method();
    }

    public synchronized List<City> cities() {
        if (cities == null) {
            cities = readCities();
        }
        return cities;
    }

    private List<City> readCities() {
        try {
            JSONArray array = new JSONArray(Assets.text(context, "cities.json"));
            List<City> cities = new ArrayList<>(array.length());
            for (int i = 0; i < array.length(); i++) {
                JSONObject city = array.getJSONObject(i);
                cities.add(
                        new City(
                                city.getString("code"),
                                city.getString("ar"),
                                city.getString("en"),
                                city.optString("fr", city.getString("en")),
                                city.getDouble("latitude"),
                                city.getDouble("longitude"),
                                city.getDouble("declination")));
            }
            return Collections.unmodifiableList(cities);
        } catch (IOException | JSONException e) {
            throw new IllegalStateException("cities.json is part of the app", e);
        }
    }

    public City city(String code) {
        List<City> cities = cities();
        for (City city : cities) {
            if (city.code().equals(code)) {
                return city;
            }
        }
        return code.equals(DEFAULT_CITY) ? cities.get(0) : city(DEFAULT_CITY);
    }

    public synchronized PrayerTimes.Method method() {
        if (method == null) {
            method = readMethod();
        }
        return method;
    }

    private PrayerTimes.Method readMethod() {
        try {
            JSONObject spec = new JSONObject(Assets.text(context, "prayer.json"));
            return new PrayerTimes.Method(
                    spec.getDouble("utcOffsetHours"),
                    spec.getDouble("fajrAngle"),
                    spec.getDouble("ishaAngle"),
                    spec.getDouble("asrShadow"),
                    spec.getDouble("maghribOffsetMinutes"),
                    spec.getString("status").equals("verified"));
        } catch (IOException | JSONException e) {
            throw new IllegalStateException("prayer.json is part of the app", e);
        }
    }
}
