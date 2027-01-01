package io.github.noussour.anis.domain;

/**
 * A recording of the adhan that the person added from a file of the phone.
 *
 * @param name the name of the file, without its ending
 * @param address where the phone keeps the copy
 */
public record OwnAdhan(String name, String address) {}
