package io.github.noussour.anis.domain;

/** Capital of a wilaya. The code is the number of the wilaya, two digits. */
public record City(String code, String arabic, String english, double latitude, double longitude) {}
