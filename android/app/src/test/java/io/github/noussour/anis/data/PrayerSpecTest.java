package io.github.noussour.anis.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.SharedFiles;
import io.github.noussour.anis.domain.City;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;

/** FR-060. */
@RunWith(AndroidJUnit4.class)
public class PrayerSpecTest {
    private final PrayerSpec prayers = new PrayerSpec(ApplicationProvider.getApplicationContext());

    @Test
    public void knowsEveryCity() throws Exception {
        JSONArray expected = new JSONArray(SharedFiles.text("spec/cities.json"));
        int world = SharedFiles.text("spec/world.tsv").split("\n").length;
        assertEquals(expected.length() + world, prayers.cities().size());
        for (int i = 0; i < expected.length(); i++) {
            String code = expected.getJSONObject(i).getString("code");
            assertEquals(code, prayers.city(code).code());
        }
    }

    @Test
    public void givesTheDefaultCityForAnUnknownCode() {
        assertEquals(PrayerSpec.DEFAULT_CITY, prayers.city("no city").code());
    }

    /** AC-060-2: the method of the country, else the one of the Muslim World League. */
    @Test
    public void everyCountryHasItsMethod() {
        assertEquals(3, prayers.method(prayers.city("16")).maghribOffsetMinutes(), 0);
        assertEquals(120, prayers.method(prayers.city("104515")).ishaMinutesInRamadan(), 0);
        assertEquals(17, prayers.method(prayers.city("2643743")).ishaAngle(), 0); // London
    }

    /** Several screens and the reminder ask at the same time, and share one answer. */
    @Test
    public void readsTheFilesOnce() throws Exception {
        ExecutorService threads = Executors.newFixedThreadPool(8);
        try {
            List<Callable<List<City>>> questions = new ArrayList<>();
            for (int i = 0; i < 32; i++) {
                questions.add(prayers::cities);
            }
            for (Future<List<City>> answer : threads.invokeAll(questions)) {
                assertSame(prayers.cities(), answer.get());
            }
        } finally {
            threads.shutdown();
        }
        City city = prayers.city(PrayerSpec.DEFAULT_CITY);
        assertSame(prayers.method(city), prayers.method(city));
        // Shared, so no screen may change it.
        assertThrows(UnsupportedOperationException.class, () -> prayers.cities().clear());
    }
}
