package io.github.noussour.anis.domain;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Finds a city in the list, by its place or by its name. */
public final class Cities {
    /**
     * Farther than this from every capital, the place is outside Algeria. The emptiest parts of the
     * Sahara are nearer.
     */
    public static final int FARTHEST_KM = 400;

    private static final double EARTH_KM = 6371;

    private Cities() {}

    /** The nearest capital of a wilaya, or null when even that one is too far. */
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

    /** Cities whose Arabic name, Latin name or number has these letters. All of them for "". */
    public static List<City> search(List<City> cities, String query) {
        String latin = latin(query);
        String arabic = SearchText.normalize(query);
        List<City> found = new ArrayList<>();
        for (City city : cities) {
            if (latin(city.english()).contains(latin)
                    || latin(city.french()).contains(latin)
                    || city.code().equals(latin)
                    || !arabic.isEmpty() && SearchText.normalize(city.arabic()).contains(arabic)) {
                found.add(city);
            }
        }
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
