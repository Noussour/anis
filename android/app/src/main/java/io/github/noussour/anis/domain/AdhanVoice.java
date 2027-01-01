package io.github.noussour.anis.domain;

/**
 * A recording of the adhan that the app brings, from shared/adhan/manifest.json.
 *
 * @param fajr true when it has the words that only the adhan of Fajr has
 * @param site where the recording was published
 */
public record AdhanVoice(
        String id, String arabic, String english, boolean fajr, String licence, String site) {}
