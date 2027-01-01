package io.github.noussour.anis.domain;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** Finds a city in the list, by its place or by its name. */
public final class Cities {
    /**
     * Farther than this from every city, the nearest one says little about the place. The emptiest
     * parts of the Sahara are nearer.
     */
    public static final int FARTHEST_KM = 400;

    private static final double EARTH_KM = 6371;

    private final List<Names> names = new ArrayList<>();

    /** The names of a city and of its country, ready to be compared. */
    private record Names(City city, List<String> latin, String arabic, String country) {
        /** 0 when a name starts with the query, 1 when one has it inside, 2 for its country. */
        int rank(String query, String arabicQuery) {
            boolean inside = false;
            for (String name : latin) {
                if (name.startsWith(query)) {
                    return 0;
                }
                inside |= name.contains(query);
            }
            if (city.code().equals(query)) {
                return 0;
            }
            if (!arabicQuery.isEmpty()) {
                if (arabic.startsWith(arabicQuery)) {
                    return 0;
                }
                inside |= arabic.contains(arabicQuery);
            }
            if (inside) {
                return 1;
            }
            boolean inCountry = country.startsWith(arabicQuery.isEmpty() ? query : arabicQuery);
            return inCountry ? 2 : NOWHERE;
        }
    }

    private static final int NOWHERE = 3;

    /**
     * Prepares the search, which takes a moment: call it in the background.
     *
     * @param home the country whose cities come first
     * @param country the name of a country in the language of the screen
     */
    public Cities(List<City> cities, String home, Function<City, String> country) {
        for (boolean near : new boolean[] {true, false}) {
            for (City city : cities) {
                if (city.country().equals(home) == near) {
                    names.add(names(city, country.apply(city)));
                }
            }
        }
    }

    private static Names names(City city, String country) {
        String arabicCountry = SearchText.normalize(country);
        return new Names(
                city,
                List.of(latin(city.english()), latin(city.french())),
                SearchText.normalize(city.arabic()),
                arabicCountry.isEmpty() ? latin(country) : arabicCountry);
    }

    /** The nearest city, or null when even that one is too far. */
    public static City nearest(List<City> cities, double latitude, double longitude) {
        City nearest = null;
        double shortest = FARTHEST_KM;
        for (City city : cities) {
            double distance = kilometres(latitude, longitude, city.latitude(), city.longitude());
            if (distance <= shortest) {
                shortest = distance;
                nearest = city;
            }
        }
        return nearest;
    }

    /** The great circle between two places. */
    static double kilometres(double fromLat, double fromLon, double toLat, double toLon) {
        double lat = Math.sin(Math.toRadians(toLat - fromLat) / 2);
        double lon = Math.sin(Math.toRadians(toLon - fromLon) / 2);
        double part =
                lat * lat
                        + lon
                                * lon
                                * Math.cos(Math.toRadians(fromLat))
                                * Math.cos(Math.toRadians(toLat));
        return 2 * EARTH_KM * Math.asin(Math.min(1, Math.sqrt(part)));
    }

    /**
     * Cities whose Arabic name, Latin name, number or country has these letters. The names that
     * start with them come first, then the largest cities. All of them for "".
     */
    public List<City> search(String query) {
        String latin = latin(query);
        String arabic = SearchText.normalize(query);
        List<List<City>> ranks = new ArrayList<>();
        for (int rank = 0; rank < NOWHERE; rank++) {
            ranks.add(new ArrayList<>());
        }
        for (Names name : names) {
            int rank = name.rank(latin, arabic);
            if (rank < NOWHERE) {
                ranks.get(rank).add(name.city());
            }
        }
        List<City> found = new ArrayList<>();
        ranks.forEach(found::addAll);
        return found;
    }

    /** Without accents, capitals or signs, so that "bejaia" finds "Béjaïa". */
    private static String latin(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("[\\p{M}'’\u2010-]", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }
}
