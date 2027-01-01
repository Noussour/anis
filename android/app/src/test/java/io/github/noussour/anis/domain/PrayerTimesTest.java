package io.github.noussour.anis.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.SharedFiles;
import io.github.noussour.anis.data.PrayerSpec;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

/** With the cities and the methods of the app. */
@RunWith(AndroidJUnit4.class)
public class PrayerTimesTest {
    private final PrayerSpec spec = ApplicationProvider.<App>getApplicationContext().prayers();

    private PrayerClock clock(String code) {
        City city = spec.city(code);
        assertEquals(code, city.code());
        return new PrayerClock(city, spec.method(city));
    }

    private PrayerClock hanafiClock(String code) {
        City city = spec.city(code);
        return new PrayerClock(city, spec.hanafiMethod(city));
    }

    /** FR-060, AC-060-2, AC-060-3, AC-060-4, AC-060-5. */
    @Test
    public void matchesTheReferenceTimes() throws Exception {
        JSONArray cases = new JSONArray(SharedFiles.text("fixtures/prayer.json"));
        for (int i = 0; i < cases.length(); i++) {
            JSONObject expected = cases.getJSONObject(i);
            JSONObject minutes = expected.getJSONObject("minutes");
            String city = expected.getString("city");
            PrayerClock clock = expected.optBoolean("hanafi") ? hanafiClock(city) : clock(city);
            assertEquals(
                    expected.toString(),
                    new PrayerTimes(
                            minutes.getInt("fajr"),
                            minutes.getInt("sunrise"),
                            minutes.getInt("dhuhr"),
                            minutes.getInt("asr"),
                            minutes.getInt("maghrib"),
                            minutes.getInt("isha")),
                    clock.times(LocalDate.parse(expected.getString("date"))));
        }
    }

    /** AC-060-4: Isha after midnight still belongs to the day before. */
    @Test
    public void knowsTheLastAndTheNextPrayerAroundMidnight() throws Exception {
        JSONArray cases = new JSONArray(SharedFiles.text("fixtures/prayer-clock.json"));
        for (int i = 0; i < cases.length(); i++) {
            JSONObject expected = cases.getJSONObject(i);
            PrayerClock clock = clock(expected.getString("city"));
            Instant now = Instant.parse(expected.getString("now"));
            assertStart(expected, expected.getJSONObject("last"), clock.last(now));
            assertStart(expected, expected.getJSONObject("next"), clock.next(now));
        }
    }

    private static void assertStart(JSONObject all, JSONObject expected, PrayerClock.Start start)
            throws Exception {
        assertEquals(
                all.toString(),
                expected.getString("prayer"),
                start.prayer().name().toLowerCase(java.util.Locale.ROOT));
        assertEquals(all.toString(), LocalDate.parse(expected.getString("day")), start.day());
        assertEquals(all.toString(), Instant.parse(expected.getString("start")), start.instant());
    }

    /** AC-060-4, AC-062-5: an Isha at 0:52 is announced, and it is its time until Fajr. */
    @Test
    public void anIshaAfterMidnightIsNotForgotten() {
        PrayerClock reykjavik = clock("3413829");
        Instant isha = Instant.parse("2027-06-22T00:52:00Z");
        Instant before = Instant.parse("2027-06-22T00:30:00Z");
        assertEquals(
                isha, reykjavik.after(before, start -> start.prayer() == Prayer.ISHA).instant());
        assertEquals(LocalTime.of(0, 52), reykjavik.next(before).time());
        assertEquals(Prayer.MAGHRIB, reykjavik.current(before));
        assertEquals(Prayer.ISHA, reykjavik.current(isha));
        assertEquals(Prayer.ISHA, reykjavik.justStarted(isha).prayer());
        assertNull(reykjavik.justStarted(isha.plus(PrayerClock.JUST_STARTED)));
        assertEquals(
                isha.minusSeconds(15 * 60),
                reykjavik.nextReminder(before, call -> call == Call.ISHA ? 15 : 0));
    }

    /** AC-060-3: every country has its zone, and the phone of the person does not matter. */
    @Test
    public void everyCityHasAZoneWithItsRules() {
        for (City city : spec.cities()) {
            assertTrue(city.code(), ZoneId.getAvailableZoneIds().contains(city.zone().getId()));
        }
    }
}
