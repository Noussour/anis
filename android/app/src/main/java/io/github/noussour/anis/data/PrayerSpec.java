package io.github.noussour.anis.data;

import android.content.Context;
import io.github.noussour.anis.domain.City;
import io.github.noussour.anis.domain.PrayerTimes;
import java.io.IOException;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The cities and the prayer time parameters of shared/spec. Read once, then kept. */
public final class PrayerSpec {
    /** Algiers, until the person chooses. */
    public static final String DEFAULT_CITY = "16";

    private static final String ALGERIA = "DZ";

    private final Context context;
    private final Map<String, PrayerTimes.Method> methods = new HashMap<>();
    private JSONObject spec;

    /** Apart, so that the first screen of a person in Algeria never waits for the world. */
    private final Object worldLock = new Object();

    private Map<String, City> algeria;
    private Map<String, City> world;
    private List<City> cities;

    public PrayerSpec(Context context) {
        this.context = context.getApplicationContext();
    }

    /** Reads the files. Called in the background, so that the first screen finds them ready. */
    public void prepare() {
        method(city(DEFAULT_CITY));
        cities();
    }

    /** The capitals of the wilayas, then the rest of the world, the largest cities first. */
    public List<City> cities() {
        synchronized (worldLock) {
            if (cities == null) {
                List<City> all = new ArrayList<>(algeria().values());
                all.addAll(world().values());
                cities = Collections.unmodifiableList(all);
            }
            return cities;
        }
    }

    public City city(String code) {
        City city = algeria().get(code);
        if (city == null) {
            city = world().get(code);
        }
        return city == null ? algeria().get(DEFAULT_CITY) : city;
    }

    private synchronized Map<String, City> algeria() {
        if (algeria == null) {
            try {
                algeria = byCode(readAlgeria());
            } catch (IOException | JSONException e) {
                throw new IllegalStateException("cities.json is part of the app", e);
            }
        }
        return algeria;
    }

    private Map<String, City> world() {
        synchronized (worldLock) {
            if (world == null) {
                try {
                    world = byCode(readWorld());
                } catch (IOException e) {
                    throw new IllegalStateException("world.tsv is part of the app", e);
                }
            }
            return world;
        }
    }

    private static Map<String, City> byCode(List<City> cities) {
        Map<String, City> result = new LinkedHashMap<>(2 * cities.size());
        cities.forEach(city -> result.put(city.code(), city));
        return result;
    }

    private List<City> readAlgeria() throws IOException, JSONException {
        JSONArray array = new JSONArray(Assets.text(context, "cities.json"));
        ZoneId zone = ZoneId.of("Africa/Algiers");
        List<City> cities = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject city = array.getJSONObject(i);
            cities.add(
                    new City(
                            city.getString("code"),
                            city.getString("ar"),
                            city.getString("en"),
                            city.optString("fr", city.getString("en")),
                            ALGERIA,
                            zone,
                            city.getDouble("latitude"),
                            city.getDouble("longitude"),
                            city.getDouble("declination")));
        }
        return cities;
    }

    /** One city a line. An empty name is the same as the English one. */
    private List<City> readWorld() throws IOException {
        List<City> cities = new ArrayList<>();
        Map<String, ZoneId> zones = new HashMap<>();
        for (String line : Assets.text(context, "world.tsv").split("\n")) {
            String[] parts = line.split("\t");
            double longitude = Double.parseDouble(parts[7]);
            cities.add(
                    new City(
                            parts[0],
                            parts[2].isEmpty() ? parts[1] : parts[2],
                            parts[1],
                            parts[3].isEmpty() ? parts[1] : parts[3],
                            parts[4],
                            zones.computeIfAbsent(parts[5], name -> zone(name, longitude)),
                            Double.parseDouble(parts[6]),
                            longitude,
                            Double.parseDouble(parts[8])));
        }
        return cities;
    }

    /** An old phone may not know a new zone. The sun then gives the hour, without summer time. */
    private static ZoneId zone(String name, double longitude) {
        try {
            return ZoneId.of(name);
        } catch (DateTimeException e) {
            return ZoneOffset.ofHours((int) Math.round(longitude / 15));
        }
    }

    /** False until somebody compared the times with an official table. */
    public synchronized boolean isVerified() {
        return spec().optString("status").equals("verified");
    }

    /** The method of the country of this city. */
    public synchronized PrayerTimes.Method method(City city) {
        return methods.computeIfAbsent(city.country(), this::readMethod);
    }

    /** The same one with the Asr of the Hanafi school, which is later. */
    public synchronized PrayerTimes.Method hanafiMethod(City city) {
        return method(city).withAsrShadow(spec().optDouble("hanafiAsrShadow"));
    }

    private PrayerTimes.Method readMethod(String country) {
        try {
            String name =
                    spec().getJSONObject("countries")
                            .optString(country, spec().getString("otherCountries"));
            JSONObject method = spec().getJSONObject("methods").getJSONObject(name);
            return new PrayerTimes.Method(
                    method.getDouble("fajrAngle"),
                    method.optDouble("maghribAngle", 0),
                    method.getDouble("maghribOffsetMinutes"),
                    method.optDouble("ishaAngle", 0),
                    method.optDouble("ishaMinutes", 0),
                    method.optDouble("ishaMinutesInRamadan", 0),
                    method.getDouble("asrShadow"));
        } catch (JSONException e) {
            throw new IllegalStateException("prayer.json is part of the app", e);
        }
    }

    private JSONObject spec() {
        if (spec == null) {
            try {
                spec = new JSONObject(Assets.text(context, "prayer.json"));
            } catch (IOException | JSONException e) {
                throw new IllegalStateException("prayer.json is part of the app", e);
            }
        }
        return spec;
    }
}
