package io.github.noussour.anis.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.domain.Cities;
import io.github.noussour.anis.domain.City;
import io.github.noussour.anis.ui.Words;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;

/** FR-065, with the cities of the app. */
@RunWith(AndroidJUnit4.class)
public class CitiesTest {
    private final List<City> cities =
            ApplicationProvider.<App>getApplicationContext().prayers().cities();

    /** AC-065-1. */
    @Test
    public void everyCityIsNearestToItself() {
        for (City city : cities.subList(0, 58)) {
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
        assertNull(Cities.nearest(cities, 0, -30)); // The Atlantic
        assertNull(Cities.nearest(cities, -80, 0)); // Antarctica
    }

    /** AC-065-5. */
    @Test
    public void findsTheCitiesOfTheWorld() {
        assertEquals("Paris", Cities.nearest(cities, 48.86, 2.35).english());
        assertEquals("104515", Cities.nearest(cities, 21.42, 39.83).code()); // Makkah
        assertEquals("2988507", codes("paris").get(0));
        assertEquals("360630", codes("القاهرة").get(0));
        assertEquals("360630", codes("le caire").get(0));
        assertEquals("2643743", codes("lond").get(0)); // The largest one first.
        List<String> tunisia = codes("tunis");
        assertEquals("2464470", tunisia.get(0)); // The city, then the others of the country.
        assertTrue(tunisia.size() >= 20);
    }

    /** AC-065-5. */
    @Test
    public void theCitiesOfTheSameCountryComeFirst() {
        assertEquals("01", codes("").get(0));
        assertEquals("FR", new Cities(cities, "FR", City::country).search("").get(0).country());
    }

    /** AC-065-6. */
    @Test
    public void alQudsIsInPalestineAndLaayouneInWesternSahara() {
        RuntimeEnvironment.setQualifiers("ar");
        Words words = new Words(ApplicationProvider.getApplicationContext());
        assertEquals("فلسطين", words.country(city("281184")));
        assertEquals("الصحراء الغربية", words.country(city("2462881")));
        assertTrue(codes("فلسطين").contains("281184"));
    }

    private City city(String code) {
        return cities.stream().filter(city -> city.code().equals(code)).findFirst().orElseThrow();
    }

    /** AC-065-4. */
    @Test
    public void searchForgivesAccentsCapitalsAndHamzas() {
        assertEquals(List.of("06"), codes("bejaia"));
        assertEquals(List.of("28"), codes("MSILA"));
        assertEquals(List.of("01"), codes("ادرار"));
        assertEquals(List.of("31"), codes("31"));
        assertEquals(cities.size(), codes("").size());
        assertEquals(List.of(), codes("zzz"));
    }

    private List<String> codes(String query) {
        Words words = new Words(ApplicationProvider.getApplicationContext());
        return new Cities(cities, "DZ", words::country)
                .search(query).stream().map(City::code).collect(Collectors.toList());
    }
}
