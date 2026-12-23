package io.github.noussour.anis.domain;

/** A person who has an account on this phone. The password never leaves the data layer. */
public record Account(long id, String name, String email, String city, School school) {}
