package io.github.noussour.anis.domain;

/**
 * Capital of a wilaya. The code is the number of the wilaya, two digits. The French name is the
 * English one, except where cities.json has another.
 *
 * @param declination degrees to add to a magnetic heading to get the true one
 */
public record City(
        String code,
        String arabic,
        String english,
        String french,
        double latitude,
        double longitude,
        double declination) {}
