package io.github.noussour.anis.domain;

/** Why a form refuses a value. The interface owns the words. */
public enum Problem {
    REQUIRED,
    TOO_LONG,
    BAD_EMAIL,
    SHORT_PASSWORD,
    DIFFERENT_PASSWORDS,
    BAD_NIGHTS,
    NIGHTS_ALREADY_RECITED,
    BAD_RAKAAT,
    NO_GROUP,
    EMPTY_RANGE,
    RANGE_ALREADY_RECITED,
    BAD_VERSE,
    BEFORE_NIGHT_START,
    AFTER_LIMIT,
    BAD_MINUTES
}
