package io.github.noussour.anis.domain;

import static org.junit.Assert.assertEquals;

import io.github.noussour.anis.SharedFiles;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

public class PrayerTimesTest {
    /** FR-060. */
    @Test
    public void matchesTheReferenceTimes() throws Exception {
        JSONObject spec = new JSONObject(SharedFiles.text("spec/prayer.json"));
        PrayerTimes.Method method =
                new PrayerTimes.Method(
                        spec.getDouble("utcOffsetHours"),
                        spec.getDouble("fajrAngle"),
                        spec.getDouble("ishaAngle"),
                        spec.getDouble("asrShadow"),
                        spec.getDouble("maghribOffsetMinutes"),
                        false);
        Map<String, JSONObject> cities = new HashMap<>();
        JSONArray all = new JSONArray(SharedFiles.text("spec/cities.json"));
        for (int i = 0; i < all.length(); i++) {
            cities.put(all.getJSONObject(i).getString("code"), all.getJSONObject(i));
        }
        JSONArray cases = new JSONArray(SharedFiles.text("fixtures/prayer.json"));
        for (int i = 0; i < cases.length(); i++) {
            JSONObject expected = cases.getJSONObject(i);
            JSONObject city = cities.get(expected.getString("city"));
            JSONObject minutes = expected.getJSONObject("minutes");
            PrayerTimes actual =
                    PrayerTimes.of(
                            LocalDate.parse(expected.getString("date")),
                            city.getDouble("latitude"),
                            city.getDouble("longitude"),
                            method);
            assertEquals(
                    expected.toString(),
                    new PrayerTimes(
                            time(minutes, "fajr"),
                            time(minutes, "sunrise"),
                            time(minutes, "dhuhr"),
                            time(minutes, "asr"),
                            time(minutes, "maghrib"),
                            time(minutes, "isha")),
                    actual);
        }
    }

    private static LocalTime time(JSONObject minutes, String name) throws Exception {
        return LocalTime.ofSecondOfDay(minutes.getInt(name) * 60L);
    }
}
