package io.github.noussour.anis.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.domain.Cities;
import io.github.noussour.anis.domain.City;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.Test;
import org.junit.runner.RunWith;

/** FR-065, with the 58 cities of the app. */
@RunWith(AndroidJUnit4.class)
public class CitiesTest {
    private final List<City> cities =
            ApplicationProvider.<App>getApplicationContext().prayers().cities();

    /** AC-065-1. */
    @Test
    public void everyCityIsNearestToItself() {
        for (City city : cities) {
            assertEquals(city, Cities.nearest(cities, city.latitude(), city.longitude()));
        }
    }

    /** AC-065-1. */
    @Test
    public void aPlaceBetweenCitiesGetsTheNearest() {
        assertEquals("Oran", Cities.nearest(cities, 35.85, -0.32).english()); // Arzew
        assertEquals("Tamanrasset", Cities.nearest(cities, 23.3, 5.6).english()); // The Hoggar
    }

    /** AC-065-3. */
    @Test
    public void aPlaceFarFromEveryCityGetsNone() {
        assertNull(Cities.nearest(cities, 48.86, 2.35)); // Paris
        assertNull(Cities.nearest(cities, 21.42, 39.83)); // Makkah
    }

    /** AC-065-4. */
    @Test
    public void searchForgivesAccentsCapitalsAndHamzas() {
        assertEquals(List.of("06"), codes("bejaia"));
        assertEquals(List.of("28"), codes("MSILA"));
        assertEquals(List.of("01"), codes("ادرار"));
        assertEquals(List.of("31"), codes("31"));
        assertEquals(58, codes("").size());
        assertEquals(List.of(), codes("zzz"));
    }

    private List<String> codes(String query) {
        return Cities.search(cities, query).stream().map(City::code).collect(Collectors.toList());
    }
}
