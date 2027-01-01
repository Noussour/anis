package io.github.noussour.anis.domain;

import java.time.ZoneId;

/**
 * A city of the prayer times. In Algeria it is the capital of a wilaya, and the code is the number
 * of the wilaya, two digits. Elsewhere the code is the number of GeoNames.
 *
 * @param country two letters, ISO 3166
 * @param declination degrees to add to a magnetic heading to get the true one
 */
public record City(
        String code,
        String arabic,
        String english,
        String french,
        String country,
        ZoneId zone,
        double latitude,
        double longitude,
        double declination) {}
