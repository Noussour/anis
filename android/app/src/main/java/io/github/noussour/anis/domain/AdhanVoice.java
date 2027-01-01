package io.github.noussour.anis.domain;

/**
 * A recording of the adhan that the app brings, from shared/adhan/manifest.json. None has the words
 * that only the adhan of Fajr has.
 *
 * @param year when it was recorded, as far as it is known
 * @param site where the recording was published
 */
public record AdhanVoice(String id, String arabic, String english, String year, String site) {}
