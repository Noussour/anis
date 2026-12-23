package io.github.noussour.anis.domain;

/**
 * Capital of a wilaya. The code is the number of the wilaya, two digits.
 *
 * @param declination degrees to add to a magnetic heading to get the true one
 */
public record City(
        String code,
        String arabic,
        String english,
        double latitude,
        double longitude,
        double declination) {}
